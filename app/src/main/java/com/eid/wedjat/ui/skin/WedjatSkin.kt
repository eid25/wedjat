package com.eid.wedjat.ui.skin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.SuggestionKind
import com.eid.wedjat.library.BackgroundPreset
import com.eid.wedjat.library.ToolbarAction
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.BrowserTab
import com.eid.wedjat.ui.model.BrowserUiState
import com.eid.wedjat.ui.model.Screen
import com.eid.wedjat.ui.text.PrivacyStrings
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.theme.arabicDigits
import kotlinx.coroutines.delay

/**
 * Wedjat, direction A: the page is the screen. No address bar, no cards, no
 * other chrome. One glass capsule floats 30dp above the bottom edge and holds
 * the back arrow, the domain and blocking state, the blocked counter, the tab
 * count and the menu.
 */
@Composable
fun WedjatSkin(
    state: BrowserUiState,
    actions: BrowserActions,
    engine: @Composable (Modifier) -> Unit,
    splitEngine: (@Composable (Modifier) -> Unit)? = null,
    extensionPrompt: com.eid.wedjat.engine.ExtensionPermissionRequest? = null,
) {
    val palette = WedjatColors.of(isDark(), state.featureSettings.backgroundPreset)
    val en = state.lang == UiLang.EN
    var activeModal by remember { mutableStateOf<FeatureModal?>(null) }

    if (extensionPrompt != null) {
        ExtensionPermissionDialog(
            request = extensionPrompt,
            palette = palette,
            onAllow = { actions.allowExtensionInstall() },
            onDeny = { actions.denyExtensionInstall() },
        )
    }
    if (state.vaultLockPrompt) {
        VaultLockPrompt(actions = actions, palette = palette)
        return
    }
    if (state.privateLockPrompt) {
        PrivateLockPrompt(en = en, actions = actions, palette = palette)
        return
    }
    state.httpsWarning?.let { warning ->
        HttpsWarningDialog(
            warning = warning,
            en = en,
            palette = palette,
            onAllow = { actions.allowHttpsWarning() },
            onDismiss = { actions.dismissHttpsWarning() },
        )
    }
    state.qrPreview?.let { preview ->
        QrPreviewDialog(
            preview = preview,
            en = en,
            palette = palette,
            onOpen = { actions.confirmQrOpen() },
            onDismiss = { actions.dismissQrPreview() },
        )
    }
    when (state.screen) {
        Screen.SETTINGS -> {
            SettingsScreen(
                state = state,
                actions = actions,
                palette = palette,
                onOpenModal = { activeModal = it },
            )
            activeModal?.let { modal ->
                FeatureModalSheet(
                    modal = modal,
                    state = state,
                    actions = actions,
                    palette = palette,
                    onOpenModal = { activeModal = it },
                    onDismiss = { activeModal = null },
                )
            }
            return
        }
        Screen.DOWNLOADS -> {
            DownloadsScreen(state = state.downloads, actions = actions, palette = palette)
            return
        }
        Screen.VAULT -> {
            VaultScreen(
                state = state.vault,
                actions = actions,
                palette = palette,
                lang = state.lang,
                onOpenEncryptedBackup = { activeModal = FeatureModal.VAULT_BACKUP },
            )
            activeModal?.let { modal ->
                FeatureModalSheet(
                    modal = modal,
                    state = state,
                    actions = actions,
                    palette = palette,
                    onOpenModal = { activeModal = it },
                    onDismiss = { activeModal = null },
                )
            }
            return
        }
        Screen.PRIVACY -> {
            PrivacyScreen(
                state = state.privacy,
                text = PrivacyStrings.of(state.lang),
                onToggle = { flag, value -> actions.setPrivacyFlag(flag, value) },
                onAllow = { actions.allowCurrentSite() },
                onRemoveSite = { host -> actions.removeAllowedSite(host) },
                onPause = { actions.pauseCurrentSite() },
                onResume = { actions.resumeCurrentSite() },
                onReset = { actions.resetPrivacyNumbers() },
                onBack = { actions.closePrivacy() },
                sitePermissions = state.sitePermissions,
                httpsOnly = state.featureSettings.httpsOnly,
                hideRecents = state.featureSettings.hideRecents,
                en = en,
                onSetHttpsOnly = { actions.setHttpsOnly(it) },
                onSetHideRecents = { actions.setHideRecents(it) },
                onClearSiteData = { host -> actions.clearSiteData(host) },
                onSetSitePermission = { host, kind, decision, duration ->
                    actions.setSitePermission(host, kind, decision, duration)
                },
            )
            return
        }
        Screen.HISTORY -> {
            HistoryScreen(state = state, actions = actions, palette = palette, lang = state.lang)
            return
        }
        Screen.BOOKMARKS -> {
            BookmarksScreen(state = state, actions = actions, palette = palette, lang = state.lang)
            return
        }
        Screen.BROWSER -> Unit
    }
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val pageAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 260f),
        label = "pageAlpha",
    )
    val pageLift by animateDpAsState(
        targetValue = if (appeared) 0.dp else 12.dp,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 260f),
        label = "pageLift",
    )

    Box(modifier = Modifier.fillMaxSize().background(palette.ground)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = pageAlpha
                    translationY = pageLift.toPx()
                },
        ) {
            Row(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                if (state.featureSettings.verticalTabs && !state.showStartScreen && !state.reader.visible) {
                    VerticalTabsRail(state = state, actions = actions, palette = palette)
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val split = state.splitTab
                    if (split != null && splitEngine != null) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                engine(Modifier.fillMaxSize())
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .background(palette.glassStrong)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = hostOf(split.url).ifBlank { split.title },
                                    color = palette.ink,
                                    fontFamily = Almarai,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (en) "Swap" else "تبديل",
                                    color = palette.lapiz,
                                    fontFamily = Almarai,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.clickable { actions.swapSplitTabs() }.padding(horizontal = 6.dp),
                                )
                                Text(
                                    text = "×",
                                    color = palette.secondary,
                                    fontFamily = Almarai,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.clickable { actions.setSplitTab(null) }.padding(horizontal = 6.dp),
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                splitEngine(Modifier.fillMaxSize())
                            }
                        }
                    } else {
                        engine(Modifier.fillMaxSize())
                    }
                }
            }
        }

        if (state.showStartScreen && !state.reader.visible) {
            StartScreen(state = state, actions = actions, palette = palette)
        }

        PageProgressBar(
            progress = state.activeTab?.progress ?: 0,
            palette = palette,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
        )

        if (state.reader.visible) {
            ReaderScreen(state = state, actions = actions, palette = palette)
        } else {
            Capsule(
                state = state,
                actions = actions,
                palette = palette,
                onOpenModal = { activeModal = it },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            if (state.gestureBar.enabled) {
                GestureBarView(
                    config = state.gestureBar,
                    palette = palette,
                    onGesture = { actions.runGesture(it) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = Metrics.CapsuleHeight + Metrics.CapsuleBottom),
                )
            }
        }

        state.lookalike?.let { warning ->
            LookalikeBanner(
                warning = warning,
                actions = actions,
                palette = palette,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(16.dp),
            )
        }

        state.clipboardOffer?.let { offer ->
            ClipboardOfferBanner(
                offer = offer,
                en = en,
                palette = palette,
                onOpen = { actions.openClipboardOffer() },
                onDismiss = { actions.dismissClipboardOffer() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        state.message?.let { toast ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.glassStrong)
                    .clickable { actions.clearMessage() }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = toast,
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                CloseGlyph(palette.secondary, 10.dp)
            }
        }

        if (state.search.findOpen) {
            Box(Modifier.align(Alignment.TopCenter)) { FindBar(state, actions, palette) }
        }
        if (state.search.open) {
            SearchOverlay(
                state = state,
                actions = actions,
                palette = palette,
                onQr = {
                    actions.closeSearch()
                    actions.openQrScanner()
                },
            )
        }
        if (state.search.imagesOpen) {
            ImageSearchSheet(state = state, actions = actions, palette = palette)
        }
        activeModal?.let { modal ->
            FeatureModalSheet(
                modal = modal,
                state = state,
                actions = actions,
                palette = palette,
                onOpenModal = { activeModal = it },
                onDismiss = { activeModal = null },
            )
        }
    }
}

