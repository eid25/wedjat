package com.eid.wedjat

import android.Manifest
import android.content.ComponentCallbacks2
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.eid.wedjat.engine.EngineSurface
import com.eid.wedjat.ui.BrowserHost
import com.eid.wedjat.ui.theme.WedjatTheme

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            (application as WedjatApp).container.presenter.onNotificationPermissionResult(granted)
        }

    private val pickXpi =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { (application as WedjatApp).container.presenter.installExtensionFromFile(it.toString()) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as WedjatApp).container
        container.presenter.onRequestNotifications = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        container.presenter.onPickExtensionFile = { pickXpi.launch(arrayOf("*/*")) }
        container.start()
        setContent {
            val state by container.presenter.state.collectAsState()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                WedjatTheme {
                    BrowserHost(
                        state = state,
                        actions = container.presenter,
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
