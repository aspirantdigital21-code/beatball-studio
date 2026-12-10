package com.pxr.beatball.render.backgrounds

import android.graphics.Canvas

interface Background {
    fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int)
    fun drawBeat(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int, pulse: Double) = draw(c, i0, i1, j0, j1)
}
