package com.eid.wedjat.engine

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * The native side of the built-in `wedjat-pages` extension.
 *
 * GeckoView 162 has no evaluateJS, so a content script is the only way the app can
 * see the page it is showing. That script opens one port per page, named `wedjat`,
 * and GeckoView hands the port to the extension's message delegate together with
 * the session it came from, which is what makes per-tab routing possible.
 *
 * One protocol for every feature: the app posts `{id, cmd, ...}` on the tab's port,
 * the content script answers `{id, ok, data}`. Everything here is best-effort: a
 * missing extension, a page that has not connected yet, or a command the script
 * does not know returns null instead of throwing into the UI.
 */
class CompanionBridge(
    private val engine: EngineProvider,
    private val tabsProvider: () -> TabManager,
) {

    private val controller get() = engine.runtime.webExtensionController

    /** One port per tab: the content script connects when its page loads. */
    private val ports = ConcurrentHashMap<GeckoSession, WebExtension.Port>()

    private val waiting = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private val seq = AtomicInteger(1)

    @Volatile
    private var extension: WebExtension? = null

    @Volatile
    var status: String = "لسه بيبدأ"
        private set

    val isReady: Boolean get() = extension != null

    private val delegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            if (port.name != PORT) return
            val session = runCatching { port.sender.session }.getOrNull() ?: return
            ports[session] = port
            port.setDelegate(
                object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        val json = message as? JSONObject ?: return
                        waiting.remove(json.optInt("id", -1))?.complete(json)
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        ports.entries.removeAll { it.value === port }
                    }
                },
            )
            Log.i(TAG, "pages port connected (${ports.size} tabs)")
        }

        override fun onMessage(
            nativeApp: String,
            message: Any,
            sender: WebExtension.MessageSender,
        ): GeckoResult<Any>? = null
    }

    /**
     * Installs (or re-attaches to) the built-in page tools and wires the delegate
     * once. Safe to call repeatedly; the second call is a no-op.
     */
    suspend fun install(): WebExtension? {
        extension?.let { return it }
        return try {
            val found = controller.ensureBuiltIn(ASSET_URI, ID).await()
            if (found == null) {
                status = "إضافة الصفحات مش موجودة"
                Log.w(TAG, "pages extension missing at $ASSET_URI")
                return null
            }
            found.setMessageDelegate(delegate, PORT)
            runCatching { controller.setAllowedInPrivateBrowsing(found, true).await() }
            extension = found
            status = "شغّال"
            Log.i(TAG, "pages extension ready: ${found.id} ${found.metaData.version}")
            found
        } catch (t: Throwable) {
            status = "فشل التحميل: ${t.message ?: t::class.java.simpleName}"
            Log.e(TAG, "pages extension install failed", t)
            null
        }
    }

    /**
     * Kept for callers that used to hand a session over: the port arrives on its
     * own when the content script connects, so there is nothing to do here.
     */
    fun attach(session: GeckoSession) = Unit

    /** The port for a tab, if its page has connected. */
    fun isConnected(tabId: String): Boolean =
        tabsProvider().session(tabId)?.let { ports.containsKey(it) } == true

    /**
     * Sends one command and waits for its reply. [tabId] null means "every open
     * page" (used for page styling, where the answer is the same everywhere).
     */
    suspend fun command(
        cmd: String,
        tabId: String? = null,
        args: JSONObject = JSONObject(),
    ): JSONObject? = commandOn(cmd, tabId?.let { tabsProvider().session(it) }, args)

    /**
     * The same call when the caller already holds the session (the download layer
     * does). A null session means "every open page".
     */
    suspend fun commandOn(
        cmd: String,
        session: GeckoSession?,
        args: JSONObject = JSONObject(),
    ): JSONObject? {
        if (extension == null) return null
        val targets = if (session == null) {
            ports.values.toList()
        } else {
            listOfNotNull(ports[session])
        }
        if (targets.isEmpty()) return null

        val id = seq.getAndIncrement()
        val payload = JSONObject().put("id", id).put("cmd", cmd)
        val keys = args.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            payload.put(key, args.get(key))
        }

        val deferred = CompletableDeferred<JSONObject>()
        waiting[id] = deferred
        var sent = false
        targets.forEach { port ->
            runCatching {
                port.postMessage(payload)
                sent = true
            }.onFailure { Log.w(TAG, "companion post failed: ${it.message}") }
        }
        if (!sent) {
            waiting.remove(id)
            return null
        }

        val reply = withTimeoutOrNull(TIMEOUT_MS) { deferred.await() }
        waiting.remove(id)
        if (reply == null) {
            Log.w(TAG, "companion $cmd timed out")
            return null
        }
        if (!reply.optBoolean("ok", false)) {
            Log.w(TAG, "companion $cmd failed: ${reply.optString("error")}")
            return null
        }
        return reply.optJSONObject("data") ?: JSONObject()
    }

    companion object {
        private const val TAG = "Wedjat"
        private const val TIMEOUT_MS = 6_000L
        const val ASSET_URI = "resource://android/assets/extensions/wedjat-pages/"
        const val ID = "wedjat-pages@eid.app"
        const val PORT = "wedjat"
    }
}
