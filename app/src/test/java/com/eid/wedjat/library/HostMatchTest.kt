package com.eid.wedjat.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostMatchTest {

    @Test
    fun aSavedDomainCoversItsOwnSubdomains() {
        assertTrue(HostMatch.covers("example.com", "example.com"))
        assertTrue(HostMatch.covers("login.example.com", "example.com"))
        assertTrue(HostMatch.covers("a.b.example.com", "example.com"))
    }

    @Test
    fun aSavedSubdomainDoesNotCoverTheParentOrItsSiblings() {
        assertFalse(HostMatch.covers("example.com", "login.example.com"))
        assertFalse(HostMatch.covers("mail.example.com", "login.example.com"))
        assertFalse(HostMatch.covers("evil-example.com", "example.com"))
    }

    @Test
    fun unrelatedHostsNeverMatch() {
        assertFalse(HostMatch.covers("example.org", "example.com"))
        assertFalse(HostMatch.covers("", "example.com"))
    }
}
