package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerBadgesTest {

    @Test
    fun `a page on a site shows that site's jar`() {
        val badge = ContainerBadges.forUrl("https://news.bbc.co.uk/story", containersEnabled = true)
        assertEquals("bbc.co.uk", badge?.key)
        assertEquals("bbc.co.uk", badge?.label)
    }

    @Test
    fun `with containers off there is no badge`() {
        assertNull(ContainerBadges.forUrl("https://news.bbc.co.uk/story", containersEnabled = false))
    }

    @Test
    fun `a page that cannot own a jar has no badge`() {
        assertNull(ContainerBadges.forUrl("about:blank", containersEnabled = true))
        assertNull(ContainerBadges.forUrl(null, containersEnabled = true))
        assertNull(ContainerBadges.forUrl("https://localhost:8080/x", containersEnabled = true))
    }

    @Test
    fun `a site keeps the same colour between visits`() {
        val first = ContainerBadges.forUrl("https://www.example.com/a", containersEnabled = true)
        val second = ContainerBadges.forUrl("https://m.example.com/b", containersEnabled = true)
        assertEquals(first?.colorIndex, second?.colorIndex)
    }

    @Test
    fun `colours stay inside the palette`() {
        listOf("a.test", "b.test", "example.co.uk", "xn--80ak6aa92e.com", "مع-مثال.test").forEach { host ->
            val index = ContainerBadges.colorIndex(host)
            assertTrue(index in 0 until ContainerBadges.COLORS)
        }
    }

    @Test
    fun `two different sites usually land in different colours`() {
        val one = ContainerBadges.colorIndex("example.com")
        val two = ContainerBadges.colorIndex("example.org")
        assertNotEquals(one, two)
    }

    @Test
    fun `clearing a site clears that site, not its whole suffix`() {
        assertEquals(
            "bbc.co.uk",
            ContainerBadges.hostToClear("https://news.bbc.co.uk/story", containersEnabled = true),
        )
        assertNull(ContainerBadges.hostToClear("https://news.bbc.co.uk/story", containersEnabled = false))
        assertNull(ContainerBadges.hostToClear("about:blank", containersEnabled = true))
    }
}
