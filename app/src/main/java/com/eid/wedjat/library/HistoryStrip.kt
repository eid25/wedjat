package com.eid.wedjat.library

/** One page in the mini history strip, with the place it has in the tab's history. */
data class StripEntry(
    val index: Int,
    val title: String,
    val url: String,
    val current: Boolean,
)

/**
 * The mini history strip: the pages the current tab went through, with the one the
 * user is on marked, cut down to a row that fits under the thumb.
 *
 * Rules kept here so they are unit tested: the current page is always in the window,
 * the window never runs off either end, a page with no address is skipped, and a page
 * with no title is named by its host instead of an empty chip.
 */
object HistoryStrip {

    const val LIMIT = 8

    fun build(
        entries: List<Pair<String, String>>,
        currentIndex: Int,
        limit: Int = LIMIT,
    ): List<StripEntry> {
        val pages = entries.filter { it.first.isNotBlank() }
        if (pages.isEmpty()) return emptyList()
        val size = minOf(limit.coerceAtLeast(1), pages.size)
        val current = currentIndex.coerceIn(0, pages.size - 1)
        val start = (current - size / 2).coerceIn(0, pages.size - size)
        return pages.drop(start).take(size).mapIndexed { offset, page ->
            val index = start + offset
            StripEntry(
                index = index,
                title = label(page.second, page.first),
                url = page.first,
                current = index == current,
            )
        }
    }

    /** The page's title, or its host when the page has none yet. */
    fun label(title: String?, url: String): String {
        val clean = title.orEmpty().trim()
        if (clean.isNotEmpty()) return clean
        val host = url.substringAfter("://", url)
            .substringBefore('/')
            .substringBefore('?')
            .removePrefix("www.")
        return host.ifBlank { url }
    }
}
