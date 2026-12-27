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

class DeviceCommandViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    data class Result(val command: Int, val status: Int, val data: ByteArray)

    private val _result = MutableStateFlow<Result?>(null)
    val result: StateFlow<Result?> = _result.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun send(commandText: String, dataHex: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val cmd = commandText.trim().toInt()
                val data = if (dataHex.isBlank()) null else Hex.decode(dataHex.trim())
                val r = deviceManager.requireClient().send(cmd, data)
                _result.value = Result(r.command, r.status, r.data)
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