package com.example.feature.metronome

import androidx.compose.runtime.Immutable
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.audio.MetronomeBeatEvent
import com.example.core.audio.MetronomeEngine
import com.example.core.audio.TapTempoTracker
import com.example.core.model.TimeSignature
import com.example.core.preferences.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MetronomeUiState(
    val bpm: Int = 120,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val accentFirstBeat: Boolean = true,
    val hapticFeedback: Boolean = true,
    val volume: Float = 0.8f,
    val isPlaying: Boolean = false,
    val currentBeat: Int = -1,
) {
    val tempoMarking: String
        get() = when (bpm) {
            in 20..39 -> "GRAVE"
            in 40..59 -> "LARGO"
            in 60..65 -> "LARGHETTO"
            in 66..75 -> "ADAGIO"
            in 76..107 -> "ANDANTE"
            in 108..119 -> "MODERATO"
            in 120..155 -> "ALLEGRO"
            in 156..175 -> "VIVACE"
            in 176..199 -> "PRESTO"
            else -> "PRESTISSIMO"
        }
}

class MetronomeViewModel(
    private val settingsRepository: SettingsRepository,
    private val metronomeEngine: MetronomeEngine,
) : ViewModel() {

    private val tapTempoTracker = TapTempoTracker()

    private val _uiState = MutableStateFlow(MetronomeUiState())
    val uiState: StateFlow<MetronomeUiState> = _uiState.asStateFlow()

    val beatEvents: SharedFlow<MetronomeBeatEvent> = metronomeEngine.beatEvents

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.settingsFlow,
                metronomeEngine.isPlaying,
                metronomeEngine.currentBeat,
            ) { settings, playing, beat ->
                Triple(settings, playing, beat)
            }.collect { (settings, playing, beat) ->
                metronomeEngine.configure(
                    bpm = settings.metronomeBpm,
                    timeSignature = settings.metronomeTimeSignature,
                    accentFirstBeat = settings.metronomeAccentFirst,
                    volume = settings.metronomeVolume,
                )
                _uiState.update {
                    MetronomeUiState(
                        bpm = settings.metronomeBpm,
                        timeSignature = settings.metronomeTimeSignature,
                        accentFirstBeat = settings.metronomeAccentFirst,
                        hapticFeedback = settings.metronomeHaptics,
                        volume = settings.metronomeVolume,
                        isPlaying = playing,
                        currentBeat = beat,
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        if (metronomeEngine.isPlaying.value) {
            metronomeEngine.stop()
        } else {
            val s = _uiState.value
            metronomeEngine.configure(
                bpm = s.bpm,
                timeSignature = s.timeSignature,
                accentFirstBeat = s.accentFirstBeat,
                volume = s.volume,
            )
            metronomeEngine.start()
        }
    }

    fun stopMetronome() {
        metronomeEngine.stop()
    }

    fun setBpm(bpm: Int) {
        val clamped = bpm.coerceIn(20, 300)
        metronomeEngine.configure(bpm = clamped)
        _uiState.update { it.copy(bpm = clamped) }
        viewModelScope.launch { settingsRepository.setMetronomeBpm(clamped) }
    }

    fun adjustBpm(delta: Int) {
        setBpm(_uiState.value.bpm + delta)
    }

    fun onTapTempo() {
        val detectedBpm = tapTempoTracker.recordTap(SystemClock.elapsedRealtime())
        if (detectedBpm != null) {
            setBpm(detectedBpm)
        }
    }

    fun setTimeSignature(timeSignature: TimeSignature) {
        metronomeEngine.configure(timeSignature = timeSignature)
        _uiState.update { it.copy(timeSignature = timeSignature) }
        viewModelScope.launch { settingsRepository.setMetronomeTimeSignature(timeSignature) }
    }

    fun setAccentFirstBeat(enabled: Boolean) {
        metronomeEngine.configure(accentFirstBeat = enabled)
        _uiState.update { it.copy(accentFirstBeat = enabled) }
        viewModelScope.launch { settingsRepository.setMetronomeAccentFirst(enabled) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        _uiState.update { it.copy(hapticFeedback = enabled) }
        viewModelScope.launch { settingsRepository.setMetronomeHaptics(enabled) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        metronomeEngine.configure(volume = clamped)
        _uiState.update { it.copy(volume = clamped) }
        viewModelScope.launch { settingsRepository.setMetronomeVolume(clamped) }
    }

    override fun onCleared() {
        metronomeEngine.stop()
        super.onCleared()
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val metronomeEngine: MetronomeEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MetronomeViewModel(settingsRepository, metronomeEngine) as T
    }
}
