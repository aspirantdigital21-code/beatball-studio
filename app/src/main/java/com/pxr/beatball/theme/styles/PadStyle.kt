package com.pxr.beatball.theme.styles

enum class PadShape {
    ROUNDED, PLATE, PILL, HEXAGON, PETAL, MECHANICAL, ROCK, TUBE,
    PIANO_BAR, NEON_CYLINDER, DRUM_DISC, BOOMWHACKER
}
data class PadStyle(
    val shape: PadShape, val colors: IntArray, val corner: Float = 12f,
    val thickness: Float = 13f, val alpha: Int = 255, val edge: Int,
    val squash: Float = .22f,
    val etched: Boolean = false
)
