package com.eid.wedjat.ui.skin

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.HistoryUi
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits

/** Which language the sheet speaks. Both sets of strings live in [TabsText]. */
// The app-wide language enum lives in core; the sheet uses that one.

/**
 * The tabs sheet: unlimited tabs, pinned on top, groups as sections, a search
 * field over the open tabs, and the small set of actions that belong to tabs
 * (copy every link, share a group, reopen what was closed, history).
 *
 * Same visual language as the skin: palette.ground behind, glass sheet, radii
 * 34/22, no dividers, Almarai.
 */
@Composable
internal fun TabsSheet(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    lang: UiLang = UiLang.AR,
    historyStart: Boolean = false,
    onDismiss: () -> Unit,
) {
    val text = TabsText.of(lang)
    val en = lang == UiLang.EN
    var query by remember { mutableStateOf("") }
    var historyOpen by remember(historyStart) { mutableStateOf(historyStart) }
    var groupEditorFor by remember { mutableStateOf<String?>(null) }
    var privateOnly by remember { mutableStateOf(false) }
    var addingProfile by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    val scrim by animateFloatAsState(
        targetValue = 0.32f,
        animationSpec = tween(durationMillis = 180),
        label = "scrim",
    )

    val visible = state.tabs.filter { it.matches(query) && (!privateOnly || it.privateMode) }
    val pinned = visible.filter { it.pinned }
    val groups = state.groups
    val grouped = groups.map { group -> group to visible.filter { it.groupId == group.id && !it.pinned } }
    val ungrouped = visible.filter { it.groupId == null && !it.pinned }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .shadow(24.dp, RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .background(palette.glassStrong)
                .navigationBarsPadding()
                .padding(vertical = 14.dp),
        ) {
            /* header */
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (historyOpen) text.history else text.tabs,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = (if (historyOpen) state.history.size else state.tabs.size).arabicDigits(),
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = text.close,
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            historyOpen = false
                            onDismiss()
                        },
                    )
                }
            }

            /* search */
            SearchField(
                value = query,
                placeholder = if (historyOpen) text.searchHistory else text.searchTabs,
                palette = palette,
                onChange = { query = it },
            )

            if (!historyOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.featureSettings.profiles.forEach { prof ->
                        val selected = !privateOnly && prof.id == state.featureSettings.activeProfileId
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) palette.ink else palette.fill)
                                .clickable {
                                    privateOnly = false
                                    actions.selectProfile(prof.id)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(groupColor(prof.colorIndex, palette)),
                            )
                            Text(
                                text = prof.name,
                                color = if (selected) palette.ground else palette.ink,
                                fontFamily = Almarai,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    SheetAction(
                        label = if (en) "Private (${state.privateCount})" else "خاص (${state.privateCount.arabicDigits()})",
                        palette = palette,
                    ) { privateOnly = !privateOnly }
                    SheetAction(if (en) "+ Private" else "+ خاص", palette) {
                        actions.newPrivateTab(null)
                        onDismiss()
                    }
                    if (state.privateCount > 0) {
                        SheetAction(if (en) "Clear Private" else "مسح الخاص", palette) {
                            actions.closeAllPrivateTabs()
                        }
                    }
                    SheetAction(if (en) "+ Profile" else "+ ملف", palette) { addingProfile = !addingProfile }
                }
                if (addingProfile) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            ModalField(newProfileName, if (en) "Profile name…" else "اسم الملف الشخصي…", palette) {
                                newProfileName = it
                            }
                        }
                        SheetAction(if (en) "Create" else "إنشاء", palette) {
                            if (newProfileName.isNotBlank()) {
                                actions.createProfile(newProfileName, state.featureSettings.profiles.size)
                                newProfileName = ""
                                addingProfile = false
                            }
                        }
                    }
                }
            }

            if (historyOpen) {
                HistoryList(
                    entries = state.history.filter { it.matches(query) },
                    palette = palette,
                    text = text,
                    onOpen = { url ->
                        actions.openUrlInNewTab(url)
                        onDismiss()
                    },
                    onClear = { actions.clearHistory() },
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                    if (pinned.isNotEmpty()) {
                        item { SectionLabel(text.pinned, pinned.size, palette) }
                        items(pinned, key = { it.id }) { tab ->
                            TabRow(
                                tab = tab,
                                active = tab.id == state.activeTabId,
                                isSplit = tab.id == state.splitTabId,
                                palette = palette,
                                text = text,
                                en = en,
                                groups = groups,
                                onSelect = {
                                    actions.selectTab(tab.id)
                                    onDismiss()
                                },
                                onClose = { actions.closeTab(tab.id) },
                                onPin = { actions.pinTab(tab.id) },
                                onGroup = { groupId -> actions.assignGroup(tab.id, groupId) },
                                onSuspend = { actions.suspendTab(tab.id) },
                                onSplit = {
                                    actions.setSplitTab(if (state.splitTabId == tab.id) null else tab.id)
                                    onDismiss()
                                },
                            )
                        }
                    }

                    grouped.forEach { (group, tabs) ->
                        item(key = "h-${group.id}") {
                            GroupHeader(
                                name = group.name,
                                count = tabs.size,
                                colorIndex = group.colorIndex,
                                palette = palette,
                                text = text,
                                onShare = { actions.shareGroup(group.id) },
                                onClose = { actions.closeGroup(group.id) },
                                onRename = { groupEditorFor = group.id },
                                onCycleColor = { actions.setGroupColor(group.id, (group.colorIndex + 1) % 6) },
                            )
                        }
                        if (groupEditorFor == group.id) {
                            item(key = "e-${group.id}") {
                                GroupNameField(
                                    initial = group.name,
                                    palette = palette,
                                    onSubmit = { name ->
                                        actions.renameGroup(group.id, name)
                                        groupEditorFor = null
                                    },
                                )
                            }
                        }
                        items(tabs, key = { it.id }) { tab ->
                            TabRow(
                                tab = tab,
                                active = tab.id == state.activeTabId,
                                isSplit = tab.id == state.splitTabId,
                                palette = palette,
                                text = text,
                                en = en,
                                groups = groups,
                                onSelect = {
                                    actions.selectTab(tab.id)
                                    onDismiss()
                                },
                                onClose = { actions.closeTab(tab.id) },
                                onPin = { actions.pinTab(tab.id) },
                                onGroup = { groupId -> actions.assignGroup(tab.id, groupId) },
                                onSuspend = { actions.suspendTab(tab.id) },
                                onSplit = {
                                    actions.setSplitTab(if (state.splitTabId == tab.id) null else tab.id)
                                    onDismiss()
                                },
                            )
                        }
                    }

                    if (ungrouped.isNotEmpty()) {
                        item { SectionLabel(text.otherTabs, ungrouped.size, palette) }
                        items(ungrouped, key = { it.id }) { tab ->
                            TabRow(
                                tab = tab,
                                active = tab.id == state.activeTabId,
                                isSplit = tab.id == state.splitTabId,
                                palette = palette,
                                text = text,
                                en = en,
                                groups = groups,
                                onSelect = {
                                    actions.selectTab(tab.id)
                                    onDismiss()
                                },
                                onClose = { actions.closeTab(tab.id) },
                                onPin = { actions.pinTab(tab.id) },
                                onGroup = { groupId -> actions.assignGroup(tab.id, groupId) },
                                onSuspend = { actions.suspendTab(tab.id) },
                                onSplit = {
                                    actions.setSplitTab(if (state.splitTabId == tab.id) null else tab.id)
                                    onDismiss()
                                },
                            )
                        }
                    }

                    if (visible.isEmpty()) {
                        item {
                            Text(
                                text = text.nothingFound,
                                color = palette.secondary,
                                fontFamily = Almarai,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
                            )
                        }
                    }
                }
            }

            /* footer actions */
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetAction(text.newTab, palette) {
                    actions.newTab()
                    onDismiss()
                }
                SheetAction(if (en) "Suspend bg" else "تجميد الخلفية", palette) {
                    actions.suspendBackgroundTabs()
                }
                SheetAction(if (en) "Close unpinned" else "إغلاق غير المثبّت", palette) {
                    actions.closeNonPinnedTabs()
                }
                SheetAction(text.copyLinks, palette) { actions.copyOpenLinks() }
                SheetAction(text.shareGroup, palette) {
                    state.groups.firstOrNull()?.let { actions.shareGroup(it.id) }
                }
                SheetAction(text.history, palette) { historyOpen = !historyOpen }
                if (state.closedCount > 0) {
                    SheetAction(text.reopenClosed, palette) { actions.reopenClosedTab() }
                }
                if (state.groups.isNotEmpty() || state.tabs.isNotEmpty()) {
                    SheetAction(text.newGroup, palette) { actions.createGroup(text.newGroup) }
                }
            }
        }
    }
}

