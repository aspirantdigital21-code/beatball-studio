package com.pxr.beatball.theme

import com.pxr.beatball.theme.styles.*

enum class BackgroundId { TILES }
data class Theme(
    val id: String, val nameRes: Int, val icon: String, val accent: Int,
    val background: BackgroundId, val sky: Int, val tileA: Int, val tileB: Int,
    val ball: BallStyle, val pad: PadStyle, val trail: TrailStyle,
    val particle: ParticleStyle, val camera: CameraStyle
)
