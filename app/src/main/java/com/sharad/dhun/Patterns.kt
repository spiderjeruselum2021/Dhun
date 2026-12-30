package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* Twenty mathematical patterns that move with the music. No Android code, so they can be tested and previewed anywhere. */

/** What a pattern draws with. Colours are ARGB; every count is a number of floats. */
interface Easel {
    val w: Float
    val h: Float
    /** Light adds up where shapes overlap. */
    var add: Boolean
    fun dots(xy: FloatArray, n: Int, wide: Float, colour: Int)
    /** Triangles with a colour at every corner. */
    fun mesh(xy: FloatArray, n: Int, colours: IntArray)
    /** A small picture stretched over everything. */
    fun picture(px: IntArray, w: Int, h: Int)
    /** Fills everything with one of the sharp [EFFECTS]. False when this device cannot, and [picture] has to do. */
    fun effect(x: Effect): Boolean = false
    /** Text round the point (x, y), [tall] high. */
    fun words(t: String, x: Float, y: Float, tall: Float, colour: Int, lean: Boolean) {}
}

/** What the music is doing right now. */
class Mood {
    var t = 0f          // a clock that runs faster when the music is louder
    var time = 0f       // a plain clock
    var dt = 0f
    var bass = 0f
    var mid = 0f
    var high = 0f
    var loud = 0f
    var kick = 0f
    var beats = 0
    /** Like [kick], for snares and claps, and for hi-hats. */
    var snap = 0f
    var hat = 0f
    /** How strongly each of the twelve notes sounds, from C, 0 to 1; and the one the music seems to rest on. */
    var notes = FloatArray(12)
    var home = 0
    /** Seconds until a beat that has just been noticed ahead of the sound, or below zero when there is none. */
    var soon = -1f
    var bars = FloatArray(28)
    var gain = 1f

    /** How loud the music is at one place between the low notes (0) and the high ones (1). */
    fun level(q: Float): Float {
        val x = q.coerceIn(0f, 1f) * (bars.size - 1); val i = min(x.toInt(), bars.size - 2); val f = x - i
        return ((bars[i] * (1 - f) + bars[i + 1] * f) * gain).coerceIn(0f, 1f)
    }
}

/** Sixteen loudness values from low notes to high ones, for an [Effect]. */
fun Mood.toBars(x: Effect) { val b = x.numbers.getOrPut("bars") { FloatArray(16) }; for (i in 0 until 16) b[i] = level(i / 15f) }

internal const val TAU = (2 * PI).toFloat()
internal const val DARK = 0xFF080A1C.toInt()
internal fun fract(x: Float) = x - floor(x)
internal fun pong(x: Float) = 1 - abs(fract(x / 2) * 2 - 1)

