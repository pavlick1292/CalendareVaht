package com.example.calendarevaht.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Дополнительные цвета, которых нет в стандартной палитре Material:
 * праздники, сокращённые дни, цвета вахт.
 */
@Immutable
data class AppPalette(
    val holiday: Color,
    val dayOff: Color,
    val shortened: Color,
    val onShiftText: Color,
    val today: Color,
    val shiftPalette: List<Color>,
    val positive: Color,
    val negative: Color
)

// Один набор цветов вахт на все темы: он про смысл, а не про оформление
private val ShiftColors = listOf(
    Color(0xFF2E7D32), // зелёный
    Color(0xFF1565C0), // синий
    Color(0xFF6A1B9A), // фиолетовый
    Color(0xFFEF6C00), // оранжевый
    Color(0xFF00838F), // бирюзовый
    Color(0xFFAD1457), // малиновый
    Color(0xFF4E342E), // коричневый
    Color(0xFF37474F)  // графит
)

// === Светлые схемы ===

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FF),
    onPrimaryContainer = Color(0xFF0B2559),
    secondary = Color(0xFF4A5568),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EAF2),
    onSecondaryContainer = Color(0xFF1A202C),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF12161C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12161C),
    surfaceVariant = Color(0xFFE7ECF3),
    onSurfaceVariant = Color(0xFF4A5568),
    outline = Color(0xFFB9C2CF),
    tertiary = Color(0xFF0F766E)
)

private val ContrastScheme = lightColorScheme(
    primary = Color(0xFF0B3D91),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E2FF),
    onPrimaryContainer = Color(0xFF001233),
    secondary = Color(0xFF1A1A1A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEDED),
    onSecondaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = Color(0xFF1A1A1A),
    outline = Color(0xFF5A5A5A),
    tertiary = Color(0xFF7A4F00)
)

// === Тёмные схемы ===

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF06214F),
    primaryContainer = Color(0xFF1E3A6E),
    onPrimaryContainer = Color(0xFFD9E5FF),
    secondary = Color(0xFFB6C2D4),
    onSecondary = Color(0xFF1B2330),
    secondaryContainer = Color(0xFF27313F),
    onSecondaryContainer = Color(0xFFDCE3EE),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE7EAF0),
    surface = Color(0xFF171B22),
    onSurface = Color(0xFFE7EAF0),
    surfaceVariant = Color(0xFF232A35),
    onSurfaceVariant = Color(0xFFB6C2D4),
    outline = Color(0xFF47505E),
    tertiary = Color(0xFF6FD3C7)
)

private val IndustrialScheme = darkColorScheme(
    primary = Color(0xFFFFC400),
    onPrimary = Color(0xFF141414),
    primaryContainer = Color(0xFF3A3000),
    onPrimaryContainer = Color(0xFFFFE082),
    secondary = Color(0xFFB0B0B0),
    onSecondary = Color(0xFF141414),
    secondaryContainer = Color(0xFF2A2D30),
    onSecondaryContainer = Color(0xFFEDEDED),
    background = Color(0xFF101112),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF1B1D1F),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF2A2D30),
    onSurfaceVariant = Color(0xFFC7C7C7),
    outline = Color(0xFF6E6E6E),
    tertiary = Color(0xFFFFC400)
)

private val OceanScheme = darkColorScheme(
    primary = Color(0xFF5FD6E5),
    onPrimary = Color(0xFF04212A),
    primaryContainer = Color(0xFF13414F),
    onPrimaryContainer = Color(0xFFCFF3F9),
    secondary = Color(0xFF9FC4CE),
    onSecondary = Color(0xFF0B2833),
    secondaryContainer = Color(0xFF173743),
    onSecondaryContainer = Color(0xFFD5EAF0),
    background = Color(0xFF06171F),
    onBackground = Color(0xFFDCEAF0),
    surface = Color(0xFF0C2431),
    onSurface = Color(0xFFDCEAF0),
    surfaceVariant = Color(0xFF123243),
    onSurfaceVariant = Color(0xFF9FC4CE),
    outline = Color(0xFF3B6373),
    tertiary = Color(0xFF7FE0C8)
)

