package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.*
import kotlin.math.*

/** World-fixed decoration layout, rebuilt only when route/options change. */
internal object StudioDecorLayout {
    data class Point(val x:Float,val y:Float)
    data class PropSpot(val point:Point,val preset:PropPreset,val radius:Float)
    data class Sign(val point:Point,val width:Float)
    private fun distance(a:Point,b:Point)=hypot(a.x-b.x,a.y-b.y)
    fun segmentDistance(p:Point,a:Point,b:Point):Float {
        val dx=b.x-a.x;val dy=b.y-a.y
        val d=dx*dx+dy*dy
        if(d<1e-6f) return distance(p,a)
        val u=((p.x-a.x)*dx+(p.y-a.y)*dy).div(d).coerceIn(0f,1f)
        return hypot(p.x-a.x-u*dx,p.y-a.y-u*dy)
    }
    fun clear(p:Point,route:List<Point>,margin:Float):Boolean {
        if(route.isEmpty()) return true
        if(distance(p,route.first())<margin) return false
        for(i in 1 until route.size) {
            val a=route[i-1];val b=route[i]
            if(p.x<min(a.x,b.x)-margin || p.x>max(a.x,b.x)+margin ||
                p.y<min(a.y,b.y)-margin || p.y>max(a.y,b.y)+margin) continue
            if(segmentDistance(p,a,b)<margin) return false
        }
        return true
    }
    fun props(route:List<Point>,o:PropOptions,choices:List<PropPreset>,clearanceRoute:List<Point> = route):List<PropSpot> {
        if(o.mode==PropMode.AUTO || o.mode==PropMode.OFF || o.density<=0 || choices.isEmpty()) return emptyList()
        val points=route.ifEmpty { listOf(Point(0f,0f)) }
        val out=ArrayList<PropSpot>()
        val scale=o.size.coerceIn(50,150)/100f
        val stride=((1f+(100-o.density.coerceIn(0,100))/24f)*o.spacing.coerceIn(75,180)/100f).roundToInt().coerceAtLeast(1)
        for(i in points.indices step stride) {
            val a=points[i];val b=points.getOrElse(i+1){a};val prev=points.getOrElse(i-1){a}
            val dx=b.x-prev.x;val dy=b.y-prev.y;val len=hypot(dx,dy)
            val nx=if(len>.001f) -dy/len else 1f
            val ny=if(len>.001f) dx/len else 0f
            val preset=choices[Math.floorMod(i*31+17,choices.size)]
            val radius=(preset.parts.maxOf { hypot(it.x,it.y)+max(it.sx,it.sy) }*scale*1.05f).coerceAtLeast(.32f)
            val clearance=.88f+radius
            val side=if(i/stride%2==0) -1f else 1f
            val dirs=listOf(Point(nx*side,ny*side),Point(-nx*side,-ny*side),
                Point(-1f,0f),Point(1f,0f),Point(0f,-1f),Point(0f,1f))
            var placed=0
            val limit=if(o.placement==PropPlacement.BOTH && o.density>=70) 2 else 1
            for(extra in floatArrayOf(.06f,.36f,.72f,1.1f)) {
                for(v in dirs) {
                    if(placed>=limit) break
                    val left=v.x<-.05f
                    val right=v.x>.05f
                    if(o.placement==PropPlacement.LEFT && !left ||
                        o.placement==PropPlacement.RIGHT && !right ||
                        o.placement==PropPlacement.ALTERNATE && (if(side<0) !left else !right)) continue
                    val p=Point(a.x+v.x*(clearance+extra),a.y+v.y*(clearance+extra))
                    if(!clear(p,clearanceRoute.ifEmpty { points },clearance)) continue
                    if(out.any { distance(p,it.point)<radius+it.radius+.22f }) continue
                    out.add(PropSpot(p,preset,radius));placed++
                }
                if(placed>=limit) break
            }
        }
        return out
    }
    fun signs(route:List<Point>,o:WallOptions):List<Sign> {
        if(!o.active) return emptyList()
        val points=route.ifEmpty { listOf(Point(0f,0f)) }
        val out=ArrayList<Sign>()
        val first=points.first()
        val second=points.getOrElse(1){first}
        val down=if(second.y>first.y) 1f else -1f
        val width=3.7f
        // First sign is placed into the initial course composition, not on an arbitrary world tile.
        out.add(Sign(Point(first.x*.55f,first.y+down*1.7f),width))
        if(o.placement==WallPlacement.SINGLE) return out
        val spacing=(o.spacing.coerceIn(50,180)/100f)*3.5f
        var accumulated=0f
        for(i in 1 until points.size) {
            val a=points[i];val prev=points[i-1]
            accumulated+=distance(a,prev)
            if(accumulated<spacing) continue
            accumulated=0f
            val side=if(i%2==0) -1f else 1f
            val offsets=when(o.placement) {
                WallPlacement.TRIPLE -> listOf(Point(0f,-.85f),Point(side*1.65f,1.15f))
                WallPlacement.GRID -> listOf(Point(-1.65f,-.55f),Point(1.65f,1.25f))
                WallPlacement.STAGGERED -> listOf(Point(side*1.65f,-.65f))
                WallPlacement.DIAGONAL -> listOf(Point(side*1.65f,side*.9f))
                WallPlacement.SCATTER -> listOf(Point(side*(1.15f+(i%3)*.25f),((i%3)-1)*.75f))
                WallPlacement.CORNERS -> listOf(Point(-1.8f,1.2f),Point(1.8f,-1.2f))
                WallPlacement.SIDES -> listOf(Point(side*1.85f,0f))
                WallPlacement.TOP_BAND -> listOf(Point(0f,1.3f))
                WallPlacement.CENTER_BAND -> listOf(Point(0f,-.45f))
                WallPlacement.SINGLE -> emptyList()
            }
            for(v in offsets) {
                val p=Point(a.x+v.x,a.y+v.y)
                if(out.none { abs(it.point.x-p.x)<width*.9f && abs(it.point.y-p.y)<1.4f }) out.add(Sign(p,width))
            }
        }
        return out
    }
}
