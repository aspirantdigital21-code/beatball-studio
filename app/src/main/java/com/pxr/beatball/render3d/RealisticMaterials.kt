package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Instrument
import com.pxr.beatball.theme.styles.PadShape

/** Material calibration for experimental wall scenes; geometry and timing are not affected. */
internal object RealisticMaterials {
    data class Profile(val metallic: Float,val roughness: Float,val coat: Float,
                       val reflectance: Float,val pattern: Float,val neutralMix: Float)
    private val wood=Profile(0f,0.46f,0.18f,0.45f,14f,0.12f)
    private val metal=Profile(0.72f,0.32f,0.22f,0.58f,15f,0.42f)
    private val polymer=Profile(0f,0.37f,0.23f,0.48f,16f,0.08f)
    private val ceramic=Profile(0f,0.25f,0.32f,0.52f,16f,0.18f)

    fun pad(shape: PadShape,instrument: Instrument?): Profile = when(shape) {
        PadShape.PIANO_BAR -> if(instrument==Instrument.WOOD) wood else metal
        PadShape.DRUM_DISC,PadShape.PLATE,PadShape.MECHANICAL -> metal
        PadShape.TUBE,PadShape.BOOMWHACKER,PadShape.NEON_CYLINDER -> polymer
        else -> ceramic
    }

    fun tint(color: Int, neutralMix: Float): Int {
        val f=neutralMix.coerceIn(0f,1f)
        fun channel(shift: Int): Int = (((color ushr shift and 255)*(1f-f))+190f*f).toInt().coerceIn(0,255)
        return (0xff shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
    fun flash(value: Float): Float = value.coerceIn(0f,1f)*0.42f
    fun emissive(value: Float): Float = value.coerceIn(0f,1f)*0.55f
}
