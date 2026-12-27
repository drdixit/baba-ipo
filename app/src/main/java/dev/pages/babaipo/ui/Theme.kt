package dev.pages.babaipo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.pages.babaipo.R
import kotlinx.coroutines.launch

// background = page, surface = card, surfaceContainer = panel inside a card,
// primary = tappable text, primaryContainer = filled button.
private val Light = lightColorScheme(
    primary = Color(0xFF0A69D8), onPrimary = Color.White,
    primaryContainer = Color(0xFF0A69D8), onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFFDCEBFD), onSecondaryContainer = Color(0xFF064B9E),
    background = Color(0xFFF2F2F7), onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    onSurfaceVariant = Color(0xFF67676C),
    surfaceContainer = Color(0xFFF2F2F7), surfaceContainerHigh = Color.White,
    outlineVariant = Color(0xFFD8D8DC),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF409CFF), onPrimary = Color.Black,
    primaryContainer = Color(0xFF0A69D8), onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF12304F), onSecondaryContainer = Color(0xFFA9D2FF),
    background = Color.Black, onBackground = Color.White,
    surface = Color(0xFF1C1C1E), onSurface = Color.White,
    onSurfaceVariant = Color(0xFFA1A1A7),
    surfaceContainer = Color(0xFF2C2C2E), surfaceContainerHigh = Color(0xFF2C2C2E),
    outlineVariant = Color(0xFF38383A),
)

data class ExtraColors(
    /** Green and red amounts mean gain and loss, and nothing else. */
    val gain: Color,
    val loss: Color,
    val switchOn: Color,
    val switchOff: Color,
    val segmentTrack: Color,
    val segmentThumb: Color,
)

private val LightExtra = ExtraColors(
    gain = Color(0xFF1F7A36), loss = Color(0xFFD70015),
    switchOn = Color(0xFF34C759), switchOff = Color(0xFFD1D1D6),
    segmentTrack = Color(0xFFE3E3E9), segmentThumb = Color.White,
)
private val DarkExtra = ExtraColors(
    gain = Color(0xFF30D158), loss = Color(0xFFFF6961),
    switchOn = Color(0xFF30D158), switchOff = Color(0xFF48484A),
    segmentTrack = Color(0xFF1C1C1E), segmentThumb = Color(0xFF5B5B60),
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtra }
val extraColors: ExtraColors @Composable get() = LocalExtraColors.current

@OptIn(ExperimentalTextApi::class)
private val Inter = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.inter, it, variationSettings = FontVariation.Settings(it, FontStyle.Normal))
    },
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, spacing: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.sp,
    fontFeatureSettings = "tnum", // Equal-width digits so prices line up.
)

private val Type = Typography(
    headlineLarge = style(32, 38, FontWeight.Bold, -0.7),
    headlineSmall = style(26, 32, FontWeight.Bold, -0.4),
    titleLarge = style(20, 25, FontWeight.SemiBold, -0.3),
    titleMedium = style(17, 22, FontWeight.SemiBold, -0.2),
    titleSmall = style(15, 20, FontWeight.SemiBold, -0.1),
    bodyLarge = style(17, 22, spacing = -0.2),
    bodyMedium = style(15, 20, spacing = -0.1),
    bodySmall = style(13, 18),
    labelLarge = style(17, 22, FontWeight.SemiBold, -0.2),
    labelMedium = style(14, 18, FontWeight.Medium, -0.1),
)

/** Pressed or focused rows darken evenly instead of rippling. */
private object Highlight : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = HighlightNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 1
}

private class HighlightNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val press = Animatable(0f)
    private var focused by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> launch { press.snapTo(1f) }
                    // Fading out keeps even a very quick tap visible.
                    is PressInteraction.Release, is PressInteraction.Cancel -> launch { press.animateTo(0f, tween(250)) }
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val strength = if (focused) 1f else press.value
        if (strength > 0f) drawRect(Color.Gray.copy(alpha = 0.18f * strength))
    }
}

@Composable
fun BabaIpoTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type) {
        CompositionLocalProvider(
            LocalExtraColors provides if (dark) DarkExtra else LightExtra,
            LocalIndication provides Highlight,
            content = content,
        )
    }
}
