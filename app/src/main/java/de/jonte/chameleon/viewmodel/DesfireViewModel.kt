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

sealed interface DesfireState {
    data object Idle : DesfireState
    data class Running(val message: String) : DesfireState
    data class Done(val message: String) : DesfireState
    data class Failed(val message: String) : DesfireState
}

class DesfireViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""
    private val _state = MutableStateFlow<DesfireState>(DesfireState.Idle)
    val state: StateFlow<DesfireState> = _state.asStateFlow()
    private val _result = MutableStateFlow<String?>(null)
    val result: StateFlow<String?> = _result.asStateFlow()

    private suspend fun run(label: String, data: ByteArray) {
        _state.value = DesfireState.Running(label)
        try {
            val resp = deviceManager.requireClient().send14ARaw(data, appendCrc = false, autoSelect = true, checkResponseCrc = false)
            _result.value = resp.toHex(spaced = true)
            _state.value = DesfireState.Done(t(R.string.vm_result_label_bytes, label, resp.size))
        } catch (e: Exception) {
            deviceManager.handleIfLost(e)
            _state.value = DesfireState.Failed(errors.of(e))
        }
    }

    fun sendApdu(hex: String) = viewModelScope.launch { run("APDU", Hex.decode(hex.trim())) }
    fun getApplications() = viewModelScope.launch { run("GetApplications", hexToBytes("906A000000")) }
    fun getFileIds(aidHex: String) = viewModelScope.launch {
        val aid = Hex.decode(aidHex.trim())
        run("GetFileIDs", byteArrayOf(0x90.toByte(), 0x6F.toByte(), 0x00, 0x00, aid.size.toByte()) + aid + byteArrayOf(0x00))
    }
    fun readFile(fileNo: Int, offset: Int, length: Int) = viewModelScope.launch {
        val payload = byteArrayOf(fileNo.toByte()) + intTo3(offset) + intTo3(length)
        run("ReadData", byteArrayOf(0x90.toByte(), 0xBD.toByte(), 0x00, 0x00, 0x07.toByte()) + payload + byteArrayOf(0x00))
    }
    fun writeFile(fileNo: Int, offset: Int, dataHex: String) = viewModelScope.launch {
        val data = Hex.decode(dataHex.trim())
        val payload = byteArrayOf(fileNo.toByte()) + intTo3(offset) + intTo3(data.size) + data
        run("WriteData", byteArrayOf(0x90.toByte(), 0x3D.toByte(), 0x00, 0x00, payload.size.toByte()) + payload + byteArrayOf(0x00))
    }
    fun authenticate(keyNo: Int) = viewModelScope.launch {
        run("Authenticate", byteArrayOf(0x90.toByte(), 0x0A.toByte(), 0x00, 0x00, 0x01.toByte(), keyNo.toByte(), 0x00))
    }

    private fun intTo3(v: Int): ByteArray = byteArrayOf(((v shr 16) and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(), (v and 0xFF).toByte())
    private fun hexToBytes(s: String): ByteArray = Hex.decode(s)
    fun reset() { _state.value = DesfireState.Idle }
}