package de.jonte.chameleon.viewmodel

import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.ErrorText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class LfAnalysisViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    private val _samples = MutableStateFlow<ByteArray?>(null)
    val samples: StateFlow<ByteArray?> = _samples.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun capture(timeoutMs: Int) {
        viewModelScope.launch {
            _busy.value = true
            try {
                _samples.value = deviceManager.requireClient().lfSniff(timeoutMs)
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _message.value = errors.of(e)
            } finally {
                _busy.value = false
            }
        }
    }

    fun readAdc() {
        viewModelScope.launch {
            _busy.value = true
            try {
                _samples.value = deviceManager.requireClient().adcGenericRead()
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