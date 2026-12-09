package com.example.core.music

import com.example.core.model.StringNote
import com.example.core.model.TuningDefinition
import kotlin.math.abs

data class StringMatchResult(
    val matchedString: StringNote?,
    val targetMidiNote: Int,
    val targetFrequencyHz: Double,
    val centsDeviation: Double,
    val isOutOfRange: Boolean,
)

/**
 * Matches a detected fundamental frequency to the best target string in Auto mode
 * using logarithmic pitch distance and switching hysteresis, or evaluates against
 * a locked target string in Manual mode.
 */
class StringMatcher(
    private val switchHysteresisCents: Double = 35.0,
    private val switchConfirmFrames: Int = 3,
    private val manualOutOfRangeCents: Double = 180.0,
) {
    private var activeStringIndex: Int? = null
    private var pendingSwitchIndex: Int? = null
    private var pendingSwitchCount: Int = 0

    fun reset() {
        activeStringIndex = null
        pendingSwitchIndex = null
        pendingSwitchCount = 0
    }

    fun match(
        detectedFrequencyHz: Double,
        tuning: TuningDefinition,
        referenceA4Hz: Double,
        autoMode: Boolean,
        manualSelectedIndex: Int?,
    ): StringMatchResult {
        if (tuning.isChromatic) {
            val nearestMidi = NoteCalculator.frequencyToNearestMidi(detectedFrequencyHz, referenceA4Hz)
            val targetHz = NoteCalculator.midiToFrequency(nearestMidi, referenceA4Hz)
            val cents = NoteCalculator.centsBetween(detectedFrequencyHz, targetHz)
            return StringMatchResult(
                matchedString = null,
                targetMidiNote = nearestMidi,
                targetFrequencyHz = targetHz,
                centsDeviation = cents,
                isOutOfRange = false,
            )
        }

        if (!autoMode) {
            val targetString = tuning.strings.firstOrNull { it.index == manualSelectedIndex }
                ?: tuning.strings.first()
            val targetHz = targetString.frequencyHz(referenceA4Hz)
            val cents = NoteCalculator.centsBetween(detectedFrequencyHz, targetHz)
            activeStringIndex = targetString.index
            pendingSwitchIndex = null
            pendingSwitchCount = 0
            return StringMatchResult(
                matchedString = targetString,
                targetMidiNote = targetString.midiNote,
                targetFrequencyHz = targetHz,
                centsDeviation = cents,
                isOutOfRange = abs(cents) > manualOutOfRangeCents,
            )
        }

        // Auto mode: find closest string by exact logarithmic cents distance
        var bestString = tuning.strings.first()
        var bestCents = Double.MAX_VALUE
        var bestAbsCents = Double.MAX_VALUE

        for (stringNote in tuning.strings) {
            val targetHz = stringNote.frequencyHz(referenceA4Hz)
            val cents = NoteCalculator.centsBetween(detectedFrequencyHz, targetHz)
            val absCents = abs(cents)
            if (absCents < bestAbsCents) {
                bestAbsCents = absCents
                bestCents = cents
                bestString = stringNote
            }
        }

        val currentActive = activeStringIndex?.let { idx ->
            tuning.strings.firstOrNull { it.index == idx }
        }

        val chosenString = if (currentActive == null) {
            activeStringIndex = bestString.index
            pendingSwitchIndex = null
            pendingSwitchCount = 0
            bestString
        } else if (currentActive.index == bestString.index) {
            pendingSwitchIndex = null
            pendingSwitchCount = 0
            currentActive
        } else {
            val currentTargetHz = currentActive.frequencyHz(referenceA4Hz)
            val currentAbsCents = abs(NoteCalculator.centsBetween(detectedFrequencyHz, currentTargetHz))

            // Switch immediately if clearly far from current string (> 175c) and close to new one,
            // otherwise apply hysteresis + consecutive frame confirmation.
            if (currentAbsCents > 175.0 && bestAbsCents < 120.0) {
                activeStringIndex = bestString.index
                pendingSwitchIndex = null
                pendingSwitchCount = 0
                bestString
            } else if (bestAbsCents + switchHysteresisCents < currentAbsCents) {
                if (pendingSwitchIndex == bestString.index) {
                    pendingSwitchCount++
                } else {
                    pendingSwitchIndex = bestString.index
                    pendingSwitchCount = 1
                }
                if (pendingSwitchCount >= switchConfirmFrames) {
                    activeStringIndex = bestString.index
                    pendingSwitchIndex = null
                    pendingSwitchCount = 0
                    bestString
                } else {
                    currentActive
                }
            } else {
                pendingSwitchIndex = null
                pendingSwitchCount = 0
                currentActive
            }
        }

        val chosenTargetHz = chosenString.frequencyHz(referenceA4Hz)
        val chosenCents = NoteCalculator.centsBetween(detectedFrequencyHz, chosenTargetHz)

        return StringMatchResult(
            matchedString = chosenString,
            targetMidiNote = chosenString.midiNote,
            targetFrequencyHz = chosenTargetHz,
            centsDeviation = chosenCents,
            isOutOfRange = abs(chosenCents) > 250.0,
        )
    }
}
