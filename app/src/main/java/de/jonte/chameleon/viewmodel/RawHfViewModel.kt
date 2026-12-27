package de.jonte.chameleon.viewmodel

import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.protocol.Hex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class RawHfViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    private val _response = MutableStateFlow<ByteArray?>(null)
    val response: StateFlow<ByteArray?> = _response.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun send(
        dataHex: String,
        respTimeoutMs: Int,
        appendCrc: Boolean,
        autoSelect: Boolean,
        keepRfField: Boolean,
        activateRfField: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val data = Hex.decode(dataHex.trim())
                val resp = deviceManager.requireClient().send14ARaw(
                    data = data,
                    respTimeoutMs = respTimeoutMs,
                    appendCrc = appendCrc,
                    autoSelect = autoSelect,
                    keepRfField = keepRfField,
                    activateRfField = activateRfField
                )
                _response.value = resp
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