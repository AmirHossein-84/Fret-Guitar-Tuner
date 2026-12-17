package com.example.feature.tuner.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.layout.absoluteOffset
import com.example.R
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretTheme
import com.example.core.model.AccidentalPreference
import com.example.core.model.HeadstockLayout
import com.example.core.model.StringNote
import com.example.core.model.TuningDefinition
import com.example.core.model.TuningDirection
import com.example.core.music.NoteCalculator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive layered instrument headstock visualizer & string selector.
 * Supports:
 * - Acoustic Guitar 3+3 (mahogany/walnut wood grain, ivory binding, ebony truss rod cover, bronze/steel strings)
 * - Electric Guitar 6-in-Line (satin maple wood grain, offset silhouette, string tree, 6 inline chrome machines)
 * - Bass Guitar (4-in-line, 5-in-line, 6-string 3+3 with heavy wound strings & cloverleaf keys)
 * - Ukulele (2+2 warm koa headstock)
 * - Violin (carved amber scroll & ebony pegbox)
 * - Mandolin (4 paired unison courses with 4+4 open gears)
 * - Chromatic Tuner (12-note studio pitch wheel)
 * Full left-handed mirroring preserving string identities.
 */
@Composable
fun HeadstockVisualizer(
    tuning: TuningDefinition,
    activeStringIndex: Int?,
    tunedStringIndices: Set<Int>,
    direction: TuningDirection,
    hasSignal: Boolean,
    detectedMidiNote: Int?,
    accidentalPreference: AccidentalPreference,
    leftHanded: Boolean,
    onStringSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tuning.isChromatic || tuning.headstockLayout == HeadstockLayout.CHROMATIC) {
        ChromaticPitchWheel(
            detectedMidiNote = detectedMidiNote,
            hasSignal = hasSignal,
            direction = direction,
            accidentalPreference = accidentalPreference,
            modifier = modifier,
        )
        return
    }

    val effectiveAccidental = tuning.effectiveAccidental(accidentalPreference)
    val colors = FretTheme.colors

    val vibrationPhase = if (hasSignal) {
        rememberInfiniteTransition(label = "string_vib").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 160),
                repeatMode = RepeatMode.Restart,
            ),
            label = "vib_phase",
        )
    } else null

    val activeHighlightColor by animateColorAsState(
        targetValue = when {
            !hasSignal -> colors.accent
            direction == TuningDirection.IN_TUNE -> colors.accent
            direction == TuningDirection.TOO_LOW_WRONG_STRING ||
                direction == TuningDirection.TOO_HIGH_WRONG_STRING -> colors.error
            else -> colors.warning
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "headstock_highlight",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("headstock_visualizer"),
    ) {
        val totalW = constraints.maxWidth.toFloat()
        val totalH = constraints.maxHeight.toFloat()

        val electric = tuning.headstockLayout == HeadstockLayout.SIX_IN_LINE
        if (tuning.stringCount == 6 && (electric || tuning.headstockLayout == HeadstockLayout.THREE_PLUS_THREE)) {
            val sheet = ImageBitmap.imageResource(R.drawable.headstocks)
            val half = sheet.width / 2
            val pad = 50.dp
            val available = (maxWidth - pad * 2 - 8.dp).coerceAtLeast(1.dp)
            val artHeight = minOf(maxHeight, available / (if (electric) 0.46f else 0.60f))
            Canvas(Modifier.fillMaxSize()) {
                val h = artHeight.roundToPx()
                val w = (h * half.toFloat() / sheet.height).roundToInt()
                scale(if (leftHanded) -1f else 1f, 1f) {
                    drawImage(
                        image = sheet,
                        srcOffset = IntOffset(if (electric) half else 0, 0),
                        srcSize = IntSize(half, sheet.height),
                        dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), (size.height - h).roundToInt()),
                        dstSize = IntSize(w, h),
                    )
                }
            }
            tuning.strings.forEachIndexed { index, note ->
                val left = (electric || index < 3) != leftHanded
                val inset = ((maxWidth - artHeight * (if (electric) .46f else .60f)) / 2 - pad - 8.dp)
                    .coerceIn(0.dp, if (electric) 10.dp else 4.dp)
                val row = if (electric) 5 - index else if (index < 3) 2 - index else index - 3
                val step = if (electric) ((maxHeight - pad) / 5).coerceAtMost((artHeight * .14f).coerceAtLeast(54.dp))
                    else (artHeight * .173f).coerceAtLeast(54.dp).coerceAtMost((maxHeight - pad) / 2)
                val top = if (electric) 0.dp else
                    (maxHeight - artHeight * .79f - pad / 2).coerceIn(0.dp, (maxHeight - pad - step * 2).coerceAtLeast(0.dp))
                val selected = activeStringIndex == note.index
                StringSelectorPad(
                    note, effectiveAccidental, selected, note.index in tunedStringIndices,
                    selected && hasSignal, activeHighlightColor, { onStringSelected(note.index) },
                    Modifier.absoluteOffset(if (left) inset else maxWidth - pad - inset, top + step * row),
                )
            }
            return@BoxWithConstraints
        }
        val geometry = remember(tuning.headstockLayout, tuning.stringCount, leftHanded) {
            buildHeadstockGeometry(
                layout = tuning.headstockLayout,
                stringCount = tuning.stringCount,
                leftHanded = leftHanded,
            )
        }

        val padSize = 50.dp
        val padSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { padSize.toPx() }
        val padPositions = tuning.strings.mapNotNull { string ->
            geometry.buttonAnchors[string.index]?.let { anchor ->
                val x = (anchor.x * totalW - padSizePx / 2f)
                    .coerceIn(0f, (totalW - padSizePx).coerceAtLeast(0f))
                val y = (anchor.y * totalH - padSizePx / 2f)
                    .coerceIn(0f, (totalH - padSizePx).coerceAtLeast(0f))
                Offset(x, y)
            }
        }
        val hasOverlappingPads = padPositions.indices.any { i ->
            (0 until i).any { j ->
                abs(padPositions[i].x - padPositions[j].x) < padSizePx &&
                    abs(padPositions[i].y - padPositions[j].y) < padSizePx
            }
        }
        val usePadRows = hasOverlappingPads || padPositions.size != tuning.stringCount
        val padsPerRow = (maxWidth / padSize).toInt().coerceAtLeast(1)
        val rows = if (usePadRows) tuning.strings.chunked(padsPerRow) else emptyList()

        Canvas(modifier = Modifier.fillMaxSize().padding(bottom = padSize * rows.size)) {
            drawInstrumentHeadstock(
                layout = tuning.headstockLayout,
                geometry = geometry,
                strings = tuning.strings,
                activeStringIndex = activeStringIndex,
                tunedStringIndices = tunedStringIndices,
                activeColor = activeHighlightColor,
                inTuneColor = colors.accent,
                isRinging = hasSignal,
                vibrationPhase = vibrationPhase?.value ?: 0f,
                leftHanded = leftHanded,
            )
        }

        val drawPad: @Composable (StringNote, Modifier) -> Unit = { stringNote, padModifier ->
            val isSelected = activeStringIndex == stringNote.index
            StringSelectorPad(
                stringNote = stringNote,
                accidentalPreference = effectiveAccidental,
                isSelected = isSelected,
                isTuned = stringNote.index in tunedStringIndices,
                isActiveRinging = isSelected && hasSignal,
                activeColor = activeHighlightColor,
                onClick = { onStringSelected(stringNote.index) },
                modifier = padModifier,
            )
        }
        if (usePadRows) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (row in rows) {
                    Row {
                        for (string in row) drawPad(string, Modifier)
                    }
                }
            }
        } else {
            tuning.strings.forEachIndexed { index, string ->
                val position = padPositions[index]
                drawPad(string, Modifier.offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) })
            }
        }
    }
}

