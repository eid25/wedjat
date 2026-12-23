package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandsTest {

    @Test
    fun `the Arabic words for back all go back`() {
        assertEquals(VoiceCommand.Back, VoiceCommands.parse("ارجع"))
        assertEquals(VoiceCommand.Back, VoiceCommands.parse("أرجع"))
        assertEquals(VoiceCommand.Back, VoiceCommands.parse("رجوع!"))
    }

    @Test
    fun `closing the page is one phrase and also one word`() {
        assertEquals(VoiceCommand.CloseTab, VoiceCommands.parse("اقفل الصفحة"))
        assertEquals(VoiceCommand.CloseTab, VoiceCommands.parse("اقفل الصفحه"))
        assertEquals(VoiceCommand.CloseTab, VoiceCommands.parse("اقفل"))
    }

    @Test
    fun `forward and reload are understood`() {
        assertEquals(VoiceCommand.Forward, VoiceCommands.parse("روح قدام"))
        assertEquals(VoiceCommand.Forward, VoiceCommands.parse("تقدّم"))
        assertEquals(VoiceCommand.Reload, VoiceCommands.parse("حدّث الصفحة"))
    }

    @Test
    fun `tabs, top and bottom`() {
        assertEquals(VoiceCommand.NewTab, VoiceCommands.parse("تبويب جديد"))
        assertEquals(VoiceCommand.Tabs, VoiceCommands.parse("التبويبات"))
        assertEquals(VoiceCommand.ScrollTop, VoiceCommands.parse("فوق"))
        assertEquals(VoiceCommand.ScrollBottom, VoiceCommands.parse("آخر الصفحة"))
    }

    @Test
    fun `the English phrases work too`() {
        assertEquals(VoiceCommand.Back, VoiceCommands.parse("go back"))
        assertEquals(VoiceCommand.CloseTab, VoiceCommands.parse("Close page."))
        assertEquals(VoiceCommand.Forward, VoiceCommands.parse("forward"))
        assertEquals(VoiceCommand.Reload, VoiceCommands.parse("reload"))
    }

    @Test
    fun `asking to search keeps the words to search for`() {
        val command = VoiceCommands.parse("ابحث عن أسعار الذهب")
        assertTrue(command is VoiceCommand.Search)
        // The query is folded like every other search in the app: «أسعار» -> «اسعار».
        assertEquals("اسعار الذهب", (command as VoiceCommand.Search).query)
    }

    @Test
    fun `an English search keeps its query`() {
        val command = VoiceCommands.parse("search for geckoview zoom")
        assertEquals(VoiceCommand.Search("geckoview zoom"), command)
    }

    @Test
    fun `opening a site passes the site along`() {
        assertEquals(VoiceCommand.Open("youtube.com"), VoiceCommands.parse("افتح youtube.com"))
        assertEquals(VoiceCommand.Open("example.com"), VoiceCommands.parse("open example.com"))
    }

    @Test
    fun `a bare address is an address`() {
        assertEquals(VoiceCommand.Open("https://example.com/a"), VoiceCommands.parse("https://example.com/a"))
        assertEquals(VoiceCommand.Open("example.com"), VoiceCommands.parse("example.com"))
    }

    @Test
    fun `something that is not a command is not guessed at`() {
        assertEquals(VoiceCommand.Unknown, VoiceCommands.parse("الشغل النهاردة طويل"))
        assertEquals(VoiceCommand.Unknown, VoiceCommands.parse(""))
        assertEquals(VoiceCommand.Unknown, VoiceCommands.parse(null))
        assertEquals(VoiceCommand.Unknown, VoiceCommands.parse("ابحث عن"))
    }

    @Test
    fun `a command with a word after it still counts as the command`() {
        assertEquals(VoiceCommand.Back, VoiceCommands.parse("ارجع بسرعة"))
        assertEquals(VoiceCommand.Reload, VoiceCommands.parse("حدث الصفحه دلوقتي"))
    }

    @Test
    fun `folding removes the differences a recogniser invents`() {
        assertEquals("اقفل الصفحه", VoiceCommands.clean("  اقفل  الصفحة.  "))
        assertEquals("ارجع", VoiceCommands.clean("أَرْجِع"))
    }

    @Test
    fun `what the browser says after it did the thing`() {
        assertEquals("رجعت", VoiceCommands.label(VoiceCommand.Back, arabic = true))
        assertEquals("Back", VoiceCommands.label(VoiceCommand.Back, arabic = false))
        assertNull(VoiceCommands.label(VoiceCommand.Unknown, arabic = true))
    }
}
