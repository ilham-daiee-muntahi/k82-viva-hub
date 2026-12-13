package com.k82.vivahub.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.k82.vivahub.model.AppThemeMode
import com.k82.vivahub.model.ColorPaletteMode
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings

private data class SeedSpec(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color
)

private val OceanSeed = SeedSpec(
    lightPrimary = Color(0xFF006494),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFCBE6FF),
    lightOnPrimaryContainer = Color(0xFF001E30),
    darkPrimary = Color(0xFF8FCEFF),
    darkOnPrimary = Color(0xFF00344F),
    darkPrimaryContainer = Color(0xFF004B70),
    darkOnPrimaryContainer = Color(0xFFCBE6FF)
)

private val OrchidSeed = SeedSpec(
    lightPrimary = Color(0xFF8B2FC9),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFF6D9FF),
    lightOnPrimaryContainer = Color(0xFF30004B),
    darkPrimary = Color(0xFFE9B3FF),
    darkOnPrimary = Color(0xFF4F0078),
    darkPrimaryContainer = Color(0xFF6F0DA8),
    darkOnPrimaryContainer = Color(0xFFF6D9FF)
)

private val EmeraldSeed = SeedSpec(
    lightPrimary = Color(0xFF006B58),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFF79F8DC),
    lightOnPrimaryContainer = Color(0xFF002019),
    darkPrimary = Color(0xFF5ADBC0),
    darkOnPrimary = Color(0xFF00382D),
    darkPrimaryContainer = Color(0xFF005142),
    darkOnPrimaryContainer = Color(0xFF79F8DC)
)

private val AmberSeed = SeedSpec(
    lightPrimary = Color(0xFF855400),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFFFDDB7),
    lightOnPrimaryContainer = Color(0xFF2A1800),
    darkPrimary = Color(0xFFFFB95C),
    darkOnPrimary = Color(0xFF462A00),
    darkPrimaryContainer = Color(0xFF653E00),
    darkOnPrimaryContainer = Color(0xFFFFDDB7)
)

private val CrimsonSeed = SeedSpec(
    lightPrimary = Color(0xFFB3263E),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFFFD9DC),
    lightOnPrimaryContainer = Color(0xFF40000D),
    darkPrimary = Color(0xFFFFB2B9),
    darkOnPrimary = Color(0xFF67001B),
    darkPrimaryContainer = Color(0xFF91072A),
    darkOnPrimaryContainer = Color(0xFFFFD9DC)
)

private fun buildLightScheme(seed: SeedSpec): ColorScheme = lightColorScheme(
    primary = seed.lightPrimary,
    onPrimary = seed.lightOnPrimary,
    primaryContainer = seed.lightPrimaryContainer,
    onPrimaryContainer = seed.lightOnPrimaryContainer,
    secondary = Color(0xFF50606E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E5F5),
    onSecondaryContainer = Color(0xFF0C1D29),
    surface = Color(0xFFF8F9FC),
    onSurface = Color(0xFF191C20),
    onSurfaceVariant = Color(0xFF42474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F4F7),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE6E8EC),
    surfaceContainerHighest = Color(0xFFE0E2E7),
    outline = Color(0xFF72777F),
    outlineVariant = Color(0xFFC2C7CF)
)

private fun buildDarkScheme(seed: SeedSpec, amoled: Boolean): ColorScheme = darkColorScheme(
    primary = seed.darkPrimary,
    onPrimary = seed.darkOnPrimary,
    primaryContainer = seed.darkPrimaryContainer,
    onPrimaryContainer = seed.darkOnPrimaryContainer,
    secondary = Color(0xFFB7C9D9),
    onSecondary = Color(0xFF22323F),
    secondaryContainer = Color(0xFF384956),
    onSecondaryContainer = Color(0xFFD3E5F5),
    surface = if (amoled) Color(0xFF000000) else Color(0xFF111418),
    background = if (amoled) Color(0xFF000000) else Color(0xFF111418),
    onSurface = Color(0xFFE1E2E8),
    onSurfaceVariant = Color(0xFFC2C7CF),
    surfaceContainerLowest = if (amoled) Color(0xFF000000) else Color(0xFF0B0E12),
    surfaceContainerLow = if (amoled) Color(0xFF0C0F13) else Color(0xFF191C20),
    surfaceContainer = if (amoled) Color(0xFF13171C) else Color(0xFF1D2024),
    surfaceContainerHigh = if (amoled) Color(0xFF1C2026) else Color(0xFF272A2F),
    surfaceContainerHighest = if (amoled) Color(0xFF252A30) else Color(0xFF32353A),
    outline = Color(0xFF8C9199),
    outlineVariant = Color(0xFF42474E)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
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
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun K82VivaTheme(
    settings: UiSettings,
    activeSubject: Subject,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
    }
    val amoled = settings.themeMode == AppThemeMode.AMOLED

    val ctx = LocalContext.current
    val scheme = if (settings.paletteMode == ColorPaletteMode.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (useDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        if (amoled) {
            dyn.copy(
                surface = Color.Black,
                background = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0C0F13),
                surfaceContainer = Color(0xFF14181D),
                surfaceContainerHigh = Color(0xFF1D2228),
                surfaceContainerHighest = Color(0xFF262C33)
            )
        } else {
            dyn
        }
    } else {
        val seed = when (settings.paletteMode) {
            ColorPaletteMode.MATERIAL_YOU, ColorPaletteMode.OCEAN -> OceanSeed
            ColorPaletteMode.ORCHID -> OrchidSeed
            ColorPaletteMode.EMERALD -> EmeraldSeed
            ColorPaletteMode.AMBER -> AmberSeed
            ColorPaletteMode.CRIMSON -> CrimsonSeed
            ColorPaletteMode.SUBJECT_ADAPTIVE -> when (activeSubject) {
                Subject.ANATOMY -> OceanSeed
                Subject.BIOCHEMISTRY -> OrchidSeed
                Subject.PHYSIOLOGY -> EmeraldSeed
            }
        }
        if (useDark) buildDarkScheme(seed, amoled) else buildLightScheme(seed)
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        content = content
    )
}
