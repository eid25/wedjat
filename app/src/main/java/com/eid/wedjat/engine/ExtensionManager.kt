package com.eid.wedjat.engine

import android.content.Context
import android.net.Uri
import android.util.Log
import com.eid.wedjat.core.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.io.File

data class InstalledExtension(
    val id: String,
    val name: String,
    val version: String,
    val creator: String,
    val builtIn: Boolean,
    val enabled: Boolean,
)

/**
 * Owns every installed WebExtension: built-in uBlock Origin plus anything the user
 * installs from addons.mozilla.org or from a local XPI file.
 */
class ExtensionManager(
    private val context: Context,
    private val engine: EngineProvider,
    private val settings: SettingsStore,
) {

    private val controller get() = engine.runtime.webExtensionController
    private val byId = mutableMapOf<String, WebExtension>()

    private val _extensions = MutableStateFlow<List<InstalledExtension>>(emptyList())
    val extensions: StateFlow<List<InstalledExtension>> = _extensions.asStateFlow()

    /**
     * Answers GeckoView's install/update prompts. The built-in blocker is the one
     * exception (the app ships it); everything else waits for the user's answer,
     * and a missing or failed answer is a refusal, never a silent yes.
     */
    var askPermission: (suspend (ExtensionPermissionRequest) -> Boolean)? = null

    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate,
    )

    fun installPromptDelegate() {
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                val request = request(extension, permissions, origins, dataCollectionPermissions, false)
                if (!request.needsUserDecision) {
                    result.complete(WebExtension.PermissionPromptResponse(true, true, true))
                    return result
                }
                scope.launch {
                    val allowed = runCatching { askPermission?.invoke(request) ?: false }
                        .getOrDefault(false)
                    // Third flag is private browsing: the prompt tells the user it is
                    // not granted, so the answer must match that.
                    result.complete(
                        WebExtension.PermissionPromptResponse(allowed, allowed, false),
                    )
                }
                return result
            }

            override fun onUpdatePrompt(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>,
            ): GeckoResult<AllowOrDeny> {
                val result = GeckoResult<AllowOrDeny>()
                val request = request(extension, permissions, origins, dataCollectionPermissions, true)
                if (!request.needsUserDecision) {
                    result.complete(AllowOrDeny.ALLOW)
                    return result
                }
                scope.launch {
                    val allowed = runCatching { askPermission?.invoke(request) ?: false }
                        .getOrDefault(false)
                    result.complete(if (allowed) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                }
                return result
            }
        }
    }

    private fun request(
        extension: WebExtension,
        permissions: Array<out String>,
        origins: Array<out String>,
        dataCollection: Array<out String>,
        update: Boolean,
    ) = ExtensionPermissionRequest(
        extensionId = extension.id,
        name = runCatching { extension.metaData?.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: extension.id,
        isUpdate = update,
        permissions = permissions.toList(),
        origins = origins.toList(),
        dataCollection = dataCollection.toList(),
        builtInByEngine = extension.isBuiltIn,
    )

    suspend fun installBuiltInUblock(): WebExtension {
        val ext = controller.ensureBuiltIn(UBLOCK_URI, UBLOCK_ID).await()
            ?: throw IllegalStateException("ensureBuiltIn returned null for $UBLOCK_ID")
        byId[ext.id] = ext
        controller.setAllowedInPrivateBrowsing(ext, true).await()
        applyEnabledState(ext)
        refresh()
        return ext
    }

    suspend fun refresh() {
        val list = controller.list().await().orEmpty()
        byId.clear()
        list.forEach { byId[it.id] = it }
        _extensions.value = list.map { ext ->
            InstalledExtension(
                id = ext.id,
                name = ext.metaData.name ?: ext.id,
                version = ext.metaData.version,
                creator = ext.metaData.creatorName ?: "",
                builtIn = ext.isBuiltIn,
                enabled = settings.isExtensionEnabled(ext.id),
            )
        }.sortedBy { it.name }
        Log.i(TAG, "extensions: " + _extensions.value.joinToString { "${it.id}@${it.version} on=${it.enabled}" })
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        val ext = byId[id] ?: return
        settings.setExtensionEnabled(id, enabled)
        if (enabled) {
            controller.enable(ext, WebExtension.DisabledFlags.USER).await()
        } else {
            controller.disable(ext, WebExtension.DisabledFlags.USER).await()
        }
        refresh()
    }

    /** Built-ins come back on the next launch, so only user installs can be removed. */
    suspend fun remove(id: String) {
        val ext = byId[id] ?: return
        if (ext.isBuiltIn) return
        controller.uninstall(ext).await()
        refresh()
    }

    suspend fun installFromUrl(url: String) {
        val cleaned = url.trim()
        // Plain http would let anything on the path swap the file for its own.
        require(cleaned.startsWith("https://")) {
            "العنوان لازم يبدأ بـ https://"
        }
        val ext = controller.install(cleaned).await()
            ?: throw IllegalStateException("التركيب فشل: مفيش استجابة")
        applyEnabledState(ext)
        refresh()
    }

    suspend fun installFromFile(uri: Uri) {
        // GeckoView installs from a file:// URI, so the picked document is copied to cache first.
        val target = File(context.cacheDir, "extension-${System.currentTimeMillis()}.xpi")
        withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            } ?: throw IllegalStateException("مش قادر أقرا الملف")
        }
        try {
            val ext = controller.install(Uri.fromFile(target).toString()).await()
                ?: throw IllegalStateException("التركيب فشل: مفيش استجابة")
            applyEnabledState(ext)
            refresh()
        } finally {
            withContext(Dispatchers.IO) { target.delete() }
        }
    }

    fun extension(id: String): WebExtension? = byId[id]

    private suspend fun applyEnabledState(ext: WebExtension) {
        if (!settings.isExtensionEnabled(ext.id)) {
            controller.disable(ext, WebExtension.DisabledFlags.USER).await()
        }
    }

    companion object {
        private const val TAG = "Wedjat"
        const val UBLOCK_URI = "resource://android/assets/extensions/ublock/"
        const val UBLOCK_ID = "uBlock0@raymondhill.net"
    }
}
