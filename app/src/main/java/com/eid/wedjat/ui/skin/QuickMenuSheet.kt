package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.library.QuickItem
import com.eid.wedjat.library.QuickMenu
import com.eid.wedjat.library.QuickMenuState
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai

/**
 * The quick menu: a long press on the home button opens the commands a reader
 * reaches for, without going through the menu list. The rows and their rules are
 * `library/QuickMenu`; this only draws them.
 */
@Composable
internal fun QuickMenuSheet(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    val arabic = state.lang == UiLang.AR
    val items = QuickMenu.items(
        QuickMenuState(
            tabCount = state.tabs.size,
            canGoBack = state.canGoBack,
            canGoForward = state.canGoForward,
            voiceAvailable = state.voiceAvailable,
            zoomMode = state.zoom.mode,
        ),
        arabic = arabic,
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(interactionSource = interaction, indication = null) { actions.closeQuickMenu() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.glassStrong)
                .clickable(interactionSource = interaction, indication = null) { }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (arabic) "أوامر سريعة" else "Quick commands",
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (arabic) "اقفل" else "Close",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { actions.closeQuickMenu() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            items.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { item ->
                        QuickPill(
                            item = item,
                            arabic = arabic,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            onClick = { actions.quickCommand(item.command.id) },
                        )
                    }
                    // Keep the last row aligned with the ones above it.
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun QuickPill(
    item: QuickItem,
    arabic: Boolean,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.fill)
            .clickable(enabled = item.enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = QuickMenu.label(item.command, arabic),
            color = if (item.enabled) palette.ink else palette.ink.copy(alpha = 0.34f),
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        item.hint?.let { hint ->
            Text(
                text = hint,
                color = if (item.enabled) palette.turquoise else palette.secondary,
                fontFamily = Almarai,
                fontSize = 9.sp,
                maxLines = 1,
            )
        }
    }
}
