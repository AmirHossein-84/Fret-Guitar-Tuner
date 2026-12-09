package com.example.core.music

import com.example.core.model.AccidentalPreference
import com.example.core.model.DetectedNoteInfo
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure equal-temperament musical acoustics math with configurable A4 calibration.
 */
object NoteCalculator {
    const val DEFAULT_A4_HZ: Double = 440.0
    const val MIN_A4_HZ: Int = 415
    const val MAX_A4_HZ: Int = 466

    const val MIN_SUPPORTED_MIDI: Int = 20 // G#0 (~25.96 Hz)
    const val MAX_SUPPORTED_MIDI: Int = 95 // B6 (~1975.53 Hz)

    private val SHARP_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_NAMES = arrayOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

    private val PARSE_PITCH_CLASS = mapOf(
        "C" to 0,
        "C#" to 1, "DB" to 1, "D♭" to 1,
        "D" to 2,
        "D#" to 3, "EB" to 3, "E♭" to 3,
        "E" to 4,
        "F" to 5,
        "F#" to 6, "GB" to 6, "G♭" to 6,
        "G" to 7,
        "G#" to 8, "AB" to 8, "A♭" to 8,
        "A" to 9,
        "A#" to 10, "BB" to 10, "B♭" to 10,
        "B" to 11,
    )

    fun frequencyToMidiExact(
        frequencyHz: Double,
        referenceA4Hz: Double = DEFAULT_A4_HZ,
    ): Double {
        require(frequencyHz > 0.0) { "Frequency must be positive: $frequencyHz" }
        require(referenceA4Hz > 0.0) { "Reference A4 must be positive: $referenceA4Hz" }
        return 69.0 + 12.0 * log2(frequencyHz / referenceA4Hz)
    }

    fun frequencyToNearestMidi(
        frequencyHz: Double,
        referenceA4Hz: Double = DEFAULT_A4_HZ,
    ): Int = frequencyToMidiExact(frequencyHz, referenceA4Hz).roundToInt()

    fun midiToFrequency(
        midiNote: Int,
        referenceA4Hz: Double = DEFAULT_A4_HZ,
    ): Double {
        require(referenceA4Hz > 0.0) { "Reference A4 must be positive: $referenceA4Hz" }
        return referenceA4Hz * 2.0.pow((midiNote - 69.0) / 12.0)
    }

    fun detectionRange(referenceA4Hz: Double): ClosedFloatingPointRange<Double> {
        val lowest = midiToFrequency(MIN_SUPPORTED_MIDI, referenceA4Hz)
        val highest = midiToFrequency(MAX_SUPPORTED_MIDI, referenceA4Hz)
        return minOf(25.0, lowest * 0.97)..maxOf(2000.0, highest * 1.03)
    }

    fun centsBetween(
        detectedHz: Double,
        targetHz: Double,
    ): Double {
        require(detectedHz > 0.0) { "Detected frequency must be positive: $detectedHz" }
        require(targetHz > 0.0) { "Target frequency must be positive: $targetHz" }
        return 1200.0 * log2(detectedHz / targetHz)
    }

    fun noteNameForMidi(
        midiNote: Int,
        preference: AccidentalPreference = AccidentalPreference.SHARPS,
    ): String {
        val pitchClass = ((midiNote % 12) + 12) % 12
        return when (preference) {
            AccidentalPreference.SHARPS -> SHARP_NAMES[pitchClass]
            AccidentalPreference.FLATS -> FLAT_NAMES[pitchClass]
        }
    }

    fun octaveForMidi(midiNote: Int): Int = Math.floorDiv(midiNote, 12) - 1

    fun midiForPitchClassAndOctave(pitchClass: Int, octave: Int): Int {
        val pc = ((pitchClass % 12) + 12) % 12
        return (octave + 1) * 12 + pc
    }

    fun parseNoteToMidi(noteWithOctave: String): Int {
        val trimmed = noteWithOctave.trim()
        require(trimmed.length >= 2) { "Invalid note format: $noteWithOctave" }
        val splitIndex = trimmed.indexOfFirst { it.isDigit() || it == '-' }
        require(splitIndex > 0) { "Missing octave in note: $noteWithOctave" }
        val notePart = trimmed.substring(0, splitIndex).uppercase()
        val octavePart = trimmed.substring(splitIndex).toIntOrNull()
            ?: throw IllegalArgumentException("Invalid octave in note: $noteWithOctave")
        val pitchClass = PARSE_PITCH_CLASS[notePart]
            ?: throw IllegalArgumentException("Unknown pitch class: $notePart")
        return midiForPitchClassAndOctave(pitchClass, octavePart)
    }

    fun analyzeFrequency(
        frequencyHz: Double,
        referenceA4Hz: Double = DEFAULT_A4_HZ,
        preference: AccidentalPreference = AccidentalPreference.SHARPS,
    ): DetectedNoteInfo {
        val nearestMidi = frequencyToNearestMidi(frequencyHz, referenceA4Hz)
        val nearestHz = midiToFrequency(nearestMidi, referenceA4Hz)
        val cents = centsBetween(frequencyHz, nearestHz)
        return DetectedNoteInfo(
            midiNote = nearestMidi,
            noteName = noteNameForMidi(nearestMidi, preference),
            octave = octaveForMidi(nearestMidi),
            frequencyHz = frequencyHz,
            nearestNoteFrequencyHz = nearestHz,
            centsFromNearest = cents,
        )
    }

    fun formatNoteDisplay(
        noteName: String,
        useUnicodeAccidentals: Boolean = true,
    ): String {
        if (!useUnicodeAccidentals) return noteName
        return noteName.replace("#", "♯").replace("b", "♭")
    }

    fun allPitchClassNames(preference: AccidentalPreference): List<String> =
        when (preference) {
            AccidentalPreference.SHARPS -> SHARP_NAMES.toList()
            AccidentalPreference.FLATS -> FLAT_NAMES.toList()
        }
}
