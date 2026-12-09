package com.example.core.model

import androidx.compose.runtime.Immutable
import com.example.core.music.NoteCalculator

enum class AccidentalPreference(val displayLabel: String, val symbol: String) {
    SHARPS("Sharps (#)", "#"),
    FLATS("Flats (b)", "♭"),
}

enum class TuningAccuracy(val label: String, val toleranceCents: Double) {
    BEGINNER("Beginner (±5c)", 5.0),
    STANDARD("Standard (±3c)", 3.0),
    PRECISION("Precision (±1c)", 1.0),
}

enum class HeadstockLayout(val displayName: String) {
    THREE_PLUS_THREE("3+3 Acoustic"),
    SIX_IN_LINE("6-in-Line Electric"),
    FOUR_IN_LINE("4-String Bass"),
    FIVE_IN_LINE("5-String Bass"),
    THREE_PLUS_THREE_BASS("6-String Bass"),
    TWO_PLUS_TWO("2+2 Ukulele"),
    VIOLIN_SCROLL("Violin Scroll"),
    MANDOLIN_FOUR_PLUS_FOUR("4-Course Mandolin"),
    CHROMATIC("Chromatic"),
}

enum class InstrumentType(
    val displayName: String,
    val shortCode: String,
    val defaultHeadstockLayout: HeadstockLayout,
) {
    ACOUSTIC_GUITAR("Acoustic Guitar", "AG", HeadstockLayout.THREE_PLUS_THREE),
    ELECTRIC_GUITAR("Electric Guitar", "EG", HeadstockLayout.SIX_IN_LINE),
    BASS_GUITAR("Bass Guitar", "BS", HeadstockLayout.FOUR_IN_LINE),
    UKULELE("Ukulele", "UK", HeadstockLayout.TWO_PLUS_TWO),
    VIOLIN("Violin", "VN", HeadstockLayout.VIOLIN_SCROLL),
    MANDOLIN("Mandolin", "MN", HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR),
    CHROMATIC("Chromatic Tuner", "CH", HeadstockLayout.CHROMATIC),
}

/**
 * Represents a single string (or paired course for mandolin) in an instrument tuning.
 * Order is stored from string index 0 (conventionally the lowest-positioned/first tuned string,
 * e.g. E2 on guitar or G4 on high-G reentrant ukulele) rather than sorted by frequency.
 */
@Immutable
data class StringNote(
    val index: Int,
    val midiNote: Int,
    val courseSize: Int = 1,
) {
    fun frequencyHz(referenceA4Hz: Double = NoteCalculator.DEFAULT_A4_HZ): Double =
        NoteCalculator.midiToFrequency(midiNote, referenceA4Hz)

    fun noteName(preference: AccidentalPreference = AccidentalPreference.SHARPS): String =
        NoteCalculator.noteNameForMidi(midiNote, preference)

    fun octave(): Int = NoteCalculator.octaveForMidi(midiNote)

    fun label(preference: AccidentalPreference = AccidentalPreference.SHARPS): String =
        "${noteName(preference)}${octave()}"
}

@Immutable
data class TuningDefinition(
    val id: String,
    val instrumentType: InstrumentType,
    val name: String,
    val strings: List<StringNote>,
    val headstockLayout: HeadstockLayout,
    val description: String = "",
    val isCustom: Boolean = false,
    val preferredAccidental: AccidentalPreference? = null,
) {
    val stringCount: Int get() = strings.size
    val isChromatic: Boolean get() = instrumentType == InstrumentType.CHROMATIC || strings.isEmpty()

    fun effectiveAccidental(userPreference: AccidentalPreference): AccidentalPreference =
        preferredAccidental ?: userPreference

    fun notesSummary(userPreference: AccidentalPreference): String {
        if (isChromatic) return "All 12 Notes"
        val pref = effectiveAccidental(userPreference)
        return strings.joinToString(" ") { it.noteName(pref) }
    }
}

@Immutable
data class DetectedNoteInfo(
    val midiNote: Int,
    val noteName: String,
    val octave: Int,
    val frequencyHz: Double,
    val nearestNoteFrequencyHz: Double,
    val centsFromNearest: Double,
)

enum class TuningDirection {
    NO_SIGNAL,
    LISTENING,
    TUNE_UP,
    TUNE_DOWN,
    IN_TUNE,
    TOO_LOW_WRONG_STRING,
    TOO_HIGH_WRONG_STRING,
}

enum class ReferenceToneWaveform(val label: String) {
    SINE("Pure Sine"),
    PLUCKED_GUITAR("Guitar Tone"),
}

enum class TimeSignature(val displayName: String, val beatsPerBar: Int, val beatUnit: Int) {
    TWO_FOUR("2/4", 2, 4),
    THREE_FOUR("3/4", 3, 4),
    FOUR_FOUR("4/4", 4, 4),
    FIVE_FOUR("5/4", 5, 4),
    SIX_EIGHT("6/8", 6, 8),
    SEVEN_EIGHT("7/8", 7, 8);

    companion object {
        fun fromDisplay(value: String): TimeSignature =
            entries.firstOrNull { it.displayName == value } ?: FOUR_FOUR
    }
}