/* --------------------------------- pieces --------------------------------- */

@Composable
private fun SearchField(
    value: String,
    placeholder: String,
    palette: WedjatColors,
    onChange: (String) -> Unit,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        ),
        cursorBrush = SolidColor(palette.lapiz),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {}),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.fill)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                    )
                } else {
                    Box(modifier = Modifier.weight(1f)) { inner() }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SectionLabel(label: String, count: Int, palette: WedjatColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = count.arabicDigits(),
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun GroupHeader(
    name: String,
    count: Int,
    colorIndex: Int,
    palette: WedjatColors,
    text: TabsText,
    onShare: () -> Unit,
    onClose: () -> Unit,
    onRename: () -> Unit,
    onCycleColor: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(groupColor(colorIndex, palette))
                .clickable(onClick = onCycleColor),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = name,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.arabicDigits(),
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text.rename,
            color = palette.lapiz,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.clickable(onClick = onRename).padding(4.dp),
        )
        Text(
            text = text.share,
            color = palette.lapiz,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.clickable(onClick = onShare).padding(4.dp),
        )
        Text(
            text = text.closeGroup,
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.clickable(onClick = onClose).padding(4.dp),
        )
    }
}

@Composable
private fun GroupNameField(initial: String, palette: WedjatColors, onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    BasicTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        textStyle = TextStyle(
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        ),
        cursorBrush = SolidColor(palette.lapiz),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit(text) }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 6.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.fill)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun TabRow(
    tab: BrowserTab,
    active: Boolean,
    isSplit: Boolean,
    palette: WedjatColors,
    text: TabsText,
    en: Boolean,
    groups: List<com.eid.wedjat.ui.model.TabGroupUi>,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onPin: () -> Unit,
    onGroup: (String?) -> Unit,
    onSuspend: () -> Unit,
    onSplit: () -> Unit,
) {
    var groupMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onSelect)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(if (active) palette.turquoise else Color.Transparent, CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title.ifBlank { hostOf(tab.url) },
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    if (tab.privateMode) append(if (en) "Private · " else "خاص · ")
                    if (isSplit) append(if (en) "Split · " else "مقسّم · ")
                    append(if (tab.live) hostOf(tab.url) else text.suspended)
                },
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!active && tab.live) {
            Text(
                text = if (en) "Sleep" else "تجميد",
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier.clickable(onClick = onSuspend).padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
        if (!active) {
            Text(
                text = if (isSplit) (if (en) "Unsplit" else "إلغاء") else (if (en) "Split" else "تقسيم"),
                color = if (isSplit) palette.turquoise else palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier.clickable(onClick = onSplit).padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
        Text(
            text = if (tab.pinned) text.unpin else text.pin,
            color = if (tab.pinned) palette.gold else palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            modifier = Modifier.clickable(onClick = onPin).padding(horizontal = 5.dp, vertical = 4.dp),
        )
        Box {
            Text(
                text = text.group,
                color = palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                modifier = Modifier.clickable { groupMenu = true }.padding(horizontal = 5.dp, vertical = 4.dp),
            )
            androidx.compose.material3.DropdownMenu(expanded = groupMenu, onDismissRequest = { groupMenu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(text.noGroup, fontFamily = Almarai) },
                    onClick = {
                        groupMenu = false
                        onGroup(null)
                    },
                )
                groups.forEach { group ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(group.name, fontFamily = Almarai) },
                        onClick = {
                            groupMenu = false
                            onGroup(group.id)
                        },
                    )
                }
            }
        }
        Box(
            modifier = Modifier.size(40.dp).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            CloseGlyph(palette.secondary, 14.dp)
        }
    }
}

