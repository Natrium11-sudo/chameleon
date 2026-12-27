package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.HfConfig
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

    private val _animationMode = MutableStateFlow(0)
    val animationMode: StateFlow<Int> = _animationMode.asStateFlow()

    private val _buttonA = MutableStateFlow(0)
    val buttonA: StateFlow<Int> = _buttonA.asStateFlow()
    private val _buttonB = MutableStateFlow(0)
    val buttonB: StateFlow<Int> = _buttonB.asStateFlow()
    private val _buttonALong = MutableStateFlow(0)
    val buttonALong: StateFlow<Int> = _buttonALong.asStateFlow()
    private val _buttonBLong = MutableStateFlow(0)
    val buttonBLong: StateFlow<Int> = _buttonBLong.asStateFlow()

    private val _bleKey = MutableStateFlow("")
    val bleKey: StateFlow<String> = _bleKey.asStateFlow()
    private val _blePairingEnabled = MutableStateFlow(true)
    val blePairingEnabled: StateFlow<Boolean> = _blePairingEnabled.asStateFlow()

    private val _hfConfig = MutableStateFlow<HfConfig?>(null)
    val hfConfig: StateFlow<HfConfig?> = _hfConfig.asStateFlow()

    fun load() {
        viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                _animationMode.value = client.getAnimationMode()
                _buttonA.value = client.getButtonPressConfig(65)
                _buttonB.value = client.getButtonPressConfig(66)
                _buttonALong.value = client.getLongButtonPressConfig(65)
                _buttonBLong.value = client.getLongButtonPressConfig(66)
                _bleKey.value = runCatching { client.getBlePairingKey() }.getOrDefault("")
                _blePairingEnabled.value = runCatching { client.getBlePairingEnable() }.getOrDefault(true)
                _hfConfig.value = runCatching { client.getHfConfig() }.getOrNull()
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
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

    fun factoryReset() {
        _state.value = DeviceSettingsState.Running("Werksreset läuft…")
        viewModelScope.launch {
            try {
                deviceManager.requireClient().resetSettings()
                deviceManager.refreshInfo()
                deviceManager.refreshSlots()
                load()
                _state.value = DeviceSettingsState.Done("Geräte-Einstellungen zurückgesetzt.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun wipeAllData() {
        _state.value = DeviceSettingsState.Running("Lösche alle Nutzerdaten…")
        viewModelScope.launch {
            try {
                deviceManager.requireClient().wipeAllData()
                _state.value = DeviceSettingsState.Done("Alle Nutzerdaten gelöscht.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun setAnimationMode(mode: Int) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().setAnimationMode(mode)
                _animationMode.value = mode
                _state.value = DeviceSettingsState.Done("Einstellung gespeichert.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun setButton(button: Int, isLong: Boolean, function: Int) {
        viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                if (isLong) client.setLongButtonPressConfig(button, function) else client.setButtonPressConfig(button, function)
                if (button == 65) {
                    if (isLong) _buttonALong.value = function else _buttonA.value = function
                } else {
                    if (isLong) _buttonBLong.value = function else _buttonB.value = function
                }
                _state.value = DeviceSettingsState.Done("Einstellung gespeichert.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun setBleKey(key: String) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().setBlePairingKey(key)
                _bleKey.value = key
                _state.value = DeviceSettingsState.Done("Einstellung gespeichert.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun setBlePairingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().setBlePairingEnable(enabled)
                _blePairingEnabled.value = enabled
                _state.value = DeviceSettingsState.Done("Einstellung gespeichert.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun deleteBonds() {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().deleteAllBleBonds()
                _state.value = DeviceSettingsState.Done("Alle Bluetooth-Bindungen gelöscht.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun setHfConfig(config: HfConfig) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().setHfConfig(config)
                _hfConfig.value = config
                _state.value = DeviceSettingsState.Done("Einstellung gespeichert.")
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = DeviceSettingsState.Failed(errors.of(e))
            }
        }
    }

    fun reset() { _state.value = DeviceSettingsState.Idle }
}