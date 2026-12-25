package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/* Ten-band equaliser. Pure maths, so it can be unit tested. */

val EQ_BANDS = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
const val EQ_RANGE = 12f

data class Eq(val on: Boolean = false, val name: String = "Flat", val preamp: Float = 0f, val gains: List<Float> = List(10) { 0f }) {
    fun save() = "$on|$name|$preamp|" + gains.joinToString(",")

    companion object {
        fun load(s: String?): Eq = runCatching {
            val p = s!!.split('|')
            Eq(p[0].toBoolean(), p[1], p[2].toFloat(), p[3].split(',').map { it.toFloat().coerceIn(-EQ_RANGE, EQ_RANGE) }.also { require(it.size == 10) })
        }.getOrDefault(Eq())

        val presets: List<Eq> = listOf(
            preset("Flat", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            preset("Bass boost", 6, 6, 5, 3, 1, 0, 0, 0, 0, 0),
            preset("Rock", 5, 4, 2, 0, -1, -1, 1, 3, 4, 4),
            preset("Pop", -1, 1, 3, 4, 3, 1, 0, 0, 1, 1),
            preset("Dance", 6, 5, 2, 0, -1, -2, 0, 2, 3, 3),
            preset("Vocal", -4, -3, -1, 1, 3, 4, 4, 2, 0, -1),
            preset("Classical", 3, 2, 1, 0, 0, 0, -1, 0, 2, 3),
            preset("Acoustic", 3, 3, 2, 1, 1, 1, 2, 2, 2, 1),
            preset("Treble boost", 0, 0, 0, 0, 0, 1, 3, 5, 6, 6),
            preset("Cyber", 7, 6, 3, -1, -3, -2, 1, 4, 5, 4),
            preset("Synthwave", 5, 5, 3, 1, -1, 0, 2, 3, 4, 3),
            preset("Cinema", 5, 4, 2, 0, 1, 2, 3, 2, 2, 1),
            preset("Lo-fi", 3, 4, 3, 2, 1, 0, -2, -4, -7, -9),
            preset("Night", -5, -4, -2, 0, 2, 2, 1, 0, -2, -4),
        )

        private fun preset(name: String, vararg g: Int) = Eq(true, name, if (g.max() > 2) -g.max() * 0.4f else 0f, g.map { it.toFloat() })
    }
}

class EqFilter {
    private var channels = 0
    private var count = 0
    private val c = Array(10) { DoubleArray(5) }
    private var z = Array(0) { DoubleArray(0) }
    private var level = 1.0

    fun setup(rate: Int, channels: Int, eq: Eq) {
        if (channels != this.channels) { this.channels = channels; z = Array(channels) { DoubleArray(20) } }
        level = 10.0.pow(eq.preamp / 20.0)
        count = 0
        // Every band keeps its place even at zero, so moving a slider doesn't cause a click.
        for (i in 0 until 10) {
            val f = EQ_BANDS[i].toDouble()
            if (f > rate * 0.45) break
            val a = 10.0.pow(eq.gains[i] / 40.0)
            val w = 2 * PI * f / rate
            val alpha = sin(w) / (2 * 1.41)
            val a0 = 1 + alpha / a
            c[i][0] = (1 + alpha * a) / a0
            c[i][1] = -2 * cos(w) / a0
            c[i][2] = (1 - alpha * a) / a0
            c[i][3] = c[i][1]
            c[i][4] = (1 - alpha / a) / a0
            count++
        }
    }

    fun clear() { z.forEach { it.fill(0.0) } }

    fun run(x: Double, ch: Int): Double {
        var v = x * level
        val s = z[ch]
        for (i in 0 until count) {
            val k = c[i]
            val y = k[0] * v + s[i * 2]
            s[i * 2] = k[1] * v - k[3] * y + s[i * 2 + 1]
            s[i * 2 + 1] = k[2] * v - k[4] * y
            v = y
        }
        // Rounds off peaks that would otherwise crackle.
        val m = abs(v)
        return if (m <= 0.85) v else (0.85 + 0.15 * tanh((m - 0.85) / 0.15)) * (if (v < 0) -1 else 1)
    }
}
