package de.jonte.chameleon.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

open class ChameleonException(message: String, cause: Throwable? = null) : Exception(message, cause)

class DeviceDisconnectedException(message: String = "Device disconnected") : ChameleonException(message)

class ChameleonTimeoutException(val command: Int) :
    ChameleonException("Timeout for command $command")

class CommandFailedException(val command: Int, val status: Int) :
    ChameleonException("Command $command failed with status 0x${status.toString(16)}")

data class FirmwareVersion(val major: Int, val minor: Int, val legacy: Boolean = false) {
    override fun toString(): String = "$major.$minor"
}

data class BatteryInfo(val voltageMv: Int, val percent: Int, val condition: Int? = null)

enum class DeviceModel { ULTRA, LITE }

data class HfConfig(val bcc: Int, val cl2: Int, val cl3: Int, val rats: Int)

data class DetectionLogEntry(
    val block: Int,
    val keyType: Int,
    val nested: Boolean,
    val uid: ByteArray,
    val nt: ByteArray,
    val nr: ByteArray,
    val ar: ByteArray
)

data class NestedEntry(val nt: ByteArray, val ntEnc: ByteArray, val parity: Int)

data class DarksideData(
    val uid: ByteArray,
    val nt1: ByteArray,
    val par: Long,
    val ks1: Long,
    val nr: Int,
    val ar: Int
)

data class DarksideResult(val status: Int, val data: DarksideData?)

data class StaticNestedResult(val uid: ByteArray, val nts: List<Pair<ByteArray, ByteArray>>)

data class HfCardData(
    val uid: ByteArray,
    val atqa: ByteArray,
    val sak: Int,
    val ats: ByteArray
) {
    override fun equals(other: Any?): Boolean =
        other is HfCardData && uid.contentEquals(other.uid) && atqa.contentEquals(other.atqa) &&
            sak == other.sak && ats.contentEquals(other.ats)

    override fun hashCode(): Int = ((uid.contentHashCode() * 31 + atqa.contentHashCode()) * 31 + sak) * 31 + ats.contentHashCode()
}

/**
 * Protocol client for the Chameleon Ultra / Lite. One command is in flight at
 * a time; every call has a timeout and throws a typed exception on failure.
 */
