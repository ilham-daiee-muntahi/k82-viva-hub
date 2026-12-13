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

data class SeedSpec(
    val dotColor: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color
)

val CyanSeed = SeedSpec(
    dotColor = Color(0xFF3281EA),
    lightPrimary = Color(0xFF006494),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFCBE6FF),
    lightOnPrimaryContainer = Color(0xFF001E30),
    darkPrimary = Color(0xFF7DD3FC),
    darkOnPrimary = Color(0xFF00344F),
    darkPrimaryContainer = Color(0xFF08395C),
    darkOnPrimaryContainer = Color(0xFFCBE6FF)
)

val OrchidSeed = SeedSpec(
    dotColor = Color(0xFFC026D3),
    lightPrimary = Color(0xFF8B2FC9),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFF6D9FF),
    lightOnPrimaryContainer = Color(0xFF30004B),
    darkPrimary = Color(0xFFE879F9),
    darkOnPrimary = Color(0xFF4F0078),
    darkPrimaryContainer = Color(0xFF6B1175),
    darkOnPrimaryContainer = Color(0xFFF6D9FF)
)

val SapphireSeed = SeedSpec(
    dotColor = Color(0xFF3B82F6),
    lightPrimary = Color(0xFF1D4ED8),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFDBEAFE),
    lightOnPrimaryContainer = Color(0xFF0C214A),
    darkPrimary = Color(0xFF93C5FD),
    darkOnPrimary = Color(0xFF0C214A),
    darkPrimaryContainer = Color(0xFF1E3A8A),
    darkOnPrimaryContainer = Color(0xFFDBEAFE)
)

val EmeraldSeed = SeedSpec(
    dotColor = Color(0xFF10B981),
    lightPrimary = Color(0xFF006B58),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFF79F8DC),
    lightOnPrimaryContainer = Color(0xFF002019),
    darkPrimary = Color(0xFF5ADBC0),
    darkOnPrimary = Color(0xFF00382D),
    darkPrimaryContainer = Color(0xFF064E3B),
    darkOnPrimaryContainer = Color(0xFFA7F3D0)
)

val AmberSeed = SeedSpec(
    dotColor = Color(0xFFF59E0B),
    lightPrimary = Color(0xFF855400),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFFFDDB7),
    lightOnPrimaryContainer = Color(0xFF2A1800),
    darkPrimary = Color(0xFFFBBF24),
    darkOnPrimary = Color(0xFF422006),
    darkPrimaryContainer = Color(0xFF78350F),
    darkOnPrimaryContainer = Color(0xFFFDE68A)
)

val CrimsonSeed = SeedSpec(
    dotColor = Color(0xFFF43F5E),
    lightPrimary = Color(0xFFB3263E),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFFFD9DC),
    lightOnPrimaryContainer = Color(0xFF40000D),
    darkPrimary = Color(0xFFFB7185),
    darkOnPrimary = Color(0xFF4C0519),
    darkPrimaryContainer = Color(0xFF881337),
    darkOnPrimaryContainer = Color(0xFFFECDD3)
)

fun ColorPaletteMode.seedOrNull(activeSubject: Subject): SeedSpec? = when (this) {
    ColorPaletteMode.MATERIAL_YOU -> null
    ColorPaletteMode.SUBJECT_ADAPTIVE -> when (activeSubject) {
        Subject.ANATOMY -> CyanSeed
        Subject.BIOCHEMISTRY -> OrchidSeed
        Subject.PHYSIOLOGY -> EmeraldSeed
    }
    ColorPaletteMode.CYAN -> CyanSeed
    ColorPaletteMode.ORCHID -> OrchidSeed
    ColorPaletteMode.SAPPHIRE -> SapphireSeed
    ColorPaletteMode.EMERALD -> EmeraldSeed
    ColorPaletteMode.AMBER -> AmberSeed
    ColorPaletteMode.CRIMSON -> CrimsonSeed
}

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

private fun scaledTypography(scalePercent: Int): Typography {
    val s = (scalePercent / 100f).coerceIn(0.85f, 1.25f)
    return Typography(
        headlineMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (24f * s).sp,
            lineHeight = (30f * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (19f * s).sp,
            lineHeight = (25f * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (15.5f * s).sp,
            lineHeight = (21f * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13.5f * s).sp,
            lineHeight = (19f * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (14.5f * s).sp,
            lineHeight = (22f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (13.5f * s).sp,
            lineHeight = (19.5f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (12f * s).sp,
            lineHeight = (16.5f * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (13f * s).sp,
            lineHeight = (18f * s).sp
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (11.5f * s).sp,
            lineHeight = (15.5f * s).sp
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (10.5f * s).sp,
            lineHeight = (14f * s).sp
        )
    )
}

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
    val customSeed = settings.paletteMode.seedOrNull(activeSubject)
    val scheme = if (customSeed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
        } else dyn
    } else {
        val seed = customSeed ?: CyanSeed
        if (useDark) buildDarkScheme(seed, amoled) else buildLightScheme(seed)
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = scaledTypography(settings.uiScalePercent),
        content = content
    )
}
