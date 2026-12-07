package com.gustavobento.mygym.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Paleta do MyGym: tema escuro com verde-limão como destaque (contraste WCAG AA). */
object MgColors {
    val Background = Color(0xFF0E1116)
    val Surface = Color(0xFF171B22)
    val SurfaceHigh = Color(0xFF212733)
    val Outline = Color(0xFF2C3444)

    val Primary = Color(0xFFB8F03C)
    val OnPrimary = Color(0xFF10140A)
    val PrimaryContainer = Color(0xFF24301A)

    val TextPrimary = Color(0xFFF2F4F7)
    val TextSecondary = Color(0xFFA9B2C0)
    val TextDisabled = Color(0xFF6B7482)

    // Cores dos macronutrientes
    val Calories = Color(0xFFFF8A3D)
    val Protein = Color(0xFFFF6B81)
    val Carbs = Color(0xFFFFC940)
    val Fat = Color(0xFF3DD6C6)

    val Error = Color(0xFFFF6B6B)
}

private val MyGymColorScheme = darkColorScheme(
    primary = MgColors.Primary,
    onPrimary = MgColors.OnPrimary,
    primaryContainer = MgColors.PrimaryContainer,
    onPrimaryContainer = MgColors.Primary,
    secondary = MgColors.Primary,
    onSecondary = MgColors.OnPrimary,
    secondaryContainer = MgColors.PrimaryContainer,
    onSecondaryContainer = MgColors.Primary,
    background = MgColors.Background,
    onBackground = MgColors.TextPrimary,
    surface = MgColors.Surface,
    onSurface = MgColors.TextPrimary,
    surfaceVariant = MgColors.SurfaceHigh,
    onSurfaceVariant = MgColors.TextSecondary,
    surfaceContainerLowest = MgColors.Background,
    surfaceContainerLow = MgColors.Surface,
    surfaceContainer = MgColors.Surface,
    surfaceContainerHigh = MgColors.SurfaceHigh,
    surfaceContainerHighest = MgColors.SurfaceHigh,
    outline = MgColors.Outline,
    outlineVariant = MgColors.Outline,
    error = MgColors.Error,
    onError = MgColors.OnPrimary,
    inverseSurface = MgColors.SurfaceHigh,
    inverseOnSurface = MgColors.TextPrimary,
    inversePrimary = MgColors.Primary,
)

private val MyGymTypography: Typography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun MyGymTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MyGymColorScheme,
        typography = MyGymTypography,
        content = content,
    )
}
