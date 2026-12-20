package com.personal.finanzas.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.personal.finanzas.data.ThemeMode
import com.personal.finanzas.data.ThemePalette

@Immutable
data class FinExtraColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val receivable: Color,
    val receivableContainer: Color,
    val onReceivableContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroOn: Color,
    val heroMuted: Color,
    val heroAccent: Color
)

@Immutable
data class FinPaletteVariant(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroAccent: Color,
    val heroMuted: Color,
    val heroOn: Color = Color(0xFFF7FCF4)
)

@Immutable
data class FinPaletteSpec(
    val light: FinPaletteVariant,
    val dark: FinPaletteVariant
)

private val FOREST_LIGHT = FinPaletteVariant(
    primary = Color(0xFF0F3D2E), onPrimary = Color(0xFFF7FFF2),
    primaryContainer = Color(0xFFD7EEDD), onPrimaryContainer = Color(0xFF0B2A20),
    secondary = Color(0xFF4F6B1F), onSecondary = Color(0xFFF8FFE8),
    secondaryContainer = Color(0xFFDDF3B5), onSecondaryContainer = Color(0xFF1C2A0B),
    tertiary = Color(0xFFA35F24), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE0C7), onTertiaryContainer = Color(0xFF3A1C00),
    heroStart = Color(0xFF0F3D2E), heroEnd = Color(0xFF1E5E47),
    heroAccent = Color(0xFFC7F27A), heroMuted = Color(0xFFBFD9CB), heroOn = Color(0xFFF7FCF4)
)

private val FOREST_DARK = FinPaletteVariant(
    primary = Color(0xFF9BE7C0), onPrimary = Color(0xFF06301F),
    primaryContainer = Color(0xFF1B4D3A), onPrimaryContainer = Color(0xFFC7F2DA),
    secondary = Color(0xFFC7E88F), onSecondary = Color(0xFF26360B),
    secondaryContainer = Color(0xFF3A4D1F), onSecondaryContainer = Color(0xFFE2F7C2),
    tertiary = Color(0xFFF2B77C), onTertiary = Color(0xFF472400),
    tertiaryContainer = Color(0xFF5D3A17), onTertiaryContainer = Color(0xFFFFDDBE),
    heroStart = Color(0xFF133F30), heroEnd = Color(0xFF1F5C45),
    heroAccent = Color(0xFFC7F27A), heroMuted = Color(0xFFB9D7C8), heroOn = Color(0xFFF7FCF4)
)

private val OCEAN_LIGHT = FinPaletteVariant(
    primary = Color(0xFF0B3B60), onPrimary = Color(0xFFF5FAFF),
    primaryContainer = Color(0xFFD3E7F5), onPrimaryContainer = Color(0xFF05263D),
    secondary = Color(0xFF1F6F7A), onSecondary = Color(0xFFF2FCFD),
    secondaryContainer = Color(0xFFC7ECEF), onSecondaryContainer = Color(0xFF06343A),
    tertiary = Color(0xFFA8551C), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE1C8), onTertiaryContainer = Color(0xFF3C1B00),
    heroStart = Color(0xFF0B3555), heroEnd = Color(0xFF145C7A),
    heroAccent = Color(0xFF8FE3F2), heroMuted = Color(0xFFB4D5E6), heroOn = Color(0xFFF5FBFF)
)

private val OCEAN_DARK = FinPaletteVariant(
    primary = Color(0xFF8ED4F2), onPrimary = Color(0xFF052F45),
    primaryContainer = Color(0xFF144866), onPrimaryContainer = Color(0xFFC7E9F9),
    secondary = Color(0xFF83D4D9), onSecondary = Color(0xFF06363A),
    secondaryContainer = Color(0xFF1E4B50), onSecondaryContainer = Color(0xFFC5EEF0),
    tertiary = Color(0xFFF1B27F), onTertiary = Color(0xFF4B2500),
    tertiaryContainer = Color(0xFF5D3A17), onTertiaryContainer = Color(0xFFFFDDBE),
    heroStart = Color(0xFF0C3550), heroEnd = Color(0xFF165B75),
    heroAccent = Color(0xFF9BE7F2), heroMuted = Color(0xFFB0D1E1), heroOn = Color(0xFFF5FBFF)
)

