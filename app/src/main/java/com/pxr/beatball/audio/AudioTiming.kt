package com.pxr.beatball.audio

import kotlin.math.roundToLong

/** Convert absolute decoded PTS to frames without concatenation drift. */
internal object AudioTiming {
    fun frameIndex(ptsUs: Long, originUs: Long, rate: Int): Int {
        require(rate > 0)
        return ((ptsUs - originUs).toDouble() * rate / 1_000_000.0)
            .roundToLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
    }

    fun framesToUs(frames:Long, rate:Int):Long {
        require(rate>0 && frames>=0)
        return frames*1_000_000L/rate
    }

    fun audibleOrigin(firstPtsUs:Long, delayFrames:Int, rate:Int):Long =
        firstPtsUs+framesToUs(delayFrames.coerceAtLeast(0).toLong(),rate)

    fun normalizedPts(ptsUs: Long, originUs: Long): Long = ptsUs - originUs

    fun sceneTime(time: Double, duration: Double): Double =
        if (duration.isFinite() && duration > 0.0) time.coerceIn(0.0, duration) else time
}
