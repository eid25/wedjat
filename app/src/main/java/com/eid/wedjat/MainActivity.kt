package com.eid.wedjat

import android.content.ComponentCallbacks2
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.eid.wedjat.engine.EngineSurface
import com.eid.wedjat.ui.BrowserHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as WedjatApp).container
        container.start()
        setContent {
            val state by container.presenter.state.collectAsState()
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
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
