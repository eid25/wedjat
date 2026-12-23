package com.eid.wedjat.engine

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reader trusts the companion extension for the extraction and does the rest
 * here: numbering a list, deciding the direction of the text, counting words and
 * cutting the article into utterances. All of it is pure, so all of it is tested.
 */
class ReaderExtractorTest {

    private fun block(type: String, text: String = "", ordered: Boolean = false): JSONObject =
        JSONObject().put("type", type).put("text", text).put("ordered", ordered)

    private fun page(vararg blocks: JSONObject): JSONObject = JSONObject()
        .put("url", "https://host/article")
        .put("title", "عنوان المقال")
        .put("blocks", JSONArray(blocks.toList()))

    @Test
    fun `a numbered list counts up and starts again in the next list`() {
        val article = ReaderExtractor.parse(
            page(
                block("p", "مقدمة"),
                block("li", "أول", ordered = true),
                block("li", "تاني", ordered = true),
                block("li", "تالت", ordered = true),
                block("p", "فاصل"),
                block("li", "واحد", ordered = true),
                block("li", "اتنين", ordered = true),
            ),
        )!!
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2), article.blocks.map { it.number })
    }

    @Test
    fun `an unnumbered list has no numbers and does not continue a numbered one`() {
        val article = ReaderExtractor.parse(
            page(
                block("li", "أول", ordered = true),
                block("li", "نقطة", ordered = false),
                block("li", "جديد", ordered = true),
            ),
        )!!
        assertEquals(listOf(1, 0, 1), article.blocks.map { it.number })
        assertTrue(article.blocks[0].ordered)
        assertFalse(article.blocks[1].ordered)
    }

    @Test
    fun `an image between items ends the list`() {
        val article = ReaderExtractor.parse(
            page(
                block("li", "أول", ordered = true),
                JSONObject().put("type", "img").put("src", "https://host/a.png"),
                block("li", "بعد الصورة", ordered = true),
            ),
        )!!
        assertEquals(listOf(1, 0, 1), article.blocks.map { it.number })
        assertEquals("https://host/a.png", article.blocks[1].src)
    }

    @Test
    fun `an image with no source is dropped`() {
        val article = ReaderExtractor.parse(
            page(block("p", "نص"), JSONObject().put("type", "img")),
        )!!
        assertEquals(1, article.blocks.size)
    }

    @Test
    fun `a page with nothing in it is not an article`() {
        assertNull(ReaderExtractor.parse(null))
        assertNull(ReaderExtractor.parse(JSONObject().put("url", "https://host")))
        assertNull(ReaderExtractor.parse(page()))
    }

    @Test
    fun `the title falls back to the URL`() {
        val article = ReaderExtractor.parse(
            JSONObject()
                .put("url", "https://host/article")
                .put("blocks", JSONArray(listOf(block("p", "نص")))),
        )!!
        assertEquals("https://host/article", article.title)
    }

    @Test
    fun `direction comes from the page, and from the text when the page is silent`() {
        val declared = ReaderExtractor.parse(page(block("p", "hello")).put("dir", "rtl"))!!
        assertTrue(declared.isRtl)

        val arabic = ReaderExtractor.parse(page(block("p", "ده نص عربي طويل شوية علشان النسبة تبان")))!!
        assertTrue(arabic.isRtl)

        val english = ReaderExtractor.parse(page(block("p", "this is a long english paragraph")))!!
        assertFalse(english.isRtl)
    }

    @Test
    fun `reading time uses the speed of the language`() {
        assertEquals(0, ReaderExtractor.minutes(0, "ar"))
        assertEquals(1, ReaderExtractor.minutes(1, "en"))
        assertEquals(1, ReaderExtractor.minutes(150, "ar"))
        assertEquals(2, ReaderExtractor.minutes(380, "ar"))
        assertEquals(2, ReaderExtractor.minutes(460, "en"))
        assertEquals(1, ReaderExtractor.minutes(190, "ar"))
    }

    @Test
    fun `the time left shrinks with progress`() {
        assertEquals(2, ReaderExtractor.minutesLeft(380, 0f, "ar"))
        assertEquals(1, ReaderExtractor.minutesLeft(380, 0.5f, "ar"))
        assertEquals(0, ReaderExtractor.minutesLeft(380, 1f, "ar"))
    }

    @Test
    fun `words are counted for Arabic and English alike`() {
        assertEquals(3, ReaderExtractor.countWords("واحد اتنين تلاتة"))
        assertEquals(3, ReaderExtractor.countWords("one two three"))
        assertEquals(0, ReaderExtractor.countWords("   ...  "))
    }

    @Test
    fun `speech is cut at sentence ends and keeps the block it came from`() {
        val long = "الجملة الأولى هنا. " + "الجملة التانية طويلة شوية علشان تتقطع. ".repeat(8)
        val article = ReaderExtractor.parse(
            page(
                block("p", "قصير"),
                JSONObject().put("type", "img").put("src", "https://host/a.png"),
                block("p", long),
            ),
        )!!
        val chunks = ReaderExtractor.speechChunks(article, maxChars = 80)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.second.length <= 80 })
        assertEquals(0, chunks.first().first)
        assertTrue(chunks.drop(1).all { it.first == 2 })
        assertTrue(chunks.none { it.second.isBlank() })
    }

    @Test
    fun `tables need at least two rows to be worth showing`() {
        val rows = JSONArray()
            .put(JSONArray(listOf("a", "b")))
            .put(JSONArray(listOf("1", "2")))
        val single = JSONArray().put(JSONArray(listOf("only")))
        val article = ReaderExtractor.parse(
            JSONObject()
                .put("url", "https://host")
                .put("blocks", JSONArray(listOf(block("p", "نص"))))
                .put(
                    "tables",
                    JSONArray()
                        .put(JSONObject().put("caption", "جدول").put("rows", rows))
                        .put(JSONObject().put("caption", "صف واحد").put("rows", single)),
                ),
        )!!
        assertEquals(1, article.tables.size)
        assertEquals("جدول", article.tables.single().caption)
        assertEquals(listOf("1", "2"), article.tables.single().rows[1])
    }
}
