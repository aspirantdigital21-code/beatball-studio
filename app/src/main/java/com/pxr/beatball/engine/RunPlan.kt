package com.pxr.beatball.engine

enum class MusicalScale { MAJOR, MINOR, SUSPENDED }
enum class Rhythm { EVEN, SYNCOPATED, BUSY, SPACED }
enum class SceneFloor {
    TILES, MARBLE, NEON_GRID, STARFIELD, SOFT_WAVES, RANGOLI, BUBBLES,
    STUDIO_WALL, PURPLE_TILES, SPEAKER_WALL
}

enum class Motion { BOUNCE, RAIL, CHUTE, LADDER }
enum class ScenePalette(val sky: Int, val tileA: Int, val tileB: Int, val accent: Int) {
    WORKSHOP(0xff211c1a.toInt(), 0xff574437.toInt(), 0xff75604a.toInt(), 0xfffac591.toInt()),
    AURORA(0xff0d2130.toInt(), 0xff245168.toInt(), 0xff213d55.toInt(), 0xff7ce4dc.toInt()),
    ARCADE(0xff210d2d.toInt(), 0xff493461.toInt(), 0xff381940.toInt(), 0xffee82fa.toInt()),
    PORCELAIN(0xff3e4950.toInt(), 0xff697d84.toInt(), 0xff8d9da0.toInt(), 0xfff4ece0.toInt()),
    SUNSET(0xff281724.toInt(), 0xff693e4e.toInt(), 0xff4d2b40.toInt(), 0xffff9d68.toInt()),
    MIDNIGHT(0xff233354.toInt(), 0xff364c78.toInt(), 0xff223252.toInt(), 0xff5ce1ff.toInt()),
    BLUSH(0xfff0dbd8.toInt(), 0xfff5e3e0.toInt(), 0xffe8ceca.toInt(), 0xffe8845a.toInt()),
    VIOLET(0xff3b3e4c.toInt(), 0xff7846d4.toInt(), 0xff464a5b.toInt(), 0xffc49bff.toInt()),
    NEON_POP(0xff5a6073.toInt(), 0xff697085.toInt(), 0xff545b6e.toInt(), 0xff58ff7a.toInt())
}
enum class MarbleLook { CHROME, JADE, AMBER, OPAL, POKE, SWIRL, RUBY, GLASS }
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