class ChameleonClient(
    private val transport: Transport,
    private val defaultTimeoutMs: Long = 5000
) {
    private val mutex = Mutex()
    private val parser = FrameParser()
    private var pendingCommand: Int = -1
    private var pending: CompletableDeferred<Response>? = null

    @Volatile
    var closed: Boolean = false
        private set
    private var capabilitiesCache: List<Int>? = null

    init {
        transport.setListener { bytes -> onBytes(bytes) }
    }

    private fun onBytes(bytes: ByteArray) {
        val frames = synchronized(parser) { parser.feed(bytes) }
        for (frame in frames) {
            synchronized(this) {
                if (frame.command == pendingCommand) {
                    val p = pending
                    if (p != null && !p.isCompleted) p.complete(frame)
                    pending = null
                }
            }
        }
    }

    fun close() {
        closed = true
        val p = synchronized(this) {
            val cur = pending
            pending = null
            cur
        }
        p?.completeExceptionally(DeviceDisconnectedException())
    }

    /** Marks the connection as broken and fails the pending command. */
    fun onDisconnected() = close()

    suspend fun send(command: Int, data: ByteArray? = null, timeoutMs: Long = defaultTimeoutMs): Response =
        mutex.withLock {
            if (closed || !transport.isConnected) throw DeviceDisconnectedException()
            val deferred = CompletableDeferred<Response>()
            synchronized(this) {
                pendingCommand = command
                pending = deferred
            }
            try {
                try {
                    transport.write(FrameCodec.encode(command, 0, data))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw DeviceDisconnectedException(e.message ?: "Write failed")
                }
                val response = withTimeoutOrNull(timeoutMs) { deferred.await() }
                    ?: throw ChameleonTimeoutException(command)
                response
            } finally {
                synchronized(this) {
                    if (pending === deferred) pending = null
                }
            }
        }

    /** Sends a command that reboots the device (no reply expected). */
    suspend fun sendNoReply(command: Int, data: ByteArray? = null) {
        mutex.withLock {
            if (closed || !transport.isConnected) throw DeviceDisconnectedException()
            try {
                transport.write(FrameCodec.encode(command, 0, data))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw DeviceDisconnectedException(e.message ?: "Write failed")
            }
        }
    }

    private fun requireOk(response: Response): Response {
        if (!response.isOk) throw CommandFailedException(response.command, response.status)
        return response
    }

    // ---------------------------------------------------------------- device

    suspend fun getFirmwareVersion(): FirmwareVersion {
        val r = requireOk(send(Cmd.GET_APP_VERSION))
        val d = r.data
        if (d.size >= 2 && d[0].toInt() == 0 && d[1].toInt() == 1) {
            return FirmwareVersion(1, 0, legacy = true)
        }
        val v = if (d.size >= 2) d.toU16BE() else 0
        return FirmwareVersion((v shr 8) and 0xFF, v and 0xFF)
    }

    suspend fun getDeviceModel(): DeviceModel {
        return try {
            val r = requireOk(send(Cmd.GET_DEVICE_TYPE))
            if (r.data.isNotEmpty() && r.data[0].toInt() == 0) DeviceModel.ULTRA else DeviceModel.LITE
        } catch (e: CommandFailedException) {
            DeviceModel.ULTRA
        } catch (e: ChameleonTimeoutException) {
            DeviceModel.ULTRA
        }
    }

    suspend fun getChipId(): String = Hex.encode(requireOk(send(Cmd.GET_DEVICE_CHIP_ID)).data)

    suspend fun getBleAddress(): String =
        Hex.encode(requireOk(send(Cmd.GET_DEVICE_BLE_ADDRESS)).data).chunked(2).joinToString(":")

    suspend fun getGitCommit(): String = String(requireOk(send(Cmd.GET_GIT_VERSION)).data, Charsets.US_ASCII)

    suspend fun getCapabilities(): List<Int> {
        capabilitiesCache?.let { return it }
        val r = send(Cmd.GET_DEVICE_CAPABILITIES, timeoutMs = 2000)
        if (!r.isOk) return emptyList()
        val d = r.data
        val list = ArrayList<Int>()
        var i = 0
        while (i + 1 < d.size) {
            list.add(d.toU16BE(i))
            i += 2
        }
        capabilitiesCache = list
        return list
    }

    suspend fun hasCapability(cmd: Int): Boolean = getCapabilities().contains(cmd)

    suspend fun getBattery(): BatteryInfo {
        var extended = false
        try {
            extended = hasCapability(Cmd.GET_BATTERY_CHARGE_EX)
        } catch (_: Exception) {
        }
        val r = requireOk(send(if (extended) Cmd.GET_BATTERY_CHARGE_EX else Cmd.GET_BATTERY_CHARGE))
        val d = r.data
        if (d.size < 3) throw ChameleonException("Invalid battery payload")
        val voltage = d.toU16BE(0)
        val percent = d[2].toInt() and 0xFF
        val condition = if (extended && d.size >= 4) d[3].toInt() and 0xFF else null
        return BatteryInfo(voltage, percent, condition)
    }

    suspend fun isReaderMode(): Boolean {
        val r = requireOk(send(Cmd.GET_DEVICE_MODE))
        return r.data.isNotEmpty() && r.data[0].toInt() == 1
    }

    suspend fun setReaderMode(reader: Boolean) {
        requireOk(send(Cmd.CHANGE_DEVICE_MODE, byteArrayOf(if (reader) 1 else 0)))
    }

    suspend fun saveSettings() {
        requireOk(send(Cmd.SAVE_SETTINGS))
    }

    suspend fun resetSettings() {
        requireOk(send(Cmd.RESET_SETTINGS))
    }

    // ----------------------------------------------------------------- slots

    suspend fun getActiveSlot(): Int {
        val r = requireOk(send(Cmd.GET_ACTIVE_SLOT))
        if (r.data.isEmpty()) throw ChameleonException("Invalid active slot payload")
        return r.data[0].toInt() and 0xFF
    }

    suspend fun getSlotTypes(): List<Pair<TagType, TagType>> {
        val r = requireOk(send(Cmd.GET_SLOT_INFO))
        val d = r.data
        if (d.size < 32) throw ChameleonException("Invalid slot info payload")
        return (0 until 8).map { slot ->
            val hf = TagType.fromId(d.toU16BE(slot * 4))
            val lf = TagType.fromId(d.toU16BE(slot * 4 + 2))
            hf to lf
        }
    }

    suspend fun getEnabledSlots(): List<Pair<Boolean, Boolean>> {
        val r = requireOk(send(Cmd.GET_ENABLED_SLOTS))
        val d = r.data
        if (d.size < 16) throw ChameleonException("Invalid enabled slots payload")
        return (0 until 8).map { slot ->
            (d[slot * 2].toInt() != 0) to (d[slot * 2 + 1].toInt() != 0)
        }
    }

    suspend fun getSlotNames(): List<Pair<String, String>> {
        val r = requireOk(send(Cmd.GET_ALL_SLOT_NICKS))
        val d = r.data
        val out = ArrayList<Pair<String, String>>(8)
        var i = 0
        fun readNick(): String {
            if (i >= d.size) return ""
            val n = d[i].toInt() and 0xFF
            i++
            if (n == 0 || i + n > d.size) return ""
            val s = String(d, i, n, Charsets.UTF_8)
            i += n
            return s
        }
        for (slot in 0 until 8) {
            val hf = readNick()
            val lf = readNick()
            out.add(hf to lf)
        }
        return out
    }

    suspend fun setActiveSlot(slot: Int) {
        requireOk(send(Cmd.SET_ACTIVE_SLOT, byteArrayOf(slot.toByte())))
    }

    suspend fun setSlotType(slot: Int, type: TagType) {
        requireOk(send(Cmd.SET_SLOT_TAG_TYPE, byteArrayOf(slot.toByte()) + u16BE(type.id)))
    }

    suspend fun setSlotDefaultData(slot: Int, type: TagType) {
        requireOk(send(Cmd.SET_SLOT_DATA_DEFAULT, byteArrayOf(slot.toByte()) + u16BE(type.id)))
    }

    suspend fun enableSlot(slot: Int, frequency: Frequency, enabled: Boolean) {
        requireOk(
            send(
                Cmd.SET_SLOT_ENABLE,
                byteArrayOf(slot.toByte(), frequency.id.toByte(), if (enabled) 1 else 0)
            )
        )
    }

    suspend fun setSlotName(slot: Int, frequency: Frequency, name: String) {
        var bytes = name.toByteArray(Charsets.UTF_8)
        if (bytes.size > 32) {
            var end = 32
            while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
            bytes = bytes.copyOfRange(0, end)
        }
        requireOk(
            send(
                Cmd.SET_SLOT_TAG_NICK,
                byteArrayOf(slot.toByte(), frequency.id.toByte()) + bytes
            )
        )
    }

    suspend fun getSlotName(slot: Int, frequency: Frequency): String {
        val r = requireOk(send(Cmd.GET_SLOT_TAG_NICK, byteArrayOf(slot.toByte(), frequency.id.toByte())))
        return String(r.data, Charsets.UTF_8)
    }

    suspend fun deleteSlotInfo(slot: Int, frequency: Frequency) {
        requireOk(send(Cmd.DELETE_SLOT_INFO, byteArrayOf(slot.toByte(), frequency.id.toByte())))
    }

    suspend fun deleteSlotName(slot: Int, frequency: Frequency) {
        requireOk(send(Cmd.DELETE_SLOT_TAG_NICK, byteArrayOf(slot.toByte(), frequency.id.toByte())))
    }

    suspend fun saveSlotNicks() {
        requireOk(send(Cmd.SAVE_SLOT_NICKS))
    }

    // ------------------------------------------------------ HF: raw + Mifare

    suspend fun send14ARaw(
        data: ByteArray,
        respTimeoutMs: Int = 100,
        bitLen: Int? = null,
        activateRfField: Boolean = true,
        waitResponse: Boolean = true,
        appendCrc: Boolean = true,
        autoSelect: Boolean = true,
        keepRfField: Boolean = false,
        checkResponseCrc: Boolean = true
    ): ByteArray {
        var options = 0
        if (activateRfField) options += 128
        if (waitResponse) options += 64
        if (appendCrc) options += 32
        if (autoSelect) options += 16
        if (keepRfField) options += 8
        if (checkResponseCrc) options += 4
        val payload = byteArrayOf(options.toByte()) + u16BE(respTimeoutMs) +
            u16BE(bitLen ?: (data.size * 8)) + data
        return requireOk(send(Cmd.HF14A_RAW, payload, timeoutMs = maxOf(defaultTimeoutMs, respTimeoutMs + 2000L))).data
    }

    suspend fun scan14A(): HfCardData? {
        val r = send(Cmd.HF14A_SCAN)
        // Status 0x01 (HF_TAG_NO) only means that no card is in the field.
        if (r.isNoTag) return null
        requireOk(r)
        val d = r.data
        if (d.isEmpty()) return null
        val uidLen = d[0].toInt() and 0xFF
        if (d.size < uidLen + 5) return null
        val uid = d.copyOfRange(1, 1 + uidLen)
        // Firmware sends ATQA low byte first; stored value is standard (low, high).
        val atqa = byteArrayOf(d[uidLen + 1], d[uidLen + 2])
        val sak = d[uidLen + 3].toInt() and 0xFF
        val atsLen = d[uidLen + 4].toInt() and 0xFF
        val ats = if (uidLen + 5 + atsLen <= d.size) d.copyOfRange(uidLen + 5, uidLen + 5 + atsLen) else ByteArray(0)
        return HfCardData(uid, atqa, sak, ats)
    }

    suspend fun isMifareClassicPresent(): Boolean {
        val r = send(Cmd.MF1_IS_SUPPORTED)
        if (!r.isOk) return false
        // Firmware sends one byte: 0x01 when the tag is a MIFARE Classic. Older builds send no payload.
        if (r.data.isEmpty()) return true
        return (r.data[0].toInt() and 0xFF) != 0
    }

    /** 0 = static, 1 = weak, 2 = hard, -1 = unknown. */
    suspend fun getNtLevel(): Int {
        return try {
            val r = send(Cmd.MF1_GET_NT_LEVEL)
            if (!r.isOk || r.data.isEmpty()) -1 else r.data[0].toInt() and 0xFF
        } catch (_: ChameleonException) {
            -1
        }
    }

    /** Detects the Classic size by probing block numbers. */
    suspend fun detectMifareClassicType(): TagType {
        val probes = listOf(255 to TagType.MIFARE_4K, 80 to TagType.MIFARE_2K, 63 to TagType.MIFARE_1K)
        for ((block, type) in probes) {
            val resp = send14ARaw(byteArrayOf(0x60, block.toByte()), checkResponseCrc = false)
            if (resp.size == 4) return type
        }
        return TagType.MIFARE_MINI
    }

    suspend fun mf1Auth(block: Int, keyType: Int, key: ByteArray): Boolean {
        val r = send(Cmd.MF1_CHECK_KEY, byteArrayOf(keyType.toByte(), block.toByte()) + key)
        return r.status == 0
    }

    /** Checks a list of keys on one block. Returns the first valid key or null. */
    suspend fun mf1CheckKeysOnBlock(block: Int, keyType: Int, keys: List<ByteArray>): ByteArray? {
        if (keys.isEmpty()) return null
        val payload = byteArrayOf(block.toByte(), keyType.toByte(), keys.size.toByte()) +
            keys.fold(ByteArray(0)) { acc, k -> acc + k }
        val timeout = 2000L + keys.size * 120L
        val r = send(Cmd.MF1_CHECK_KEYS_ON_BLOCK, payload, timeoutMs = timeout)
        if (r.status != 0) return null
        if (r.data.size < 7) return null
        return r.data.copyOfRange(1, 7)
    }

    /**
     * Batch key check. [mask] has 10 bytes, MSB first, interleaved A/B per
     * sector; a set bit skips that key slot. Returns index (sector*2 + keyType)
     * to key for every key found.
     */
    suspend fun mf1CheckKeysOfSectors(mask: ByteArray, keys: List<ByteArray>): Map<Int, ByteArray> {
        require(mask.size == 10 && keys.isNotEmpty() && keys.size <= 83)
        var remaining = 0
        for (index in 0 until 80) {
            if ((mask[index / 8].toInt() and (0x80 shr (index % 8))) == 0) remaining++
        }
        if (remaining == 0) return emptyMap()
        val payload = mask + keys.fold(ByteArray(0)) { acc, k -> acc + k }
        val timeout = 1500L + (remaining + 1) * keys.size * 100L
        val r = send(Cmd.MF1_CHECK_KEYS_OF_SECTORS, payload, timeoutMs = timeout)
        if (r.status != 0 && r.status != 1) throw CommandFailedException(Cmd.MF1_CHECK_KEYS_OF_SECTORS, r.status)
        if (r.data.size == 0 && r.status == 1) return emptyMap()
        if (r.data.size != 490) throw ChameleonException("Invalid sector key check response")
        val out = LinkedHashMap<Int, ByteArray>()
        for (index in 0 until 80) {
            if ((r.data[index / 8].toInt() and (0x80 shr (index % 8))) != 0) {
                out[index] = r.data.copyOfRange(10 + index * 6, 16 + index * 6)
            }
        }
        return out
    }

    suspend fun mf1ReadBlock(block: Int, keyType: Int, key: ByteArray): ByteArray {
        val r = requireOk(send(Cmd.MF1_READ_BLOCK, byteArrayOf(keyType.toByte(), block.toByte()) + key))
        if (r.data.size != 16) throw ChameleonException("Invalid block data")
        return r.data
    }

    suspend fun mf1WriteBlock(block: Int, keyType: Int, key: ByteArray, data: ByteArray): Boolean {
        require(data.size == 16)
        val r = send(Cmd.MF1_WRITE_BLOCK, byteArrayOf(keyType.toByte(), block.toByte()) + key + data)
        return r.status == 0
    }

    // ------------------------------------------------- slot emulator data (HF)

    suspend fun setEmuAntiCollision(card: HfCardData) {
        val atqaReversed = byteArrayOf(card.atqa[1], card.atqa[0])
        val payload = byteArrayOf(card.uid.size.toByte()) + card.uid + atqaReversed +
            byteArrayOf(card.sak.toByte(), card.ats.size.toByte()) + card.ats
        requireOk(send(Cmd.MF1_SET_ANTI_COLLISION, payload))
    }

    suspend fun getEmuAntiCollision(): HfCardData {
        val r = requireOk(send(Cmd.MF1_GET_ANTI_COLL_DATA))
        val d = r.data
        if (d.isEmpty()) throw ChameleonException("Invalid anti-collision payload")
        val uidLen = d[0].toInt() and 0xFF
        if (d.size < uidLen + 5) throw ChameleonException("Invalid anti-collision payload")
        val uid = d.copyOfRange(1, 1 + uidLen)
        val atqa = byteArrayOf(d[uidLen + 1], d[uidLen + 2])
        val sak = d[uidLen + 3].toInt() and 0xFF
        val atsLen = d[uidLen + 4].toInt() and 0xFF
        val ats = if (uidLen + 5 + atsLen <= d.size) d.copyOfRange(uidLen + 5, uidLen + 5 + atsLen) else ByteArray(0)
        return HfCardData(uid, atqa, sak, ats)
    }

    suspend fun setClassicEmulatorBlocks(startBlock: Int, blocks: ByteArray) {
        requireOk(send(Cmd.MF1_LOAD_BLOCK_DATA, byteArrayOf(startBlock.toByte()) + blocks))
    }

    suspend fun getClassicEmulatorBlocks(startBlock: Int, count: Int): ByteArray =
        requireOk(send(Cmd.MF1_GET_BLOCK_DATA, byteArrayOf(startBlock.toByte(), count.toByte()))).data

    suspend fun getUltralightEmulatorPages(from: Int, count: Int): ByteArray =
        requireOk(send(Cmd.MF0_READ_EMU_PAGES, byteArrayOf(from.toByte(), count.toByte()))).data

    suspend fun setUltralightEmulatorPages(from: Int, pages: ByteArray) {
        require(pages.size % 4 == 0)
        requireOk(
            send(
                Cmd.MF0_WRITE_EMU_PAGES,
                byteArrayOf(from.toByte(), (pages.size / 4).toByte()) + pages
            )
        )
    }

    suspend fun setUltralightEmulatorVersion(data: ByteArray) {
        requireOk(send(Cmd.MF0_SET_VERSION_DATA, data))
    }

    suspend fun setUltralightEmulatorSignature(data: ByteArray) {
        requireOk(send(Cmd.MF0_SET_SIGNATURE_DATA, data))
    }

    suspend fun setUltralightEmulatorCounter(index: Int, value: Int, resetTearing: Boolean = true) {
        val payload = byteArrayOf(
            (index or (if (resetTearing) 1 shl 7 else 0)).toByte(),
            (value and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte(),
            ((value shr 16) and 0xFF).toByte()
        )
        requireOk(send(Cmd.MF0_SET_COUNTER_DATA, payload))
    }

    suspend fun resetUltralightAuthCount() {
        requireOk(send(Cmd.MF0_RESET_AUTH_COUNT))
    }

    // ---------------------------------------------------------------- LF

    suspend fun scanLfCommand(cmd: Int): ByteArray? {
        val r = send(cmd, timeoutMs = 4000)
        // 0x41 (LF_TAG_NO_FOUND) / 0x01 mean no card. Unknown or unimplemented LF protocol: try the next one.
        if (r.isNoTag) return null
        if (r.status == Status.INVALID_CMD || r.status == Status.NOT_IMPLEMENTED) return null
        if (!r.isLfOk) throw CommandFailedException(cmd, r.status)
        if (r.data.isEmpty()) return null
        return r.data
    }

    // -------------------------------------------------------------- T55xx raw

    suspend fun t55xxWriteBlock(
        block: Int,
        word: Int,
        password: ByteArray? = null,
        page1: Boolean = false
    ): Boolean {
        val payload = byteArrayOf(block.toByte()) + u32BE(word) +
            byteArrayOf(if (password != null) 1 else 0) +
            (password ?: ByteArray(4)) + byteArrayOf(if (page1) 1 else 0)
        val r = send(Cmd.LF_T55XX_WRITE, payload)
        return r.isOk
    }

    suspend fun t55xxWriteFeatures(): Int {
        val r = requireOk(send(Cmd.LF_T55XX_WRITE_FEATURES))
        return if (r.data.isNotEmpty()) r.data[0].toInt() and 0xFF else 0
    }

    // -------------------------------------------------------------- LF sniff / ADC

    suspend fun lfSniff(timeoutMs: Int): ByteArray {
        val ms = timeoutMs.coerceIn(1, 10000)
        val payload = byteArrayOf(((ms shr 8) and 0xFF).toByte(), (ms and 0xFF).toByte())
        val r = send(Cmd.LF_SNIFF, payload, timeoutMs = (ms / 1000) + 3000L)
        if (!r.isLfOk) throw CommandFailedException(Cmd.LF_SNIFF, r.status)
        return r.data
    }

    suspend fun adcGenericRead(): ByteArray {
        val r = requireOk(send(Cmd.ADC_GENERIC_READ))
        return r.data
    }

    // -------------------------------------------------------------- HF sniff

    suspend fun hf14aSniff(timeoutMs: Int): ByteArray {
        val ms = timeoutMs.coerceIn(1, 10000)
        val payload = byteArrayOf(((ms shr 8) and 0xFF).toByte(), (ms and 0xFF).toByte())
        val r = requireOk(send(Cmd.HF14A_SNIFF, payload, timeoutMs = (ms / 1000) + 3000L))
        return r.data
    }

    suspend fun setEm410xEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_EM410X_ID, uid)).let { }
    suspend fun setHidProxEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_HID_PROX_ID, uid)).let { }
    suspend fun setVikingEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_VIKING_ID, uid)).let { }
    suspend fun setPacEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_PAC_ID, uid)).let { }
    suspend fun setIoProxEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_IO_PROX_ID, uid)).let { }
    suspend fun setJablotronEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_JABLOTRON_ID, uid)).let { }
    suspend fun setIdteckEmulatorId(uid: ByteArray) = requireOk(send(Cmd.SET_IDTECK_ID, uid)).let { }

    // -------------------------------------------------------------- DFU entry

    // Round 5: device settings, antenna/HF config, LED and buttons
    suspend fun wipeAllData() {
        requireOk(send(Cmd.WIPE_FDS))
    }

    suspend fun getAnimationMode(): Int {
        val r = requireOk(send(Cmd.GET_ANIMATION_MODE))
        return if (r.data.isNotEmpty()) r.data[0].toInt() and 0xFF else 0
    }

    suspend fun setAnimationMode(mode: Int) {
        requireOk(send(Cmd.SET_ANIMATION_MODE, byteArrayOf(mode.toByte())))
    }

    suspend fun getButtonPressConfig(button: Int): Int {
        val r = requireOk(send(Cmd.GET_BUTTON_PRESS_CONFIG, byteArrayOf(button.toByte())))
        return if (r.data.isNotEmpty()) r.data[0].toInt() and 0xFF else 0
    }

    suspend fun setButtonPressConfig(button: Int, function: Int) {
        requireOk(send(Cmd.SET_BUTTON_PRESS_CONFIG, byteArrayOf(button.toByte(), function.toByte())))
    }

    suspend fun getLongButtonPressConfig(button: Int): Int {
        val r = requireOk(send(Cmd.GET_LONG_BUTTON_PRESS_CONFIG, byteArrayOf(button.toByte())))
        return if (r.data.isNotEmpty()) r.data[0].toInt() and 0xFF else 0
    }

    suspend fun setLongButtonPressConfig(button: Int, function: Int) {
        requireOk(send(Cmd.SET_LONG_BUTTON_PRESS_CONFIG, byteArrayOf(button.toByte(), function.toByte())))
    }

    suspend fun setBlePairingKey(key: String) {
        require(key.length == 6) { "BLE pairing key must have 6 characters" }
        requireOk(send(Cmd.SET_BLE_PAIRING_KEY, key.toByteArray(Charsets.US_ASCII)))
    }

    suspend fun getBlePairingKey(): String {
        val r = requireOk(send(Cmd.GET_BLE_PAIRING_KEY))
        return String(r.data, Charsets.US_ASCII).trim('\u0000')
    }

    suspend fun deleteAllBleBonds() {
        requireOk(send(Cmd.DELETE_ALL_BLE_BONDS))
    }

    suspend fun getBlePairingEnable(): Boolean {
        val r = requireOk(send(Cmd.GET_BLE_PAIRING_ENABLE))
        return r.data.isNotEmpty() && r.data[0].toInt() != 0
    }

    suspend fun setBlePairingEnable(enabled: Boolean) {
        requireOk(send(Cmd.SET_BLE_PAIRING_ENABLE, byteArrayOf(if (enabled) 1 else 0)))
    }

    suspend fun getHfConfig(): HfConfig {
        val r = requireOk(send(Cmd.HF14A_GET_CONFIG))
        val d = r.data
        if (d.size < 4) throw ChameleonException("Invalid HF config payload")
        return HfConfig(d[0].toInt() and 0xFF, d[1].toInt() and 0xFF, d[2].toInt() and 0xFF, d[3].toInt() and 0xFF)
    }

    suspend fun setHfConfig(config: HfConfig) {
        requireOk(
            send(
                Cmd.HF14A_SET_CONFIG,
                byteArrayOf(config.bcc.toByte(), config.cl2.toByte(), config.cl3.toByte(), config.rats.toByte())
            )
        )
    }

    // -------------------------------------------------------------- Mfkey32 live detection
    suspend fun mf1SetDetectionEnable(enabled: Boolean) {
        requireOk(send(Cmd.MF1_SET_DETECTION_ENABLE, byteArrayOf(if (enabled) 1 else 0)))
    }

    suspend fun mf1GetDetectionCount(): Int {
        val r = requireOk(send(Cmd.MF1_GET_DETECTION_COUNT))
        if (r.data.size < 4) throw ChameleonException("Invalid detection count payload")
        return r.data.toIntBE()
    }

    suspend fun mf1GetDetectionLog(index: Int): List<DetectionLogEntry> {
        val r = requireOk(send(Cmd.MF1_GET_DETECTION_LOG, u32BE(index)))
        val d = r.data
        val out = ArrayList<DetectionLogEntry>()
        var pos = 0
        while (pos + 24 <= d.size) {
            val block = d[pos].toInt() and 0xFF
            val bitfield = d[pos + 1].toInt() and 0xFF
            val uid = d.copyOfRange(pos + 2, pos + 6)
            val nt = d.copyOfRange(pos + 6, pos + 10)
            val nr = d.copyOfRange(pos + 10, pos + 14)
            val ar = d.copyOfRange(pos + 14, pos + 18)
            out.add(
                DetectionLogEntry(
                    block,
                    bitfield and 0x01,
                    (bitfield and 0x02) != 0,
                    uid,
                    nt,
                    nr,
                    ar
                )
            )
            pos += 18
        }
        return out
    }

    // -------------------------------------------------------------- Mifare attacks (acquire)
    suspend fun mf1NestedAcquire(
        blockKnown: Int,
        typeKnown: Int,
        keyKnown: ByteArray,
        blockTarget: Int,
        typeTarget: Int
    ): List<NestedEntry> {
        val payload = byteArrayOf(typeKnown.toByte(), blockKnown.toByte()) + keyKnown +
            byteArrayOf(typeTarget.toByte(), blockTarget.toByte())
        val r = requireOk(send(Cmd.MF1_NESTED_ACQUIRE, payload))
        val out = ArrayList<NestedEntry>()
        var pos = 0
        while (pos + 9 <= r.data.size) {
            val nt = r.data.copyOfRange(pos, pos + 4)
            val ntEnc = r.data.copyOfRange(pos + 4, pos + 8)
            val par = r.data[pos + 8].toInt() and 0xFF
            out.add(NestedEntry(nt, ntEnc, par))
            pos += 9
        }
        return out
    }

    suspend fun mf1DarksideAcquire(
        blockTarget: Int,
        typeTarget: Int,
        firstRecover: Int,
        syncMax: Int
    ): DarksideResult {
        val payload = byteArrayOf(typeTarget.toByte(), blockTarget.toByte(), firstRecover.toByte(), syncMax.toByte())
        val r = requireOk(send(Cmd.MF1_DARKSIDE_ACQUIRE, payload, timeoutMs = syncMax * 10L + 2000))
        if (r.data.isEmpty() || r.data[0].toInt() != 0) {
            return DarksideResult(r.data.firstOrNull()?.toInt() ?: -1, null)
        }
        // B I I Q Q I I => 1 + 4 + 4 + 8 + 8 + 4 + 4 = 33
        if (r.data.size < 33) throw ChameleonException("Invalid darkside payload")
        val uid = r.data.copyOfRange(1, 5)
        val nt1 = r.data.copyOfRange(5, 9)
        val par = r.data.copyOfRange(9, 17).toLongBE()
        val ks1 = r.data.copyOfRange(17, 25).toLongBE()
        val nr = r.data.copyOfRange(25, 29).toIntBE()
        val ar = r.data.copyOfRange(29, 33).toIntBE()
        return DarksideResult(0, DarksideData(uid, nt1, par, ks1, nr, ar))
    }

    suspend fun mf1StaticNestedAcquire(
        blockKnown: Int,
        typeKnown: Int,
        keyKnown: ByteArray,
        blockTarget: Int,
        typeTarget: Int
    ): StaticNestedResult {
        val payload = byteArrayOf(typeKnown.toByte(), blockKnown.toByte()) + keyKnown +
            byteArrayOf(typeTarget.toByte(), blockTarget.toByte())
        val r = requireOk(send(Cmd.MF1_STATIC_NESTED_ACQUIRE, payload))
        if (r.data.size < 4) throw ChameleonException("Invalid static nested payload")
        val uid = r.data.copyOfRange(0, 4)
        val nts = ArrayList<Pair<ByteArray, ByteArray>>()
        var pos = 4
        while (pos + 8 <= r.data.size) {
            nts.add(r.data.copyOfRange(pos, pos + 4) to r.data.copyOfRange(pos + 4, pos + 8))
            pos += 8
        }
        return StaticNestedResult(uid, nts)
    }

    suspend fun mf1HardnestedAcquire(
        slow: Boolean,
        blockKnown: Int,
        typeKnown: Int,
        keyKnown: ByteArray,
        blockTarget: Int,
        typeTarget: Int
    ): ByteArray {
        val payload = byteArrayOf(if (slow) 1 else 0, typeKnown.toByte(), blockKnown.toByte()) + keyKnown +
            byteArrayOf(typeTarget.toByte(), blockTarget.toByte())
        val r = requireOk(send(Cmd.MF1_HARDNESTED_ACQUIRE, payload, timeoutMs = 32000))
        return r.data
    }

    suspend fun mf1EncNestedAcquire(backdoorKey: ByteArray, sectorCount: Int, startingSector: Int): ByteArray {
        val payload = backdoorKey + byteArrayOf(sectorCount.toByte(), startingSector.toByte())
        val r = requireOk(send(Cmd.MF1_ENC_NESTED_ACQUIRE, payload, timeoutMs = 32000))
        return r.data
    }

    // -------------------------------------------------------------- Ultralight C
    suspend fun mf0UlcAuth(key: ByteArray): Boolean {
        require(key.size == 16)
        val r = send(Cmd.MF0_ULC_AUTH, key)
        return r.isOk
    }

    suspend fun mf0UlcRead(key: ByteArray, page: Int, count: Int): ByteArray {
        require(key.size == 16)
        val r = requireOk(send(Cmd.MF0_ULC_READ, key + byteArrayOf(page.toByte(), count.toByte())))
        return r.data
    }

    suspend fun mf0UlcWrite(key: ByteArray, page: Int, pageData: ByteArray) {
        require(key.size == 16 && pageData.size == 4)
        requireOk(send(Cmd.MF0_ULC_WRITE, key + byteArrayOf(page.toByte()) + pageData))
    }

    suspend fun mf0UlcSetKey(oldKey: ByteArray, newKey: ByteArray) {
        require(oldKey.size == 16 && newKey.size == 16)
        requireOk(send(Cmd.MF0_ULC_SET_KEY, oldKey + newKey))
    }

    suspend fun enterDfuMode() = sendNoReply(Cmd.ENTER_BOOTLOADER)
}
