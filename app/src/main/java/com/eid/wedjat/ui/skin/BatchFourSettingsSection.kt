package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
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
 * The settings for the fourth feature batch: the smart back button, one-handed mode,
 * the buzz each gesture makes, and the burn tab.
 *
 * A separate file, like the first batch's section, so two changes do not edit the same
 * part of `SettingsScreen`.
 */
@Composable
internal fun BatchFourSettingsSection(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    FourLabel("رجوع وحركة", palette)

    FourToggle(
        title = "زر رجوع ذكي",
        subtitle = "يرجّعك لآخر صفحة على نفس الموقع، مش لصفحة تحويل في النص",
        checked = state.smartBack,
        palette = palette,
    ) { actions.setSmartBack(it) }

    FourToggle(
        title = "وضع الإيد الواحدة",
        subtitle = "الأزرار تحت وإصبعك، ومساحات اللمس أكبر",
        checked = state.oneHanded,
        palette = palette,
    ) { actions.setOneHanded(it) }

    FourToggle(
        title = "اهتزاز مختلف لكل إيماءة",
        subtitle = "تحس بالإيماءة من غير ما تبص على الشاشة",
        checked = state.haptics,
        palette = palette,
    ) { actions.setHaptics(it) }

    FourLabel("حاويات وكوكيز", palette)

    Text(
        text = state.containerBadge?.let { "الصفحة دي في حاوية ${it.label}" }
            ?: "الحاويات مقفولة — شغّلها من «حماية زيادة» فوق",
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 11.sp,
    )
    if (state.containerBadge != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.fill)
                .clickable { actions.clearCurrentContainer() }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "امسح حاوية الموقع ده",
                color = palette.gold,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(palette.fill)
            .clickable { actions.newBurnTab() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "افتح تاب حرق",
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
    }
    Text(
        text = "تاب الحرق بياخد جرّة لوحده، وكل حاجة فيه تتمسح أول ما تقفله.",
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun FourLabel(text: String, palette: WedjatColors) {
    Text(
        text = text,
        color = palette.secondary,
        fontFamily = Almarai,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
    )
}

@Composable
private fun FourToggle(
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
                fontSize = 14.sp,
            )
            Text(
                text = subtitle,
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.sp,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
