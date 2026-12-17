package com.example.feature.tunings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.dismissOnEscape
import com.example.core.designsystem.FretHairlineDivider
import com.example.core.designsystem.FretPrecisionButton
import com.example.core.designsystem.FretSectionHeader
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretSurfacePanel
import com.example.core.designsystem.FretTheme
import com.example.core.designsystem.HeadstockLayoutBadgeIcon
import com.example.core.model.AccidentalPreference
import com.example.core.model.HeadstockLayout
import com.example.core.model.InstrumentType
import com.example.core.model.TuningDefinition
import com.example.core.music.NoteCalculator
import com.example.data.tunings.CustomTuningValidationResult
import com.example.data.tunings.CustomTuningValidator
import com.example.data.tunings.TuningCatalog
import java.util.Locale

@Composable
fun TuningsRoute(
    viewModel: TuningsViewModel,
    onTuningSelectedNavigateToTuner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editingTuning by remember { mutableStateOf<TuningDefinition?>(null) }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TuningDefinition?>(null) }

    TuningsScreen(
        uiState = uiState,
        onSearchChange = viewModel::updateSearchQuery,
        onSwitchGuitarHeadstock = viewModel::switchGuitarHeadstock,
        onSelectTuning = { tuningId ->
            viewModel.selectTuning(tuningId)
            onTuningSelectedNavigateToTuner()
        },
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleCategory = viewModel::selectCategory,
        onCreateCustomClick = {
            editingTuning = null
            showCreateCustomDialog = true
        },
        onEditCustomClick = { tuning ->
            editingTuning = tuning
            showCreateCustomDialog = true
        },
        onDeleteCustomClick = { id -> pendingDelete = uiState.customTunings.find { it.id == id } },
        modifier = modifier,
    )

    pendingDelete?.let { tuning ->
        androidx.compose.material3.AlertDialog(
            modifier = Modifier.dismissOnEscape { pendingDelete = null },
            containerColor = FretTheme.colors.surfaceElevated,
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete “${tuning.name}”?") },
            text = { Text("This removes your saved tuning and its string settings.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.deleteCustomTuning(tuning.id)
                    pendingDelete = null
                }) { Text("Delete", color = FretTheme.colors.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }

    if (showCreateCustomDialog) {
        CustomTuningEditorDialog(
            existing = editingTuning,
            accidentalPreference = uiState.accidentalPreference,
            a4ReferenceHz = uiState.a4ReferenceHz,
            onDismiss = {
                showCreateCustomDialog = false
                editingTuning = null
            },
            onSave = { name, instrument, layout, midiNotes ->
                viewModel.saveCustomTuning(
                    existingId = editingTuning?.id,
                    name = name,
                    instrumentType = instrument,
                    headstockLayout = layout,
                    midiNotes = midiNotes,
                    selectAfterSave = true,
                )
                showCreateCustomDialog = false
                editingTuning = null
                onTuningSelectedNavigateToTuner()
            },
        )
    }
}

@Composable
fun TuningsScreen(
    uiState: TuningsUiState,
    onSearchChange: (String) -> Unit,
    onSwitchGuitarHeadstock: (HeadstockLayout) -> Unit,
    onSelectTuning: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleCategory: (InstrumentType) -> Unit,
    onCreateCustomClick: () -> Unit,
    onEditCustomClick: (TuningDefinition) -> Unit,
    onDeleteCustomClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val isSearching = uiState.searchQuery.isNotBlank()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .testTag("tunings_list"),
            contentPadding = PaddingValues(
                start = FretSpacing.lg,
                end = FretSpacing.lg,
                top = FretSpacing.md,
                bottom = FretSpacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(FretSpacing.md),
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.tunings_title),
                            style = FretTheme.typography.screenTitle,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "${uiState.selectedTuning.instrumentType.displayName} · ${uiState.selectedTuning.name}",
                            style = FretTheme.typography.technicalChip,
                            color = colors.accent,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                            .clip(RoundedCornerShape(FretSpacing.radiusSm))
                            .background(colors.accentSubtle)
                            .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(FretSpacing.radiusSm))
                            .testTag("create_custom_tuning_button")
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = colors.accent),
                                onClick = onCreateCustomClick,
                            )
                            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Custom",
                            style = FretTheme.typography.sectionLabel,
                            color = colors.accent,
                        )
                    }
                }
            }

            // Search Input
            item(key = "search") {
                TuningSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchChange,
                )
            }

            if (isSearching) {
                if (uiState.filteredTunings.isEmpty()) {
                    item(key = "empty_search") {
                        FretSurfacePanel(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(FretSpacing.xl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "No tunings match \"${uiState.searchQuery}\"",
                                    style = FretTheme.typography.bodyPrimary,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.filteredTunings, key = { "search_${it.id}" }) { tuning ->
                        TuningRowCard(
                            tuning = tuning,
                            isSelected = tuning.id == uiState.selectedTuning.id,
                            isFavorite = uiState.favoriteIds.contains(tuning.id),
                            accidentalPreference = uiState.accidentalPreference,
                            showInstrumentPrefix = true,
                            onSelect = { onSelectTuning(tuning.id) },
                            onToggleFavorite = { onToggleFavorite(tuning.id) },
                            onEdit = if (tuning.isCustom) { { onEditCustomClick(tuning) } } else null,
                            onDelete = if (tuning.isCustom) { { onDeleteCustomClick(tuning.id) } } else null,
                        )
                    }
                }
            } else {
                // Quick Guitar Headstock Style Switcher (3+3 vs 6-in-Line)
                item(key = "headstock_switcher") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FretSpacing.md),
                    ) {
                        HeadstockStyleButton(
                            label = stringResource(R.string.tunings_headstock_3x3),
                            isSixInLine = false,
                            active = uiState.selectedTuning.headstockLayout == HeadstockLayout.THREE_PLUS_THREE,
                            onClick = { onSwitchGuitarHeadstock(HeadstockLayout.THREE_PLUS_THREE) },
                            modifier = Modifier.weight(1f),
                            testTag = "headstock_toggle_3x3",
                        )
                        HeadstockStyleButton(
                            label = stringResource(R.string.tunings_headstock_6inline),
                            isSixInLine = true,
                            active = uiState.selectedTuning.headstockLayout == HeadstockLayout.SIX_IN_LINE,
                            onClick = { onSwitchGuitarHeadstock(HeadstockLayout.SIX_IN_LINE) },
                            modifier = Modifier.weight(1f),
                            testTag = "headstock_toggle_6inline",
                        )
                    }
                }

                // Recent Tunings
                if (uiState.recentTunings.isNotEmpty()) {
                    item(key = "recent_header") {
                        FretSectionHeader(title = stringResource(R.string.tunings_recent))
                    }
                    items(uiState.recentTunings.take(4), key = { "recent_${it.id}" }) { tuning ->
                        TuningRowCard(
                            tuning = tuning,
                            isSelected = tuning.id == uiState.selectedTuning.id,
                            isFavorite = uiState.favoriteIds.contains(tuning.id),
                            accidentalPreference = uiState.accidentalPreference,
                            showInstrumentPrefix = true,
                            onSelect = { onSelectTuning(tuning.id) },
                            onToggleFavorite = { onToggleFavorite(tuning.id) },
                        )
                    }
                }

                // Favorite Tunings
                if (uiState.favoriteTunings.isNotEmpty()) {
                    item(key = "favorites_header") {
                        Spacer(Modifier.height(FretSpacing.xs))
                        FretSectionHeader(title = stringResource(R.string.tunings_favorites))
                    }
                    items(uiState.favoriteTunings, key = { "fav_${it.id}" }) { tuning ->
                        TuningRowCard(
                            tuning = tuning,
                            isSelected = tuning.id == uiState.selectedTuning.id,
                            isFavorite = true,
                            accidentalPreference = uiState.accidentalPreference,
                            showInstrumentPrefix = true,
                            onSelect = { onSelectTuning(tuning.id) },
                            onToggleFavorite = { onToggleFavorite(tuning.id) },
                        )
                    }
                }

                // Custom Tunings Section
                item(key = "custom_header") {
                    Spacer(Modifier.height(FretSpacing.xs))
                    FretSectionHeader(
                        title = stringResource(R.string.tunings_custom),
                        trailing = {
                            Text(
                                text = "${uiState.customTunings.size} saved",
                                style = FretTheme.typography.microMono,
                                color = colors.textMuted,
                            )
                        },
                    )
                }

                if (uiState.customTunings.isEmpty()) {
                    item(key = "custom_empty") {
                        FretSurfacePanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClick = onCreateCustomClick),
                            backgroundColor = colors.backgroundSecondary,
                            borderColor = colors.borderSubtle,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(FretSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.tunings_create_custom),
                                        style = FretTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "Choose notes and octaves for 1 to 8 strings",
                                        style = FretTheme.typography.bodySecondary,
                                        color = colors.textMuted,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.customTunings, key = { "custom_${it.id}" }) { tuning ->
                        TuningRowCard(
                            tuning = tuning,
                            isSelected = tuning.id == uiState.selectedTuning.id,
                            isFavorite = uiState.favoriteIds.contains(tuning.id),
                            accidentalPreference = uiState.accidentalPreference,
                            showInstrumentPrefix = true,
                            onSelect = { onSelectTuning(tuning.id) },
                            onToggleFavorite = { onToggleFavorite(tuning.id) },
                            onEdit = { onEditCustomClick(tuning) },
                            onDelete = { onDeleteCustomClick(tuning.id) },
                        )
                    }
                }

                // All Instrument Categories
                item(key = "instruments_header") {
                    Spacer(Modifier.height(FretSpacing.xs))
                    FretSectionHeader(title = stringResource(R.string.tunings_instruments))
                }

                items(InstrumentType.entries, key = { "cat_${it.name}" }) { instrument ->
                    val tuningsInCat = uiState.allTunings.filter { it.instrumentType == instrument && !it.isCustom }
                    val isExpanded = uiState.selectedCategory == instrument
                    val isCategorySelected = uiState.selectedTuning.instrumentType == instrument

                    InstrumentCategoryCard(
                        instrument = instrument,
                        tunings = tuningsInCat,
                        isExpanded = isExpanded,
                        isCurrentInstrument = isCategorySelected,
                        selectedTuningId = uiState.selectedTuning.id,
                        favoriteIds = uiState.favoriteIds,
                        accidentalPreference = uiState.accidentalPreference,
                        onHeaderClick = {
                            if (instrument == InstrumentType.CHROMATIC) {
                                onSelectTuning(TuningCatalog.chromaticTuning.id)
                            } else {
                                onToggleCategory(instrument)
                            }
                        },
                        onSelectTuning = onSelectTuning,
                        onToggleFavorite = onToggleFavorite,
                    )
                }
            }
        }
    }
}

