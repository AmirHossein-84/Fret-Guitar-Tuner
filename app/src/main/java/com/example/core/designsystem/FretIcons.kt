package com.example.core.designsystem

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
 * Original minimalist studio-hardware line icons drawn with Compose Canvas.
 */
@Composable
fun TunerNavIcon(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = if (active) 2.1.dp.toPx() else 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Precision tuning arc
        drawArc(
            color = color,
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(w * 0.1f, h * 0.14f),
            size = Size(w * 0.8f, h * 0.8f),
            style = stroke,
        )
        // Center calibration tick
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.08f),
            end = Offset(w * 0.5f, h * 0.24f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        // Needle pointing cleanly to center-right
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.82f),
            end = Offset(w * 0.5f, h * 0.34f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        // Pivot point
        drawCircle(
            color = color,
            radius = if (active) 2.8.dp.toPx() else 2.2.dp.toPx(),
            center = Offset(w * 0.5f, h * 0.82f),
        )
    }
}

@Composable
fun TuningsNavIcon(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = if (active) 2.0.dp.toPx() else 1.55.dp.toPx()
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Stylised symmetric headstock outline
        val path = Path().apply {
            moveTo(w * 0.34f, h * 0.12f)
            lineTo(w * 0.66f, h * 0.12f)
            lineTo(w * 0.72f, h * 0.68f)
            lineTo(w * 0.60f, h * 0.88f)
            lineTo(w * 0.40f, h * 0.88f)
            lineTo(w * 0.28f, h * 0.68f)
            close()
        }
        drawPath(path, color = color, style = stroke)

        // Three pairs of peg ticks
        listOf(0.28f, 0.46f, 0.64f).forEach { yFrac ->
            drawLine(color, Offset(w * 0.12f, h * yFrac), Offset(w * 0.28f, h * yFrac), strokeW, StrokeCap.Round)
            drawLine(color, Offset(w * 0.72f, h * yFrac), Offset(w * 0.88f, h * yFrac), strokeW, StrokeCap.Round)
        }
        // Center string line
        drawLine(color, Offset(w * 0.5f, h * 0.35f), Offset(w * 0.5f, h * 0.88f), strokeW * 0.8f, StrokeCap.Round)
    }
}

@Composable
fun MetronomeNavIcon(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = if (active) 2.0.dp.toPx() else 1.55.dp.toPx()
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Metronome trapezoid body
        val body = Path().apply {
            moveTo(w * 0.38f, h * 0.14f)
            lineTo(w * 0.62f, h * 0.14f)
            lineTo(w * 0.82f, h * 0.88f)
            lineTo(w * 0.18f, h * 0.88f)
            close()
        }
        drawPath(body, color = color, style = stroke)

        // Pendulum arm angled dynamically
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.78f),
            end = Offset(w * 0.72f, h * 0.26f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
        // Pendulum weight
        drawCircle(
            color = color,
            radius = 2.4.dp.toPx(),
            center = Offset(w * 0.64f, h * 0.44f),
        )
    }
}

@Composable
fun SettingsHardwareIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = 1.6.dp.toPx()

        // Three precision audio equalizer faders
        val tracks = listOf(0.25f to 0.32f, 0.50f to 0.68f, 0.75f to 0.42f)
        tracks.forEach { (xFrac, knobYFrac) ->
            val x = w * xFrac
            val knobY = h * knobYFrac
            drawLine(color, Offset(x, h * 0.14f), Offset(x, h * 0.86f), strokeW * 0.85f, StrokeCap.Round)
            drawRoundRect(
                color = color,
                topLeft = Offset(x - 2.6.dp.toPx(), knobY - 1.8.dp.toPx()),
                size = Size(5.2.dp.toPx(), 3.6.dp.toPx()),
                cornerRadius = CornerRadius(1.2.dp.toPx()),
            )
        }
    }
}

@Composable
fun HeadstockLayoutBadgeIcon(
    isSixInLine: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (!isSixInLine) {
            val p = Path().apply {
                moveTo(w * 0.34f, h * 0.14f)
                quadraticTo(w * 0.5f, h * 0.08f, w * 0.66f, h * 0.14f)
                lineTo(w * 0.72f, h * 0.68f)
                lineTo(w * 0.60f, h * 0.88f)
                lineTo(w * 0.40f, h * 0.88f)
                lineTo(w * 0.28f, h * 0.68f)
                close()
            }
            drawPath(p, color = color, style = stroke)
            listOf(0.28f, 0.45f, 0.62f).forEach { y ->
                drawCircle(color, 1.5.dp.toPx(), Offset(w * 0.18f, h * y))
                drawCircle(color, 1.5.dp.toPx(), Offset(w * 0.82f, h * y))
            }
        } else {
            val p = Path().apply {
                moveTo(w * 0.56f, h * 0.12f)
                quadraticTo(w * 0.76f, h * 0.12f, w * 0.72f, h * 0.32f)
                lineTo(w * 0.68f, h * 0.86f)
                lineTo(w * 0.44f, h * 0.86f)
                lineTo(w * 0.30f, h * 0.66f)
                close()
            }
            drawPath(p, color = color, style = stroke)
            listOf(0.24f, 0.33f, 0.42f, 0.51f, 0.60f, 0.69f).forEachIndexed { idx, y ->
                val x = w * (0.42f - idx * 0.036f)
                drawCircle(color, 1.3.dp.toPx(), Offset(x, h * y))
            }
        }
    }
}
