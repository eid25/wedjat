package com.eid.wedjat.ui.skin

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.engine.QrCodec
import com.eid.wedjat.library.PermissionDecision
import com.eid.wedjat.library.SitePermissionKind
import com.eid.wedjat.library.ToolbarAction
import com.eid.wedjat.library.ToolbarConfig
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.ClipboardOfferUi
import com.eid.wedjat.ui.model.HttpsWarningUi
import com.eid.wedjat.ui.model.QrPreviewUi
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits

internal enum class FeatureModal {
    SHARE,
    VIDEO,
    NOTES,
    FOCUS,
    TAB_HISTORY,
    SEND_TAB,
    SYNC,
    VAULT_BACKUP,
    TOOLBAR,
    SITE_PERMISSIONS,
}

internal fun groupColor(index: Int, palette: WedjatColors): Color = when (Math.floorMod(index, 6)) {
    0 -> palette.lapiz
    1 -> palette.turquoise
    2 -> palette.gold
    3 -> Color(0xFFE05A7A)
    4 -> Color(0xFF9B6DFF)
    else -> Color(0xFF43B97F)
}

@Composable
internal fun ModalField(
    value: String,
    hint: String,
    palette: WedjatColors,
    secret: Boolean = false,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.ground)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(hint, color = palette.secondary, fontFamily = Almarai, fontSize = 12.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(
                color = palette.ink,
                fontFamily = Almarai,
                fontSize = 13.sp,
                textDirection = TextDirection.Content,
            ),
            cursorBrush = SolidColor(palette.lapiz),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun ModalPill(
    label: String,
    palette: WedjatColors,
    accent: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (accent) palette.lapiz else palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (accent) Color.White else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FeatureModalSheet(
    modal: FeatureModal,
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    onOpenModal: (FeatureModal) -> Unit,
    onDismiss: () -> Unit,
) {
    val en = state.lang == UiLang.EN
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(onClick = onDismiss),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(palette.glassStrong)
                .navigationBarsPadding()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (modal) {
                FeatureModal.SHARE -> ShareModalBody(state, actions, palette, en, onOpenModal, onDismiss)
                FeatureModal.VIDEO -> VideoModalBody(state, actions, palette, en, onDismiss)
                FeatureModal.NOTES -> NotesModalBody(state, actions, palette, en, onDismiss)
                FeatureModal.FOCUS -> FocusModalBody(state, actions, palette, en, onDismiss)
                FeatureModal.TAB_HISTORY -> TabHistoryModalBody(state, actions, palette, en, onDismiss)
                FeatureModal.SEND_TAB -> SendTabModalBody(actions, palette, en, onDismiss)
                FeatureModal.SYNC -> EncryptedTransferModalBody(
                    title = if (en) "Encrypted Sync" else "مزامنة مشفرة",
                    subtitle = if (en) {
                        "Export or import bookmarks, shortcuts & settings encrypted with AES-GCM."
                    } else {
                        "صدّر أو استورد المفضلة والاختصارات والإعدادات بتشفير AES-GCM بكلمة سر من اختيارك."
                    },
                    palette = palette,
                    en = en,
                    onExport = { actions.exportEncryptedSync(it) },
                    onImport = { tok, pass -> actions.importEncryptedSync(tok, pass) },
                    onDismiss = onDismiss,
                )
                FeatureModal.VAULT_BACKUP -> EncryptedTransferModalBody(
                    title = if (en) "Encrypted Vault Backup" else "نسخة مشفرة للخزنة",
                    subtitle = if (en) {
                        "Encrypt your saved passwords with a passphrase before moving devices."
                    } else {
                        "شفّر باسوردات الخزنة بكلمة سر لنقلها بأمان بين أجهزتك بدون ملفات نصية مكشوفة."
                    },
                    palette = palette,
                    en = en,
                    onExport = { actions.exportEncryptedVault(it) },
                    onImport = { tok, pass -> actions.importEncryptedVault(tok, pass) },
                    onDismiss = onDismiss,
                )
                FeatureModal.TOOLBAR -> ToolbarModalBody(state, actions, palette, en, onDismiss)
                FeatureModal.SITE_PERMISSIONS -> SitePermissionsModalBody(state, actions, palette, en, onDismiss)
            }
        }
    }
}

@Composable
private fun ModalHeader(title: String, palette: WedjatColors, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 19.sp,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.fill)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) { CloseGlyph(palette.ink, 12.dp) }
    }
}

/* ----------------------------- #44 Rich Share ----------------------------- */

