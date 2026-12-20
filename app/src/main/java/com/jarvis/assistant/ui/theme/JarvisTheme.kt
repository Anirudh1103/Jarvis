package com.jarvis.assistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

@Composable
fun JarvisTheme(
    themeMode: JarvisThemeMode = JarvisThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        JarvisThemeMode.DARK -> true
        JarvisThemeMode.LIGHT -> false
        JarvisThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val hudColors = if (useDark) JarvisDarkHudColors else JarvisLightHudColors
    val colorScheme = if (useDark) JarvisDarkColorScheme else JarvisLightColorScheme
    val hudTypography = JarvisHudTypography()

    CompositionLocalProvider(
        LocalJarvisHudColors provides hudColors,
        LocalJarvisHudTypography provides hudTypography,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JarvisMaterialTypography,
            shapes = JarvisMaterialShapes,
            content = content,
        )
    }
}

object JarvisTheme {
    val hudColors: JarvisHudColors
        @Composable
        @ReadOnlyComposable
        get() = LocalJarvisHudColors.current

    val hudTypography: JarvisHudTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalJarvisHudTypography.current
}
