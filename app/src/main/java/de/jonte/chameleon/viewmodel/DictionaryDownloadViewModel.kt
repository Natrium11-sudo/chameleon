package de.jonte.chameleon.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.protocol.KeyDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class DictionaryDownloadItem(
    val id: String,
    val name: String,
    val url: String,
    val keyLength: Int
)

sealed interface DictionaryDownloadState {
    data object Idle : DictionaryDownloadState
    data class Running(val name: String, val index: Int, val total: Int, val progress: Float) : DictionaryDownloadState
    data class Done(val message: String) : DictionaryDownloadState
    data class Failed(val message: String) : DictionaryDownloadState
}

class DictionaryDownloadViewModel(
    private val context: Context,
    private val store: DictionaryStore
) : ViewModel() {
    private val _state = MutableStateFlow<DictionaryDownloadState>(DictionaryDownloadState.Idle)
    val state: StateFlow<DictionaryDownloadState> = _state.asStateFlow()

    private val _items = MutableStateFlow<List<DictionaryDownloadItem>>(defaultItems)
    val items: StateFlow<List<DictionaryDownloadItem>> = _items.asStateFlow()

    private val _downloaded = MutableStateFlow<List<KeyDictionary>>(emptyList())
    val downloaded: StateFlow<List<KeyDictionary>> = _downloaded.asStateFlow()

    init { reload() }

    fun reload() {
        _downloaded.value = store.loadUser()
    }

    fun downloadOne(item: DictionaryDownloadItem) {
        viewModelScope.launch {
            _state.value = DictionaryDownloadState.Running(item.name, 0, 1, 0f)
            try {
                val keys = downloadKeys(item.url)
                saveDictionary(item.id, item.name, keys)
                _state.value = DictionaryDownloadState.Done("„${item.name}“ gespeichert (${keys.size} Schlüssel).")
            } catch (e: Exception) {
                _state.value = DictionaryDownloadState.Failed(e.message ?: "Download fehlgeschlagen.")
            }
        }
    }

    fun downloadAll() {
        viewModelScope.launch {
            val list = _items.value
            for ((i, item) in list.withIndex()) {
                _state.value = DictionaryDownloadState.Running(item.name, i + 1, list.size, i.toFloat() / list.size)
                try {
                    val keys = downloadKeys(item.url)
                    saveDictionary(item.id, item.name, keys)
                } catch (_: Exception) {
                }
            }
            _state.value = DictionaryDownloadState.Done("Download abgeschlossen.")
            reload()
        }
    }

    fun downloadUrl(url: String, name: String) {
        viewModelScope.launch {
            _state.value = DictionaryDownloadState.Running(name, 0, 1, 0f)
            try {
                val keys = downloadKeys(url)
                saveDictionary(url, name, keys)
                _state.value = DictionaryDownloadState.Done("„$name“ gespeichert (${keys.size} Schlüssel).")
            } catch (e: Exception) {
                _state.value = DictionaryDownloadState.Failed(e.message ?: "Download fehlgeschlagen.")
            }
        }
    }

    fun importText(text: String, name: String) {
        val keys = parseKeys(text)
        if (keys.isEmpty()) {
            _state.value = DictionaryDownloadState.Failed("Keine gültigen Schlüssel gefunden.")
            return
        }
        viewModelScope.launch {
            saveDictionary("import_$name", name, keys)
            _state.value = DictionaryDownloadState.Done("„$name“ importiert (${keys.size} Schlüssel).")
        }
    }

    fun deleteDictionary(dict: KeyDictionary) {
        viewModelScope.launch {
            val list = store.loadUser().filterNot { it.id == dict.id }
            store.saveUser(list)
            reload()
            _state.value = DictionaryDownloadState.Done("„${dict.name}“ gelöscht.")
        }
    }

    fun exportDictionary(dict: KeyDictionary): String {
        return try {
            val dir = File(context.filesDir, "exports")
            dir.mkdirs()
            val safe = dict.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val file = File(dir, "$safe.txt")
            file.writeText(dict.keys.joinToString("\n"))
            "Exportiert nach ${file.absolutePath}"
        } catch (e: Exception) {
            "Export fehlgeschlagen: ${e.message}"
        }
    }

    private suspend fun saveDictionary(id: String, name: String, keys: List<String>) {
        withContext(Dispatchers.IO) {
            val list = store.loadUser().filterNot { it.id == id }.toMutableList()
            list.add(KeyDictionary(id = id, name = name, keys = keys, builtIn = false))
            store.saveUser(list)
        }
        reload()
    }

    private suspend fun downloadKeys(url: String): List<String> {
        return withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.inputStream.use { stream ->
                val text = stream.bufferedReader().readText()
                parseKeys(text)
            }
        }
    }

    private fun parseKeys(text: String): List<String> {
        val out = LinkedHashSet<String>()
        for (raw in text.lineSequence()) {
            var line = raw.trim()
            val hash = line.indexOf('#')
            if (hash >= 0) line = line.substring(0, hash).trim()
            if (line.isEmpty()) continue
            val token = line.split(Regex("\\s+")).firstOrNull()?.uppercase() ?: continue
            val cleaned = token.removePrefix("0X")
            if ((cleaned.length == 12 || cleaned.length == 8) && cleaned.all { it in "0123456789ABCDEF" }) out.add(cleaned)
        }
        return out.toList()
    }

    fun importUri(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                }
                val keys = parseKeys(text)
                if (keys.isEmpty()) {
                    onResult("Keine gültigen Schlüssel gefunden.")
                    return@launch
                }
                val name = "Importiert ${System.currentTimeMillis()}"
                saveDictionary(uri.toString(), name, keys)
                onResult("$name importiert (${keys.size} Schlüssel).")
            } catch (e: Exception) {
                onResult("Import fehlgeschlagen: ${e.message}")
            }
        }
    }

    fun reset() { _state.value = DictionaryDownloadState.Idle }

    companion object {
        val defaultItems = listOf(
            DictionaryDownloadItem("pm3_mfc_default", "Proxmark3 MIFARE Classic", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfc_default_keys.dic", 12),
            DictionaryDownloadItem("pm3_t55xx_default", "Proxmark3 T55xx", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/t55xx_default_pwds.dic", 8),
            DictionaryDownloadItem("pm3_mfulc_default", "Proxmark3 Ultralight C", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfulc_default_keys.dic", 12),
            DictionaryDownloadItem("pm3_mfp_default", "Proxmark3 MIFARE Plus", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfp_default_keys.dic", 12),
            DictionaryDownloadItem("flipper_mfc", "Flipper Zero Unleashed MIFARE Classic", "https://raw.githubusercontent.com/DarkFlippers/unleashed-firmware/refs/heads/dev/applications/main/nfc/resources/nfc/assets/mf_classic_dict.nfc", 12),
            DictionaryDownloadItem("pm3_mfdes", "Proxmark3 DES", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfdes_default_keys.dic", 12),
            DictionaryDownloadItem("pm3_mfc_bmp", "Proxmark3 MFC BMP sorted", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfc_keys_bmp_sorted.dic", 12),
            DictionaryDownloadItem("pm3_mfc_icbmp", "Proxmark3 MFC ICBMP sorted", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfc_keys_icbmp_sorted.dic", 12),
            DictionaryDownloadItem("pm3_mfc_mrzd", "Proxmark3 MFC MRZD sorted", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfc_keys_mrzd_sorted.dic", 12),
            DictionaryDownloadItem("pm3_mfulaes_hw1", "Proxmark3 MIFARE Ultralight AES HW1", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfulaes_hw1.dic", 12),
            DictionaryDownloadItem("pm3_mfulaes_hw2", "Proxmark3 MIFARE Ultralight AES HW2", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfulaes_hw2.dic", 12),
            DictionaryDownloadItem("pm3_mfulc_hw1", "Proxmark3 Ultralight C HW1", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfulc_hw1.dic", 12),
            DictionaryDownloadItem("pm3_mfulc_hw2", "Proxmark3 Ultralight C HW2", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/mfulc_hw2.dic", 12),
            DictionaryDownloadItem("pm3_iclass", "Proxmark3 iClass", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/iclass_default_keys.dic", 12),
            DictionaryDownloadItem("pm3_ht2", "Proxmark3 Hitag2", "https://raw.githubusercontent.com/RfidResearchGroup/proxmark3/refs/heads/master/client/dictionaries/ht2_default.dic", 12)
        )
    }
}