package de.jonte.chameleon.protocol

/** Hex helpers shared by all modules. */
object Hex {
    private const val DIGITS = "0123456789ABCDEF"

    fun encode(bytes: ByteArray, spaced: Boolean = false, upper: Boolean = true): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(bytes.size * 3)
        for ((i, b) in bytes.withIndex()) {
            if (i > 0 && spaced) sb.append(' ')
            val v = b.toInt() and 0xFF
            val hi = DIGITS[(v shr 4) and 0x0F]
            val lo = DIGITS[v and 0x0F]
            sb.append(if (upper) hi else hi.lowercaseChar())
            sb.append(if (upper) lo else lo.lowercaseChar())
        }
        return sb.toString()
    }

    /** Parses hex text. Spaces, colons, dashes, commas and 0x prefixes are ignored. */
    fun decodeOrNull(text: String): ByteArray? {
        val cleaned = StringBuilder()
        var i = 0
        val s = text.trim()
        while (i < s.length) {
            val c = s[i]
            when {
                c == '0' && i + 1 < s.length && (s[i + 1] == 'x' || s[i + 1] == 'X') -> i += 2
                c == ' ' || c == ':' || c == '-' || c == ',' || c == '\t' || c == '\n' || c == '\r' || c == '_' -> i++
                c.isDigit() || c in 'a'..'f' || c in 'A'..'F' -> {
                    cleaned.append(c)
                    i++
                }
                else -> return null
            }
        }
        if (cleaned.length % 2 != 0) return null
        val out = ByteArray(cleaned.length / 2)
        for (j in out.indices) {
            out[j] = cleaned.substring(j * 2, j * 2 + 2).toInt(16).toByte()
        }
        return out
    }

    fun decode(text: String): ByteArray =
        decodeOrNull(text) ?: throw IllegalArgumentException("Invalid hex: $text")
}

fun ByteArray.toHex(spaced: Boolean = false): String = Hex.encode(this, spaced)

fun String.hexToBytes(): ByteArray = Hex.decode(this)

fun ByteArray.toLongBE(offset: Int = 0): Long {
    var r = 0L
    for (i in 0 until 8) {
        r = (r shl 8) or (this[offset + i].toLong() and 0xFF)
    }
    return r
}

fun ByteArray.toUIntBE(offset: Int = 0): UInt {
    var r = 0u
    for (i in 0 until 4) r = (r shl 8) or (this[offset + i].toUInt() and 0xFFu)
    return r
}

fun ByteArray.toIntBE(offset: Int = 0): Int {
    var r = 0
    for (i in 0 until 4) {
        r = (r shl 8) or (this[offset + i].toInt() and 0xFF)
    }
    return r
}

fun ByteArray.toU16BE(offset: Int = 0): Int =
    ((this[offset].toInt() and 0xFF) shl 8) or (this[offset + 1].toInt() and 0xFF)

fun ByteArray.toU16LE(offset: Int = 0): Int =
    (this[offset].toInt() and 0xFF) or ((this[offset + 1].toInt() and 0xFF) shl 8)

fun ByteArray.toU32LE(offset: Int = 0): Long =
    (this[offset].toLong() and 0xFF) or
        ((this[offset + 1].toLong() and 0xFF) shl 8) or
        ((this[offset + 2].toLong() and 0xFF) shl 16) or
        ((this[offset + 3].toLong() and 0xFF) shl 24)

fun u16BE(value: Int): ByteArray =
    byteArrayOf(((value shr 8) and 0xFF).toByte(), (value and 0xFF).toByte())

fun u16LE(value: Int): ByteArray =
    byteArrayOf((value and 0xFF).toByte(), ((value shr 8) and 0xFF).toByte())

fun u32BE(value: Int): ByteArray =
    byteArrayOf(
        ((value shr 24) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

fun u32LE(value: Long): ByteArray =
    byteArrayOf(
        (value and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 24) and 0xFF).toByte()
    )
