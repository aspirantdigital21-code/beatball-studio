package com.pxr.beatball.render

import com.pxr.beatball.engine.MarbleLook
import com.pxr.beatball.engine.PlannedScene
import com.pxr.beatball.render.backgrounds.BackgroundRegistry
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.styles.BallMaterial
import com.pxr.beatball.theme.styles.BallShape
import com.pxr.beatball.theme.styles.BallStyle

internal class PlannedLook(scene: PlannedScene, base: Theme) {
    val sky = scene.palette.sky
    val background = BackgroundRegistry.create(BackgroundId.valueOf(scene.floor.name), base.copy(
        sky = sky, tileA = scene.palette.tileA, tileB = scene.palette.tileB, accent = scene.palette.accent
    ))
    val framing = scene.framing.scale
    val marble = BallRenderer(BallStyle(
        BallMaterial.GLOSSY, BallShape.CIRCLE,
        when (scene.marble) {
            MarbleLook.CHROME -> intArrayOf(0xfffcffff.toInt(), 0xffa2b6c7.toInt(), 0xff232f46.toInt())
            MarbleLook.JADE -> intArrayOf(0xffe0ffe2.toInt(), 0xff45b78d.toInt(), 0xff0c3d34.toInt())
            MarbleLook.AMBER -> intArrayOf(0xfffff4c5.toInt(), 0xfff69e3e.toInt(), 0xff641c11.toInt())
            MarbleLook.OPAL -> intArrayOf(0xfffffbff.toInt(), 0xffb8a5df.toInt(), 0xff55537b.toInt())
        },
        scene.palette.accent, radius = 16f, sizePulse = 0f
    ))
}