@Composable
private fun TuningSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusSm)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .padding(horizontal = FretSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.tunings_search_hint),
                    style = FretTheme.typography.bodyPrimary,
                    color = colors.textMuted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = FretTheme.typography.bodyPrimary.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tunings_search_input"),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear search",
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onQueryChange("") }
                    .padding(14.dp),
            )
        }
    }
}

@Composable
private fun HeadstockStyleButton(
    label: String,
    isSixInLine: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusMd)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(shape)
            .background(if (active) colors.accentSubtle else colors.surface)
            .border(1.dp, if (active) colors.accent else colors.border, shape)
            .testTag(testTag)
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = colors.accent),
                onClick = onClick,
            )
            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
    ) {
        HeadstockLayoutBadgeIcon(
            isSixInLine = isSixInLine,
            color = if (active) colors.accent else colors.textSecondary,
            size = 26.dp,
        )
        Column {
            Text(
                text = label,
                style = FretTheme.typography.titleMedium,
                color = if (active) colors.accent else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isSixInLine) "6 in line" else "3 per side",
                style = FretTheme.typography.bodySecondary,
                color = colors.textMuted,
            )
        }
    }
}

@Composable
private fun InstrumentCategoryCard(
    instrument: InstrumentType,
    tunings: List<TuningDefinition>,
    isExpanded: Boolean,
    isCurrentInstrument: Boolean,
    selectedTuningId: String,
    favoriteIds: Set<String>,
    accidentalPreference: AccidentalPreference,
    onHeaderClick: () -> Unit,
    onSelectTuning: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusMd)
    val isChromatic = instrument == InstrumentType.CHROMATIC

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(
                1.dp,
                if (isCurrentInstrument) colors.accent.copy(alpha = 0.5f) else colors.border,
                shape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 58.dp)
                .testTag("instrument_category_${instrument.name.lowercase()}")
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = colors.accent),
                    onClick = onHeaderClick,
                )
                .padding(horizontal = FretSpacing.md, vertical = FretSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FretSpacing.md),
        ) {
            // Technical instrument monogram badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCurrentInstrument) colors.accentSubtle else colors.backgroundSecondary)
                    .border(
                        1.dp,
                        if (isCurrentInstrument) colors.accent.copy(alpha = 0.6f) else colors.borderSubtle,
                        RoundedCornerShape(8.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = instrument.shortCode,
                    style = FretTheme.typography.sectionLabel,
                    color = if (isCurrentInstrument) colors.accent else colors.textSecondary,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = instrument.displayName,
                    style = FretTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = if (isChromatic) {
                        stringResource(R.string.tunings_chromatic_desc)
                    } else {
                        "${tunings.size} tuning${if (tunings.size == 1) "" else "s"} · ${instrument.defaultHeadstockLayout.displayName}"
                    },
                    style = FretTheme.typography.bodySecondary,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isChromatic) {
                if (selectedTuningId == TuningCatalog.chromaticTuning.id) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded && !isChromatic,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.backgroundSecondary),
            ) {
                tunings.forEach { tuning ->
                    FretHairlineDivider()
                    TuningRowItem(
                        tuning = tuning,
                        isSelected = tuning.id == selectedTuningId,
                        isFavorite = favoriteIds.contains(tuning.id),
                        accidentalPreference = accidentalPreference,
                        showInstrumentPrefix = false,
                        onSelect = { onSelectTuning(tuning.id) },
                        onToggleFavorite = { onToggleFavorite(tuning.id) },
                        onEdit = null,
                        onDelete = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun TuningRowCard(
    tuning: TuningDefinition,
    isSelected: Boolean,
    isFavorite: Boolean,
    accidentalPreference: AccidentalPreference,
    showInstrumentPrefix: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusMd)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) colors.accentSubtle else colors.backgroundSecondary),
    ) {
        TuningRowItem(
            tuning = tuning,
            isSelected = isSelected,
            isFavorite = isFavorite,
            accidentalPreference = accidentalPreference,
            showInstrumentPrefix = showInstrumentPrefix,
            onSelect = onSelect,
            onToggleFavorite = onToggleFavorite,
            onEdit = onEdit,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun TuningRowItem(
    tuning: TuningDefinition,
    isSelected: Boolean,
    isFavorite: Boolean,
    accidentalPreference: AccidentalPreference,
    showInstrumentPrefix: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val colors = FretTheme.colors
    val effAcc = tuning.effectiveAccidental(accidentalPreference)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tuning_row_${tuning.id}")
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = colors.accent),
                onClick = onSelect,
            )
            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.md),
        verticalArrangement = Arrangement.spacedBy(FretSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (showInstrumentPrefix) {
                            "${tuning.instrumentType.displayName} · ${tuning.name}"
                        } else {
                            tuning.name
                        },
                        style = FretTheme.typography.titleMedium,
                        color = if (isSelected) colors.accent else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active tuning",
                                tint = colors.onAccent,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
                if (tuning.description.isNotBlank()) {
                    Text(
                        text = tuning.description,
                        style = FretTheme.typography.bodySecondary,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onEdit != null) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(role = Role.Button, onClick = onEdit),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit custom tuning",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (onDelete != null) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(role = Role.Button, onClick = onDelete),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete custom tuning",
                            tint = colors.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("favorite_toggle_${tuning.id}")
                        .clickable(role = Role.Button, onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (isFavorite) colors.accent else colors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (tuning.strings.isNotEmpty()) {
            Text(
                text = tuning.strings.joinToString("  ") { s ->
                    NoteCalculator.formatNoteDisplay(s.label(effAcc)) +
                        if (s.courseSize == 2) "×2" else ""
                },
                style = FretTheme.typography.technicalChip,
                color = if (isSelected) colors.accent else colors.textSecondary,
            )
        }
    }
}

@Composable
private fun CustomTuningEditorDialog(
    existing: TuningDefinition?,
    accidentalPreference: AccidentalPreference,
    a4ReferenceHz: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, instrument: InstrumentType, layout: HeadstockLayout, midiNotes: List<Int>) -> Unit,
) {
    val colors = FretTheme.colors
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var instrument by remember(existing) {
        mutableStateOf(existing?.instrumentType ?: InstrumentType.ACOUSTIC_GUITAR)
    }
    val midiNotes = remember(existing) {
        mutableStateListOf<Int>().apply {
            if (existing != null) {
                addAll(existing.strings.map { it.midiNote })
            } else {
                addAll(listOf(40, 45, 50, 55, 59, 64)) // E2 A2 D3 G3 B3 E4
            }
        }
    }

    val validation = CustomTuningValidator.validate(name, instrument, midiNotes.toList())
    val selectableInstruments = remember {
        InstrumentType.entries.filter { it != InstrumentType.CHROMATIC }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FretSurfacePanel(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .dismissOnEscape(onDismiss)
                .fillMaxWidth()
                .padding(horizontal = FretSpacing.lg),
            backgroundColor = colors.backgroundSecondary,
            borderColor = colors.border,
            cornerRadius = FretSpacing.radiusLg,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(FretSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(FretSpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (existing == null) "New Custom Tuning" else "Edit Custom Tuning",
                        style = FretTheme.typography.screenTitle,
                        color = colors.textPrimary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onDismiss)
                            .padding(13.dp),
                    )
                }

                // Name Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("TUNING NAME", style = FretTheme.typography.sectionLabel, color = colors.textMuted)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FretSpacing.radiusSm))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(FretSpacing.radiusSm))
                            .padding(horizontal = FretSpacing.md, vertical = FretSpacing.md),
                    ) {
                        if (name.isEmpty()) {
                            Text("e.g. Open Csus2", style = FretTheme.typography.bodyPrimary, color = colors.textMuted)
                        }
                        BasicTextField(
                            value = name,
                            onValueChange = { if (it.length <= CustomTuningValidator.MAX_NAME_LENGTH) name = it },
                            singleLine = true,
                            textStyle = FretTheme.typography.bodyPrimary.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_tuning_name_input"),
                        )
                    }
                }

                // Instrument Picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("INSTRUMENT", style = FretTheme.typography.sectionLabel, color = colors.textMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        selectableInstruments.forEach { inst ->
                            val selected = inst == instrument
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FretSpacing.radiusSm))
                                    .background(if (selected) colors.accentSubtle else colors.surface)
                                    .border(
                                        1.dp,
                                        if (selected) colors.accent else colors.border,
                                        RoundedCornerShape(FretSpacing.radiusSm),
                                    )
                                    .clickable { instrument = inst }
                                    .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = inst.displayName,
                                    style = FretTheme.typography.technicalChip,
                                    color = if (selected) colors.accent else colors.textSecondary,
                                )
                            }
                        }
                    }
                }

                // String Count Stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("STRINGS (${midiNotes.size})", style = FretTheme.typography.sectionLabel, color = colors.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                .clickable(enabled = midiNotes.size > CustomTuningValidator.MIN_STRINGS) {
                                    if (midiNotes.size > CustomTuningValidator.MIN_STRINGS) {
                                        midiNotes.removeAt(midiNotes.lastIndex)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Remove, "Remove string", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                .clickable(enabled = midiNotes.size < CustomTuningValidator.MAX_STRINGS) {
                                    if (midiNotes.size < CustomTuningValidator.MAX_STRINGS) {
                                        val nextMidi = ((midiNotes.lastOrNull() ?: 60) + 5)
                                            .coerceIn(NoteCalculator.MIN_SUPPORTED_MIDI, NoteCalculator.MAX_SUPPORTED_MIDI)
                                        midiNotes.add(nextMidi)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, "Add string", tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Per-string Note & Octave Pitch Steppers
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    midiNotes.forEachIndexed { idx, midi ->
                        val noteName = NoteCalculator.formatNoteDisplay(
                            NoteCalculator.noteNameForMidi(midi, accidentalPreference),
                        )
                        val octave = NoteCalculator.octaveForMidi(midi)
                        val hz = NoteCalculator.midiToFrequency(midi, a4ReferenceHz.toDouble())

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(8.dp))
                                .padding(horizontal = FretSpacing.md, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "STR ${idx + 1}",
                                style = FretTheme.typography.microMono,
                                color = colors.textMuted,
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.backgroundSecondary)
                                        .clickable(enabled = midi > NoteCalculator.MIN_SUPPORTED_MIDI) {
                                            if (midi > NoteCalculator.MIN_SUPPORTED_MIDI) {
                                                midiNotes[idx] = midi - 1
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Remove, "Lower semitone", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f, fill = false),
                                ) {
                                    Text(
                                        text = "$noteName$octave",
                                        style = FretTheme.typography.titleMedium,
                                        color = colors.accent,
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f Hz", hz),
                                        style = FretTheme.typography.microMono,
                                        color = colors.textMuted,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.backgroundSecondary)
                                        .clickable(enabled = midi < NoteCalculator.MAX_SUPPORTED_MIDI) {
                                            if (midi < NoteCalculator.MAX_SUPPORTED_MIDI) {
                                                midiNotes[idx] = midi + 1
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, "Raise semitone", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Safety / Validation Banner
                val warningText = when (validation) {
                    is CustomTuningValidationResult.Invalid -> validation.errorMessage
                    is CustomTuningValidationResult.Valid -> validation.warningMessage
                        ?: stringResource(R.string.tunings_custom_warning)
                }
                val isError = validation is CustomTuningValidationResult.Invalid && name.isNotEmpty()
                val bannerColor = if (isError) colors.error else colors.warning

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isError) colors.errorSubtle else colors.warningSubtle)
                        .border(1.dp, bannerColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(FretSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = bannerColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = warningText,
                        style = FretTheme.typography.bodySecondary,
                        color = colors.textPrimary,
                    )
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FretSpacing.sm),
                ) {
                    FretPrecisionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        accent = false,
                        modifier = Modifier.weight(1f),
                    )
                    FretPrecisionButton(
                        text = "Save Tuning",
                        onClick = {
                            if (validation is CustomTuningValidationResult.Valid) {
                                val layout = when {
                                    instrument == InstrumentType.BASS_GUITAR && midiNotes.size == 5 -> HeadstockLayout.FIVE_IN_LINE
                                    instrument == InstrumentType.BASS_GUITAR && midiNotes.size >= 6 -> HeadstockLayout.THREE_PLUS_THREE_BASS
                                    else -> instrument.defaultHeadstockLayout
                                }
                                onSave(name, instrument, layout, midiNotes.toList())
                            }
                        },
                        accent = true,
                        enabled = validation is CustomTuningValidationResult.Valid,
                        testTag = "save_custom_tuning_button",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101419, widthDp = 412, heightDp = 892)
@Composable
private fun PreviewTuningsScreen() {
    FretTheme {
        TuningsScreen(
            uiState = TuningsUiState(
                selectedTuning = TuningCatalog.acousticGuitarTunings.first(),
                recentTunings = listOf(
                    TuningCatalog.acousticGuitarTunings.first(),
                    TuningCatalog.bassGuitarTunings.first(),
                    TuningCatalog.ukuleleTunings.first(),
                ),
                favoriteTunings = listOf(TuningCatalog.acousticGuitarTunings[1]),
                favoriteIds = setOf("acoustic_drop_d"),
            ),
            onSearchChange = {},
            onSwitchGuitarHeadstock = {},
            onSelectTuning = {},
            onToggleFavorite = {},
            onToggleCategory = {},
            onCreateCustomClick = {},
            onEditCustomClick = {},
            onDeleteCustomClick = {},
        )
    }
}
