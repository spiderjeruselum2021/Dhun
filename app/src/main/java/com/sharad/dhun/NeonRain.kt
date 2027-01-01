package com.sharad.dhun

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/* The rain that falls over "Neon rain" and "Your video", heavier when the music is louder. Then what keeps the dancer of "Neon rain" in time, and the light of her bat. */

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

// ---- The dancer

/** Seconds of the clip from one of her movements to the next. They were set this evenly when the clip was made, the first at its very start. */
const val DANCE_BEAT = 0.5f

/** Where the bat is in every picture of the clip: the moment of the picture, and the far end and the handle's end of the bat, in points of a picture 1280 wide. */
class BatTrack(data: ByteArray) {
    val n: Int; val length: Float
    private val time: IntArray; private val ends: FloatArray
    init {
        val b = ByteBuffer.wrap(data); n = b.getInt(); length = b.getInt() / 1e6f; time = IntArray(n); ends = FloatArray(n * 4)
        for (i in 0 until n) { time[i] = b.getInt(); for (j in 0..3) ends[i * 4 + j] = b.getShort() / 8f }
    }
    fun at(i: Int, j: Int) = ends[i * 4 + j]
    fun time(i: Int) = time[i] / 1e6f
    /** The picture that is on screen [us] microseconds into the clip: the last one that has begun. */
    fun picture(us: Long): Int { var a = 0; var b = n - 1; while (a < b) { val m = (a + b + 1) / 2; if (time[m] <= us) a = m else b = m - 1 }; return a }
}

/** Keeps the dancer in time. It listens for the beats that are coming and says how fast the clip should run, so that one of her movements lands on each of them. She only ever moves forwards, and her pace changes gently. */
class Dance {
    var track: BatTrack? = null
    /** The moment in the clip of the picture that went to the screen last, in microseconds. The player's own thread tells it. */
    @Volatile var shown = 0L
    /** How fast the clip should run. It changes at most three times a second. */
    var rate = 1f; private set
    val ink = intArrayOf(-1, -1, -1)
    var flash = 0f; private set
    var bass = 0f; private set
    var drop = 0f; private set
    private val tempo = Tempo(2f)
    private var at = 0f; private var lead = 0f; private var pace = 1f; private var gap = 0.5f; private var since = 1f; private var double = false
    private var seed = 1
    /** x, y, speed x, speed y, age and life of each spark, in the clip's own points. */
    val sparks = Array(48) { FloatArray(6).also { it[4] = 9f } }
    private var next = 0

    /** Takes the player's place in the clip, in seconds. Pictures can reach the screen a little before their time, and that is allowed for. */
    fun place(now: Float) {
        val long = track?.length ?: 0f; var off = shown / 1e6f + 0.01f - now
        if (long > 0) { if (off > long / 2) off -= long else if (off < -long / 2) off += long }
        if (abs(off) < 0.15f) lead += (off - lead) * 0.05f
        at = now + lead
    }

    /** [soon] is the time until a beat that has just been noticed, or below zero, and [beat] tells that one is heard right now. */
    fun step(dt: Float, playing: Boolean, soon: Float, beat: Boolean, kick: Float, low: Float, falling: Float) {
        flash = kick; drop = falling; bass += (low - bass) * min(1f, dt * 8)
        for (s in sparks) if (s[4] < s[5]) { s[4] += dt; s[0] += s[2] * dt; s[1] += s[3] * dt; s[3] += 900 * dt; s[2] *= 1 - min(0.5f, 1.6f * dt) }
        if (!playing) return
        tempo.step(dt, soon) {}
        steer(dt)
        if (beat && kick > 0.45f) burst(if (falling > 0.3f) 26 else (4 + 10 * kick).toInt())
    }

    private fun steer(dt: Float) {
        since += dt
        // Small errors of the measured tempo are smoothed away, a new tempo is taken over at once
        gap = if (abs(tempo.gap - gap) > 0.12f * gap) tempo.gap else gap + (tempo.gap - gap) * min(1f, dt * 1.5f)
        // In a slow song she moves twice for each beat
        double = if (double) gap > 0.68f else gap > 0.76f
        val even = DANCE_BEAT * (if (double) 2 else 1) / gap; var due = -1f
        for (c in tempo.cues) if (!c.done && c.due > 0.01f && (due < 0 || c.due < due)) due = c.due
        val want = if (due < 0) 0.9f else {
            // How far she would be past a movement when the beat comes, and what it takes to put that right within a second. From half way she hurries on rather than waits.
            val land = (at + even * due) / DANCE_BEAT; var off = land - land.roundToInt(); if (off > 0.4f) off -= 1f
            even - off * DANCE_BEAT / 0.9f
        }
        pace += (want.coerceIn(0.6f, 1.7f) - pace).coerceIn(-1.6f * dt, 1.6f * dt)
        if (since > 0.34f && abs(pace - rate) > 0.012f) { rate = pace; since = 0f }
    }

    private fun burst(many: Int) {
        val t = track ?: return; val i = t.picture(shown); val b = (i + t.n - 3) % t.n; val gone = (t.time(i) - t.time(b)).let { if (it <= 0) it + t.length else it }
        // They fly off the far end the way it is moving
        val vx = (t.at(i, 0) - t.at(b, 0)) / gone; val vy = (t.at(i, 1) - t.at(b, 1)) / gone
        repeat(many) { val s = sparks[next]; next = (next + 1) % sparks.size; val q = 0.45f + 0.55f * rnd(seed, 1); val far = 260f * (0.3f + rnd(seed, 4)); val turn = rnd(seed, 2) * 6.2832f
            s[0] = t.at(i, 2) + (t.at(i, 0) - t.at(i, 2)) * q; s[1] = t.at(i, 3) + (t.at(i, 1) - t.at(i, 3)) * q; s[2] = vx * 0.3f + sin(turn) * far; s[3] = vy * 0.3f + sin(turn + 1.571f) * far - 120; s[4] = 0f; s[5] = 0.3f + 0.35f * rnd(seed, 3); seed = (seed + 1) % 5000 }
    }
}

