package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.GenerativePaths
import com.pxr.beatball.engine.PathDesign
import kotlin.math.*

/** Redesigned downward wall choreography with bisector pad tilt and timing-aware drops. */
internal object WallPathLayout {
    const val LIMIT=1.78f
    const val MIN_DISTANCE=1.30f
    const val MIN_DX=0.46f
    data class Layout(val x: FloatArray,val y: FloatArray,val tilt: FloatArray)

    fun autoStyle(index: Int): PathStyle = when ((index / 12) % 6) {
        0 -> PathStyle.WAVE
        1 -> PathStyle.ZIGZAG
        2 -> PathStyle.SWITCHBACK
        3 -> PathStyle.PENDULUM
        4 -> PathStyle.CASCADE
        else -> PathStyle.PINBALL_BOUNCE
    }

    fun build(beats: DoubleArray, mode: PathStyle, seed: Long,
              planned: (Int)->PathStyle? = { null }): Layout {
        val n=beats.size
        val xs=FloatArray(n); val ys=FloatArray(n); val tilts=FloatArray(n)
        val mirror=if ((seed and 1L)==0L) 1f else -1f
        val phase=((seed ushr 1) and 255L).toFloat()*0.19f
        val width=1.18f+((seed ushr 9) and 15L).toFloat()*0.004f
        var rng=(seed xor 0x9e3779b9L) and 0xffffffffL
        fun random(): Float {
            rng=(rng*1664525L+1013904223L) and 0xffffffffL
            return (rng and 0xffffL)/65535f
        }
        for(i in 0 until n-1) {
            val k=i+1
            val dt=(beats[k]-beats[i]).coerceIn(0.08,1.35).toFloat()
            val style=if(mode==PathStyle.AUTO) planned(i)?.takeUnless { it==PathStyle.AUTO } ?: autoStyle(i) else mode
            val alt=if(k%2==1) 1f else -1f
            var drop=0.78f+min(0.68f,dt*0.85f)
            val target=when(style) {
                PathStyle.CLASSIC -> { drop*=0.94f; 0.88f*sin(k*1.18f+phase) }
                PathStyle.ZIGZAG -> alt*(1.04f+min(0.32f,dt*0.36f))
                PathStyle.FALL_ZIGZAG -> { drop+=0.48f; alt*0.84f }
                PathStyle.SWITCHBACK -> {
                    drop=0.84f+min(0.42f,dt*0.55f)
                    floatArrayOf(-1.36f,-0.46f,0.46f,1.36f,0.46f,-0.46f)[k%6]
                }
                PathStyle.CASCADE -> {
                    drop=if(k%4==0) 1.72f else 0.86f
                    floatArrayOf(-1.32f,-0.66f,0f,0.66f,1.32f,0.66f,0f,-0.66f)[k%8]
                }
                PathStyle.WAVE -> {
                    drop=0.82f+0.26f*abs(cos(k*0.56f+phase))+min(0.38f,dt*0.50f)
                    1.34f*sin(k*0.56f+phase)
                }
                PathStyle.BRAID -> {
                    drop=0.86f+0.22f*abs(sin(k*0.78f))+min(0.34f,dt*0.48f)
                    0.88f*sin(k*0.78f+phase)+0.48f*cos(k*1.56f+phase)
                }
                PathStyle.CIRCULAR -> {
                    val a=k*PI.toFloat()/5f
                    drop=0.98f+0.36f*abs(sin(a))
                    1.36f*cos(a)
                }
                PathStyle.SPIRAL -> {
                    val amp=0.55f+0.82f*(0.5f+0.5f*sin(k*0.24f))
                    amp*sin(k*1.05f+phase)
                }
                PathStyle.ORBIT_DROP -> {
                    drop=0.95f+0.62f*abs(cos(k*0.58f))
                    1.36f*sin(k*0.58f+phase*0.25f)
                }
                PathStyle.PENDULUM -> alt*(0.56f+0.82f*abs(sin(k*0.19f)))
                PathStyle.DOUBLE_STEP -> {
                    drop=if(k%2==0) 0.86f else 1.28f
                    val side=if(((k-1)/2)%2==0) 1f else -1f
                    side*(if(k%2==1) 0.58f else 1.34f)
                }
                PathStyle.PINBALL_BOUNCE -> {
                    drop=0.88f+0.34f*((k%3)*0.5f)
                    floatArrayOf(-1.36f,1.34f,-0.32f,1.28f,-1.24f,0.36f)[k%6]
                }
                PathStyle.SQUARE -> {
                    drop=if(k%3==0) 1.68f else 0.90f
                    floatArrayOf(-1.32f,-0.44f,0.44f,1.32f,0.44f,-0.44f)[(k-1)%6]
                }
                else -> {
                    if(style.ordinal>=30){
                        val steer=GenerativePaths.steer(style,PathDesign(),seed,k,beats[k],null)
                        drop=(.95+.38*(1-sin(steer.angle))+.07*steer.intensity).toFloat()
                        (1.25*cos(steer.angle)*steer.intensity+.12*sin(k*.31+style.ordinal*.17)).toFloat()
                    } else {
                    val bias=if(xs[i]>=0f) -1f else 1f
                    bias*(0.45f+random()*0.90f)
                    }
                }
            }*mirror*width
            val desired=target.coerceIn(-LIMIT,LIMIT)
            val prev=xs[i]
            val left=prev-MIN_DX
            val right=prev+MIN_DX
            val nx=if(abs(desired-prev)>=MIN_DX-0.00001f) desired else {
                val l=if(left>=-LIMIT) left else Float.NEGATIVE_INFINITY
                val r=if(right<=LIMIT) right else Float.POSITIVE_INFINITY
                if(abs(desired-l)<=abs(desired-r)) l else r
            }
            val dx=nx-prev
            val minimumDrop=sqrt((MIN_DISTANCE*MIN_DISTANCE-dx*dx).coerceAtLeast(0f))
            xs[k]=nx
            ys[k]=ys[i]-max(drop,minimumDrop+0.02f).coerceAtLeast(0.86f)
        }
        // Bisector tilt aligns each pad's surface normal to reflect incoming motion toward next pad.
        for(i in 0 until n) {
            if(i==n-1) { tilts[i]=0f; continue }
            val outDx=xs[i+1]-xs[i]; val outDy=ys[i+1]-ys[i]
            val outLen=hypot(outDx,outDy).coerceAtLeast(0.001f)
            val ox=outDx/outLen; val oy=outDy/outLen
            val ix: Float; val iy: Float
            if(i>0) {
                val inDx=xs[i]-xs[i-1]; val inDy=ys[i]-ys[i-1]
                val inLen=hypot(inDx,inDy).coerceAtLeast(0.001f)
                ix=inDx/inLen; iy=inDy/inLen
            } else { ix=0f; iy=-1f }
            val nx=ox-ix*0.45f
            val ny=(oy-iy).coerceAtLeast(0.65f)
            tilts[i]=(-atan2(nx,ny)*180f/PI.toFloat()).coerceIn(-22f,22f)
        }
        return Layout(xs,ys,tilts)
    }
}