private val ForestScheme = darkColorScheme(
    primary = Color(0xFF8FD98A),
    onPrimary = Color(0xFF0C2410),
    primaryContainer = Color(0xFF204423),
    onPrimaryContainer = Color(0xFFD6F5D3),
    secondary = Color(0xFFB6C9AE),
    onSecondary = Color(0xFF152516),
    secondaryContainer = Color(0xFF26362A),
    onSecondaryContainer = Color(0xFFDCEBD8),
    background = Color(0xFF0B1510),
    onBackground = Color(0xFFE1EAE0),
    surface = Color(0xFF14231A),
    onSurface = Color(0xFFE1EAE0),
    surfaceVariant = Color(0xFF1D3226),
    onSurfaceVariant = Color(0xFFB6C9AE),
    outline = Color(0xFF4C6353),
    tertiary = Color(0xFFD7C56A)
)

// === Наборы для отрисовки календаря ===

private val LightPalette = AppPalette(
    holiday = Color(0xFFD32F2F),
    dayOff = Color(0xFFE57373),
    shortened = Color(0xFFF9A825),
    onShiftText = Color.White,
    today = Color(0xFF2563EB),
    shiftPalette = ShiftColors,
    positive = Color(0xFF2E7D32),
    negative = Color(0xFFC62828)
)

private val ContrastPalette = LightPalette.copy(
    holiday = Color(0xFFC62828),
    dayOff = Color(0xFFE53935),
    shortened = Color(0xFFE65100),
    today = Color(0xFF0B3D91)
)

private val DarkPalette = AppPalette(
    holiday = Color(0xFFFF6B6B),
    dayOff = Color(0xFFB36666),
    shortened = Color(0xFFFFD54F),
    onShiftText = Color.White,
    today = Color(0xFF8AB4FF),
    shiftPalette = ShiftColors,
    positive = Color(0xFF7BD389),
    negative = Color(0xFFFF7B7B)
)

private val IndustrialPalette = AppPalette(
    holiday = Color(0xFFFF5252),
    dayOff = Color(0xFF8C4A4A),
    shortened = Color(0xFFFFE082),
    onShiftText = Color.White,
    today = Color(0xFFFFC400),
    shiftPalette = ShiftColors,
    positive = Color(0xFF9CCC65),
    negative = Color(0xFFFF7043)
)

private val OceanPalette = AppPalette(
    holiday = Color(0xFFFF8A80),
    dayOff = Color(0xFF9E6B66),
    shortened = Color(0xFFFFD54F),
    onShiftText = Color.White,
    today = Color(0xFF5FD6E5),
    shiftPalette = ShiftColors,
    positive = Color(0xFF6FD8A8),
    negative = Color(0xFFFF8A80)
)

private val ForestPalette = AppPalette(
    holiday = Color(0xFFFF8A80),
    dayOff = Color(0xFF8E7A72),
    shortened = Color(0xFFF3D97A),
    onShiftText = Color.White,
    today = Color(0xFF8FD98A),
    shiftPalette = ShiftColors,
    positive = Color(0xFF8FD98A),
    negative = Color(0xFFFF9B8A)
)

internal data class ThemeSpec(
    val scheme: androidx.compose.material3.ColorScheme,
    val palette: AppPalette,
    val isDark: Boolean
)

internal fun specFor(theme: AppTheme, systemDark: Boolean): ThemeSpec = when (theme) {
    AppTheme.SYSTEM -> if (systemDark) specFor(AppTheme.DARK, true) else specFor(AppTheme.LIGHT, false)
    AppTheme.LIGHT -> ThemeSpec(LightScheme, LightPalette, false)
    AppTheme.DARK -> ThemeSpec(DarkScheme, DarkPalette, true)
    AppTheme.INDUSTRIAL -> ThemeSpec(IndustrialScheme, IndustrialPalette, true)
    AppTheme.OCEAN -> ThemeSpec(OceanScheme, OceanPalette, true)
    AppTheme.FOREST -> ThemeSpec(ForestScheme, ForestPalette, true)
    AppTheme.CONTRAST -> ThemeSpec(ContrastScheme, ContrastPalette, false)
}

val LocalAppPalette = staticCompositionLocalOf { LightPalette }

val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
