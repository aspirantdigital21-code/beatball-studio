package com.pxr.beatball.theme.styles

enum class BallMaterial {
    GLOSSY, GLASS, FLAME, CRYSTAL, NEON, PEARL, MOLTEN, LAVA,
    POKE, SWIRL, RUBY, EMBER_GLASS, RAINBOW_MARBLE
}
enum class BallShape { CIRCLE, HEART, STAR, DIAMOND }
data class BallStyle(
    val material: BallMaterial, val shape: BallShape, val colors: IntArray,
    val glow: Int, val glowRadius: Float = 3.8f, val radius: Float = 17f,
    val sizePulse: Float = .035f
)
