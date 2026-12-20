package com.jarvis.assistant.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val JarvisMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * Applies a refined HUD panel container: clipped surface fill with a crisp hairline border.
 */
fun Modifier.hudPanel(
    backgroundColor: Color,
    borderColor: Color,
    shape: Shape = JarvisMaterialShapes.medium,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(shape)
    .background(color = backgroundColor, shape = shape)
    .border(width = borderWidth, color = borderColor, shape = shape)
