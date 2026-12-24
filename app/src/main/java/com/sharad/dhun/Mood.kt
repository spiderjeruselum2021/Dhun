package com.sharad.dhun

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/* Judges how lively a song is from its sound. Pure maths, so it can be unit tested. */

/** [energy] only means something when compared with other songs. [bpm] is 0 when there is no clear beat. */
data class Sound(val energy: Float, val bpm: Int)

val MOODS = listOf("Calm", "Easy-going", "Upbeat", "High energy")

fun analyse(x: FloatArray, rate: Int): Sound? {
    val n = 1024
    val hop = 512
    if (rate <= 0 || x.size < rate * 4) return null
    val frames = (x.size - n) / hop
    val sp = Spectrum(n)
    val mag = FloatArray(n / 2)
    var old = FloatArray(n / 2)
    var now = FloatArray(n / 2)
    val flux = FloatArray(frames)
    var loud = 0.0
    var bright = 0.0
    var total = 0.0
    for (f in 0 until frames) {
        sp.magnitudes(x, f * hop, mag)
        var sum = 0f
        var high = 0f
        var up = 0f
        for (k in 1 until n / 2) {
            val m = sqrt(mag[k]) // softens peaks so one instrument does not decide everything
            now[k] = m
            sum += m
            if (k * rate / n > 2500) high += m
            if (f > 0) up += max(0f, m - old[k])
        }
        val e = sum + 1e-6f
        flux[f] = if (sum < 0.02f) 0f else up / e
        loud += sum
        bright += high
        total += sum
        val t = old; old = now; now = t
    }
    if (total < 1e-3) return null
    val busy = flux.average()
    val rms = sqrt(x.fold(0.0) { a, v -> a + v * v } / x.size)

    // Tempo: the delay at which the pattern of note starts best matches itself.
    val mean = busy.toFloat()
    val o = FloatArray(frames) { max(0f, flux[it] - mean) }
    val power = o.fold(0.0) { a, v -> a + v * v } + 1e-9
    val perSec = rate.toDouble() / hop
    fun match(lag: Int): Double { var s = 0.0; for (i in lag until frames) s += o[i] * o[i - lag]; return s / power }
    var bestLag = 0
    var best = 0.0
    for (lag in (perSec * 60 / 190).toInt()..(perSec * 60 / 55).toInt()) {
        if (lag < 2 || lag >= frames / 2) continue
        val bpm = 60 * perSec / lag
        val liking = exp(-0.5 * (ln(bpm / 112) / 0.5).pow(2.0))
        val s = (match(lag) + 0.5 * max(match(lag * 2), match(lag * 2 + 1))) * liking
        if (s > best) { best = s; bestLag = lag }
    }
    val pulse = if (bestLag > 0) match(bestLag).coerceIn(0.0, 1.0) else 0.0
    val bpm = if (bestLag > 0 && pulse > 0.15) {
        val a = match(bestLag - 1); val b = match(bestLag); val c = match(bestLag + 1)
        val shift = if (abs(a - 2 * b + c) > 1e-9) (0.5 * (a - c) / (a - 2 * b + c)).coerceIn(-0.5, 0.5) else 0.0
        (60 * perSec / (bestLag + shift)).toInt()
    } else 0

    val level = ((20 * log10(rms + 1e-6) + 32) / 26).coerceIn(0.0, 1.0)
    val pace = if (bpm > 0) ((bpm - 65) / 90.0).coerceIn(0.0, 1.0) else 0.25
    val energy = 0.36 * min(1.0, busy / 0.22) + 0.24 * min(1.0, bright / total / 0.65) + 0.18 * level + 0.12 * pulse + 0.10 * pace
    return Sound(energy.toFloat(), bpm)
}

/** Moods are relative: the calmest part of this library is "Calm", the liveliest is "High energy". */
fun moodsOf(sounds: Map<String, Sound>): Map<String, String> {
    if (sounds.size < 4) return sounds.mapValues { MOODS[(it.value.energy * 4).toInt().coerceIn(0, 3)] }
    val order = sounds.values.map { it.energy }.sorted()
    fun cut(p: Double) = order[(p * (order.size - 1)).toInt()]
    val a = cut(0.28); val b = cut(0.55); val c = cut(0.80)
    return sounds.mapValues { (_, s) -> MOODS[if (s.energy <= a) 0 else if (s.energy <= b) 1 else if (s.energy <= c) 2 else 3] }
}
