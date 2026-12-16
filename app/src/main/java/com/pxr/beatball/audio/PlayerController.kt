package com.pxr.beatball.audio

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri

class PlayerController(private val context: Context, private val changed: () -> Unit) {
    private var player: MediaPlayer? = null
    private var prepared = false
    private var duration = 0.0
    private val clock=PlaybackClock()
    val durationSeconds: Double get()=duration
    var started = false; private set
    val isReady get() = prepared
    val playing get() = prepared && player?.isPlaying == true
    val time: Double
        get() {
            val p = player?.takeIf { prepared } ?: return 0.0
            if (seeking) return 0.0
            if(!p.isPlaying) {
                clock.reset()
                return (p.currentPosition/1000.0).coerceIn(0.0,duration)
            }
            val stamp=p.timestamp
            val now=System.nanoTime()
            val authoritative=stamp!=null && stamp.anchorMediaTimeUs>=0 && stamp.mediaClockRate>0f
            val observed=if(authoritative && stamp!=null) {
                val elapsed=(now-stamp.getAnchorSytemNanoTime())/1e9
                stamp.anchorMediaTimeUs/1e6+elapsed*stamp.mediaClockRate
            } else p.currentPosition/1000.0
            return clock.sample(now,observed,duration,authoritative)
        }

    private var seeking = false
    private var playAfterSeek = false
    fun load(uri: Uri) {
        release()
        val p = MediaPlayer(); player = p
        p.setDataSource(context, uri)
        p.setOnSeekCompleteListener {
            seeking = false
            clock.reset()
            if (playAfterSeek) {
                playAfterSeek = false
                it.start()
            }
            changed()
        }
        p.setOnPreparedListener { duration = it.duration.coerceAtLeast(0) / 1000.0; prepared = true; changed() }
        p.setOnCompletionListener { changed() }
        p.setOnErrorListener { _, _, _ -> release(); changed(); true }
        p.prepareAsync()
    }
    fun toggle() {
        if (!prepared) return
        val p = player ?: return
        if (seeking) {
            playAfterSeek = !playAfterSeek
            started = playAfterSeek
        } else if (p.isPlaying) { p.pause();clock.reset() } else { clock.reset();started = true; p.start() }
        changed()
    }
    fun restart() {
        if (!prepared) return
        val p = player ?: return
        if (p.isPlaying) p.pause()
        clock.reset()
        playAfterSeek = true
        started = true
        if (!seeking) {
            seeking = true
            p.seekTo(0, MediaPlayer.SEEK_CLOSEST)
        }
        changed()
    }
    fun pause() { playAfterSeek = false; if (playing) player?.pause(); clock.reset();changed() }
    fun reset() {
        clock.reset()
        playAfterSeek = false
        if (prepared && !seeking) {
            if (playing) player?.pause()
            seeking = true
            player?.seekTo(0, MediaPlayer.SEEK_CLOSEST)
        }
        started = false
        changed()
    }
    fun release() { player?.release(); player = null; prepared = false; started = false; seeking = false; playAfterSeek = false;duration=0.0;clock.reset() }
}
