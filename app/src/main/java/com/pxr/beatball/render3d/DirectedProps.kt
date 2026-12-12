package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PropDirection
import kotlin.math.*

/** World-anchored shelves, independent of the current beat, palette and background. */
internal object DirectedProps {
    const val SIDE_X=3.6f
    const val HALF_EXTENT=1.0f
    data class Placement(val row: Int,val x: Float,val y: Float,val toy: Boolean,val color: Int)
    fun visible(direction: PropDirection,cy: Float): List<Placement> {
        if(direction.kind==PropDirection.Kind.NONE) return emptyList()
        val spacing=direction.density.spacing
        val low=ceil((cy-9f)/spacing).toInt()
        val high=floor((cy+9f)/spacing).toInt()
        return (low..high).map { row ->
            val even=Math.floorMod(row,2)==0
            val side=when(direction.arrangement) {
                PropDirection.Arrangement.LEFT -> -1
                PropDirection.Arrangement.RIGHT -> 1
                PropDirection.Arrangement.ALTERNATING -> if(even) -1 else 1
            }
            val toy=when(direction.kind) {
                PropDirection.Kind.FIGURINES -> true
                PropDirection.Kind.MIXED -> Math.floorMod(row,4)>=2
                else -> false
            }
            Placement(row,SIDE_X*side,row*spacing,toy,if(even) direction.finish.colorA else direction.finish.colorB)
        }
    }
}
