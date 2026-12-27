package de.jonte.chameleon.data

import org.json.JSONObject
import java.io.File

object Backup {
    fun export(cardStore: CardStore, dictStore: DictionaryStore, idLog: IdLogStore): String {
        val o = JSONObject()
        o.put("cards", readFile(cardStore.file()))
        o.put("dictionaries", readFile(dictStore.file()))
        o.put("idlog", readFile(idLog.file()))
        return o.toString(2)
    }

    fun import(text: String, cardStore: CardStore, dictStore: DictionaryStore, idLog: IdLogStore) {
        val o = JSONObject(text)
        writeFile(cardStore.file(), o.optString("cards"))
        writeFile(dictStore.file(), o.optString("dictionaries"))
        writeFile(idLog.file(), o.optString("idlog"))
    }

    private fun readFile(f: File): String = if (f.exists()) f.readText() else ""
    private fun writeFile(f: File, content: String) {
        if (content.isNotBlank()) f.writeText(content)
    }
}
