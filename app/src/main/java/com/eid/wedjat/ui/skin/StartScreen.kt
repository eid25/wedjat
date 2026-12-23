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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.SolidColor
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
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits

/**
 * Clean Start Screen (#17) with customizable & reorderable shortcuts (#11),
 * search box + QR scanner (#14), private tab quick trigger (#35), and active profile badge (#34).
 */
@Composable
internal fun StartScreen(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
) {
    val en = state.lang == UiLang.EN
    val fs = state.featureSettings
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    val activeProfile = fs.profiles.firstOrNull { it.id == fs.activeProfileId } ?: fs.profiles.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (en) "Wedjat" else "وِدجات",
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                )
                activeProfile?.let { profile ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(groupColor(profile.colorIndex, palette)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (en) "Profile: ${profile.name}" else "الملف: ${profile.name}",
                            color = palette.secondary,
                            fontFamily = Almarai,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }
            if (state.activeTab != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.fill)
                        .clickable { actions.dismissStartScreen() },
                    contentAlignment = Alignment.Center,
                ) {
                    CloseGlyph(palette.ink, 14.dp)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Search box + QR + Private quick pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(palette.fill)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = if (en) "Search, URL, or !w / !yt…" else "ابحث أو اكتب رابط أو !w / !yt…",
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        textDirection = TextDirection.Content,
                    ),
                    cursorBrush = SolidColor(palette.lapiz),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (query.isNotBlank()) {
                            actions.navigate(query)
                            actions.dismissStartScreen()
                            query = ""
                        }
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "QR",
                color = palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.ground.copy(alpha = 0.6f))
                    .clickable { actions.openQrScanner() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StartActionPill(
                label = if (en) "Private Tab" else "تبويب خاص",
                palette = palette,
                modifier = Modifier.weight(1f),
            ) {
                actions.newPrivateTab(null)
                actions.dismissStartScreen()
            }
            StartActionPill(
                label = if (en) "Bookmarks" else "الإشارات",
                palette = palette,
                modifier = Modifier.weight(1f),
            ) { actions.openBookmarks() }
            StartActionPill(
                label = if (en) "History" else "السجل",
                palette = palette,
                modifier = Modifier.weight(1f),
            ) { actions.openHistoryScreen() }
        }

        Spacer(Modifier.height(20.dp))

        // Shortcuts header + Edit / Add controls (#11)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (en) "Shortcuts" else "اختصارات سريعة",
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (adding) (if (en) "Cancel" else "إلغاء") else (if (en) "+ Add" else "+ إضافة"),
                color = palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { adding = !adding }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Text(
                text = if (editing) (if (en) "Done" else "تم") else (if (en) "Edit" else "تعديل"),
                color = palette.gold,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { editing = !editing }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        if (adding) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.fill)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModalField(newTitle, if (en) "Title" else "الاسم", palette) { newTitle = it }
                ModalField(newUrl, "https://example.com", palette) { newUrl = it }
                StartActionPill(if (en) "Save shortcut" else "حفظ الاختصار", palette) {
                    if (newUrl.isNotBlank()) {
                        actions.addHomeShortcut(newTitle, newUrl)
                        newTitle = ""
                        newUrl = ""
                        adding = false
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 3-column grid of shortcuts
        val shortcuts = fs.homeShortcuts
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shortcuts.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(palette.fill)
                                .clickable {
                                    if (!editing) {
                                        actions.navigate(item.url)
                                        actions.dismissStartScreen()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.ground),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.title.take(1).uppercase(),
                                    color = palette.lapiz,
                                    fontFamily = Almarai,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.title,
                                color = palette.ink,
                                fontFamily = Almarai,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            if (editing) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "‹",
                                        color = palette.lapiz,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.clickable { actions.moveHomeShortcut(item.id, -1) }.padding(2.dp),
                                    )
                                    Text(
                                        text = "›",
                                        color = palette.lapiz,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.clickable { actions.moveHomeShortcut(item.id, 1) }.padding(2.dp),
                                    )
                                    Text(
                                        text = "×",
                                        color = palette.gold,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.clickable { actions.removeHomeShortcut(item.id) }.padding(2.dp),
                                    )
                                }
                            }
                        }
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Privacy summary pill
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.fill)
                .clickable { actions.openPrivacy() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (en) "Privacy shield active" else "درع الخصوصية شغّال",
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = if (en) {
                        "${state.blockedTotal} blocked requests · ${state.tabs.size} open tabs"
                    } else {
                        "${state.blockedTotal.arabicDigits()} طلب محجوب · ${state.tabs.size.arabicDigits()} تبويب مفتوح"
                    },
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 11.sp,
                )
            }
            if (fs.httpsOnly) {
                Text(
                    text = "HTTPS",
                    color = palette.turquoise,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                )
            }
        }

        // Space so the bottom floating capsule never covers shortcuts
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun StartActionPill(
    label: String,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
