package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.PadShape
import kotlin.math.*

/** XY is the route plane; +Z is physical up, independent of background or camera. */
internal object Contact3D {
    const val SURFACE = .88f
    const val CRYSTAL_TIP_X = 31.717474f
    // The local center-facing upper and lower bounds of the actual mesh after scaling.
    data class Key(val sx:Float,val sy:Float,val sz:Float,val upper:Float,val lower:Float) {
        fun center(recoil:Float)=SURFACE-upper-recoil
        fun base(recoil:Float)=center(recoil)-lower
        fun withMeshBounds(minZ:Float,maxZ:Float)=copy(upper=maxZ*sz,lower=-minZ*sz)
    }
    private val bar=Key(1.05f,1f,1f,InstrumentGeometry.BAR_HALF_THICKNESS,InstrumentGeometry.BAR_HALF_THICKNESS)
    // Leave room beneath the cylinder for its mount even at full recoil.
    private val cylinder=Key(.30f,.30f,.30f,.15f,.15f)
    // Tube mesh uses 26 angular segments. Its highest vertex is at 6/26 of a turn.
    private val tubeTop=.22f*sin(2.0*PI*6/26).toFloat()*1.05f
    private val tube=Key(1.08f,1.05f,1.05f,tubeTop,tubeTop)
    private val disc=Key(.34f,.34f,.24f,.12f,.12f)
    private val mechanical=Key(1.05f,1.05f,1.05f,.13f*1.05f,.07f*1.05f)
    private val compactBar=Key(.65f,.95f,1f,InstrumentGeometry.BAR_HALF_THICKNESS,InstrumentGeometry.BAR_HALF_THICKNESS)
    private val petal=Key(.42f,.42f,.26f,.13f*.26f,.07f*.26f)
    private val hex=Key(.42f,.42f,.26f,.13f,.13f)
    fun key(shape:PadShape)=when(shape){
        PadShape.PIANO_BAR->bar
        PadShape.NEON_CYLINDER->cylinder
        PadShape.BOOMWHACKER,PadShape.TUBE->tube
        PadShape.DRUM_DISC,PadShape.PLATE->disc
        PadShape.MECHANICAL->mechanical
        PadShape.ROUNDED,PadShape.PILL->compactBar
        PadShape.PETAL->petal
        PadShape.HEXAGON,PadShape.ROCK->hex
    }
    fun angle(degrees:Float):Float {
        val wrapped=((degrees+90f)%180f+180f)%180f-90f
        return wrapped.coerceIn(-60f,60f)
    }
    fun spin(x:Float,y:Float)=((x+y)*145f)%360f
    fun recoil(age:Double,strength:Double,hold:Double,last:Boolean):Float {
        if(age<0.0)return 0f
        if(hold>0.0 && age<=hold)return (.065*strength*sin(PI*age/hold)).toFloat().coerceAtLeast(0f)
        if(last)return 0f
        val a=age-hold
        return if(a<=.24)(.035*strength*exp(-12*a)*max(0.0,sin(32*a))).toFloat() else 0f
    }
    fun centerHeight(radius:Float,lift:Float,contactRecoil:Float)=SURFACE+radius+lift-contactRecoil
    // Contact distance to two cylindrical rail axes equals marble radius + rail radius.
    fun railDepth(radius:Float,lateral:Float,railRadius:Float)=
        SURFACE+radius-sqrt(max(0f,(radius+railRadius)*(radius+railRadius)-lateral*lateral))
}
