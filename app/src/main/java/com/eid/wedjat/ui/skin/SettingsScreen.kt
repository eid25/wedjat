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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.SearchEngine
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.library.BackgroundPreset
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.ExtensionUi
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits

/**
 * Settings in the same visual language as the browser: same ground, same glass
 * pills, Almarai, no dividers, no Android stock widgets.
 */
@Composable
internal fun SettingsScreen(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    onOpenModal: (FeatureModal) -> Unit = {},
) {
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
                    .clickable { actions.closeSettings() },
                contentAlignment = Alignment.Center,
            ) {
                BackGlyph(palette.ink, 20.dp)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = "الإعدادات",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            SectionLabel("اللغة / Language", palette)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LanguageChip("عربي", state.lang == UiLang.AR, palette) {
                    actions.setLanguage(UiLang.AR)
                }
                LanguageChip("English", state.lang == UiLang.EN, palette) {
                    actions.setLanguage(UiLang.EN)
                }
            }
            Spacer(Modifier.height(12.dp))

            SectionLabel("الخصوصية والحجب", palette)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { actions.openPrivacy() }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "الخصوصية والحجب",
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = "قائمة بيضاء، إيقاف مؤقت، تقرير أسبوعي",
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 11.sp,
                    )
                }
                Text(
                    text = "‹",
                    color = palette.lapiz,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                )
            }

            SectionLabel("البحث", palette)
            EnginePicker(state, actions, palette)

            SectionLabel("الحجب", palette)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (state.blockingEnabled) "الحجب شغّال" else "الحجب مقفول",
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = "uBlock Origin — ${state.blockedTotal.arabicDigits()} طلب محجوب",
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 11.sp,
                    )
                }
                PillSwitch(state.blockingEnabled, palette) { actions.setBlocking(it) }
            }

            ToggleRow(
                title = "مسح الكوكيز عند قفل التطبيق",
                subtitle = "لو فعّلته، هيتسجّل خروجك من كل المواقع كل مرة تقفل التطبيق",
                checked = state.clearOnClose,
                palette = palette,
            ) { actions.setClearOnClose(it) }
            ToggleRow(
                title = "حجب السكربتات",
                subtitle = "بيطبق على التبويبات الجديدة",
                checked = state.blockScripts,
                palette = palette,
            ) { actions.setBlockScripts(it) }
            ToggleRow(
                title = "وضع ليلي قسري",
                subtitle = "بيطبق بعد إعادة فتح التطبيق",
                checked = state.forceDark,
                palette = palette,
            ) { actions.setForceDark(it) }

            SectionLabel("الإشعارات", palette)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "إشعارات التنزيل والمواقع",
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = if (state.notificationsAllowed) "مفعّلة" else "مقفولة — محتاجة إذن",
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 11.sp,
                    )
                }
                if (!state.notificationsAllowed) {
                    SmallButton("تفعيل", palette) { actions.requestNotifications() }
                }
            }

            SectionLabel("الإضافات", palette)
            state.extensions.forEach { ext ->
                ExtensionRow(ext, state.busy, actions, palette)
            }
            if (state.extensions.isEmpty()) {
                Text(
                    text = "لسه مفيش إضافات مركّبة",
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            InstallExtensionRow(state.busy, actions, palette)

            state.message?.let { text ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.fill)
                        .clickable { actions.clearMessage() }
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

            BatchOneSettingsSection(state = state, actions = actions, palette = palette)
            FiftyFeaturesSettingsSection(
                state = state,
                actions = actions,
                palette = palette,
                onOpenModal = onOpenModal,
            )

            SectionLabel("النسخة الاحتياطية", palette)
            BackupPanel(palette)

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun FiftyFeaturesSettingsSection(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    onOpenModal: (FeatureModal) -> Unit,
) {
    val en = state.lang == UiLang.EN
    val fs = state.featureSettings
    var addingShortcut by remember { mutableStateOf(false) }
    var scKey by remember { mutableStateOf("") }
    var scLabel by remember { mutableStateOf("") }
    var scTemplate by remember { mutableStateOf("") }

    SectionLabel(if (en) "Appearance & Toolbar" else "المظهر وشريط الأدوات", palette)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BackgroundPreset.entries.forEach { preset ->
            val selected = fs.backgroundPreset == preset.id
            ModalPill(
                label = if (en) preset.labelEn else preset.labelAr,
                palette = palette,
                accent = selected,
            ) { actions.setBackgroundPreset(preset.id) }
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModalPill(if (en) "Customize Toolbar" else "تخصيص شريط الأدوات", palette, false) {
            onOpenModal(FeatureModal.TOOLBAR)
        }
        ModalPill(if (en) "Start Screen" else "صفحة البداية", palette, false) {
            actions.closeSettings()
            actions.openStartScreen()
        }
    }

    ToggleRow(
        title = if (en) "Vertical tabs rail" else "شريط التبويبات الرأسي",
        subtitle = if (en) "Side rail for quick switching on wide screens" else "شريط جانبي للتبديل السريع بين التبويبات",
        checked = fs.verticalTabs,
        palette = palette,
    ) { actions.setVerticalTabs(it) }

    SectionLabel(if (en) "Advanced Privacy & Security" else "الخصوصية والأمان المتقدم", palette)
    ToggleRow(
        title = if (en) "HTTPS-Only Mode" else "وضع HTTPS-Only",
        subtitle = if (en) "Upgrade HTTP to HTTPS and warn on insecure sites" else "يرقّي الروابط لـ HTTPS ويحذّر قبل أي موقع غير مشفّر",
        checked = fs.httpsOnly,
        palette = palette,
    ) { actions.setHttpsOnly(it) }

    if (fs.httpsExceptions.isNotEmpty()) {
        fs.httpsExceptions.sorted().forEach { host ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(host, color = palette.secondary, fontFamily = Almarai, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    text = if (en) "Remove" else "إزالة",
                    color = palette.lapiz,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    modifier = Modifier.clickable { actions.removeHttpsException(host) }.padding(4.dp),
                )
            }
        }
    }

    ToggleRow(
        title = if (en) "Lock Private Tabs" else "قفل التبويبات الخاصة بالبصمة",
        subtitle = if (en) "Require device authentication before opening private tabs" else "يطلب بصمة أو رمز الجهاز عند الدخول للتبويبات الخاصة",
        checked = fs.privateLockEnabled,
        palette = palette,
    ) { actions.setPrivateLockEnabled(it) }

    ToggleRow(
        title = if (en) "Hide preview in Recents" else "إخفاء المعاينة في التطبيقات الأخيرة",
        subtitle = if (en) "Prevents OS thumbnails and screenshots of browser windows" else "يمنع ظهور شاشة المتصفح في قائمة التطبيقات الأخيرة",
        checked = fs.hideRecents,
        palette = palette,
    ) { actions.setHideRecents(it) }

    Text(
        text = if (en) "DNS-over-HTTPS (DoH): enabled via Gecko TRR (Cloudflare) for encrypted DNS lookups."
        else "DNS آمن (DoH): مفعّل تلقائياً عبر محرك المتصفح لحماية استعلامات النطاقات.",
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 11.5.sp,
        modifier = Modifier.padding(vertical = 6.dp),
    )

    SectionLabel(if (en) "Search Shortcuts (!bangs)" else "اختصارات البحث السريعة (!w, !yt)", palette)
    fs.searchShortcuts.forEach { sc ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "!${sc.key} — ${sc.label}",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (en) "Remove" else "حذف",
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.5.sp,
                modifier = Modifier.clickable { actions.removeSearchShortcut(sc.key) }.padding(4.dp),
            )
        }
    }
    if (addingShortcut) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            ModalField(scKey, if (en) "Keyword (e.g. mdn)" else "الاختصار (مثلاً mdn)", palette) { scKey = it }
            ModalField(scLabel, if (en) "Name" else "الاسم", palette) { scLabel = it }
            ModalField(scTemplate, "https://example.com/search?q=%s", palette) { scTemplate = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModalPill(if (en) "Save" else "حفظ", palette, true) {
                    actions.addSearchShortcut(scKey, scLabel, scTemplate)
                    scKey = ""
                    scLabel = ""
                    scTemplate = ""
                    addingShortcut = false
                }
                ModalPill(if (en) "Cancel" else "إلغاء", palette, false) { addingShortcut = false }
            }
        }
    } else {
        ModalPill(if (en) "+ Add Search Shortcut" else "+ إضافة اختصار بحث", palette, false) {
            addingShortcut = true
        }
    }

    SectionLabel(if (en) "Sync, Transfer & Focus" else "المزامنة والنقل والتركيز", palette)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ModalPill(if (en) "Encrypted Sync" else "مزامنة مشفرة", palette, true) {
            onOpenModal(FeatureModal.SYNC)
        }
        ModalPill(if (en) "Encrypted Vault" else "خزنة مشفرة", palette, false) {
            onOpenModal(FeatureModal.VAULT_BACKUP)
        }
        ModalPill(if (en) "Send Tab (QR)" else "إرسال تبويب", palette, false) {
            onOpenModal(FeatureModal.SEND_TAB)
        }
        ModalPill(if (en) "Focus Mode" else "وضع التركيز", palette, false) {
            onOpenModal(FeatureModal.FOCUS)
        }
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
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
    )
}