@Composable
fun StringSelectorPad(
    stringNote: StringNote,
    accidentalPreference: AccidentalPreference,
    isSelected: Boolean,
    isTuned: Boolean,
    isActiveRinging: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val noteText = NoteCalculator.formatNoteDisplay(stringNote.noteName(accidentalPreference))
    val octaveText = stringNote.octave().toString()
    val shape = CircleShape

    val bg by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor.copy(alpha = 0.18f)
            isTuned -> colors.accentSubtle
            else -> colors.surface
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "pad_bg",
    )
    val border by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor
            isTuned -> colors.accent.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "pad_border",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isSelected -> activeColor
            isTuned -> colors.accent
            else -> colors.textPrimary
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "pad_text",
    )

    val statusText = when {
        isTuned -> "tuned"
        isActiveRinging -> "listening"
        isSelected -> "selected"
        else -> "tap to select"
    }

    Box(
        modifier = modifier
            .size(50.dp)
            .defaultMinSize(minWidth = FretSpacing.minTouchTarget, minHeight = FretSpacing.minTouchTarget)
            .clip(shape)
            .background(bg)
            .border(width = if (isSelected || isTuned) 1.6.dp else 1.dp, color = border, shape = shape)
            .testTag("string_button_${stringNote.index}")
            .semantics {
                selected = isSelected
                contentDescription = "String ${stringNote.index + 1}, $noteText$octaveText, $statusText"
            }
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = colors.accent),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = noteText,
                style = FretTheme.typography.titleMedium,
                color = textColor,
            )
            Text(
                text = octaveText,
                style = FretTheme.typography.microMono,
                color = textColor.copy(alpha = 0.78f),
                modifier = Modifier.padding(bottom = 1.dp, start = 1.dp),
            )
        }

        // Small tuned checkmark badge in top-right corner
        if (isTuned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(10.dp),
                )
            }
        } else if (stringNote.courseSize == 2) {
            // Subtle "×2" course tag for mandolin paired courses
            Text(
                text = "×2",
                style = FretTheme.typography.microMono,
                color = colors.textMuted,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.dp),
            )
        }
    }
}

private data class HeadstockGeometry(
    val pegPosts: Map<Int, Offset>,      // Normalized (0..1, 0..1) capstan post positions
    val pegButtons: Map<Int, Offset>,    // Normalized tuning key centers
    val pegSideIsLeft: Map<Int, Boolean>,
    val nutSlots: Map<Int, Offset>,      // Normalized nut string slots
    val buttonAnchors: Map<Int, Offset>, // Normalized interactive StringSelectorPad centers
    val nutY: Float,
    val neckLeftX: Float,
    val neckRightX: Float,
)

