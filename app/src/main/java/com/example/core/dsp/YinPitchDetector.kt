package com.example.core.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-precision YIN pitch detector accelerated via exact FFT cross-correlation.
 *
 * Pipeline:
 * 1. DC offset removal
 * 2. RMS signal energy & noise gate
 * 3. Exact YIN difference function d(tau) = E_0 + E_tau - 2 * R(tau) using radix-2 FFT
 * 4. Cumulative Mean Normalized Difference Function (CMNDF)
 * 5. Absolute threshold search + second-harmonic octave-error rejection
 * 6. Parabolic sub-sample interpolation for <0.1 cent precision
 */
class YinPitchDetector(
    private val yinThreshold: Double = 0.15,
    private val maxAcceptedCmndf: Double = 0.28,
    private val noiseGateRms: Double = 0.0045,
) : PitchDetector {

    override fun detect(
        samples: FloatArray,
        sampleRate: Int,
        minFreqHz: Double,
        maxFreqHz: Double,
    ): PitchDetectionResult {
        val n = samples.size
        if (n < 256 || sampleRate <= 0) return PitchDetectionResult.silence()

        // 1. DC offset removal
        var sum = 0.0
        for (i in 0 until n) {
            sum += samples[i]
        }
        val mean = sum / n

        val centered = DoubleArray(n)
        var energySum = 0.0
        for (i in 0 until n) {
            val v = samples[i] - mean
            centered[i] = v
            energySum += v * v
        }

        // 2. RMS calculation & noise gate
        val rms = sqrt(energySum / n)
        if (rms < noiseGateRms) {
            return PitchDetectionResult.silence(rmsLevel = rms)
        }

        val minTau = max(2, floor(sampleRate / maxFreqHz).toInt())
        val requestedMaxTau = floor(sampleRate / minFreqHz).toInt()
        val halfN = n / 2
        val maxTau = min(requestedMaxTau, halfN)
        if (maxTau <= minTau + 2) {
            return PitchDetectionResult.silence(rmsLevel = rms)
        }

        val integrationWindow = n - maxTau
        if (integrationWindow < 128) {
            return PitchDetectionResult.silence(rmsLevel = rms)
        }

        // 3. Exact YIN difference function via FFT cross-correlation
        val diff = computeYinDifferenceFft(centered, integrationWindow, maxTau)

        // 4. Cumulative Mean Normalized Difference Function (CMNDF)
        val cmndf = DoubleArray(maxTau + 1)
        cmndf[0] = 1.0
        var runningSum = 0.0
        for (tau in 1..maxTau) {
            runningSum += diff[tau]
            cmndf[tau] = if (runningSum > 1e-12) {
                diff[tau] * tau / runningSum
            } else {
                1.0
            }
        }

        // 5. Absolute threshold search: locate first valley below yinThreshold
        var tauBest = -1
        var tau = minTau
        while (tau <= maxTau) {
            if (cmndf[tau] < yinThreshold) {
                while (tau + 1 <= maxTau && cmndf[tau + 1] < cmndf[tau]) {
                    tau++
                }
                tauBest = tau
                break
            }
            tau++
        }

        // Fallback to global minimum within search range if nothing crossed yinThreshold
        if (tauBest == -1) {
            var globalMin = Double.MAX_VALUE
            var globalIdx = -1
            for (t in minTau..maxTau) {
                if (cmndf[t] < globalMin) {
                    globalMin = cmndf[t]
                    globalIdx = t
                }
            }
            if (globalIdx == -1 || globalMin > maxAcceptedCmndf) {
                return PitchDetectionResult(
                    frequencyHz = null,
                    confidence = (1.0 - min(1.0, globalMin)).coerceIn(0.0, 1.0),
                    rmsLevel = rms,
                    isVoiced = false,
                )
            }
            tauBest = globalIdx
        }

        // 5b. Strong 2nd/3rd harmonic octave-error mitigation:
        // If tauBest has a non-trivial residual (indicating a strong 2nd harmonic partial)
        // and 2 * tauBest (or 3 * tauBest) has a strictly deeper valley, choose the true fundamental.
        tauBest = refineAgainstHarmonicOctaveError(cmndf, tauBest, maxTau)

        val bestCmndf = cmndf[tauBest]
        if (bestCmndf > maxAcceptedCmndf) {
            return PitchDetectionResult(
                frequencyHz = null,
                confidence = (1.0 - bestCmndf).coerceIn(0.0, 1.0),
                rmsLevel = rms,
                isVoiced = false,
            )
        }

        // 6. Parabolic interpolation on raw difference function d(tau) for unbiased sub-sample precision
        val refinedTau = parabolicInterpolate(diff, tauBest, maxTau)
        val frequencyHz = sampleRate.toDouble() / refinedTau
        if (frequencyHz < minFreqHz * 0.95 || frequencyHz > maxFreqHz * 1.05) {
            return PitchDetectionResult.silence(rmsLevel = rms)
        }

        val confidence = (1.0 - bestCmndf).coerceIn(0.0, 1.0)
        return PitchDetectionResult(
            frequencyHz = frequencyHz,
            confidence = confidence,
            rmsLevel = rms,
            isVoiced = true,
        )
    }

    private fun refineAgainstHarmonicOctaveError(
        cmndf: DoubleArray,
        initialTau: Int,
        maxTau: Int,
    ): Int {
        var bestTau = initialTau
        var bestVal = cmndf[initialTau]

        // Only consider subharmonic multiples when initial valley isn't already near-zero (pure sine)
        if (bestVal > 0.025) {
            for (mult in intArrayOf(2, 3)) {
                val expected = initialTau * mult
                if (expected >= maxTau - 1) continue
                val searchRadius = max(2, (expected * 0.035).toInt())
                val lo = max(initialTau + 2, expected - searchRadius)
                val hi = min(maxTau - 1, expected + searchRadius)
                var localMinIdx = expected
                var localMinVal = cmndf[expected]
                for (t in lo..hi) {
                    if (cmndf[t] < localMinVal) {
                        localMinVal = cmndf[t]
                        localMinIdx = t
                    }
                }
                if (localMinVal < bestVal - 0.03) {
                    bestTau = localMinIdx
                    bestVal = localMinVal
                }
            }
        }
        return bestTau
    }

    private fun parabolicInterpolate(
        values: DoubleArray,
        tau: Int,
        maxTau: Int,
    ): Double {
        if (tau <= 1 || tau >= maxTau) return tau.toDouble()
        val s0 = values[tau - 1]
        val s1 = values[tau]
        val s2 = values[tau + 1]
        val denom = 2.0 * (s0 - 2.0 * s1 + s2)
        if (denom <= 1e-12) return tau.toDouble()
        val delta = (s0 - s2) / denom
        return tau + delta.coerceIn(-0.5, 0.5)
    }

    private fun computeYinDifferenceFft(
        signal: DoubleArray,
        windowSize: Int,
        maxTau: Int,
    ): DoubleArray {
        val n = signal.size
        // Prefix sum of squared samples for O(1) window energy E_tau
        val prefixSq = DoubleArray(n + 1)
        for (i in 0 until n) {
            prefixSq[i + 1] = prefixSq[i] + signal[i] * signal[i]
        }
        val e0 = prefixSq[windowSize]

        // Next power of 2 >= n + windowSize avoids circular wraparound completely
        var fftSize = 1
        while (fftSize < n + windowSize) {
            fftSize = fftSize shl 1
        }

        val aReal = DoubleArray(fftSize)
        val aImag = DoubleArray(fftSize)
        val bReal = DoubleArray(fftSize)
        val bImag = DoubleArray(fftSize)

        for (i in 0 until windowSize) {
            aReal[i] = signal[i]
        }
        for (i in 0 until n) {
            bReal[i] = signal[i]
        }

        fft(aReal, aImag, inverse = false)
        fft(bReal, bImag, inverse = false)

        // C[k] = conj(A[k]) * B[k]
        val cReal = DoubleArray(fftSize)
        val cImag = DoubleArray(fftSize)
        for (k in 0 until fftSize) {
            val ar = aReal[k]
            val ai = aImag[k]
            val br = bReal[k]
            val bi = bImag[k]
            cReal[k] = ar * br + ai * bi
            cImag[k] = ar * bi - ai * br
        }

        fft(cReal, cImag, inverse = true)

        val diff = DoubleArray(maxTau + 1)
        diff[0] = 0.0
        for (tau in 1..maxTau) {
            val eTau = prefixSq[tau + windowSize] - prefixSq[tau]
            val d = e0 + eTau - 2.0 * cReal[tau]
            diff[tau] = if (d > 0.0) d else 0.0
        }
        return diff
    }

    private fun fft(real: DoubleArray, imag: DoubleArray, inverse: Boolean) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        var len = 2
        val sign = if (inverse) 1.0 else -1.0
        while (len <= n) {
            val ang = sign * 2.0 * PI / len
            val wLenReal = cos(ang)
            val wLenImag = sin(ang)
            val halfLen = len shr 1
            var i = 0
            while (i < n) {
                var wReal = 1.0
                var wImag = 0.0
                for (k in 0 until halfLen) {
                    val uReal = real[i + k]
                    val uImag = imag[i + k]
                    val idx2 = i + k + halfLen
                    val vReal = real[idx2] * wReal - imag[idx2] * wImag
                    val vImag = real[idx2] * wImag + imag[idx2] * wReal

                    real[i + k] = uReal + vReal
                    imag[i + k] = uImag + vImag
                    real[idx2] = uReal - vReal
                    imag[idx2] = uImag - vImag

                    val nextWReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextWReal
                }
                i += len
            }
            len = len shl 1
        }

        if (inverse) {
            val invN = 1.0 / n
            for (i in 0 until n) {
                real[i] *= invN
                imag[i] *= invN
            }
        }
    }
}
