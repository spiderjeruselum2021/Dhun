package com.sharad.dhun

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/* How the visuals hear the music: where the beats are, and how lively each part of the sound is. No Android code, so it can be tested. */

/** One hit: the place in the sound where it starts, how hard it is, from about 0.35 to 1, and its [kind]: 0 for a beat (mostly the kick drum), 1 for a snare or clap, 2 for a hi-hat. */
class Hit(val at: Long, val power: Float, val kind: Int = 0)

/**
 * Finds beats in the sound that is about to be heard. It works through the sound in small steps of equal length, so it hears the same beats
 * however quickly the screen is drawn. What counts is how suddenly the sound grows, compared with the last second or two, so loud, dense
 * recordings and soft ones are treated alike.
 */
class Ears {
    private val spectrum = Spectrum(SIZE)
    private val sound = FloatArray(SIZE)
    private val mag = FloatArray(SIZE / 2)
    private val one = FloatArray(SIZE / 2); private val two = FloatArray(SIZE / 2); private val now = FloatArray(SIZE / 2)
    private var done = -1L
    private val past = Array(4) { FloatArray(KEEP) }   // growth of the low notes, of everything, of the middle and of the high notes
    private val sorted = FloatArray(KEEP)
    private var count = 0L
    private val lastAt = LongArray(3) { -1L }
    private var lastLow = 0L
    private val top = FloatArray(4)

    /** Listens on until [to] and calls [found] for every new beat. A [keen] listener also reports softer ones. */
    fun hear(ring: SoundRing, to: Long, keen: Float, found: (Hit) -> Unit) {
        val end = min(to, ring.written); val rate = ring.rate
        // After a jump or a long pause there is no point in catching up
        if (done < 0 || end - done > rate || done - end > HOP) { done = end - end % HOP - HOP; count = 0; lastLow = 0; top.fill(0f); one.fill(0f); two.fill(0f) }
        while (done + HOP <= end) { done += HOP; step(ring, rate, keen, found) }
    }

    private fun step(ring: SoundRing, rate: Int, keen: Float, found: (Hit) -> Unit) {
        ring.read(sound, done); spectrum.magnitudes(sound, 0, mag)
        val hz = rate.toFloat() / SIZE; val lowTo = max(3, (160 / hz).toInt()); val allTo = min(mag.size - 1, (9000 / hz).toInt())
        var low = 0f; var all = 0f; var mid = 0f; var high = 0f; val midFrom = (900 / hz).toInt(); val midTo = (3600 / hz).toInt(); val highFrom = (6000 / hz).toInt()
        for (k in 1..allTo) {
            // Growth is judged on a scale close to how loud things sound. Two steps back, so that a slower attack counts in full.
            now[k] = ln(1f + 300f * mag[k]); val up = max(0f, now[k] - two[k]); if (k <= lowTo) low += up; all += up; if (k in midFrom..midTo) mid += up; if (k >= highFrom) high += up
        }
        low /= lowTo; all /= allTo; mid /= midTo - midFrom + 1; high /= max(1, allTo - highFrom + 1)
        one.copyInto(two); now.copyInto(one)
        val i = (count % KEEP).toInt(); past[0][i] = low + WIDE * all; past[1][i] = all; past[2][i] = mid; past[3][i] = high; count++
        if (count < 12) return
        // The step before this one is a beat if it stands higher than its neighbours and well above what is usual
        val t = count - 2; val at = done - HOP - OFFSET
        val strong = judge(0, t, keen); if (strong > 0) lastLow = t
        // Music without low hits still has a pulse: then every sudden sound counts
        val free = if (t - lastLow > 2.2f * rate / HOP) judge(1, t, keen) else 0f
        val power = max(strong, free * 0.8f)
        if (power > 0 && report(0, at, rate * 0.20f)) found(Hit(at, power))
        // A snare is a burst in the middle, a hi-hat one at the very top only
        val snare = judge(2, t, keen); val hat = judge(3, t, keen)
        if (snare > 0.5f && report(1, at, rate * 0.16f)) found(Hit(at, snare, 1)) else if (hat > 0 && report(2, at, rate * 0.09f)) found(Hit(at, hat, 2))
    }
    private fun report(kind: Int, at: Long, rest: Float): Boolean { if (lastAt[kind] in 0..at && at - lastAt[kind] <= rest) return false; lastAt[kind] = at; return true }

    private fun get(b: Int, t: Long) = past[b][(t.mod(KEEP.toLong())).toInt()]
    private fun judge(b: Int, t: Long, keen: Float): Float {
        val v = get(b, t); top[b] *= 0.9985f
        if (v < get(b, t - 1) || v <= get(b, t + 1) || v < get(b, t - 2)) return 0f
        val n = min(count, KEEP.toLong()).toInt(); System.arraycopy(past[b], 0, sorted, 0, n); sorted.sort(0, n)
        val usual = sorted[n / 2]; val spread = sorted[(n * 0.8f).toInt()] - usual
        val need = usual + (0.10f + 0.9f * spread) / keen
        if (v < need || v < top[b] * 0.48f / keen) return 0f
        top[b] = max(top[b], v)
        return (0.35f + 0.65f * (v / top[b])).coerceIn(0f, 1f)
    }