private val seg = FloatArray(4); private val way = FloatArray(40)
private fun Pen.stroke(ax: Float, ay: Float, bx: Float, by: Float, wide: Float, argb: Int) { seg[0] = ax; seg[1] = ay; seg[2] = bx; seg[3] = by; line(seg, 2, wide, argb) }

/** The light of the bat, drawn over the picture that is on screen: it breathes with the bass and flashes on the beat. [k] is the size of one of the clip's points. All of it is added to what is underneath. */
fun batLight(e: Pen, k: Float, d: Dance) {
    val t = d.track ?: return; val i = t.picture(d.shown)
    val hx = t.at(i, 2); val hy = t.at(i, 3); val dx = t.at(i, 0) - hx; val dy = t.at(i, 1) - hy; val long = hypot(dx, dy)
    // Where the bat points at us and is hardly to be seen, its light rests
    val clear = ((long - 40) / 40).coerceIn(0f, 1f); val f = d.flash * d.flash * clear; val big = 1 + 0.5f * d.drop.coerceIn(0f, 1f); val soft = (0.07f + 0.20f * d.bass) * clear
    val c = d.ink[0]; val c1 = d.ink[1]; val pale = mixed(c, 0xFFFFFFFF.toInt(), 0.55f)
    fun x(q: Float) = (hx + dx * q) * k
    fun y(q: Float) = (hy + dy * q) * k
    val mx = x(0.68f); val my = y(0.68f)
    // The trail: the way that three places on the blade have come. Each is drawn in three lengths on top of each other, so it is brightest at the bat.
    val glare = (0.05f * d.bass + 0.30f * f) * clear
    if (glare > 0.004f) for (r in 0..2) {
        val q = 0.55f + 0.21f * r; val now = t.time(i); var a = i; var m = 0
        while (m < way.size / 2) {
            val old = now - t.time(a) + (if (a > i) t.length else 0f); if (old > 0.15f) break
            way[m * 2] = (t.at(a, 2) + (t.at(a, 0) - t.at(a, 2)) * q) * k; way[m * 2 + 1] = (t.at(a, 3) + (t.at(a, 1) - t.at(a, 3)) * q) * k; m++; a = (a + t.n - 1) % t.n
        }
        for (part in 1..3) { val some = m * part / 3; if (some > 2) e.line(way, some, (2.5f + 3f * r) * k * (1.3f - 0.3f * part), (if (r == 1) c1 else c).at(glare)) }
    }
    // Bloom round the blade, and the blade itself
    val wide = (90 + 85 * f * big) * k
    e.glow(mx, my, wide * 1.5f, wide * 1.5f, c.at(soft * 0.6f + 0.42f * f)); e.glow(mx, my, wide * 0.8f, wide * 0.8f, c1.at(0.30f * f))
    for (j in 0..3) { val r = (30 + 20 * f * big) * k; e.glow(x(0.44f + 0.17f * j), y(0.44f + 0.17f * j), r, r, pale.at(soft + 0.55f * f)) }
    if (f > 0.01f) { e.stroke(x(0.42f), y(0.42f), x(0.94f), y(0.94f), 20 * k, pale.at(0.75f * f)); e.stroke(x(0.04f), y(0.04f), x(0.40f), y(0.40f), 7 * k, pale.at(0.45f * f)) }
    // Its light on her, and in the wet street below
    e.glow((mx + 650 * k) / 2, (my + 330 * k) / 2, 150 * k, 190 * k, c.at(0.15f * f * big))
    val low = 652 * k; e.glow(mx, low + 26 * k, 120 * k, 26 * k, c.at(soft * 0.5f + 0.34f * f * big)); e.glow(mx, low + 34 * k, 22 * k, 52 * k, pale.at(soft * 0.4f + 0.34f * f))
    for (s in d.sparks) if (s[4] < s[5]) { val v = 1 - s[4] / s[5]; e.stroke(s[0] * k, s[1] * k, (s[0] - s[2] * 0.022f) * k, (s[1] - s[3] * 0.022f) * k, 2.6f * k, pale.at(v)); e.glow(s[0] * k, s[1] * k, 11 * k, 11 * k, c.at(0.6f * v)) }
}

/** What the music does with your own videos: their pace, and the moments at which the next one comes. */
class ClipLead {
    /** How fast the video runs: a little slower in quiet parts, faster in loud ones. */
    var pace = 1f; private set
    /** Goes up by one each time the next video should come. */
    var cuts = 0; private set
    private var want = 1f; private var beats = 0; private var since = 0f; private var sent = 0f; private var high = false
    fun step(dt: Float, playing: Boolean, loud: Float, beat: Boolean, falling: Float) {
        if (!playing) return
        since += dt; sent += dt; want += (0.85f + 0.45f * loud.coerceIn(0f, 1f) - want) * min(1f, dt * 1.5f)
        val p = (want * 20).roundToInt() / 20f; if (p != pace && sent > 0.4f) { pace = p; sent = 0f }
        if (beat) beats++
        // At the big moments, and otherwise on the first beat after eight bars. Never in a hurry.
        val big = falling > 0.5f && !high; high = falling > 0.3f
        if (since > 5f && (big || beat && beats >= 32)) { cuts++; beats = 0; since = 0f }
    }
}
