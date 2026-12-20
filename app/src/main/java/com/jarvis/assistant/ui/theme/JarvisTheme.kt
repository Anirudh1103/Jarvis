package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit,
) {
    val hudColors = JarvisHudColors()
    val hudTypography = JarvisHudTypography()

    CompositionLocalProvider(
        LocalJarvisHudColors provides hudColors,
        LocalJarvisHudTypography provides hudTypography,
    ) {
        MaterialTheme(
            colorScheme = JarvisDarkColorScheme,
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
