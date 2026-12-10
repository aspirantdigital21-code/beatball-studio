package com.pxr.beatball.ui

import android.content.Context
import com.pxr.beatball.audio.BeatDetector
import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.audio.BeatDetector.HitMode
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("beatball", Context.MODE_PRIVATE)
    private inline fun <reified T : Enum<T>> option(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    var hitMode: HitMode
        get() = option("hitMode", HitMode.BALANCED)
        set(value) { prefs.edit().putString("hitMode", value.name).apply() }
    var shot: ShotMode
        get() = option("shot", ShotMode.THEME)
        set(value) { prefs.edit().putString("shot", value.name).apply() }
    var filter: SceneFilter
        get() = option("filter", SceneFilter.ORIGINAL)
        set(value) { prefs.edit().putString("filter", value.name).apply() }
    var smoothPlayback: Boolean
        get() = prefs.getBoolean("smoothPlayback", true)
        set(value) { prefs.edit().putBoolean("smoothPlayback", value).apply() }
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
    var overlayTitle: String
        get() = prefs.getString("overlayTitle", "") ?: ""
        set(value) { prefs.edit().putString("overlayTitle", value).apply() }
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
