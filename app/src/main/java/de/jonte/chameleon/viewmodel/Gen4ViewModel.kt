package de.jonte.chameleon.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.toHex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface Gen4State {
    data object Idle : Gen4State
    data class Running(val message: String) : Gen4State
    data class Done(val message: String) : Gen4State
    data class Failed(val message: String) : Gen4State
}

class Gen4ViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""
    private val _state = MutableStateFlow<Gen4State>(Gen4State.Idle)
    val state: StateFlow<Gen4State> = _state.asStateFlow()
    private val _result = MutableStateFlow<String?>(null)
    val result: StateFlow<String?> = _result.asStateFlow()

    fun send(hex: String) {
        viewModelScope.launch {
            _state.value = Gen4State.Running(t(R.string.ui_0d81c1b2))
            try {
                val resp = deviceManager.requireClient().send14ARaw(Hex.decode(hex.trim()), appendCrc = false, autoSelect = true, checkResponseCrc = false)
                _result.value = resp.toHex(spaced = true)
                _state.value = Gen4State.Done(t(R.string.vm_response_bytes, resp.size))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = Gen4State.Failed(errors.of(e))
            }
        }
    }

    fun reset() { _state.value = Gen4State.Idle }
}