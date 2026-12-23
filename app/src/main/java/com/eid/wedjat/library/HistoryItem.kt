package com.eid.wedjat.library

/** One visit: a page, its title, when it was opened, and how many times in a row. */
data class HistoryItem(
    val id: Long = 0L,
    val url: String,
    val title: String = "",
    val visitedAt: Long = 0L,
    val visitCount: Int = 1,
) {
    val host: String get() = UrlTools.host(url)

    val displayTitle: String get() = title.ifBlank { host.ifBlank { url } }
}

/** What a history read asks for: text, an optional window, and a page of results. */
data class HistoryQuery(
    val text: String = "",
    val limit: Int = 200,
    val offset: Int = 0,
    val from: Long? = null,
    val to: Long? = null,
)
