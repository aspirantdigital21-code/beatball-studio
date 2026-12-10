package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.*
import com.pxr.beatball.theme.styles.*

object Diwali {
    val theme = Theme(
        id = "diwali", nameRes = R.string.diwali, icon = "✦",
        accent = 0xffffc66c.toInt(), background = BackgroundId.TILES,
        sky = 0xff17131d.toInt(), tileA = 0xff302839.toInt(), tileB = 0xff26232e.toInt(),
        ball = BallStyle(BallMaterial.FLAME, BallShape.CIRCLE,
            intArrayOf(0xfffffff2.toInt(),0xffffd16b.toInt(),0xffed7923.toInt(),0xff632209.toInt()),
            0xffffa841.toInt(), 4.2f),
        pad = PadStyle(PadShape.PLATE,
            intArrayOf(0xffb98340.toInt(),0xff9b6941.toInt(),0xffd4a45c.toInt()),
            corner=17f, thickness=14f, edge=0xffffd18b.toInt()),
        trail = TrailStyle(intArrayOf(0xfffff1b1.toInt(),0xffffb13b.toInt(),0xffed682c.toInt(),0xff933b20.toInt())),
        particle = ParticleStyle(ParticleKind.STARS,intArrayOf(0xffffdb83.toInt(),0xffffae48.toInt(),0xfffff0bb.toInt())),
        camera = CameraStyle.CINEMATIC
    )
}
