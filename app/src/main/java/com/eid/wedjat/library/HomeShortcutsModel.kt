package com.eid.wedjat.library

import org.json.JSONArray
import org.json.JSONObject

data class HomeShortcut(
    val id: String,
    val title: String,
    val url: String,
)

object HomeShortcutsModel {

    val defaults: List<HomeShortcut> = listOf(
        HomeShortcut("ddg", "DuckDuckGo", "https://duckduckgo.com"),
        HomeShortcut("wiki", "ويكيبيديا", "https://ar.wikipedia.org"),
        HomeShortcut("yt", "يوتيوب", "https://m.youtube.com"),
        HomeShortcut("gh", "GitHub", "https://github.com"),
        HomeShortcut("news", "أخبار", "https://www.aljazeera.net"),
        HomeShortcut("tr", "ترجمة", "https://translate.google.com"),
    )

    fun move(list: List<HomeShortcut>, id: String, delta: Int): List<HomeShortcut> {
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return list
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return list
        val mutable = list.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return mutable
    }

    fun add(list: List<HomeShortcut>, title: String, rawUrl: String, id: String = "sc_${System.currentTimeMillis()}"): List<HomeShortcut> {
        val url = rawUrl.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        val cleanTitle = title.trim().ifEmpty { UrlCleaner.domainOf(url) ?: url }
        return list + HomeShortcut(id, cleanTitle, url)
    }

    fun remove(list: List<HomeShortcut>, id: String): List<HomeShortcut> =
        list.filterNot { it.id == id }

    fun toJson(list: List<HomeShortcut>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().put("id", s.id).put("title", s.title).put("url", s.url))
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<HomeShortcut> {
        if (raw.isNullOrBlank()) return defaults
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim()
                    val title = o.optString("title").trim()
                    val url = o.optString("url").trim()
                    if (id.isNotEmpty() && url.startsWith("http")) {
                        add(HomeShortcut(id, title.ifEmpty { url }, url))
                    }
                }
            }.ifEmpty { defaults }
        }.getOrDefault(defaults)
    }
}