private val PLUM_LIGHT = FinPaletteVariant(
    primary = Color(0xFF5B235F), onPrimary = Color(0xFFFFF7FF),
    primaryContainer = Color(0xFFF3D9F5), onPrimaryContainer = Color(0xFF35103A),
    secondary = Color(0xFF8A4B5E), onSecondary = Color(0xFFFFF7F8),
    secondaryContainer = Color(0xFFFADCE3), onSecondaryContainer = Color(0xFF451423),
    tertiary = Color(0xFF7A5A12), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF5E2AF), onTertiaryContainer = Color(0xFF2C2100),
    heroStart = Color(0xFF4A1D50), heroEnd = Color(0xFF6E2D6D),
    heroAccent = Color(0xFFF3C4E8), heroMuted = Color(0xFFDDBFDD), heroOn = Color(0xFFFFF8FE)
)

private val PLUM_DARK = FinPaletteVariant(
    primary = Color(0xFFE6B3EA), onPrimary = Color(0xFF3A0F40),
    primaryContainer = Color(0xFF54245A), onPrimaryContainer = Color(0xFFF6D7F8),
    secondary = Color(0xFFF0B6C5), onSecondary = Color(0xFF4B1B2A),
    secondaryContainer = Color(0xFF5E2A3B), onSecondaryContainer = Color(0xFFFADCE3),
    tertiary = Color(0xFFE6CF8E), onTertiary = Color(0xFF3C2F00),
    tertiaryContainer = Color(0xFF56450F), onTertiaryContainer = Color(0xFFF5E2AF),
    heroStart = Color(0xFF3F1945), heroEnd = Color(0xFF612B63),
    heroAccent = Color(0xFFF3C4E8), heroMuted = Color(0xFFD7B9D7), heroOn = Color(0xFFFFF8FE)
)

private val TERRACOTTA_LIGHT = FinPaletteVariant(
    primary = Color(0xFF8A3D24), onPrimary = Color(0xFFFFF7F3),
    primaryContainer = Color(0xFFF8DCCF), onPrimaryContainer = Color(0xFF42180A),
    secondary = Color(0xFF5C6B3A), onSecondary = Color(0xFFF9FFEE),
    secondaryContainer = Color(0xFFE1EBC5), onSecondaryContainer = Color(0xFF222D09),
    tertiary = Color(0xFF2F6B6B), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC9E9E7), onTertiaryContainer = Color(0xFF0B3434),
    heroStart = Color(0xFF7A3420), heroEnd = Color(0xFFA85235),
    heroAccent = Color(0xFFFFD59E), heroMuted = Color(0xFFE7C4B6), heroOn = Color(0xFFFFF9F5)
)

private val TERRACOTTA_DARK = FinPaletteVariant(
    primary = Color(0xFFFFB59C), onPrimary = Color(0xFF55200D),
    primaryContainer = Color(0xFF6E2D18), onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFC7D7A3), onSecondary = Color(0xFF2D3A15),
    secondaryContainer = Color(0xFF404E25), onSecondaryContainer = Color(0xFFE1EBC5),
    tertiary = Color(0xFF8FCFCC), onTertiary = Color(0xFF0B3434),
    tertiaryContainer = Color(0xFF255352), onTertiaryContainer = Color(0xFFC9E9E7),
    heroStart = Color(0xFF6B2E1B), heroEnd = Color(0xFF93462D),
    heroAccent = Color(0xFFFFD59E), heroMuted = Color(0xFFE0BCAE), heroOn = Color(0xFFFFF9F5)
)

private val ROSE_LIGHT = FinPaletteVariant(
    primary = Color(0xFF8E2A4A), onPrimary = Color(0xFFFFF7F9),
    primaryContainer = Color(0xFFF9D6E0), onPrimaryContainer = Color(0xFF3F0A1C),
    secondary = Color(0xFF7A4E7D), onSecondary = Color(0xFFFFF7FE),
    secondaryContainer = Color(0xFFEEDDF0), onSecondaryContainer = Color(0xFF311733),
    tertiary = Color(0xFF8A5A1C), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF6E0C2), onTertiaryContainer = Color(0xFF352000),
    heroStart = Color(0xFF7A2140), heroEnd = Color(0xFFA44462),
    heroAccent = Color(0xFFFFC6D8), heroMuted = Color(0xFFE6BECB), heroOn = Color(0xFFFFF8FA)
)

private val ROSE_DARK = FinPaletteVariant(
    primary = Color(0xFFFFB1C8), onPrimary = Color(0xFF5B1130),
    primaryContainer = Color(0xFF7A2445), onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFFDCC0DF), onSecondary = Color(0xFF3E2440),
    secondaryContainer = Color(0xFF573A59), onSecondaryContainer = Color(0xFFEEDDF0),
    tertiary = Color(0xFFF0C68F), onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF5E4318), onTertiaryContainer = Color(0xFFF6E0C2),
    heroStart = Color(0xFF6B1E3A), heroEnd = Color(0xFF923B58),
    heroAccent = Color(0xFFFFC6D8), heroMuted = Color(0xFFE0B9C5), heroOn = Color(0xFFFFF8FA)
)

