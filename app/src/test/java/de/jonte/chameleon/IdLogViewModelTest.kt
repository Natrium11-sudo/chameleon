package de.jonte.chameleon

import de.jonte.chameleon.data.IdLogEntry
import de.jonte.chameleon.data.IdLogStore
import de.jonte.chameleon.viewmodel.IdLogViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class IdLogViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var tempDir: File
    private lateinit var store: IdLogStore

    @Before
    fun setUp() {
        kotlinx.coroutines.Dispatchers.setMain(dispatcher)
        tempDir = Files.createTempDirectory("idlog-test").toFile()
        store = IdLogStore(File(tempDir, "idlog.json"))
    }

    @After
    fun tearDown() {
        kotlinx.coroutines.Dispatchers.resetMain()
        tempDir.deleteRecursively()
    }

    @Test
    fun searchAndDelete() = runTest(dispatcher) {
        store.add(IdLogEntry("1", System.currentTimeMillis(), "DEADBEEF", "Mifare 1K", "HF"))
        store.add(IdLogEntry("2", System.currentTimeMillis(), "1122334455", "EM410X", "LF"))
        val vm = IdLogViewModel(store)
        assertEquals(2, vm.entries.value.size)

        vm.query.value = "dead"
        advanceUntilIdle()
        assertEquals(1, vm.filtered.value.size)

        vm.query.value = ""
        vm.delete("1")
        advanceUntilIdle()
        assertEquals(1, vm.entries.value.size)
        assertEquals("2", vm.entries.value[0].id)

        vm.clear()
        advanceUntilIdle()
        assertTrue(vm.entries.value.isEmpty())
    }
}
