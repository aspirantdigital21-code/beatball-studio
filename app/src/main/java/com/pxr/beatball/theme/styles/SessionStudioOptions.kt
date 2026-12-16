package com.pxr.beatball.theme.styles

import com.pxr.beatball.mechanicsv2.MusicMode

/** Forced music-first defaults are derived, never written to preferences. */
internal object SessionStudioOptions {
    fun effective(base:StudioOptions, musicSession:Boolean, mode:MusicMode?=null):StudioOptions {
        if(!musicSession)return base
        val p=base.physicsV2
        return base.copy(physicsV2=p.copy(enabled=true,musicFirst=true,musicSync=true,
            musicMode=mode?:MusicMode.COMBINED,advanced=p.advanced || !p.musicFirst,
            rotary=p.rotary || !p.musicFirst,machines=p.machines || !p.musicFirst))
    }
}
