package de.jonte.chameleon.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class DfuException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** SLIP framing used by the DFU bootloader on USB serial. */
object Slip {
    const val END = 0xC0
    const val ESC = 0xDB
    const val ESC_END = 0xDC
    const val ESC_ESC = 0xDD

    fun encode(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(data.size + 8)
        for (b in data) {
            val v = b.toInt() and 0xFF
            when (v) {
                END -> {
                    out.write(ESC)
                    out.write(ESC_END)
                }
                ESC -> {
                    out.write(ESC)
                    out.write(ESC_ESC)
                }
                else -> out.write(v)
            }
        }
        out.write(END)
        return out.toByteArray()
    }

    /** Decodes one slip packet. Returns null when malformed. */
    fun decode(data: ByteArray): ByteArray? {
        val out = ByteArrayOutputStream(data.size)
        var i = 0
        while (i < data.size) {
            val v = data[i].toInt() and 0xFF
            if (v == END) {
                if (out.size() > 0) break
                i++
                continue
            }
            if (v == ESC) {
                if (i + 1 >= data.size) return null
                val n = data[i + 1].toInt() and 0xFF
                when (n) {
                    ESC_END -> out.write(END)
                    ESC_ESC -> out.write(ESC)
                    else -> return null
                }
                i += 2
            } else {
                out.write(v)
                i++
            }
        }
        return out.toByteArray()
    }
}

object Crc32 {
    private val table = IntArray(256) { i ->
        var c = i
        for (j in 0 until 8) {
            c = if ((c and 1) != 0) 0xEDB88320.toInt() xor (c ushr 1) else c ushr 1
        }
        c
    }

    /** Continues a CRC32 from a previous value (start value 0). */
    fun update(previous: Int, data: ByteArray, from: Int = 0, until: Int = data.size): Int {
        var crc = previous.inv()
        for (i in from until until) {
            crc = (crc ushr 8) xor table[(crc xor data[i].toInt()) and 0xFF]
        }
        return crc.inv()
    }
}

object DfuCommand {
    const val CREATE_OBJECT = 0x01
    const val SET_PRN = 0x02
    const val CALC_CHECKSUM = 0x03
    const val EXECUTE = 0x04
    const val READ_OBJECT = 0x06
    const val GET_MTU = 0x07
    const val WRITE_OBJECT = 0x08
    const val PING = 0x09
    const val RESPONSE = 0x60
}

object DfuResponse {
    const val SUCCESS = 0x01
    const val EXTENDED_ERROR = 0x0B

    fun name(code: Int): String = when (code) {
        0x00 -> "invalid code"
        0x01 -> "success"
        0x02 -> "not supported"
        0x03 -> "invalid parameter"
        0x04 -> "insufficient resources"
        0x05 -> "invalid object"
        0x06 -> "invalid signature"
        0x07 -> "unsupported type"
        0x08 -> "operation not permitted"
        0x0A -> "operation failed"
        0x0B -> "extended error"
        else -> "error 0x${code.toString(16)}"
    }
}

data class DfuObjectInfo(val maxSize: Long, val offset: Long, val crc: Long)

/**
 * Nordic-style DFU protocol as used by the Chameleon bootloader.
 * USB uses SLIP framing, BLE sends raw packets on the control / firmware
 * characteristics. Works on top of [Transport].
 */
