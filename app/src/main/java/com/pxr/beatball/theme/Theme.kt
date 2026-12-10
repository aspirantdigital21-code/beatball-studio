package com.pxr.beatball.theme

import com.pxr.beatball.theme.styles.*

enum class BackgroundId { TILES, MARBLE, NEON_GRID, STARFIELD, SOFT_WAVES, RANGOLI, BUBBLES }
data class Theme(
    val id: String, val nameRes: Int, val icon: String, val accent: Int,
    val background: BackgroundId, val sky: Int, val tileA: Int, val tileB: Int,
    val ball: BallStyle, val pad: PadStyle, val trail: TrailStyle,
    val particle: ParticleStyle, val camera: CameraStyle
)