private fun buildHeadstockGeometry(
    layout: HeadstockLayout,
    stringCount: Int,
    leftHanded: Boolean,
): HeadstockGeometry {
    fun mx(x: Float): Float = if (leftHanded) 1f - x else x

    val pegPosts = mutableMapOf<Int, Offset>()
    val pegButtons = mutableMapOf<Int, Offset>()
    val pegSideIsLeft = mutableMapOf<Int, Boolean>()
    val nutSlots = mutableMapOf<Int, Offset>()
    val buttonAnchors = mutableMapOf<Int, Offset>()

    val count = stringCount.coerceAtLeast(1)
    val nutY = 0.80f
    val neckHalfW = when (layout) {
        HeadstockLayout.SIX_IN_LINE -> 0.088f
        HeadstockLayout.FOUR_IN_LINE, HeadstockLayout.FIVE_IN_LINE -> 0.095f
        HeadstockLayout.TWO_PLUS_TWO, HeadstockLayout.VIOLIN_SCROLL, HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR -> 0.075f
        else -> 0.096f
    }
    val neckCenterX = when (layout) {
        HeadstockLayout.SIX_IN_LINE, HeadstockLayout.FOUR_IN_LINE, HeadstockLayout.FIVE_IN_LINE -> mx(0.56f)
        else -> 0.50f
    }
    val neckLeftX = neckCenterX - neckHalfW
    val neckRightX = neckCenterX + neckHalfW

    // Map nut slots: left-to-right for right-handed, right-to-left for left-handed
    for (i in 0 until count) {
        val frac = if (count == 1) 0.5f else i.toFloat() / (count - 1).toFloat()
        val rawX = (neckCenterX - neckHalfW * 0.78f) + frac * (neckHalfW * 1.56f)
        val x = if (leftHanded) (2f * neckCenterX - rawX) else rawX
        nutSlots[i] = Offset(x, nutY)
    }

    when (layout) {
        HeadstockLayout.THREE_PLUS_THREE, HeadstockLayout.THREE_PLUS_THREE_BASS -> {
            // Left column bottom-to-top: strings 0, 1, 2 (E2, A2, D3) -> top-to-bottom: D3, A2, E2
            // Right column top-to-bottom: strings 3, 4, 5 (G3, B3, E4)
            val leftCount = (count + 1) / 2
            val leftIndices = (leftCount - 1 downTo 0).toList()
            val rightIndices = (leftCount until count).toList()
            val rowCount = maxOf(3, leftCount)
            val rowStep = 0.38f / (rowCount - 1)

            leftIndices.forEachIndexed { row, strIdx ->
                val y = 0.24f + row * rowStep
                pegPosts[strIdx] = Offset(mx(0.385f), y)
                pegButtons[strIdx] = Offset(mx(0.255f), y)
                pegSideIsLeft[strIdx] = !leftHanded
                buttonAnchors[strIdx] = Offset(mx(0.105f), y)
            }
            rightIndices.forEachIndexed { row, strIdx ->
                val y = 0.24f + row * rowStep
                pegPosts[strIdx] = Offset(mx(0.615f), y)
                pegButtons[strIdx] = Offset(mx(0.745f), y)
                pegSideIsLeft[strIdx] = leftHanded
                buttonAnchors[strIdx] = Offset(mx(0.895f), y)
            }
        }

        HeadstockLayout.SIX_IN_LINE -> {
            // Top-to-bottom: E4(5), B3(4), G3(3), D3(2), A2(1), E2(0)
            val orderTopToBottom = (count - 1 downTo 0).toList()
            orderTopToBottom.forEachIndexed { row, strIdx ->
                val frac = if (count <= 1) 0.5f else row.toFloat() / (count - 1).toFloat()
                val y = 0.16f + frac * 0.54f
                val postX = mx(0.61f - frac * 0.17f)
                val pegX = mx(0.49f - frac * 0.17f)
                pegPosts[strIdx] = Offset(postX, y)
                pegButtons[strIdx] = Offset(pegX, y - 0.015f)
                pegSideIsLeft[strIdx] = !leftHanded
                buttonAnchors[strIdx] = Offset(mx(0.145f), y)
            }
        }

        HeadstockLayout.FOUR_IN_LINE, HeadstockLayout.FIVE_IN_LINE -> {
            val orderTopToBottom = (count - 1 downTo 0).toList()
            orderTopToBottom.forEachIndexed { row, strIdx ->
                val frac = if (count <= 1) 0.5f else row.toFloat() / (count - 1).toFloat()
                val y = 0.19f + frac * 0.49f
                val postX = mx(0.58f - frac * 0.13f)
                val pegX = mx(0.44f - frac * 0.13f)
                pegPosts[strIdx] = Offset(postX, y)
                pegButtons[strIdx] = Offset(pegX, y - 0.015f)
                pegSideIsLeft[strIdx] = !leftHanded
                buttonAnchors[strIdx] = Offset(mx(0.145f), y)
            }
        }

        HeadstockLayout.TWO_PLUS_TWO,
        HeadstockLayout.VIOLIN_SCROLL,
        HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR -> {
            // Left top-to-bottom: string 1, string 0; Right top-to-bottom: string 2, string 3
            val leftIndices = listOf(1, 0).filter { it < count }
            val rightIndices = listOf(2, 3).filter { it < count }
            val rowYs = listOf(0.32f, 0.56f)

            leftIndices.forEachIndexed { row, strIdx ->
                val y = rowYs[row]
                pegPosts[strIdx] = Offset(mx(0.415f), y)
                pegButtons[strIdx] = Offset(mx(0.285f), y)
                pegSideIsLeft[strIdx] = !leftHanded
                buttonAnchors[strIdx] = Offset(mx(0.125f), y)
            }
            rightIndices.forEachIndexed { row, strIdx ->
                val y = rowYs[row]
                pegPosts[strIdx] = Offset(mx(0.585f), y)
                pegButtons[strIdx] = Offset(mx(0.715f), y)
                pegSideIsLeft[strIdx] = leftHanded
                buttonAnchors[strIdx] = Offset(mx(0.875f), y)
            }
            // Handle any custom tuning with >4 strings placed cleanly along edges
            for (extra in 4 until count) {
                val isLeft = extra % 2 == 0
                val y = 0.16f + (extra - 4) * 0.16f
                pegPosts[extra] = Offset(mx(if (isLeft) 0.415f else 0.585f), y)
                pegButtons[extra] = Offset(mx(if (isLeft) 0.285f else 0.715f), y)
                pegSideIsLeft[extra] = if (isLeft) !leftHanded else leftHanded
                buttonAnchors[extra] = Offset(mx(if (isLeft) 0.125f else 0.875f), y)
            }
        }

        HeadstockLayout.CHROMATIC -> Unit
    }

    return HeadstockGeometry(
        pegPosts = pegPosts,
        pegButtons = pegButtons,
        pegSideIsLeft = pegSideIsLeft,
        nutSlots = nutSlots,
        buttonAnchors = buttonAnchors,
        nutY = nutY,
        neckLeftX = neckLeftX,
        neckRightX = neckRightX,
    )
}

