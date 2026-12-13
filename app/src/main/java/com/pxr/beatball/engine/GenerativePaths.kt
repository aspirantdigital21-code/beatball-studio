package com.pxr.beatball.engine

import com.pxr.beatball.audio.*
import kotlin.math.*
import kotlin.random.Random

enum class PathMode { PRESET, PROCEDURAL, HYBRID, MUSIC }
data class PathDesign(val mode:PathMode=PathMode.PRESET,val variation:Int=65,val secondary:PathStyle=PathStyle.WAVE)

/** Family steering is shared across layout engines. Physics engines retain
 * authority over feasible positions and musical contact times. */
internal object GenerativePaths {
    data class Point(val x:Double,val y:Double)
    data class Steering(val angle:Double,val intensity:Double)
    fun label(style:PathStyle)=style.name.lowercase().split('_').joinToString(" "){it.replaceFirstChar{c->c.uppercaseChar()}}
    fun custom(style:PathStyle,design:PathDesign)=style.ordinal>=30 || design.mode!=PathMode.PRESET

    private fun curve(style:PathStyle,i:Int,phase:Double,tempo:Double):Double {
        val t=i*tempo+phase
        fun tangent(x:Double,y:Double)=atan2(y,x)
        fun polygon(sides:Int,step:Int=3)=floor(i.toDouble()/step)*2*PI/sides+phase
        return when(style){
            PathStyle.CLASSIC -> PI/2+.52*sin(t*1.37)+.29*sin(t*.43)
            PathStyle.AUTO -> PI/2+.63*sin(t)+.3*sin(t*.31)
            PathStyle.ZIGZAG -> PI/2+if(i%2==0).55 else -.55
            PathStyle.CIRCULAR -> t+PI/2
            PathStyle.SPIRAL -> t*.86+atan2(1.0,.10+i*.013)
            PathStyle.WAVE -> PI/2+.68*sin(t)
            PathStyle.FREE_FLOW -> t*.47+.72*sin(t*.83)+.4*sin(t*.29)
            PathStyle.SWITCHBACK -> PI/2+if((i/3)%2==0).95 else -.95
            PathStyle.BRAID -> PI/2+.94*sin(t*1.63)
            PathStyle.FALL_ZIGZAG -> -PI/2+if(i%2==0).50 else -.50
            PathStyle.CASCADE -> -PI/2+if((i/3)%2==0).42 else -.42
            PathStyle.ORBIT_DROP -> -PI/2+.52*sin(t)
            PathStyle.PENDULUM -> -PI/2+(if(i%2==0)1 else -1)*(.18+.38*abs(sin(t*.4)))
            PathStyle.DOUBLE_STEP -> -PI/2+if((i/2)%2==0).46 else -.46
            PathStyle.PINBALL_BOUNCE -> -PI/2+if(i%2==0).82 else -.82
            PathStyle.SQUARE -> polygon(4)
            PathStyle.HORIZONTAL_LTR -> 0.0
            PathStyle.HORIZONTAL_RTL -> PI
            PathStyle.HORIZONTAL_ZIGZAG -> if(i%5==4)-PI/2 else if((i/5)%2==0)0.0 else PI
            PathStyle.HORIZONTAL_WAVE -> .58*sin(t)
            PathStyle.VERTICAL_DOWN -> -PI/2
            PathStyle.VERTICAL_UP -> PI/2
            PathStyle.VERTICAL_ZIGZAG -> -PI/2+if(i%2==0).64 else -.64
            PathStyle.VERTICAL_CASCADE -> -PI/2+if((i/3)%2==0).86 else -.86
            PathStyle.DIAGONAL_STAIRS -> if(i%2==0)0.0 else -PI/2
            PathStyle.CROSS_DIAGONALS -> if((i/4)%2==0)-PI/4 else -3*PI/4
            PathStyle.OMNI_ROAM -> t*.81+.83*sin(t*.73)
            PathStyle.COMPASS_SWEEP -> polygon(8)
            PathStyle.FIGURE_EIGHT -> tangent(cos(t),1.2*cos(2*t))
            PathStyle.DIRECTIONAL_SPIRAL -> t*.72+phase
            PathStyle.HELIX -> tangent(1.1*cos(t),-1.0+.45*sin(t))
            PathStyle.INFINITY_LOOP -> tangent(-sin(t),cos(2*t))
            PathStyle.BUTTERFLY -> tangent(cos(t)*(1+.45*cos(4*t)),sin(t)*(1+.65*cos(4*t)))
            PathStyle.DIAMOND -> polygon(4,2)+PI/4
            PathStyle.HEXAGON -> polygon(6,2)
            PathStyle.ROSETTE -> tangent(cos(t)*cos(3*t)-3*sin(t)*sin(3*t),sin(t)*cos(3*t)+3*cos(t)*sin(3*t))
            PathStyle.STAR -> floor(i/2.0)*4*PI/5+phase
            PathStyle.DOUBLE_HELIX -> tangent(cos(t+(i/8%2)*PI),-.85+.2*sin(t))
            PathStyle.SERPENTINE -> if(i%7==6)-PI/2 else if((i/7)%2==0)0.0 else PI
            PathStyle.TORNADO -> tangent(cos(t)*(1+.4*sin(t*.3)),-.65+.25*sin(2*t))
            PathStyle.LABYRINTH -> polygon(4,4)+PI*(i/16%2)
            PathStyle.HEART -> tangent(48*sin(t).pow(2)*cos(t),-13*sin(t)+10*sin(2*t)+6*sin(3*t)+4*sin(4*t))
            PathStyle.FIBONACCI -> phase+i*PI*(3-sqrt(5.0))
            PathStyle.LISSAJOUS -> tangent(2*cos(2*t),3*cos(3*t+PI/3))
            PathStyle.BEZIER -> tangent(1.0,1.4*sin(t*.58)*cos(t*.27))
            PathStyle.HYPOTROCHOID -> tangent(-3*sin(t)-2*sin(3*t),3*cos(t)-2*cos(3*t))
            PathStyle.FRACTAL -> -PI/2+PI/4*(if(Integer.bitCount(i)%2==0)1 else -1)+.24*sin(t)
            PathStyle.GEAR -> t+PI/2+if(i%4<2).82 else -.82
            PathStyle.CHAIN_DRIVE -> if(i%8<6) if(i/8%2==0)0.0 else PI else -PI/2+sin(t)*.5
            PathStyle.PULLEY -> if(i%10<5)-PI/2 else t+PI/2
            PathStyle.ELEVATOR -> if(i%6<4)PI/2 else 0.0
            PathStyle.ROLLER_COASTER -> tangent(1.0,1.6*sin(t)+.65*sin(2*t))
            PathStyle.PYRAMID -> if(i%12<6)PI/3 else -PI/3
            PathStyle.TOWER -> -PI/2+.22*sin(t*2)+if(i%6==0).65 else 0.0
            PathStyle.BRIDGE -> tangent(1.0,.85*cos(t*.65))
            PathStyle.RIVER -> tangent(1.0,.75*sin(t*.55)+.4*sin(t*1.3))
            PathStyle.LEAF -> tangent(cos(t),sin(2*t)*.8)
            PathStyle.TREE -> -PI/2+when(i%7){2,3->.95;5,6->-.95;else->0.0}
            PathStyle.RHYTHM_GRID -> polygon(4,2)+if(i%4==0)PI/2 else 0.0
            PathStyle.BASS_DROP -> -PI/2+if(i%8<2)1.03*sin(t) else .17*sin(t)
        }
    }
    fun steer(style:PathStyle,design:PathDesign,seed:Long,i:Int,t:Double,music:MusicMap?):Steering {
        val v=design.variation.coerceIn(0,100)/100.0
        val rng=Random(seed xor (style.ordinal.toLong()*-7046029254386353131L))
        val phase=if(design.mode==PathMode.PRESET)0.0 else rng.nextDouble(-PI,PI)*v
        val tempo=.43+if(design.mode==PathMode.PRESET)0.0 else rng.nextDouble(-.19,.29)*v
        val a=curve(style,i,phase,tempo)
        val frame=music?.frameAt(t)
        val strength=(frame?.energy ?: .5).coerceIn(0.0,1.0)
        val angle=when(design.mode){
            PathMode.PRESET -> a
            PathMode.PROCEDURAL -> a+v*(.32*sin(i*.71+phase)+.18*sin(i*.19+phase))
            PathMode.HYBRID -> {
                val b=curve(design.secondary,i,phase,tempo)
                val mix=(.5+.5*sin(i*.16+phase))*v
                a+atan2(sin(b-a),cos(b-a))*mix
            }
            PathMode.MUSIC -> {
                val tonal=frame?.tonal ?: .5
                val rhythm=frame?.rhythm ?: .5
                val pitch=frame?.pitchHz?.takeIf{it>0}?.let{ln(it/220.0)/ln(2.0)} ?: 0.0
                a+v*(.75*(tonal-rhythm)*sin(i*.55+phase)+.35*pitch.coerceIn(-2.0,2.0)+.22*sin(t*2))
            }
        }
        val intensity=when(design.mode){
            PathMode.PRESET -> .75+.25*abs(cos(a))
            PathMode.MUSIC -> .65+.55*strength
            else -> .80+.32*v*sin(i*.52+phase)
        }
        return Steering(angle,intensity)
    }

