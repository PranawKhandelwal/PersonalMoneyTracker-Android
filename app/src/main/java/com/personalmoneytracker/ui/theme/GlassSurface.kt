package com.personalmoneytracker.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.data.preferences.GlassIntensity

@Immutable
data class GlassAppearance(
    val intensity: GlassIntensity = GlassIntensity.BALANCED,
    val reducedTransparency: Boolean = false,
    val highContrast: Boolean = false
)

val LocalGlassAppearance = staticCompositionLocalOf { GlassAppearance() }

/** Translucent floating surface tuned for both light and dark modes with crisp hairline edges. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalGlassAppearance.current
    val finance = LocalFinanceColors.current
    val scheme = MaterialTheme.colorScheme
    val alpha = when {
        appearance.reducedTransparency || appearance.highContrast -> 1f
        else -> when (appearance.intensity) {
            GlassIntensity.CLEAR -> if (finance.isDark) 0.78f else 0.76f
            GlassIntensity.BALANCED -> if (finance.isDark) 0.90f else 0.90f
            GlassIntensity.TINTED -> 0.96f
        }
    }
    val topHighlight = if (finance.isDark) {
        Color.White.copy(alpha = if (appearance.highContrast) 0.28f else 0.12f)
    } else {
        Color.White.copy(alpha = if (appearance.highContrast) 0.95f else 0.85f)
    }
    val edgeBrush = Brush.verticalGradient(
        colors = listOf(
            topHighlight,
            scheme.outline.copy(alpha = if (appearance.highContrast) 0.9f else 0.55f)
        )
    )
    Surface(
        modifier = modifier,
        shape = shape,
        color = scheme.surface.copy(alpha = alpha),
        contentColor = scheme.onSurface,
        border = BorderStroke(if (appearance.highContrast) 1.2.dp else 0.9.dp, edgeBrush),
        shadowElevation = if (appearance.highContrast) 0.dp else shadowElevation
    ) {
        Box(content = content)
    }
}
