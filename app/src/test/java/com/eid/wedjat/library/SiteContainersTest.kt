package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteContainersTest {

    @Test
    fun `the registrable part is what owns a jar`() {
        assertEquals("facebook.com", SiteContainers.siteKey("m.facebook.com"))
        assertEquals("google.com", SiteContainers.siteKey("www.google.com"))
        assertEquals("bbc.co.uk", SiteContainers.siteKey("news.bbc.co.uk"))
        assertEquals("example.com.eg", SiteContainers.siteKey("shop.example.com.eg"))
    }

    @Test
    fun `a host that cannot own a jar falls back to the shared one`() {
        assertNull(SiteContainers.siteKey(null))
        assertNull(SiteContainers.siteKey(""))
        assertNull(SiteContainers.siteKey("localhost"))
        assertNull(SiteContainers.siteKey("intranet"))
        assertEquals(SiteContainers.SHARED, SiteContainers.containerFor(null, enabled = true))
        assertEquals(SiteContainers.SHARED, SiteContainers.containerFor("localhost", enabled = true))
    }

    @Test
    fun `two subdomains of one site share a jar and two sites do not`() {
        val a = SiteContainers.containerFor("m.facebook.com", enabled = true)
        val b = SiteContainers.containerFor("web.facebook.com", enabled = true)
        val other = SiteContainers.containerFor("google.com", enabled = true)
        assertEquals(a, b)
        assertNotEquals(a, other)
        assertEquals("site:facebook.com", a)
    }

    @Test
    fun `containers off is the shared jar`() {
        assertEquals(
            SiteContainers.SHARED,
            SiteContainers.containerFor("facebook.com", enabled = false),
        )
    }

    @Test
    fun `an ip address is its own jar`() {
        assertEquals("192.168.1.1", SiteContainers.siteKey("192.168.1.1"))
    }

    @Test
    fun twoSitesUnderAPrivateSuffixGetDifferentContainers() {
        // alice.github.io and bob.github.io are two different sites.
        assertNotEquals(
            SiteContainers.siteKey("alice.github.io"),
            SiteContainers.siteKey("bob.github.io"),
        )
        assertEquals("alice.github.io", SiteContainers.siteKey("alice.github.io"))
        assertEquals("bob.github.io", SiteContainers.siteKey("bob.github.io"))
    }

    @Test
    fun aPrivateSuffixStillGivesOneContainerPerSite() {
        assertEquals(
            SiteContainers.containerFor("alice.github.io", enabled = true),
            SiteContainers.containerFor("gist.alice.github.io", enabled = true),
        )
        assertNotEquals(
            SiteContainers.containerFor("alice.github.io", enabled = true),
            SiteContainers.containerFor("bob.github.io", enabled = true),
        )
    }

    @Test
    fun surgeShSitesAreSeparate() {
        assertNotEquals(
            SiteContainers.containerFor("alice.surge.sh", enabled = true),
            SiteContainers.containerFor("bob.surge.sh", enabled = true),
        )
    }
}
