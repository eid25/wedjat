package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkStoreTest {

    private val dao = MemoryBookmarkDao()
    private var now = 1_700_000_000_000L
    private val store = BookmarkStore(dao) { now }

    @Test
    fun `a page is saved once and only when it is a page`() {
        assertNull(store.add("about:blank", ""))
        assertNull(store.add("", ""))
        val saved = store.add("https://example.com/a#top", "Example")
        assertNotNull(saved)
        assertEquals("https://example.com/a", saved?.url)
        assertEquals(1, store.bookmarks().size)

        now += 1_000
        val again = store.add("https://example.com/a", "Example again")
        assertEquals(saved?.id, again?.id)
        assertEquals("Example again", again?.title)
        assertEquals(1, store.bookmarks().size)
    }

    @Test
    fun `the star adds and removes`() {
        assertTrue(store.toggle("https://example.com", "Example"))
        assertTrue(store.isBookmarked("https://example.com"))
        assertFalse(store.toggle("https://example.com", "Example"))
        assertFalse(store.isBookmarked("https://example.com"))
    }

    @Test
    fun `folders are created once per name and hold their bookmarks`() {
        val work = store.createFolder("عمل")
        assertNotNull(work)
        assertEquals(work, store.createFolder(" عمل "))
        assertEquals(1, store.folders().size)

        store.add("https://a.example", "A", work)
        now += 1_000
        store.add("https://b.example", "B", work)
        now += 1_000
        store.add("https://c.example", "C")

        assertEquals(2, store.folders().first().count)
        assertEquals(listOf("https://b.example", "https://a.example"), store.bookmarks(folderId = work).map { it.url })
        assertEquals(1, store.bookmarks().count { it.folderId == null })
    }

    @Test
    fun `renaming a folder refuses a name another folder already has`() {
        val work = store.createFolder("عمل")!!
        val study = store.createFolder("دراسة")!!
        assertFalse(store.renameFolder(study, "عمل"))
        assertTrue(store.renameFolder(study, "كتب"))
        assertEquals("كتب", store.folders().first { it.folder.id == study }.folder.name)
        assertEquals(2, store.folders().size)
        assertNotNull(work)
    }

    @Test
    fun `deleting a folder keeps its bookmarks at the top level`() {
        val work = store.createFolder("عمل")!!
        store.add("https://a.example", "A", work)
        assertEquals(1, store.deleteFolder(work))
        assertEquals(0, store.folders().size)
        assertEquals(null, store.bookmarks().first().folderId)
    }

    @Test
    fun `an edit cannot steal another bookmark's address`() {
        val first = store.add("https://a.example", "A")!!
        val second = store.add("https://b.example", "B")!!
        assertFalse(store.update(second.id, "B", "https://a.example", null))
        assertTrue(store.update(second.id, "B", "https://c.example", null))
        assertEquals("https://c.example", store.find("https://c.example")?.url)
        assertEquals("https://a.example", dao.bookmark(first.id)?.url)
    }

    @Test
    fun `the list filters by folder and ranks by the typed text`() {
        store.add("https://madrasa.example", "مدرسة")
        now += 1_000
        store.add("https://example.com/lesson", "درس في المدرسة")
        now += 1_000
        store.add("https://other.example", "أخبار")

        assertEquals(2, store.bookmarks("مدرسه").size)
        assertEquals("https://madrasa.example", store.bookmarks("مدرسه").first().url)
        assertEquals(3, store.bookmarks().size)
    }

    @Test
    fun `a backup carries folders by name and restores into them`() {
        val work = store.createFolder("عمل")!!
        store.add("https://a.example", "A", work)
        now += 1_000
        store.add("https://b.example", "B")
        val payload = store.exportJson()

        val freshDao = MemoryBookmarkDao()
        val fresh = BookmarkStore(freshDao) { now }
        val result = fresh.importJson(payload)

        assertEquals(1, result.foldersAdded)
        assertEquals(2, result.bookmarksAdded)
        assertEquals(0, result.bookmarksSkipped)
        val folder = fresh.folders().first().folder
        assertEquals("عمل", folder.name)
        assertEquals("https://a.example", fresh.bookmarks(folderId = folder.id).first().url)
        assertEquals("https://b.example", fresh.bookmarks().first { it.folderId == null }.url)
    }

    @Test
    fun `importing the same backup twice adds nothing the second time`() {
        store.add("https://a.example", "A")
        val payload = store.exportJson()
        val result = store.importJson(payload)
        assertEquals(0, result.bookmarksAdded)
        assertEquals(1, result.bookmarksSkipped)
        assertFalse(result.changed)
    }

    @Test
    fun `text that is not a bookmark backup changes nothing`() {
        store.add("https://a.example", "A")
        assertFalse(store.importJson("not json").changed)
        assertFalse(store.importJson("{\"version\":99}").changed)
        assertEquals(1, store.bookmarks().size)
    }
}
