package com.example.feature.tuner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.example.core.model.HeadstockLayout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.audio.AudioCaptureError
import com.example.core.audio.DebugSignalSimulator
import com.example.core.designsystem.FretPrecisionButton
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretSurfacePanel
import com.example.core.designsystem.FretTheme
import com.example.core.designsystem.FretWordmark
import com.example.core.designsystem.SettingsHardwareIcon
import com.example.core.model.TuningDirection
import com.example.data.tunings.TuningCatalog
import com.example.feature.tuner.components.AutoManualControl
import com.example.feature.tuner.components.HeadstockVisualizer
import com.example.feature.tuner.components.InstrumentSelector
import com.example.feature.tuner.components.NoteDisplay
import com.example.feature.tuner.components.PrecisionPitchMeter
import com.example.feature.tuner.components.ReferenceToneControl
import com.example.feature.tuner.components.TuningProgressBar
import java.util.Locale

@Composable
fun TunerRoute(
    viewModel: TunerViewModel,
    onOpenTunings: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        permissionRequestedOnce = true
        if (!granted) {
            val activity = context as? android.app.Activity
            permanentlyDenied = activity != null &&
                !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO,
                )
        } else {
            permanentlyDenied = false
        }
        viewModel.updateLifecycleState(
            active = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
            permissionGranted = granted,
        )
    }

    // Request microphone permission cleanly in context on first launch if not granted
    LaunchedEffect(Unit) {
        if (!hasMicPermission && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Keep screen awake while actively tuning if setting enabled
    DisposableEffect(view, uiState.keepScreenAwake) {
        view.keepScreenOn = uiState.keepScreenAwake
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Haptic pulse when a string locks cleanly in tune
    LaunchedEffect(viewModel) {
        viewModel.inTuneHapticEvents.collect {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Tie AudioRecord cleanly to foreground lifecycle & screen visibility
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasMicPermission = granted
                    if (granted) permanentlyDenied = false
                    viewModel.updateLifecycleState(active = true, permissionGranted = granted)
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    viewModel.updateLifecycleState(active = false, permissionGranted = hasMicPermission)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.updateLifecycleState(active = false, permissionGranted = hasMicPermission)
        }
    }

    TunerScreen(
        uiState = uiState,
        hasMicPermission = hasMicPermission,
        permanentlyDenied = permanentlyDenied,
        onRequestPermission = {
            if (permanentlyDenied) {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onRetryMic = viewModel::retryMicrophone,
        onOpenTunings = onOpenTunings,
        onOpenSettings = onOpenSettings,
        onAutoModeChange = viewModel::setAutoMode,
        onSelectString = viewModel::selectString,
        onResetProgress = viewModel::resetTunedProgress,
        onToggleReferenceTone = viewModel::toggleReferenceTone,
        onCycleWaveform = viewModel::cycleReferenceToneWaveform,
        onToggleDebugSim = { viewModel.setDebugSimulationEnabled(!uiState.debugSimEnabled) },
        onDebugSimString = viewModel::updateDebugSimString,
        onDebugSimCents = viewModel::updateDebugSimCents,
        onDebugSimMode = viewModel::updateDebugSimMode,
        modifier = modifier,
    )
}

@Composable
fun TunerScreen(
    uiState: TunerUiState,
    hasMicPermission: Boolean,
    permanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onRetryMic: () -> Unit,
    onOpenTunings: () -> Unit,
    onOpenSettings: () -> Unit,
    onAutoModeChange: (Boolean) -> Unit,
    onSelectString: (Int) -> Unit,
    onResetProgress: () -> Unit,
    onToggleReferenceTone: () -> Unit,
    onCycleWaveform: () -> Unit,
    onToggleDebugSim: () -> Unit,
    onDebugSimString: (Int) -> Unit,
    onDebugSimCents: (Float) -> Unit,
    onDebugSimMode: (DebugSignalSimulator.SignalMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val contentModifier = Modifier.verticalScroll(rememberScrollState())
        val inlineSix = uiState.tuning.headstockLayout == HeadstockLayout.SIX_IN_LINE && uiState.tuning.stringCount == 6
        val acousticSix = uiState.tuning.headstockLayout == HeadstockLayout.THREE_PLUS_THREE && uiState.tuning.stringCount == 6
        val flankNeck = (inlineSix || acousticSix) && maxWidth >= 360.dp &&
            maxHeight >= 698.dp && LocalDensity.current.fontScale <= 1.1f
        val instrumentHeight = if (flankNeck) {
            (maxHeight - 312.dp).coerceAtMost(minOf(580.dp, maxWidth * 1.16f))
        } else {
            (maxHeight - 384.dp).coerceIn(if (inlineSix) 330.dp else 300.dp, 560.dp)
        }
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .then(contentModifier)
                .padding(horizontal = FretSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // A. Compact Studio Header: FRET. wordmark + Settings icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = FretSpacing.sm, bottom = FretSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                ) {
                    FretWordmark()
                    if (flankNeck && uiState.tunedStringIndices.isNotEmpty()) {
                        Text(
                            text = "${uiState.tunedStringIndices.size}/6 tuned · Reset",
                            style = FretTheme.typography.bodySecondary,
                            color = colors.accent,
                            modifier = Modifier.testTag("reset_progress_button")
                                .clickable(role = Role.Button, onClick = onResetProgress)
                                .padding(horizontal = 4.dp, vertical = 15.dp),
                        )
                    } else if (flankNeck) {
                        Text(
                            text = "A4 ${uiState.a4ReferenceHz} Hz · ±${uiState.accuracy.toleranceCents.toInt()}c",
                            style = FretTheme.typography.technicalChip,
                            color = colors.textMuted,
                        )
                    } else if (uiState.a4ReferenceHz != 440 && this@BoxWithConstraints.maxWidth >= 360.dp) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "A4=${uiState.a4ReferenceHz}",
                                style = FretTheme.typography.microMono,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FretSpacing.xs),
                ) {
                    // Strictly debug-only simulator launcher for emulator verification
                    if (BuildConfig.DEBUG) {
                        val simShape = RoundedCornerShape(FretSpacing.radiusSm)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = FretSpacing.minTouchTarget, minHeight = FretSpacing.minTouchTarget)
                                .testTag("debug_sim_toggle_button")
                                .semantics { contentDescription = "Toggle debug signal simulator" }
                                .clickable(
                                    role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = false, color = colors.warning),
                                    onClick = onToggleDebugSim,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(simShape)
                                    .background(if (uiState.debugSimEnabled) colors.warningSubtle else colors.surface)
                                    .border(
                                        1.dp,
                                        if (uiState.debugSimEnabled) colors.warning else colors.border,
                                        simShape,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = if (uiState.debugSimEnabled) colors.warning else colors.textMuted,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "SIM",
                                    style = FretTheme.typography.microMono,
                                    color = if (uiState.debugSimEnabled) colors.warning else colors.textMuted,
                                )
                            }
                        }
                    }

                    val settingsCd = stringResource(R.string.cd_open_settings)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = FretSpacing.minTouchTarget, minHeight = FretSpacing.minTouchTarget)
                            .testTag("open_settings_button")
                            .semantics { contentDescription = settingsCd }
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false, color = colors.accent),
                                onClick = onOpenSettings,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(FretSpacing.radiusSm))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(FretSpacing.radiusSm)),
                            contentAlignment = Alignment.Center,
                        ) {
                            SettingsHardwareIcon(color = colors.textPrimary, size = 20.dp)
                        }
                    }
                }
            }

            // B. Instrument & Tuning Selector + AUTO | MANUAL Segmented Control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = FretSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
            ) {
                InstrumentSelector(
                    tuning = uiState.tuning,
                    accidentalPreference = uiState.accidentalPreference,
                    onClick = onOpenTunings,
                    modifier = Modifier.weight(1f),
                )
                if (!uiState.tuning.isChromatic) {
                    AutoManualControl(
                        autoMode = uiState.autoMode,
                        onModeChange = onAutoModeChange,
                    )
                }
            }

            // Permission or Microphone Error Banner (shown only when needed and not in debug sim)
            AnimatedVisibility(
                visible = (!hasMicPermission || uiState.audioError != null) && !uiState.debugSimEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                MicrophoneStatusBanner(
                    hasMicPermission = hasMicPermission,
                    permanentlyDenied = permanentlyDenied,
                    audioError = uiState.audioError,
                    onRequestPermission = onRequestPermission,
                    onRetry = onRetryMic,
                    modifier = Modifier.padding(bottom = FretSpacing.sm),
                )
            }

            // Debug-Only Signal Simulator Panel (prominently marked as simulation)
            AnimatedVisibility(
                visible = BuildConfig.DEBUG && uiState.debugSimEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                DebugSimulatorStrip(
                    uiState = uiState,
                    onSelectString = onDebugSimString,
                    onCentsChange = onDebugSimCents,
                    onModeChange = onDebugSimMode,
                    onClose = onToggleDebugSim,
                    modifier = Modifier.padding(bottom = FretSpacing.sm),
                )
            }

            // C & D. Precision Tuning Meter + Real-Time Note Readout
            PrecisionPitchMeter(
                centsDeviation = uiState.centsDeviation,
                hasSignal = uiState.hasSignal,
                direction = uiState.direction,
                toleranceCents = uiState.accuracy.toleranceCents,
            )

            Spacer(Modifier.height(FretSpacing.xs))

            NoteDisplay(
                hasSignal = uiState.hasSignal,
                detectedNoteName = uiState.detectedNoteName,
                detectedOctave = uiState.detectedOctave,
                detectedFrequencyHz = uiState.detectedFrequencyHz,
                targetNoteName = uiState.targetNoteName,
                targetOctave = uiState.targetOctave,
                targetFrequencyHz = uiState.targetFrequencyHz,
                centsDeviation = uiState.centsDeviation,
                direction = uiState.direction,
                isReferenceTonePlaying = uiState.isReferenceTonePlaying,
            )

            Spacer(Modifier.height(FretSpacing.xs))

            val targetLabel = if (uiState.targetNoteName != null && uiState.targetOctave != null) {
                "${uiState.targetNoteName}${uiState.targetOctave}"
            } else {
                uiState.tuning.strings.firstOrNull()?.label(
                    uiState.tuning.effectiveAccidental(uiState.accidentalPreference),
                ) ?: "A4"
            }
            Box(Modifier.fillMaxWidth().height(instrumentHeight)) {
                HeadstockVisualizer(
                    tuning = uiState.tuning,
                    activeStringIndex = uiState.selectedStringIndex,
                    tunedStringIndices = uiState.tunedStringIndices,
                    direction = uiState.direction,
                    hasSignal = uiState.hasSignal,
                    detectedMidiNote = uiState.detectedMidiNote,
                    accidentalPreference = uiState.accidentalPreference,
                    leftHanded = uiState.leftHandedMode,
                    onStringSelected = onSelectString,
                    modifier = Modifier.fillMaxSize(),
                )
                if (flankNeck) {
                    ReferenceToneControl(
                        isPlaying = uiState.isReferenceTonePlaying,
                        targetLabel = targetLabel,
                        waveform = uiState.referenceToneWaveform,
                        onToggleTone = onToggleReferenceTone,
                        onCycleWaveform = onCycleWaveform,
                        flankNeck = true,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
            }
            if (!uiState.tuning.isChromatic && !flankNeck) {
                TuningProgressBar(
                    tunedCount = uiState.tunedStringIndices.size,
                    totalStrings = uiState.tuning.stringCount,
                    onResetProgress = onResetProgress,
                )
            }
            if (!flankNeck) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ReferenceToneControl(
                        isPlaying = uiState.isReferenceTonePlaying,
                        targetLabel = targetLabel,
                        waveform = uiState.referenceToneWaveform,
                        onToggleTone = onToggleReferenceTone,
                        onCycleWaveform = onCycleWaveform,
                    )

                    Text(
                        text = "±${uiState.accuracy.toleranceCents.toInt()}c · ${uiState.a4ReferenceHz}Hz",
                        style = FretTheme.typography.microMono,
                        color = colors.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun MicrophoneStatusBanner(
    hasMicPermission: Boolean,
    permanentlyDenied: Boolean,
    audioError: AudioCaptureError?,
    onRequestPermission: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    FretSurfacePanel(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = colors.surface,
        borderColor = colors.warning.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier.padding(FretSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MicOff,
                    contentDescription = null,
                    tint = colors.warning,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (!hasMicPermission) {
                        stringResource(R.string.mic_permission_title)
                    } else {
                        stringResource(R.string.mic_error_unavailable)
                    },
                    style = FretTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
            }

            Text(
                text = when {
                    !hasMicPermission && permanentlyDenied -> stringResource(R.string.mic_permission_denied_permanently)
                    !hasMicPermission -> stringResource(R.string.mic_permission_rationale)
                    audioError == AudioCaptureError.PERMISSION_DENIED -> stringResource(R.string.mic_permission_rationale)
                    else -> "Close other apps using the microphone and retry."
                },
                style = FretTheme.typography.bodySecondary,
                color = colors.textSecondary,
            )

            FretPrecisionButton(
                text = when {
                    !hasMicPermission && permanentlyDenied -> stringResource(R.string.mic_permission_settings)
                    !hasMicPermission -> stringResource(R.string.mic_permission_grant)
                    else -> stringResource(R.string.mic_retry)
                },
                onClick = if (!hasMicPermission) onRequestPermission else onRetry,
                accent = true,
                testTag = "mic_action_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DebugSimulatorStrip(
    uiState: TunerUiState,
    onSelectString: (Int) -> Unit,
    onCentsChange: (Float) -> Unit,
    onModeChange: (DebugSignalSimulator.SignalMode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    FretSurfacePanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("debug_simulator_panel"),
        backgroundColor = colors.backgroundSecondary,
        borderColor = colors.warning.copy(alpha = 0.7f),
    ) {
        Column(
            modifier = Modifier.padding(FretSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FretSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "DEBUG SIMULATION MODE · NOT LIVE MIC",
                    style = FretTheme.typography.microMono,
                    color = colors.warning,
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close debug simulator",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onClose)
                        .padding(14.dp),
                )
            }

            if (uiState.tuning.strings.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val effAcc = uiState.tuning.effectiveAccidental(uiState.accidentalPreference)
                    uiState.tuning.strings.forEach { s ->
                        val active = uiState.debugSimStringIndex == s.index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) colors.warningSubtle else colors.surface)
                                .border(
                                    1.dp,
                                    if (active) colors.warning else colors.border,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { onSelectString(s.index) }
                                .defaultMinSize(minHeight = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = s.label(effAcc),
                                style = FretTheme.typography.microMono,
                                color = if (active) colors.warning else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
            ) {
                Text(
                    text = String.format(Locale.US, "%+.0fc", uiState.debugSimCentsOffset),
                    style = FretTheme.typography.technicalChip,
                    color = colors.textPrimary,
                    modifier = Modifier.width(44.dp),
                )
                Slider(
                    value = uiState.debugSimCentsOffset,
                    onValueChange = onCentsChange,
                    valueRange = -60f..60f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.warning,
                        activeTrackColor = colors.warning,
                        inactiveTrackColor = colors.border,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    "Flat" to { onModeChange(DebugSignalSimulator.SignalMode.GUITAR_HARMONIC); onCentsChange(-22f) },
                    "In Tune" to { onModeChange(DebugSignalSimulator.SignalMode.GUITAR_HARMONIC); onCentsChange(0f) },
                    "Sharp" to { onModeChange(DebugSignalSimulator.SignalMode.GUITAR_HARMONIC); onCentsChange(24f) },
                    "Silence" to { onModeChange(DebugSignalSimulator.SignalMode.NO_SIGNAL) },
                    "Noise" to { onModeChange(DebugSignalSimulator.SignalMode.LOW_CONFIDENCE_NOISE) },
                ).forEach { (lbl, action) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(6.dp))
                            .clickable(onClick = action)
                            .defaultMinSize(minHeight = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = lbl,
                            style = FretTheme.typography.microMono,
                            color = colors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101419, widthDp = 412, heightDp = 892)
@Composable
private fun PreviewTunerAcousticInTune() {
    FretTheme {
        TunerScreen(
            uiState = TunerUiState(
                tuning = TuningCatalog.acousticGuitarTunings.first(),
                hasSignal = true,
                selectedStringIndex = 0,
                detectedNoteName = "E",
                detectedOctave = 2,
                detectedFrequencyHz = 82.41,
                targetNoteName = "E",
                targetOctave = 2,
                targetFrequencyHz = 82.41,
                centsDeviation = -0.4,
                direction = TuningDirection.IN_TUNE,
                tunedStringIndices = setOf(0, 1, 2),
            ),
            hasMicPermission = true,
            permanentlyDenied = false,
            onRequestPermission = {},
            onRetryMic = {},
            onOpenTunings = {},
            onOpenSettings = {},
            onAutoModeChange = {},
            onSelectString = {},
            onResetProgress = {},
            onToggleReferenceTone = {},
            onCycleWaveform = {},
            onToggleDebugSim = {},
            onDebugSimString = {},
            onDebugSimCents = {},
            onDebugSimMode = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101419, widthDp = 412, heightDp = 892)
@Composable
private fun PreviewTunerElectricFlat() {
    FretTheme {
        TunerScreen(
            uiState = TunerUiState(
                tuning = TuningCatalog.electricGuitarTunings.first(),
                hasSignal = true,
                selectedStringIndex = 2,
                detectedNoteName = "D",
                detectedOctave = 3,
                detectedFrequencyHz = 145.12,
                targetNoteName = "D",
                targetOctave = 3,
                targetFrequencyHz = 146.83,
                centsDeviation = -20.3,
                direction = TuningDirection.TUNE_UP,
                tunedStringIndices = setOf(0, 1),
            ),
            hasMicPermission = true,
            permanentlyDenied = false,
            onRequestPermission = {},
            onRetryMic = {},
            onOpenTunings = {},
            onOpenSettings = {},
            onAutoModeChange = {},
            onSelectString = {},
            onResetProgress = {},
            onToggleReferenceTone = {},
            onCycleWaveform = {},
            onToggleDebugSim = {},
            onDebugSimString = {},
            onDebugSimCents = {},
            onDebugSimMode = {},
        )
    }
}
