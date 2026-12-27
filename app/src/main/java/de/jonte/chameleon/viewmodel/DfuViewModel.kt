package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.device.DeviceState
import de.jonte.chameleon.protocol.DfuClient
import de.jonte.chameleon.protocol.DfuObjectType
import de.jonte.chameleon.protocol.FirmwarePackage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DfuState {
    data object Idle : DfuState
    data object EnteringDfu : DfuState
    data object WaitingForDfu : DfuState
    data class Connected(val fileName: String?) : DfuState
    data class Flashing(val progress: Float, val phase: DfuPhase) : DfuState
    data object Done : DfuState
    data class Failed(val message: String) : DfuState
    data object Cancelled : DfuState
}

enum class DfuPhase { PREPARING, INIT_PACKET, APPLICATION, FINISHING }

class DfuViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    private val _state = MutableStateFlow<DfuState>(DfuState.Idle)
    val state: StateFlow<DfuState> = _state.asStateFlow()
    private val _fileName = MutableStateFlow<String?>(null)
    val fileName: StateFlow<String?> = _fileName.asStateFlow()
    private var pkg: FirmwarePackage? = null
    private var job: Job? = null
    private var cancelRequested = false

    /** Called by the UI whenever the shared device connection state changes. */
    fun onConnectionChanged(connected: Boolean, dfu: Boolean) {
        val current = _state.value
        if (current is DfuState.Flashing || current is DfuState.Done) return
        if (connected && dfu) {
            _state.value = if (pkg != null) DfuState.Connected(_fileName.value) else DfuState.WaitingForDfu
        } else if (current is DfuState.Connected) {
            _state.value = DfuState.WaitingForDfu
        }
    }

    fun enterDfu() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = DfuState.EnteringDfu
            try {
                val client = deviceManager.requireClient()
                client.enterDfuMode()
                delay(400)
                deviceManager.disconnect()
                _state.value = DfuState.WaitingForDfu
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DfuState.Failed(errors.of(e))
            }
        }
    }

    fun selectFirmware(fileName: String, bytes: ByteArray) {
        if (_state.value is DfuState.Flashing) return
        try {
            pkg = FirmwarePackage.fromZip(bytes)
            _fileName.value = fileName
            if (deviceManager.dfu && deviceManager.isConnected) {
                _state.value = DfuState.Connected(fileName)
            }
        } catch (e: Exception) {
            pkg = null
            _fileName.value = null
            _state.value = DfuState.Failed(errors.of(e))
        }
    }

    fun flash() {
        val firmware = pkg ?: return
        if (job?.isActive == true) return
        val transport = deviceManager.transport
        if (transport == null || !deviceManager.dfu || deviceManager.state.value !is DeviceState.Connected) {
            _state.value = DfuState.Failed(errors.noDfuConnectionText())
            return
        }
        cancelRequested = false
        _state.value = DfuState.Flashing(0f, DfuPhase.PREPARING)
        job = viewModelScope.launch {
            val dfu = DfuClient(transport, deviceManager.isBle, chunkDelayMs = if (deviceManager.isBle) 4 else 0)
            try {
                dfu.setPrn()
                dfu.getMtu()
                val total = (firmware.initPacket.size + firmware.application.size).toFloat()
                val initShare = firmware.initPacket.size / total
                dfu.flashObject(DfuObjectType.INIT_PACKET, firmware.initPacket, onProgress = { p ->
                    _state.value = DfuState.Flashing((initShare * p / 100f).coerceIn(0f, 1f), DfuPhase.INIT_PACKET)
                })
                dfu.flashObject(DfuObjectType.APPLICATION, firmware.application, onProgress = { p ->
                    _state.value = DfuState.Flashing((initShare + (1f - initShare) * p / 100f).coerceIn(0f, 1f), DfuPhase.APPLICATION)
                })
                _state.value = DfuState.Flashing(1f, DfuPhase.FINISHING)
                delay(600)
                deviceManager.disconnect()
                _state.value = DfuState.Done
            } catch (e: CancellationException) {
                _state.value = DfuState.Cancelled
                runCatching { deviceManager.disconnect() }
            } catch (e: Exception) {
                if (cancelRequested) {
                    _state.value = DfuState.Cancelled
                } else {
                    deviceManager.handleIfLost(e)
                    _state.value = DfuState.Failed(errors.of(e))
                }
                runCatching { deviceManager.disconnect() }
            }
        }
    }

    fun stop() {
        cancelRequested = true
        job?.cancel()
        job = null
        if (_state.value is DfuState.Flashing) {
            _state.value = DfuState.Cancelled
            viewModelScope.launch { runCatching { deviceManager.disconnect() } }
        }
    }

    fun reset() {
        if (_state.value is DfuState.Flashing) return
        pkg = null
        _fileName.value = null
        _state.value = if (deviceManager.dfu && deviceManager.isConnected) DfuState.WaitingForDfu else DfuState.Idle
    }
}

internal fun ErrorText.noDfuConnectionText(): String = of(NoDfuConnectionException())

class NoDfuConnectionException : Exception("NO_DFU")
