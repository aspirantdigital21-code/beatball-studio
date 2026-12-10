package com.pxr.beatball.engine

import com.pxr.beatball.audio.ScoreAudio
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class GeneratedScoreTest {
    @Test fun plannedTrackMechanismsPreserveSampleContacts() {
        val scenes = Motion.entries.map { motion ->
            PlannedScene(Instrument.STEEL, Rhythm.EVEN, PathStyle.WAVE, SceneFloor.MARBLE, 0, motion)
        }
        val plan = RunPlan("Track mechanisms", 108, 60, MusicalScale.MINOR, scenes)
        val score = GeneratedScore.create(16, 4, 42, plan)
        val timeline = score.timeline(PathStyle.AUTO)
        for (i in 0 until score.hits.lastIndex) {
            val start = timeline.beats[i]
            val end = timeline.beats[i + 1]
            val contact = timeline.ballAt(start)
            assertEquals(timeline.pads[i].x, contact.x, 0.0)
            assertEquals(timeline.pads[i].y, contact.y, 0.0)
            assertEquals(0.0, contact.z, 0.0)
            val mid = timeline.ballAt((start + end) * .5)
            if (score.hits[i].section == score.hits[i + 1].section) {
                assertEquals(scenes[score.hits[i].section].motion, timeline.motionAfter(i))
            }
            if (timeline.hasRailAfter(i)) {
                assertEquals(0.0, mid.z, 0.0)
                assertEquals(0.0, timeline.contactDuration(i), 0.0)
            } else {
                val dwell = timeline.contactDuration(i)
                val held = timeline.ballAt(start + dwell * .5)
                assertEquals(0.0, held.z, 0.0)
                assertEquals(contact.x, held.x, 0.0)
                assertEquals(contact.y, held.y, 0.0)
                assertTrue(timeline.compressionAt(i, dwell * .5) > 0.0)
                assertTrue(mid.z > 0.0)
                assertEquals(0.0, timeline.ballAt(end).z, 0.0)
            }
        }
    }

    @Test fun plannedInstrumentsAndTempoDriveTheTimeline() {
        val first = PlannedScene(Instrument.GLASS, Rhythm.EVEN, PathStyle.WAVE, SceneFloor.MARBLE, 0)
        val second = PlannedScene(Instrument.TUBE, Rhythm.SPACED, PathStyle.SPIRAL, SceneFloor.STARFIELD, -4)
        val plan = RunPlan("Orbit", 108, 60, MusicalScale.MINOR, listOf(first, second))
        val score = GeneratedScore.create(16, 8, 11, plan)
        assertEquals(108, score.bpm)
        assertEquals(2, score.sections)
        assertEquals(plan, score.timeline(PathStyle.AUTO).score?.plan)
        assertTrue(score.hits.all { it.instrument == plan.scenes[it.section].instrument })

        val edited = plan.copy(scenes = listOf(first, second.copy(rhythm = Rhythm.BUSY)))
        val revision = GeneratedScore.create(16, 8, 11, edited)
        assertEquals(score.hits.filter { it.section == 0 }, revision.hits.filter { it.section == 0 })
        assertNotEquals(score.hits.filter { it.section == 1 }, revision.hits.filter { it.section == 1 })
    }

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
