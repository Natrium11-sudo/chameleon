package de.jonte.chameleon.viewmodel

import android.content.Context
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.toHex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UltralightCState {
    data object Idle : UltralightCState
    data class Running(val message: String) : UltralightCState
    data class Done(val message: String) : UltralightCState
    data class Failed(val message: String) : UltralightCState
}

class UltralightCViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""

    private val _state = MutableStateFlow<UltralightCState>(UltralightCState.Idle)
    val state: StateFlow<UltralightCState> = _state.asStateFlow()
    private val _result = MutableStateFlow<String?>(null)
    val result: StateFlow<String?> = _result.asStateFlow()

    fun auth(keyHex: String) {
        viewModelScope.launch {
            _state.value = UltralightCState.Running(t(R.string.ui_84297077))
            try {
                val key = Hex.decode(keyHex.trim())
                val ok = deviceManager.requireClient().mf0UlcAuth(key)
                _result.value = if (ok) t(R.string.ui_dd8222b0) else t(R.string.ui_e77b4f6a)
                _state.value = if (ok) UltralightCState.Done("Fertig") else UltralightCState.Failed(t(R.string.ui_e77b4f6a))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = UltralightCState.Failed(errors.of(e))
            }
        }
    }

    fun read(keyHex: String, page: Int, count: Int) {
        viewModelScope.launch {
            _state.value = UltralightCState.Running(t(R.string.ui_15189b48))
            try {
                val key = Hex.decode(keyHex.trim())
                val data = deviceManager.requireClient().mf0UlcRead(key, page, count)
                _result.value = data.toHex(spaced = true)
                _state.value = UltralightCState.Done(t(R.string.vm_read_bytes, data.size))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = UltralightCState.Failed(errors.of(e))
            }
        }
    }

    fun write(keyHex: String, page: Int, dataHex: String) {
        viewModelScope.launch {
            _state.value = UltralightCState.Running(t(R.string.ui_a35c8073))
            try {
                val key = Hex.decode(keyHex.trim())
                val data = Hex.decode(dataHex.trim())
                deviceManager.requireClient().mf0UlcWrite(key, page, data)
                _result.value = t(R.string.vm_written)
                _state.value = UltralightCState.Done(t(R.string.vm_written))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = UltralightCState.Failed(errors.of(e))
            }
        }
    }

    fun setKey(oldKeyHex: String, newKeyHex: String) {
        viewModelScope.launch {
            _state.value = UltralightCState.Running(t(R.string.vm_change_keys))
            try {
                val oldKey = Hex.decode(oldKeyHex.trim())
                val newKey = Hex.decode(newKeyHex.trim())
                deviceManager.requireClient().mf0UlcSetKey(oldKey, newKey)
                _result.value = t(R.string.vm_keys_changed)
                _state.value = UltralightCState.Done(t(R.string.vm_keys_changed))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = UltralightCState.Failed(errors.of(e))
            }
        }
    }

    fun reset() { _state.value = UltralightCState.Idle }
}