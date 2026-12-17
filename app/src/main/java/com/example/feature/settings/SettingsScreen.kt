package com.example.feature.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.dismissOnEscape
import com.example.core.designsystem.FretHairlineDivider
import com.example.core.designsystem.FretHardwareToggle
import com.example.core.designsystem.FretPrecisionButton
import com.example.core.designsystem.FretSectionHeader
import com.example.core.designsystem.FretSegmentedControl
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretSurfacePanel
import com.example.core.designsystem.FretTheme
import com.example.core.designsystem.FretThemeMode
import com.example.core.designsystem.FretWordmark
import com.example.core.model.AccidentalPreference
import com.example.core.model.TuningAccuracy
import com.example.core.music.NoteCalculator
import com.example.core.preferences.FretSettings
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    BackHandler(onBack = onNavigateBack)

    SettingsScreen(
        settings = settings,
        onNavigateBack = onNavigateBack,
        onA4Change = viewModel::setA4ReferenceHz,
        onAccuracyChange = viewModel::setAccuracy,
        onAutoDetectChange = viewModel::setAutoStringDetection,
        onAccidentalChange = viewModel::setAccidentalPreference,
        onLeftHandedChange = viewModel::setLeftHandedMode,
        onKeepAwakeChange = viewModel::setKeepScreenAwake,
        onHapticChange = viewModel::setHapticFeedback,
        onChimeChange = viewModel::setInTuneChime,
        onRefVolumeChange = viewModel::setReferenceToneVolume,
        onThemeChange = viewModel::setThemeMode,
        onResetAll = viewModel::resetAllSettings,
        modifier = modifier,
    )
}

