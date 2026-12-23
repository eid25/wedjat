package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.HistoryDayUi
import com.eid.wedjat.ui.model.HistoryRow
import com.eid.wedjat.ui.text.HistoryStrings
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits
import com.eid.wedjat.ui.a11y.a11yTap
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.LocalA11yStrings


/**
 * The full history: every visit, grouped by day, newest first, searchable, and
 * deletable one row, one day, or all at once. The rows come from the library's
 * SQLite store, so a year of browsing opens as fast as a day of it.
 */
@Composable
internal fun HistoryScreen(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    lang: UiLang,
) {
    val text = HistoryStrings.of(lang)
    val history = state.historyScreen
    val count = history.total

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.fill)
                    .a11yTap(label = LocalA11yStrings.current.get(A11yKey.HISTORY_CLOSE)) { actions.closeHistoryScreen() },
                contentAlignment = Alignment.Center,
            ) {
                BackGlyph(palette.ink, 20.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text.title,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                )
                Text(
                    text = "${count.arabicDigits()} ${text.visits}",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            if (history.confirmingClearAll) {
                LibPill(text.cancel, palette) { actions.historyCancelClearAll() }
            } else {
                LibPill(text.clearAll, palette, palette.secondary) { actions.historyAskClearAll() }
            }
        }

        if (history.confirmingClearAll) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = text.clearAllQuestion,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                LibPill(text.clearAllConfirm, palette, Color(0xFFD9534F)) { actions.historyClearAll() }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            LibField(
                value = history.query,
                hint = text.search,
                palette = palette,
                onChange = { actions.historySearch(it) },
            )
            history.message?.let { message ->
                LibNote(message, palette, palette.turquoise)
            }
        }

        Spacer(Modifier.height(4.dp))

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (history.days.isEmpty()) {
                item(key = "empty") {
                    Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                        Text(
                            text = if (history.query.isBlank()) text.empty else text.nothingFound,
                            color = palette.ink,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        if (history.query.isBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = text.emptyHint,
                                color = palette.secondary,
                                fontFamily = Almarai,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
            history.days.forEach { day ->
                item(key = "day-${day.dayStart}") {
                    DayHeader(day = day, palette = palette, clearLabel = text.clearDay) {
                        actions.historyDeleteDay(day.dayStart)
                    }
                }
                items(day.rows, key = { "row-${it.id}" }) { row ->
                    HistoryRowItem(
                        row = row,
                        palette = palette,
                        deleteLabel = text.delete,
                        newTabLabel = text.newTab,
                        onOpen = { actions.historyOpen(row.url) },
                        onOpenInNewTab = { actions.historyOpenInNewTab(row.url) },
                        onDelete = { actions.historyDelete(row.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayHeader(day: HistoryDayUi, palette: WedjatColors, clearLabel: String, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = day.label,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = day.rows.size.arabicDigits(),
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
        Spacer(Modifier.width(6.dp))
        LibAction(clearLabel, palette, palette.secondary, onClear)
    }
}

@Composable
private fun HistoryRowItem(
    row: HistoryRow,
    palette: WedjatColors,
    deleteLabel: String,
    newTabLabel: String,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .a11yTap(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.time,
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 12.sp,
                )
                Text(
                    text = " · ",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 12.sp,
                )
                Text(
                    text = row.host,
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Ltr),
                )
            }
        }
        LibAction(newTabLabel, palette, palette.lapiz, onOpenInNewTab)
        LibAction(deleteLabel, palette, palette.secondary, onDelete)
    }
}
