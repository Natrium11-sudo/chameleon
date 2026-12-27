package de.jonte.chameleon

import de.jonte.chameleon.data.SlotColors
import de.jonte.chameleon.device.ConnectException
import de.jonte.chameleon.device.ConnectionError
import de.jonte.chameleon.device.DevicePlatform
import de.jonte.chameleon.device.DeviceTarget
import de.jonte.chameleon.device.LinkType
import de.jonte.chameleon.device.ScanError
import de.jonte.chameleon.protocol.Cmd
import de.jonte.chameleon.protocol.FakeDfuTransport
import de.jonte.chameleon.protocol.FakeTransport
import de.jonte.chameleon.protocol.FrameCodec
import de.jonte.chameleon.protocol.FrameParser
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.Response
import de.jonte.chameleon.protocol.TagType
import de.jonte.chameleon.protocol.Transport
import de.jonte.chameleon.protocol.u16BE

/** Device-side simulator for ViewModel tests with a fake transport. */
class FakeDeviceSim(
    var readerMode: Boolean = true,
    var keyA: String = "FFFFFFFFFFFF",
    var keyB: String = "FFFFFFFFFFFF",
    var cardPresent: Boolean = true,
    var batchKeys: Boolean = true,
    var cardBlockCount: Int = 64,
    var lfUid: ByteArray? = null
) {
    private val parser = FrameParser()
    val uid = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte())
    val blocks = Array(256) { i -> ByteArray(16) { j -> ((i * 16 + j) and 0xFF).toByte() } }
    val emuBlocks = mutableMapOf<Int, ByteArray>()
    val slotTypes = Array<TagType>(8) { TagType.UNKNOWN }
    val lfTypes = Array<TagType>(8) { TagType.UNKNOWN }
    val slotNames = Array(8) { arrayOf("", "") }
    val enabled = Array(8) { booleanArrayOf(true, true) }
    var activeSlot = 0
    val calls = mutableListOf<Pair<Int, ByteArray>>()

    private fun trailer(sector: Int): Int = if (sector < 32) sector * 4 + 3 else 128 + (sector - 32) * 16 + 15

    private fun keyFor(block: Int, keyType: Int): ByteArray? {
        val hex = if (keyType == 0x60) keyA else keyB
        val k = Hex.decode(hex)
        return k + k
    }

    val transport: FakeTransport = FakeTransport(handler = { bytes -> handleBytes(bytes) })

    fun handleBytes(bytes: ByteArray): ByteArray? {
        val frame = parser.feed(bytes).firstOrNull() ?: return null
        calls.add(frame.command to frame.data)
        val resp = handle(frame.command, frame.data)
        return FrameCodec.encode(resp.command, resp.status, resp.data)
    }

    private fun ok(cmd: Int, data: ByteArray = ByteArray(0)) = Response(cmd, 0, data)

    private fun handle(cmd: Int, data: ByteArray): Response {
        return when (cmd) {
            Cmd.GET_APP_VERSION -> ok(cmd, byteArrayOf(1, 44))
            Cmd.GET_DEVICE_TYPE -> ok(cmd, byteArrayOf(0))
            Cmd.GET_DEVICE_CHIP_ID -> ok(cmd, byteArrayOf(0x12, 0x34, 0x56, 0x78))
            Cmd.GET_DEVICE_BLE_ADDRESS -> ok(cmd, byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte()))
            Cmd.GET_DEVICE_CAPABILITIES -> {
                val caps = ArrayList<Int>()
                caps.add(Cmd.GET_BATTERY_CHARGE_EX)
                if (batchKeys) caps.add(Cmd.MF1_CHECK_KEYS_OF_SECTORS)
                ok(cmd, caps.fold(ByteArray(0)) { acc, c -> acc + u16BE(c) })
            }
            Cmd.GET_BATTERY_CHARGE_EX -> ok(cmd, byteArrayOf(0x10, 0x2C, 87, 3))
            Cmd.GET_BATTERY_CHARGE -> ok(cmd, byteArrayOf(0x10, 0x2C, 87))
            Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(if (readerMode) 1 else 0))
            Cmd.CHANGE_DEVICE_MODE -> {
                readerMode = data.isNotEmpty() && data[0].toInt() == 1
                ok(cmd)
            }
            Cmd.GET_SLOT_INFO -> {
                val out = ByteArray(32)
                for (i in 0 until 8) {
                    System.arraycopy(u16BE(slotTypes[i].id), 0, out, i * 4, 2)
                    System.arraycopy(u16BE(lfTypes[i].id), 0, out, i * 4 + 2, 2)
                }
                ok(cmd, out)
            }
            Cmd.GET_ENABLED_SLOTS -> {
                val out = ByteArray(16)
                for (i in 0 until 8) {
                    out[i * 2] = if (enabled[i][0]) 1 else 0
                    out[i * 2 + 1] = if (enabled[i][1]) 1 else 0
                }
                ok(cmd, out)
            }
            Cmd.GET_ALL_SLOT_NICKS -> {
                val out = java.io.ByteArrayOutputStream()
                for (i in 0 until 8) {
                    for (f in 0 until 2) {
                        val b = slotNames[i][f].toByteArray()
                        out.write(b.size)
                        out.write(b)
                    }
                }
                ok(cmd, out.toByteArray())
            }
            Cmd.GET_ACTIVE_SLOT -> ok(cmd, byteArrayOf(activeSlot.toByte()))
            Cmd.SET_ACTIVE_SLOT -> {
                activeSlot = data[0].toInt() and 0xFF
                ok(cmd)
            }
            Cmd.SET_SLOT_TAG_TYPE -> {
                val slot = data[0].toInt() and 0xFF
                val type = TagType.fromId(((data[1].toInt() and 0xFF) shl 8) or (data[2].toInt() and 0xFF))
                if (data[1].toInt() == 2) {
                    // HF/LF decided by whether the type is an LF type
                    if (type.isLf) lfTypes[slot] = type else slotTypes[slot] = type
                } else if (type.isLf) lfTypes[slot] = type else slotTypes[slot] = type
                ok(cmd)
            }
            Cmd.SET_SLOT_ENABLE -> {
                val slot = data[0].toInt() and 0xFF
                val freq = data[1].toInt() and 0xFF
                val on = data[2].toInt() != 0
                if (freq == 2) enabled[slot][0] = on else if (freq == 1) enabled[slot][1] = on
                ok(cmd)
            }
            Cmd.SET_SLOT_TAG_NICK -> {
                val slot = data[0].toInt() and 0xFF
                val freq = data[1].toInt() and 0xFF
                slotNames[slot][if (freq == 2) 0 else 1] = String(data, 2, data.size - 2)
                ok(cmd)
            }
            Cmd.DELETE_SLOT_INFO -> {
                val slot = data[0].toInt() and 0xFF
                slotTypes[slot] = TagType.UNKNOWN
                lfTypes[slot] = TagType.UNKNOWN
                ok(cmd)
            }
            Cmd.DELETE_SLOT_TAG_NICK -> {
                val slot = data[0].toInt() and 0xFF
                val freq = data[1].toInt() and 0xFF
                slotNames[slot][if (freq == 2) 0 else 1] = ""
                ok(cmd)
            }
            Cmd.SAVE_SLOT_NICKS -> ok(cmd)
            Cmd.HF14A_SCAN -> if (cardPresent) ok(cmd, byteArrayOf(4) + uid + byteArrayOf(0x04, 0x00, 0x08, 0)) else ok(cmd)
            Cmd.MF1_IS_SUPPORTED -> if (cardPresent) ok(cmd) else Response(cmd, 1, ByteArray(0))
            Cmd.MF1_GET_NT_LEVEL -> ok(cmd, byteArrayOf(1))
            Cmd.MF1_CHECK_KEY -> {
                val keyType = data[0].toInt() and 0xFF
                val block = data[1].toInt() and 0xFF
                val key = data.copyOfRange(2, 8)
                val known = if (block < 0x45) keyFor(block, keyType) else null
                val hit = known != null && (known.copyOfRange(0, 6).contentEquals(key) || known.copyOfRange(6, 12).contentEquals(key))
                Response(cmd, if (hit) 0 else 1, ByteArray(0))
            }
            Cmd.MF1_READ_BLOCK -> {
                val keyType = data[0].toInt() and 0xFF
                val block = data[1].toInt() and 0xFF
                val key = data.copyOfRange(2, 8)
                val known = keyFor(block, keyType) ?: return Response(cmd, 1, ByteArray(0))
                if (block < cardBlockCount && (known.copyOfRange(0, 6).contentEquals(key) || known.copyOfRange(6, 12).contentEquals(key))) {
                    ok(cmd, blocks[block])
                } else Response(cmd, 1, ByteArray(0))
            }
            Cmd.MF1_WRITE_BLOCK -> {
                val block = data[1].toInt() and 0xFF
                blocks[block] = data.copyOfRange(8, 24)
                ok(cmd)
            }
            Cmd.MF1_CHECK_KEYS_ON_BLOCK -> {
                val block = data[0].toInt() and 0xFF
                val keyType = data[1].toInt() and 0xFF
                val n = data[2].toInt() and 0xFF
                val known = keyFor(block, keyType)!!
                for (i in 0 until n) {
                    val k = data.copyOfRange(3 + i * 6, 9 + i * 6)
                    if (known.copyOfRange(0, 6).contentEquals(k) || known.copyOfRange(6, 12).contentEquals(k)) return ok(cmd, byteArrayOf(0) + k)
                }
                Response(cmd, 1, ByteArray(0))
            }
            Cmd.MF1_CHECK_KEYS_OF_SECTORS -> {
                val mask = data.copyOfRange(0, 10)
                val n = (data.size - 10) / 6
                val keys = (0 until n).map { data.copyOfRange(10 + it * 6, 16 + it * 6) }
                val out = ByteArray(490)
                for (index in 0 until 80) {
                    if ((mask[index / 8].toInt() and (0x80 shr (index % 8))) != 0) continue
                    val sector = index / 2
                    val keyType = if (index % 2 == 0) 0x60 else 0x61
                    val tr = trailer(sector)
                    if (tr >= cardBlockCount) continue
                    val known = keyFor(tr, keyType)!!
                    val hit = keys.firstOrNull { known.copyOfRange(0, 6).contentEquals(it) || known.copyOfRange(6, 12).contentEquals(it) }
                    if (hit != null) {
                        out[index / 8] = (out[index / 8].toInt() or (0x80 shr (index % 8))).toByte()
                        System.arraycopy(hit, 0, out, 10 + index * 6, 6)
                    }
                }
                ok(cmd, out)
            }
            Cmd.HF14A_RAW -> {
                val body = data.copyOfRange(5, data.size)
                when (body[0].toInt() and 0xFF) {
                    0x60 -> {
                        val block = body[1].toInt() and 0xFF
                        if (block < cardBlockCount) ok(cmd, byteArrayOf(0x11, 0x22, 0x33, 0x44)) else ok(cmd)
                    }
                    0x30 -> {
                        val page = body[1].toInt() and 0xFF
                        if (page < 16) ok(cmd, blocks[page].copyOfRange(0, 4)) else ok(cmd)
                    }
                    else -> ok(cmd)
                }
            }
            Cmd.MF1_LOAD_BLOCK_DATA -> {
                val start = data[0].toInt() and 0xFF
                val payload = data.copyOfRange(1, data.size)
                for (i in 0 until payload.size / 16) emuBlocks[start + i] = payload.copyOfRange(i * 16, i * 16 + 16)
                ok(cmd)
            }
            Cmd.EM410X_SCAN -> if (lfUid != null) ok(cmd, lfUid!!) else ok(cmd)
            Cmd.LF_T55XX_WRITE -> ok(cmd)
            Cmd.LF_T55XX_WRITE_FEATURES -> ok(cmd, byteArrayOf(1))
            Cmd.LF_SNIFF -> ok(cmd, ByteArray(64) { (it * 7).toByte() })
            Cmd.ADC_GENERIC_READ -> ok(cmd, ByteArray(32) { (it * 3).toByte() })
            Cmd.HF14A_SNIFF -> ok(cmd, ByteArray(8) { (it * 5).toByte() })
            Cmd.HID_PROX_SCAN, Cmd.VIKING_SCAN, Cmd.JABLOTRON_SCAN, Cmd.PAC_SCAN, Cmd.IO_PROX_SCAN -> ok(cmd)
            Cmd.MF1_SET_ANTI_COLLISION, Cmd.SET_SLOT_DATA_DEFAULT, Cmd.SET_EM410X_ID -> ok(cmd)
            else -> Response(cmd, 0x40, ByteArray(0))
        }
    }

    fun transport(): FakeTransport = transport
}

