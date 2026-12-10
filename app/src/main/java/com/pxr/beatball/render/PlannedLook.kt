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
    val background = BackgroundRegistry.create(
        BackgroundId.valueOf(scene.floor.name),
        base.copy(sky = sky, tileA = scene.palette.tileA, tileB = scene.palette.tileB, accent = scene.palette.accent)
    )
    val framing = scene.framing.scale
    val marble = BallRenderer(
        when (scene.marble) {
            MarbleLook.POKE -> BallStyle(
                BallMaterial.POKE, BallShape.CIRCLE,
                intArrayOf(0xffffffff.toInt(), 0xffe6322c.toInt(), 0xff22242c.toInt()),
                scene.palette.accent, radius = 18f, sizePulse = .035f
            )
            MarbleLook.SWIRL -> BallStyle(
                BallMaterial.SWIRL, BallShape.CIRCLE,
                intArrayOf(0xff2d384c.toInt(), 0xff111622.toInt(), 0xff080b12.toInt()),
                scene.palette.accent, radius = 18f, sizePulse = .04f
            )
            MarbleLook.RUBY -> BallStyle(
                BallMaterial.RUBY, BallShape.CIRCLE,
                intArrayOf(0xffffc4dc.toInt(), 0xffff387c.toInt(), 0xff9e1142.toInt(), 0xff48071f.toInt()),
                0xffff458a.toInt(), radius = 17.5f, sizePulse = .045f
            )
            MarbleLook.GLASS -> BallStyle(
                BallMaterial.GLASS, BallShape.CIRCLE,
                intArrayOf(0xccffffff.toInt(), 0x44c4d8ff, 0x227090d8, 0x88b4c4e8.toInt()),
                scene.palette.accent, radius = 18.5f, sizePulse = .025f
            )
            MarbleLook.EMBER_GLASS -> BallStyle(
                BallMaterial.EMBER_GLASS, BallShape.CIRCLE,
                intArrayOf(0xffffb870.toInt(), 0xffff4c1c.toInt(), 0xffb81c0c.toInt(), 0xff4a0a06.toInt()),
                0xffff5824.toInt(), radius = 18f, sizePulse = .04f
            )
            MarbleLook.RAINBOW -> BallStyle(
                BallMaterial.RAINBOW_MARBLE, BallShape.CIRCLE,
                intArrayOf(0x99ffffff.toInt(), 0x4438d86c, 0x4436a6ff, 0x88ff4c4c.toInt()),
                scene.palette.accent, radius = 18f, sizePulse = .03f
            )
            else -> BallStyle(
                BallMaterial.GLOSSY, BallShape.CIRCLE,
                when (scene.marble) {
                    MarbleLook.CHROME -> intArrayOf(0xfffcffff.toInt(), 0xffa2b6c7.toInt(), 0xff232f46.toInt())
                    MarbleLook.JADE -> intArrayOf(0xffe0ffe2.toInt(), 0xff45b78d.toInt(), 0xff0c3d34.toInt())
                    MarbleLook.AMBER -> intArrayOf(0xfffff4c5.toInt(), 0xfff69e3e.toInt(), 0xff641c11.toInt())
                    else -> intArrayOf(0xfffffbff.toInt(), 0xffb8a5df.toInt(), 0xff55537b.toInt())
                },
                scene.palette.accent, radius = 16.5f, sizePulse = .02f
            )
        }
    )
}
