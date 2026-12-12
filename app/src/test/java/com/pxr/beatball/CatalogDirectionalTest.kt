package com.pxr.beatball

import com.pxr.beatball.engine.DirectionalPaths
import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.engine.Motion
import com.pxr.beatball.theme.styles.*
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class CatalogDirectionalTest {
    @Test fun exactCountsAndUniqueIds() {
        assertEquals(50,PadCatalog.all.size)
        assertEquals(50,BallCatalog.all.size)
        assertEquals(75,BackgroundCatalog.all.size)
        assertEquals(50,PadCatalog.all.map { it.id }.toSet().size)
        assertEquals(50,BallCatalog.all.map { it.id }.toSet().size)
        assertEquals(75,BackgroundCatalog.all.map { it.id }.toSet().size)
        assertEquals(50,PadCatalog.all.map { it.patternMode }.toSet().size)
        assertEquals(50,BallCatalog.all.map { it.patternMode }.toSet().size)
        assertEquals(75,BackgroundCatalog.all.map { it.mode }.toSet().size)
        assertEquals((30..79).map { it.toFloat() },BackgroundCatalog.all.take(50).map { it.mode })
        assertEquals((80..104).map { it.toFloat() },IndianBackgroundPack.all.map { it.mode })
        assertEquals(25,IndianBackgroundPack.all.size)
        assertEquals(listOf(10,5,5,5),IndianBackgroundPack.all.groupBy { it.category }.values.map { it.size })
        assertEquals(BackgroundLook(),PresetSelection().backgroundLook)
        val look=BackgroundLook(scale=300,rotation=-250,brightness=120,quality=PreviewQuality.ULTRA)
        assertEquals(200,PresetSelection(backgroundLook=look).normalized().backgroundLook.scale)
        assertEquals(-180,PresetSelection(backgroundLook=look).normalized().backgroundLook.rotation)
        assertEquals(PreviewQuality.ULTRA,PresetSelection(backgroundLook=look).normalized().backgroundLook.quality)
        assertTrue(PadCatalog.all.all { it.scaleHint==1f && it.colors.size>=2 })
        assertTrue(BallCatalog.all.all { it.radiusScale==1f && it.colors.size>=2 })
        assertNull(PresetSelection().pad)
        assertNull(PresetSelection().ball)
        assertNull(PresetSelection().background)
        assertEquals(PresetSelection(),PresetSelection("missing","missing","missing").normalized())
    }
    @Test fun directionModesAreDeterministicAndKeepProjectedClearance() {
        val beats=DoubleArray(144) { i -> i*.37 + (i%3)*.03 }
        assertEquals(14,DirectionalPaths.styles.size)
        for (style in DirectionalPaths.styles) for(seed in longArrayOf(1,12345,987654)) {
            val timeline=Timeline(beats,style,seed)
            val repeat=Timeline(beats,style,seed)
            assertArrayEquals(beats,timeline.beats,0.0)
            assertEquals(beats.size,timeline.pads.size)
            assertEquals(timeline.pads.toList(),repeat.pads.toList())
            for(i in timeline.pads.indices) {
                val a=timeline.pads[i]
                assertTrue(a.x.isFinite()&&a.y.isFinite()&&a.rotation.isFinite())
                assertEquals(Motion.BOUNCE,timeline.motionAfter(i))
                val ball=timeline.ballAt(beats[i])
                assertEquals(a.x,ball.x,1e-6);assertEquals(a.y,ball.y,1e-6)
                for(j in 0 until i) {
                    val b=timeline.pads[j]
                    assertTrue("world gap $style at $i/$j",hypot(a.x-b.x,a.y-b.y)>=145.0-1e-6)
                    assertTrue("projected gap $style at $i/$j",hypot(a.x-b.x,(a.y-b.y)*.6)>=(if(j==i-1)90.0 else 116.0)-1e-6)
                }
            }
        }
        val right=Timeline(beats,PathStyle.HORIZONTAL_LTR).pads
        val left=Timeline(beats,PathStyle.HORIZONTAL_RTL).pads
        val down=Timeline(beats,PathStyle.VERTICAL_DOWN).pads
        val up=Timeline(beats,PathStyle.VERTICAL_UP).pads
        assertTrue(right.last().x>0);assertTrue(left.last().x<0)
        assertTrue(down.last().y>0);assertTrue(up.last().y<0)
    }
}
