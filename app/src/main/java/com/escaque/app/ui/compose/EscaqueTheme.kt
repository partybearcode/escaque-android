package com.escaque.app.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.escaque.app.R

data class EscaqueColors(
    val gold: Color,
    val goldSoft: Color,
    val success: Color,
    val successSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val divider: Color,
)

private val LightExtra = EscaqueColors(
    gold = Color(0xFF8A6100),
    goldSoft = Color(0xFFF7ECCD),
    success = Color(0xFF1B6E45),
    successSoft = Color(0xFFDDEFE4),
    info = Color(0xFF2A64A6),
    infoSoft = Color(0xFFE2ECF7),
    divider = Color(0xFFDDD5C4),
)

private val DarkExtra = EscaqueColors(
    gold = Color(0xFFE3B341),
    goldSoft = Color(0xFF2F371F),
    success = Color(0xFF5BC48E),
    successSoft = Color(0xFF1A392C),
    info = Color(0xFF6FA8DC),
    infoSoft = Color(0xFF1D3538),
    divider = Color(0xFF2A4A3E),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1F7A55),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEEE5),
    onPrimaryContainer = Color(0xFF13261F),
    secondary = Color(0xFF8A6100),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEEE5),
    onSecondaryContainer = Color(0xFF13261F),
    tertiary = Color(0xFF8A6100),
    inversePrimary = Color(0xFF8FD9B6),
    background = Color(0xFFF7F4EC),
    onBackground = Color(0xFF13261F),
    surface = Color(0xFFF7F4EC),
    onSurface = Color(0xFF13261F),
    surfaceVariant = Color(0xFFEFEADF),
    onSurfaceVariant = Color(0xFF4D5C55),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEFEADF),
    surfaceContainerHighest = Color(0xFFEFEADF),
    outline = Color(0xFFDDD5C4),
    outlineVariant = Color(0xFFDDD5C4),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFBE4E1),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF2A845F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E4C3B),
    onPrimaryContainer = Color(0xFFEDE6D3),
    secondary = Color(0xFFE3B341),
    onSecondary = Color(0xFF0D1F19),
    secondaryContainer = Color(0xFF1E4C3B),
    onSecondaryContainer = Color(0xFFEDE6D3),
    tertiary = Color(0xFFE3B341),
    inversePrimary = Color(0xFF8FD9B6),
    background = Color(0xFF0D1F19),
    onBackground = Color(0xFFEDE6D3),
    surface = Color(0xFF0D1F19),
    onSurface = Color(0xFFEDE6D3),
    surfaceVariant = Color(0xFF1E3D32),
    onSurfaceVariant = Color(0xFFA9B5AD),
    surfaceContainerLowest = Color(0xFF163027),
    surfaceContainerLow = Color(0xFF163027),
    surfaceContainer = Color(0xFF163027),
    surfaceContainerHigh = Color(0xFF1E3D32),
    surfaceContainerHighest = Color(0xFF1E3D32),
    outline = Color(0xFF2A4A3E),
    outlineVariant = Color(0xFF2A4A3E),
    error = Color(0xFFF07A68),
    errorContainer = Color(0xFF302921),
)

val LocalEscaqueColors = staticCompositionLocalOf { LightExtra }

val Figtree = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_bold, FontWeight.Bold),
)
val Bricolage = FontFamily(Font(R.font.bricolage_bold, FontWeight.Bold))
val JetBrainsMono = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Medium))

private val typography = Typography().let { t ->
    Typography(
        headlineSmall = t.headlineSmall.copy(fontFamily = Bricolage, fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontFamily = Bricolage, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontFamily = Figtree, fontWeight = FontWeight.Bold),
        bodyLarge = t.bodyLarge.copy(fontFamily = Figtree),
        bodyMedium = t.bodyMedium.copy(fontFamily = Figtree),
        bodySmall = t.bodySmall.copy(fontFamily = Figtree),
        labelLarge = t.labelLarge.copy(fontFamily = Figtree, fontWeight = FontWeight.Bold),
        labelMedium = t.labelMedium.copy(fontFamily = Figtree),
        displaySmall = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = 36.sp),
    )
}

/** Tema de Compose con los mismos colores que las pantallas XML. */
@Composable
fun EscaqueTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalEscaqueColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = typography, content = content)
    }
}
