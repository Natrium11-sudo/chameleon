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

class T55xxViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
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
                _message.value = if (ok) "Block geschrieben." else "Schreiben fehlgeschlagen."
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
                _message.value = if (ok) "Passwortschutz entfernt (Block 7 auf 0 gesetzt)." else "Entfernen fehlgeschlagen."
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