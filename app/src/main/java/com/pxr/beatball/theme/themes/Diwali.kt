package com.pxr.beatball.theme.themes

import android.graphics.Color
import androidx.core.graphics.ColorUtils

object Diwali {
    val sky = Color.rgb(11, 6, 32)
    val glow = Color.rgb(255, 170, 40)
    val ring = Color.rgb(255, 210, 110)
    val pads = intArrayOf(0xffffd166.toInt(), 0xffef476f.toInt(), 0xff06d6a0.toInt(), 0xfff78c1f.toInt(), 0xffb5179e.toInt())
    val ball = intArrayOf(0xfffffbe0.toInt(), 0xffffd23f.toInt(), 0xffff8c1a.toInt(), 0xff7a2e00.toInt())
    val sparks = intArrayOf(0xffffd75a.toInt(), 0xffff8c28.toInt(), 0xffff5a78.toInt())
    val tilesA = IntArray(100) { val h = it / 100f; ColorUtils.HSLToColor(floatArrayOf(28 + h * 12, .85f, .33f + h * .08f)) }
    val tilesB = IntArray(100) { val h = it / 100f; ColorUtils.HSLToColor(floatArrayOf(250f, .45f, .13f + h * .06f)) }
    val trail = IntArray(46) { val k = it + 1; ColorUtils.HSLToColor(floatArrayOf((50 - k * .9f + 360) % 360, 1f, (66 - k * .6f) / 100)) }
}
