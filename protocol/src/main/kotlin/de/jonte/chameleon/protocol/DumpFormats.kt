package de.jonte.chameleon.protocol

import java.io.ByteArrayOutputStream

/** Pure helpers for importing and exporting card dumps. */
object DumpFormats {

    /** Serializes a saved card to raw bytes (one block/page after another). */
    fun toBin(card: SavedCard): ByteArray {
        val out = ByteArrayOutputStream()
        for (b in card.blocks) {
            val bytes = if (b.isEmpty()) ByteArray(card.tagType.blockSize) else Hex.decode(b)
            out.write(bytes)
        }
        return out.toByteArray()
    }

    /** Parses raw bytes into block hex strings. */
    fun fromBin(bytes: ByteArray, blockSize: Int): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < bytes.size) {
            val end = (i + blockSize).coerceAtMost(bytes.size)
            val chunk = bytes.copyOfRange(i, end)
            val padded = if (chunk.size < blockSize) chunk + ByteArray(blockSize - chunk.size) else chunk
            out.add(Hex.encode(padded))
            i += blockSize
        }
        return out
    }

    /** MIFARE Classic Tool style text dump. */
    fun toMct(card: SavedCard): String {
        val sb = StringBuilder()
        sb.append("+Created with Chameleon\n")
        sb.append("+Sector: 0\n")
        var sector = 0
        var blockIndex = 0
        val blocksPerSector = if (card.tagType.isMifareClassic) {
            if (blockIndex < 128) 4 else 16
        } else 1
        // Simple flat export: one 32-hex-char line per block.
        for (b in card.blocks) {
            val hex = if (b.isEmpty()) "0".repeat(card.tagType.blockSize * 2) else b.padEnd(card.tagType.blockSize * 2, '0')
            sb.append(hex).append('\n')
            blockIndex++
        }
        sb.append("+Sector: end\n")
        return sb.toString()
    }

    /** Parses an MCT-like dump: every line with exactly blockSize*2 hex chars becomes one block. */
    fun fromMct(text: String, blockSize: Int): List<String> {
        val out = mutableListOf<String>()
        for (line in text.lineSequence()) {
            val t = line.trim()
            if (t.length == blockSize * 2 && t.all { it in "0123456789abcdefABCDEF" }) {
                out.add(t.uppercase())
            }
        }
        return out
    }

    /** Flipper Zero .nfc text export. */
    fun toNfc(card: SavedCard): String {
        val sb = StringBuilder()
        sb.append("Filetype: Flipper NFC device\n")
        sb.append("Version: 2\n")
        sb.append("Device type: ").append(if (card.tagType.isMifareClassic) "Mifare Classic" else "Mifare Ultralight").append('\n')
        sb.append("UID: ").append(card.uidHex.chunked(2).joinToString(" ")).append('\n')
        sb.append("ATQA: ").append(card.atqaHex.chunked(2).joinToString(" ").ifEmpty { "00 04" }).append('\n')
        sb.append("SAK: ").append("%02X".format(card.sak)).append('\n')
        sb.append("Mifare Classic type: ").append(card.tagType.name).append('\n')
        sb.append("Data format version: 1\n")
        var block = 0
        for (b in card.blocks) {
            val hex = if (b.isEmpty()) "0".repeat(card.tagType.blockSize * 2) else b.padEnd(card.tagType.blockSize * 2, '0')
            sb.append("Block ").append(block).append(": ").append(hex.chunked(2).joinToString(" ")).append('\n')
            block++
        }
        if (card.keys.isNotEmpty()) {
            sb.append("Keys:\n")
            for (k in card.keys) {
                sb.append("  Sector ").append(k.sector).append(" Key ").append(k.keyType).append(": ").append(k.keyHex).append('\n')
            }
        }
        return sb.toString()
    }

    /** Parses a Flipper .nfc text file into a SavedCard (best effort). */
    fun fromNfc(text: String): SavedCard? {
        return try {
            val uid = Regex("UID:\\s*([0-9A-Fa-f ]+)").find(text)?.groupValues?.get(1)?.replace(" ", "") ?: ""
            val atqa = Regex("ATQA:\\s*([0-9A-Fa-f ]+)").find(text)?.groupValues?.get(1)?.replace(" ", "") ?: ""
            val sak = Regex("SAK:\\s*([0-9A-Fa-f]{2})").find(text)?.groupValues?.get(1)?.toInt(16) ?: 0
            val blocks = Regex("Block\\s+\\d+:\\s*([0-9A-Fa-f ]+)").findAll(text).map { it.groupValues[1].replace(" ", "") }.toList()
            val deviceType = Regex("Device type:\\s*(.+)").find(text)?.groupValues?.get(1)?.trim()
            val classicType = Regex("Mifare Classic type:\\s*(.+)").find(text)?.groupValues?.get(1)?.trim()
            var tagType = if (classicType != null) TagType.fromAny(classicType) else TagType.UNKNOWN
            if (tagType == TagType.UNKNOWN) {
                tagType = CardTypeDetector.detect(
                    uidHex = uid,
                    atqaHex = atqa,
                    sak = sak,
                    blocks = blocks,
                    deviceType = deviceType,
                    classicType = classicType
                )
            }
            if (tagType == TagType.UNKNOWN) {
                tagType = if (blocks.size > 64) TagType.MIFARE_4K else if (blocks.isNotEmpty() && blocks.first().length <= 8) TagType.ULTRALIGHT else TagType.MIFARE_1K
            }
            SavedCard(
                id = java.util.UUID.randomUUID().toString(),
                name = "NFC import",
                tagType = tagType,
                uidHex = uid,
                sak = sak,
                atqaHex = atqa,
                blocks = blocks,
                createdAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        }
    }
}