private fun DrawScope.drawInstrumentHeadstock(
    layout: HeadstockLayout,
    geometry: HeadstockGeometry,
    strings: List<StringNote>,
    activeStringIndex: Int?,
    tunedStringIndices: Set<Int>,
    activeColor: Color,
    inTuneColor: Color,
    isRinging: Boolean,
    vibrationPhase: Float,
    leftHanded: Boolean,
) {
    val w = size.width
    val h = size.height
    fun pt(norm: Offset) = Offset(norm.x * w, norm.y * h)
    fun mx(x: Float) = (if (leftHanded) 1f - x else x) * w

    // 1. Draw tuning peg buttons behind headstock silhouette
    strings.forEach { s ->
        val post = geometry.pegPosts[s.index]?.let(::pt) ?: return@forEach
        val btn = geometry.pegButtons[s.index]?.let(::pt) ?: return@forEach
        val isLeft = geometry.pegSideIsLeft[s.index] ?: true
        val isSelected = activeStringIndex == s.index
        val isTuned = tunedStringIndices.contains(s.index)

        drawTuningMachineButton(
            layout = layout,
            postCenter = post,
            buttonCenter = btn,
            isOnLeft = isLeft,
            isHighlighted = isSelected || isTuned,
            highlightColor = if (isSelected) activeColor else inTuneColor,
            isSelected = isSelected,
        )
    }

    // 2. Draw Neck & Fretboard extending cleanly from nut to bottom edge
    val neckLeft = geometry.neckLeftX * w
    val neckRight = geometry.neckRightX * w
    val neckW = neckRight - neckLeft
    val nutY = geometry.nutY * h

    // Fretboard rosewood / ebony gradient
    val fretboardBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFF1F1612), Color(0xFF35241C), Color(0xFF2B1C16), Color(0xFF1A120E)),
        startX = neckLeft,
        endX = neckRight,
    )
    drawRect(
        brush = fretboardBrush,
        topLeft = Offset(neckLeft, nutY),
        size = Size(neckW, h - nutY),
    )

    // Subtle fretboard side binding
    drawLine(Color(0xFFD6CEBE), Offset(neckLeft + 1.dp.toPx(), nutY), Offset(neckLeft + 1.dp.toPx(), h), 1.4.dp.toPx())
    drawLine(Color(0xFFD6CEBE), Offset(neckRight - 1.dp.toPx(), nutY), Offset(neckRight - 1.dp.toPx(), h), 1.4.dp.toPx())

    // Nickel-silver fret wire (1st fret)
    val fret1Y = nutY + (h - nutY) * 0.56f
    if (layout != HeadstockLayout.VIOLIN_SCROLL) {
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF9EA6B0), Color(0xFFECEFF2), Color(0xFF6B737D)),
                startY = fret1Y - 2.dp.toPx(),
                endY = fret1Y + 2.dp.toPx(),
            ),
            start = Offset(neckLeft + 2.dp.toPx(), fret1Y),
            end = Offset(neckRight - 2.dp.toPx(), fret1Y),
            strokeWidth = 3.2.dp.toPx(),
        )
    }

    // 3. Draw Headstock Wood Silhouette with grain, bevels, and inlays
    val headstockPath = when (layout) {
        HeadstockLayout.SIX_IN_LINE -> buildElectricSixInLinePath(w, h, leftHanded)
        HeadstockLayout.FOUR_IN_LINE, HeadstockLayout.FIVE_IN_LINE -> buildBassInlinePath(w, h, leftHanded)
        HeadstockLayout.TWO_PLUS_TWO -> buildUkulelePath(w, h)
        HeadstockLayout.VIOLIN_SCROLL -> buildViolinScrollPath(w, h)
        HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR -> buildMandolinPath(w, h)
        else -> buildAcousticThreePlusThreePath(w, h)
    }

    val woodColors = when (layout) {
        HeadstockLayout.SIX_IN_LINE -> listOf(
            Color(0xFFC49A62),
            Color(0xFFE3C493),
            Color(0xFFD8B580),
            Color(0xFFB58952),
        )
        HeadstockLayout.FOUR_IN_LINE, HeadstockLayout.FIVE_IN_LINE, HeadstockLayout.THREE_PLUS_THREE_BASS -> listOf(
            Color(0xFF282D34),
            Color(0xFF3A414B),
            Color(0xFF2D333B),
            Color(0xFF1D2228),
        )
        HeadstockLayout.TWO_PLUS_TWO -> listOf(
            Color(0xFF6A391E),
            Color(0xFF8D512C),
            Color(0xFF7B4323),
            Color(0xFF542B14),
        )
        HeadstockLayout.VIOLIN_SCROLL -> listOf(
            Color(0xFF7A3510),
            Color(0xFFA8511C),
            Color(0xFF8E3F14),
            Color(0xFF5A240A),
        )
        HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR -> listOf(
            Color(0xFF2A140B),
            Color(0xFF5E2B14),
            Color(0xFF421D0E),
            Color(0xFF1F0E07),
        )
        else -> listOf( // Rich walnut/mahogany Acoustic 3+3
            Color(0xFF3E1C0C),
            Color(0xFF6B361A),
            Color(0xFF582A13),
            Color(0xFF331609),
        )
    }

    // Soft ambient shadow behind headstock
    drawPath(
        path = headstockPath,
        color = Color(0x66000000),
        style = Stroke(width = 8.dp.toPx(), join = StrokeJoin.Round),
    )

    // Wood fill + procedural organic wood grain clipped strictly inside silhouette
    clipPath(headstockPath) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = woodColors,
                startX = w * 0.25f,
                endX = w * 0.78f,
            ),
        )

        // Vertical wood grain streaks
        val grainBase = if (layout == HeadstockLayout.SIX_IN_LINE) Color(0x186E4B23) else Color(0x1A150803)
        val grainLight = if (layout == HeadstockLayout.SIX_IN_LINE) Color(0x16FFF4DC) else Color(0x12C98A55)
        for (g in 0 until 26) {
            val gx = w * (0.26f + g * 0.020f)
            val waveOffset = sin(g * 0.9f) * 3.dp.toPx()
            val grainPath = Path().apply {
                moveTo(gx, h * 0.03f)
                cubicTo(
                    gx + waveOffset, h * 0.30f,
                    gx - waveOffset, h * 0.58f,
                    gx + waveOffset * 0.5f, h * 0.85f,
                )
            }
            drawPath(
                path = grainPath,
                color = if (g % 2 == 0) grainBase else grainLight,
                style = Stroke(width = (1.0f + (g % 3) * 0.45f).dp.toPx()),
            )
        }

        // Subtle top satin specular sheen
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x1EFFFFFF), Color.Transparent, Color(0x2A000000)),
                startY = h * 0.05f,
                endY = nutY,
            ),
        )

        // Violin recessed ebony pegbox slot
        if (layout == HeadstockLayout.VIOLIN_SCROLL) {
            drawRoundRect(
                color = Color(0xFF141110),
                topLeft = Offset(w * 0.445f, h * 0.22f),
                size = Size(w * 0.11f, h * 0.48f),
                cornerRadius = CornerRadius(6.dp.toPx()),
            )
        }
    }

    // Perimeter binding / edge bevel
    val bindingColor = when (layout) {
        HeadstockLayout.THREE_PLUS_THREE -> Color(0xFFE7DEC9)
        HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR -> Color(0xFFDCCEA9)
        HeadstockLayout.SIX_IN_LINE -> Color(0x668C6335)
        else -> Color(0x44FFFFFF)
    }
    drawPath(
        path = headstockPath,
        color = bindingColor,
        style = Stroke(
            width = if (layout == HeadstockLayout.THREE_PLUS_THREE) 2.2.dp.toPx() else 1.4.dp.toPx(),
            join = StrokeJoin.Round,
        ),
    )

    // Acoustic bell truss rod cover + twin screws
    if (layout == HeadstockLayout.THREE_PLUS_THREE || layout == HeadstockLayout.THREE_PLUS_THREE_BASS) {
        val bellPath = Path().apply {
            moveTo(w * 0.50f, h * 0.615f)
            cubicTo(w * 0.535f, h * 0.62f, w * 0.542f, h * 0.69f, w * 0.535f, h * 0.77f)
            lineTo(w * 0.465f, h * 0.77f)
            cubicTo(w * 0.458f, h * 0.69f, w * 0.465f, h * 0.62f, w * 0.50f, h * 0.615f)
            close()
        }
        drawPath(bellPath, color = Color(0xFF181412))
        drawPath(bellPath, color = Color(0x44C9B89B), style = Stroke(width = 0.8.dp.toPx()))
        drawCircle(Color(0xFFB4BDC7), 1.5.dp.toPx(), Offset(w * 0.50f, h * 0.642f))
        drawCircle(Color(0xFFB4BDC7), 1.5.dp.toPx(), Offset(w * 0.50f, h * 0.748f))
    }

    // Subtle geometric FRET crest inlay at top center of headstock
    if (layout == HeadstockLayout.THREE_PLUS_THREE || layout == HeadstockLayout.TWO_PLUS_TWO) {
        val crestY = h * 0.145f
        val crest = Path().apply {
            moveTo(w * 0.50f, crestY - 8.dp.toPx())
            lineTo(w * 0.50f + 5.dp.toPx(), crestY)
            lineTo(w * 0.50f, crestY + 8.dp.toPx())
            lineTo(w * 0.50f - 5.dp.toPx(), crestY)
            close()
        }
        drawPath(crest, color = Color(0x99E5E0D0))
    }

    // Electric string tree retainer
    if (layout == HeadstockLayout.SIX_IN_LINE) {
        val treeCenter = Offset(mx(0.585f), h * 0.46f)
        drawRoundRect(
            color = Color(0xFFD0D7DF),
            topLeft = Offset(treeCenter.x - 5.dp.toPx(), treeCenter.y - 3.dp.toPx()),
            size = Size(10.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
        )
        drawCircle(Color(0xFF424A54), 1.6.dp.toPx(), treeCenter)
    }

    // 4. Bone / GraphTech Nut
    val nutHeight = 5.5.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFF3EFE4), Color(0xFFD4CCB8)),
            startY = nutY - nutHeight / 2f,
            endY = nutY + nutHeight / 2f,
        ),
        topLeft = Offset(neckLeft - 1.dp.toPx(), nutY - nutHeight / 2f),
        size = Size(neckW + 2.dp.toPx(), nutHeight),
        cornerRadius = CornerRadius(1.5.dp.toPx()),
    )

    // 5. Metallic Tuning Post Ferrules & Capstans
    strings.forEach { s ->
        val post = geometry.pegPosts[s.index]?.let(::pt) ?: return@forEach
        val isSelected = activeStringIndex == s.index
        val isTuned = tunedStringIndices.contains(s.index)

        if (isSelected || isTuned) {
            val haloColor = if (isSelected) activeColor else inTuneColor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(haloColor.copy(alpha = 0.48f), Color.Transparent),
                    center = post,
                    radius = 17.dp.toPx(),
                ),
                radius = 17.dp.toPx(),
                center = post,
            )
        }

        // Outer chrome washer ferrule
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFEAEEF3), Color(0xFF7B8591), Color(0xFFD5DCE4)),
                start = Offset(post.x - 9.dp.toPx(), post.y - 9.dp.toPx()),
                end = Offset(post.x + 9.dp.toPx(), post.y + 9.dp.toPx()),
            ),
            radius = 8.2.dp.toPx(),
            center = post,
        )
        // Inner dark recess
        drawCircle(color = Color(0xFF282E36), radius = 5.2.dp.toPx(), center = post)
        // Capstan core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFF8C96A2)),
                center = Offset(post.x - 1.5.dp.toPx(), post.y - 1.5.dp.toPx()),
                radius = 4.2.dp.toPx(),
            ),
            radius = 3.8.dp.toPx(),
            center = post,
        )
        // Active ring border
        if (isSelected || isTuned) {
            drawCircle(
                color = if (isSelected) activeColor else inTuneColor,
                radius = 9.2.dp.toPx(),
                center = post,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
    }

    // 6. Individually Visible Strings (routed from bottom of fretboard -> nut slot -> tuning post)
    val count = strings.size.coerceAtLeast(1)
    strings.forEach { s ->
        val post = geometry.pegPosts[s.index]?.let(::pt) ?: return@forEach
        val nut = geometry.nutSlots[s.index]?.let(::pt) ?: return@forEach
        val bottom = Offset(nut.x, h)

        val isSelected = activeStringIndex == s.index
        val isTuned = tunedStringIndices.contains(s.index)
        val isWound = s.index < (count + 1) / 2

        val baseThickness = when (layout) {
            HeadstockLayout.FOUR_IN_LINE, HeadstockLayout.FIVE_IN_LINE, HeadstockLayout.THREE_PLUS_THREE_BASS ->
                (3.6f - s.index * 0.42f).coerceAtLeast(1.7f)
            else ->
                (2.45f - s.index * 0.25f).coerceAtLeast(1.1f)
        }.dp.toPx()

        val baseStringColor = when {
            isSelected -> activeColor
            isTuned -> inTuneColor
            layout == HeadstockLayout.THREE_PLUS_THREE && isWound -> Color(0xFFCFA978) // Phosphor bronze
            layout == HeadstockLayout.TWO_PLUS_TWO -> Color(0xFFDADEE3) // Clear nylon
            else -> Color(0xFFCFD6DE) // Nickel steel
        }

        val offsets = if (s.courseSize == 2) listOf(-1.6.dp.toPx(), 1.6.dp.toPx()) else listOf(0f)

        offsets.forEach { dx ->
            val pBottom = Offset(bottom.x + dx, bottom.y)
            val pNut = Offset(nut.x + dx, nut.y)
            val pPost = Offset(post.x + dx * 0.6f, post.y)

            // Active ringing subtle glow & micro-vibration displacement
            if (isSelected && isRinging) {
                val vib = sin(vibrationPhase) * 1.4.dp.toPx()
                val midX = (pBottom.x + pNut.x) / 2f + vib
                val midY = (pBottom.y + pNut.y) / 2f
                val glowPath = Path().apply {
                    moveTo(pBottom.x, pBottom.y)
                    quadraticTo(midX, midY, pNut.x, pNut.y)
                    lineTo(pPost.x, pPost.y)
                }
                drawPath(
                    path = glowPath,
                    color = activeColor.copy(alpha = 0.28f),
                    style = Stroke(width = baseThickness + 5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = glowPath,
                    color = baseStringColor,
                    style = Stroke(width = baseThickness + 0.5.dp.toPx(), cap = StrokeCap.Round),
                )
            } else {
                // Soft drop shadow on headstock for depth
                drawLine(
                    color = Color(0x40000000),
                    start = Offset(pNut.x + 1.5.dp.toPx(), pNut.y),
                    end = Offset(pPost.x + 1.5.dp.toPx(), pPost.y),
                    strokeWidth = baseThickness,
                )
                drawLine(
                    color = baseStringColor,
                    start = pBottom,
                    end = pNut,
                    strokeWidth = baseThickness,
                )
                drawLine(
                    color = baseStringColor,
                    start = pNut,
                    end = pPost,
                    strokeWidth = baseThickness,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

private fun DrawScope.drawTuningMachineButton(
    layout: HeadstockLayout,
    postCenter: Offset,
    buttonCenter: Offset,
    isOnLeft: Boolean,
    isHighlighted: Boolean,
    highlightColor: Color,
    isSelected: Boolean,
) {
    // Shaft connecting headstock edge to tuning button
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFECEFF3), Color(0xFF6B747E), Color(0xFFD5DCE3)),
            startY = buttonCenter.y - 3.dp.toPx(),
            endY = buttonCenter.y + 3.dp.toPx(),
        ),
        start = postCenter,
        end = buttonCenter,
        strokeWidth = 4.6.dp.toPx(),
    )

    val isViolin = layout == HeadstockLayout.VIOLIN_SCROLL
    val isBass = layout == HeadstockLayout.FOUR_IN_LINE ||
        layout == HeadstockLayout.FIVE_IN_LINE ||
        layout == HeadstockLayout.THREE_PLUS_THREE_BASS

    val btnW = when {
        isBass -> 20.dp.toPx()
        layout == HeadstockLayout.SIX_IN_LINE -> 15.dp.toPx()
        else -> 17.dp.toPx()
    }
    val btnH = when {
        isBass -> 26.dp.toPx()
        isViolin -> 14.dp.toPx()
        layout == HeadstockLayout.SIX_IN_LINE -> 18.dp.toPx()
        else -> 22.dp.toPx()
    }

    val topLeft = Offset(buttonCenter.x - btnW / 2f, buttonCenter.y - btnH / 2f)
    val rotationDeg = if (layout == HeadstockLayout.SIX_IN_LINE || isBass) {
        if (isOnLeft) -16f else 16f
    } else 0f

    rotate(degrees = rotationDeg, pivot = buttonCenter) {
        if (isSelected) {
            drawRoundRect(
                color = highlightColor.copy(alpha = 0.28f),
                topLeft = Offset(topLeft.x - 3.dp.toPx(), topLeft.y - 3.dp.toPx()),
                size = Size(btnW + 6.dp.toPx(), btnH + 6.dp.toPx()),
                cornerRadius = CornerRadius(9.dp.toPx()),
            )
        }

        val buttonBrush = if (isViolin) {
            Brush.verticalGradient(
                colors = listOf(Color(0xFF3E3632), Color(0xFF1A1614), Color(0xFF2D2724)),
                startY = topLeft.y,
                endY = topLeft.y + btnH,
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color(0xFFF3F6F9), Color(0xFFA9B3BE), Color(0xFF606974), Color(0xFFD7DEE6)),
                startY = topLeft.y,
                endY = topLeft.y + btnH,
            )
        }

        drawRoundRect(
            brush = buttonBrush,
            topLeft = topLeft,
            size = Size(btnW, btnH),
            cornerRadius = CornerRadius(if (isBass) 10.dp.toPx() else 7.dp.toPx()),
        )
        drawRoundRect(
            color = if (isHighlighted) highlightColor else Color(0x55222830),
            topLeft = topLeft,
            size = Size(btnW, btnH),
            cornerRadius = CornerRadius(if (isBass) 10.dp.toPx() else 7.dp.toPx()),
            style = Stroke(width = if (isHighlighted) 1.6.dp.toPx() else 1.dp.toPx()),
        )
    }
}

private fun buildAcousticThreePlusThreePath(w: Float, h: Float): Path = Path().apply {
    // Original FRET sculpted crown 3+3 headstock silhouette
    moveTo(w * 0.34f, h * 0.11f)
    cubicTo(w * 0.41f, h * 0.08f, w * 0.45f, h * 0.045f, w * 0.50f, h * 0.045f)
    cubicTo(w * 0.55f, h * 0.045f, w * 0.59f, h * 0.08f, w * 0.66f, h * 0.11f)
    // Gentle inward waist then flare down sides
    lineTo(w * 0.675f, h * 0.64f)
    cubicTo(w * 0.66f, h * 0.72f, w * 0.605f, h * 0.76f, w * 0.596f, h * 0.80f)
    lineTo(w * 0.404f, h * 0.80f)
    cubicTo(w * 0.395f, h * 0.76f, w * 0.34f, h * 0.72f, w * 0.325f, h * 0.64f)
    close()
}

private fun buildElectricSixInLinePath(w: Float, h: Float, leftHanded: Boolean): Path {
    fun mx(x: Float) = (if (leftHanded) 1f - x else x) * w
    return Path().apply {
        // Original sleek offset 6-in-line headstock silhouette
        moveTo(mx(0.56f), h * 0.06f)
        cubicTo(mx(0.67f), h * 0.035f, mx(0.75f), h * 0.11f, mx(0.72f), h * 0.21f)
        cubicTo(mx(0.665f), h * 0.31f, mx(0.66f), h * 0.54f, mx(0.665f), h * 0.68f)
        cubicTo(mx(0.665f), h * 0.74f, mx(0.65f), h * 0.78f, mx(0.648f), h * 0.80f)
        lineTo(mx(0.472f), h * 0.80f)
        cubicTo(mx(0.46f), h * 0.75f, mx(0.41f), h * 0.73f, mx(0.385f), h * 0.68f)
        // Diagonal inline peg rail edge
        lineTo(mx(0.54f), h * 0.11f)
        cubicTo(mx(0.546f), h * 0.085f, mx(0.55f), h * 0.068f, mx(0.56f), h * 0.06f)
        close()
    }
}

private fun buildBassInlinePath(w: Float, h: Float, leftHanded: Boolean): Path {
    fun mx(x: Float) = (if (leftHanded) 1f - x else x) * w
    return Path().apply {
        moveTo(mx(0.54f), h * 0.07f)
        cubicTo(mx(0.68f), h * 0.04f, mx(0.77f), h * 0.14f, mx(0.72f), h * 0.25f)
        cubicTo(mx(0.67f), h * 0.36f, mx(0.66f), h * 0.58f, mx(0.665f), h * 0.72f)
        lineTo(mx(0.655f), h * 0.80f)
        lineTo(mx(0.465f), h * 0.80f)
        cubicTo(mx(0.44f), h * 0.74f, mx(0.39f), h * 0.71f, mx(0.375f), h * 0.65f)
        lineTo(mx(0.515f), h * 0.12f)
        close()
    }
}

private fun buildUkulelePath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.375f, h * 0.16f)
    cubicTo(w * 0.44f, h * 0.12f, w * 0.56f, h * 0.12f, w * 0.625f, h * 0.16f)
    lineTo(w * 0.635f, h * 0.65f)
    cubicTo(w * 0.62f, h * 0.72f, w * 0.585f, h * 0.76f, w * 0.575f, h * 0.80f)
    lineTo(w * 0.425f, h * 0.80f)
    cubicTo(w * 0.415f, h * 0.76f, w * 0.38f, h * 0.72f, w * 0.365f, h * 0.65f)
    close()
}