@Composable
private fun VerticalTabsRail(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
) {
    Column(
        modifier = Modifier
            .width(54.dp)
            .fillMaxHeight()
            .background(palette.glassStrong)
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.lapiz)
                .clickable { actions.newTab() },
            contentAlignment = Alignment.Center,
        ) {
            Text("+", color = Color.White, fontFamily = Almarai, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        }
        state.tabs.forEach { tab ->
            val active = tab.id == state.activeTabId
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            active -> palette.ink
                            tab.privateMode -> palette.gold.copy(alpha = 0.25f)
                            else -> palette.fill
                        },
                    )
                    .clickable { actions.selectTab(tab.id) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = hostOf(tab.url).take(2).uppercase().ifBlank { "•" },
                    color = if (active) palette.ground else palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun isDark(): Boolean = androidx.compose.foundation.isSystemInDarkTheme()

private enum class Mode { COMPACT, EDITING }

@Composable
private fun Capsule(
    state: BrowserUiState,
    actions: BrowserActions,
    palette: WedjatColors,
    onOpenModal: (FeatureModal) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf(Mode.COMPACT) }
    val sheetOpen = state.sheet != null

    // Hide on scroll down, come back on scroll up or when scrolling stops.
    var hidden by remember { mutableStateOf(false) }
    var accumulated by remember { mutableIntStateOf(0) }
    var lastY by remember { mutableIntStateOf(state.activeTab?.scrollY ?: 0) }
    LaunchedEffect(state.activeTab?.scrollY) {
        val y = state.activeTab?.scrollY ?: 0
        accumulated += y - lastY
        lastY = y
        if (accumulated > 24) {
            hidden = true
            accumulated = 0
        } else if (accumulated < -24) {
            hidden = false
            accumulated = 0
        }
        if (hidden) {
            delay(700)
            hidden = false
            accumulated = 0
        }
    }

    val hideOffset by animateDpAsState(
        targetValue = if (hidden) 104.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "capsuleOffset",
    )
    val hideAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "capsuleAlpha",
    )

    val shape = RoundedCornerShape(Metrics.CapsuleRadius)
    val en = state.lang == UiLang.EN
    val extraToolbar = state.featureSettings.toolbarActions.filterNot {
        it == ToolbarAction.BACK || it == ToolbarAction.TABS || it == ToolbarAction.MENU
    }

    Box(modifier = modifier.fillMaxWidth().navigationBarsPadding()) {
        Column(modifier = Modifier.fillMaxWidth()) {
        if (mode == Mode.COMPACT && extraToolbar.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Metrics.CapsuleSideInset, vertical = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                extraToolbar.forEach { tool ->
                    Text(
                        text = if (en) tool.labelEn else tool.labelAr,
                        color = palette.ink,
                        fontFamily = Almarai,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.glassStrong)
                            .clickable {
                                when (tool) {
                                    ToolbarAction.FORWARD -> actions.forward()
                                    ToolbarAction.HOME -> actions.openStartScreen()
                                    ToolbarAction.SEARCH -> actions.openSearch()
                                    ToolbarAction.BOOKMARKS -> actions.openBookmarks()
                                    ToolbarAction.SHARE -> onOpenModal(FeatureModal.SHARE)
                                    ToolbarAction.PRIVATE -> actions.newPrivateTab(null)
                                    ToolbarAction.READER -> actions.openReader()
                                    ToolbarAction.QR -> actions.openQrScanner()
                                    ToolbarAction.SPLIT -> {
                                        val other = state.tabs.firstOrNull { it.id != state.activeTabId }
                                        actions.setSplitTab(if (state.splitTabId != null) null else other?.id)
                                    }
                                    ToolbarAction.NOTES -> onOpenModal(FeatureModal.NOTES)
                                    ToolbarAction.BACK -> actions.back()
                                    ToolbarAction.TABS -> actions.openTabs()
                                    ToolbarAction.MENU -> Unit
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .padding(
                    start = Metrics.CapsuleSideInset,
                    end = Metrics.CapsuleSideInset,
                    bottom = Metrics.CapsuleBottom,
                )
                .fillMaxWidth()
                .height(Metrics.CapsuleHeight)
                .graphicsLayer {
                    translationY = hideOffset.toPx()
                    alpha = hideAlpha
                }
                .shadow(
                    elevation = 24.dp,
                    shape = shape,
                    ambientColor = palette.shadow,
                    spotColor = palette.shadow,
                )
                .clip(shape)
                .background(palette.glassStrong)
                .pointerInput(state.tabs.size, state.activeTabId) {
                    var dragTotal = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount },
                        onDragEnd = {
                            if (dragTotal > 72f) actions.selectAdjacentTab(-1)
                            else if (dragTotal < -72f) actions.selectAdjacentTab(1)
                        },
                    )
                }
                .padding(start = Metrics.PadStart, end = Metrics.PadEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Metrics.Gap),
        ) {
            CircleButton(
                onClick = {
                    if (mode == Mode.EDITING) mode = Mode.COMPACT else actions.back()
                },
                enabled = mode == Mode.EDITING || state.canGoBack,
                palette = palette,
            ) { tint ->
                if (mode == Mode.EDITING) {
                    CloseGlyph(tint)
                } else {
                    BackGlyph(tint)
                }
            }

            if (mode == Mode.EDITING) {
                AddressField(
                    initial = state.activeTab?.url.orEmpty(),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    onQuery = { text -> actions.searchQuery(text) },
                    onPick = { text ->
                        actions.navigate(text)
                        actions.searchClearMessage()
                        mode = Mode.COMPACT
                    },
                    onSubmit = { text ->
                        actions.navigate(text)
                        mode = Mode.COMPACT
                    },
                )
            } else {
                DomainBlock(
                    state = state,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    onClick = { mode = Mode.EDITING },
                )
                CounterChip(
                    blocked = state.blockedInActiveTab,
                    palette = palette,
                    onClick = { actions.setBlocking(!state.blockingEnabled) },
                )
                TabsChip(
                    count = state.tabs.size,
                    palette = palette,
                    onClick = { actions.openTabs() },
                )
            }

            MenuButton(state = state, palette = palette, actions = actions, onOpenModal = onOpenModal)
        }
        }

        if (mode == Mode.EDITING && state.search.suggestions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 4.dp),
            ) {
                state.search.suggestions.take(6).forEach { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                actions.searchPick(suggestion)
                                actions.searchClearMessage()
                                mode = Mode.COMPACT
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(suggestionTint(suggestion.kind, palette)),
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
        }

        if (sheetOpen) {
            TabsSheet(
                state = state,
                actions = actions,
                palette = palette,
                lang = state.lang,
                historyStart = state.sheet?.history == true,
                onDismiss = { actions.closeSheet() },
            )
        }
    }
}

