package com.example.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import com.example.core.model.TimeSignature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

data class MetronomeBeatEvent(
    val beatIndex: Int, // 0-based beat in current bar
    val isAccent: Boolean,
    val tickCount: Long,
)

/**
 * Sample-accurate native Android metronome engine.
 * Synthesizes crisp studio woodblock clicks directly into a continuous AudioTrack PCM stream,
 * keeping beat timing anchored to the hardware audio clock rather than UI frame ticks.
 */
class MetronomeEngine {
    private val outputLock = Mutex()
    private val sampleRate = 44_100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var playbackJob: Job? = null

    @Volatile private var bpm: Int = 120
    @Volatile private var timeSignature: TimeSignature = TimeSignature.FOUR_FOUR
    @Volatile private var accentFirstBeat: Boolean = true
    @Volatile private var volume: Float = 0.8f

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentBeat = MutableStateFlow(-1)
    val currentBeat: StateFlow<Int> = _currentBeat.asStateFlow()

    private val _beatEvents = MutableSharedFlow<MetronomeBeatEvent>(extraBufferCapacity = 8)
    val beatEvents: SharedFlow<MetronomeBeatEvent> = _beatEvents.asSharedFlow()

    private val accentClickPcm: FloatArray = synthesizeClick(baseFreqHz = 1680.0, secondaryHz = 2520.0, durationMs = 26)
    private val normalClickPcm: FloatArray = synthesizeClick(baseFreqHz = 1080.0, secondaryHz = 1620.0, durationMs = 22)

    fun configure(
        bpm: Int = this.bpm,
        timeSignature: TimeSignature = this.timeSignature,
        accentFirstBeat: Boolean = this.accentFirstBeat,
        volume: Float = this.volume,
    ) {
        this.bpm = bpm.coerceIn(20, 300)
        this.timeSignature = timeSignature
        this.accentFirstBeat = accentFirstBeat
        this.volume = volume.coerceIn(0f, 1f)
    }

    @Synchronized
    fun start() {
        if (_isPlaying.value) return
        _isPlaying.value = true
        _currentBeat.value = 0

        playbackJob = scope.launch(start = CoroutineStart.LAZY) {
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
                        .setBufferSizeInBytes(minBuf * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    track.play()

                    val chunkFrames = 512
                    val pcmChunk = ShortArray(chunkFrames)

                    var beatIndex = 0
                    var tickCount = 0L
                    var samplesUntilNextBeat = 0.0
                    var activeClick: FloatArray? = null
                    var activeClickPos = 0

                    while (isActive && _isPlaying.value) {
                        val curBpm = bpm.coerceIn(20, 300)
                        val curBeatsPerBar = timeSignature.beatsPerBar
                        val curAccent = accentFirstBeat
                        val curVol = volume.toDouble()
                        val samplesPerBeat = sampleRate.toDouble() * 60.0 / curBpm.toDouble()

                        for (i in 0 until chunkFrames) {
                            if (samplesUntilNextBeat <= 0.0) {
                                beatIndex %= curBeatsPerBar
                                val isAccent = curAccent && beatIndex == 0
                                activeClick = if (isAccent) accentClickPcm else normalClickPcm
                                activeClickPos = 0

                                _currentBeat.value = beatIndex
                                _beatEvents.tryEmit(
                                    MetronomeBeatEvent(
                                        beatIndex = beatIndex,
                                        isAccent = isAccent,
                                        tickCount = tickCount++,
                                    ),
                                )

                                beatIndex = (beatIndex + 1) % curBeatsPerBar
                                samplesUntilNextBeat += samplesPerBeat
                            }

                            val sample = if (activeClick != null && activeClickPos < activeClick!!.size) {
                                activeClick!![activeClickPos++] * curVol
                            } else {
                                0.0
                            }
                            pcmChunk[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                            samplesUntilNextBeat -= 1.0
                        }

                        track.writePcm(pcmChunk, chunkFrames)
                    }
                } finally {
                    track?.releaseOutput()
                    outputLock.unlock()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("FretMetronome", "Metronome output failed", error)
            } finally {
                synchronized(this@MetronomeEngine) {
                    if (playbackJob === session) {
                        playbackJob = null
                        _isPlaying.value = false
                        _currentBeat.value = -1
                    }
                }
            }
        }
        playbackJob?.start()
    }

    @Synchronized
    fun stop() {
        _isPlaying.value = false
        playbackJob?.cancel()
        _currentBeat.value = -1
    }

    fun release() {
        stop()
    }

    private fun synthesizeClick(
        baseFreqHz: Double,
        secondaryHz: Double,
        durationMs: Int,
    ): FloatArray {
        val total = (sampleRate * durationMs / 1000.0).roundToInt().coerceAtLeast(64)
        val out = FloatArray(total)
        val attackSamples = (sampleRate * 0.0012).toInt().coerceAtLeast(8)
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val env = if (i < attackSamples) {
                i.toDouble() / attackSamples
            } else {
                exp(-145.0 * t)
            }
            val wave = 0.72 * sin(2.0 * PI * baseFreqHz * t) + 0.28 * sin(2.0 * PI * secondaryHz * t)
            out[i] = (wave * env * 0.92).toFloat()
        }
        return out
    }
}

/**
 * Pure Kotlin tap tempo tracker calculating average BPM across recent taps.
 */
class TapTempoTracker(
    private val maxTapGapMs: Long = 3000L,
    private val windowSize: Int = 6,
) {
    private val tapTimestamps = ArrayDeque<Long>(windowSize + 1)

    fun recordTap(nowMs: Long): Int? {
        val last = tapTimestamps.lastOrNull()
        if (last != null && (nowMs <= last || nowMs - last > maxTapGapMs)) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(nowMs)
        while (tapTimestamps.size > windowSize) {
            tapTimestamps.removeFirst()
        }
        if (tapTimestamps.size < 2) return null

        var totalDelta = 0L
        for (i in 1 until tapTimestamps.size) {
            totalDelta += (tapTimestamps[i] - tapTimestamps[i - 1])
        }
        val avgDeltaMs = totalDelta.toDouble() / (tapTimestamps.size - 1)
        if (avgDeltaMs <= 0.0) return null
        return (60_000.0 / avgDeltaMs).roundToInt().coerceIn(20, 300)
    }

    fun reset() {
        tapTimestamps.clear()
    }
}
