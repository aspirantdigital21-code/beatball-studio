package com.pxr.beatball.render3d

import kotlin.math.*

/** Authored fallback motion: preserve contacts, minimize unnecessary upward speed.
 * This is not a physical simulation when the musical interval cannot support fixed gravity.
 */
internal object WallBounceTiming {
    fun progress(time:Double,start:Double,end:Double):Float {
        val span=end-start
        if(!time.isFinite() || !span.isFinite() || span<=0.0) return if(time.isFinite() && time>=end) 1f else 0f
        return ((time-start)/span).coerceIn(0.0,1.0).toFloat()
    }

    fun preferredHeight(from:PadContact.Point,to:PadContact.Point,dt:Double,
                        source:PadContact.Pad?,target:PadContact.Pad?):Float {
        val dx=to.x-from.x
        val dy=to.y-from.y
        val t=(if(dt.isFinite()) dt.toFloat() else .001f).coerceAtLeast(.001f)
        // Derivatives of the parabola at u=0 and 1 are (dx,dy +/- 4h).
        // Require a small positive outgoing and negative incoming normal velocity.
        val snx=source?.nx ?: 0f;val sny=(source?.ny ?: 1f).coerceAtLeast(.15f)
        val tnx=target?.nx ?: 0f;val tny=(target?.ny ?: 1f).coerceAtLeast(.15f)
        val margin=.35f*t
        val depart=(margin-dx*snx-dy*sny)/(4f*sny)
        val arrive=(margin+dx*tnx+dy*tny)/(4f*tny)
        val minimum=max(0f,max(depart,arrive))+.005f
        val gravity=RealisticMotion.GRAVITY*t*t/8f
        // Do not impose a large nominal-gravity apex over long, authored intervals.
        return max(minimum,min(gravity,WallMechanics.normalHeight(dy,dt)))
    }
    fun peakSpeed(f:PadContact.Flight,dt:Double):Float {
        if(!dt.isFinite() || dt<=0.0) return 0f
        var peak=0f
        var last=f.at(0f)
        val factor=(32.0/dt).toFloat()
        for(i in 1..32) {
            val next=f.at(i/32f)
            peak=max(peak,sqrt((next.x-last.x).pow(2)+(next.y-last.y).pow(2)+(next.z-last.z).pow(2))*factor)
            last=next
        }
        return peak
    }
}
