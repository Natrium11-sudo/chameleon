package de.jonte.chameleon.data

import de.jonte.chameleon.protocol.FoundKey
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object DumpJson {
    fun toJson(card: SavedCard): String {
        val o = JSONObject()
        o.put("name", card.name)
        o.put("tagType", card.tagType.id)
        o.put("uid", card.uidHex)
        o.put("sak", card.sak)
        o.put("atqa", card.atqaHex)
        o.put("ats", card.atsHex)
        o.put("blockSize", card.tagType.blockSize)
        val blocks = JSONArray()
        for (b in card.blocks) blocks.put(b)
        o.put("blocks", blocks)
        val keys = JSONArray()
        for (k in card.keys) {
            keys.put(JSONObject().put("sector", k.sector).put("type", k.keyType.toString()).put("key", k.keyHex))
        }
        o.put("keys", keys)
        val tags = JSONArray()
        for (t in card.tags) tags.put(t)
        o.put("tags", tags)
        o.put("favorite", card.favorite)
        o.put("note", card.note)
        return o.toString(2)
    }

    fun fromJson(text: String): SavedCard? {
        return try {
            val o = JSONObject(text)
            val tagType = TagType.fromId(o.optInt("tagType"))
            val blocksArr = o.optJSONArray("blocks") ?: JSONArray()
            val blocks = (0 until blocksArr.length()).map { blocksArr.optString(it, "") }
            val keysArr = o.optJSONArray("keys") ?: JSONArray()
            val keys = (0 until keysArr.length()).mapNotNull { i ->
                val k = keysArr.optJSONObject(i) ?: return@mapNotNull null
                FoundKey(k.optInt("sector"), k.optString("type", "A").firstOrNull() ?: 'A', k.optString("key"))
            }
            val tagsArr = o.optJSONArray("tags") ?: JSONArray()
            val tags = (0 until tagsArr.length()).map { tagsArr.optString(it) }.filter { it.isNotEmpty() }
            SavedCard(
                id = UUID.randomUUID().toString(),
                name = o.optString("name", "Import"),
                tagType = tagType,
                uidHex = o.optString("uid"),
                sak = o.optInt("sak"),
                atqaHex = o.optString("atqa"),
                atsHex = o.optString("ats"),
                blocks = blocks,
                tags = tags,
                favorite = o.optBoolean("favorite", false),
                note = o.optString("note", ""),
                keys = keys,
                createdAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        }
    }
}
