package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.device.SlotState
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.CardWriter
import de.jonte.chameleon.protocol.DefaultKeys
import de.jonte.chameleon.protocol.KeyDictionary
import de.jonte.chameleon.protocol.CardTypeDetector
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class WriteTarget { SLOT, CARD }

sealed interface LibraryOpState {
    data object Idle : LibraryOpState
    data class Running(val cardName: String, val target: WriteTarget, val progress: Float?) : LibraryOpState
    data class Done(val cardName: String, val target: WriteTarget, val written: Int, val failed: Int) : LibraryOpState
    data class Failed(val message: String, val target: WriteTarget) : LibraryOpState
    data class Cancelled(val target: WriteTarget) : LibraryOpState
}

class LibraryViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: CardStore,
    private val errors: ErrorText
) : ViewModel() {
    private val _cards = MutableStateFlow(cardStore.load().sortedBy { it.name.lowercase() })
    val cards: StateFlow<List<SavedCard>> = _cards.asStateFlow()
    val query = MutableStateFlow("")
    val tagFilter = MutableStateFlow<String?>(null)
    val sortMode = MutableStateFlow("name")

    val allTags: StateFlow<List<String>> = _cards
        .map { list -> list.flatMap { it.tags }.distinct().sortedBy { it.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filtered: StateFlow<List<SavedCard>> =
        combine(_cards, query, tagFilter, sortMode) { list, q, tag, sort ->
            val needle = q.trim()
            val filtered = list.filter { card ->
                val matchesQuery = needle.isEmpty() ||
                    card.name.contains(needle, ignoreCase = true) ||
                    card.uidHex.contains(needle.replace(" ", ""), ignoreCase = true) ||
                    card.tags.any { it.contains(needle, ignoreCase = true) }
                val matchesTag = tag == null || card.tags.contains(tag)
                matchesQuery && matchesTag
            }
            when (sort) {
                "date" -> filtered.sortedByDescending { it.createdAt }
                "favorite" -> filtered.sortedWith(compareByDescending<SavedCard> { it.favorite }.thenBy { it.name.lowercase() })
                else -> filtered.sortedBy { it.name.lowercase() }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val slots: StateFlow<List<SlotState>> = deviceManager.slots

    private val _op = MutableStateFlow<LibraryOpState>(LibraryOpState.Idle)
    val op: StateFlow<LibraryOpState> = _op.asStateFlow()
    private var opJob: Job? = null

    fun reload() {
        _cards.value = cardStore.load().sortedBy { it.name.lowercase() }
    }

    fun card(id: String): SavedCard? = _cards.value.firstOrNull { it.id == id }

    fun save(card: SavedCard) {
        val list = _cards.value.toMutableList()
        val index = list.indexOfFirst { it.id == card.id }
        if (index >= 0) list[index] = card else list.add(card)
        update(list)
    }

    fun delete(id: String) {
        update(_cards.value.filter { it.id != id })
        if (tagFilter.value != null && _cards.value.none { it.tags.contains(tagFilter.value) }) tagFilter.value = null
    }

    fun rename(id: String, name: String) {
        val card = card(id) ?: return
        val clean = name.trim()
        if (clean.isEmpty()) return
        save(card.copy(name = clean))
    }

    fun redetectType(id: String) {
        val card = card(id) ?: return
        val detected = CardTypeDetector.detect(
            uidHex = card.uidHex,
            atqaHex = card.atqaHex,
            sak = card.sak,
            blocks = card.blocks,
            keys = card.keys
        )
        if (detected != TagType.UNKNOWN) save(card.copy(tagType = detected))
    }

    fun setType(id: String, type: TagType) {
        val card = card(id) ?: return
        if (type == TagType.UNKNOWN) return
        save(card.copy(tagType = type))
    }

    fun setTags(id: String, tags: List<String>) {
        val card = card(id) ?: return
        save(card.copy(tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()))
    }

    fun toggleTag(id: String, tag: String) {
        val card = card(id) ?: return
        val tags = if (card.tags.contains(tag)) card.tags - tag else card.tags + tag
        save(card.copy(tags = tags))
    }

    fun toggleFavorite(id: String) {
        val card = card(id) ?: return
        save(card.copy(favorite = !card.favorite))
    }

    fun setNote(id: String, note: String) {
        val card = card(id) ?: return
        save(card.copy(note = note))
    }

    private fun update(list: List<SavedCard>) {
        _cards.value = list.sortedBy { it.name.lowercase() }
        cardStore.save(_cards.value)
    }

    fun writeToSlot(card: SavedCard, slot: Int) {
        if (opJob?.isActive == true) return
        _op.value = LibraryOpState.Running(card.name, WriteTarget.SLOT, 0f)
        opJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val writer = CardWriter(client, CardReader(client))
                writer.writeToSlot(slot, card) { p ->
                    _op.value = LibraryOpState.Running(card.name, WriteTarget.SLOT, p.coerceIn(0f, 1f))
                }
                deviceManager.refreshSlots()
                _op.value = LibraryOpState.Done(card.name, WriteTarget.SLOT, 100, 0)
            } catch (e: CancellationException) {
                _op.value = LibraryOpState.Cancelled(WriteTarget.SLOT)
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _op.value = LibraryOpState.Failed(errors.of(e), WriteTarget.SLOT)
            }
        }
    }

    fun writeToCard(card: SavedCard) {
        if (opJob?.isActive == true) return
        _op.value = LibraryOpState.Running(card.name, WriteTarget.CARD, 0f)
        opJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val writer = CardWriter(client, CardReader(client))
                val result = writer.writeToCard(card) { p ->
                    _op.value = LibraryOpState.Running(card.name, WriteTarget.CARD, p.coerceIn(0f, 1f))
                }
                _op.value = LibraryOpState.Done(card.name, WriteTarget.CARD, result.written, result.failed.size)
            } catch (e: CancellationException) {
                _op.value = LibraryOpState.Cancelled(WriteTarget.CARD)
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _op.value = LibraryOpState.Failed(errors.of(e), WriteTarget.CARD)
            }
        }
    }

    fun stopOp() {
        val cur = _op.value
        if (cur is LibraryOpState.Running) _op.value = LibraryOpState.Cancelled(cur.target)
        opJob?.cancel()
        opJob = null
    }

    fun writeUidOnly(card: SavedCard, magicType: String) {
        if (opJob?.isActive == true) return
        _op.value = LibraryOpState.Running(card.name, WriteTarget.CARD, 0f)
        opJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val writer = CardWriter(client, CardReader(client))
                val result = writer.writeUidOnly(card, magicType) { p ->
                    _op.value = LibraryOpState.Running(card.name, WriteTarget.CARD, p.coerceIn(0f, 1f))
                }
                _op.value = LibraryOpState.Done(card.name, WriteTarget.CARD, result.written, result.failed.size)
            } catch (e: kotlinx.coroutines.CancellationException) {
                _op.value = LibraryOpState.Cancelled(WriteTarget.CARD)
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _op.value = LibraryOpState.Failed(errors.of(e), WriteTarget.CARD)
            }
        }
    }

    fun dismissOp() {
        if (_op.value !is LibraryOpState.Running) _op.value = LibraryOpState.Idle
    }

    fun refreshSlots() {
        viewModelScope.launch {
            runCatching { deviceManager.refreshSlots() }
        }
    }
}