private fun buildViolinScrollPath(w: Float, h: Float): Path = Path().apply {
    // Classic carved violin scroll volute & tapered pegbox
    moveTo(w * 0.43f, h * 0.16f)
    cubicTo(w * 0.41f, h * 0.07f, w * 0.59f, h * 0.07f, w * 0.57f, h * 0.16f)
    lineTo(w * 0.59f, h * 0.64f)
    cubicTo(w * 0.585f, h * 0.73f, w * 0.575f, h * 0.77f, w * 0.575f, h * 0.80f)
    lineTo(w * 0.425f, h * 0.80f)
    cubicTo(w * 0.425f, h * 0.77f, w * 0.415f, h * 0.73f, w * 0.41f, h * 0.64f)
    close()
}

private fun buildMandolinPath(w: Float, h: Float): Path = Path().apply {
    // Ornate open-scroll A-style / snakehead mandolin crest
    moveTo(w * 0.36f, h * 0.13f)
    cubicTo(w * 0.42f, h * 0.08f, w * 0.46f, h * 0.12f, w * 0.50f, h * 0.06f)
    cubicTo(w * 0.54f, h * 0.12f, w * 0.58f, h * 0.08f, w * 0.64f, h * 0.13f)
    lineTo(w * 0.635f, h * 0.66f)
    cubicTo(w * 0.62f, h * 0.73f, w * 0.58f, h * 0.76f, w * 0.575f, h * 0.80f)
    lineTo(w * 0.425f, h * 0.80f)
    cubicTo(w * 0.42f, h * 0.76f, w * 0.38f, h * 0.73f, w * 0.365f, h * 0.66f)
    close()
}

