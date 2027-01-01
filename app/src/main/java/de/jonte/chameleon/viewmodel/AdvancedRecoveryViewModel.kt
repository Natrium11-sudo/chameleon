package de.jonte.chameleon.viewmodel

import android.content.Context
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.crypto.recovery32
import de.jonte.chameleon.protocol.toUIntBE
import de.jonte.chameleon.protocol.toHex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AdvancedRecoveryState {
    data object Idle : AdvancedRecoveryState
    data class Running(val message: String) : AdvancedRecoveryState
    data class Done(val message: String) : AdvancedRecoveryState
    data class Failed(val message: String) : AdvancedRecoveryState
}

class AdvancedRecoveryViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""

    private val _state = MutableStateFlow<AdvancedRecoveryState>(AdvancedRecoveryState.Idle)
    val state: StateFlow<AdvancedRecoveryState> = _state.asStateFlow()

    private val _mfkeyResult = MutableStateFlow<String?>(null)
    val mfkeyResult: StateFlow<String?> = _mfkeyResult.asStateFlow()
    private val _mfkeyCount = MutableStateFlow(0)
    val mfkeyCount: StateFlow<Int> = _mfkeyCount.asStateFlow()

    private val _darksideResult = MutableStateFlow<String?>(null)
    val darksideResult: StateFlow<String?> = _darksideResult.asStateFlow()
    private val _nestedResult = MutableStateFlow<String?>(null)
    val nestedResult: StateFlow<String?> = _nestedResult.asStateFlow()
    private val _staticNestedResult = MutableStateFlow<String?>(null)
    val staticNestedResult: StateFlow<String?> = _staticNestedResult.asStateFlow()
    private val _hardnestedResult = MutableStateFlow<String?>(null)
    val hardnestedResult: StateFlow<String?> = _hardnestedResult.asStateFlow()
    private val _encNestedResult = MutableStateFlow<String?>(null)
    val encNestedResult: StateFlow<String?> = _encNestedResult.asStateFlow()

    fun enableMfkeyDetection(enabled: Boolean) {
        viewModelScope.launch {
            try {
                deviceManager.requireClient().mf1SetDetectionEnable(enabled)
                _state.value = AdvancedRecoveryState.Done(if (enabled) t(R.string.vm_live_detection_enabled) else t(R.string.vm_live_detection_disabled))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun refreshMfkeyCount() {
        viewModelScope.launch {
            try {
                _mfkeyCount.value = deviceManager.requireClient().mf1GetDetectionCount()
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun computeMfkey() {
        viewModelScope.launch {
            _state.value = AdvancedRecoveryState.Running(t(R.string.vm_calc_keys))
            try {
                val client = deviceManager.requireClient()
                val count = client.mf1GetDetectionCount()
                _mfkeyCount.value = count
                if (count < 2) {
                    _state.value = AdvancedRecoveryState.Failed(t(R.string.vm_no_nonces))
                    return@launch
                }
                val logs = client.mf1GetDetectionLog(0)
                // group by block + key type
                val groups = logs.groupBy { it.block to it.keyType }
                var found: String? = null
                for ((_, entries) in groups) {
                    if (entries.size < 2) continue
                    val a = entries[0]
                    val b = entries[1]
                    val key = recovery32(
                        a.uid.toUIntBE(),
                        a.nt.toUIntBE(),
                        a.nr.toUIntBE(),
                        a.ar.toUIntBE(),
                        b.nt.toUIntBE(),
                        b.nr.toUIntBE(),
                        b.ar.toUIntBE()
                    )
                    if (key != 0uL) {
                        found = key.toString(16).padStart(12, '0')
                        break
                    }
                }
                _mfkeyResult.value = found ?: t(R.string.vm_no_key)
                _state.value = AdvancedRecoveryState.Done(t(R.string.vm_finished))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun runDarkside(blockTarget: Int, typeTarget: Int, firstRecover: Int, syncMax: Int) {
        viewModelScope.launch {
            _state.value = AdvancedRecoveryState.Running(t(R.string.vm_darkside_running))
            try {
                val r = deviceManager.requireClient().mf1DarksideAcquire(blockTarget, typeTarget, firstRecover, syncMax)
                val d = r.data
                _darksideResult.value = if (d == null) "Status ${r.status}" else "UID ${d.uid.toHex()} NT1 ${d.nt1.toHex()} par ${d.par} ks1 ${d.ks1} nr ${d.nr} ar ${d.ar}"
                _state.value = AdvancedRecoveryState.Done(t(R.string.vm_finished))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun runNested(blockKnown: Int, typeKnown: Int, keyKnown: ByteArray, blockTarget: Int, typeTarget: Int) {
        viewModelScope.launch {
            _state.value = AdvancedRecoveryState.Running(t(R.string.vm_nested_running))
            try {
                val r = deviceManager.requireClient().mf1NestedAcquire(blockKnown, typeKnown, keyKnown, blockTarget, typeTarget)
                _nestedResult.value = r.joinToString("\n") { "nt ${it.nt.toHex()} nt_enc ${it.ntEnc.toHex()} par ${it.parity}" }
                _state.value = AdvancedRecoveryState.Done(t(R.string.vm_finished))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun runStaticNested(blockKnown: Int, typeKnown: Int, keyKnown: ByteArray, blockTarget: Int, typeTarget: Int) {
        viewModelScope.launch {
            _state.value = AdvancedRecoveryState.Running(t(R.string.vm_static_nested_running))
            try {
                val r = deviceManager.requireClient().mf1StaticNestedAcquire(blockKnown, typeKnown, keyKnown, blockTarget, typeTarget)
                _staticNestedResult.value = "UID ${r.uid.toHex()} · ${r.nts.size} Nonces"
                _state.value = AdvancedRecoveryState.Done(t(R.string.vm_finished))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun runHardnested(slow: Boolean, blockKnown: Int, typeKnown: Int, keyKnown: ByteArray, blockTarget: Int, typeTarget: Int) {
        viewModelScope.launch {
            _state.value = AdvancedRecoveryState.Running(t(R.string.vm_hardnested_running))
            try {
                val r = deviceManager.requireClient().mf1HardnestedAcquire(slow, blockKnown, typeKnown, keyKnown, blockTarget, typeTarget)
                _hardnestedResult.value = r.toHex()
                _state.value = AdvancedRecoveryState.Done(t(R.string.vm_finished))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun runEncNested(backdoorKey: ByteArray, sectorCount: Int, startingSector: Int) {
        viewModelScope.launch {
            _state.value = AdvancedRecoveryState.Running(t(R.string.vm_enc_nested_running))
            try {
                val r = deviceManager.requireClient().mf1EncNestedAcquire(backdoorKey, sectorCount, startingSector)
                _encNestedResult.value = r.toHex()
                _state.value = AdvancedRecoveryState.Done(t(R.string.vm_finished))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = AdvancedRecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun reset() { _state.value = AdvancedRecoveryState.Idle }
}