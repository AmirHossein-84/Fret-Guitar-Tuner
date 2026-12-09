package com.example.data.tunings

import com.example.core.model.AccidentalPreference
import com.example.core.model.HeadstockLayout
import com.example.core.model.InstrumentType
import com.example.core.model.StringNote
import com.example.core.model.TuningDefinition
import com.example.core.music.NoteCalculator

/**
 * Centralized, extensible tuning catalog preserving conventional string ordering
 * (including reentrant tunings such as high-G ukulele and paired mandolin courses).
 */
object TuningCatalog {

    private fun notes(vararg names: String, courseSize: Int = 1): List<StringNote> =
        names.mapIndexed { idx, name ->
            StringNote(
                index = idx,
                midiNote = NoteCalculator.parseNoteToMidi(name),
                courseSize = courseSize,
            )
        }

    private val sixStringGuitarTemplates: List<GuitarTemplate> = listOf(
        GuitarTemplate("standard", "Standard", listOf("E2", "A2", "D3", "G3", "B3", "E4"), "Classic concert pitch"),
        GuitarTemplate("drop_d", "Drop D", listOf("D2", "A2", "D3", "G3", "B3", "E4"), "Low sixth string dropped one whole step"),
        GuitarTemplate("drop_c", "Drop C", listOf("C2", "G2", "C3", "F3", "A3", "D4"), "Whole step down with dropped low C"),
        GuitarTemplate("drop_b", "Drop B", listOf("B1", "F#2", "B2", "E3", "G#3", "C#4"), "Heavy baritone-style drop tuning", AccidentalPreference.SHARPS),
        GuitarTemplate("half_step_down", "Half Step Down", listOf("Eb2", "Ab2", "Db3", "Gb3", "Bb3", "Eb4"), "All strings tuned one semitone flat", AccidentalPreference.FLATS),
        GuitarTemplate("full_step_down", "Full Step Down", listOf("D2", "G2", "C3", "F3", "A3", "D4"), "All strings tuned one whole step down"),
        GuitarTemplate("open_g", "Open G", listOf("D2", "G2", "D3", "G3", "B3", "D4"), "Open G major triad for slide & folk"),
        GuitarTemplate("open_d", "Open D", listOf("D2", "A2", "D3", "F#3", "A3", "D4"), "Warm resonant open D major chord", AccidentalPreference.SHARPS),
        GuitarTemplate("open_e", "Open E", listOf("E2", "B2", "E3", "G#3", "B3", "E4"), "Bright open E major chord", AccidentalPreference.SHARPS),
        GuitarTemplate("open_a", "Open A", listOf("E2", "A2", "E3", "A3", "C#4", "E4"), "Blues and slide open A major", AccidentalPreference.SHARPS),
        GuitarTemplate("dadgad", "DADGAD", listOf("D2", "A2", "D3", "G3", "A3", "D4"), "Suspended D modal Celtic & fingerstyle"),
        GuitarTemplate("double_drop_d", "Double Drop D", listOf("D2", "A2", "D3", "G3", "B3", "D4"), "Both E strings dropped to D"),
    )

    private data class GuitarTemplate(
        val key: String,
        val name: String,
        val notes: List<String>,
        val description: String,
        val preferredAccidental: AccidentalPreference? = null,
    )

    val acousticGuitarTunings: List<TuningDefinition> = sixStringGuitarTemplates.map { t ->
        TuningDefinition(
            id = "acoustic_${t.key}",
            instrumentType = InstrumentType.ACOUSTIC_GUITAR,
            name = t.name,
            strings = notes(*t.notes.toTypedArray()),
            headstockLayout = HeadstockLayout.THREE_PLUS_THREE,
            description = t.description,
            preferredAccidental = t.preferredAccidental,
        )
    }

    val electricGuitarTunings: List<TuningDefinition> = sixStringGuitarTemplates.map { t ->
        TuningDefinition(
            id = "electric_${t.key}",
            instrumentType = InstrumentType.ELECTRIC_GUITAR,
            name = t.name,
            strings = notes(*t.notes.toTypedArray()),
            headstockLayout = HeadstockLayout.SIX_IN_LINE,
            description = t.description,
            preferredAccidental = t.preferredAccidental,
        )
    }

