package de.jonte.chameleon.protocol

object Status {
    const val HF_TAG_OK = 0x00
    const val HF_TAG_NO = 0x01
    const val LF_TAG_OK = 0x40
    const val LF_TAG_NO_FOUND = 0x41
    const val PAR_ERR = 0x60
    const val DEVICE_MODE_ERROR = 0x66
    const val INVALID_CMD = 0x67
    const val SUCCESS = 0x68
    const val NOT_IMPLEMENTED = 0x69
}

data class Response(val command: Int, val status: Int, val data: ByteArray) {
    /** General commands answer with SUCCESS (0x68), HF commands with HF_TAG_OK (0x00). */
    val isOk: Boolean get() = status == Status.HF_TAG_OK || status == Status.SUCCESS

    /** LF commands answer with LF_TAG_OK (0x40). */
    val isLfOk: Boolean get() = status == Status.LF_TAG_OK || isOk

    val isNoTag: Boolean get() = status == Status.HF_TAG_NO || status == Status.LF_TAG_NO_FOUND

    override fun equals(other: Any?): Boolean =
        other is Response && command == other.command && status == other.status &&
            data.contentEquals(other.data)

    override fun hashCode(): Int = (command * 31 + status) * 31 + data.contentHashCode()

    override fun toString(): String = "Response(cmd=$command, status=0x${status.toString(16)}, data=${data.toHex()})"
}

/** Encodes and parses Chameleon protocol frames. Pure logic, no I/O. */
object FrameCodec {
    const val SOF = 0x11
    const val MAX_DATA = 4096

    fun lrc(bytes: ByteArray, from: Int, until: Int): Int {
        var sum = 0
        for (i in from until until) sum = (sum + (bytes[i].toInt() and 0xFF)) and 0xFF
        return (0x100 - sum) and 0xFF
    }

    fun encode(command: Int, status: Int = 0, data: ByteArray? = null): ByteArray {
        require(command in 0..0xFFFF) { "command out of range" }
        val body = data ?: ByteArray(0)
        require(body.size <= MAX_DATA) { "payload too large" }
        val out = ByteArray(9 + body.size + 1)
        out[0] = SOF.toByte()
        out[1] = lrc(out, 0, 1).toByte()
        out[2] = ((command shr 8) and 0xFF).toByte()
        out[3] = (command and 0xFF).toByte()
        out[4] = ((status shr 8) and 0xFF).toByte()
        out[5] = (status and 0xFF).toByte()
        out[6] = ((body.size shr 8) and 0xFF).toByte()
        out[7] = (body.size and 0xFF).toByte()
        out[8] = lrc(out, 2, 8).toByte()
        System.arraycopy(body, 0, out, 9, body.size)
        out[9 + body.size] = lrc(out, 0, 9 + body.size).toByte()
        return out
    }
}

/**
 * Incremental frame parser. Garbage and broken frames are skipped and the
 * parser resynchronises on the next SOF byte.
 */
class FrameParser {
    private var buf = ByteArray(256)
    private var len = 0

    fun reset() {
        len = 0
    }

    fun feed(chunk: ByteArray): List<Response> {
        val out = ArrayList<Response>()
        for (b in chunk) {
            append(b)
            while (true) {
                val consumed = tryParse() ?: break
                if (consumed is Response) out.add(consumed)
            }
        }
        return out
    }

    private fun append(b: Byte) {
        if (len == buf.size) buf = buf.copyOf(buf.size * 2)
        buf[len++] = b
    }

    /** Returns a Response when a frame was parsed, otherwise null (loop stops). */
    private fun tryParse(): Any? {
        while (len > 0) {
            if ((buf[0].toInt() and 0xFF) != FrameCodec.SOF) {
                drop(1)
                continue
            }
            if (len < 2) return null
            if ((buf[1].toInt() and 0xFF) != FrameCodec.lrc(buf, 0, 1)) {
                drop(1)
                continue
            }
            if (len < 9) return null
            if ((buf[8].toInt() and 0xFF) != FrameCodec.lrc(buf, 2, 8)) {
                drop(1)
                continue
            }
            val dataLen = ((buf[6].toInt() and 0xFF) shl 8) or (buf[7].toInt() and 0xFF)
            if (dataLen > FrameCodec.MAX_DATA) {
                drop(1)
                continue
            }
            val total = 9 + dataLen + 1
            if (len < total) return null
            if ((buf[total - 1].toInt() and 0xFF) != FrameCodec.lrc(buf, 0, total - 1)) {
                drop(1)
                continue
            }
            val command = ((buf[2].toInt() and 0xFF) shl 8) or (buf[3].toInt() and 0xFF)
            val status = ((buf[4].toInt() and 0xFF) shl 8) or (buf[5].toInt() and 0xFF)
            val data = buf.copyOfRange(9, 9 + dataLen)
            drop(total)
            return Response(command, status, data)
        }
        return null
    }

    private fun drop(n: Int) {
        if (n >= len) {
            len = 0
            return
        }
        System.arraycopy(buf, n, buf, 0, len - n)
        len -= n
    }
}
