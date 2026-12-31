package com.jarvis.assistant.ui.components

import androidx.compose.foundation.Canvas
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

/**
 * Clean vector Canvas icon library (replaces all emojis across Jarvis).
 */
@Composable
fun IconCamera(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(color, Offset(w * 0.1f, h * 0.25f), Size(w * 0.8f, h * 0.56f), CornerRadius(w * 0.14f), style = s)
        drawLine(color, Offset(w * 0.34f, h * 0.25f), Offset(w * 0.42f, h * 0.14f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.42f, h * 0.14f), Offset(w * 0.58f, h * 0.14f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.14f), Offset(w * 0.66f, h * 0.25f), s.width, StrokeCap.Round)
        drawCircle(color, w * 0.16f, Offset(w * 0.5f, h * 0.53f), style = s)
    }
}

@Composable
fun IconMic(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.33f, h * 0.12f), Size(w * 0.34f, h * 0.46f), CornerRadius(w * 0.17f), style = s)
        drawArc(
            color = color, startAngle = 0f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.30f), size = Size(w * 0.56f, h * 0.40f), style = s
        )
        drawLine(color, Offset(w * 0.5f, h * 0.70f), Offset(w * 0.5f, h * 0.88f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, h * 0.88f), Offset(w * 0.68f, h * 0.88f), s.width, StrokeCap.Round)
    }
}

@Composable
fun IconStop(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(color, Offset(w * 0.24f, h * 0.24f), Size(w * 0.52f, h * 0.52f), CornerRadius(w * 0.12f))
    }
}

@Composable
fun IconChatBubble(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.14f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.68f)
            lineTo(w * 0.42f, h * 0.68f)
            lineTo(w * 0.22f, h * 0.86f)
            lineTo(w * 0.22f, h * 0.68f)
            lineTo(w * 0.14f, h * 0.68f)
            close()
        }
        drawPath(p, color, style = s)
    }
}

@Composable
fun IconSparkle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f; val cy = size.height / 2f
        val p = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, size.width, cy)
            quadraticTo(cx, cy, cx, size.height)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(p, color)
    }
}

@Composable
fun IconEdit(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.24f, h * 0.62f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.62f), Offset(w * 0.72f, h * 0.14f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.14f), Offset(w * 0.86f, h * 0.28f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.86f, h * 0.28f), Offset(w * 0.38f, h * 0.76f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.76f), Offset(w * 0.18f, h * 0.82f), s.width, StrokeCap.Round)
    }
}

@Composable
fun IconTrash(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.36f, h * 0.14f), Offset(w * 0.64f, h * 0.14f), s.width, StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.24f, h * 0.26f), Size(w * 0.52f, h * 0.60f), CornerRadius(w * 0.08f), style = s)
        drawLine(color, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.72f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.72f), s.width, StrokeCap.Round)
    }
}

@Composable
fun IconRefresh(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        drawArc(
            color = color, startAngle = 25f, sweepAngle = 290f, useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.14f), size = Size(w * 0.72f, h * 0.72f), style = s
        )
        drawLine(color, Offset(w * 0.72f, h * 0.14f), Offset(w * 0.84f, h * 0.30f), s.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.84f, h * 0.30f), Offset(w * 0.64f, h * 0.32f), s.width, StrokeCap.Round)
    }
}

@Composable
fun IconSend(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.14f, h * 0.18f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.14f, h * 0.82f)
            lineTo(w * 0.28f, h * 0.50f)
            close()
        }
        drawPath(p, color)
    }
}

@Composable
fun IconPlus(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = w * 0.1f
        drawLine(color, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.5f, h * 0.82f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconClose(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = w * 0.1f
        drawLine(color, Offset(w * 0.2f, h * 0.2f), Offset(w * 0.8f, h * 0.8f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.2f, h * 0.8f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconBack(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = w * 0.1f
        drawLine(color, Offset(w * 0.82f, h * 0.5f), Offset(w * 0.2f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.48f, h * 0.22f), Offset(w * 0.2f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.48f, h * 0.78f), Offset(w * 0.2f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconSettingsGear(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val s = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        drawCircle(color, w * 0.26f, Offset(w * 0.5f, h * 0.5f), style = s)
        drawCircle(color, w * 0.09f, Offset(w * 0.5f, h * 0.5f))
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val x1 = w * 0.5f + (kotlin.math.cos(a) * w * 0.30f).toFloat()
            val y1 = h * 0.5f + (kotlin.math.sin(a) * h * 0.30f).toFloat()
            val x2 = w * 0.5f + (kotlin.math.cos(a) * w * 0.42f).toFloat()
            val y2 = h * 0.5f + (kotlin.math.sin(a) * h * 0.42f).toFloat()
            drawLine(color, Offset(x1, y1), Offset(x2, y2), s.width, StrokeCap.Round)
        }
    }
}
