package com.pxr.beatball.theme

import com.pxr.beatball.theme.themes.*

object ThemeRegistry {
    val all = listOf(
        // All 9 Exact Reference Video Themes first!
        StudioThemes.midnightSlate,
        StudioThemes.neonSpeakers,
        StudioThemes.darkNeonPipes,
        StudioThemes.boomwhackers,
        StudioThemes.cobaltFireTiles,
        StudioThemes.violetCeramic,
        StudioThemes.sageGlassTiles,
        StudioThemes.blushMarimba,
        StudioThemes.popToyStudio,
        // Original & Studio Bonus Themes
        Diwali.theme,
        Love.theme,
        BubbleDream.theme,
        Action.theme,
        FireLava.theme,
        StudioThemes.glassGarden,
        StudioThemes.pinball,
        StudioThemes.orbit
    )
    val default get() = all.first()
    fun find(id: String): Theme = all.firstOrNull { it.id == id } ?: default
}
