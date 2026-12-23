package com.eid.wedjat.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultUiTest {

    @Test
    fun aVaultRowNeverClaimsAPasswordItDoesNotHave() {
        val withPassword = VaultRow(id = "1", title = "Example", username = "a@example.com", host = "example.com", hasPassword = true)
        val without = withPassword.copy(id = "2", hasPassword = false)
        assertTrue(withPassword.hasPassword)
        assertEquals(false, without.hasPassword)
        assertEquals("a@example.com", withPassword.username)
    }

    @Test
    fun anOfferCanCarryTheLoginsItWouldFill() {
        val row = VaultRow(id = "1", title = "Example", username = "a@example.com", host = "example.com", hasPassword = true)
        val offer = VaultOfferUi(host = "example.com", save = true, username = "a@example.com", rows = listOf(row))
        assertEquals(1, offer.rows.size)
        assertTrue(offer.save)
    }

    @Test
    fun aNewVaultScreenHasNoOfferAndNoMessage() {
        val ui = VaultUi()
        assertTrue(ui.rows.isEmpty())
        assertNull(ui.offer)
        assertNull(ui.message)
        assertNull(ui.error)
        assertEquals("", ui.query)
    }
}
