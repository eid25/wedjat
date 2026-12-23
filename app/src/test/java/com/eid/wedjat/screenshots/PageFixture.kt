package com.eid.wedjat.screenshots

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Stand-in for a web page, drawn where GeckoView would be. It is deliberately
 * shaped like the pages that broke: a site header pinned to the very top (it is
 * what ends up under the status bar) and a text box the user types in.
 */
enum class PageKind {
    /** Chat site: the text box sits at the bottom of the screen. */
    CHAT,

    /** Form site: the text box sits around 40% of the height. */
    FORM,
}

object PageColors {
    val paper = Color(0xFFFFFFFF)
    val header = Color(0xFF141A2B)
    val ink = Color(0xFF9AA3B2)
    val line = Color(0xFFDDE2EA)
    val field = Color(0xFFF1F3F8)
    val fieldEdge = Color(0xFFB4BDCC)
    val accent = Color(0xFF4C6FFF)

    /** The same two colours as raw ARGB, for finding the page's furniture in a PNG. */
    val HEADER_ARGB: Int = 0xFF141A2B.toInt()
    val FIELD_ARGB: Int = 0xFFF1F3F8.toInt()
}

@Composable
fun PageFixture(kind: PageKind, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(PageColors.paper)) {
        SiteHeader()
        if (kind == PageKind.FORM) {
            Box(Modifier.fillMaxWidth().weight(0.42f)) { BodyLines(Modifier.fillMaxSize()) }
            InputBox()
            Box(Modifier.fillMaxWidth().weight(0.58f)) { BodyLines(Modifier.fillMaxSize()) }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f)) { BodyLines(Modifier.fillMaxSize()) }
            InputBox()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SiteHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).background(PageColors.header)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(PageColors.accent))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(110.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(PageColors.ink))
        Spacer(Modifier.weight(1f))
        repeat(2) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(PageColors.ink))
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
private fun BodyLines(modifier: Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(7) { i ->
            Box(
                Modifier.fillMaxWidth(if (i % 3 == 2) 0.62f else 0.94f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(PageColors.line),
            )
        }
    }
}

@Composable
private fun InputBox() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(PageColors.field),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(20.dp))
        Box(Modifier.width(150.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(PageColors.fieldEdge))
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(38.dp).clip(CircleShape).background(PageColors.accent))
        Spacer(Modifier.width(9.dp))
    }
}
