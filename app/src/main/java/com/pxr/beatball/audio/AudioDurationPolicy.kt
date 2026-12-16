package com.pxr.beatball.audio

/** Explicit limits of the current in-memory pipeline. Never silently truncate
 * an imported source to a smaller analysis/export budget. Long streaming
 * support must be implemented before increasing these bounds. */
object AudioDurationPolicy {
    const val MEDIA_SECONDS = 300
    const val PIANO_SECONDS = MEDIA_SECONDS
    const val DEMUCS_CHUNK_SECONDS = 30

    const val MAX_PCM_BYTES = 128L * 1024 * 1024

    fun sampleCapacity(rate:Int, seconds:Double, channels:Int):Int {
        require(rate>0 && seconds.isFinite() && seconds>0 && seconds<=MEDIA_SECONDS && channels in 1..2)
        val n=kotlin.math.ceil(rate*seconds).toLong()*channels
        require(n*4<=MAX_PCM_BYTES) { "PCM exceeds the memory budget; use a lower sample rate or shorter selection" }
        return n.toInt()
    }

    fun requireMediaDuration(seconds: Double) {
        require(seconds.isFinite() && seconds > 0.0 && seconds <= MEDIA_SECONDS) {
            "Audio exceeds the supported $MEDIA_SECONDS-second in-memory limit"
        }
    }
}
