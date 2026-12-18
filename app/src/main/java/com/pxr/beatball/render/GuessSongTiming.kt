package com.pxr.beatball.render

import kotlin.math.ceil
import kotlin.math.min

/** Presentation time is independent of the physics/music sync offset. */
internal object GuessSongTiming {
    data class State(val revealed: Boolean, val secondsLeft: Int, val progress: Float, val revealAge: Double)
    fun at(time: Double, duration: Double): State {
        val d = if (duration.isFinite() && duration > 0.0) duration else 12.0
        val t = if (time.isFinite()) time.coerceIn(0.0, d) else 0.0
        val reveal = min(9.0, d * 0.75)
        return State(t >= reveal, ceil((reveal - t).coerceAtLeast(0.0)).toInt(),
            (t / reveal).coerceIn(0.0, 1.0).toFloat(), (t - reveal).coerceAtLeast(0.0))
    }
}
