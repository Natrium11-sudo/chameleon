package de.jonte.chameleon.viewmodel

import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.protocol.KeyDictionary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class DictionaryDownloadItem(
    val id: String,
    val name: String,
    val url: String,
    val keyLength: Int
)

enum class DictionaryItemStatus { LOADING, DONE, FAILED }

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

    private val _itemStatus = MutableStateFlow<Map<String, DictionaryItemStatus>>(emptyMap())
    val itemStatus: StateFlow<Map<String, DictionaryItemStatus>> = _itemStatus.asStateFlow()

    private val _itemErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    val itemErrors: StateFlow<Map<String, String>> = _itemErrors.asStateFlow()

    private fun t(resId: Int, vararg args: Any): String =
        LanguageStore.localizedContext(context).getString(resId, *args)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init { reload() }

    fun reload() {
        _downloaded.value = store.loadUser()
    }

    private fun setItemStatus(id: String, status: DictionaryItemStatus?, error: String? = null) {
        _itemStatus.value = if (status == null) {
            _itemStatus.value - id
        } else {
            _itemStatus.value + (id to status)
        }
        _itemErrors.value = if (error == null) {
            _itemErrors.value - id
        } else {
            _itemErrors.value + (id to error)
        }
    }

    fun downloadOne(item: DictionaryDownloadItem) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                _state.value = DictionaryDownloadState.Running(item.name, 1, 1, 0f)
                setItemStatus(item.id, DictionaryItemStatus.LOADING)
                try {
                    val keys = fetchKeys(item.url) { fraction ->
                        _state.value = DictionaryDownloadState.Running(item.name, 1, 1, fraction * 0.95f)
                    }
                    saveDictionary(item.id, item.name, keys)
                    setItemStatus(item.id, DictionaryItemStatus.DONE)
                    _state.value = DictionaryDownloadState.Running(item.name, 1, 1, 1f)
                    _state.value = DictionaryDownloadState.Done(t(R.string.vm_dict_saved, item.name, keys.size))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = downloadError(e)
                    setItemStatus(item.id, DictionaryItemStatus.FAILED, msg)
                    _state.value = DictionaryDownloadState.Failed("„${item.name}“ konnte nicht geladen werden: $msg")
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun downloadAll() {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                val list = _items.value
                _itemStatus.value = emptyMap()
                _itemErrors.value = emptyMap()
                var saved = 0
                var lastError: String? = null
                val failedNames = ArrayList<String>()
                for ((i, item) in list.withIndex()) {
                    if (list.isEmpty()) break
                    val base = i.toFloat() / list.size
                    _state.value = DictionaryDownloadState.Running(item.name, i + 1, list.size, base)
                    setItemStatus(item.id, DictionaryItemStatus.LOADING)
                    try {
                        val keys = fetchKeys(item.url) { fraction ->
                            val progress = base + (fraction * 0.95f / list.size)
                            _state.value = DictionaryDownloadState.Running(item.name, i + 1, list.size, progress)
                        }
                        saveDictionary(item.id, item.name, keys)
                        setItemStatus(item.id, DictionaryItemStatus.DONE)
                        saved++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = downloadError(e)
                        lastError = msg
                        setItemStatus(item.id, DictionaryItemStatus.FAILED, msg)
                        failedNames.add(item.name)
                    }
                    _state.value = DictionaryDownloadState.Running(item.name, i + 1, list.size, (i + 1).toFloat() / list.size)
                }
                reload()
                val total = list.size
                _state.value = when {
                    total == 0 -> DictionaryDownloadState.Failed(t(R.string.vm_no_dicts_available))
                    saved == 0 -> DictionaryDownloadState.Failed(
                        t(R.string.vm_no_dict_loaded, lastError ?: t(R.string.vm_check_connection))
                    )
                    failedNames.isEmpty() -> DictionaryDownloadState.Done(t(R.string.vm_all_dicts_saved, total))
                    else -> DictionaryDownloadState.Done(
                        t(R.string.vm_dicts_saved_partial, saved, total, failedNames.joinToString(", "))
                    )
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun downloadUrl(url: String, name: String) {
        if (_busy.value) return
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            _state.value = DictionaryDownloadState.Failed(t(R.string.vm_check_connection))
            return
        }
        _busy.value = true
        viewModelScope.launch {
            try {
                _state.value = DictionaryDownloadState.Running(name, 1, 1, 0f)
                try {
                    val keys = fetchKeys(trimmed) { fraction ->
                        _state.value = DictionaryDownloadState.Running(name, 1, 1, fraction * 0.95f)
                    }
                    saveDictionary(trimmed, name, keys)
                    _state.value = DictionaryDownloadState.Done(t(R.string.vm_dict_saved, name, keys.size))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.value = DictionaryDownloadState.Failed(t(R.string.vm_no_dict_loaded, downloadError(e)))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun importText(text: String, name: String) {
        val keys = parseKeys(text)
        if (keys.isEmpty()) {
            _state.value = DictionaryDownloadState.Failed(t(R.string.vm_no_valid_keys))
            return
        }
        viewModelScope.launch {
            saveDictionary("import_$name", name, keys)
            _state.value = DictionaryDownloadState.Done(t(R.string.vm_dict_imported, name, keys.size))
        }
    }

    fun deleteDictionary(dict: KeyDictionary) {
        viewModelScope.launch {
            val list = store.loadUser().filterNot { it.id == dict.id }
            store.saveUser(list)
            reload()
            val item = _items.value.firstOrNull { it.id == dict.id }
            if (item != null) setItemStatus(item.id, null)
            _state.value = DictionaryDownloadState.Done(t(R.string.vm_dict_deleted, dict.name))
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

    private class HttpStatusException(val code: Int) : Exception("HTTP $code")
    private class EmptyDictionaryException : Exception("empty")

    private suspend fun fetchKeys(url: String, onProgress: (Float) -> Unit = {}): List<String> {
        return withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "ChameleonAndroid")
                conn.setRequestProperty("Accept", "*/*")
                val code = conn.responseCode
                if (code !in 200..299) throw HttpStatusException(code)
                val total = conn.contentLengthLong
                val out = ByteArrayOutputStream()
                conn.inputStream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val r = input.read(buf)
                        if (r < 0) break
                        out.write(buf, 0, r)
                        readTotal += r
                        if (total > 0) {
                            val fraction = (readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            onProgress(fraction)
                        }
                    }
                }
                val keys = parseKeys(out.toString("UTF-8"))
                if (keys.isEmpty()) throw EmptyDictionaryException()
                keys
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun downloadError(e: Exception): String = when (e) {
        is HttpStatusException -> if (e.code == 404) {
            "Die Datei wurde auf dem Server nicht gefunden (HTTP 404)."
        } else {
            "Der Server hat mit HTTP ${e.code} geantwortet."
        }
        is EmptyDictionaryException -> t(R.string.vm_file_no_valid_keys)
        is UnknownHostException -> t(R.string.vm_no_server_connection)
        is SocketTimeoutException -> "Der Server antwortet nicht. Bitte erneut versuchen."
        is SSLException -> "Die sichere Verbindung zum Server ist fehlgeschlagen."
        is IOException -> "Netzwerkfehler: ${e.message ?: "Verbindung fehlgeschlagen"}"
        else -> e.message ?: "Download fehlgeschlagen."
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
            if (cleaned.length in VALID_KEY_LENGTHS && cleaned.all { it in "0123456789ABCDEF" }) out.add(cleaned)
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
                    onResult(t(R.string.vm_no_valid_keys_in_file))
                    return@launch
                }
                val name = "Importiert ${System.currentTimeMillis()}"
                saveDictionary(uri.toString(), name, keys)
                onResult(t(R.string.vm_name_imported, name, keys.size))
            } catch (e: Exception) {
                onResult("Import fehlgeschlagen: ${e.message}")
            }
        }
    }

    fun reset() { _state.value = DictionaryDownloadState.Idle }

    companion object {
        private val VALID_KEY_LENGTHS = setOf(8, 12, 16, 24, 32, 48)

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
