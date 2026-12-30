package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/* The painted scenes. Most of each picture is worked out by a program in Gallery.kt; what has clear outlines is drawn here on top. */

/** Which of the five pictures of the [VizStyle.Symphony] shows: the quiet start, the golden figure, the whirlpool, the burst or the far galaxy. */
fun chapter(energy: Float, build: Float, drop: Float, opening: Float, closing: Float, since: Float): Int =
    if (closing < 0.75f) 4 else if (opening < 0.80f) 0 else if (drop > 0.02f) 3 else if (build > 0.30f) 2 else if (energy < 0.22f) 4 else if (energy < 0.42f) 0 else if (energy > 0.70f && (since / 16f).toInt() % 3 == 2) 3 else if (energy > 0.70f && (since / 16f).toInt() % 3 == 1) 2 else 1

class PaintedStage(private val rnd: Random) : Space() {
    private var clock = 0f; private var go = 0f; private val tempo = Tempo(2f); private var hit = 0f; private var beat = 0; private val made = HashMap<VizStyle, Effect>(); private var drive = 0f
    private val part = floatArrayOf(1f, 0f, 0f, 0f, 0f); private var grow = 0f; private var since = 0f; private var figure = 0f
    private fun pick(i: Int, k: Int) = fract(sin(i * 12.9898f + k * 78.233f) * 437.585f)

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; hit = max(0f, hit - dt * 2.2f); tempo.step(dt, m.soon) { hit = 1f; beat++ }
        go = (go + dt * (0.35f + 1.5f * m.loud + 0.9f * hit * hit)) % 4000f; drive = (drive + dt * (0.4f + 1.6f * m.loud)) % 4000f
        val x = made.getOrPut(style) { Effect(style.name.lowercase()) }
        x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("go", go); x.put("hit", hit); x.put("hat", m.hat)
        when (style) {
            VizStyle.Symphony -> { tell(dt); x.put("part", *part); x.put("grow", grow) }
            VizStyle.Street -> x.put("drive", drive)
            VizStyle.Plates -> x.put("grid1", if (h > w) 3f else 6f, if (h > w) 6f else 3f)
            else -> {}
        }
        if (!give(x)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.4f), DARK)
        when (style) { VizStyle.Symphony -> star(); VizStyle.Golden -> squares(); VizStyle.Bubbles -> beads(); VizStyle.Street -> cars(); VizStyle.Plates -> plates(); VizStyle.Lake -> shooting(dt); else -> {} }
        light = false; pour(); e.add = false
    }

    // ---- The symphony

    private fun tell(dt: Float) {
        since += dt; val now = chapter(m.energy, m.build, m.drop, m.opening, m.closing, since)
        for (i in 0..4) { val aim = if (i == now) 1f else 0f; part[i] += (aim - part[i]) * min(1f, dt * (if (now == 3 && m.drop > 0.5f) 7f else 0.9f)); if (part[i] < 0.004f && aim == 0f) part[i] = 0f }
        val aim = if (now == 3) (if (m.drop > 0f) 1f - m.drop * 0.8f else 0.55f + 0.25f * hit) else if (now == 2) m.build else 0f; grow += (aim - grow) * min(1f, dt * (if (aim > grow) 2.6f else 1.2f))
    }
    /** A figure of golden lines that unfolds from its centre: triangles in triangles, with a light at every corner. */
    private fun star() {
        val on = part[1]; if (on < 0.02f) return; val gold = blend(0xFFFFC65A.toInt(), tone(1f), 0.3f); val open = smooth(on * 1.1f); val turn = clock * 0.05f; e.add = true
        fun at(k: Int, many: Int, r: Float, a: Float): Pair<Float, Float> { val b = -TAU / 4 + a + k * TAU / many; return cx + cos(b) * r to cy + sin(b) * r }
        for (lap in 0 until 7) {
            val l = m.level(lap / 6f); val r = s * (0.40f - 0.052f * lap) * open * (1 + 0.10f * l + 0.03f * hit); val a = turn * (if (lap % 2 == 0) 1 else -1) + (lap % 2) * TAU / 12 + lap * TAU / 24 * (1 - open)
            for (z in 0..1) { n = 0; for (k in 0 until 3) { val (x, y) = at(k * 2 + z, 6, r, a); p(x, y) }; glowing(s * (0.0011f + 0.0030f * l), gold, on * (0.30f + 0.65f * l), true) }
            if (lap % 2 == 0) { n = 0; for (k in 0 until 6) { val (x, y) = at(k, 6, r, a); p(x, y) }; line(s * 0.0016f, fade(gold, on * (0.22f + 0.5f * l)), true) }
            n = 0; for (k in 0 until 90) { val b = k * TAU / 90; p(cx + cos(b) * r * 0.5f, cy + sin(b) * r * 0.5f) }; line(s * 0.0013f, fade(gold, on * (0.14f + 0.45f * l)), true)
            if (lap < 3) for (k in 0 until 6) { val (x, y) = at(k, 6, r, a); n = 0; p(cx, cy); p(x, y); line(s * 0.0014f, fade(gold, on * (0.18f + 0.35f * l))); n = 0; val z = r * 0.17f; for (j in 0 until 30) { val b = j * TAU / 30; p(x + cos(b) * z, y + sin(b) * z) }; line(s * 0.0010f, fade(gold, on * 0.30f), true) }
            light = true; for (k in 0 until 6) { val (x, y) = at(k, 6, r, a); glow(x, y, s * (0.012f + 0.030f * l + 0.012f * hit), blend(gold, -1, 0.35f), on * (0.45f + 0.55f * l)) }; light = false; e.add = true
        }
        light = true; glow(cx, cy, s * (0.16f + 0.06f * hit), gold, on * 0.75f); glow(cx, cy, s * 0.06f, -1, on * 0.9f); light = false
    }

    // ---- The golden rectangle, drawn over the galaxy as on an old chart

    private fun squares() {
        val phi = 1.6180340f; val up = h > w; val ink = blend(0xFFFFE2B0.toInt(), -1, 0.3f); e.add = false
        // The spiral's middle lies where the diagonals cross, and that point sits on the galaxy's heart
        var x = 0f; var y = 0f; var a = 1f; val long = if (up) min(h * 0.40f * phi, w * 0.655f * phi) else min(w * 0.40f / 1.17f * phi, h * 0.655f * phi); val z = long / phi; val fx = 1.1708204f; val fy = 0.7236068f; var way = 0; var px = 0f; var py = 0f; var ww = phi; var hh = 1f
        fun sx(u: Float, v: Float) = if (up) cx - (v - fy) * z else cx + (u - fx) * z
        fun sy(u: Float, v: Float) = if (up) cy + (u - fx) * z else cy + (v - fy) * z
        n = 0; for ((u, v) in listOf(0f to 0f, phi to 0f, phi to 1f, 0f to 1f)) p(sx(u, v), sy(u, v)); line(s * 0.0026f, fade(ink, 0.70f), true)
        var fib = 233
        for (k in 0 until 10) {
            a = min(ww, hh); val l = m.level(1 - k / 9f); val on = 0.45f + 0.55f * l
            // Cut a square from the left, the top, the right and the bottom in turn
            when (way) { 0 -> { x = px; y = py; px += a; ww -= a }; 1 -> { x = px; y = py; py += a; hh -= a }; 2 -> { x = px + ww - a; y = py; ww -= a }; else -> { x = px; y = py + hh - a; hh -= a } }
            n = 0; p(sx(x, y), sy(x, y)); p(sx(x + a, y), sy(x + a, y)); p(sx(x + a, y + a), sy(x + a, y + a)); p(sx(x, y + a), sy(x, y + a)); line(s * 0.0018f, fade(ink, on * 0.80f), true)
            val ox = if (way == 0 || way == 3) x + a else x; val oy = if (way == 0 || way == 1) y + a else y; val from = when (way) { 0 -> PI.toFloat(); 1 -> 1.5f * PI.toFloat(); 2 -> 0f; else -> 0.5f * PI.toFloat() }
            n = 0; for (j in 0..26) { val b = from + j / 26f * PI.toFloat() / 2; p(sx(ox + cos(b) * a, oy + sin(b) * a), sy(ox + cos(b) * a, oy + sin(b) * a)) }; glowing(s * (0.0014f + 0.0032f * l), blend(tone(0.6f), ink, 0.6f), on * 0.85f)
            if (a * z > s * 0.05f) { n = 0; p(sx(x, y), sy(x, y)); p(sx(x + a, y + a), sy(x + a, y + a)); line(s * 0.0009f, fade(ink, on * 0.25f)); for (j in 0..12) { val u = x + a * j / 12; n = 0; p(sx(u, y), sy(u, y)); p(sx(u, y + a * (if (j % 3 == 0) 0.035f else 0.018f)), sy(u, y + a * (if (j % 3 == 0) 0.035f else 0.018f))); line(s * 0.0010f, fade(ink, on * 0.5f)) }; words("$fib", sx(x + a * 0.5f, y + a * 0.12f), sy(x + a * 0.5f, y + a * 0.12f), min(s * 0.040f, a * z * 0.20f), fade(ink, on * 0.95f), true) }
            fib = (fib / phi + 0.5f).toInt(); way = (way + 1) % 4
        }
        words("φ = 1.618…", if (up) cx else cx + long * 0.36f, if (up) cy + long * 0.40f else cy + z * 0.36f, s * 0.034f, fade(ink, 0.80f), true); e.add = false
    }

    // ---- Galaxies on one spiral, and a drift of bubbles

    private fun beads() {
        val gold = blend(0xFFFFC05A.toInt(), tone(1f), 0.35f); val ox = cx + 0.02f * s; val oy = cy; light = true
        fun angle(r: Float) = TAU * ln(r + 0.012f) * 1.02f - go * 0.07f
        for (i in 0 until 46) {
            val r = 0.055f * 1.068f.pow(i + fract(go * 0.05f)); if (r > 1.3f) continue; val a = angle(r) + 0.10f * (pick(i, 2) - 0.5f); val x = ox + cos(a) * r * s; val y = oy + sin(a) * r * s; val l = m.level(fract(i * 0.137f)); val z = s * (0.010f + 0.060f * r) * (0.8f + 0.7f * l); if (x < -z * 3 || y < -z * 3 || x > w + z * 3 || y > h + z * 3) continue
            // Stretched along the arm it belongs to
            val lean = a + 1.35f + 0.5f * (pick(i, 4) - 0.5f); val ca = cos(lean); val sa = sin(lean); val flat = 0.38f + 0.25f * pick(i, 5); glow(x, y, z * 1.9f, blend(gold, tone(0.1f), 0.35f), 0.16f + 0.40f * l); glow(x, y, z * 0.55f, blend(gold, -1, 0.35f), 0.55f + 0.45f * l)
            val many = (10 + 70 * r).toInt(); for (j in 0 until many) { val q = (j + 0.5f) / many; val b = (j % 2) * PI.toFloat() + q * 5.2f - clock * 0.12f; val d = z * (0.25f + 1.45f * q); val u = cos(b) * d; val v = sin(b) * d * flat; glow(x + u * ca - v * sa, y + u * sa + v * ca, z * (0.30f - 0.14f * q), if (q > 0.6f) blend(gold, tone(0.35f), 0.7f) else gold, (0.34f - 0.22f * q) * (0.55f + 0.9f * l)) }
        }
        for (i in 0 until 54) {
            val q = pick(i, 1); val a = 2.25f + 1.25f * (pick(i, 2) - 0.5f) + 0.10f * sin(clock * 0.2f + i); val r = 0.20f + 0.42f * pick(i, 3); val x = ox + cos(a) * r * s * 1.05f; val y = oy + sin(a) * r * s * 1.15f + s * 0.012f * sin(clock * 0.5f + i * 2f); val l = m.level(fract(i * 0.173f)); val z = s * (0.006f + 0.036f * q * q) * (0.85f + 0.55f * l + 0.10f * hit); val warm = pick(i, 6) > 0.45f; val c = if (warm) gold else blend(tone(0.35f), -1, 0.45f)
            if (warm) glow(x, y, z * 1.25f, c, 0.35f + 0.65f * l); n = 0; e.add = true; for (j in 0 until 30) { val b = j * TAU / 30; val k = 1 + 0.03f * sin(b * 3 + clock + i); p(x + cos(b) * z * k, y + sin(b) * z * k) }; line(max(0.8f, s * 0.0014f), fade(blend(c, -1, 0.35f), 0.30f + 0.60f * l), true); light = true; glow(x - z * 0.38f, y - z * 0.42f, z * 0.30f, -1, 0.30f + 0.35f * l)
        }
        light = false
    }

    // ---- Cars on the wet street, going our way

    private class Car(var z: Float, val lane: Float, val kind: Int, val pace: Float)
    private val cars = listOf(Car(0.27f, 0.40f, 1, 0.012f), Car(0.40f, -0.42f, 0, 0.018f), Car(0.62f, 0.38f, 0, -0.010f), Car(0.85f, -0.40f, 2, 0.030f), Car(1.5f, 0.42f, 1, -0.02f), Car(1.15f, -0.42f, 0, 0.03f), Car(2.2f, 0.40f, 0, 0.04f))
    private fun cars() {
        val tall = h / s; val scale = (0.45f + 0.15f * tall) / 0.60f; val ox = cx + (-0.02f + 0.02f * sin(go * 0.07f)) * s; val oy = cy + 0.10f * tall * s; val dt = min(0.05f, m.dt)
        for (c in cars) { c.z += dt * c.pace * (0.4f + 1.4f * m.loud); if (c.z > 2.6f) c.z = 0.20f; if (c.z < 0.20f) c.z = 2.6f }
        for (c in cars.sortedByDescending { it.z }) {
            val k = 0.19f / c.z * scale * s; val x = ox + c.lane * k * 1.05f; val y = oy + 0.45f * k; val wide = k * 0.235f; val high = wide * (if (c.kind == 1) 1.25f else 0.98f); val far1 = (c.z / 3.6f).coerceIn(0f, 0.72f); val mist = blend(0xFF6A3F9A.toInt(), tone(0.6f), 0.35f); 
            fun f(q: Int) = blend(q, mist, far1)
            val red = blend(0xFFFF1838.toInt(), tone(1f), 0.3f); val l = m.level(fract(c.lane * 3 + c.kind * 0.3f + 0.4f)); val dark = f(0xFF0C0812.toInt()); val roof = f(blend(0xFF241A34.toInt(), tone(0.7f), 0.20f))
            light = false; oval(x, y + high * 0.03f, wide * 1.25f, high * 0.10f, 0f, fade(DARK, 0.8f), fade(DARK, 0f))
            // Wheels, body, cabin with its rear window, and a lamp on the roof of a taxi
            for (i in intArrayOf(-1, 1)) q(x + i * wide * 0.92f, y - high * 0.30f, x + i * wide * 0.62f, y - high * 0.30f, x + i * wide * 0.62f, y + high * 0.04f, x + i * wide * 0.92f, y + high * 0.04f, dark, dark)
            q(x - wide * 0.96f, y - high * 0.66f, x + wide * 0.96f, y - high * 0.66f, x + wide * 1.02f, y - high * 0.16f, x - wide * 1.02f, y - high * 0.16f, f(blend(0xFF1C1426.toInt(), tone(0.8f), 0.16f)), dark); q(x - wide * 0.66f, y - high * 1.10f, x + wide * 0.66f, y - high * 1.10f, x + wide * 0.90f, y - high * 0.64f, x - wide * 0.90f, y - high * 0.64f, roof, dark); q(x - wide * 0.58f, y - high * 1.03f, x + wide * 0.58f, y - high * 1.03f, x + wide * 0.74f, y - high * 0.70f, x - wide * 0.74f, y - high * 0.70f, f(blend(0xFF3A4478.toInt(), tone(0.4f), 0.3f)), f(0xFF100C1C.toInt())); bar(x - wide * 0.66f, y - high * 1.11f, x + wide * 0.66f, y - high * 1.11f, high * 0.035f, f(blend(roof, -1, 0.35f))); q(x - wide * 0.24f, y - high * 0.40f, x + wide * 0.24f, y - high * 0.40f, x + wide * 0.24f, y - high * 0.28f, x - wide * 0.24f, y - high * 0.28f, f(0xFFE8E0D0.toInt()), f(0xFFB8A8A8.toInt()))
            if (c.kind == 0) { q(x - wide * 0.20f, y - high * 1.24f, x + wide * 0.20f, y - high * 1.24f, x + wide * 0.26f, y - high * 1.11f, x - wide * 0.26f, y - high * 1.11f, -1, f(0xFFFFE0A0.toInt())); light = true; glow(x, y - high * 1.18f, wide * 0.55f, 0xFFFFE8C0.toInt(), 0.45f); light = false }
            // Tail lights glow with the bass, and lie as long streaks on the road
            for (i in intArrayOf(-1, 1)) { val tx1 = x + i * wide * 0.74f; val ty1 = y - high * 0.52f; q(tx1 - wide * 0.20f, ty1 - high * 0.06f, tx1 + wide * 0.20f, ty1 - high * 0.06f, tx1 + wide * 0.18f, ty1 + high * 0.05f, tx1 - wide * 0.18f, ty1 + high * 0.05f, blend(red, -1, 0.45f), red) }
            bar(x - wide * 0.55f, y - high * 0.52f, x + wide * 0.55f, y - high * 0.52f, high * 0.02f, fade(red, 0.8f)); light = true
            for (i in intArrayOf(-1, 1)) { val tx1 = x + i * wide * 0.74f; val ty1 = y - high * 0.52f; val on = 0.45f + 0.55f * max(l, m.kick); glow(tx1, ty1, wide * (0.55f + 0.45f * m.kick), red, on); streak(tx1 - wide * 1.0f, ty1, tx1 + wide * 1.0f, ty1, wide * 0.018f, red, 0.5f * on); for (j in 0 until 7) { val q = j / 7f; val yy = y + high * (0.10f + 1.35f * q); glow(tx1 + wide * 0.10f * sin(j * 2.4f + clock * 2.2f + i), yy, wide * (0.30f + 0.12f * sin(j * 1.7f + clock)), red, on * 0.50f * (1 - q)) } }
            light = false
        }
    }

    // ---- Names of the plates

    private val tones1 = intArrayOf(62, 98, 147, 208, 277, 370, 494, 622, 831, 1097, 1453, 1949, 2355, 3136, 4115, 5167, 6174, 7902)
    private fun plates() { val a = if (h > w) 3 else 6; val b = if (h > w) 6 else 3; for (i in 0 until 18) { val l = m.level(i / 17f); val x = (i % a + 0.5f) * w / a; val cw = w / a; val ch = h / b; val side = min(cw, ch * 0.90f) * 0.94f; val y = (i / a + 0.5f) * ch - ch * 0.030f + side / 2; words("${tones1[i]} Hz", x, y + side * 0.075f, side * 0.115f * (1 + 0.18f * l), fade(blend(0xFFF0D030.toInt(), -1, 0.35f * l), 0.60f + 0.40f * l)) } }

    // ---- Falling stars over the lake, one for a strong snare

    private val falls = ArrayList<FloatArray>()
    private fun shooting(dt: Float) {
        if (m.snap > 0.8f && falls.size < 4 && falls.none { it[4] < 0.25f }) { val x = w * (0.15f + 0.7f * rnd.nextFloat()); val y = h * (0.06f + 0.28f * rnd.nextFloat()); val a = 0.45f + 0.35f * rnd.nextFloat(); falls += floatArrayOf(x, y, cos(a) * (if (rnd.nextBoolean()) 1 else -1), sin(a), 0f) }
        light = true; for (f in falls) { f[4] += dt * 1.25f; val q = f[4]; val d = s * 0.75f * q; val x = f[0] + f[2] * d; val y = f[1] + f[3] * d; streak(x, y, x - f[2] * s * 0.22f, y - f[3] * s * 0.22f, s * 0.0030f, 0xFFDDE8FF.toInt(), sin(min(1f, q) * PI.toFloat()) * 0.95f); glow(x, y, s * 0.014f, -1, sin(min(1f, q) * PI.toFloat())) }; falls.removeAll { it[4] > 1f }; light = false
    }
}