@Composable
private fun EnginePicker(state: BrowserUiState, actions: BrowserActions, palette: WedjatColors) {
    val engines = SearchEngine.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        engines.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { engine ->
                    EngineChip(
                        engine = engine,
                        selected = engine == state.searchEngine,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                    ) { actions.setSearchEngine(engine.id) }
                }
            }
        }
    }
}

@Composable
private fun EngineChip(
    engine: SearchEngine,
    selected: Boolean,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(if (selected) palette.ink else palette.fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = engine.label,
            color = if (selected) palette.ground else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun PillSwitch(checked: Boolean, palette: WedjatColors, onChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .width(52.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (checked) palette.turquoise else palette.fill)
            .clickable { onChange(!checked) },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) palette.ground else palette.secondary),
        )
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: WedjatColors,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            Text(
                text = subtitle,
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.sp,
            )
        }
        PillSwitch(checked, palette, onChange)
    }
}

@Composable
private fun SmallButton(label: String, palette: WedjatColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun ExtensionRow(
    ext: ExtensionUi,
    busy: Boolean,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = ext.name,
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(ext.version)
                    append(if (ext.builtIn) " · مدمج" else " · مركّب")
                    if (!ext.enabled) append(" · متوقف")
                },
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.sp,
            )
        }
        if (!ext.builtIn) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(enabled = !busy) { actions.removeExtension(ext.id) },
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(palette.secondary, 12.dp)
            }
        }
        PillSwitch(ext.enabled, palette) { actions.setExtensionEnabled(ext.id, it) }
    }
}

@Composable
private fun InstallExtensionRow(busy: Boolean, actions: BrowserActions, palette: WedjatColors) {
    var url by remember { mutableStateOf("") }
    Column(modifier = Modifier.padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(palette.fill)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (url.isEmpty()) {
                    Text(
                        text = "رابط إضافة من addons.mozilla.org",
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 12.sp,
                    )
                }
                BasicTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontSize = 12.sp,
                        textDirection = TextDirection.Ltr,
                    ),
                    cursorBrush = SolidColor(palette.lapiz),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (url.isNotBlank()) actions.installExtensionFromUrl(url)
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            SmallButton(if (busy) "…" else "تركيب", palette) {
                if (url.isNotBlank() && !busy) actions.installExtensionFromUrl(url)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = !busy) { actions.pickExtensionFile() }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "تركيب من ملف XPI",
                color = palette.lapiz,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    palette: WedjatColors,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) palette.lapiz else palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            color = if (selected) palette.ground else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
    }
}
