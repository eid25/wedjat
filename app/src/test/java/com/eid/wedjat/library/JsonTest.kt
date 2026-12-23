package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonTest {

    @Test
    fun `a nested payload survives a round trip`() {
        val payload = linkedMapOf<String, Any?>(
            "version" to 1,
            "exportedAt" to 1_700_000_000_000L,
            "folders" to listOf("عمل", "دراسة"),
            "bookmarks" to listOf(
                linkedMapOf<String, Any?>("url" to "https://example.com/a?b=1", "title" to "عنوان \"مقتبس\"", "folder" to "عمل", "createdAt" to 5L),
                linkedMapOf<String, Any?>("url" to "https://example.com/b", "title" to "سطر\nجديد", "folder" to "", "createdAt" to 6L),
            ),
            "empty" to emptyList<String>(),
            "flag" to false,
            "nothing" to null,
        )
        val text = Json.write(payload)
        val back = Json.parse(text) as Map<*, *>

        assertEquals(1, (back["version"] as Number).toInt())
        assertEquals(1_700_000_000_000L, (back["exportedAt"] as Number).toLong())
        assertEquals(listOf("عمل", "دراسة"), back["folders"])
        assertEquals(false, back["flag"])
        assertNull(back["nothing"])
        assertEquals(emptyList<Any?>(), back["empty"])
        val first = (back["bookmarks"] as List<*>).first() as Map<*, *>
        assertEquals("عنوان \"مقتبس\"", first["title"])
        assertEquals("https://example.com/a?b=1", first["url"])
    }

    @Test
    fun `integers come back whole and fractions come back as doubles`() {
        assertEquals(42L, Json.parse("42"))
        assertEquals(-7L, Json.parse("-7"))
        assertEquals(1.5, Json.parse("1.5") as Double, 0.0001)
        assertEquals(1000.0, Json.parse("1e3") as Double, 0.0001)
    }

    @Test
    fun `control characters are escaped and read back`() {
        val text = "a\tb\u0001c"
        val written = Json.write(text)
        assertTrue(written.contains("\\t"))
        assertTrue(written.contains("\\u0001"))
        assertEquals(text, Json.parse(written))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `trailing text is refused`() {
        Json.parse("{\"a\":1} x")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an unterminated string is refused`() {
        Json.parse("{\"a\":\"b}")
    }

    @Test
    fun `a backup payload written by the store reads back with its folders`() {
        val payload = BookmarkBackup.export(
            folders = listOf(BookmarkFolder(id = 3, name = "عمل", sort = 0)),
            bookmarks = listOf(Bookmark(id = 1, url = "https://a.example", title = "A", folderId = 3, createdAt = 10)),
            exportedAt = 99,
        )
        val parsed = BookmarkBackup.parse(payload)
        assertEquals(listOf("عمل"), parsed?.folders)
        assertEquals("عمل", parsed?.bookmarks?.first()?.folder)
        assertEquals("https://a.example", parsed?.bookmarks?.first()?.url)
        assertNull(BookmarkBackup.parse("{}"))
    }
}
