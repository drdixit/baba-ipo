package com.babaipo.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF24438F), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE4FF), onPrimaryContainer = Color(0xFF0B235F),
    secondaryContainer = Color(0xFFDCE4FF), onSecondaryContainer = Color(0xFF0B235F),
    background = Color(0xFFFBFBFD), onBackground = Color(0xFF17191F),
    surface = Color(0xFFFBFBFD), onSurface = Color(0xFF17191F),
    onSurfaceVariant = Color(0xFF50566A),
    surfaceContainer = Color(0xFFF0F2F8), surfaceContainerHigh = Color(0xFFE9ECF4), surfaceContainerHighest = Color(0xFFE2E6F0),
    outline = Color(0xFF747A8E), outlineVariant = Color(0xFFDDE0EA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB4C5FF), onPrimary = Color(0xFF0B2A72),
    primaryContainer = Color(0xFF263F85), onPrimaryContainer = Color(0xFFDCE4FF),
    secondaryContainer = Color(0xFF263F85), onSecondaryContainer = Color(0xFFDCE4FF),
    background = Color(0xFF111318), onBackground = Color(0xFFE4E6EE),
    surface = Color(0xFF111318), onSurface = Color(0xFFE4E6EE),
    onSurfaceVariant = Color(0xFFB3B9CB),
    surfaceContainer = Color(0xFF1C1F27), surfaceContainerHigh = Color(0xFF262A33), surfaceContainerHighest = Color(0xFF31353F),
    outline = Color(0xFF8B91A5), outlineVariant = Color(0xFF31353F),
)

/** Green and red mean gain and loss, and nothing else. */
data class MoneyColors(val gain: Color, val loss: Color)

private val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(Color.Unspecified, Color.Unspecified) }
val moneyColors: MoneyColors @Composable get() = LocalMoneyColors.current

private val Type = Typography().run {
    // Equal-width digits so prices line up.
    copy(
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        bodyLarge = bodyLarge.copy(fontFeatureSettings = "tnum", letterSpacing = 0.1.sp),
        bodyMedium = bodyMedium.copy(fontFeatureSettings = "tnum", letterSpacing = 0.1.sp),
    )
}

@Composable
fun BabaIpoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val money = if (dark) MoneyColors(Color(0xFF7BD99B), Color(0xFFFFB3AC)) else MoneyColors(Color(0xFF176B39), Color(0xFFB3261E))
    CompositionLocalProvider(LocalMoneyColors provides money) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
    }
}