@Composable
private fun ShareModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onOpenModal: (FeatureModal) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalHeader(if (en) "Share" else "مشاركة ذكية", palette, onDismiss)
    Text(
        text = hostOf(state.activeTab?.url.orEmpty()).ifBlank { "—" },
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 12.sp,
    )
    ModalPill(if (en) "Share clean link (no trackers)" else "مشاركة رابط نظيف (بدون معرّفات تتبع)", palette, accent = true, Modifier.fillMaxWidth()) {
        actions.shareCleanLink()
        onDismiss()
    }
    ModalPill(if (en) "Copy clean link" else "نسخ رابط نظيف", palette, false, Modifier.fillMaxWidth()) {
        actions.copyCleanLink()
        onDismiss()
    }
    ModalPill(if (en) "Share title & excerpt" else "مشاركة العنوان ومقتطف الصفحة", palette, false, Modifier.fillMaxWidth()) {
        actions.sharePageText()
        onDismiss()
    }
    ModalPill(if (en) "Share screenshot" else "مشاركة لقطة شاشة", palette, false, Modifier.fillMaxWidth()) {
        actions.shareScreenshot()
        onDismiss()
    }
    ModalPill(if (en) "Send tab to another device (QR)" else "إرسال التبويب لجهاز آخر (QR مشفر)", palette, false, Modifier.fillMaxWidth()) {
        onOpenModal(FeatureModal.SEND_TAB)
    }
}

/* ------------------------ #26/#27/#48 Video Controls ------------------------ */

@Composable
private fun VideoModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    ModalHeader(if (en) "Video & Media" else "التحكم في الفيديو", palette, onDismiss)
    Text(
        text = if (en) "Playback speed: ${state.videoSpeed}x" else "سرعة التشغيل الحالية: ${state.videoSpeed}x",
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 12.sp,
    )
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)
    speeds.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { spd ->
                ModalPill(
                    label = "${spd}x",
                    palette = palette,
                    accent = state.videoSpeed == spd,
                    modifier = Modifier.weight(1f),
                ) { actions.setVideoSpeed(spd) }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModalPill(if (en) "Picture-in-Picture" else "صورة داخل صورة (PiP)", palette, false, Modifier.weight(1f)) {
            actions.enterPictureInPicture()
            onDismiss()
        }
        ModalPill(if (en) "Smart Fullscreen" else "ملء الشاشة الذكي", palette, false, Modifier.weight(1f)) {
            actions.toggleVideoFullscreen()
            onDismiss()
        }
    }
}

/* ----------------------------- #29 Page Notes ----------------------------- */

@Composable
private fun NotesModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    var draft by remember(state.activeTab?.url, state.currentPageNote) {
        mutableStateOf(state.currentPageNote)
    }
    ModalHeader(if (en) "Page Notes" else "ملاحظات الصفحة", palette, onDismiss)
    Text(
        text = hostOf(state.activeTab?.url.orEmpty()).ifBlank { if (en) "Open a webpage first" else "افتح صفحة ويب أولاً" },
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 11.5.sp,
    )
    ModalField(
        value = draft,
        hint = if (en) "Write a private note attached to this page…" else "اكتب ملاحظة شخصية مرتبطة بالصفحة دي…",
        palette = palette,
        singleLine = false,
    ) { draft = it }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModalPill(if (en) "Save note" else "حفظ الملاحظة", palette, accent = true, Modifier.weight(1f)) {
            actions.savePageNote(draft)
            onDismiss()
        }
        if (state.currentPageNote.isNotBlank()) {
            ModalPill(if (en) "Delete" else "حذف", palette, false) {
                state.activeTab?.url?.let { actions.deletePageNote(it) }
                draft = ""
            }
        }
    }
    if (state.pageNotes.isNotEmpty()) {
        Text(
            text = if (en) "All saved notes (${state.pageNotes.size})" else "كل الملاحظات المحفوظة (${state.pageNotes.size.arabicDigits()})",
            color = palette.secondary,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        state.pageNotes.take(10).forEach { note ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.fill)
                    .clickable {
                        actions.navigate(note.url)
                        onDismiss()
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = note.title.ifBlank { hostOf(note.url) },
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = note.text,
                        color = palette.secondary,
                        fontFamily = Almarai,
                        fontSize = 11.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier.size(30.dp).clickable { actions.deletePageNote(note.url) },
                    contentAlignment = Alignment.Center,
                ) { CloseGlyph(palette.secondary, 10.dp) }
            }
        }
    }
}

