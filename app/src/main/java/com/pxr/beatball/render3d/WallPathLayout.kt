package com.pxr.beatball.render3d

import com.pxr.beatball.engine.PathStyle
import kotlin.math.*

/** Downward wall interpretation of each selected path. Geometry is deterministic and shared by preview/export. */
internal object WallPathLayout {
    const val LIMIT=1.42f
    const val MIN_DISTANCE=1.30f
    const val MIN_DX=0.46f
    data class Layout(val x: FloatArray,val y: FloatArray,val tilt: FloatArray)

    fun autoStyle(index: Int): PathStyle = when ((index / 8) % 5) {
        0 -> PathStyle.ZIGZAG
        1 -> PathStyle.DOUBLE_STEP
        2 -> PathStyle.WAVE
        3 -> PathStyle.CASCADE
        else -> PathStyle.PENDULUM
    }

    fun build(beats: DoubleArray, mode: PathStyle, seed: Long,
              planned: (Int)->PathStyle? = { null }): Layout {
        val n=beats.size
        val xs=FloatArray(n); val ys=FloatArray(n); val tilts=FloatArray(n)
        val mirror=if ((seed and 1L)==0L) 1f else -1f
        val phase=((seed ushr 1) and 255L).toFloat()*0.19f
        val width=0.94f+((seed ushr 9) and 15L).toFloat()*0.004f
        var rng=(seed xor 0x9e3779b9L) and 0xffffffffL
        fun random(): Float {
            rng=(rng*1664525L+1013904223L) and 0xffffffffL
            return (rng and 0xffffL)/65535f
        }
        for(i in 0 until n-1) {
            val k=i+1
            val dt=(beats[k]-beats[i]).coerceIn(0.10,1.35).toFloat()
            val style=if(mode==PathStyle.AUTO) planned(i)?.takeUnless { it==PathStyle.AUTO } ?: autoStyle(i) else mode
            val alternating=if(k%2==1) 1f else -1f
            var drop=0.82f+min(0.44f,dt*0.62f)
            val target=when(style) {
                PathStyle.CLASSIC -> 0.72f*sin(k*1.35f+phase)
                PathStyle.ZIGZAG -> alternating*(0.99f+min(0.32f,dt*0.38f))
                PathStyle.FALL_ZIGZAG -> { drop+=0.36f; alternating*0.91f }
                PathStyle.SWITCHBACK -> floatArrayOf(-1.30f,-0.62f,0.05f,0.73f,1.36f,0.67f,0f,-0.67f)[k%8]
                PathStyle.CASCADE -> { drop=if(k%4==0) 1.62f else 0.87f; floatArrayOf(-1.32f,-0.66f,0f,0.66f,1.32f,0.66f,0f,-0.66f)[k%8] }
                PathStyle.WAVE -> 1.30f*sin(k*0.60f+phase)
                PathStyle.BRAID -> 0.85f*sin(k*0.82f+phase)+0.46f*sin(k*1.64f+0.5f)
                PathStyle.CIRCULAR -> { val a=k*PI.toFloat()/5f; drop=1.04f+0.30f*abs(sin(a)); 1.37f*cos(a) }
                PathStyle.SPIRAL -> (0.72f+0.62f*(0.5f+0.5f*sin(k*0.26f)))*sin(k*0.98f+phase)
                PathStyle.ORBIT_DROP -> { drop=1.05f+0.48f*abs(cos(k*0.62f)); 1.35f*sin(k*0.62f) }
                PathStyle.PENDULUM -> alternating*(0.74f+0.65f*abs(sin(k*0.21f)))
                PathStyle.DOUBLE_STEP -> { drop=if(k%2==0) 0.88f else 1.19f; val side=if(((k-1)/2)%2==0) 1f else -1f; side*(if(k%2==1) 0.66f else 1.34f) }
                PathStyle.PINBALL_BOUNCE -> floatArrayOf(-1.36f,1.36f,-0.22f,1.24f,-1.18f)[k%5]
                PathStyle.SQUARE -> { drop=if(k%3==0) 1.70f else 0.92f; floatArrayOf(-1.32f,-0.44f,0.44f,1.32f,0.44f,-0.44f)[(k-1)%6] }
                else -> random()*2.70f-1.35f
            }*mirror*width
            val desired=target.coerceIn(-LIMIT,LIMIT)
            val prev=xs[i]
            // Preserve intended target; when too close choose the nearest legal side, not always the opposite wall.
            val left=prev-MIN_DX
            val right=prev+MIN_DX
            val nx=if(abs(desired-prev)>=MIN_DX-0.00001f) desired else {
                val l=if(left>=-LIMIT) left else Float.NEGATIVE_INFINITY
                val r=if(right<=LIMIT) right else Float.POSITIVE_INFINITY
                if(abs(desired-l)<=abs(desired-r)) l else r
            }
            val dx=nx-prev
            // Small lateral steps get extra vertical clearance instead of turning into full-width zigzags.
            val minimumDrop=sqrt((MIN_DISTANCE*MIN_DISTANCE-dx*dx).coerceAtLeast(0f))
            xs[k]=nx
            ys[k]=ys[i]-max(drop,minimumDrop+0.02f).coerceAtLeast(0.88f)
            tilts[i]=(-dx*9.5f).coerceIn(-22f,22f)
        }
        return Layout(xs,ys,tilts)
    }
}
