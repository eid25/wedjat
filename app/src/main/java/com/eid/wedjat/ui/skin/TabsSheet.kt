package com.eid.wedjat.ui.skin

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.eid.wedjat.ui.a11y.a11yTap
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.LocalA11yStrings
import com.eid.wedjat.ui.a11y.a11yScrim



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
    var query by remember { mutableStateOf("") }
    var historyOpen by remember(historyStart) { mutableStateOf(historyStart) }
    var groupEditorFor by remember { mutableStateOf<String?>(null) }

    val scrim by animateFloatAsState(
        targetValue = 0.32f,
        animationSpec = tween(durationMillis = 180),
        label = "scrim",
    )

    val visible = state.tabs.filter { it.matches(query) }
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
                .a11yScrim(onDismiss),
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
                    fontSize = 22.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = (if (historyOpen) state.history.size else state.tabs.size).arabicDigits(),
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = text.close,
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.a11yTap {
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
                                palette = palette,
                                text = text,
                                groups = groups,
                                onSelect = {
                                    actions.selectTab(tab.id)
                                    onDismiss()
                                },
                                onClose = { actions.closeTab(tab.id) },
                                onPin = { actions.pinTab(tab.id) },
                                onGroup = { groupId -> actions.assignGroup(tab.id, groupId) },
                            )
                        }
                    }

                    grouped.forEach { (group, tabs) ->
                        item(key = "h-${group.id}") {
                            GroupHeader(
                                name = group.name,
                                count = tabs.size,
                                palette = palette,
                                text = text,
                                onShare = { actions.shareGroup(group.id) },
                                onClose = { actions.closeGroup(group.id) },
                                onRename = { groupEditorFor = group.id },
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
                                palette = palette,
                                text = text,
                                groups = groups,
                                onSelect = {
                                    actions.selectTab(tab.id)
                                    onDismiss()
                                },
                                onClose = { actions.closeTab(tab.id) },
                                onPin = { actions.pinTab(tab.id) },
                                onGroup = { groupId -> actions.assignGroup(tab.id, groupId) },
                            )
                        }
                    }

                    if (ungrouped.isNotEmpty()) {
                        item { SectionLabel(text.otherTabs, ungrouped.size, palette) }
                        items(ungrouped, key = { it.id }) { tab ->
                            TabRow(
                                tab = tab,
                                active = tab.id == state.activeTabId,
                                palette = palette,
                                text = text,
                                groups = groups,
                                onSelect = {
                                    actions.selectTab(tab.id)
                                    onDismiss()
                                },
                                onClose = { actions.closeTab(tab.id) },
                                onPin = { actions.pinTab(tab.id) },
                                onGroup = { groupId -> actions.assignGroup(tab.id, groupId) },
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
                                fontSize = 14.sp,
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
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetAction(text.newTab, palette) {
                    actions.newTab()
                    onDismiss()
                }
                SheetAction(text.copyLinks, palette) { actions.copyOpenLinks() }
                SheetAction(text.shareGroup, palette) {
                    state.groups.firstOrNull()?.let { actions.shareGroup(it.id) }
                }
                SheetAction(text.history, palette) { historyOpen = !historyOpen }
                if (state.closedCount > 0) {
                    SheetAction(text.reopenClosed, palette) { actions.reopenClosedTab() }
                }
                Spacer(Modifier.weight(1f))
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
            fontSize = 14.sp,
        ),
        cursorBrush = SolidColor(palette.lapiz),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {}),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp)
                    .heightIn(min = 42.dp)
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
                        fontSize = 13.5.sp,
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
            fontSize = 12.sp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = count.arabicDigits(),
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun GroupHeader(
    name: String,
    count: Int,
    palette: WedjatColors,
    text: TabsText,
    onShare: () -> Unit,
    onClose: () -> Unit,
    onRename: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(palette.lapiz, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = name,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.arabicDigits(),
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text.rename,
            color = palette.lapiz,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .a11yTap(onClick = onRename, label = LocalA11yStrings.current.get(A11yKey.RENAME_GROUP))
                .padding(4.dp),
        )
        Text(
            text = text.share,
            color = palette.lapiz,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .a11yTap(onClick = onShare, label = LocalA11yStrings.current.get(A11yKey.SHARE_GROUP))
                .padding(4.dp),
        )
        Text(
            text = text.closeGroup,
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .a11yTap(onClick = onClose, label = LocalA11yStrings.current.get(A11yKey.CLOSE_GROUP))
                .padding(4.dp),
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
            fontSize = 14.sp,
        ),
        cursorBrush = SolidColor(palette.lapiz),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit(text) }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 6.dp)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.fill)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun TabRow(
    tab: BrowserTab,
    active: Boolean,
    palette: WedjatColors,
    text: TabsText,
    groups: List<com.eid.wedjat.ui.model.TabGroupUi>,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onPin: () -> Unit,
    onGroup: (String?) -> Unit,
) {
    var groupMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .a11yTap(
                onClick = onSelect,
                label = LocalA11yStrings.current.get(A11yKey.SELECT_TAB, tab.title.ifBlank { hostOf(tab.url) }),
            )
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
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (tab.live) hostOf(tab.url) else text.suspended,
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (tab.pinned) text.unpin else text.pin,
            color = if (tab.pinned) palette.gold else palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .a11yTap(
                    onClick = onPin,
                    label = LocalA11yStrings.current.get(
                        if (tab.pinned) A11yKey.UNPIN_TAB else A11yKey.PIN_TAB,
                        tab.title.ifBlank { hostOf(tab.url) },
                    ),
                )
                .padding(horizontal = 5.dp, vertical = 4.dp),
        )
        Box {
            Text(
                text = text.group,
                color = palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .a11yTap(
                        label = LocalA11yStrings.current.get(
                            A11yKey.TAB_GROUP,
                            tab.title.ifBlank { hostOf(tab.url) },
                        ),
                    ) { groupMenu = true }
                    .padding(horizontal = 5.dp, vertical = 4.dp),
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
            modifier = Modifier
                .size(40.dp)
                .a11yTap(
                    onClick = onClose,
                    label = LocalA11yStrings.current.get(A11yKey.CLOSE_TAB, tab.title.ifBlank { hostOf(tab.url) }),
                ),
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
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.fill)
            .a11yTap(onClick = onClick)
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
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    )
                }
            }
            items(entries, key = { it.url + it.visitedAt }) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .a11yTap { onOpen(entry.url) }
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title.ifBlank { hostOf(entry.url) },
                            color = palette.ink,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.url,
                            color = palette.secondary,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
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