class DictionaryViewModel(
    private val store: DictionaryStore
) : ViewModel() {
    private val _dictionaries = MutableStateFlow(listOf(DefaultKeys.builtInDictionary) + store.loadUser())
    val dictionaries: StateFlow<List<KeyDictionary>> = _dictionaries.asStateFlow()
    private val _message = MutableStateFlow<DictionaryMessage?>(null)
    val message: StateFlow<DictionaryMessage?> = _message.asStateFlow()

    fun add(name: String, keysText: String): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _message.value = DictionaryMessage.NAME_MISSING
            return false
        }
        val keys = DictionaryStore.parseKeys(keysText)
        if (keys.isEmpty()) {
            _message.value = DictionaryMessage.NO_KEYS
            return false
        }
        val user = store.loadUser() + KeyDictionary(UUID.randomUUID().toString(), cleanName, keys, builtIn = false)
        store.saveUser(user)
        reload()
        _message.value = DictionaryMessage.ADDED
        return true
    }

    fun delete(id: String) {
        store.saveUser(store.loadUser().filter { it.id != id })
        reload()
    }

    fun clearMessage() {
        _message.value = null
    }

    private fun reload() {
        _dictionaries.value = listOf(DefaultKeys.builtInDictionary) + store.loadUser()
    }
}

enum class DictionaryMessage { NAME_MISSING, NO_KEYS, ADDED }