    val bassGuitarTunings: List<TuningDefinition> = listOf(
        TuningDefinition(
            id = "bass_4_standard",
            instrumentType = InstrumentType.BASS_GUITAR,
            name = "4-String Standard",
            strings = notes("E1", "A1", "D2", "G2"),
            headstockLayout = HeadstockLayout.FOUR_IN_LINE,
            description = "Standard four-string bass",
        ),
        TuningDefinition(
            id = "bass_4_drop_d",
            instrumentType = InstrumentType.BASS_GUITAR,
            name = "4-String Drop D",
            strings = notes("D1", "A1", "D2", "G2"),
            headstockLayout = HeadstockLayout.FOUR_IN_LINE,
            description = "Extended low D fourth string",
        ),
        TuningDefinition(
            id = "bass_5_standard",
            instrumentType = InstrumentType.BASS_GUITAR,
            name = "5-String Standard",
            strings = notes("B0", "E1", "A1", "D2", "G2"),
            headstockLayout = HeadstockLayout.FIVE_IN_LINE,
            description = "Low B0 five-string extended range",
        ),
        TuningDefinition(
            id = "bass_6_standard",
            instrumentType = InstrumentType.BASS_GUITAR,
            name = "6-String Standard",
            strings = notes("B0", "E1", "A1", "D2", "G2", "C3"),
            headstockLayout = HeadstockLayout.THREE_PLUS_THREE_BASS,
            description = "Low B0 to high C3 six-string bass",
        ),
    )

    val ukuleleTunings: List<TuningDefinition> = listOf(
        TuningDefinition(
            id = "ukulele_standard_high_g",
            instrumentType = InstrumentType.UKULELE,
            name = "Standard (High G)",
            strings = notes("G4", "C4", "E4", "A4"),
            headstockLayout = HeadstockLayout.TWO_PLUS_TWO,
            description = "Traditional reentrant soprano/concert/tenor",
        ),
        TuningDefinition(
            id = "ukulele_low_g",
            instrumentType = InstrumentType.UKULELE,
            name = "Low G",
            strings = notes("G3", "C4", "E4", "A4"),
            headstockLayout = HeadstockLayout.TWO_PLUS_TWO,
            description = "Linear tuning with wound low G string",
        ),
        TuningDefinition(
            id = "ukulele_baritone",
            instrumentType = InstrumentType.UKULELE,
            name = "Baritone",
            strings = notes("D3", "G3", "B3", "E4"),
            headstockLayout = HeadstockLayout.TWO_PLUS_TWO,
            description = "Matches top four strings of a guitar",
        ),
    )

    val violinTunings: List<TuningDefinition> = listOf(
        TuningDefinition(
            id = "violin_standard",
            instrumentType = InstrumentType.VIOLIN,
            name = "Standard",
            strings = notes("G3", "D4", "A4", "E5"),
            headstockLayout = HeadstockLayout.VIOLIN_SCROLL,
            description = "Standard fifths concert violin tuning",
        ),
    )

    val mandolinTunings: List<TuningDefinition> = listOf(
        TuningDefinition(
            id = "mandolin_standard",
            instrumentType = InstrumentType.MANDOLIN,
            name = "Standard (4 Courses)",
            strings = notes("G3", "D4", "A4", "E5", courseSize = 2),
            headstockLayout = HeadstockLayout.MANDOLIN_FOUR_PLUS_FOUR,
            description = "Four paired unison string courses",
        ),
    )

    val chromaticTuning: TuningDefinition = TuningDefinition(
        id = "chromatic_all",
        instrumentType = InstrumentType.CHROMATIC,
        name = "Chromatic",
        strings = emptyList(),
        headstockLayout = HeadstockLayout.CHROMATIC,
        description = "Auto-detect all 12 chromatic notes (25–2000 Hz)",
    )

