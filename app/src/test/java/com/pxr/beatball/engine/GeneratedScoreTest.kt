package com.pxr.beatball.engine

import com.pxr.beatball.audio.ScoreAudio
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class GeneratedScoreTest {
    @Test fun audioAndMarbleUseTheSameImpactFrames() {
        val score = GeneratedScore.create(15, 4, 82)
        val timeline = score.timeline(PathStyle.AUTO)
        val audio = File.createTempFile("beatball-score", ".wav")
        try {
            ScoreAudio.write(score, audio)
            val bytes = audio.readBytes()
            assertEquals(44 + score.seconds * GeneratedScore.SAMPLE_RATE * 2, bytes.size)
            val pcm = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val onset = score.hits.first().sample
            assertEquals(0, pcm.getShort(44 + (onset - 1) * 2).toInt())
            assertTrue((onset until onset + 64).any { pcm.getShort(44 + it * 2).toInt() != 0 })
            score.hits.forEachIndexed { i, hit ->
                assertEquals(hit.sample.toDouble() / GeneratedScore.SAMPLE_RATE, timeline.beats[i], 0.0)
                val contact = timeline.ballAt(timeline.beats[i])
                assertEquals(0.0, contact.z, 0.0)
                assertEquals(timeline.pads[i].x, contact.x, 0.0)
                assertEquals(timeline.pads[i].y, contact.y, 0.0)
                if (timeline.hasRailAfter(i)) {
                    assertEquals(0.0, timeline.ballAt((timeline.beats[i] + timeline.beats[i + 1]) / 2).z, 0.0)
                }
            }
            assertEquals(4, score.hits.map { it.instrument }.distinct().size)
            assertNotEquals(score.hits, GeneratedScore.create(15, 4, 83).hits)
        } finally {
            audio.delete()
        }
    }
}
