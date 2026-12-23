package com.eid.wedjat

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.EngineSurface
import com.eid.wedjat.ui.BrowserHost
import com.eid.wedjat.ui.theme.WedjatTheme
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            (application as WedjatApp).container.presenter.onNotificationPermissionResult(granted)
        }

    private val pickBookmarks =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { (application as WedjatApp).container.presenter.importBookmarksFrom(it.toString()) }
        }

    private val pickVaultExport =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { (application as WedjatApp).container.presenter.writeVaultExport(it) }
        }

    private val pickXpi =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { (application as WedjatApp).container.presenter.installExtensionFromFile(it.toString()) }
        }

    /**
     * Voice search runs in the phone's own recogniser, which holds the microphone
     * permission, so this app never asks for it.
     */
    private val voiceSearch =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            (application as WedjatApp).container.presenter.onVoiceResult(
                result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull(),
            )
        }

    /**
     * Leaving the app locks the vault. "Clear on close" is not done here: going to
     * another app is not closing this one, so that setting only notes the background
     * visit and clears when the app really ends.
     */
    override fun onStop() {
        super.onStop()
        val presenter = (application as WedjatApp).container.presenter
        if (isFinishing) presenter.onAppClosed() else presenter.onAppBackground()
    }

    override fun onStart() {
        super.onStart()
        // Back in front in the same process: the app was never closed.
        (application as WedjatApp).container.presenter.onAppForeground()
    }

    /**
     * A link from another app. With `singleTask` the running activity receives it here
     * instead of being created again, which is why the address has to be taken from
     * this intent as well as from [onCreate]'s.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as WedjatApp).container.openFromIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as WedjatApp).container
        container.presenter.onRequestNotifications = {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        container.presenter.onPickExtensionFile = { pickXpi.launch(arrayOf("*/*")) }
        container.presenter.onExportVaultFile = {
            pickVaultExport.launch("wedjat-passwords.json")
        }
        container.presenter.onPickBookmarkFile = { pickBookmarks.launch(arrayOf("application/json", "text/plain", "*/*")) }
        container.presenter.onRequestVoice = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    if (container.language.lang.value == UiLang.AR) "ar-EG" else "en-US",
                )
            }
            try {
                voiceSearch.launch(intent)
            } catch (missing: ActivityNotFoundException) {
                container.presenter.onVoiceUnavailable()
            }
        }
        container.start()
        // A cold start from a link: open it once the engine has a tab to put it in.
        if (savedInstanceState == null) container.openFromIntent(intent)
        setContent {
            val state by container.presenter.state.collectAsState()
            val extensionPrompt by container.presenter.extensionPrompt.collectAsState()
            val context = LocalContext.current
            // The interface follows the chosen language: Arabic right to left, English left to right.
            val direction = if (state.lang == UiLang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                WedjatTheme {
                    // One Back press closes what is on top or steps back through the
                    // page; only a second press, soon after, leaves the app.
                    var exitArmed by remember { mutableStateOf(false) }
                    BackHandler(enabled = true) {
                        if (container.presenter.handleBack()) {
                            exitArmed = false
                            return@BackHandler
                        }
                        if (exitArmed) {
                            (context as? ComponentActivity)?.finish() ?: Unit
                        } else {
                            exitArmed = true
                            container.presenter.showExitHint()
                        }
                    }
                    BrowserHost(
                        state = state,
                        actions = container.presenter,
                        extensionPrompt = extensionPrompt,
                        engine = { modifier ->
                            EngineSurface(
                                tabId = state.activeTabId,
                                tabs = container.tabs,
                                modifier = modifier,
                            )
                        },
                    )
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            (application as WedjatApp).container.tabs.trimBackgroundSessions()
        }
    }
}
