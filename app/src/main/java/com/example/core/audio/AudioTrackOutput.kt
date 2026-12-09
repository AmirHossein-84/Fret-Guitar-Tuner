package com.example.core.audio

import android.media.AudioTrack
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun AudioTrack.writePcm(samples: ShortArray, size: Int) {
    var offset = 0
    while (offset < size) {
        currentCoroutineContext().ensureActive()
        val written = write(samples, offset, size - offset, AudioTrack.WRITE_BLOCKING)
        check(written > 0) { "AudioTrack PCM write failed ($written)" }
        offset += written
    }
}

internal fun AudioTrack.releaseOutput() {
    runCatching { pause() }
    runCatching { flush() }
    runCatching { release() }
}
