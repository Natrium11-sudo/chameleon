package de.jonte.chameleon.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameTest {
    @Test
    fun lrcIsTwosComplementOfSum() {
        assertEquals(0xEF, FrameCodec.lrc(byteArrayOf(0x11), 0, 1))
        assertEquals(0x00, FrameCodec.lrc(byteArrayOf(0x01, 0xFF.toByte()), 0, 2))
    }

    @Test
    fun encodeVersionRequestFrame() {
        // GET_APP_VERSION (1000 = 0x03E8): SOF, LRC(SOF), cmd, status, len, LRC(header), LRC(all)
        val frame = FrameCodec.encode(Cmd.GET_APP_VERSION)
        assertArrayEquals(
            byteArrayOf(0x11, 0xEF.toByte(), 0x03, 0xE8.toByte(), 0x00, 0x00, 0x00, 0x00, 0x15, 0x00),
            frame
        )
    }

    @Test
    fun parserHandlesSplitAndGarbage() {
        val parser = FrameParser()
        val frame = FrameCodec.encode(1019, 0, byteArrayOf(1, 2, 3, 4))
        val out = ArrayList<Response>()
        // garbage bytes, then frame in three pieces
        out += parser.feed(byteArrayOf(0x00, 0x55, 0x11, 0x00))
        out += parser.feed(frame.copyOfRange(0, 5))
        out += parser.feed(frame.copyOfRange(5, frame.size))
        assertEquals(1, out.size)
        assertEquals(1019, out[0].command)
        assertEquals(0, out[0].status)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), out[0].data)
    }

    @Test
    fun parserSkipsFrameWithBadChecksum() {
        val parser = FrameParser()
        val bad = FrameCodec.encode(1000, 0, byteArrayOf(9, 9))
        bad[bad.size - 1] = (bad[bad.size - 1] + 1).toByte()
        val good = FrameCodec.encode(1000, 0, byteArrayOf(0, 1))
        val out = parser.feed(bad + good)
        assertEquals(1, out.size)
        assertArrayEquals(byteArrayOf(0, 1), out[0].data)
    }

    @Test
    fun parserHandlesMaxPayloadAndResets() {
        val parser = FrameParser()
        val data = ByteArray(300) { (it and 0xFF).toByte() }
        val out = parser.feed(FrameCodec.encode(2000, 0x68, data))
        assertEquals(1, out.size)
        assertEquals(0x68, out[0].status)
        assertArrayEquals(data, out[0].data)
        parser.reset()
        assertTrue(parser.feed(byteArrayOf(0x12)).isEmpty())
    }

    @Test
    fun hexRoundTrip() {
        val bytes = byteArrayOf(0x00, 0x0A, 0x7F, 0xFF.toByte(), 0xAB.toByte())
        assertEquals("000A7FFFAB", Hex.encode(bytes))
        assertEquals("00:0A:7F:FF:AB", Hex.encode(bytes).chunked(2).joinToString(":"))
        assertArrayEquals(bytes, Hex.decode("00 0a 7f ff ab"))
        assertArrayEquals(bytes, Hex.decode("0x00,0x0A-7F:FF_AB"))
        assertEquals(null, Hex.decodeOrNull("0G"))
        assertEquals(null, Hex.decodeOrNull("ABC"))
    }
}
