package com.pxr.beatball.render3d

import com.pxr.beatball.theme.BackgroundId

/** Explicit 3D background identities. Independent of marble, instruments and camera. */
internal object BackgroundAppearance {
    private val ids=BackgroundId.entries
    data class Style(val mode: Float,val scale: Float,val a: Int,val b: Int,val accent: Int,
                     val rough: Float = .70f,val coat: Float = 0f)
    private fun style(mode: Float,scale: Float,a: Long,b: Long,accent: Long,
                      rough: Float=.70f,coat: Float=0f) =
        Style(mode,scale,a.toInt(),b.toInt(),accent.toInt(),rough,coat)
    fun resolve(manual:BackgroundId?,planned:BackgroundId?,theme:BackgroundId,section:Int):BackgroundId {
        if(manual!=null) return manual
        if(planned!=null) return planned
        val index=Math.floorMod(section,ids.size)
        if(index==0) return theme
        val ordinal=index-1
        return ids[if(ordinal>=theme.ordinal) ordinal+1 else ordinal]
    }
    fun usePlanPalette(manual:BackgroundId?,hasPlan:Boolean)=manual==null && hasPlan
    fun themed(id:BackgroundId,theme:com.pxr.beatball.theme.Theme):com.pxr.beatball.theme.Theme {
        val s=of(id)
        return theme.copy(background=id,sky=s.a,tileA=s.a,tileB=s.b,accent=s.accent)
    }
    /** Wall UVs remain anchored to world coordinates when the finite mesh is recentered. */
    fun wallCenter(coordinate:Float):Float=kotlin.math.floor((coordinate+36f)/72f)*72f
    fun uvOffset(center:Float):Float=center/144f
    fun of(id: BackgroundId): Style = when(id) {
        BackgroundId.TILES -> style(1f,48f,0xffdce1e4,0xffb7c6ca,0xfff8fafc,.34f,.18f)
        BackgroundId.PURPLE_TILES -> style(1f,48f,0xff66558b,0xffa097d1,0xffeee5ff,.34f,.38f)
        BackgroundId.MARBLE -> style(5f,24f,0xffe8e5df,0xffc5c6ca,0xff7f8a96,.22f,.38f)
        BackgroundId.NEON_GRID -> style(4f,48f,0xff101b35,0xff20334d,0xff24d8fa,.48f)
        BackgroundId.STARFIELD -> style(17f,36f,0xff0d132d,0xff24254f,0xffdbe6ff)
        BackgroundId.SOFT_WAVES -> style(18f,24f,0xff9ccad3,0xffd7c0e4,0xffe4faff)
        BackgroundId.RANGOLI -> style(19f,24f,0xff6c2547,0xff3a1845,0xffffbe5c)
        BackgroundId.BUBBLES -> style(20f,28f,0xff3e8b9e,0xffa6dce0,0xffe8ffff)
        BackgroundId.STUDIO_WALL -> style(3f,24f,0xffaeb5bd,0xff747f8b,0xffe4e9ef,.78f)
        BackgroundId.SPEAKER_WALL -> style(21f,24f,0xff303744,0xff171d27,0xff6bd7ff,.78f)
        BackgroundId.CONCRETE_GRID -> style(2f,32f,0xffa5a9ac,0xff747a80,0xffe3e6e8,.84f)
        BackgroundId.TOY_WALL -> style(22f,24f,0xffb6d6cf,0xffecc9ac,0xfff9efcc,.78f)
        BackgroundId.WOOD_SLATS -> style(10f,36f,0xffac7549,0xff654029,0xffe8b67c,.52f)
        BackgroundId.HEX_HONEYCOMB -> style(11f,28f,0xff456878,0xff243642,0xff8fd9e6,.34f,.38f)
        BackgroundId.TERRAZZO -> style(12f,30f,0xffe4ded2,0xff637d86,0xffb97864,.72f)
        BackgroundId.CYBER_CHEVRON -> style(13f,24f,0xff37445e,0xff171d31,0xff66efdc,.34f)
    }
}
