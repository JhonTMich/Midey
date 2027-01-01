package com.midey.app.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * La interfaz es tinta azul sobre gris frío. El color queda reservado para lo que significa algo:
 * qué turno fue (ShiftColor) y qué pasó con la caja (error = faltante, surplus = excedente).
 */
private val Light = lightColorScheme(
    primary = Color(0xFF17203A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE3F7),
    onPrimaryContainer = Color(0xFF17203A),
    inversePrimary = Color(0xFFC9D4F8),
    secondary = Color(0xFF4A5672),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE3F7),
    onSecondaryContainer = Color(0xFF17203A),
    tertiary = Color(0xFF17694A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD3F0E1),
    onTertiaryContainer = Color(0xFF0B4A32),
    background = Color(0xFFEEF1F7),
    onBackground = Color(0xFF17203A),
    surface = Color(0xFFEEF1F7),
    onSurface = Color(0xFF17203A),
    surfaceVariant = Color(0xFFE1E6F0),
    onSurfaceVariant = Color(0xFF4A5672),
    surfaceTint = Color(0xFF17203A),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD9DEE9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF8F9FC),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE1E6F0),
    inverseSurface = Color(0xFF26304B),
    inverseOnSurface = Color(0xFFF1F4FB),
    outline = Color(0xFF75809A),
    outlineVariant = Color(0xFFCAD1E0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDFDC),
    onErrorContainer = Color(0xFF7A1610),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFDDE4FB),
    onPrimary = Color(0xFF17203A),
    primaryContainer = Color(0xFF323E5E),
    onPrimaryContainer = Color(0xFFE6EBFA),
    inversePrimary = Color(0xFF17203A),
    secondary = Color(0xFFB3BED8),
    onSecondary = Color(0xFF1B2540),
    secondaryContainer = Color(0xFF323E5E),
    onSecondaryContainer = Color(0xFFE6EBFA),
    tertiary = Color(0xFF7FD8AE),
    onTertiary = Color(0xFF00391F),
    tertiaryContainer = Color(0xFF14432F),
    onTertiaryContainer = Color(0xFFB9F1D5),
    background = Color(0xFF10141F),
    onBackground = Color(0xFFE6EBF7),
    surface = Color(0xFF10141F),
    onSurface = Color(0xFFE6EBF7),
    surfaceVariant = Color(0xFF283147),
    onSurfaceVariant = Color(0xFFADB8D0),
    surfaceTint = Color(0xFFDDE4FB),
    surfaceBright = Color(0xFF323C55),
    surfaceDim = Color(0xFF10141F),
    surfaceContainerLowest = Color(0xFF0B0E17),
    surfaceContainerLow = Color(0xFF1A2030),
    surfaceContainer = Color(0xFF161B29),
    surfaceContainerHigh = Color(0xFF20283A),
    surfaceContainerHighest = Color(0xFF2A3349),
    inverseSurface = Color(0xFFE6EBF7),
    inverseOnSurface = Color(0xFF1B2540),
    outline = Color(0xFF7F8BA6),
    outlineVariant = Color(0xFF364059),
    error = Color(0xFFFFB0A6),
    onError = Color(0xFF5F0F09),
    errorContainer = Color(0xFF5B1C17),
    onErrorContainer = Color(0xFFFFDAD5),
)

@Immutable
data class ShiftColor(val name: String, val fill: Color, val content: Color)

private val LightShifts = listOf(
    ShiftColor("Menta", Color(0xFF86D0C4), Color(0xFF06312C)),
    ShiftColor("Violeta", Color(0xFF6A55B5), Color(0xFFFFFFFF)),
    ShiftColor("Coral", Color(0xFFF58A6B), Color(0xFF3B1006)),
    ShiftColor("Turquesa", Color(0xFF0F766E), Color(0xFFFFFFFF)),
    ShiftColor("Celeste", Color(0xFF7CC4F5), Color(0xFF06283D)),
    ShiftColor("Ciruela", Color(0xFF8E4585), Color(0xFFFFFFFF)),
    ShiftColor("Lima", Color(0xFFA9CF54), Color(0xFF1E2B00)),
    ShiftColor("Pizarra", Color(0xFF5D6B82), Color(0xFFFFFFFF)),
)

private val DarkShifts = listOf(
    ShiftColor("Menta", Color(0xFF6FBFB2), Color(0xFF04251F)),
    ShiftColor("Violeta", Color(0xFF9C8BE8), Color(0xFF160B3D)),
    ShiftColor("Coral", Color(0xFFFF9E82), Color(0xFF3B1006)),
    ShiftColor("Turquesa", Color(0xFF237A73), Color(0xFFFFFFFF)),
    ShiftColor("Celeste", Color(0xFF7CC4F5), Color(0xFF06283D)),
    ShiftColor("Ciruela", Color(0xFFD88FCF), Color(0xFF35082F)),
    ShiftColor("Lima", Color(0xFFB5D86A), Color(0xFF1E2B00)),
    ShiftColor("Pizarra", Color(0xFF9AA8BC), Color(0xFF101828)),
)

private val LocalShiftColors = staticCompositionLocalOf { LightShifts }

object MideyColors {
    val shifts: List<ShiftColor>
        @Composable @ReadOnlyComposable get() = LocalShiftColors.current

    @Composable
    @ReadOnlyComposable
    fun shift(index: Int): ShiftColor = shifts[index.mod(shifts.size)]
}

/** Cifras de ancho fijo: los montos y las horas se alinean al leerlos en columna. */
private fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

private val MideyTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(
            fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-1).sp,
        ).tabular(),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp).tabular(),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp).tabular(),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.1.sp).tabular(),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.1.sp).tabular(),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold).tabular(),
        labelMedium = labelMedium.copy(letterSpacing = 0.1.sp).tabular(),
        labelSmall = labelSmall.copy(letterSpacing = 0.sp).tabular(),
    )
}

private val MideyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MideyTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalShiftColors provides if (dark) DarkShifts else LightShifts) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = MideyTypography,
            shapes = MideyShapes,
            content = content,
        )
    }
}
