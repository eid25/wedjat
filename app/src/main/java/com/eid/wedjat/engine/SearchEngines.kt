package com.eid.wedjat.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * One search engine: the result template, where its suggestions come from and
 * where a reverse image search goes. A custom engine is the same shape with
 * `builtIn = false`, so nothing downstream has to special-case it.
 */
data class EngineDef(
    val id: String,
    val name: String,
    val template: String,
    val suggest: String? = null,
    val reverseImage: String? = null,
    val builtIn: Boolean = false,
)

object SearchEngines {

    val builtIn: List<EngineDef> = listOf(
        EngineDef(
            id = "google",
            name = "جوجل",
            template = "https://www.google.com/search?q=%s",
            suggest = "https://suggestqueries.google.com/complete/search?client=firefox&hl=ar&q=%s",
            reverseImage = "https://lens.google.com/uploadbyurl?url=%s",
            builtIn = true,
        ),
        EngineDef(
            id = "ddg",
            name = "دك دك جو",
            template = "https://duckduckgo.com/?q=%s",
            suggest = "https://duckduckgo.com/ac/?type=list&q=%s",
            reverseImage = "https://lens.google.com/uploadbyurl?url=%s",
            builtIn = true,
        ),
        EngineDef(
            id = "bing",
            name = "بينج",
            template = "https://www.bing.com/search?q=%s",
            suggest = "https://api.bing.com/osjson.aspx?query=%s",
            reverseImage = "https://www.bing.com/images/searchbyimage/upload?cbir=sbi&imgurl=%s",
            builtIn = true,
        ),
        EngineDef(
            id = "yandex",
            name = "ياندكس",
            template = "https://yandex.com/search/?text=%s",
            suggest = "https://suggest.yandex.com/suggest-ff.cgi?part=%s",
            reverseImage = "https://yandex.com/images/search?rpt=imageview&url=%s",
            builtIn = true,
        ),
    )

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun urlFor(engine: EngineDef, query: String): String {
        val encoded = encode(query)
        return if (engine.template.contains("%s")) engine.template.format(encoded)
        else engine.template + encoded
    }

    fun suggestionsUrl(engine: EngineDef, query: String): String? {
        val template = engine.suggest ?: return null
        if (!template.contains("%s")) return null
        return template.format(encode(query))
    }

    fun reverseImageUrl(engine: EngineDef, imageUrl: String): String? {
        val template = engine.reverseImage ?: return null
        return template.format(encode(imageUrl))
    }

    /** A bare host or a URL goes straight there; anything else is a search. */
    fun looksLikeUrl(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.contains("://")) return true
        if (trimmed.startsWith("about:")) return true
        if (trimmed.contains(" ")) return false
        return trimmed.contains(".") && !trimmed.startsWith(".") && trimmed.length > 3
    }

    fun resolve(engine: EngineDef, input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return "about:blank"
        if (trimmed.contains("://") || trimmed.startsWith("about:")) return trimmed
        if (looksLikeUrl(trimmed)) return "https://$trimmed"
        return urlFor(engine, trimmed)
    }

    /** Parses the four suggestion formats we talk to, without trusting their shape. */
    fun parseSuggestions(body: String?): List<String> {
        if (body.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until array.length()) {
            when (val item = array.opt(i)) {
                is String -> out.add(item)
                is JSONObject -> item.optString("phrase", "").takeIf { it.isNotBlank() }?.let { out.add(it) }
                is JSONArray -> {
                    for (j in 0 until item.length()) {
                        val inner = item.opt(j)
                        if (inner is String) out.add(inner)
                        else if (inner is JSONObject) {
                            inner.optString("phrase", "").takeIf { it.isNotBlank() }?.let { out.add(it) }
                        }
                    }
                }
            }
        }
        return out.filter { it.isNotBlank() }.distinct().take(8)
    }

    suspend fun fetchSuggestions(engine: EngineDef, query: String): List<String> {
        val url = suggestionsUrl(engine, query) ?: return emptyList()
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Wedjat")
                    setRequestProperty("Accept", "application/json,text/javascript,*/*")
                }
                try {
                    if (connection.responseCode !in 200..299) return@runCatching emptyList()
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    parseSuggestions(body)
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * The engine list plus which one is selected: four built-ins and whatever custom
 * engines the user adds. Persisted here rather than in SettingsStore because a
 * custom engine is not one of the four enum values.
 */
class EngineStore(context: Context) {

    private val prefs = context.getSharedPreferences("wedjat_engines", Context.MODE_PRIVATE)

    private val _custom = MutableStateFlow(loadCustom())
    val custom: StateFlow<List<EngineDef>> = _custom.asStateFlow()

    private val _selectedId = MutableStateFlow(prefs.getString(KEY_SELECTED, "google") ?: "google")
    val selectedId: StateFlow<String> = _selectedId.asStateFlow()

    private val _suggestions = MutableStateFlow(prefs.getBoolean(KEY_SUGGEST, true))
    val suggestionsEnabled: StateFlow<Boolean> = _suggestions.asStateFlow()

    val all: List<EngineDef> get() = SearchEngines.builtIn + _custom.value

    fun selected(): EngineDef =
        all.firstOrNull { it.id == _selectedId.value } ?: SearchEngines.builtIn.first()

    fun select(id: String) {
        if (all.none { it.id == id }) return
        prefs.edit().putString(KEY_SELECTED, id).apply()
        _selectedId.value = id
    }

    fun setSuggestionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SUGGEST, enabled).apply()
        _suggestions.value = enabled
    }

    /** Returns the new engine id, or null when the template has no %s or the name is empty. */
    fun add(name: String, template: String): String? {
        val cleanName = name.trim()
        var cleanTemplate = template.trim()
        if (cleanName.isEmpty() || cleanTemplate.isEmpty()) return null
        if (!cleanTemplate.contains("%s")) {
            cleanTemplate = if (cleanTemplate.contains("?")) "$cleanTemplate=%s" else "$cleanTemplate?q=%s"
        }
        if (!cleanTemplate.startsWith("http")) return null
        val id = "custom-" + System.currentTimeMillis().toString(36)
        val next = _custom.value + EngineDef(
            id = id,
            name = cleanName,
            template = cleanTemplate,
            suggest = null,
            reverseImage = null,
            builtIn = false,
        )
        _custom.value = next
        save(next)
        return id
    }

    fun remove(id: String) {
        val next = _custom.value.filterNot { it.id == id }
        if (next.size == _custom.value.size) return
        _custom.value = next
        save(next)
        if (_selectedId.value == id) select("google")
    }

    private fun loadCustom(): List<EngineDef> = runCatching {
        val array = JSONArray(prefs.getString(KEY_CUSTOM, "[]"))
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            EngineDef(
                id = o.optString("id"),
                name = o.optString("name"),
                template = o.optString("template"),
                suggest = o.optString("suggest").ifBlank { null },
                reverseImage = o.optString("reverseImage").ifBlank { null },
                builtIn = false,
            )
        }
    }.getOrDefault(emptyList())

    private fun save(list: List<EngineDef>) {
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("template", it.template),
            )
        }
        prefs.edit().putString(KEY_CUSTOM, array.toString()).apply()
    }

    private companion object {
        const val KEY_CUSTOM = "custom_engines"
        const val KEY_SELECTED = "selected_engine"
        const val KEY_SUGGEST = "suggestions_enabled"
    }
}
