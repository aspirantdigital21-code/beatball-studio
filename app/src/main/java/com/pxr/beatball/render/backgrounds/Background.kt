package com.pxr.beatball.render.backgrounds

import android.graphics.Canvas

interface Background {
    fun draw(c: Canvas, i0: Int, i1: Int, j0: Int, j1: Int)
}
