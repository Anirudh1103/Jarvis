package com.jarvis.assistant.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

enum class JarvisThemeMode(val id: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System"),
    ;

    fun next(): JarvisThemeMode = when (this) {
        SYSTEM -> DARK
        DARK -> LIGHT
        LIGHT -> SYSTEM
    }

    companion object {
        fun fromId(id: String?): JarvisThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/**
 * Exact color tokens from `JARVIS · UI system.png` (Figma Export).
 *
 * Dark / Obsidian:
 *   canvas #090A0D · elevated #12141A · card #181B23 · line white 8%
 *   ink #F5F7FA · muted #9AA3B2 · accent #67E8F9 · gold #E6C37A
 *
 * Light / Alabaster:
 *   canvas #F7F8FA · elevated #FFFFFF · card #F0F2F6 · line slate 8%
 *   ink #0F172A · muted #526071 · accent #0284C7 · gold #B48A3C
 */
object JarvisPalette {
    // Dark / Obsidian
    val DarkCanvas = Color(0xFF090A0D)
    val DarkElevated = Color(0xFF12141A)
    val DarkCard = Color(0xFF181B23)
    val DarkLine = Color(0x14FFFFFF) // White 8%
    val DarkLineStrong = Color(0x22FFFFFF)
    val DarkInk = Color(0xFFF5F7FA)
    val DarkMuted = Color(0xFF9AA3B2)
    val DarkAccent = Color(0xFF67E8F9)
    val DarkGold = Color(0xFFE6C37A)
    val DarkAccentTint = Color(0x2467E8F9)
    val DarkGoldTint = Color(0x22E6C37A)
    val DarkCtaBg = Color(0xFFE6F8FC)
    val DarkCtaInk = Color(0xFF0B1117)

    // Light / Alabaster
    val LightCanvas = Color(0xFFF7F8FA)
    val LightElevated = Color(0xFFFFFFFF)
    val LightCard = Color(0xFFF0F2F6)
    val LightLine = Color(0x140F172A) // Slate 8%
    val LightLineStrong = Color(0x240F172A)
    val LightInk = Color(0xFF0F172A)
    val LightMuted = Color(0xFF526071)
    val LightAccent = Color(0xFF0284C7)
    val LightGold = Color(0xFFB48A3C)
    val LightAccentTint = Color(0x1F0284C7)
    val LightGoldTint = Color(0x1FB48A3C)
    val LightCtaBg = Color(0xFF0F172A)
    val LightCtaInk = Color(0xFFFFFFFF)

    val ErrorMuted = Color(0xFFE06C75)
}

@Immutable
data class JarvisHudColors(
    val isDark: Boolean = true,
    val canvas: Color = JarvisPalette.DarkCanvas,
    val elevated: Color = JarvisPalette.DarkElevated,
    val card: Color = JarvisPalette.DarkCard,
    val line: Color = JarvisPalette.DarkLine,
    val lineStrong: Color = JarvisPalette.DarkLineStrong,
    val ink: Color = JarvisPalette.DarkInk,
    val muted: Color = JarvisPalette.DarkMuted,
    val accent: Color = JarvisPalette.DarkAccent,
    val gold: Color = JarvisPalette.DarkGold,
    val accentTint: Color = JarvisPalette.DarkAccentTint,
    val goldTint: Color = JarvisPalette.DarkGoldTint,
    val ctaBg: Color = JarvisPalette.DarkCtaBg,
    val ctaInk: Color = JarvisPalette.DarkCtaInk,
    val error: Color = JarvisPalette.ErrorMuted,
)

val JarvisDarkHudColors = JarvisHudColors(isDark = true)

val JarvisLightHudColors = JarvisHudColors(
    isDark = false,
    canvas = JarvisPalette.LightCanvas,
    elevated = JarvisPalette.LightElevated,
    card = JarvisPalette.LightCard,
    line = JarvisPalette.LightLine,
    lineStrong = JarvisPalette.LightLineStrong,
    ink = JarvisPalette.LightInk,
    muted = JarvisPalette.LightMuted,
    accent = JarvisPalette.LightAccent,
    gold = JarvisPalette.LightGold,
    accentTint = JarvisPalette.LightAccentTint,
    goldTint = JarvisPalette.LightGoldTint,
    ctaBg = JarvisPalette.LightCtaBg,
    ctaInk = JarvisPalette.LightCtaInk,
)

internal val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisPalette.DarkAccent,
    onPrimary = JarvisPalette.DarkCanvas,
    primaryContainer = JarvisPalette.DarkAccentTint,
    onPrimaryContainer = JarvisPalette.DarkAccent,
    secondary = JarvisPalette.DarkGold,
    onSecondary = JarvisPalette.DarkCanvas,
    background = JarvisPalette.DarkCanvas,
    onBackground = JarvisPalette.DarkInk,
    surface = JarvisPalette.DarkElevated,
    onSurface = JarvisPalette.DarkInk,
    surfaceVariant = JarvisPalette.DarkCard,
    onSurfaceVariant = JarvisPalette.DarkMuted,
    outline = JarvisPalette.DarkLineStrong,
    outlineVariant = JarvisPalette.DarkLine,
    error = JarvisPalette.ErrorMuted,
)

internal val JarvisLightColorScheme = lightColorScheme(
    primary = JarvisPalette.LightAccent,
    onPrimary = Color.White,
    primaryContainer = JarvisPalette.LightAccentTint,
    onPrimaryContainer = JarvisPalette.LightAccent,
    secondary = JarvisPalette.LightGold,
    onSecondary = Color.White,
    background = JarvisPalette.LightCanvas,
    onBackground = JarvisPalette.LightInk,
    surface = JarvisPalette.LightElevated,
    onSurface = JarvisPalette.LightInk,
    surfaceVariant = JarvisPalette.LightCard,
    onSurfaceVariant = JarvisPalette.LightMuted,
    outline = JarvisPalette.LightLineStrong,
    outlineVariant = JarvisPalette.LightLine,
    error = JarvisPalette.ErrorMuted,
)

val LocalJarvisHudColors = compositionLocalOf { JarvisDarkHudColors }
