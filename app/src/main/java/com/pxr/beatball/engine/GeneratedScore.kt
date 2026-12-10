package com.pxr.beatball.engine

import kotlin.math.roundToInt
import kotlin.random.Random

enum class Instrument { WOOD, STEEL, GLASS, TUBE }

class GeneratedScore private constructor(
    val seconds: Int,
    val seed: Long,
    val hits: List<Hit>,
    val bpm: Int,
    val sections: Int,
    val plan: RunPlan?
) {
    data class Hit(
        val sample: Int, val midi: Int, val velocity: Double,
        val instrument: Instrument, val section: Int
    )

    fun timeline(path: PathStyle, layoutSeed: Long = seed): Timeline {
        val times = DoubleArray(hits.size) { hits[it].sample.toDouble() / SAMPLE_RATE }
        return Timeline(times, path, layoutSeed, DoubleArray(hits.size) { hits[it].velocity }, this)
    }

    companion object {
        const val SAMPLE_RATE = 44100
        private val scales = arrayOf(
            intArrayOf(0, 2, 4, 7, 9, 12),
            intArrayOf(0, 3, 5, 7, 10, 12),
            intArrayOf(0, 2, 5, 7, 9, 12)
        )
        private val rhythms = arrayOf(
            intArrayOf(0, 2, 4, 6),
            intArrayOf(0, 3, 4, 7),
            intArrayOf(0, 2, 3, 5, 6),
            intArrayOf(0, 2, 5, 7)
        )

        fun create(seconds: Int, sectionSeconds: Int, seed: Long, plan: RunPlan? = null): GeneratedScore {
            require(seconds in 8..180 && sectionSeconds in 3..120)
            val random = Random(seed)
            val bpm = plan?.bpm ?: random.nextInt(93, 129)
            val step = 30.0 / bpm
            val key = plan?.rootMidi ?: random.nextInt(55, 64)
            val scale = plan?.let { scales[it.scale.ordinal] } ?: scales.random(random)
            val hits = mutableListOf<Hit>()
            val sections = (seconds + sectionSeconds - 1) / sectionSeconds
            require(plan == null || plan.scenes.size == sections)
            var instruments = Instrument.entries.shuffled(random)
            var previousInstrument: Instrument? = null
            for (section in 0 until sections) {
                val start = section * sectionSeconds + if (section == 0) .9 else .18
                val end = minOf((section + 1) * sectionSeconds - .30, seconds - .55)
                if (start >= end) continue
                if (section > 0 && section % instruments.size == 0) {
                    instruments = Instrument.entries.shuffled(random)
                    if (instruments.first() == previousInstrument) instruments = instruments.drop(1) + instruments.first()
                }
                val scene = plan?.scenes?.get(section)
                val sceneRandom = if (plan == null) random else Random(seed xor (section * 0x517cc1b727220a95L))
                val instrument = scene?.instrument ?: instruments[section % instruments.size]
                previousInstrument = instrument
                val rhythm = scene?.let { rhythms[it.rhythm.ordinal] } ?: rhythms.random(random)
                val motif = IntArray(rhythm.size) { sceneRandom.nextInt(scale.size) }
                when (scene?.melody) {
                    MelodyContour.RISE -> motif.sort()
                    MelodyContour.FALL -> motif.sortDescending()
                    MelodyContour.CALL_RESPONSE -> for (i in motif.indices step 2) motif[i] = motif[0]
                    else -> Unit
                }
                val chord = scene?.transpose ?: intArrayOf(0, 5, -3, 7)[section % 4]
                var bar = 0
                while (start + bar * 8 * step < end) {
                    for (slot in rhythm.indices) {
                        val time = start + (bar * 8 + rhythm[slot]) * step
                        if (time >= end) break
                        val degree = (motif[slot] + if (bar % 2 == 1 && slot == motif.lastIndex) 1 else 0) % scale.size
                        val pitch = key + chord + scale[degree] - if (instrument == Instrument.TUBE) 12 else 0
                        val velocity = if (slot == 0) .95 else .55 + sceneRandom.nextDouble() * .25
                        hits += Hit((time * SAMPLE_RATE).roundToInt(), pitch, velocity, instrument, section)
                    }
                    bar++
                }
            }
            return GeneratedScore(seconds, seed, hits, bpm, hits.last().section + 1, plan)
        }
    }
}
