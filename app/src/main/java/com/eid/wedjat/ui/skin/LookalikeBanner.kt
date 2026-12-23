package com.eid.wedjat.ui.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.LookalikeUi
import com.eid.wedjat.ui.theme.Almarai
import com.eid.wedjat.ui.a11y.a11yTap
import androidx.compose.foundation.layout.heightIn

/**
 * The card that stops a page from loading when its address is a step away from a
 * site people trust. Nothing loads until the user answers.
 */
@Composable
internal fun LookalikeBanner(
    warning: LookalikeUi,
    actions: BrowserActions,
    palette: WedjatColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.fill)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "الموقع ده مش ${warning.looksLike}",
            color = palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 17.sp,
        )
        Text(
            text = "${warning.host} شبه ${warning.looksLike}. ممكن يكون موقع مزيف بياخد بياناتك.",
            color = palette.secondary,
            fontFamily = Almarai,
            fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.ink)
                    .a11yTap { actions.cancelLookalike() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "رجوع",
                    color = palette.ground,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.fill)
                    .a11yTap { actions.continueToLookalike() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "افتحه على أي حال",
                    color = palette.ink,
                    fontFamily = Almarai,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}
