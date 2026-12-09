package com.example.core.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.max

enum class AudioCaptureError {
    PERMISSION_DENIED,
    INITIALIZATION_FAILED,
    MICROPHONE_BUSY_OR_UNAVAILABLE,
    READ_ERROR,
}

sealed interface AudioCaptureEvent {
    data class Ready(val sampleRate: Int) : AudioCaptureEvent
    data class Frame(val samples: FloatArray, val sampleRate: Int) : AudioCaptureEvent
    data class Error(val error: AudioCaptureError) : AudioCaptureEvent
}

/**
 * Captures real-time mono PCM audio from the Android microphone via AudioRecord.
 * Uses an overlapping sliding analysis window (4096 samples with ~1470–1600 hop)
 * for ~30 meaningful pitch frames per second across 25–2000 Hz.
 */
class AudioCaptureEngine(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val analysisWindowSize: Int = 4096,
    private val hopSize: Int = 1536,
) {
    private val preferredSampleRates = intArrayOf(48_000, 44_100)

    @SuppressLint("MissingPermission")
    fun captureFlow(): Flow<AudioCaptureEvent> = flow {
        var audioRecord: AudioRecord? = null
        var chosenSampleRate = 0

        try {
            val created = createAudioRecord()
            if (created == null) {
                emit(AudioCaptureEvent.Error(AudioCaptureError.MICROPHONE_BUSY_OR_UNAVAILABLE))
                return@flow
            }
            audioRecord = created.first
            chosenSampleRate = created.second

            audioRecord.startRecording()
            if (audioRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                emit(AudioCaptureEvent.Error(AudioCaptureError.MICROPHONE_BUSY_OR_UNAVAILABLE))
                return@flow
            }

            emit(AudioCaptureEvent.Ready(chosenSampleRate))

            val readBuffer = ShortArray(hopSize)
            val ringBuffer = FloatArray(analysisWindowSize)
            var ringWritePos = 0
            var totalSamplesRead = 0
            val scale = 1.0f / 32768.0f

            while (currentCoroutineContext().isActive) {
                val readCount = audioRecord.read(readBuffer, 0, readBuffer.size)
                when {
                    readCount > 0 -> {
                        for (i in 0 until readCount) {
                            ringBuffer[ringWritePos] = readBuffer[i] * scale
                            ringWritePos = (ringWritePos + 1) % analysisWindowSize
                        }
                        totalSamplesRead += readCount

                        if (totalSamplesRead >= analysisWindowSize) {
                            val linearFrame = FloatArray(analysisWindowSize)
                            val firstPart = analysisWindowSize - ringWritePos
                            System.arraycopy(ringBuffer, ringWritePos, linearFrame, 0, firstPart)
                            if (ringWritePos > 0) {
                                System.arraycopy(ringBuffer, 0, linearFrame, firstPart, ringWritePos)
                            }
                            emit(AudioCaptureEvent.Frame(linearFrame, chosenSampleRate))
                        }
                    }
                    readCount == AudioRecord.ERROR_DEAD_OBJECT -> {
                        emit(AudioCaptureEvent.Error(AudioCaptureError.MICROPHONE_BUSY_OR_UNAVAILABLE))
                        break
                    }
                    readCount == AudioRecord.ERROR_INVALID_OPERATION || readCount == AudioRecord.ERROR_BAD_VALUE -> {
                        emit(AudioCaptureEvent.Error(AudioCaptureError.READ_ERROR))
                        break
                    }
                }
            }
        } catch (_: SecurityException) {
            emit(AudioCaptureEvent.Error(AudioCaptureError.PERMISSION_DENIED))
        } catch (_: IllegalStateException) {
            emit(AudioCaptureEvent.Error(AudioCaptureError.INITIALIZATION_FAILED))
        } catch (_: Exception) {
            emit(AudioCaptureEvent.Error(AudioCaptureError.READ_ERROR))
        } finally {
            try {
                if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            } catch (_: Exception) {
                // Ignore stop errors during teardown
            }
            try {
                audioRecord?.release()
            } catch (_: Exception) {
                // Ignore release errors during teardown
            }
        }
    }.flowOn(ioDispatcher)

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(): Pair<AudioRecord, Int>? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.UNPROCESSED,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (rate in preferredSampleRates) {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuf <= 0) continue
            val bufferSizeBytes = max(minBuf * 2, analysisWindowSize * 2)

            for (source in sources) {
                val recorder = try {
                    AudioRecord(
                        source,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSizeBytes,
                    )
                } catch (_: IllegalArgumentException) {
                    null
                }
                if (recorder != null) {
                    if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                        return recorder to rate
                    } else {
                        recorder.release()
                    }
                }
            }
        }
        return null
    }
}
