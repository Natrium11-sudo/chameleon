package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.DefaultKeys
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlinx.coroutines.Dispatchers

sealed interface BatchReadState {
    data object Idle : BatchReadState
    data class Running(val count: Int) : BatchReadState
    data class Done(val count: Int) : BatchReadState
    data class Failed(val message: String) : BatchReadState
    data object Cancelled : BatchReadState
}

class BatchReadViewModel(
    private val deviceManager: DeviceManager,
    private val cardStore: CardStore,
    private val errors: ErrorText
) : ViewModel() {
    private val _state = MutableStateFlow<BatchReadState>(BatchReadState.Idle)
    val state: StateFlow<BatchReadState> = _state.asStateFlow()
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        _state.value = BatchReadState.Running(0)
        job = viewModelScope.launch {
            var count = 0
            val keys = DefaultKeys.toKeyBytes(listOf(DefaultKeys.builtInDictionary))
            try {
                while (true) {
                    val client = deviceManager.requireClient()
                    val reader = CardReader(client)
                    val scan = reader.scanHf()
                    if (scan == null) {
                        delay(500)
                        continue
                    }
                    val card = reader.readHfDump(scan, emptyMap())
                    val saved = card.copy(
                        id = UUID.randomUUID().toString(),
                        name = "Batch ${count + 1}",
                        createdAt = System.currentTimeMillis()
                    )
                    withContext(Dispatchers.IO) {
                        val list = cardStore.load().toMutableList()
                        list.add(saved)
                        cardStore.save(list)
                    }
                    count++
                    _state.value = BatchReadState.Running(count)
                    // wait for card removal
                    while (reader.scanHf() != null) delay(300)
                    delay(500)
                }
            } catch (e: CancellationException) {
                _state.value = BatchReadState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = BatchReadState.Failed(errors.of(e))
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        if (_state.value is BatchReadState.Running) _state.value = BatchReadState.Cancelled
    }

    fun reset() { _state.value = BatchReadState.Idle }
}