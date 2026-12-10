package com.pxr.beatball.theme

import com.pxr.beatball.theme.themes.Diwali

object ThemeRegistry {
    val all = listOf(Diwali.theme)
    val default get() = all.first()
    fun find(id: String): Theme = all.firstOrNull { it.id == id } ?: default
}
