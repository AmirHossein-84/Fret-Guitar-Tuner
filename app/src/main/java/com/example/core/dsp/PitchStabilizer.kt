package com.example.core.dsp

import com.example.core.model.AccidentalPreference
import com.example.core.model.StringNote
import com.example.core.model.TuningDefinition
import com.example.core.model.TuningDirection
import com.example.core.music.NoteCalculator
import com.example.core.music.StringMatcher
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max

data class StabilizedPitchFrame(
    val hasSignal: Boolean,
    val detectedFrequencyHz: Double?,
    val detectedMidiNote: Int?,
    val detectedNoteName: String?,
    val detectedOctave: Int?,
    val matchedString: StringNote?,
    val targetFrequencyHz: Double?,
    val targetNoteName: String?,
    val targetOctave: Int?,
    val centsDeviation: Double,
    val confidence: Double,
    val rmsLevel: Double,
    val direction: TuningDirection,
    val isStableInTune: Boolean,
    val newlyCompletedStringIndex: Int?,
    val tunedStringIndices: Set<Int>,
)

/**
 * Temporal stabilization pipeline combining confidence filtering, median outlier rejection,
 * adaptive exponential smoothing, string-matching hysteresis, and sustained in-tune lock detection.
 */
class PitchStabilizer(
    private val stringMatcher: StringMatcher = StringMatcher(),
    private val minConfidence: Double = 0.74,
    private val medianWindowSize: Int = 5,
    private val holdGraceMs: Long = 420L,
    private val requiredInTuneHoldMs: Long = 320L,
) {
    private val recentFrequencies = ArrayDeque<Double>(medianWindowSize + 1)
    private var smoothedFreqHz: Double? = null
    private var lastValidTimestampMs: Long = 0L

    private var inTuneStreakStartMs: Long? = null
    private var inTuneStreakStringKey: Int? = null
    private var lastTriggeredStringKey: Int? = null
    private var outOfTuneResetCounter: Int = 0

    private val tunedStrings = mutableSetOf<Int>()

    fun resetAll(clearTunedProgress: Boolean = false) {
        recentFrequencies.clear()
        smoothedFreqHz = null
        lastValidTimestampMs = 0L
        inTuneStreakStartMs = null
        inTuneStreakStringKey = null
        lastTriggeredStringKey = null
        outOfTuneResetCounter = 0
        stringMatcher.reset()
        if (clearTunedProgress) {
            tunedStrings.clear()
        }
    }

    fun clearTunedProgress() {
        tunedStrings.clear()
        lastTriggeredStringKey = null
    }

    fun currentTunedStrings(): Set<Int> = tunedStrings.toSet()

    fun process(
        detection: PitchDetectionResult,
        tuning: TuningDefinition,
        referenceA4Hz: Double,
        toleranceCents: Double,
        accidentalPreference: AccidentalPreference,
        autoMode: Boolean,
        manualSelectedIndex: Int?,
        timestampMs: Long,
    ): StabilizedPitchFrame {
        val effectiveAccidental = tuning.effectiveAccidental(accidentalPreference)
        val rawFreq = detection.frequencyHz
        val isReliable = detection.isVoiced && rawFreq != null && detection.confidence >= minConfidence

        if (!isReliable || rawFreq == null) {
            // Reset in-tune lock streak when signal drops
            inTuneStreakStartMs = null
            inTuneStreakStringKey = null
            outOfTuneResetCounter = 0

            val withinGrace = smoothedFreqHz != null && (timestampMs - lastValidTimestampMs) <= holdGraceMs
            if (!withinGrace) {
                recentFrequencies.clear()
                smoothedFreqHz = null
                lastTriggeredStringKey = null
                val manualTarget = if (!autoMode && !tuning.isChromatic) {
                    tuning.strings.firstOrNull { it.index == manualSelectedIndex } ?: tuning.strings.firstOrNull()
                } else null
                return StabilizedPitchFrame(
                    hasSignal = false,
                    detectedFrequencyHz = null,
                    detectedMidiNote = null,
                    detectedNoteName = null,
                    detectedOctave = null,
                    matchedString = manualTarget,
                    targetFrequencyHz = manualTarget?.frequencyHz(referenceA4Hz),
                    targetNoteName = manualTarget?.noteName(effectiveAccidental),
                    targetOctave = manualTarget?.octave(),
                    centsDeviation = 0.0,
                    confidence = detection.confidence,
                    rmsLevel = detection.rmsLevel,
                    direction = if (detection.rmsLevel > 0.003) TuningDirection.LISTENING else TuningDirection.NO_SIGNAL,
                    isStableInTune = false,
                    newlyCompletedStringIndex = null,
                    tunedStringIndices = tunedStrings.toSet(),
                )
            }

            // Hold smoothed display briefly during pluck decay gaps
            val heldFreq = smoothedFreqHz!!
            return buildFrameForFrequency(
                freqHz = heldFreq,
                confidence = detection.confidence,
                rmsLevel = detection.rmsLevel,
                tuning = tuning,
                referenceA4Hz = referenceA4Hz,
                toleranceCents = toleranceCents,
                effectiveAccidental = effectiveAccidental,
                autoMode = autoMode,
                manualSelectedIndex = manualSelectedIndex,
                timestampMs = timestampMs,
                allowStabilityLock = false,
            )
        }

        lastValidTimestampMs = timestampMs

        // If frequency jumps sharply (new string plucked), flush median window for instant response
        val prevSmooth = smoothedFreqHz
        if (prevSmooth != null) {
            val jumpCents = abs(NoteCalculator.centsBetween(rawFreq, prevSmooth))
            if (jumpCents > 90.0) {
                recentFrequencies.clear()
                smoothedFreqHz = rawFreq
                inTuneStreakStartMs = null
                inTuneStreakStringKey = null
                lastTriggeredStringKey = null
            }
        }

        // Median outlier rejection
        if (recentFrequencies.size >= medianWindowSize) {
            recentFrequencies.removeFirst()
        }
        recentFrequencies.addLast(rawFreq)
        val sorted = recentFrequencies.sorted()
        val medianFreq = sorted[sorted.size / 2]

        // Adaptive exponential smoothing in log-frequency space
        val updatedSmooth = if (smoothedFreqHz == null) {
            medianFreq
        } else {
            val deltaCents = abs(NoteCalculator.centsBetween(medianFreq, smoothedFreqHz!!))
            val alpha = when {
                deltaCents > 25.0 -> 0.55
                deltaCents > 8.0 -> 0.35
                else -> 0.24
            }
            val logPrev = ln(smoothedFreqHz!!)
            val logCurr = ln(medianFreq)
            kotlin.math.exp(logPrev + alpha * (logCurr - logPrev))
        }
        smoothedFreqHz = updatedSmooth

        return buildFrameForFrequency(
            freqHz = updatedSmooth,
            confidence = detection.confidence,
            rmsLevel = detection.rmsLevel,
            tuning = tuning,
            referenceA4Hz = referenceA4Hz,
            toleranceCents = toleranceCents,
            effectiveAccidental = effectiveAccidental,
            autoMode = autoMode,
            manualSelectedIndex = manualSelectedIndex,
            timestampMs = timestampMs,
            allowStabilityLock = true,
        )
    }

    private fun buildFrameForFrequency(
        freqHz: Double,
        confidence: Double,
        rmsLevel: Double,
        tuning: TuningDefinition,
        referenceA4Hz: Double,
        toleranceCents: Double,
        effectiveAccidental: AccidentalPreference,
        autoMode: Boolean,
        manualSelectedIndex: Int?,
        timestampMs: Long,
        allowStabilityLock: Boolean,
    ): StabilizedPitchFrame {
        val detectedInfo = NoteCalculator.analyzeFrequency(freqHz, referenceA4Hz, effectiveAccidental)
        val match = stringMatcher.match(
            detectedFrequencyHz = freqHz,
            tuning = tuning,
            referenceA4Hz = referenceA4Hz,
            autoMode = autoMode,
            manualSelectedIndex = manualSelectedIndex,
        )

        val cents = match.centsDeviation
        val absCents = abs(cents)
        val withinTolerance = absCents <= toleranceCents && !match.isOutOfRange
        val stringKey = match.matchedString?.index ?: match.targetMidiNote

        var isStableInTune = false
        var newlyCompleted: Int? = null

        if (allowStabilityLock) {
            if (withinTolerance) {
                outOfTuneResetCounter = 0
                if (inTuneStreakStringKey == stringKey && inTuneStreakStartMs != null) {
                    val elapsed = timestampMs - inTuneStreakStartMs!!
                    if (elapsed >= requiredInTuneHoldMs) {
                        isStableInTune = true
                        if (match.matchedString != null) {
                            val idx = match.matchedString.index
                            val wasAlreadyTuned = tunedStrings.contains(idx)
                            tunedStrings.add(idx)
                            if (lastTriggeredStringKey != stringKey && !wasAlreadyTuned) {
                                newlyCompleted = idx
                                lastTriggeredStringKey = stringKey
                            } else if (lastTriggeredStringKey != stringKey) {
                                // Already tuned earlier, still mark stable without repeating chime endlessly
                                lastTriggeredStringKey = stringKey
                            }
                        } else if (lastTriggeredStringKey != stringKey) {
                            // Chromatic mode feedback
                            newlyCompleted = -1
                            lastTriggeredStringKey = stringKey
                        }
                    }
                } else {
                    inTuneStreakStringKey = stringKey
                    inTuneStreakStartMs = timestampMs
                }
            } else {
                inTuneStreakStartMs = null
                inTuneStreakStringKey = null
                // If a previously tuned string is detected again and significantly out of tune, clear its checkmark
                val driftThreshold = max(toleranceCents * 2.5, 10.0)
                if (match.matchedString != null && tunedStrings.contains(match.matchedString.index) && absCents > driftThreshold && !match.isOutOfRange) {
                    outOfTuneResetCounter++
                    if (outOfTuneResetCounter >= 5) {
                        tunedStrings.remove(match.matchedString.index)
                        if (lastTriggeredStringKey == match.matchedString.index) {
                            lastTriggeredStringKey = null
                        }
                        outOfTuneResetCounter = 0
                    }
                } else {
                    outOfTuneResetCounter = 0
                }
            }
        }

        val direction = when {
            match.isOutOfRange && cents < 0 -> TuningDirection.TOO_LOW_WRONG_STRING
            match.isOutOfRange && cents > 0 -> TuningDirection.TOO_HIGH_WRONG_STRING
            withinTolerance -> TuningDirection.IN_TUNE
            cents < 0 -> TuningDirection.TUNE_UP
            else -> TuningDirection.TUNE_DOWN
        }

        val targetNoteName = NoteCalculator.noteNameForMidi(match.targetMidiNote, effectiveAccidental)
        val targetOctave = NoteCalculator.octaveForMidi(match.targetMidiNote)

        return StabilizedPitchFrame(
            hasSignal = true,
            detectedFrequencyHz = freqHz,
            detectedMidiNote = detectedInfo.midiNote,
            detectedNoteName = detectedInfo.noteName,
            detectedOctave = detectedInfo.octave,
            matchedString = match.matchedString,
            targetFrequencyHz = match.targetFrequencyHz,
            targetNoteName = targetNoteName,
            targetOctave = targetOctave,
            centsDeviation = cents,
            confidence = confidence,
            rmsLevel = rmsLevel,
            direction = direction,
            isStableInTune = isStableInTune || withinTolerance,
            newlyCompletedStringIndex = newlyCompleted,
            tunedStringIndices = tunedStrings.toSet(),
        )
    }
}
