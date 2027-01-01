package de.jonte.chameleon.viewmodel

import android.content.Context
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore
import de.jonte.chameleon.protocol.Hex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class T55xxViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun writeBlock(blockText: String, wordText: String, passwordText: String, page1: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val block = blockText.toInt()
                val word = wordText.trim().toLong(16).toInt()
                val password = if (passwordText.isBlank()) null else Hex.decode(passwordText.trim())
                val ok = deviceManager.requireClient().t55xxWriteBlock(block, word, password, page1)
                _message.value = if (ok) t(R.string.ui_064f8498) else t(R.string.ui_f89bf61e)
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _message.value = errors.of(e)
            } finally {
                _busy.value = false
            }
        }
    }

    fun cleanPassword(currentPasswordText: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val current = if (currentPasswordText.isBlank()) null else Hex.decode(currentPasswordText.trim())
                // Schreibe Block 7 auf 0 und deaktiviere Passwortschutz (kein neues Passwort).
                val ok = deviceManager.requireClient().t55xxWriteBlock(7, 0, null, false)
                _message.value = if (ok) t(R.string.ui_79ae9039) else t(R.string.ui_4e17ff6f)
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