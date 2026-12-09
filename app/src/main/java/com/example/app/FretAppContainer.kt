package com.example.app

import android.content.Context
import com.example.core.audio.AudioCaptureEngine
import com.example.core.audio.MetronomeEngine
import com.example.core.audio.ReferenceToneGenerator
import com.example.core.dsp.YinPitchDetector
import com.example.core.preferences.SettingsRepository
import com.example.data.tunings.TuningRepository

class FretAppContainer(context: Context) {
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val tuningRepository: TuningRepository = TuningRepository(settingsRepository)
    val audioCaptureEngine: AudioCaptureEngine = AudioCaptureEngine()
    val pitchDetector: YinPitchDetector = YinPitchDetector()
    val referenceToneGenerator: ReferenceToneGenerator = ReferenceToneGenerator()
    val metronomeEngine: MetronomeEngine = MetronomeEngine()

    fun release() {
        referenceToneGenerator.release()
        metronomeEngine.release()
    }
}
