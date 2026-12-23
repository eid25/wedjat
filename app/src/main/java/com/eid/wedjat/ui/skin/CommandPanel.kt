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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.Command
import com.eid.wedjat.library.Commands
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai

/**
 * The quick command panel the L gesture opens: everything the browser can do, three
 * to a row, without leaving the page. The list itself is `library/Commands`, so what
 * is shown with no page or no back stack is a tested rule, not a screen decision.
 */
@Composable
internal fun CommandPanel(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    val commands = Commands.available(
        hasPage = !state.activeTab?.url.isNullOrBlank(),
        canGoBack = state.canGoBack,
        canGoForward = state.canGoForward,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { actions.closeCommands() },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .background(palette.glassStrong)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "أوامر سريعة",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            commands.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { command ->
                        CommandChip(
                            command = command,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            onClick = { actions.runCommand(command.id) },
                        )
                    }
                    repeat(3 - row.size) {
                        Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandChip(
    command: Command,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.lapiz),
        )
        Text(
            text = command.label,
            color = palette.ink,
            fontFamily = Almarai,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
