package de.jonte.chameleon.viewmodel

import android.content.Context
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore

import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.device.SlotState
import de.jonte.chameleon.device.DeviceTarget
import de.jonte.chameleon.protocol.DeviceDisconnectedException
import de.jonte.chameleon.protocol.SavedCard
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.device.ScanError
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.CardWriter
import de.jonte.chameleon.protocol.ChameleonClient
import de.jonte.chameleon.protocol.HfCardData
import de.jonte.chameleon.protocol.Frequency
import de.jonte.chameleon.protocol.TagType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

internal suspend fun DeviceManager.handleIfLost(error: Throwable) {
    if (error is DeviceDisconnectedException) markLost()
}

class DeviceViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""

    val state = deviceManager.state
    val info = deviceManager.info
    val slots = deviceManager.slots
    val usbResults = deviceManager.usbResults
    val bleResults = deviceManager.bleResults
    val scanning = deviceManager.scanning
    val scanError = deviceManager.scanError

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _firmwareLatest = MutableStateFlow<String?>(null)
    val firmwareLatest: StateFlow<String?> = _firmwareLatest.asStateFlow()
    private val _firmwareUpdateAvailable = MutableStateFlow<Boolean?>(null)
    val firmwareUpdateAvailable: StateFlow<Boolean?> = _firmwareUpdateAvailable.asStateFlow()
    private val _firmwareCheckBusy = MutableStateFlow(false)
    val firmwareCheckBusy: StateFlow<Boolean> = _firmwareCheckBusy.asStateFlow()
    private var connectJob: Job? = null

    fun checkFirmwareUpdate() {
        if (_firmwareCheckBusy.value) return
        _firmwareCheckBusy.value = true
        viewModelScope.launch {
            try {
                val url = URL("https://api.github.com/repos/RfidResearchGroup/ChameleonUltra/releases/latest")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                val text = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val tag = Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1)
                _firmwareLatest.value = tag
                val current = info.value?.firmware?.toString()
                _firmwareUpdateAvailable.value = tag != null && current != null && tag.trimStart('v') != current.trimStart('v')
            } catch (e: Exception) {
                _firmwareLatest.value = null
                _firmwareUpdateAvailable.value = null
                _message.value = errors.of(e)
            } finally {
                _firmwareCheckBusy.value = false
            }
        }
    }

    fun scan() {
        _message.value = null
        deviceManager.startScan()
    }

    fun stopScan() = deviceManager.stopScan()

    fun connect(target: DeviceTarget) {
        if (connectJob?.isActive == true) return
        connectJob = viewModelScope.launch {
            _busy.value = true
            try {
                deviceManager.connect(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = errors.of(e)
            } finally {
                _busy.value = false
            }
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        viewModelScope.launch {
            deviceManager.stopScan()
            deviceManager.disconnect()
            _busy.value = false
        }
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                deviceManager.refreshInfo()
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun startEmulation() = setReaderMode(false)

    fun stopEmulation() = setReaderMode(true)

    private fun setReaderMode(reader: Boolean) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().setReaderMode(reader)
                deviceManager.refreshInfo()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun clearScanError() {
        deviceManager.scanError.value = null
    }

    fun dismissConnectionError() {
        deviceManager.clearConnectionError()
    }

    fun consumeMessage() {
        _message.value = null
    }

    private fun handle(e: Exception) {
        viewModelScope.launch { deviceManager.handleIfLost(e) }
        _message.value = errors.of(e)
    }
}

sealed interface SlotWriteState {
    data object Idle : SlotWriteState
    data class Running(val cardName: String, val progress: Float) : SlotWriteState
    data class Done(val cardName: String) : SlotWriteState
    data class Failed(val message: String) : SlotWriteState
    data object Cancelled : SlotWriteState
}

class SlotsViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: de.jonte.chameleon.data.CardStore,
    private val colorStore: de.jonte.chameleon.data.SlotColors,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""
    val slots = deviceManager.slots
    private val _cards = MutableStateFlow<List<SavedCard>>(emptyList())
    val cards: StateFlow<List<SavedCard>> = _cards.asStateFlow()
    private val _colors = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val colors: StateFlow<Map<Int, Int>> = _colors.asStateFlow()
    private val _writeState = MutableStateFlow<SlotWriteState>(SlotWriteState.Idle)
    val writeState: StateFlow<SlotWriteState> = _writeState.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private var writeJob: Job? = null
    private var copyJob: Job? = null

    fun refresh() {
        loadLocal()
        viewModelScope.launch {
            try {
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun loadLocal() {
        _cards.value = cardStore.load().sortedBy { it.name.lowercase() }
        _colors.value = (0 until 8).mapNotNull { i -> colorStore.get(i)?.let { i to it } }.toMap()
    }

    fun activate(slot: Int) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().setActiveSlot(slot)
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun setEnabled(slot: Int, frequency: Frequency, enabled: Boolean) {
        viewModelScope.launch {
            try {
                val c = deviceManager.requireClient()
                c.enableSlot(slot, frequency, enabled)
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun setType(slot: Int, frequency: Frequency, type: TagType) {
        viewModelScope.launch {
            try {
                val c = deviceManager.requireClient()
                c.setSlotType(slot, type)
                if (type != TagType.UNKNOWN) c.setSlotDefaultData(slot, type)
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun setName(slot: Int, frequency: Frequency, name: String) {
        viewModelScope.launch {
            try {
                val c = deviceManager.requireClient()
                c.setSlotName(slot, frequency, name.trim())
                c.saveSlotNicks()
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun setColor(slot: Int, color: Int?) {
        if (color == null) colorStore.clear(slot) else colorStore.set(slot, color)
        loadLocal()
    }

    fun clearSlot(slot: Int, frequency: Frequency) {
        viewModelScope.launch {
            try {
                val c = deviceManager.requireClient()
                c.deleteSlotInfo(slot, frequency)
                c.deleteSlotName(slot, frequency)
                c.saveSlotNicks()
                deviceManager.refreshSlots()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handle(e)
            }
        }
    }

    fun writeCardToSlot(slot: Int, card: SavedCard) {
        if (writeJob?.isActive == true) return
        _writeState.value = SlotWriteState.Running(card.name, 0f)
        writeJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val writer = CardWriter(client, CardReader(client))
                writer.writeToSlot(slot, card) { p ->
                    _writeState.value = SlotWriteState.Running(card.name, p.coerceIn(0f, 1f))
                }
                deviceManager.refreshSlots()
                _writeState.value = SlotWriteState.Done(card.name)
            } catch (e: CancellationException) {
                _writeState.value = SlotWriteState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _writeState.value = SlotWriteState.Failed(errors.of(e))
            }
        }
    }

    fun stopWrite() {
        if (_writeState.value is SlotWriteState.Running) _writeState.value = SlotWriteState.Cancelled
        writeJob?.cancel()
        writeJob = null
    }

    fun dismissWriteState() {
        if (_writeState.value !is SlotWriteState.Running) _writeState.value = SlotWriteState.Idle
    }

    data class SlotSnapshot(
        val type: TagType,
        val name: String,
        val enabled: Boolean,
        val color: Int?,
        val anti: HfCardData?,
        val classic: ByteArray?,
        val ultra: ByteArray?
    )

    private suspend fun readSnapshot(client: ChameleonClient, slot: Int, frequency: Frequency): SlotSnapshot {
        val isHf = frequency == Frequency.HF
        val st = slots.value.getOrNull(slot) ?: SlotState(slot)
        val type = if (isHf) st.hfType else st.lfType
        val name = if (isHf) st.hfName else st.lfName
        val enabled = if (isHf) st.hfEnabled else st.lfEnabled
        val color = colorStore.get(slot)
        var anti: HfCardData? = null
        var classic: ByteArray? = null
        var ultra: ByteArray? = null
        if (isHf && type.isHf && type != TagType.UNKNOWN) {
            client.setActiveSlot(slot)
            anti = try { client.getEmuAntiCollision() } catch (_: Exception) { null }
            try {
                when {
                    type.isMifareClassic -> classic = client.getClassicEmulatorBlocks(0, type.blockCount)
                    type.isUltralight -> ultra = client.getUltralightEmulatorPages(0, type.blockCount)
                }
            } catch (_: Exception) {
            }
        }
        return SlotSnapshot(type, name, enabled, color, anti, classic, ultra)
    }

    private suspend fun writeSnapshot(client: ChameleonClient, slot: Int, frequency: Frequency, snap: SlotSnapshot) {
        val isHf = frequency == Frequency.HF
        client.setSlotType(slot, snap.type)
        if (snap.type != TagType.UNKNOWN) client.setSlotDefaultData(slot, snap.type)
        client.setSlotName(slot, frequency, snap.name)
        client.enableSlot(slot, frequency, snap.enabled)
        if (snap.color == null) colorStore.clear(slot) else colorStore.set(slot, snap.color)
        if (isHf && snap.type.isHf && snap.type != TagType.UNKNOWN) {
            client.setActiveSlot(slot)
            snap.anti?.let { try { client.setEmuAntiCollision(it) } catch (_: Exception) {} }
            snap.classic?.let { try { client.setClassicEmulatorBlocks(0, it) } catch (_: Exception) {} }
            snap.ultra?.let { try { client.setUltralightEmulatorPages(0, it) } catch (_: Exception) {} }
        }
    }

    fun copySlot(source: Int, target: Int, frequency: Frequency) {
        if (source == target) {
            _message.value = t(R.string.vm_source_target_slots_differ)
            return
        }
        if (copyJob?.isActive == true) return
        copyJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val snap = readSnapshot(client, source, frequency)
                writeSnapshot(client, target, frequency, snap)
                client.saveSlotNicks()
                deviceManager.refreshSlots()
                loadLocal()
                _message.value = t(R.string.ui_8ab83c2e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _message.value = errors.of(e)
            }
        }
    }

    fun enableAll(enabled: Boolean) {
        viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                for (slot in 0 until 8) {
                    client.enableSlot(slot, Frequency.HF, enabled)
                    client.enableSlot(slot, Frequency.LF, enabled)
                }
                deviceManager.refreshSlots()
                loadLocal()
                _message.value = if (enabled) t(R.string.ui_a7c2f032) else t(R.string.ui_840dd529)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _message.value = errors.of(e)
            }
        }
    }

    fun swapSlots(a: Int, b: Int, frequency: Frequency) {
        if (a == b) {
            _message.value = t(R.string.vm_choose_two_slots)
            return
        }
        if (copyJob?.isActive == true) return
        copyJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val snapA = readSnapshot(client, a, frequency)
                val snapB = readSnapshot(client, b, frequency)
                writeSnapshot(client, a, frequency, snapB)
                writeSnapshot(client, b, frequency, snapA)
                client.saveSlotNicks()
                deviceManager.refreshSlots()
                loadLocal()
                _message.value = t(R.string.ui_1f927121)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _message.value = errors.of(e)
            }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    private fun handle(e: Exception) {
        viewModelScope.launch { deviceManager.handleIfLost(e) }
        _message.value = errors.of(e)
    }
}
