package de.jonte.chameleon.protocol

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Simulates a Mifare Classic 1K card with known keys on the device side. */
class FakeClassicCard(
    val uid: ByteArray = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()),
    val keyA: String = "FFFFFFFFFFFF",
    val keyB: String = "FFFFFFFFFFFF",
    val blockCount: Int = 64,
    val batchSupported: Boolean = true
) {
    val blocks = Array(256) { i -> ByteArray(16) { j -> ((i * 16 + j) and 0xFF).toByte() } }
    val writtenBlocks = mutableListOf<Pair<Int, ByteArray>>()
    val emulatorBlocks = mutableMapOf<Int, ByteArray>()
    val slotCommands = mutableListOf<Pair<Int, ByteArray>>()

    private fun trailer(sector: Int): Int = if (sector < 32) sector * 4 + 3 else 128 + (sector - 32) * 16 + 15

    private fun keyFor(block: Int, keyType: Int): ByteArray? {
        val sector = if (block < 128) block / 4 else 32 + (block - 128) / 16
        val hex = if (keyType == 0x60) keyA else keyB
        return Hex.decode(hex) + Hex.decode(hex)
    }

    suspend fun handle(cmd: Int, data: ByteArray): Response {
        return when (cmd) {
            Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
            Cmd.CHANGE_DEVICE_MODE -> {
                slotCommands.add(cmd to data); ok(cmd)
            }
            Cmd.GET_DEVICE_CAPABILITIES -> {
                val caps = ArrayList<Int>()
                if (batchSupported) caps.add(Cmd.MF1_CHECK_KEYS_OF_SECTORS)
                ok(cmd, caps.fold(ByteArray(0)) { acc, c -> acc + u16BE(c) })
            }
            Cmd.HF14A_SCAN -> ok(cmd, byteArrayOf(4) + uid + byteArrayOf(0x04, 0x00, 0x08, 0))
            Cmd.MF1_IS_SUPPORTED -> ok(cmd)
            Cmd.MF1_GET_NT_LEVEL -> ok(cmd, byteArrayOf(1))
            Cmd.MF1_CHECK_KEY -> {
                val keyType = data[0].toInt() and 0xFF
                val block = data[1].toInt() and 0xFF
                val key = data.copyOfRange(2, 8)
                val keys = keyFor(block, keyType)!!
                Response(cmd, if (keys.copyOfRange(0, 6).contentEquals(key) || keys.copyOfRange(6, 12).contentEquals(key)) 0 else 1, ByteArray(0))
            }
            Cmd.MF1_READ_BLOCK -> {
                val keyType = data[0].toInt() and 0xFF
                val block = data[1].toInt() and 0xFF
                val key = data.copyOfRange(2, 8)
                val keys = keyFor(block, keyType)!!
                if (block < blockCount && (keys.copyOfRange(0, 6).contentEquals(key) || keys.copyOfRange(6, 12).contentEquals(key))) {
                    ok(cmd, blocks[block])
                } else Response(cmd, 1, ByteArray(0))
            }
            Cmd.MF1_WRITE_BLOCK -> {
                val block = data[1].toInt() and 0xFF
                val payload = data.copyOfRange(8, 24)
                blocks[block] = payload
                writtenBlocks.add(block to payload)
                ok(cmd)
            }
            Cmd.MF1_CHECK_KEYS_ON_BLOCK -> {
                val block = data[0].toInt() and 0xFF
                val keyType = data[1].toInt() and 0xFF
                val n = data[2].toInt() and 0xFF
                val keys = keyFor(block, keyType)!!
                for (i in 0 until n) {
                    val k = data.copyOfRange(3 + i * 6, 9 + i * 6)
                    if (keys.copyOfRange(0, 6).contentEquals(k) || keys.copyOfRange(6, 12).contentEquals(k)) {
                        return ok(cmd, byteArrayOf(0) + k)
                    }
                }
                Response(cmd, 1, ByteArray(0))
            }
            Cmd.MF1_CHECK_KEYS_OF_SECTORS -> {
                val mask = data.copyOfRange(0, 10)
                val n = (data.size - 10) / 6
                val keys = (0 until n).map { data.copyOfRange(10 + it * 6, 16 + it * 6) }
                val foundMask = ByteArray(10)
                val keyOut = Array(80) { ByteArray(6) }
                for (index in 0 until 80) {
                    if ((mask[index / 8].toInt() and (0x80 shr (index % 8))) != 0) continue
                    val sector = index / 2
                    val keyType = if (index % 2 == 0) 0x60 else 0x61
                    val trailer = trailer(sector)
                    if (trailer >= blockCount) continue
                    val known = keyFor(trailer, keyType)!!
                    val hit = keys.firstOrNull { known.copyOfRange(0, 6).contentEquals(it) || known.copyOfRange(6, 12).contentEquals(it) }
                    if (hit != null) {
                        foundMask[index / 8] = (foundMask[index / 8].toInt() or (0x80 shr (index % 8))).toByte()
                        System.arraycopy(hit, 0, keyOut[index], 0, 6)
                    }
                }
                val out = ByteArray(490)
                System.arraycopy(foundMask, 0, out, 0, 10)
                for (i in 0 until 80) System.arraycopy(keyOut[i], 0, out, 10 + i * 6, 6)
                ok(cmd, out)
            }
            Cmd.HF14A_RAW -> {
                val body = data.copyOfRange(5, data.size)
                when (body[0].toInt() and 0xFF) {
                    0x60 -> {
                        val block = body[1].toInt() and 0xFF
                        if (block < blockCount) ok(cmd, byteArrayOf(0x11, 0x22, 0x33, 0x44)) else ok(cmd)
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
                for (i in 0 until payload.size / 16) {
                    emulatorBlocks[start + i] = payload.copyOfRange(i * 16, i * 16 + 16)
                }
                ok(cmd)
            }
            Cmd.MF1_SET_ANTI_COLLISION, Cmd.SET_SLOT_TAG_TYPE, Cmd.SET_SLOT_DATA_DEFAULT, Cmd.SET_SLOT_ENABLE,
            Cmd.SET_ACTIVE_SLOT, Cmd.SET_SLOT_TAG_NICK, Cmd.SAVE_SLOT_NICKS, Cmd.SET_EM410X_ID -> {
                slotCommands.add(cmd to data); ok(cmd)
            }
            else -> Response(cmd, 0x40, ByteArray(0))
        }
    }
}

class CardFlowTest {
    @Test
    fun scanClassicCardDetectsTypeAndKeys() = runTest {
        val card = FakeClassicCard()
        val device = FakeDevice { cmd, data -> card.handle(cmd, data) }
        val client = device.client()
        val reader = CardReader(client)

        val info = reader.scanHf()
        assertNotNull(info)
        assertEquals(TagType.MIFARE_1K, info!!.tagType)
        assertEquals(16, info.sectorCount)
        assertTrue(info.keyCheckBatchSupported)

        val keys = reader.findKeysWithDictionary(info, DefaultKeys.toKeyBytes(listOf(DefaultKeys.builtInDictionary)))
        assertEquals(32, keys.size)
        assertArrayEquals(Hex.decode("FFFFFFFFFFFF"), keys[0])

        val dump = reader.readHfDump(info, keys)
        assertEquals(64, dump.blocks.size)
        assertEquals(32, dump.keys.size)
        assertEquals(Hex.encode(card.blocks[0]), dump.blocks[0])
        assertEquals(Hex.encode(card.blocks[63]), dump.blocks[63])
    }

    @Test
    fun missingKeysLeaveSectorsEmpty() = runTest {
        val card = FakeClassicCard(keyA = "A0A1A2A3A4A5", keyB = "123456789ABC")
        val device = FakeDevice { cmd, data -> card.handle(cmd, data) }
        val client = device.client()
        val reader = CardReader(client)
        val info = reader.scanHf()!!
        // empty dictionary: no key found
        val keys = reader.findKeysWithDictionary(info, emptyList())
        assertEquals(0, keys.size)
        val dump = reader.readHfDump(info, keys)
        assertTrue(dump.blocks.all { it.isEmpty() })
    }

    @Test
    fun fallbackKeyCheckWithoutBatchCapability() = runTest {
        val card = FakeClassicCard(keyA = "A0A1A2A3A4A5", keyB = "FFFFFFFFFFFF", batchSupported = false)
        val device = FakeDevice { cmd, data -> card.handle(cmd, data) }
        val client = device.client()
        val recovery = KeyRecovery(client)
        val keys = listOf(Hex.decode("000000000000"), Hex.decode("A0A1A2A3A4A5"), Hex.decode("FFFFFFFFFFFF"))
        val result = recovery.recover(16, keys)
        assertEquals(32, result.keys.size)
        assertArrayEquals(Hex.decode("A0A1A2A3A4A5"), result.keys[0])
    }

    @Test
    fun batchKeyRecoveryFindsKeys() = runTest {
        val card = FakeClassicCard(keyA = "A0A1A2A3A4A5", keyB = "FFFFFFFFFFFF", batchSupported = true)
        val device = FakeDevice { cmd, data -> card.handle(cmd, data) }
        val recovery = KeyRecovery(device.client())
        val progress = ArrayList<KeyRecovery.Progress>()
        val keys = listOf(Hex.decode("A0A1A2A3A4A5"), Hex.decode("FFFFFFFFFFFF"))
        val result = recovery.recover(16, keys) { progress.add(it) }
        assertEquals(32, result.keys.size) // key A and key B of all 16 sectors
        assertTrue(progress.last().found == 32)
        assertTrue(progress.last().totalSlots == 32)
    }

    @Test
    fun writeToSlotWritesClassicBlocks() = runTest {
        val card = FakeClassicCard()
        val device = FakeDevice { cmd, data -> card.handle(cmd, data) }
        val client = device.client()
        val reader = CardReader(client)
        val writer = CardWriter(client, reader)
        val info = reader.scanHf()!!
        val keys = reader.findKeysWithDictionary(info, DefaultKeys.toKeyBytes(listOf(DefaultKeys.builtInDictionary)))
        val saved = reader.readHfDump(info, keys).copy(name = "Testkarte")

        writer.writeToSlot(3, saved)
        assertEquals(64, card.emulatorBlocks.size)
        assertEquals(Hex.encode(card.blocks[0]), Hex.encode(card.emulatorBlocks[0]!!))
        assertTrue(card.slotCommands.any { it.first == Cmd.SET_ACTIVE_SLOT && it.second[0].toInt() == 3 })
        assertTrue(card.slotCommands.any { it.first == Cmd.SET_SLOT_ENABLE && it.second.contentEquals(byteArrayOf(3, 2, 1)) })
        assertTrue(card.slotCommands.any { it.first == Cmd.SAVE_SLOT_NICKS })
    }

    @Test
    fun writeToCardWritesBlocksAndReportsFailures() = runTest {
        val card = FakeClassicCard()
        val device = FakeDevice { cmd, data -> card.handle(cmd, data) }
        val client = device.client()
        val reader = CardReader(client)
        val writer = CardWriter(client, reader)
        val info = reader.scanHf()!!
        val keys = reader.findKeysWithDictionary(info, DefaultKeys.toKeyBytes(listOf(DefaultKeys.builtInDictionary)))
        val saved = reader.readHfDump(info, keys)
        saved.blocks[5].let { } // keep
        val result = writer.writeToCard(saved)
        assertEquals(63, result.written) // block 0 is skipped
        assertTrue(result.failed.isEmpty())
    }

    @Test
    fun unsupportedCardThrows() = runTest {
        val device = FakeDevice { cmd, data ->
            when (cmd) {
                Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
                Cmd.CHANGE_DEVICE_MODE -> ok(cmd)
                Cmd.HF14A_SCAN -> ok(cmd, byteArrayOf(4, 1, 2, 3, 4, 0x04, 0x00, 0x00, 0))
                Cmd.MF1_IS_SUPPORTED -> Response(cmd, 1, ByteArray(0))
                Cmd.HF14A_RAW -> ok(cmd)
                else -> Response(cmd, 0x40, ByteArray(0))
            }
        }
        try {
            CardReader(device.client()).scanHf()
            fail("expected unsupported")
        } catch (e: UnsupportedCardException) {
        }
    }

    @Test
    fun hfScanStatusNoTagReturnsNullInsteadOfError() = runTest {
        val device = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
                Cmd.HF14A_SCAN -> Response(cmd, Status.HF_TAG_NO, ByteArray(0))
                else -> Response(cmd, 0x40, ByteArray(0))
            }
        }
        assertNull(CardReader(device.client()).scanHf())
    }

    @Test
    fun lfScanAcceptsLfTagOkStatusAndNoTagStatus() = runTest {
        val uid = byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55)
        val device = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
                Cmd.EM410X_SCAN -> Response(cmd, Status.LF_TAG_OK, byteArrayOf(0x00, 0x64) + uid)
                else -> Response(cmd, Status.LF_TAG_NO_FOUND, ByteArray(0))
            }
        }
        val card = CardReader(device.client()).scanLf()
        assertNotNull(card)
        assertEquals(TagType.EM410X, card!!.tagType)
        assertEquals(Hex.encode(uid), card.uidHex)

        val empty = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
                Cmd.EM410X_SCAN -> Response(cmd, Status.LF_TAG_NO_FOUND, ByteArray(0))
                else -> Response(cmd, Status.LF_TAG_NO_FOUND, ByteArray(0))
            }
        }
        assertNull(CardReader(empty.client()).scanLf())
    }

    @Test
    fun mifareDetectBoolFalseIsNotClassic() = runTest {
        val device = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
                Cmd.HF14A_SCAN -> ok(cmd, byteArrayOf(4, 1, 2, 3, 4, 0x44, 0x00, 0x00, 0))
                Cmd.MF1_IS_SUPPORTED -> ok(cmd, byteArrayOf(0))
                Cmd.HF14A_RAW -> Response(cmd, Status.HF_TAG_NO, ByteArray(0))
                else -> Response(cmd, 0x40, ByteArray(0))
            }
        }
        try {
            CardReader(device.client()).scanHf()
            fail("expected unsupported card")
        } catch (e: UnsupportedCardException) {
        }
    }

    @Test
    fun noCardInFieldReturnsNull() = runTest {
        val device = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_MODE -> ok(cmd, byteArrayOf(1))
                Cmd.HF14A_SCAN -> ok(cmd)
                else -> Response(cmd, 0x40, ByteArray(0))
            }
        }
        assertNull(CardReader(device.client()).scanHf())
    }
}
