package com.pxr.beatball.audio

import kotlin.math.*

object BeatDetector {
    enum class BandPreset(val minBin: Int, val maxBin: Int) {
        FULL(1, 99),
        BASS(1, 18),
        MELODY(12, 96)
    }

    const val FFT_SIZE = 1024
    const val HOP = 512
    const val MAX_ANALYSIS_SECONDS = 90
    const val DEFAULT_SENSITIVITY = 1.1
    private const val HALF_WINDOW = 43
    enum class HitMode(val gap: Double, val thresholdScale: Double) {
        BALANCED(.20, 1.0),
        MELODY(.115, .72),
        ACCENTS(.32, 1.25)
    }

    data class Analysis(val flux: DoubleArray, val hopTime: Double, val windowOffset: Double = 0.0)
    data class Result(val beats: DoubleArray, val bpm: Int)

    fun analyze(
        mono: FloatArray,
        sampleRate: Int,
        band: BandPreset = BandPreset.FULL
    ): Analysis {
        require(sampleRate > 0)
        val n = min(mono.size.toLong(), sampleRate.toLong() * MAX_ANALYSIS_SECONDS).toInt()
        val count = if (n < FFT_SIZE) 0 else 1 + (n - FFT_SIZE) / HOP
        val flux = DoubleArray(count)
        val window = FloatArray(FFT_SIZE) { (0.5 - 0.5 * cos(2 * PI * it / (FFT_SIZE - 1))).toFloat() }
        val previous = FloatArray(100)
        val re = FloatArray(FFT_SIZE)
        val im = FloatArray(FFT_SIZE)
        for (frame in flux.indices) {
            val p = frame * HOP
            for (i in re.indices) {
                re[i] = mono[p + i] * window[i]
                im[i] = 0f
            }
            Fft.transform(re, im)
            var sum = 0.0
            for (k in band.minBin..band.maxBin) {
                val value = ln1p(10 * hypot(re[k].toDouble(), im[k].toDouble()))
                val delta = value - previous[k]
                if (delta > 0) sum += delta
                previous[k] = value.toFloat()
            }
            flux[frame] = sum
        }
        return Analysis(flux, HOP.toDouble() / sampleRate, (FFT_SIZE - HOP) / (2.0 * sampleRate))
    }

    fun pick(analysis: Analysis, sensitivity: Double = DEFAULT_SENSITIVITY, mode: HitMode = HitMode.BALANCED): Result {
        val f = analysis.flux; val n = f.size
        if (n < 3) return Result(DoubleArray(0), 0)
        val mu = f.average()
        val sd = sqrt(f.sumOf { (it - mu) * (it - mu) } / n)
        val prefix = DoubleArray(n + 1)
        for (i in f.indices) prefix[i + 1] = prefix[i] + f[i]
        val out = DoubleArray(n); var size = 0; var last = Double.NEGATIVE_INFINITY; var lastPeak = 0.0; var clusterStart = last
        for (i in 1 until n - 1) {
            val a = max(0, i - HALF_WINDOW)
            val b = min(n, i + HALF_WINDOW)
            val lm = (prefix[b] - prefix[a]) / (b - a)
            if (f[i] > f[i - 1] && f[i] >= f[i + 1] && f[i] > lm + sensitivity * mode.thresholdScale * sd) {
                val curvature = f[i - 1] - 2 * f[i] + f[i + 1]
                val fraction = (.5 * (f[i - 1] - f[i + 1]) / curvature).coerceIn(-.5, .5)
                val time = (i + fraction) * analysis.hopTime + analysis.windowOffset
                if (time - clusterStart >= mode.gap && time - last >= mode.gap) {
                    out[size++] = time
                    clusterStart = time
                } else {
                    if (time - clusterStart >= mode.gap || f[i] <= lastPeak) continue
                    // Keep the stronger attack in a cluster without shifting the previous cluster.
                    out[size - 1] = time
                }
                last = time
                lastPeak = f[i]
            }
        }
        val beats = out.copyOf(size)
        return Result(beats, bpm(beats))
    }

    fun bpm(beats: DoubleArray): Int {
        if (beats.size < 3) return 0
        val intervals = DoubleArray(beats.size - 1) { beats[it + 1] - beats[it] }
        intervals.sort()
        var m = intervals[intervals.size / 2]
        if (m <= 0 || !m.isFinite()) return 0
        while (60 / m > 180) m *= 2
        while (60 / m < 70) m /= 2
        return (60 / m).roundToInt()
    }
}
