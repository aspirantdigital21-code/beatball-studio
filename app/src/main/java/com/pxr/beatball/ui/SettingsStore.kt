package com.pxr.beatball.ui

import android.content.Context
import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.PathMode
import com.pxr.beatball.engine.PathDesign
import com.pxr.beatball.theme.styles.*
import com.pxr.beatball.audio.BeatDetector.HitMode
import com.pxr.beatball.render.SceneFilter
import com.pxr.beatball.render.ShotMode
import com.pxr.beatball.render.TransitionStyle

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("beatball", Context.MODE_PRIVATE)
    private inline fun <reified T : Enum<T>> option(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    var hitMode: HitMode
        get() = option("hitMode", HitMode.MELODY)
        set(value) { prefs.edit().putString("hitMode", value.name).apply() }
    var shot: ShotMode
        get() = option("shot", ShotMode.THEME)
        set(value) { prefs.edit().putString("shot", value.name).apply() }
    var transition: TransitionStyle
        get() = option("transition", TransitionStyle.CROSSFADE)
        set(value) { prefs.edit().putString("transition", value.name).apply() }
    var filter: SceneFilter
        get() = option("filter", SceneFilter.ORIGINAL)
        set(value) { prefs.edit().putString("filter", value.name).apply() }
    var backgroundAudio: Boolean
        get() = prefs.getBoolean("backgroundAudio", false)
        set(value) { prefs.edit().putBoolean("backgroundAudio", value).apply() }
    var smoothPlayback: Boolean
        get() = prefs.getBoolean("smoothPlayback", true)
        set(value) { prefs.edit().putBoolean("smoothPlayback", value).apply() }
    var planarCourse: Boolean
        get() = prefs.getBoolean("planarCourse", false)
        set(value) { prefs.edit().putBoolean("planarCourse",value).apply() }
    var backgroundId: String
        get() = prefs.getString("background", "AUTO") ?: "AUTO"
        set(value) { prefs.edit().putString("background",value).apply() }
    var padPresetId: String
        get() = PadCatalog.normalize(prefs.getString("padPresetId", "AUTO") ?: "AUTO")
        set(value) { prefs.edit().putString("padPresetId", PadCatalog.normalize(value)).apply() }
    var ballPresetId: String
        get() = BallCatalog.normalize(prefs.getString("ballPresetId", "AUTO") ?: "AUTO")
        set(value) { prefs.edit().putString("ballPresetId", BallCatalog.normalize(value)).apply() }
    var backgroundPresetId: String
        get() = BackgroundCatalog.normalize(prefs.getString("backgroundPresetId", "AUTO") ?: "AUTO")
        set(value) { prefs.edit().putString("backgroundPresetId", BackgroundCatalog.normalize(value)).apply() }
    var backgroundLook: BackgroundLook
        get() = BackgroundLook(
            prefs.getInt("bgScale",100),prefs.getInt("bgRotation",0),prefs.getInt("bgBrightness",100),
            prefs.getInt("bgContrast",100),prefs.getInt("bgSharpness",100),prefs.getInt("bgGlow",100),
            prefs.getInt("bgDepth",100),option("bgQuality",PreviewQuality.AUTO)).normalized()
        set(value) {
            val o=value.normalized()
            prefs.edit().putInt("bgScale",o.scale).putInt("bgRotation",o.rotation)
                .putInt("bgBrightness",o.brightness).putInt("bgContrast",o.contrast)
                .putInt("bgSharpness",o.sharpness).putInt("bgGlow",o.glow)
                .putInt("bgDepth",o.depth).putString("bgQuality",o.quality.name).apply()
        }
    fun presetSelection() = PresetSelection(padPresetId, ballPresetId, backgroundPresetId,backgroundLook)
    var studioOptions: StudioOptions
        get() = StudioCodec.decode(prefs.getString("studioOptionsV1",null))
        set(value) { prefs.edit().putString("studioOptionsV1",StudioCodec.encode(value)).apply() }
    var studioPanelHeight: Int
        get() = prefs.getInt("studioPanelHeight",88).coerceIn(15,90)
        set(value) { prefs.edit().putInt("studioPanelHeight",value.coerceIn(15,90)).apply() }
    var studioTab: Int
        get() = prefs.getInt("studioTab",0).coerceIn(0,7)
        set(value) { prefs.edit().putInt("studioTab",value.coerceIn(0,7)).apply() }
    fun studioScroll(tab:Int)=prefs.getInt("studioScrollV2_$tab",0).coerceAtLeast(0)
    fun saveStudioScroll(tab:Int,y:Int) { prefs.edit().putInt("studioScrollV2_$tab",y.coerceAtLeast(0)).apply() }
    var pathMode:PathMode
        get()=option("pathMode",PathMode.PRESET)
        set(value){prefs.edit().putString("pathMode",value.name).apply()}
    var pathVariation:Int
        get()=prefs.getInt("pathVariation",65).coerceIn(0,100)
        set(value){prefs.edit().putInt("pathVariation",value.coerceIn(0,100)).apply()}
    var secondaryPath:PathStyle
        get()=option("secondaryPath",PathStyle.WAVE)
        set(value){prefs.edit().putString("secondaryPath",value.name).apply()}
    var pathSeedLocked:Boolean
        get()=prefs.getBoolean("pathSeedLocked",false)
        set(value){prefs.edit().putBoolean("pathSeedLocked",value).apply()}
    val pathDesign get()=PathDesign(pathMode,pathVariation,secondaryPath)
    var pathStyle: PathStyle
        get() = path
        set(value) { path = value }
    var themeId: String
        get() = prefs.getString("theme", "diwali") ?: "diwali"
        set(value) { prefs.edit().putString("theme",value).apply() }
    var path: PathStyle
        get() = runCatching { PathStyle.valueOf(prefs.getString("path", "AUTO")!!) }.getOrDefault(PathStyle.AUTO)
        set(value) { prefs.edit().putString("path", value.name).apply() }
    var seed: Long
        get() = prefs.getLong("seed", 12345L)
        set(value) { prefs.edit().putLong("seed", value).apply() }
    var sensitivity: Int
        get() = prefs.getInt("sensitivity", 22).coerceIn(0,60)
        set(value) { prefs.edit().putInt("sensitivity", value).apply() }
    var syncOffsetMs:Int
        get()=prefs.getInt("syncOffsetMs",(offset-40)*5).coerceIn(-500,500)
        set(value){prefs.edit().putInt("syncOffsetMs",value.coerceIn(-500,500)).apply()}
    var manualZoomPercent:Int
        get()=prefs.getInt("manualZoomPercent",75+zoom).coerceIn(50,300)
        set(value){prefs.edit().putInt("manualZoomPercent",value.coerceIn(50,300)).apply()}
    var offset: Int
        get() = prefs.getInt("offset", 40).coerceIn(0,80)
        set(value) { prefs.edit().putInt("offset", value).apply() }
    var zoom: Int
        get() = prefs.getInt("zoom", 25).coerceIn(0,50)
        set(value) { prefs.edit().putInt("zoom", value).apply() }
    var guessSongOverlay: Boolean
        get() = prefs.getBoolean("guessSongOverlay", false)
        set(value) { prefs.edit().putBoolean("guessSongOverlay", value).apply() }
    var overlayCreator: String
        get() = prefs.getString("overlayCreator", "") ?: ""
        set(value) { prefs.edit().putString("overlayCreator", value).apply() }
    var overlayTitle: String
        get() = prefs.getString("overlayTitle", "") ?: ""
        set(value) { prefs.edit().putString("overlayTitle", value).apply() }
    var trail: Int
        get() = prefs.getInt("trail", 46).coerceIn(0,46)
        set(value) { prefs.edit().putInt("trail", value).apply() }
}
