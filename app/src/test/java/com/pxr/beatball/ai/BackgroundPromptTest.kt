package com.pxr.beatball.ai

import org.junit.Assert.*
import org.junit.Test

class BackgroundPromptTest {
    @Test fun assetPromptPreservesBriefAndSeparatesGeometry() {
        val p=BackgroundPrompt.compose("Blue walnut studio")
        assertTrue(p.contains("Blue walnut studio"))
        assertTrue(p.contains("seamless"))
        assertTrue(p.contains("no instruments"))
        assertTrue(p.contains("no baked shadows"))
    }
    @Test fun cacheKeyIncludesModelAndPrompt() {
        val a=BackgroundPrompt.cacheId("model-a","prompt")
        assertEquals(64,a.length)
        assertEquals(a,BackgroundPrompt.cacheId("model-a","prompt"))
        assertNotEquals(a,BackgroundPrompt.cacheId("model-b","prompt"))
        assertNotEquals(a,BackgroundPrompt.cacheId("model-a","new prompt"))
    }
    @Test(expected=IllegalArgumentException::class)
    fun emptyBriefRejected() { BackgroundPrompt.compose(" ") }
}
