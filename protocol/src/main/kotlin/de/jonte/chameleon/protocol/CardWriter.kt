package de.jonte.chameleon.protocol

import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import kotlin.coroutines.coroutineContext

data class CardWriteResult(val written: Int, val failed: List<Int>)

/** Writes library cards to a slot (emulation) or to a physical card (reader). */
class CardWriter(private val client: ChameleonClient, private val reader: CardReader) {

    /** Writes [card] into emulator [slot]. The slot is enabled and becomes active. */
    suspend fun writeToSlot(
        slot: Int,
        card: SavedCard,
        onProgress: suspend (Float) -> Unit = {}
    ) {
        val hf = card.tagType.isHf
        val freq = if (hf) Frequency.HF else Frequency.LF
        reader.ensureEmulatorMode()
        client.enableSlot(slot, freq, true)
        client.setActiveSlot(slot)

        if (hf) {
            when {
                card.tagType.isMifareClassic -> writeClassicSlot(slot, card, onProgress)
                card.tagType.isUltralight -> writeUltralightSlot(slot, card, onProgress)
                card.tagType == TagType.HF14A4 -> {
                    client.setSlotType(slot, card.tagType)
                    client.setSlotDefaultData(slot, card.tagType)
                    client.setEmuAntiCollision(card.hfCardData())
                }
                else -> throw UnsupportedCardException()
            }
        } else {
            writeLfSlot(slot, card)
        }

        if (card.name.isNotBlank()) {
            client.setSlotName(slot, freq, card.name)
        }
        client.saveSlotNicks()
        onProgress(1f)
    }

    private suspend fun writeClassicSlot(slot: Int, card: SavedCard, onProgress: suspend (Float) -> Unit) {
        val targetType = if (card.tagType == TagType.MIFARE_1K && card.blocks.size > 64) TagType.MIFARE_2K else card.tagType
        val blockCount = MifareUtil.blockCount(targetType)
        client.setSlotType(slot, targetType)
        client.setSlotDefaultData(slot, targetType)
        client.setEmuAntiCollision(card.hfCardData())

        var lastSend = 0
        val chunk = ByteArrayOutputStream()
        suspend fun flush() {
            if (chunk.size() > 0) {
                client.setClassicEmulatorBlocks(lastSend, chunk.toByteArray())
                chunk.reset()
            }
        }
        for (block in 0 until blockCount) {
            coroutineContext.ensureActive()
            val entry = card.blocks.getOrNull(block) ?: ""
            if (entry.isEmpty() || chunk.size() >= 128) {
                flush()
                lastSend = block
            }
            if (entry.length == 32) {
                chunk.write(Hex.decode(entry))
            }
            onProgress((block + 1).toFloat() / blockCount)
        }
        flush()
    }

    private suspend fun writeUltralightSlot(slot: Int, card: SavedCard, onProgress: suspend (Float) -> Unit) {
        client.setSlotType(slot, card.tagType)
        client.setSlotDefaultData(slot, card.tagType)
        client.setEmuAntiCollision(card.hfCardData())
        val pages = card.tagType.blockCount
        for (page in 0 until pages) {
            coroutineContext.ensureActive()
            val entry = card.blocks.getOrNull(page) ?: ""
            if (entry.length == 8) {
                client.setUltralightEmulatorPages(page, Hex.decode(entry))
            }
            onProgress((page + 1).toFloat() / pages)
        }
        if (card.ultralightVersionHex.length == 16) {
            safe { client.setUltralightEmulatorVersion(Hex.decode(card.ultralightVersionHex)) }
        }
        if (card.ultralightSignatureHex.length == 64) {
            safe { client.setUltralightEmulatorSignature(Hex.decode(card.ultralightSignatureHex)) }
        }
        card.ultralightCounters.forEachIndexed { index, value ->
            safe { client.setUltralightEmulatorCounter(index, value) }
        }
        safe { client.resetUltralightAuthCount() }
    }

    private suspend fun writeLfSlot(slot: Int, card: SavedCard) {
        val uid = Hex.decode(card.uidHex)
        val slotType = when (card.tagType) {
            TagType.EM410X_ELECTRA -> TagType.EM410X_ELECTRA
            TagType.EM410X, TagType.EM410X_16, TagType.EM410X_32, TagType.EM410X_64 -> TagType.EM410X
            else -> card.tagType
        }
        if (!slotType.isLf) throw UnsupportedCardException()
        client.setSlotType(slot, slotType)
        client.setSlotDefaultData(slot, slotType)
        when (slotType) {
            TagType.EM410X, TagType.EM410X_ELECTRA -> client.setEm410xEmulatorId(uid)
            TagType.HID_PROX -> client.setHidProxEmulatorId(uid)
            TagType.VIKING -> client.setVikingEmulatorId(uid)
            TagType.JABLOTRON -> client.setJablotronEmulatorId(uid)
            TagType.PAC -> client.setPacEmulatorId(uid)
            TagType.IO_PROX -> client.setIoProxEmulatorId(uid)
            TagType.IDTECK -> client.setIdteckEmulatorId(uid)
            else -> throw UnsupportedCardException()
        }
    }

