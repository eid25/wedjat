package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BurnTabsTest {

    @Test
    fun `a burn tab gets a context of its own`() {
        assertEquals("burn:tab-7", BurnTabs.contextId("tab-7"))
        assertTrue(BurnTabs.isBurn(BurnTabs.contextId("tab-7")))
        assertEquals("tab-7", BurnTabs.tabIdOf(BurnTabs.contextId("tab-7")))
    }

    @Test
    fun `an ordinary jar is not a burn context`() {
        assertFalse(BurnTabs.isBurn("wedjat-shared"))
        assertFalse(BurnTabs.isBurn("site:example.com"))
        assertFalse(BurnTabs.isBurn(null))
        assertNull(BurnTabs.tabIdOf("site:example.com"))
        assertNull(BurnTabs.tabIdOf("burn:"))
    }

    @Test
    fun `the leftover list reads back exactly`() {
        val ids = listOf(BurnTabs.contextId("tab-2"), BurnTabs.contextId("tab-5"))
        assertEquals(ids, BurnTabs.parse(BurnTabs.serialize(ids)))
    }

    @Test
    fun `junk in the leftover list is dropped, not kept`() {
        val parsed = BurnTabs.parse("burn:tab-1;;nonsense;site:example.com;burn:;burn:tab-1")
        assertEquals(listOf("burn:tab-1"), parsed)
        assertEquals(emptyList<String>(), BurnTabs.parse(null))
        assertEquals(emptyList<String>(), BurnTabs.parse("   "))
    }

    @Test
    fun `adding is idempotent and removing is exact`() {
        val one = BurnTabs.add(emptyList(), "burn:tab-9")
        assertEquals(one, BurnTabs.add(one, "burn:tab-9"))
        assertEquals(emptyList<String>(), BurnTabs.remove(one, "burn:tab-9"))
        assertEquals(one, BurnTabs.remove(one, "burn:tab-8"))
    }

    @Test
    fun `a value that is not a burn context is never stored`() {
        assertEquals(emptyList<String>(), BurnTabs.add(emptyList(), "site:example.com"))
        assertEquals("", BurnTabs.serialize(listOf("site:example.com", "wedjat-shared")))
    }
}
