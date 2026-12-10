package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.styles.*

object StudioThemes {
    val midnightSlate = Theme(
        id = "midnight_slate", nameRes = R.string.theme_midnight_slate, icon = "◐",
        accent = 0xff5ce1ff.toInt(), background = BackgroundId.STUDIO_WALL,
        sky = 0xff233354.toInt(), tileA = 0xff364c78.toInt(), tileB = 0xff223252.toInt(),
        ball = BallStyle(
            BallMaterial.SWIRL, BallShape.CIRCLE,
            intArrayOf(0xff2d384c.toInt(), 0xff111622.toInt(), 0xff080b12.toInt()),
            0xffffd26b.toInt(), glowRadius = 3.2f, radius = 18f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.NEON_CYLINDER,
            intArrayOf(0xff67e8ff.toInt(), 0xffffffff.toInt(), 0xff81a8ff.toInt(), 0xff4df5d8.toInt()),
            corner = 10f, thickness = 14f, edge = 0xff8cf2ff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xffffffff.toInt(), 0xff6ee7ff.toInt(), 0xff3c78d8.toInt()), length = 34, width = 9f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xffffffff.toInt(), 0xff6ee7ff.toInt(), 0xffffd87c.toInt()), count = 12, lifetime = .45),
        camera = CameraStyle.CINEMATIC
    )

    val blushMarimba = Theme(
        id = "blush_marimba", nameRes = R.string.theme_blush_marimba, icon = "♪",
        accent = 0xffe8845a.toInt(), background = BackgroundId.STUDIO_WALL,
        sky = 0xfff0dbd8.toInt(), tileA = 0xfff5e3e0.toInt(), tileB = 0xffe8ceca.toInt(),
        ball = BallStyle(
            BallMaterial.GLASS, BallShape.CIRCLE,
            intArrayOf(0x99ffffff.toInt(), 0x44a6c8ff, 0x337090d8, 0x88b4c4e8.toInt()),
            0xffffb48c.toInt(), glowRadius = 2.0f, radius = 19f, sizePulse = .025f
        ),
        pad = PadStyle(
            PadShape.PIANO_BAR,
            intArrayOf(0xffd6a56e.toInt(), 0xffc28755.toInt(), 0xffe8c28c.toInt(), 0xffeadfd6.toInt()),
            corner = 7f, thickness = 14f, edge = 0xffffd69c.toInt(), squash = .15f
        ),
        trail = TrailStyle(intArrayOf(0x88ffffff.toInt(), 0x66ffb888, 0x44e08a6c), length = 26, width = 7f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xffffd8a8.toInt(), 0xffe88d67.toInt(), 0xffffffff.toInt()), count = 8, lifetime = .55),
        camera = CameraStyle.SOFT
    )

    val violetCeramic = Theme(
        id = "violet_ceramic", nameRes = R.string.theme_violet_ceramic, icon = "◈",
        accent = 0xffc49bff.toInt(), background = BackgroundId.PURPLE_TILES,
        sky = 0xff3b3e4c.toInt(), tileA = 0xff7846d4.toInt(), tileB = 0xff464a5b.toInt(),
        ball = BallStyle(
            BallMaterial.GLASS, BallShape.CIRCLE,
            intArrayOf(0xbbffffff.toInt(), 0x44d6c4ff, 0x227868c8, 0x88b4a8f0.toInt()),
            0xffe6d4ff.toInt(), glowRadius = 2.1f, radius = 19f, sizePulse = .03f
        ),
        pad = PadStyle(
            PadShape.MECHANICAL,
            intArrayOf(0xfff7f4fc.toInt(), 0xffb3a6f4.toInt(), 0xffd5a2cc.toInt(), 0xff8eaef6.toInt()),
            corner = 6f, thickness = 10f, edge = 0xffffffff.toInt(), squash = .18f
        ),
        trail = TrailStyle(intArrayOf(0xccffffff.toInt(), 0x88c8b4ff.toInt(), 0x558462d8), length = 28, width = 7.5f, additive = false),
        particle = ParticleStyle(ParticleKind.STARS, intArrayOf(0xffffffff.toInt(), 0xffd8c2ff.toInt(), 0xffffb8e6.toInt()), count = 9, lifetime = .52),
        camera = CameraStyle.CINEMATIC
    )

    val neonSpeakers = Theme(
        id = "neon_speakers", nameRes = R.string.theme_neon_speakers, icon = "♫",
        accent = 0xff4ee8ff.toInt(), background = BackgroundId.SPEAKER_WALL,
        sky = 0xff5a6073.toInt(), tileA = 0xff697085.toInt(), tileB = 0xff545b6e.toInt(),
        ball = BallStyle(
            BallMaterial.RUBY, BallShape.CIRCLE,
            intArrayOf(0xffffc4dc.toInt(), 0xffff387c.toInt(), 0xff9e1142.toInt(), 0xff48071f.toInt()),
            0xffff458a.toInt(), glowRadius = 3.0f, radius = 17.5f, sizePulse = .05f
        ),
        pad = PadStyle(
            PadShape.PIANO_BAR,
            intArrayOf(0xff42e8ff.toInt(), 0xff70ff4d.toInt(), 0xffffd842.toInt(), 0xffff5ea8.toInt(), 0xff9d72ff.toInt()),
            corner = 7f, thickness = 14f, edge = 0xff72f6ff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xffffd6ea.toInt(), 0xffff458a.toInt(), 0xff4ee8ff.toInt()), length = 36, width = 9.5f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xff4ee8ff.toInt(), 0xffff5ea8.toInt(), 0xffffe854.toInt()), count = 14, lifetime = .48),
        camera = CameraStyle.AGGRESSIVE
    )

    val popNeonPipes = Theme(
        id = "pop_neon", nameRes = R.string.theme_pop_neon, icon = "◉",
        accent = 0xff58ff7a.toInt(), background = BackgroundId.STUDIO_WALL,
        sky = 0xffc4b8b1.toInt(), tileA = 0xffcfc3bc.toInt(), tileB = 0xffb8aca4.toInt(),
        ball = BallStyle(
            BallMaterial.POKE, BallShape.CIRCLE,
            intArrayOf(0xffffffff.toInt(), 0xffe6322c.toInt(), 0xff22242c.toInt()),
            0xffff6e5c.toInt(), glowRadius = 2.4f, radius = 18.5f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.NEON_CYLINDER,
            intArrayOf(0xff52ff6e.toInt(), 0xffe048ff.toInt(), 0xffff7838.toInt(), 0xff3ee2ff.toInt()),
            corner = 12f, thickness = 16f, edge = 0xffffffff.toInt(), squash = .17f
        ),
        trail = TrailStyle(intArrayOf(0xbbffffff.toInt(), 0x88ff644e.toInt(), 0x5552ff6e), length = 26, width = 8f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xff52ff6e.toInt(), 0xffe048ff.toInt(), 0xffff8242.toInt()), count = 11, lifetime = .48),
        camera = CameraStyle.CINEMATIC
    )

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
            shape = PadShape.DRUM_DISC,
            colors = intArrayOf(0xffee438f.toInt(), 0xff55cddf.toInt(), 0xffffc35c.toInt()),
            edge = 0xffffc3ed.toInt(), squash = .18f
        )
    )

    val orbit = BubbleDream.theme.copy(
        id = "orbit", nameRes = R.string.theme_orbit, icon = "◎",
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
