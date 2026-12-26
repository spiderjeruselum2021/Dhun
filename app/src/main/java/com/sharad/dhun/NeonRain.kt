package com.sharad.dhun

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/* The rain that falls over "Neon rain" and "Your video", heavier when the music is louder. */

/** What the rain and its light are drawn with. Points are x, y pairs. */
interface Pen {
    fun line(p: FloatArray, n: Int, width: Float, argb: Int)
    /** A soft spot of light, added to what is underneath. */
    fun glow(x: Float, y: Float, rx: Float, ry: Float, argb: Int)
}

private fun mixed(a: Int, b: Int, t: Float): Int {
    fun m(s: Int) = ((a shr s and 255) + ((b shr s and 255) - (a shr s and 255)) * t).roundToInt() shl s
    return 0xFF000000.toInt() or m(16) or m(8) or m(0)
}
private fun Int.at(alpha: Float): Int = (this and 0xFFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24)
private fun rnd(i: Int, j: Int = 0): Float { val x = sin(i * 127.1f + j * 311.7f) * 43758.547f; return x - floor(x) }

private val drop = FloatArray(4)

/** Rain in three depths. [near] picks the few large drops in front, or the many small ones behind. */
fun rain(e: Pen, w: Float, h: Float, c: IntArray, time: Float, strength: Float, near: Boolean) {
    val k = min(w, h) / 100f
    val slant = 0.10f
    val col = mixed(c[0], 0xFFFFFFFF.toInt(), 0.72f)
    for (i in 0 until if (near) 46 else 120) {
        val d = if (near) 1f else 0.35f + 0.4f * rnd(i, 31)
        val len = h * (0.05f + 0.05f * rnd(i, 32)) * d * 1.25f
        val run = rnd(i, 33) + time * (1.5f + 0.5f * rnd(i, 34)) * (0.5f + 0.6f * d); val round = floor(run)
        val y = (run - round) * (h + len * 2) - len
        val x = w * (1.15f * rnd(i, 35 + round.toInt() % 50)) - slant * y
        drop[0] = x; drop[1] = y; drop[2] = x - slant * len; drop[3] = y + len
        e.line(drop, 2, k * (if (near) 0.42f else 0.2f + 0.12f * d), col.at((if (near) 0.20f else 0.13f + 0.14f * d) * (0.7f + 0.6f * strength)))
    }
}
