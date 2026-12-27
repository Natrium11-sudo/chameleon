package de.jonte.chameleon.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ChameleonClientTest {
    @Test
    fun firmwareVersionParsing() = runTest {
        val dev = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_APP_VERSION -> ok(cmd, byteArrayOf(0x01, 0x2C))
                else -> ok(cmd)
            }
        }
        val v = dev.client().getFirmwareVersion()
        assertEquals(1, v.major)
        assertEquals(44, v.minor)
        assertFalse(v.legacy)
    }

    @Test
    fun legacyFirmwareVersion() = runTest {
        val dev = FakeDevice { cmd, _ -> ok(cmd, byteArrayOf(0, 1)) }
        val v = dev.client().getFirmwareVersion()
        assertTrue(v.legacy)
        assertEquals("1.0", v.toString())
    }

    @Test
    fun batteryUsesExtendedCommandWhenSupported() = runTest {
        val dev = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_CAPABILITIES -> ok(cmd, u16BE(Cmd.GET_BATTERY_CHARGE_EX) + u16BE(Cmd.GET_DEVICE_TYPE))
                Cmd.GET_BATTERY_CHARGE_EX -> ok(cmd, byteArrayOf(0x10, 0x2C, 87, 3))
                else -> Response(cmd, 0x40, ByteArray(0))
            }
        }
        val b = dev.client().getBattery()
        assertEquals(4140, b.voltageMv)
        assertEquals(87, b.percent)
        assertEquals(3, b.condition)
        assertTrue(dev.calls.none { it.first == Cmd.GET_BATTERY_CHARGE })
    }

    @Test
    fun batteryFallsBackToOldCommand() = runTest {
        val dev = FakeDevice { cmd, _ ->
            when (cmd) {
                Cmd.GET_DEVICE_CAPABILITIES -> Response(cmd, 0x40, ByteArray(0))
                Cmd.GET_BATTERY_CHARGE -> ok(cmd, byteArrayOf(0x0F, 0xA0.toByte(), 55))
                else -> Response(cmd, 0x40, ByteArray(0))
            }
        }
        val b = dev.client().getBattery()
        assertEquals(4000, b.voltageMv)
        assertEquals(55, b.percent)
        assertNull(b.condition)
    }

    @Test
    fun slotInfoAndNames() = runTest {
        val info = ByteArray(32)
        val hf = Cmd.GET_SLOT_INFO
        // slot 0: HF Mifare 1K, LF EM410X
        System.arraycopy(u16BE(TagType.MIFARE_1K.id), 0, info, 0, 2)
        System.arraycopy(u16BE(TagType.EM410X.id), 0, info, 2, 2)
        val dev = FakeDevice { cmd, _ ->
            when (cmd) {
                hf -> ok(cmd, info)
                Cmd.GET_ENABLED_SLOTS -> ok(cmd, ByteArray(16) { if (it < 2) 1 else 0 })
                Cmd.GET_ALL_SLOT_NICKS -> {
                    val hfName = "Gym".toByteArray()
                    val lfName = "Büro".toByteArray()
                    ok(cmd, byteArrayOf(hfName.size.toByte()) + hfName + byteArrayOf(lfName.size.toByte()) + lfName)
                }
                else -> ok(cmd)
            }
        }
        val client = dev.client()
        val types = client.getSlotTypes()
        assertEquals(TagType.MIFARE_1K, types[0].first)
        assertEquals(TagType.EM410X, types[0].second)
        assertEquals(TagType.UNKNOWN, types[7].first)
        val enabled = client.getEnabledSlots()
        assertTrue(enabled[0].first)
        assertTrue(enabled[0].second)
        assertFalse(enabled[1].first)
        val names = client.getSlotNames()
        assertEquals("Gym", names[0].first)
        assertEquals("Büro", names[0].second)
        assertEquals("", names[3].first)
    }

    @Test
    fun slotCommandsEncodePayload() = runTest {
        val dev = FakeDevice { cmd, _ -> ok(cmd) }
        val client = dev.client()
        client.enableSlot(2, Frequency.HF, true)
        client.setSlotType(2, TagType.NTAG_213)
        client.setSlotName(2, Frequency.HF, "A".repeat(40))
        client.setActiveSlot(2)
        assertEquals(Cmd.SET_SLOT_ENABLE, dev.calls[0].first)
        assertArrayEquals(byteArrayOf(2, 2, 1), dev.calls[0].second)
        assertArrayEquals(byteArrayOf(2) + u16BE(1100), dev.calls[1].second)
        assertEquals(2 + 32, dev.calls[2].second.size)
        assertArrayEquals(byteArrayOf(2), dev.calls[3].second)
    }

    @Test
    fun timeoutThrowsTypedException() = runTest {
        val transport = FakeTransport(handler = { null })
        val client = ChameleonClient(transport, defaultTimeoutMs = 50)
        try {
            client.send(Cmd.GET_APP_VERSION)
            fail("expected timeout")
        } catch (e: ChameleonTimeoutException) {
            assertEquals(Cmd.GET_APP_VERSION, e.command)
        }
    }

    @Test
    fun failedStatusThrows() = runTest {
        val dev = FakeDevice { cmd, _ -> Response(cmd, 0x40, ByteArray(0)) }
        try {
            dev.client().getActiveSlot()
            fail("expected failure")
        } catch (e: CommandFailedException) {
            assertEquals(0x40, e.status)
        }
    }

    @Test
    fun disconnectedTransportThrows() = runTest {
        val transport = FakeTransport()
        val client = ChameleonClient(transport)
        transport.dropConnection()
        try {
            client.send(Cmd.GET_ACTIVE_SLOT)
            fail("expected disconnect")
        } catch (e: DeviceDisconnectedException) {
        }
    }

    @Test
    fun closeFailsPendingCommand() = runTest {
        val transport = FakeTransport(handler = { null })
        val client = ChameleonClient(transport, defaultTimeoutMs = 5000)
        val job = async(Dispatchers.Default) {
            try {
                client.send(Cmd.GET_DEVICE_MODE)
                "answered"
            } catch (e: DeviceDisconnectedException) {
                "disconnected"
            }
        }
        delay(100)
        client.onDisconnected()
        assertEquals("disconnected", job.await())
    }

    @Test
    fun scan14AParsesCardData() = runTest {
        val payload = byteArrayOf(4, 0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte(), 0x04, 0x00, 0x08, 2, 0x75, 0x77)
        val dev = FakeDevice { cmd, _ -> if (cmd == Cmd.HF14A_SCAN) ok(cmd, payload) else ok(cmd) }
        val card = dev.client().scan14A()!!
        assertArrayEquals(byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()), card.uid)
        assertArrayEquals(byteArrayOf(0x04, 0x00), card.atqa)
        assertEquals(0x08, card.sak)
        assertArrayEquals(byteArrayOf(0x75, 0x77), card.ats)
    }

    @Test
    fun scan14AReturnsNullWithoutCard() = runTest {
        val dev = FakeDevice { cmd, _ -> ok(cmd) }
        assertNull(dev.client().scan14A())
    }
}
