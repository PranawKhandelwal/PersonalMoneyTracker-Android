package com.personalmoneytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.personalmoneytracker.data.preferences.GlassIntensity
import com.personalmoneytracker.domain.model.ThemeMode

@Immutable
data class SemanticFinanceColors(
    val receiveText: Color,
    val receiveContainer: Color,
    val oweText: Color,
    val oweContainer: Color,
    val settledText: Color,
    val settledContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroText: Color,
    val heroSubtext: Color,
    val heroChipBg: Color,
    val heroReceiveText: Color,
    val heroOweText: Color,
    val isDark: Boolean
)

val LocalFinanceColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        receiveText = ReceiveGreenLight,
        receiveContainer = ReceiveContainerLight,
        oweText = OweRedLight,
        oweContainer = OweContainerLight,
        settledText = SettledNeutralLight,
        settledContainer = SettledContainerLight,
        heroStart = HeroStartLight,
        heroEnd = HeroEndLight,
        heroText = HeroTextLight,
        heroSubtext = HeroSubtextLight,
        heroChipBg = HeroChipBgLight,
        heroReceiveText = HeroReceiveLight,
        heroOweText = HeroOweLight,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight,
    error = OweRedLight,
    onError = Color.White,
    errorContainer = OweContainerLight,
    onErrorContainer = Color(0xFF5D1710),
    tertiary = AccentWarmLight,
    onTertiary = Color.White,
    tertiaryContainer = AccentWarmContainerLight,
    onTertiaryContainer = OnAccentWarmContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark,
    error = OweRedDark,
    onError = Color(0xFF47100B),
    errorContainer = OweContainerDark,
    onErrorContainer = Color(0xFFFFDAD5),
    tertiary = AccentWarmDark,
    onTertiary = Color(0xFF3E2204),
    tertiaryContainer = AccentWarmContainerDark,
    onTertiaryContainer = OnAccentWarmContainerDark
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun PersonalMoneyTrackerTheme(
    display: com.personalmoneytracker.data.preferences.DisplayOptions = com.personalmoneytracker.data.preferences.DisplayOptions(),
    themeMode: ThemeMode = ThemeMode.LIGHT,
    glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    reducedTransparency: Boolean = false,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val base = if (isDark) DarkColorScheme else LightColorScheme
    val tint = Color(0xff000000L or display.accent.toLong(16))
    var primary = tint
    while (if (isDark) primary.luminance() < .42f else primary.luminance() > .15f) {
        primary = lerp(primary, if (isDark) Color.White else Color.Black, .10f)
    }
    val foreground = if (isDark) Color.Black else Color.White
    val colorScheme = base.copy(
        primary = primary, onPrimary = foreground,
        primaryContainer = lerp(base.surface, tint, if (isDark) .24f else .13f),
        onPrimaryContainer = base.onSurface,
        surfaceTint = primary,
        background = lerp(base.surface, tint, .035f),
        surfaceVariant = lerp(base.surface, tint, .085f),
        onSurfaceVariant = if (highContrast) base.onSurface else base.onSurfaceVariant,
        outline = if (highContrast) base.onSurfaceVariant else base.outline
    )
    val device = LocalDensity.current
    val density = Density(device.density * display.density / 100f, device.fontScale * display.font / display.density)

    val financeColors = if (isDark) {
        SemanticFinanceColors(
            receiveText = ReceiveGreenDark,
            receiveContainer = ReceiveContainerDark,
            oweText = OweRedDark,
            oweContainer = OweContainerDark,
            settledText = SettledNeutralDark,
            settledContainer = SettledContainerDark,
            heroStart = HeroStartDark,
            heroEnd = HeroEndDark,
            heroText = HeroTextDark,
            heroSubtext = HeroSubtextDark,
            heroChipBg = HeroChipBgDark,
            heroReceiveText = HeroReceiveDark,
            heroOweText = HeroOweDark,
            isDark = true
        )
    } else {
        SemanticFinanceColors(
            receiveText = ReceiveGreenLight,
            receiveContainer = ReceiveContainerLight,
            oweText = OweRedLight,
            oweContainer = OweContainerLight,
            settledText = SettledNeutralLight,
            settledContainer = SettledContainerLight,
            heroStart = HeroStartLight,
            heroEnd = HeroEndLight,
            heroText = HeroTextLight,
            heroSubtext = HeroSubtextLight,
            heroChipBg = HeroChipBgLight,
            heroReceiveText = HeroReceiveLight,
            heroOweText = HeroOweLight,
            isDark = false
        )
    }

    CompositionLocalProvider(
        LocalDensity provides density,
        LocalFinanceColors provides financeColors,
        LocalGlassAppearance provides GlassAppearance(glassIntensity, reducedTransparency, highContrast)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
