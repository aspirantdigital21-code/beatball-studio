package com.pxr.beatball.render

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.pxr.beatball.R
import com.pxr.beatball.theme.styles.CameraStyle

enum class ShotMode(val label: Int, val camera: CameraStyle?, val scale: Float) {
    THEME(R.string.shot_theme, null, 1f),
    STUDIO(R.string.shot_studio, CameraStyle(.12, 0.0, 0.0, 0.0), 1.12f),
    WIDE(R.string.shot_wide, CameraStyle(.16, 2.0, 0.0, .01), .80f),
    DYNAMIC(R.string.shot_dynamic, CameraStyle.AGGRESSIVE, 1f)
}

enum class SceneFilter(val label: Int) {
    ORIGINAL(R.string.filter_original),
    VIVID(R.string.filter_vivid),
    WARM(R.string.filter_warm),
    COOL(R.string.filter_cool),
    MONO(R.string.filter_mono);

    fun colorFilter(): ColorMatrixColorFilter? {
        val matrix = ColorMatrix()
        when (this) {
            ORIGINAL -> return null
            VIVID -> matrix.setSaturation(1.32f)
            WARM -> matrix.setScale(1.09f, 1.02f, .86f, 1f)
            COOL -> matrix.setScale(.87f, 1.02f, 1.12f, 1f)
            MONO -> matrix.setSaturation(0f)
        }
        return ColorMatrixColorFilter(matrix)
    }
}

enum class TransitionStyle(val label: Int) {
    CROSSFADE(R.string.trans_crossfade),
    SLIDE_WIPE(R.string.trans_slide),
    FLASH_PULSE(R.string.trans_flash),
    ZOOM_SWOOP(R.string.trans_zoom)
}
