package com.eid.wedjat.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserUiStateTest {

    private fun tab(id: String, back: Boolean = false, forward: Boolean = false) = BrowserTab(
        id = id,
        url = "https://example.com/",
        title = "Example",
        progress = 100,
        canGoBack = back,
        canGoForward = forward,
        live = true,
    )

    @Test
    fun theActiveTabIsTheOneTheIdPointsAt() {
        val first = tab("1")
        val second = tab("2")
        val state = BrowserUiState(tabs = listOf(first, second), activeTabId = "2")
        assertEquals(second, state.activeTab)
    }

    @Test
    fun anIdThatIsNotThereMeansNoActiveTab() {
        assertNull(BrowserUiState(tabs = listOf(tab("1")), activeTabId = "9").activeTab)
        assertNull(BrowserUiState(tabs = listOf(tab("1"))).activeTab)
    }

    @Test
    fun backAndForwardComeFromTheActiveTabOnly() {
        val behind = tab("1", back = true, forward = true)
        val inFront = tab("2")
        val state = BrowserUiState(tabs = listOf(behind, inFront), activeTabId = "2")
        assertFalse(state.canGoBack)
        assertFalse(state.canGoForward)

        val other = state.copy(activeTabId = "1")
        assertTrue(other.canGoBack)
        assertTrue(other.canGoForward)
    }

    @Test
    fun withNoTabsNothingCanBeTraversed() {
        assertFalse(BrowserUiState().canGoBack)
        assertFalse(BrowserUiState().canGoForward)
    }

    @Test
    fun aNewStateStartsOnTheBrowserWithTheEngineComingUp() {
        val state = BrowserUiState()
        assertEquals(EngineStatus.STARTING, state.status)
        assertEquals(Screen.BROWSER, state.screen)
        assertTrue(state.tabs.isEmpty())
        assertNull(state.sheet)
        assertNull(state.message)
        assertNull(state.lookalike)
    }

    @Test
    fun aLookalikeWaitsWithTheSiteItImitates() {
        val look = LookalikeUi(host = "paypa1.com", looksLike = "paypal.com", pending = "https://paypa1.com/")
        val state = BrowserUiState(lookalike = look)
        assertEquals("paypa1.com", state.lookalike?.host)
        assertEquals("paypal.com", state.lookalike?.looksLike)
    }

    @Test
    fun aTabGroupIsJustANameAndAColour() {
        val group = TabGroupUi(id = "g1", name = "شغل")
        assertEquals(0, group.colorIndex)
    }
}
