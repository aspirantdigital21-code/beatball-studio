package com.pxr.beatball.render3d

import kotlin.math.*

/** Uniform spacing reduction, preserving the route's headings and all mesh dimensions. */
internal object WallSpacing3D {
    const val TARGET = .70
    private const val GAP = .025
    data class Footprint(
        val x:Double,val y:Double,val angle:Double,
        val halfWidth:Double,val halfHeight:Double,val normalOffset:Double
    ){
        val tx=cos(angle);val ty=sin(angle)
        val nx=-ty;val ny=tx
        val ox=nx*normalOffset;val oy=ny*normalOffset
        fun extent(ax:Double,ay:Double)=
            halfWidth*abs(tx*ax+ty*ay)+halfHeight*abs(nx*ax+ny*ay)
    }
    /** Includes the marble at contact, shelf and mount envelope, and maximum recoil. */
    fun footprint(x:Double,y:Double,angleDegrees:Float,radius:Float,
                  halfWidth:Float,upper:Float,lower:Float):Footprint {
        val bottom=-(radius+upper+max(lower,.105f)+.065f).toDouble()
        val top=radius.toDouble()
        return Footprint(x,y,angleDegrees*PI/180,
            max(halfWidth,radius).toDouble(),(top-bottom)/2,(top+bottom)/2)
    }

    /** Minimum uniform scale that keeps all originally separate conservative boxes separate. */
    fun scale(keys:List<Footprint>):Double {
        var required=TARGET
        for(i in keys.indices)for(j in i+1 until keys.size){
            val a=keys[i];val b=keys[j]
            val dx=b.x-a.x;val dy=b.y-a.y
            // Bounding circles provide a cheap conservative rejection at the target scale.
            val reach=hypot(a.halfWidth,a.halfHeight)+hypot(b.halfWidth,b.halfHeight)+
                abs(a.normalOffset)+abs(b.normalOffset)+GAP
            if(hypot(dx,dy)*TARGET>reach)continue
            var pair=Double.POSITIVE_INFINITY
            fun axis(ax:Double,ay:Double){
                val d=dx*ax+dy*ay
                val o=(b.ox-a.ox)*ax+(b.oy-a.oy)*ay
                val extent=a.extent(ax,ay)+b.extent(ax,ay)+GAP
                val sign=if(d+o>=0)1.0 else -1.0
                if(sign*(d+o)<extent)return
                // This axis either separates more when contracted, or sets a lower bound.
                val bound=if(sign*d<=0)0.0 else (extent-sign*o)/(sign*d)
                pair=min(pair,bound)
            }
            axis(a.tx,a.ty);axis(a.nx,a.ny);axis(b.tx,b.ty);axis(b.nx,b.ny)
            // Already-crowded baseline: do not introduce additional compression.
            if(!pair.isFinite())return 1.0
            required=max(required,pair+1e-6)
        }
        return required.coerceIn(TARGET,1.0)
    }
    fun separated(a:Footprint,b:Footprint,scale:Double):Boolean{
        val dx=(b.x-a.x)*scale+b.ox-a.ox
        val dy=(b.y-a.y)*scale+b.oy-a.oy
        fun axis(x:Double,y:Double)=abs(dx*x+dy*y)+1e-8>=a.extent(x,y)+b.extent(x,y)+GAP
        return axis(a.tx,a.ty)||axis(a.nx,a.ny)||axis(b.tx,b.ty)||axis(b.nx,b.ny)
    }
}
