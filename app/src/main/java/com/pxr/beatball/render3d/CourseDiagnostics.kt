package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion

/** Counts the actual planned motion, including unresolved best-effort fallback. */
internal object CourseDiagnostics {
    enum class FlightKind { BALLISTIC, CHECKED_FALLBACK, UNCHECKED_FALLBACK, GUIDE }
    data class Report(val beats: Int,val requestedGuides: Int,val retainedGuides: Int,
                      val ballistic: Int,val checkedFallback: Int,val uncheckedFallback: Int,
                      val refinedGuideFallback: Int) {
        val rejectedGuides get()=requestedGuides-retainedGuides
        val intervals get()=ballistic+checkedFallback+uncheckedFallback+retainedGuides
        fun logLine(realistic: Boolean,path: String,seed: Long,elapsedMs: Long): String =
            "mode=${if(realistic) "realistic" else "classic"} path=$path seed=$seed beats=$beats intervals=$intervals " +
            "ballistic=$ballistic checkedFallback=$checkedFallback uncheckedFallback=$uncheckedFallback " +
            "requestedGuides=$requestedGuides retainedGuides=$retainedGuides rejectedGuides=$rejectedGuides " +
            "refinedGuideFallback=$refinedGuideFallback layoutMs=$elapsedMs"
    }
    fun summarize(beats: Int,requested: Int,kinds: List<FlightKind>,refinedFallback: Int): Report =
        Report(beats,requested,kinds.count{it==FlightKind.GUIDE},kinds.count{it==FlightKind.BALLISTIC},
            kinds.count{it==FlightKind.CHECKED_FALLBACK},kinds.count{it==FlightKind.UNCHECKED_FALLBACK},refinedFallback)
    data class Budget(val segments: Int,val pins: Int) {
        fun fits(segmentsLeft: Int,pinsLeft: Int)=segments<=segmentsLeft && pins<=pinsLeft
    }
    /** All-or-nothing guide allocation prevents partially rendered ladder / pipe geometry. */
    fun budget(motion: Motion,rungCount: Int): Budget = when(motion) {
        Motion.CHUTE -> Budget(WallMechanics.SEGMENTS,WallMechanics.SEGMENTS/2)
        Motion.RAIL -> Budget(WallMechanics.SEGMENTS*2,WallMechanics.SEGMENTS/2)
        Motion.LADDER -> Budget(WallMechanics.SEGMENTS*2+rungCount+1,WallMechanics.SEGMENTS/2)
        Motion.BOUNCE -> Budget(0,0)
    }
}
