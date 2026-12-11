package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.PlanarPatterns
import kotlin.math.*

/** Open geometric patterns in the actual vertical XY wall plane, never a floor switch. */
internal object VerticalPatterns {
    private const val SCALE=.0105
    fun supports(style:PathStyle)=style==PathStyle.CIRCULAR || style==PathStyle.SPIRAL || style==PathStyle.SQUARE
    fun build(count:Int,style:PathStyle,seed:Long):WallPathLayout.Layout {
        require(supports(style))
        val pads=PlanarPatterns.build(count,style,seed)
        val x=FloatArray(count){(pads[it].x*SCALE).toFloat()}
        val y=FloatArray(count){(-pads[it].y*SCALE).toFloat()}
        val tilt=FloatArray(count)
        for(i in 0 until count-1) tilt[i]=(-(x[i+1]-x[i])*9.5f).coerceIn(-22f,22f)
        return WallPathLayout.Layout(x,y,tilt)
    }
    /** Include spatially close pads from earlier/later turns, not just adjacent beats. */
    fun nearby(x:FloatArray,y:FloatArray,i:Int):List<Int> {
        val j=(i+1).coerceAtMost(x.lastIndex)
        val left=min(x[i],x[j])-3.5f; val right=max(x[i],x[j])+3.5f
        val bottom=min(y[i],y[j])-3.5f;val top=max(y[i],y[j])+3.5f
        return x.indices.filter{ x[it] in left..right && y[it] in bottom..top }
    }
}
