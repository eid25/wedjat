package com.eid.wedjat.engine

import org.json.JSONArray
import org.json.JSONObject

/** One block of the extracted article, in reading order. */
data class ReaderBlock(
    val type: String,
    val text: String = "",
    val src: String? = null,
    val alt: String = "",
    val ordered: Boolean = false,
    /** 1, 2, 3… inside one numbered list; 0 for anything that is not a numbered item. */
    val number: Int = 0,
) {
    val isHeading: Boolean get() = type == "h1" || type == "h2" || type == "h3" || type == "h4"
    val isImage: Boolean get() = type == "img"
    val isList: Boolean get() = type == "li"
}

data class ReaderTable(val caption: String, val rows: List<List<String>>)

data class Article(
    val url: String,
    val title: String,
    val siteName: String,
    val byline: String,
    val lang: String,
    val dir: String,
    val excerpt: String,
    val blocks: List<ReaderBlock>,
    val tables: List<ReaderTable>,
    val words: Int,
    val heroImage: String?,
) {
    val isRtl: Boolean
        get() = dir.equals("rtl", true) ||
            (dir.isBlank() && ReaderExtractor.arabicRatio(text()) > 0.35f)

    val minutes: Int get() = ReaderExtractor.minutes(words, lang)

    fun text(): String = blocks.filter { it.text.isNotBlank() }.joinToString("\n\n") { it.text }
}

/**
 * Turns the companion extension's extraction JSON into an [Article], and the
 * article into the pieces the reader needs: speech chunks, reading time and the
 * text for a saved quote.
 *
 * The extraction itself happens in the page (Mozilla Readability, bundled in the
 * companion extension); this file never sees raw HTML.
 */
object ReaderExtractor {

    private const val ARABIC_WPM = 190
    private const val LATIN_WPM = 230

    fun parse(json: JSONObject?): Article? {
        if (json == null) return null
        val blocksJson = json.optJSONArray("blocks") ?: JSONArray()
        val blocks = ArrayList<ReaderBlock>(blocksJson.length())
        // Numbered lists arrive as one "li" block per item, so the count has to be
        // kept here: anything that is not the next item of the same list ends it.
        var numbered = 0
        for (i in 0 until blocksJson.length()) {
            val b = blocksJson.optJSONObject(i) ?: continue
            val type = b.optString("type", "p")
            val text = b.optString("text", "").trim()
            if (type == "img") {
                val src = b.optString("src", "").ifBlank { null } ?: continue
                numbered = 0
                blocks.add(ReaderBlock(type = "img", src = src, alt = b.optString("alt", "")))
                continue
            }
            if (text.isBlank() && type != "hr") continue
            val ordered = type == "li" && b.optBoolean("ordered", false)
            numbered = if (ordered) numbered + 1 else 0
            blocks.add(
                ReaderBlock(
                    type = type,
                    text = text,
                    ordered = ordered,
                    number = if (ordered) numbered else 0,
                ),
            )
        }
        val tablesJson = json.optJSONArray("tables") ?: JSONArray()
        val tables = ArrayList<ReaderTable>(tablesJson.length())
        for (i in 0 until tablesJson.length()) {
            val t = tablesJson.optJSONObject(i) ?: continue
            val rowsJson = t.optJSONArray("rows") ?: continue
            val rows = ArrayList<List<String>>(rowsJson.length())
            for (r in 0 until rowsJson.length()) {
                val rowJson = rowsJson.optJSONArray(r) ?: continue
                val row = ArrayList<String>(rowJson.length())
                for (c in 0 until rowJson.length()) {
                    row.add(rowJson.optString(c, ""))
                }
                rows.add(row)
            }
            if (rows.size >= 2) tables.add(ReaderTable(t.optString("caption", ""), rows))
        }
        val text = blocks.filter { it.text.isNotBlank() }.joinToString(" ") { it.text }
        val words = if (json.optInt("words", 0) > 0) json.optInt("words") else countWords(text)
        if (blocks.isEmpty() && tables.isEmpty()) return null
        return Article(
            url = json.optString("url", ""),
            title = json.optString("title", "").ifBlank { json.optString("url", "") },
            siteName = json.optString("siteName", ""),
            byline = json.optString("byline", ""),
            lang = json.optString("lang", ""),
            dir = json.optString("dir", ""),
            excerpt = json.optString("excerpt", ""),
            blocks = blocks,
            tables = tables,
            words = words,
            heroImage = json.optString("heroImage", "").ifBlank { null },
        )
    }

    fun minutes(words: Int, lang: String): Int {
        val wpm = if (lang.startsWith("ar", true) || lang.startsWith("fa", true)) ARABIC_WPM else LATIN_WPM
        if (words <= 0) return 0
        return maxOf(1, Math.round(words.toFloat() / wpm))
    }

    /** Words left after reading [progress] of the article (0f..1f). */
    fun minutesLeft(words: Int, progress: Float, lang: String): Int {
        val left = (words * (1f - progress.coerceIn(0f, 1f))).toInt()
        return minutes(left, lang)
    }

    fun countWords(text: String): Int {
        var count = 0
        var inWord = false
        for (ch in text) {
            val wordChar = ch.isLetterOrDigit()
            if (wordChar && !inWord) count++
            inWord = wordChar
        }
        return count
    }

    fun arabicRatio(text: String): Float {
        if (text.isEmpty()) return 0f
        var arabic = 0
        var latin = 0
        for (ch in text) {
            if (ch in '\u0600'..'\u06FF') arabic++
            else if (ch in 'a'..'z' || ch in 'A'..'Z') latin++
        }
        val letters = arabic + latin
        if (letters == 0) return 0f
        return arabic.toFloat() / letters
    }

    /**
     * Speech chunks for the on-device TTS: short sentences with the index of the
     * block they came from, so the reader can highlight what is being read.
     * Android TTS gets one utterance at a time; long paragraphs are split at
     * sentence ends and kept under [maxChars].
     */
    fun speechChunks(article: Article, maxChars: Int = 260): List<Pair<Int, String>> {
        val out = ArrayList<Pair<Int, String>>()
        article.blocks.forEachIndexed { index, block ->
            if (block.isImage || block.text.isBlank()) return@forEachIndexed
            var rest = block.text.trim()
            while (rest.isNotEmpty()) {
                val cut = sentenceEnd(rest, maxChars)
                val piece = rest.substring(0, cut).trim()
                if (piece.isNotEmpty()) out.add(index to piece)
                rest = rest.substring(cut).trim()
            }
        }
        return out
    }

    private fun sentenceEnd(text: String, maxChars: Int): Int {
        if (text.length <= maxChars) return text.length
        val window = text.substring(0, maxChars)
        val stops = charArrayOf('۔', '،', '؛', '.', '!', '?', ':', '\n', '؟')
        for (i in window.length - 1 downTo 1) {
            if (window[i] in stops) return i + 1
        }
        val space = window.lastIndexOf(' ')
        return if (space > 40) space else maxChars
    }
}
