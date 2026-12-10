package com.pxr.beatball.theme.styles

data class CameraStyle(val follow: Double, val roll: Double, val shake: Double, val zoomPunch: Double) {
    companion object {
        val CINEMATIC = CameraStyle(.12, 7.0, 3.0, .03)
        val SOFT = CameraStyle(.075, 3.0, .7, .012)
        val AGGRESSIVE = CameraStyle(.19, 10.0, 7.0, .065)
    }
}
