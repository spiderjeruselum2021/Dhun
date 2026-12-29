package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/* Drawn scenes that move with the music: DNA being read, and a panda with two blades of light. No Android code here either. */

/** The part of the human insulin gene that is read into protein, from its first letter to its last. */
const val INSULIN = "ATGGCCCTGTGGATGCGCCTCCTGCCCCTGCTGGCGCTGCTGGCCCTCTGGGGACCTGACCCAGCCGCAGCCTTTGTGAACCAACACCTGTGCGGCTCACACCTGGTGGAAGCTCTCTACCTAGTGTGCGGGGAACGAGGCTTCTTCTACACACCCAAGACCCGCCGGGAGGCAGAGGACCTGCAGGTGGGGCAGGTGGAGCTGGGCGGGGGCCCTGGTGCAGGCAGCCTGCAGCCCTTGGCCCTGGAGGGGTCCCTGCAGAAGCGTGGCATTGTGGAACAATGCTGTACCAGCATCTGCTCCCTCTACCAGCTGGAGAACTACTGCAACTAG"

private fun smooth(x: Float): Float { val q = x.coerceIn(0f, 1f); return q * q * (3 - 2 * q) }
private fun mixed(a: Float, b: Float, q: Float) = a + (b - a) * q

class Scenes(private val rnd: Random = Random.Default) : Strokes() {

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        when (style) { VizStyle.Dna -> dna(); VizStyle.Panda -> panda(); else -> {} }
        e.add = false
    }

    // ---- Shapes

    /** A rounded shape, lit from above: colour [c] inside and [edge] at its rim. */
    private fun oval(x: Float, y: Float, rx: Float, ry: Float, lean: Float, c: Int, edge: Int, lift: Float = 0.25f) {
        if (rx < 0.4f || ry < 0.4f) return
        val k = if (rx > 40) 40 else 22; val cl = cos(lean); val sl = sin(lean); val hx = x + sl * ry * lift * 0.8f; val hy = y - cl * ry * lift * 0.8f; val mid = blend(c, edge, 0.35f); val none = edge and 0xFFFFFF
        var px = 0f; var py = 0f; var ox = 0f; var oy = 0f
        for (i in 0..k) {
            val a = i * TAU / k; val u = cos(a); val v = sin(a); val ax = x + (u * rx) * cl - (v * ry) * sl; val ay = y + (u * rx) * sl + (v * ry) * cl
            val bx = x + (u * (rx + 1.4f)) * cl - (v * (ry + 1.4f)) * sl; val by = y + (u * (rx + 1.4f)) * sl + (v * (ry + 1.4f)) * cl
            if (i > 0) {
                val mx = mixed(hx, ax, 0.72f); val my = mixed(hy, ay, 0.72f); val nx = mixed(hx, px, 0.72f); val ny = mixed(hy, py, 0.72f)
                q(hx, hy, hx, hy, mx, my, nx, ny, c, mid); q(nx, ny, mx, my, ax, ay, px, py, mid, edge); q(px, py, ax, ay, bx, by, ox, oy, edge, none)
            }
            px = ax; py = ay; ox = bx; oy = by
        }
    }
    /** A soft light with nothing hard about it. */
    private fun glow(x: Float, y: Float, r: Float, c: Int, on: Float) { val was = n; xy[0] = x; xy[1] = y; flares(2, r, fade(c, on)); n = was }
    /** A limb: a bent tube with round ends, dark inside and lit along its rim. */
    private fun limb(ax: Float, ay: Float, mx: Float, my: Float, bx: Float, by: Float, r0: Float, r1: Float, c: Int, edge: Int) {
        pour()
        oval(ax, ay, r0, r0, 0f, c, edge, 0f); oval(bx, by, r1, r1, 0f, c, edge, 0f); pour(); n = 0
        // Through the middle point, as a smooth bend
        val kx = 2 * mx - (ax + bx) / 2; val ky = 2 * my - (ay + by) / 2
        for (i in 0..14) { val t = i / 14f; val u = 1 - t; p(u * u * ax + 2 * u * t * kx + t * t * bx, u * u * ay + 2 * u * t * ky + t * t * by) }
        val k = sideways(false); val none = edge and 0xFFFFFF; fun wide(i: Int) = mixed(r0, r1, i / 14f)
        for (z in intArrayOf(-1, 1)) for (i in 0 until k - 1) {
            val x = xy[i * 2]; val y = xy[i * 2 + 1]; val x1 = xy[i * 2 + 2]; val y1 = xy[i * 2 + 3]; val u = nx[i] * z; val v = ny[i] * z; val u1 = nx[i + 1] * z; val v1 = ny[i + 1] * z; val a = wide(i); val b = wide(i + 1); val mid = blend(c, edge, 0.35f)
            q(x, y, x1, y1, x1 + u1 * b * 0.72f, y1 + v1 * b * 0.72f, x + u * a * 0.72f, y + v * a * 0.72f, c, mid)
            q(x + u * a * 0.72f, y + v * a * 0.72f, x1 + u1 * b * 0.72f, y1 + v1 * b * 0.72f, x1 + u1 * b, y1 + v1 * b, x + u * a, y + v * a, mid, edge)
            q(x + u * a, y + v * a, x1 + u1 * b, y1 + v1 * b, x1 + u1 * (b + 1.4f), y1 + v1 * (b + 1.4f), x + u * (a + 1.4f), y + v * (a + 1.4f), edge, none)
        }
        pour(); n = 0
    }
    private fun arc(x: Float, y: Float, rx: Float, ry: Float, from: Float, to: Float, k: Int = 14) { for (i in 0..k) { val a = mixed(from, to, i / k.toFloat()); p(x + rx * cos(a), y + ry * sin(a)) } }
    private fun letter(ch: Char, x: Float, y: Float, z: Float, wide: Float, c: Int) {
        when (ch) {
            'A' -> { p(x - 0.40f * z, y + 0.5f * z); p(x, y - 0.5f * z); p(x + 0.40f * z, y + 0.5f * z); line(wide, c); p(x - 0.25f * z, y + 0.16f * z); p(x + 0.25f * z, y + 0.16f * z); line(wide, c) }
            'T' -> { p(x - 0.38f * z, y - 0.5f * z); p(x + 0.38f * z, y - 0.5f * z); line(wide, c); p(x, y - 0.5f * z); p(x, y + 0.5f * z); line(wide, c) }
            'C' -> { arc(x + 0.04f * z, y, 0.42f * z, 0.5f * z, -0.75f, -TAU + 0.75f); line(wide, c) }
            else -> { arc(x + 0.04f * z, y, 0.42f * z, 0.5f * z, -0.75f, -TAU + 0.45f); p(x + 0.42f * z, y + 0.06f * z); p(x + 0.12f * z, y + 0.06f * z); line(wide, c) }
        }
    }

    // ---- DNA: the double helix runs through a ring that reads it letter by letter, and its record is drawn below

    private val many = INSULIN.length
    private var place = 0f; private var readAt = -1; private var flash = 0f; private val peaks = FloatArray(INSULIN.length) { 0.6f }
    private fun base(i: Int) = INSULIN[((i % many) + many) % many]
    private fun mate(ch: Char) = when (ch) { 'A' -> 'T'; 'T' -> 'A'; 'C' -> 'G'; else -> 'C' }
    private fun number(ch: Char) = when (ch) { 'A' -> 0; 'C' -> 1; 'G' -> 2; else -> 3 }
    private fun dye(ch: Char) = when (number(ch)) { 0 -> tone(0f); 1 -> tone(0.5f); 2 -> tone(1f); else -> blend(tone(0.25f), -1, 0.55f) }

    private fun dna() {
        val up = h > w * 1.05f; val r = s * (if (up) 0.165f else 0.170f); val rise = r * 0.36f; val floor = h * (if (up) 0.90f else 0.91f); val tall = h * (if (up) 0.13f else 0.19f)
        val ringAt = if (up) h * 0.40f else w * 0.52f; val side = if (up) cx else h * 0.335f; val end = if (up) floor - tall - s * 0.05f else 0f
        place = (place + m.dt * (0.5f + 1.3f * m.loud + 7f * m.kick * m.kick)) % many
        val now = floor(place).toInt(); val part = place - now
        if (now != readAt) { readAt = now; flash = 1f; val ch = base(now); peaks[now % many] = (0.42f + 0.62f * m.level(0.05f + number(ch) * 0.28f)).coerceAtMost(1f) }
        flash = max(0f, flash - m.dt * 4f)
        val hot = dye(base(now)); val lean = m.time * 0.35f; val from = -((if (up) end - ringAt else ringAt) / rise).toInt() - 2; val to = ((if (up) ringAt else w - ringAt) / rise).toInt() + 3
        fun x(a: Float, b: Float) = if (up) side + b else ringAt + a * rise
        fun y(a: Float, b: Float) = if (up) ringAt - a * rise else side + b
        fun open(a: Float) = smooth((-a - 0.4f) / 5f)
        // Tightly wound before the ring, and let loose behind it
        fun angle(a: Float) = lean + if (a > 0) a * TAU / 10.5f else a * TAU / 10.5f * (1 - 0.55f * smooth(-a / 9f))
        // Behind the ring the end of the helix fades away above the record
        fun seen(a: Float) = if (up) smooth((end - y(a, 0f)) / (s * 0.16f)) else 1f

        // The air it floats in
        e.add = true
        glow(x(0f, 0f), y(0f, 0f), r * (3.6f + 0.8f * m.kick), hot, 0.10f + 0.16f * m.kick)
        for (i in 0 until 46) {
            val z = 0.35f + 0.65f * fract(i * 0.618f); val a = fract(i * 0.377f + m.t * 0.018f * z); val b = fract(i * 0.733f + 0.02f * sin(m.time * 0.4f + i)); val l = m.level(fract(i * 0.29f))
            p(w * b, h * (1 - a)); dots(s * 0.006f * z * (0.7f + l), fade(tone(fract(i * 0.21f)), (0.12f + 0.45f * l) * z))
        }
        e.add = false

        ring(x(0f, 0f), y(0f, 0f), r, up, hot, false)
        val cuts = 5; val light = blend(tone(0.12f), -1, 0.30f); val other = blend(tone(0.82f), -1, 0.30f)
        for (pass in 0..2) {
            if (pass == 1) for (i in from..to) {
                val a = i + 1 - part; val on = seen(a); if (on <= 0.01f) continue
                val o = open(a); val t = angle(a); val big = r * (1 + 0.55f * o); val ch = base(now + 1 + i); val l = m.level(abs(a) / max(1, to).toFloat() * 0.9f)
                val b1 = cos(t) * big; val z1 = sin(t); val b2 = cos(t + 2.45f) * big; val z2 = sin(t + 2.45f); val near = exp(-a * a * 0.8f)
                // Each letter holds on to its partner until the ring has passed
                val reach = mixed(0.44f, 0.30f, o); val m1 = mixed(b1, b2, reach); val m2 = mixed(b2, b1, reach); val fat = r * 0.115f * (1 + 0.35f * l + 0.3f * near)
                for (k in 0..1) {
                    val c = dye(if (k == 0) ch else mate(ch)); val z = if (k == 0) z1 else z2; val lit = 0.48f + 0.20f * z + 0.45f * l + 0.7f * near; val ink = fade(if (lit <= 1) blend(DARK, c, lit) else blend(c, -1, (lit - 1) * 0.6f), on)
                    val ax = x(a, if (k == 0) b1 else b2); val ay = y(a, if (k == 0) b1 else b2); val bx = x(a, if (k == 0) m1 else m2); val by = y(a, if (k == 0) m1 else m2)
                    p(ax, ay); p(bx, by); line(fat, ink); oval(bx, by, fat * 0.5f, fat * 0.5f, 0f, ink, ink, 0f)
                }
                // Two bonds between A and T, three between C and G
                if (o < 0.5f) { val bonds = if (ch == 'A' || ch == 'T') 2 else 3; val g = 1 - o * 2; for (k in 0 until bonds) { val q = (k + 1f) / (bonds + 1); val b = mixed(m1, m2, q); p(x(a, b), y(a, b)) }; dots(max(1.2f, r * 0.030f), fade(-1, 0.75f * g * on)) }
            } else for (k in 0..1) for (j in from * cuts..to * cuts) {
                val a0 = j / cuts.toFloat(); val a1 = (j + 1) / cuts.toFloat(); val t0 = angle(a0) + k * 2.45f; val t1 = angle(a1) + k * 2.45f; val z0 = sin(t0); val z1 = sin(t1)
                if (((z0 + z1) > 0) != (pass == 2)) continue
                val s0 = seen(a0); val s1 = seen(a1); if (s0 + s1 <= 0.02f) continue
                val b0 = cos(t0) * r * (1 + 0.55f * open(a0)); val b1 = cos(t1) * r * (1 + 0.55f * open(a1))
                bone(x(a0, b0), y(a0, b0), x(a1, b1), y(a1, b1), z0, z1, m.level(abs(a0) / max(1, to).toFloat() * 0.9f), if (k == 0) light else other, s0, s1, r)
            }
            pour()
        }
        ring(x(0f, 0f), y(0f, 0f), r, up, hot, true)

        // The record: one coloured hill for every letter read
        val gap = s * (if (up) 0.072f else 0.060f); val pen = w * (if (up) 0.80f else 0.86f); val back = (pen / gap).toInt() + 2; val k = min(260, max(24, (pen / max(3f, s * 0.006f)).toInt()))
        p(0f, floor); p(w, floor); line(max(1f, s * 0.0022f), fade(-1, 0.16f))
        e.add = true
        for (d in 0..3) {
            val ch = "ACGT"[d]; val c = dye(ch)
            for (i in 0..k) {
                val px = pen * i / k; val near = floor(place + (px - pen) / gap).toInt(); var v = 0f
                for (j in near - 1..near + 1) if (j <= now && j > now - many && base(j) == ch) { val f = (px - (pen + (j - place) * gap)) / (gap * 0.36f); v += exp(-f * f) * peaks[((j % many) + many) % many] * smooth((place - j) * 2.5f + 0.15f) }
                p(px, floor - tall * (v + 0.018f * (1 + sin(px * 0.11f + d * 2.1f + m.time))))
            }
            val none = c and 0xFFFFFF; for (i in 0 until k) q(xy[i * 2], xy[i * 2 + 1], xy[i * 2 + 2], xy[i * 2 + 3], xy[i * 2 + 2], floor, xy[i * 2], floor, fade(c, 0.30f), none); pour()
            glowing(max(1.2f, s * 0.0042f), c, 0.9f)
        }
        p(pen, floor + s * 0.012f); p(pen, floor - tall * 1.12f); glowing(max(1f, s * 0.0028f), hot, 0.45f + 0.55f * flash)
        // The light that carries the letter from the ring to the pen
        val gx = x(0f, 0f); val gy = y(0f, 0f); val fly = smooth(part * 1.6f); if (fly < 1f) { val tx = pen; val ty = floor - tall * 1.12f; val a = gx + (tx - gx) * fly; val b = gy + (ty - gy) * fly * fly; glow(a, b, s * 0.09f, hot, 0.55f); p(a, b); dots(s * 0.016f, -1) }
        e.add = false
        val tiny = gap * 0.46f
        for (j in now - back..now) { val px = pen + (j - place) * gap; if (px < -gap) continue; val c = dye(base(j)); val fresh = exp(-(place - j) * 0.7f); letter(base(j), px, floor + tiny * 1.15f, tiny * (1 + 0.25f * fresh), max(1.2f, tiny * 0.15f), fade(blend(c, -1, 0.25f + 0.5f * fresh), 0.55f + 0.45f * fresh)) }
        val pop = r * (0.50f + 0.16f * flash); letter(base(now), pen + (w - pen) * 0.52f, floor - tall * 0.62f, min(pop, (w - pen) * 0.62f), max(1.5f, pop * 0.13f), blend(hot, -1, 0.25f + 0.6f * flash))
    }

    /** One short piece of a backbone, rounder and brighter the nearer it is. */
    private fun bone(ax: Float, ay: Float, bx: Float, by: Float, z0: Float, z1: Float, l: Float, c: Int, on0: Float, on1: Float, r: Float) {
        val d = hypot(bx - ax, by - ay) + 1e-3f; val u = -(by - ay) / d; val v = (bx - ax) / d; val r0 = r * 0.075f * (1.15f + 0.35f * z0); val r1 = r * 0.075f * (1.15f + 0.35f * z1); val lap = if (on0 > 0.99f && on1 > 0.99f) 0.35f else 0f; val ex = (bx - ax) / d * r0 * lap; val ey = (by - ay) / d * r0 * lap
        fun ink(z: Float, on: Float, edge: Boolean): Int { val k = 0.42f + 0.30f * z + 0.35f * l; return fade(if (edge) blend(DARK, c, k * 0.55f) else if (k <= 1) blend(DARK, c, k + 0.12f) else c, on) }
        // Drawn from the middle outwards, so the two halves meet at the lightest line
        val a0 = ink(z0, on0, false); val e0 = ink(z0, on0, true)
        for (z in intArrayOf(-1, 1)) {
            q(ax - ex, ay - ey, bx + ex, by + ey, bx + ex + u * r1 * z, by + ey + v * r1 * z, ax - ex + u * r0 * z, ay - ey + v * r0 * z, a0, e0)
            q(ax + u * r0 * z, ay + v * r0 * z, bx + u * r1 * z, by + v * r1 * z, bx + u * (r1 + 1.4f) * z, by + v * (r1 + 1.4f) * z, ax + u * (r0 + 1.4f) * z, ay + v * (r0 + 1.4f) * z, e0, e0 and 0xFFFFFF)
        }
    }

    /** The reader. Its far half is drawn before the helix and its near half after. */
    private fun ring(x: Float, y: Float, r: Float, up: Boolean, hot: Int, front: Boolean) {
        val a = if (front) 0f else PI.toFloat(); val wide = r * 1.72f; val thin = r * 0.40f
        fun trace(k: Float, off: Float) { for (i in 0..36) { val t = a + i * PI.toFloat() / 36; val u = cos(t) * wide * k; val v = sin(t) * thin * k + off; if (up) p(x + u, y + v) else p(x + v, y + u) } }
        val dim = if (front) 1f else 0.45f
        for (z in intArrayOf(-1, 1)) { trace(1f, z * r * 0.13f); line(r * 0.10f, blend(DARK, blend(tone(0.5f), -1, 0.45f), 0.42f * dim + 0.12f)); trace(1f, z * r * 0.13f - r * 0.02f); line(max(1f, r * 0.022f), fade(-1, 0.55f * dim)) }
        e.add = true; trace(1f, 0f); glowing(r * (0.030f + 0.035f * flash), hot, (0.55f + 0.45f * m.kick) * dim)
        // Marks that run round it
        for (i in 0 until 18) { val t = fract(i / 18f + m.time * 0.05f) * TAU; if ((sin(t) > 0) != front) continue; val u = cos(t) * wide; val v = sin(t) * thin; if (up) p(x + u, y + v + r * 0.13f) else p(x + v + r * 0.13f, y + u) }
        dots(r * 0.05f, fade(tone(0.8f), 0.8f * dim))
        if (m.kick > 0.02f && front) { val g = 1 + (1 - m.kick) * 0.9f; for (i in 0..64) { val t = i * TAU / 64; val u = cos(t) * wide * g; val v = sin(t) * thin * g; if (up) p(x + u, y + v) else p(x + v, y + u) }; line(r * 0.03f, fade(hot, 0.5f * m.kick), true) }
        e.add = false
    }

    // ---- The panda: blocks fly in on the beat, and its two blades of light cut them at that very moment

    private class Block(val side: Int, var due: Float, val spin: Float) { var sure = false; var struck = false; var age = 0f }
    private class Bit(val x: Float, val y: Float, var vx: Float, var vy: Float, val c: Int, val size: Float, val lean: Float, val turn: Float, val half: Int, val cut: Float) { var age = 0f; var dx = 0f; var dy = 0f }
    private class Arm { var a = 0f; var from = 0f; var to = 0f; var strike = 9f; val past = FloatArray(9); val when_ = FloatArray(9) { 9f }; var hit = 0f }

    private val blocks = ArrayList<Block>(); private val bits = ArrayList<Bit>(); private val arms = Array(2) { Arm() }
    private val steps = FloatArray(7); private var stepN = 0; private var sinceSoon = 9f; private var gapNow = 0.5f; private var turnNext = 0; private var count = 0
    private var bend = 0f; private var joy = 0f; private var clock = 0f; private var bounce = 0f;
    private val flight = 1.9f; private val early = 0.075f

    /** Plans the blocks. [Mood.soon] tells of each beat a moment before it is heard, so the block that belongs to it can be there in time. */
    private fun plan(dt: Float) {
        sinceSoon += dt
        for (b in blocks) { b.due -= dt; b.age += dt }
        if (m.soon >= 0) {
            if (sinceSoon < 1.6f) { System.arraycopy(steps, 0, steps, 1, steps.size - 1); steps[0] = sinceSoon; stepN = min(steps.size, stepN + 1); val a = steps.copyOf(stepN); a.sort(); var g = a[stepN / 2]; while (g < 0.33f) g *= 2; while (g > 0.95f) g /= 2; gapNow = g } else stepN = 0
            sinceSoon = 0f
            var best: Block? = null; for (b in blocks) if (!b.sure && !b.struck && abs(b.due - m.soon) < gapNow * 0.45f && (best == null || abs(b.due - m.soon) < abs(best.due - m.soon))) best = b
            if (best != null) { val off = m.soon - best.due; val at = best.due; for (b in blocks) if (!b.sure && !b.struck) if (abs(b.due - at) < 0.01f) { b.due += off; b.sure = true } else if (b.due > at) b.due += off * 0.6f }
            else if (blocks.none { abs(it.due - m.soon) < 0.2f }) send(m.soon, true)
        }
        // Between beats the next ones are guessed from the tempo
        if (stepN >= 2 && sinceSoon < gapNow * 2.6f) {
            var last = -1f; for (b in blocks) last = max(last, b.due); if (last < 0.05f) last = max(0.05f, gapNow - sinceSoon)
            if (last < flight - gapNow) send(last + gapNow, false)
        }
        // With no beat left to follow, guesses that are still far away are taken back
        if (sinceSoon > 2.5f) { stepN = 0; blocks.removeAll { !it.sure && it.due > 0.5f } }
    }
    private fun send(due: Float, sure: Boolean) {
        if (blocks.size > 14) return
        val both = ++count % 8 == 0
        for (k in 0..if (both) 1 else 0) { blocks += Block(turnNext, due, (rnd.nextFloat() - 0.5f) * 0.5f).also { it.sure = sure }; turnNext = 1 - turnNext }
        if (both) turnNext = 1 - turnNext
    }

    // Where the hand and the tip of the blade are, for an arm that goes from raised (0) to lowered (1). In panda units, y upwards.
    private val at = FloatArray(4)
    private fun pose(a: Float) { val f = mixed(1.02f, -0.72f, a); val g = mixed(1.72f, -1.20f, a); at[0] = 0.50f + 0.74f * cos(f); at[1] = 1.40f + 0.74f * sin(f); at[2] = at[0] + 1.28f * cos(g); at[3] = at[1] + 1.28f * sin(g) }

    private fun panda() {
        val dt = min(0.05f, m.dt); clock += dt; plan(dt)
        val u = min(w * 0.196f, h * 0.262f); val feet = cy + u * 1.42f; val quiet = sinceSoon > 2.5f
        val hue = intArrayOf(tone(0f), tone(1f))
        val hitX = 1.98f; val hitY = 1.50f

        // Every arm strikes a moment before its block is due, so the blade meets it exactly on the beat
        for (b in blocks) if (!b.struck && b.due < early) { b.struck = true; val r = arms[b.side]; r.from = r.a; r.to = if (r.to > 0.5f) 0f else 1f; r.strike = 0f }
        for (i in 0..1) {
            val r = arms[i]; r.strike += dt; r.hit = max(0f, r.hit - dt * 3.5f); for (k in 0..8) r.when_[k] += dt
            System.arraycopy(r.past, 0, r.past, 1, 8); System.arraycopy(r.when_, 0, r.when_, 1, 8); r.past[0] = r.a; r.when_[0] = 0f
            val q = r.strike / 0.15f; var next = 9f; for (b in blocks) if (b.side == i && !b.struck) next = min(next, b.due)
            val back = smooth(1 - (next - early) / 0.30f) * 0.12f * (if (r.to > 0.5f) 1 else -1)
            val rest = if (quiet) 0.10f * sin(clock * 1.3f + i * 2) else 0f
            r.a = if (q < 1) mixed(r.from, r.to, smooth(q)) else { val z = r.strike - 0.15f; r.to + (if (r.to > r.from) 1 else -1) * 0.13f * exp(-z * 9f) * sin(z * 26f) + (if (next < 8f) back else rest) }
        }
        val done = blocks.filter { it.due <= 0f }; blocks.removeAll(done)
        for (b in done) {
            val z = if (b.side == 0) -1 else 1; val x = cx + z * hitX * u; val y = feet - hitY * u; val down = arms[b.side].to > 0.5f; arms[b.side].hit = 1f; bend = z * 1f; joy = 0.42f; bounce = 1f
            val c = hue[b.side]; for (k in 0..1) { val way = if (k == 0) -1f else 1f; bits += Bit(x, y, z * u * (0.5f + 1.1f * rnd.nextFloat()), way * u * 1.5f + (if (down) 0.7f else -0.7f) * u, c, u * 0.31f, b.spin, way * (2f + 2f * rnd.nextFloat()), if (k == 0) -1 else 1, 0.22f * z * (if (down) 1 else -1)) }
            repeat(13) { val a = rnd.nextFloat() * TAU; val v = u * (1.4f + 3.6f * rnd.nextFloat()); bits += Bit(x, y, cos(a) * v, sin(a) * v, c, u * (0.02f + 0.02f * rnd.nextFloat()), 0f, 0f, 0, 0f) }
        }
        for (b in bits) { b.age += dt; b.dx += b.vx * dt; b.dy += b.vy * dt; if (b.half != 0) b.vy += u * 6.5f * dt else { b.vx *= 1 - min(0.5f, dt * 3); b.vy = b.vy * (1 - min(0.5f, dt * 3)) + u * 2f * dt } }
        bits.removeAll { it.age > (if (it.half != 0) 0.85f else 0.5f) }
        bend *= exp(-dt * 5f); joy = max(0f, joy - dt); bounce = max(0f, bounce - dt * 3.2f)

        stage(u, feet)
        lanes(u, feet, hitX, hitY, hue)
        // Blocks still far from the panda are nearer to us, but they keep to the sides, so nothing hides its face
        bear(u, feet, hue, quiet)
        for (b in blocks.sortedBy { it.due }) block(b, u, feet, hitX, hitY, hue[b.side])
        for (b in bits) if (b.half != 0) half(b)
        e.add = true
        for (b in bits) if (b.half == 0) { val on = 1 - b.age / 0.5f; p(b.x + b.dx, b.y + b.dy); p(b.x + b.dx - b.vx * 0.045f, b.y + b.dy - b.vy * 0.045f); glowing(b.size * on + 0.6f, b.c, on) }
        for (i in 0..1) if (arms[i].hit > 0) { val z = if (i == 0) -1 else 1; val on = arms[i].hit; glow(cx + z * hitX * u, feet - hitY * u, u * (1.0f + 1.3f * (1 - on)), hue[i], 0.75f * on * on) }
        e.add = false
    }

    /** A bamboo grove at night, lit by the music, with a moon behind the panda. */
    private fun stage(u: Float, feet: Float) {
        val back = feet - u * 0.34f; val c0 = tone(0.15f); val c1 = tone(0.85f)
        q(0f, 0f, w, 0f, w, back, 0f, back, blend(DARK, tone(0.4f), 0.03f), blend(DARK, tone(0.5f), 0.17f + 0.10f * m.kick)); pour()
        e.add = true; val mx = cx; val my = feet - u * 2.25f; val mr = u * (1.42f + 0.05f * m.kick)
        glow(mx, my, mr * 3.1f, tone(0.5f), 0.20f + 0.16f * m.kick); e.add = false
        oval(mx, my, mr, mr, 0f, blend(tone(0.6f), -1, 0.50f), blend(DARK, tone(0.5f), 0.62f + 0.2f * m.kick), 0.15f); pour()
        // Rays of loudness round the moon
        e.add = true
        for (i in 0 until 56) { val a = -TAU / 4 + (i - 27.5f) * TAU / 56; val l = m.level(abs(i - 27.5f) / 28f); val r0 = mr * 1.09f; val r1 = r0 + u * (0.04f + 0.55f * l); p(mx + cos(a) * r0, my + sin(a) * r0); p(mx + cos(a) * r1, my + sin(a) * r1); line(u * 0.045f, fade(tone(abs(i - 27.5f) / 28f), 0.35f + 0.6f * l)) }
        e.add = false
        val step = u * 0.47f; val k = (cx / step).toInt() + 1
        for (z in intArrayOf(-1, 1)) for (i in k downTo 3) {
            val j = i + (if (z > 0) 40 else 0); val x = cx + z * (i + 0.45f * (fract(j * 0.618f) - 0.5f)) * step + sin(m.time * 0.8f + i) * u * 0.012f; if (x < -step || x > w + step) continue
            val q = ((i - 3) / max(1f, k - 3f)).coerceIn(0f, 1f); val l = m.level(q * 0.95f); val tallest = min(back * 0.92f, u * 5.2f); val high = tallest * (0.50f + 0.34f * fract(j * 0.37f)); val lit = high * (0.08f + 0.92f * l); val rad = u * (0.075f + 0.03f * fract(j * 0.71f)); val seg = u * (0.42f + 0.10f * fract(j * 0.9f)); val c = tone(q)
            var y = 0f; while (y < high) {
                val top = min(high, y + seg) - u * 0.03f; val on = ((lit - y) / seg).coerceIn(0f, 1f); val ink = blend(blend(DARK, c, 0.24f), blend(c, -1, 0.12f), on * (0.95f - 0.35f * y / high)); val edge = blend(DARK, ink, 0.45f)
                q(x, back - y, x, back - top, x + rad, back - top, x + rad, back - y, ink, edge); q(x, back - y, x, back - top, x - rad, back - top, x - rad, back - y, blend(ink, -1, 0.10f * on), edge)
                q(x - rad * 1.18f, back - top, x + rad * 1.18f, back - top, x + rad * 1.18f, back - top - u * 0.035f, x - rad * 1.18f, back - top - u * 0.035f, ink, edge); y += seg
            }
            for (f in 0..3) { val a = -TAU / 4 + (f - 1.5f) * 0.75f + 0.10f * sin(m.time * 1.7f + i + f); val y0 = back - high + f * seg * 0.25f; val len = u * (0.36f + 0.08f * f % 3); oval(x + cos(a) * len * 0.5f, y0 + sin(a) * len * 0.5f, len * 0.5f, len * 0.11f, a, blend(DARK, c, 0.34f + 0.4f * l), blend(DARK, c, 0.18f + 0.3f * l), 0f) }
        }
        pour()
        // The floor, with a light running outwards on every beat
        q(0f, back, w, back, w, h, 0f, h, blend(DARK, tone(0.5f), 0.20f + 0.10f * m.kick), DARK); pour()
        for (i in 0..3) { val r = u * (0.98f + i * 0.34f); val l = m.level(i * 0.25f); for (j in 0 until 48) { val a = j * TAU / 48; p(cx + cos(a) * r, feet + u * 0.02f + sin(a) * r * 0.27f) }; line(u * 0.022f, fade(blend(c0, c1, i / 3f), 0.18f + 0.6f * l), true) }
        if (m.kick > 0.02f) { val r = u * (0.9f + 2.6f * (1 - m.kick)); for (j in 0 until 56) { val a = j * TAU / 56; p(cx + cos(a) * r, feet + sin(a) * r * 0.27f) }; line(u * 0.04f, fade(tone(0.5f), 0.55f * m.kick), true) }
        oval(cx, feet + u * 0.03f, u * 0.92f, u * 0.23f, 0f, 0xFF14152E.toInt(), 0xFF1E2044.toInt(), 0f); pour()
    }

    /** Follows a block along a straight line in space: [go] is 0 where it appears and 1 where it is cut. Gives place and size. */
    private val spot = FloatArray(3)
    private fun along(go: Float, side: Int, u: Float, feet: Float, hitX: Float, hitY: Float) {
        val z = if (side == 0) -1 else 1; val near = 0.34f; val k = 1 / mixed(near, 1f, go.coerceIn(0f, 1.1f)); val q = (k - 1) / (1 / near - 1)
        val x0 = if (h > w) w * 0.285f else max(hitX * u * 1.25f, w * 0.38f); val y0 = max(h * 1.02f, feet + u); val y1 = feet - hitY * u
        spot[0] = cx + z * mixed(hitX * u, x0, q); spot[1] = mixed(y1, y0, q); spot[2] = min(k, 2.7f)
    }

    private fun lanes(u: Float, feet: Float, hitX: Float, hitY: Float, hue: IntArray) {
        e.add = true
        for (side in 0..1) {
            for (d in intArrayOf(-1, 1)) { for (i in 0..16) { along(i / 16f, side, u, feet, hitX, hitY); p(spot[0] + d * u * 0.33f * spot[2], spot[1] + u * 0.42f * spot[2]) }; glowing(u * 0.014f, hue[side], 0.22f + 0.4f * m.kick) }
            // Rungs that travel with the blocks, so the speed can be felt
            for (i in 0 until 9) { val go = fract((i + clock / 0.21f * (0.21f * 9 / flight)) / 9f); along(go, side, u, feet, hitX, hitY); p(spot[0] - u * 0.33f * spot[2], spot[1] + u * 0.42f * spot[2]); p(spot[0] + u * 0.33f * spot[2], spot[1] + u * 0.42f * spot[2]); line(max(1f, u * 0.014f * spot[2]), fade(hue[side], 0.30f * smooth(go * 5) * (1 - go * 0.6f))) }
        }
        e.add = false
    }

    private val cx4 = FloatArray(16)
    private fun block(b: Block, u: Float, feet: Float, hitX: Float, hitY: Float, c: Int) {
        val go = 1 - b.due / flight; if (go < 0) return
        val on = smooth(min(go * 7f, b.age * 6f)); along(min(1f, go + 0.045f), b.side, u, feet, hitX, hitY); val bx = spot[0]; val by = spot[1]; val bk = spot[2]
        along(go, b.side, u, feet, hitX, hitY); val x = spot[0]; val y = spot[1]; val z = u * 0.31f * spot[2] * (0.6f + 0.4f * on); val far = u * 0.31f * bk * (0.6f + 0.4f * on); val lean = b.spin * (1 - go) * 2.2f + b.spin * 0.4f; val cl = cos(lean); val sl = sin(lean)
        e.add = true; glow(x, y, z * 4.2f, c, 0.26f * on); e.add = false
        for (i in 0..3) { val p0 = if (i == 0 || i == 3) -1f else 1f; val p1 = if (i < 2) -1f else 1f; cx4[i * 2] = x + (p0 * cl - p1 * sl) * z; cx4[i * 2 + 1] = y + (p0 * sl + p1 * cl) * z; cx4[8 + i * 2] = bx + (p0 * cl - p1 * sl) * far; cx4[9 + i * 2] = by + (p0 * sl + p1 * cl) * far - z * 0.30f }
        // The sides that can be seen, then the face
        for (i in 0..3) { val j = (i + 1) % 4; val ax = cx4[i * 2]; val ay = cx4[i * 2 + 1]; val ex = cx4[j * 2]; val ey = cx4[j * 2 + 1]; val lit = if (i == 0) 0.85f else 0.42f
            val fx = cx4[8 + j * 2]; val fy = cx4[9 + j * 2]; val area = (ex - ax) * (fy - ay) - (ey - ay) * (fx - ax); if (area < 0) q(ax, ay, ex, ey, fx, fy, cx4[8 + i * 2], cx4[9 + i * 2], fade(blend(DARK, c, lit), on), fade(blend(DARK, c, lit * 0.5f), on)) }
        face(4, c, on, x, y); paw(x, y, z, lean, fade(blend(c, -1, 0.72f), on)); pour()
    }
    /** A lit plate with a bright rim, through the first [k] corners in [cx4]. */
    private fun face(k: Int, c: Int, on: Float, x: Float, y: Float) {
        val mid = fade(blend(DARK, c, 0.78f), on); val edge = fade(blend(DARK, c, 0.42f), on)
        for (i in 0 until k) { val j = (i + 1) % k; q(x, y, x, y, cx4[j * 2], cx4[j * 2 + 1], cx4[i * 2], cx4[i * 2 + 1], mid, edge) }
        pour(); n = 0; for (i in 0 until k) { val j = (i + 1) % k; p(mixed(cx4[i * 2], cx4[j * 2], 0.08f), mixed(cx4[i * 2 + 1], cx4[j * 2 + 1], 0.08f)); p(mixed(cx4[i * 2], cx4[j * 2], 0.92f), mixed(cx4[i * 2 + 1], cx4[j * 2 + 1], 0.92f)) }
        line(max(1.5f, hypot(cx4[2] - cx4[0], cx4[3] - cx4[1]) * 0.055f), fade(blend(c, -1, 0.40f), on), true)
    }
    private fun paw(x: Float, y: Float, z: Float, lean: Float, c: Int) {
        val cl = cos(lean); val sl = sin(lean); fun toe(a: Float, b: Float, rx: Float, ry: Float, t: Float) = oval(x + (a * cl - b * sl) * z, y + (a * sl + b * cl) * z, rx * z, ry * z, lean + t, c, c, 0f)
        toe(0f, 0.22f, 0.34f, 0.27f, 0f); toe(-0.46f, -0.10f, 0.12f, 0.17f, -0.4f); toe(-0.17f, -0.36f, 0.13f, 0.18f, -0.1f); toe(0.17f, -0.36f, 0.13f, 0.18f, 0.1f); toe(0.46f, -0.10f, 0.12f, 0.17f, 0.4f)
    }
    private fun half(b: Bit) {
        val on = 1 - smooth((b.age - 0.35f) / 0.5f); val lean = b.lean + b.turn * b.age; val cl = cos(lean); val sl = sin(lean); val x = b.x + b.dx; val y = b.y + b.dy; val z = b.size; val d = b.half.toFloat()
        // The cut runs from side to side, a little slanted
        val px = floatArrayOf(-1f, 1f, 1f, -1f); val py = floatArrayOf(d, d, b.cut, -b.cut)
        for (i in 0..3) { cx4[i * 2] = x + (px[i] * cl - (py[i] - d * 0.5f) * sl) * z; cx4[i * 2 + 1] = y + (px[i] * sl + (py[i] - d * 0.5f) * cl) * z }
        face(4, b.c, on, x, y); e.add = true; p(cx4[4], cx4[5]); p(cx4[6], cx4[7]); glowing(z * 0.09f, blend(b.c, -1, 0.5f), on); e.add = false
    }

    private fun bear(u: Float, feet: Float, hue: IntArray, quiet: Boolean) {
        val white = 0xFFFBFAFF.toInt(); val grey = blend(0xFFB4B0D4.toInt(), tone(0.5f), 0.18f); val black = 0xFF211F2E.toInt(); val rim = blend(0xFF3A3852.toInt(), tone(0.5f), 0.22f)
        val dip = u * (0.055f * m.kick + 0.05f * bounce * bounce) + u * 0.012f * sin(clock * 2.4f); val lean = bend * 0.10f + 0.018f * sin(clock * 1.7f); val cl = cos(lean); val sl = sin(lean); val base = feet - u * 0.25f
        // Everything above the feet leans and dips together
        fun x(a: Float, b: Float) = cx + (a * cl + (b - 0.25f) * sl) * u
        fun y(a: Float, b: Float) = base + (a * sl - (b - 0.25f) * cl) * u + dip
        // Feet and legs
        for (z in intArrayOf(-1, 1)) {
            val tap = if (z * bend > 0) abs(bend) * 0.10f else 0f
            limb(x(z * 0.34f, 0.55f), y(z * 0.34f, 0.55f), (x(z * 0.34f, 0.55f) + cx + z * u * 0.44f) / 2, (y(z * 0.34f, 0.55f) + feet - u * (0.20f + tap)) / 2, cx + z * u * 0.44f, feet - u * (0.20f + tap), u * 0.28f, u * 0.22f, black, rim)
            oval(cx + z * u * 0.50f, feet - u * (0.13f + tap), u * 0.31f, u * 0.19f, z * -0.08f, black, rim); oval(cx + z * u * 0.53f, feet - u * (0.10f + tap), u * 0.13f, u * 0.075f, 0f, blend(0xFFE9A6B8.toInt(), black, 0.25f), blend(0xFFE9A6B8.toInt(), black, 0.45f), 0f)
        }
        oval(x(0f, 0.92f), y(0f, 0.92f), u * 0.70f, u * 0.72f, lean, white, grey)
        // The dark band across the shoulders
        limb(x(-0.44f, 1.36f), y(-0.44f, 1.36f), x(0f, 1.36f), y(0f, 1.36f), x(0.44f, 1.36f), y(0.44f, 1.36f), u * 0.23f, u * 0.23f, black, rim)
        oval(x(0f, 0.80f), y(0f, 0.80f), u * 0.44f, u * 0.44f, lean, white, blend(white, grey, 0.35f), 0f); pour()

        for (i in 0..1) arm(i, u, hue[i], black, rim, ::x, ::y)

        // The head nods with the beat and turns towards the cut
        val tilt = lean * 1.5f + bend * 0.07f; val hx = x(bend * 0.05f, 2.04f); val hy = y(bend * 0.05f, 2.04f) + u * 0.05f * m.kick; val ct = cos(tilt); val st = sin(tilt)
        fun fx(a: Float, b: Float) = hx + (a * ct + b * st) * u
        fun fy(a: Float, b: Float) = hy + (a * st - b * ct) * u
        for (z in intArrayOf(-1, 1)) { oval(fx(z * 0.52f, 0.46f), fy(z * 0.52f, 0.46f), u * 0.235f, u * 0.235f, tilt, black, rim); oval(fx(z * 0.50f, 0.44f), fy(z * 0.50f, 0.44f), u * 0.12f, u * 0.12f, tilt, blend(black, hue[if (z < 0) 0 else 1], 0.42f), black, 0f) }
        oval(hx, hy, u * 0.74f, u * 0.60f, tilt, white, grey)
        // Headphones, whose lights follow the music
        for (i in 0..24) { val a = PI.toFloat() * (1 + i / 24f); p(fx(cos(a) * 0.76f, -sin(a) * 0.70f), fy(cos(a) * 0.76f, -sin(a) * 0.70f)) }; line(u * 0.10f, 0xFF3A3956.toInt(), keep = true); line(u * 0.030f, blend(tone(0.5f), -1, 0.35f))
        for (z in intArrayOf(-1, 1)) { val c = hue[if (z < 0) 0 else 1]; oval(fx(z * 0.77f, -0.02f), fy(z * 0.77f, -0.02f), u * 0.135f, u * 0.25f, tilt, 0xFF4A4970.toInt(), 0xFF25243A.toInt()); oval(fx(z * 0.80f, -0.02f), fy(z * 0.80f, -0.02f), u * (0.06f + 0.02f * m.kick), u * (0.13f + 0.04f * m.kick), tilt, blend(c, -1, 0.5f), c, 0f) }
        for (z in intArrayOf(-1, 1)) {
            oval(fx(z * 0.285f, 0.02f), fy(z * 0.285f, 0.02f), u * 0.165f, u * 0.215f, tilt + z * 0.55f, black, 0xFF38364F.toInt())
            val ex = z * 0.265f; val ey = 0.045f; val wink = quiet || fract(clock / 3.7f) > 0.965f
            if (joy > 0f && !quiet) { for (i in 0..10) { val a = PI.toFloat() * (1 + i / 10f); p(fx(ex + cos(a) * 0.085f, ey - 0.04f - sin(a) * 0.085f), fy(ex + cos(a) * 0.085f, ey - 0.04f - sin(a) * 0.085f)) }; line(u * 0.036f, -1) }
            else if (wink) { p(fx(ex - 0.08f, ey), fy(ex - 0.08f, ey)); p(fx(ex, ey - 0.03f), fy(ex, ey - 0.03f)); p(fx(ex + 0.08f, ey), fy(ex + 0.08f, ey)); line(u * 0.030f, 0xFFD9D6EE.toInt()) }
            else {
                // It watches the block that comes next
                var side = 0f; var soonest = 0.8f; for (b in blocks) if (b.due < soonest) { soonest = b.due; side = if (b.side == 0) -1f else 1f }
                oval(fx(ex, ey), fy(ex, ey), u * 0.088f, u * 0.098f, tilt, -1, 0xFFE6E2F6.toInt(), 0f); oval(fx(ex + side * 0.028f, ey - 0.018f), fy(ex + side * 0.028f, ey - 0.018f), u * 0.058f, u * 0.066f, tilt, 0xFF15131F.toInt(), 0xFF15131F.toInt(), 0f); oval(fx(ex + 0.025f, ey + 0.03f), fy(ex + 0.025f, ey + 0.03f), u * 0.021f, u * 0.021f, 0f, -1, -1, 0f)
            }
            val pink = 0xFFFF8FAE.toInt(); pour(); glow(fx(z * 0.47f, -0.20f), fy(z * 0.47f, -0.20f), u * 0.20f, pink, 0.55f)
        }
        oval(fx(0f, -0.20f), fy(0f, -0.20f), u * 0.23f, u * 0.155f, tilt, white, blend(white, grey, 0.45f)); oval(fx(0f, -0.125f), fy(0f, -0.125f), u * 0.082f, u * 0.055f, tilt, 0xFF3B384E.toInt(), 0xFF1B1926.toInt())
        if (joy > 0.05f) { oval(fx(0f, -0.265f), fy(0f, -0.265f), u * 0.085f, u * 0.075f * min(1f, joy * 5), tilt, 0xFFF0708C.toInt(), 0xFF7E2B45.toInt(), 0f) }
        else for (z in intArrayOf(-1, 1)) { for (i in 0..8) { val a = PI.toFloat() * i / 8f; p(fx(z * 0.052f + cos(a) * 0.052f, -0.205f - sin(a) * 0.045f), fy(z * 0.052f + cos(a) * 0.052f, -0.205f - sin(a) * 0.045f)) }; line(u * 0.020f, 0xFF2B2938.toInt()) }
        pour()
        for (i in 0..1) blade(i, u, hue[i], ::x, ::y)
        // The hands hold on over the grip
        for (i in 0..1) { val z = if (i == 0) -1 else 1; pose(arms[i].a); val gx = x(z * at[0], at[1]); val gy = y(z * at[0], at[1]); oval(gx, gy, u * 0.165f, u * 0.165f, 0f, black, blend(rim, hue[i], 0.45f)) }; pour()
    }

    private fun arm(i: Int, u: Float, c: Int, black: Int, rim: Int, x: (Float, Float) -> Float, y: (Float, Float) -> Float) {
        val z = if (i == 0) -1 else 1; pose(arms[i].a); val hx = at[0]; val hy = at[1]; val ex = mixed(0.50f, hx, 0.52f) + 0.03f; val ey = mixed(1.40f, hy, 0.52f) - 0.10f; val edge = blend(rim, c, 0.30f)
        limb(x(z * 0.50f, 1.36f), y(z * 0.50f, 1.36f), x(z * ex, ey), y(z * ex, ey), x(z * hx, hy), y(z * hx, hy), u * 0.215f, u * 0.155f, black, edge)
    }

    private fun blade(i: Int, u: Float, c: Int, x: (Float, Float) -> Float, y: (Float, Float) -> Float) {
        val z = if (i == 0) -1 else 1; val r = arms[i]; e.add = true
        // The sheet of light it leaves behind while it is quick
        var a = r.a; var t = 0f
        for (k in 0..7) {
            val b = r.past[k]; val t1 = r.when_[k] + m.dt; if (t1 > 0.16f) break
            if (abs(a - b) > 0.004f) { val cut = 5; for (j in 0 until cut) {
                val o0 = 0.55f * (1 - mixed(t, t1, j / cut.toFloat()) / 0.16f); val o1 = 0.55f * (1 - mixed(t, t1, (j + 1) / cut.toFloat()) / 0.16f); pose(mixed(a, b, j / cut.toFloat())); val hx = mixed(at[0], at[2], 0.25f); val hy = mixed(at[1], at[3], 0.25f); val tx = at[2]; val ty = at[3]
                pose(mixed(a, b, (j + 1) / cut.toFloat())); val gx = mixed(at[0], at[2], 0.25f); val gy = mixed(at[1], at[3], 0.25f)
                q(x(z * hx, hy), y(z * hx, hy), x(z * gx, gy), y(z * gx, gy), x(z * at[2], at[3]), y(z * at[2], at[3]), x(z * tx, ty), y(z * tx, ty), fade(c, 0.02f), fade(c, (o0 + o1) / 2))
            } }
            a = b; t = t1
        }
        pour(); pose(r.a)
        val ax = x(z * at[0], at[1]); val ay = y(z * at[0], at[1]); val bx = x(z * at[2], at[3]); val by = y(z * at[2], at[3]); fun q0(q: Float) { p(mixed(ax, bx, q), mixed(ay, by, q)) }
        val on = 0.85f + 0.15f * m.kick
        q0(0.18f); q0(0.6f); q0(1f); halo(u * (0.24f + 0.07f * m.kick), fade(c, 0.42f)); n = 0; glow(bx, by, u * 0.30f, c, 0.4f)
        q0(0.18f); q0(1f); glowing(u * 0.085f, c, on); e.add = false
        q0(0.18f); q0(0.99f); line(u * 0.050f, blend(c, -1, 0.86f)); oval(mixed(ax, bx, 0.99f), mixed(ay, by, 0.99f), u * 0.025f, u * 0.025f, 0f, -1, blend(c, -1, 0.8f), 0f)
        q0(-0.14f); q0(0.19f); line(u * 0.10f, 0xFF8C8FB0.toInt()); q0(0.15f); q0(0.20f); line(u * 0.15f, 0xFFC9CCE4.toInt()); pour()
    }
}