/* ----------------------------- #28 Focus Mode ----------------------------- */

@Composable
private fun FocusModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    val active = state.featureSettings.isFocusActive()
    val minsLeft = ((state.featureSettings.focusModeUntil - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L).toInt()
    ModalHeader(if (en) "Focus Mode" else "وضع التركيز", palette, onDismiss)
    Text(
        text = if (active) {
            if (en) "Active — about $minsLeft min remaining (hides comments, feeds & distractions)."
            else "شغّال — باقي حوالي ${minsLeft.arabicDigits()} دقيقة (يخفي التشتيت والتعليقات)."
        } else {
            if (en) "Hide distracting page chrome, feeds, and popups for a timed session."
            else "يخفي عناصر التشتيت والهيدر والفوتر لمدة محددة عشان تركّز في شغلك أو قراءتك."
        },
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 12.sp,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModalPill(if (en) "15 min" else "١٥ د", palette, false, Modifier.weight(1f)) {
            actions.setFocusMode(15L * 60_000L)
            onDismiss()
        }
        ModalPill(if (en) "30 min" else "٣٠ د", palette, true, Modifier.weight(1f)) {
            actions.setFocusMode(30L * 60_000L)
            onDismiss()
        }
        ModalPill(if (en) "60 min" else "٦٠ د", palette, false, Modifier.weight(1f)) {
            actions.setFocusMode(60L * 60_000L)
            onDismiss()
        }
    }
    if (active) {
        ModalPill(if (en) "Turn off Focus Mode" else "إيقاف وضع التركيز", palette, false, Modifier.fillMaxWidth()) {
            actions.setFocusMode(0L)
            onDismiss()
        }
    }
}

/* ------------------------- #10 Per-Tab History ------------------------- */

@Composable
private fun TabHistoryModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    val entries = state.activeTab?.navHistory.orEmpty()
    ModalHeader(if (en) "Tab History" else "سجل هذا التبويب", palette, onDismiss)
    if (entries.isEmpty()) {
        Text(
            text = if (en) "No navigation steps recorded in this tab yet." else "لسه مفيش صفحات متسجلة في التبويب ده.",
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 12.5.sp,
        )
        return
    }
    entries.forEach { item ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.fill)
                .clickable {
                    actions.navigate(item.url)
                    onDismiss()
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = item.title.ifBlank { hostOf(item.url) },
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.url,
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Ltr),
            )
        }
    }
}

/* --------------------------- #45 Send / Receive Tab --------------------------- */

