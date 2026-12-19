package com.pxr.beatball.ui

import com.pxr.beatball.theme.styles.*
import org.json.JSONObject
import com.pxr.beatball.mechanicsv2.PhysicsOptions
import com.pxr.beatball.audio.MusicMode

internal object StudioCodec {
    private inline fun <reified T:Enum<T>> JSONObject.enum(key:String,default:T):T =
        enumValues<T>().firstOrNull { it.name==optString(key) } ?: default
    fun decode(raw:String?):StudioOptions = runCatching {
        val j=JSONObject(raw ?: "{}")
        val c=j.optJSONObject("camera") ?: JSONObject()
        val p=j.optJSONObject("props") ?: JSONObject()
        val w=j.optJSONObject("wall") ?: JSONObject()
        val v=j.optJSONObject("physicsV2") ?: JSONObject()
        val ids=p.optJSONArray("ids")
        StudioOptions(
            CameraOptions(c.enum("angle",CameraAngle.AUTO),c.optInt("yaw"),c.optInt("pitch"),c.optInt("roll"),c.optBoolean("frame",true),c.optInt("zoom",100),c.optInt("distance",100),c.optInt("fov",38),c.optInt("follow",65),c.optInt("lookAhead",50)),
            PropOptions(p.enum("mode",PropMode.AUTO),(0 until (ids?.length() ?: 0)).mapNotNull { ids?.optString(it)?.takeIf { id->PropCatalog.find(id)!=null } }.toSet(),
                p.enum("placement",PropPlacement.SMART),p.optInt("size",100),p.optInt("density",50),p.optInt("spacing",100),p.optInt("glow",40),p.optBoolean("reactive",true)),
            WallOptions(w.optBoolean("enabled"),w.optString("text").take(120),w.optInt("font"),w.enum("placement",WallPlacement.GRID),
                w.enum("finish",WallFinish.GOLD),w.optInt("color",0xffffdf9a.toInt()),w.optInt("size",100),w.optInt("opacity",85),
                w.optInt("rotation"),w.optInt("tracking"),w.optInt("spacing",100),w.optInt("glow",40),w.optBoolean("reactive",true)),
            PhysicsOptions(v.optBoolean("enabled",false),v.optBoolean("rails",true),v.optBoolean("hinges",true),v.optBoolean("advanced",false),v.optBoolean("rotary",false),v.optBoolean("machines",false),v.optBoolean("steady",false),v.optBoolean("musicSync",false),v.optBoolean("compact",false),v.optBoolean("musicFirst",false),v.enum("musicMode",MusicMode.COMBINED),v.optInt("noteSensitivity",75).coerceIn(0,100),v.optBoolean("manualZoom",false),v.optBoolean("adaptiveMusic",false)),
            LightingCatalog.normalize(j.optString("lightingPreset",LightingCatalog.AUTO)),
            LightFxCatalog.normalize(j.optString("lightFx",LightFxCatalog.OFF)),j.optInt("lightFxStrength",70).coerceIn(0,100))
    }.getOrDefault(StudioOptions())
    fun encode(o:StudioOptions):String = JSONObject().apply {
        put("lightingPreset",LightingCatalog.normalize(o.lightingPreset))
        put("lightFx",LightFxCatalog.normalize(o.lightFx));put("lightFxStrength",o.lightFxStrength.coerceIn(0,100))
        put("physicsV2",JSONObject().apply { put("enabled",o.physicsV2.enabled);put("rails",o.physicsV2.rails);put("hinges",o.physicsV2.hinges);put("advanced",o.physicsV2.advanced);put("rotary",o.physicsV2.rotary);put("machines",o.physicsV2.machines);put("steady",o.physicsV2.steady);put("musicSync",o.physicsV2.musicSync);put("compact",o.physicsV2.compact);put("musicFirst",o.physicsV2.musicFirst);put("musicMode",o.physicsV2.musicMode.name);put("noteSensitivity",o.physicsV2.noteSensitivity);put("manualZoom",o.physicsV2.manualZoom);put("adaptiveMusic",o.physicsV2.adaptiveMusic) })
        put("camera",JSONObject().apply { with(o.camera) {
            put("angle",angle.name);put("yaw",yaw);put("pitch",pitch);put("roll",roll);put("frame",autoFrame)
            put("zoom",zoom);put("distance",distance);put("fov",fov);put("follow",follow);put("lookAhead",lookAhead)
        } })
        put("props",JSONObject().apply { with(o.props) {
            put("mode",mode.name);put("ids",org.json.JSONArray(ids.sorted()));put("placement",placement.name)
            put("size",size);put("density",density);put("spacing",spacing);put("glow",glow);put("reactive",reactive)
        } })
        put("wall",JSONObject().apply { with(o.wall) {
            put("enabled",enabled);put("text",text);put("font",font);put("placement",placement.name);put("finish",finish.name)
            put("color",color);put("size",size);put("opacity",opacity);put("rotation",rotation);put("tracking",tracking)
            put("spacing",spacing);put("glow",glow);put("reactive",reactive)
        } })
    }.toString()
}
