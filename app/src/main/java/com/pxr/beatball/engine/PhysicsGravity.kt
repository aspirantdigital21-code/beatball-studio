package com.pxr.beatball.engine

/** Gravity in V2 course units. Legacy wall geometry is authored at a different
 * scale and retains its calibrated acceleration until geometry is migrated.
 * Never vary gravity with beat interval within a ballistic course. */
internal object PhysicsGravity {
    const val COURSE=16.0
    const val LEGACY_WALL_SCALE=2.0
    const val WALL=(COURSE*LEGACY_WALL_SCALE).toFloat()
    const val PLANAR=COURSE
}
