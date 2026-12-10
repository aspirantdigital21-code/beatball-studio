package com.pxr.beatball.theme

import com.pxr.beatball.theme.themes.*

object ThemeRegistry {
    val all = listOf(
        StudioThemes.midnightSlate,
        StudioThemes.neonSpeakers,
        StudioThemes.violetCeramic,
        StudioThemes.blushMarimba,
        StudioThemes.popNeonPipes,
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
