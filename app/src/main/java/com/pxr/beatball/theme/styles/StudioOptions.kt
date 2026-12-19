package com.pxr.beatball.theme.styles

import com.pxr.beatball.mechanicsv2.PhysicsOptions

enum class CameraAngle(val yaw: Int, val pitch: Int, val roll: Int=0) {
    AUTO(0,0), FRONT(0,0), LEFT(-35,12), RIGHT(35,12), TOP(0,55),
    LOW(0,-25), ISOMETRIC(-35,35), CUSTOM(0,0)
}
enum class PropMode { AUTO, OFF, RANDOM, MANUAL }
enum class PropPlacement { BOTH, LEFT, RIGHT, ALTERNATE, SMART }
enum class WallPlacement { SINGLE, TRIPLE, GRID, STAGGERED, DIAGONAL, SCATTER, CORNERS, SIDES, TOP_BAND, CENTER_BAND }
enum class WallFinish { GOLD, CHROME, NEON, GLASS_EFFECT, MATTE, EMBOSSED, BACKLIT, LED }

data class CameraOptions(val angle: CameraAngle=CameraAngle.AUTO,val yaw:Int=0,val pitch:Int=0,
    val roll:Int=0,val autoFrame:Boolean=true,val zoom:Int=100,val distance:Int=100,
    val fov:Int=38,val follow:Int=65,val lookAhead:Int=50) {
    val customLens get()=zoom!=100 || distance!=100 || fov!=38 || follow!=65 || lookAhead!=50
    val active get()=angle!=CameraAngle.AUTO || customLens || !autoFrame
    val lensFov get()=fov.coerceIn(24,65).toDouble()
    val effectiveYaw get()=if(angle==CameraAngle.CUSTOM) yaw.coerceIn(-60,60) else angle.yaw
    val effectivePitch get()=if(angle==CameraAngle.CUSTOM) pitch.coerceIn(-45,65) else angle.pitch
    val effectiveRoll get()=if(angle==CameraAngle.CUSTOM) roll.coerceIn(-35,35) else angle.roll
}
data class PropOptions(val mode:PropMode=PropMode.AUTO,val ids:Set<String> = emptySet(),
    val placement:PropPlacement=PropPlacement.SMART,val size:Int=100,val density:Int=50,
    val spacing:Int=100,val glow:Int=40,val reactive:Boolean=true)
data class WallOptions(val enabled:Boolean=false,val text:String="",val font:Int=0,
    val placement:WallPlacement=WallPlacement.GRID,val finish:WallFinish=WallFinish.GOLD,
    val color:Int=0xffffdf9a.toInt(),val size:Int=100,val opacity:Int=85,
    val rotation:Int=0,val tracking:Int=0,val spacing:Int=100,val glow:Int=40,
    val reactive:Boolean=true) {
    val active get()=enabled && text.isNotBlank()
}
data class StudioOptions(val camera:CameraOptions=CameraOptions(),val props:PropOptions=PropOptions(),
    val wall:WallOptions=WallOptions(),val physicsV2:PhysicsOptions=PhysicsOptions(),
    val lightingPreset:String=LightingCatalog.AUTO,
    val lightFx:String=LightFxCatalog.OFF,val lightFxStrength:Int=70) {
    val needs3d get()=camera.active || props.mode!=PropMode.AUTO || wall.active || physicsV2.enabled || LightingCatalog.find(lightingPreset)!=null || (LightFxCatalog.find(lightFx)!=null && lightFxStrength>0)
}
