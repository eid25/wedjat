package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryItemTest {

    @Test
    fun aVisitKnowsItsHost() {
        assertEquals("example.com", HistoryItem(url = "https://www.example.com/a").host)
    }

    @Test
    fun theTitleFallsBackToTheHostAndThenToTheUrl() {
        assertEquals("عنوان", HistoryItem(url = "https://example.com/", title = "عنوان").displayTitle)
        assertEquals("example.com", HistoryItem(url = "https://example.com/", title = "").displayTitle)
        assertEquals("https://", HistoryItem(url = "https://", title = " ").displayTitle)
    }

    @Test
    fun aQueryStartsWideAndUnbounded() {
        val query = HistoryQuery()
        assertEquals("", query.text)
        assertEquals(200, query.limit)
        assertEquals(0, query.offset)
        assertNull(query.from)
        assertNull(query.to)
    }
}
