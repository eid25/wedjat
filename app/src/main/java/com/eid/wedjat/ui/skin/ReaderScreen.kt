package com.eid.wedjat.ui.skin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.engine.Article
import com.eid.wedjat.engine.ReaderBlock
import com.eid.wedjat.engine.ReaderExtractor
import com.eid.wedjat.engine.ReaderTable
import com.eid.wedjat.engine.ReaderTheme
import com.eid.wedjat.engine.ReaderUi
import com.eid.wedjat.engine.SavedPage
import com.eid.wedjat.engine.SavedQuote
import com.eid.wedjat.ui.ReaderActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reader mode: the article the companion extension pulled out of the page,
 * rendered natively in the app's own type and spacing. Font size, sepia/dark,
 * wide tables, auto scroll, reading time, quotes, TTS and translation all live
 * on this one screen.
 */
@Composable
internal fun ReaderScreen(
    state: BrowserUiState,
    actions: ReaderActions,
    palette: WedjatColors,
) {
    val reader = state.reader
    val article = reader.shown
    val tones = ReaderTones.of(reader.theme)
    var panel by remember { mutableStateOf(ReaderPanel.NONE) }
    val listState = rememberLazyListState()

    LaunchedEffect(reader.autoScroll) {
        while (reader.autoScroll) {
            val before = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            listState.scrollBy(reader.scrollSpeed * 1.6f)
            delay(16)
            if ((listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset) == before) break
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(tones.ground)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            ReaderTopBar(reader, actions, tones, onPanel = { panel = it })

            when {
                reader.loading -> CenterNote("بستخرج المقال…", tones)
                article == null -> CenterNote(
                    reader.error ?: "مفيش مقال في الصفحة دي",
                    tones,
                )

                else -> {
                    val total = article.blocks.size
                    val progress = if (total == 0) 0f
                    else listState.firstVisibleItemIndex.toFloat() / total
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 22.dp, end = 22.dp, top = 8.dp, bottom = 96.dp,
                        ),
                    ) {
                        item { ReaderHeader(article, reader, tones) }
                        items(article.blocks) { block ->
                            BlockView(
                                block = block,
                                article = article,
                                reader = reader,
                                tones = tones,
                                onLongPress = { text ->
                                    actions.readerSaveQuote(text)
                                },
                            )
                        }
                        if (article.tables.isNotEmpty()) {
                            item { SectionNote("جداول من الصفحة", tones) }
                            items(article.tables) { table -> TableView(table, reader.wideTables, tones) }
                        }
                    }
                    ReaderFooter(reader, article, progress, actions, tones)
                }
            }
        }

        when (panel) {
            ReaderPanel.LIST -> ReaderSheet(tones, onClose = { panel = ReaderPanel.NONE }) {
                ReadingListBody(state.readingList, actions, tones, onClose = { panel = ReaderPanel.NONE })
            }

            ReaderPanel.QUOTES -> ReaderSheet(tones, onClose = { panel = ReaderPanel.NONE }) {
                QuotesBody(state.quotes, actions, tones)
            }

            ReaderPanel.SETTINGS -> ReaderSheet(tones, onClose = { panel = ReaderPanel.NONE }) {
                ReaderSettingsBody(reader, actions, tones)
            }

            ReaderPanel.NONE -> Unit
        }

        reader.message?.let { text ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 104.dp, start = 22.dp, end = 22.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(tones.ink)
                    .clickable { actions.readerClearMessage() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(text, color = tones.ground, fontFamily = Almarai, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private enum class ReaderPanel { NONE, LIST, QUOTES, SETTINGS }

/* ------------------------------- chrome ------------------------------- */

@Composable
private fun ReaderTopBar(
    reader: ReaderUi,
    actions: ReaderActions,
    tones: ReaderTones,
    onPanel: (ReaderPanel) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CircleTap(tones) { actions.closeReader() }
        Spacer(Modifier.weight(1f))
        GlyphChip("A-", tones) { actions.readerFontScale(reader.fontScale - 0.1f) }
        GlyphChip("A+", tones) { actions.readerFontScale(reader.fontScale + 0.1f) }
        GlyphChip(if (reader.theme == ReaderTheme.SEPIA) "سيبيا" else if (reader.theme == ReaderTheme.DARK) "ليلي" else "ورق", tones) {
            actions.readerCycleTheme()
        }
        GlyphChip(if (reader.speaking) "إيقاف" else "صوت", tones) {
            if (reader.speaking) actions.readerStopSpeaking() else actions.readerSpeak()
        }
        GlyphChip("⋮", tones) { onPanel(ReaderPanel.SETTINGS) }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlyphChip(
            if (reader.translating) "إلغاء" else if (reader.translated != null) "الأصل" else "ترجمة",
            tones,
        ) {
            when {
                reader.translating -> actions.readerCancelTranslation()
                reader.translated != null -> actions.readerClearTranslation()
                else -> actions.readerTranslate()
            }
        }
        GlyphChip("قائمة القراءة", tones) { onPanel(ReaderPanel.LIST) }
        GlyphChip("اقتباسات", tones) { onPanel(ReaderPanel.QUOTES) }
        GlyphChip(if (reader.savedInList) "محفوظة" else "احفظ", tones) { actions.readerSavePage() }
    }
    reader.translationNote?.let { note ->
        Text(
            text = note,
            color = tones.muted,
            fontFamily = Almarai,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CircleTap(tones: ReaderTones, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(tones.fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CloseGlyph(tones.ink, 14.dp)
    }
}

@Composable
private fun GlyphChip(label: String, tones: ReaderTones, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(tones.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = tones.ink, fontFamily = Almarai, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
    }
}

@Composable
private fun ReaderHeader(article: Article, reader: ReaderUi, tones: ReaderTones) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp)) {
        Text(
            text = article.title,
            color = tones.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (24 * reader.fontScale).sp,
            textAlign = TextAlign.Start,
            style = androidx.compose.ui.text.TextStyle(textDirection = if (article.isRtl) TextDirection.Rtl else TextDirection.Ltr),
        )
        Spacer(Modifier.height(8.dp))
        val meta = buildString {
            if (article.siteName.isNotBlank()) append(article.siteName)
            if (article.byline.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(article.byline)
            }
            if (isNotEmpty()) append(" · ")
            append(article.minutes.arabicDigits())
            append(" دقيقة قراءة")
        }
        Text(meta, color = tones.muted, fontFamily = Almarai, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(tones.fill))
    }
}

@Composable
private fun BlockView(
    block: ReaderBlock,
    article: Article,
    reader: ReaderUi,
    tones: ReaderTones,
    onLongPress: (String) -> Unit,
) {
    val scale = reader.fontScale
    val rtl = article.isRtl
    val direction = if (rtl) TextDirection.Rtl else TextDirection.Ltr
    val base = Modifier
        .fillMaxWidth()
        .pointerInput(block.text) {
            detectTapGestures(onLongPress = { if (block.text.isNotBlank()) onLongPress(block.text) })
        }

    when {
        block.isImage -> {
            val bitmap = rememberRemoteBitmap(block.src.orEmpty())
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = block.alt,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)),
                    )
                }
                if (block.alt.isNotBlank()) {
                    Text(
                        block.alt,
                        color = tones.muted,
                        fontFamily = Almarai,
                        fontSize = (10.5f * scale).sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        block.isHeading -> Text(
            text = block.text,
            color = tones.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = ((if (block.type == "h1") 22f else 18f) * scale).sp,
            style = androidx.compose.ui.text.TextStyle(textDirection = direction),
            modifier = base.padding(top = 18.dp, bottom = 6.dp),
        )

        block.type == "quote" -> Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Box(modifier = Modifier.width(3.dp).heightIn(min = 20.dp).background(tones.accent))
            Text(
                text = block.text,
                color = tones.muted,
                fontFamily = Almarai,
                fontWeight = FontWeight.Normal,
                fontSize = (15f * scale).sp,
                style = androidx.compose.ui.text.TextStyle(textDirection = direction),
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        block.type == "pre" -> Text(
            text = block.text,
            color = tones.ink,
            fontFamily = Almarai,
            fontSize = (11f * scale).sp,
            style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr),
            modifier = base
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tones.fill)
                .padding(12.dp),
        )

        block.isList -> Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            // A numbered item shows its number, in the reader's own digits; an
            // unnumbered one shows a bullet. The fixed width keeps the text edges
            // aligned when the numbers grow past 9.
            val marker = if (block.ordered && block.number > 0) {
                val number = if (rtl) block.number.arabicDigits() else block.number.toString()
                "$number."
            } else {
                "•"
            }
            Text(
                text = marker,
                color = tones.accent,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (15f * scale).sp,
                modifier = Modifier.width(26.dp),
            )
            Text(
                text = block.text,
                color = tones.ink,
                fontFamily = Almarai,
                fontSize = (15.5f * scale).sp,
                lineHeight = (25f * scale).sp,
                style = androidx.compose.ui.text.TextStyle(textDirection = direction),
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        block.type == "caption" -> Text(
            text = block.text,
            color = tones.muted,
            fontFamily = Almarai,
            fontSize = (11f * scale).sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        block.type == "hr" -> Box(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp).height(1.dp).background(tones.fill))

        else -> Text(
            text = block.text,
            color = tones.ink,
            fontFamily = Almarai,
            fontSize = (16f * scale).sp,
            lineHeight = (27f * scale).sp,
            style = androidx.compose.ui.text.TextStyle(textDirection = direction),
            modifier = base.padding(vertical = 7.dp),
        )
    }
}

@Composable
private fun TableView(table: ReaderTable, wide: Boolean, tones: ReaderTones) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        if (table.caption.isNotBlank()) {
            Text(table.caption, color = tones.muted, fontFamily = Almarai, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (wide) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .clip(RoundedCornerShape(12.dp))
                .background(tones.fill)
                .padding(10.dp),
        ) {
            Column {
                table.rows.forEachIndexed { index, row ->
                    Row {
                        row.forEach { cell ->
                            Text(
                                text = cell,
                                color = if (index == 0) tones.ink else tones.muted,
                                fontFamily = Almarai,
                                fontWeight = if (index == 0) FontWeight.ExtraBold else FontWeight.Normal,
                                fontSize = 11.5.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(if (wide) 150.dp else 110.dp)
                                    .padding(end = 8.dp, bottom = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        if (!wide) {
            Text(
                "الجداول مقطوعة — فعّل «جداول واسعة» من الإعدادات",
                color = tones.muted,
                fontFamily = Almarai,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun ReaderFooter(
    reader: ReaderUi,
    article: Article,
    progress: Float,
    actions: ReaderActions,
    tones: ReaderTones,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "باقي ${ReaderExtractor.minutesLeft(article.words, progress, article.lang).arabicDigits()} دقيقة",
            color = tones.muted,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
        Spacer(Modifier.weight(1f))
        GlyphChip(if (reader.autoScroll) "تمرير شغّال" else "تمرير تلقائي", tones) {
            actions.readerToggleAutoScroll()
        }
        GlyphChip(if (reader.wideTables) "جداول واسعة" else "جداول", tones) {
            actions.readerToggleWideTables()
        }
    }
}

@Composable
private fun ReaderSheet(tones: ReaderTones, onClose: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(onClick = onClose),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(tones.ground)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(tones.fill).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { CloseGlyph(tones.ink, 12.dp) }
            }
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp)) { content() }
        }
    }
}

@Composable
private fun ReadingListBody(
    pages: List<SavedPage>,
    actions: ReaderActions,
    tones: ReaderTones,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val categories = remember(pages) {
        (listOf(SavedPage.DEFAULT_CATEGORY, "عمل", "دراسة", "تقنية") + pages.map { it.category }).distinct()
    }
    val filtered = remember(pages, query, selectedCategory) {
        val q = query.trim()
        pages.filter { p ->
            (selectedCategory == null || p.category == selectedCategory) &&
                (q.isEmpty() || p.title.contains(q, true) || p.url.contains(q, true) || p.category.contains(q, true))
        }
    }
    Column {
        Text("قائمة القراءة", color = tones.ink, fontFamily = Almarai, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(tones.fill)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text("بحث في قائمة القراءة…", color = tones.muted, fontFamily = Almarai, fontSize = 11.5.sp)
            }
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = tones.ink, fontFamily = Almarai, fontSize = 12.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GlyphChip(if (selectedCategory == null) "• الكل" else "الكل", tones) { selectedCategory = null }
            categories.forEach { cat ->
                GlyphChip(if (selectedCategory == cat) "• $cat" else cat, tones) {
                    selectedCategory = if (selectedCategory == cat) null else cat
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (pages.isEmpty()) {
            Text("لسه مفيش صفحات محفوظة", color = tones.muted, fontFamily = Almarai, fontSize = 12.sp)
            return@Column
        }
        LazyColumn {
            items(filtered) { page ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).clickable {
                        actions.readerOpenPage(page.url)
                        actions.readerMarkRead(page.url, true)
                        onClose()
                    }) {
                        Text(
                            page.title,
                            color = tones.ink,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${hostOf(page.url)} · ${page.category}" + if (page.read) " · مقروءة" else "",
                            color = tones.muted,
                            fontFamily = Almarai,
                            fontSize = 10.5.sp,
                        )
                    }
                    GlyphChip(page.category, tones) {
                        val idx = categories.indexOf(page.category)
                        val next = categories[(idx + 1) % categories.size]
                        actions.readerSetPageCategory(page.url, next)
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier.size(32.dp).clickable { actions.readerRemovePage(page.url) },
                        contentAlignment = Alignment.Center,
                    ) { CloseGlyph(tones.muted, 11.dp) }
                }
            }
        }
    }
}

@Composable
private fun QuotesBody(quotes: List<SavedQuote>, actions: ReaderActions, tones: ReaderTones) {
    Column {
        Text("الاقتباسات", color = tones.ink, fontFamily = Almarai, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Spacer(Modifier.height(10.dp))
        if (quotes.isEmpty()) {
            Text(
                "لسه مفيش اقتباسات — حدّد نص في الصفحة واحفظه، أو اضغط مطوّل على فقرة في القارئ",
                color = tones.muted,
                fontFamily = Almarai,
                fontSize = 12.sp,
            )
            return@Column
        }
        LazyColumn {
            items(quotes) { quote ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                    Text(quote.text, color = tones.ink, fontFamily = Almarai, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            hostOf(quote.url),
                            color = tones.muted,
                            fontFamily = Almarai,
                            fontSize = 10.5.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier.size(28.dp).clickable { actions.readerRemoveQuote(quote.addedAt) },
                            contentAlignment = Alignment.Center,
                        ) { CloseGlyph(tones.muted, 10.dp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderSettingsBody(reader: ReaderUi, actions: ReaderActions, tones: ReaderTones) {
    Column {
        Text("إعدادات القراءة", color = tones.ink, fontFamily = Almarai, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Spacer(Modifier.height(8.dp))
        ToggleRow("ليلي قسري لكل المواقع", reader.forceDark, tones) { actions.readerSetForceDark(it) }
        ToggleRow("سيبيا لكل المواقع", reader.sepia, tones) { actions.readerSetSepia(it) }
        ToggleRow("بدون تشتيت (يخفي الهيدر والفوتر والإعلانات)", reader.distractionFree, tones) {
            actions.readerSetDistractionFree(it)
        }
        ToggleRow("تمرير تلقائي للصفحة", reader.pageAutoScroll, tones) { actions.togglePageAutoScroll() }
        Spacer(Modifier.height(8.dp))
        Text(
            "حجم النص في المواقع: ${reader.textScale.arabicDigits()}%",
            color = tones.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            GlyphChip("أصغر", tones) { actions.readerSetTextScale(reader.textScale - 10) }
            GlyphChip("أكبر", tones) { actions.readerSetTextScale(reader.textScale + 10) }
            GlyphChip("صوت الجهاز", tones) { actions.readerOpenTtsSettings() }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "سرعة التمرير في القارئ",
            color = tones.muted,
            fontFamily = Almarai,
            fontSize = 11.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            listOf(1, 2, 4, 6).forEach { speed ->
                GlyphChip(if (reader.scrollSpeed == speed) "• $speed" else "$speed", tones) {
                    actions.readerSetScrollSpeed(speed)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, tones: ReaderTones, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = tones.ink, fontFamily = Almarai, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (checked) tones.accent else tones.fill)
                .clickable { onChange(!checked) },
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) tones.ground else tones.muted),
            )
        }
    }
}

@Composable
private fun CenterNote(text: String, tones: ReaderTones) {
    Box(modifier = Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) {
        Text(text, color = tones.muted, fontFamily = Almarai, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SectionNote(text: String, tones: ReaderTones) {
    Text(
        text,
        color = tones.muted,
        fontFamily = Almarai,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

/* ------------------------------- colours ------------------------------- */

internal data class ReaderTones(
    val ground: Color,
    val ink: Color,
    val muted: Color,
    val fill: Color,
    val accent: Color,
) {
    companion object {
        fun of(theme: ReaderTheme): ReaderTones = when (theme) {
            ReaderTheme.PAPER -> ReaderTones(
                ground = Color(0xFFF6F3EC),
                ink = Color(0xFF0E1116),
                muted = Color(0xFF727A86),
                fill = Color(0x14181A20),
                accent = Color(0xFF2B3FD6),
            )

            ReaderTheme.SEPIA -> ReaderTones(
                ground = Color(0xFFF4ECD8),
                ink = Color(0xFF3B3226),
                muted = Color(0xFF8A7A5E),
                fill = Color(0x1A3B3226),
                accent = Color(0xFF8A5A1B),
            )

            ReaderTheme.DARK -> ReaderTones(
                ground = Color(0xFF07080B),
                ink = Color(0xFFF2F5F9),
                muted = Color(0xFF8790A0),
                fill = Color(0x1FFFFFFF),
                accent = Color(0xFFFFC24B),
            )
        }
    }
}

/* ---------------------------- remote images ---------------------------- */

private val imageCache = LruCache<String, Bitmap>(24)

@Composable
internal fun rememberRemoteBitmap(url: String): Bitmap? {
    val bitmap by produceState<Bitmap?>(initialValue = imageCache.get(url), key1 = url) {
        if (url.isBlank()) {
            value = null
            return@produceState
        }
        val cached = imageCache.get(url)
        if (cached != null) {
            value = cached
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Wedjat")
                }
                try {
                    val bytes = connection.inputStream.use { it.readBytes() }
                    val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
        value?.let { imageCache.put(url, it) }
    }
    return bitmap
}
