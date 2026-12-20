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

@Composable
fun HudChatIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.16f, h * 0.22f); lineTo(w * 0.84f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.68f); lineTo(w * 0.44f, h * 0.68f)
            lineTo(w * 0.24f, h * 0.84f); lineTo(w * 0.24f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.68f); close()
        }
        drawPath(p, tint, style = Stroke(s, join = StrokeJoin.Round))
    }
}

@Composable
fun HudVoiceBarsIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.5.dp.toPx()
        val fracs = listOf(0.20f to 0.26f, 0.35f to 0.56f, 0.50f to 0.78f, 0.65f to 0.48f, 0.80f to 0.28f)
        fracs.forEach { (x, len) ->
            val top = h * (0.5f - len / 2f)
            drawLine(tint, Offset(w * x, top), Offset(w * x, top + h * len), s, StrokeCap.Round)
        }
    }
}

@Composable
fun HudHistoryIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        drawArc(tint, -140f, 300f, false, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.68f), style = Stroke(s, cap = StrokeCap.Round))
        drawLine(tint, Offset(w * 0.50f, h * 0.30f), Offset(w * 0.50f, h * 0.52f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.66f, h * 0.62f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.30f), Offset(w * 0.16f, h * 0.48f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.48f), Offset(w * 0.33f, h * 0.46f), s, StrokeCap.Round)
    }
}

@Composable
fun HudSettingsIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        drawLine(tint, Offset(w * 0.14f, h * 0.30f), Offset(w * 0.86f, h * 0.30f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.14f, h * 0.70f), Offset(w * 0.86f, h * 0.70f), s, StrokeCap.Round)
        drawCircle(tint, 2.5.dp.toPx(), Offset(w * 0.38f, h * 0.30f), style = Stroke(s))
        drawCircle(tint, 2.5.dp.toPx(), Offset(w * 0.64f, h * 0.70f), style = Stroke(s))
    }
}

@Composable
fun HudGlobeIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.3.dp.toPx()
        val c = Offset(w / 2f, h / 2f); val r = minOf(w, h) * 0.36f
        drawCircle(tint, r, c, style = Stroke(s))
        drawOval(tint, Offset(c.x - r * 0.48f, c.y - r), Size(r * 0.96f, r * 2f), style = Stroke(s))
        drawLine(tint, Offset(c.x - r, c.y), Offset(c.x + r, c.y), s)
    }
}

@Composable
fun HudDocIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.3.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.22f, h * 0.14f), Size(w * 0.56f, h * 0.72f), CornerRadius(2.dp.toPx()), style = Stroke(s))
        drawLine(tint, Offset(w * 0.34f, h * 0.38f), Offset(w * 0.66f, h * 0.38f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.54f), Offset(w * 0.66f, h * 0.54f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.70f), Offset(w * 0.54f, h * 0.70f), s, StrokeCap.Round)
    }
}

@Composable
fun HudShieldIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.26f)
            lineTo(w * 0.80f, h * 0.52f)
            cubicTo(w * 0.80f, h * 0.70f, w * 0.66f, h * 0.80f, w * 0.50f, h * 0.88f)
            cubicTo(w * 0.34f, h * 0.80f, w * 0.20f, h * 0.70f, w * 0.20f, h * 0.52f)
            lineTo(w * 0.20f, h * 0.26f)
            close()
        }
        drawPath(p, tint, style = Stroke(s, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.38f, h * 0.52f), Offset(w * 0.47f, h * 0.61f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.47f, h * 0.61f), Offset(w * 0.64f, h * 0.42f), s, StrokeCap.Round)
    }
}

@Composable
fun HudMicIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.36f, h * 0.14f), Size(w * 0.28f, h * 0.44f), CornerRadius(w * 0.14f), style = Stroke(s))
        drawArc(tint, 0f, 180f, false, Offset(w * 0.22f, h * 0.26f), Size(w * 0.56f, h * 0.46f), style = Stroke(s, cap = StrokeCap.Round))
        drawLine(tint, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.88f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, h * 0.88f), Offset(w * 0.64f, h * 0.88f), s, StrokeCap.Round)
    }
}

@Composable
fun HudMoonIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.60f, h * 0.18f)
            cubicTo(w * 0.24f, h * 0.22f, w * 0.16f, h * 0.62f, w * 0.42f, h * 0.80f)
            cubicTo(w * 0.60f, h * 0.90f, w * 0.80f, h * 0.78f, w * 0.82f, h * 0.60f)
            cubicTo(w * 0.62f, h * 0.66f, w * 0.46f, h * 0.46f, w * 0.60f, h * 0.18f)
            close()
        }
        drawPath(p, tint, style = Stroke(s, join = StrokeJoin.Round))
    }
}