@Composable
private fun SheetAction(label: String, palette: WedjatColors, onClick: () -> Unit) {
    Text(
        text = label,
        color = palette.ink,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

@Composable
private fun HistoryList(
    entries: List<HistoryUi>,
    palette: WedjatColors,
    text: TabsText,
    onOpen: (String) -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp)) {
            if (entries.isEmpty()) {
                item {
                    Text(
                        text = text.nothingFound,
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    )
                }
            }
            items(entries, key = { it.url + it.visitedAt }) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable { onOpen(entry.url) }
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title.ifBlank { hostOf(entry.url) },
                            color = palette.ink,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.url,
                            color = palette.secondary,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Normal,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(textDirection = TextDirection.Ltr),
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            SheetAction(text.clearHistory, palette, onClear)
        }
    }
}

/** Thin progress line for the page that is loading right now. */
@Composable
internal fun PageProgressBar(progress: Int, palette: WedjatColors, modifier: Modifier = Modifier) {
    val fraction = (progress.coerceIn(0, 100) / 100f)
    val alpha by animateFloatAsState(
        targetValue = if (progress in 1..99) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "progressAlpha",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .graphicsLayer { this.alpha = alpha },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(palette.lapiz),
        )
    }
}

/* --------------------------------- text ---------------------------------- */

