package com.jarvis.assistant.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lightweight, bespoke hairline geometric icons tailored to the Jarvis dark HUD.
 * Avoids pulling in the multi-megabyte extended Material Icons font.
 */
@Composable
fun HudMenuIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.7.dp.toPx()
        val left = this.size.width * 0.14f
        val right = this.size.width * 0.86f
        val midRight = this.size.width * 0.68f
        drawLine(tint, Offset(left, this.size.height * 0.28f), Offset(right, this.size.height * 0.28f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(left, this.size.height * 0.50f), Offset(midRight, this.size.height * 0.50f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(left, this.size.height * 0.72f), Offset(right, this.size.height * 0.72f), stroke, StrokeCap.Round)
    }
}

@Composable
fun HudCloseIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.6.dp.toPx()
        val pad = this.size.minDimension * 0.24f
        val max = this.size.minDimension - pad
        drawLine(tint, Offset(pad, pad), Offset(max, max), stroke, StrokeCap.Round)
        drawLine(tint, Offset(max, pad), Offset(pad, max), stroke, StrokeCap.Round)
    }
}

@Composable
fun HudPlusIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.8.dp.toPx()
        val c = this.size.minDimension / 2f
        val pad = this.size.minDimension * 0.2f
        drawLine(tint, Offset(c, pad), Offset(c, this.size.minDimension - pad), stroke, StrokeCap.Round)
        drawLine(tint, Offset(pad, c), Offset(this.size.minDimension - pad, c), stroke, StrokeCap.Round)
    }
}

@Composable
fun HudThreadIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.4.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.68f)
            lineTo(w * 0.44f, h * 0.68f)
            lineTo(w * 0.24f, h * 0.84f)
            lineTo(w * 0.24f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.68f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

@Composable
fun HudModelsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.4.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.52f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.40f, h * 0.40f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(1.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        listOf(0.38f, 0.62f).forEach { frac ->
            drawLine(tint, Offset(w * frac, h * 0.10f), Offset(w * frac, h * 0.24f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * frac, h * 0.76f), Offset(w * frac, h * 0.90f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.10f, h * frac), Offset(w * 0.24f, h * frac), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.76f, h * frac), Offset(w * 0.90f, h * frac), stroke, StrokeCap.Round)
        }
    }
}

@Composable
fun HudSettingsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.4.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val y1 = h * 0.30f
        val y2 = h * 0.70f
        drawLine(tint, Offset(w * 0.14f, y1), Offset(w * 0.86f, y1), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.14f, y2), Offset(w * 0.86f, y2), stroke, StrokeCap.Round)
        drawCircle(tint, radius = 2.6.dp.toPx(), center = Offset(w * 0.38f, y1), style = Stroke(stroke))
        drawCircle(tint, radius = 2.6.dp.toPx(), center = Offset(w * 0.64f, y2), style = Stroke(stroke))
    }
}

@Composable
fun HudAgentsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.4.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val top = Offset(w * 0.50f, h * 0.20f)
        val left = Offset(w * 0.22f, h * 0.74f)
        val right = Offset(w * 0.78f, h * 0.74f)
        drawLine(tint, top, left, stroke, StrokeCap.Round)
        drawLine(tint, top, right, stroke, StrokeCap.Round)
        drawLine(tint, left, right, stroke, StrokeCap.Round)
        drawCircle(tint, radius = 2.4.dp.toPx(), center = top, style = Stroke(stroke))
        drawCircle(tint, radius = 2.4.dp.toPx(), center = left, style = Stroke(stroke))
        drawCircle(tint, radius = 2.4.dp.toPx(), center = right, style = Stroke(stroke))
    }
}

@Composable
fun HudEmblemMark(
    cyan: Color,
    iceBlue: Color,
    amber: Color,
    hairline: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f
        drawCircle(hairline, radius = r * 0.92f, center = c, style = Stroke(1.dp.toPx()))
        drawArc(
            color = cyan,
            startAngle = -80f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.80f, c.y - r * 0.80f),
            size = Size(r * 1.60f, r * 1.60f),
            style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = iceBlue.copy(alpha = 0.8f),
            startAngle = 100f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.80f, c.y - r * 0.80f),
            size = Size(r * 1.60f, r * 1.60f),
            style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(cyan.copy(alpha = 0.2f), radius = r * 0.36f, center = c)
        drawCircle(iceBlue, radius = r * 0.16f, center = c)
        drawCircle(amber, radius = 2.dp.toPx(), center = Offset(c.x, c.y - r * 0.92f))
    }
}

@Composable
fun HudSendIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.18f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.16f, h * 0.82f)
            lineTo(w * 0.30f, h * 0.50f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
    }
}

@Composable
fun HudStopIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val side = this.size.minDimension * 0.48f
        val topLeft = (this.size.minDimension - side) / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(topLeft, topLeft),
            size = Size(side, side),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
    }
}

@Composable
fun HudCopyIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.3.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.30f, h * 0.30f),
            size = Size(w * 0.54f, h * 0.54f),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
            style = Stroke(width = stroke),
        )
        val backPath = Path().apply {
            moveTo(w * 0.24f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.24f)
        }
        drawPath(backPath, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HudCheckIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.6.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(path, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HudMicIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.4.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, h * 0.14f),
            size = Size(w * 0.28f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = stroke),
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.26f),
            size = Size(w * 0.56f, h * 0.46f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(tint, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.88f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, h * 0.88f), Offset(w * 0.64f, h * 0.88f), stroke, StrokeCap.Round)
    }
}

@Composable
fun HudAttachIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = 1.4.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.64f, h * 0.30f)
            lineTo(w * 0.34f, h * 0.60f)
            cubicTo(w * 0.24f, h * 0.70f, w * 0.36f, h * 0.82f, w * 0.46f, h * 0.72f)
            lineTo(w * 0.78f, h * 0.40f)
            cubicTo(w * 0.90f, h * 0.28f, w * 0.72f, h * 0.10f, w * 0.60f, h * 0.22f)
            lineTo(w * 0.24f, h * 0.58f)
            cubicTo(w * 0.12f, h * 0.70f, w * 0.28f, h * 0.88f, w * 0.42f, h * 0.74f)
            lineTo(w * 0.66f, h * 0.50f)
        }
        drawPath(path, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
