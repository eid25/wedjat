package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.DownloadText
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.DownloadsActions
import com.eid.wedjat.ui.model.DownloadKind
import com.eid.wedjat.ui.model.DownloadRow
import com.eid.wedjat.ui.model.DownloadRowState
import com.eid.wedjat.ui.model.DownloadUiState
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits
import java.util.Locale

/**
 * Downloads, direction A: the same ground, the same glass pills, Almarai, no
 * dividers. One list of what is arriving, what stopped and what is on the phone,
 * plus the four things you can do with the page you are looking at.
 */
@Composable
internal fun DownloadsScreen(
    state: DownloadUiState,
    actions: DownloadsActions,
    palette: WedjatColors,
) {
    val copy = DownloadText.of(state.lang)
    val en = state.lang == UiLang.EN
    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    val allTags = remember(state.rows) { state.rows.flatMap { it.tags }.distinct().sorted() }
    val matches: (DownloadRow) -> Boolean = { row ->
        val q = query.trim()
        val qOk = q.isEmpty() ||
            row.name.contains(q, ignoreCase = true) ||
            row.host.contains(q, ignoreCase = true) ||
            row.tags.any { it.contains(q, ignoreCase = true) }
        val tagOk = selectedTag == null || selectedTag in row.tags
        qOk && tagOk
    }
    val running = state.running.filter(matches)
    val stopped = state.stopped.filter(matches)
    val finished = state.finished.filter(matches)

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
                    .clickable { actions.closeDownloads() },
                contentAlignment = Alignment.Center,
            ) {
                BackGlyph(palette.ink, 20.dp)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = copy.downloads,
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = digits(state.count, state.lang),
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            FolderRow(state, actions, palette)

            Spacer(Modifier.height(10.dp))
            ModalField(
                value = query,
                hint = if (en) "Search downloads or tags…" else "ابحث في التنزيلات أو الوسوم…",
                palette = palette,
            ) { query = it }
            if (allTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ActionChip(
                        label = if (en) "All" else "الكل",
                        tint = if (selectedTag == null) palette.lapiz else palette.secondary,
                        palette = palette,
                    ) { selectedTag = null }
                    allTags.forEach { tag ->
                        ActionChip(
                            label = "#$tag",
                            tint = if (selectedTag == tag) palette.lapiz else palette.ink,
                            palette = palette,
                        ) { selectedTag = if (selectedTag == tag) null else tag }
                    }
                }
            }

            if (state.hasPage) {
                SectionLabel(copy.pageActions, palette)
                PageActions(state, actions, palette)
            }

            state.message?.let { text ->
                MessageBanner(text, palette) { actions.clearDownloadsMessage() }
            }

            if (running.isNotEmpty()) {
                SectionLabel(copy.groupRunning, palette)
                running.forEach { row -> DownloadLine(row, state, actions, palette) }
            }

            if (stopped.isNotEmpty()) {
                SectionLabel(copy.groupStopped, palette)
                stopped.forEach { row -> DownloadLine(row, state, actions, palette) }
            }

            if (finished.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { SectionLabel(copy.groupDone, palette) }
                    ActionChip(copy.clearFinished, palette.secondary, palette) { actions.clearFinishedDownloads() }
                }
                finished.forEach { row -> DownloadLine(row, state, actions, palette) }
            }

            if (state.rows.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = copy.empty,
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = copy.emptyHint,
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun FolderRow(state: DownloadUiState, actions: DownloadsActions, palette: WedjatColors) {
    val copy = DownloadText.of(state.lang)
    var editing by remember { mutableStateOf(false) }
    var draft by remember(state.folder) { mutableStateOf(state.folder) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = copy.folderLabel,
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
            if (editing) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        textDirection = TextDirection.Ltr,
                    ),
                    cursorBrush = SolidColor(palette.lapiz),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        actions.setDownloadFolder(draft)
                        editing = false
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = "Download/${state.folder}",
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        ActionChip(if (editing) copy.save else copy.change, palette.lapiz, palette) {
            if (editing) actions.setDownloadFolder(draft) else draft = state.folder
            editing = !editing
        }
    }
}

@Composable
private fun PageActions(state: DownloadUiState, actions: DownloadsActions, palette: WedjatColors) {
    val copy = DownloadText.of(state.lang)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PageTile(copy.asPdf, palette, Modifier.weight(1f)) { actions.savePageAsPdf() }
            PageTile(copy.offline, palette, Modifier.weight(1f)) { actions.savePageOffline() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PageTile(copy.allImages, palette, Modifier.weight(1f)) { actions.downloadPageImages() }
            PageTile(copy.pageVideo, palette, Modifier.weight(1f)) { actions.downloadPageVideo() }
        }
    }
}

