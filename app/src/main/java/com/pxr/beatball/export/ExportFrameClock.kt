package com.pxr.beatball.export

import com.pxr.beatball.audio.AudioTiming
import kotlin.math.ceil

/** Exact rational media timestamps; independent from GPU wall-clock time. */
internal class ExportFrameClock(val duration:Double,val fps:Int,val offset:Double) {
    init{require(duration.isFinite() && duration>0 && fps in 1..240 && offset.isFinite())}
    val count=ceil(duration*fps).toInt().coerceAtLeast(1)
    fun ptsNanos(frame:Int):Long {require(frame in 0 until count);return frame.toLong()*1_000_000_000L/fps}
    fun sceneTime(frame:Int):Double {
        require(frame in 0 until count)
        return AudioTiming.sceneTime(frame.toDouble()/fps+offset,duration)
    }
}

/** Bounded no-progress waits, with a monotonic injectable clock for tests. */
internal class ExportWatchdog(private val timeoutNs:Long,private val clock:()->Long=System::nanoTime){
    init{require(timeoutNs>0)}
    private var last=clock()
    fun progress(){last=clock()}
    fun check(label:String){check(clock()-last<timeoutNs){"$label stalled without progress"}}
}
