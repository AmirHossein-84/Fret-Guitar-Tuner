package com.example.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.FretThemeMode
import com.example.core.model.AccidentalPreference
import com.example.core.model.TuningAccuracy
import com.example.core.preferences.FretSettings
import com.example.core.preferences.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settingsState: StateFlow<FretSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FretSettings(),
    )

    fun setA4ReferenceHz(hz: Int) {
        viewModelScope.launch { settingsRepository.setA4ReferenceHz(hz) }
    }

    fun setAccuracy(accuracy: TuningAccuracy) {
        viewModelScope.launch { settingsRepository.setAccuracy(accuracy) }
    }

    fun setAutoStringDetection(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoStringDetection(enabled) }
    }

    fun setAccidentalPreference(pref: AccidentalPreference) {
        viewModelScope.launch { settingsRepository.setAccidentalPreference(pref) }
    }

    fun setLeftHandedMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLeftHandedMode(enabled) }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setKeepScreenAwake(enabled) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticFeedback(enabled) }
    }

    fun setInTuneChime(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setInTuneChime(enabled) }
    }

    fun setReferenceToneVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.setReferenceToneVolume(volume) }
    }

    fun setThemeMode(mode: FretThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun resetAllSettings() {
        viewModelScope.launch { settingsRepository.resetAllSettings() }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsRepository) as T
    }
}