/**
 * Dedicated precision 12-note Chromatic Pitch Wheel for Chromatic Tuner mode.
 */
@Composable
fun ChromaticPitchWheel(
    detectedMidiNote: Int?,
    hasSignal: Boolean,
    direction: TuningDirection,
    accidentalPreference: AccidentalPreference,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val notes = NoteCalculator.allPitchClassNames(accidentalPreference)
    val detectedPitchClass = if (hasSignal && detectedMidiNote != null) ((detectedMidiNote % 12) + 12) % 12 else -1

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chromatic_pitch_wheel"),
        contentAlignment = Alignment.Center,
    ) {
        val diameter = minOf(maxWidth, maxHeight).coerceAtMost(276.dp)
        val radiusPx = with(androidx.compose.ui.platform.LocalDensity.current) { (diameter / 2 - 28.dp).toPx() }
        val chipSize = 40.dp
        val chipHalfPx = with(androidx.compose.ui.platform.LocalDensity.current) { (chipSize / 2).toPx() }

        Box(
            modifier = Modifier.size(diameter),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val ringR = size.minDimension / 2f - 28.dp.toPx()

                // Outer precision track
                drawCircle(
                    color = colors.border,
                    radius = ringR,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                // Inner technical calibration ring
                drawCircle(
                    color = colors.borderSubtle,
                    radius = ringR * 0.62f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Radial spoke to detected pitch class
                if (detectedPitchClass in 0..11) {
                    val angle = Math.toRadians(-90.0 + detectedPitchClass * 30.0)
                    val end = Offset(
                        center.x + (ringR - 22.dp.toPx()) * cos(angle).toFloat(),
                        center.y + (ringR - 22.dp.toPx()) * sin(angle).toFloat(),
                    )
                    val spokeColor = if (direction == TuningDirection.IN_TUNE) colors.accent else colors.warning
                    drawLine(
                        color = spokeColor,
                        start = center,
                        end = end,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = spokeColor, radius = 4.dp.toPx(), center = center)
                } else {
                    drawCircle(color = colors.textMuted, radius = 3.dp.toPx(), center = center)
                }
            }

            notes.forEachIndexed { pitchClass, name ->
                val angle = Math.toRadians(-90.0 + pitchClass * 30.0)
                val xOff = (radiusPx * cos(angle)).roundToInt()
                val yOff = (radiusPx * sin(angle)).roundToInt()
                val isActive = pitchClass == detectedPitchClass
                val activeColor = if (direction == TuningDirection.IN_TUNE) colors.accent else colors.warning
                val shape = RoundedCornerShape(10.dp)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(xOff, yOff) }
                        .size(chipSize)
                        .clip(shape)
                        .background(if (isActive) activeColor.copy(alpha = 0.2f) else colors.surface)
                        .border(
                            width = if (isActive) 1.6.dp else 1.dp,
                            color = if (isActive) activeColor else colors.border,
                            shape = shape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = NoteCalculator.formatNoteDisplay(name),
                        style = FretTheme.typography.technicalChip,
                        color = if (isActive) activeColor else colors.textSecondary,
                    )
                }
            }

            // Center label
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "CHROMATIC",
                    style = FretTheme.typography.microMono,
                    color = colors.textMuted,
                )
                Text(
                    text = "12-TET",
                    style = FretTheme.typography.sectionLabel,
                    color = colors.textSecondary,
                )
            }
        }
    }
}
