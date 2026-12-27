package de.jonte.chameleon

import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.device.DeviceState
import de.jonte.chameleon.device.DeviceTarget
import de.jonte.chameleon.device.LinkType
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.Cmd
import de.jonte.chameleon.protocol.DefaultKeys
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.protocol.FoundKey
import de.jonte.chameleon.protocol.Frequency
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.KeyRecovery
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import de.jonte.chameleon.viewmodel.CardWriteState
import de.jonte.chameleon.viewmodel.DeviceViewModel
import de.jonte.chameleon.viewmodel.DictionaryMessage
import de.jonte.chameleon.viewmodel.DictionaryViewModel
import de.jonte.chameleon.viewmodel.LibraryOpState
import de.jonte.chameleon.viewmodel.LibraryViewModel
import de.jonte.chameleon.viewmodel.ReadState
import de.jonte.chameleon.viewmodel.ReadViewModel
import de.jonte.chameleon.viewmodel.RecoveryState
import de.jonte.chameleon.viewmodel.RecoveryViewModel
import de.jonte.chameleon.viewmodel.SlotWriteState
import de.jonte.chameleon.viewmodel.SlotsViewModel
import de.jonte.chameleon.viewmodel.WriteTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTests {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var tempDir: File
    private lateinit var cardStore: CardStore
    private lateinit var dictStore: DictionaryStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        tempDir = Files.createTempDirectory("chameleon-test").toFile()
        cardStore = CardStore(File(tempDir, "cards.json"))
        dictStore = DictionaryStore(File(tempDir, "dictionaries.json"))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempDir.deleteRecursively()
    }

    /** Advances the test dispatcher until [cond] holds (also waits for real IO dispatcher work). */
    private fun kotlinx.coroutines.test.TestScope.waitUntil(timeoutMs: Long = 3000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (true) {
            advanceUntilIdle()
            if (cond()) return
            if (System.currentTimeMillis() > end) break
            Thread.sleep(5)
        }
        assertTrue("condition not met in time", cond())
    }

    private fun usbTarget() = DeviceTarget("usb-1", "ChameleonUltra", LinkType.USB, model = DeviceModel.ULTRA)

    private fun manager(sim: FakeDeviceSim, platform: FakePlatform = FakePlatform(sim)) =
        DeviceManager(platform, scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + dispatcher), ioDispatcher = dispatcher)

    private suspend fun connectedManager(sim: FakeDeviceSim): DeviceManager {
        val dm = manager(sim)
        dm.connect(usbTarget())
        return dm
    }

    private suspend fun savedCardFromSim(dm: DeviceManager, sim: FakeDeviceSim, name: String = "Testkarte"): SavedCard {
        val reader = CardReader(dm.requireClient())
        val info = reader.scanHf()!!
        val keys = reader.findKeysWithDictionary(info, DefaultKeys.toKeyBytes(listOf(DefaultKeys.builtInDictionary)))
        return reader.readHfDump(info, keys).copy(name = name)
    }

    // ------------------------------------------------------------ DeviceViewModel

    @Test
    fun deviceConnectShowsInfoSlotsAndTogglesEmulation() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = manager(sim)
        val vm = DeviceViewModel(dm, testErrors())

        vm.connect(usbTarget())
        advanceUntilIdle()
        assertTrue(vm.state.value is DeviceState.Connected)
        val info = vm.info.value!!
        assertEquals("1.44", info.firmware.toString())
        assertEquals(87, info.battery!!.percent)
        assertEquals(DeviceModel.ULTRA, info.model)
        assertTrue(info.readerMode)
        assertEquals(8, vm.slots.value.size)
        assertTrue(vm.slots.value[0].active)

        // reader mode is the device default; emulation = reader mode off
        assertTrue(sim.readerMode)
        vm.startEmulation()
        advanceUntilIdle()
        assertFalse(vm.info.value!!.readerMode)
        assertFalse(sim.readerMode)
        assertTrue(sim.calls.any { it.first == Cmd.CHANGE_DEVICE_MODE && it.second.contentEquals(byteArrayOf(0)) })

        vm.stopEmulation()
        advanceUntilIdle()
        assertTrue(vm.info.value!!.readerMode)
        assertTrue(sim.calls.any { it.first == Cmd.CHANGE_DEVICE_MODE && it.second.contentEquals(byteArrayOf(1)) })

        vm.disconnect()
        advanceUntilIdle()
        assertTrue(vm.state.value is DeviceState.Disconnected)
        assertNull(vm.info.value)
        assertTrue(vm.slots.value.isEmpty())
    }

    @Test
    fun deviceLostDuringCommandResetsStateAndShowsMessage() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = manager(sim)
        val vm = DeviceViewModel(dm, testErrors())
        vm.connect(usbTarget())
        advanceUntilIdle()

        sim.transport.isConnected = false
        dm.clientOrNull()!!.onDisconnected()
        vm.refresh()
        advanceUntilIdle()
        assertTrue(vm.state.value is DeviceState.Disconnected)
        assertNotNull(vm.message.value)
        vm.consumeMessage()
        assertNull(vm.message.value)
    }

    // --------------------------------------------------------- SlotsViewModel

    @Test
    fun slotsActivateEditAndWriteCard() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = connectedManager(sim)
        val colors = InMemorySlotColors()
        val vm = SlotsViewModel(dm, cardStore, colors, testErrors())
        vm.refresh()
        advanceUntilIdle()
        assertEquals(8, vm.slots.value.size)

        vm.activate(3)
        advanceUntilIdle()
        assertEquals(3, dm.slots.value.first { it.active }.index)

        vm.setName(3, Frequency.HF, "Gym")
        advanceUntilIdle()
        assertEquals("Gym", dm.slots.value[3].hfName)

        vm.setType(3, Frequency.HF, TagType.MIFARE_1K)
        advanceUntilIdle()
        assertEquals(TagType.MIFARE_1K, dm.slots.value[3].hfType)

        vm.setEnabled(3, Frequency.HF, false)
        advanceUntilIdle()
        assertFalse(dm.slots.value[3].hfEnabled)

        vm.setColor(3, 0xFF37D6A0.toInt())
        assertEquals(0xFF37D6A0.toInt(), vm.colors.value[3])

        val card = savedCardFromSim(dm, sim, "Karte").copy(keys = emptyList())
        vm.writeCardToSlot(5, card)
        advanceUntilIdle()
        assertTrue(vm.writeState.value is SlotWriteState.Done)
        assertEquals(64, sim.emuBlocks.size)
        assertEquals(5, dm.slots.value.first { it.active }.index)
        assertEquals("Karte", dm.slots.value[5].hfName)

        vm.clearSlot(5, Frequency.HF)
        advanceUntilIdle()
        assertEquals(TagType.UNKNOWN, dm.slots.value[5].hfType)
        assertEquals("", dm.slots.value[5].hfName)
    }

    // --------------------------------------------------------- LibraryViewModel

    @Test
    fun librarySearchTagsWriteAndDictionaries() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = connectedManager(sim)
        val card = savedCardFromSim(dm, sim, "Büro").copy(tags = listOf("arbeit"))
        val card2 = SavedCard(
            id = "id-2", name = "Zuhause", tagType = TagType.EM410X, uidHex = "1122334455",
            tags = listOf("privat"), createdAt = 1L
        )
        cardStore.save(listOf(card.copy(id = "id-1"), card2))

        val vm = LibraryViewModel(dm, cardStore, testErrors())
        assertEquals(2, vm.cards.value.size)
        vm.query.value = "büro"
        advanceUntilIdle()
        assertEquals(listOf("Büro"), vm.filtered.value.map { it.name })
        vm.query.value = ""
        vm.tagFilter.value = "privat"
        advanceUntilIdle()
        assertEquals(listOf("Zuhause"), vm.filtered.value.map { it.name })
        vm.tagFilter.value = null

        vm.toggleTag("id-2", "arbeit")
        advanceUntilIdle()
        assertEquals(setOf("privat", "arbeit"), vm.card("id-2")!!.tags.toSet())
        assertEquals(2, cardStore.load().first { it.id == "id-2" }.tags.size)

        // write classic card to slot
        vm.writeToSlot(vm.card("id-1")!!, 6)
        advanceUntilIdle()
        val doneSlot = vm.op.value as LibraryOpState.Done
        assertEquals(WriteTarget.SLOT, doneSlot.target)
        assertEquals(64, sim.emuBlocks.size)
        vm.dismissOp()

        // write classic card to physical card
        vm.writeToCard(vm.card("id-1")!!)
        advanceUntilIdle()
        val doneCard = vm.op.value as LibraryOpState.Done
        assertEquals(WriteTarget.CARD, doneCard.target)
        assertEquals(63, doneCard.written)
        assertEquals(0, doneCard.failed)
        vm.dismissOp()

        // stop during operation
        vm.writeToSlot(vm.card("id-1")!!, 2)
        vm.stopOp()
        advanceUntilIdle()
        assertTrue(vm.op.value is LibraryOpState.Cancelled)
        vm.dismissOp()
        assertEquals(LibraryOpState.Idle, vm.op.value)

        vm.delete("id-2")
        advanceUntilIdle()
        assertEquals(1, vm.cards.value.size)
        assertNull(vm.card("id-2"))

        // dictionaries
        val dictVm = DictionaryViewModel(dictStore)
        assertEquals(1, dictVm.dictionaries.value.size)
        assertFalse(dictVm.add("", "A0A1A2A3A4A5"))
        assertEquals(DictionaryMessage.NAME_MISSING, dictVm.message.value)
        assertFalse(dictVm.add("Leer", "nichts hier"))
        assertEquals(DictionaryMessage.NO_KEYS, dictVm.message.value)
        assertTrue(dictVm.add("Meins", "A0A1A2A3A4A5\n# Kommentar\nFFFFFFFFFFFF\nzu kurz"))
        assertEquals(DictionaryMessage.ADDED, dictVm.message.value)
        assertEquals(2, dictVm.dictionaries.value.size)
        assertEquals(listOf("A0A1A2A3A4A5", "FFFFFFFFFFFF"), dictVm.dictionaries.value[1].keys)
        val newId = dictVm.dictionaries.value[1].id
        dictVm.delete(newId)
        assertEquals(1, dictVm.dictionaries.value.size)
    }

    // ---------------------------------------------------------- ReadViewModel

    @Test
    fun readHfSavesCardAndWritesToCard() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = connectedManager(sim)
        val vm = ReadViewModel(dm, cardStore, { listOf(DefaultKeys.builtInDictionary) }, testErrors())

        vm.readHf()
        advanceUntilIdle()
        val done = vm.state.value as ReadState.HfDone
        assertEquals(TagType.MIFARE_1K, done.result.scan.tagType)
        assertEquals(64, done.result.card.blocks.size)
        assertEquals(32, done.result.keys.size)
        assertEquals(0, done.result.missingKeySlots)
        assertEquals(Hex.encode(sim.blocks[0]), done.result.card.blocks[0])

        vm.saveCurrent("Meine Karte")
        advanceUntilIdle()
        assertTrue((vm.state.value as ReadState.HfDone).saved)
        assertEquals(1, cardStore.load().size)
        assertEquals("Meine Karte", cardStore.load()[0].name)

        vm.writeCurrentToCard()
        advanceUntilIdle()
        val written = vm.cardWrite.value as CardWriteState.Done
        assertEquals(63, written.written)
        assertEquals(0, written.failed)

        vm.writeCurrentToSlot(4)
        advanceUntilIdle()
        assertNotNull(dm.slots.value.firstOrNull { it.active && it.index == 4 })
    }

    @Test
    fun readWithoutCardAndLfCard() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = connectedManager(sim)
        val vm = ReadViewModel(dm, cardStore, { listOf(DefaultKeys.builtInDictionary) }, testErrors())
        vm.readHf()
        advanceUntilIdle()
        assertTrue(vm.state.value is ReadState.HfDone)

        sim.cardPresent = false
        vm.reset()
        vm.readHf()
        advanceUntilIdle()
        val failed = vm.state.value as ReadState.Failed
        assertTrue(failed.message.startsWith("ERR:"))

        sim.lfUid = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05)
        vm.reset()
        vm.readLf()
        advanceUntilIdle()
        val lf = vm.state.value as ReadState.LfDone
        assertEquals(TagType.EM410X, lf.card.tagType)
        assertEquals("0102030405", lf.card.uidHex)

        // stop while running
        vm.reset()
        vm.readHf()
        vm.stopRead()
        advanceUntilIdle()
        assertTrue(vm.state.value is ReadState.Cancelled)
    }

    // ------------------------------------------------------- RecoveryViewModel

    @Test
    fun recoveryFindsKeysWithDictionary() = runTest(dispatcher) {
        val sim = FakeDeviceSim(keyA = "A0A1A2A3A4A5", keyB = "FFFFFFFFFFFF")
        val dm = connectedManager(sim)
        val vm = RecoveryViewModel(dm, cardStore, { listOf(DefaultKeys.builtInDictionary) }, testErrors())
        vm.start()
        advanceUntilIdle()
        val done = vm.state.value as RecoveryState.Done
        assertEquals(32, done.keysFound)
        assertEquals(32, done.totalSlots)
        assertEquals(32, done.card.keys.size)
        assertEquals(64, done.card.blocks.size)
        assertTrue(done.card.keys.any { it.keyType == 'A' && it.keyHex == "A0A1A2A3A4A5" })

        vm.saveResult("Gefunden")
        waitUntil { (vm.state.value as? RecoveryState.Done)?.saved == true }
        assertEquals("Gefunden", cardStore.load()[0].name)
    }

    @Test
    fun recoveryCancelsAndHandlesNoCard() = runTest(dispatcher) {
        val sim = FakeDeviceSim()
        val dm = connectedManager(sim)
        val vm = RecoveryViewModel(dm, cardStore, { listOf(DefaultKeys.builtInDictionary) }, testErrors())
        vm.start()
        vm.stop()
        advanceUntilIdle()
        assertTrue(vm.state.value is RecoveryState.Cancelled)

        sim.cardPresent = false
        vm.reset()
        vm.start()
        advanceUntilIdle()
        assertTrue(vm.state.value is RecoveryState.Failed)
    }

    @Test
    fun recoveryFallsBackWithoutBatchCapability() = runTest(dispatcher) {
        // Directly exercise the protocol fallback with the simulator (no batch capability advertised).
        val sim = FakeDeviceSim(keyA = "A0A1A2A3A4A5", keyB = "000000000000", batchKeys = false)
        val dm = connectedManager(sim)
        val keys = KeyRecovery(dm.requireClient()).recover(
            16,
            listOf(Hex.decode("A0A1A2A3A4A5"), Hex.decode("FFFFFFFFFFFF"))
        )
        assertEquals(16, keys.keys.size)
        assertTrue(keys.keys.keys.all { it % 2 == 0 })
        assertTrue(dm.state.value is DeviceState.Connected)
    }
}
