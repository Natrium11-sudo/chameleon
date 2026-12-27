package de.jonte.chameleon.data

import android.content.Context
import de.jonte.chameleon.protocol.FoundKey
import de.jonte.chameleon.protocol.KeyDictionary
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Stores the card library as a JSON file in the app's private folder. */
open class CardStore(private val file: File) {
    fun file(): File = file
    constructor(context: Context) : this(File(context.filesDir, "cards.json"))
    private val lock = Any()

    fun load(): List<SavedCard> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i -> runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(cards: List<SavedCard>) = synchronized(lock) {
        try {
            val arr = JSONArray()
            for (c in cards) arr.put(toJson(c))
            val tmp = File(file.parentFile, "cards.json.tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(arr.toString())
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun toJson(c: SavedCard): JSONObject {
        val o = JSONObject()
        o.put("id", c.id)
        o.put("name", c.name)
        o.put("tagType", c.tagType.id)
        o.put("uid", c.uidHex)
        o.put("sak", c.sak)
        o.put("atqa", c.atqaHex)
        o.put("ats", c.atsHex)
        o.put("blocks", JSONArray(c.blocks))
        o.put("tags", JSONArray(c.tags))
        o.put("favorite", c.favorite)
        o.put("note", c.note)
        val keys = JSONArray()
        for (k in c.keys) {
            keys.put(JSONObject().put("sector", k.sector).put("type", k.keyType.toString()).put("key", k.keyHex))
        }
        o.put("keys", keys)
        o.put("ulVersion", c.ultralightVersionHex)
        o.put("ulSignature", c.ultralightSignatureHex)
        o.put("ulCounters", JSONArray(c.ultralightCounters))
        o.put("createdAt", c.createdAt)
        return o
    }

    private fun fromJson(o: JSONObject): SavedCard {
        val blocksArr = o.optJSONArray("blocks") ?: JSONArray()
        val blocks = (0 until blocksArr.length()).map { blocksArr.optString(it, "") }
        val tagsArr = o.optJSONArray("tags") ?: JSONArray()
        val tags = (0 until tagsArr.length()).map { tagsArr.optString(it, "") }.filter { it.isNotEmpty() }
        val favorite = o.optBoolean("favorite", false)
        val note = o.optString("note", "")
        val keysArr = o.optJSONArray("keys") ?: JSONArray()
        val keys = (0 until keysArr.length()).mapNotNull { i ->
            val k = keysArr.optJSONObject(i) ?: return@mapNotNull null
            FoundKey(k.optInt("sector"), k.optString("type", "A").firstOrNull() ?: 'A', k.optString("key"))
        }
        val countersArr = o.optJSONArray("ulCounters") ?: JSONArray()
        val counters = (0 until countersArr.length()).map { countersArr.optInt(it) }
        return SavedCard(
            id = o.optString("id"),
            name = o.optString("name"),
            tagType = TagType.fromId(o.optInt("tagType")),
            uidHex = o.optString("uid"),
            sak = o.optInt("sak"),
            atqaHex = o.optString("atqa"),
            atsHex = o.optString("ats"),
            blocks = blocks,
            tags = tags,
            favorite = favorite,
            note = note,
            keys = keys,
            ultralightVersionHex = o.optString("ulVersion"),
            ultralightSignatureHex = o.optString("ulSignature"),
            ultralightCounters = counters,
            createdAt = o.optLong("createdAt")
        )
    }
}

/** User dictionaries for key recovery. The built-in dictionary always exists. */
open class DictionaryStore(private val file: File) {
    fun file(): File = file
    constructor(context: Context) : this(File(context.filesDir, "dictionaries.json"))
    private val lock = Any()

    fun loadUser(): List<KeyDictionary> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val keysArr = o.optJSONArray("keys") ?: JSONArray()
                KeyDictionary(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    keys = (0 until keysArr.length()).map { keysArr.optString(it) },
                    builtIn = false
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveUser(dicts: List<KeyDictionary>) = synchronized(lock) {
        try {
            val arr = JSONArray()
            for (d in dicts) {
                arr.put(JSONObject().put("id", d.id).put("name", d.name).put("keys", JSONArray(d.keys)))
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    companion object {
        /** Parses keys from text: one key per line, 12 hex chars, '#' starts a comment. */
        fun parseKeys(text: String): List<String> {
            val out = LinkedHashSet<String>()
            for (raw in text.lineSequence()) {
                var line = raw.trim()
                val hash = line.indexOf('#')
                if (hash >= 0) line = line.substring(0, hash).trim()
                if (line.isEmpty()) continue
                val token = line.split(Regex("\\s+")).firstOrNull()?.uppercase() ?: continue
                val cleaned = token.removePrefix("0X")
                if (cleaned.length == 12 && cleaned.all { it in "0123456789ABCDEF" }) out.add(cleaned)
            }
            return out.toList()
        }
    }
}

/** LED label color per slot, stored locally in the app. */
interface SlotColors {
    fun get(slot: Int): Int?
    fun set(slot: Int, color: Int)
    fun clear(slot: Int)
}

class SlotColorStore(context: Context) : SlotColors {
    private val prefs = context.getSharedPreferences("slot_colors", Context.MODE_PRIVATE)

    override fun get(slot: Int): Int? = if (prefs.contains("slot_$slot")) prefs.getInt("slot_$slot", 0) else null
    override fun set(slot: Int, color: Int) {
        prefs.edit().putInt("slot_$slot", color).apply()
    }
    override fun clear(slot: Int) {
        prefs.edit().remove("slot_$slot").apply()
    }
}
