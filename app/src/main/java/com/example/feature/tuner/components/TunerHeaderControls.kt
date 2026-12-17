package com.example.feature.tuner.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.FretSegmentedControl
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretTheme
import com.example.core.model.AccidentalPreference
import com.example.core.model.ReferenceToneWaveform
import com.example.core.model.TuningDefinition

@Composable
fun InstrumentSelector(
    tuning: TuningDefinition,
    accidentalPreference: AccidentalPreference,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusSm)
    val cd = stringResource(R.string.cd_select_tuning) + ", " + tuning.notesSummary(accidentalPreference)

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
            .clip(shape)
            .testTag("instrument_selector")
            .semantics { contentDescription = cd }
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = colors.accent),
                onClick = onClick,
            )
            .padding(vertical = FretSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tuning.instrumentType.displayName,
                    style = FretTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = tuning.name,
                style = FretTheme.typography.technicalChip,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AutoManualControl(
    autoMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val autoLabel = stringResource(R.string.mode_auto)
    val manualLabel = stringResource(R.string.mode_manual)
    FretSegmentedControl(
        options = listOf(true, false),
        selectedOption = autoMode,
        labelFor = { if (it) autoLabel else manualLabel },
        onSelect = onModeChange,
        modifier = modifier.width(136.dp),
        height = 38.dp,
        testTagPrefix = "tuner_mode",
    )
}

@Composable
fun TuningProgressBar(
    tunedCount: Int,
    totalStrings: Int,
    onResetProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (totalStrings <= 0) return
    val colors = FretTheme.colors
    val allTuned = tunedCount >= totalStrings

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tuning_progress"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
        ) {
            if (allTuned) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.all_strings_tuned),
                    style = FretTheme.typography.sectionLabel,
                    color = colors.accent,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until totalStrings) {
                        val filled = i < tunedCount
                        Box(
                            modifier = Modifier
                                .size(width = 12.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (filled) colors.accent else colors.border),
                        )
                    }
                }
                Text(
                    text = "$tunedCount / $totalStrings tuned",
                    style = FretTheme.typography.technicalChip,
                    color = if (tunedCount > 0) colors.textPrimary else colors.textMuted,
                )
            }
        }

        AnimatedVisibility(
            visible = tunedCount > 0,
            enter = fadeIn(tween(FretSpacing.ANIM_FAST_MS)),
            exit = fadeOut(tween(FretSpacing.ANIM_FAST_MS)),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        role = Role.Button,
                        onClick = onResetProgress,
                    )
                    .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                    .padding(horizontal = 8.dp)
                    .testTag("reset_progress_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.reset_progress),
                    tint = colors.textMuted,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.reset_progress),
                    style = FretTheme.typography.microMono,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
fun ReferenceToneControl(
    isPlaying: Boolean,
    targetLabel: String?,
    waveform: ReferenceToneWaveform,
    onToggleTone: () -> Unit,
    onCycleWaveform: () -> Unit,
    modifier: Modifier = Modifier,
    flankNeck: Boolean = false,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusSm)

    val bg by animateColorAsState(
        targetValue = if (isPlaying) colors.accentSubtle else colors.surface,
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "ref_tone_bg",
    )
    val border by animateColorAsState(
        targetValue = if (isPlaying) colors.accent else colors.border,
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "ref_tone_border",
    )
    val fg by animateColorAsState(
        targetValue = if (isPlaying) colors.accent else colors.textPrimary,
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "ref_tone_fg",
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (flankNeck) Arrangement.SpaceBetween else Arrangement.spacedBy(FretSpacing.sm),
    ) {
        // Play / Stop Reference Tone button
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                .clip(shape)
                .background(bg)
                .border(1.dp, border, shape)
                .testTag("reference_tone_button")
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = colors.accent),
                    onClick = onToggleTone,
                )
                .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!flankNeck) Icon(
                imageVector = if (isPlaying) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = stringResource(
                    if (isPlaying) R.string.cd_stop_reference_tone else R.string.cd_play_reference_tone,
                ),
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isPlaying) "Stop ${targetLabel ?: "tone"}" else "Play ${targetLabel ?: ""}".trim(),
                style = FretTheme.typography.sectionLabel,
                color = fg,
            )
        }

        val waveformAction = stringResource(R.string.cd_tone_waveform)
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                .clip(shape)
                .background(colors.backgroundSecondary)
                .border(1.dp, colors.borderSubtle, shape)
                .testTag("reference_tone_waveform_button")
                .semantics { contentDescription = waveformAction }
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = colors.accent),
                    onClick = onCycleWaveform,
                )
                .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (waveform == ReferenceToneWaveform.SINE) "Sine" else "Guitar",
                style = FretTheme.typography.bodySecondary,
                color = colors.textSecondary,
            )
        }
    }
}
