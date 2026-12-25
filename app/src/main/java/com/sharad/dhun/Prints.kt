package com.sharad.dhun

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/* Tells whether two files hold the same recording, by listening instead of reading names. Pure maths, so it can be unit tested. */

/** How much of a song is listened to, from the start. */
const val PRINT_SECONDS = 80
private const val PER_SECOND = 6
/** Two copies can start this many seconds apart, for example when a video has an intro. */
private const val SHIFT = 22 * PER_SECOND
/** At least this much must match. */
private const val OVERLAP = 30 * PER_SECOND

/**
 * One number for each sixth of a second. Its 24 bits say which notes are stronger than their neighbours and which are getting louder,
 * which stays the same when a song is re-encoded, made louder or loses its high notes. Null when there is too little to go on.
 */
fun soundPrint(x: FloatArray, rate: Int): IntArray? {
    if (rate < 8000) return null
    val n = if (rate > 30000) 16384 else 8192
    val frames = ((x.size - n).toLong() * PER_SECOND / rate).toInt()
    if (frames < OVERLAP) return null
    val sp = Spectrum(n)
    val mag = FloatArray(n / 2)
    val note = IntArray(n / 2) { k -> val hz = k * rate.toDouble() / n; if (hz < 110 || hz > 2100) -1 else (12 * log2(hz / 440)).roundToInt().mod(12) }
    val now = Array(frames) { FloatArray(12) }
    for (f in 0 until frames) {
        sp.magnitudes(x, (f.toLong() * rate / PER_SECOND).toInt(), mag)
        val c = now[f]
        for (k in note.indices) if (note[k] >= 0) c[note[k]] += mag[k] * mag[k]
        for (k in 0 until 12) c[k] = sqrt(c[k])
    }
    val out = IntArray(frames)
    val before = PER_SECOND / 2
    for (f in 0 until frames) {
        val c = now[f]
        if (c.sum() < 1e-4f) continue // silence has no print
        val old = now[max(0, f - before)]
        val a = c.sum() + 1e-9f; val b = old.sum() + 1e-9f
        var w = 0
        for (k in 0 until 12) {
            if (c[k] > c[(k + 1) % 12]) w = w or (1 shl k)
            if (c[k] / a > old[k] / b) w = w or (1 shl (12 + k))
        }
        out[f] = w
    }
    // A steady tone or near silence would "match" anything like it.
    return if (out.map { it and 0xfff }.toSet().size < 16) null else out
}

/** The share of differing bits at the best alignment: near 0 for the same recording, near 0.5 for different ones. */
fun printGap(a: IntArray, b: IntArray): Float {
    fun at(shift: Int, step: Int): Float {
        val from = max(0, -shift); val to = min(a.size, b.size - shift)
        if (to - from < OVERLAP) return 1f
        var bad = 0; var n = 0
        var i = from
        while (i < to) { val x = a[i]; val y = b[i + shift]; if (x != 0 && y != 0) { bad += Integer.bitCount(x xor y); n++ }; i += step }
        return if (n * step < OVERLAP * 2 / 3) 1f else bad / (24f * n)
    }
    var best = 1f; var where = 0
    for (s in -SHIFT..SHIFT) { val g = at(s, 3); if (g < best) { best = g; where = s } }
    for (s in where - 1..where + 1) best = min(best, at(s, 1))
    return best
}

/** Set between what copies score and what different songs score. */
const val SAME_SOUND = 0.27f

/** Pairs worth comparing closely: they share several exact moments at one alignment. Avoids comparing every song with every other. */
fun soundPairs(prints: Map<String, IntArray>): Set<Pair<String, String>> {
    val ids = prints.keys.toList()
    val seen = HashMap<Int, ArrayList<Long>>()
    ids.forEachIndexed { i, p ->
        val w = prints.getValue(p)
        // Each moment is filed once, and moments shared by a great many songs say nothing.
        val done = HashSet<Int>()
        w.forEachIndexed { t, v -> if (v != 0 && done.add(v)) seen.getOrPut(v) { ArrayList(2) } += i.toLong() shl 32 or t.toLong() }
    }
    val votes = HashMap<Long, Int>()
    for (l in seen.values) {
        if (l.size < 2 || l.size > 40) continue
        for (x in 0 until l.size) for (y in x + 1 until l.size) {
            val a = (l[x] ushr 32).toInt(); val b = (l[y] ushr 32).toInt()
            val shift = (l[y] and 0xffffffffL).toInt() - (l[x] and 0xffffffffL).toInt()
            if (abs(shift) > SHIFT) continue
            for (q in listOf(shift, shift + 1)) votes.merge((a.toLong() shl 40) or (b.toLong() shl 16) or (q + 30000).toLong(), 1, Int::plus)
        }
    }
    return votes.filter { it.value >= 3 }.keys.map { ids[(it ushr 40).toInt()] to ids[((it ushr 16) and 0xffffff).toInt()] }.toSet()
}
