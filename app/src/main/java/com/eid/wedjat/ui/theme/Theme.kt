package com.eid.wedjat.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Brand pigments from the Wedjat identity, used when Material You is off.
 */
object WedjatPalette {
    val Lapis = Color(0xFF1F3A7A)
    val Turquoise = Color(0xFF12A3A0)
    val Gold = Color(0xFFC99A2E)
    val Limestone = Color(0xFFE8E6DF)
    val Carnelian = Color(0xFFB3472D)
    val Kohl = Color(0xFF15171D)
}

@Composable
fun WedjatTheme(
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        dark -> darkColorScheme(
            primary = WedjatPalette.Turquoise,
            onPrimary = WedjatPalette.Kohl,
            secondary = WedjatPalette.Gold,
            onSecondary = WedjatPalette.Kohl,
            tertiary = WedjatPalette.Carnelian,
            background = WedjatPalette.Kohl,
            onBackground = WedjatPalette.Limestone,
            surface = Color(0xFF1C1F26),
            onSurface = WedjatPalette.Limestone,
            surfaceVariant = Color(0xFF262A33),
            onSurfaceVariant = Color(0xFF9AA0AC),
            outline = Color(0xFF3A404C),
        )

        else -> lightColorScheme(
            primary = WedjatPalette.Lapis,
            onPrimary = Color.White,
            secondary = WedjatPalette.Gold,
            onSecondary = Color.White,
            tertiary = WedjatPalette.Carnelian,
            background = WedjatPalette.Limestone,
            onBackground = Color(0xFF14161A),
            surface = Color(0xFFF7F5EF),
            onSurface = Color(0xFF14161A),
            surfaceVariant = Color(0xFFEFEDE6),
            onSurfaceVariant = Color(0xFF5B5F68),
            outline = Color(0xFFC9C6BC),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
