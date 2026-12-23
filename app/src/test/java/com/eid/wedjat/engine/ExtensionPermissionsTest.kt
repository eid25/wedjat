package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The extension prompt used to answer "yes" to everything. These tests pin the
 * rule that replaced it: only the built-in blocker is pre-approved, everything
 * else needs the person to say yes.
 */
class ExtensionPermissionsTest {

    private fun request(
        id: String = "addon@example.com",
        permissions: List<String> = listOf("tabs", "storage"),
        origins: List<String> = emptyList(),
        update: Boolean = false,
        builtIn: Boolean = false,
    ) = ExtensionPermissionRequest(
        extensionId = id,
        name = "Test add-on",
        isUpdate = update,
        permissions = permissions,
        origins = origins,
        builtInByEngine = builtIn,
    )

    @Test
    fun `built in blocker never asks`() {
        // The engine is the one that says an extension is built in, not its id.
        assertTrue(request(id = ExtensionManager.UBLOCK_ID, builtIn = true).isBuiltIn)
        assertFalse(request(id = ExtensionManager.UBLOCK_ID, builtIn = true).needsUserDecision)
    }

    @Test
    fun `a third party extension always asks, install or update`() {
        assertTrue(request().needsUserDecision)
        assertTrue(request(update = true).needsUserDecision)
        assertFalse(request().isBuiltIn)
    }

    @Test
    fun `permissions are translated and duplicates collapse`() {
        val labels = ExtensionPermissionLabels.of(listOf("tabs", "tabs", "cookies", "storage"))
        assertEquals(3, labels.size)
        assertEquals("قراءة عناوين التبويبات المفتوحة", labels[0])
        assertEquals("قراءة وتعديل الكوكيز", labels[1])
    }

    @Test
    fun `an unknown permission is shown as it is, never dropped`() {
        val labels = ExtensionPermissionLabels.of(listOf("someFutureThing"))
        assertEquals(listOf("someFutureThing"), labels)
    }

    @Test
    fun `blank permission ids are ignored`() {
        assertEquals(emptyList<String>(), ExtensionPermissionLabels.of(listOf("", "  ")))
    }

    @Test
    fun `all urls becomes every site you visit`() {
        val origins = ExtensionPermissionLabels.origins(listOf("<all_urls>"))
        assertEquals(listOf("كل المواقع اللي تزورها"), origins)
    }

    @Test
    fun `a specific host is named as it is`() {
        val origins = ExtensionPermissionLabels.origins(listOf("https://example.com/*"))
        assertEquals(listOf("https://example.com/*"), origins)
    }

    @Test
    fun `all urls plus a host lists both, without repeating`() {
        val origins = ExtensionPermissionLabels.origins(
            listOf("<all_urls>", "https://example.com/*", "<all_urls>"),
        )
        assertEquals(2, origins.size)
        assertEquals("كل المواقع اللي تزورها", origins[0])
        assertEquals("https://example.com/*", origins[1])
    }

    @Test
    fun `headline says install for a new one and update for an old one`() {
        assertTrue(ExtensionPermissionLabels.headline(request()).contains("تتركّب"))
        assertTrue(ExtensionPermissionLabels.headline(request(update = true)).contains("تتحدّث"))
    }

    @Test
    fun `an extension that asks for nothing is still a question`() {
        val quiet = request(permissions = emptyList(), origins = emptyList())
        assertTrue(quiet.isEmpty)
        assertTrue(quiet.needsUserDecision)
    }

    @Test
    fun anXpiThatCopiesTheBuiltInIdStillAsks() {
        // The id is free text in the manifest; only the engine's own flag counts.
        val fake = ExtensionPermissionRequest(
            extensionId = ExtensionManager.UBLOCK_ID,
            name = "uBlock Origin",
            isUpdate = false,
            origins = listOf("<all_urls>"),
            builtInByEngine = false,
        )
        assertTrue(fake.needsUserDecision)
    }

    @Test
    fun theRealBuiltInDoesNotAsk() {
        val real = ExtensionPermissionRequest(
            extensionId = ExtensionManager.UBLOCK_ID,
            name = "uBlock Origin",
            isUpdate = false,
            builtInByEngine = true,
        )
        assertFalse(real.needsUserDecision)
    }
}
