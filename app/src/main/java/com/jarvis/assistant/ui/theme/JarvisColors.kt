package com.jarvis.assistant.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Refined Iron Man / J.A.R.V.I.S.-inspired obsidian & slate HUD palette.
 * Deliberately restrained: low-luminance surfaces, hairline borders,
 * measured cyan/ice-blue accents, and warm gold/amber status highlights.
 */
object JarvisPalette {
    val ObsidianVoid = Color(0xFF05080D)
    val ObsidianSurface = Color(0xFF0B1018)
    val SlateElevated = Color(0xFF111824)
    val SlateContainer = Color(0xFF172131)
    val SlateMuted = Color(0xFF1E2A3D)

    val HairlineBorder = Color(0xFF223145)
    val HairlineBorderStrong = Color(0xFF2F4562)

    val CyanPrimary = Color(0xFF48CBE8)
    val IceBlue = Color(0xFF9CE5F6)
    val CyanDim = Color(0xFF132D3B)
    val CyanHairline = Color(0xFF2C6E86)

    val AmberStatus = Color(0xFFE8A848)
    val AmberDim = Color(0xFF2B2010)
    val AmberHairline = Color(0xFF6E4E1F)

    val TextPrimary = Color(0xFFE6EEF6)
    val TextSecondary = Color(0xFF91A4BA)
    val TextMuted = Color(0xFF5B6E84)

    val ErrorMuted = Color(0xFFE06C75)
    val ErrorDim = Color(0xFF31191D)
}

@Immutable
data class JarvisHudColors(
    val voidBackground: Color = JarvisPalette.ObsidianVoid,
    val surfaceElevated: Color = JarvisPalette.SlateElevated,
    val surfaceContainer: Color = JarvisPalette.SlateContainer,
    val hairlineBorder: Color = JarvisPalette.HairlineBorder,
    val hairlineBorderStrong: Color = JarvisPalette.HairlineBorderStrong,
    val cyanAccent: Color = JarvisPalette.CyanPrimary,
    val iceBlue: Color = JarvisPalette.IceBlue,
    val cyanContainer: Color = JarvisPalette.CyanDim,
    val cyanHairline: Color = JarvisPalette.CyanHairline,
    val amberStatus: Color = JarvisPalette.AmberStatus,
    val amberContainer: Color = JarvisPalette.AmberDim,
    val amberHairline: Color = JarvisPalette.AmberHairline,
    val textPrimary: Color = JarvisPalette.TextPrimary,
    val textSecondary: Color = JarvisPalette.TextSecondary,
    val textMuted: Color = JarvisPalette.TextMuted,
)

internal val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisPalette.CyanPrimary,
    onPrimary = JarvisPalette.ObsidianVoid,
    primaryContainer = JarvisPalette.CyanDim,
    onPrimaryContainer = JarvisPalette.IceBlue,
    secondary = JarvisPalette.AmberStatus,
    onSecondary = JarvisPalette.ObsidianVoid,
    secondaryContainer = JarvisPalette.AmberDim,
    onSecondaryContainer = JarvisPalette.AmberStatus,
    tertiary = JarvisPalette.IceBlue,
    onTertiary = JarvisPalette.ObsidianVoid,
    background = JarvisPalette.ObsidianVoid,
    onBackground = JarvisPalette.TextPrimary,
    surface = JarvisPalette.ObsidianSurface,
    onSurface = JarvisPalette.TextPrimary,
    surfaceVariant = JarvisPalette.SlateContainer,
    onSurfaceVariant = JarvisPalette.TextSecondary,
    surfaceContainerLowest = JarvisPalette.ObsidianVoid,
    surfaceContainerLow = JarvisPalette.ObsidianSurface,
    surfaceContainer = JarvisPalette.SlateElevated,
    surfaceContainerHigh = JarvisPalette.SlateContainer,
    surfaceContainerHighest = JarvisPalette.SlateMuted,
    outline = JarvisPalette.HairlineBorderStrong,
    outlineVariant = JarvisPalette.HairlineBorder,
    error = JarvisPalette.ErrorMuted,
    onError = JarvisPalette.ObsidianVoid,
    errorContainer = JarvisPalette.ErrorDim,
    onErrorContainer = JarvisPalette.ErrorMuted,
)

val LocalJarvisHudColors = staticCompositionLocalOf { JarvisHudColors() }
