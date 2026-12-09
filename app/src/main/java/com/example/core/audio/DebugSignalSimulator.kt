package com.example.core.audio

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Debug-only synthetic signal generator used strictly when the developer explicitly enables
 * the Debug Signal Simulator in debug builds (e.g. on emulators without microphone hardware).
 * Never invoked automatically or in release builds.
 */
object DebugSignalSimulator {
    enum class SignalMode(val label: String) {
        GUITAR_HARMONIC("Guitar"),
        PURE_SINE("Sine"),
        NO_SIGNAL("Silence"),
        LOW_CONFIDENCE_NOISE("Noise"),
    }

    fun generateFrame(
        frequencyHz: Double,
        centsOffset: Double,
        mode: SignalMode,
        sampleRate: Int = 44_100,
        frameSize: Int = 4096,
        phaseOffsetRad: Double = 0.0,
    ): FloatArray {
        val out = FloatArray(frameSize)
        when (mode) {
            SignalMode.NO_SIGNAL -> return out
            SignalMode.LOW_CONFIDENCE_NOISE -> {
                val rng = Random(System.nanoTime())
                for (i in 0 until frameSize) {
                    out[i] = ((rng.nextDouble() * 2.0 - 1.0) * 0.08).toFloat()
                }
                return out
            }
            SignalMode.PURE_SINE -> {
                val actualFreq = frequencyHz * Math.pow(2.0, centsOffset / 1200.0)
                val omega = 2.0 * PI * actualFreq / sampleRate
                for (i in 0 until frameSize) {
                    out[i] = (0.45 * sin(phaseOffsetRad + omega * i)).toFloat()
                }
                return out
            }
            SignalMode.GUITAR_HARMONIC -> {
                val actualFreq = frequencyHz * Math.pow(2.0, centsOffset / 1200.0)
                val omega = 2.0 * PI * actualFreq / sampleRate
                for (i in 0 until frameSize) {
                    val p = phaseOffsetRad + omega * i
                    val v = 0.42 * sin(p) +
                        0.28 * sin(2.0 * p + 0.3) +
                        0.16 * sin(3.0 * p + 0.8) +
                        0.08 * sin(4.0 * p + 1.1)
                    out[i] = v.toFloat()
                }
                return out
            }
        }
    }
}
