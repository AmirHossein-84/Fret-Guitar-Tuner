package com.example.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import com.example.core.model.ReferenceToneWaveform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates clean, click-free reference tones (pure sine or guitar-like harmonic tone)
 * and short in-tune confirmation chimes using native Android AudioTrack.
 */
class ReferenceToneGenerator {
    private val outputLock = Mutex()
    private val sampleRate = 44_100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var toneJob: Job? = null
    private var chimeJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playingFrequencyHz = MutableStateFlow<Double?>(null)
    val playingFrequencyHz: StateFlow<Double?> = _playingFrequencyHz.asStateFlow()

    @Volatile
    private var currentVolume: Float = 0.72f

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
    }

    @Synchronized
    fun startTone(
        frequencyHz: Double,
        waveform: ReferenceToneWaveform,
        volume: Float = currentVolume,
        maxDurationMs: Long = 6_000L,
    ) {
        toneJob?.cancel()
        chimeJob?.cancel()
        currentVolume = volume.coerceIn(0f, 1f)
        _isPlaying.value = true
        _playingFrequencyHz.value = frequencyHz

        toneJob = scope.launch(start = CoroutineStart.LAZY) {
            val session = currentCoroutineContext().job
            var track: AudioTrack? = null
            try {
                outputLock.lock()
                try {
                    val minBuf = AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    ).coerceAtLeast(2048)

                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(minBuf * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    track.play()

                    val totalSamples = ((maxDurationMs / 1000.0) * sampleRate).toInt()
                    val attackSamples = (0.018 * sampleRate).toInt()
                    val releaseSamples = (0.045 * sampleRate).toInt()
                    val chunkSamples = 1024
                    val buffer = ShortArray(chunkSamples)

                    var sampleIdx = 0
                    val twoPiOverSr = 2.0 * PI / sampleRate

                    while (isActive && sampleIdx < totalSamples) {
                        val count = minOf(chunkSamples, totalSamples - sampleIdx)
                        val vol = currentVolume.toDouble() * 0.72
                        for (i in 0 until count) {
                            val s = sampleIdx + i
                            val tSec = s.toDouble() / sampleRate

                            val env = when {
                                s < attackSamples -> 0.5 * (1.0 - cos(PI * s / attackSamples))
                                s > totalSamples - releaseSamples -> {
                                    val rem = (totalSamples - s).coerceAtLeast(0)
                                    0.5 * (1.0 - cos(PI * rem / releaseSamples))
                                }
                                else -> 1.0
                            }

                            val rawSample = when (waveform) {
                                ReferenceToneWaveform.SINE -> {
                                    sin(twoPiOverSr * frequencyHz * s)
                                }
                                ReferenceToneWaveform.PLUCKED_GUITAR -> {
                                    // Periodic gentle re-pluck every 2.0s with natural string harmonic decay
                                    val cycleTime = tSec % 2.0
                                    val pluckAttack = if (cycleTime < 0.010) cycleTime / 0.010 else 1.0
                                    val h1 = sin(twoPiOverSr * frequencyHz * s) * exp(-0.9 * cycleTime)
                                    val h2 = 0.52 * sin(twoPiOverSr * frequencyHz * 2.0 * s) * exp(-1.6 * cycleTime)
                                    val h3 = 0.28 * sin(twoPiOverSr * frequencyHz * 3.0 * s) * exp(-2.5 * cycleTime)
                                    val h4 = 0.14 * sin(twoPiOverSr * frequencyHz * 4.0 * s) * exp(-3.8 * cycleTime)
                                    val h5 = 0.07 * sin(twoPiOverSr * frequencyHz * 5.0 * s) * exp(-5.0 * cycleTime)
                                    pluckAttack * (h1 + h2 + h3 + h4 + h5) / 1.85
                                }
                            }

                            val scaled = (rawSample * env * vol * 32767.0).toInt().coerceIn(-32767, 32767)
                            buffer[i] = scaled.toShort()
                        }
                        track.writePcm(buffer, count)
                        sampleIdx += count
                    }
                    val output = track
                    withTimeoutOrNull(400L) {
                        while (output.playbackHeadPosition < totalSamples) delay(10L)
                    }
                } finally {
                    track?.releaseOutput()
                    outputLock.unlock()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("FretReferenceTone", "Reference tone output failed", error)
            } finally {
                synchronized(this@ReferenceToneGenerator) {
                    if (toneJob === session) {
                        toneJob = null
                        _isPlaying.value = false
                        _playingFrequencyHz.value = null
                    }
                }
            }
        }
        toneJob?.start()
    }

    @Synchronized
    fun stopTone() {
        toneJob?.cancel()
        chimeJob?.cancel()
        _isPlaying.value = false
        _playingFrequencyHz.value = null
    }

    /**
     * Plays a short, restrained studio confirmation chime (~190 ms) when a string locks in tune.
     */
    @Synchronized
    fun playInTuneChime(volume: Float = currentVolume) {
        if (_isPlaying.value) return
        chimeJob?.cancel()
        chimeJob = scope.launch {
            var track: AudioTrack? = null
            try {
                outputLock.lock()
                try {
                    val durationSec = 0.19
                    val numSamples = (sampleRate * durationSec).toInt()
                    val pcm = ShortArray(numSamples)
                    val f1 = 880.0 // A5
                    val f2 = 1318.51 // E6 (perfect fifth)
                    val vol = volume.coerceIn(0f, 1f) * 0.35

                    for (i in 0 until numSamples) {
                        val t = i.toDouble() / sampleRate
                        val attack = if (t < 0.006) t / 0.006 else 1.0
                        val decay1 = exp(-16.0 * t)
                        val note2Start = 0.045
                        val decay2 = if (t > note2Start) exp(-18.0 * (t - note2Start)) else 0.0
                        val s1 = sin(2.0 * PI * f1 * t) * decay1
                        val s2 = if (t > note2Start) 0.75 * sin(2.0 * PI * f2 * (t - note2Start)) * decay2 else 0.0
                        val fadeOut = if (i > numSamples - 400) (numSamples - i) / 400.0 else 1.0
                        pcm[i] = ((s1 + s2) * attack * fadeOut * vol * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                    }

                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(pcm.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    track.writePcm(pcm, pcm.size)
                    track.play()
                    delay(240L)
                } finally {
                    track?.releaseOutput()
                    outputLock.unlock()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("FretReferenceTone", "Confirmation chime output failed", error)
            }
        }
    }

    fun release() {
        stopTone()
    }
}
