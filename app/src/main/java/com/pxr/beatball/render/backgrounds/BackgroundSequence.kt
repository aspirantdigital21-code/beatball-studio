package com.pxr.beatball.render.backgrounds

import com.pxr.beatball.theme.BackgroundId
import kotlin.math.floor

/** Pure beat-indexed selection; no timer, mutable transition or random frame state. */
object BackgroundSequence {
    const val SECTION_BEATS = 16
    fun section(beat: Int): Int = if (beat < 0) 0 else beat / SECTION_BEATS
    fun index(section: Int, count: Int): Int = Math.floorMod(section, count)
    fun transition(beat: Int, time: Double, beatTime: Double): Float {
        if (beat <= 0 || beat % SECTION_BEATS != 0) return 1f
        val u = ((time - beatTime) / .28).coerceIn(0.0,1.0)
        return (u*u*(3-2*u)).toFloat()
    }
    fun order(preferred: BackgroundId): List<BackgroundId> =
        listOf(preferred) + BackgroundId.values().filter { it != preferred }
}
