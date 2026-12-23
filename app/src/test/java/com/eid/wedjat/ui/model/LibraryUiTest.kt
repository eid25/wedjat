package com.eid.wedjat.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryUiTest {

    @Test
    fun aHistoryScreenWithNoDaysIsEmpty() {
        assertTrue(HistoryScreenUi().isEmpty)
    }

    @Test
    fun oneDayIsEnoughToFillTheHistoryScreen() {
        val day = HistoryDayUi(dayStart = 0L, label = "النهاردة", rows = emptyList())
        assertFalse(HistoryScreenUi(days = listOf(day)).isEmpty)
    }

    @Test
    fun aHistoryRowCarriesTheHostAndTheTimeItWasReadied() {
        val row = HistoryRow(
            id = 3L,
            url = "https://example.com/a",
            title = "Example",
            host = "example.com",
            visitedAt = 1_700_000_000_000L,
            time = "10:30",
            dayStart = 1_699_999_000_000L,
        )
        assertEquals("example.com", row.host)
        assertEquals("10:30", row.time)
        assertEquals(3L, row.id)
    }

    @Test
    fun aBookmarksScreenWithNoRowsIsEmpty() {
        assertTrue(BookmarksUi().isEmpty)
        assertFalse(
            BookmarksUi(
                rows = listOf(
                    BookmarkRow(
                        id = 1L,
                        url = "https://example.com/",
                        title = "Example",
                        host = "example.com",
                        folderId = null,
                        folderName = "",
                    ),
                ),
            ).isEmpty,
        )
    }

    @Test
    fun aFolderRowSaysHowManyBookmarksItHolds() {
        assertEquals(4, BookmarkFolderRow(id = 2L, name = "شغل", count = 4).count)
    }

    @Test
    fun theBookmarksScreenSaysWhetherTheOpenPageIsSaved() {
        assertFalse(BookmarksUi().currentIsBookmarked)
        assertTrue(BookmarksUi(currentUrl = "https://example.com/", currentIsBookmarked = true).currentIsBookmarked)
    }
}
