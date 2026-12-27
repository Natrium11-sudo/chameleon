package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.data.IdLogEntry
import de.jonte.chameleon.data.IdLogStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class IdLogViewModel(private val store: IdLogStore) : ViewModel() {
    private val scope = viewModelScope
    private val _entries = MutableStateFlow(store.load())
    val entries: StateFlow<List<IdLogEntry>> = _entries.asStateFlow()
    val query = MutableStateFlow("")

    val filtered: StateFlow<List<IdLogEntry>> = combine(_entries, query) { list, q ->
        val n = q.trim()
        if (n.isEmpty()) list else list.filter {
            it.uidHex.contains(n, ignoreCase = true) || it.tagType.contains(n, ignoreCase = true) || it.frequency.contains(n, ignoreCase = true)
        }
    }.stateIn(scope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    fun reload() { _entries.value = store.load() }
    fun delete(id: String) { store.delete(id); reload() }
    fun clear() { store.clear(); reload() }
}
