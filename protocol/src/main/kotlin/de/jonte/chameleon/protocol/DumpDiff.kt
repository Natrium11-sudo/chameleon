package de.jonte.chameleon.protocol

data class BlockDiff(val blockIndex: Int, val changedBytes: Int, val byteOffsets: List<Int>)

data class DumpDiffResult(
    val blockSize: Int,
    val blocksCompared: Int,
    val changedBlocks: List<BlockDiff>,
    val totalChangedBytes: Int
) {
    val summary: String
        get() = "${changedBlocks.size} Blöcke, $totalChangedBytes Bytes unterschiedlich"
}

object DumpDiff {
    fun compare(a: ByteArray, b: ByteArray, blockSize: Int): DumpDiffResult {
        val blocks = maxOf(a.size, b.size) / blockSize.coerceAtLeast(1)
        val diffs = mutableListOf<BlockDiff>()
        var total = 0
        for (blk in 0 until blocks) {
            val offsets = mutableListOf<Int>()
            for (o in 0 until blockSize) {
                val ia = blk * blockSize + o
                val va = if (ia < a.size) a[ia] else 0
                val vb = if (ia < b.size) b[ia] else 0
                if (va != vb) offsets.add(o)
            }
            if (offsets.isNotEmpty()) {
                diffs.add(BlockDiff(blk, offsets.size, offsets))
                total += offsets.size
            }
        }
        return DumpDiffResult(blockSize, blocks, diffs, total)
    }

    fun compareBlocks(a: List<String>, b: List<String>): DumpDiffResult {
        val blockSize = if (a.isNotEmpty()) a.first().length / 2 else 16
        val ba = a.joinToString("") { it.padEnd(blockSize * 2, '0') }.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val bb = b.joinToString("") { it.padEnd(blockSize * 2, '0') }.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return compare(ba, bb, blockSize)
    }
}
