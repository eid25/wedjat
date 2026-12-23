package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.StripEntry
import com.eid.wedjat.ui.theme.Almarai

/**
 * The mini history strip the long press on Back opens: the pages this tab went
 * through, the current one lit, a tap goes back or forward to that page.
 */
@Composable
internal fun HistoryStripRow(
    entries: List<StripEntry>,
    palette: WedjatColors,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(palette.glassStrong)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        entries.forEach { entry ->
            Text(
                text = entry.title,
                color = if (entry.current) palette.ink else palette.secondary,
                fontFamily = Almarai,
                fontWeight = if (entry.current) FontWeight.Bold else FontWeight.Normal,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 132.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (entry.current) palette.fill else palette.glassStrong)
                    .clickable(enabled = !entry.current) { onPick(entry.index) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}