@Composable
private fun SendTabModalBody(
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var passphrase by remember { mutableStateOf("") }
    var generatedToken by remember { mutableStateOf<String?>(null) }
    var receiveToken by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    ModalHeader(if (en) "Send / Receive Tab" else "إرسال / استقبال تبويب", palette, onDismiss)
    Text(
        text = if (en) "Encrypt the active tab into a QR code or code you can open on another device."
        else "شفّر التبويب الحالي كرمز QR أو كود مشفر وافتحه على جهازك التاني بأمان.",
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 11.5.sp,
    )
    ModalField(passphrase, if (en) "Shared passphrase" else "كلمة السر المشتركة", palette, secret = true) { passphrase = it }
    ModalPill(if (en) "Generate QR & Token" else "توليد QR وكود الإرسال", palette, accent = true, Modifier.fillMaxWidth()) {
        val token = actions.createSendTabToken(passphrase)
        generatedToken = token
        status = if (token != null) {
            clipboard.setText(AnnotatedString(token))
            if (en) "Token copied to clipboard." else "تم نسخ كود التبويب للحافظة."
        } else {
            if (en) "Enter a passphrase and open an http(s) tab first." else "اكتب كلمة سر وافتح صفحة ويب أولاً."
        }
    }

    generatedToken?.let { tok ->
        val qr = remember(tok) { QrCodec.encode(tok, 420) }
        if (qr != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = qr.asImageBitmap(),
                    contentDescription = "QR",
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(8.dp),
                )
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    ModalField(receiveToken, if (en) "Paste received token…" else "الصق كود التبويب المستلم…", palette) { receiveToken = it }
    ModalPill(if (en) "Open Received Tab" else "فتح التبويب المستلم", palette, false, Modifier.fillMaxWidth()) {
        val ok = actions.openReceivedTabToken(receiveToken, passphrase)
        if (ok) {
            onDismiss()
        } else {
            status = if (en) "Wrong passphrase or invalid token." else "كلمة السر غير صحيحة أو الكود غير صالح."
        }
    }
    status?.let { Text(it, color = palette.gold, fontFamily = Almarai, fontSize = 11.5.sp) }
}

/* --------------------- #46 Sync & #47 Vault Backup --------------------- */

@Composable
private fun EncryptedTransferModalBody(
    title: String,
    subtitle: String,
    palette: WedjatColors,
    en: Boolean,
    onExport: (String) -> String?,
    onImport: (String, String) -> Boolean,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var passphrase by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    ModalHeader(title, palette, onDismiss)
    Text(subtitle, color = palette.secondary, fontFamily = Almarai, fontSize = 12.sp)
    ModalField(passphrase, if (en) "Encryption passphrase" else "كلمة سر التشفير", palette, secret = true) { passphrase = it }

    ModalPill(if (en) "Export & Copy Encrypted Code" else "تصدير ونسخ الكود المشفر", palette, accent = true, Modifier.fillMaxWidth()) {
        val out = onExport(passphrase)
        if (out != null) {
            clipboard.setText(AnnotatedString(out))
            tokenInput = out
            feedback = if (en) "Encrypted payload copied to clipboard." else "تم تشفير النسخة ونسخها للحافظة."
        } else {
            feedback = if (en) "Enter a passphrase (at least 1 character)." else "اكتب كلمة سر للتشفير أولاً."
        }
    }

    ModalField(tokenInput, if (en) "Paste encrypted code to restore…" else "الصق الكود المشفر للاستيراد…", palette, singleLine = false) {
        tokenInput = it
    }
    ModalPill(if (en) "Import & Restore" else "استيراد وفك التشفير", palette, false, Modifier.fillMaxWidth()) {
        val ok = onImport(tokenInput, passphrase)
        feedback = if (ok) {
            if (en) "Restored successfully." else "تم الاستيراد بنجاح."
        } else {
            if (en) "Decryption failed — check passphrase." else "فشل فك التشفير — تأكد من كلمة السر والكود."
        }
    }

    feedback?.let { Text(it, color = palette.turquoise, fontFamily = Almarai, fontSize = 12.sp) }
}

/* ------------------------- #49 Toolbar Customizer ------------------------- */

@Composable
private fun ToolbarModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    val current = state.featureSettings.toolbarActions
    ModalHeader(if (en) "Customize Toolbar" else "تخصيص شريط الأدوات", palette, onDismiss)
    Text(
        text = if (en) "Pick 2–6 quick buttons for the bottom capsule." else "اختار من ٢ لـ ٦ أزرار سريعة تظهر في الكبسولة السفلية.",
        color = palette.secondary,
        fontFamily = Almarai,
        fontSize = 12.sp,
    )
    ToolbarAction.entries.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { item ->
                val selected = item in current
                ModalPill(
                    label = if (en) item.labelEn else item.labelAr,
                    palette = palette,
                    accent = selected,
                    modifier = Modifier.weight(1f),
                ) {
                    actions.setToolbarActions(ToolbarConfig.toggle(current, item))
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/* ---------------- #31/#32/#33 Site Permissions & Clear Data ---------------- */

@Composable
private fun SitePermissionsModalBody(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    en: Boolean,
    onDismiss: () -> Unit,
) {
    val host = hostOf(state.activeTab?.url.orEmpty())
    ModalHeader(if (en) "Site Permissions" else "أذونات وبيانات الموقع", palette, onDismiss)
    if (host.isBlank()) {
        Text(
            text = if (en) "Open a website to manage its permissions." else "افتح موقعاً أولاً لإدارة أذوناته وبياناته.",
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 12.5.sp,
        )
        return
    }
    Text(host, color = palette.lapiz, fontFamily = Almarai, fontWeight = FontWeight.Bold, fontSize = 13.sp)

    SitePermissionKind.entries.forEach { kind ->
        val existing = state.sitePermissions.firstOrNull {
            it.host.equals(host.removePrefix("www."), ignoreCase = true) && it.kind == kind
        }
        val decision = existing?.decision ?: PermissionDecision.ASK
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.fill)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (en) kind.labelEn else kind.labelAr,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = buildString {
                        append(if (en) decision.labelEn else decision.labelAr)
                        if (existing?.expiresAt != null) append(if (en) " (temp)" else " (مؤقت)")
                    },
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 11.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModalPill(if (en) "Allow" else "سماح", palette, decision == PermissionDecision.ALLOW && existing?.expiresAt == null, Modifier.weight(1f)) {
                    actions.setSitePermission(host, kind, PermissionDecision.ALLOW, null)
                }
                ModalPill(if (en) "1h" else "ساعة", palette, decision == PermissionDecision.ALLOW && existing?.expiresAt != null, Modifier.weight(1f)) {
                    actions.setSitePermission(host, kind, PermissionDecision.ALLOW, 60L * 60_000L)
                }
                ModalPill(if (en) "Block" else "حظر", palette, decision == PermissionDecision.BLOCK, Modifier.weight(1f)) {
                    actions.setSitePermission(host, kind, PermissionDecision.BLOCK, null)
                }
                ModalPill(if (en) "Ask" else "اسأل", palette, decision == PermissionDecision.ASK, Modifier.weight(1f)) {
                    actions.setSitePermission(host, kind, PermissionDecision.ASK, null)
                }
            }
        }
    }

    ModalPill(
        label = if (en) "Clear cookies & storage for $host" else "مسح الكوكيز وبيانات $host بضغطة واحدة",
        palette = palette,
        accent = true,
        modifier = Modifier.fillMaxWidth(),
    ) {
        actions.clearSiteData(host)
        onDismiss()
    }
}