private data class TabsText(
    val tabs: String,
    val history: String,
    val close: String,
    val searchTabs: String,
    val searchHistory: String,
    val pinned: String,
    val otherTabs: String,
    val newTab: String,
    val copyLinks: String,
    val shareGroup: String,
    val reopenClosed: String,
    val newGroup: String,
    val pin: String,
    val unpin: String,
    val group: String,
    val noGroup: String,
    val rename: String,
    val share: String,
    val closeGroup: String,
    val clearHistory: String,
    val suspended: String,
    val nothingFound: String,
) {
    companion object {
        private val ar = TabsText(
            tabs = "التبويبات",
            history = "السجل",
            close = "قفل",
            searchTabs = "دوّر في التبويبات المفتوحة",
            searchHistory = "دوّر في السجل",
            pinned = "مثبتة",
            otherTabs = "تبويبات تانية",
            newTab = "تبويب جديد",
            copyLinks = "انسخ اللينكات",
            shareGroup = "شارك المجموعة",
            reopenClosed = "رجّع المقفول",
            newGroup = "مجموعة جديدة",
            pin = "ثبّت",
            unpin = "شيل التثبيت",
            group = "مجموعة",
            noGroup = "من غير مجموعة",
            rename = "غيّر الاسم",
            share = "شارك",
            closeGroup = "اقفل المجموعة",
            clearHistory = "امسح السجل",
            suspended = "موقوف — هيتحمّل تاني",
            nothingFound = "مفيش حاجة مطابقة",
        )

        private val en = TabsText(
            tabs = "Tabs",
            history = "History",
            close = "Close",
            searchTabs = "Search open tabs",
            searchHistory = "Search history",
            pinned = "Pinned",
            otherTabs = "Other tabs",
            newTab = "New tab",
            copyLinks = "Copy links",
            shareGroup = "Share group",
            reopenClosed = "Reopen closed",
            newGroup = "New group",
            pin = "Pin",
            unpin = "Unpin",
            group = "Group",
            noGroup = "No group",
            rename = "Rename",
            share = "Share",
            closeGroup = "Close group",
            clearHistory = "Clear history",
            suspended = "Suspended — will reload",
            nothingFound = "Nothing matches",
        )

        fun of(lang: UiLang): TabsText = if (lang == UiLang.EN) en else ar
    }
}

/* -------------------------------- helpers -------------------------------- */

private fun BrowserTab.matches(query: String): Boolean {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return true
    return title.lowercase().contains(needle) || url.lowercase().contains(needle)
}

private fun HistoryUi.matches(query: String): Boolean {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return true
    return title.lowercase().contains(needle) || url.lowercase().contains(needle)
}
