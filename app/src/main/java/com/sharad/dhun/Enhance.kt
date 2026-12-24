package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/* Makes compressed music sound fuller while it plays. Pure maths, so it can be unit tested. */

data class Enh(val on: Boolean = false, val highs: Float = 0.6f, val bass: Float = 0.35f, val width: Float = 0.3f, val level: Boolean = true) {
    fun save() = "$on|$highs|$bass|$width|$level"

    companion object {
        fun load(s: String?): Enh = runCatching {
            val p = s!!.split('|')
            Enh(p[0].toBoolean(), p[1].toFloat().coerceIn(0f, 1f), p[2].toFloat().coerceIn(0f, 1f), p[3].toFloat().coerceIn(0f, 1f), p[4].toBoolean())
        }.getOrDefault(Enh())
    }
}

/** [loud] is in decibels, roughly as the ear hears it. [cutoff] is where compression removed the high notes; 0 means nothing is missing. */
data class Quality(val loud: Float, val cutoff: Int) {
    val label: String get() = when {
        cutoff == 0 || cutoff >= 19000 -> "Full sound"
        cutoff >= 17500 -> "Good quality"
        cutoff >= 15000 -> "Medium quality"
        else -> "Low quality"
    }
}

class Biquad(private val b0: Double, private val b1: Double, private val b2: Double, private val a1: Double, private val a2: Double) {
    private val z = DoubleArray(4)

    fun run(x: Double, ch: Int): Double {
        val i = ch * 2
        val y = b0 * x + z[i]
        z[i] = b1 * x - a1 * y + z[i + 1]
        z[i + 1] = b2 * x - a2 * y
        return y
    }

    companion object {
        private fun make(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) = Biquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        private fun w(f: Double, rate: Int) = 2 * PI * f.coerceAtMost(rate * 0.49) / rate

        fun low(f: Double, rate: Int, q: Double = 0.707): Biquad {
            val c = cos(w(f, rate)); val al = sin(w(f, rate)) / (2 * q)
            return make((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + al, -2 * c, 1 - al)
        }

        fun high(f: Double, rate: Int, q: Double = 0.707): Biquad {
            val c = cos(w(f, rate)); val al = sin(w(f, rate)) / (2 * q)
            return make((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + al, -2 * c, 1 - al)
        }

        fun shelf(f: Double, rate: Int, db: Double, top: Boolean): Biquad {
            val a = 10.0.pow(db / 40); val c = cos(w(f, rate)); val s = 2 * sqrt(a) * sin(w(f, rate)) / 2 * sqrt(2.0)
            return if (top) make(a * ((a + 1) + (a - 1) * c + s), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - s), (a + 1) - (a - 1) * c + s, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - s)
            else make(a * ((a + 1) - (a - 1) * c + s), 2 * a * ((a - 1) - (a + 1) * c), a * ((a + 1) - (a - 1) * c - s), (a + 1) + (a - 1) * c + s, -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - s)
        }
    }
}

/** Listens to a stretch of a song and works out its loudness and where its high notes stop. */
fun measure(x: FloatArray, rate: Int): Quality? {
    if (x.size < rate * 3) return null
    // Loudness: weighted towards what the ear notices, ignoring quiet passages.
    val hp = Biquad.high(70.0, rate)
    val sh = Biquad.shelf(1600.0, rate, 4.0, true)
    val block = rate * 2 / 5
    val power = DoubleArray(x.size / block)
    for (b in power.indices) { var s = 0.0; for (i in b * block until (b + 1) * block) { val v = sh.run(hp.run(x[i].toDouble(), 0), 0); s += v * v }; power[b] = s / block }
    val heard = power.filter { it > 1e-7 }
    if (heard.isEmpty()) return null
    val gate = heard.average() * 0.1
    val loud = (10 * log10(heard.filter { it > gate }.average()) - 0.7).toFloat()

    // Average strength of every frequency.
    val n = 2048
    val sp = Spectrum(n)
    val mag = FloatArray(n / 2)
    val sum = DoubleArray(n / 2)
    var f = 0
    while (f + n <= x.size) { sp.magnitudes(x, f, mag); for (k in mag.indices) sum[k] += mag[k].toDouble() * mag[k]; f += n * 2 }
    val hz = rate.toDouble() / n
    val half = (150 / hz).toInt()
    val db = DoubleArray(n / 2) { k -> var s = 0.0; var c = 0; for (j in max(1, k - half)..min(n / 2 - 1, k + half)) { s += sum[j]; c++ }; 10 * log10(s / c + 1e-14) }
    // Compression leaves a cliff: a steep drop that never recovers. A naturally soft recording slopes gently instead.
    val step = (900 / hz).toInt()
    var cut = 0
    var k = (5000 / hz).toInt()
    while (k + step < n / 2 - 2) {
        if (db[k] - db[k + step] > 18) {
            var most = -200.0
            for (j in k + step until n / 2) most = max(most, db[j])
            if (db[k] - most > 16) { cut = ((k + step / 2) * hz).toInt(); break }
        }
        k++
    }
    return Quality(loud, cut)
}

class Enhancer {
    private var rate = 0
    private var enh = Enh()
    private var hiFrom: Array<Biquad> = emptyArray()
    private var hiTo: Array<Biquad> = emptyArray()
    private var hiOut: Array<Biquad> = emptyArray()
    private var air = Biquad.low(1.0, 44100)
    private var bassIn: Array<Biquad> = emptyArray()
    private var bassOut: Array<Biquad> = emptyArray()
    private var bassShelf = Biquad.low(1.0, 44100)
    private var sideHigh = Biquad.low(1.0, 44100)
    private var rebuild = false
    private val hiEnv = DoubleArray(2)
    private val loEnv = DoubleArray(2)
    private var gain = 1.0
    private var wanted = 1.0
    private var glide = 0.0
    private var hiFall = 0.0
    private var loFall = 0.0
    private val late = Array(2) { DoubleArray(LOOK) }
    private var at = 0
    private var peak = 0.0
    private var hold = 1.0
    private var release = 0.0

