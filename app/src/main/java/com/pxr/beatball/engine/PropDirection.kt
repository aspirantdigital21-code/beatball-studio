package com.pxr.beatball.engine

/** Approved, immutable art direction. No coordinates or executable code from the model. */
data class PropDirection(
    val kind: Kind, val density: Density, val arrangement: Arrangement, val finish: Finish
) {
    enum class Kind { NONE, SPEAKERS, FIGURINES, MIXED }
    enum class Density(val spacing: Float) { SPARSE(5.6f), BALANCED(4.0f) }
    enum class Arrangement { LEFT, RIGHT, ALTERNATING }
    enum class Finish(val colorA: Int,val colorB: Int) {
        BRASS(0xffc4a16a.toInt(),0xff8d7552.toInt()),
        GRAPHITE(0xff454b56.toInt(),0xff677382.toInt()),
        PORCELAIN(0xffd9dedc.toInt(),0xff9cb5c3.toInt()),
        NEON(0xff527db8.toInt(),0xff9965ba.toInt())
    }
}
