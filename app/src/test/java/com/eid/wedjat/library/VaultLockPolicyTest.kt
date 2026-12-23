package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultLockPolicyTest {

    @Test
    fun `a vault nobody unlocked is locked`() {
        assertTrue(VaultLockPolicy(60).locked(now = 1_000L, unlockedAt = null))
    }

    @Test
    fun `the vault stays open for the timeout and then locks itself`() {
        val policy = VaultLockPolicy(timeoutSeconds = 60)
        val unlocked = 1_000_000L
        assertFalse(policy.locked(unlocked + 59_000L, unlocked))
        assertTrue(policy.locked(unlocked + 60_000L, unlocked))
        assertTrue(policy.locked(unlocked + 3_600_000L, unlocked))
        assertEquals(unlocked + 60_000L, policy.deadline(unlocked))
    }

    @Test
    fun `a timeout of zero asks every time`() {
        val policy = VaultLockPolicy(timeoutSeconds = 0)
        assertTrue(policy.locked(now = 5L, unlockedAt = 4L))
    }

    @Test
    fun `a clock that jumps backwards does not lock the user out`() {
        val policy = VaultLockPolicy(timeoutSeconds = 60)
        assertFalse(policy.locked(now = 900L, unlockedAt = 1_000L))
    }

    @Test
    fun `timeout values are parsed and labelled`() {
        assertEquals(60L, VaultLockTimeouts.parse(null))
        assertEquals(0L, VaultLockTimeouts.parse("-5"))
        assertEquals(3600L, VaultLockTimeouts.parse("999999"))
        assertEquals("كل مرة", VaultLockTimeouts.label(0L))
        assertEquals("٥ دقايق", VaultLockTimeouts.label(300L))
    }
}