@Composable
private fun DomainBlock(
    state: BrowserUiState,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val url = state.activeTab?.url.orEmpty()
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = hostOf(url).ifBlank { "اكتب عنوان" },
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            style = TextStyle(textDirection = TextDirection.Ltr),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(
                        color = if (state.blockingEnabled) palette.turquoise else palette.secondary,
                        shape = CircleShape,
                    ),
            )
            Spacer(Modifier.width(5.dp))
            val isPrivate = state.activeTab?.privateMode == true
            val isFocus = state.featureSettings.isFocusActive()
            val subtitle = buildString {
                if (isPrivate) append("خاص · ")
                if (isFocus) append("تركيز · ")
                append(if (state.blockingEnabled) "الحجب شغّال" else "الحجب مقفول")
            }
            Text(
                text = subtitle,
                color = palette.secondary,
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CounterChip(blocked: Int, palette: WedjatColors, onClick: () -> Unit) {
    val bump = remember { Animatable(1f) }
    var previous by remember { mutableIntStateOf(blocked) }
    LaunchedEffect(blocked) {
        if (blocked > previous) {
            bump.animateTo(1.14f, spring(dampingRatio = 0.55f, stiffness = 500f))
            bump.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 500f))
        }
        previous = blocked
    }
    Column(
        modifier = Modifier
            .height(Metrics.ChipHeight)
            .clip(RoundedCornerShape(Metrics.ChipRadius))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = Metrics.CounterPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = blocked.arabicDigits(),
            color = palette.gold,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                scaleX = bump.value
                scaleY = bump.value
            },
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "محجوب",
            color = palette.ink.copy(alpha = 0.76f),
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun TabsChip(count: Int, palette: WedjatColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(Metrics.ChipHeight)
            .clip(RoundedCornerShape(Metrics.ChipRadius))
            .background(palette.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = Metrics.TabsPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TabsGlyph(palette.ink, 15.dp)
        Text(
            text = count.arabicDigits(),
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun CircleButton(
    onClick: () -> Unit,
    enabled: Boolean,
    palette: WedjatColors,
    content: @Composable (Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = if (pressed) tween(90) else spring(dampingRatio = 0.9f, stiffness = 300f),
        label = "pressScale",
    )
    val tint = if (enabled) palette.ink else palette.ink.copy(alpha = 0.28f)
    Box(
        modifier = Modifier
            .size(Metrics.Button)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(palette.fill)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(tint)
    }
}

@Composable
private fun MenuButton(
    state: BrowserUiState,
    palette: WedjatColors,
    actions: BrowserActions,
    onOpenModal: (FeatureModal) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        CircleButton(onClick = { open = true }, enabled = true, palette = palette) { tint ->
            MenuGlyph(tint)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("إعادة تحميل", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.reload()
                },
            )
            DropdownMenuItem(
                text = { Text("إعادة فتح آخر تبويب", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.reopenClosedTab()
                },
            )
            DropdownMenuItem(
                text = { Text("إيقاف الحجب لهذا الموقع", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.relaxCurrentSite()
                },
            )
            DropdownMenuItem(
                text = { Text("القراءة", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openReader()
                },
            )
            DropdownMenuItem(
                text = { Text("بحث سريع", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openSearch()
                },
            )
            DropdownMenuItem(
                text = { Text("بحث في الصفحة", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openFind()
                },
            )
            DropdownMenuItem(
                text = { Text("السجل", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openHistoryScreen()
                },
            )
            DropdownMenuItem(
                text = { Text("الإشارات", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openBookmarks()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (state.bookmarks.currentIsBookmarked) "شيل الإشارة" else "أضف إشارة",
                        fontFamily = Almarai,
                    )
                },
                onClick = {
                    open = false
                    actions.bookmarkToggleCurrent()
                },
            )
            DropdownMenuItem(
                text = { Text("التنزيلات", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openDownloads()
                },
            )
            DropdownMenuItem(
                text = { Text("الخصوصية والحجب", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openPrivacy()
                },
            )
            DropdownMenuItem(
                text = { Text("الإعدادات", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openSettings()
                },
            )
            DropdownMenuItem(
                text = { Text("تبويب جديد", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.newTab()
                },
            )
            DropdownMenuItem(
                text = { Text("تبويب خاص", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.newPrivateTab(null)
                },
            )
            DropdownMenuItem(
                text = { Text("صفحة البداية", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openStartScreen()
                },
            )
            DropdownMenuItem(
                text = { Text("مشاركة ذكية", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.SHARE)
                },
            )
            DropdownMenuItem(
                text = { Text("تحكم الفيديو و PiP", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.VIDEO)
                },
            )
            DropdownMenuItem(
                text = { Text("ملاحظات الصفحة", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.NOTES)
                },
            )
            DropdownMenuItem(
                text = { Text("وضع التركيز", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.FOCUS)
                },
            )
            DropdownMenuItem(
                text = { Text("أذونات وبيانات الموقع", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.SITE_PERMISSIONS)
                },
            )
            DropdownMenuItem(
                text = { Text("سجل هذا التبويب", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.TAB_HISTORY)
                },
            )
            DropdownMenuItem(
                text = { Text("مسح رمز QR", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openQrScanner()
                },
            )
            DropdownMenuItem(
                text = { Text("إرسال التبويب لجهاز آخر", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.SEND_TAB)
                },
            )
            DropdownMenuItem(
                text = { Text("مزامنة مشفرة", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.SYNC)
                },
            )
            DropdownMenuItem(
                text = { Text("تخصيص شريط الأدوات", fontFamily = Almarai) },
                onClick = {
                    open = false
                    onOpenModal(FeatureModal.TOOLBAR)
                },
            )
            DropdownMenuItem(
                text = { Text("خزنة الباسوردات", fontFamily = Almarai) },
                onClick = {
                    open = false
                    actions.openVault()
                },
            )
        }
    }
}

@Composable
private fun AddressField(
    initial: String,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
    onQuery: (String) -> Unit,
    onPick: (String) -> Unit,
    onSubmit: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    BasicTextField(
        value = text,
        onValueChange = { typed ->
            text = typed
            // The field is the only place a person types a search: the suggestions
            // come from the same controller the search overlay uses.
            onQuery(typed)
        },
        singleLine = true,
        textStyle = TextStyle(
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            textDirection = TextDirection.Ltr,
        ),
        cursorBrush = SolidColor(palette.lapiz),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit(text) }),
        modifier = modifier
            .focusRequester(focus)
            .padding(horizontal = 6.dp),
    )
}

@Composable
internal fun BackGlyph(tint: Color, size: androidx.compose.ui.unit.Dp = 22.dp) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
        val tipX = if (rtl) w * 0.72f else w * 0.28f
        val tailX = if (rtl) w * 0.28f else w * 0.72f
        drawLine(tint, Offset(tipX, h * 0.5f), Offset(tailX, h * 0.2f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(tipX, h * 0.5f), Offset(tailX, h * 0.8f), stroke.width, StrokeCap.Round)
    }
}

@Composable
internal fun CloseGlyph(tint: Color, size: androidx.compose.ui.unit.Dp = 16.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun MenuGlyph(tint: Color, size: androidx.compose.ui.unit.Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 2.2.dp.toPx()
        listOf(0.28f, 0.5f, 0.72f).forEach { y ->
            drawLine(tint, Offset(w * 0.15f, h * y), Offset(w * 0.85f, h * y), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun TabsGlyph(tint: Color, size: androidx.compose.ui.unit.Dp = 15.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.05f, h * 0.2f),
            size = androidx.compose.ui.geometry.Size(w * 0.7f, h * 0.7f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.18f),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.25f, h * 0.05f),
            size = androidx.compose.ui.geometry.Size(w * 0.7f, h * 0.7f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.18f),
            style = Stroke(width = stroke),
        )
    }
}

/* ------------------------------- helpers ------------------------------- */

/** One dot per source: saved page, visit, search, or the address itself. */
private fun suggestionTint(kind: SuggestionKind, palette: WedjatColors): Color = when (kind) {
    SuggestionKind.BOOKMARK -> palette.gold
    SuggestionKind.HISTORY -> palette.turquoise
    SuggestionKind.SEARCH -> palette.lapiz
    SuggestionKind.URL -> palette.ink
}

internal fun hostOf(url: String): String =
    url.substringAfter("://").substringBefore('/').ifBlank { url }

internal data class WedjatColors(
    val ground: Color,
    val ink: Color,
    val secondary: Color,
    val lapiz: Color,
    val gold: Color,
    val turquoise: Color,
    val glass: Color,
    val glassStrong: Color,
    val fill: Color,
    val shadow: Color,
) {
    companion object {
        fun of(dark: Boolean, presetId: String = BackgroundPreset.DEFAULT.id): WedjatColors {
            val preset = BackgroundPreset.fromId(presetId)
            val useCustom = preset != BackgroundPreset.DEFAULT
            return if (dark) {
                WedjatColors(
                    ground = if (useCustom) Color(preset.darkGround) else Color(0xFF07080B),
                    ink = Color(0xFFF2F5F9),
                    secondary = Color(0xFF8790A0),
                    lapiz = Color(0xFF8492FF),
                    gold = Color(0xFFFFC24B),
                    turquoise = Color(0xFF31DACA),
                    glass = Color(0x851A1E25),
                    glassStrong = if (useCustom) Color(preset.darkFill).copy(alpha = 0.96f) else Color(0xF21A1E25),
                    fill = if (useCustom) Color(preset.darkFill) else Color(0x0FFFFFFF),
                    shadow = Color(0x8C000000),
                )
            } else {
                WedjatColors(
                    ground = if (useCustom) Color(preset.lightGround) else Color(0xFFF6F3EC),
                    ink = Color(0xFF0E1116),
                    secondary = Color(0xFF727A86),
                    lapiz = Color(0xFF2B3FD6),
                    gold = Color(0xFFD08F14),
                    turquoise = Color(0xFF00A094),
                    glass = Color(0x99FFFFFF),
                    glassStrong = if (useCustom) Color(preset.lightGround).copy(alpha = 0.97f) else Color(0xF7F6F3EC),
                    fill = if (useCustom) Color(preset.lightFill) else Color(0x73FFFFFF),
                    shadow = Color(0x29181A20),
                )
            }
        }
    }
}

private object Metrics {
    val CapsuleSideInset = 20.dp
    val CapsuleBottom = 30.dp
    val CapsuleHeight = 68.dp
    val CapsuleRadius = 34.dp
    val PadStart = 8.dp
    val PadEnd = 10.dp
    val Gap = 4.dp
    val Button = 44.dp
    val ChipHeight = 44.dp
    val ChipRadius = 22.dp
    val CounterPadding = 13.dp
    val TabsPadding = 10.dp
}

/**
 * An extension that wants to install or update. Nothing is granted until the
 * person in front of the screen says yes; saying no keeps it out.
 */
@Composable
private fun ExtensionPermissionDialog(
    request: com.eid.wedjat.engine.ExtensionPermissionRequest,
    palette: WedjatColors,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
) {
    val en = false
    val permissions = com.eid.wedjat.engine.ExtensionPermissionLabels.of(request.permissions)
    val sites = com.eid.wedjat.engine.ExtensionPermissionLabels.origins(request.origins)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDeny,
        title = {
            Text(
                text = com.eid.wedjat.engine.ExtensionPermissionLabels.headline(request),
                fontFamily = Almarai,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                if (permissions.isEmpty() && sites.isEmpty()) {
                    Text(
                        text = if (en) "It asks for nothing." else "مش طالبة أي صلاحية.",
                        fontFamily = Almarai,
                        fontSize = 12.sp,
                        color = palette.secondary,
                    )
                }
                permissions.forEach {
                    Text("• $it", fontFamily = Almarai, fontSize = 12.sp, color = palette.ink)
                }
                if (sites.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (en) "Sites it can reach:" else "المواقع اللي توصلها:",
                        fontFamily = Almarai,
                        fontSize = 11.sp,
                        color = palette.secondary,
                    )
                    Column(
                        modifier = Modifier
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        sites.forEach {
                            Text("• $it", fontFamily = Almarai, fontSize = 12.sp, color = palette.ink)
                        }
                    }
                }
                val collection = request.dataCollection.filter { it.isNotBlank() }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (en) "Data it says it collects:" else "بيانات بتقول إنها بتجمعها:",
                    fontFamily = Almarai,
                    fontSize = 11.sp,
                    color = palette.secondary,
                )
                if (collection.isEmpty()) {
                    Text(
                        text = if (en) "nothing declared" else "مفيش حاجة معلنة",
                        fontFamily = Almarai, fontSize = 12.sp, color = palette.ink,
                    )
                } else {
                    collection.forEach {
                        Text("• $it", fontFamily = Almarai, fontSize = 12.sp, color = palette.ink)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (en) "Private browsing: not granted - it will not run in private tabs."
                    else "الوضع الخاص: مش مسموح — الإضافة مش هتشتغل في التبويبات الخاصة.",
                    fontFamily = Almarai, fontSize = 11.sp, color = palette.secondary,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onAllow) {
                Text(if (en) "Allow" else "اسمح", fontFamily = Almarai)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDeny) {
                Text(if (en) "Don't install" else "متسمحش", fontFamily = Almarai)
            }
        },
    )
}
