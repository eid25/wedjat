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
import com.eid.wedjat.ui.model.PrivacyFlag
import com.eid.wedjat.ui.model.PrivacyUi
import com.eid.wedjat.ui.model.SiteRow
import com.eid.wedjat.ui.text.PrivacyText
import androidx.compose.foundation.layout.heightIn
import com.eid.wedjat.ui.a11y.a11yGroup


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
                TextButton(onClick = onBack) { Text(text.back, color = accent, fontSize = 15.sp) }
                Spacer(Modifier.weight(1f))
                Text(text.title, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
            }

            Section(text.sectionSites, muted)
            Card(card) {
                val host = state.currentHost
                if (host == null) {
                    Text(text.allowListEmpty, color = muted, fontSize = 14.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(host, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (state.isPaused(host)) text.pausedUntil else text.pauseSite,
                                color = muted,
                                fontSize = 13.sp,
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
                }
                state.allowList.forEach { allowed ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(allowed, color = ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        SmallAction(text.removeSite, muted) { onRemoveSite(allowed) }
                    }
                }
            }

            Section(text.sectionNumbers, muted)
            Card(card) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(text.todayBlocked, color = muted, fontSize = 13.sp)
                        Text(
                            "${state.todayAds} · ${state.todayTrackers} · ${PrivacyUi.megabytes(state.todayBytes)} MB",
                            color = ink,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    SmallAction(text.resetNumbers, muted, onReset)
                }
                val week = state.weekly
                if (week == null || (week.ads == 0 && week.trackers == 0)) {
                    Text(text.noNumbersYet, color = muted, fontSize = 14.sp)
                } else {
                    Text(text.weeklyTitle, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${week.ads} ${text.weeklyAds} · ${week.trackers} ${text.weeklyTrackers}",
                        color = muted,
                        fontSize = 14.sp,
                    )
                    Text(
                        "${PrivacyUi.megabytes(week.bytes)} ${text.weeklySaved} · ${week.days} ${text.weeklyDays}",
                        color = muted,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(text.topSites, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    week.top.forEach { row -> SiteLine(row, ink, muted) }
                    Spacer(Modifier.height(4.dp))
                    Text(text.estimateNote, color = muted, fontSize = 12.sp)
                }
            }

            Section(text.topSites, muted)
            Card(card) {
                if (state.perSite.isEmpty()) {
                    Text(text.noNumbersYet, color = muted, fontSize = 14.sp)
                } else {
                    state.perSite.take(8).forEach { row -> SiteLine(row, ink, muted) }
                }
            }
            Spacer(Modifier.heightIn(min = 28.dp))
        }
    }
}

@Composable
private fun Section(label: String, muted: Color) {
    Spacer(Modifier.height(16.dp))
    Text(label, color = muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
    Row(modifier = Modifier.a11yGroup(title), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 16.sp)
            Text(hint, color = muted, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SmallAction(label: String, tint: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(label, color = tint, fontSize = 13.sp) }
}

@Composable
private fun SiteLine(row: SiteRow, ink: Color, muted: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(row.host, color = ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            "${row.total} · ${PrivacyUi.megabytes(row.bytes)} MB",
            color = muted,
            fontSize = 13.sp,
        )
    }
}
