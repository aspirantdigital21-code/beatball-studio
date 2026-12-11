package com.pxr.beatball.engine

import kotlin.math.*

/** True open circular arcs, continuous spiral, or square spiral on the projected pattern plane. */
internal object PlanarPatterns {
    fun build(count: Int,style: PathStyle,seed: Long): Array<Timeline.Pad> {
        if(count==0) return emptyArray()
        val phase=(seed and 255L)*PI/128
        val mirror=if(seed and 1L==0L) 1.0 else -1.0
        val points=ArrayList<Pair<Double,Double>>(count)
        if(style==PathStyle.SQUARE) {
            // Axis-aligned square spiral: two steps per initial side, increasing after every pair.
            // Mirror preserves right angles; no arbitrary rotation of the projected square.
            var x=0.0;var y=0.0;var heading=0;var leg=2;var used=0;var legs=0
            val step=160.0
            repeat(count) {
                points.add(x*mirror to y/.6)
                when(heading%4) {0->x+=step;1->y+=step;2->x-=step;else->y-=step}
                used++
                if(used==leg) { used=0;heading++;legs++;if(legs%2==0)leg++ }
            }
        } else {
            var theta=0.0
            val base=if(style==PathStyle.CIRCULAR)360.0 else 290.0
            val pitch=if(style==PathStyle.CIRCULAR)260.0 else 300.0
            val x0=base*cos(phase);val y0=base*sin(phase)
            repeat(count) {
                val turn=theta/(2*PI)
                val ring=floor(turn)
                val u=((turn-ring-.65)/.35).coerceIn(0.0,1.0)
                val r=base+pitch*(if(style==PathStyle.CIRCULAR) ring+u*u*(3-2*u) else turn)
                val a=phase+theta
                points.add((r*cos(a)-x0)*mirror to (r*sin(a)-y0)/.6)
                theta+=160.0/r
            }
        }
        return Array(count) { i ->
            val a=points[i]
            val b=points.getOrNull(i+1) ?: a
            val angle=atan2(b.second-a.second,b.first-a.first)+PI/2
            Timeline.Pad(a.first,a.second,angle,Math.floorMod(seed.toInt()+i*17,50))
        }
    }
}
