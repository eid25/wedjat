package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.text.BookmarkStrings
import com.eid.wedjat.ui.text.BookmarksText
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits
import com.eid.wedjat.ui.a11y.a11yTap
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.LocalA11yStrings


/**
 * Bookmarks: the list, one level of folders, editing, and the two buttons that
 * get the set in and out as a backup section.
 */
@Composable
internal fun BookmarksScreen(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    lang: UiLang,
) {
    val text = BookmarkStrings.of(lang)
    val ui = state.bookmarks

    var creatingFolder by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editUrl by remember { mutableStateOf("") }
    var editFolder by remember { mutableStateOf<Long?>(null) }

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
                    .a11yTap(label = LocalA11yStrings.current.get(A11yKey.BOOKMARKS_CLOSE)) { actions.closeBookmarks() },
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
                    text = "${ui.total.arabicDigits()} ${text.saved}",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            LibPill(text.export, palette, palette.secondary) { actions.bookmarksExport() }
            Spacer(Modifier.width(6.dp))
            LibPill(text.import, palette, palette.secondary) { actions.bookmarksImport() }
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            LibField(
                value = ui.query,
                hint = text.search,
                palette = palette,
                onChange = { actions.bookmarkSearch(it) },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LibChip(text.all, ui.selectedFolderId == null, palette) { actions.bookmarkSelectFolder(null) }
                ui.folders.forEach { folder ->
                    LibChip(
                        label = "${folder.name} ${folder.count.arabicDigits()}",
                        selected = ui.selectedFolderId == folder.id,
                        palette = palette,
                    ) { actions.bookmarkSelectFolder(folder.id) }
                }
                LibChip("+ ${text.newFolder}", false, palette) {
                    creatingFolder = !creatingFolder
                    newFolder = ""
                }
            }

            if (creatingFolder) {
                LibField(newFolder, text.folderName, palette) { newFolder = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibPill(text.create, palette) {
                        actions.bookmarkCreateFolder(newFolder)
                        creatingFolder = false
                        newFolder = ""
                    }
                    LibPill(text.cancel, palette, palette.secondary) { creatingFolder = false }
                }
                Spacer(Modifier.height(6.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibPill(
                    label = if (ui.currentIsBookmarked) text.removeCurrent else text.addCurrent,
                    palette = palette,
                    tint = if (ui.currentIsBookmarked) palette.gold else palette.ink,
                ) {
                    actions.bookmarkToggleCurrent()
                }
                if (ui.selectedFolderId != null) {
                    LibPill(text.renameFolder, palette, palette.secondary) {
                        renaming = !renaming
                        folderName = ui.folders.firstOrNull { it.id == ui.selectedFolderId }?.name.orEmpty()
                    }
                    LibPill(text.deleteFolder, palette, Color(0xFFD9534F)) {
                        ui.selectedFolderId?.let { actions.bookmarkDeleteFolder(it) }
                    }
                }
            }

            if (renaming && ui.selectedFolderId != null) {
                LibField(folderName, text.folderName, palette) { folderName = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibPill(text.save, palette) {
                        ui.selectedFolderId?.let { actions.bookmarkRenameFolder(it, folderName) }
                        renaming = false
                    }
                    LibPill(text.cancel, palette, palette.secondary) { renaming = false }
                }
            }

            ui.message?.let { message -> LibNote(message, palette, palette.turquoise) }
        }

        Spacer(Modifier.height(4.dp))

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (ui.rows.isEmpty()) {
                item(key = "empty") {
                    Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                        Text(
                            text = if (ui.query.isBlank() && ui.selectedFolderId == null) text.empty else text.nothingFound,
                            color = palette.ink,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(text.emptyHint, color = palette.secondary, fontFamily = Almarai, fontSize = 13.sp)
                    }
                }
            }
            items(ui.rows, key = { "bm-${it.id}" }) { row ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .a11yTap { actions.bookmarkOpen(row.url) },
                        ) {
                            Text(
                                text = row.title,
                                color = palette.ink,
                                fontFamily = Almarai,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (row.folderName.isBlank()) row.host else "${row.host} · ${row.folderName}",
                                color = palette.secondary,
                                fontFamily = Almarai,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(textDirection = TextDirection.Ltr),
                            )
                        }
                        LibAction(text.newTab, palette, palette.lapiz) { actions.bookmarkOpenInNewTab(row.url) }
                        LibAction(text.edit, palette, palette.lapiz) {
                            editingId = if (editingId == row.id) null else row.id
                            editTitle = row.title
                            editUrl = row.url
                            editFolder = row.folderId
                        }
                        LibAction(text.delete, palette, palette.secondary) { actions.bookmarkDelete(row.id) }
                    }

                    if (editingId == row.id) {
                        EditRow(
                            title = editTitle,
                            url = editUrl,
                            folderId = editFolder,
                            folders = ui.folders.map { it.id to it.name },
                            text = text,
                            palette = palette,
                            onTitle = { editTitle = it },
                            onUrl = { editUrl = it },
                            onFolder = { editFolder = it },
                            onSave = {
                                actions.bookmarkUpdate(row.id, editTitle, editUrl, editFolder)
                                editingId = null
                            },
                            onCancel = { editingId = null },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditRow(
    title: String,
    url: String,
    folderId: Long?,
    folders: List<Pair<Long, String>>,
    text: BookmarksText,
    palette: WedjatColors,
    onTitle: (String) -> Unit,
    onUrl: (String) -> Unit,
    onFolder: (Long?) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        LibField(title, text.titleLabel, palette) { onTitle(it) }
        LibField(url, text.urlLabel, palette, ltr = true) { onUrl(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LibChip(text.noFolder, folderId == null, palette) { onFolder(null) }
            folders.forEach { (id, name) ->
                LibChip(name, folderId == id, palette) { onFolder(id) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LibPill(text.save, palette, onClick = onSave)
            LibPill(text.cancel, palette, palette.secondary, onClick = onCancel)
        }
    }
}
