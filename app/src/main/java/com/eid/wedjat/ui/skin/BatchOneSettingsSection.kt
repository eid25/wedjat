package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.eid.wedjat.library.ClipboardPolicy
import com.eid.wedjat.library.Gesture
import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.VaultLockTimeouts
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.a11y.a11yTap
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.LocalA11yStrings
import com.eid.wedjat.ui.a11y.a11ySwitch
import androidx.compose.foundation.layout.heightIn



/**
 * The settings for the first feature batch: containers, the gesture bar, the vault
 * lock and the clipboard timer. A separate file so two changes do not edit the same
 * part of `SettingsScreen`.
 */
@Composable
internal fun BatchOneSettingsSection(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    BatchLabel("حماية زيادة", palette)

    BatchToggleRow(
        title = "كوكيز معزولة لكل موقع",
        subtitle = "كل موقع في جرّة لوحده، فمفيش بيانات بتتشارك بين المواقع",
        checked = state.containersEnabled,
        palette = palette,
    ) { actions.setContainersEnabled(it) }

    BatchToggleRow(
        title = "تحذير من المواقع المتشابهة",
        subtitle = "قبل ما تفتح موقع شبه جوجل أو فيسبوك أو باي بال",
        checked = state.typosquatEnabled,
        palette = palette,
    ) { actions.setTyposquatEnabled(it) }

    BatchLabel("الخزنة", palette)

    Text(
        text = "تقفل الخزنة بعد",
        color = palette.ink,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
    )
    ChoiceRow(
        choices = VaultLockTimeouts.choices,
        selected = state.vaultTimeoutSeconds,
        label = { VaultLockTimeouts.label(it) },
        palette = palette,
    ) { actions.setVaultTimeout(it) }

    Text(
        text = if (state.vaultLockAvailable) {
            "الخزنة بتتفتح ببصمة الإصبع على الموبايل ده."
        } else {
            "الموبايل ده مش فيه بصمة مسجّلة، فالخزنة بتتفتح من غير قفل."
        },
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 12.sp,
    )

    BatchLabel("الحافظة", palette)

    Text(
        text = "امسح اللي اتنسخ بعد",
        color = palette.ink,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
    )
    ChoiceRow(
        choices = ClipboardPolicy.choices,
        selected = state.clipboardSeconds,
        label = { ClipboardPolicy.label(it) },
        palette = palette,
    ) { actions.setClipboardSeconds(it) }

    BatchLabel("شريط الإيماءات", palette)

    BatchToggleRow(
        title = "شريط الإيماءات",
        subtitle = "شريط رفيع تحت العنوان، اسحب فيه اللي انت عايزه",
        checked = state.gestureBar.enabled,
        palette = palette,
    ) { actions.setGestureBarEnabled(it) }

    Gesture.entries.forEach { gesture ->
        val action = state.gestureBar.bindings[gesture] ?: GestureAction.BACK
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = gesture.label,
                color = palette.ink,
                fontFamily = Almarai,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(palette.fill)
                    .a11yTap { actions.setGesture(gesture, nextAction(action)) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = action.label,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

private fun nextAction(action: GestureAction): GestureAction {
    val all = GestureAction.entries
    return all[(all.indexOf(action) + 1) % all.size]
}

@Composable
private fun <T> ChoiceRow(
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    palette: WedjatColors,
    onPick: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        choices.forEach { choice ->
            val isSelected = choice == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(if (isSelected) palette.ink else palette.fill)
                    .a11yTap { onPick(choice) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(choice),
                    color = if (isSelected) palette.ground else palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun BatchLabel(text: String, palette: WedjatColors) {
    Text(
        text = text,
        color = palette.secondary,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
    )
}

@Composable
private fun BatchToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: WedjatColors,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Text(
                text = subtitle,
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 12.sp,
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = 30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (checked) palette.turquoise else palette.fill)
                .a11ySwitch(
                    label = title,
                    state = LocalA11yStrings.current.get(if (checked) A11yKey.ON else A11yKey.OFF),
                ) { onChange(!checked) }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (checked) "مفعّل" else "مقفول",
                color = if (checked) palette.ground else palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
    }
}
