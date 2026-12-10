package com.pxr.beatball.render3d

import kotlin.math.*

/** Wall-mounted instrument contact in XY; Z is the common depth of the marble and keys. */
internal object Contact3D {
    const val DEPTH = .88f
    fun angle(degrees: Float): Float {
        val wrapped = ((degrees + 90f) % 180f + 180f) % 180f - 90f
        return wrapped.coerceIn(-60f, 60f)
    }
    fun nx(degrees: Float) = -sin(degrees * PI / 180).toFloat()
    fun ny(degrees: Float) = cos(degrees * PI / 180).toFloat()
    fun spin(x: Float, y: Float) = ((x + y) * 145f) % 360f
    private val phi = ((1 + sqrt(5.0)) / 2).toFloat()
    private val norm = sqrt(1f + phi * phi)
    private val crystal = floatArrayOf(
        -1f,phi,0f, 1f,phi,0f, -1f,-phi,0f, 1f,-phi,0f,
        0f,-1f,phi, 0f,1f,phi, 0f,-1f,-phi, 0f,1f,-phi,
        phi,0f,-1f, phi,0f,1f, -phi,0f,-1f, -phi,0f,1f
    )
    /** Support distance of the actual rotating icosahedron, or radius for a sphere. */
    fun support(radius: Float, gem: Boolean, rotation: Float, normalX: Float, normalY: Float): Float {
        if (!gem) return radius
        val a = rotation * PI / 180
        val c = cos(a).toFloat(); val s = sin(a).toFloat()
        val x = normalX*c + normalY*s; val y = -normalX*s + normalY*c
        var best = 0f
        for (i in crystal.indices step 3) best=max(best, abs(crystal[i]*x+crystal[i+1]*y))
        return radius * best / norm
    }
    fun padOffset(ballSupport: Float, padSupport: Float, recoil: Float) =
        ballSupport + padSupport + recoil
    fun recoil(age: Double, strength: Double): Float =
        if (age in 0.0..0.36) (.065 * strength * exp(-9*age) * sin(28*age)).toFloat() else 0f
    fun railDepth(radius: Float, lateral: Float, railRadius: Float): Float =
        DEPTH - sqrt(max(0f, radius*radius-lateral*lateral)) - railRadius
}
