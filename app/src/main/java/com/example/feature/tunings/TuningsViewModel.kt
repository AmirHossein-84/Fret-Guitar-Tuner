package com.example.feature.tunings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.model.AccidentalPreference
import com.example.core.model.HeadstockLayout
import com.example.core.model.InstrumentType
import com.example.core.model.StringNote
import com.example.core.model.TuningDefinition
import com.example.core.preferences.SettingsRepository
import com.example.data.tunings.TuningCatalog
import com.example.data.tunings.TuningRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
data class TuningsUiState(
    val selectedTuning: TuningDefinition = TuningCatalog.defaultTuning,
    val allTunings: List<TuningDefinition> = TuningCatalog.builtInTunings,
    val recentTunings: List<TuningDefinition> = emptyList(),
    val favoriteTunings: List<TuningDefinition> = emptyList(),
    val customTunings: List<TuningDefinition> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val searchQuery: String = "",
    val selectedCategory: InstrumentType? = null,
    val accidentalPreference: AccidentalPreference = AccidentalPreference.SHARPS,
    val a4ReferenceHz: Int = 440,
) {
    val isGuitarSixInLine: Boolean
        get() = selectedTuning.headstockLayout == HeadstockLayout.SIX_IN_LINE

    val filteredTunings: List<TuningDefinition>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return emptyList()
            return allTunings.filter { t ->
                t.name.lowercase().contains(q) ||
                    t.instrumentType.displayName.lowercase().contains(q) ||
                    t.description.lowercase().contains(q) ||
                    t.notesSummary(accidentalPreference).lowercase().contains(q)
            }
        }
}

class TuningsViewModel(
    private val settingsRepository: SettingsRepository,
    private val tuningRepository: TuningRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TuningsUiState())
    val uiState: StateFlow<TuningsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.settingsFlow,
                tuningRepository.libraryFlow,
            ) { settings, library ->
                settings to library
            }.collect { (settings, library) ->
                val favorites = library.allTunings.filter { library.favoriteIds.contains(it.id) }
                _uiState.update { prev ->
                    prev.copy(
                        selectedTuning = library.selectedTuning,
                        allTunings = library.allTunings,
                        recentTunings = library.recentTunings,
                        favoriteTunings = favorites,
                        customTunings = library.customTunings,
                        favoriteIds = library.favoriteIds,
                        accidentalPreference = settings.accidentalPreference,
                        a4ReferenceHz = settings.a4ReferenceHz,
                    )
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(instrumentType: InstrumentType?) {
        _uiState.update { prev ->
            prev.copy(
                selectedCategory = if (prev.selectedCategory == instrumentType) null else instrumentType,
            )
        }
    }

    fun selectTuning(tuningId: String) {
        viewModelScope.launch {
            tuningRepository.selectTuning(tuningId)
        }
    }

    fun switchGuitarHeadstock(layout: HeadstockLayout) {
        val current = _uiState.value.selectedTuning
        viewModelScope.launch {
            if (current.instrumentType == InstrumentType.ACOUSTIC_GUITAR ||
                current.instrumentType == InstrumentType.ELECTRIC_GUITAR
            ) {
                tuningRepository.switchGuitarHeadstock(current, layout)
            } else {
                val targetId = if (layout == HeadstockLayout.SIX_IN_LINE) "electric_standard" else "acoustic_standard"
                tuningRepository.selectTuning(targetId)
            }
        }
    }

    fun toggleFavorite(tuningId: String) {
        viewModelScope.launch {
            tuningRepository.toggleFavorite(tuningId)
        }
    }

    fun saveCustomTuning(
        existingId: String?,
        name: String,
        instrumentType: InstrumentType,
        headstockLayout: HeadstockLayout,
        midiNotes: List<Int>,
        selectAfterSave: Boolean = true,
    ) {
        val courseSize = if (instrumentType == InstrumentType.MANDOLIN) 2 else 1
        val tuning = TuningDefinition(
            id = existingId ?: "custom_${UUID.randomUUID().toString().take(8)}",
            instrumentType = instrumentType,
            name = name.trim(),
            strings = midiNotes.mapIndexed { idx, midi ->
                StringNote(index = idx, midiNote = midi, courseSize = courseSize)
            },
            headstockLayout = headstockLayout,
            description = "Custom ${instrumentType.displayName.lowercase()} tuning",
            isCustom = true,
        )
        viewModelScope.launch {
            tuningRepository.saveCustomTuning(tuning)
            if (selectAfterSave) {
                tuningRepository.selectTuning(tuning.id)
            }
        }
    }

    fun deleteCustomTuning(tuningId: String) {
        viewModelScope.launch {
            tuningRepository.deleteCustomTuning(tuningId)
        }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val tuningRepository: TuningRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TuningsViewModel(settingsRepository, tuningRepository) as T
    }
}
