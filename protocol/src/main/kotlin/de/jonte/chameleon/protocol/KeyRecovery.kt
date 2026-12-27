package de.jonte.chameleon.protocol

import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/**
 * Dictionary based key recovery for Mifare Classic sector trailers.
 * Uses the fast batch command when the firmware supports it, otherwise checks
 * keys block by block.
 */
class KeyRecovery(
    private val client: ChameleonClient,
    private val isBle: Boolean = false
) {
    data class Progress(
        val keysChecked: Int,
        val totalKeys: Int,
        val found: Int,
        val totalSlots: Int,
        val currentSector: Int = -1
    )

    data class Result(
        val keys: Map<Int, ByteArray>,
        val keysChecked: Int,
        val totalKeys: Int,
        val cancelled: Boolean
    )

    /**
     * Tries [keyBytes] on all missing sector key slots.
     * Index in the result map is sector * 2 + keyType (0 = A, 1 = B).
     * Cancellation: cancel the coroutine; a [Result] with cancelled = true is thrown as CancellationException.
     */
    suspend fun recover(
        sectorCount: Int,
        keyBytes: List<ByteArray>,
        alreadyFound: Map<Int, ByteArray> = emptyMap(),
        onProgress: suspend (Progress) -> Unit = {}
    ): Result {
        val keys = keyBytes.filter { it.size == 6 }
        val totalSlots = sectorCount * 2
        val found = LinkedHashMap<Int, ByteArray>()
        found.putAll(alreadyFound.filterKeys { it < totalSlots })
        val checkpoint = coroutineContext[Job]
        fun checkActive() {
            checkpoint?.ensureActive()
        }

        if (keys.isEmpty()) return Result(found, 0, 0, false)
        var checked = 0
        val ctx = coroutineContext

        fun missingSlots(): List<Int> = (0 until totalSlots).filter { it !in found }

        suspend fun report(sector: Int = -1) {
            onProgress(Progress(checked, keys.size, found.size, totalSlots, sector))
        }

        val batch = try {
            client.hasCapability(Cmd.MF1_CHECK_KEYS_OF_SECTORS)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

        if (batch) {
            val chunkSize = if (isBle) 32 else 64
            report()
            var index = 0
            while (index < keys.size && missingSlots().isNotEmpty()) {
                ctx.ensureActive()
                val chunk = keys.subList(index, minOf(index + chunkSize, keys.size))
                val mask = ByteArray(10) { 0xFF.toByte() }
                for (slot in missingSlots()) {
                    mask[slot / 8] = (mask[slot / 8].toInt() and (0x80 shr (slot % 8)).inv()).toByte()
                }
                val result = client.mf1CheckKeysOfSectors(mask, chunk)
                for ((slot, key) in result) {
                    if (slot in 0 until totalSlots) found[slot] = key
                }
                checked += chunk.size
                index += chunk.size
                report(if (found.isEmpty()) -1 else found.keys.maxOf { it / 2 })
            }
            onProgress(Progress(checked, keys.size, found.size, totalSlots, -1))
            return Result(found, checked, keys.size, false)
        }

        // Fallback: check keys on each sector trailer block.
        val chunkSize = if (isBle) 24 else 48
        val sectors = (0 until sectorCount).filter { s -> (s * 2) !in found || (s * 2 + 1) !in found }
        for (sector in sectors) {
            val block = MifareUtil.trailerBlockOfSector(sector)
            for (keyTypeIndex in 0..1) {
                val slot = sector * 2 + keyTypeIndex
                if (slot in found) continue
                val keyType = if (keyTypeIndex == 0) MifareUtil.KEY_A else MifareUtil.KEY_B
                var i = 0
                while (i < keys.size) {
                    ctx.ensureActive()
                    val chunk = keys.subList(i, minOf(i + chunkSize, keys.size))
                    val key = client.mf1CheckKeysOnBlock(block, keyType, chunk)
                    checked += chunk.size
                    if (key != null) {
                        found[slot] = key
                        report(sector)
                        break
                    }
                    i += chunk.size
                    report(sector)
                }
            }
        }
        onProgress(Progress(checked, keys.size, found.size, totalSlots, -1))
        return Result(found, checked, keys.size, false)
    }
}
