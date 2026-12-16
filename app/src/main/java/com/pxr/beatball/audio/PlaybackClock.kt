package com.pxr.beatball.audio

import kotlin.math.abs

/**
 * Media-time interpolation between platform clock readings.
 * Only a fresh play/seek epoch may move backwards. Small platform timestamp
 * corrections slew toward the audio clock instead of producing visual judder.
 * No accumulated frame-count time; the audio clock remains authoritative.
 */
internal class PlaybackClock {
    private var lastNs: Long?=null
    private var position=0.0
    private var anchored=false

    fun reset(){lastNs=null;position=0.0;anchored=false}

    fun sample(nowNs:Long, observed:Double, duration:Double, authoritative:Boolean=false):Double {
        val target=if(observed.isFinite()) observed.coerceIn(0.0,duration) else position.coerceIn(0.0,duration)
        val previous=lastNs
        if(previous==null || nowNs<previous || (authoritative && !anchored)) {
            anchored=authoritative
            position=target;lastNs=nowNs;return position
        }
        val dt=(nowNs-previous)/1e9
        lastNs=nowNs
        val predicted=(position+dt).coerceAtMost(duration)
        val error=target-predicted
        // After a long scheduling pause, use a fresh forward audio anchor.
        // Do not turn a small negative correction into backwards marble motion.
        val next=if(dt>.25 || abs(error)>.25) target
            else predicted+(error*.06).coerceIn(-dt*.05,dt*.05)
        position=next.coerceIn(position.coerceAtMost(duration),duration)
        return position
    }
}
