package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.LightingCatalog

/** Stable studio-light calibration. Preview keeps PCF and disables AO in smooth mode. */
internal object StudioLighting {
    data class Profile(
        val key: Float, val fill: Float, val indirect: Float,
        val keyX: Float, val keyY: Float, val keyZ: Float,
        val ao: Boolean, val aoRadius: Float, val aoIntensity: Float,
        val bloom: Boolean, val bloomStrength: Float, val softShadows: Boolean,
        val impact: Float,
        val keyColor: LightingCatalog.Color = LightingCatalog.Color(1f,.97f,.94f),
        val fillColor: LightingCatalog.Color = LightingCatalog.Color(.86f,.92f,1f),
        val fillDirection: LightingCatalog.Direction = LightingCatalog.Direction(.55f,.35f,-.76f),
        val exposureEv: Float = 0f,
        val penumbra: Float = if(softShadows) .85f else 1f,
        val penumbraRatio: Float = if(softShadows) 1.35f else 1f,
        val impactScale: Float = 1f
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

    fun resolve(realistic:Boolean,headless:Boolean,smooth:Boolean,presetId:String):Profile {
        val base=profile(realistic,headless,smooth)
        val rig=LightingCatalog.find(presetId)?.rig ?: return base
        val effects=headless || !smooth
        return base.copy(key=rig.key,fill=rig.fill,indirect=rig.ambient,
            keyX=rig.keyDirection.x,keyY=rig.keyDirection.y,keyZ=rig.keyDirection.z,
            keyColor=rig.keyColor,fillColor=rig.fillColor,fillDirection=rig.fillDirection,
            exposureEv=rig.ev,ao=effects,aoIntensity=rig.ao,
            bloom=effects && rig.bloom>0f,bloomStrength=rig.bloom,
            softShadows=effects,penumbra=rig.penumbra,penumbraRatio=1.35f,
            impact=base.impact*rig.impact,impactScale=rig.impact)
    }

    fun hitIntensity(profile: Profile, flash: Float, strength: Float, realistic: Boolean): Float =
        profile.impact * flash.coerceIn(0f,1f) *
            if (realistic) (0.65f + 0.35f*strength.coerceIn(0f,1f)) else 1f
}