@Composable
private fun PageTile(label: String, palette: WedjatColors, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(palette.fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun DownloadLine(
    row: DownloadRow,
    state: DownloadUiState,
    actions: DownloadsActions,
    palette: WedjatColors,
) {
    val copy = DownloadText.of(state.lang)
    val context = LocalContext.current
    val en = state.lang == UiLang.EN
    var editingTags by remember(row.id) { mutableStateOf(false) }
    var tagDraft by remember(row.id, row.tags) { mutableStateOf(row.tags.joinToString(", ")) }
    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = row.name,
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            if (row.percent >= 0) {
                Text(
                    text = digits(row.percent, state.lang) + percentSign(state.lang),
                    color = palette.gold,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = buildString {
                append(row.host)
                append(" · ")
                append(size(row.bytes))
                if (row.total > 0) {
                    append(" / ")
                    append(size(row.total))
                }
                append(" · ")
                append(
                    when (row.state) {
                        DownloadRowState.RUNNING -> copy.stateRunning
                        DownloadRowState.PAUSED -> copy.statePaused
                        DownloadRowState.DONE -> copy.stateDone
                        DownloadRowState.FAILED -> row.error?.take(40) ?: copy.stateFailed
                        DownloadRowState.CANCELED -> copy.stateCanceled
                    },
                )
                if (row.kind == DownloadKind.PAGE) append(" · ${copy.pageOfflineKind}")
                if (row.kind == DownloadKind.PDF) append(" · ${copy.pdfKind}")
            },
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (row.active || (row.percent in 1..99)) {
            Spacer(Modifier.height(8.dp))
            ProgressLine(row.percent, palette)
        }
        if (row.tags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.tags.forEach { tag ->
                    Text(
                        text = "#$tag",
                        color = palette.lapiz,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.fill)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (editingTags) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1f)) {
                    ModalField(tagDraft, if (en) "work, pdf, docs" else "عمل، كتب، صور", palette) { tagDraft = it }
                }
                ActionChip(if (en) "Save" else "حفظ", palette.lapiz, palette) {
                    val parsed = tagDraft.split(",", "،").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    actions.setDownloadTags(row.id, parsed)
                    editingTags = false
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                row.active -> {
                    ActionChip(copy.pause, palette.ink, palette) { actions.pauseDownload(row.id) }
                    ActionChip(copy.cancel, palette.secondary, palette) { actions.cancelDownload(row.id) }
                }

                row.stopped -> {
                    ActionChip(copy.resume, palette.turquoise, palette) { actions.resumeDownload(row.id) }
                    ActionChip(copy.remove, palette.secondary, palette) { actions.removeDownload(row.id) }
                }

                row.state == DownloadRowState.DONE -> {
                    ActionChip(copy.open, palette.ink, palette) {
                        actions.openDownload(row.id)?.let { intent ->
                            runCatching { context.startActivity(intent) }
                        }
                    }
                    ActionChip(copy.share, palette.lapiz, palette) {
                        actions.shareDownload(row.id)?.let { intent ->
                            runCatching {
                                context.startActivity(
                                    android.content.Intent.createChooser(intent, copy.share),
                                )
                            }
                        }
                    }
                    if (row.kind != DownloadKind.FILE) {
                        ActionChip(copy.openInBrowser, palette.secondary, palette) { actions.openDownloadInBrowser(row.id) }
                    }
                    ActionChip(copy.remove, palette.secondary, palette) { actions.removeDownload(row.id) }
                }

                else -> {
                    ActionChip(copy.remove, palette.secondary, palette) { actions.removeDownload(row.id) }
                }
            }
            ActionChip(if (en) "Tags" else "وسوم", palette.gold, palette) { editingTags = !editingTags }
        }
    }
}

@Composable
private fun ProgressLine(percent: Int, palette: WedjatColors) {
    val fraction = if (percent <= 0) 0f else (percent / 100f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(palette.fill),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.turquoise),
            )
        }
    }
}

@Composable
private fun ActionChip(label: String, tint: Color, palette: WedjatColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = tint,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun SectionLabel(text: String, palette: WedjatColors) {
    Text(
        text = text,
        color = palette.secondary,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp),
    )
}

@Composable
private fun MessageBanner(text: String, palette: WedjatColors, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.fill)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = palette.ink,
            fontFamily = Almarai,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        CloseGlyph(palette.secondary, 12.dp)
    }
}

private fun percentSign(lang: UiLang): String = if (lang == UiLang.AR) "\u066A" else "%"

private fun digits(value: Int, lang: UiLang): String =
    if (lang == UiLang.AR) value.arabicDigits() else value.toString()

private fun size(bytes: Long): String = when {
    bytes <= 0L -> "0"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    else -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
}
