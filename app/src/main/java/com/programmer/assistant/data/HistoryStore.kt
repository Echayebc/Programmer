package com.programmer.assistant.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local file-backed history store keeping prompt/response entries on device.
 */
class HistoryStore(private val file: File, private val maxEntries: Int = 100) {

    @Synchronized
    fun loadAll(): List<HistoryEntry> {
        if (!file.exists()) return emptyList()
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val providerName = obj.optString("provider", AiProvider.GEMINI.name)
                    val provider = AiProvider.entries.firstOrNull { it.name == providerName }
                        ?: AiProvider.GEMINI
                    add(
                        HistoryEntry(
                            id = obj.optString("id"),
                            prompt = obj.optString("prompt"),
                            response = obj.optString("response"),
                            provider = provider,
                            model = obj.optString("model"),
                            timestampMillis = obj.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun add(entry: HistoryEntry): List<HistoryEntry> {
        val updated = (listOf(entry) + loadAll().filterNot { it.id == entry.id })
            .take(maxEntries)
        persist(updated)
        return updated
    }

    @Synchronized
    fun delete(id: String): List<HistoryEntry> {
        val updated = loadAll().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    @Synchronized
    fun clear(): List<HistoryEntry> {
        persist(emptyList())
        return emptyList()
    }

    private fun persist(entries: List<HistoryEntry>) {
        file.parentFile?.mkdirs()
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
                .put("id", entry.id)
                .put("prompt", entry.prompt)
                .put("response", entry.response)
                .put("provider", entry.provider.name)
                .put("model", entry.model)
                .put("timestampMillis", entry.timestampMillis)
            array.put(obj)
        }
        file.writeText(array.toString(), Charsets.UTF_8)
    }
}
