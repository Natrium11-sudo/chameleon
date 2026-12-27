package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DeviceSettingsState {
    data object Idle : DeviceSettingsState
    data class Running(val message: String) : DeviceSettingsState
    data class Done(val message: String) : DeviceSettingsState
    data class Failed(val message: String) : DeviceSettingsState
}

class DeviceSettingsViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText
) : ViewModel() {
    private val _state = MutableStateFlow<DeviceSettingsState>(DeviceSettingsState.Idle)
    val state: StateFlow<DeviceSettingsState> = _state.asStateFlow()

    fun factoryReset() {
        _state.value = DeviceSettingsState.Running("Werksreset läuft…")
        viewModelScope.launch {
            try {
                deviceManager.requireClient().resetSettings()
                deviceManager.refreshInfo()
                deviceManager.refreshSlots()
                _state.value = DeviceSettingsState.Done("Geräte-Einstellungen zurückgesetzt.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun saveSettings() {
        _state.value = DeviceSettingsState.Running("Speichere…")
        viewModelScope.launch {
            try {
                deviceManager.requireClient().saveSettings()
                _state.value = DeviceSettingsState.Done("Einstellungen gespeichert.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun reset() { _state.value = DeviceSettingsState.Idle }
}
