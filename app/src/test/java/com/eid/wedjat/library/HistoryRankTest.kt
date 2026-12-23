package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRankTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000L * day

    private fun item(
        url: String = "https://example.com/page",
        title: String = "Example Page",
        visitedAt: Long = now,
        visitCount: Int = 1,
    ) = HistoryItem(url = url, title = title, visitedAt = visitedAt, visitCount = visitCount)

    @Test
    fun anExactHostBeatsEverythingElse() {
        val base = 90 + 2
        assertEquals(500 + base, HistoryRank.score(item(), "example.com", now))
    }

    @Test
    fun theMatchIsRankedByWhereItWasFound() {
        val base = 90 + 2
        assertEquals(400 + base, HistoryRank.score(item(), "exa", now))
        assertEquals(350 + base, HistoryRank.score(item(), "example page", now))
        assertEquals(300 + base, HistoryRank.score(item(), "ample", now))
        assertEquals(250 + base, HistoryRank.score(item(), "page", now))
        assertEquals(
            150 + base,
            HistoryRank.score(item(url = "https://example.com/مقال", title = "حاجة"), "مقال", now),
        )
    }

    @Test
    fun aVisitThatDoesNotMatchScoresZero() {
        assertEquals(0, HistoryRank.score(item(), "مفيش", now))
    }

    @Test
    fun theSearchIsCaseAndScriptInsensitive() {
        assertEquals(
            HistoryRank.score(item(title = "مدرسة"), "مدرسه", now),
            HistoryRank.score(item(title = "مدرسة"), "مدرسة", now),
        )
        assertEquals(
            HistoryRank.score(item(title = "Example"), "example", now),
            HistoryRank.score(item(title = "Example"), "EXAMPLE", now),
        )
    }

    @Test
    fun recencyFallsInBands() {
        assertEquals(500 + 90 + 2, HistoryRank.score(item(visitedAt = now), "example.com", now))
        assertEquals(500 + 70 + 2, HistoryRank.score(item(visitedAt = now - day), "example.com", now))
        assertEquals(500 + 50 + 2, HistoryRank.score(item(visitedAt = now - 3 * day), "example.com", now))
        assertEquals(500 + 30 + 2, HistoryRank.score(item(visitedAt = now - 10 * day), "example.com", now))
        assertEquals(500 + 15 + 2, HistoryRank.score(item(visitedAt = now - 100 * day), "example.com", now))
        assertEquals(500 + 5 + 2, HistoryRank.score(item(visitedAt = now - 400 * day), "example.com", now))
    }

    @Test
    fun aVisitFromTheFutureIsTreatedAsToday() {
        assertEquals(
            HistoryRank.score(item(visitedAt = now), "example.com", now),
            HistoryRank.score(item(visitedAt = now + 5 * day), "example.com", now),
        )
    }

    @Test
    fun repeatsCountButOnlyUpToTwenty() {
        assertEquals(500 + 90 + 2, HistoryRank.score(item(visitCount = 0), "example.com", now))
        assertEquals(500 + 90 + 10, HistoryRank.score(item(visitCount = 5), "example.com", now))
        assertEquals(500 + 90 + 40, HistoryRank.score(item(visitCount = 50), "example.com", now))
    }

    @Test
    fun anEmptyQueryKeepsEverythingAndRanksByRecencyAndRepeats() {
        assertEquals(90 + 2, HistoryRank.score(item(), "", now))
        assertEquals(90 + 2, HistoryRank.score(item(), "   ", now))
        assertEquals(1, HistoryRank.matching(listOf(item(url = "https://nothing.org/", title = "")), "", now).size)
    }

    @Test
    fun matchingDropsWhatDoesNotMatchAndSortsTheRest() {
        val older = item(url = "https://example.com/", visitedAt = now - 10 * day)
        val newer = item(url = "https://other.com/", title = "example", visitedAt = now)
        val unrelated = item(url = "https://nothing.org/", title = "nothing")

        val result = HistoryRank.matching(listOf(older, unrelated, newer), "example", now)

        assertEquals(listOf(newer, older), result)
    }

    @Test
    fun theNewerVisitWinsWhenBothMatchTheSameWay() {
        val older = item(url = "https://example.com/", visitedAt = now - 10 * day)
        val newer = item(url = "https://example.com/", visitedAt = now)
        assertEquals(listOf(newer, older), HistoryRank.matching(listOf(older, newer), "example", now))
    }

    @Test
    fun orderKeepsEverything() {
        val a = item(url = "https://example.com/", visitedAt = now)
        val b = item(url = "https://nothing.org/", title = "nothing", visitedAt = now - day)
        assertEquals(2, HistoryRank.order(listOf(a, b), "example", now).size)
    }
}
