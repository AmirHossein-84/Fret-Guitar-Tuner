package com.example.core.dsp

import com.example.core.music.NoteCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class YinPitchDetectorTest {

    private val detector = YinPitchDetector()

    private fun generateSine(
        freqHz: Double,
        sampleRate: Int = 44_100,
        size: Int = 4096,
        amplitude: Double = 0.5,
        dcOffset: Double = 0.0,
    ): FloatArray {
        val out = FloatArray(size)
        val omega = 2.0 * PI * freqHz / sampleRate
        for (i in 0 until size) {
            out[i] = (dcOffset + amplitude * sin(omega * i)).toFloat()
        }
        return out
    }

    private fun generateGuitarHarmonic(
        freqHz: Double,
        sampleRate: Int = 44_100,
        size: Int = 4096,
        harmonics: DoubleArray = doubleArrayOf(1.0, 0.7, 0.45, 0.25, 0.12),
    ): FloatArray {
        val out = FloatArray(size)
        val omega = 2.0 * PI * freqHz / sampleRate
        val norm = harmonics.sum()
        for (i in 0 until size) {
            var v = 0.0
            for (h in harmonics.indices) {
                v += harmonics[h] * sin(omega * (h + 1) * i + h * 0.35)
            }
            out[i] = (0.55 * v / norm).toFloat()
        }
        return out
    }

    @Test
    fun `detects the full custom tuning range at calibration extremes`() {
        val targets = listOf(
            NoteCalculator.MIN_SUPPORTED_MIDI to NoteCalculator.MIN_A4_HZ,
            NoteCalculator.MAX_SUPPORTED_MIDI to NoteCalculator.MAX_A4_HZ,
        )
        for (sampleRate in listOf(44_100, 48_000)) {
            for ((midi, reference) in targets) {
                val referenceHz = reference.toDouble()
                val target = NoteCalculator.midiToFrequency(midi, referenceHz)
                val range = NoteCalculator.detectionRange(referenceHz)
                val frame = FloatArray(4096) { index ->
                    (0.6 * kotlin.math.sin(2.0 * kotlin.math.PI * target * index / sampleRate)).toFloat()
                }
                val detected = YinPitchDetector().detect(frame, sampleRate, range.start, range.endInclusive)
                val frequency = checkNotNull(detected.frequencyHz) { "Could not detect $target Hz at $sampleRate Hz" }
                assertTrue(kotlin.math.abs(NoteCalculator.centsBetween(frequency, target)) < 3.0)
            }
        }
    }

    @Test
    fun `detects all six standard guitar pure sine waves accurately at 44100 Hz and 48000 Hz`() {
        val targets = listOf(82.4069, 110.0000, 146.8324, 195.9977, 246.9417, 329.6276)
        for (sr in intArrayOf(44_100, 48_000)) {
            for (targetHz in targets) {
                val samples = generateSine(targetHz, sampleRate = sr, dcOffset = 0.08)
                val result = detector.detect(samples, sampleRate = sr, minFreqHz = 25.0, maxFreqHz = 2000.0)
                assertTrue("Expected voiced for $targetHz Hz at $sr", result.isVoiced)
                assertNotNull(result.frequencyHz)
                val centsErr = abs(NoteCalculator.centsBetween(result.frequencyHz!!, targetHz))
                assertTrue("Cents error too high ($centsErr c) for $targetHz Hz at $sr", centsErr < 1.5)
                assertTrue("Expected high confidence for pure sine", result.confidence > 0.95)
            }
        }
    }

    @Test
    fun `detects guitar-like rich harmonic signals accurately`() {
        val targets = listOf(82.4069, 110.0, 146.8324, 195.9977, 246.9417, 329.6276)
        for (targetHz in targets) {
            val samples = generateGuitarHarmonic(targetHz, sampleRate = 44_100)
            val result = detector.detect(samples, sampleRate = 44_100)
            assertTrue("Expected voiced for harmonic $targetHz Hz", result.isVoiced)
            val centsErr = abs(NoteCalculator.centsBetween(result.frequencyHz!!, targetHz))
            assertTrue("Harmonic cents error $centsErr c too high for $targetHz Hz", centsErr < 2.0)
        }
    }

    @Test
    fun `detects low bass frequencies including E1 and 5-string B0`() {
        val e1 = 41.2034
        val b0 = 30.8677

        val resE1 = detector.detect(generateGuitarHarmonic(e1, sampleRate = 44_100, size = 4096), 44_100, minFreqHz = 25.0)
        assertTrue("Expected voiced E1", resE1.isVoiced)
        assertTrue(abs(NoteCalculator.centsBetween(resE1.frequencyHz!!, e1)) < 2.5)

        val resB0 = detector.detect(generateGuitarHarmonic(b0, sampleRate = 44_100, size = 4096), 44_100, minFreqHz = 25.0)
        assertTrue("Expected voiced B0", resB0.isVoiced)
        assertTrue(abs(NoteCalculator.centsBetween(resB0.frequencyHz!!, b0)) < 3.0)
    }

    @Test
    fun `detects detuned notes with accurate signed cents deviation`() {
        val targetA2 = 110.0
        val detunedFlat = targetA2 * Math.pow(2.0, -24.0 / 1200.0)
        val resFlat = detector.detect(generateGuitarHarmonic(detunedFlat), 44_100)
        assertTrue(resFlat.isVoiced)
        val measuredFlatCents = NoteCalculator.centsBetween(resFlat.frequencyHz!!, targetA2)
        assertEquals(-24.0, measuredFlatCents, 1.5)

        val targetG3 = 195.9977
        val detunedSharp = targetG3 * Math.pow(2.0, 17.5 / 1200.0)
        val resSharp = detector.detect(generateGuitarHarmonic(detunedSharp), 44_100)
        assertTrue(resSharp.isVoiced)
        val measuredSharpCents = NoteCalculator.centsBetween(resSharp.frequencyHz!!, targetG3)
        assertEquals(17.5, measuredSharpCents, 1.5)
    }

    @Test
    fun `strong second harmonic still locks to true fundamental without octave-up error`() {
        val e2 = 82.4069
        // Fundamental is weaker (0.45) than 2nd harmonic (1.0)
        val samples = generateGuitarHarmonic(
            freqHz = e2,
            sampleRate = 44_100,
            harmonics = doubleArrayOf(0.45, 1.0, 0.45, 0.2),
        )
        val result = detector.detect(samples, sampleRate = 44_100, minFreqHz = 25.0)
        assertTrue("Expected voiced with strong 2nd harmonic", result.isVoiced)
        val centsErr = abs(NoteCalculator.centsBetween(result.frequencyHz!!, e2))
        assertTrue("Octave error detected! Got ${result.frequencyHz} Hz instead of $e2 Hz", centsErr < 3.0)
    }

    @Test
    fun `silence and broadband white noise are rejected as unvoiced`() {
        val silence = FloatArray(4096)
        val resSilence = detector.detect(silence, 44_100)
        assertFalse(resSilence.isVoiced)
        assertNull(resSilence.frequencyHz)

        val rng = Random(42)
        val noise = FloatArray(4096) { ((rng.nextDouble() * 2.0 - 1.0) * 0.12).toFloat() }
        val resNoise = detector.detect(noise, 44_100)
        assertFalse("Broadband noise should not be reported as pitched", resNoise.isVoiced)
        assertNull(resNoise.frequencyHz)
    }
}
