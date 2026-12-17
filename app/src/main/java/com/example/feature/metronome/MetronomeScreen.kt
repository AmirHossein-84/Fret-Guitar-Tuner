package com.example.feature.metronome

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.FretHairlineDivider
import com.example.core.designsystem.FretHardwareToggle
import com.example.core.designsystem.FretPrecisionButton
import com.example.core.designsystem.FretSectionHeader
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretSurfacePanel
import com.example.core.designsystem.FretTheme
import com.example.core.model.TimeSignature
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MetronomeRoute(
    viewModel: MetronomeViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Trigger subtle tactile haptics synced with audio beat events
    LaunchedEffect(viewModel, uiState.hapticFeedback) {
        viewModel.beatEvents.collect { event ->
            if (uiState.hapticFeedback) {
                haptic.performHapticFeedback(
                    if (event.isAccent) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                )
            }
        }
    }

    // Stop metronome cleanly on backgrounding or leaving screen so it never interferes with tuner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.stopMetronome()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopMetronome()
        }
    }

    MetronomeScreen(
        uiState = uiState,
        onTogglePlay = viewModel::togglePlayPause,
        onBpmChange = viewModel::setBpm,
        onAdjustBpm = viewModel::adjustBpm,
        onTapTempo = viewModel::onTapTempo,
        onSelectTimeSignature = viewModel::setTimeSignature,
        onToggleAccentFirst = viewModel::setAccentFirstBeat,
        onToggleHaptics = viewModel::setHapticFeedback,
        onVolumeChange = viewModel::setVolume,
        modifier = modifier,
    )
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun MetronomeScreen(
    uiState: MetronomeUiState,
    onTogglePlay: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onAdjustBpm: (Int) -> Unit,
    onTapTempo: () -> Unit,
    onSelectTimeSignature: (TimeSignature) -> Unit,
    onToggleAccentFirst: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FretSpacing.lg, vertical = FretSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FretSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.metronome_title),
                    style = FretTheme.typography.screenTitle,
                    color = colors.textPrimary,
                )
                Text(
                    text = uiState.timeSignature.displayName,
                    style = FretTheme.typography.sectionLabel,
                    color = colors.accent,
                )
            }

            // Hero Circular Precision Beat Ring + BPM Readout
            FretSurfacePanel(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.backgroundSecondary,
                borderColor = colors.border,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FretSpacing.md, horizontal = FretSpacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FretSpacing.lg),
                ) {
                    CircularBeatDial(
                        bpm = uiState.bpm,
                        tempoMarking = uiState.tempoMarking,
                        beatsPerBar = uiState.timeSignature.beatsPerBar,
                        currentBeat = uiState.currentBeat,
                        isPlaying = uiState.isPlaying,
                        accentFirst = uiState.accentFirstBeat,
                    )

                    // Linear Beat Pip Bar for crisp beat scanning
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("metronome_beat_indicators"),
                        horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (beatIdx in 0 until uiState.timeSignature.beatsPerBar) {
                            val isActive = uiState.isPlaying && uiState.currentBeat == beatIdx
                            val isAccentBeat = beatIdx == 0 && uiState.accentFirstBeat
                            val scale by animateFloatAsState(
                                targetValue = if (isActive) 1.18f else 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                label = "beat_scale",
                            )
                            val fill by animateColorAsState(
                                targetValue = when {
                                    isActive && isAccentBeat -> colors.accent
                                    isActive -> colors.textPrimary
                                    isAccentBeat -> colors.accentSubtle
                                    else -> colors.surface
                                },
                                animationSpec = tween(90),
                                label = "beat_fill",
                            )
                            val border by animateColorAsState(
                                targetValue = when {
                                    isActive && isAccentBeat -> colors.accent
                                    isActive -> colors.textPrimary
                                    isAccentBeat -> colors.accent.copy(alpha = 0.55f)
                                    else -> colors.border
                                },
                                animationSpec = tween(90),
                                label = "beat_border",
                            )

                            Box(
                                modifier = Modifier
                                    .scale(scale)
                                    .weight(1f)
                                    .size(width = 36.dp, height = 28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(fill)
                                    .border(1.dp, border, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${beatIdx + 1}",
                                    style = FretTheme.typography.technicalChip,
                                    color = when {
                                        isActive -> colors.onAccent
                                        isAccentBeat -> colors.accent
                                        else -> colors.textSecondary
                                    },
                                )
                            }
                        }
                    }

                    // Tempo Slider + Fine Step Controls
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                    ) {
                        Slider(
                            value = uiState.bpm.toFloat(),
                            onValueChange = { onBpmChange(it.roundToInt()) },
                            valueRange = 20f..300f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.border,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("metronome_bpm_slider"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                        ) {
                            listOf(-5 to "-5", -1 to "-1", 1 to "+1", 5 to "+5").forEach { (delta, label) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                                        .clip(RoundedCornerShape(FretSpacing.radiusSm))
                                        .background(colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(FretSpacing.radiusSm))
                                        .testTag("bpm_step_$label")
                                        .clickable(
                                            role = Role.Button,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true, color = colors.accent),
                                            onClick = { onAdjustBpm(delta) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = FretTheme.typography.centsReadout,
                                        color = colors.textPrimary,
                                    )
                                }
                            }
                        }
                    }

                    // Primary Transport: START/STOP + TAP TEMPO
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FretSpacing.md),
                    ) {
                        FretPrecisionButton(
                            text = if (uiState.isPlaying) {
                                stringResource(R.string.metronome_stop)
                            } else {
                                stringResource(R.string.metronome_start)
                            },
                            onClick = onTogglePlay,
                            accent = !uiState.isPlaying,
                            testTag = "metronome_play_button",
                            leadingIcon = {
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (uiState.isPlaying) colors.textPrimary else colors.onAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            modifier = Modifier.weight(1.4f),
                        )
                        FretPrecisionButton(
                            text = stringResource(R.string.metronome_tap),
                            onClick = onTapTempo,
                            accent = false,
                            testTag = "metronome_tap_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Time Signature Grid
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
            ) {
                FretSectionHeader(title = stringResource(R.string.metronome_time_sig))
                androidx.compose.foundation.layout.FlowRow(
                    maxItemsInEachRow = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360) 3 else 6,
                    verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                ) {
                    TimeSignature.entries.forEach { sig ->
                        val active = sig == uiState.timeSignature
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                                .clip(RoundedCornerShape(FretSpacing.radiusSm))
                                .background(if (active) colors.accentSubtle else colors.surface)
                                .border(
                                    1.dp,
                                    if (active) colors.accent else colors.border,
                                    RoundedCornerShape(FretSpacing.radiusSm),
                                )
                                .testTag("time_sig_${sig.displayName}")
                                .clickable(
                                    role = Role.Tab,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, color = colors.accent),
                                    onClick = { onSelectTimeSignature(sig) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sig.displayName,
                                style = FretTheme.typography.centsReadout,
                                color = if (active) colors.accent else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            // Audio & Haptic Studio Controls
            FretSurfacePanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.metronome_accent_first),
                                style = FretTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "Play a higher click on beat one",
                                style = FretTheme.typography.bodySecondary,
                                color = colors.textMuted,
                            )
                        }
                        FretHardwareToggle(
                            checked = uiState.accentFirstBeat,
                            onCheckedChange = onToggleAccentFirst,
                            testTag = "metronome_accent_toggle",
                        )
                    }

                    FretHairlineDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.metronome_haptic),
                                style = FretTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "Vibrate on each beat",
                                style = FretTheme.typography.bodySecondary,
                                color = colors.textMuted,
                            )
                        }
                        FretHardwareToggle(
                            checked = uiState.hapticFeedback,
                            onCheckedChange = onToggleHaptics,
                            testTag = "metronome_haptic_toggle",
                        )
                    }

                    FretHairlineDivider()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.metronome_volume),
                                style = FretTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "${(uiState.volume * 100).roundToInt()}%",
                                style = FretTheme.typography.technicalChip,
                                color = colors.accent,
                            )
                        }
                        Slider(
                            value = uiState.volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.border,
                            ),
                            modifier = Modifier.testTag("metronome_volume_slider"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularBeatDial(
    bpm: Int,
    tempoMarking: String,
    beatsPerBar: Int,
    currentBeat: Int,
    isPlaying: Boolean,
    accentFirst: Boolean,
) {
    val colors = FretTheme.colors
    Box(
        modifier = Modifier.size(204.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 10.dp.toPx()

            // Precision outer housing ring
            drawCircle(
                color = colors.border,
                radius = outerR,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            // Subtle inner dial ring
            drawCircle(
                color = colors.borderSubtle,
                radius = outerR - 14.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Radial beat markers around dial perimeter
            for (i in 0 until beatsPerBar) {
                val angle = Math.toRadians(-90.0 + (360.0 * i / beatsPerBar))
                val pt = Offset(
                    x = center.x + outerR * cos(angle).toFloat(),
                    y = center.y + outerR * sin(angle).toFloat(),
                )
                val isCurrent = isPlaying && currentBeat == i
                val isAccent = i == 0 && accentFirst
                val dotColor: Color = when {
                    isCurrent && isAccent -> colors.accent
                    isCurrent -> colors.textPrimary
                    isAccent -> colors.accent.copy(alpha = 0.55f)
                    else -> colors.textMuted
                }
                if (isCurrent) {
                    drawCircle(
                        color = dotColor.copy(alpha = 0.28f),
                        radius = 12.dp.toPx(),
                        center = pt,
                    )
                }
                drawCircle(
                    color = dotColor,
                    radius = if (isCurrent) 5.5.dp.toPx() else if (isAccent) 4.dp.toPx() else 3.dp.toPx(),
                    center = pt,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = tempoMarking,
                style = FretTheme.typography.microMono,
                color = colors.textMuted,
            )
            Text(
                text = bpm.toString(),
                style = FretTheme.typography.bpmHero,
                color = if (isPlaying) colors.accent else colors.textPrimary,
                modifier = Modifier.testTag("metronome_bpm_text"),
            )
            Text(
                text = stringResource(R.string.metronome_bpm),
                style = FretTheme.typography.sectionLabel,
                color = colors.textSecondary,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101419, widthDp = 412, heightDp = 892)
@Composable
private fun PreviewMetronomeScreen() {
    FretTheme {
        MetronomeScreen(
            uiState = MetronomeUiState(
                bpm = 116,
                timeSignature = TimeSignature.FOUR_FOUR,
                isPlaying = true,
                currentBeat = 0,
            ),
            onTogglePlay = {},
            onBpmChange = {},
            onAdjustBpm = {},
            onTapTempo = {},
            onSelectTimeSignature = {},
            onToggleAccentFirst = {},
            onToggleHaptics = {},
            onVolumeChange = {},
        )
    }
}
