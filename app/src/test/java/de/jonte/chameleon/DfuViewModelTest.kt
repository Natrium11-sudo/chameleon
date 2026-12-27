package de.jonte.chameleon

import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.device.DeviceState
import de.jonte.chameleon.device.DeviceTarget
import de.jonte.chameleon.device.LinkType
import de.jonte.chameleon.protocol.Crc32
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.protocol.DfuCommand
import de.jonte.chameleon.protocol.FakeDfuTransport
import de.jonte.chameleon.protocol.Slip
import de.jonte.chameleon.protocol.u32LE
import de.jonte.chameleon.viewmodel.DfuPhase
import de.jonte.chameleon.viewmodel.DfuState
import de.jonte.chameleon.viewmodel.DfuViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class DfuViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun firmwareZip(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("application.dat"))
            z.write(ByteArray(20) { 1 })
            z.closeEntry()
            z.putNextEntry(ZipEntry("application.bin"))
            z.write(ByteArray(3000) { (it and 0xFF).toByte() })
            z.closeEntry()
        }
        return out.toByteArray()
    }

    private fun fakeDfuTransport(): FakeDfuTransport {
        val device = FakeDfuTransport()
        var offset = 0
        var crc = 0
        device.onPacket = { packet, channel ->
            if (channel == de.jonte.chameleon.protocol.WriteChannel.FIRMWARE) {
                val decoded = Slip.decode(packet)!!
                offset += decoded.size - 1
                crc = Crc32.update(crc, decoded, 1, decoded.size)
                null
            } else {
                val cmd = packet[0].toInt() and 0xFF
                Slip.encode(
                    when (cmd) {
                        DfuCommand.READ_OBJECT -> {
                            offset = 0
                            crc = 0
                            byteArrayOf(0x60, 0x06, 0x01) + u32LE(1024) + u32LE(0) + u32LE(0)
                        }
                        DfuCommand.CREATE_OBJECT -> byteArrayOf(0x60, 0x01, 0x01)
                        DfuCommand.GET_MTU -> byteArrayOf(0x60, 0x07, 0x01, 0x03, 0x08)
                        DfuCommand.CALC_CHECKSUM -> byteArrayOf(0x60, 0x03, 0x01) + u32LE(offset.toLong()) + u32LE(crc.toLong())
                        DfuCommand.EXECUTE -> byteArrayOf(0x60, 0x04, 0x01)
                        DfuCommand.SET_PRN -> byteArrayOf(0x60, 0x02, 0x01)
                        else -> byteArrayOf(0x60, cmd.toByte(), 0x01)
                    }
                )
            }
        }
        return device
    }

    @Test
    fun enterDfuWaitsForDfuDeviceThenFlashes() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val platform = FakePlatform(sim, dfuTransportFactory = { fakeDfuTransport() })
        val dm = DeviceManager(platform, scope = CoroutineScope(SupervisorJob() + dispatcher), ioDispatcher = dispatcher)
        val vm = DfuViewModel(dm, testErrors())

        dm.connect(DeviceTarget("usb-1", "ChameleonUltra", LinkType.USB, model = DeviceModel.ULTRA))
        advanceUntilIdle()
        vm.onConnectionChanged(true, false)

        vm.enterDfu()
        advanceUntilIdle()
        assertEquals(DfuState.WaitingForDfu, vm.state.value)
        assertTrue(dm.state.value is DeviceState.Disconnected)

        dm.connect(DeviceTarget("usb-2", "ChameleonUltra DFU", LinkType.USB, model = DeviceModel.ULTRA, dfu = true))
        advanceUntilIdle()
        vm.onConnectionChanged(true, true)
        assertEquals(DfuState.WaitingForDfu, vm.state.value)

        vm.selectFirmware("fw.zip", firmwareZip())
        advanceUntilIdle()
        assertEquals(DfuState.Connected("fw.zip"), vm.state.value)

        vm.flash()
        advanceUntilIdle()
        assertEquals(DfuState.Done, vm.state.value)
        assertTrue(dm.state.value is DeviceState.Disconnected)
    }

    @Test
    fun invalidFirmwareAndStopAreHandled() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val platform = FakePlatform(sim, dfuTransportFactory = { fakeDfuTransport() })
        val dm = DeviceManager(platform, scope = CoroutineScope(SupervisorJob() + dispatcher), ioDispatcher = dispatcher)
        val vm = DfuViewModel(dm, testErrors())
        dm.connect(DeviceTarget("usb-2", "ChameleonUltra DFU", LinkType.USB, model = DeviceModel.ULTRA, dfu = true))
        advanceUntilIdle()
        vm.onConnectionChanged(true, true)

        // flashing without firmware does nothing
        vm.flash()
        advanceUntilIdle()
        assertEquals(DfuState.WaitingForDfu, vm.state.value)

        vm.selectFirmware("kaputt.zip", ByteArray(10))
        advanceUntilIdle()
        assertTrue(vm.state.value is DfuState.Failed)
        vm.reset()
        assertEquals(DfuState.WaitingForDfu, vm.state.value)

        vm.selectFirmware("fw.zip", firmwareZip())
        advanceUntilIdle()
        vm.flash()
        vm.stop()
        advanceUntilIdle()
        assertEquals(DfuState.Cancelled, vm.state.value)
        assertTrue(dm.state.value is DeviceState.Disconnected)

        // reconnect the DFU device and flash the selected firmware again
        dm.connect(DeviceTarget("usb-2", "ChameleonUltra DFU", LinkType.USB, model = DeviceModel.ULTRA, dfu = true))
        advanceUntilIdle()
        vm.onConnectionChanged(true, true)
        assertEquals(DfuState.Connected("fw.zip"), vm.state.value)
        assertNotNull(vm.fileName.value)
        vm.flash()
        advanceUntilIdle()
        assertEquals(DfuState.Done, vm.state.value)
        assertFalse(DfuPhase.entries.isEmpty())
    }
}
