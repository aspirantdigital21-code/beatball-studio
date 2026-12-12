package com.pxr.beatball.ui

import com.pxr.beatball.theme.styles.*
import org.json.JSONObject
import com.pxr.beatball.mechanics.*

internal object StudioCodec {
    private inline fun <reified T:Enum<T>> JSONObject.enum(key:String,default:T):T =
        enumValues<T>().firstOrNull { it.name==optString(key) } ?: default
    fun decode(raw:String?):StudioOptions = runCatching {
        val j=JSONObject(raw ?: "{}")
        val c=j.optJSONObject("camera") ?: JSONObject()
        val p=j.optJSONObject("props") ?: JSONObject()
        val w=j.optJSONObject("wall") ?: JSONObject()
        val mech=j.optJSONObject("mechanical") ?: JSONObject()
        val selected=mech.optJSONArray("mechanisms")
        val mechanisms=if(selected==null) Mechanism.entries.toSet() else (0 until selected.length()).mapNotNull { i->Mechanism.entries.firstOrNull { it.name==selected.optString(i) } }.toSet()
        val ids=p.optJSONArray("ids")
        StudioOptions(
            CameraOptions(c.enum("angle",CameraAngle.AUTO),c.optInt("yaw"),c.optInt("pitch"),c.optInt("roll"),c.optBoolean("frame",true),c.optInt("zoom",100),c.optInt("distance",100),c.optInt("fov",38),c.optInt("follow",65),c.optInt("lookAhead",50)),
            PropOptions(p.enum("mode",PropMode.AUTO),(0 until (ids?.length() ?: 0)).mapNotNull { ids?.optString(it)?.takeIf { id->PropCatalog.find(id)!=null } }.toSet(),
                p.enum("placement",PropPlacement.SMART),p.optInt("size",100),p.optInt("density",50),p.optInt("spacing",100),p.optInt("glow",40),p.optBoolean("reactive",true)),
            WallOptions(w.optBoolean("enabled"),w.optString("text").take(120),w.optInt("font"),w.enum("placement",WallPlacement.GRID),
                w.enum("finish",WallFinish.GOLD),w.optInt("color",0xffffdf9a.toInt()),w.optInt("size",100),w.optInt("opacity",85),
                w.optInt("rotation"),w.optInt("tracking"),w.optInt("spacing",100),w.optInt("glow",40),w.optBoolean("reactive",true)),
            MechanicalOptions(mech.optBoolean("enabled"),mechanisms,mech.optInt("intensity",65),mech.optInt("density",70)).normalized())
    }.getOrDefault(StudioOptions())
    fun encode(o:StudioOptions):String = JSONObject().apply {
        put("mechanical",JSONObject().apply { with(o.mechanical) {
            put("enabled",enabled);put("mechanisms",org.json.JSONArray(mechanisms.map { it.name }.sorted()))
            put("intensity",intensity);put("density",density)
        } })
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
