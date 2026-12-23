package com.eid.wedjat.library

/** Where a suggestion came from; the address field shows each kind differently. */
enum class SuggestionKind { URL, SEARCH, BOOKMARK, HISTORY }

/** One line in the address field's drop-down. */
data class Suggestion(
    val text: String,
    val kind: SuggestionKind,
    val url: String = "",
    val title: String = "",
    val score: Int = 0,
)

/**
 * What the address field offers while a person types: the address itself, the
 * matching bookmarks, the matching visits, and then the search engine's own
 * suggestions.
 *
 * Everything local is ranked here, without network, so the list is useful on a
 * slow connection and testable without one.
 */
object AddressSuggestions {

    fun local(
        input: String,
        bookmarks: List<Bookmark>,
        history: List<HistoryItem>,
        now: Long,
        limit: Int = 6,
    ): List<Suggestion> {
        val query = input.trim()
        if (query.isEmpty()) return emptyList()
        val folded = TextFold.fold(query)
        val out = ArrayList<Suggestion>(limit)
        val seenUrls = HashSet<String>()

        if (UrlTools.looksLikeUrl(query)) {
            val url = UrlTools.toUrl(query)
            out.add(Suggestion(text = query, kind = SuggestionKind.URL, url = url, title = query, score = TOP))
            seenUrls.add(url)
        } else {
            out.add(Suggestion(text = query, kind = SuggestionKind.SEARCH, title = query, score = TOP))
        }

        bookmarks
            .map { it to bookmarkScore(it, folded) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Bookmark, Int>> { it.second }.thenByDescending { it.first.createdAt })
            .forEach { (bookmark, score) ->
                if (out.size >= limit || !seenUrls.add(bookmark.url)) return@forEach
                out.add(
                    Suggestion(
                        text = bookmark.displayTitle,
                        kind = SuggestionKind.BOOKMARK,
                        url = bookmark.url,
                        title = bookmark.displayTitle,
                        score = score + BOOKMARK_BONUS,
                    ),
                )
            }

        history
            .map { it to HistoryRank.score(it, query, now) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<HistoryItem, Int>> { it.second }.thenByDescending { it.first.visitedAt })
            .forEach { (item, score) ->
                if (out.size >= limit || !seenUrls.add(item.url)) return@forEach
                out.add(
                    Suggestion(
                        text = item.displayTitle,
                        kind = SuggestionKind.HISTORY,
                        url = item.url,
                        title = item.displayTitle,
                        score = score,
                    ),
                )
            }

        return out.take(limit)
    }

    /** Local first, then whatever the engine answered, without repeating a line. */
    fun merge(local: List<Suggestion>, network: List<String>, limit: Int = 8): List<Suggestion> {
        val out = ArrayList<Suggestion>(limit)
        val seen = HashSet<String>()
        local.forEach { suggestion ->
            if (out.size >= limit) return@forEach
            // A saved page and a visit are worth a row even when the engine will
            // also answer with the same words; the search line is not.
            if (suggestion.kind == SuggestionKind.SEARCH || suggestion.kind == SuggestionKind.URL) {
                seen.add(TextFold.fold(suggestion.text))
            }
            out.add(suggestion)
        }
        network.forEach { raw ->
            if (out.size >= limit) return@forEach
            val text = raw.trim()
            if (text.isEmpty() || !seen.add(TextFold.fold(text))) return@forEach
            out.add(Suggestion(text = text, kind = SuggestionKind.SEARCH, title = text))
        }
        return out
    }

    private fun bookmarkScore(bookmark: Bookmark, foldedQuery: String): Int {
        val title = TextFold.fold(bookmark.displayTitle)
        val url = TextFold.fold(bookmark.url)
        val host = TextFold.fold(bookmark.host)
        return when {
            host.startsWith(foldedQuery) -> 400
            title.startsWith(foldedQuery) -> 350
            host.contains(foldedQuery) -> 300
            title.contains(foldedQuery) -> 250
            url.contains(foldedQuery) -> 150
            else -> 0
        }
    }

    private const val TOP = 1_000
    private const val BOOKMARK_BONUS = 500
}
