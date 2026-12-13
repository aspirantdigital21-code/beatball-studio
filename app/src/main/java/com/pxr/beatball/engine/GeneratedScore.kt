package com.pxr.beatball.engine

import com.pxr.beatball.audio.MidiParser
import kotlin.math.ceil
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
        val instrument: Instrument, val section: Int,
        val chordRoot: Int = -1
    )

    fun timeline(path: PathStyle, layoutSeed: Long = seed, design: PathDesign = PathDesign()): Timeline {
        val times = DoubleArray(hits.size) { hits[it].sample.toDouble() / SAMPLE_RATE }
        val weights=DoubleArray(hits.size){hits[it].velocity}
        return Timeline(times,path,layoutSeed,weights,this,com.pxr.beatball.audio.MusicIntelligence.fromScore(times,weights,seconds.toDouble()),design)
    }

    companion object {
        const val SAMPLE_RATE = 44100
        private val scales = arrayOf(
            intArrayOf(0, 2, 4, 5, 7, 9, 11),
            intArrayOf(0, 2, 3, 5, 7, 8, 10),
            intArrayOf(0, 2, 5, 7, 9, 10, 12)
        )
        private val rhythms = arrayOf(
            intArrayOf(0, 2, 4, 6),
            intArrayOf(0, 3, 4, 7),
            intArrayOf(0, 2, 3, 5, 6),
            intArrayOf(0, 2, 5, 7)
        )

        private fun scalePitch(root: Int, scale: IntArray, degree: Int): Int {
            val oct = degree / scale.size
            val idx = degree % scale.size
            return root + oct * 12 + scale[idx]
        }

        fun fromMidi(data: MidiParser.TrackData, seed: Long = 12345L): GeneratedScore {
            require(data.beats.size >= 2) { "MIDI file has too few notes" }
            val seconds = ceil(data.duration).toInt().coerceIn(8, 180)
            val sectionSeconds = 8
            val hits = ArrayList<Hit>(data.beats.size)
            val instruments = Instrument.entries
            for (i in data.beats.indices) {
                val t = data.beats[i]
                if (t >= seconds - 0.1) break
                val section = (t / sectionSeconds).toInt().coerceAtLeast(0)
                val inst = instruments[section % instruments.size]
                val midi = data.pitches.getOrElse(i) { 60 }.coerceIn(36, 92)
                val vel = data.strengths.getOrElse(i) { 0.8 }
                val chordRoot = if (i % 8 == 0) (midi - 12).coerceIn(32, 60) else -1
                hits.add(Hit((t * SAMPLE_RATE).roundToInt(), midi, vel, inst, section, chordRoot))
            }
            val sectionCount = (hits.lastOrNull()?.section ?: 0) + 1
            return GeneratedScore(seconds, seed, hits, data.bpm, sectionCount, null)
        }

        fun create(seconds: Int, sectionSeconds: Int, seed: Long, plan: RunPlan? = null): GeneratedScore {
            require(seconds in 8..180 && sectionSeconds in 3..120)
            val random = Random(seed)
            val bpm = plan?.bpm ?: random.nextInt(96, 132)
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
                val baseTranspose = scene?.transpose ?: intArrayOf(0, 5, -3, 7)[section % 4]

                if (scene != null && scene.notes.any { it >= 0 }) {
                    val pattern = scene.notes
                    val chords = if (scene.chords.isNotEmpty()) scene.chords else listOf(0, -4, -2, -5)
                    var stepIndex = 0
                    while (true) {
                        val time = start + stepIndex * step
                        if (time >= end) break
                        val degree = pattern[stepIndex % pattern.size]
                        if (degree >= 0) {
                            val bar = stepIndex / 8
                            val chordOffset = chords[bar % chords.size]
                            val octaveShift = if (instrument == Instrument.TUBE) -12 else 0
                            val pitch = (scalePitch(key + baseTranspose, scale, degree) + octaveShift).coerceIn(36, 92)
                            val isDownbeat = (stepIndex % 8 == 0)
                            val isStrong = (stepIndex % 4 == 0)
                            val velocity = when {
                                isDownbeat -> 0.96
                                isStrong -> 0.80
                                else -> 0.62 + sceneRandom.nextDouble() * 0.16
                            }
                            val chordRoot = if (isDownbeat) (key + baseTranspose + chordOffset - 12).coerceIn(32, 60) else -1
                            hits += Hit((time * SAMPLE_RATE).roundToInt(), pitch, velocity, instrument, section, chordRoot)
                        }
                        stepIndex++
                    }
                    if (hits.none { it.section == section }) {
                        val pitch = key + baseTranspose
                        hits += Hit((start * SAMPLE_RATE).roundToInt(), pitch, 0.9, instrument, section, pitch - 12)
                    }
                    continue
                }

                val rhythm = scene?.let { rhythms[it.rhythm.ordinal] } ?: rhythms.random(random)
                val motif = IntArray(rhythm.size) { sceneRandom.nextInt(scale.size) }
                when (scene?.melody) {
                    MelodyContour.RISE -> motif.sort()
                    MelodyContour.FALL -> motif.sortDescending()
                    MelodyContour.CALL_RESPONSE -> for (i in motif.indices step 2) motif[i] = motif[0]
                    else -> Unit
                }
                var bar = 0
                while (start + bar * 8 * step < end) {
                    for (slot in rhythm.indices) {
                        val time = start + (bar * 8 + rhythm[slot]) * step
                        if (time >= end) break
                        val degree = (motif[slot] + if (bar % 2 == 1 && slot == motif.lastIndex) 1 else 0) % scale.size
                        val pitch = key + baseTranspose + scale[degree] - if (instrument == Instrument.TUBE) 12 else 0
                        val velocity = if (slot == 0) .95 else .55 + sceneRandom.nextDouble() * .25
                        val chordRoot = if (slot == 0) (key + baseTranspose - 12).coerceIn(32, 60) else -1
                        hits += Hit((time * SAMPLE_RATE).roundToInt(), pitch, velocity, instrument, section, chordRoot)
                    }
                    bar++
                }
            }
            return GeneratedScore(seconds, seed, hits, bpm, hits.last().section + 1, plan)
        }
    }
}
