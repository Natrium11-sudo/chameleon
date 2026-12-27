package de.jonte.chameleon.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class IdLogEntry(
    val id: String,
    val timestamp: Long,
    val uidHex: String,
    val tagType: String,
    val frequency: String,
    val note: String = ""
)

class IdLogStore(private val file: File) {
    fun file(): File = file
    constructor(context: Context) : this(File(context.filesDir, "idlog.json"))

    fun load(): List<IdLogEntry> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                IdLogEntry(
                    id = o.optString("id"),
                    timestamp = o.optLong("timestamp"),
                    uidHex = o.optString("uid"),
                    tagType = o.optString("tagType"),
                    frequency = o.optString("frequency"),
                    note = o.optString("note")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(entries: List<IdLogEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(JSONObject()
                .put("id", e.id)
                .put("timestamp", e.timestamp)
                .put("uid", e.uidHex)
                .put("tagType", e.tagType)
                .put("frequency", e.frequency)
                .put("note", e.note))
        }
        file.writeText(arr.toString())
    }

    fun add(entry: IdLogEntry) {
        val list = load().toMutableList()
        list.add(0, entry)
        save(list)
    }

    fun delete(id: String) {
        save(load().filter { it.id != id })
    }

    fun clear() = save(emptyList())
}
