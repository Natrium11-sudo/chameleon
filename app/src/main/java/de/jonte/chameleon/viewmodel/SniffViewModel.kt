package de.jonte.chameleon.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.toHex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface SniffState {
    data object Idle : SniffState
    data class Running(val message: String) : SniffState
    data class Done(val message: String) : SniffState
    data class Failed(val message: String) : SniffState
}

class SniffViewModel(
    private val context: Context,
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    private val _state = MutableStateFlow<SniffState>(SniffState.Idle)
    val state: StateFlow<SniffState> = _state.asStateFlow()
    private val _data = MutableStateFlow<ByteArray?>(null)
    val data: StateFlow<ByteArray?> = _data.asStateFlow()
    private val _exportPath = MutableStateFlow<String?>(null)
    val exportPath: StateFlow<String?> = _exportPath.asStateFlow()

    fun sniffHf(durationMs: Int) {
        viewModelScope.launch {
            _state.value = SniffState.Running("HF-Sniffing…")
            try {
                val bytes = deviceManager.requireClient().hf14aSniff(durationMs)
                _data.value = bytes
                _state.value = SniffState.Done("HF-Mitschnitt: ${bytes.size} Bytes.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = SniffState.Failed(errors.of(e))
            }
        }
    }

    fun sniffLf(durationMs: Int) {
        viewModelScope.launch {
            _state.value = SniffState.Running("LF-Sniffing…")
            try {
                val bytes = deviceManager.requireClient().lfSniff(durationMs)
                _data.value = bytes
                _state.value = SniffState.Done("LF-Mitschnitt: ${bytes.size} Bytes.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = SniffState.Failed(errors.of(e))
            }
        }
    }

    fun export() {
        val bytes = _data.value ?: return
        try {
            val dir = File(context.filesDir, "exports")
            dir.mkdirs()
            val file = File(dir, "sniff_${System.currentTimeMillis()}.bin")
            file.writeBytes(bytes)
            _exportPath.value = file.absolutePath
        } catch (e: Exception) {
            _exportPath.value = "Export fehlgeschlagen: ${e.message}"
        }
    }

    fun reset() { _state.value = SniffState.Idle }
}