    suspend fun writeUidOnly(
        card: SavedCard,
        magicType: String,
        onProgress: suspend (Float) -> Unit = {}
    ): CardWriteResult {
        reader.ensureReaderMode()
        client.scan14A() ?: throw CardReadException()
        val entry = card.blocks.getOrNull(0) ?: ""
        if (entry.length != 32) throw CardReadException()
        val data = Hex.decode(entry)
        val keyHex = card.keys.firstOrNull()?.keyHex ?: "FFFFFFFFFFFF"
        val key = Hex.decode(keyHex)
        var ok = false
        ok = safeFalse { client.mf1WriteBlock(0, MifareUtil.KEY_A, key, data) } ||
            safeFalse { client.mf1WriteBlock(0, MifareUtil.KEY_B, key, data) }
        onProgress(1f)
        return if (ok) CardWriteResult(1, emptyList()) else CardWriteResult(0, listOf(0))
    }

    suspend fun writeToCard(
        card: SavedCard,
        onProgress: suspend (Float) -> Unit = {}
    ): CardWriteResult {
        if (!card.tagType.isHf) throw UnsupportedCardException()
        when {
            card.tagType.isMifareClassic -> return writeClassicCard(card, onProgress)
            card.tagType.isUltralight -> return writeUltralightCard(card, onProgress)
            else -> throw UnsupportedCardException()
        }
    }

    private suspend fun writeClassicCard(card: SavedCard, onProgress: suspend (Float) -> Unit): CardWriteResult {
        reader.ensureReaderMode()
        client.scan14A() ?: throw CardReadException()
        val type = if (card.tagType.isMifareClassic) card.tagType else client.detectMifareClassicType()
        val isEv1 = card.blocks.size > 64 && type == TagType.MIFARE_1K
        val sectors = MifareUtil.sectorCount(type, isEv1)
        val blockCount = MifareUtil.blockCount(type, isEv1)
        val keyMap = HashMap<Int, ByteArray>()
        for (k in card.keys) {
            Hex.decodeOrNull(k.keyHex)?.let { keyMap[k.sector * 2 + if (k.keyType == 'A') 0 else 1] = it }
        }
        var written = 0
        val failed = ArrayList<Int>()
        for (block in 1 until blockCount) {
            coroutineContext.ensureActive()
            val entry = card.blocks.getOrNull(block) ?: ""
            if (entry.length != 32) continue
            val sector = MifareUtil.sectorOfBlock(block)
            val keyA = keyMap[sector * 2]
            val keyB = keyMap[sector * 2 + 1]
            if (keyA == null && keyB == null) {
                failed.add(block)
                continue
            }
            val data = Hex.decode(entry)
            var ok = false
            if (keyA != null) ok = safeFalse { client.mf1WriteBlock(block, MifareUtil.KEY_A, keyA, data) }
            if (!ok && keyB != null) ok = safeFalse { client.mf1WriteBlock(block, MifareUtil.KEY_B, keyB, data) }
            if (ok) written++ else failed.add(block)
            onProgress((block + 1).toFloat() / blockCount)
        }
        return CardWriteResult(written, failed)
    }

    private suspend fun writeUltralightCard(card: SavedCard, onProgress: suspend (Float) -> Unit): CardWriteResult {
        reader.ensureReaderMode()
        client.scan14A() ?: throw CardReadException()
        val pages = card.tagType.blockCount
        var written = 0
        val failed = ArrayList<Int>()
        for (page in 1 until pages) {
            coroutineContext.ensureActive()
            val entry = card.blocks.getOrNull(page) ?: ""
            if (entry.length != 8) continue
            val data = Hex.decode(entry)
            val ok = safeFalse {
                val resp = client.send14ARaw(
                    byteArrayOf(0xA2.toByte(), page.toByte(), *data),
                    checkResponseCrc = false
                )
                resp.isNotEmpty() && (resp[0].toInt() and 0xFF) == 0x0A
            }
            if (ok) written++ else failed.add(page)
            onProgress((page + 1).toFloat() / pages)
        }
        return CardWriteResult(written, failed)
    }

    private suspend inline fun safe(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: ChameleonException) {
        }
    }

    private suspend inline fun safeFalse(block: suspend () -> Boolean): Boolean {
        return try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: ChameleonException) {
            false
        }
    }
}
