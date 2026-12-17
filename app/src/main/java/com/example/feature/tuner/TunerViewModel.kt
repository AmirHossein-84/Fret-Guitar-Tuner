package com.example.feature.tuner

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.audio.AudioCaptureEngine
import com.example.core.audio.AudioCaptureError
import com.example.core.audio.AudioCaptureEvent
import com.example.core.audio.DebugSignalSimulator
import com.example.core.audio.ReferenceToneGenerator
import com.example.core.dsp.PitchDetector
import com.example.core.dsp.PitchStabilizer
import com.example.core.model.AccidentalPreference
import com.example.core.model.ReferenceToneWaveform
import com.example.core.model.TuningAccuracy
import com.example.core.model.TuningDefinition
import com.example.core.model.TuningDirection
import com.example.core.music.NoteCalculator
import com.example.core.preferences.SettingsRepository
import com.example.data.tunings.TuningCatalog
import com.example.data.tunings.TuningRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI

@Immutable
data class TunerUiState(
    val tuning: TuningDefinition = TuningCatalog.defaultTuning,
    val autoMode: Boolean = true,
    val selectedStringIndex: Int? = null,
    val hasSignal: Boolean = false,
    val detectedNoteName: String? = null,
    val detectedOctave: Int? = null,
    val detectedFrequencyHz: Double? = null,
    val detectedMidiNote: Int? = null,
    val targetNoteName: String? = null,
    val targetOctave: Int? = null,
    val targetFrequencyHz: Double? = null,
    val centsDeviation: Double = 0.0,
    val confidence: Double = 0.0,
    val direction: TuningDirection = TuningDirection.NO_SIGNAL,
    val tunedStringIndices: Set<Int> = emptySet(),
    val a4ReferenceHz: Int = 440,
    val accuracy: TuningAccuracy = TuningAccuracy.STANDARD,
    val accidentalPreference: AccidentalPreference = AccidentalPreference.SHARPS,
    val leftHandedMode: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val hapticFeedback: Boolean = true,
    val inTuneChime: Boolean = true,
    val referenceToneVolume: Float = 0.72f,
    val referenceToneWaveform: ReferenceToneWaveform = ReferenceToneWaveform.PLUCKED_GUITAR,
    val isReferenceTonePlaying: Boolean = false,
    val audioError: AudioCaptureError? = null,
    val isMicListening: Boolean = false,
    val debugSimEnabled: Boolean = false,
    val debugSimStringIndex: Int = 0,
    val debugSimCentsOffset: Float = 0f,
    val debugSimMode: DebugSignalSimulator.SignalMode = DebugSignalSimulator.SignalMode.GUITAR_HARMONIC,
)

