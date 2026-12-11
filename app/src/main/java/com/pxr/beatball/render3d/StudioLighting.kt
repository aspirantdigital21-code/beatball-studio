package com.pxr.beatball.render3d

/** Stable studio-light calibration. Preview keeps PCF and disables AO in smooth mode. */
internal object StudioLighting {
    data class Profile(
        val key: Float, val fill: Float, val indirect: Float,
        val keyX: Float, val keyY: Float, val keyZ: Float,
        val ao: Boolean, val aoRadius: Float, val aoIntensity: Float,
        val bloom: Boolean, val bloomStrength: Float, val softShadows: Boolean,
        val impact: Float
    )
    fun profile(realistic: Boolean, headless: Boolean, smooth: Boolean): Profile =
        if (realistic) Profile(
            104_000f, 32_000f, 42_000f,
            -0.24f, -0.38f, -0.893f,
            headless || !smooth, 0.23f, 1.05f,
            headless, 0.11f, headless, 24_000f
        ) else Profile(
            92_000f, 26_000f, 34_000f,
            -0.36f, -0.44f, -0.82f,
            headless, 0.32f, 1.15f,
            headless, 0.16f, false, 48_000f
        )

    fun hitIntensity(profile: Profile, flash: Float, strength: Float, realistic: Boolean): Float =
        profile.impact * flash.coerceIn(0f,1f) *
            if (realistic) (0.65f + 0.35f*strength.coerceIn(0f,1f)) else 1f
}