    companion object {
        private const val SIZE = 1024
        const val HOP = 441
        /** How much the rest of the sound counts beside the low notes: a drum is heard everywhere at once, a bass note is not. */
        private const val WIDE = 0.15f
        private const val KEEP = 150
        /** From the end of the stretch of sound in which a beat stands out most back to where it starts. */
        private const val OFFSET = 660L
        /** How far ahead a beat is announced, in seconds. Dhun prepares its sound 0.4 seconds early, so this much is always there. */
        const val LEAD = 0.30f
    }
}

/**
 * Evens out the loudness, so that a soft song moves the picture as much as a loud one, and brings out what changes in dense music, where every bar
 * would otherwise stay near the top.
 */
class Tuner {
    private var peak = 0.5f
    private var usual = FloatArray(0)

    /** [bars] go from low notes to high ones. [life] says how much changes are stretched; [low], [mid] and [high] make each part stronger or weaker. */
    fun step(bars: FloatArray, dt: Float, gain: Float, life: Float, low: Float, mid: Float, high: Float) {
        if (usual.size != bars.size) usual = bars.copyOf()
        var top = 0f; for (b in bars) top = max(top, b)
        // Up quickly, down over about ten seconds; near silence stays small
        peak += (max(top, 0.16f) - peak) * min(1f, dt * (if (top > peak) 3f else 0.1f))
        for (i in bars.indices) {
            val x = bars[i] / peak * 0.90f; usual[i] += (x - usual[i]) * min(1f, dt * 0.7f)
            val q = i / max(1f, bars.size - 1f); val part = if (q < 0.4f) low + (mid - low) * smoothly((q - 0.14f) / 0.26f) else mid + (high - mid) * smoothly((q - 0.52f) / 0.26f)
            bars[i] = ((x + life * (x - usual[i]) - 0.22f * life * usual[i]) * gain * part).coerceIn(0f, 1f)
        }
    }
    private fun smoothly(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
}

/**
 * Works out from taps how late the sound reaches the ear. [taps] are places in the sound as they would be without any delay, [beats] where its beats are,
 * both in seconds. Null when the taps don't agree.
 */
fun tapDelay(taps: List<Float>, beats: List<Float>): Float? {
    if (taps.size < 6 || beats.size < 4) return null
    var best = -1f; var delay = 0f
    for (i in -15..60) {
        val d = i * 0.01f; var s = 0f
        for (t in taps) { var near = 1f; for (b in beats) near = min(near, kotlin.math.abs(t - d - b)); s += max(0f, 1 - near / 0.07f) }
        // Where several delays fit equally well, a beat apart, the shortest is the likely one
        s -= kotlin.math.abs(d) * 0.35f; if (s > best) { best = s; delay = d }
    }
    return if (best > taps.size * 0.45f) delay else null
}

/** Hears which of the twelve notes are sounding, whatever their octave, and which one the music keeps coming back to. */
class Pitch {
    private val spectrum = Spectrum(4096)
    private val mag = FloatArray(2048)
    private val raw = FloatArray(12)
    private val often = FloatArray(12)
    val notes = FloatArray(12)
    /** The note heard most over the last half minute, 0 for C. */
    var home = 0; private set
    private var wait = 0f
    private var top = 0.01f

    /** [s] holds the last 4096 samples. The work is done about 20 times a second, and [notes] glides in between. */
    fun hear(s: FloatArray, rate: Int, dt: Float) {
        wait -= dt
        if (wait <= 0f) {
            wait = 0.05f; spectrum.magnitudes(s, 0, mag); raw.fill(0f); val hz = rate / 4096f
            // Only clear peaks count, and each is placed between the steps of the measurement
            for (k in max(2, (110 / hz).toInt())..min(mag.size - 2, (2100 / hz).toInt())) {
                val m = mag[k]; if (m < mag[k - 1] || m <= mag[k + 1]) continue
                val a = mag[k - 1]; val c = mag[k + 1]; val shift = if (a + c - 2 * m < -1e-9f) 0.5f * (a - c) / (a - 2 * m + c) else 0f
                val f = (k + shift) * hz; val step = 12 * ln(f / 261.6256f) / ln(2f); val near = kotlin.math.round(step); val off = step - near
                if (kotlin.math.abs(off) < 0.42f) raw[Math.floorMod(near.toInt(), 12)] += kotlin.math.sqrt(m) * (1 - off * off * 4) / (1 + f / 900f)
            }
            var best = 0f; for (v in raw) best = max(best, v); top = max(best, top * 0.985f)
            for (i in 0 until 12) { val v = raw[i] / max(top, 0.02f); raw[i] = if (v < 0.28f) 0f else v; often[i] = often[i] * 0.9985f + raw[i] * raw[i] }
            // A new resting note has to be clearly ahead, or the picture would keep turning
            var h = home; for (i in 0 until 12) if (often[i] > often[h]) h = i; if (often[h] > often[home] * 1.15f) home = h
        }
        for (i in 0 until 12) notes[i] += (raw[i] - notes[i]) * min(1f, dt * (if (raw[i] > notes[i]) 22f else 5f))
    }
    fun rest(dt: Float) { for (i in 0 until 12) notes[i] *= max(0f, 1 - dt * 4) }
}
