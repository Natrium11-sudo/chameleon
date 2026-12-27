package de.jonte.chameleon.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.data.KeyBankStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class KeyBankViewModel(private val store: KeyBankStore) : ViewModel() {
    private val _public = MutableStateFlow(store.loadPublic())
    val publicKeys: StateFlow<List<String>> = _public.asStateFlow()
    private val _private = MutableStateFlow(store.loadPrivate())
    val privateKeys: StateFlow<List<String>> = _private.asStateFlow()
    private val _history = MutableStateFlow(store.loadHistory())
    val historyKeys: StateFlow<List<String>> = _history.asStateFlow()

    fun addPublic(key: String) = add(key, _public) { store.savePublic(it) }
    fun addPrivate(key: String) = add(key, _private) { store.savePrivate(it) }
    fun addHistory(key: String) = add(key, _history) { store.saveHistory(it) }

    private fun add(key: String, flow: MutableStateFlow<List<String>>, save: (List<String>) -> Unit) {
        val k = key.trim().uppercase()
        if (k.length != 12 || !k.all { it in "0123456789ABCDEF" }) return
        if (k in flow.value) return
        val next = flow.value + k
        flow.value = next
        viewModelScope.launch(Dispatchers.IO) { save(next) }
    }

    fun removePublic(key: String) = remove(key, _public) { store.savePublic(it) }
    fun removePrivate(key: String) = remove(key, _private) { store.savePrivate(it) }
    fun removeHistory(key: String) = remove(key, _history) { store.saveHistory(it) }

    private fun remove(key: String, flow: MutableStateFlow<List<String>>, save: (List<String>) -> Unit) {
        val next = flow.value - key
        flow.value = next
        viewModelScope.launch(Dispatchers.IO) { save(next) }
    }

    fun clearPublic() { _public.value = emptyList(); viewModelScope.launch(Dispatchers.IO) { store.savePublic(emptyList()) } }
    fun clearPrivate() { _private.value = emptyList(); viewModelScope.launch(Dispatchers.IO) { store.savePrivate(emptyList()) } }
    fun clearHistory() { _history.value = emptyList(); viewModelScope.launch(Dispatchers.IO) { store.saveHistory(emptyList()) } }
}
