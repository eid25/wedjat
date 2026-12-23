package com.eid.wedjat.core

enum class SearchEngine(
    val id: String,
    val label: String,
    val template: String,
) {
    GOOGLE("google", "جوجل", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("ddg", "دك دك جو", "https://duckduckgo.com/?q=%s"),
    BING("bing", "بينج", "https://www.bing.com/search?q=%s"),
    YANDEX("yandex", "ياندكس", "https://yandex.com/search/?text=%s");

    fun urlFor(query: String): String =
        template.format(java.net.URLEncoder.encode(query, "UTF-8"))

    companion object {
        fun of(id: String?): SearchEngine = entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}
