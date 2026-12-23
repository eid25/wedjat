package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.a11y.a11yTap

/**
 * The small pieces the history and bookmark screens share. They follow the vault
 * screen's shapes (a filled rounded field, a pill, a one-line note) so the
 * library looks like the rest of the browser.
 */

@Composable
internal fun LibField(
    value: String,
    hint: String,
    palette: WedjatColors,
    ltr: Boolean = false,
    onChange: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.fill)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(hint, color = palette.secondary, fontFamily = Almarai, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content,
            ),
            cursorBrush = SolidColor(palette.lapiz),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun LibPill(label: String, palette: WedjatColors, tint: Color? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.fill)
            .a11yTap(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = tint ?: palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun LibNote(text: String, palette: WedjatColors, tint: Color) {
    Text(
        text = text,
        color = tint,
        fontFamily = Almarai,
        fontSize = 13.sp,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

/** A small action word at the end of a row (edit, delete, open in a tab). */
@Composable
internal fun LibAction(label: String, palette: WedjatColors, tint: Color? = null, onClick: () -> Unit) {
    Text(
        text = label,
        color = tint ?: palette.secondary,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .a11yTap(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/** A folder chip: the selected one takes the turquoise, the rest stay quiet. */
@Composable
internal fun LibChip(label: String, selected: Boolean, palette: WedjatColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.turquoise else palette.fill)
            .a11yTap(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) palette.ground else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            maxLines = 1,
        )
    }
}
