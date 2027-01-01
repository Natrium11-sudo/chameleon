package de.jonte.chameleon.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlin.math.min

/** Reads HF and LF cards through the Chameleon reader. */
class CardReader(private val client: ChameleonClient) {

    suspend fun ensureReaderMode() {
        try {
            if (!client.isReaderMode()) client.setReaderMode(true)
        } catch (e: CommandFailedException) {
            // Older firmware ignores the mode command; continue anyway.
        }
    }

    suspend fun ensureEmulatorMode() {
        try {
            if (client.isReaderMode()) client.setReaderMode(false)
        } catch (e: CommandFailedException) {
        }
    }

    /**
     * Scans an ISO14443-A card and detects its type.
     * Returns null when no card is in the field.
     */
    suspend fun scanHf(): HfScanInfo? {
        ensureReaderMode()
        val card = client.scan14A() ?: return null
        val isClassic = client.isMifareClassicPresent()
        if (isClassic) {
            val type = client.detectMifareClassicType()
            val ev1 = try {
                client.mf1Auth(0x45, MifareUtil.KEY_B, Hex.decode(DefaultKeys.EV1_KEY_17B))
            } catch (e: CommandFailedException) {
                false
            }
            val ntLevel = client.getNtLevel()
            val batch = client.hasCapability(Cmd.MF1_CHECK_KEYS_OF_SECTORS)
            return HfScanInfo(card, type, ev1, ntLevel, keyCheckBatchSupported = batch)
        }

        // Ultralight / NTAG family. Raw commands fail on non-Ultralight cards, so treat errors as empty.
        var version = ByteArray(0)
        var signature = ByteArray(0)
        var type = TagType.UNKNOWN
        version = rawOrEmpty(byteArrayOf(0x60))
        if (version.isNotEmpty()) {
            type = ultralightTypeFromVersion(version)
            if (type == TagType.ULTRALIGHT && version.size == 8) {
                // Unknown version byte; fall through to page probing.
                type = TagType.UNKNOWN
            }
            if (version.size == 8) {
                val sig = rawOrEmpty(byteArrayOf(0x3C, 0x00))
                signature = if (sig.size == 32 && sig.any { it.toInt() != 0 }) sig else ByteArray(0)
            }
        }
        if (type == TagType.UNKNOWN) {
            val resp = rawOrEmpty(byteArrayOf(0x1A, 0x00))
            if (resp.size >= 9 && (resp[0].toInt() and 0xFF) == 0xAF) type = TagType.ULTRALIGHT_C
        }
        if (type == TagType.UNKNOWN) {
            type = probeUltralightType()
        }
        if (type == TagType.UNKNOWN) {
            // ISO 14443-4 cards (DESFire, ISO cards, ...) signal SAK bit 0x20.
            if ((card.sak and 0x20) != 0) {
                return HfScanInfo(card, TagType.HF14A4)
            }
            throw UnsupportedCardException()
        }
        return HfScanInfo(card, type, ultralightVersion = version, ultralightSignature = signature)
    }

    private fun ultralightTypeFromVersion(version: ByteArray): TagType {
        if (version.size < 8) return TagType.UNKNOWN
        return when (version[6].toInt() and 0xFF) {
            0x0B, 0x00 -> TagType.ULTRALIGHT_EV1_20
            0x0E -> TagType.ULTRALIGHT_EV1_41
            0x0F -> TagType.NTAG_213
            0x11 -> TagType.NTAG_215
            0x13 -> TagType.NTAG_216
            else -> TagType.UNKNOWN
        }
    }

    private suspend fun rawOrEmpty(data: ByteArray): ByteArray {
        return try {
            client.send14ARaw(data)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: ChameleonException) {
            ByteArray(0)
        }
    }

    private suspend fun probeUltralightType(): TagType {
        suspend fun readable(page: Int): Boolean {
            val r = rawOrEmpty(byteArrayOf(0x30, page.toByte()))
            return r.size >= 4
        }
        if (!readable(15)) return TagType.UNKNOWN
        if (!readable(230)) return TagType.NTAG_216
        if (!readable(134)) return TagType.NTAG_215
        if (!readable(44)) return TagType.NTAG_213
        if (!readable(40)) return TagType.NTAG_212
        if (!readable(19)) return TagType.NTAG_210
        return TagType.ULTRALIGHT
    }

    /** Keys that are known for every EV1 card (signature sectors 16 and 17). */
    fun ev1Keys(): Map<Int, ByteArray> = mapOf(
        32 to Hex.decode(DefaultKeys.EV1_KEY_16A),
        33 to Hex.decode(DefaultKeys.EV1_KEY_16B),
        34 to Hex.decode(DefaultKeys.EV1_KEY_17A),
        35 to Hex.decode(DefaultKeys.EV1_KEY_17B)
    )

    /** Tries all keys of the given dictionaries and returns sector*2+type -> key. */
    suspend fun findKeysWithDictionary(
        info: HfScanInfo,
        keyBytes: List<ByteArray>,
        onProgress: suspend (KeyRecovery.Progress) -> Unit = {}
    ): Map<Int, ByteArray> {
        val existing = if (info.isEv1) ev1Keys() else emptyMap()
        val recovery = KeyRecovery(client, isBle = false)
        return recovery.recover(info.sectorCount, keyBytes, existing, onProgress).keys
    }