internal fun blend(a: Int, b: Int, t: Float): Int {
    val k = (t.coerceIn(0f, 1f) * 256).toInt(); var out = 0
    for (s in 0..24 step 8) { val x = a ushr s and 255; val y = b ushr s and 255; out = out or ((x + ((y - x) * k shr 8)) shl s) }
    return out
}
internal fun fade(c: Int, a: Float) = (c and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

/** The drawing tools that every pattern shares. */
abstract class Strokes {
    protected val tones = IntArray(64)
    /** The three colours in use, and a fourth number for the rainbow: see [arc]. */
    protected var given = IntArray(3)
    /** Where the rainbow stands, or below zero for the usual three colours. */
    protected var arc = -1f
    protected val xy = FloatArray(96000)
    protected val ink = IntArray(48000)
    protected var n = 0
    protected lateinit var e: Easel
    protected lateinit var m: Mood
    protected var w = 0f; protected var h = 0f; protected var cx = 0f; protected var cy = 0f
    protected var s = 0f      // the shorter side
    protected var far = 0f    // from the middle to a corner

    protected fun tone(q: Float) = tones[(q.coerceIn(0f, 1f) * 63).toInt()]
    /** A tone made darker, but never quite black. */
    protected fun shade(q: Float, light: Float) = if (light <= 1) blend(DARK, tone(q), light) else blend(tone(q), -1, light - 1)

    protected fun p(x: Float, y: Float) { if (n + 2 <= xy.size) { xy[n++] = x; xy[n++] = y } }
    protected fun tri(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, a: Int, b: Int = a, c: Int = a) {
        if (n + 6 > xy.size) return
        val i = n / 2; ink[i] = a; ink[i + 1] = b; ink[i + 2] = c
        p(ax, ay); p(bx, by); p(x, y)
    }
    protected fun paint() { if (n > 0) e.mesh(xy, n, ink); n = 0 }
    protected fun dots(wide: Float, c: Int) { if (n > 0 && wide > 0.3f) e.dots(xy, n, wide, c); n = 0 }

    /** Soft round lights at the first [k] numbers in [xy], fading to nothing at their edge. */
    protected fun flares(k: Int, wide: Float, c: Int) {
        val none = c and 0xFFFFFF; val soft = fade(c, (c ushr 24) / 255f * 0.42f); val r = wide * 0.75f
        for (i in 0 until k step 2) for (j in 0 until 24) {
            val a = j * TAU / 24; val b = (j + 1) * TAU / 24; val x = xy[i]; val y = xy[i + 1]; val ca = cos(a) * r; val sa = sin(a) * r; val cb = cos(b) * r; val sb = sin(b) * r
            q(x, y, x, y, x + cb * 0.42f, y + sb * 0.42f, x + ca * 0.42f, y + sa * 0.42f, c, soft); q(x + ca * 0.42f, y + sa * 0.42f, x + cb * 0.42f, y + sb * 0.42f, x + cb, y + sb, x + ca, y + sa, soft, none)
        }
        pour()
    }

    // Lines are ribbons of triangles that fade out at their edges. Phones draw those many times faster than real lines, and the glow comes free.
    protected val out = FloatArray(48000)
    protected val outInk = IntArray(24000)
    protected var o = 0
    protected val nx = FloatArray(2100); protected val ny = FloatArray(2100)

    protected fun q(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, dx: Float, dy: Float, a: Int, b: Int) {
        // a, b, c, d go round; the first two have colour a, the last two colour b
        if (o + 12 > out.size) pour()
        // Nothing is drawn for parts beyond the screen
        if ((ax < 0 && bx < 0 && x < 0 && dx < 0) || (ay < 0 && by < 0 && y < 0 && dy < 0) || (ax > w && bx > w && x > w && dx > w) || (ay > h && by > h && y > h && dy > h)) return
        val i = o / 2; outInk[i] = a; outInk[i + 1] = a; outInk[i + 2] = b; outInk[i + 3] = a; outInk[i + 4] = b; outInk[i + 5] = b
        out[o] = ax; out[o + 1] = ay; out[o + 2] = bx; out[o + 3] = by; out[o + 4] = x; out[o + 5] = y; out[o + 6] = ax; out[o + 7] = ay; out[o + 8] = x; out[o + 9] = y; out[o + 10] = dx; out[o + 11] = dy; o += 12
    }
    protected fun pour() { if (o > 0) e.mesh(out, o, outInk); o = 0 }

    /** Softens the edge from one point to the next, on the side away from (x, y). Without it slanted edges look stepped. */
    protected fun rim(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, c: Int) {
        val d = hypot(bx - ax, by - ay); if (d < 0.5f) return
        var u = -(by - ay) / d * 1.3f; var v = (bx - ax) / d * 1.3f
        if ((ax - x) * u + (ay - y) * v < 0) { u = -u; v = -v }
        q(ax, ay, bx, by, bx + u, by + v, ax + u, ay + v, c, c and 0xFFFFFF)
    }

    /** Separate lines, four floats each. */
    protected fun lines(wide: Float, c: Int) {
        val none = c and 0xFFFFFF; val half = wide * 0.8f + 0.4f
        for (i in 0 until n step 4) {
            val ax = xy[i]; val ay = xy[i + 1]; val bx = xy[i + 2]; val by = xy[i + 3]; val d = hypot(bx - ax, by - ay) + 1e-3f; val u = -(by - ay) / d * half; val v = (bx - ax) / d * half
            q(ax + u, ay + v, bx + u, by + v, bx, by, ax, ay, none, c); q(ax, ay, bx, by, bx - u, by - v, ax - u, ay - v, c, none)
        }
        pour(); n = 0
    }

    /** Which way is sideways at every point of the line held in [xy], longer at corners so the width stays even. */
    protected fun sideways(closed: Boolean): Int {
        val k = min(n / 2, nx.size - 1)
        for (i in 0 until k) {
            val a = if (i > 0) i - 1 else if (closed) k - 1 else i; val b = if (i < k - 1) i + 1 else if (closed) 0 else i
            var ux = xy[i * 2] - xy[a * 2]; var uy = xy[i * 2 + 1] - xy[a * 2 + 1]; var vx = xy[b * 2] - xy[i * 2]; var vy = xy[b * 2 + 1] - xy[i * 2 + 1]
            val du = hypot(ux, uy); val dv = hypot(vx, vy)
            if (du > 1e-4f) { ux /= du; uy /= du } else { ux = vx / max(dv, 1e-4f); uy = vy / max(dv, 1e-4f) }
            if (dv > 1e-4f) { vx /= dv; vy /= dv } else { vx = ux; vy = uy }
            val x = -(uy + vy); val y = ux + vx; val l = x * x + y * y
            // Halved sum divided by its own length squared; held back at very sharp turns
            val m = if (l < 1e-3f) 0f else min(2 / l, 1.7f / sqrt(l)); nx[i] = x * m; ny[i] = y * m
        }
        return k
    }
    protected fun strip(k: Int, closed: Boolean, from: Float, to: Float, a: Int, b: Int) {
        for (i in 0 until if (closed) k else k - 1) {
            val j = if (i == k - 1) 0 else i + 1; val x = xy[i * 2]; val y = xy[i * 2 + 1]; val x1 = xy[j * 2]; val y1 = xy[j * 2 + 1]
            q(x + nx[i] * from, y + ny[i] * from, x1 + nx[j] * from, y1 + ny[j] * from, x1 + nx[j] * to, y1 + ny[j] * to, x + nx[i] * to, y + ny[i] * to, a, b)
        }
    }
    protected fun solid(k: Int, closed: Boolean, wide: Float, c: Int) {
        val none = c and 0xFFFFFF; val inn = max(0f, wide / 2 - 0.7f); val edge = max(1.6f, wide / 2 + 0.7f)
        strip(k, closed, -edge, -inn, none, c); if (inn > 0.2f) strip(k, closed, -inn, inn, c, c); strip(k, closed, inn, edge, c, none)
    }
    protected fun line(wide: Float, c: Int, closed: Boolean = false, keep: Boolean = false) {
        if (n >= 4) { solid(sideways(closed), closed, wide, c); pour() }
        if (!keep) n = 0
    }
    protected fun halo(wide: Float, c: Int) { val k = sideways(false); val none = c and 0xFFFFFF; strip(k, false, -wide, 0f, none, c); strip(k, false, 0f, wide, c, none); pour() }
    /** A line of light: wide and faint underneath, thin and bright on top. */
    protected fun glowing(wide: Float, c: Int, strength: Float = 1f, closed: Boolean = false) {
        if (n >= 4) {
            val k = sideways(closed); val r = wide * 3.2f; val none = c and 0xFFFFFF; val soft = fade(c, 0.13f * strength); val warm = fade(c, 0.45f * strength)
            strip(k, closed, -r, -r * 0.45f, none, soft); strip(k, closed, -r * 0.45f, 0f, soft, warm); strip(k, closed, 0f, r * 0.45f, warm, soft); strip(k, closed, r * 0.45f, r, soft, none)
            solid(k, closed, wide, fade(blend(c, -1, 0.35f), 0.95f * strength)); pour()
        }
        n = 0
    }

    /** False when there is nothing to draw on. */
    protected fun begin(easel: Easel, mood: Mood, colours: IntArray): Boolean {
        e = easel; m = mood; w = e.w; h = e.h
        if (w < 8 || h < 8) return false
        if (!given.contentEquals(colours)) {
            if (given.size != colours.size) given = IntArray(colours.size)
            colours.copyInto(given); arc = if (colours.size > 3) Float.fromBits(colours[3]) else -1f
            for (i in 0 until 64) { val q = i / 63f; tones[i] = if (arc >= 0) rainbow(q, arc) else if (q < 0.5f) blend(given[0], given[1], q * 2) else blend(given[1], given[2], q * 2 - 1) }
        }
        cx = w / 2; cy = h / 2; s = min(w, h); far = hypot(w, h) / 2; n = 0; e.add = false
        return true
    }

    protected fun give(x: Effect): Boolean {
        for (i in 0..2) x.colour("c$i", given[i])
        x.put("arc", arc)
        m.toBars(x); return e.effect(x)
    }
}

class Patterns(private val rnd: Random = Random.Default) : Strokes() {
    /** A bright closed line through the points a [Trail] gives. */
    fun crown(trail: Trail, easel: Easel, wide: Float, colour: Int) { e = easel; w = e.w; h = e.h; n = max(0, trail.head(easel, xy) - 2); if (n > 4) glowing(wide, colour, 1f, true) }

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        when (style) {
            VizStyle.Pythagoras -> pythagoras(); VizStyle.Fibonacci -> fibonacci(); VizStyle.Euclid -> euclid(); VizStyle.Newton -> newton()
            VizStyle.Euler -> euler(); VizStyle.Gauss -> gauss(); VizStyle.Fourier -> fourier(); VizStyle.Riemann -> riemann()
            VizStyle.Sierpinski -> sierpinski(); VizStyle.Cantor -> cantor(); VizStyle.Pascal -> pascal(); VizStyle.Koch -> koch()
            VizStyle.Mandelbrot -> mandelbrot(); VizStyle.Lorenz -> lorenz(); VizStyle.Voronoi -> voronoi(); VizStyle.Hilbert -> hilbert()
            VizStyle.Penrose -> penrose(); VizStyle.Lissajous -> lissajous(); VizStyle.Conway -> conway(); VizStyle.Turing -> turing()
            else -> {}
        }
        e.add = false
    }

    // ---- Pythagoras: every square carries two smaller ones on a right-angled triangle, and their areas add up to its own

    private val deep = 9
    private val sq = Array(deep) { FloatArray(4 * 8 * (1 shl deep)) }
    private val sqN = IntArray(deep)

    private fun square(x: Float, y: Float, ux: Float, uy: Float, d: Int, c: Float, z: Float) {
        // (x, y) is the left foot, (ux, uy) the bottom side; "up" is that side turned left on screen
        val vx = uy; val vy = -ux
        val a = sq[d]; val i = sqN[d]
        a[i] = x; a[i + 1] = y; a[i + 2] = x + ux; a[i + 3] = y + uy; a[i + 4] = x + ux + vx; a[i + 5] = y + uy + vy; a[i + 6] = x + vx; a[i + 7] = y + vy
        sqN[d] = i + 8
        if (d == deep - 1) return
        val tx = x + vx; val ty = y + vy
        val lx = c * (c * ux + z * vx); val ly = c * (c * uy + z * vy)
        square(tx, ty, lx, ly, d + 1, c, z)
        square(tx + lx, ty + ly, ux - lx, uy - ly, d + 1, c, z)
    }

    private fun pythagoras() {
        sqN.fill(0)
        val lean = (45f + 13f * sin(m.t * 0.5f) + 5f * m.bass * sin(m.t * 1.7f)) * TAU / 360
        val a = s * (0.118f + 0.010f * m.kick) * min(1.3f, max(w, h) / s).coerceAtLeast(1f)
        val turn = m.t * 0.12f
        for (k in 0 until 4) {
            val q = turn + k * TAU / 4
            val ux = cos(q) * a; val uy = sin(q) * a
            square(cx - ux / 2 + uy / 2, cy - uy / 2 - ux / 2, ux, uy, 0, cos(lean), sin(lean))
        }
        for (d in 0 until deep) {
            val l = m.level(d / (deep - 1f)); val q = d / (deep - 1f); val a0 = sq[d]
            val tiny = if (d < deep - 2) 0f else 0.25f; val c1 = fade(shade(q, 0.25f + tiny + 0.55f * l), 0.85f); val c2 = fade(shade(q, 0.45f + tiny + 0.65f * l), 0.85f)
            for (i in 0 until sqN[d] step 8) {
                tri(a0[i], a0[i + 1], a0[i + 2], a0[i + 3], a0[i + 4], a0[i + 5], c1, c1, c2); tri(a0[i], a0[i + 1], a0[i + 4], a0[i + 5], a0[i + 6], a0[i + 7], c1, c2, c2)
            }
            paint()
            if (d < deep - 2) for (i in 0 until sqN[d] step 8) for (j in 0 until 4) { val b = (j + 1) % 4; p(a0[i + j * 2], a0[i + j * 2 + 1]); p(a0[i + b * 2], a0[i + b * 2 + 1]) }
            lines(max(1f, s * 0.0045f * (1 - 0.08f * d)), fade(shade(q, 0.9f + 0.5f * l), 0.55f + 0.45f * l))
        }
    }

    // ---- Fibonacci: seeds placed one golden angle apart, as in a sunflower

    private fun fibonacci() {
        val gap = s * 0.036f
        val count = min(1600, (far / gap).pow(2).toInt() + 20)
        val golden = 2.39996323f + 0.0009f * sin(m.t * 0.21f)
        val turn = -m.t * 0.25f; val rings = 18
        for (b in 0 until rings) {
            val q0 = b / rings.toFloat(); val q1 = (b + 1f) / rings
            val from = (count * q0 * q0).toInt(); val to = (count * q1 * q1).toInt()
            val l = m.level(q0 * 0.9f); val wave = exp(-((1 - m.kick) * 1.15f - q0).let { it * it } * 60) * min(1f, m.kick * 4)
            val size = gap * (0.55f + 0.85f * l + 0.45f * wave)
            for (k in 0 until 8) {
                var i = from + ((k - from) % 8 + 8) % 8
                while (i < to) {
                    val r = gap * sqrt(i + 0.6f) * (1 + 0.05f * m.bass); val a = i * golden + turn
                    val x = cx + cos(a) * r; val y = cy + sin(a) * r
                    if (x > -size && x < w + size && y > -size && y < h + size) p(x, y)
                    i += 8
                }
                val c = pong(k / 4f + m.t * 0.1f); val held = n
                if (held > 0) { e.dots(xy, held, size, shade(c, 0.35f + 0.5f * l + 0.4f * wave)); e.dots(xy, held, size * 0.52f, shade(c, 0.75f + 0.55f * l + 0.4f * wave)) }
                n = 0
            }
        }
    }

    // ---- Euclid: a circle in a triangle in a circle, without end

    private fun euclid() {
        val z = m.t * 0.22f; val top = floor(z).toInt()
        e.add = true
        for (j in top - 3..top + 6) {
            val r = s * 0.62f * 2f.pow(z - j)
            if (r / 2 > far || r < s * 0.012f) continue
            val id = Math.floorMod(j, 7); val l = m.level(id / 7f); val q = pong(j * 0.37f)
            val a = m.t * 0.32f * (if (j % 2 == 0) 1 else -1) + j * 1.1f
            val c = tone(q); val near = min(1f, r / (s * 0.05f)) * (1 - (r / 2 / far)).coerceIn(0.15f, 1f)
            val wide = max(1f, s * 0.0035f * (0.7f + 1.6f * l + 1.3f * m.kick) * min(2f, 0.5f + r / s))
            val x = FloatArray(3) { cx + r * cos(a + it * TAU / 3) }; val y = FloatArray(3) { cy + r * sin(a + it * TAU / 3) }
            for (k in 0 until 3) { val b = (k + 1) % 3; tri(cx, cy, x[k], y[k], x[b], y[b], fade(c, 0.02f), fade(c, near * (0.06f + 0.26f * l + 0.24f * m.kick))) }
            paint()
            // The compass: circles around each corner that pass through the middle
            for (k in 0 until 3) { arc(x[k], y[k], r); line(max(1f, s * 0.0018f), fade(c, near * (0.16f + 0.3f * l)), true) }
            for (k in 0 until 3) p(x[k], y[k])
            glowing(wide, c, near * (0.55f + 0.45f * l), true)
            arc(cx, cy, r / 2); glowing(wide, tone(1 - q), near * (0.5f + 0.5f * l), true)
            for (k in 0 until 3) p(x[k], y[k])
            dots(wide * (4 + 5 * m.kick), fade(blend(c, -1, 0.6f), near))
        }
    }

    private fun arc(x: Float, y: Float, r: Float) {
        val steps = (24 + r / s * 90).toInt().coerceAtMost(200)
        for (i in 0 until steps) { val a = i * TAU / steps; p(x + r * cos(a), y + r * sin(a)) }
    }

    // ---- Newton: white light bent by glass, each colour by its own amount

    private fun newton() {
        val turn = m.t * 0.16f; val r = s * (0.17f + 0.012f * m.kick)
        val bands = 16; val corner = TAU / 6
        val into = (54 + 5 * sin(m.t * 0.45f)) * TAU / 360
        e.add = true
        for (k in 0 until 3) {
            val a = turn + k * TAU / 3
            val gx = cx + cos(a) * r * 0.866f; val gy = cy + sin(a) * r * 0.866f
            val back = a - into
            val fx = gx + cos(back) * far * 1.5f; val fy = gy + sin(back) * far * 1.5f
            for ((wide, al) in listOf(0.040f to 0.06f, 0.018f to 0.16f, 0.006f to 0.9f)) { p(fx, fy); p(gx, gy); lines(s * wide * (0.8f + 0.7f * m.loud), fade(-1, al * (0.6f + 0.5f * m.loud))) }
            // Snell's law, once on the way in and once on the way out
            val out = a + corner * 2; val ox = cx + cos(out) * r * 0.866f; val oy = cy + sin(out) * r * 0.866f
            for (b in 0..bands) {
                val glass = 1.42f + 0.29f * b / bands
                val inside = asin(sin(into) / glass)
                val leave = asin((glass * sin(corner - inside)).coerceIn(-1f, 1f))
                spread[b] = out + leave
            }
            val ex = -sin(out); val ey = cos(out)
            for (b in 0 until bands) {
                val q = b / (bands - 1f); val l = m.level(q * 0.9f); val c = rainbow(q)
                val u0 = (b / bands.toFloat() - 0.5f) * r * 0.55f; val u1 = ((b + 1f) / bands - 0.5f) * r * 0.55f
                val x0 = ox + ex * u0; val y0 = oy + ey * u0; val x1 = ox + ex * u1; val y1 = oy + ey * u1
                val len = far * (0.55f + 1.1f * l)
                val x2 = x1 + cos(spread[b + 1]) * len; val y2 = y1 + sin(spread[b + 1]) * len; val x3 = x0 + cos(spread[b]) * len; val y3 = y0 + sin(spread[b]) * len
                val c0 = fade(c, 0.60f + 0.4f * l); val c1 = fade(c, 0.02f)
                tri(x0, y0, x1, y1, x2, y2, c0, c0, c1); tri(x0, y0, x2, y2, x3, y3, c0, c1, c1)
                if (b == 0) { val v = spread[0] - 1.5708f; tri(x0, y0, x3, y3, x0 + cos(v) * 1.5f, y0 + sin(v) * 1.5f, c0, c1, c and 0xFFFFFF) }
                if (b == bands - 1) { val v = spread[bands] + 1.5708f; tri(x1, y1, x2, y2, x1 + cos(v) * 1.5f, y1 + sin(v) * 1.5f, c0, c1, c and 0xFFFFFF) }
                // Its path inside the glass
                p2(gx, gy, (x0 + x1) / 2, (y0 + y1) / 2, r * 0.02f, fade(c, 0.35f))
            }
            paint()
        }
        e.add = false
        // The crystal itself
        for (k in 0 until 6) {
            val a = turn + corner * (k + 0.5f); val b = a + corner; val q = 0.5f + 0.5f * cos(a + corner / 2 + 1.2f)
            val c = fade(blend(tone(q), -1, 0.35f), 0.10f + 0.28f * q); val c0 = fade(-1, 0.05f + 0.25f * m.kick)
            tri(cx, cy, cx + cos(a) * r, cy + sin(a) * r, cx + cos(b) * r, cy + sin(b) * r, c0, c, c)
        }
        paint()
        for (k in 0 until 6) { val a = turn + corner * (k + 0.5f); p(cx, cy); p(cx + cos(a) * r, cy + sin(a) * r) }
        lines(max(1f, s * 0.0016f), fade(-1, 0.28f))
        for (k in 0 until 6) { val a = turn + corner * (k + 0.5f); p(cx + cos(a) * r, cy + sin(a) * r) }
        glowing(s * 0.0035f, blend(tone(0.5f), -1, 0.5f), 0.9f, true)
    }
    private val spread = FloatArray(17)
    /** A thin line inside a mesh. */
    private fun p2(ax: Float, ay: Float, bx: Float, by: Float, wide: Float, c: Int) {
        val d = hypot(bx - ax, by - ay) + 1e-3f; val nx = -(by - ay) / d * wide / 2; val ny = (bx - ax) / d * wide / 2
        val none = c and 0xFFFFFF; val u = nx * 1.7f; val v = ny * 1.7f
        tri(ax + u, ay + v, bx + u, by + v, bx, by, none, none, c); tri(ax + u, ay + v, bx, by, ax, ay, none, c, c)
        tri(ax, ay, bx, by, bx - u, by - v, c, c, none); tri(ax, ay, bx - u, by - v, ax - u, ay - v, c, none, none)
    }
    private val prism = intArrayOf(0xFFFF2B3A.toInt(), 0xFFFF8A1E.toInt(), 0xFFFFE53B.toInt(), 0xFF38E07A.toInt(), 0xFF2CB9FF.toInt(), 0xFF4A5BFF.toInt(), 0xFFB04BFF.toInt())
    private fun rainbow(q: Float): Int { val x = q.coerceIn(0f, 1f) * 6; val i = min(5, x.toInt()); return blend(prism[i], prism[i + 1], x - i) }

    // ---- Euler: a point going round a circle while time moves on, which makes a spring of sines and cosines

    private val coil = FloatArray(1800); private val coilN = FloatArray(1800)

    private fun euler() {
        val up = h >= w; val long = max(w, h) * 1.16f; val turns = 3.2f * long / s; val steps = (turns * 40).toInt().coerceAtMost(440)
        val spin = m.t * 1.5f; val layers = 10
        fun put(u: Float, y: Float, z: Float) { val a = (u - 0.5f) * long + z * 0.34f; if (up) p(cx + y, cy + a) else p(cx + a, cy + y) }
        fun size(u: Float) = s * (0.16f + 0.20f * m.level(abs(u - 0.5f) * 1.9f) + 0.03f * m.kick)
        // The arm that turns, drawn at moments along the way
        for (i in 0..steps step 3) { val u = i / steps.toFloat(); val a = u * turns * TAU + spin; val r = size(u); put(u, -cos(a) * r, -sin(a) * r); put(u, cos(a) * r, sin(a) * r) }
        lines(max(1f, s * 0.002f), fade(tone(0.5f), 0.22f))
        for (strand in 0..1) {
            for (i in 0..steps) { val u = i / steps.toFloat(); val a = u * turns * TAU + spin + strand * PI.toFloat(); val r = size(u); put(u, cos(a) * r, sin(a) * r) }
            sideways(false)
            for (i in 0..steps * 2 + 1) { val g = strand * 900 + i; coil[g] = xy[i]; coilN[g] = if (i % 2 == 0) nx[i / 2] else ny[i / 2] }
            n = 0
        }
        // From the far side to the near side, each a rounded tube: dark edges, a bright line towards the light
        val across = floatArrayOf(-0.5f, -0.38f, -0.14f, 0.12f, 0.5f)
        for (k in 0 until layers) for (strand in 0..1) for (i in 0 until steps) {
            val a = (i + 0.5f) / steps * turns * TAU + spin + strand * PI.toFloat(); val z = 0.5f + 0.5f * sin(a)
            if (min(layers - 1, (z * layers).toInt()) != k) continue
            val q = if (strand == 0) 0.05f else 0.75f; val g = strand * 900 + i * 2; val lit = 0.12f + 0.80f * z * z + 0.12f * m.loud
            val z0 = 0.5f + 0.5f * sin(a - PI.toFloat() * turns / steps); val z1 = 0.5f + 0.5f * sin(a + PI.toFloat() * turns / steps); val w0 = s * (0.020f + 0.036f * z0); val w1 = s * (0.020f + 0.036f * z1)
            for (t in 0 until 4) {
                fun tint(t: Int) = shade(q, lit * when (t) { 0 -> 0.35f; 1 -> 0.95f; 2 -> 1.55f; 3 -> 1f; else -> 0.25f })
                val f0 = across[t]; val f1 = across[t + 1]
                q(coil[g] + coilN[g] * f0 * w0, coil[g + 1] + coilN[g + 1] * f0 * w0, coil[g + 2] + coilN[g + 2] * f0 * w1, coil[g + 3] + coilN[g + 3] * f0 * w1,
                    coil[g + 2] + coilN[g + 2] * f1 * w1, coil[g + 3] + coilN[g + 3] * f1 * w1, coil[g] + coilN[g] * f1 * w0, coil[g + 1] + coilN[g + 1] * f1 * w0, tint(t), tint(t + 1))
            }
        }
        pour()
        for (i in 0..steps) { val u = i / steps.toFloat(); val a = u * turns * TAU + spin; put(u, cos(a) * size(u) * 1.32f, 0f) }
        e.add = true; glowing(s * 0.0025f, tone(0.5f), 0.5f)
    }

    // ---- Gauss: bell curves rising out of a sheet

    private val hills = FloatArray(33 * 33)
    private val px = FloatArray(33 * 33); private val py = FloatArray(33 * 33)

    private fun gauss() {
        val g = 33; val turn = m.t * 0.14f; val ca = cos(turn); val sa = sin(turn)
        val wide = max(w * 0.85f, h * 0.60f)
        for (j in 0 until g) for (i in 0 until g) {
            val x = i / (g - 1f) * 2 - 1; val y = j / (g - 1f) * 2 - 1; var z = 0f
            for (b in 0 until 7) {
                val a = b * TAU / 6 + m.t * 0.1f; val d = if (b == 6) 0f else 0.58f + 0.1f * sin(m.t * 0.3f + b)
                val dx = x - cos(a) * d; val dy = y - sin(a) * d; val l = m.level(if (b == 6) 0.04f else (b + 1) / 7f)
                z += (0.10f + (if (b == 6) 1.05f else 0.72f) * l) * exp(-(dx * dx + dy * dy) / (if (b == 6) 0.060f else 0.034f))
            }
            z += 0.03f * sin(hypot(x, y) * 14 - m.time * 3) * (0.3f + m.kick)
            hills[j * g + i] = z
            val rx = x * ca - y * sa; val ry = x * sa + y * ca; val near = 1 / (1.75f - 0.42f * ry)
            px[j * g + i] = cx + rx * wide * 1.5f * near; py[j * g + i] = cy + (ry * 0.62f - z * 0.62f + 0.16f) * wide * 1.5f * near
        }
        // Solid faces from the far edge to the near one, so nearer hills hide those behind
        val back = ca >= 0; val side = sa >= 0
        val jr = if (back) 0 until g - 1 else g - 2 downTo 0; val ir = if (side) 0 until g - 1 else g - 2 downTo 0
        fun cell(i: Int, j: Int) {
            val a = j * g + i; val b = a + 1; val c = a + g + 1; val d = a + g
            fun c(k: Int) = shade(0.05f + hills[k] * 0.95f, 0.10f + 0.62f * hills[k])
            tri(px[a], py[a], px[b], py[b], px[c], py[c], c(a), c(b), c(c)); tri(px[a], py[a], px[c], py[c], px[d], py[d], c(a), c(c), c(d))
            val t = (hills[a] + hills[c]) / 2; val l = shade(0.05f + t, 0.42f + 1.0f * t); val k = s * 0.0034f
            p2(px[a], py[a], px[b], py[b], k, l); p2(px[a], py[a], px[d], py[d], k, l)
        }
        if (abs(ca) > abs(sa)) for (j in jr) for (i in ir) cell(i, j) else for (i in ir) for (j in jr) cell(i, j)
        paint()
    }

    // ---- Fourier: any closed curve is a sum of turning circles

    private val folds = intArrayOf(5, 3, 7, 4, 6)
    private var fold = 0; private var foldAt = -1; private var foldBlend = 1f; private var foldWas = 0
    private val arm = FloatArray(6)

    private fun fourierAt(f: Int, a: Float, out: FloatArray): Unit {
        // Turning speeds 1, 1-f, 1+f, 1-2f, 1+2f give a figure with f equal corners
        var x = 0f; var y = 0f
        for (k in 0 until 5) { val v = speed(f, k); x += arm[k] * cos(v * a); y += arm[k] * sin(v * a) }
        out[0] = x; out[1] = y
    }
    private fun speed(f: Int, k: Int) = when (k) { 0 -> 1; 1 -> 1 - f; 2 -> 1 + f; 3 -> 1 - 2 * f; else -> 1 + 2 * f }
    private val pt = FloatArray(2)

    private fun fourier() {
        val turnNow = m.beats / 16
        if (turnNow != foldAt) { if (foldAt >= 0) { foldWas = fold; fold = (fold + 1) % folds.size; foldBlend = 0f }; foldAt = turnNow }
        foldBlend = min(1f, foldBlend + m.dt * 0.9f)
        val sizes = floatArrayOf(1f, 0.42f, 0.24f, 0.15f, 0.10f)
        for (k in 0 until 5) arm[k] = sizes[k] * (0.45f + 1.0f * m.level(k * 0.2f)) * (if (k % 2 == 1) sin(m.t * (0.21f + 0.05f * k) + k).let { 0.55f + 0.6f * it } else 1f)
        val room = s * (0.42f + 0.05f * m.bass) / (arm.sumOf { abs(it).toDouble() }.toFloat() + 0.05f); val spin = m.t * 0.1f; val f0 = folds[foldWas]; val f1 = folds[fold]; val steps = 420
        fun trace(scale: Float, turn: Float) {
            val c = cos(turn); val z = sin(turn)
            for (i in 0 until steps) {
                val a = i * TAU / steps; fourierAt(f1, a, pt); var x = pt[0]; var y = pt[1]
                if (foldBlend < 1) { val b = foldBlend * foldBlend * (3 - 2 * foldBlend); fourierAt(f0, a, pt); x = pt[0] + (x - pt[0]) * b; y = pt[1] + (y - pt[1]) * b }
                p(cx + (x * c - y * z) * scale, cy + (x * z + y * c) * scale)
            }
        }
        e.add = true
        for (k in 7 downTo 1) { trace(room * (1 + 0.36f * k), spin - k * 0.09f); line(max(1f, s * 0.0035f), fade(tone(pong(k * 0.28f - m.t * 0.2f)), 0.14f + 0.5f * m.level(k / 8f)), true) }
        trace(room, spin)
        val held = n
        val rim = fade(tone(0.3f), 0.10f + 0.18f * m.bass); val none = tone(0.3f) and 0xFFFFFF
        for (i in 0 until held step 2) { val j = (i + 2) % held; q(cx, cy, cx, cy, xy[i], xy[i + 1], xy[j], xy[j + 1], none, rim) }
        pour(); glowing(s * (0.005f + 0.004f * m.bass), tone(0.55f), 1f, true)
        // The machine that draws it
        val a = m.t * 0.8f; val c = cos(spin); val z = sin(spin); var x = 0f; var y = 0f
        for (k in 0 until 5) {
            val r = arm[k] * room; val v = speed(f1, k); val nx = x + arm[k] * cos(v * a); val ny = y + arm[k] * sin(v * a)
            val sx = cx + (x * c - y * z) * room; val sy = cy + (x * z + y * c) * room; val tx = cx + (nx * c - ny * z) * room; val ty = cy + (nx * z + ny * c) * room
            arc(sx, sy, r); line(max(1f, s * 0.0024f), fade(tone(1f), 0.55f), true)
            p(sx, sy); p(tx, ty); lines(max(1f, s * 0.004f), fade(-1, 0.75f))
            x = nx; y = ny
            if (k == 4) { p(tx, ty); e.dots(xy, n, s * 0.05f, fade(tone(1f), 0.3f)); dots(s * (0.020f + 0.012f * m.kick), -1) }
        }
    }

    // ---- Riemann: the zeta function along its critical line. Every time the curve passes the centre is one of the famous zeros.

    internal val zetaStep = 0.03f
    internal val zeta by lazy {
        // Borwein's quick way of summing the series
        val terms = 90; val d = DoubleArray(terms + 1); var sum = 0.0; var part = 1.0 / terms
        for (i in 0..terms) { sum += part; d[i] = terms * sum; part *= 4.0 * (terms + i) * (terms - i) / ((2.0 * i + 1) * (2.0 * i + 2)) }
        val logs = DoubleArray(terms) { ln(it + 1.0) }; val roots = DoubleArray(terms) { 1 / sqrt(it + 1.0) }
        FloatArray(2 * 2300).also { out ->
            for (i in 0 until 2300) {
                val t = i * zetaStep.toDouble(); var x = 0.0; var y = 0.0
                for (k in 0 until terms) { val c = (d[k] - d[terms]) * roots[k] * (if (k % 2 == 0) 1 else -1); x += c * cos(t * logs[k]); y -= c * sin(t * logs[k]) }
                x /= -d[terms]; y /= -d[terms]
                // Divide by 1 - 2^(1-s)
                val a = 1 - sqrt(2.0) * cos(t * logs[1]); val b = sqrt(2.0) * sin(t * logs[1]); val q = a * a + b * b
                out[i * 2] = ((x * a + y * b) / q).toFloat(); out[i * 2 + 1] = ((y * a - x * b) / q).toFloat()
            }
        }
    }

    private fun riemann() {
        val span = 620; val first = 420; val whole = zeta.size / 2 - span - 2 - first
        val at = first + pong(m.t * 0.9f / (whole * zetaStep)) * whole; val i0 = at.toInt()
        val unit = s * 0.155f * (1 + 0.08f * m.bass); val by = cy + unit * 1.15f
        e.add = true
        // Waves spread from the centre, the place of the zeros
        for (k in 0 until 16) {
            val q = fract(k / 16f + m.t * 0.035f); val l = m.level(q); val r = q * far * 1.25f
            val st = 90
            for (i in 0 until st) { val a = i * TAU / st; val rr = r * (1 + 0.05f * sin(a * 6 + k + m.t) * (0.4f + l)); p(cx + cos(a) * rr, by + sin(a) * rr) }
            line(s * (0.0025f + 0.010f * l), fade(tone(pong(q * 2.4f)), (0.08f + 0.50f * l + 0.45f * m.kick * exp(-abs(q - (1 - m.kick)) * 5f)) * (1 - q * 0.7f)), true)
        }
        val chunk = 20
        for (side in intArrayOf(1, -1)) for (j in 0 until span step chunk) {
            val q = j / span.toFloat()
            // Real numbers point up the screen, so the curve and its mirror twin sit left and right
            for (i in j..j + chunk) { val k = (i0 + i) * 2; p(cx + side * zeta[k + 1] * unit, by - zeta[k] * unit) }
            glowing(s * (0.002f + 0.0045f * q) * (1 + 0.5f * m.loud + 0.9f * m.kick), tone(q), q * q * 0.95f + 0.05f + 0.2f * m.kick * q)
        }
        val k = (i0 + span) * 2; val near = 1 - min(1f, hypot(zeta[k], zeta[k + 1]) / 0.45f)
        for (side in intArrayOf(1, -1)) p(cx + side * zeta[k + 1] * unit, by - zeta[k] * unit)
        val held = n; e.dots(xy, held, s * 0.055f, fade(tone(1f), 0.3f)); dots(s * (0.018f + 0.012f * m.kick), -1)
        p(cx, by); e.dots(xy, 2, s * (0.05f + 0.22f * near + 0.05f * m.kick), fade(tone(1f), 0.12f + 0.35f * near)); dots(s * (0.014f + 0.03f * near), -1)
    }

    // ---- Sierpinski: six triangles of triangles, falling outwards for ever

    private var hole = 0f

    private fun gasket(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, size: Float, leaf: Float, odd: Int) {
        if (max(ax, max(bx, x)) < 0 || min(ax, min(bx, x)) > w || max(ay, max(by, y)) < 0 || min(ay, min(by, y)) > h) return
        val ux = (ax + bx) / 2; val uy = (ay + by) / 2; val vx = (bx + x) / 2; val vy = (by + y) / 2; val tx = (ax + x) / 2; val ty = (ay + y) / 2
        if (size > leaf) {
            gasket(ax, ay, ux, uy, tx, ty, size / 2, leaf, odd); gasket(ux, uy, bx, by, vx, vy, size / 2, leaf, odd); gasket(tx, ty, vx, vy, x, y, size / 2, leaf, odd)
            return
        }
        fun c(px: Float, py: Float): Int { val d = hypot(px - cx, py - cy) / far; val l = m.level(d * 0.85f); return shade(pong(d * 2.2f - m.t * 0.25f + odd * 0.5f), 0.22f + 0.75f * l + 0.5f * m.kick * exp(-(d - (1 - m.kick)).let { it * it } * 30)) }
        val a = c(ax, ay); val b = c(bx, by); val k = c(x, y)
        tri(ax, ay, bx, by, x, y, a, b, k); val g = fade(DARK, hole); tri(ux, uy, vx, vy, tx, ty, g)
        val mx = (ax + bx + x) / 3; val my = (ay + by + y) / 3; rim(ax, ay, bx, by, mx, my, a); rim(bx, by, x, y, mx, my, b); rim(x, y, ax, ay, mx, my, k)
        if (hole > 0.02f) { rim(ux, uy, vx, vy, mx, my, g); rim(vx, vy, tx, ty, mx, my, g); rim(tx, ty, ux, uy, mx, my, g) }
    }

    private fun sierpinski() {
        val z = fract(m.t * 0.2f); val leaf = s * 0.095f; val size = leaf / 2 * 2f.pow(z)
        hole = z * z * (3 - 2 * z)
        var side = size; while (side * 0.866f < far * 1.01f) side *= 2
        val turn = m.t * 0.07f
        for (k in 0 until 6) { val a = turn + k * TAU / 6; val b = a + TAU / 6; gasket(cx, cy, cx + cos(a) * side, cy + sin(a) * side, cx + cos(b) * side, cy + sin(b) * side, side, size * 1.01f, k % 2) }
        paint(); pour()
    }

    // ---- Cantor: take away the middle third, then the middle of what is left, and again

    private fun cantor() {
        val step = s * 0.082f; val z = m.t * 0.42f; val base = floor(z).toInt(); val rings = ceil(far / step).toInt() + 1
        for (k in 0..rings) {
            val q = k + fract(z); val id = base - k; val r = q * step; val l = m.level(Math.floorMod(id, 9) / 9f)
            val stage = min(5.999f, q * 0.62f); val d = stage.toInt(); val open = fract(stage).let { it * it * (3 - 2 * it) } / 3
            val turn = m.t * 0.22f * (if (Math.floorMod(id, 2) == 0) 1 else -1) + id * 0.7f
            val thick = step * (0.20f + 0.62f * l + 0.1f * m.kick); val c = pong(id * 0.23f); val c0 = shade(c, 0.28f + 0.6f * l); val c1 = shade(c, 0.6f + 0.75f * l)
            fun piece(a: Float, b: Float) {
                val parts = max(1, ceil((b - a) * 14).toInt())
                for (i in 0 until parts) {
                    val u = a + (b - a) * i / parts; val v = a + (b - a) * (i + 1) / parts; val r0 = max(0f, r - thick / 2); val r1 = r + thick / 2
                    val cu = cos(u); val su = sin(u); val cv = cos(v); val sv = sin(v)
                    tri(cx + cu * r0, cy + su * r0, cx + cu * r1, cy + su * r1, cx + cv * r1, cy + sv * r1, c0, c1, c1); tri(cx + cu * r0, cy + su * r0, cx + cv * r1, cy + sv * r1, cx + cv * r0, cy + sv * r0, c0, c1, c0)
                    val mx = cx + cos((u + v) / 2) * r; val my = cy + sin((u + v) / 2) * r
                    rim(cx + cu * r1, cy + su * r1, cx + cv * r1, cy + sv * r1, mx, my, c1); rim(cx + cu * r0, cy + su * r0, cx + cv * r0, cy + sv * r0, mx, my, c0)
                    if (i == 0) rim(cx + cu * r0, cy + su * r0, cx + cu * r1, cy + su * r1, mx, my, c0); if (i == parts - 1) rim(cx + cv * r0, cy + sv * r0, cx + cv * r1, cy + sv * r1, mx, my, c0)
                }
            }
            fun cut(a: Float, b: Float, left: Int) {
                val len = b - a
                if (left == 0) { val gap = open * len / 2; if (gap < 1e-4f) piece(a, b) else { piece(a, a + len / 2 - gap); piece(a + len / 2 + gap, b) }; return }
                cut(a, a + len / 3, left - 1); cut(b - len / 3, b, left - 1)
            }
            for (j in 0 until 3) cut(turn + j * TAU / 3, turn + (j + 0.94f) * TAU / 3, d)
        }
        paint(); pour()
    }

    // ---- Pascal: each number is the sum of the two above it. Colour shows the remainder after dividing.

    private val rows = 44
    private val dividers = intArrayOf(2, 3, 5, 4, 7, 6)
    private val pascals = HashMap<Int, IntArray>()
    private var div = 0; private var divWas = 0; private var divAt = -1; private var front = 9f
    private fun rest(d: Int) = pascals.getOrPut(d) { IntArray(rows * rows).also { a -> for (r in 0 until rows) for (k in 0..r) a[r * rows + k] = if (k == 0 || k == r) 1 else (a[(r - 1) * rows + k - 1] + a[(r - 1) * rows + k]) % d } }

    private fun pascal() {
        val now = m.beats / 12
        if (now != divAt) { if (divAt >= 0) { divWas = div; div = (div + 1) % dividers.size; front = 0f }; divAt = now }
        front += m.dt * 18
        val cell = s / 21f; val turn = m.t * 0.06f; val last = min(rows, (far / cell / 0.866f).toInt() + 2)
        for (r in 0 until last) {
            val d = dividers[if (r < front) div else divWas]; val a = rest(d); val l = m.level(r / (last - 1f) * 0.9f); val edge = exp(-abs(r - front) * 0.6f) + exp(-abs(r - (1 - m.kick) * last * 1.1f) * 0.5f) * m.kick
            for (v in 0 until d) {
                for (side in 0 until 6) {
                    val a1 = turn + side * TAU / 6; val a2 = a1 + TAU / 6; val c1 = cos(a1) * cell; val s1 = sin(a1) * cell; val c2 = cos(a2) * cell; val s2 = sin(a2) * cell
                    for (k in 0 until max(1, r)) if (a[r * rows + k] == v) {
                        val x = cx + (r - k) * c1 + k * c2; val y = cy + (r - k) * s1 + k * s2
                        if (x > -cell && x < w + cell && y > -cell && y < h + cell) p(x, y)
                    }
                    if (r == 0) break
                }
                val held = n; n = 0; if (held == 0) continue
                if (v == 0) { e.dots(xy, held, cell * (0.16f + 0.16f * l), shade(0f, 0.30f + 0.3f * l)); continue }
                val c = if (d == 2) pong(r * 0.08f - m.t * 0.3f) else (v - 1) / (d - 2f); val size = cell * (0.48f + 0.42f * l + 0.18f * edge)
                e.dots(xy, held, size, shade(c, 0.35f + 0.45f * l + 0.3f * edge)); e.dots(xy, held, size * 0.55f, shade(c, 0.72f + 0.55f * l + 0.4f * edge))
            }
        }
    }

    // ---- Koch: every straight side grows a smaller point. The flakes nest exactly, each 1/√3 of the last.

    private val flake = FloatArray(2 * 3 * 256 + 2); private var flakeN = 0
    private val body = FloatArray(6 * 257); private var bodyN = 0; private val bodyFine = IntArray(257)

    private fun side(ax: Float, ay: Float, bx: Float, by: Float, left: Int, tall: Float) {
        if (left == 0) { flake[flakeN++] = ax; flake[flakeN++] = ay; return }
        val dx = (bx - ax) / 3; val dy = (by - ay) / 3
        val tx = (ax + bx) / 2 + dy * 0.866f * tall; val ty = (ay + by) / 2 - dx * 0.866f * tall
        val bump = floatArrayOf(ax + dx, ay + dy, tx, ty, bx - dx, by - dy); bump.copyInto(body, bodyN); bodyFine[bodyN / 6] = left; bodyN += 6
        side(ax, ay, ax + dx, ay + dy, left - 1, tall); side(ax + dx, ay + dy, tx, ty, left - 1, tall)
        side(tx, ty, bx - dx, by - dy, left - 1, tall); side(bx - dx, by - dy, bx, by, left - 1, tall)
    }

    private fun koch() {
        flakeN = 0; bodyN = 6; val tall = 1f - 0.10f * (0.5f + 0.5f * sin(m.t)) * (1 - m.kick)
        for (k in 0 until 3) { val a = k * TAU / 3; val b = a + TAU / 3; body[k * 2] = cos(a); body[k * 2 + 1] = sin(a); side(cos(a), sin(a), cos(b), sin(b), 4, tall) }
        val z = m.t * 0.42f; val top = floor(z).toInt(); val root = sqrt(3f)
        for (j in top - 5..top + 7) {
            val r = s * 0.5f * root.pow(z - j)
            if (r * 0.55f / root > far || r < s * 0.012f) continue
            val l = m.level(Math.floorMod(j, 8) / 8f); val a = j * TAU / 12 + m.t * 0.06f; val c = cos(a) * r; val q = sin(a) * r
            val t = pong(j * 0.31f); val base = shade(t, 0.07f + 0.45f * l * l + 0.05f * m.kick)
            // Small ones do not need every point
            val skip = if (r > s * 0.45f) 2 else if (r > s * 0.10f) 8 else 32; val least = if (skip == 2) 1 else if (skip == 8) 2 else 3
            for (i in 0 until bodyN step 6) {
                if (i > 0 && bodyFine[i / 6] < least) continue
                fun bx(k: Int) = cx + body[i + k] * c - body[i + k + 1] * q
                fun by(k: Int) = cy + body[i + k] * q + body[i + k + 1] * c
                tri(bx(0), by(0), bx(2), by(2), bx(4), by(4), base)
            }
            paint()
            for (i in 0 until flakeN step skip) p(cx + flake[i] * c - flake[i + 1] * q, cy + flake[i] * q + flake[i + 1] * c)
            e.add = true; glowing(max(1f, s * (0.0022f + 0.0035f * l) * min(1.6f, 0.4f + r / s)), tone(t), min(1f, r / (s * 0.06f)) * (0.55f + 0.45f * l), true); e.add = false
        }
    }

    // ---- Mandelbrot: the points that never run away under z² + c

    private var pic = IntArray(0); private var picFor = 0; private var part = 0
    // How long each point lasted; below zero for points inside the set. One is shown while the next is worked out.
    private var shown = FloatArray(0); private var making = FloatArray(0)
    private var camX = 0f; private var camY = 0f; private var camZ = 1f; private var camTurn = 0f; private var top = 44

    private val fxMandel = Effect("mandelbrot"); private val fxTuring = Effect("turing"); private var blunt = false
    private fun aim() {
        val dive = 0.5f - 0.5f * cos(m.t * 0.09f); camZ = exp(ln(1.35f) + dive * (ln(0.0035f) - ln(1.35f)))
        val follow = ((camZ - 0.0035f) / 1.35f).coerceIn(0f, 1f).pow(0.7f)
        camX = -0.743644f + (-0.62f + 0.743644f) * follow; camY = 0.131826f * (1 - follow); camTurn = m.t * 0.05f * dive; top = (44 + 100 * dive).toInt()
    }

    private fun mandelbrot() {
        if (!blunt) {
            aim(); val x = fxMandel
            x.put("cam", camX, camY); x.put("zoom", camZ); x.put("turn", cos(camTurn), sin(camTurn)); x.put("top", top.toFloat()); x.put("go", m.t * 0.35f); x.put("kick", m.kick)
            if (give(x)) return
            blunt = true
        }
        var pw = 160; var ph = (160 * h / w).toInt()
        if (w > h) { ph = 150; pw = (150 * w / h).toInt() }
        while (pw * ph > 50000) { pw = pw * 9 / 10; ph = ph * 9 / 10 }
        val fresh = picFor != pw * 10000 + ph
        if (fresh) { pic = IntArray(pw * ph); shown = FloatArray(pw * ph); making = FloatArray(pw * ph); picFor = pw * 10000 + ph; part = 0 }
        // The work is shared between four frames
        do {
            if (part == 0) {
                aim(); top = min(top, 114)
            }
            escape(pw, ph, ph * part / 4, ph * (part + 1) / 4)
            part = (part + 1) % 4
            if (part == 0) { val t = shown; shown = making; making = t }
        } while (fresh && part != 0)
        val go = m.t * 0.35f
        for (i in pic.indices) {
            val d = shown[i]
            pic[i] = if (d < 0) shade(pong(-d * 5 - go * 0.7f), 0.05f + 0.30f * m.level(fract(-d * 1.3f)) + 0.08f * m.kick)
                else { val l = m.level(fract(d * 0.16f)); shade(pong(d * 0.75f - go), min(1.35f, 0.10f + 0.085f * d * (0.7f + 1.1f * l) + 0.55f * l * min(1f, d / 4) + 0.15f * m.kick)) }
        }
        e.picture(pic, pw, ph)
    }

    private fun escape(pw: Int, ph: Int, y0: Int, y1: Int) {
        val ct = cos(camTurn); val st = sin(camTurn); val k = 2 * camZ / min(pw, ph)
        for (y in y0 until y1) for (x in 0 until pw) {
            val u = (x - pw / 2f) * k; val v = (y - ph / 2f) * k
            // The set stands upright: real numbers run down the screen
            val cr = camX - (u * st + v * ct); val ci = camY + u * ct - v * st
            val q = (cr - 0.25f) * (cr - 0.25f) + ci * ci; var i = 0
            if (q * (q + cr - 0.25f) <= 0.25f * ci * ci || (cr + 1) * (cr + 1) + ci * ci <= 0.0625f) i = top
            var zr = 0f; var zi = 0f; var r2 = 0f; var i2 = 0f
            while (i < top && r2 + i2 < 64f) { zi = 2 * zr * zi + ci; zr = r2 - i2 + cr; r2 = zr * zr; i2 = zi * zi; i++ }
            making[y * pw + x] = if (i >= top) -0.001f - hypot(cr + 0.3f, ci) else sqrt(max(0f, i + 1 - ln(ln(r2 + i2) / 2) * 1.4427f))
        }
    }

    // ---- Lorenz: weather in three equations. The path never repeats and never leaves.

    private val storm by lazy {
        val count = 3000; val out = FloatArray(count * 3); var x = 0.1; var y = 0.0; var z = 20.0; val dt = 0.0085
        fun dx(x: Double, y: Double) = 10 * (y - x)
        fun dy(x: Double, y: Double, z: Double) = x * (28 - z) - y
        fun dz(x: Double, y: Double, z: Double) = x * y - 8.0 / 3 * z
        for (i in -4000 until count) {
            val a1 = dx(x, y); val b1 = dy(x, y, z); val c1 = dz(x, y, z); val h = dt / 2
            val a2 = dx(x + h * a1, y + h * b1); val b2 = dy(x + h * a1, y + h * b1, z + h * c1); val c2 = dz(x + h * a1, y + h * b1, z + h * c1)
            val a3 = dx(x + h * a2, y + h * b2); val b3 = dy(x + h * a2, y + h * b2, z + h * c2); val c3 = dz(x + h * a2, y + h * b2, z + h * c2)
            val a4 = dx(x + dt * a3, y + dt * b3); val b4 = dy(x + dt * a3, y + dt * b3, z + dt * c3); val c4 = dz(x + dt * a3, y + dt * b3, z + dt * c3)
            x += dt / 6 * (a1 + 2 * a2 + 2 * a3 + a4); y += dt / 6 * (b1 + 2 * b2 + 2 * b3 + b4); z += dt / 6 * (c1 + 2 * c2 + 2 * c3 + c4)
            if (i >= 0) { out[i * 3] = (x / 25).toFloat(); out[i * 3 + 1] = (y / 25).toFloat(); out[i * 3 + 2] = ((z - 25) / 25).toFloat() }
        }
        out
    }

    private fun lorenz() {
        val count = storm.size / 3; val turn = -0.785f + 0.75f * sin(m.t * 0.22f); val c = cos(turn); val z = sin(turn); val tip = 0.25f * sin(m.t * 0.23f)
        val ct = cos(tip); val st = sin(tip); val wide = min(s * 0.56f, w * 0.445f) * (1 + 0.05f * m.bass); val tall = min(h * 0.42f, wide * 1.6f)
        fun put(i: Int) {
            val x = storm[i * 3] * c - storm[i * 3 + 1] * z; val d = storm[i * 3] * z + storm[i * 3 + 1] * c; val y = -storm[i * 3 + 2]
            val near = 1 / (1 - 0.22f * (d * ct - y * st)); p(cx + x * wide * near, cy + (y * ct + d * st) * tall * near)
        }
        e.add = true
        val chunk = 50; val pulse = m.t * 0.10f
        for (j in 0 until count - chunk step chunk) {
            val q = j / count.toFloat(); val l = m.level(fract(q * 3)); val hot = (1 - fract(q * 2 - pulse)).pow(5)
            for (i in j..j + chunk) put(i)
            val col = tone(pong(q * 4 + m.t * 0.08f))
            line(s * (0.006f + 0.010f * l), fade(col, 0.07f + 0.13f * l + 0.18f * hot), keep = true); line(s * (0.0016f + 0.0022f * l + 0.002f * hot), fade(blend(col, -1, 0.5f * hot), 0.42f + 0.4f * l + 0.3f * hot))
        }
        // Sparks that ride along it
        for (k in 0 until 26) { val at = fract(k / 26f + m.t * 0.018f) * (count - 1); put(at.toInt()) }
        val held = n; e.dots(xy, held, s * (0.030f + 0.03f * m.kick), fade(tone(1f), 0.28f)); dots(s * (0.009f + 0.006f * m.kick), -1)
    }

    // ---- Voronoi: every place belongs to its nearest point

    private val sites = FloatArray(140); private val cell = FloatArray(64); private val spare = FloatArray(64)

    private fun voronoi() {
        val count = (26 * max(w, h) / s).toInt().coerceIn(26, 64)
        for (i in 0 until count) {
            val a = i * 2.399963f; val r = sqrt((i + 0.5f) / count)
            // Spread evenly over the whole screen, then set wandering
            val bx = 0.5f + 0.56f * r * cos(a) * 1.18f; val by = 0.5f + 0.56f * r * sin(a) * 1.18f; val go = 0.35f + 0.4f * m.level(i / count.toFloat())
            sites[i * 2] = (bx + 0.055f * sin(m.t * 0.7f + i * 1.7f) * go * s / w * 2) * w; sites[i * 2 + 1] = (by + 0.055f * cos(m.t * 0.6f + i * 2.3f) * go * s / h * 2) * h
        }
        for (i in 0 until count) {
            val x = sites[i * 2]; val y = sites[i * 2 + 1]; val o = s * 0.05f
            var a = cell; var b = spare; var k = 8
            a[0] = -o; a[1] = -o; a[2] = w + o; a[3] = -o; a[4] = w + o; a[5] = h + o; a[6] = -o; a[7] = h + o
            for (j in 0 until count) {
                if (j == i) continue
                val dx = sites[j * 2] - x; val dy = sites[j * 2 + 1] - y; val mid = (dx * (x + sites[j * 2]) + dy * (y + sites[j * 2 + 1])) / 2; var q = 0
                for (v in 0 until k step 2) {
                    val u = (v + 2) % k; val d0 = a[v] * dx + a[v + 1] * dy - mid; val d1 = a[u] * dx + a[u + 1] * dy - mid
                    if (d0 <= 0) { b[q++] = a[v]; b[q++] = a[v + 1] }
                    if ((d0 < 0) != (d1 < 0) && d0 != d1) { val t = d0 / (d0 - d1); b[q++] = a[v] + (a[u] - a[v]) * t; b[q++] = a[v + 1] + (a[u + 1] - a[v + 1]) * t }
                    if (q > 58) break
                }
                k = q; val t = a; a = b; b = t
                if (k < 6) break
            }
            if (k < 6) continue
            val l = m.level(((i * 7) % count) / count.toFloat()); val q = pong(i * 0.618f * 2 + m.t * 0.05f); val inn = shade(q, 0.55f + 0.85f * l); val rim = shade(q, 0.18f + 0.42f * l); val tuck = 0.93f - 0.05f * m.kick
            var gx = 0f; var gy = 0f; for (v in 0 until k step 2) { gx += a[v]; gy += a[v + 1] }; gx /= k / 2; gy /= k / 2
            for (v in 0 until k step 2) {
                val u = (v + 2) % k; val x0 = gx + (a[v] - gx) * tuck; val y0 = gy + (a[v + 1] - gy) * tuck; val x1 = gx + (a[u] - gx) * tuck; val y1 = gy + (a[u + 1] - gy) * tuck
                // Each face catches a little different light, like a cut stone
                val face = blend(rim, -1, 0.10f * (0.5f + 0.5f * sin(kotlin.math.atan2(y1 - y0, x1 - x0) + 0.8f))); tri(x, y, x0, y0, x1, y1, inn, face, face); rim(x0, y0, x1, y1, gx, gy, face)
            }
        }
        paint(); pour()
    }

    // ---- Hilbert: one line that visits every place

    private val maze by lazy {
        val side = 32; FloatArray(side * side * 2).also { out ->
            for (d in 0 until side * side) {
                var x = 0; var y = 0; var t = d; var q = 1
                while (q < side) {
                    val rx = 1 and (t / 2); val ry = 1 and (t xor rx)
                    if (ry == 0) { if (rx == 1) { x = q - 1 - x; y = q - 1 - y }; val k = x; x = y; y = k }
                    x += q * rx; y += q * ry; t /= 4; q *= 2
                }
                out[d * 2] = (x + 0.5f) / side; out[d * 2 + 1] = (y + 0.5f) / side
            }
        }
    }

    private fun hilbert() {
        val size = s * 1.04f; val tiles = ceil(max(w, h) / size).toInt().let { if (it == 1 && max(w, h) > size) 2 else it }; val up = h >= w; val chunk = 16; val gap = size / 32
        for (tile in 0 until tiles) for (j in 0 until 1024 step chunk) {
            val at = j / 1024f; val q = tile + at
            for (i in j..min(1023, j + chunk)) {
                val a = maze[i * 2 + 1]; val b = maze[i * 2]; val along = (tile + b - tiles / 2f) * size; val across = (a - 0.5f) * size
                if (up) p(cx + across, cy + along) else p(cx + along, cy + across)
            }
            val l = m.level(fract(q * 2)); val run = (1 - fract(q * 1.5f - m.t * 0.16f)).pow(4); val c = pong(q * 2.4f - m.t * 0.2f)
            if (run > 0.25f || l > 0.5f) halo(gap * 0.62f, fade(tone(c), 0.20f + 0.35f * run + 0.12f * m.kick))
            // Square ends, so that a corner between two pieces has no notch
            val fat = gap * (0.26f + 0.30f * l + 0.12f * run); val o1 = fat / 2 / gap; val z = n - 2
            xy[0] += (xy[0] - xy[2]) * o1; xy[1] += (xy[1] - xy[3]) * o1; xy[z] += (xy[z] - xy[z - 2]) * o1; xy[z + 1] += (xy[z + 1] - xy[z - 1]) * o1
            line(fat, shade(c, 0.30f + 0.7f * l + 0.65f * run))
        }
    }

    // ---- Penrose: two shapes that cover the plane but never repeat

    /** Pairs of triangles: kind, then the three corners. */
    private val tiles by lazy {
        val phi = (1 + sqrt(5f)) / 2
        class T(val thin: Boolean, val a: FloatArray, val b: FloatArray, val c: FloatArray)
        fun mid(a: FloatArray, b: FloatArray) = floatArrayOf(a[0] + (b[0] - a[0]) / phi, a[1] + (b[1] - a[1]) / phi)
        var all = (0 until 10).map { i ->
            val b = floatArrayOf(cos((2 * i - 1) * TAU / 20), sin((2 * i - 1) * TAU / 20)); val c = floatArrayOf(cos((2 * i + 1) * TAU / 20), sin((2 * i + 1) * TAU / 20))
            if (i % 2 == 0) T(true, floatArrayOf(0f, 0f), c, b) else T(true, floatArrayOf(0f, 0f), b, c)
        }
        repeat(5) {
            all = all.flatMap { t ->
                if (t.thin) { val q = mid(t.a, t.b); listOf(T(true, t.c, q, t.b), T(false, q, t.c, t.a)) }
                else { val q = mid(t.b, t.a); val r = mid(t.b, t.c); listOf(T(false, r, t.c, t.a), T(false, q, r, t.b), T(true, r, q, t.a)) }
            }
        }
        FloatArray(all.size * 7).also { o -> all.forEachIndexed { i, t -> o[i * 7] = if (t.thin) 1f else 0f; t.a.copyInto(o, i * 7 + 1); t.b.copyInto(o, i * 7 + 3); t.c.copyInto(o, i * 7 + 5) } }
    }

    private fun penrose() {
        val r = far * 1.06f * (1.12f + 0.12f * sin(m.t * 0.15f)); val turn = m.t * 0.07f; val c = cos(turn) * r; val z = sin(turn) * r; val o = s * 0.06f
        for (i in tiles.indices step 7) {
            val ax = cx + tiles[i + 1] * c - tiles[i + 2] * z; val ay = cy + tiles[i + 1] * z + tiles[i + 2] * c
            if (ax < -o * 2 || ax > w + o * 2 || ay < -o * 2 || ay > h + o * 2) continue
            val bx = cx + tiles[i + 3] * c - tiles[i + 4] * z; val by = cy + tiles[i + 3] * z + tiles[i + 4] * c; val x = cx + tiles[i + 5] * c - tiles[i + 6] * z; val y = cy + tiles[i + 5] * z + tiles[i + 6] * c
            // The middle of the long side is the middle of the whole tile
            val mx = (bx + x) / 2; val my = (by + y) / 2; val d = hypot(mx - cx, my - cy) / far; val thin = tiles[i] > 0.5f
            val l = m.level(d * 0.9f); val wave = exp(-(d - (1 - m.kick) * 1.1f).let { it * it } * 45) * min(1f, m.kick * 3)
            val q = pong(d * 1.6f - m.t * 0.16f + if (thin) 0.62f else 0f); val light = (if (thin) 0.30f else 0.22f) + 0.7f * l + 0.45f * wave
            val inn = shade(q, light + 0.28f); val rim = shade(q, light * 0.62f); val k = 0.91f
            fun ix(v: Float) = mx + (v - mx) * k
            fun iy(v: Float) = my + (v - my) * k
            tri(mx, my, ix(ax), iy(ay), ix(bx), iy(by), inn, rim, rim); tri(mx, my, ix(ax), iy(ay), ix(x), iy(y), inn, rim, rim)
            rim(ix(ax), iy(ay), ix(bx), iy(by), mx, my, rim); rim(ix(ax), iy(ay), ix(x), iy(y), mx, my, rim)
        }
        paint(); pour()
    }

    // ---- Lissajous: two swings at once, in simple ratios, the way musical notes agree

    private val chords = intArrayOf(3, 2, 5, 4, 4, 3, 7, 5, 5, 3, 7, 4)
    private var chord = 0; private var chordWas = 0; private var chordAt = -1; private var chordMix = 1f

    private fun lissajous() {
        val now = m.beats / 16
        if (now != chordAt) { if (chordAt >= 0) { chordWas = chord; chord = (chord + 1) % (chords.size / 2); chordMix = 0f }; chordAt = now }
        chordMix = min(1f, chordMix + m.dt * 0.7f); val b = chordMix * chordMix * (3 - 2 * chordMix); val steps = 420
        e.add = true
        for (k in 0 until 7) {
            val q = k / 6f; val l = m.level(q * 0.9f); val size = 0.40f + 0.09f * k + 0.05f * l; val d = m.t * 0.45f + k * 0.16f; val d2 = m.t * 0.2f + k * 0.05f
            val rx = min(w / 2 * size, s * 0.75f * size * 1.1f); val ry = min(h / 2 * size, s * 0.85f * size)
            for (i in 0 until steps) {
                val a = i * TAU / steps
                var x = sin(chords[chord * 2] * a + d); var y = sin(chords[chord * 2 + 1] * a + d2)
                if (b < 1) { val x0 = sin(chords[chordWas * 2] * a + d); val y0 = sin(chords[chordWas * 2 + 1] * a + d2); x = x0 + (x - x0) * b; y = y0 + (y - y0) * b }
                p(cx + x * rx, cy + y * ry)
            }
            glowing(s * (0.0018f + 0.0055f * l), tone(q), 0.35f + 0.65f * l, true)
        }
    }

    // ---- Conway: live with two or three neighbours, be born with three

    private var gw = 0; private var gh = 0; private var alive = BooleanArray(0); private var next = BooleanArray(0); private var age = FloatArray(0); private var warm = FloatArray(0)
    private var sinceGen = 0f; private var seenBeat = 0

    private fun scatter(x0: Int, y0: Int, r: Int, chance: Float) {
        for (y in -r..r) for (x in -r..r) if (rnd.nextFloat() < chance) {
            val a = Math.floorMod(x0 + x, gw); val b = Math.floorMod(y0 + y, gh)
            // Mirrored left to right and top to bottom, so what grows stays in balance
            for (i in intArrayOf(b * gw + a, b * gw + gw - 1 - a, (gh - 1 - b) * gw + a, (gh - 1 - b) * gw + gw - 1 - a)) alive[i] = true
        }
    }

    private fun conway() {
        val c = s / 30; val nw = ceil(w / c / 2).toInt() * 2; val nh = ceil(h / c / 2).toInt() * 2
        if (nw != gw || nh != gh) { gw = nw; gh = nh; alive = BooleanArray(gw * gh); next = BooleanArray(gw * gh); age = FloatArray(gw * gh); warm = FloatArray(gw * gh); scatter(gw / 2, gh / 2, 7, 0.4f); scatter(gw / 4, gh / 4, 6, 0.35f) }
        if (m.beats != seenBeat) { seenBeat = m.beats; if (m.beats % 2 == 0) scatter(rnd.nextInt(gw), rnd.nextInt(gh), 2, 0.5f) }
        sinceGen += m.dt * (0.35f + 1.3f * m.loud + 0.8f * m.kick)
        if (sinceGen > 0.085f) {
            sinceGen = 0f; var live = 0
            for (y in 0 until gh) {
                val u = (if (y == 0) gh - 1 else y - 1) * gw; val o = y * gw; val d = (if (y == gh - 1) 0 else y + 1) * gw
                for (x in 0 until gw) {
                    val a = if (x == 0) gw - 1 else x - 1; val b = if (x == gw - 1) 0 else x + 1; var k = 0
                    if (alive[u + a]) k++; if (alive[u + x]) k++; if (alive[u + b]) k++; if (alive[o + a]) k++; if (alive[o + b]) k++; if (alive[d + a]) k++; if (alive[d + x]) k++; if (alive[d + b]) k++
                    val on = k == 3 || (k == 2 && alive[o + x]); next[o + x] = on; if (on) live++
                }
            }
            val t = alive; alive = next; next = t
            for (i in alive.indices) age[i] = if (alive[i]) age[i] + 1 else 0f
            if (live < gw * gh / 8) scatter(rnd.nextInt(gw), rnd.nextInt(gh), 5, 0.42f)
        }
        val ox = cx - gw * c / 2; val oy = cy - gh * c / 2
        for (y in 0 until gh) for (x in 0 until gw) {
            val i = y * gw + x
            warm[i] = if (alive[i]) min(1f, warm[i] + m.dt * 9) else max(0f, warm[i] - m.dt * 1.1f)
            val l = m.level(hypot(x - gw / 2f, y - gh / 2f) / hypot(gw / 2f, gh / 2f) * 0.9f)
            val v = warm[i]; val q = min(1f, age[i] / 14); val x0 = ox + (x + 0.5f) * c; val y0 = oy + (y + 0.5f) * c
            val half: Float; val c0: Int
            if (alive[i]) { half = c * (0.30f + 0.15f * l + 0.02f * m.kick) * v; c0 = shade(1 - q * 0.85f, 0.62f + 0.6f * l) } else { half = c * (0.10f + 0.24f * v); c0 = shade(0.1f, 0.09f + 0.10f * l + 0.42f * v * v) }
            val c1 = if (alive[i]) blend(c0, DARK, 0.34f) else c0
            tri(x0 - half, y0 - half, x0 + half, y0 - half, x0 + half, y0 + half, c0, c0, c1); tri(x0 - half, y0 - half, x0 + half, y0 + half, x0 - half, y0 + half, c0, c1, c0)
        }
        paint()
    }

    // ---- Turing: two substances that spread and react, the way a leopard gets its spots

    private var tw = 0; private var th = 0; private var ua = FloatArray(0); private var va = FloatArray(0); private var ub = FloatArray(0); private var vb = FloatArray(0); private var skin = IntArray(0); private var turingBeat = 0

    private fun spot(x0: Int, y0: Int, r: Int, u: Float, v: Float) {
        for (y in max(1, y0 - r)..min(th - 2, y0 + r)) for (x in max(1, x0 - r)..min(tw - 2, x0 + r)) if ((x - x0) * (x - x0) + (y - y0) * (y - y0) <= r * r) { ua[y * tw + x] = u; va[y * tw + x] = v }
    }
    private fun react(feed: Float, kill: Float) {
        for (y in 1 until th - 1) {
            var i = y * tw + 1
            for (x in 1 until tw - 1) {
                val u = ua[i]; val v = va[i]; val uv = u * v * v
                ub[i] = u + 0.18f * (ua[i - 1] + ua[i + 1] + ua[i - tw] + ua[i + tw] - 4 * u) - uv + feed * (1 - u)
                vb[i] = v + 0.09f * (va[i - 1] + va[i + 1] + va[i - tw] + va[i + tw] - 4 * v) + uv - (feed + kill) * v
                i++
            }
        }
        for (y in 0 until th) { ub[y * tw] = ub[y * tw + 1]; vb[y * tw] = vb[y * tw + 1]; ub[y * tw + tw - 1] = ub[y * tw + tw - 2]; vb[y * tw + tw - 1] = vb[y * tw + tw - 2] }
        for (x in 0 until tw) { ub[x] = ub[tw + x]; vb[x] = vb[tw + x]; val k = (th - 1) * tw + x; ub[k] = ub[k - tw]; vb[k] = vb[k - tw] }
        var t = ua; ua = ub; ub = t; t = va; va = vb; vb = t
    }

    private fun turing() {
        val k = 92 / s; val nw = min(210, (w * k).toInt()); val nh = min(210, (h * k).toInt())
        if (nw != tw || nh != th) {
            tw = nw; th = nh; ua = FloatArray(tw * th) { 1f }; va = FloatArray(tw * th); ub = FloatArray(tw * th); vb = FloatArray(tw * th); skin = IntArray(tw * th)
            repeat(tw * th / 260) { spot(rnd.nextInt(tw), rnd.nextInt(th), 3, 0.4f, 0.3f) }
            repeat(260) { react(0.037f, 0.060f) }
        }
        // Every other beat clears a patch, and the pattern grows back a different way
        if (m.beats != turingBeat) { turingBeat = m.beats; if (m.beats % 2 == 0) { val x = rnd.nextInt(tw); val y = rnd.nextInt(th); spot(x, y, 9, 1f, 0f); spot(x, y, 2, 0.4f, 0.32f) } }
        val drift = 0.5f + 0.5f * sin(m.t * 0.11f)
        repeat((3 + 5 * m.loud).toInt()) { react(0.034f + 0.012f * drift, 0.0595f + 0.002f * drift) }
        fxTuring.grid(va, tw, th, 0.6f); fxTuring.put("go", m.t * 0.2f)
        if (give(fxTuring)) return
        for (y in 0 until th) for (x in 0 until tw) {
            val i = y * tw + x; val v = va[i]; val a = va[if (x > 0) i - 1 else i] - va[if (x < tw - 1) i + 1 else i]; val b = va[if (y > 0) i - tw else i] - va[if (y < th - 1) i + tw else i]
            val lit = (a + b) * 2.6f; val high = ((v - 0.10f) / 0.18f).coerceIn(0f, 1f); val d = hypot(x - tw / 2f, y - th / 2f) / hypot(tw / 2f, th / 2f); val l = m.level(d * 0.9f)
            val q = pong(d * 1.5f - m.t * 0.2f + high * 0.45f); skin[i] = shade(q, (0.10f + high * (0.42f + 0.6f * l) + (if (lit < 0) lit * 0.6f else lit) * high.coerceAtLeast(0.25f)).coerceIn(0.03f, 1.5f))
        }
        e.picture(skin, tw, th)
    }
}

