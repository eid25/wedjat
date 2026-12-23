package com.eid.wedjat.ui.skin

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.EngineStatus

/**
 * PHASE-1 PLACEHOLDER SKIN. Deliberately plain: address bar, blocked counter,
 * tab strip. It will be thrown away when design direction A or B lands.
 * It reads only [BrowserUiState] and calls only [BrowserActions].
 */
@Composable
fun WedjatSkin(
    state: BrowserUiState,
    actions: BrowserActions,
    engine: @Composable (Modifier) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF15171D)),
    ) {
        StatusLine(state)
        val active = state.activeTab
        if (active != null) {
            AddressBar(active.id, active.url, actions)
            Controls(state, actions)
            engine(Modifier.fillMaxWidth().weight(1f))
        } else {
            Text("…", color = Color(0xFFE8E6DF), modifier = Modifier.padding(16.dp))
        }
        TabStrip(state, actions)
    }
}

@Composable
private fun StatusLine(state: BrowserUiState) {
    val label = when (state.status) {
        EngineStatus.STARTING -> "starting engine…"
        EngineStatus.READY -> state.engineDetail
        EngineStatus.FAILED -> "engine error: ${state.engineDetail}"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color(0xFF9AA0AC))
        Text("blocked: ${state.blockedInActiveTab}", color = Color(0xFFC99A2E))
        Text("total: ${state.blockedTotal}", color = Color(0xFF9AA0AC))
    }
}

@Composable
private fun AddressBar(tabId: String, url: String, actions: BrowserActions) {
    var text by remember(tabId) { mutableStateOf(url) }
    var edited by remember(tabId) { mutableStateOf(false) }
    val value = if (edited) text else url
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
            actions.navigate(value)
        }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
}

@Composable
private fun Controls(state: BrowserUiState, actions: BrowserActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { actions.back() }, enabled = state.canGoBack) { Text("‹") }
        TextButton(onClick = { actions.forward() }, enabled = state.canGoForward) { Text("›") }
        TextButton(onClick = { actions.reload() }) { Text("⟳") }
        Text(
            text = state.activeTab?.title.orEmpty().take(40),
            color = Color(0xFF9AA0AC),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TabStrip(state: BrowserUiState, actions: BrowserActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.tabs.forEach { tab ->
            TextButton(onClick = { actions.selectTab(tab.id) }) {
                val mark = if (tab.id == state.activeTabId) "•" else " "
                val title = tab.title.ifBlank { tab.url }.take(12)
                Text("$mark $title")
            }
        }
        TextButton(onClick = { actions.newTab() }) { Text("+") }
    }
}