    /** Builds a placeholder card from a scan (without dump). */
    fun cardFromScan(info: HfScanInfo, name: String): SavedCard = SavedCard(
        id = java.util.UUID.randomUUID().toString(),
        name = name,
        tagType = info.tagType,
        uidHex = Hex.encode(info.card.uid),
        sak = info.card.sak,
        atqaHex = Hex.encode(info.card.atqa),
        atsHex = Hex.encode(info.card.ats),
        ultralightVersionHex = Hex.encode(info.ultralightVersion),
        ultralightSignatureHex = Hex.encode(info.ultralightSignature),
        createdAt = System.currentTimeMillis()
    )

    /** Reads the complete dump of a scanned HF card with the given keys. */
    suspend fun readHfDump(
        info: HfScanInfo,
        keys: Map<Int, ByteArray>,
        baseCard: SavedCard = cardFromScan(info, ""),
        onProgress: suspend (Float) -> Unit = {}
    ): SavedCard {
        val allKeys = if (info.isEv1) ev1Keys() + keys else keys
        val blocks: List<String>
        var missing = 0
        if (info.tagType.isMifareClassic) {
            val count = MifareUtil.blockCount(info.tagType, info.isEv1)
            val list = MutableList(count) { "" }
            for (sector in 0 until info.sectorCount) {
                coroutineContext.ensureActive()
                val keyA = allKeys[sector * 2]
                val keyB = allKeys[sector * 2 + 1]
                if (keyA == null && keyB == null) {
                    missing += 2
                    onProgress((sector + 1).toFloat() / info.sectorCount)
                    continue
                }
                val first = MifareUtil.firstBlockOfSector(sector)
                val blockCount = MifareUtil.blockCountOfSector(sector)
                for (b in first until min(first + blockCount, count)) {
                    var data: ByteArray? = null
                    if (keyA != null) {
                        data = tryReadBlock(b, MifareUtil.KEY_A, keyA)
                    }
                    if (data == null && keyB != null) {
                        data = tryReadBlock(b, MifareUtil.KEY_B, keyB)
                    }
                    if (data != null) list[b] = Hex.encode(data)
                }
                onProgress((sector + 1).toFloat() / info.sectorCount)
            }
            blocks = list
        } else if (info.tagType.isUltralight) {
            val pages = info.tagType.blockCount
            val list = MutableList(pages) { "" }
            var any = false
            for (page in 0 until pages) {
                coroutineContext.ensureActive()
                val r = rawOrEmpty(byteArrayOf(0x30, page.toByte()))
                if (r.size >= 4) {
                    list[page] = Hex.encode(r.copyOfRange(0, 4))
                    any = true
                }
                onProgress((page + 1).toFloat() / pages)
            }
            if (!any) throw CardReadException()
            blocks = list
        } else {
            blocks = emptyList()
        }
        val foundKeys = allKeys.map { (slot, key) -> FoundKey.fromSlotIndex(slot, key) }.sortedWith(compareBy({ it.sector }, { it.keyType }))
        return baseCard.copy(blocks = blocks, keys = foundKeys)
    }

    private suspend fun tryReadBlock(block: Int, keyType: Int, key: ByteArray): ByteArray? {
        return try {
            client.mf1ReadBlock(block, keyType, key)
        } catch (e: CommandFailedException) {
            null
        }
    }

    // -------------------------------------------------------------------- LF

    /** Scans LF cards (EM410X, HID Prox, Viking, Jablotron, PAC, ioProx). */
    suspend fun scanLf(): SavedCard? {
        ensureReaderMode()
        val em = client.scanLfCommand(Cmd.EM410X_SCAN)
        if (em != null) return lfCardFromEm410x(em)
        client.scanLfCommand(Cmd.HID_PROX_SCAN)?.let { data ->
            if (data.size >= 13) return lfCard(TagType.HID_PROX, data.copyOfRange(0, 13))
        }
        client.scanLfCommand(Cmd.VIKING_SCAN)?.let { data ->
            if (data.size >= 4) return lfCard(TagType.VIKING, data.copyOfRange(0, 4))
        }
        client.scanLfCommand(Cmd.JABLOTRON_SCAN)?.let { data ->
            if (data.size >= 5) return lfCard(TagType.JABLOTRON, data.copyOfRange(0, 5))
        }
        client.scanLfCommand(Cmd.PAC_SCAN)?.let { data ->
            if (data.size >= 8) return lfCard(TagType.PAC, data.copyOfRange(0, 8))
        }
        client.scanLfCommand(Cmd.IO_PROX_SCAN)?.let { data ->
            if (data.size >= 4) return lfCard(TagType.IO_PROX, data.copyOfRange(0, min(16, data.size)))
        }
        return null
    }

    private fun lfCard(type: TagType, uid: ByteArray): SavedCard = SavedCard(
        id = java.util.UUID.randomUUID().toString(),
        name = "",
        tagType = type,
        uidHex = Hex.encode(uid),
        createdAt = System.currentTimeMillis()
    )

    private fun lfCardFromEm410x(data: ByteArray): SavedCard {
        if (data.size == 5 || data.size == 13) {
            val type = if (data.size == 13) TagType.EM410X_ELECTRA else TagType.EM410X
            return lfCard(type, data)
        }
        if (data.size >= 2) {
            val type = TagType.fromId(data.toU16BE(0))
            if (type.isEm410x) {
                val uidLen = if (type == TagType.EM410X_ELECTRA) 13 else 5
                if (data.size >= uidLen + 2) {
                    return lfCard(type, data.copyOfRange(2, 2 + uidLen))
                }
            }
        }
        return lfCard(TagType.EM410X, data.copyOfRange(0, min(5, data.size)))
    }
}

class UnsupportedCardException : ChameleonException("Unsupported card")
class CardReadException : ChameleonException("Card read failed")
