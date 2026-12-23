package com.eid.wedjat.ui.skin

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.SuggestionKind
import com.eid.wedjat.ui.SearchActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai

/**
 * Quick search from the capsule: the field, suggestions as you type, the search
 * history, the engine row (built-in and custom) and the voice and image entries.
 */
@Composable
internal fun SearchOverlay(
    state: BrowserUiState,
    actions: SearchActions,
    palette: WedjatColors,
    onQr: () -> Unit = {},
) {
    val search = state.search
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var adding by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable { actions.closeSearch() },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(14.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.glassStrong)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(palette.fill)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (search.query.isEmpty()) {
                        Text("ابحث أو اكتب عنوان", color = palette.secondary, fontFamily = Almarai, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = search.query,
                        onValueChange = { actions.searchQuery(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.ink,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textDirection = TextDirection.Content,
                        ),
                        cursorBrush = SolidColor(palette.lapiz),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { actions.searchSubmit(search.query) }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                Spacer(Modifier.width(8.dp))
                RoundAction("صورة", palette) { actions.openImageSearch() }
                Spacer(Modifier.width(6.dp))
                RoundAction("صوت", palette) { actions.startVoiceSearch() }
                Spacer(Modifier.width(6.dp))
                RoundAction("QR", palette) { onQr() }
            }

            if (adding) {
                AddEngineRow(palette) { name, template ->
                    actions.searchAddEngine(name, template)
                    adding = false
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    search.engines.forEach { engine ->
                        EngineChip(
                            label = engine.name,
                            selected = engine.id == search.selectedEngineId,
                            palette = palette,
                        ) { actions.searchSelectEngine(engine.id) }
                    }
                    EngineChip(label = "+ مخصص", selected = false, palette = palette) { adding = true }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.featureSettings.searchShortcuts.forEach { sc ->
                        EngineChip(
                            label = "!${sc.key} ${sc.label}",
                            selected = search.query.startsWith("!${sc.key} ", ignoreCase = true),
                            palette = palette,
                        ) {
                            val rest = search.query.substringAfter(" ", missingDelimiterValue = search.query).trim()
                            actions.searchQuery("!${sc.key} $rest".trimEnd() + " ")
                        }
                    }
                }
            }

            if (search.suggestions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                    items(search.suggestions, key = { "${it.kind.name}:${it.text}" }) { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { actions.searchPick(suggestion) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (suggestion.kind) {
                                            SuggestionKind.BOOKMARK -> palette.gold
                                            SuggestionKind.HISTORY -> palette.turquoise
                                            SuggestionKind.URL -> palette.ink
                                            SuggestionKind.SEARCH -> palette.lapiz
                                        },
                                    ),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = suggestion.text,
                                    color = palette.ink,
                                    fontFamily = Almarai,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (suggestion.kind == SuggestionKind.BOOKMARK || suggestion.kind == SuggestionKind.HISTORY) {
                                    Text(
                                        text = hostOf(suggestion.url),
                                        color = palette.secondary,
                                        fontFamily = Almarai,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(textDirection = TextDirection.Ltr),
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (search.history.isNotEmpty() && search.query.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "بحث سابق",
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "امسح",
                        color = palette.lapiz,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier.clickable { actions.searchClearHistory() },
                    )
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                    items(search.history) { query ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { actions.searchUseSuggestion(query) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                query,
                                color = palette.ink,
                                fontFamily = Almarai,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier.size(28.dp).clickable { actions.searchRemoveHistory(query) },
                                contentAlignment = Alignment.Center,
                            ) { CloseGlyph(palette.secondary, 10.dp) }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "اقتراحات من المحرك (بتبعت اللي بتكتبه للمحرك)",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (search.suggestionsEnabled) palette.turquoise else palette.fill)
                        .clickable { actions.searchSuggestionsEnabled(!search.suggestionsEnabled) },
                    contentAlignment = if (search.suggestionsEnabled) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (search.suggestionsEnabled) palette.ground else palette.secondary),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "اقتراحات محلية من السجل والمفضلة فقط",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (search.localSuggestionsEnabled) palette.turquoise else palette.fill)
                        .clickable { actions.searchLocalSuggestionsEnabled(!search.localSuggestionsEnabled) },
                    contentAlignment = if (search.localSuggestionsEnabled) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (search.localSuggestionsEnabled) palette.ground else palette.secondary),
                    )
                }
            }

            search.message?.let { text ->
                Text(
                    text,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.fill)
                        .clickable { actions.searchClearMessage() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun RoundAction(label: String, palette: WedjatColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = palette.ink, fontFamily = Almarai, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
    }
}

@Composable
private fun EngineChip(label: String, selected: Boolean, palette: WedjatColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) palette.ink else palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) palette.ground else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun AddEngineRow(palette: WedjatColors, onAdd: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var template by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Field(value = name, hint = "اسم المحرك", palette = palette) { name = it }
        Spacer(Modifier.height(6.dp))
        Field(value = template, hint = "https://example.com/search?q=%s", palette = palette) { template = it }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundAction("أضف", palette) { onAdd(name, template) }
            Text(
                "%s مكان كلمة البحث",
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

@Composable
private fun Field(value: String, hint: String, palette: WedjatColors, onChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.fill)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(hint, color = palette.secondary, fontFamily = Almarai, fontSize = 11.5.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(
                color = palette.ink,
                fontFamily = Almarai,
                fontSize = 12.sp,
                textDirection = TextDirection.Ltr,
            ),
            cursorBrush = SolidColor(palette.lapiz),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/* ------------------------------ find bar ------------------------------ */

@Composable
internal fun FindBar(state: BrowserUiState, actions: SearchActions, palette: WedjatColors) {
    val find = state.search
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.glassStrong)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(palette.fill)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (find.findQuery.isEmpty()) {
                Text("دوّر في الصفحة", color = palette.secondary, fontFamily = Almarai, fontSize = 12.sp)
            }
            BasicTextField(
                value = find.findQuery,
                onValueChange = { actions.findQuery(it) },
                singleLine = true,
                textStyle = TextStyle(color = palette.ink, fontFamily = Almarai, fontSize = 12.5.sp),
                cursorBrush = SolidColor(palette.lapiz),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { actions.findNext() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        Text(
            find.findResult,
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 10.5.sp,
            maxLines = 1,
        )
        Text("▲", color = palette.ink, fontFamily = Almarai, fontSize = 11.sp, modifier = Modifier.clickable { actions.findPrevious() })
        Text("▼", color = palette.ink, fontFamily = Almarai, fontSize = 11.sp, modifier = Modifier.clickable { actions.findNext() })
        Box(modifier = Modifier.size(30.dp).clickable { actions.closeFind() }, contentAlignment = Alignment.Center) {
            CloseGlyph(palette.secondary, 11.dp)
        }
    }
}

/* --------------------------- image search --------------------------- */

@Composable
internal fun ImageSearchSheet(state: BrowserUiState, actions: SearchActions, palette: WedjatColors) {
    val search = state.search
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable { actions.closeImageSearch() },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(palette.glassStrong)
                .padding(18.dp),
        ) {
            Text(
                "بحث بصورة من الصفحة",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp,
            )
            Text(
                "اختار صورة من الصفحة الحالية وابحث عنها بالمحرك المختار",
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            if (search.imagesLoading) {
                Text("بجمع صور الصفحة…", color = palette.secondary, fontFamily = Almarai, fontSize = 12.sp)
            } else if (search.images.isEmpty()) {
                Text("مفيش صور في الصفحة دي", color = palette.secondary, fontFamily = Almarai, fontSize = 12.sp)
            } else {
                LazyColumn {
                    items(search.images) { image ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val bitmap = rememberRemoteBitmap(image.src)
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.fill),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = image.alt,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                image.alt.ifBlank { hostOf(image.src) },
                                color = palette.ink,
                                fontFamily = Almarai,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            RoundAction("ابحث", palette) { actions.reverseSearchImage(image.src) }
                        }
                    }
                }
            }
        }
    }
}