/* --------------------- Always-reactive Banners & Dialogs --------------------- */

/** #16 Clipboard URL offer banner with explicit confirmation before opening. */
@Composable
internal fun ClipboardOfferBanner(
    offer: ClipboardOfferUi,
    en: Boolean,
    palette: WedjatColors,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.glassStrong)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = if (en) "Open copied link?" else "فتح الرابط المنسوخ؟",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
            )
            Text(
                text = offer.domain,
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        ModalPill(if (en) "Open" else "فتح", palette, accent = true) { onOpen() }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier.size(30.dp).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) { CloseGlyph(palette.secondary, 12.dp) }
    }
}

/** #37 HTTPS-Only warning dialog before falling back to insecure HTTP. */
@Composable
internal fun HttpsWarningDialog(
    warning: HttpsWarningUi,
    en: Boolean,
    palette: WedjatColors,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (en) "Insecure HTTP connection" else "اتصال HTTP غير مشفّر",
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Text(
                text = if (en) {
                    "HTTPS-Only mode blocked ${warning.host} because it does not support HTTPS. Continue anyway?"
                } else {
                    "وضع HTTPS-Only أوقف فتح ${warning.host} لأن الموقع لا يدعم اتصالاً مشفراً. هل تريد المتابعة رغم ذلك؟"
                },
                fontFamily = Almarai,
                fontSize = 13.sp,
                color = palette.ink,
            )
        },
        confirmButton = {
            TextButton(onClick = onAllow) {
                Text(if (en) "Allow HTTP" else "متابعة بـ HTTP", fontFamily = Almarai, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (en) "Stay safe" else "إلغاء", fontFamily = Almarai)
            }
        },
    )
}

/** #14 QR scan domain preview dialog before navigating. */
@Composable
internal fun QrPreviewDialog(
    preview: QrPreviewUi,
    en: Boolean,
    palette: WedjatColors,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (en) "QR Result Preview" else "معاينة رابط QR",
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                preview.domain?.let { domain ->
                    Text(
                        text = if (en) "Domain: $domain" else "النطاق: $domain",
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        color = palette.lapiz,
                        fontSize = 13.sp,
                    )
                }
                Text(
                    text = preview.rawText,
                    fontFamily = Almarai,
                    color = palette.ink,
                    fontSize = 12.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpen) {
                Text(
                    text = if (preview.url != null) (if (en) "Open link" else "فتح الرابط") else (if (en) "Search" else "بحث"),
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (en) "Cancel" else "إلغاء", fontFamily = Almarai)
            }
        },
    )
}

/** #39 Biometric/PIN unlock screen for private tabs. */
@Composable
internal fun PrivateLockPrompt(
    en: Boolean,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (en) "Private Tabs Locked" else "التبويبات الخاصة مقفولة",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
            )
            Text(
                text = if (en) "Authenticate with fingerprint or device PIN to view private tabs."
                else "استخدم البصمة أو رمز الجهاز لفتح التبويبات الخاصة.",
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 13.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModalPill(if (en) "Unlock" else "فتح القفل", palette, accent = true) {
                    actions.unlockPrivateTabs()
                }
                ModalPill(if (en) "Cancel" else "رجوع", palette, false) {
                    actions.cancelPrivateUnlock()
                }
            }
        }
    }
}