class FakePlatform(
    private val sim: FakeDeviceSim,
    private val dfuTransportFactory: (() -> Transport)? = null
) : DevicePlatform {
    var connectedDfu: FakeDfuTransport? = null

    override fun listUsbDevices(): List<DeviceTarget> = listOf(
        DeviceTarget("usb-1", "ChameleonUltra", LinkType.USB, model = de.jonte.chameleon.protocol.DeviceModel.ULTRA)
    )

    override fun startBleScan(onFound: (DeviceTarget) -> Unit, onError: (ScanError) -> Unit) {}

    override fun stopBleScan() {}

    override suspend fun openTransport(target: DeviceTarget): Transport {
        if (target.dfu) {
            return dfuTransportFactory?.invoke() ?: throw ConnectException(ConnectionError.BLE_CONNECT_FAILED)
        }
        return sim.transport()
    }
}

class InMemorySlotColors : SlotColors {
    private val map = mutableMapOf<Int, Int>()
    override fun get(slot: Int): Int? = map[slot]
    override fun set(slot: Int, color: Int) {
        map[slot] = color
    }
    override fun clear(slot: Int) {
        map.remove(slot)
    }
}

fun testErrors(): ErrorText = ErrorText { error -> "ERR:" + (error.message ?: error.javaClass.simpleName) }

fun FakeDeviceSim.bleTarget(): DeviceTarget =
    DeviceTarget("AA:BB:CC:DD:EE:FF", "ChameleonUltra", LinkType.BLE, model = de.jonte.chameleon.protocol.DeviceModel.ULTRA)
