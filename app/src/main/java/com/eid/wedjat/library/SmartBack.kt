package com.eid.wedjat.library

/**
 * The smart back button (feature 16).
 *
 * Plain back walks the tab's back-forward list one step at a time, so a login bounce,
 * a redirect or a share sheet drops you on a site you never meant to open. Smart back
 * jumps over those steps: it looks back for the nearest earlier page on the same
 * registrable site as the page you are on, and takes a plain single step only when
 * there is none.
 *
 * No Android imports: the rule is a pure function, covered by unit tests.
 */
object SmartBack {

    /** How far back the button looks before it gives up and takes one plain step. */
    const val MAX_SKIP = 12

    /** One page in a tab's back-forward list, with its position in that list. */
    data class Entry(val index: Int, val url: String)

    /** The registrable site of a page, or null for a page that cannot own one. */
    fun siteOf(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return SiteContainers.siteKey(UrlTools.host(url))
    }

    /**
     * The index to jump to, or null when a plain one-step back is the right move:
     * the current page has no site, or nothing earlier in the list shares it.
     */
    fun target(entries: List<Entry>, currentIndex: Int): Int? {
        if (entries.isEmpty() || currentIndex <= 0) return null
        val current = entries.firstOrNull { it.index == currentIndex } ?: return null
        val site = siteOf(current.url) ?: return null
        val earlier = entries.filter { it.index in 0 until currentIndex }.sortedByDescending { it.index }
        var looked = 0
        for (entry in earlier) {
            if (looked >= MAX_SKIP) break
            looked++
            if (siteOf(entry.url) == site) return entry.index
        }
        return null
    }

    /**
     * Where a back press lands: the smart target when there is one, otherwise the
     * single step before the current page. Null when there is nowhere to go.
     */
    fun destination(entries: List<Entry>, currentIndex: Int): Int? {
        if (entries.isEmpty() || currentIndex <= 0) return null
        if (entries.none { it.index == currentIndex }) return null
        target(entries, currentIndex)?.let { return it }
        return currentIndex - 1
    }
}
