package de.jonte.chameleon.protocol

/** A card saved in the library. All binary values are stored as hex strings. */
data class SavedCard(
    val id: String,
    val name: String,
    val tagType: TagType,
    val uidHex: String,
    val sak: Int = 0,
    val atqaHex: String = "",
    val atsHex: String = "",
    /** Dump: 32 hex chars per Classic block or 8 hex chars per Ultralight page. "" = unreadable. */
    val blocks: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val note: String = "",
    val keys: List<FoundKey> = emptyList(),
    val ultralightVersionHex: String = "",
    val ultralightSignatureHex: String = "",
    val ultralightCounters: List<Int> = emptyList(),
    val createdAt: Long = 0L
) {
    val isHf: Boolean get() = tagType.isHf

    fun hfCardData(): HfCardData = HfCardData(
        uid = Hex.decode(uidHex),
        atqa = if (atqaHex.isEmpty()) byteArrayOf(0x00, 0x04) else Hex.decode(atqaHex),
        sak = sak,
        ats = if (atsHex.isEmpty()) ByteArray(0) else Hex.decode(atsHex)
    )

    /** Raw dump bytes (only blocks with data, zero-padded to full block size). */
    fun dumpBytes(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        for (b in blocks) {
            val bytes = if (b.isEmpty()) ByteArray(tagType.blockSize) else Hex.decode(b)
            out.write(bytes)
        }
        return out.toByteArray()
    }
}

data class FoundKey(val sector: Int, val keyType: Char, val keyHex: String) {
    companion object {
        fun fromSlotIndex(index: Int, key: ByteArray): FoundKey =
            FoundKey(index / 2, if (index % 2 == 0) 'A' else 'B', Hex.encode(key))
    }
}

data class KeyDictionary(
    val id: String,
    val name: String,
    val keys: List<String>,
    val builtIn: Boolean = false
)

data class HfScanInfo(
    val card: HfCardData,
    val tagType: TagType,
    val isEv1: Boolean = false,
    val ntLevel: Int = -1,
    val ultralightVersion: ByteArray = ByteArray(0),
    val ultralightSignature: ByteArray = ByteArray(0),
    val keyCheckBatchSupported: Boolean = false
) {
    val sectorCount: Int
        get() = if (tagType.isMifareClassic) MifareUtil.sectorCount(tagType, isEv1) else 0

    override fun equals(other: Any?): Boolean =
        other is HfScanInfo && card == other.card && tagType == other.tagType && isEv1 == other.isEv1 &&
            ntLevel == other.ntLevel && ultralightVersion.contentEquals(other.ultralightVersion) &&
            ultralightSignature.contentEquals(other.ultralightSignature)

    override fun hashCode(): Int = card.hashCode() * 31 + tagType.hashCode()
}

object DefaultKeys {
    /** Public Mifare Classic default keys (Proxmark3 key list). */
    val MIFARE_CLASSIC: List<String> = listOf(
        "FFFFFFFFFFFF", "A0A1A2A3A4A5", "D3F7D3F7D3F7", "4B791BEA7BCC",
        "5C8FF9990DA2", "D01AFEEB890A", "75CCB59C9BED", "6471A5EF2D1A",
        "4E3552426B32", "EF1232AB18A0", "B7BF0C13066E", "135B88A94B8B",
        "2A2C13CC242A", "5A7A52D5E20D", "314B49474956", "564C505F4D41",
        "021209197591", "484558414354", "EC0A9B1A9E06", "66B31E64CA4B",
        "E00000000000", "199404281970", "199404281998", "6A1987C40A21",
        "7F33625BC129", "484944204953", "204752454154", "3B7E4FD575AD",
        "11496F97752A", "000000000000", "B0B1B2B3B4B5", "AABBCCDDEEFF",
        "1A2B3C4D5E6F", "123456789ABC", "010203040506", "123456ABCDEF",
        "ABCDEF123456", "4D3A99C351DD", "1A982C7E459A", "714C5C886E97",
        "587EE5F9350F", "A0478CC39091", "533CB6C723F6", "8FD0A4F256E9",
        "0000014B5C31", "B578F38A5C61", "96A301BCE267"
    )

    const val EV1_KEY_16A = "5C8FF9990DA2"
    const val EV1_KEY_16B = "D01AFEEB890A"
    const val EV1_KEY_17A = "75CCB59C9BED"
    const val EV1_KEY_17B = "4B791BEA7BCC"

    const val BUILTIN_DICTIONARY_ID = "builtin"

    val builtInDictionary = KeyDictionary(
        id = BUILTIN_DICTIONARY_ID,
        name = "Standard-Schlüssel",
        keys = MIFARE_CLASSIC,
        builtIn = true
    )

    fun toKeyBytes(dictionaries: List<KeyDictionary>): List<ByteArray> {
        val seen = LinkedHashSet<String>()
        for (d in dictionaries) for (k in d.keys) seen.add(k.uppercase())
        return seen.mapNotNull { h ->
            val b = Hex.decodeOrNull(h)
            if (b != null && b.size == 6) b else null
        }
    }
}

/** Result of a card read, including how many keys were missing. */
data class HfReadResult(
    val scan: HfScanInfo,
    val keys: Map<Int, ByteArray>,
    val card: SavedCard,
    val missingKeySlots: Int
)
