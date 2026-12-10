package com.pxr.beatball.ui

import android.content.Context
import com.pxr.beatball.audio.BeatDetector
import com.pxr.beatball.engine.PathStyle

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("beatball", Context.MODE_PRIVATE)
    var backgroundId: String
        get() = prefs.getString("background", "AUTO") ?: "AUTO"
        set(value) { prefs.edit().putString("background", value).apply() }
    var themeId: String
        get() = prefs.getString("theme", "diwali") ?: "diwali"
        set(value) { prefs.edit().putString("theme", value).apply() }
    var path: PathStyle
        get() = runCatching { PathStyle.valueOf(prefs.getString("path", "AUTO")!!) }.getOrDefault(PathStyle.AUTO)
        set(value) { prefs.edit().putString("path", value.name).apply() }
    var seed: Long
        get() = prefs.getLong("seed", 12345L)
        set(value) { prefs.edit().putLong("seed", value).apply() }
    var sensitivity: Int
        get() = prefs.getInt("sensitivity", 22).coerceIn(0, 60)
        set(value) { prefs.edit().putInt("sensitivity", value).apply() }
    var offset: Int
        get() = prefs.getInt("offset", 40).coerceIn(0, 80)
        set(value) { prefs.edit().putInt("offset", value).apply() }
    var zoom: Int
        get() = prefs.getInt("zoom", 25).coerceIn(0, 50)
        set(value) { prefs.edit().putInt("zoom", value).apply() }
    var trail: Int
        get() = prefs.getInt("trail", 46).coerceIn(0, 46)
        set(value) { prefs.edit().putInt("trail", value).apply() }
    var fastNotes: Boolean
        get() = prefs.getBoolean("fast_notes", false)
        set(value) { prefs.edit().putBoolean("fast_notes", value).apply() }
    var band: BeatDetector.BandPreset
        get() = runCatching { BeatDetector.BandPreset.valueOf(prefs.getString("band", "FULL")!!) }.getOrDefault(BeatDetector.BandPreset.FULL)
        set(value) { prefs.edit().putString("band", value.name).apply() }
    var overlayTitle: String
        get() = prefs.getString("overlay_title", "") ?: ""
        set(value) { prefs.edit().putString("overlay_title", value).apply() }
}
