package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEnginesTest {

    private val google = SearchEngines.builtIn.first { it.id == "google" }
    private val plain = EngineDef(id = "x", name = "x", template = "https://search.example/?q=")

    @Test
    fun theBuiltInEnginesAreTheFourTheBrowserShips() {
        assertEquals(listOf("google", "ddg", "bing", "yandex"), SearchEngines.builtIn.map { it.id })
        assertTrue(SearchEngines.builtIn.all { it.builtIn })
        assertTrue(SearchEngines.builtIn.all { it.template.contains("%s") })
    }

    @Test
    fun aQueryIsPercentEncoded() {
        assertEquals("hello+world", SearchEngines.encode("hello world"))
        assertEquals("a%26b", SearchEngines.encode("a&b"))
        assertEquals("%D9%85%D8%AF%D8%B1%D8%B3%D9%87", SearchEngines.encode("مدرسه"))
    }

    @Test
    fun aTemplateWithAPlaceholderGetsTheQuery() {
        assertEquals("https://www.google.com/search?q=hello+world", SearchEngines.urlFor(google, "hello world"))
    }

    @Test
    fun aTemplateWithoutAPlaceholderGetsTheQueryOnTheEnd() {
        assertEquals("https://search.example/?q=hello+world", SearchEngines.urlFor(plain, "hello world"))
    }

    @Test
    fun suggestionsNeedATemplateThatTakesTheQuery() {
        assertEquals(
            "https://suggestqueries.google.com/complete/search?client=firefox&hl=ar&q=cats",
            SearchEngines.suggestionsUrl(google, "cats"),
        )
        assertNull(SearchEngines.suggestionsUrl(google.copy(suggest = null), "cats"))
        assertNull(SearchEngines.suggestionsUrl(google.copy(suggest = "https://s.example/"), "cats"))
    }

    @Test
    fun reverseImageNeedsATemplateAndEncodesTheImageUrl() {
        assertEquals(
            "https://lens.google.com/uploadbyurl?url=https%3A%2F%2Fexample.com%2Fa.png",
            SearchEngines.reverseImageUrl(google, "https://example.com/a.png"),
        )
        assertNull(SearchEngines.reverseImageUrl(google.copy(reverseImage = null), "https://example.com/a.png"))
    }

    @Test
    fun aLineWithASchemeOrADotIsAnAddress() {
        assertTrue(SearchEngines.looksLikeUrl("https://example.com"))
        assertTrue(SearchEngines.looksLikeUrl("about:config"))
        assertTrue(SearchEngines.looksLikeUrl("example.com"))
    }

    @Test
    fun aLineWithASpaceOrNoDotIsASearch() {
        assertFalse(SearchEngines.looksLikeUrl("hello world"))
        assertFalse(SearchEngines.looksLikeUrl("example"))
        assertFalse(SearchEngines.looksLikeUrl(".com"))
        assertFalse(SearchEngines.looksLikeUrl("a.b"))
    }

    @Test
    fun resolveLeavesEmptyInputOnABlankPage() {
        assertEquals("about:blank", SearchEngines.resolve(google, ""))
        assertEquals("about:blank", SearchEngines.resolve(google, "   "))
    }

    @Test
    fun resolveKeepsAnAddressAsItIs() {
        assertEquals("https://example.com/a", SearchEngines.resolve(google, "https://example.com/a"))
        assertEquals("about:config", SearchEngines.resolve(google, "about:config"))
    }

    @Test
    fun resolvePutsHttpsInFrontOfABareHost() {
        assertEquals("https://example.com", SearchEngines.resolve(google, "example.com"))
    }

    @Test
    fun resolveSendsEverythingElseToTheEngine() {
        assertEquals(
            "https://www.google.com/search?q=hello+world",
            SearchEngines.resolve(google, "hello world"),
        )
    }

    @Test
    fun anEmptyOrBrokenSuggestionBodyHasNothing() {
        assertTrue(SearchEngines.parseSuggestions(null).isEmpty())
        assertTrue(SearchEngines.parseSuggestions("").isEmpty())
        assertTrue(SearchEngines.parseSuggestions("not json").isEmpty())
        assertTrue(SearchEngines.parseSuggestions("{}").isEmpty())
    }

    @Test
    fun aFlatListOfStringsIsRead() {
        assertEquals(
            listOf("cats", "cat videos"),
            SearchEngines.parseSuggestions("""["cats","cat videos"]"""),
        )
    }

    @Test
    fun aListOfPhraseObjectsIsRead() {
        assertEquals(
            listOf("cats", "cat videos"),
            SearchEngines.parseSuggestions("""[{"phrase":"cats"},{"phrase":"cat videos"},{"other":"x"}]"""),
        )
    }

    @Test
    fun theNestedShapeIsRead() {
        assertEquals(
            listOf("cats", "cat videos", "cat gifs"),
            SearchEngines.parseSuggestions("""["cats",["cat videos",{"phrase":"cat gifs"}]]"""),
        )
    }

    @Test
    fun duplicatesAndBlanksAreDroppedAndEightIsTheCap() {
        assertEquals(listOf("a", "b"), SearchEngines.parseSuggestions("""["a","a","","b"]"""))
        assertEquals(
            (1..8).map { "q$it" },
            SearchEngines.parseSuggestions("[" + (1..9).joinToString(",") { "\"q$it\"" } + "]"),
        )
    }
}
