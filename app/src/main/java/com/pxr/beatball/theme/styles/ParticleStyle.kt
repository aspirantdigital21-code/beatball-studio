package com.pxr.beatball.theme.styles

enum class ParticleKind { CIRCLES, HEARTS, BUBBLES, SPARKS, PETALS, STARS, GLYPH, NONE }
data class ParticleStyle(val kind: ParticleKind, val colors: IntArray, val glyph: String = "✦", val count: Int = 12, val lifetime: Double = .64)
