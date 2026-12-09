package com.example.data.tunings

import com.example.core.model.HeadstockLayout
import com.example.core.model.InstrumentType
import com.example.core.model.TuningDefinition
import com.example.core.preferences.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class TuningLibrarySnapshot(
    val selectedTuning: TuningDefinition,
    val allTunings: List<TuningDefinition>,
    val customTunings: List<TuningDefinition>,
    val recentTunings: List<TuningDefinition>,
    val favoriteIds: Set<String>,
)

class TuningRepository(
    private val settingsRepository: SettingsRepository,
) {
    val libraryFlow: Flow<TuningLibrarySnapshot> = settingsRepository.settingsFlow.map { settings ->
        val all = TuningCatalog.builtInTunings + settings.customTunings
        val byId = all.associateBy { it.id }
        val selected = byId[settings.selectedTuningId] ?: TuningCatalog.defaultTuning
        val recents = settings.recentTuningIds.mapNotNull { byId[it] }
        TuningLibrarySnapshot(
            selectedTuning = selected,
            allTunings = all,
            customTunings = settings.customTunings,
            recentTunings = recents,
            favoriteIds = settings.favoriteTuningIds,
        )
    }

    suspend fun selectTuning(tuningId: String) {
        settingsRepository.selectTuning(tuningId)
    }

    suspend fun switchGuitarHeadstock(current: TuningDefinition, targetLayout: HeadstockLayout) {
        val switched = TuningCatalog.switchGuitarHeadstock(current, targetLayout)
        if (switched.isCustom) {
            settingsRepository.saveCustomTuning(switched)
        }
        settingsRepository.selectTuning(switched.id)
    }

    suspend fun toggleFavorite(tuningId: String) {
        settingsRepository.toggleFavorite(tuningId)
    }

    suspend fun saveCustomTuning(tuning: TuningDefinition) {
        settingsRepository.saveCustomTuning(tuning)
    }

    suspend fun deleteCustomTuning(tuningId: String) {
        settingsRepository.deleteCustomTuning(tuningId)
    }

    fun tuningsForInstrument(
        allTunings: List<TuningDefinition>,
        instrumentType: InstrumentType,
    ): List<TuningDefinition> = allTunings.filter { it.instrumentType == instrumentType }
}
