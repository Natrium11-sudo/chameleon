package de.jonte.chameleon.protocol

import java.io.ByteArrayOutputStream

/**
 * Small in-memory hex editor for a card dump. Each block is edited independently;
 * undo restores the previous byte value.
 */
class HexEditor(initial: List<ByteArray>) {
    private val original: List<ByteArray> = initial.map { it.copyOf() }
    private val current: MutableList<ByteArray> = initial.map { it.copyOf() }.toMutableList()
    private val undoStack = ArrayDeque<Triple<Int, Int, Byte>>() // block, offset, previous

    val blockCount: Int get() = current.size

    fun block(index: Int): ByteArray = current[index].copyOf()

    fun originalBlock(index: Int): ByteArray = original[index].copyOf()

    fun editByte(block: Int, offset: Int, value: Int) {
        if (block !in current.indices) return
        if (offset !in current[block].indices) return
        val v = (value and 0xFF).toByte()
        if (current[block][offset] == v) return
        undoStack.addLast(Triple(block, offset, current[block][offset]))
        current[block][offset] = v
    }

    fun editBlock(block: Int, bytes: ByteArray) {
        if (block !in current.indices) return
        val size = current[block].size
        val padded = if (bytes.size >= size) bytes.copyOfRange(0, size) else bytes + ByteArray(size - bytes.size)
        for (i in 0 until size) {
            if (current[block][i] != padded[i]) {
                undoStack.addLast(Triple(block, i, current[block][i]))
                current[block][i] = padded[i]
            }
        }
    }

    fun undo(): Boolean {
        val last = undoStack.removeLastOrNull() ?: return false
        current[last.first][last.second] = last.third
        return true
    }

    fun undoAll() {
        while (undoStack.isNotEmpty()) undo()
    }

    fun changedBytes(): List<Triple<Int, Int, Pair<Byte, Byte>>> {
        val out = mutableListOf<Triple<Int, Int, Pair<Byte, Byte>>>()
        for (b in current.indices) {
            for (o in current[b].indices) {
                if (current[b][o] != original[b][o]) {
                    out.add(Triple(b, o, original[b][o] to current[b][o]))
                }
            }
        }
        return out
    }

    fun changedBlocks(): List<Int> =
        current.indices.filter { b -> current[b].indices.any { current[b][it] != original[b][it] } }

    fun toBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        for (b in current) out.write(b)
        return out.toByteArray()
    }

    fun isDirty(): Boolean = undoStack.isNotEmpty()

    fun reset() {
        for (b in current.indices) {
            System.arraycopy(original[b], 0, current[b], 0, current[b].size)
        }
        undoStack.clear()
    }
}
