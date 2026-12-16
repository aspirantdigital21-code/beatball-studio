package com.pxr.beatball.audio

/** Explicit limits of the current in-memory pipeline. Never silently truncate
 * an imported source to a smaller analysis/export budget. Long streaming
 * support must be implemented before increasing these bounds. */
object AudioDurationPolicy {
    const val MEDIA_SECONDS = 185
    const val PIANO_SECONDS = 90
    const val DEMUCS_CHUNK_SECONDS = 30

    fun requireMediaDuration(seconds: Double) {
        require(seconds.isFinite() && seconds > 0.0 && seconds <= MEDIA_SECONDS) {
            "Audio exceeds the supported $MEDIA_SECONDS-second in-memory limit"
        }
    }
}
