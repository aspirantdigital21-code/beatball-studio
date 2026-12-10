package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*

object Action {
    val theme = Theme(
        "action",R.string.theme_action,"ϟ",0xffffa24b.toInt(),
        BackgroundId.NEON_GRID,0xff1c252d.toInt(),0xff34414c.toInt(),0xff536371.toInt(),
        BallStyle(BallMaterial.MOLTEN,BallShape.CIRCLE,intArrayOf(0xffffe3a1.toInt(),0xfffc8c36.toInt(),0xffb34424.toInt(),0xff2d2a30.toInt()),0xffff712a.toInt(),3.2f,17f,.08f),
        PadStyle(PadShape.HEXAGON,intArrayOf(0xff677481.toInt(),0xff8b9ca8.toInt(),0xff4e5c69.toInt()),corner=3f,thickness=16f,edge=0xffa3b7c5.toInt(),squash=.09f,etched=true),
        TrailStyle(intArrayOf(0xffffe3a0.toInt(),0xffff9b3c.toInt(),0xffdd4226.toInt()),length=40,width=11f),
        ParticleStyle(ParticleKind.SPARKS,intArrayOf(0xffffeaaf.toInt(),0xffff9238.toInt(),0xfff06031.toInt()),count=16,lifetime=.36),
        CameraStyle.AGGRESSIVE
    )
}
