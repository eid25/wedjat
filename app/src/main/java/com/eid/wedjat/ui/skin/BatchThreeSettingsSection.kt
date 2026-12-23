package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai

/**
 * The settings the third feature batch added: one-tap zoom, the drawn gestures and
 * voice commands. A separate file so two changes never edit the same part of
 * `SettingsScreen`.
 */
@Composable
internal fun BatchThreeSettingsSection(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    BatchLabel("التحكم", palette)

    BatchToggleRow(
        title = "تكبير بضغطة",
        subtitle = "دوس على أي حتة في الصفحة تكبر، ودوس تاني ترجّع",
        checked = state.zoom.mode,
        palette = palette,
    ) { actions.setZoomMode(it) }

    BatchToggleRow(
        title = "أوامر صوتية",
        subtitle = "قول «ارجع» أو «اقفل الصفحة» من القائمة السريعة",
        checked = state.voiceCommandsEnabled,
        palette = palette,
    ) { actions.setVoiceCommandsEnabled(it) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "ارسم إيماءتك",
            color = palette.ink,
            fontFamily = Almarai,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(palette.fill)
                .clickable { actions.openGestureStudio() }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (state.gestureStudio.saved.isEmpty()) {
                    "افتح"
                } else {
                    "${state.gestureStudio.saved.size} محفوظة"
                },
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
        }
    }
}
