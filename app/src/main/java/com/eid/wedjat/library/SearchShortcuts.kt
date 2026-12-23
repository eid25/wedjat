package com.eid.wedjat.library

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Custom search shortcuts ("bangs"), e.g. `!w مصر` -> Wikipedia search, `!yt` -> YouTube.
 */
data class SearchShortcut(
    val key: String,
    val label: String,
    val template: String,
)

object SearchShortcuts {

    val defaults: List<SearchShortcut> = listOf(
        SearchShortcut("w", "ويكيبيديا", "https://ar.wikipedia.org/wiki/Special:Search?search=%s"),
        SearchShortcut("yt", "يوتيوب", "https://www.youtube.com/results?search_query=%s"),
        SearchShortcut("gh", "GitHub", "https://github.com/search?q=%s"),
        SearchShortcut("g", "Google", "https://www.google.com/search?q=%s"),
        SearchShortcut("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        SearchShortcut("tr", "ترجمة", "https://translate.google.com/?sl=auto&tl=ar&text=%s"),
    )

    /**
     * Expands an input starting with `!<key> <query>` or `<key> <query>` (when prefixed by `!`).
     * Returns null when the input does not match any shortcut.
     */
    fun expand(rawInput: String, shortcuts: List<SearchShortcut>): String? {
        val trimmed = rawInput.trim()
        if (!trimmed.startsWith("!") || trimmed.length < 2) return null
        val spaceIdx = trimmed.indexOf(' ')
        val key = (if (spaceIdx == -1) trimmed.substring(1) else trimmed.substring(1, spaceIdx))
            .lowercase()
        val query = if (spaceIdx == -1) "" else trimmed.substring(spaceIdx + 1).trim()
        val shortcut = shortcuts.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: return null
        val encoded = URLEncoder.encode(query, "UTF-8")
        return if (shortcut.template.contains("%s")) {
            shortcut.template.replace("%s", encoded)
        } else {
            shortcut.template + encoded
        }
    }

    fun normalizeKey(raw: String): String =
        raw.trim().removePrefix("!").lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }

    fun toJson(list: List<SearchShortcut>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("key", item.key)
                    .put("label", item.label)
                    .put("template", item.template),
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<SearchShortcut> {
        if (raw.isNullOrBlank()) return defaults
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val key = normalizeKey(o.optString("key"))
                    val label = o.optString("label").trim()
                    val template = o.optString("template").trim()
                    if (key.isNotEmpty() && template.startsWith("http")) {
                        add(SearchShortcut(key, label.ifEmpty { key }, template))
                    }
                }
            }.ifEmpty { defaults }
        }.getOrDefault(defaults)
    }
}
