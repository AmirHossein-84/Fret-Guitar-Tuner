package com.example.feature.tuner.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretTheme
import com.example.core.model.TuningDirection
import com.example.core.music.NoteCalculator
import java.util.Locale

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun NoteDisplay(
    hasSignal: Boolean,
    detectedNoteName: String?,
    detectedOctave: Int?,
    detectedFrequencyHz: Double?,
    targetNoteName: String?,
    targetOctave: Int?,
    targetFrequencyHz: Double?,
    centsDeviation: Double,
    direction: TuningDirection,
    isReferenceTonePlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val typography = FretTheme.typography

    val displayNote = when {
        hasSignal && detectedNoteName != null -> NoteCalculator.formatNoteDisplay(detectedNoteName)
        targetNoteName != null -> NoteCalculator.formatNoteDisplay(targetNoteName)
        else -> ""
    }
    val displayOctave = when {
        hasSignal && detectedOctave != null -> detectedOctave.toString()
        targetOctave != null -> targetOctave.toString()
        else -> ""
    }

    val noteColor by animateColorAsState(
        targetValue = when {
            !hasSignal -> colors.textMuted
            direction == TuningDirection.IN_TUNE -> colors.accent
            direction == TuningDirection.TOO_LOW_WRONG_STRING ||
                direction == TuningDirection.TOO_HIGH_WRONG_STRING -> colors.error
            else -> colors.textPrimary
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "note_color",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 124.dp)
            .testTag("note_display"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (displayNote.isEmpty()) {
            TuningStatusIndicator(direction, hasSignal, isReferenceTonePlaying)
            return@Column
        }
        AnimatedContent(
            targetState = displayNote to displayOctave,
            transitionSpec = {
                fadeIn(tween(FretSpacing.ANIM_FAST_MS)) togetherWith fadeOut(tween(FretSpacing.ANIM_FAST_MS))
            },
            label = "note_transition",
        ) { (note, octave) ->
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = note,
                    style = typography.noteHero,
                    color = noteColor,
                    modifier = Modifier.testTag("detected_note_text"),
                )
                if (octave.isNotEmpty()) {
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = octave,
                        style = typography.octaveHero,
                        color = noteColor.copy(alpha = 0.78f),
                        modifier = Modifier.padding(bottom = 7.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Tabular technical telemetry row: Detected Hz · Target Hz · Cents
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm, Alignment.CenterHorizontally),
        ) {
            val detectedFreqText = if (hasSignal && detectedFrequencyHz != null) {
                String.format(Locale.US, "%.2f Hz", detectedFrequencyHz)
            } else {
                ""
            }
            if (hasSignal) Text(
                text = detectedFreqText,
                style = typography.frequencyPrimary,
                color = if (hasSignal) colors.textPrimary else colors.textMuted,
                modifier = Modifier.testTag("detected_freq_text"),
            )

            if (targetFrequencyHz != null) {
                if (hasSignal) Box(
                    modifier = Modifier
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(colors.border),
                )
                Text(
                    text = String.format(Locale.US, "TGT %.2f Hz", targetFrequencyHz),
                    style = typography.technicalChip,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("target_freq_text"),
                )
            }

            if (hasSignal) {
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(colors.border),
                )
                val centsColor = when (direction) {
                    TuningDirection.IN_TUNE -> colors.accent
                    TuningDirection.TOO_LOW_WRONG_STRING,
                    TuningDirection.TOO_HIGH_WRONG_STRING -> colors.error
                    else -> colors.warning
                }
                Text(
                    text = String.format(Locale.US, "%+.1f c", centsDeviation),
                    style = typography.centsReadout,
                    color = centsColor,
                    modifier = Modifier.testTag("cents_readout_text"),
                )
            }
        }

        Spacer(Modifier.height(FretSpacing.sm))

        TuningStatusIndicator(
            direction = direction,
            hasSignal = hasSignal,
            isReferenceTonePlaying = isReferenceTonePlaying,
        )
    }
}

@Composable
fun TuningStatusIndicator(
    direction: TuningDirection,
    hasSignal: Boolean,
    isReferenceTonePlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors

    val label = when {
        isReferenceTonePlaying -> stringResource(R.string.status_ref_tone_playing)
        !hasSignal && direction == TuningDirection.LISTENING -> stringResource(R.string.status_listening)
        !hasSignal -> stringResource(R.string.status_pluck_string)
        direction == TuningDirection.IN_TUNE -> "✓  " + stringResource(R.string.status_in_tune)
        direction == TuningDirection.TUNE_UP -> "▲  " + stringResource(R.string.status_tune_up)
        direction == TuningDirection.TUNE_DOWN -> "▼  " + stringResource(R.string.status_tune_down)
        direction == TuningDirection.TOO_LOW_WRONG_STRING -> "▲▲  " + stringResource(R.string.status_too_low)
        direction == TuningDirection.TOO_HIGH_WRONG_STRING -> "▼▼  " + stringResource(R.string.status_too_high)
        else -> stringResource(R.string.status_listening)
    }

    val fg by animateColorAsState(
        targetValue = when {
            isReferenceTonePlaying -> colors.accent
            !hasSignal -> colors.textSecondary
            direction == TuningDirection.IN_TUNE -> colors.accent
            direction == TuningDirection.TOO_LOW_WRONG_STRING ||
                direction == TuningDirection.TOO_HIGH_WRONG_STRING -> colors.error
            else -> colors.warning
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "status_fg",
    )

    val bg by animateColorAsState(
        targetValue = when {
            isReferenceTonePlaying -> colors.accentSubtle
            !hasSignal -> colors.surface
            direction == TuningDirection.IN_TUNE -> colors.accentSubtle
            direction == TuningDirection.TOO_LOW_WRONG_STRING ||
                direction == TuningDirection.TOO_HIGH_WRONG_STRING -> colors.errorSubtle
            else -> colors.warningSubtle
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "status_bg",
    )

    val border by animateColorAsState(
        targetValue = when {
            isReferenceTonePlaying -> colors.accent.copy(alpha = 0.55f)
            !hasSignal -> colors.border
            direction == TuningDirection.IN_TUNE -> colors.accent.copy(alpha = 0.7f)
            direction == TuningDirection.TOO_LOW_WRONG_STRING ||
                direction == TuningDirection.TOO_HIGH_WRONG_STRING -> colors.error.copy(alpha = 0.6f)
            else -> colors.warning.copy(alpha = 0.55f)
        },
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "status_border",
    )

    val shape = RoundedCornerShape(FretSpacing.radiusSm)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = FretSpacing.md, vertical = 6.dp)
            .testTag("tuning_status_indicator")
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FretTheme.typography.sectionLabel,
            color = fg,
        )
    }
}
