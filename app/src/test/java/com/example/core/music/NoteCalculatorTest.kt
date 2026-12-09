package com.example.core.music

import com.example.core.model.AccidentalPreference
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteCalculatorTest {

    @Test
    fun `standard guitar frequencies at A4 440Hz match exact equal temperament`() {
        val expected = mapOf(
            "E2" to 82.4069,
            "A2" to 110.0000,
            "D3" to 146.8324,
            "G3" to 195.9977,
            "B3" to 246.9417,
            "E4" to 329.6276,
        )

        expected.forEach { (note, expectedHz) ->
            val midi = NoteCalculator.parseNoteToMidi(note)
            val actualHz = NoteCalculator.midiToFrequency(midi, 440.0)
            assertEquals("Frequency mismatch for $note", expectedHz, actualHz, 0.001)
            assertEquals("MIDI round-trip mismatch for $note", midi, NoteCalculator.frequencyToNearestMidi(actualHz, 440.0))
        }
    }

    @Test
    fun `MIDI note conversion and octave labels work across bass to high registers`() {
        assertEquals(69, NoteCalculator.parseNoteToMidi("A4"))
        assertEquals(40, NoteCalculator.parseNoteToMidi("E2"))
        assertEquals(23, NoteCalculator.parseNoteToMidi("B0"))
        assertEquals(28, NoteCalculator.parseNoteToMidi("E1"))
        assertEquals(76, NoteCalculator.parseNoteToMidi("E5"))

        assertEquals(0, NoteCalculator.octaveForMidi(23))
        assertEquals(2, NoteCalculator.octaveForMidi(40))
        assertEquals(4, NoteCalculator.octaveForMidi(69))

        assertEquals("F#", NoteCalculator.noteNameForMidi(42, AccidentalPreference.SHARPS))
        assertEquals("Gb", NoteCalculator.noteNameForMidi(42, AccidentalPreference.FLATS))
        assertEquals("Eb", NoteCalculator.noteNameForMidi(39, AccidentalPreference.FLATS))
        assertEquals("D#", NoteCalculator.noteNameForMidi(39, AccidentalPreference.SHARPS))
    }

    @Test
    fun `A4 reference calibration scales all note frequencies proportionally`() {
        val a4At432 = NoteCalculator.midiToFrequency(69, 432.0)
        assertEquals(432.0, a4At432, 0.0001)

        val e2At432 = NoteCalculator.midiToFrequency(40, 432.0)
        val expectedE2 = 82.4069 * (432.0 / 440.0)
        assertEquals(expectedE2, e2At432, 0.001)

        val a4At442 = NoteCalculator.midiToFrequency(69, 442.0)
        assertEquals(442.0, a4At442, 0.0001)
    }

    @Test
    fun `cents calculation is exact for semitones, octaves, and micro-deviations`() {
        assertEquals(0.0, NoteCalculator.centsBetween(440.0, 440.0), 0.0001)
        assertEquals(1200.0, NoteCalculator.centsBetween(880.0, 440.0), 0.0001)
        assertEquals(-1200.0, NoteCalculator.centsBetween(220.0, 440.0), 0.0001)

        val oneSemitoneUp = 440.0 * Math.pow(2.0, 1.0 / 12.0)
        assertEquals(100.0, NoteCalculator.centsBetween(oneSemitoneUp, 440.0), 0.0001)

        val flat20Cents = 110.0 * Math.pow(2.0, -20.0 / 1200.0)
        assertEquals(-20.0, NoteCalculator.centsBetween(flat20Cents, 110.0), 0.0001)
    }
}
