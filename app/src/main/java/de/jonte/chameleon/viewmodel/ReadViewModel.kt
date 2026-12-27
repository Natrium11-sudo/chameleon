package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.data.IdLogEntry
import de.jonte.chameleon.data.IdLogStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.CardWriter
import de.jonte.chameleon.protocol.DefaultKeys
import de.jonte.chameleon.protocol.HfReadResult
import de.jonte.chameleon.protocol.KeyDictionary
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class ReadMode { HF, LF }

enum class ReadPhase { SCANNING, KEYS, DUMP }

sealed interface ReadState {
    data object Idle : ReadState
    data class Running(val mode: ReadMode, val phase: ReadPhase, val progress: Float) : ReadState
    data class HfDone(val result: HfReadResult, val saved: Boolean = false) : ReadState
    data class LfDone(val card: SavedCard, val saved: Boolean = false) : ReadState
    data class Failed(val message: String) : ReadState
    data object Cancelled : ReadState
}

sealed interface CardWriteState {
    data object Idle : CardWriteState
    data class Running(val progress: Float) : CardWriteState
    data class Done(val written: Int, val failed: Int) : CardWriteState
    data class Failed(val message: String) : CardWriteState
    data object Cancelled : CardWriteState
}

sealed interface SlotWriteResult {
    data object Idle : SlotWriteResult
    data class Running(val progress: Float) : SlotWriteResult
    data object Done : SlotWriteResult
    data class Failed(val message: String) : SlotWriteResult
    data object Cancelled : SlotWriteResult
}

class ReadViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: CardStore,
    private val dictionariesProvider: () -> List<KeyDictionary>,
    private val errors: ErrorText,
    private val idLogStore: IdLogStore? = null
) : ViewModel() {
    private val _state = MutableStateFlow<ReadState>(ReadState.Idle)
    val state: StateFlow<ReadState> = _state.asStateFlow()
    private val _cardWrite = MutableStateFlow<CardWriteState>(CardWriteState.Idle)
    val cardWrite: StateFlow<CardWriteState> = _cardWrite.asStateFlow()
    private val _slotWrite = MutableStateFlow<SlotWriteResult>(SlotWriteResult.Idle)
    val slotWrite: StateFlow<SlotWriteResult> = _slotWrite.asStateFlow()
    private var readJob: Job? = null
    private var writeJob: Job? = null

    fun readHf() {
        if (readJob?.isActive == true) return
        _cardWrite.value = CardWriteState.Idle
        _slotWrite.value = SlotWriteResult.Idle
        _state.value = ReadState.Running(ReadMode.HF, ReadPhase.SCANNING, 0f)
        readJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val reader = CardReader(client)
                val scan = reader.scanHf()
                if (scan == null) {
                    _state.value = ReadState.Failed(errors.noCardText())
                    return@launch
                }
                _state.value = ReadState.Running(ReadMode.HF, ReadPhase.KEYS, 0f)
                val keyBytes = DefaultKeys.toKeyBytes(dictionariesProvider().ifEmpty { listOf(DefaultKeys.builtInDictionary) })
                val keys = reader.findKeysWithDictionary(scan, keyBytes) { p ->
                    val frac = if (p.totalKeys == 0) 0f else p.keysChecked.toFloat() / p.totalKeys
                    _state.value = ReadState.Running(ReadMode.HF, ReadPhase.KEYS, frac.coerceIn(0f, 1f))
                }
                _state.value = ReadState.Running(ReadMode.HF, ReadPhase.DUMP, 0f)
                val card = reader.readHfDump(scan, keys) { p ->
                    _state.value = ReadState.Running(ReadMode.HF, ReadPhase.DUMP, p.coerceIn(0f, 1f))
                }
                val missing = if (scan.tagType.isMifareClassic) {
                    (scan.sectorCount * 2 - keys.size).coerceAtLeast(0)
                } else 0
                _state.value = ReadState.HfDone(HfReadResult(scan, keys, card, missing))
                idLogStore?.add(IdLogEntry(java.util.UUID.randomUUID().toString(), System.currentTimeMillis(), card.uidHex, scan.tagType.name, "HF"))
            } catch (e: CancellationException) {
                _state.value = ReadState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = ReadState.Failed(errors.of(e))
            }
        }
    }

    fun readLf() {
        if (readJob?.isActive == true) return
        _cardWrite.value = CardWriteState.Idle
        _slotWrite.value = SlotWriteResult.Idle
        _state.value = ReadState.Running(ReadMode.LF, ReadPhase.SCANNING, 0f)
        readJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val reader = CardReader(client)
                val card = reader.scanLf()
                if (card == null) {
                    _state.value = ReadState.Failed(errors.noCardText())
                } else {
                    _state.value = ReadState.LfDone(card)
                    idLogStore?.add(IdLogEntry(java.util.UUID.randomUUID().toString(), System.currentTimeMillis(), card.uidHex, card.tagType.name, "LF"))
                }
            } catch (e: CancellationException) {
                _state.value = ReadState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = ReadState.Failed(errors.of(e))
            }
        }
    }

    fun quickRead() {
        if (readJob?.isActive == true) return
        _cardWrite.value = CardWriteState.Idle
        _slotWrite.value = SlotWriteResult.Idle
        _state.value = ReadState.Running(ReadMode.HF, ReadPhase.SCANNING, 0f)
        readJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val reader = CardReader(client)
                val scan = reader.scanHf()
                if (scan == null) {
                    _state.value = ReadState.Failed(errors.noCardText())
                    return@launch
                }
                _state.value = ReadState.Running(ReadMode.HF, ReadPhase.KEYS, 0f)
                val keyBytes = DefaultKeys.toKeyBytes(dictionariesProvider().ifEmpty { listOf(DefaultKeys.builtInDictionary) })
                val keys = reader.findKeysWithDictionary(scan, keyBytes)
                _state.value = ReadState.Running(ReadMode.HF, ReadPhase.DUMP, 0f)
                val card = reader.readHfDump(scan, keys)
                val activeSlot = deviceManager.slots.value.firstOrNull { it.active }?.index ?: 0
                _slotWrite.value = SlotWriteResult.Running(0f)
                val writer = CardWriter(client, reader)
                writer.writeToSlot(activeSlot, card) { p ->
                    _slotWrite.value = SlotWriteResult.Running(p.coerceIn(0f, 1f))
                }
                deviceManager.refreshSlots()
                _slotWrite.value = SlotWriteResult.Done
                val missing = if (scan.tagType.isMifareClassic) (scan.sectorCount * 2 - keys.size).coerceAtLeast(0) else 0
                _state.value = ReadState.HfDone(HfReadResult(scan, keys, card, missing))
            } catch (e: CancellationException) {
                _state.value = ReadState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = ReadState.Failed(errors.of(e))
            }
        }
    }

    fun stopRead() {
        if (_state.value is ReadState.Running) _state.value = ReadState.Cancelled
        readJob?.cancel()
        readJob = null
    }

    fun reset() {
        if (_state.value !is ReadState.Running) _state.value = ReadState.Idle
    }

    private fun currentCard(): SavedCard? = when (val s = _state.value) {
        is ReadState.HfDone -> s.result.card
        is ReadState.LfDone -> s.card
        else -> null
    }

    fun saveCurrent(name: String, tags: List<String> = emptyList()) {
        val card = currentCard() ?: return
        val saved = card.copy(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            createdAt = System.currentTimeMillis()
        )
        val list = cardStore.load().toMutableList()
        list.add(saved)
        cardStore.save(list)
        when (val s = _state.value) {
            is ReadState.HfDone -> _state.value = s.copy(saved = true)
            is ReadState.LfDone -> _state.value = s.copy(saved = true)
            else -> {}
        }
    }

    fun writeCurrentToSlot(slot: Int) {
        val card = currentCard() ?: return
        if (writeJob?.isActive == true) return
        _slotWrite.value = SlotWriteResult.Running(0f)
        writeJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val writer = CardWriter(client, CardReader(client))
                writer.writeToSlot(slot, card) { p ->
                    _slotWrite.value = SlotWriteResult.Running(p.coerceIn(0f, 1f))
                }
                deviceManager.refreshSlots()
                _slotWrite.value = SlotWriteResult.Done
            } catch (e: CancellationException) {
                _slotWrite.value = SlotWriteResult.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _slotWrite.value = SlotWriteResult.Failed(errors.of(e))
            }
        }
    }

    fun writeCurrentToCard() {
        val card = currentCard() ?: return
        if (writeJob?.isActive == true) return
        _cardWrite.value = CardWriteState.Running(0f)
        writeJob = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val writer = CardWriter(client, CardReader(client))
                val result = writer.writeToCard(card) { p ->
                    _cardWrite.value = CardWriteState.Running(p.coerceIn(0f, 1f))
                }
                _cardWrite.value = CardWriteState.Done(result.written, result.failed.size)
            } catch (e: CancellationException) {
                _cardWrite.value = CardWriteState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _cardWrite.value = CardWriteState.Failed(errors.of(e))
            }
        }
    }

    fun stopWrite() {
        if (_cardWrite.value is CardWriteState.Running) _cardWrite.value = CardWriteState.Cancelled
        if (_slotWrite.value is SlotWriteResult.Running) _slotWrite.value = SlotWriteResult.Cancelled
        writeJob?.cancel()
        writeJob = null
    }

    fun dismissWrites() {
        if (_cardWrite.value !is CardWriteState.Running) _cardWrite.value = CardWriteState.Idle
        if (_slotWrite.value !is SlotWriteResult.Running) _slotWrite.value = SlotWriteResult.Idle
    }
}

/** Small extension so the ViewModel does not hard-code UI text. */
internal fun ErrorText.noCardText(): String = of(NoCardException())

class NoCardException : Exception("NO_CARD")

/** Friendly card type label keys are resolved in the UI layer. */
fun TagType.isWritableToCard(): Boolean = isMifareClassic || isUltralight
