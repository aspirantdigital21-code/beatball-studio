package com.pxr.beatball.audio

import kotlin.math.*

/** In-place radix-2 FFT, using FloatArray storage like the web reference. */
object Fft {
    fun transform(re: FloatArray, im: FloatArray) {
        val n = re.size
        require(n > 0 && (n and (n - 1)) == 0 && im.size == n)
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val r = re[i]; re[i] = re[j]; re[j] = r
                val v = im[i]; im[i] = im[j]; im[j] = v
            }
        }
        var length = 2
        while (length <= n) {
            val angle = -2 * PI / length
            val wr = cos(angle); val wi = sin(angle)
            for (i in 0 until n step length) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until length / 2) {
                    val u = i + k; val v = u + length / 2
                    val tr = re[v] * cr - im[v] * ci
                    val ti = re[v] * ci + im[v] * cr
                    re[v] = (re[u] - tr).toFloat(); im[v] = (im[u] - ti).toFloat()
                    re[u] = (re[u] + tr).toFloat(); im[u] = (im[u] + ti).toFloat()
                    val nr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr; cr = nr
                }
            }
            if (length == n) break
            length *= 2
        }
    }
}
