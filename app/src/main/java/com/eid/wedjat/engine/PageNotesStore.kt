package com.eid.wedjat.engine

import android.content.Context
import com.eid.wedjat.core.PrefsFiles
import com.eid.wedjat.library.UrlCleaner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class PageNote(
    val url: String,
    val title: String,
    val text: String,
    val updatedAt: Long,
)

/**
 * Stores per-page notes keyed by clean URL (#29).
 */
class PageNotesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PrefsFiles.NOTES, Context.MODE_PRIVATE)

    private val _notes = MutableStateFlow(load())
    val notes: StateFlow<List<PageNote>> = _notes.asStateFlow()

    fun keyFor(url: String): String = UrlCleaner.clean(url).trimEnd('/')

    fun noteFor(url: String?): PageNote? {
        if (url.isNullOrBlank()) return null
        val key = keyFor(url)
        return _notes.value.firstOrNull { it.url == key }
    }

    fun save(url: String, title: String, text: String) {
        if (url.isBlank()) return
        val key = keyFor(url)
        val cleanText = text.trim()
        val remaining = _notes.value.filterNot { it.url == key }
        val next = if (cleanText.isEmpty()) {
            remaining
        } else {
            (listOf(PageNote(key, title.ifBlank { key }, cleanText, System.currentTimeMillis())) + remaining)
                .take(MAX_NOTES)
        }
        persist(next)
    }

    fun delete(url: String) {
        val key = keyFor(url)
        persist(_notes.value.filterNot { it.url == key })
    }

    fun clearHost(host: String) {
        val norm = host.trim().lowercase().removePrefix("www.")
        persist(_notes.value.filterNot { UrlCleaner.domainOf(it.url) == norm })
    }

    private fun load(): List<PageNote> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_NOTES, "[]"))
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url")
                val text = o.optString("text")
                if (url.isNotBlank() && text.isNotBlank()) {
                    add(PageNote(url, o.optString("title", url), text, o.optLong("updatedAt", 0L)))
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun persist(list: List<PageNote>) {
        _notes.value = list
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(
                JSONObject()
                    .put("url", n.url)
                    .put("title", n.title)
                    .put("text", n.text)
                    .put("updatedAt", n.updatedAt),
            )
        }
        prefs.edit().putString(KEY_NOTES, arr.toString()).apply()
    }

    private companion object {
        const val KEY_NOTES = "page_notes"
        const val MAX_NOTES = 200
    }
}
