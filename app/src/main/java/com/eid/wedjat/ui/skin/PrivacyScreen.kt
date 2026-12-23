package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.library.PermissionDecision
import com.eid.wedjat.library.SitePermissionEntry
import com.eid.wedjat.library.SitePermissionKind
import com.eid.wedjat.ui.model.PrivacyFlag
import com.eid.wedjat.ui.model.PrivacyUi
import com.eid.wedjat.ui.model.SiteRow
import com.eid.wedjat.ui.text.PrivacyText

/**
 * The privacy and blocking screen.
 *
 * It takes plain data and callbacks, so it can be rendered from the skin without the skin
 * knowing anything about the engine. Direction A: one ground colour, cards separated by space
 * and shadow, radii 22, no dividers.
 */
@Composable
fun PrivacyScreen(
    state: PrivacyUi,
    text: PrivacyText,
    onToggle: (PrivacyFlag, Boolean) -> Unit,
    onAllow: () -> Unit,
    onRemoveSite: (String) -> Unit,
    onPause: () -> Unit,
    onResume: (String) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sitePermissions: List<SitePermissionEntry> = emptyList(),
    httpsOnly: Boolean = false,
    hideRecents: Boolean = false,
    en: Boolean = false,
    onSetHttpsOnly: (Boolean) -> Unit = {},
    onSetHideRecents: (Boolean) -> Unit = {},
    onClearSiteData: (String) -> Unit = {},
    onSetSitePermission: (String, SitePermissionKind, PermissionDecision, Long?) -> Unit = { _, _, _, _ -> },
) {
    val ground = MaterialTheme.colorScheme.background
    val card = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary

    Box(modifier.fillMaxSize().background(ground)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(text.back, color = accent, fontSize = 14.sp) }
                Spacer(Modifier.weight(1f))
                Text(text.title, color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))

            Section(text.sectionBlocking, muted)
            Card(card) {
                Toggle(text.blockAds, text.blockAdsHint, state.on(PrivacyFlag.ADS), ink, muted) {
                    onToggle(PrivacyFlag.ADS, it)
                }
                Toggle(text.blockScripts, text.blockScriptsHint, state.on(PrivacyFlag.SCRIPTS), ink, muted) {
                    onToggle(PrivacyFlag.SCRIPTS, it)
                }
                Toggle(text.blockImages, text.blockImagesHint, state.on(PrivacyFlag.IMAGES), ink, muted) {
                    onToggle(PrivacyFlag.IMAGES, it)
                }
                Toggle(
                    text.noImagesOnCellular,
                    text.noImagesOnCellularHint,
                    state.on(PrivacyFlag.NO_IMAGES_CELLULAR),
                    ink,
                    muted,
                ) { onToggle(PrivacyFlag.NO_IMAGES_CELLULAR, it) }
                Toggle(text.blockPopups, text.blockPopupsHint, state.on(PrivacyFlag.POPUPS), ink, muted) {
                    onToggle(PrivacyFlag.POPUPS, it)
                }
                Toggle(text.blockAutoplay, text.blockAutoplayHint, state.on(PrivacyFlag.AUTOPLAY), ink, muted) {
                    onToggle(PrivacyFlag.AUTOPLAY, it)
                }
                Toggle(text.blockReferrer, text.blockReferrerHint, state.on(PrivacyFlag.REFERRER), ink, muted) {
                    onToggle(PrivacyFlag.REFERRER, it)
                }
                Toggle(
                    text.resistFingerprinting,
                    text.resistFingerprintingHint,
                    state.on(PrivacyFlag.FINGERPRINTING),
                    ink,
                    muted,
                ) { onToggle(PrivacyFlag.FINGERPRINTING, it) }
            }

            Section(text.sectionCookies, muted)
            Card(card) {
                Toggle(
                    text.cookieIsolation,
                    text.cookieIsolationHint,
                    state.on(PrivacyFlag.COOKIE_ISOLATION),
                    ink,
                    muted,
                ) { onToggle(PrivacyFlag.COOKIE_ISOLATION, it) }
                Toggle(
                    text.clearCookiesOnClose,
                    text.clearCookiesOnCloseHint,
                    state.on(PrivacyFlag.CLEAR_ON_CLOSE),
                    ink,
                    muted,
                ) { onToggle(PrivacyFlag.CLEAR_ON_CLOSE, it) }
                Toggle(
                    text.denySiteNotifications,
                    text.denySiteNotificationsHint,
                    state.on(PrivacyFlag.DENY_NOTIFICATIONS),
                    ink,
                    muted,
                ) { onToggle(PrivacyFlag.DENY_NOTIFICATIONS, it) }
                Toggle(
                    if (en) "HTTPS-Only Mode" else "وضع HTTPS-Only",
                    if (en) "Warn before opening any unencrypted HTTP site" else "يحذّرك قبل فتح أي موقع HTTP غير مشفّر",
                    httpsOnly,
                    ink,
                    muted,
                    onSetHttpsOnly,
                )
                Toggle(
                    if (en) "Hide preview in Recents" else "إخفاء المعاينة في التطبيقات الأخيرة",
                    if (en) "Blocks OS screenshots and Recent Apps thumbnails" else "يمنع ظهور لقطة المتصفح في قائمة التطبيقات الأخيرة",
                    hideRecents,
                    ink,
                    muted,
                    onSetHideRecents,
                )
            }

            Section(text.sectionSites, muted)
            Card(card) {
                val host = state.currentHost
                if (host == null) {
                    Text(text.allowListEmpty, color = muted, fontSize = 13.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(host, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (state.isPaused(host)) text.pausedUntil else text.pauseSite,
                                color = muted,
                                fontSize = 12.sp,
                            )
                        }
                        if (state.isAllowed(host)) {
                            SmallAction(text.removeSite, accent) { onRemoveSite(host) }
                        } else {
                            SmallAction(text.allowSite, accent) { onAllow() }
                        }
                        if (state.isPaused(host)) {
                            SmallAction(text.resumeSite, accent) { onResume(host) }
                        } else {
                            SmallAction(text.siteBroken, accent) { onPause() }
                        }
                    }
                    SmallAction(
                        if (en) "Clear cookies & storage for $host" else "مسح الكوكيز وبيانات $host بضغطة واحدة",
                        accent,
                    ) { onClearSiteData(host) }
                }
                state.allowList.forEach { allowed ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(allowed, color = ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        SmallAction(text.removeSite, muted) { onRemoveSite(allowed) }
                    }
                }
            }

            Section(if (en) "Site permissions & temporary grants" else "أذونات المواقع والأذونات المؤقتة", muted)
            Card(card) {
                val host = state.currentHost
                if (host != null) {
                    SitePermissionKind.entries.forEach { kind ->
                        val current = sitePermissions.firstOrNull {
                            it.host.equals(host.removePrefix("www."), ignoreCase = true) && it.kind == kind
                        }
                        val decision = current?.decision ?: PermissionDecision.ASK
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (en) kind.labelEn else kind.labelAr, color = ink, fontSize = 14.sp)
                                Text(
                                    (if (en) decision.labelEn else decision.labelAr) +
                                        if (current?.expiresAt != null) (if (en) " · temporary" else " · مؤقت") else "",
                                    color = muted,
                                    fontSize = 11.sp,
                                )
                            }
                            SmallAction(if (en) "Allow" else "سماح", accent) {
                                onSetSitePermission(host, kind, PermissionDecision.ALLOW, null)
                            }
                            SmallAction(if (en) "1h" else "ساعة", accent) {
                                onSetSitePermission(host, kind, PermissionDecision.ALLOW, 60L * 60_000L)
                            }
                            SmallAction(if (en) "Block" else "حظر", muted) {
                                onSetSitePermission(host, kind, PermissionDecision.BLOCK, null)
                            }
                        }
                    }
                } else if (sitePermissions.isEmpty()) {
                    Text(
                        if (en) "No custom site permissions saved yet." else "لسه مفيش أذونات مخصصة للمواقع.",
                        color = muted,
                        fontSize = 13.sp,
                    )
                }
                if (sitePermissions.isNotEmpty()) {
                    sitePermissions.take(10).forEach { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${entry.host} · ${if (en) entry.kind.labelEn else entry.kind.labelAr} (${if (en) entry.decision.labelEn else entry.decision.labelAr})",
                                color = ink,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            SmallAction(if (en) "Reset" else "إزالة", muted) {
                                onSetSitePermission(entry.host, entry.kind, PermissionDecision.ASK, null)
                            }
                        }
                    }
                }
            }

            Section(text.sectionNumbers, muted)
            Card(card) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(text.todayBlocked, color = muted, fontSize = 12.sp)
                        Text(
                            "${state.todayAds} · ${state.todayTrackers} · ${PrivacyUi.megabytes(state.todayBytes)} MB",
                            color = ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    SmallAction(text.resetNumbers, muted, onReset)
                }
                val week = state.weekly
                if (week == null || (week.ads == 0 && week.trackers == 0)) {
                    Text(text.noNumbersYet, color = muted, fontSize = 13.sp)
                } else {
                    Text(text.weeklyTitle, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${week.ads} ${text.weeklyAds} · ${week.trackers} ${text.weeklyTrackers}",
                        color = muted,
                        fontSize = 13.sp,
                    )
                    Text(
                        "${PrivacyUi.megabytes(week.bytes)} ${text.weeklySaved} · ${week.days} ${text.weeklyDays}",
                        color = muted,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(text.topSites, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    week.top.forEach { row -> SiteLine(row, ink, muted) }
                    Spacer(Modifier.height(4.dp))
                    Text(text.estimateNote, color = muted, fontSize = 11.sp)
                }
            }

            Section(text.topSites, muted)
            Card(card) {
                if (state.perSite.isEmpty()) {
                    Text(text.noNumbersYet, color = muted, fontSize = 13.sp)
                } else {
                    state.perSite.take(8).forEach { row -> SiteLine(row, ink, muted) }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Section(label: String, muted: Color) {
    Spacer(Modifier.height(16.dp))
    Text(label, color = muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Card(color: Color, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(color)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun Toggle(
    title: String,
    hint: String,
    checked: Boolean,
    ink: Color,
    muted: Color,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 15.sp)
            Text(hint, color = muted, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SmallAction(label: String, tint: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(label, color = tint, fontSize = 12.sp) }
}

@Composable
private fun SiteLine(row: SiteRow, ink: Color, muted: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(row.host, color = ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(
            "${row.total} · ${PrivacyUi.megabytes(row.bytes)} MB",
            color = muted,
            fontSize = 12.sp,
        )
    }
}
