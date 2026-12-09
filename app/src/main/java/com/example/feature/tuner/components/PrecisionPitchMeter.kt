package com.example.feature.tuner.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FretPrecisionGridBackground
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretTheme
import com.example.core.model.TuningDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom studio-precision arched cents meter rendered via Compose Canvas.
 * Displays symmetrical -50 to +50 cent calibration ticks, dynamic center tolerance zone,
 * flat/sharp overflow indicators, and a smoothly animated precision pointer.
 */
@Composable
fun PrecisionPitchMeter(
    centsDeviation: Double,
    hasSignal: Boolean,
    direction: TuningDirection,
    toleranceCents: Double,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val clampedCents = if (hasSignal) centsDeviation.coerceIn(-50.0, 50.0).toFloat() else 0f
    val isOverflowFlat = hasSignal && centsDeviation < -50.0
    val isOverflowSharp = hasSignal && centsDeviation > 50.0

    val animatedCents by animateFloatAsState(
        targetValue = clampedCents,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "meter_cents",
    )

    val activeAlpha by animateFloatAsState(
        targetValue = if (hasSignal) 1f else 0.35f,
        animationSpec = tween(FretSpacing.ANIM_STANDARD_MS),
        label = "meter_alpha",
    )

    val indicatorColor by animateColorAsState(
        targetValue = when {
            !hasSignal -> colors.textMuted
            direction == TuningDirection.IN_TUNE -> colors.accent
            direction == TuningDirection.TOO_LOW_WRONG_STRING ||
                direction == TuningDirection.TOO_HIGH_WRONG_STRING -> colors.error
            else -> colors.warning
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "meter_color",
    )

    val meterDescription = when {
        !hasSignal -> "Pitch meter idle"
        direction == TuningDirection.IN_TUNE -> "Pitch meter in tune"
        else -> "Pitch meter ${String.format("%+.1f", centsDeviation)} cents"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .testTag("precision_pitch_meter")
            .semantics { contentDescription = meterDescription },
    ) {
        // Subtle studio calibration millimeter grid
        FretPrecisionGridBackground(
            modifier = Modifier.fillMaxSize(),
            lineColor = colors.gridLine,
            centerAxisColor = if (direction == TuningDirection.IN_TUNE && hasSignal) {
                colors.accent.copy(alpha = 0.55f)
            } else {
                colors.border.copy(alpha = 0.75f)
            },
        )

        // Flat / Sharp end markers
        Text(
            text = if (isOverflowFlat) "« ♭" else "♭",
            style = FretTheme.typography.titleMedium,
            color = if (isOverflowFlat) indicatorColor else colors.textMuted,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = FretSpacing.lg, top = FretSpacing.sm),
        )
        Text(
            text = if (isOverflowSharp) "♯ »" else "♯",
            style = FretTheme.typography.titleMedium,
            color = if (isOverflowSharp) indicatorColor else colors.textMuted,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = FretSpacing.lg, top = FretSpacing.sm),
        )

        // Precision arched scale & animated needle marker
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FretSpacing.md),
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Subtle arch geometry: wide radius gives a graceful studio VU/oscilloscope arc
            val radius = (w * 0.92f).coerceAtLeast(h * 2.2f)
            val centerY = radius + h * 0.24f
            val maxAngleDeg = 28.0 // -28° (-50c) to +28° (+50c)

            fun pointOnArc(cents: Double, rOffset: Float = 0f): Offset {
                val frac = (cents / 50.0).coerceIn(-1.0, 1.0)
                val angleRad = Math.toRadians(-90.0 + frac * maxAngleDeg)
                val r = radius + rOffset
                return Offset(
                    x = cx + (r * cos(angleRad)).toFloat(),
                    y = centerY + (r * sin(angleRad)).toFloat(),
                )
            }

            // Base arc hairline
            val arcPath = Path()
            val steps = 60
            for (i in 0..steps) {
                val c = -50.0 + (100.0 * i / steps)
                val pt = pointOnArc(c, 0f)
                if (i == 0) arcPath.moveTo(pt.x, pt.y) else arcPath.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = arcPath,
                color = colors.border,
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
            )

            // Highlighted center tolerance zone (±toleranceCents)
            val tolPath = Path()
            val tolSteps = 12
            for (i in 0..tolSteps) {
                val c = -toleranceCents + (2.0 * toleranceCents * i / tolSteps)
                val pt = pointOnArc(c, 0f)
                if (i == 0) tolPath.moveTo(pt.x, pt.y) else tolPath.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = tolPath,
                color = colors.accent.copy(alpha = if (direction == TuningDirection.IN_TUNE && hasSignal) 0.95f else 0.45f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
            )

            // Active sweep trail from 0 to current marker when signal present
            if (hasSignal && abs(animatedCents) > 0.8f) {
                val trailPath = Path()
                val trailSteps = 24
                for (i in 0..trailSteps) {
                    val c = animatedCents.toDouble() * i / trailSteps
                    val pt = pointOnArc(c, 0f)
                    if (i == 0) trailPath.moveTo(pt.x, pt.y) else trailPath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = trailPath,
                    color = indicatorColor.copy(alpha = 0.65f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Fine tick marks every 2.5 cents, medium every 10, major at -50, -25, 0, +25, +50
            for (stepIdx in -20..20) {
                val c = stepIdx * 2.5
                val isZero = stepIdx == 0
                val isMajor = stepIdx % 10 == 0 // -50, -25, 0, +25, +50
                val isMedium = stepIdx % 4 == 0 // every 10c

                val innerLen = when {
                    isZero -> 15.dp.toPx()
                    isMajor -> 12.dp.toPx()
                    isMedium -> 8.dp.toPx()
                    else -> 5.dp.toPx()
                }
                val outerLen = if (isZero) 7.dp.toPx() else if (isMajor) 4.dp.toPx() else 0f

                val pStart = pointOnArc(c, outerLen)
                val pEnd = pointOnArc(c, -innerLen)
                val tickColor = when {
                    isZero -> if (direction == TuningDirection.IN_TUNE && hasSignal) colors.accent else colors.textPrimary
                    isMajor -> colors.textSecondary
                    isMedium -> colors.textMuted
                    else -> colors.border
                }
                val strokeW = when {
                    isZero -> 2.2.dp.toPx()
                    isMajor -> 1.6.dp.toPx()
                    else -> 1.0.dp.toPx()
                }
                drawLine(
                    color = tickColor,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            }

            // Animated precision reticle & needle marker
            val markerTop = pointOnArc(animatedCents.toDouble(), 11.dp.toPx())
            val markerCenter = pointOnArc(animatedCents.toDouble(), 0f)
            val markerBottom = pointOnArc(animatedCents.toDouble(), -24.dp.toPx())

            if (hasSignal) {
                // Restrained studio instrument halo around marker
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            indicatorColor.copy(alpha = if (direction == TuningDirection.IN_TUNE) 0.32f else 0.22f),
                            Color.Transparent,
                        ),
                        center = markerCenter,
                        radius = 24.dp.toPx(),
                    ),
                    radius = 24.dp.toPx(),
                    center = markerCenter,
                )
            }

            // Crisp pointer shaft
            drawLine(
                color = indicatorColor.copy(alpha = activeAlpha),
                start = markerTop,
                end = markerBottom,
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Precision diamond reticle on the arc
            val diamondR = 5.5.dp.toPx()
            val diamond = Path().apply {
                moveTo(markerCenter.x, markerCenter.y - diamondR)
                lineTo(markerCenter.x + diamondR * 0.78f, markerCenter.y)
                lineTo(markerCenter.x, markerCenter.y + diamondR)
                lineTo(markerCenter.x - diamondR * 0.78f, markerCenter.y)
                close()
            }
            drawPath(diamond, color = colors.backgroundPrimary)
            drawPath(
                diamond,
                color = indicatorColor.copy(alpha = activeAlpha),
                style = Stroke(width = 2.2.dp.toPx()),
            )
            if (hasSignal && direction == TuningDirection.IN_TUNE) {
                drawCircle(
                    color = colors.accent,
                    radius = 2.2.dp.toPx(),
                    center = markerCenter,
                )
            }
        }

        // Major division scale labels (-50, -25, 0, +25, +50) aligned cleanly at bottom edge
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = FretSpacing.lg, vertical = 4.dp),
        ) {
            Text(
                text = "-50",
                style = FretTheme.typography.microMono,
                color = colors.textMuted,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            Text(
                text = "-25",
                style = FretTheme.typography.microMono,
                color = colors.textMuted,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 76.dp),
            )
            Text(
                text = "0",
                style = FretTheme.typography.microMono,
                color = if (direction == TuningDirection.IN_TUNE && hasSignal) colors.accent else colors.textSecondary,
                modifier = Modifier.align(Alignment.Center),
            )
            Text(
                text = "+25",
                style = FretTheme.typography.microMono,
                color = colors.textMuted,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 76.dp),
            )
            Text(
                text = "+50",
                style = FretTheme.typography.microMono,
                color = colors.textMuted,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}
