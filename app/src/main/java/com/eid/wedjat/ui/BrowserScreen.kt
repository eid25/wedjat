package com.eid.wedjat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.eid.wedjat.AppContainer
import com.eid.wedjat.Boot
import com.eid.wedjat.engine.Tab
import com.eid.wedjat.engine.TabManager
import org.mozilla.geckoview.GeckoView

/**
 * Phase-1 shell only: address bar, blocked counter, tab strip, engine surface.
 * The real visual design is a separate phase.
 */
@Composable
fun BrowserScreen(container: AppContainer) {
    val tabs = container.tabs
    val boot by container.boot.collectAsState()
    val allTabs by tabs.tabs.collectAsState()
    val activeId by tabs.activeId.collectAsState()
    val active = allTabs.firstOrNull { it.id == activeId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF15171D)),
    ) {
        StatusLine(boot, active, tabs)
        if (active != null) {
            AddressBar(active) { text -> tabs.navigate(active.id, text) }
            Controls(active, tabs)
            Box2(active, tabs, Modifier.weight(1f))
        } else {
            Text(
                text = "…",
                color = Color(0xFFE8E6DF),
                modifier = Modifier.padding(16.dp),
            )
        }
        TabStrip(allTabs, activeId, tabs)
    }

    BackHandler(enabled = active?.canGoBack == true) {
        active?.let { tabs.goBack(it.id) }
    }
}

@Composable
private fun StatusLine(boot: Boot, active: Tab?, tabs: TabManager) {
    val blocked = active?.blocked ?: 0
    val label = when (boot) {
        Boot.Starting -> "starting engine…"
        is Boot.Failed -> "engine error: ${boot.message}"
        is Boot.Ready -> "uBlock ${boot.ublockVersion}"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color(0xFF9AA0AC))
        Text("blocked: $blocked", color = Color(0xFFC99A2E))
    }
}

@Composable
private fun AddressBar(tab: Tab, onGo: (String) -> Unit) {
    var text by remember(tab.id) { mutableStateOf(tab.url) }
    var edited by remember(tab.id) { mutableStateOf(false) }
    val value = if (edited) text else tab.url
    TextField(
        value = value,
        onValueChange = {
            edited = true
            text = it
        },
        singleLine = true,
        textStyle = TextStyle(textDirection = TextDirection.Ltr, color = Color(0xFFE8E6DF)),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color(0xFF1F232C),
            unfocusedContainerColor = Color(0xFF1F232C),
            focusedIndicatorColor = Color(0xFF12A3A0),
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = Color(0xFFE8E6DF),
            unfocusedTextColor = Color(0xFFE8E6DF),
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = {
            edited = false
            onGo(value)
        }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
}

@Composable
private fun Controls(tab: Tab, tabs: TabManager) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { tabs.goBack(tab.id) }, enabled = tab.canGoBack) { Text("‹") }
        TextButton(onClick = { tabs.goForward(tab.id) }, enabled = tab.canGoForward) { Text("›") }
        TextButton(onClick = { tabs.reload(tab.id) }) { Text("⟳") }
        Text(
            text = tab.title.take(40),
            color = Color(0xFF9AA0AC),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Box2(tab: Tab, tabs: TabManager, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context -> GeckoView(context) },
        update = { view ->
            val session = tabs.session(tab.id)
            if (session != null && view.session !== session) {
                view.releaseSession()
                view.setSession(session)
            }
        },
    )
}

@Composable
private fun TabStrip(all: List<Tab>, activeId: String?, tabs: TabManager) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        all.forEach { tab ->
            TextButton(onClick = { tabs.select(tab.id) }) {
                val mark = if (tab.id == activeId) "•" else " "
                val title = tab.title.ifBlank { tab.url }.take(12)
                Text("$mark $title")
            }
        }
        TextButton(onClick = { tabs.newTab() }) { Text("+") }
    }
}
