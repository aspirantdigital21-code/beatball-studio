package com.pxr.beatball.theme.styles

enum class PreviewQuality { AUTO, SMOOTH, HD, ULTRA }

/** Neutral defaults retain the original palette and pattern placement. */
data class BackgroundLook(
    val scale:Int=100,val rotation:Int=0,val brightness:Int=100,val contrast:Int=100,
    val sharpness:Int=100,val glow:Int=100,val depth:Int=100,
    val quality:PreviewQuality=PreviewQuality.AUTO
) {
    fun normalized()=copy(scale=scale.coerceIn(50,200),rotation=rotation.coerceIn(-180,180),
        brightness=brightness.coerceIn(50,150),contrast=contrast.coerceIn(50,150),
        sharpness=sharpness.coerceIn(50,150),glow=glow.coerceIn(0,200),depth=depth.coerceIn(50,150))
}
