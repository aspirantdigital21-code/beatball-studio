package com.pxr.beatball.render3d

/** Shared mesh dimensions for the actual flat piano key, in the XY track plane. */
internal object InstrumentGeometry {
    const val BAR_HALF_LENGTH=.58f
    const val BAR_HALF_WIDTH=.23f
    const val BAR_HALF_THICKNESS=.075f
    const val BAR_BEVEL=.025f
    const val CAMERA_X=.16f
    const val CAMERA_Y=-.64f
    const val CAMERA_Z=.76f
    fun barRing(w:Float=BAR_HALF_LENGTH,h:Float=BAR_HALF_WIDTH,b:Float=BAR_BEVEL):Array<FloatArray> {
        val iw=w-b;val ih=h-b
        return arrayOf(floatArrayOf(-iw,-h),floatArrayOf(iw,-h),floatArrayOf(w,-ih),floatArrayOf(w,ih),
            floatArrayOf(iw,h),floatArrayOf(-iw,h),floatArrayOf(-w,ih),floatArrayOf(-w,-ih))
    }
}