    /** Incremental route with conservative separation and segment avoidance.
     * Failed headings are adjusted, never accepted through an old pad. */
    fun next(previous:List<Point>,angle:Double,step:Double,clearance:Double,maxStep:Double=Double.POSITIVE_INFINITY,projected:Boolean=false):Point {
        if(previous.isEmpty())return Point(0.0,0.0)
        val p=previous.last()
        val d=max(step,clearance*1.22)
        for(ring in 0..7) for(j in 0..32){
            val delta=if(j==0)0.0 else ((j+1)/2)*PI/16*(if(j%2==1)1 else -1)
            val len=d+ring*clearance*.55
            if(len>maxStep)continue
            val q=Point(p.x+cos(angle+delta)*len,p.y+sin(angle+delta)*len)
            if(previous.any{hypot(q.x-it.x,q.y-it.y)<clearance})continue
            if(projected && previous.indices.any { k ->
                val old=previous[k]
                hypot(q.x-old.x,.6*(q.y-old.y)) < if(k==previous.lastIndex)90.0 else 116.0
            })continue
            val dx=q.x-p.x;val dy=q.y-p.y
            if((0 until previous.lastIndex).any{idx->val old=previous[idx];
                val u=(((old.x-p.x)*dx+(old.y-p.y)*dy)/(len*len)).coerceIn(0.0,1.0)
                hypot(old.x-p.x-u*dx,old.y-p.y-u*dy)<clearance*.85
            })continue
            return q
        }
        // A long escape is not safe at a fixed beat; callers must reject it.
        return Point(Double.NaN,Double.NaN)
    }
    fun layout(beats:DoubleArray,style:PathStyle,seed:Long,design:PathDesign,music:MusicMap?):Array<Timeline.Pad> {
        val points=ArrayList<Point>()
        for(i in beats.indices){
            val st=steer(style,design,seed,i,beats[i],music)
            val step=if(i==0)160.0 else ((beats[i]-beats[i-1])*285*st.intensity).coerceIn(145.0,315.0)
            val q=next(points,st.angle,step,145.0,projected=true)
            // Legacy authored layout has no velocity solver. Prefer a clear
            // outward continuation rather than overlap if a route is crowded.
            if(q.x.isFinite())points.add(q) else {
                // A deterministic, separated extension is preferred over a non-finite coordinate.
                val edge=points.maxOfOrNull{it.x}?:0.0
                points.add(Point(edge+180,(points.maxOfOrNull{it.y}?:0.0)+200))
            }
        }
        return Array(points.size){i->
            val p=points[i];val q=points.getOrElse(i+1){p}
            // Timeline uses screen +Y down, steering uses world +Y up.
            Timeline.Pad(p.x,-p.y,atan2(-(q.y-p.y),q.x-p.x)+PI/2,Math.floorMod(seed.toInt()+i*17,50))
        }
    }
}
