package de.jonte.chameleon.viewmodel

import android.content.Context
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.data.KeyBankStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.DefaultKeys
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.toHex
import de.jonte.chameleon.protocol.KeyDictionary
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class KeyCrackResult(val sectorOrBlock: String, val keyType: Char?, val key: String)

sealed interface KeyCrackState {
    data object Idle : KeyCrackState
    data class Running(val message: String, val progress: Float) : KeyCrackState
    data class Done(val message: String) : KeyCrackState
    data class Failed(val message: String) : KeyCrackState
}

class KeyCrackViewModel(
    private val deviceManager: DeviceManager,
    private val dictionaryStore: DictionaryStore,
    private val keyBankStore: KeyBankStore,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private val _state = MutableStateFlow<KeyCrackState>(KeyCrackState.Idle)
    val state: StateFlow<KeyCrackState> = _state.asStateFlow()
    private val _results = MutableStateFlow<List<KeyCrackResult>>(emptyList())
    val results: StateFlow<List<KeyCrackResult>> = _results.asStateFlow()
    private val _dictionaries = MutableStateFlow<List<KeyDictionary>>(emptyList())
    val dictionaries: StateFlow<List<KeyDictionary>> = _dictionaries.asStateFlow()
    private var job: Job? = null

    init { reloadDictionaries() }

    fun reloadDictionaries() {
        _dictionaries.value = listOf(DefaultKeys.builtInDictionary) + dictionaryStore.loadUser()
    }

    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""

    fun stop() { job?.cancel(); job = null; _state.value = KeyCrackState.Idle }

    fun crackSectors(dictionaryId: String) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = KeyCrackState.Running(t(R.string.vm_check_sectors), 0f)
            _results.value = emptyList()
            try {
                val dict = _dictionaries.value.firstOrNull { it.id == dictionaryId } ?: return@launch
                val keys = dict.keys.mapNotNull { runCatching { Hex.decode(it) }.getOrNull() }
                if (keys.isEmpty()) { _state.value = KeyCrackState.Failed(t(R.string.vm_no_keys)); return@launch }
                val mask = ByteArray(10) // all sectors
                _state.value = KeyCrackState.Running(t(R.string.vm_check_n_keys, keys.size), 0.2f)
                val found = deviceManager.requireClient().mf1CheckKeysOfSectors(mask, keys)
                val out = mutableListOf<KeyCrackResult>()
                for ((idx, key) in found) {
                    val sector = idx / 2
                    val type = if (idx % 2 == 0) 'A' else 'B'
                    out.add(KeyCrackResult(t(R.string.vm_sector, sector), type, key.toHex()))
                    saveKey(key.toHex())
                }
                _results.value = out
                _state.value = KeyCrackState.Done(t(R.string.vm_found_n_keys, out.size))
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = KeyCrackState.Failed(errors.of(e))
            } finally {
                job = null
            }
        }
    }

    fun crackBlock(dictionaryId: String, block: Int, keyType: Char) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = KeyCrackState.Running(t(R.string.vm_check_block, block), 0f)
            _results.value = emptyList()
            try {
                val dict = _dictionaries.value.firstOrNull { it.id == dictionaryId } ?: return@launch
                val keys = dict.keys.mapNotNull { runCatching { Hex.decode(it) }.getOrNull() }
                if (keys.isEmpty()) { _state.value = KeyCrackState.Failed(t(R.string.vm_no_keys)); return@launch }
                _state.value = KeyCrackState.Running(t(R.string.vm_check_n_keys, keys.size), 0.2f)
                val kt = if (keyType == 'A') 0 else 1
                val found = deviceManager.requireClient().mf1CheckKeysOnBlock(block, kt, keys)
                if (found != null) {
                    val res = KeyCrackResult("Block $block", keyType, found.toHex())
                    _results.value = listOf(res)
                    saveKey(found.toHex())
                    _state.value = KeyCrackState.Done(t(R.string.vm_key_found))
                } else {
                    _state.value = KeyCrackState.Done(t(R.string.vm_no_key))
                }
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = KeyCrackState.Failed(errors.of(e))
            } finally {
                job = null
            }
        }
    }

    private fun saveKey(hex: String) {
        try {
            val list = keyBankStore.loadHistory().toMutableList()
            if (hex !in list) list.add(hex)
            keyBankStore.saveHistory(list)
        } catch (_: Exception) { }
    }

    fun reset() { _state.value = KeyCrackState.Idle; _results.value = emptyList() }
}