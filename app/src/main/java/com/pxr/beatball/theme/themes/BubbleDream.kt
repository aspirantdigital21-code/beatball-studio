package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*

object BubbleDream {
    val theme = Theme(
        "bubble",R.string.theme_bubble,"○",0xffa3e3e8.toInt(),
        BackgroundId.BUBBLES,0xff193b48.toInt(),0xff316171.toInt(),0xff47828b.toInt(),
        BallStyle(BallMaterial.GLASS,BallShape.CIRCLE,intArrayOf(0x66ffffff,0x228eeaff,0x1134afcb,0x708fc5fa),0xffb4f6ff.toInt(),1.8f,21f,.025f),
        PadStyle(PadShape.PILL,intArrayOf(0xff84cbd6.toInt(),0xffb9d5e6.toInt(),0xff97acdc.toInt()),corner=22f,thickness=12f,alpha=160,edge=0xffe0f9ff.toInt(),squash=.10f),
        TrailStyle(intArrayOf(0xffe4faff.toInt(),0xff8cd9eb.toInt(),0xffa7b8e8.toInt()),length=35,width=7f,additive=false,kind=TrailKind.SPARKLE),
        ParticleStyle(ParticleKind.BUBBLES,intArrayOf(0xffd8fbff.toInt(),0xffa8e9f0.toInt()),count=9,lifetime=1.0),
        CameraStyle.SOFT
    )
}
