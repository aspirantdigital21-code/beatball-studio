package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*

object Love {
    val theme = Theme(
        "love", R.string.theme_love, "♥", 0xffffa9be.toInt(),
        BackgroundId.SOFT_WAVES, 0xff372533.toInt(),0xff59404e.toInt(),0xff775262.toInt(),
        BallStyle(BallMaterial.PEARL,BallShape.HEART,intArrayOf(0xfffff4e8.toInt(),0xfff7acc2.toInt(),0xffb74b7b.toInt(),0xff632c58.toInt()),0xfffcb0cf.toInt(),2.1f,19f,.055f),
        PadStyle(PadShape.PETAL,intArrayOf(0xffe8b4bb.toInt(),0xffd894a8.toInt(),0xfff0c9bb.toInt()),corner=18f,thickness=8f,edge=0xfff9dedc.toInt(),squash=.25f),
        TrailStyle(intArrayOf(0xffffe0ee.toInt(),0xffe9a3d0.toInt(),0xffad6d9d.toInt()),length=35,width=9f,additive=false),
        ParticleStyle(ParticleKind.HEARTS,intArrayOf(0xffffb6ce.toInt(),0xffffe2d0.toInt(),0xffd484a8.toInt()),count=8,lifetime=.86),
        CameraStyle.SOFT
    )
}