@Composable
fun HudPlusIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val c = this.size.minDimension / 2f; val p = this.size.minDimension * 0.22f; val s = 1.6.dp.toPx()
        drawLine(tint, Offset(c, p), Offset(c, this.size.minDimension - p), s, StrokeCap.Round)
        drawLine(tint, Offset(p, c), Offset(this.size.minDimension - p, c), s, StrokeCap.Round)
    }
}

@Composable
fun HudArrowRightIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.5.dp.toPx()
        drawLine(tint, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.54f, h * 0.26f), Offset(w * 0.80f, h * 0.50f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.54f, h * 0.74f), Offset(w * 0.80f, h * 0.50f), s, StrokeCap.Round)
    }
}

@Composable
fun HudArrowLeftIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.5.dp.toPx()
        drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.46f, h * 0.26f), Offset(w * 0.20f, h * 0.50f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.46f, h * 0.74f), Offset(w * 0.20f, h * 0.50f), s, StrokeCap.Round)
    }
}

@Composable
fun HudUpArrowIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.8.dp.toPx()
        drawLine(tint, Offset(w * 0.50f, h * 0.80f), Offset(w * 0.50f, h * 0.22f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.26f, h * 0.46f), Offset(w * 0.50f, h * 0.20f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.74f, h * 0.46f), Offset(w * 0.50f, h * 0.20f), s, StrokeCap.Round)
    }
}

@Composable
fun HudChevronDownIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.5.dp.toPx()
        drawLine(tint, Offset(w * 0.22f, h * 0.36f), Offset(w * 0.50f, h * 0.66f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.66f), Offset(w * 0.78f, h * 0.36f), s, StrokeCap.Round)
    }
}

@Composable
fun HudCloseIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Canvas(modifier = modifier.size(size)) {
        val p = this.size.minDimension * 0.24f; val m = this.size.minDimension - p; val s = 1.6.dp.toPx()
        drawLine(tint, Offset(p, p), Offset(m, m), s, StrokeCap.Round)
        drawLine(tint, Offset(m, p), Offset(p, m), s, StrokeCap.Round)
    }
}

@Composable
fun HudStopIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier = modifier.size(size)) {
        val side = this.size.minDimension * 0.52f; val tl = (this.size.minDimension - side) / 2f
        drawRoundRect(tint, Offset(tl, tl), Size(side, side), CornerRadius(2.dp.toPx()), style = Stroke(1.6.dp.toPx()))
    }
}

@Composable
fun HudCopyIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.3.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.30f, h * 0.30f), Size(w * 0.54f, h * 0.54f), CornerRadius(1.5.dp.toPx()), style = Stroke(s))
        val back = Path().apply {
            moveTo(w * 0.24f, h * 0.68f); lineTo(w * 0.16f, h * 0.68f)
            lineTo(w * 0.16f, h * 0.16f); lineTo(w * 0.68f, h * 0.16f); lineTo(w * 0.68f, h * 0.24f)
        }
        drawPath(back, tint, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HudCheckIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.6.dp.toPx()
        drawLine(tint, Offset(w * 0.18f, h * 0.54f), Offset(w * 0.40f, h * 0.76f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.40f, h * 0.76f), Offset(w * 0.84f, h * 0.26f), s, StrokeCap.Round)
    }
}

@Composable
fun HudDashboardIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx(); val r = CornerRadius(2.dp.toPx())
        drawRoundRect(tint, Offset(w * 0.14f, h * 0.14f), Size(w * 0.30f, h * 0.36f), r, style = Stroke(s))
        drawRoundRect(tint, Offset(w * 0.56f, h * 0.14f), Size(w * 0.30f, h * 0.22f), r, style = Stroke(s))
        drawRoundRect(tint, Offset(w * 0.56f, h * 0.48f), Size(w * 0.30f, h * 0.38f), r, style = Stroke(s))
        drawRoundRect(tint, Offset(w * 0.14f, h * 0.62f), Size(w * 0.30f, h * 0.24f), r, style = Stroke(s))
    }
}

@Composable
fun HudTodoIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.16f, h * 0.18f), Size(w * 0.20f, h * 0.20f), CornerRadius(1.5.dp.toPx()), style = Stroke(s))
        drawLine(tint, Offset(w * 0.48f, h * 0.28f), Offset(w * 0.86f, h * 0.28f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.64f), Offset(w * 0.24f, h * 0.72f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.72f), Offset(w * 0.38f, h * 0.56f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.48f, h * 0.64f), Offset(w * 0.86f, h * 0.64f), s, StrokeCap.Round)
    }
}

