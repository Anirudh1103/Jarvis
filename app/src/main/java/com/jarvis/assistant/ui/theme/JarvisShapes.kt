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

/**
 * Exact Figma geometry tokens:
 *   28 capsule · 20 card · 12 chip · 999 pill · 1 px hairlines
 */
val JarvisMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(999.dp),
)

val JarvisCapsuleShape = RoundedCornerShape(28.dp)
val JarvisCardShape = RoundedCornerShape(20.dp)
val JarvisChipShape = RoundedCornerShape(12.dp)
val JarvisPillShape = RoundedCornerShape(999.dp)

fun Modifier.jarvisSurface(
    backgroundColor: Color,
    borderColor: Color,
    shape: Shape = JarvisCardShape,
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(shape)
    .background(color = backgroundColor, shape = shape)
    .border(width = borderWidth, color = borderColor, shape = shape)
