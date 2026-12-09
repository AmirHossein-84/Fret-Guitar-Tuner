package com.example.core.dsp

data class PitchDetectionResult(
    val frequencyHz: Double?,
    val confidence: Double,
    val rmsLevel: Double,
    val isVoiced: Boolean,
) {
    companion object {
        fun silence(rmsLevel: Double = 0.0) = PitchDetectionResult(
            frequencyHz = null,
            confidence = 0.0,
            rmsLevel = rmsLevel,
            isVoiced = false,
        )
    }
}

interface PitchDetector {
    fun detect(
        samples: FloatArray,
        sampleRate: Int,
        minFreqHz: Double = 25.0,
        maxFreqHz: Double = 2000.0,
    ): PitchDetectionResult
}
