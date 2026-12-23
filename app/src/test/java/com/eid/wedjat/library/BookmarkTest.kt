package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkTest {

    @Test
    fun aBookmarkKnowsItsHost() {
        val bookmark = Bookmark(url = "https://www.example.com/page?a=1")
        assertEquals("example.com", bookmark.host)
    }

    @Test
    fun theTitleFallsBackToTheHostAndThenToTheUrl() {
        assertEquals("Example", Bookmark(url = "https://example.com/", title = "Example").displayTitle)
        assertEquals("example.com", Bookmark(url = "https://example.com/", title = "").displayTitle)
        assertEquals("https://", Bookmark(url = "https://", title = "   ").displayTitle)
    }

    @Test
    fun aBookmarkWithoutAFolderSitsAtTheTopLevel() {
        assertEquals(null, Bookmark(url = "https://example.com/").folderId)
        assertEquals(7L, Bookmark(url = "https://example.com/", folderId = 7L).folderId)
    }

    @Test
    fun aFolderCountsWhatIsInsideIt() {
        val folder = BookmarkFolder(id = 3L, name = "قراية", createdAt = 10L, sort = 2)
        val count = FolderCount(folder = folder, count = 5)
        assertEquals("قراية", count.folder.name)
        assertEquals(5, count.count)
    }

    @Test
    fun anImportThatChangedNothingSaysSo() {
        assertFalse(BookmarkImport().changed)
        assertFalse(BookmarkImport(bookmarksSkipped = 4).changed)
        assertTrue(BookmarkImport(bookmarksAdded = 1).changed)
        assertTrue(BookmarkImport(foldersAdded = 1).changed)
    }
}
