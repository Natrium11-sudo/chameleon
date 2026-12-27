package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.DefaultKeys
import de.jonte.chameleon.protocol.KeyRecovery
import de.jonte.chameleon.protocol.KeyDictionary
import de.jonte.chameleon.protocol.SavedCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface RecoveryState {
    data object Idle : RecoveryState
    data object Scanning : RecoveryState
    data class Running(
        val cardName: String,
        val keysFound: Int,
        val totalSlots: Int,
        val keysChecked: Int,
        val totalKeys: Int
    ) : RecoveryState
    data class Done(
        val card: SavedCard,
        val keysFound: Int,
        val totalSlots: Int,
        val keysChecked: Int,
        val totalKeys: Int,
        val saved: Boolean = false
    ) : RecoveryState
    data class Failed(val message: String) : RecoveryState
    data object Cancelled : RecoveryState
}

class RecoveryViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: CardStore,
    private val dictionariesProvider: () -> List<KeyDictionary>,
    private val errors: ErrorText
) : ViewModel() {
    private val _state = MutableStateFlow<RecoveryState>(RecoveryState.Idle)
    val state: StateFlow<RecoveryState> = _state.asStateFlow()
    private val _dictionaries = MutableStateFlow(dictionariesProvider())
    val dictionaries: StateFlow<List<KeyDictionary>> = _dictionaries.asStateFlow()
    private val _selected = MutableStateFlow<Set<String>>(setOf(DefaultKeys.BUILTIN_DICTIONARY_ID))
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()
    private var job: Job? = null

    fun reloadDictionaries() {
        _dictionaries.value = dictionariesProvider()
        val ids = _dictionaries.value.map { it.id }.toSet()
        _selected.value = _selected.value.intersect(ids).ifEmpty { setOf(DefaultKeys.BUILTIN_DICTIONARY_ID) }
    }

    fun toggleDictionary(id: String) {
        val current = _selected.value
        _selected.value = if (current.contains(id)) current - id else current + id
    }

    fun start() {
        if (job?.isActive == true) return
        val selectedIds = _selected.value
        val keyBytes = DefaultKeys.toKeyBytes(_dictionaries.value.filter { it.id in selectedIds })
        _state.value = RecoveryState.Scanning
        job = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val reader = CardReader(client)
                val scan = reader.scanHf()
                if (scan == null) {
                    _state.value = RecoveryState.Failed(errors.noCardText())
                    return@launch
                }
                if (!scan.tagType.isMifareClassic) {
                    _state.value = RecoveryState.Failed(errors.noClassicText())
                    return@launch
                }
                val totalSlots = scan.sectorCount * 2
                _state.value = RecoveryState.Running("", 0, totalSlots, 0, keyBytes.size)
                val recovery = KeyRecovery(client, isBle = deviceManager.isBle)
                val result = recovery.recover(scan.sectorCount, keyBytes) { p ->
                    _state.value = RecoveryState.Running("", p.found, totalSlots, p.keysChecked, p.totalKeys)
                }
                _state.value = RecoveryState.Running("", result.keys.size, totalSlots, result.keysChecked, result.totalKeys)
                val card = reader.readHfDump(scan, result.keys)
                _state.value = RecoveryState.Done(card, result.keys.size, totalSlots, result.keysChecked, result.totalKeys)
            } catch (e: CancellationException) {
                _state.value = RecoveryState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = RecoveryState.Failed(errors.of(e))
            }
        }
    }

    fun stop() {
        val cur = _state.value
        if (cur is RecoveryState.Scanning || cur is RecoveryState.Running) _state.value = RecoveryState.Cancelled
        job?.cancel()
        job = null
    }

    fun reset() {
        if (_state.value !is RecoveryState.Running && _state.value !is RecoveryState.Scanning) {
            _state.value = RecoveryState.Idle
        }
    }

    fun saveResult(name: String) {
        val done = _state.value as? RecoveryState.Done ?: return
        withContextSave(done, name)
    }

    private fun withContextSave(done: RecoveryState.Done, name: String) {
        viewModelScope.launch {
            val saved = done.card.copy(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                createdAt = System.currentTimeMillis()
            )
            val list = withContext(Dispatchers.IO) { cardStore.load().toMutableList() }
            list.add(saved)
            withContext(Dispatchers.IO) { cardStore.save(list) }
            _state.value = done.copy(card = saved, saved = true)
        }
    }
}

internal fun ErrorText.noClassicText(): String = of(NoClassicCardException())

class NoClassicCardException : Exception("NO_CLASSIC")
