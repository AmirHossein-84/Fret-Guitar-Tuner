package com.example.core.dsp

import com.example.core.audio.TapTempoTracker
import com.example.core.model.AccidentalPreference
import com.example.core.model.TuningDirection
import com.example.core.music.StringMatcher
import com.example.data.tunings.TuningCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StringMatcherAndStabilizerTest {

    private val standardGuitar = TuningCatalog.acousticGuitarTunings.first()

    @Test
    fun `string matcher distinguishes low E2 from high E4 cleanly`() {
        val matcher = StringMatcher()
        val lowE = matcher.match(82.41, standardGuitar, 440.0, autoMode = true, manualSelectedIndex = null)
        assertEquals(0, lowE.matchedString?.index)
        assertEquals(40, lowE.targetMidiNote)

        matcher.reset()
        val highE = matcher.match(329.63, standardGuitar, 440.0, autoMode = true, manualSelectedIndex = null)
        assertEquals(5, highE.matchedString?.index)
        assertEquals(64, highE.targetMidiNote)
    }

    @Test
    fun `manual mode preserves locked string and flags wrong string out of range`() {
        val matcher = StringMatcher()
        // Target locked to A2 (index 1, 110 Hz), but user plays E4 (329.63 Hz)
        val res = matcher.match(329.63, standardGuitar, 440.0, autoMode = false, manualSelectedIndex = 1)
        assertEquals(1, res.matchedString?.index)
        assertTrue("Expected out-of-range flag when playing wrong string", res.isOutOfRange)
        assertTrue("Expected positive cents deviation", res.centsDeviation > 1500.0)
    }

    @Test
    fun `pitch stabilizer locks in tune only after sustained stability and resets when drifted`() {
        val stabilizer = PitchStabilizer(requiredInTuneHoldMs = 300L)
        val e2 = PitchDetectionResult(frequencyHz = 82.41, confidence = 0.96, rmsLevel = 0.2, isVoiced = true)

        // First frame at t=1000: within tolerance but not yet held for 300ms
        val f1 = stabilizer.process(
            detection = e2,
            tuning = standardGuitar,
            referenceA4Hz = 440.0,
            toleranceCents = 3.0,
            accidentalPreference = AccidentalPreference.SHARPS,
            autoMode = true,
            manualSelectedIndex = null,
            timestampMs = 1000L,
        )
        assertEquals(TuningDirection.IN_TUNE, f1.direction)
        assertNull("Should not trigger completion on very first frame", f1.newlyCompletedStringIndex)
        assertTrue(f1.tunedStringIndices.isEmpty())

        // After sustained 350ms hold -> triggers completion once
        val f2 = stabilizer.process(
            detection = e2,
            tuning = standardGuitar,
            referenceA4Hz = 440.0,
            toleranceCents = 3.0,
            accidentalPreference = AccidentalPreference.SHARPS,
            autoMode = true,
            manualSelectedIndex = null,
            timestampMs = 1350L,
        )
        assertEquals(0, f2.newlyCompletedStringIndex)
        assertTrue(f2.tunedStringIndices.contains(0))

        // Subsequent frame while still ringing does NOT re-trigger feedback
        val f3 = stabilizer.process(
            detection = e2,
            tuning = standardGuitar,
            referenceA4Hz = 440.0,
            toleranceCents = 3.0,
            accidentalPreference = AccidentalPreference.SHARPS,
            autoMode = true,
            manualSelectedIndex = null,
            timestampMs = 1500L,
        )
        assertNull("Should not repeatedly trigger while string continues ringing", f3.newlyCompletedStringIndex)
        assertTrue(f3.tunedStringIndices.contains(0))

        // If string is plucked significantly flat (-35c) for consecutive frames, tuned state clears
        val flatE2 = PitchDetectionResult(frequencyHz = 80.75, confidence = 0.95, rmsLevel = 0.2, isVoiced = true)
        var lastFrame = f3
        for (step in 1..8) {
            lastFrame = stabilizer.process(
                detection = flatE2,
                tuning = standardGuitar,
                referenceA4Hz = 440.0,
                toleranceCents = 3.0,
                accidentalPreference = AccidentalPreference.SHARPS,
                autoMode = true,
                manualSelectedIndex = null,
                timestampMs = 2000L + step * 40L,
            )
        }
        assertEquals(TuningDirection.TUNE_UP, lastFrame.direction)
        assertFalse("Significantly detuned string should lose tuned checkmark", lastFrame.tunedStringIndices.contains(0))
    }

    @Test
    fun `tap tempo tracker calculates accurate BPM and resets on long pause`() {
        val tracker = TapTempoTracker()
        assertNull(tracker.recordTap(1000L))
        assertEquals(120, tracker.recordTap(1500L)) // 500ms = 120 BPM
        assertEquals(120, tracker.recordTap(2000L))

        // Pause > 3s resets history
        assertNull(tracker.recordTap(6000L))
        val bpm = tracker.recordTap(6600L) // 600ms = 100 BPM
        assertNotNull(bpm)
        assertEquals(100, bpm)
    }
    @Test
    fun `tap tempo supports 20 BPM and discards a duplicate timestamp`() {
        val tracker = TapTempoTracker()
        assertNull(tracker.recordTap(1000L))
        assertEquals(20, tracker.recordTap(4000L))
        assertNull(tracker.recordTap(4000L))
        assertEquals(120, tracker.recordTap(4500L))
    }
}