class TunerViewModel(
    private val settingsRepository: SettingsRepository,
    private val tuningRepository: TuningRepository,
    private val audioCaptureEngine: AudioCaptureEngine,
    private val pitchDetector: PitchDetector,
    private val referenceToneGenerator: ReferenceToneGenerator,
) : ViewModel() {

    private val stabilizer = PitchStabilizer()

    private val _uiState = MutableStateFlow(TunerUiState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    private val _inTuneHapticEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val inTuneHapticEvents: SharedFlow<Unit> = _inTuneHapticEvents.asSharedFlow()

    private var captureJob: Job? = null
    private var debugSimJob: Job? = null
    private var resumeAfterToneJob: Job? = null

    private var isScreenActive: Boolean = false
    private var hasMicPermission: Boolean = false
    private var pitchRevision = 0L
    private var ignoreChimeUntilMs = 0L

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.settingsFlow,
                tuningRepository.libraryFlow,
                referenceToneGenerator.isPlaying,
            ) { settings, library, tonePlaying ->
                Triple(settings, library.selectedTuning, tonePlaying)
            }.collect { (settings, selectedTuning, tonePlaying) ->
                val previous = _uiState.value
                val tuningChanged = selectedTuning != previous.tuning
                val calibrationChanged = settings.a4ReferenceHz != previous.a4ReferenceHz
                val pitchContextChanged = tuningChanged || calibrationChanged ||
                    settings.accuracy != previous.accuracy ||
                    settings.autoStringDetection != previous.autoMode ||
                    settings.accidentalPreference != previous.accidentalPreference
                val clearProgress = tuningChanged || calibrationChanged || settings.accuracy != previous.accuracy
                if (pitchContextChanged) resetPitch(clearProgress)
                if (tuningChanged || calibrationChanged) referenceToneGenerator.stopTone()
                referenceToneGenerator.setVolume(settings.referenceToneVolume)

                _uiState.update { prev ->
                    val nextManualIndex = when {
                        selectedTuning.isChromatic -> null
                        settings.autoStringDetection && !prev.hasSignal && !tonePlaying -> null
                        tuningChanged -> if (settings.autoStringDetection) null else 0
                        prev.selectedStringIndex != null && prev.selectedStringIndex < selectedTuning.stringCount ->
                            prev.selectedStringIndex
                        !settings.autoStringDetection -> 0
                        else -> prev.selectedStringIndex
                    }
                    val effectiveAcc = selectedTuning.effectiveAccidental(settings.accidentalPreference)
                    val manualTarget = if (!settings.autoStringDetection && !selectedTuning.isChromatic) {
                        selectedTuning.strings.firstOrNull { it.index == nextManualIndex }
                            ?: selectedTuning.strings.firstOrNull()
                    } else null

                    val keepTarget = prev.hasSignal || (tonePlaying && !pitchContextChanged)
                    prev.copy(
                        tuning = selectedTuning,
                        autoMode = settings.autoStringDetection,
                        selectedStringIndex = nextManualIndex,
                        tunedStringIndices = if (tuningChanged) emptySet() else prev.tunedStringIndices,
                        targetNoteName = if (keepTarget) prev.targetNoteName else manualTarget?.noteName(effectiveAcc),
                        targetOctave = if (keepTarget) prev.targetOctave else manualTarget?.octave(),
                        targetFrequencyHz = if (keepTarget) prev.targetFrequencyHz else manualTarget?.frequencyHz(settings.a4ReferenceHz.toDouble()),
                        a4ReferenceHz = settings.a4ReferenceHz,
                        accuracy = settings.accuracy,
                        accidentalPreference = settings.accidentalPreference,
                        leftHandedMode = settings.leftHandedMode,
                        keepScreenAwake = settings.keepScreenAwake,
                        hapticFeedback = settings.hapticFeedback,
                        inTuneChime = settings.inTuneChime,
                        referenceToneVolume = settings.referenceToneVolume,
                        referenceToneWaveform = settings.referenceToneWaveform,
                        isReferenceTonePlaying = referenceToneGenerator.isPlaying.value,
                        debugSimStringIndex = prev.debugSimStringIndex.coerceIn(0, (selectedTuning.stringCount - 1).coerceAtLeast(0)),
                    )
                }

                // Pause/resume mic cleanly around reference tone playback
                if (referenceToneGenerator.isPlaying.value) {
                    if (captureJob?.isActive == true) pauseMicrophoneOnly()
                } else if (previous.isReferenceTonePlaying || tonePlaying) {
                    resumeAfterToneJob?.cancel()
                    resumeAfterToneJob = viewModelScope.launch {
                        delay(160L)
                        if (isScreenActive && hasMicPermission && !referenceToneGenerator.isPlaying.value && !_uiState.value.debugSimEnabled) {
                            startMicrophoneCapture()
                        }
                    }
                }
            }
        }
    }

    fun updateLifecycleState(active: Boolean, permissionGranted: Boolean) {
        isScreenActive = active
        hasMicPermission = permissionGranted
        if (!active) {
            referenceToneGenerator.stopTone()
            stopAllAudioSources()
        } else {
            if (_uiState.value.debugSimEnabled && BuildConfig.DEBUG) {
                startDebugSimulationLoop()
            } else if (permissionGranted && !referenceToneGenerator.isPlaying.value) {
                startMicrophoneCapture()
            } else {
                pauseMicrophoneOnly()
            }
        }
    }

    fun retryMicrophone() {
        _uiState.update { it.copy(audioError = null) }
        if (isScreenActive && hasMicPermission && !_uiState.value.debugSimEnabled) {
            stopAllAudioSources()
            startMicrophoneCapture()
        }
    }

    fun setAutoMode(auto: Boolean) {
        if (auto == _uiState.value.autoMode) return
        referenceToneGenerator.stopTone()
        viewModelScope.launch {
            settingsRepository.setAutoStringDetection(auto)
        }
        resetPitch()
        _uiState.update { state ->
            val targetIdx = if (auto || state.tuning.isChromatic) {
                null
            } else {
                state.selectedStringIndex ?: 0
            }
            val target = targetIdx?.let { idx -> state.tuning.strings.firstOrNull { it.index == idx } }
            val effAcc = state.tuning.effectiveAccidental(state.accidentalPreference)
            state.copy(
                autoMode = auto,
                selectedStringIndex = targetIdx,
                targetNoteName = target?.noteName(effAcc),
                targetOctave = target?.octave(),
                targetFrequencyHz = target?.frequencyHz(state.a4ReferenceHz.toDouble()),
            )
        }
    }

    fun selectString(stringIndex: Int) {
        val state = _uiState.value
        val target = state.tuning.strings.firstOrNull { it.index == stringIndex } ?: return
        val effAcc = state.tuning.effectiveAccidental(state.accidentalPreference)

        // Selecting a string switches to manual target lock so user can focus directly on it
        if (state.autoMode) {
            viewModelScope.launch { settingsRepository.setAutoStringDetection(false) }
        }
        resetPitch()
        _uiState.update { prev ->
            prev.copy(
                autoMode = false,
                selectedStringIndex = stringIndex,
                targetNoteName = target.noteName(effAcc),
                targetOctave = target.octave(),
                targetFrequencyHz = target.frequencyHz(prev.a4ReferenceHz.toDouble()),
                hasSignal = false,
                centsDeviation = 0.0,
                direction = TuningDirection.NO_SIGNAL,
            )
        }

        // If reference tone is already playing, seamlessly switch it to the newly tapped string
        if (referenceToneGenerator.isPlaying.value) {
            referenceToneGenerator.startTone(
                frequencyHz = target.frequencyHz(state.a4ReferenceHz.toDouble()),
                waveform = state.referenceToneWaveform,
                volume = state.referenceToneVolume,
            )
        }
    }

    fun resetTunedProgress() {
        pitchRevision++
        stabilizer.clearTunedProgress()
        _uiState.update { it.copy(tunedStringIndices = emptySet()) }
    }

    fun toggleReferenceTone() {
        val state = _uiState.value
        if (referenceToneGenerator.isPlaying.value) {
            referenceToneGenerator.stopTone()
            return
        }

        val targetFreq = when {
            state.targetFrequencyHz != null -> state.targetFrequencyHz
            state.tuning.strings.isNotEmpty() -> {
                val idx = state.selectedStringIndex ?: 0
                val s = state.tuning.strings.firstOrNull { it.index == idx } ?: state.tuning.strings.first()
                s.frequencyHz(state.a4ReferenceHz.toDouble())
            }
            else -> state.a4ReferenceHz.toDouble()
        }

        pauseMicrophoneOnly()
        referenceToneGenerator.startTone(
            frequencyHz = targetFreq,
            waveform = state.referenceToneWaveform,
            volume = state.referenceToneVolume,
        )
    }

    fun cycleReferenceToneWaveform() {
        val next = if (_uiState.value.referenceToneWaveform == ReferenceToneWaveform.PLUCKED_GUITAR) {
            ReferenceToneWaveform.SINE
        } else {
            ReferenceToneWaveform.PLUCKED_GUITAR
        }
        viewModelScope.launch {
            settingsRepository.setReferenceToneWaveform(next)
        }
        if (referenceToneGenerator.isPlaying.value) {
            val freq = referenceToneGenerator.playingFrequencyHz.value ?: _uiState.value.targetFrequencyHz ?: 440.0
            referenceToneGenerator.startTone(freq, next, _uiState.value.referenceToneVolume)
        }
    }

    // --- Debug-only Simulator controls (strictly disabled in release builds) ---

    fun setDebugSimulationEnabled(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        stopAllAudioSources()
        resetPitch()
        _uiState.update { it.copy(debugSimEnabled = enabled, audioError = null) }
        if (enabled && isScreenActive) {
            startDebugSimulationLoop()
        } else if (isScreenActive && hasMicPermission && !referenceToneGenerator.isPlaying.value) {
            startMicrophoneCapture()
        }
    }

    fun updateDebugSimString(index: Int) {
        if (!BuildConfig.DEBUG) return
        _uiState.update { it.copy(debugSimStringIndex = index.coerceIn(0, (it.tuning.stringCount - 1).coerceAtLeast(0))) }
    }

    fun updateDebugSimCents(cents: Float) {
        if (!BuildConfig.DEBUG) return
        _uiState.update { it.copy(debugSimCentsOffset = cents.coerceIn(-65f, 65f)) }
    }

    fun updateDebugSimMode(mode: DebugSignalSimulator.SignalMode) {
        if (!BuildConfig.DEBUG) return
        _uiState.update { it.copy(debugSimMode = mode) }
    }

    private fun startMicrophoneCapture() {
        if (captureJob?.isActive == true) return
        _uiState.update { it.copy(audioError = null, isMicListening = true) }

        captureJob = viewModelScope.launch {
            audioCaptureEngine.captureFlow().collect { event ->
                when (event) {
                    is AudioCaptureEvent.Ready -> {
                        _uiState.update { it.copy(audioError = null, isMicListening = true) }
                    }
                    is AudioCaptureEvent.Error -> {
                        resetPitch()
                        _uiState.update {
                            it.copy(
                                audioError = event.error,
                                isMicListening = false,
                                hasSignal = false,
                                direction = TuningDirection.NO_SIGNAL,
                            )
                        }
                    }
                    is AudioCaptureEvent.Frame -> {
                        if (!referenceToneGenerator.isPlaying.value) {
                            processAudioFrame(event.samples, event.sampleRate)
                        }
                    }
                }
            }
        }
    }

    private fun startDebugSimulationLoop() {
        if (!BuildConfig.DEBUG) return
        if (debugSimJob?.isActive == true) return
        debugSimJob = viewModelScope.launch {
            var phase = 0.0
            while (isActive) {
                val state = _uiState.value
                if (!referenceToneGenerator.isPlaying.value) {
                    val baseFreq = if (state.tuning.strings.isNotEmpty()) {
                        val s = state.tuning.strings.getOrElse(state.debugSimStringIndex) { state.tuning.strings.first() }
                        s.frequencyHz(state.a4ReferenceHz.toDouble())
                    } else {
                        NoteCalculator.midiToFrequency(69, state.a4ReferenceHz.toDouble())
                    }
                    val frame = DebugSignalSimulator.generateFrame(
                        frequencyHz = baseFreq,
                        centsOffset = state.debugSimCentsOffset.toDouble(),
                        mode = state.debugSimMode,
                        sampleRate = 44_100,
                        frameSize = 4096,
                        phaseOffsetRad = phase,
                    )
                    phase = (phase + 0.7) % (2.0 * PI)
                    processAudioFrame(frame, 44_100)
                }
                delay(35L)
            }
        }
    }

    private suspend fun processAudioFrame(samples: FloatArray, sampleRate: Int) {
        if (SystemClock.elapsedRealtime() < ignoreChimeUntilMs) return
        val state = _uiState.value
        val revision = pitchRevision
        val range = NoteCalculator.detectionRange(state.a4ReferenceHz.toDouble())
        val detection = withContext(Dispatchers.Default) {
            pitchDetector.detect(
                samples = samples,
                sampleRate = sampleRate,
                minFreqHz = range.start,
                maxFreqHz = range.endInclusive,
            )
        }
        if (revision != pitchRevision || referenceToneGenerator.isPlaying.value) return

        val stabilized = stabilizer.process(
            detection = detection,
            tuning = state.tuning,
            referenceA4Hz = state.a4ReferenceHz.toDouble(),
            toleranceCents = state.accuracy.toleranceCents,
            accidentalPreference = state.accidentalPreference,
            autoMode = state.autoMode,
            manualSelectedIndex = state.selectedStringIndex,
            timestampMs = SystemClock.elapsedRealtime(),
        )

        if (stabilized.newlyCompletedStringIndex != null) {
            if (state.hapticFeedback) {
                _inTuneHapticEvents.tryEmit(Unit)
            }
            if (state.inTuneChime && state.referenceToneVolume > 0f) {
                ignoreChimeUntilMs = SystemClock.elapsedRealtime() + 350L
                referenceToneGenerator.playInTuneChime(state.referenceToneVolume)
            }
        }

        _uiState.update { prev ->
            prev.copy(
                hasSignal = stabilized.hasSignal,
                detectedNoteName = stabilized.detectedNoteName,
                detectedOctave = stabilized.detectedOctave,
                detectedFrequencyHz = stabilized.detectedFrequencyHz,
                detectedMidiNote = stabilized.detectedMidiNote,
                selectedStringIndex = if (prev.autoMode) stabilized.matchedString?.index else prev.selectedStringIndex,
                targetNoteName = stabilized.targetNoteName,
                targetOctave = stabilized.targetOctave,
                targetFrequencyHz = stabilized.targetFrequencyHz,
                centsDeviation = stabilized.centsDeviation,
                confidence = stabilized.confidence,
                direction = stabilized.direction,
                tunedStringIndices = stabilized.tunedStringIndices,
            )
        }
    }

    private fun resetPitch(clearProgress: Boolean = false) {
        pitchRevision++
        stabilizer.resetAll(clearTunedProgress = clearProgress)
        _uiState.update {
            it.copy(
                hasSignal = false,
                detectedNoteName = null,
                detectedOctave = null,
                detectedFrequencyHz = null,
                detectedMidiNote = null,
                centsDeviation = 0.0,
                confidence = 0.0,
                direction = TuningDirection.NO_SIGNAL,
                tunedStringIndices = if (clearProgress) emptySet() else it.tunedStringIndices,
            )
        }
    }

    private fun pauseMicrophoneOnly() {
        resetPitch()
        captureJob?.cancel()
        captureJob = null
        _uiState.update { it.copy(isMicListening = false) }
    }

    private fun stopAllAudioSources() {
        resetPitch()
        resumeAfterToneJob?.cancel()
        resumeAfterToneJob = null
        captureJob?.cancel()
        captureJob = null
        debugSimJob?.cancel()
        debugSimJob = null
        _uiState.update { it.copy(isMicListening = false) }
    }

    override fun onCleared() {
        stopAllAudioSources()
        referenceToneGenerator.stopTone()
        super.onCleared()
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val tuningRepository: TuningRepository,
        private val audioCaptureEngine: AudioCaptureEngine,
        private val pitchDetector: PitchDetector,
        private val referenceToneGenerator: ReferenceToneGenerator,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TunerViewModel(
                settingsRepository = settingsRepository,
                tuningRepository = tuningRepository,
                audioCaptureEngine = audioCaptureEngine,
                pitchDetector = pitchDetector,
                referenceToneGenerator = referenceToneGenerator,
            ) as T
    }
}