private val SLATE_LIGHT = FinPaletteVariant(
    primary = Color(0xFF2F3A44), onPrimary = Color(0xFFF7FAFC),
    primaryContainer = Color(0xFFDCE3EA), onPrimaryContainer = Color(0xFF18222B),
    secondary = Color(0xFF55636F), onSecondary = Color(0xFFF7FAFC),
    secondaryContainer = Color(0xFFE0E6EB), onSecondaryContainer = Color(0xFF1E2932),
    tertiary = Color(0xFF7A5B2A), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF0DFC2), onTertiaryContainer = Color(0xFF33240A),
    heroStart = Color(0xFF232D35), heroEnd = Color(0xFF3E4D5A),
    heroAccent = Color(0xFFD7E3EC), heroMuted = Color(0xFFB9C5CF), heroOn = Color(0xFFF8FAFC)
)

private val SLATE_DARK = FinPaletteVariant(
    primary = Color(0xFFC5D2DD), onPrimary = Color(0xFF1F2A33),
    primaryContainer = Color(0xFF3A4854), onPrimaryContainer = Color(0xFFDCE3EA),
    secondary = Color(0xFFB4C2CD), onSecondary = Color(0xFF23303A),
    secondaryContainer = Color(0xFF3F4D59), onSecondaryContainer = Color(0xFFE0E6EB),
    tertiary = Color(0xFFE2C38D), onTertiary = Color(0xFF402D05),
    tertiaryContainer = Color(0xFF57421B), onTertiaryContainer = Color(0xFFF0DFC2),
    heroStart = Color(0xFF222C34), heroEnd = Color(0xFF3B4A57),
    heroAccent = Color(0xFFD7E3EC), heroMuted = Color(0xFFB4C1CC), heroOn = Color(0xFFF8FAFC)
)

fun paletteSpec(palette: ThemePalette): FinPaletteSpec = when (palette) {
    ThemePalette.FOREST -> FinPaletteSpec(FOREST_LIGHT, FOREST_DARK)
    ThemePalette.OCEAN -> FinPaletteSpec(OCEAN_LIGHT, OCEAN_DARK)
    ThemePalette.PLUM -> FinPaletteSpec(PLUM_LIGHT, PLUM_DARK)
    ThemePalette.TERRACOTTA -> FinPaletteSpec(TERRACOTTA_LIGHT, TERRACOTTA_DARK)
    ThemePalette.ROSE -> FinPaletteSpec(ROSE_LIGHT, ROSE_DARK)
    ThemePalette.SLATE -> FinPaletteSpec(SLATE_LIGHT, SLATE_DARK)
}

/** Colores para las muestras del selector de paleta: (principal, acento). */
fun paletteSwatchColors(palette: ThemePalette, darkTheme: Boolean): Pair<Color, Color> {
    val variant = if (darkTheme) paletteSpec(palette).dark else paletteSpec(palette).light
    return variant.primary to variant.heroAccent
}

private fun FinExtraColors.withHero(variant: FinPaletteVariant): FinExtraColors = copy(
    heroStart = variant.heroStart,
    heroEnd = variant.heroEnd,
    heroOn = variant.heroOn,
    heroMuted = variant.heroMuted,
    heroAccent = variant.heroAccent
)

private val LightExtraColors = FinExtraColors(
    success = Color(0xFF1C7A54),
    successContainer = Color(0xFFDDF3E6),
    onSuccessContainer = Color(0xFF0D3B26),
    warning = Color(0xFF8A5208),
    warningContainer = Color(0xFFFFE9C3),
    onWarningContainer = Color(0xFF3D2500),
    receivable = Color(0xFF1F6F8B),
    receivableContainer = Color(0xFFDBF1F8),
    onReceivableContainer = Color(0xFF0B3644),
    heroStart = Color(0xFF0F3D2E),
    heroEnd = Color(0xFF1E5E47),
    heroOn = Color(0xFFF7FCF4),
    heroMuted = Color(0xFFBFD9CB),
    heroAccent = Color(0xFFC7F27A)
)