/** The sound wave as a ring that keeps growing, turning and fading, like smoke. Kept as shapes rather than as a picture, so it stays sharp. */
class Trail {
    private val points = 120; private val most = 72; private val size = (points + 1) * 2
    private val rings = Array(most) { FloatArray(size) }; private val ink = IntArray(most); private val light = FloatArray(most)
    private var first = 0; private var count = 0; private var since = 1f
    private val xy = FloatArray(36 * points); private val colours = IntArray(18 * points)

    /** Points are measured from the middle, in shares of the shorter side. */
    fun step(dt: Float, zoom: Float, turn: Float, dx: Float, dy: Float, fade: Float, colour: Int, radius: Float, wave: (Int) -> Float, spin: Float) {
        val c = cos(turn) * zoom; val s = sin(turn) * zoom
        for (k in 0 until count) { val r = rings[(first + k) % most]; light[(first + k) % most] *= fade; for (i in 0 until size step 2) { val x = r[i] - dx; val y = r[i + 1] - dy; r[i] = dx + x * c - y * s; r[i + 1] = dy + x * s + y * c } }
        while (count > 0 && light[first] < 0.02f) { first = (first + 1) % most; count-- }
        since += dt
        if (since > 1 / 36f || count == 0) { since = 0f; if (count == most) { first = (first + 1) % most; count-- }; count++ }
        // The newest ring follows the sound until the next one takes over
        val at = (first + count - 1) % most; val r = rings[at]; ink[at] = colour; light[at] = 1f
        for (i in 0..points) { val a = TAU * i / points + spin; val q = radius * (1 + (wave((i + points - 1) % points) + 2 * wave(i) + wave((i + 1) % points)) / 4); r[i * 2] = cos(a) * q; r[i * 2 + 1] = sin(a) * q }
    }

