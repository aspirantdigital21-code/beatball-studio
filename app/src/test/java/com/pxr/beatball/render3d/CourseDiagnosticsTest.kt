package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import org.junit.Assert.*
import org.junit.Test

class CourseDiagnosticsTest {
    @Test fun countsActualIntervalsAndDisclosesFallbacks() {
        val k=CourseDiagnostics.FlightKind.values()
        val report=CourseDiagnostics.summarize(6,3,listOf(k[0],k[1],k[2],k[3],k[3]),1)
        assertEquals(5,report.intervals)
        assertEquals(1,report.ballistic)
        assertEquals(1,report.checkedFallback)
        assertEquals(1,report.uncheckedFallback)
        assertEquals(2,report.retainedGuides)
        assertEquals(1,report.rejectedGuides)
        assertEquals(1,report.refinedGuideFallback)
        assertTrue(report.logLine(true,"WAVE",42L,12L).contains("uncheckedFallback=1"))
    }
    @Test fun guidesReserveCompleteGeometryBeforeAllocation() {
        assertEquals(CourseDiagnostics.Budget(6,3),CourseDiagnostics.budget(Motion.CHUTE,0))
        assertEquals(CourseDiagnostics.Budget(12,3),CourseDiagnostics.budget(Motion.RAIL,0))
        val ladder=CourseDiagnostics.budget(Motion.LADDER,5)
        assertEquals(CourseDiagnostics.Budget(18,3),ladder)
        assertFalse(ladder.fits(17,3))
        assertFalse(ladder.fits(18,2))
        assertTrue(ladder.fits(18,3))
        assertEquals(17,CourseDiagnostics.budget(Motion.LADDER,4).segments)
    }
}
