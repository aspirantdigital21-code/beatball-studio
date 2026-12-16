package com.pxr.beatball.engine

/** A deterministic, finite fallback outside every previously occupied point.
 * The axis-aligned clearance guarantees projected and world separation. */
internal object OutwardPlacement {
    fun choose(points:List<Pair<Double,Double>>,x:Double,y:Double,angle:Double,gap:Double,tilt:Double):Pair<Double,Double>{
        require(points.isNotEmpty() && gap>0 && tilt>0)
        val dx=gap+1;val dy=dx/tilt
        val candidates=listOf((points.maxOf{it.first}+dx) to y,(points.minOf{it.first}-dx) to y,
            x to (points.maxOf{it.second}+dy),x to (points.minOf{it.second}-dy))
        return candidates.minBy{p->
            val a=kotlin.math.atan2(p.second-y,p.first-x)
            kotlin.math.hypot(p.first-x,p.second-y)+gap*kotlin.math.abs(kotlin.math.atan2(kotlin.math.sin(a-angle),kotlin.math.cos(a-angle)))
        }
    }
}