private val DarkExtraColors = FinExtraColors(
    success = Color(0xFF7FE0B0),
    successContainer = Color(0xFF173D2D),
    onSuccessContainer = Color(0xFFC7F2DA),
    warning = Color(0xFFF4C26B),
    warningContainer = Color(0xFF493716),
    onWarningContainer = Color(0xFFFFDDB0),
    receivable = Color(0xFF7CC7E8),
    receivableContainer = Color(0xFF163847),
    onReceivableContainer = Color(0xFFC5ECFA),
    heroStart = Color(0xFF133F30),
    heroEnd = Color(0xFF1F5C45),
    heroOn = Color(0xFFF7FCF4),
    heroMuted = Color(0xFFB9D7C8),
    heroAccent = Color(0xFFC7F27A)
)

val LocalFinColors = staticCompositionLocalOf { LightExtraColors }

object FinTheme {
    val colors: FinExtraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFinColors.current
}

private fun lightSchemeFor(v: FinPaletteVariant) = lightColorScheme(
    primary = v.primary,
    onPrimary = v.onPrimary,
    primaryContainer = v.primaryContainer,
    onPrimaryContainer = v.onPrimaryContainer,
    secondary = v.secondary,
    onSecondary = v.onSecondary,
    secondaryContainer = v.secondaryContainer,
    onSecondaryContainer = v.onSecondaryContainer,
    tertiary = v.tertiary,
    onTertiary = v.onTertiary,
    tertiaryContainer = v.tertiaryContainer,
    onTertiaryContainer = v.onTertiaryContainer,
    background = Color(0xFFF6F4EE),
    onBackground = Color(0xFF17201C),
    surface = Color(0xFFFFFEFA),
    onSurface = Color(0xFF17201C),
    surfaceVariant = Color(0xFFE9E6DD),
    onSurfaceVariant = Color(0xFF5B625D),
    outline = Color(0xFF8B918C),
    outlineVariant = Color(0xFFD9D6CD),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2B332E),
    inverseOnSurface = Color(0xFFEEF2ED),
    inversePrimary = Color(0xFF9BE7C0),
    surfaceTint = v.primary,
    surfaceBright = Color(0xFFFFFEFA),
    surfaceDim = Color(0xFFDCD9D0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCFAF5),
    surfaceContainer = Color(0xFFF1EEE6),
    surfaceContainerHigh = Color(0xFFEBE8DF),
    surfaceContainerHighest = Color(0xFFE5E1D8)
)

private fun darkSchemeFor(v: FinPaletteVariant) = darkColorScheme(
    primary = v.primary,
    onPrimary = v.onPrimary,
    primaryContainer = v.primaryContainer,
    onPrimaryContainer = v.onPrimaryContainer,
    secondary = v.secondary,
    onSecondary = v.onSecondary,
    secondaryContainer = v.secondaryContainer,
    onSecondaryContainer = v.onSecondaryContainer,
    tertiary = v.tertiary,
    onTertiary = v.onTertiary,
    tertiaryContainer = v.tertiaryContainer,
    onTertiaryContainer = v.onTertiaryContainer,
    background = Color(0xFF0B1310),
    onBackground = Color(0xFFE5ECE7),
    surface = Color(0xFF111C17),
    onSurface = Color(0xFFE5ECE7),
    surfaceVariant = Color(0xFF1B2922),
    onSurfaceVariant = Color(0xFFB7C4BB),
    outline = Color(0xFF819087),
    outlineVariant = Color(0xFF2B3A32),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE5ECE7),
    inverseOnSurface = Color(0xFF17201C),
    inversePrimary = Color(0xFF0F3D2E),
    surfaceTint = v.primary,
    surfaceBright = Color(0xFF28362F),
    surfaceDim = Color(0xFF0B1310),
    surfaceContainerLowest = Color(0xFF07100C),
    surfaceContainerLow = Color(0xFF0E1713),
    surfaceContainer = Color(0xFF151F1A),
    surfaceContainerHigh = Color(0xFF1B2721),
    surfaceContainerHighest = Color(0xFF223029)
)

val FinTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 42.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 28.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

val FinShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun FinanzasTheme(
    themeMode: ThemeMode,
    palette: ThemePalette = ThemePalette.FOREST,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val spec = paletteSpec(palette)
    val variant = if (darkTheme) spec.dark else spec.light
    val colorScheme = if (darkTheme) darkSchemeFor(variant) else lightSchemeFor(variant)
    val extra = (if (darkTheme) DarkExtraColors else LightExtraColors).withHero(variant)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalFinColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FinTypography,
            shapes = FinShapes,
            content = content
        )
    }
}
