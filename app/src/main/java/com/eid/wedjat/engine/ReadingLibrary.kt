package com.eid.wedjat.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class SavedPage(
    val url: String,
    val title: String,
    val addedAt: Long,
    val read: Boolean = false,
    val category: String = DEFAULT_CATEGORY,
) {
    companion object {
        const val DEFAULT_CATEGORY = "عام"
    }
}

data class SavedQuote(
    val text: String,
    val url: String,
    val title: String,
    val addedAt: Long,
)

/**
 * The reading list, the saved quotes and the search history: plain JSON in
 * SharedPreferences, newest first, capped so the file cannot grow without bound.
 */
class ReadingLibrary(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _readingList = MutableStateFlow(loadPages())
    val readingList: StateFlow<List<SavedPage>> = _readingList.asStateFlow()

    private val _quotes = MutableStateFlow(loadQuotes())
    val quotes: StateFlow<List<SavedQuote>> = _quotes.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val searchHistory: StateFlow<List<String>> = _history.asStateFlow()

    /* ---------------------------- reading list ---------------------------- */

    fun addPage(url: String, title: String, category: String = SavedPage.DEFAULT_CATEGORY): Boolean {
        if (url.isBlank()) return false
        if (_readingList.value.any { it.url == url }) return false
        val cleanCat = category.trim().ifBlank { SavedPage.DEFAULT_CATEGORY }
        val next = (listOf(SavedPage(url, title.ifBlank { url }, System.currentTimeMillis(), read = false, category = cleanCat)) +
            _readingList.value).take(MAX_PAGES)
        _readingList.value = next
        savePages(next)
        return true
    }

    fun setCategory(url: String, category: String) {
        val cleanCat = category.trim().ifBlank { SavedPage.DEFAULT_CATEGORY }
        val next = _readingList.value.map { if (it.url == url) it.copy(category = cleanCat) else it }
        _readingList.value = next
        savePages(next)
    }

    fun removePage(url: String) {
        val next = _readingList.value.filterNot { it.url == url }
        _readingList.value = next
        savePages(next)
    }

    fun setRead(url: String, read: Boolean) {
        val next = _readingList.value.map { if (it.url == url) it.copy(read = read) else it }
        _readingList.value = next
        savePages(next)
    }

    fun isSaved(url: String): Boolean = _readingList.value.any { it.url == url }

    /* ------------------------------- quotes ------------------------------- */

    fun addQuote(text: String, url: String, title: String): Boolean {
        val clean = text.trim()
        if (clean.length < 3) return false
        val next = (listOf(SavedQuote(clean, url, title.ifBlank { url }, System.currentTimeMillis())) +
            _quotes.value).take(MAX_QUOTES)
        _quotes.value = next
        saveQuotes(next)
        return true
    }

    fun removeQuote(addedAt: Long) {
        val next = _quotes.value.filterNot { it.addedAt == addedAt }
        _quotes.value = next
        saveQuotes(next)
    }

    /* --------------------------- search history --------------------------- */

    fun recordSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val next = (listOf(clean) + _history.value.filterNot { it.equals(clean, true) }).take(MAX_HISTORY)
        _history.value = next
        prefs.edit().putString(KEY_HISTORY, JSONArray(next).toString()).apply()
    }

    fun removeSearch(query: String) {
        val next = _history.value.filterNot { it == query }
        _history.value = next
        prefs.edit().putString(KEY_HISTORY, JSONArray(next).toString()).apply()
    }

    fun clearSearchHistory() {
        _history.value = emptyList()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    /* ------------------------------ storage ------------------------------ */

    private fun loadPages(): List<SavedPage> = runCatching {
        val array = JSONArray(prefs.getString(KEY_PAGES, "[]"))
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            SavedPage(
                url = o.optString("url"),
                title = o.optString("title"),
                addedAt = o.optLong("addedAt"),
                read = o.optBoolean("read"),
                category = o.optString("category", SavedPage.DEFAULT_CATEGORY).ifBlank { SavedPage.DEFAULT_CATEGORY },
            )
        }
    }.getOrDefault(emptyList())

    private fun savePages(list: List<SavedPage>) {
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject()
                    .put("url", it.url)
                    .put("title", it.title)
                    .put("addedAt", it.addedAt)
                    .put("read", it.read)
                    .put("category", it.category),
            )
        }
        prefs.edit().putString(KEY_PAGES, array.toString()).apply()
    }

    private fun loadQuotes(): List<SavedQuote> = runCatching {
        val array = JSONArray(prefs.getString(KEY_QUOTES, "[]"))
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            SavedQuote(
                text = o.optString("text"),
                url = o.optString("url"),
                title = o.optString("title"),
                addedAt = o.optLong("addedAt"),
            )
        }
    }.getOrDefault(emptyList())

    private fun saveQuotes(list: List<SavedQuote>) {
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject()
                    .put("text", it.text)
                    .put("url", it.url)
                    .put("title", it.title)
                    .put("addedAt", it.addedAt),
            )
        }
        prefs.edit().putString(KEY_QUOTES, array.toString()).apply()
    }

    private fun loadHistory(): List<String> = runCatching {
        val array = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
        (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    private companion object {
        const val PREFS = "wedjat_library"
        const val KEY_PAGES = "reading_list"
        const val KEY_QUOTES = "quotes"
        const val KEY_HISTORY = "search_history"
        const val MAX_PAGES = 200
        const val MAX_QUOTES = 200
        const val MAX_HISTORY = 100
    }
}
