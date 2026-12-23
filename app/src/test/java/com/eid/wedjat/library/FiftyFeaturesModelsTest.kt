package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FiftyFeaturesModelsTest {

    @Test
    fun `search shortcuts expand bangs and round-trip json`() {
        val expanded = SearchShortcuts.expand("!w القاهرة", SearchShortcuts.defaults)
        assertNotNull(expanded)
        assertTrue(expanded!!.startsWith("https://ar.wikipedia.org/wiki/Special:Search?search="))
        assertNull(SearchShortcuts.expand("normal query", SearchShortcuts.defaults))
        assertNull(SearchShortcuts.expand("!unknown query", SearchShortcuts.defaults))

        val custom = SearchShortcuts.defaults + SearchShortcut("mdn", "MDN", "https://developer.mozilla.org/search?q=%s")
        val restored = SearchShortcuts.fromJson(SearchShortcuts.toJson(custom))
        assertEquals(custom, restored)
    }

    @Test
    fun `url cleaner strips tracking parameters while keeping functional query and fragment`() {
        val dirty = "https://example.com/watch?v=abc123&utm_source=x&fbclid=999&t=42#top"
        val clean = UrlCleaner.clean(dirty)
        assertEquals("https://example.com/watch?v=abc123&t=42#top", clean)

        val onlyTrackers = "https://news.example.com/article?utm_medium=social&gclid=123#sec2"
        assertEquals("https://news.example.com/article#sec2", UrlCleaner.clean(onlyTrackers))

        assertEquals("https://wedjat.dev/page", UrlCleaner.extractWebUrl("check this https://wedjat.dev/page now"))
        assertNull(UrlCleaner.extractWebUrl("just plain text without link"))
        assertEquals("wedjat.dev", UrlCleaner.domainOf("https://www.wedjat.dev/path"))
    }

    @Test
    fun `toolbar config enforces bounds toggle move and json serialization`() {
        val base = ToolbarConfig.defaultActions
        val toggled = ToolbarConfig.toggle(base, ToolbarAction.QR)
        assertTrue(ToolbarAction.QR in toggled)
        val moved = ToolbarConfig.move(toggled, ToolbarAction.QR, -1)
        assertEquals(toggled.size - 2, moved.indexOf(ToolbarAction.QR))

        // Cannot shrink below MIN_ACTIONS
        val two = listOf(ToolbarAction.BACK, ToolbarAction.MENU)
        assertEquals(two, ToolbarConfig.toggle(two, ToolbarAction.BACK))

        val restored = ToolbarConfig.fromJson(ToolbarConfig.toJson(moved))
        assertEquals(moved, restored)
    }

    @Test
    fun `site permissions support temporary expiry resolution and host clear`() {
        val now = 1_000_000L
        var entries = SitePermissionCodec.upsert(
            entries = emptyList(),
            host = "www.Example.com",
            kind = SitePermissionKind.LOCATION,
            decision = PermissionDecision.ALLOW,
            durationMs = 60_000L,
            nowMs = now,
        )
        assertEquals(PermissionDecision.ALLOW, SitePermissionCodec.resolve(entries, "example.com", SitePermissionKind.LOCATION, now + 30_000L))
        assertEquals(PermissionDecision.ASK, SitePermissionCodec.resolve(entries, "example.com", SitePermissionKind.LOCATION, now + 60_001L))

        val restored = SitePermissionCodec.fromJson(SitePermissionCodec.toJson(entries), now + 10_000L)
        assertEquals(1, restored.size)
        entries = SitePermissionCodec.clearHost(entries, "example.com")
        assertTrue(entries.isEmpty())
    }

    @Test
    fun `https only policy upgrades http warns on fallback and respects exceptions and localhost`() {
        val upgrade = HttpsOnlyPolicy.evaluate("http://example.org/a", true, emptySet(), false)
        assertTrue(upgrade is HttpsOnlyPolicy.Action.Upgrade)
        assertEquals("https://example.org/a", (upgrade as HttpsOnlyPolicy.Action.Upgrade).httpsUrl)

        val warn = HttpsOnlyPolicy.evaluate("http://example.org/a", true, emptySet(), true)
        assertTrue(warn is HttpsOnlyPolicy.Action.WarnHttp)

        val excepted = HttpsOnlyPolicy.evaluate("http://www.example.org/a", true, setOf("example.org"), true)
        assertEquals(HttpsOnlyPolicy.Action.Allow, excepted)

        val local = HttpsOnlyPolicy.evaluate("http://127.0.0.1:8080/test", true, emptySet(), false)
        assertEquals(HttpsOnlyPolicy.Action.Allow, local)
    }

    @Test
    fun `encrypted transfer encrypts decrypts rejects wrong passphrase and transfers tab`() {
        val secret = "my-strong-pass"
        val token1 = EncryptedTransfer.encrypt("hello wedjat", secret)
        val token2 = EncryptedTransfer.encrypt("hello wedjat", secret)
        assertTrue(EncryptedTransfer.isEncryptedToken(token1))
        assertNotEquals(token1, token2) // fresh salt + IV each call
        assertEquals("hello wedjat", EncryptedTransfer.decrypt(token1, secret))
        assertNull(EncryptedTransfer.decrypt(token1, "wrong-pass"))

        val tabToken = EncryptedTransfer.encodeTabTransfer("https://github.com/eid25/wedjat", "Wedjat", secret, 12345L)
        val decoded = EncryptedTransfer.decodeTabTransfer(tabToken, secret)
        assertNotNull(decoded)
        assertEquals("https://github.com/eid25/wedjat", decoded!!.url)
        assertEquals("Wedjat", decoded.title)
        assertNull(EncryptedTransfer.decodeTabTransfer(tabToken, "bad-pass"))
    }

    @Test
    fun `home shortcuts add move remove and persist`() {
        val added = HomeShortcutsModel.add(HomeShortcutsModel.defaults, "Docs", "developer.android.com", id = "docs")
        assertEquals("https://developer.android.com", added.last().url)
        val moved = HomeShortcutsModel.move(added, "docs", -1)
        assertEquals("docs", moved[moved.lastIndex - 1].id)
        val removed = HomeShortcutsModel.remove(moved, "docs")
        assertFalse(removed.any { it.id == "docs" })
        assertEquals(removed, HomeShortcutsModel.fromJson(HomeShortcutsModel.toJson(removed)))
    }

    @Test
    fun `profiles create isolate context prefixes and keep default profile`() {
        val (updated, created) = ProfileModel.create(ProfileModel.defaults, "دراسة")
        assertEquals("دراسة", created.name)
        assertEquals("prof_personal", ProfileModel.contextPrefix(ProfileModel.DEFAULT_PROFILE_ID, false))
        assertEquals("private_personal", ProfileModel.contextPrefix(ProfileModel.DEFAULT_PROFILE_ID, true))
        assertEquals(updated, ProfileModel.fromJson(ProfileModel.toJson(updated)))
        // Default profile cannot be deleted
        assertTrue(ProfileModel.remove(updated, ProfileModel.DEFAULT_PROFILE_ID).any { it.id == ProfileModel.DEFAULT_PROFILE_ID })
        assertFalse(ProfileModel.remove(updated, created.id).any { it.id == created.id })
    }

    @Test
    fun `theme presets resolve ids and fallback to default`() {
        assertEquals(BackgroundPreset.MIDNIGHT, BackgroundPreset.fromId("midnight"))
        assertEquals(BackgroundPreset.DEFAULT, BackgroundPreset.fromId("nonexistent"))
        assertEquals(AccentPreset.TURQUOISE, AccentPreset.fromId("turquoise"))
        assertEquals(AccentPreset.LAPIZ, AccentPreset.fromId(null))
    }
}
