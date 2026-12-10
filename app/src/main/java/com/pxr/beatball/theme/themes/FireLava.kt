package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*

object FireLava {
    val theme = Theme(
        "lava",R.string.theme_lava,"✹",0xffff693d.toInt(),
        BackgroundId.MARBLE,0xff241b21.toInt(),0xff3b292d.toInt(),0xff58332c.toInt(),
        BallStyle(BallMaterial.LAVA,BallShape.CIRCLE,intArrayOf(0xffb84d24.toInt(),0xff592f2a.toInt(),0xff291e24.toInt(),0xff170f16.toInt()),0xffff5525.toInt(),3.7f,19f,.06f),
        PadStyle(PadShape.ROCK,intArrayOf(0xff49383b.toInt(),0xff5e4442.toInt(),0xff382d33.toInt()),corner=2f,thickness=17f,edge=0xffff7138.toInt(),squash=.06f,etched=true),
        TrailStyle(intArrayOf(0xffffd080.toInt(),0xffff6a26.toInt(),0xffb83825.toInt(),0xff55252c.toInt()),length=46,width=14f),
        ParticleStyle(ParticleKind.SPARKS,intArrayOf(0xffffd48a.toInt(),0xffff7033.toInt(),0xffd34d2c.toInt()),count=13,lifetime=.85),
        CameraStyle.CINEMATIC
    )
}
