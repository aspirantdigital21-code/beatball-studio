package com.pxr.beatball.theme.styles

enum class TrailKind { RIBBON, SPARKLE }
data class TrailStyle(
    val colors: IntArray, val length: Int = 46, val width: Float = 13f,
    val additive: Boolean = true, val kind: TrailKind = TrailKind.RIBBON
)
