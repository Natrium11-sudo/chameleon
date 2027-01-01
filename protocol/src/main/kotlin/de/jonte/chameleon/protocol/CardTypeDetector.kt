package de.jonte.chameleon.protocol

/**
 * Best-effort detection of a [TagType] from imported or stored card data.
 *
 * Never changes UID, blocks, keys or other fields; only returns a type.
 * Returns [TagType.UNKNOWN] when nothing can be determined safely.
 */
object CardTypeDetector {

    fun detect(
        uidHex: String = "",
        atqaHex: String = "",
        sak: Int = 0,
        blocks: List<String> = emptyList(),
        keys: List<FoundKey> = emptyList(),
        blockSize: Int? = null,
        deviceType: String? = null,
        classicType: String? = null
    ): TagType {
        // Explicit type hints from .nfc files take priority.
        classicType?.let { t ->
            val parsed = TagType.fromAny(t)
            if (parsed != TagType.UNKNOWN) return parsed
        }
        deviceType?.let { t ->
            val parsed = parseDeviceType(t, uidHex, blocks, blockSize)
            if (parsed != TagType.UNKNOWN) return parsed
        }

        val uid = uidHex.replace(" ", "").replace(":", "").uppercase()
        val uidBytes = uid.length / 2

        // LF cards: UID present, no HF markers.
        val hasHfMarkers = atqaHex.isNotBlank() || sak != 0 || blocks.any { it.length >= 16 }
        if (!hasHfMarkers && uid.isNotEmpty()) {
            return when (uidBytes) {
                2 -> TagType.EM410X_16
                4 -> TagType.EM410X_32
                5 -> TagType.EM410X_64
                else -> if (uidBytes in 1..16) TagType.EM410X else TagType.UNKNOWN
            }
        }

        // Keys present -> Mifare Classic.
        if (keys.isNotEmpty()) {
            return classicByBlockCount(blocks, blockSize) ?: TagType.MIFARE_1K
        }

        // Blocks present -> detect by block size and count.
        if (blocks.isNotEmpty()) {
            val bs = blockSize ?: inferBlockSize(blocks)
            if (bs == 4) {
                return ultralightByBlockCount(blocks.size)
            }
            if (bs == 16) {
                return classicByBlockCount(blocks, 16) ?: TagType.MIFARE_1K
            }
        }

        // ATQA / SAK markers for HF cards.
        if (atqaHex.isNotBlank() || sak != 0) {
            val atqa = atqaHex.replace(" ", "").uppercase()
            if (sak == 0x20) return TagType.HF14A4
            if (atqa == "0044" || sak == 0x00) return TagType.ULTRALIGHT
            // Default to Mifare Classic 1K for classic-looking markers.
            return TagType.MIFARE_1K
        }

        return TagType.UNKNOWN
    }

    private fun inferBlockSize(blocks: List<String>): Int {
        val first = blocks.firstOrNull { it.isNotBlank() } ?: return 16
        val len = first.length
        return when {
            len <= 8 -> 4
            len >= 32 -> 16
            else -> 16
        }
    }

    private fun classicByBlockCount(blocks: List<String>, bs: Int?): TagType? {
        val count = blocks.size
        if (count == 0) return null
        return when (count) {
            in 1..20 -> TagType.MIFARE_MINI
            in 21..64 -> TagType.MIFARE_1K
            in 65..72 -> TagType.MIFARE_1K
            in 73..128 -> TagType.MIFARE_2K
            in 129..256 -> TagType.MIFARE_4K
            else -> TagType.MIFARE_4K
        }
    }

    private fun ultralightByBlockCount(count: Int): TagType {
        return when (count) {
            in 1..16 -> TagType.ULTRALIGHT
            20 -> TagType.ULTRALIGHT
            41 -> TagType.ULTRALIGHT_EV1_41
            45 -> TagType.NTAG_213
            48 -> TagType.ULTRALIGHT_C
            135 -> TagType.NTAG_215
            231 -> TagType.NTAG_216
            else -> if (count <= 48) TagType.ULTRALIGHT else TagType.NTAG_216
        }
    }

    private fun parseDeviceType(
        deviceType: String,
        uidHex: String,
        blocks: List<String>,
        blockSize: Int?
    ): TagType {
        val t = deviceType.lowercase()
        // LF device types.
        if (t.contains("em410") || t.contains("em4100") || t.contains("em4200")) {
            val uid = uidHex.replace(" ", "")
            val uidBytes = uid.length / 2
            return when (uidBytes) {
                2 -> TagType.EM410X_16
                4 -> TagType.EM410X_32
                5 -> TagType.EM410X_64
                else -> TagType.EM410X
            }
        }
        if (t.contains("hid prox") || t.contains("hidprox")) return TagType.HID_PROX
        if (t.contains("viking")) return TagType.VIKING
        if (t.contains("jablotron")) return TagType.JABLOTRON
        if (t.contains("pac")) return TagType.PAC
        if (t.contains("io prox") || t.contains("ioprox")) return TagType.IO_PROX
        if (t.contains("idteck")) return TagType.IDTECK
        // Ultralight / NTAG.
        if (t.contains("ultralight") || t.contains("ntag")) {
            if (blocks.isNotEmpty()) {
                val bs = blockSize ?: inferBlockSize(blocks)
                if (bs == 4) return ultralightByBlockCount(blocks.size)
            }
            return TagType.ULTRALIGHT
        }
        // Classic.
        if (t.contains("classic") || t.contains("mifare")) {
            if (blocks.isNotEmpty()) {
                val r = classicByBlockCount(blocks, 16)
                if (r != null) return r
            }
            // Try size-based defaults.
            if (t.contains("mini")) return TagType.MIFARE_MINI
            if (t.contains("4k")) return TagType.MIFARE_4K
            if (t.contains("2k")) return TagType.MIFARE_2K
            return TagType.MIFARE_1K
        }
        if (t.contains("desfire") || t.contains("hf14a") || t.contains("iso14443")) {
            return TagType.HF14A4
        }
        return TagType.UNKNOWN
    }
}