@Composable
fun SettingsScreen(
    settings: FretSettings,
    onNavigateBack: () -> Unit,
    onA4Change: (Int) -> Unit,
    onAccuracyChange: (TuningAccuracy) -> Unit,
    onAutoDetectChange: (Boolean) -> Unit,
    onAccidentalChange: (AccidentalPreference) -> Unit,
    onLeftHandedChange: (Boolean) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onChimeChange: (Boolean) -> Unit,
    onRefVolumeChange: (Float) -> Unit,
    onThemeChange: (FretThemeMode) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    var showResetDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FretSpacing.lg, vertical = FretSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FretSpacing.lg),
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FretSpacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(FretSpacing.radiusSm))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(FretSpacing.radiusSm))
                        .testTag("settings_back_button")
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = colors.accent),
                            onClick = onNavigateBack,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = FretTheme.typography.screenTitle,
                    color = colors.textPrimary,
                )
            }

            // Section 1: TUNER
            Column(verticalArrangement = Arrangement.spacedBy(FretSpacing.sm)) {
                FretSectionHeader(title = stringResource(R.string.settings_section_tuner))
                FretSurfacePanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // A4 Calibration
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FretSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_a4_ref),
                                        style = FretTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "Concert calibration (${NoteCalculator.MIN_A4_HZ}–${NoteCalculator.MAX_A4_HZ} Hz)",
                                        style = FretTheme.typography.bodySecondary,
                                        color = colors.textMuted,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (settings.a4ReferenceHz != 440) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.backgroundSecondary)
                                                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                                .clickable { onA4Change(440) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Text("440", style = FretTheme.typography.microMono, color = colors.textSecondary)
                                        }
                                    }
                                    Text(
                                        text = "${settings.a4ReferenceHz} Hz",
                                        style = FretTheme.typography.centsReadout,
                                        color = colors.accent,
                                        modifier = Modifier.testTag("settings_a4_value"),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.backgroundSecondary)
                                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                        .clickable { onA4Change(settings.a4ReferenceHz - 1) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Remove, "Decrease A4", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }

                                Slider(
                                    value = settings.a4ReferenceHz.toFloat(),
                                    onValueChange = { onA4Change(it.roundToInt()) },
                                    valueRange = NoteCalculator.MIN_A4_HZ.toFloat()..NoteCalculator.MAX_A4_HZ.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = colors.accent,
                                        activeTrackColor = colors.accent,
                                        inactiveTrackColor = colors.border,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_a4_slider"),
                                )

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.backgroundSecondary)
                                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                        .clickable { onA4Change(settings.a4ReferenceHz + 1) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, "Increase A4", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        FretHairlineDivider()

                        // Tuning Accuracy
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FretSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_accuracy),
                                style = FretTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            FretSegmentedControl(
                                options = TuningAccuracy.entries,
                                selectedOption = settings.accuracy,
                                labelFor = {
                                    when (it) {
                                        TuningAccuracy.BEGINNER -> "±5c"
                                        TuningAccuracy.STANDARD -> "±3c"
                                        TuningAccuracy.PRECISION -> "±1c"
                                    }
                                },
                                onSelect = onAccuracyChange,
                                modifier = Modifier.fillMaxWidth(),
                                height = 40.dp,
                                testTagPrefix = "accuracy",
                            )
                            Text(
                                text = when (settings.accuracy) {
                                    TuningAccuracy.BEGINNER -> "Within 5 cents of the target"
                                    TuningAccuracy.STANDARD -> "Within 3 cents of the target"
                                    TuningAccuracy.PRECISION -> "Within 1 cent of the target"
                                },
                                style = FretTheme.typography.bodySecondary,
                                color = colors.textMuted,
                            )
                        }

                        FretHairlineDivider()

                        // Accidental Notation
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FretSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_notation),
                                style = FretTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            FretSegmentedControl(
                                options = AccidentalPreference.entries,
                                selectedOption = settings.accidentalPreference,
                                labelFor = { it.displayLabel },
                                onSelect = onAccidentalChange,
                                modifier = Modifier.fillMaxWidth(),
                                height = 40.dp,
                                testTagPrefix = "notation",
                            )
                        }

                        FretHairlineDivider()

                        SettingsToggleRow(
                            title = stringResource(R.string.settings_auto_detect),
                            subtitle = "Automatically track closest string in tuning",
                            checked = settings.autoStringDetection,
                            onCheckedChange = onAutoDetectChange,
                            testTag = "settings_auto_detect_toggle",
                        )

                        FretHairlineDivider()

                        SettingsToggleRow(
                            title = stringResource(R.string.settings_left_handed),
                            subtitle = "Mirror headstock layout while preserving string pitches",
                            checked = settings.leftHandedMode,
                            onCheckedChange = onLeftHandedChange,
                            testTag = "settings_left_handed_toggle",
                        )

                        FretHairlineDivider()

                        SettingsToggleRow(
                            title = stringResource(R.string.settings_keep_awake),
                            subtitle = "Prevent display dimming while tuning",
                            checked = settings.keepScreenAwake,
                            onCheckedChange = onKeepAwakeChange,
                            testTag = "settings_keep_awake_toggle",
                        )
                    }
                }
            }

            // Section 2: FEEDBACK
            Column(verticalArrangement = Arrangement.spacedBy(FretSpacing.sm)) {
                FretSectionHeader(title = stringResource(R.string.settings_section_feedback))
                FretSurfacePanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_haptics),
                            subtitle = "Light pulse when a string locks in tune",
                            checked = settings.hapticFeedback,
                            onCheckedChange = onHapticChange,
                            testTag = "settings_haptics_toggle",
                        )

                        FretHairlineDivider()

                        SettingsToggleRow(
                            title = stringResource(R.string.settings_confirm_sound),
                            subtitle = "Soft harmonic chime upon tuning completion",
                            checked = settings.inTuneChime,
                            onCheckedChange = onChimeChange,
                            testTag = "settings_chime_toggle",
                        )

                        FretHairlineDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FretSpacing.md),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ref_volume),
                                    style = FretTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "${(settings.referenceToneVolume * 100).roundToInt()}%",
                                    style = FretTheme.typography.technicalChip,
                                    color = colors.accent,
                                )
                            }
                            Slider(
                                value = settings.referenceToneVolume,
                                onValueChange = onRefVolumeChange,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.accent,
                                    activeTrackColor = colors.accent,
                                    inactiveTrackColor = colors.border,
                                ),
                                modifier = Modifier.testTag("settings_ref_volume_slider"),
                            )
                        }
                    }
                }
            }

            // Section 3: APPEARANCE
            Column(verticalArrangement = Arrangement.spacedBy(FretSpacing.sm)) {
                FretSectionHeader(title = stringResource(R.string.settings_section_appearance))
                FretSurfacePanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FretSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_theme),
                            style = FretTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        FretSegmentedControl(
                            options = FretThemeMode.entries,
                            selectedOption = settings.themeMode,
                            labelFor = { it.displayName },
                            onSelect = onThemeChange,
                            modifier = Modifier.fillMaxWidth(),
                            height = 40.dp,
                            testTagPrefix = "theme",
                        )
                    }
                }
            }

            // Section 4: ABOUT & PRIVACY
            Column(verticalArrangement = Arrangement.spacedBy(FretSpacing.sm)) {
                FretSectionHeader(title = stringResource(R.string.settings_section_about))
                FretSurfacePanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FretSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(FretSpacing.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            FretWordmark()
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = FretTheme.typography.technicalChip,
                                color = colors.textMuted,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.backgroundSecondary)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(8.dp))
                                .padding(FretSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_privacy_title),
                                    style = FretTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = stringResource(R.string.settings_privacy_body),
                                    style = FretTheme.typography.bodySecondary,
                                    color = colors.textSecondary,
                                )
                            }
                        }

                        FretPrecisionButton(
                            text = stringResource(R.string.settings_reset),
                            onClick = { showResetDialog = true },
                            accent = false,
                            testTag = "settings_reset_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(FretSpacing.md))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            modifier = Modifier.dismissOnEscape { showResetDialog = false },
            onDismissRequest = { showResetDialog = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Reset all settings?", style = FretTheme.typography.titleMedium) },
            text = {
                Text(
                    "This restores default calibration (440 Hz), standard accuracy, theme, and clears saved custom tunings.",
                    style = FretTheme.typography.bodyPrimary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetAll()
                        showResetDialog = false
                    },
                ) {
                    Text("Reset", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = colors.textPrimary)
                }
            },
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val colors = FretTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = FretSpacing.md),
        ) {
            Text(
                text = title,
                style = FretTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = FretTheme.typography.bodySecondary,
                color = colors.textMuted,
            )
        }
        FretHardwareToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            testTag = testTag,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101419, widthDp = 412, heightDp = 892)
@Composable
private fun PreviewSettingsScreen() {
    FretTheme {
        SettingsScreen(
            settings = FretSettings(),
            onNavigateBack = {},
            onA4Change = {},
            onAccuracyChange = {},
            onAutoDetectChange = {},
            onAccidentalChange = {},
            onLeftHandedChange = {},
            onKeepAwakeChange = {},
            onHapticChange = {},
            onChimeChange = {},
            onRefVolumeChange = {},
            onThemeChange = {},
            onResetAll = {},
        )
    }
}
