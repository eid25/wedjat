package com.eid.wedjat

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.util.Rational
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.EngineSurface
import com.eid.wedjat.engine.QrCodec
import com.eid.wedjat.ui.BrowserHost
import com.eid.wedjat.ui.theme.WedjatTheme
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.FileOutputStream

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

    private val pickVaultImport =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { (application as WedjatApp).container.presenter.importVaultFrom(it.toString()) }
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

    /** Camera snapshot for QR decoding (#14) — uses the phone's camera app, no CAMERA permission needed. */
    private val qrCamera =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            val presenter = (application as WedjatApp).container.presenter
            if (bitmap == null) {
                presenter.showNotice("ملغيش المسح — تقدر تختار صورة QR أو تلصق الكود")
                return@registerForActivityResult
            }
            val decoded = QrCodec.decode(bitmap)
            if (decoded != null) {
                presenter.submitQrRaw(decoded)
            } else {
                presenter.showNotice("مقدرتش أقرأ رمز QR من الصورة — جرّب تاني بإضاءة أوضح")
            }
        }

    private val qrPickImage =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            val presenter = (application as WedjatApp).container.presenter
            val bitmap = runCatching {
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            val decoded = bitmap?.let { QrCodec.decode(it) }
            if (decoded != null) {
                presenter.submitQrRaw(decoded)
            } else {
                presenter.showNotice("مفيش رمز QR واضح في الصورة دي")
            }
        }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            (application as WedjatApp).container.presenter.checkClipboardForUrl()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val presenter = (application as WedjatApp).container.presenter
            if (event.isCtrlPressed) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_T -> { presenter.newTab(); return true }
                    KeyEvent.KEYCODE_N -> if (event.isShiftPressed) { presenter.newPrivateTab(); return true }
                    KeyEvent.KEYCODE_W -> { presenter.state.value.activeTabId?.let { presenter.closeTab(it) }; return true }
                    KeyEvent.KEYCODE_L -> { presenter.openSearch(); return true }
                    KeyEvent.KEYCODE_F -> { presenter.openFind(); return true }
                    KeyEvent.KEYCODE_R -> { presenter.reload(); return true }
                }
            }
            if (event.isAltPressed) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { presenter.back(); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { presenter.forward(); return true }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Going to the background locks the vault (if enabled), without wiping cookies
     * while the user is only switching apps.
     */
    override fun onStop() {
        super.onStop()
        (application as WedjatApp).container.presenter.onAppBackground()
    }

    /**
     * Full app close (not configuration change): clears cookies and site storage when
     * "clear on close" is enabled, and clears caches if "clear cache on exit" is on.
     */
    override fun onDestroy() {
        if (isFinishing) {
            (application as WedjatApp).container.presenter.onAppClose()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent?) {
        val presenter = (application as WedjatApp).container.presenter
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") {
                    presenter.openExternalUrl(uri.toString())
                }
            }
            WedjatWidgetProvider.ACTION_SEARCH -> presenter.openSearch()
            WedjatWidgetProvider.ACTION_NEW_TAB -> presenter.newTab()
            WedjatWidgetProvider.ACTION_PRIVATE_TAB -> presenter.newPrivateTab()
            WedjatWidgetProvider.ACTION_QR -> launchQrCamera()
            WedjatWidgetProvider.ACTION_DOWNLOADS -> presenter.openDownloads()
            WedjatWidgetProvider.ACTION_BOOKMARKS -> presenter.openBookmarks()
        }
    }

    private fun launchQrCamera() {
        try {
            qrCamera.launch(null)
        } catch (_: ActivityNotFoundException) {
            qrPickImage.launch(arrayOf("image/*"))
        }
    }

    private fun applySecureFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun applyVideoFullscreen(fullscreen: Boolean) {
        requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun captureAndShareScreenshot() {
        val presenter = (application as WedjatApp).container.presenter
        val view = window.decorView.rootView
        if (view.width <= 0 || view.height <= 0) {
            presenter.showNotice("مش قادر آخذ لقطة شاشة دلوقتي")
            return
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(
                window,
                bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) {
                        shareBitmapFile(bitmap)
                    } else {
                        presenter.showNotice("التقاط الشاشة فشل")
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }.onFailure {
            presenter.showNotice("التقاط الشاشة غير متاح على الصفحة دي")
        }
    }

    private fun shareBitmapFile(bitmap: Bitmap) {
        val presenter = (application as WedjatApp).container.presenter
        runCatching {
            val dir = File(cacheDir, "screenshots").apply { mkdirs() }
            val file = File(dir, "wedjat-${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 95, out) }
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "مشاركة لقطة الشاشة"))
        }.onFailure {
            presenter.showNotice("مشاركة لقطة الشاشة فشلت")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as WedjatApp).container
        container.presenter.onRequestNotifications = {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        container.presenter.onPickExtensionFile = { pickXpi.launch(arrayOf("*/*")) }
        container.presenter.onPickVaultFile = {
            pickVaultImport.launch(arrayOf("application/json", "text/csv", "text/comma-separated-values", "text/plain", "*/*"))
        }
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
        container.presenter.onRequestQrScan = { launchQrCamera() }
        container.presenter.onEnterPip = {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build(),
                )
            }.onFailure {
                container.presenter.showNotice("وضع صورة داخل صورة غير متاح دلوقتي")
            }
        }
        container.presenter.onShareScreenshot = { captureAndShareScreenshot() }
        container.presenter.onToggleVideoFullscreen = { fs -> applyVideoFullscreen(fs) }
        container.presenter.onHideRecentsChanged = { hidden ->
            applySecureFlag(hidden || container.presenter.state.value.activeTab?.privateMode == true)
        }
        container.start()
        if (savedInstanceState == null) {
            handleExternalIntent(intent)
        }
        setContent {
            val state by container.presenter.state.collectAsState()
            val extensionPrompt by container.presenter.extensionPrompt.collectAsState()
            val context = LocalContext.current
            // #40: Keep FLAG_SECURE in sync with hideRecents setting & private mode.
            val secure = state.featureSettings.hideRecents || state.activeTab?.privateMode == true
            LaunchedEffect(secure) { applySecureFlag(secure) }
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
                        splitEngine = state.splitTabId?.let { splitId ->
                            { modifier ->
                                EngineSurface(
                                    tabId = splitId,
                                    tabs = container.tabs,
                                    modifier = modifier,
                                )
                            }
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
