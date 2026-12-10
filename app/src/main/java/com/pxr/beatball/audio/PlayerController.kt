package com.pxr.beatball.audio

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri

class PlayerController(private val context: Context, private val changed: () -> Unit) {
    private var player: MediaPlayer? = null
    private var prepared = false
    var started = false; private set
    val playing get() = prepared && player?.isPlaying == true
    val time get() = if (prepared) (player?.currentPosition ?: 0) / 1000.0 else 0.0
    fun load(uri: Uri) {
        release()
        val p = MediaPlayer(); player = p
        p.setDataSource(context, uri)
        p.setOnPreparedListener { prepared = true; changed() }
        p.setOnCompletionListener { changed() }
        p.setOnErrorListener { _, _, _ -> release(); changed(); true }
        p.prepareAsync()
    }
    fun toggle() {
        if (!prepared) return
        val p = player ?: return
        if (p.isPlaying) p.pause() else { started = true; p.start() }
        changed()
    }
    fun restart() {
        if (!prepared) return
        val p = player ?: return
        p.seekTo(0, MediaPlayer.SEEK_CLOSEST); started = true; p.start(); changed()
    }
    fun pause() { if (playing) player?.pause(); changed() }
    fun reset() { if (prepared) { player?.pause(); player?.seekTo(0, MediaPlayer.SEEK_CLOSEST) }; started = false; changed() }
    fun release() { player?.release(); player = null; prepared = false; started = false }
}
