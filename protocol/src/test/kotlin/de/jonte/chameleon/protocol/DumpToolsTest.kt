package de.jonte.chameleon.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DumpToolsTest {
    @Test
    fun binRoundTrip() {
        val card = SavedCard(id = "1", name = "x", tagType = TagType.MIFARE_1K, uidHex = "01020304", blocks = listOf("00112233445566778899AABBCCDDEEFF", "112233445566778899AABBCCDDEEFF00"))
        val bin = DumpFormats.toBin(card)
        assertEquals(32, bin.size)
        val blocks = DumpFormats.fromBin(bin, 16)
        assertEquals(2, blocks.size)
        assertEquals(card.blocks[0], blocks[0])
    }

    @Test
    fun mctParse() {
        val text = "00112233445566778899AABBCCDDEEFF\n112233445566778899AABBCCDDEEFF00\n"
        val blocks = DumpFormats.fromMct(text, 16)
        assertEquals(2, blocks.size)
    }

    @Test
    fun nfcExportContainsUid() {
        val card = SavedCard(id = "1", name = "Karte", tagType = TagType.MIFARE_1K, uidHex = "01020304", blocks = listOf("00112233445566778899AABBCCDDEEFF"))
        val nfc = DumpFormats.toNfc(card)
        assertTrue(nfc.contains("UID: 01 02 03 04"))
    }

    @Test
    fun hexEditorUndo() {
        val ed = HexEditor(listOf(byteArrayOf(0x10, 0x20)))
        ed.editByte(0, 0, 0xAB)
        assertEquals("AB", Hex.encode(ed.block(0)).take(2))
        assertTrue(ed.undo())
        assertEquals("10", Hex.encode(ed.block(0)).take(2))
    }

    @Test
    fun diffFindsChanges() {
        val a = byteArrayOf(1, 2, 3, 4)
        val b = byteArrayOf(1, 9, 3, 4)
        val r = DumpDiff.compare(a, b, 4)
        assertEquals(1, r.totalChangedBytes)
        assertEquals(1, r.changedBlocks.size)
    }
}
