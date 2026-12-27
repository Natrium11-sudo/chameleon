package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.data.IdLogStore
import de.jonte.chameleon.data.SavedCard
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.TagType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySort { NAME, DATE, FAVORITE }

sealed class LibraryOpState {
    object Idle : LibraryOpState()
    data class Running(val target: WriteTarget, val cardName: String, val progress: Float) : LibraryOpState()
    data class Done(val target: WriteTarget, val cardName: String, val written: Int, val failed: Int) : LibraryOpState()
    data class Failed(val message: String) : LibraryOpState()
    object Cancelled : LibraryOpState()
}

enum class WriteTarget { SLOT, CARD }

class LibraryViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: CardStore,
    private val errors: (Throwable) -> String
) : ViewModel() {
    private val _cards = MutableStateFlow(cardStore.load())
    val cards: StateFlow<List<SavedCard>> = _cards.asStateFlow()
    val query = MutableStateFlow("")
    val tagFilter = MutableStateFlow<String?>(null)
    val sortMode = MutableStateFlow("date")
    private val _op = MutableStateFlow<LibraryOpState>(LibraryOpState.Idle)
    val op: StateFlow<LibraryOpState> = _op.asStateFlow()

    val filtered: StateFlow<List<SavedCard>> = combine(_cards, query, tagFilter, sortMode) { list, q, tag, sort ->
        val filtered = list.filter { c ->
            (q.isBlank() || c.name.contains(q, ignoreCase = true) || c.uidHex.contains(q, ignoreCase = true) || c.tags.any { it.contains(q, ignoreCase = true) }) &&
                (tag == null || c.tags.contains(tag))
        }
        when (sort) {
            "name" -> filtered.sortedBy { it.name.lowercase() }
            "favorite" -> filtered.sortedWith(compareByDescending { it.favorite }.thenBy { it.name.lowercase() })
            else -> filtered.sortedByDescending { it.createdAt }
        }
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    val allTags: StateFlow<List<String>> = _cards.map { cards -> cards.flatMap { it.tags }.distinct().sorted() }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    fun reload() { _cards.value = cardStore.load() }

    fun save(card: SavedCard) {
        val list = _cards.value.toMutableList()
        val idx = list.indexOfFirst { it.id == card.id }
        if (idx >= 0) list[idx] = card else list.add(0, card)
        _cards.value = list
        cardStore.save(list)
    }

    fun delete(id: String) {
        val list = _cards.value.filterNot { it.id == id }
        _cards.value = list
        cardStore.save(list)
    }

    fun toggleFavorite(id: String) {
        val list = _cards.value.map { if (it.id == id) it.copy(favorite = !it.favorite) else it }
        _cards.value = list
        cardStore.save(list)
    }

    fun toggleTag(id: String, tag: String) {
        val list = _cards.value.map { c ->
            if (c.id == id) {
                val tags = if (c.tags.contains(tag)) c.tags - tag else c.tags + tag
                c.copy(tags = tags)
            } else c
        }
        _cards.value = list
        cardStore.save(list)
    }

    fun setTags(id: String, tags: List<String>) {
        val list = _cards.value.map { if (it.id == id) it.copy(tags = tags.distinct()) else it }
        _cards.value = list
        cardStore.save(list)
    }

    private var running = false

    fun writeToSlot(card: SavedCard, slot: Int) {
        if (running) return
        running = true
        _op.value = LibraryOpState.Running(WriteTarget.SLOT, card.name, 0f)
        viewModelScope.launch {
            try {
                deviceManager.writeSlotFromDump(slot, card)
                _op.value = LibraryOpState.Done(WriteTarget.SLOT, card.name, 1, 0)
            } catch (e: Exception) {
                _op.value = LibraryOpState.Failed(errors(e))
            } finally {
                running = false
            }
        }
    }

    fun writeToCard(card: SavedCard) {
        if (running) return
        running = true
        _op.value = LibraryOpState.Running(WriteTarget.CARD, card.name, 0f)
        viewModelScope.launch {
            try {
                deviceManager.writeCard(card)
                _op.value = LibraryOpState.Done(WriteTarget.CARD, card.name, card.blocks.count { it.isNotEmpty() }, 0)
            } catch (e: Exception) {
                _op.value = LibraryOpState.Failed(errors(e))
            } finally {
                running = false
            }
        }
    }

    fun stopOp() {
        deviceManager.stop()
        _op.value = LibraryOpState.Cancelled
        running = false
    }

    fun dismissOp() { _op.value = LibraryOpState.Idle }
}

class ReadViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: CardStore,
    private val dictionaries: () -> List<de.jonte.chameleon.protocol.KeyDictionary>,
    private val errors: (Throwable) -> String,
    private val idLogStore: IdLogStore? = null
) : ViewModel() {
    private val _state = MutableStateFlow<ReadState>(ReadState.Idle)
    val state: StateFlow<ReadState> = _state.asStateFlow()
    var selectedDictionaries: MutableSet<String> = mutableSetOf(de.jonte.chameleon.protocol.DefaultKeys.BUILTIN_DICTIONARY_ID)

    fun readClassic(tagType: TagType) {
        viewModelScope.launch {
            _state.value = ReadState.Running(0f)
            try {
                val keys = deviceManager.keyBytesFor(selectedDictionaries.toSet(), dictionaries())
                val result = deviceManager.readClassic(tagType, keys) { p -> _state.value = ReadState.Running(p) }
                // persist
                val list = cardStore.load().toMutableList()
                list.add(0, result.card)
                cardStore.save(list)
                idLogStore?.add(result.card.uidHex, result.card.tagType.name, "HF")
                _state.value = ReadState.Done(result)
            } catch (e: Exception) {
                _state.value = ReadState.Failed(errors(e))
            }
        }
    }

    fun readUltralight() {
        viewModelScope.launch {
            _state.value = ReadState.Running(0f)
            try {
                val result = deviceManager.readUltralight { p -> _state.value = ReadState.Running(p) }
                val list = cardStore.load().toMutableList()
                list.add(0, result.card)
                cardStore.save(list)
                idLogStore?.add(result.card.uidHex, result.card.tagType.name, "HF")
                _state.value = ReadState.Done(result)
            } catch (e: Exception) {
                _state.value = ReadState.Failed(errors(e))
            }
        }
    }

    fun stop() { deviceManager.stop(); _state.value = ReadState.Cancelled }
    fun reset() { _state.value = ReadState.Idle }
}

sealed class ReadState {
    object Idle : ReadState()
    data class Running(val progress: Float) : ReadState()
    data class Done(val result: de.jonte.chameleon.device.ReadResult) : ReadState()
    data class Failed(val message: String) : ReadState()
    object Cancelled : ReadState()
}

class IdLogStoreHolder
