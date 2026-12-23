package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkBackupTest {

    private val folders = listOf(
        BookmarkFolder(id = 2L, name = "شغل", createdAt = 5L, sort = 2),
        BookmarkFolder(id = 1L, name = "بيت", createdAt = 4L, sort = 1),
    )

    private val bookmarks = listOf(
        Bookmark(id = 10L, url = "https://b.example.com/x", title = "ب", folderId = 2L, createdAt = 200L),
        Bookmark(id = 11L, url = "https://a.example.com/y", title = "أ", folderId = null, createdAt = 100L),
    )

    @Test
    fun aPayloadKeepsTheSectionNameAndVersion() {
        assertEquals("bookmarks", BookmarkBackup.SECTION)
        assertEquals(1, BookmarkBackup.VERSION)
        val parsed = BookmarkBackup.parse(BookmarkBackup.export(folders, bookmarks, 900L))
        assertNotNull(parsed)
    }

    @Test
    fun foldersComeOutInTheirOwnOrderAndBookmarksOldestFirst() {
        val parsed = BookmarkBackup.parse(BookmarkBackup.export(folders, bookmarks, 900L))!!
        assertEquals(listOf("بيت", "شغل"), parsed.folders)
        assertEquals(listOf("https://a.example.com/y", "https://b.example.com/x"), parsed.bookmarks.map { it.url })
    }

    @Test
    fun aBookmarkKeepsTheFolderNameNotTheRowId() {
        val parsed = BookmarkBackup.parse(BookmarkBackup.export(folders, bookmarks, 900L))!!
        assertEquals("", parsed.bookmarks[0].folder)
        assertEquals("شغل", parsed.bookmarks[1].folder)
        assertEquals(200L, parsed.bookmarks[1].createdAt)
    }

    @Test
    fun aBookmarkWhoseFolderIsGoneLandsAtTheTopLevel() {
        val orphan = Bookmark(id = 12L, url = "https://c.example.com/", folderId = 99L, createdAt = 1L)
        val parsed = BookmarkBackup.parse(BookmarkBackup.export(folders, listOf(orphan), 1L))!!
        assertEquals("", parsed.bookmarks.single().folder)
    }

    @Test
    fun textThatIsNotABookmarkBackupIsRejected() {
        assertNull(BookmarkBackup.parse("not json at all"))
        assertNull(BookmarkBackup.parse("[]"))
        assertNull(BookmarkBackup.parse("""{"folders":[]}"""))
        assertNull(BookmarkBackup.parse("""{"version":2,"folders":[],"bookmarks":[]}"""))
        assertNull(BookmarkBackup.parse("""{"version":"1","bookmarks":[]}"""))
    }

    @Test
    fun aRestoreSkipsWhatItCannotUseAndTrimsTheRest() {
        val text = """
            {"version":1,
             "folders":["  بيت  ", "", 3, null],
             "bookmarks":[
               {"url":"https://example.com/a#frag","title":"  عنوان  ","folder":" بيت ","createdAt":42},
               {"url":"  https://example.com/b  ","title":"ب"},
               {"url":"javascript:alert(1)","title":"x"},
               {"title":"no url"},
               {"url":5}
             ]}
        """.trimIndent()
        val parsed = BookmarkBackup.parse(text)!!
        assertEquals(listOf("بيت"), parsed.folders)
        assertEquals(2, parsed.bookmarks.size)
        assertEquals("https://example.com/a", parsed.bookmarks[0].url)
        assertEquals("عنوان", parsed.bookmarks[0].title)
        assertEquals("بيت", parsed.bookmarks[0].folder)
        assertEquals(42L, parsed.bookmarks[0].createdAt)
        assertEquals("https://example.com/b", parsed.bookmarks[1].url)
        assertEquals(0L, parsed.bookmarks[1].createdAt)
    }

    @Test
    fun anEmptyBackupIsStillABackup() {
        val parsed = BookmarkBackup.parse(BookmarkBackup.export(emptyList(), emptyList(), 1L))!!
        assertTrue(parsed.folders.isEmpty())
        assertTrue(parsed.bookmarks.isEmpty())
    }
}
