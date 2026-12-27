package de.jonte.chameleon.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Three separate key lists: public, private and history. */
class KeyBankStore(private val dir: File) {
    constructor(context: Context) : this(context.filesDir)

    private fun file(name: String) = File(dir, name)

    fun loadPublic(): List<String> = load("public_keys.json")
    fun loadPrivate(): List<String> = load("private_keys.json")
    fun loadHistory(): List<String> = load("history_keys.json")

    fun savePublic(keys: List<String>) = save("public_keys.json", keys)
    fun savePrivate(keys: List<String>) = save("private_keys.json", keys)
    fun saveHistory(keys: List<String>) = save("history_keys.json", keys)

    private fun load(name: String): List<String> {
        val f = file(name)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(name: String, keys: List<String>) {
        try {
            val arr = JSONArray()
            for (k in keys.distinct()) arr.put(k)
            file(name).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