    val builtInTunings: List<TuningDefinition> =
        acousticGuitarTunings +
            electricGuitarTunings +
            bassGuitarTunings +
            ukuleleTunings +
            violinTunings +
            mandolinTunings +
            listOf(chromaticTuning)

    val defaultTuning: TuningDefinition = acousticGuitarTunings.first()

    fun findBuiltInById(id: String): TuningDefinition? =
        builtInTunings.firstOrNull { it.id == id }

    fun tuningsForInstrument(instrumentType: InstrumentType): List<TuningDefinition> =
        builtInTunings.filter { it.instrumentType == instrumentType }

    /**
     * Switches between 3+3 Acoustic and 6-in-Line Electric equivalent for the same 6-string tuning.
     */
    fun switchGuitarHeadstock(current: TuningDefinition, targetLayout: HeadstockLayout): TuningDefinition {
        if (current.instrumentType != InstrumentType.ACOUSTIC_GUITAR &&
            current.instrumentType != InstrumentType.ELECTRIC_GUITAR
        ) return current

        if (current.isCustom) {
            val newInstrument = if (targetLayout == HeadstockLayout.SIX_IN_LINE) {
                InstrumentType.ELECTRIC_GUITAR
            } else {
                InstrumentType.ACOUSTIC_GUITAR
            }
            return current.copy(instrumentType = newInstrument, headstockLayout = targetLayout)
        }

        val suffix = current.id.removePrefix("acoustic_").removePrefix("electric_")
        val prefix = if (targetLayout == HeadstockLayout.SIX_IN_LINE) "electric_" else "acoustic_"
        return findBuiltInById(prefix + suffix) ?: current
    }
}

sealed interface CustomTuningValidationResult {
    data class Valid(val hasTensionWarning: Boolean, val warningMessage: String? = null) : CustomTuningValidationResult
    data class Invalid(val errorMessage: String) : CustomTuningValidationResult
}

object CustomTuningValidator {
    const val MIN_STRINGS = 1
    const val MAX_STRINGS = 8
    const val MAX_NAME_LENGTH = 32

    fun validate(
        name: String,
        instrumentType: InstrumentType,
        midiNotes: List<Int>,
    ): CustomTuningValidationResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return CustomTuningValidationResult.Invalid("Please enter a name for your tuning.")
        }
        if (trimmed.length > MAX_NAME_LENGTH) {
            return CustomTuningValidationResult.Invalid("Tuning name must be $MAX_NAME_LENGTH characters or fewer.")
        }
        if (midiNotes.size !in MIN_STRINGS..MAX_STRINGS) {
            return CustomTuningValidationResult.Invalid("Choose between $MIN_STRINGS and $MAX_STRINGS strings.")
        }
        val outOfBounds = midiNotes.firstOrNull {
            it !in NoteCalculator.MIN_SUPPORTED_MIDI..NoteCalculator.MAX_SUPPORTED_MIDI
        }
        if (outOfBounds != null) {
            return CustomTuningValidationResult.Invalid("All notes must fall between G#0 and B6 (25–2000 Hz).")
        }

        // Check for high-tension deviations compared to standard guitar / instrument pitch ceilings
        val referenceCeiling = when (instrumentType) {
            InstrumentType.ACOUSTIC_GUITAR, InstrumentType.ELECTRIC_GUITAR -> 67 // G4 (+3 semitones above E4)
            InstrumentType.BASS_GUITAR -> 52 // E3
            InstrumentType.UKULELE -> 74 // D5
            InstrumentType.VIOLIN, InstrumentType.MANDOLIN -> 79 // G5
            InstrumentType.CHROMATIC -> 95
        }
        val extremeHigh = midiNotes.any { it > referenceCeiling }
        val extremeSpread = (midiNotes.maxOrNull() ?: 0) - (midiNotes.minOrNull() ?: 0) > 36

        return if (extremeHigh || extremeSpread) {
            CustomTuningValidationResult.Valid(
                hasTensionWarning = true,
                warningMessage = "High pitch targets may over-tension strings and risk breakage or neck stress.",
            )
        } else {
            CustomTuningValidationResult.Valid(hasTensionWarning = false)
        }
    }
}
