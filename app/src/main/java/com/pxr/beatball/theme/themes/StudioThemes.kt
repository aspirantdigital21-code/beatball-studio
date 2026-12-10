package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.styles.CameraStyle
import com.pxr.beatball.theme.styles.PadShape

object StudioThemes {
    val glassGarden = BubbleDream.theme.copy(
        id = "glass_garden", nameRes = R.string.theme_glass_garden, icon = "◇",
        accent = 0xffb5efb1.toInt(), background = BackgroundId.MARBLE,
        sky = 0xff132c2b.toInt(), tileA = 0xff2a6155.toInt(), tileB = 0xff427a6d.toInt(),
        pad = BubbleDream.theme.pad.copy(
            shape = PadShape.PETAL,
            colors = intArrayOf(0xff81cfab.toInt(), 0xffcae4b2.toInt(), 0xff78b5b4.toInt()),
            edge = 0xffe5ffd4.toInt()
        )
    )

    val pinball = Action.theme.copy(
        id = "pinball", nameRes = R.string.theme_pinball, icon = "✦",
        accent = 0xffff7fc9.toInt(), background = BackgroundId.NEON_GRID,
        sky = 0xff19152d.toInt(), tileA = 0xff292247.toInt(), tileB = 0xff42305d.toInt(),
        pad = Action.theme.pad.copy(
            shape = PadShape.PLATE,
            colors = intArrayOf(0xffee438f.toInt(), 0xff55cddf.toInt(), 0xffffc35c.toInt()),
            edge = 0xffffc3ed.toInt(), squash = .18f
        )
    )

    val orbit = BubbleDream.theme.copy(
        id = "orbit", nameRes = R.string.theme_orbit, icon = "◉",
        accent = 0xffa4aaff.toInt(), background = BackgroundId.STARFIELD,
        sky = 0xff10132f.toInt(), tileA = 0xff23294a.toInt(), tileB = 0xff373d68.toInt(),
        pad = BubbleDream.theme.pad.copy(
            shape = PadShape.HEXAGON,
            colors = intArrayOf(0xff6777dd.toInt(), 0xffad82d5.toInt(), 0xff80d2ef.toInt()),
            edge = 0xffcbcaff.toInt()
        ),
        camera = CameraStyle.CINEMATIC
    )
}
