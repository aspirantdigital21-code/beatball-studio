package com.pxr.beatball.theme.themes

import com.pxr.beatball.R
import com.pxr.beatball.theme.BackgroundId
import com.pxr.beatball.theme.Theme
import com.pxr.beatball.theme.styles.*

/** Exact themes derived 1:1 from all 9 uploaded reference videos. */
object StudioThemes {
    /** Ref 1 (video_1): Pop Toy Studio — warm taupe studio wall with shelf figurines, Pokéball, chrome/pastel bumpers. */
    val popToyStudio = Theme(
        id = "pop_neon", nameRes = R.string.theme_pop_neon, icon = "◉",
        accent = 0xff58ff7a.toInt(), background = BackgroundId.TOY_WALL,
        sky = 0xffc6bab3.toInt(), tileA = 0xffd1c5be.toInt(), tileB = 0xffbab0a8.toInt(),
        ball = BallStyle(
            BallMaterial.POKE, BallShape.CIRCLE,
            intArrayOf(0xffffffff.toInt(), 0xffe6322c.toInt(), 0xff22242c.toInt()),
            0xffff6e5c.toInt(), glowRadius = 2.2f, radius = 18.5f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.DRUM_DISC,
            intArrayOf(0xff84f29c.toInt(), 0xffff86b8.toInt(), 0xff9d88ff.toInt(), 0xff58c9ff.toInt()),
            corner = 12f, thickness = 16f, edge = 0xffffffff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0x88ffffff.toInt(), 0x66ff644e, 0x4484f29c), length = 18, width = 6.5f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xff84f29c.toInt(), 0xffff86b8.toInt(), 0xffffd854.toInt()), count = 9, lifetime = .44),
        camera = CameraStyle.CINEMATIC
    )

    /** Ref 2 (video_2): Neon Speakers — muted slate-indigo wall, beat-reactive 3D speakers, ruby crystal gem, neon bars. */
    val neonSpeakers = Theme(
        id = "neon_speakers", nameRes = R.string.theme_neon_speakers, icon = "♫",
        accent = 0xff4ce8ff.toInt(), background = BackgroundId.SPEAKER_WALL,
        sky = 0xff5c637a.toInt(), tileA = 0xff6a728c.toInt(), tileB = 0xff545b72.toInt(),
        ball = BallStyle(
            BallMaterial.RUBY, BallShape.CIRCLE,
            intArrayOf(0xffffc8de.toInt(), 0xffff3878.toInt(), 0xffa61042.toInt(), 0xff4a061e.toInt()),
            0xffff4286.toInt(), glowRadius = 3.0f, radius = 17.5f, sizePulse = .05f
        ),
        pad = PadStyle(
            PadShape.PIANO_BAR,
            intArrayOf(0xff42e8ff.toInt(), 0xff6bff45.toInt(), 0xffffe03b.toInt(), 0xffff549a.toInt(), 0xffff5d45.toInt()),
            corner = 7f, thickness = 14f, edge = 0xff72f6ff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xffffd6ea.toInt(), 0xffff4286.toInt(), 0xff4ce8ff.toInt()), length = 30, width = 8.5f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xff4ce8ff.toInt(), 0xffff549a.toInt(), 0xffffe03b.toInt()), count = 13, lifetime = .46),
        camera = CameraStyle.AGGRESSIVE
    )

    /** Ref 3 (video_3): Midnight Slate "Faded" — deep royal navy wall, obsidian swirl-logo orb, cyan/white/lilac neon pads. */
    val midnightSlate = Theme(
        id = "midnight_slate", nameRes = R.string.theme_midnight_slate, icon = "◐",
        accent = 0xff5ce1ff.toInt(), background = BackgroundId.STUDIO_WALL,
        sky = 0xff25395e.toInt(), tileA = 0xff3b5280.toInt(), tileB = 0xff233457.toInt(),
        ball = BallStyle(
            BallMaterial.SWIRL, BallShape.CIRCLE,
            intArrayOf(0xff2c384e.toInt(), 0xff101624.toInt(), 0xff080b12.toInt()),
            0xffffd26b.toInt(), glowRadius = 3.2f, radius = 18.5f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.NEON_CYLINDER,
            intArrayOf(0xff67e8ff.toInt(), 0xffffffff.toInt(), 0xffb69cff.toInt(), 0xff4df5d8.toInt()),
            corner = 10f, thickness = 14f, edge = 0xff8cf2ff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xffffffff.toInt(), 0xff6ee7ff.toInt(), 0xff3c78d8.toInt()), length = 26, width = 8f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xffffffff.toInt(), 0xff6ee7ff.toInt(), 0xffffd87c.toInt()), count = 11, lifetime = .44),
        camera = CameraStyle.CINEMATIC
    )

    /** Ref 4 (video_4): Dark Charcoal Neon Pipes — sleek dark matte wall, fiery red-orange glass orb, neon cylinders. */
    val darkNeonPipes = Theme(
        id = "dark_neon_pipes", nameRes = R.string.theme_dark_neon_pipes, icon = "●",
        accent = 0xff32ff5c.toInt(), background = BackgroundId.STUDIO_WALL,
        sky = 0xff4b4e54.toInt(), tileA = 0xff5c6068.toInt(), tileB = 0xff45484e.toInt(),
        ball = BallStyle(
            BallMaterial.EMBER_GLASS, BallShape.CIRCLE,
            intArrayOf(0xffffb870.toInt(), 0xffff4c1c.toInt(), 0xffb81c0c.toInt(), 0xff4a0a06.toInt()),
            0xffff5824.toInt(), glowRadius = 3.1f, radius = 18.5f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.NEON_CYLINDER,
            intArrayOf(0xff2eff4a.toInt(), 0xffffe82b.toInt(), 0xff24f0ff.toInt(), 0xfff238ff.toInt(), 0xffff9e24.toInt(), 0xffffffff.toInt()),
            corner = 12f, thickness = 16f, edge = 0xffffffff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xffffd490.toInt(), 0xffff5420.toInt(), 0x66ff3010), length = 24, width = 8f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xff2eff4a.toInt(), 0xffffe82b.toInt(), 0xfff238ff.toInt()), count = 11, lifetime = .45),
        camera = CameraStyle.CINEMATIC
    )

    /** Ref 5 (video_5): Blush Marimba Ringtone — warm pastel blush wall, clear blue-swirl glass marble, wood/gold bars. */
    val blushMarimba = Theme(
        id = "blush_marimba", nameRes = R.string.theme_blush_marimba, icon = "♪",
        accent = 0xffe87a5a.toInt(), background = BackgroundId.STUDIO_WALL,
        sky = 0xfff2dedb.toInt(), tileA = 0xfff6e5e2.toInt(), tileB = 0xffe9d0cc.toInt(),
        ball = BallStyle(
            BallMaterial.GLASS, BallShape.CIRCLE,
            intArrayOf(0xaaffffff.toInt(), 0x44a6c8ff, 0x337090d8, 0x88b4c4e8.toInt()),
            0xffffa080.toInt(), glowRadius = 1.8f, radius = 19f, sizePulse = .025f
        ),
        pad = PadStyle(
            PadShape.PIANO_BAR,
            intArrayOf(0xffd29f6a.toInt(), 0xffbd8352.toInt(), 0xffe7c288.toInt(), 0xfff0e6de.toInt()),
            corner = 7f, thickness = 14f, edge = 0xffffd89c.toInt(), squash = .15f
        ),
        trail = TrailStyle(intArrayOf(0x70ffffff, 0x55ffb888, 0x33e08a6c), length = 18, width = 6f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xffffd8a8.toInt(), 0xffe88d67.toInt(), 0xffffffff.toInt()), count = 7, lifetime = .48),
        camera = CameraStyle.SOFT
    )

    /** Ref 6 (video_6): Boomwhackers Rainbow Wall — light concrete grid wall, rainbow swirl marble, vibrant hollow tubes. */
    val boomwhackers = Theme(
        id = "boomwhackers", nameRes = R.string.theme_boomwhackers, icon = "▥",
        accent = 0xff36d86c.toInt(), background = BackgroundId.CONCRETE_GRID,
        sky = 0xffb8bbbf.toInt(), tileA = 0xffc6c8cb.toInt(), tileB = 0xffb2b5b9.toInt(),
        ball = BallStyle(
            BallMaterial.RAINBOW_MARBLE, BallShape.CIRCLE,
            intArrayOf(0x99ffffff.toInt(), 0x4438d86c, 0x4436a6ff, 0x88ff4c4c.toInt()),
            0xff52ff98.toInt(), glowRadius = 1.9f, radius = 18.5f, sizePulse = .03f
        ),
        pad = PadStyle(
            PadShape.BOOMWHACKER,
            intArrayOf(
                0xffe83838.toInt(), // Red
                0xffff8426.toInt(), // Orange
                0xfff7dc2e.toInt(), // Yellow
                0xff29cc52.toInt(), // Green
                0xff26b8e8.toInt(), // Cyan
                0xff4668f0.toInt(), // Blue
                0xff8f48e8.toInt(), // Purple
                0xffe846a8.toInt()  // Magenta
            ),
            corner = 14f, thickness = 16f, edge = 0xffffffff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0x77ffffff, 0x5536d86c, 0x4426b8e8), length = 18, width = 6.5f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xffe83838.toInt(), 0xfff7dc2e.toInt(), 0xff29cc52.toInt(), 0xff8f48e8.toInt()), count = 10, lifetime = .45),
        camera = CameraStyle.CINEMATIC
    )

    /** Ref 7 (video_7): Cobalt Fire Tiles — royal blue & dark slate grout tiles, blazing fireball + intense fire ribbon, curved keys flashing white. */
    val cobaltFireTiles = Theme(
        id = "cobalt_fire_tiles", nameRes = R.string.theme_cobalt_fire_tiles, icon = "🔥",
        accent = 0xffffa638.toInt(), background = BackgroundId.PURPLE_TILES,
        sky = 0xff353a46.toInt(), tileA = 0xff4273c8.toInt(), tileB = 0xff3a3f4c.toInt(),
        ball = BallStyle(
            BallMaterial.FLAME, BallShape.CIRCLE,
            intArrayOf(0xfffff8d4.toInt(), 0xffffc442.toInt(), 0xffed5b18.toInt(), 0xff5a1608.toInt()),
            0xffff9224.toInt(), glowRadius = 3.8f, radius = 18.5f, sizePulse = .045f
        ),
        pad = PadStyle(
            PadShape.MECHANICAL,
            intArrayOf(0xff7d947b.toInt(), 0xffbaa66b.toInt(), 0xff8e758a.toInt(), 0xff6e7b94.toInt()),
            corner = 6f, thickness = 10f, edge = 0xffffffff.toInt(), squash = .18f
        ),
        trail = TrailStyle(intArrayOf(0xfffff5be.toInt(), 0xffffb234.toInt(), 0xfff25216.toInt(), 0xffa61d14.toInt()), length = 44, width = 13.5f, additive = true),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xfffff2a6.toInt(), 0xffffa832.toInt(), 0xfff24816.toInt()), count = 14, lifetime = .48),
        camera = CameraStyle.CINEMATIC
    )

    /** Ref 8 (video_8): Sage Glass Tiles — sage green & periwinkle beveled tiles, crystal clear glass marble, frosted glass mechanical keys. */
    val sageGlassTiles = Theme(
        id = "sage_glass_tiles", nameRes = R.string.theme_sage_glass_tiles, icon = "❖",
        accent = 0xff9ed6d0.toInt(), background = BackgroundId.PURPLE_TILES,
        sky = 0xff5e6d7a.toInt(), tileA = 0xff749b98.toInt(), tileB = 0xff727ea8.toInt(),
        ball = BallStyle(
            BallMaterial.GLASS, BallShape.CIRCLE,
            intArrayOf(0xccffffff.toInt(), 0x44d8f2f0, 0x227894a8, 0x88b4c8d4.toInt()),
            0xffeefaff.toInt(), glowRadius = 1.6f, radius = 19.5f, sizePulse = .02f
        ),
        pad = PadStyle(
            PadShape.MECHANICAL,
            intArrayOf(0xfff2e8a2.toInt(), 0xffa6ccd0.toInt(), 0xffb79cb5.toInt(), 0xff8da3be.toInt()),
            corner = 6f, thickness = 10f, alpha = 212, edge = 0xffffffff.toInt(), squash = .18f
        ),
        trail = TrailStyle(intArrayOf(0x45ffffff, 0x22b8e4e0), length = 10, width = 4.5f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xffffffff.toInt(), 0xffd6f4f0.toInt()), count = 5, lifetime = .38),
        camera = CameraStyle.SOFT
    )

    /** Ref 9 (video_9): Violet Ceramic Crystal — royal violet & charcoal grout tiles, crystal mirror glass marble, lavender/sky/blush/gold keys flashing white. */
    val violetCeramic = Theme(
        id = "violet_ceramic", nameRes = R.string.theme_violet_ceramic, icon = "◈",
        accent = 0xffc49bff.toInt(), background = BackgroundId.PURPLE_TILES,
        sky = 0xff3b3e4c.toInt(), tileA = 0xff8545df.toInt(), tileB = 0xff454957.toInt(),
        ball = BallStyle(
            BallMaterial.GLASS, BallShape.CIRCLE,
            intArrayOf(0xd4ffffff.toInt(), 0x44dfd2ff, 0x227868c8, 0x88b8a8f0.toInt()),
            0xffeae0ff.toInt(), glowRadius = 1.8f, radius = 19.5f, sizePulse = .025f
        ),
        pad = PadStyle(
            PadShape.MECHANICAL,
            intArrayOf(0xff9284e8.toInt(), 0xff8cb6ee.toInt(), 0xffd5a2cc.toInt(), 0xffd8c272.toInt()),
            corner = 6f, thickness = 10f, edge = 0xffffffff.toInt(), squash = .18f
        ),
        trail = TrailStyle(intArrayOf(0x48ffffff, 0x28c8b4ff), length = 12, width = 5f, additive = false),
        particle = ParticleStyle(ParticleKind.STARS, intArrayOf(0xffffffff.toInt(), 0xffd8c2ff.toInt(), 0xffffb8e6.toInt()), count = 6, lifetime = .42),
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

    /** Premium Template: Warm Acoustic Walnut Wood Slats studio wall, brass/gold piano bars, crystal glass marble. */
    val acousticWalnut = Theme(
        id = "acoustic_walnut", nameRes = R.string.theme_acoustic_walnut, icon = "▤",
        accent = 0xfff5c06b.toInt(), background = BackgroundId.WOOD_SLATS,
        sky = 0xff3b2a1e.toInt(), tileA = 0xff8c6240.toInt(), tileB = 0xff5e3f27.toInt(),
        ball = BallStyle(
            BallMaterial.GLASS, BallShape.CIRCLE,
            intArrayOf(0xd4ffffff.toInt(), 0x55ffe0a8, 0x22c88e48, 0x88e8c892.toInt()),
            0xffffd282.toInt(), glowRadius = 2.0f, radius = 18.5f, sizePulse = .03f
        ),
        pad = PadStyle(
            PadShape.PIANO_BAR,
            intArrayOf(0xffe5b869.toInt(), 0xffc7944a.toInt(), 0xfff4d69c.toInt(), 0xffd6a662.toInt()),
            corner = 7f, thickness = 14f, edge = 0xffffe6b2.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0x66ffffff, 0x44ffd282), length = 14, width = 5f, additive = false),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xffffe2a8.toInt(), 0xfff5b858.toInt(), 0xffffffff.toInt()), count = 10, lifetime = .44),
        camera = CameraStyle.CINEMATIC
    )

    /** Premium Template: 3D Obsidian Honeycomb Wall with gold accents, glowing ember orb, mixed neon cylinders. */
    val honeycombGold = Theme(
        id = "honeycomb_gold", nameRes = R.string.theme_honeycomb_gold, icon = "⬡",
        accent = 0xffffc842.toInt(), background = BackgroundId.HEX_HONEYCOMB,
        sky = 0xff161820.toInt(), tileA = 0xff222632.toInt(), tileB = 0xff12141c.toInt(),
        ball = BallStyle(
            BallMaterial.EMBER_GLASS, BallShape.CIRCLE,
            intArrayOf(0xffffefc2.toInt(), 0xffffa62b.toInt(), 0xffcc5a10.toInt(), 0xff4a1a05.toInt()),
            0xffffc238.toInt(), glowRadius = 3.0f, radius = 18f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.NEON_CYLINDER,
            intArrayOf(0xffffc842.toInt(), 0xff3ee8ff.toInt(), 0xffff6e42.toInt(), 0xfff5f0e2.toInt()),
            corner = 10f, thickness = 15f, edge = 0xffffdf82.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xfffff0ba.toInt(), 0xffffb838.toInt(), 0x66ff6c18), length = 22, width = 7f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xffffd85c.toInt(), 0xffff8838.toInt(), 0xffffffff.toInt()), count = 12, lifetime = .46),
        camera = CameraStyle.CINEMATIC
    )

    /** Premium Template: Minimalist ASMR Pastel Terrazzo Wall, opal pearl marble, mint/peach/lilac piano bars. */
    val pastelTerrazzo = Theme(
        id = "pastel_terrazzo", nameRes = R.string.theme_pastel_terrazzo, icon = "◌",
        accent = 0xff6fd6b8.toInt(), background = BackgroundId.TERRAZZO,
        sky = 0xfff3eee6.toInt(), tileA = 0xfff6f2ea.toInt(), tileB = 0xffd8c7b8.toInt(),
        ball = BallStyle(
            BallMaterial.PEARL, BallShape.CIRCLE,
            intArrayOf(0xffffffff.toInt(), 0xffe4d8f5.toInt(), 0xffb8d8e8.toInt()),
            0xff7ce8c8.toInt(), glowRadius = 2.0f, radius = 18.5f, sizePulse = .03f
        ),
        pad = PadStyle(
            PadShape.PIANO_BAR,
            intArrayOf(0xff7edcc0.toInt(), 0xffffb296.toInt(), 0xffc6aef2.toInt(), 0xffffdf8c.toInt()),
            corner = 8f, thickness = 14f, edge = 0xffffffff.toInt(), squash = .15f
        ),
        trail = TrailStyle(intArrayOf(0x60ffffff, 0x407edcc0), length = 14, width = 5f, additive = false),
        particle = ParticleStyle(ParticleKind.CIRCLES, intArrayOf(0xff7edcc0.toInt(), 0xffffb296.toInt(), 0xffc6aef2.toInt()), count = 8, lifetime = .44),
        camera = CameraStyle.SOFT
    )

    /** Premium Template: Brushed Metallic Cyber Chevron Wall, glowing cyan swirl orb, magenta/cyan drum discs. */
    val cyberChevron = Theme(
        id = "cyber_chevron", nameRes = R.string.theme_cyber_chevron, icon = "❖",
        accent = 0xff2ef2ff.toInt(), background = BackgroundId.CYBER_CHEVRON,
        sky = 0xff141826.toInt(), tileA = 0xff22283c.toInt(), tileB = 0xff171c2c.toInt(),
        ball = BallStyle(
            BallMaterial.SWIRL, BallShape.CIRCLE,
            intArrayOf(0xff1e2a42.toInt(), 0xff0d1220.toInt(), 0xff060810.toInt()),
            0xff2ef2ff.toInt(), glowRadius = 3.2f, radius = 18f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.DRUM_DISC,
            intArrayOf(0xff2ef2ff.toInt(), 0xffff3ec8.toInt(), 0xff8a5cff.toInt(), 0xff4eff9c.toInt()),
            corner = 10f, thickness = 14f, edge = 0xff8cf8ff.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0xffffffff.toInt(), 0xff2ef2ff.toInt(), 0xffff3ec8.toInt()), length = 24, width = 7.5f),
        particle = ParticleStyle(ParticleKind.SPARKS, intArrayOf(0xff2ef2ff.toInt(), 0xffff3ec8.toInt(), 0xffffffff.toInt()), count = 12, lifetime = .45),
        camera = CameraStyle.CINEMATIC
    )

    /** Premium Template: Crystal Aqua Studio — shimmering aqua ruby-cut crystal gem, hollow sea-glass tubes. */
    val crystalAqua = Theme(
        id = "crystal_aqua", nameRes = R.string.theme_crystal_aqua, icon = "✦",
        accent = 0xff42e8d4.toInt(), background = BackgroundId.MARBLE,
        sky = 0xff142c36.toInt(), tileA = 0xff204958.toInt(), tileB = 0xff173744.toInt(),
        ball = BallStyle(
            BallMaterial.RUBY, BallShape.DIAMOND,
            intArrayOf(0xffd2fff8.toInt(), 0xff38e8d4.toInt(), 0xff127888.toInt(), 0xff083844.toInt()),
            0xff52fff0.toInt(), glowRadius = 2.8f, radius = 18f, sizePulse = .04f
        ),
        pad = PadStyle(
            PadShape.BOOMWHACKER,
            intArrayOf(0xff3ce8d4.toInt(), 0xff52b8ff.toInt(), 0xff88ffd8.toInt(), 0xff6a8eff.toInt()),
            corner = 12f, thickness = 15f, edge = 0xffd2fff8.toInt(), squash = .16f
        ),
        trail = TrailStyle(intArrayOf(0x88d2fff8.toInt(), 0x553ce8d4), length = 18, width = 6f, additive = false),
        particle = ParticleStyle(ParticleKind.STARS, intArrayOf(0xffffffff.toInt(), 0xff52fff0.toInt(), 0xff52b8ff.toInt()), count = 10, lifetime = .48),
        camera = CameraStyle.CINEMATIC
    )
}