@Composable
fun HudCalendarIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.15f, h * 0.22f), Size(w * 0.70f, h * 0.64f), CornerRadius(2.5.dp.toPx()), style = Stroke(s))
        drawLine(tint, Offset(w * 0.15f, h * 0.42f), Offset(w * 0.85f, h * 0.42f), s)
        drawLine(tint, Offset(w * 0.33f, h * 0.14f), Offset(w * 0.33f, h * 0.28f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.67f, h * 0.14f), Offset(w * 0.67f, h * 0.28f), s, StrokeCap.Round)
        drawCircle(tint, 1.4.dp.toPx(), Offset(w * 0.36f, h * 0.62f))
        drawCircle(tint, 1.4.dp.toPx(), Offset(w * 0.64f, h * 0.62f))
    }
}

@Composable
fun HudHealthIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.50f, h * 0.82f)
            cubicTo(w * 0.18f, h * 0.60f, w * 0.12f, h * 0.34f, w * 0.30f, h * 0.22f)
            cubicTo(w * 0.41f, h * 0.15f, w * 0.50f, h * 0.24f, w * 0.50f, h * 0.32f)
            cubicTo(w * 0.50f, h * 0.24f, w * 0.59f, h * 0.15f, w * 0.70f, h * 0.22f)
            cubicTo(w * 0.88f, h * 0.34f, w * 0.82f, h * 0.60f, w * 0.50f, h * 0.82f)
            close()
        }
        drawPath(p, tint, style = Stroke(s, join = StrokeJoin.Round))
        val pulse = Path().apply {
            moveTo(w * 0.28f, h * 0.50f); lineTo(w * 0.41f, h * 0.50f)
            lineTo(w * 0.47f, h * 0.38f); lineTo(w * 0.54f, h * 0.60f)
            lineTo(w * 0.60f, h * 0.50f); lineTo(w * 0.72f, h * 0.50f)
        }
        drawPath(pulse, tint, style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun HudFinanceIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.4.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.14f, h * 0.24f), Size(w * 0.72f, h * 0.54f), CornerRadius(2.5.dp.toPx()), style = Stroke(s))
        val trend = Path().apply {
            moveTo(w * 0.26f, h * 0.62f)
            lineTo(w * 0.43f, h * 0.46f)
            lineTo(w * 0.55f, h * 0.55f)
            lineTo(w * 0.74f, h * 0.36f)
        }
        drawPath(trend, tint, style = Stroke(s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.62f, h * 0.36f), Offset(w * 0.74f, h * 0.36f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.74f, h * 0.36f), Offset(w * 0.74f, h * 0.48f), s, StrokeCap.Round)
    }
}

@Composable
fun HudPlayIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.80f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.82f)
            close()
        }
        drawPath(p, tint)
    }
}

@Composable
fun HudMoreVertIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f; val r = 1.4.dp.toPx()
        drawCircle(tint, r, Offset(cx, this.size.height * 0.24f))
        drawCircle(tint, r, Offset(cx, this.size.height * 0.50f))
        drawCircle(tint, r, Offset(cx, this.size.height * 0.76f))
    }
}

@Composable
fun HudEditIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.3.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.80f); lineTo(w * 0.24f, h * 0.62f)
            lineTo(w * 0.68f, h * 0.18f); lineTo(w * 0.82f, h * 0.32f)
            lineTo(w * 0.38f, h * 0.76f); close()
        }
        drawPath(p, tint, style = Stroke(s, join = StrokeJoin.Round))
    }
}

@Composable
fun HudTrashIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 15.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.3.dp.toPx()
        drawLine(tint, Offset(w * 0.20f, h * 0.26f), Offset(w * 0.80f, h * 0.26f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), s, StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.28f, h * 0.26f); lineTo(w * 0.32f, h * 0.82f)
            lineTo(w * 0.68f, h * 0.82f); lineTo(w * 0.72f, h * 0.26f)
        }
        drawPath(p, tint, style = Stroke(s, join = StrokeJoin.Round))
    }
}

@Composable
fun HudMenuIcon(tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width; val h = this.size.height; val s = 1.6.dp.toPx()
        drawLine(tint, Offset(w * 0.16f, h * 0.30f), Offset(w * 0.84f, h * 0.30f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), s, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.70f), Offset(w * 0.62f, h * 0.70f), s, StrokeCap.Round)
    }
}
