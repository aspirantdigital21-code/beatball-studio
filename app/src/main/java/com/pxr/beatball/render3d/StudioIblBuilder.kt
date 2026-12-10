package com.pxr.beatball.render3d

import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.Texture
import java.nio.ByteBuffer
import kotlin.math.*

/** Generates a real 7-level prefiltered 3-point studio softbox cubemap & SH irradiance for Filament PBR. */
internal object StudioIblBuilder {
    data class Bundle(val indirectLight: IndirectLight, val reflections: Texture)

    fun create(engine: Engine): Bundle {
        val baseSize = 64
        val levels = 7 // 64, 32, 16, 8, 4, 2, 1
        val tex = Texture.Builder()
            .width(baseSize)
            .height(baseSize)
            .levels(levels)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.RGBA8)
            .build(engine)

        for (level in 0 until levels) {
            val size = (baseSize shr level).coerceAtLeast(1)
            val roughness = level.toFloat() / (levels - 1).toFloat()
            val faceBytes = size * size * 4
            val buf = ByteBuffer.allocateDirect(faceBytes * 6)
            val offsets = IntArray(6) { it * faceBytes }

            for (face in 0 until 6) {
                for (y in 0 until size) {
                    val v = (2.0 * (y + 0.5) / size - 1.0)
                    for (x in 0 until size) {
                        val u = (2.0 * (x + 0.5) / size - 1.0)
                        val dir = cubemapDir(face, u, v)
                        val rgb = evalStudioEnv(dir[0], dir[1], dir[2], roughness)
                        buf.put((rgb[0].coerceIn(0f, 1f) * 255f).toInt().toByte())
                        buf.put((rgb[1].coerceIn(0f, 1f) * 255f).toInt().toByte())
                        buf.put((rgb[2].coerceIn(0f, 1f) * 255f).toInt().toByte())
                        buf.put(255.toByte())
                    }
                }
            }
            buf.flip()
            val desc = Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE)
            tex.setImage(engine, level, desc, offsets)
        }

        // Warm-neutral 3-band spherical harmonics matching overhead studio softbox + gentle bounce
        val sh = floatArrayOf(
            0.76f, 0.75f, 0.78f,
            0.22f, 0.21f, 0.23f,
            0.18f, 0.17f, 0.16f,
            -0.12f, -0.11f, -0.10f,
            0.06f, 0.06f, 0.05f,
            0.05f, 0.05f, 0.06f,
            0.09f, 0.08f, 0.08f,
            -0.04f, -0.04f, -0.04f,
            0.05f, 0.05f, 0.06f
        )

        val ibl = IndirectLight.Builder()
            .reflections(tex)
            .irradiance(3, sh)
            .intensity(34_000f)
            .build(engine)

        return Bundle(ibl, tex)
    }

    private fun cubemapDir(face: Int, u: Double, v: Double): FloatArray {
        val x: Double; val y: Double; val z: Double
        when (face) {
            0 -> { x = 1.0; y = -v; z = -u }   // +X
            1 -> { x = -1.0; y = -v; z = u }   // -X
            2 -> { x = u; y = 1.0; z = v }     // +Y
            3 -> { x = u; y = -1.0; z = -v }   // -Y
            4 -> { x = u; y = -v; z = 1.0 }    // +Z
            else -> { x = -u; y = -v; z = -1.0 } // -Z
        }
        val inv = (1.0 / sqrt(x * x + y * y + z * z)).toFloat()
        return floatArrayOf((x * inv).toFloat(), (y * inv).toFloat(), (z * inv).toFloat())
    }

    private fun evalStudioEnv(dx: Float, dy: Float, dz: Float, rough: Float): FloatArray {
        // Base studio cyclorama gradient (soft warm-grey horizon to cool ceiling)
        var r = 0.26f + 0.16f * (dy * 0.5f + 0.5f)
        var g = 0.26f + 0.16f * (dy * 0.5f + 0.5f)
        var b = 0.30f + 0.17f * (dy * 0.5f + 0.5f)

        val sharpness = (18f * (1f - rough * 0.88f)).coerceAtLeast(1.5f)

        // 1. Primary overhead-left-front studio softbox (creates crisp specular streak on gold & glass!)
        val k1 = (dx * -0.36f + dy * 0.62f + dz * 0.70f).coerceAtLeast(0f).pow(sharpness)
        r += k1 * 1.15f; g += k1 * 1.10f; b += k1 * 1.02f

        // 2. Right-side cool fill softbox (highlights right bevels of bars and cylinders)
        val k2 = (dx * 0.72f + dy * 0.24f + dz * 0.65f).coerceAtLeast(0f).pow(sharpness * 0.7f)
        r += k2 * 0.52f; g += k2 * 0.58f; b += k2 * 0.72f

        // 3. Top-front thin strip light (signature cinema-4D reflection bar on spheres & chrome!)
        val k3 = (dx * 0.05f + dy * 0.22f + dz * 0.97f).coerceAtLeast(0f).pow(sharpness * 1.6f)
        r += k3 * 0.70f; g += k3 * 0.72f; b += k3 * 0.76f

        // 4. Subtle warm bounce from lower wall
        val k4 = (dx * -0.2f + dy * -0.75f + dz * 0.62f).coerceAtLeast(0f).pow(2.5f)
        r += k4 * 0.20f; g += k4 * 0.16f; b += k4 * 0.14f

        return floatArrayOf(r, g, b)
    }
}
