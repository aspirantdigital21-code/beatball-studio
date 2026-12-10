package com.pxr.beatball.engine

enum class MusicalScale { MAJOR, MINOR, SUSPENDED }
enum class Rhythm { EVEN, SYNCOPATED, BUSY, SPACED }
enum class SceneFloor { TILES, MARBLE, NEON_GRID, STARFIELD, SOFT_WAVES, RANGOLI, BUBBLES }

data class PlannedScene(
    val instrument: Instrument,
    val rhythm: Rhythm,
    val path: PathStyle,
    val floor: SceneFloor,
    val transpose: Int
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