    fun setup(rate: Int, e: Enh, q: Quality?, fresh: Boolean) {
        this.rate = rate
        enh = e
        val cut = q?.cutoff ?: 0
        rebuild = e.highs > 0 && cut in 5000..18500 && cut < rate * 0.45
        if (rebuild) {
            val c = cut.toDouble()
            // The octave below the cut is copied one octave up, which lands exactly in the gap.
            hiFrom = Array(2) { Biquad.high(c * 0.5, rate, if (it == 0) 0.541 else 1.307) }
            hiTo = Array(2) { Biquad.low(min(c * 0.92, rate * 0.24), rate, if (it == 0) 0.541 else 1.307) }
            hiOut = Array(3) { Biquad.high(c * 0.97, rate, listOf(0.518, 0.707, 1.932)[it]) }
        }
        air = Biquad.shelf(6500.0, rate, e.highs * (if (rebuild && cut < 15000) 4.0 else 2.5), true)
        bassIn = Array(2) { Biquad.low(110.0, rate, if (it == 0) 0.541 else 1.307) }
        bassOut = arrayOf(Biquad.high(75.0, rate), Biquad.low(260.0, rate))
        bassShelf = Biquad.shelf(95.0, rate, e.bass * 5.0, false)
        sideHigh = Biquad.high(220.0, rate)
        wanted = if (e.level && q != null) 10.0.pow((TARGET - q.loud).coerceIn(-12f, 8f) / 20.0) else 1.0
        if (fresh) {
            gain = wanted; hold = 1.0; peak = 0.0; at = 0
            late.forEach { it.fill(0.0) }; hiEnv.fill(0.0); loEnv.fill(0.0)
        }
        glide = 1 - exp(-1.0 / (0.12 * rate))
        hiFall = exp(-1.0 / (0.004 * rate))
        loFall = exp(-1.0 / (0.03 * rate))
        release = 1 - exp(-1.0 / (0.12 * rate))
    }

    private fun shape(x: Double, ch: Int): Double {
        var y = air.run(x, ch)
        if (rebuild) {
            var b = x
            for (s in hiFrom) b = s.run(b, ch)
            for (s in hiTo) b = s.run(b, ch)
            hiEnv[ch] = max(abs(b), hiEnv[ch] * hiFall)
            // Squaring doubles every frequency; dividing by the level keeps loud and soft passages natural.
            var h = if (hiEnv[ch] > 1e-5) b * b / hiEnv[ch] else 0.0
            for (s in hiOut) h = s.run(h, ch)
            y += h * 0.9 * enh.highs
        }
        if (enh.bass > 0) {
            var b = x
            for (s in bassIn) b = s.run(b, ch)
            loEnv[ch] = max(abs(b), loEnv[ch] * loFall)
            var h = if (loEnv[ch] > 1e-4) b * b / loEnv[ch] else 0.0
            for (s in bassOut) h = s.run(h, ch)
            y = bassShelf.run(y, ch) + h * 0.45 * enh.bass
        }
        return y
    }

    /** One moment of sound, one value per channel, changed in place. */
    fun run(v: DoubleArray, channels: Int) {
        gain += (wanted - gain) * glide
        for (c in 0 until channels) v[c] = shape(v[c] * gain, c)
        if (channels == 2 && enh.width > 0) {
            val mid = (v[0] + v[1]) / 2
            val side = (v[0] - v[1]) / 2
            // Bass stays in the middle, where it is strongest.
            val s = side + sideHigh.run(side, 0) * enh.width * 0.8
            v[0] = mid + s; v[1] = mid - s
        }
        // Turns loud moments down just before they arrive, so nothing crackles.
        var top = 0.0
        for (c in 0 until channels) top = max(top, abs(v[c]))
        peak = max(top, peak * 0.9995)
        val need = if (peak > CEILING) CEILING / peak else 1.0
        hold += (need - hold) * (if (need < hold) 0.06 else release)
        for (c in 0 until channels) {
            val out = late[c][at] * hold
            late[c][at] = v[c]
            val m = abs(out)
            v[c] = if (m <= 0.94) out else (0.94 + 0.06 * tanh((m - 0.94) / 0.06)) * (if (out < 0) -1 else 1)
        }
        at = (at + 1) % LOOK
    }

    companion object {
        const val TARGET = -14.5f
        private const val CEILING = 0.92
        private const val LOOK = 88
    }
}
