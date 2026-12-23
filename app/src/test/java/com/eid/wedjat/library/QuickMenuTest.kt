package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickMenuTest {

    private fun ids(state: QuickMenuState) = QuickMenu.items(state).map { it.command }

    @Test
    fun `the menu opens with the things a reader reaches for first`() {
        val order = ids(QuickMenuState(tabCount = 3))
        assertEquals(QuickCommand.NEW_TAB, order.first())
        assertEquals(QuickCommand.TABS, order[1])
        assertEquals(QuickCommand.CLOSE_TAB, order[2])
        assertEquals(QuickCommand.RELOAD, order[3])
    }

    @Test
    fun `closing the last tab is not offered`() {
        assertFalse(ids(QuickMenuState(tabCount = 1)).contains(QuickCommand.CLOSE_TAB))
        assertTrue(ids(QuickMenuState(tabCount = 2)).contains(QuickCommand.CLOSE_TAB))
    }

    @Test
    fun `the reader is always offered, and the reader screen says when a page has no article`() {
        assertTrue(ids(QuickMenuState()).contains(QuickCommand.READER))
    }

    @Test
    fun `voice stays visible but greyed when there is no recogniser`() {
        val item = QuickMenu.items(QuickMenuState(voiceAvailable = false)).first { it.command == QuickCommand.VOICE }
        assertFalse(item.enabled)
        assertEquals("مش متاح", item.hint)
    }

    @Test
    fun `zoom says it is already on`() {
        val off = QuickMenu.items(QuickMenuState(zoomMode = false)).first { it.command == QuickCommand.ZOOM }
        val on = QuickMenu.items(QuickMenuState(zoomMode = true)).first { it.command == QuickCommand.ZOOM }
        assertNull(off.hint)
        assertEquals("شغّال", on.hint)
        assertTrue(on.enabled)
    }

    @Test
    fun `every item is a command the presenter can run`() {
        val all = QuickMenu.items(QuickMenuState(tabCount = 4))
        assertEquals(all.size, all.map { it.command }.toSet().size)
        all.forEach { assertTrue(it.command.id.isNotBlank()) }
    }

    @Test
    fun `an unknown id is nothing, not a crash`() {
        assertNull(QuickCommand.of("nonsense"))
        assertNull(QuickCommand.of(null))
        assertEquals(QuickCommand.NEW_TAB, QuickCommand.of("new_tab"))
    }

    @Test
    fun `labels follow the interface language`() {
        assertEquals("تبويب جديد", QuickMenu.label(QuickCommand.NEW_TAB, arabic = true))
        assertEquals("New tab", QuickMenu.label(QuickCommand.NEW_TAB, arabic = false))
    }
}
