package com.pxr.beatball.engine

enum class MusicalScale { MAJOR, MINOR, SUSPENDED }
enum class Rhythm { EVEN, SYNCOPATED, BUSY, SPACED }
enum class SceneFloor {
    TILES, MARBLE, NEON_GRID, STARFIELD, SOFT_WAVES, RANGOLI, BUBBLES,
    STUDIO_WALL, PURPLE_TILES, SPEAKER_WALL, CONCRETE_GRID, TOY_WALL, WOOD_SLATS, HEX_HONEYCOMB, TERRAZZO, CYBER_CHEVRON
}

enum class Motion { BOUNCE, RAIL, CHUTE, LADDER }
enum class ScenePalette(val sky: Int, val tileA: Int, val tileB: Int, val accent: Int) {
    WORKSHOP(0xff211c1a.toInt(), 0xff574437.toInt(), 0xff75604a.toInt(), 0xfffac591.toInt()),
    AURORA(0xff0d2130.toInt(), 0xff245168.toInt(), 0xff213d55.toInt(), 0xff7ce4dc.toInt()),
    ARCADE(0xff210d2d.toInt(), 0xff493461.toInt(), 0xff381940.toInt(), 0xffee82fa.toInt()),
    PORCELAIN(0xff3e4950.toInt(), 0xff697d84.toInt(), 0xff8d9da0.toInt(), 0xfff4ece0.toInt()),
    SUNSET(0xff281724.toInt(), 0xff693e4e.toInt(), 0xff4d2b40.toInt(), 0xffff9d68.toInt()),
    MIDNIGHT(0xff25395e.toInt(), 0xff3b5280.toInt(), 0xff233457.toInt(), 0xff5ce1ff.toInt()),
    BLUSH(0xfff2dedb.toInt(), 0xfff6e5e2.toInt(), 0xffe9d0cc.toInt(), 0xffe87a5a.toInt()),
    VIOLET(0xff3b3e4c.toInt(), 0xff8545df.toInt(), 0xff454957.toInt(), 0xffc49bff.toInt()),
    NEON_POP(0xff5c637a.toInt(), 0xff6a728c.toInt(), 0xff545b72.toInt(), 0xff4ce8ff.toInt()),
    CHARCOAL_NEON(0xff4b4e54.toInt(), 0xff5c6068.toInt(), 0xff45484e.toInt(), 0xff32ff5c.toInt()),
    CONCRETE(0xffb8bbbf.toInt(), 0xffc6c8cb.toInt(), 0xffb2b5b9.toInt(), 0xff36d86c.toInt()),
    COBALT_FIRE(0xff353a46.toInt(), 0xff4273c8.toInt(), 0xff3a3f4c.toInt(), 0xffffa638.toInt()),
    SAGE_GLASS(0xff5e6d7a.toInt(), 0xff749b98.toInt(), 0xff727ea8.toInt(), 0xff9ed6d0.toInt()),
    TOY_STUDIO(0xffc6bab3.toInt(), 0xffd1c5be.toInt(), 0xffbab0a8.toInt(), 0xff58ff7a.toInt())
}
enum class MarbleLook { CHROME, JADE, AMBER, OPAL, POKE, SWIRL, RUBY, GLASS, EMBER_GLASS, RAINBOW }
enum class Framing(val scale: Float) { CLOSE(1.15f), FOLLOW(1f), WIDE(.79f) }
enum class MelodyContour { RISE, FALL, WAVE, CALL_RESPONSE }

data class PlannedScene(
    val instrument: Instrument,
    val rhythm: Rhythm,
    val path: PathStyle,
    val floor: SceneFloor,
    val transpose: Int,
    val motion: Motion = Motion.BOUNCE,
    val palette: ScenePalette = ScenePalette.WORKSHOP,
    val marble: MarbleLook = MarbleLook.CHROME,
    val framing: Framing = Framing.FOLLOW,
    val melody: MelodyContour = MelodyContour.WAVE,
    val notes: List<Int> = emptyList(),
    val chords: List<Int> = emptyList()
) {
    init { require(transpose in -7..7 && path != PathStyle.CLASSIC) }
}

data class RunPlan(
    val title: String,
    val bpm: Int,
    val rootMidi: Int,
    val scale: MusicalScale,
    val scenes: List<PlannedScene>
) {
    init {
        require(title.isNotBlank() && title.length <= 80)
        require(bpm in 65..160 && rootMidi in 48..72)
        require(scenes.size in 1..60)
    }
}
