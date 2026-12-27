package de.jonte.chameleon.protocol

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DfuTest {
    @Test
    fun slipRoundTripEscapesSpecialBytes() {
        val data = byteArrayOf(0x01, 0xC0.toByte(), 0xDB.toByte(), 0x02, 0xDD.toByte())
        val encoded = Slip.encode(data)
        assertEquals(0xC0, encoded.last().toInt() and 0xFF)
        assertArrayEquals(data, Slip.decode(encoded))
        assertArrayEquals(byteArrayOf(0x08, 0x00, 0x00), Slip.decode(byteArrayOf(0xC0.toByte(), 0x08, 0x00, 0x00, 0xC0.toByte())))
    }

    @Test
    fun crc32MatchesZlib() {
        val data = "123456789".toByteArray()
        val crc = Crc32.update(0, data)
        assertEquals(0xCBF43926.toInt(), crc)
        val part = Crc32.update(0, data, 0, 4)
        assertEquals(crc, Crc32.update(part, data, 4, data.size))
    }

    @Test
    fun usbDfuFlashSucceeds() = runTest {
        val device = FakeDfuTransport()
        var offset = 0
        var crc = 0
        val maxSize = 1024
        device.onPacket = { packet, channel ->
            if (channel == WriteChannel.FIRMWARE) {
                val decoded = Slip.decode(packet)!!
                assertEquals(0x08, decoded[0].toInt() and 0xFF)
                offset += decoded.size - 1
                crc = Crc32.update(crc, decoded, 1, decoded.size)
                null
            } else {
                val cmd = packet[0].toInt() and 0xFF
                val resp = when (cmd) {
                    DfuCommand.READ_OBJECT -> byteArrayOf(0x60, 0x06, 0x01) + u32LE(maxSize.toLong()) + u32LE(0) + u32LE(0)
                    DfuCommand.CREATE_OBJECT -> byteArrayOf(0x60, 0x01, 0x01)
                    DfuCommand.GET_MTU -> byteArrayOf(0x60, 0x07, 0x01, 0x03, 0x08) // 2051
                    DfuCommand.CALC_CHECKSUM -> byteArrayOf(0x60, 0x03, 0x01) + u32LE(offset.toLong()) + u32LE(crc.toLong())
                    DfuCommand.EXECUTE -> byteArrayOf(0x60, 0x04, 0x01)
                    DfuCommand.SET_PRN -> byteArrayOf(0x60, 0x02, 0x01)
                    else -> byteArrayOf(0x60, cmd.toByte(), 0x02)
                }
                Slip.encode(resp)
            }
        }
        val dfu = DfuClient(device, isBle = false)
        dfu.setPrn()
        assertEquals(2051, dfu.getMtu())
        val firmware = ByteArray(2500) { (it * 7 and 0xFF).toByte() }
        val progress = ArrayList<Int>()
        dfu.flashObject(DfuObjectType.APPLICATION, firmware, { progress.add(it) })
        assertEquals(2500, offset)
        assertEquals(listOf(40, 81, 100), progress)
    }

    @Test
    fun bleDfuWritesControlAndChunkedFirmware() = runTest {
        val device = FakeDfuTransport()
        var offset = 0
        var crc = 0
        var firmwareWrites = 0
        device.onPacket = { packet, channel ->
            if (channel == WriteChannel.FIRMWARE) {
                assertTrue(packet.size <= 20)
                offset += packet.size
                crc = Crc32.update(crc, packet)
                firmwareWrites++
                null
            } else {
                val cmd = packet[0].toInt() and 0xFF
                when (cmd) {
                    DfuCommand.READ_OBJECT -> byteArrayOf(0x60, 0x06, 0x01) + u32LE(64) + u32LE(0) + u32LE(0)
                    DfuCommand.CREATE_OBJECT -> byteArrayOf(0x60, 0x01, 0x01)
                    DfuCommand.CALC_CHECKSUM -> byteArrayOf(0x60, 0x03, 0x01) + u32LE(offset.toLong()) + u32LE(crc.toLong())
                    DfuCommand.EXECUTE -> byteArrayOf(0x60, 0x04, 0x01)
                    DfuCommand.GET_MTU -> byteArrayOf(0x60, 0x07, 0x01, 0x2F, 0x00) // 47 -> step 22
                    else -> byteArrayOf(0x60, cmd.toByte(), 0x02)
                }
            }
        }
        val dfu = DfuClient(device, isBle = true)
        dfu.getMtu()
        device.written.clear()
        val firmware = ByteArray(40) { it.toByte() }
        dfu.flashObject(DfuObjectType.APPLICATION, firmware)
        assertEquals(40, offset)
        assertTrue(firmwareWrites >= 2)
        assertTrue(device.written.filter { it.size > 20 }.isEmpty())
    }

    @Test
    fun crcMismatchThrows() = runTest {
        val device = FakeDfuTransport()
        device.onPacket = { packet, channel ->
            if (channel == WriteChannel.FIRMWARE) null else {
                val cmd = packet[0].toInt() and 0xFF
                Slip.encode(
                    when (cmd) {
                        DfuCommand.READ_OBJECT -> byteArrayOf(0x60, 0x06, 0x01) + u32LE(1024) + u32LE(0) + u32LE(0)
                        DfuCommand.CREATE_OBJECT -> byteArrayOf(0x60, 0x01, 0x01)
                        DfuCommand.CALC_CHECKSUM -> byteArrayOf(0x60, 0x03, 0x01) + u32LE(10) + u32LE(0)
                        DfuCommand.SET_PRN -> byteArrayOf(0x60, 0x02, 0x01)
                        else -> byteArrayOf(0x60, cmd.toByte(), 0x01)
                    }
                )
            }
        }
        val dfu = DfuClient(device, isBle = false)
        try {
            dfu.flashObject(DfuObjectType.APPLICATION, ByteArray(10) { 1 })
            fail("expected crc error")
        } catch (e: DfuException) {
            assertTrue(e.message!!.contains("CRC"))
        }
    }

    @Test
    fun dfuErrorStatusThrows() = runTest {
        val device = FakeDfuTransport(onPacket = { _, _ -> Slip.encode(byteArrayOf(0x60, 0x02, 0x05)) })
        val dfu = DfuClient(device, isBle = false)
        try {
            dfu.setPrn()
            fail("expected error")
        } catch (e: DfuException) {
            assertTrue(e.message!!.contains("invalid object"))
        }
    }

    @Test
    fun zipPackageIsParsed() {
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { z ->
            z.putNextEntry(ZipEntry("application.dat"))
            z.write(byteArrayOf(1, 2, 3))
            z.closeEntry()
            z.putNextEntry(ZipEntry("application.bin"))
            z.write(byteArrayOf(4, 5, 6, 7))
            z.closeEntry()
        }
        val pkg = FirmwarePackage.fromZip(zip.toByteArray())
        assertArrayEquals(byteArrayOf(1, 2, 3), pkg.initPacket)
        assertArrayEquals(byteArrayOf(4, 5, 6, 7), pkg.application)
        try {
            FirmwarePackage.fromZip(ByteArray(0))
            fail("expected error")
        } catch (e: DfuException) {
        }
    }
}
