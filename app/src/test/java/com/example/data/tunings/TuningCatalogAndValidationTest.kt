package com.example.data.tunings

import com.example.core.model.HeadstockLayout
import com.example.core.model.InstrumentType
import com.example.core.model.StringNote
import com.example.core.model.TuningDefinition
import com.example.core.preferences.CustomTuningCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TuningCatalogAndValidationTest {

    @Test
    fun `tuning catalog includes all required guitar, bass, ukulele, violin, mandolin, and chromatic entries`() {
        assertTrue(TuningCatalog.acousticGuitarTunings.size >= 12)
        assertTrue(TuningCatalog.electricGuitarTunings.size >= 12)
        assertEquals(4, TuningCatalog.bassGuitarTunings.size)
        assertEquals(3, TuningCatalog.ukuleleTunings.size)
        assertEquals(1, TuningCatalog.violinTunings.size)
        assertEquals(1, TuningCatalog.mandolinTunings.size)
        assertTrue(TuningCatalog.chromaticTuning.isChromatic)

        // Verify ukulele reentrant High-G ordering is preserved (G4 C4 E4 A4, NOT sorted by pitch)
        val ukeHighG = TuningCatalog.findBuiltInById("ukulele_standard_high_g")!!
        assertEquals(listOf("G4", "C4", "E4", "A4"), ukeHighG.strings.map { it.label() })

        // Verify mandolin represents paired courses
        val mandolin = TuningCatalog.findBuiltInById("mandolin_standard")!!
        assertEquals(listOf("G3", "D4", "A4", "E5"), mandolin.strings.map { it.label() })
        assertTrue(mandolin.strings.all { it.courseSize == 2 })

        // Verify unique IDs across entire catalog
        val ids = TuningCatalog.builtInTunings.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `custom tuning validator catches invalid input and flags high-tension risks`() {
        val emptyName = CustomTuningValidator.validate("  ", InstrumentType.ACOUSTIC_GUITAR, listOf(40, 45, 50))
        assertTrue(emptyName is CustomTuningValidationResult.Invalid)

        val tooManyStrings = CustomTuningValidator.validate(
            "Nine String",
            InstrumentType.ELECTRIC_GUITAR,
            listOf(35, 40, 45, 50, 55, 59, 64, 69, 74),
        )
        assertTrue(tooManyStrings is CustomTuningValidationResult.Invalid)

        val outOfRange = CustomTuningValidator.validate(
            "Ultrasonic",
            InstrumentType.ACOUSTIC_GUITAR,
            listOf(40, 108),
        )
        assertTrue(outOfRange is CustomTuningValidationResult.Invalid)

        val normalValid = CustomTuningValidator.validate(
            "Open C",
            InstrumentType.ACOUSTIC_GUITAR,
            listOf(36, 43, 48, 55, 60, 64),
        )
        assertTrue(normalValid is CustomTuningValidationResult.Valid)
        assertFalse((normalValid as CustomTuningValidationResult.Valid).hasTensionWarning)

        val highTension = CustomTuningValidator.validate(
            "High Nashville",
            InstrumentType.ACOUSTIC_GUITAR,
            listOf(52, 57, 62, 67, 71, 76),
        )
        assertTrue(highTension is CustomTuningValidationResult.Valid)
        assertTrue((highTension as CustomTuningValidationResult.Valid).hasTensionWarning)
    }

    @Test
    fun `custom tuning codec round-trips custom tunings losslessly`() {
        val original = listOf(
            TuningDefinition(
                id = "custom_1",
                instrumentType = InstrumentType.ELECTRIC_GUITAR,
                name = "FACGCE Midwest",
                strings = listOf(41, 45, 48, 55, 60, 64).mapIndexed { i, m -> StringNote(i, m) },
                headstockLayout = HeadstockLayout.SIX_IN_LINE,
                description = "Midwest emo open tuning",
                isCustom = true,
            ),
        )
        val encoded = CustomTuningCodec.encodeList(original)
        val decoded = CustomTuningCodec.decodeList(encoded)
        assertEquals(original, decoded)
    }
}
