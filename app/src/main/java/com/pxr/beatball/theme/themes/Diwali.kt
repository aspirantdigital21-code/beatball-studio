package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*

object Diwali {
    val theme = Theme(
        id = "diwali", nameRes = R.string.diwali, icon = "✦",
        accent = 0xffffc66c.toInt(), background = BackgroundId.TILES,
        sky = 0xff222531.toInt(), tileA = 0xff464253.toInt(), tileB = 0xff303743.toInt(),
        ball = BallStyle(BallMaterial.FLAME, BallShape.CIRCLE,
            intArrayOf(0xffffe6a4.toInt(),0xffd99332.toInt(),0xff8f351b.toInt(),0xff391819.toInt()),
            0xffffa841.toInt(), 3.2f),
        pad = PadStyle(PadShape.MECHANICAL,
            intArrayOf(0xffc6ab7a.toInt(),0xffa78b6b.toInt(),0xffe6cfa6.toInt(),0xffb8a3a0.toInt()),
            corner=5f, thickness=9f, edge=0xffe4c99d.toInt(), squash=.17f),
        trail = TrailStyle(intArrayOf(0xfffff1b1.toInt(),0xffffb13b.toInt(),0xffed682c.toInt(),0xff933b20.toInt()), width=8f),
        particle = ParticleStyle(ParticleKind.STARS,intArrayOf(0xffffdb83.toInt(),0xffffae48.toInt(),0xfffff0bb.toInt()),count=7,lifetime=.46),
        camera = CameraStyle.CINEMATIC
    )
}
