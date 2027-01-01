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

internal fun smooth(x: Float): Float { val q = x.coerceIn(0f, 1f); return q * q * (3 - 2 * q) }
internal fun mixed(a: Float, b: Float, q: Float) = a + (b - a) * q

/** Rounded shapes, limbs and letters, for scenes with figures in them. */
abstract class Figures : Strokes() {

    /** A rounded shape, lit from above: colour [c] inside and [edge] at its rim. */
    protected fun oval(x: Float, y: Float, rx: Float, ry: Float, lean: Float, c: Int, edge: Int, lift: Float = 0.25f) {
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
    protected open fun glow(x: Float, y: Float, r: Float, c: Int, on: Float) { val was = n; xy[0] = x; xy[1] = y; flares(2, r, fade(c, on)); n = was }
    /** A limb: a bent tube with round ends, dark inside and lit along its rim. */
    protected fun limb(ax: Float, ay: Float, mx: Float, my: Float, bx: Float, by: Float, r0: Float, r1: Float, c: Int, edge: Int) {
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
    protected fun arc(x: Float, y: Float, rx: Float, ry: Float, from: Float, to: Float, k: Int = 14) { for (i in 0..k) { val a = mixed(from, to, i / k.toFloat()); p(x + rx * cos(a), y + ry * sin(a)) } }
    protected fun letter(ch: Char, x: Float, y: Float, z: Float, wide: Float, c: Int) {
        when (ch) {
            'A' -> { p(x - 0.40f * z, y + 0.5f * z); p(x, y - 0.5f * z); p(x + 0.40f * z, y + 0.5f * z); line(wide, c); p(x - 0.25f * z, y + 0.16f * z); p(x + 0.25f * z, y + 0.16f * z); line(wide, c) }
            'T' -> { p(x - 0.38f * z, y - 0.5f * z); p(x + 0.38f * z, y - 0.5f * z); line(wide, c); p(x, y - 0.5f * z); p(x, y + 0.5f * z); line(wide, c) }
            'C' -> { arc(x + 0.04f * z, y, 0.42f * z, 0.5f * z, -0.75f, -TAU + 0.75f); line(wide, c) }
            else -> { arc(x + 0.04f * z, y, 0.42f * z, 0.5f * z, -0.75f, -TAU + 0.45f); p(x + 0.42f * z, y + 0.06f * z); p(x + 0.12f * z, y + 0.06f * z); line(wide, c) }
        }
    }
}

class Scenes(private val rnd: Random = Random.Default) : Figures() {
    private val blades by lazy { BladeStage(rnd) }
    private val paint by lazy { PaintStage(rnd) }
    private val well by lazy { WellStage(rnd) }
    private val warp by lazy { WarpStage() }
    private val greek by lazy { GreekStage() }
    private val orbits by lazy { OrbitStage(rnd) }
    private val shrines by lazy { ShrineStage(rnd) }
    private val stairs by lazy { StairStage(rnd) }
    private val solids by lazy { SolidStage() }
    private val curves by lazy { CurveStage(rnd) }
    private val music by lazy { MusicStage() }
    private val painted by lazy { PaintedStage(rnd) }
    private val halls by lazy { HallStage(rnd) }
    private val dancers by lazy { DanceStage(rnd) }
    private val worlds by lazy { WorldStage(rnd) }

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        when (style) {
            VizStyle.Blades -> return blades.draw(easel, mood, colours)
            VizStyle.Paint -> return paint.draw(easel, mood, colours)
            VizStyle.Well -> return well.draw(easel, mood, colours)
            VizStyle.Warp -> return warp.draw(easel, mood, colours)
            VizStyle.Greek -> return greek.draw(easel, mood, colours)
            VizStyle.Stairs -> return stairs.draw(easel, mood, colours)
            VizStyle.Planets, VizStyle.Cloudsea -> return orbits.draw(style, easel, mood, colours)
            VizStyle.Harbour, VizStyle.Summit -> return shrines.draw(style, easel, mood, colours)
            VizStyle.Mobius, VizStyle.Knots, VizStyle.Plato -> return solids.draw(style, easel, mood, colours)
            VizStyle.Rose, VizStyle.Gielis, VizStyle.Wolfram, VizStyle.Tree -> return curves.draw(style, easel, mood, colours)
            VizStyle.Raga, VizStyle.Fifths, VizStyle.Tala, VizStyle.Print -> return music.draw(style, easel, mood, colours)
            VizStyle.Nebula, VizStyle.Collision, VizStyle.Ocean, VizStyle.Indraloka, VizStyle.Rainy, VizStyle.Samurai -> return worlds.draw(style, easel, mood, colours)
            VizStyle.Apsaras, VizStyle.Petals, VizStyle.Blossom, VizStyle.Jellyfish -> return dancers.draw(style, easel, mood, colours)
            VizStyle.Pillars, VizStyle.Hologram, VizStyle.Cathedral, VizStyle.Drum, VizStyle.Reactor, VizStyle.Palace, VizStyle.Moons, VizStyle.Worldtree, VizStyle.Prisms, VizStyle.Strands, VizStyle.Comets, VizStyle.City, VizStyle.Mirrorball, VizStyle.Crowd, VizStyle.Lasers, VizStyle.Tesla, VizStyle.Dancefloor, VizStyle.Vinyl, VizStyle.Groove, VizStyle.Fire, VizStyle.Aurora, VizStyle.Tunnel, VizStyle.Kaleido, VizStyle.Ripples, VizStyle.Rain, VizStyle.Rangoli, VizStyle.Holi, VizStyle.Boats, VizStyle.Sitar -> return halls.draw(style, easel, mood, colours)
            else -> if (style.painted) return painted.draw(style, easel, mood, colours)
        }
        if (!begin(easel, mood, colours)) return
        if (style == VizStyle.Dna) dna()
        e.add = false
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
}