class DfuClient(
    private val transport: Transport,
    val isBle: Boolean,
    private val responseTimeoutMs: Long = 6000,
    private val chunkDelayMs: Long = 0
) {
    private val lock = Any()
    private var pending: CompletableDeferred<ByteArray>? = null
    private val rxBuffer = ByteArrayOutputStream()
    var mtu: Int = 2051
        private set
    private var prn: Int = 0

    init {
        transport.setListener { bytes -> onBytes(bytes) }
    }

    private fun onBytes(bytes: ByteArray) {
        synchronized(lock) {
            if (isBle) {
                val p = pending
                if (p != null && !p.isCompleted) p.complete(bytes)
                return
            }
            rxBuffer.write(bytes)
            val buf = rxBuffer.toByteArray()
            // A complete USB packet ends with SLIP END (0xC0).
            var end = -1
            for (i in buf.indices) {
                if ((buf[i].toInt() and 0xFF) == Slip.END) {
                    end = i
                    break
                }
            }
            if (end < 0) return
            val packet = Slip.decode(buf.copyOfRange(0, end + 1))
            rxBuffer.reset()
            if (packet != null) {
                val p = pending
                if (p != null && !p.isCompleted) p.complete(packet)
            }
        }
    }

    private suspend fun send(command: Int, data: ByteArray = ByteArray(0)): ByteArray {
        if (!transport.isConnected) throw DeviceDisconnectedException()
        val deferred = CompletableDeferred<ByteArray>()
        synchronized(lock) {
            pending = deferred
            if (!isBle) rxBuffer.reset()
        }
        val packet = byteArrayOf(command.toByte(), *data)
        val wire = if (isBle) packet else Slip.encode(packet)
        try {
            transport.write(wire, WriteChannel.COMMAND)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw DeviceDisconnectedException(e.message ?: "DFU write failed")
        }
        val resp = try {
            withTimeoutOrNull(responseTimeoutMs) { deferred.await() }
        } finally {
            synchronized(lock) { if (pending === deferred) pending = null }
        } ?: throw ChameleonTimeoutException(command)
        if (resp.isEmpty() || (resp[0].toInt() and 0xFF) != DfuCommand.RESPONSE) {
            throw DfuException("Unexpected DFU response")
        }
        if (resp.size < 2 || (resp[1].toInt() and 0xFF) != command) {
            throw DfuException("Unexpected DFU command in response")
        }
        if (resp.size < 3) throw DfuException("Short DFU response")
        val status = resp[2].toInt() and 0xFF
        if (status != DfuResponse.SUCCESS) {
            val code = if (status == DfuResponse.EXTENDED_ERROR && resp.size >= 4) resp[3].toInt() and 0xFF else status
            throw DfuException("DFU error: ${DfuResponse.name(code)}")
        }
        return if (resp.size > 3) resp.copyOfRange(3, resp.size) else ByteArray(0)
    }

    suspend fun setPrn() {
        send(DfuCommand.SET_PRN, byteArrayOf(0x00))
        prn = 0
    }

    suspend fun getMtu(): Int {
        mtu = try {
            val d = send(DfuCommand.GET_MTU)
            if (d.size >= 2) {
                val v = d.toU16LE()
                if (v == 0) 2051 else v
            } else 2051
        } catch (_: DfuException) {
            2051
        }
        return mtu
    }

    suspend fun selectObject(type: Int): DfuObjectInfo {
        val d = send(DfuCommand.READ_OBJECT, byteArrayOf(type.toByte(), 0, 0, 0))
        if (d.size < 12) throw DfuException("Invalid read-object response")
        return DfuObjectInfo(d.toU32LE(0), d.toU32LE(4), d.toU32LE(8))
    }

    suspend fun createObject(type: Int, size: Long) {
        send(DfuCommand.CREATE_OBJECT, byteArrayOf(type.toByte()) + u32LE(size))
    }

    suspend fun execute() {
        send(DfuCommand.EXECUTE)
    }

    suspend fun calculateChecksum(): Pair<Long, Long> {
        val d = send(DfuCommand.CALC_CHECKSUM)
        if (d.size < 8) throw DfuException("Invalid checksum response")
        return d.toU32LE(0) to d.toU32LE(4)
    }

    /**
     * Flashes one firmware object (0x01 = init packet .dat, 0x02 = application .bin).
     * [onProgress] gets 0..100 for this object.
     */
    suspend fun flashObject(
        type: Int,
        firmware: ByteArray,
        onProgress: (Int) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ) {
        if (firmware.isEmpty()) return
        val info = selectObject(type)
        var chunkSize = info.maxSize.toInt()
        if (chunkSize <= 0) chunkSize = mtu
        var crc = 0
        var offset = 0
        while (offset < firmware.size) {
            if (isCancelled()) throw CancellationException("DFU cancelled")
            val length = minOf(chunkSize, firmware.size - offset)
            createObject(type, length.toLong())
            crc = sendFirmware(firmware, offset, length, crc)
            execute()
            offset += length
            onProgress((offset * 100L / firmware.size).toInt().coerceIn(0, 100))
        }
    }

    private suspend fun sendFirmware(firmware: ByteArray, startOffset: Int, length: Int, crcIn: Int): Int {
        var crc = crcIn
        var offset = startOffset
        val end = startOffset + length
        var step = (mtu - 1) / 2 - 1
        if (step < 1) step = 1
        while (offset < end) {
            val to = minOf(offset + step, end)
            val data = firmware.copyOfRange(offset, to)
            val packet = if (isBle) data else Slip.encode(byteArrayOf(DfuCommand.WRITE_OBJECT.toByte(), *data))
            if (isBle) {
                var i = 0
                while (i < packet.size) {
                    val part = packet.copyOfRange(i, minOf(i + 20, packet.size))
                    transport.write(part, WriteChannel.FIRMWARE)
                    i += 20
                    if (chunkDelayMs > 0) delay(chunkDelayMs)
                }
            } else {
                transport.write(packet, WriteChannel.FIRMWARE)
            }
            offset = to
            crc = Crc32.update(crc, data)
        }
        val (deviceOffset, deviceCrc) = calculateChecksum()
        if (deviceOffset.toInt() != end) throw DfuException("Offset mismatch (${deviceOffset.toInt()} != $end)")
        if (deviceCrc.toInt() != crc) throw DfuException("CRC mismatch")
        return crc
    }
}

/** Firmware archive with application.dat and application.bin. */
class FirmwarePackage(val initPacket: ByteArray, val application: ByteArray) {
    companion object {
        fun fromZip(bytes: ByteArray): FirmwarePackage {
            var dat: ByteArray? = null
            var bin: ByteArray? = null
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name.substringAfterLast('/')
                    if (name == "application.dat") dat = zip.readBytes()
                    if (name == "application.bin") bin = zip.readBytes()
                }
            }
            val d = dat ?: throw DfuException("application.dat missing in archive")
            val b = bin ?: throw DfuException("application.bin missing in archive")
            if (d.isEmpty() || b.isEmpty()) throw DfuException("Empty firmware file")
            return FirmwarePackage(d, b)
        }
    }
}

object DfuObjectType {
    const val INIT_PACKET = 0x01
    const val APPLICATION = 0x02
}