    fun draw(e: Easel) {
        val u = min(e.w, e.h); val cx = e.w / 2; val cy = e.h / 2; val thin = max(1.2f, u * 0.0022f)
        fun quad(n: Int, ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, dx: Float, dy: Float, c: Int, d: Int): Int {
            if ((ax < 0 && bx < 0 && x < 0 && dx < 0) || (ay < 0 && by < 0 && y < 0 && dy < 0) || (ax > e.w && bx > e.w && x > e.w && dx > e.w) || (ay > e.h && by > e.h && y > e.h && dy > e.h)) return n
            val j = n / 2; colours[j] = c; colours[j + 1] = c; colours[j + 2] = d; colours[j + 3] = c; colours[j + 4] = d; colours[j + 5] = d
            xy[n] = ax; xy[n + 1] = ay; xy[n + 2] = bx; xy[n + 3] = by; xy[n + 4] = x; xy[n + 5] = y; xy[n + 6] = ax; xy[n + 7] = ay; xy[n + 8] = x; xy[n + 9] = y; xy[n + 10] = dx; xy[n + 11] = dy
            return n + 12
        }
        for (k in 0 until count - 1) {
            val ka = (first + k) % most; val kb = (first + k + 1) % most; val a = rings[ka]; val b = rings[kb]
            // A faint veil between two rings, and each ring as a soft line of its own
            val ca = fade(ink[ka], light[ka] * 0.13f); val cb = fade(ink[kb], light[kb] * 0.13f); val c = fade(ink[ka], light[ka] * 0.95f); val none = ink[ka] and 0xFFFFFF; val wide = thin * (0.8f + 1.4f * (1 - light[ka])); var n = 0
            for (i in 0 until points) {
                val x0 = cx + a[i * 2] * u; val y0 = cy + a[i * 2 + 1] * u; val x1 = cx + a[i * 2 + 2] * u; val y1 = cy + a[i * 2 + 3] * u
                n = quad(n, x0, y0, x1, y1, cx + b[i * 2 + 2] * u, cy + b[i * 2 + 3] * u, cx + b[i * 2] * u, cy + b[i * 2 + 1] * u, ca, cb)
                val r0 = hypot(x0 - cx, y0 - cy) + 1e-3f; val r1 = hypot(x1 - cx, y1 - cy) + 1e-3f; val f0 = wide / r0; val f1 = wide / r1; val px = (x0 - cx) * f0; val py = (y0 - cy) * f0; val qx = (x1 - cx) * f1; val qy = (y1 - cy) * f1
                n = quad(n, x0 - px, y0 - py, x1 - qx, y1 - qy, x1, y1, x0, y0, none, c); n = quad(n, x0, y0, x1, y1, x1 + qx, y1 + qy, x0 + px, y0 + py, c, none)
            }
            if (n > 0) e.mesh(xy, n, colours)
        }
    }

    /** The newest ring, for drawing the bright line on top. */
    fun head(e: Easel, out: FloatArray): Int { if (count == 0) return 0; val u = min(e.w, e.h); val r = rings[(first + count - 1) % most]; for (i in 0 until size step 2) { out[i] = e.w / 2 + r[i] * u; out[i + 1] = e.h / 2 + r[i + 1] * u }; return size }
}
