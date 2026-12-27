package de.jonte.chameleon.viewmodel

import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.ErrorText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class HfSniffViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    private val _data = MutableStateFlow<ByteArray?>(null)
    val data: StateFlow<ByteArray?> = _data.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun capture(timeoutMs: Int) {
        viewModelScope.launch {
            _busy.value = true
            try {
                _data.value = deviceManager.requireClient().hf14aSniff(timeoutMs)
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _message.value = errors.of(e)
            } finally {
                _busy.value = false
            }
        }
    }

    fun consumeMessage() { _message.value = null }
}