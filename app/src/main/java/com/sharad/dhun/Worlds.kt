package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* Places to look into: a cloud of young stars, two galaxies, the sea at night, a wet window, a field at sunset, and Indra's city. The skies are programs in Effects.kt. */

class WorldStage(private val rnd: Random) : Space() {
    private var clock = 0f; private val tempo = Tempo(3f); private var hit = 0f; private var beat = 0; private var fresh = false; private var bolt = 0f; private var gone = 3f
    private val made = HashMap<VizStyle, Effect>()
    private fun pick(i: Int, k: Int) = fract(sin(i * 12.9898f + k * 78.233f) * 437.585f)
    private fun sky(style: VizStyle, more: (Effect) -> Unit): Boolean {
        light = false; pour(); n = 0; val x = made.getOrPut(style) { Effect(style.name.lowercase()) }
        x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); more(x); return give(x)
    }

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; hit = max(0f, hit - dt * 2.0f); fresh = false; tempo.step(dt, m.soon) { hit = 1f; beat++; fresh = true }
        when (style) {
            VizStyle.Nebula -> { gone += dt * (0.22f + 0.75f * m.loud + 0.55f * hit * hit); sky(style) { it.put("go", gone % 4000f); it.put("flare", hit) } }
            VizStyle.Rainy -> { bolt = if (m.snap > 0.85f && bolt < 0.1f && beat % 4 == 0) 1f else max(0f, bolt - dt * 3.5f); val f = bolt * (0.65f + 0.35f * sin(clock * 70f)); sky(style) { it.put("beats", (beat % 64).toFloat()); it.put("bolt", f) } }
            VizStyle.Ocean -> ocean(dt); VizStyle.Samurai -> field(dt); VizStyle.Indraloka -> city(dt); else -> galaxies(dt)
        }
        light = false; pour(); e.add = false
    }

    // ---- Jellyfish

    private class Jelly(val z: Float, var x: Float, var y: Float, val turn: Float, val part: Float) { var push = 0f; var squeeze = 0f; var age = 0f; val past = FloatArray(2 * 40); var have = 0 }
    private val jellies = ArrayList<Jelly>(); private val fish = Array(70) { floatArrayOf(0f, 0f) }
    private fun ocean(dt: Float) {
        if (!sky(VizStyle.Ocean) {}) { q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, 0xFF1B7C96.toInt(), 0.55f), DARK); pour() }
        val wide = w / s; val tall = h / s
        if (jellies.isEmpty()) for (i in 0 until 8) { val z = 0.38f + 0.62f * (i / 7f); jellies += Jelly(z, 0.12f + (wide - 0.24f) * fract(i * 0.618f + 0.30f), 0.15f + (tall - 0.3f) * fract(i * 0.377f + 0.25f), i * 1.7f, i / 7.5f) }
        // A shoal wheels past in the distance and flickers with the hi-hats
        light = false; for (i in fish.indices) { val a = clock * 0.28f + i * 0.021f + 0.10f * sin(i * 2.4f); val x = cx + cos(a) * w * 0.62f + s * 0.09f * sin(i * 7.3f + clock); val y = h * 0.42f + sin(a * 2) * h * 0.10f + s * 0.07f * sin(i * 3.1f + clock * 0.7f); val dx = -sin(a); val dy = cos(a * 2) * 0.35f; val r = s * (0.010f + 0.004f * pick(i, 1)); val flash = max(0f, sin(a * 9 + i)).pow(6f) * (0.4f + m.hat); val c = blend(0xFF0C2B3C.toInt(), blend(tone(0.8f), -1, 0.5f), 0.15f + 0.7f * flash); q(x + dx * r, y + dy * r, x - dy * r * 0.32f, y + dx * r * 0.32f, x - dx * r, y - dy * r, x + dy * r * 0.32f, y - dx * r * 0.32f, c, c); val b = r * 0.45f * sin(clock * 11 + i); q(x - dx * r * 0.8f, y - dy * r * 0.8f, x - dx * r * 0.8f, y - dy * r * 0.8f, x - dx * r * 1.6f - dy * b, y - dy * r * 1.6f + dx * b - r * 0.25f, x - dx * r * 1.6f - dy * b, y - dy * r * 1.6f + dx * b + r * 0.25f, c, c) }
        for (j in jellies) {
            // Each beat draws the bell together and drives it up; in between it opens and sinks
            j.age += dt; if (fresh && (beat + (j.turn * 3).toInt()) % (if (j.z > 0.7f) 1 else 2) == 0) j.push = 1f; j.push = max(0f, j.push - dt * 1.5f); j.squeeze += (j.push - j.squeeze) * min(1f, dt * 9f)
            j.y -= dt * (0.020f + 0.13f * j.push * j.push) * j.z; j.x += dt * 0.022f * sin(clock * 0.3f + j.turn) * j.z; if (j.y < -0.45f) { j.y = tall + 0.40f; j.x = 0.10f + (wide - 0.2f) * rnd.nextFloat(); j.have = 0 }
            jelly(j)
        }
    }
    private fun jelly(j: Jelly) {
        val x = j.x * s; val y = j.y * s; val big = s * 0.155f * j.z; val sq = j.squeeze; val l = m.level(j.part); val c = tone(pong(j.part * 1.7f)); val pale = blend(c, -1, 0.45f); val lean = 0.16f * sin(clock * 0.4f + j.turn); val ca = cos(lean); val sa = sin(lean); val on = 0.30f + 0.70f * j.z
        val rimR = big * (1.0f - 0.34f * sq); val high = big * (0.80f + 0.26f * sq)
        fun gx(a: Float, b: Float) = x + a * ca - b * sa
        fun gy(a: Float, b: Float) = y + a * sa + b * ca
        light = true; glow(x, y - high * 0.2f, big * 2.4f, c, (0.12f + 0.20f * l + 0.16f * sq) * on)
        // Long threads that follow with a wave running down them
        val many = 13; for (k in 0 until many) { val u = (k / (many - 1f) * 2 - 1); val long = big * (3.0f + 1.6f * pick(k, 3)); val steps = 22; for (i in 0..steps) { val t = i / steps.toFloat(); val wave = big * 0.24f * t * sin(clock * 2.1f - t * 6.5f + k * 0.8f + j.turn) + big * 0.35f * t * t * sin(clock * 0.5f + j.turn); val a = u * rimR * 0.93f * (1 - 0.35f * t) + wave; tx[i] = gx(a, long * t * (1 - 0.16f * sq)); ty[i] = gy(a, long * t * (1 - 0.16f * sq)); tc[i] = fade(blend(c, -1, 0.20f), (1 - t) * (0.35f + 0.4f * l) * on) }; thread(steps + 1, max(0.8f, big * 0.012f)) }
        // Frilled arms in the middle
        for (k in 0 until 4) { val u = (k - 1.5f) * 0.24f; val long = big * (1.9f + 0.3f * pick(k, 5)); val steps = 20; var ox = 0f; var oy = 0f; var or = 0f; for (i in 0..steps) { val t = i / steps.toFloat(); val a = u * rimR + big * 0.20f * t * sin(clock * 1.7f - t * 5f + k * 1.6f + j.turn); val b = long * t; val r = big * (0.10f * (1 - t) + 0.02f) * (1 + 0.45f * sin(i * 2.1f + clock * 3f + k)); val px = gx(a, b); val py = gy(a, b); if (i > 0) { val z = fade(pale, 0.26f * (1 - t) * on); q(ox, oy, px, py, px + r * ca, py + r * sa, ox + or * ca, oy + or * sa, z, fade(c, 0.04f * on)); q(ox, oy, px, py, px - r * ca, py - r * sa, ox - or * ca, oy - or * sa, z, fade(c, 0.04f * on)) }; ox = px; oy = py; or = r } }
        // The bell: clear in the middle, bright towards its rim, with ribs of light
        val rows = 12; val cols = 26
        fun bx(t: Float, a: Float) = sin(a) * rimR * sin(t * 1.68f).pow(0.82f)
        fun by(t: Float, a: Float) = -high * cos(t * 1.57f) + big * 0.055f * t * cos(a * 12) * (if (t > 0.9f) 1f else 0f) + cos(a) * rimR * 0.13f * t
        for (side in 0..1) for (r in 0 until rows) for (k in 0 until cols / 2) { val a0 = -PI.toFloat() / 2 + (k * TAU / cols) + side * PI.toFloat(); val a1 = a0 + TAU / cols; val t0 = r / rows.toFloat(); val t1 = (r + 1f) / rows; val edge = abs(sin((a0 + a1) / 2)).pow(3f); val v0 = (0.05f + 0.20f * t0 * t0 + 0.30f * edge) * on * (0.65f + 0.7f * l + 0.5f * sq) * (if (side == 0) 1f else 0.6f); val v1 = (0.05f + 0.20f * t1 * t1 + 0.30f * edge) * on * (0.65f + 0.7f * l + 0.5f * sq) * (if (side == 0) 1f else 0.6f)
            q(gx(bx(t0, a0), by(t0, a0)), gy(bx(t0, a0), by(t0, a0)), gx(bx(t0, a1), by(t0, a1)), gy(bx(t0, a1), by(t0, a1)), gx(bx(t1, a1), by(t1, a1)), gy(bx(t1, a1), by(t1, a1)), gx(bx(t1, a0), by(t1, a0)), gy(bx(t1, a0), by(t1, a0)), fade(blend(c, -1, 0.25f + 0.3f * edge), v0), fade(blend(c, -1, 0.15f + 0.3f * edge), v1)) }
        for (k in 0 until 9) { val a = -1.35f + k * 0.3375f; for (i in 0..12) { val t = i / 12f; tx[i] = gx(bx(t, a), by(t, a)); ty[i] = gy(bx(t, a), by(t, a)); tc[i] = fade(pale, (0.10f + 0.45f * t) * on * (0.5f + 0.7f * l)) }; thread(13, max(0.8f, big * 0.013f)) }
        for (i in 0..36) { val a = -PI.toFloat() / 2 + PI.toFloat() * i / 36; glow(gx(bx(1f, a), by(1f, a)), gy(bx(1f, a), by(1f, a)), big * (0.050f + 0.05f * sq), pale, (0.35f + 0.5f * l) * on) }
        for (k in 0 until 4) { val a = (k - 1.5f) * 0.27f; glow(gx(a * rimR, -high * 0.48f), gy(a * rimR, -high * 0.48f), big * (0.17f + 0.08f * hit), blend(tone(pong(j.part * 1.7f + 0.5f)), -1, 0.3f), (0.35f + 0.5f * l) * on) }
        light = false
    }

    // ---- The field at sunset

    private class Leaf(var x: Float, var y: Float, val z: Float, val turn: Float, val c: Float)
    private val leaves = ArrayList<Leaf>(); private val gusts = ArrayList<FloatArray>(); private var slash = 9f; private var drawn = 0f; private val cuts = ArrayList<FloatArray>()
    private fun wind(x: Float): Float { var v = 0.10f + 0.16f * m.mid + 0.10f * sin(clock * 0.9f + x / s * 3f) + 0.05f * sin(clock * 2.3f - x / s * 9f); for (g in gusts) { val d = (x / s - g[0]) * 3.2f; v += g[1] * exp(-d * d) }; return v }
    private fun field(dt: Float) {
        val up = h > w; val ground = h * (if (up) 0.70f else 0.74f); val sx = w * (if (up) 0.60f else 0.60f); val sy = ground - s * (if (up) 0.56f else 0.42f); val sr = s * (if (up) 0.235f else 0.19f)
        if (!sky(VizStyle.Samurai) { it.put("sun", sx, sy, sr); it.put("ground", ground) }) { q(0f, 0f, w, 0f, w, ground, 0f, ground, blend(DARK, tone(0.1f), 0.25f), blend(tone(0.7f), 0xFFFF9E57.toInt(), 0.5f)); oval(sx, sy, sr, sr, 0f, 0xFFFFE3B0.toInt(), 0xFFFF8A4A.toInt(), 0f); q(0f, ground * 0.93f, w, ground * 0.93f, w, h, 0f, h, blend(DARK, tone(0.3f), 0.3f), DARK); pour() }
        if (fresh) { gusts += floatArrayOf(-0.35f, 0.35f + 0.55f * m.bass); if (beat % 16 == 8) slash = 0f }; for (g in gusts) { g[0] += dt * 2.3f; g[1] *= 1 - dt * 0.35f }; gusts.removeAll { it[0] > w / s + 0.6f }; slash += dt
        val far = blend(blend(DARK, tone(0.35f), 0.30f), 0xFFB8604A.toInt(), 0.18f); val dark = blend(DARK, 0xFF120C12.toInt(), 0.6f)
        // The sun's rays are the sound: low notes along the ground, high ones straight up
        light = true; for (i in 0 until 64) { val u = (i + 0.5f) / 64; val a = PI.toFloat() * (1 + u); val l = m.level(1 - abs(u * 2 - 1)); val r0 = sr * 1.10f; val r1 = r0 + s * 0.85f * l * l + s * 0.02f; streak(sx + cos(a) * r1, sy + sin(a) * r1 * (if (sin(a) > -0.12f) 0.6f else 1f), sx + cos(a) * r0, sy + sin(a) * r0, s * 0.0065f, blend(tone(pong(i / 32f)), 0xFFFFD08A.toInt(), 0.40f), 0.06f + 0.62f * l) }
        // Birds, a gate and a pagoda, all against the light
        light = false; for (i in 0 until 9) { val x = fract(i * 0.031f + clock * 0.012f + (if (i > 5) 0.4f else 0f)) * w * 1.2f - w * 0.1f; val y = sy - sr * 0.6f + s * 0.05f * sin(i * 1.7f) + abs(i - 3) * s * 0.018f; val f = sin(clock * 6 + i) * 0.6f; val r = s * 0.014f; bar(x - r, y - r * f, x, y, s * 0.0026f, dark); bar(x, y, x + r, y - r * f, s * 0.0026f, dark) }
        pagoda(w * (if (up) 0.12f else 0.16f), ground - s * 0.045f, s * 0.115f, blend(far, dark, 0.45f)); gate(w * (if (up) 0.885f else 0.86f), ground + s * 0.015f, s * 0.115f, blend(0xFF7A2A22.toInt(), dark, 0.5f))
        // Grass in seven rows. The swordsman stands behind the fifth.
        val rows = 7; val rim1 = blend(tone(0.75f), 0xFFFFC27A.toInt(), 0.55f)
        for (r in 0 until rows) {
            if (r == 4) swordsman(w * (if (up) 0.33f else 0.36f), ground + (h - ground) * 0.50f, s * (if (up) 0.47f else 0.42f), dt, rim1)
            val z = r / (rows - 1f); val base = ground + (h - ground) * (0.02f + 1.06f * z.pow(1.25f)); val tall = s * (0.045f + 0.20f * z); val gap = s * (0.0050f + 0.0125f * z); val many = min(430, (w / gap).toInt() + 6); val low = blend(blend(far, dark, 0.35f + 0.6f * z), 0xFF3A2A14.toInt(), 0.20f); val top = blend(blend(rim1, tone(0.6f), 0.25f), dark, 0.20f + 0.62f * z)
            q(0f, base - tall * 0.42f, w, base - tall * 0.42f, w, h + tall, 0f, h + tall, fade(low, 0f), low); q(0f, base - tall * 0.15f, w, base - tall * 0.15f, w, h + 2, 0f, h + 2, low, blend(low, dark, 0.7f))
            for (i in 0 until many) { val x = (i - 2 + pick(i, r)) * gap * (w / ((many - 5) * gap)); val v = wind(x) * (1.0f + 0.35f * pick(i, r + 20)); val l = m.level((x / w).coerceIn(0f, 1f)); val t = tall * (0.45f + 0.50f * pick(i, r + 40) + 0.75f * l); val b = base + tall * 0.12f * pick(i, r + 60); val lean = v * 1.15f + (pick(i, r + 80) - 0.45f) * 0.30f; val x1 = x + t * 0.42f * lean; val y1 = b - t * 0.52f; val x2 = x + t * lean * 1.25f; val y2 = b - t * (1.0f - 0.38f * min(1f, lean * lean)); val r0 = gap * 0.42f; val lit = blend(top, rim1, min(0.9f, 0.55f * max(0f, v - 0.25f) + 0.30f * pick(i, r + 100) * (1 - z) + 0.75f * l * l)); q(x - r0, b, x + r0, b, x1 + r0 * 0.75f, y1, x1 - r0 * 0.75f, y1, low, blend(low, lit, 0.45f)); q(x1 - r0 * 0.75f, y1, x1 + r0 * 0.75f, y1, x2, y2, x2, y2, blend(low, lit, 0.45f), blend(lit, tone(x / w), 0.55f * l))
                if (r > 1 && pick(i, r + 120) > 0.86f) for (k in 0..3) { val u = 1 - k * 0.09f; oval(mixed(x1, x2, u), mixed(y1, y2, u), gap * 0.42f, gap * 0.62f, lean * 0.8f, lit, blend(lit, low, 0.4f), 0f) } }
            pour()
        }
        // Leaves ride on the wind
        while (leaves.size < 46) leaves += Leaf(rnd.nextFloat() * w, rnd.nextFloat() * h, 0.4f + 0.6f * rnd.nextFloat(), rnd.nextFloat() * TAU, rnd.nextFloat())
        for (l in leaves) { val v = wind(l.x); l.x += dt * s * (0.10f + 0.85f * v) * l.z; l.y += dt * s * (0.055f + 0.05f * sin(clock * 1.7f + l.turn * 3) - 0.09f * v) * l.z; if (l.x > w + 20) { l.x = -10f; l.y = rnd.nextFloat() * h * 0.85f }; if (l.y > h + 10) l.y = -10f; if (l.y < -20) l.y = h * 0.6f; maple(l.x, l.y, s * 0.017f * l.z, l.turn + clock * (0.9f + l.c), abs(cos(clock * 1.9f + l.turn)), blend(blend(0xFFE2472B.toInt(), 0xFFFFA63A.toInt(), l.c), tone(l.c), 0.25f)) }
        for (c in cuts) { c[0] += c[2] * dt; c[1] += c[3] * dt; c[3] += dt * s * 0.9f; c[4] += dt; val a = c[5] + c[4] * 9; bar(c[0] - cos(a) * s * 0.015f, c[1] - sin(a) * s * 0.015f, c[0] + cos(a) * s * 0.015f, c[1] + sin(a) * s * 0.015f, s * 0.003f, fade(rim1, 1 - c[4])) }; cuts.removeAll { it[4] > 1f }
        light = true; for (i in 0 until 40) { val x = fract(i * 0.618f + clock * 0.02f * (1 + pick(i, 1))) * w; val y = ground - s * 0.05f + (h - ground) * pick(i, 2) + s * 0.02f * sin(clock + i); glow(x, y, s * 0.010f, rim1, 0.25f + 0.65f * m.level(pick(i, 3))) }; light = false
    }
    private fun maple(x: Float, y: Float, r: Float, a: Float, flat: Float, c: Int) { val ca = cos(a); val sa = sin(a); for (k in 0 until 5) { val b = (k - 2) * 0.62f; val long = r * (1f - 0.13f * abs(k - 2)); val ux = sin(b); val uy = -cos(b) * (0.35f + 0.65f * flat); val sx = cos(b) * 0.24f; val sy = sin(b) * 0.24f
    fun px(u: Float, v: Float) = x + (u * ca - v * sa)
    fun py(u: Float, v: Float) = y + (u * sa + v * ca)
    q(px(-sx * r, -sy * r), py(-sx * r, -sy * r), px(sx * r, sy * r), py(sx * r, sy * r), px(ux * long, uy * long), py(ux * long, uy * long), px(ux * long, uy * long), py(ux * long, uy * long), blend(c, DARK, 0.25f), c) } }
    private fun pagoda(x: Float, y: Float, z: Float, c: Int) { for (k in 0 until 5) { val b = y - z * 0.40f * k; val r = z * (0.62f - 0.085f * k); q(x - r * 0.52f, b - z * 0.40f, x + r * 0.52f, b - z * 0.40f, x + r * 0.55f, b, x - r * 0.55f, b, c, c); q(x - r * 0.40f, b - z * 0.52f, x + r * 0.40f, b - z * 0.52f, x + r, b - z * 0.30f, x - r, b - z * 0.30f, c, c); for (i in intArrayOf(-1, 1)) q(x + i * r * 0.8f, b - z * 0.345f, x + i * r, b - z * 0.30f, x + i * r * 1.13f, b - z * 0.37f, x + i * r * 1.13f, b - z * 0.37f, c, c) }; bar(x, y - z * 2.05f, x, y - z * 2.62f, z * 0.035f, c); for (k in 0..3) bar(x - z * 0.05f, y - z * (2.2f + k * 0.08f), x + z * 0.05f, y - z * (2.2f + k * 0.08f), z * 0.02f, c); light = true; for (k in 0 until 5) glow(x, y - z * (0.40f * k + 0.18f), z * 0.18f, 0xFFFFB35A.toInt(), 0.25f + 0.55f * m.level(k / 5f)); light = false }
    private fun gate(x: Float, y: Float, z: Float, c: Int) { for (i in intArrayOf(-1, 1)) bar(x + i * z * 0.62f, y, x + i * z * 0.54f, y - z * 1.55f, z * 0.13f, c); bar(x - z * 0.80f, y - z * 1.18f, x + z * 0.80f, y - z * 1.18f, z * 0.10f, c); q(x - z * 1.08f, y - z * 1.70f, x + z * 1.08f, y - z * 1.70f, x + z * 0.95f, y - z * 1.50f, x - z * 0.95f, y - z * 1.50f, blend(c, DARK, 0.3f), c); q(x - z * 1.08f, y - z * 1.70f, x, y - z * 1.63f, x, y - z * 1.55f, x - z * 1.0f, y - z * 1.60f, c, c); bar(x, y - z * 1.50f, x, y - z * 1.18f, z * 0.10f, c) }

    /** Seen from behind and a little from the side, with a wide straw hat and a cloak in the wind. [z] is his height. */
    private fun swordsman(x: Float, y: Float, z: Float, dt: Float, rim1: Int) {
        val dark = 0xFF100C14.toInt(); val soft = blend(dark, tone(0.3f), 0.16f); val v = wind(x); val breath = 0.006f * sin(clock * 1.6f)
        // The cut: up in a flash on its beat, held, and slowly lowered again
        val swing = if (slash < 0.13f) smooth(slash / 0.13f) else 1 - smooth((slash - 1.3f) / 1.2f); drawn += (swing - drawn) * min(1f, dt * 40f); if (slash == dt || (slash > 0f && slash - dt <= 0f)) repeat(26) { cuts += floatArrayOf(x + s * (0.05f + 0.30f * rnd.nextFloat()), y - z * 0.18f, s * (0.1f + 0.5f * rnd.nextFloat()), -s * (0.2f + 0.45f * rnd.nextFloat()), 0f, rnd.nextFloat() * 6) }
        fun px(a: Float) = x + a * z
        fun py(b: Float) = y - b * z
        // Legs in wide trousers, one foot ahead
        q(px(-0.075f), py(0.50f), px(0.015f), py(0.50f), px(-0.02f), py(0f), px(-0.155f), py(0f), soft, dark); q(px(-0.01f), py(0.50f), px(0.085f), py(0.50f), px(0.165f + 0.02f * v), py(0f), px(0.045f), py(0f), soft, dark)
        // Coat, belt and shoulders
        q(px(-0.105f), py(0.80f + breath), px(0.105f), py(0.80f + breath), px(0.095f), py(0.47f), px(-0.095f), py(0.47f), soft, dark); q(px(-0.10f), py(0.50f), px(0.10f), py(0.50f), px(0.135f + 0.05f * v), py(0.26f), px(-0.12f + 0.03f * v), py(0.27f), dark, dark); bar(px(-0.10f), py(0.52f), px(0.10f), py(0.515f), z * 0.035f, blend(0xFF8A2A22.toInt(), dark, 0.25f)); oval(px(-0.075f), py(0.795f + breath), z * 0.060f, z * 0.045f, -0.2f, soft, dark); oval(px(0.075f), py(0.795f + breath), z * 0.060f, z * 0.045f, 0.2f, soft, dark)
        // The left arm rests on the scabbard, which sticks out behind
        limb(px(-0.105f), py(0.775f), px(-0.155f), py(0.63f), px(-0.095f), py(0.53f), z * 0.042f, z * 0.028f, soft, dark); bar(px(-0.05f), py(0.545f), px(-0.36f), py(0.40f), z * 0.020f, dark); bar(px(-0.05f), py(0.548f), px(-0.36f), py(0.403f), z * 0.004f, rim1)
        // The right arm and the sword
        val a = mixed(-1.05f, 0.95f, drawn); val ex = px(mixed(0.150f, 0.200f, drawn)); val ey = py(mixed(0.62f, 0.80f, drawn)); val hx = px(mixed(0.170f, 0.330f, drawn)); val hy = py(mixed(0.475f, 0.90f, drawn)); limb(px(0.105f), py(0.775f), ex, ey, hx, hy, z * 0.042f, z * 0.027f, soft, dark)
        val ca = cos(a); val sa = -sin(a); val gx = hx + ca * z * 0.05f; val gy = hy + sa * z * 0.05f; bar(hx - ca * z * 0.06f, hy - sa * z * 0.06f, gx, gy, z * 0.022f, dark); bar(gx + sa * z * 0.025f, gy - ca * z * 0.025f, gx - sa * z * 0.025f, gy + ca * z * 0.025f, z * 0.012f, blend(rim1, dark, 0.3f)); var ox = gx; var oy = gy; for (i in 1..8) { val t = i / 8f; val c = 0.05f * t * t; val qx = gx + ca * z * 0.50f * t + sa * z * c; val qy = gy + sa * z * 0.50f * t - ca * z * c; val r = z * 0.0085f * (1 - 0.6f * t * t); bar(ox, oy, qx, qy, r * 2, 0xFFD9DEEA.toInt()); bar(ox + r, oy + r, qx + r, qy + r, r, blend(rim1, -1, 0.3f)); ox = qx; oy = qy }
        if (slash < 0.45f) { pour(); light = true; val on = 1 - slash / 0.45f; for (i in 0 until 22) { val t0 = i / 22f; val t1 = (i + 1) / 22f; val b0 = mixed(-1.3f, 1.15f, t0); val b1 = mixed(-1.3f, 1.15f, t1); val r0 = z * 0.42f; val r1 = z * 0.80f; val mx = px(0.17f); val my = py(0.62f); val show = on * smooth(t0) * (if (t0 < slash / 0.13f) 1f else 0f); q(mx + cos(b0) * r1, my - sin(b0) * r1, mx + cos(b1) * r1, my - sin(b1) * r1, mx + cos(b1) * r0, my - sin(b1) * r0, mx + cos(b0) * r0, my - sin(b0) * r0, fade(blend(rim1, -1, 0.6f), 0.85f * show), fade(rim1, 0f)) }; light = false }
        // The cloak: a sheet pinned at the shoulders whose waves run outwards
        val cols = 14; val rows = 9; fun sheet(c: Int, r: Int, o: FloatArray) { val t = c / (cols - 1f); val d = r / (rows - 1f); val lift = min(1.1f, v * 1.15f); val len = 0.62f * d; val open = (t - 0.5f) * (0.20f + 0.17f * d); val fly = lift * d * (0.30f + 0.38f * d) + 0.030f * d * sin(clock * 5.5f - d * 5f + t * 4f) * (0.5f + 2f * lift); o[0] = px(-0.01f + open + fly); o[1] = py(0.815f + breath - len * (1 - 0.42f * lift * d) + 0.020f * d * sin(clock * 4.6f + t * 7f - d * 3f)) }
        val o0 = FloatArray(2); val o1 = FloatArray(2); val o2 = FloatArray(2); val o3 = FloatArray(2); val red = blend(blend(0xFF6E1A1C.toInt(), tone(0.55f), 0.22f), dark, 0.38f)
        for (r in 0 until rows - 1) for (c in 0 until cols - 1) { sheet(c, r, o0); sheet(c + 1, r, o1); sheet(c + 1, r + 1, o2); sheet(c, r + 1, o3); val fold = 0.5f + 0.5f * sin(c * 1.5f + r * 0.25f + clock * 1.4f); val c0 = blend(red, dark, 0.60f * fold); q(o0[0], o0[1], o1[0], o1[1], o2[0], o2[1], o3[0], o3[1], blend(c0, rim1, 0.06f), blend(c0, rim1, if (c == cols - 2) 0.35f else 0.03f)) }
        // Head and hat, edged by the sun
        oval(px(0.0f), py(0.885f + breath), z * 0.043f, z * 0.052f, 0f, soft, dark); q(px(-0.030f), py(0.86f), px(0.030f), py(0.86f), px(0.045f), py(0.80f), px(-0.045f), py(0.80f), dark, dark); val hy1 = py(0.915f + breath); val hr = z * 0.155f; q(px(0f), hy1 - z * 0.088f, px(0f), hy1 - z * 0.088f, px(0f) + hr, hy1 + z * 0.012f, px(0f), hy1 + z * 0.028f, blend(soft, 0xFF7A5A34.toInt(), 0.34f), blend(soft, 0xFF5A3E22.toInt(), 0.22f)); q(px(0f), hy1 - z * 0.088f, px(0f), hy1 - z * 0.088f, px(0f) - hr, hy1 + z * 0.012f, px(0f), hy1 + z * 0.028f, blend(soft, 0xFF5A3E22.toInt(), 0.45f), dark); bar(px(0f), hy1 - z * 0.088f, px(0f) + hr, hy1 + z * 0.012f, z * 0.006f, rim1); bar(px(0.108f), py(0.79f), px(0.150f), py(0.66f), z * 0.004f, fade(rim1, 0.6f)); pour()
    }

    // ---- Indra's city

    private val joints = FloatArray(24)
    private fun city(dt: Float) {
        if (!sky(VizStyle.Indraloka) { it.put("flare", hit) }) { q(0f, 0f, w, 0f, w, h, 0f, h, blend(0xFF26307A.toInt(), tone(0.1f), 0.3f), blend(0xFFFFC97A.toInt(), tone(0.8f), 0.25f)); pour() }
        val up = h > w; val gold = blend(0xFFFFC65A.toInt(), tone(0.85f), 0.20f); val hazy = blend(0xFFF6B98E.toInt(), tone(0.5f), 0.20f)
        fun float1(k: Int) = sin(clock * (0.35f + 0.07f * k) + k * 2f) * s * 0.010f
        light = false
        // Far islands first, then the great one, then the terrace in front
        val far = if (up) arrayOf(floatArrayOf(0.17f, 0.30f, 0.105f), floatArrayOf(0.86f, 0.255f, 0.085f), floatArrayOf(0.83f, 0.475f, 0.135f), floatArrayOf(0.13f, 0.545f, 0.150f)) else arrayOf(floatArrayOf(0.13f, 0.36f, 0.120f), floatArrayOf(0.80f, 0.27f, 0.090f), floatArrayOf(0.90f, 0.52f, 0.160f), floatArrayOf(0.26f, 0.60f, 0.110f))
        for ((k, v) in far.withIndex()) island(w * v[0], h * v[1] + float1(k), s * v[2], k, 0.62f - 0.12f * k, gold, hazy, false)
        chariot(0, gold); val gy = h * (if (up) 0.600f else 0.640f) + float1(9) * 0.6f; spires(cx, gy, s * (if (up) 0.360f else 0.330f), gold); island(cx, gy, s * (if (up) 0.360f else 0.330f), 7, 0.06f, gold, hazy, true); chariot(1, gold)
        // Motes of gold and petals that rain on the beat
        light = true; for (i in 0 until 70) { val x = fract(i * 0.618f + 0.02f * sin(clock * 0.5f + i)) * w; val y = h - fract(i * 0.377f + clock * (0.012f + 0.02f * pick(i, 1))) * h; glow(x, y, s * (0.007f + 0.007f * hit * pick(i, 4)), blend(gold, -1, 0.3f), 0.15f + 0.65f * m.level(pick(i, 2))) }; light = false
        terrace(h * (if (up) 0.905f else 0.900f), gold)
        val fall = tone(0.5f); for (i in 0 until 40) { val y = fract(i * 0.377f + clock * (0.045f + 0.03f * pick(i, 1))) * h * 1.05f; val x = fract(i * 0.618f + 0.03f * sin(clock * 0.8f + i)) * w; val a = clock * (1 + pick(i, 3)) + i; val r = s * 0.010f * (0.7f + 0.6f * pick(i, 5)); val c = fade(blend(blend(0xFFFF9CB4.toInt(), fall, 0.3f), -1, 0.25f), 0.85f); q(x - cos(a) * r, y - sin(a) * r, x + sin(a) * r * 0.5f, y - cos(a) * r * 0.5f, x + cos(a) * r, y + sin(a) * r, x - sin(a) * r * 0.5f, y + cos(a) * r * 0.5f, blend(c, -1, 0.3f), c) }
    }
    /** Light rises from behind the great city like the bars of an equaliser, low notes to the left and high ones to the right, and the same from the falls below. */
    private fun spires(x: Float, y: Float, z: Float, gold: Int) {
        pour(); n = 0; e.add = false; val many = 21; for (i in 0 until many) { val u = i / (many - 1f); val l = m.level(u); val a = x + (u * 2 - 1) * z * 1.28f; val long = (y - s * 0.02f) * (0.06f + 0.92f * l); val c = blend(tone(u), gold, 0.18f); val r = z * 0.064f
            for (k in 0..4) { val t0 = k / 5f; val t1 = (k + 1) / 5f; val on = 0.08f + 0.80f * l; val spread = (u - 0.5f) * z * 0.35f; val a0 = a + spread * t0; val a1 = a + spread * t1; val c0 = fade(c, on * (1 - t0)); val c1 = fade(c, on * (1 - t1)); val none = c and 0xFFFFFF; val y0 = y - long * t0; val y1 = y - long * t1; for (side in intArrayOf(-1, 1)) { tri(a0, y0, a1, y1, a1 + side * r, y1, c0, c1, none); tri(a0, y0, a1 + side * r, y1, a0 + side * r, y0, c0, none, none) } }; paint()
            light = true; glow(a + (u - 0.5f) * z * 0.35f, y - long, r * (0.6f + 1.2f * l), blend(c, -1, 0.4f), 0.25f + 0.6f * l); light = false; pour(); n = 0 }
        light = false
    }
    /** A temple tower with a curved outline, in stone and gold. [haze] is how far away it looks. */
    private fun tower(x: Float, y: Float, wide: Float, tall: Float, part: Float, haze: Float, gold: Int, hazy: Int) {
        val rows = if (wide < s * 0.02f) 9 else 18; val l = m.level(part); val stone = blend(0xFFF2CF98.toInt(), gold, 0.35f); val dim = blend(0xFF7A4358.toInt(), tone(0.2f), 0.25f)
        fun half(t: Float) = wide * (1 - 0.16f * t - 0.62f * t.pow(3.2f))
        fun mist(c: Int) = blend(c, hazy, haze)
        // The hall below, with a lit door
        val hall = tall * 0.20f; q(x - wide * 1.12f, y - hall, x + wide * 1.12f, y - hall, x + wide * 1.22f, y, x - wide * 1.22f, y, mist(stone), mist(dim)); for (k in 0..4) { val a = x + (k - 2) * wide * 0.46f; bar(a, y - hall, a, y, wide * 0.09f, mist(blend(stone, -1, 0.15f))) }; q(x - wide * 1.32f, y - hall * 1.12f, x + wide * 1.32f, y - hall * 1.12f, x + wide * 1.20f, y - hall * 0.94f, x - wide * 1.20f, y - hall * 0.94f, mist(blend(gold, -1, 0.2f)), mist(dim)); q(x - wide * 1.42f, y - hall * 0.10f, x + wide * 1.42f, y - hall * 0.10f, x + wide * 1.5f, y, x - wide * 1.5f, y, mist(stone), mist(dim))
        val y0 = y - hall * 1.12f; val high = tall - hall * 1.12f
        for (r in 0 until rows) { val t0 = r / rows.toFloat(); val t1 = (r + 1f) / rows; val a0 = half(t0); val a1 = half(t1); val groove = if (r % 2 == 0) 1f else 0.80f; for (k in 0 until 6) { val u0 = k / 3f - 1; val u1 = (k + 1) / 3f - 1; val face = floatArrayOf(0.98f, 1.0f, 0.86f, 0.66f, 0.46f, 0.30f)[k]; val c = blend(dim, stone, face * groove); val c1 = blend(c, 0xFFFFF2D0.toInt(), 0.16f * face); q(x + u0 * a1, y0 - high * t1 * 0.86f, x + u1 * a1, y0 - high * t1 * 0.86f, x + u1 * a0, y0 - high * t0 * 0.86f, x + u0 * a0, y0 - high * t0 * 0.86f, mist(c1), mist(c)) }; if (rows > 10 && r % 3 == 1) for (k in 0..2) { val a = x + (k - 1) * a0 * 0.55f; oval(a, y0 - high * (t0 + 0.02f) * 0.86f, wide * 0.055f, wide * 0.085f, 0f, mist(blend(0xFF5A2B3A.toInt(), 0xFFFFD27A.toInt(), 0.25f + 0.75f * l)), mist(0xFF5A2B3A.toInt()), 0f) } }
        rim(x - half(0f), y0, x - half(0.5f), y0 - high * 0.43f, x, y0, mist(stone))
        val ty = y0 - high * 0.86f; oval(x, ty, half(1f) * 1.55f, half(1f) * 0.52f, 0f, mist(blend(gold, -1, 0.3f)), mist(blend(gold, dim, 0.5f))); oval(x, ty - high * 0.045f, wide * 0.13f, high * 0.030f, 0f, mist(blend(gold, -1, 0.5f)), mist(gold)); bar(x, ty - high * 0.05f, x, ty - high * 0.14f, max(1f, wide * 0.045f), mist(gold)); light = true; glow(x, ty - high * 0.14f, wide * (0.5f + 0.7f * hit), 0xFFFFE9B0.toInt(), (0.25f + 0.75f * l) * (1 - haze * 0.5f)); glow(x, y - hall * 0.4f, wide * (0.9f + 0.3f * hit), 0xFFFFB04A.toInt(), (0.35f + 0.35f * l) * (1 - haze * 0.6f)); light = false
        q(x - wide * 0.17f, y - hall * 0.72f, x + wide * 0.17f, y - hall * 0.72f, x + wide * 0.17f, y, x - wide * 0.17f, y, mist(0xFFFFE3A0.toInt()), mist(0xFFFF9A3A.toInt()))
        // A long banner from the top
        if (wide > s * 0.012f) { val long = tall * 0.42f; val top = ty - high * 0.13f; val c = blend(tone(pong(part * 3)), 0xFFE8482F.toInt(), 0.4f); var ox = x; var oy = top; for (i in 1..12) { val t = i / 12f; val nx1 = x + long * t; val ny1 = top + long * 0.10f * t + wide * 0.30f * t * sin(clock * (4.5f + 2 * m.mid) - t * 7f + part * 9); val r0 = wide * 0.20f * (1 - (i - 1) / 12f * 0.75f); val r1 = wide * 0.20f * (1 - t * 0.75f); val shadeC = 0.5f + 0.5f * sin(clock * 4.5f - t * 7f + part * 9 + 1.2f); val a = mist(blend(c, -1, 0.30f * shadeC)); q(ox, oy - r0, nx1, ny1 - r1, nx1, ny1 + r1, ox, oy + r0, a, mist(blend(c, DARK, 0.25f * (1 - shadeC)))); ox = nx1; oy = ny1 } }
    }
    private fun island(x: Float, y: Float, z: Float, id: Int, haze: Float, gold: Int, hazy: Int, great: Boolean) {
        fun mist(c: Int) = blend(c, hazy, haze)
        val rock = 0xFF8A5A66.toInt(); val deep = 0xFF35204A.toInt(); val cols = if (z > s * 0.2f) 26 else 14
        // Falls that pour from the edge and turn to spray
        for (k in 0..(if (great) 2 else 0)) { val a = x + z * (if (great) floatArrayOf(-0.80f, 0.74f, 0.42f)[k] else if (id % 2 == 0) 0.62f else -0.62f); val r = z * (if (great) 0.050f else 0.075f); val long = z * (if (great) 1.55f - 0.3f * k else 2.0f); val rows = 16; for (i in 0 until rows) { val t0 = i / rows.toFloat(); val t1 = (i + 1f) / rows; val b0 = r * (1 + 0.9f * t0); val b1 = r * (1 + 0.9f * t1); val run = 0.5f + 0.5f * sin(t0 * 26f - clock * 9f + k); val c0 = fade(blend(0xFFDDEBFF.toInt(), -1, run), (0.80f - 0.75f * t0) * (1 - haze * 0.5f)); val c1 = fade(blend(0xFFDDEBFF.toInt(), -1, run), (0.80f - 0.75f * t1) * (1 - haze * 0.5f)); q(a - b0, y + long * t0 * t0.pow(0.15f), a + b0, y + long * t0 * t0.pow(0.15f), a + b1, y + long * t1 * t1.pow(0.15f), a - b1, y + long * t1 * t1.pow(0.15f), c0, c1) }; light = true; glow(a, y + long * 0.92f, z * 0.24f, -1, 0.16f + 0.10f * hit); light = false }
        // The rock below, broken into facets
        fun edge(i: Int): Float { val u = i / cols.toFloat() * 2 - 1; return z * (1 - u * u).coerceAtLeast(0f).pow(0.62f) * (if (great) 0.62f else 0.95f) * (0.62f + 0.55f * pick(i, id + 3)) }
        for (i in 0 until cols) { val u0 = i / cols.toFloat() * 2 - 1; val u1 = (i + 1f) / cols * 2 - 1; val d0 = edge(i); val d1 = edge(i + 1); val f = 0.35f + 0.65f * pick(i, id + 11) * (1 - 0.6f * (i / cols.toFloat())); val c0 = mist(blend(deep, rock, f)); val c1 = mist(blend(deep, rock, f * 0.35f)); q(x + u0 * z, y, x + u1 * z, y, x + u1 * z * 0.90f, y + d1 * 0.45f, x + u0 * z * 0.90f, y + d0 * 0.45f, blend(c0, -1, 0.08f), c0); q(x + u0 * z * 0.90f, y + d0 * 0.45f, x + u1 * z * 0.90f, y + d1 * 0.45f, x + u1 * z * 0.70f, y + d1, x + u0 * z * 0.70f, y + d0, c0, c1) }
        oval(x, y, z * 1.02f, z * 0.070f, 0f, mist(blend(0xFF7FA05A.toInt(), gold, 0.25f)), mist(blend(0xFF41603F.toInt(), gold, 0.10f)), 0f)
        for (i in 0 until (if (great) 16 else 7)) { val a = x + (pick(i, id) * 2 - 1) * z * 0.93f; val r = z * (0.045f + 0.045f * pick(i, id + 2)) * (if (great) 0.8f else 1.2f); val c = blend(blend(0xFF3E7A4A.toInt(), tone(pick(i, 9)), 0.35f), gold, 0.15f); bar(a, y, a, y - r, r * 0.22f, mist(0xFF4A2F2A.toInt())); oval(a, y - r * 1.7f, r, r * 1.05f, 0f, mist(blend(c, -1, 0.25f + 0.35f * m.level(pick(i, 4)))), mist(blend(c, DARK, 0.35f))) }
        if (great) { for (v in arrayOf(floatArrayOf(-0.72f, 0.075f, 0.46f), floatArrayOf(0.72f, 0.075f, 0.46f), floatArrayOf(-0.47f, 0.095f, 0.74f), floatArrayOf(0.47f, 0.095f, 0.74f), floatArrayOf(-0.215f, 0.110f, 1.06f), floatArrayOf(0.215f, 0.110f, 1.06f), floatArrayOf(0f, 0.150f, 1.52f))) tower(x + v[0] * z, y + z * 0.02f, v[1] * z, v[2] * z, 0.5f + v[0] * 0.55f, haze + (if (abs(v[0]) > 0.3f) 0.06f else 0f), gold, hazy)
            for (i in 0 until 8) { val t = i / 8f; val r = z * (0.12f + 0.10f * t); val yy = y + z * (0.03f + 0.022f * i); q(x - r, yy, x + r, yy, x + r * 1.04f, yy + z * 0.024f, x - r * 1.04f, yy + z * 0.024f, mist(blend(0xFFF7DDB0.toInt(), -1, 0.2f)), mist(0xFFB98468.toInt())) } }
        else for (k in 0..2) tower(x + (k - 1) * z * 0.50f, y + z * 0.02f, z * (if (k == 1) 0.17f else 0.12f), z * (if (k == 1) 1.35f else 0.85f), fract(id * 0.27f + k * 0.2f), haze, gold, hazy)
    }
    /** A flying chariot: a small gilded pavilion between wings, drawn along by light. */
    private fun chariot(id: Int, gold: Int) {
        val t = fract(clock * (0.020f + 0.007f * id) + id * 0.47f); val way = if (id == 0) 1 else -1; val x = if (way > 0) mixed(-0.15f, 1.15f, t) * w else mixed(1.15f, -0.15f, t) * w; val y = h * (if (id == 0) 0.215f else 0.40f) + s * 0.05f * sin(t * 9 + id); val z = s * (if (id == 0) 0.050f else 0.078f); val lean = 0.10f * cos(t * 9 + id) * way; val c = blend(gold, -1, 0.15f); val dim = blend(gold, 0xFF6A2F3A.toInt(), 0.55f)
        light = true; for (i in 0 until 16) glow(x - way * z * (0.9f + i * 0.30f), y + z * 0.45f + z * 0.05f * sin(clock * 6 - i), z * 0.32f * (1 - i / 17f), blend(tone(0.7f), 0xFFFFE6A8.toInt(), 0.6f), (0.35f + 0.4f * hit) * (1 - i / 16f)); light = false
        // Wings beat with the music
        val flap = sin(clock * 3.4f + id) * 0.35f + 0.5f * hit; for (k in 0 until 6) { val a = -0.35f - 0.24f * k - flap * 0.5f; val long = z * (1.15f - 0.10f * k); val x0 = x - way * z * 0.25f; val y0 = y + z * 0.25f; q(x0, y0, x0 + z * 0.05f, y0 + z * 0.10f, x0 - way * cos(a) * long + z * 0.03f, y0 + sin(a) * long + z * 0.12f, x0 - way * cos(a) * long, y0 + sin(a) * long, blend(c, -1, 0.4f), blend(c, tone(0.6f), 0.3f)) }
        q(x - z * 0.75f, y + z * 0.30f, x + z * 0.75f, y + z * 0.30f, x + z * 0.50f, y + z * 0.62f, x - z * 0.50f, y + z * 0.62f, c, dim); limb(x + way * z * 0.70f, y + z * 0.38f, x + way * z * 1.10f, y + z * 0.25f, x + way * z * 1.05f, y - z * 0.18f, z * 0.085f, z * 0.045f, c, dim); oval(x + way * z * 1.10f, y - z * 0.22f, z * 0.10f, z * 0.07f, 0f, c, dim); for (k in 0..3) { val a = x + (k - 1.5f) * z * 0.34f; bar(a, y + z * 0.30f, a, y - z * 0.32f, z * 0.05f, blend(c, dim, 0.2f)) }
        q(x - z * 0.70f, y - z * 0.30f, x + z * 0.70f, y - z * 0.30f, x + z * 0.62f, y - z * 0.42f, x - z * 0.62f, y - z * 0.42f, c, dim); for (k in 0..6) { val t0 = k / 7f; val t1 = (k + 1) / 7f
        fun r(q: Float) = z * 0.50f * (1 - q).pow(0.55f)
        q(x - r(t0), y - z * (0.42f + 0.60f * t0), x + r(t0), y - z * (0.42f + 0.60f * t0), x + r(t1), y - z * (0.42f + 0.60f * t1), x - r(t1), y - z * (0.42f + 0.60f * t1), blend(c, -1, 0.35f - 0.3f * t0), blend(c, dim, 0.3f)) }; bar(x, y - z * 1.0f, x, y - z * 1.24f, z * 0.05f, c)
        oval(x, y + z * 0.02f, z * 0.10f, z * 0.13f, 0f, 0xFF6A3A34.toInt(), 0xFF3A1F2A.toInt()); q(x - z * 0.14f, y + z * 0.12f, x + z * 0.14f, y + z * 0.12f, x + z * 0.20f, y + z * 0.31f, x - z * 0.20f, y + z * 0.31f, tone(0.4f), blend(tone(0.4f), DARK, 0.4f)); pour()
    }
    /** The terrace in front, with lamps, and two dancers who change their pose on the beat. */
    private fun terrace(y: Float, gold: Int) {
        val dark = blend(0xFF2B1636.toInt(), tone(0.1f), 0.15f); val edge = blend(gold, -1, 0.2f)
        q(0f, y, w, y, w, h + 2, 0f, h + 2, blend(dark, gold, 0.30f), blend(dark, DARK, 0.4f)); q(0f, y - s * 0.012f, w, y - s * 0.012f, w, y + s * 0.006f, 0f, y + s * 0.006f, edge, blend(edge, dark, 0.5f)); for (i in 0 until 40) { val a = (i + 0.5f) * w / 40; val r = w / 40 * 0.32f; oval(a, y + s * 0.030f, r, s * 0.012f, 0f, blend(dark, gold, 0.25f + 0.65f * m.level(abs(i / 20f - 1))), dark, 0f) }; light = true; for (i in 0 until 40) { val u = abs((i + 0.5f) / 20 - 1); val l = m.level(u); val a = (i + 0.5f) * w / 40; streak(a, y - s * (0.01f + 0.26f * l), a, y, w / 40 * 0.16f, blend(tone(u), gold, 0.3f), 0.10f + 0.75f * l) }; light = false
        for (i in intArrayOf(-1, 1)) for (k in 0..1) { val a = cx + i * (w * 0.46f - k * w * 0.150f); val z = s * 0.075f; bar(a, y, a, y - z, z * 0.12f, blend(dark, gold, 0.5f)); oval(a, y - z, z * 0.28f, z * 0.10f, 0f, gold, dark); light = true; val f = 0.85f + 0.15f * sin(clock * 11 + i * 3 + k); for (j in 0..3) glow(a + z * 0.03f * sin(clock * 9 + j), y - z * (1.18f + 0.15f * j), z * (0.30f - 0.05f * j) * f, 0xFFFFB347.toInt(), 0.6f); glow(a, y - z * 1.2f, z * (1.3f + 0.8f * hit), 0xFFFF9A3A.toInt(), 0.30f + 0.3f * hit); light = false }
        for (i in intArrayOf(-1, 1)) dancer(cx + i * min(w * 0.17f, s * 0.24f), y - s * 0.004f, s * 0.215f, i, gold)
    }
    // Poses of classical dance: hips, bent knees, and arms that draw a line. Each is 12 points: head, neck, hip, then knee, foot, elbow, hand for both sides, and the lean.
    private val poses = arrayOf(
        floatArrayOf(0.03f, 0.93f, 0.02f, 0.80f, -0.04f, 0.50f, -0.17f, 0.31f, -0.09f, 0.02f, 0.13f, 0.30f, 0.12f, 0.01f, -0.17f, 0.74f, -0.27f, 0.93f, 0.19f, 0.76f, 0.13f, 0.62f),
        floatArrayOf(-0.03f, 0.93f, -0.02f, 0.80f, 0.04f, 0.50f, -0.12f, 0.29f, -0.12f, 0.01f, 0.20f, 0.36f, 0.07f, 0.21f, -0.19f, 0.80f, -0.34f, 0.78f, 0.17f, 0.88f, 0.06f, 1.08f),
        floatArrayOf(0.04f, 0.91f, 0.03f, 0.78f, -0.05f, 0.48f, -0.20f, 0.33f, -0.21f, 0.03f, 0.11f, 0.27f, 0.10f, 0.01f, -0.16f, 0.92f, -0.05f, 1.10f, 0.20f, 0.92f, 0.08f, 1.10f),
        floatArrayOf(-0.04f, 0.93f, -0.03f, 0.80f, 0.05f, 0.50f, -0.14f, 0.38f, -0.05f, 0.22f, 0.12f, 0.27f, 0.11f, 0.01f, -0.20f, 0.70f, -0.33f, 0.60f, 0.16f, 0.90f, 0.30f, 1.03f))
    private val bodies = Array(2) { FloatArray(22) { k -> poses[it][k] } }
    private fun dancer(x: Float, y: Float, z: Float, side: Int, gold: Int) {
        val b = bodies[if (side < 0) 0 else 1]; val aim = poses[Math.floorMod(beat / 2 + (if (side > 0) 0 else 0), poses.size)]; for (i in 0 until 22) b[i] += (aim[i] - b[i]) * min(1f, m.dt * 7f)
        val dip = 0.018f * hit; val skin = blend(0xFFB0714A.toInt(), gold, 0.25f); val low = 0xFF5A2B2E.toInt(); val silk = blend(tone(if (side < 0) 0.25f else 0.7f), 0xFFE8483A.toInt(), 0.30f); val silk2 = blend(silk, DARK, 0.45f)
        fun px(i: Int) = x + side * b[i] * z
        fun py(i: Int) = y - (b[i + 1] - dip * (if (i < 6) 1f else 0.4f)) * z
        // A veil behind her
        for (k in 0..1) { val i = if (k == 0) 16 else 20; for (j in 0..16) { val t = j / 16f; val a = x + side * (if (k == 0) -1 else 1) * z * (0.10f + 0.42f * t) + z * 0.03f * sin(clock * 3 - t * 6 + k); tx[j] = mixed(px(2), a, smooth(t * 2)); ty[j] = mixed(py(i), y - z * (0.62f - 0.40f * t) + z * 0.04f * sin(clock * 3.4f - t * 7), smooth(t * 1.6f)); tc[j] = fade(blend(silk, -1, 0.35f), 0.55f * (1 - t * 0.7f)) }; thread(17, z * 0.035f) }
        // Legs in pleated silk that opens like a fan between the knees
        limb(px(4), py(4), px(6), py(6), px(8), py(8), z * 0.070f, z * 0.028f, silk, silk2); limb(px(4), py(4), px(10), py(10), px(12), py(12), z * 0.070f, z * 0.028f, silk, silk2); for (k in 0 until 9) { val t0 = k / 9f; val t1 = (k + 1) / 9f; val ax = mixed(px(6), px(10), t0); val ay = mixed(py(6), py(10), t0) + z * 0.13f * sin(t0 * PI.toFloat()); val bx = mixed(px(6), px(10), t1); val by = mixed(py(6), py(10), t1) + z * 0.13f * sin(t1 * PI.toFloat()); q(px(4), py(4), px(4), py(4), bx, by, ax, ay, blend(silk, gold, 0.35f), if (k % 2 == 0) blend(gold, silk, 0.4f) else silk2) }
        for (i in intArrayOf(8, 12)) { oval(px(i) + side * z * 0.014f, py(i) - z * 0.004f, z * 0.036f, z * 0.014f, 0f, skin, low); bar(px(i) - z * 0.024f, py(i) - z * 0.034f, px(i) + z * 0.024f, py(i) - z * 0.034f, z * 0.016f, gold); if (hit > 0.3f) { light = true; glow(px(i), py(i) - z * 0.03f, z * 0.08f * hit, 0xFFFFE9A8.toInt(), hit); light = false } }
        // Body, belt and blouse
        limb(px(4), py(4) - z * 0.02f, (px(4) + px(2)) / 2 + side * z * 0.012f, (py(4) + py(2)) / 2, px(2), py(2) + z * 0.04f, z * 0.062f, z * 0.056f, skin, low); oval(px(2), py(2) + z * 0.062f, z * 0.072f, z * 0.050f, 0f, silk, silk2); bar(px(4) - z * 0.075f, py(4) - z * 0.012f, px(4) + z * 0.075f, py(4) - z * 0.012f, z * 0.030f, gold)
        for (i in intArrayOf(14, 18)) { val s1 = if (i == 14) -1 else 1; limb(px(2) + side * s1 * z * 0.060f, py(2) + z * 0.022f, px(i), py(i), px(i + 2), py(i + 2), z * 0.027f, z * 0.017f, skin, low); bar(px(i + 2) - z * 0.016f, py(i + 2) + z * 0.020f, px(i + 2) + z * 0.016f, py(i + 2) + z * 0.020f, z * 0.014f, gold); for (f in -1..1) bar(px(i + 2), py(i + 2), px(i + 2) + side * s1 * z * 0.030f + f * z * 0.010f, py(i + 2) - z * (0.022f + 0.008f * f), z * 0.008f, skin) }
        // Neck, head, hair with flowers, and a crown
        bar(px(2), py(2), px(0), py(0), z * 0.034f, skin); oval(px(0) - side * z * 0.022f, py(0) - z * 0.010f, z * 0.052f, z * 0.052f, 0f, 0xFF2A1620.toInt(), 0xFF120810.toInt()); oval(px(0), py(0), z * 0.040f, z * 0.050f, 0f, skin, low); q(px(0) - z * 0.042f, py(0) - z * 0.030f, px(0) + z * 0.042f, py(0) - z * 0.030f, px(0) + z * 0.012f, py(0) - z * 0.115f, px(0) - z * 0.012f, py(0) - z * 0.115f, gold, blend(gold, -1, 0.5f)); for (k in 0..3) oval(px(0) - side * z * (0.066f - 0.004f * k), py(0) - z * (0.040f - 0.022f * k), z * 0.011f, z * 0.011f, 0f, -1, 0xFFFFC9D6.toInt(), 0f); pour()
    }

    // ---- Two galaxies. Each star feels both centres, but not the other stars: enough for the real tails and bridges.

    private val many = 2400; private val gx = FloatArray(many * 3); private val gv = FloatArray(many * 3); private val tint = FloatArray(many); private val c0 = FloatArray(12); private var life = 99f; private var ran = 0; private val heavy = floatArrayOf(1f, 0.62f); private val soft = 0.20f
    private fun begin2() {
        life = 0f; ran++; val r = rnd; c0.fill(0f); val off = 0.55f + 0.35f * r.nextFloat(); c0[0] = -1.75f; c0[1] = -off * 0.6f; c0[3] = 2.6f; c0[4] = off; c0[6] = 0.22f; c0[7] = 0.02f; c0[9] = -0.42f; c0[10] = -0.05f
        val tilt = floatArrayOf(r.nextFloat() * 0.8f - 0.4f, 0.5f + r.nextFloat() * 0.8f); val spin1 = floatArrayOf(1f, if (r.nextBoolean()) 1f else -1f)
        for (i in 0 until many) { val g = if (i < many * 0.6f) 0 else 1; val big = if (g == 0) 1.15f else 0.78f; val u = r.nextFloat(); val d = big * (0.05f + 0.95f * u.pow(0.75f)); val arm = i % 2; val a = arm * PI.toFloat() + kotlin.math.ln(d / big + 0.12f) * 2.9f * -spin1[g] + (r.nextFloat() + r.nextFloat() - 1) * 0.50f; val sp = sqrt(heavy[g] * d * d / (d * d + soft * soft).pow(1.5f)) * spin1[g]; val x = d * cos(a); val y = d * sin(a); val z = (r.nextFloat() - 0.5f) * 0.05f; val vx = -sin(a) * sp; val vy = cos(a) * sp; val ct = cos(tilt[g]); val st = sin(tilt[g]); val k = i * 3; val o = g * 3
            gx[k] = c0[o] + x; gx[k + 1] = c0[o + 1] + y * ct - z * st; gx[k + 2] = c0[o + 2] + y * st + z * ct; gv[k] = c0[6 + o] + vx; gv[k + 1] = c0[7 + o] + vy * ct; gv[k + 2] = c0[8 + o] + vy * st; tint[i] = (if (g == 0) 0.05f else 0.55f) + 0.42f * (d / big) }
    }
    private fun galaxies(dt: Float) {
        if (life > 58f) begin2(); val fadeIn = min(1f, life * 0.8f) * min(1f, (58f - life) * 0.5f).coerceAtLeast(0f); val pace = dt * (0.15f + 0.42f * m.loud + 0.12f * hit); life += pace * 2.6f; val parts = 3; val d = pace / parts
        repeat(parts) {
            // The centres pull each other, and lose way as they plough through one another
            val dx = c0[3] - c0[0]; val dy = c0[4] - c0[1]; val dz = c0[5] - c0[2]; val r2 = dx * dx + dy * dy + dz * dz + soft * soft; val f = 1 / (r2 * sqrt(r2)); val drag = 0.30f * exp(-r2 * 1.2f); for (k in 0..2) { val v = if (k == 0) dx else if (k == 1) dy else dz; val rel = c0[9 + k] - c0[6 + k]; c0[6 + k] += d * (v * f * heavy[1] + rel * drag * 0.38f); c0[9 + k] -= d * (v * f * heavy[0] + rel * drag * 0.62f) }; for (k in 0..5) c0[k] += c0[6 + k] * d
            for (i in 0 until many) { val k = i * 3; val x = gx[k]; val y = gx[k + 1]; val z = gx[k + 2]; var ax = 0f; var ay = 0f; var az = 0f; for (g in 0..1) { val o = g * 3; val ux = c0[o] - x; val uy = c0[o + 1] - y; val uz = c0[o + 2] - z; val q2 = ux * ux + uy * uy + uz * uz + soft * soft; val a = heavy[g] / (q2 * sqrt(q2)); ax += ux * a; ay += uy * a; az += uz * a }; gv[k] += ax * d; gv[k + 1] += ay * d; gv[k + 2] += az * d; gx[k] += gv[k] * d; gx[k + 1] += gv[k + 1] * d; gx[k + 2] += gv[k + 2] * d }
        }
        midX = cx; midY = cy; eye = 7f; unit = s * 0.215f * (1 + 0.02f * m.kick); turnTo(clock * 0.06f, 0.55f + 0.35f * sin(clock * 0.07f)); light = true
        for (i in 0 until 90) { val v = pick(i, 1); glow(fract(i * 0.618f) * w, fract(i * 0.377f + pick(i, 2)) * h, s * (0.003f + 0.003f * v + 0.012f * m.level(v)), blend(-1, tone(v), 0.35f), 0.14f + 0.80f * m.level(v)) }
        // Upright screens are filled better when the pair is turned
        val turn = h > w * 1.2f; fun see(x: Float, y: Float, z: Float) { if (turn) space(-y, x, z) else space(x, y, z) }
        for (i in 0 until many step 9) { val k = i * 3; see(gx[k], gx[k + 1], gx[k + 2]); val l = m.level(tint[i]); glow(at[0], at[1], unit * 0.34f * at[2], tone(tint[i]), (0.012f + 0.150f * l + 0.03f * hit) * fadeIn) }
        light = false; e.add = true; val groups = 8; for (g in 0 until groups) for (pass in 0..1) { n = 0; for (i in 0 until many) { if (min(groups - 1, (tint[i] * groups).toInt()) != g || (i % 5 == 0) != (pass == 1)) continue; val k = i * 3; see(gx[k], gx[k + 1], gx[k + 2]); if (at[0] < 0 || at[1] < 0 || at[0] > w || at[1] > h) continue; p(at[0], at[1]) }; val l = m.level(g / (groups - 1f)); if (n > 0) { val had = n; val c = blend(tone((g + 0.5f) / groups), -1, 0.30f + 0.35f * l); val r = s * (if (pass == 1) 0.0050f else 0.0026f) * (0.75f + 2.1f * l + 0.35f * hit); e.dots(xy, had, r * 2.6f, fade(c, (0.05f + 0.16f * l) * fadeIn)); n = had; dots(r, fade(c, (0.26f + 0.74f * l) * fadeIn)) } }
        e.add = false; light = true; for (g in 0..1) { val o = g * 3; see(c0[o], c0[o + 1], c0[o + 2]); val z = unit * heavy[g]; glow(at[0], at[1], z * (1.05f + 0.5f * hit), blend(tone(if (g == 0) 0.1f else 0.8f), 0xFFFFE8C0.toInt(), 0.6f), 0.24f * fadeIn); glow(at[0], at[1], z * (0.20f + 0.10f * hit), 0xFFFFF6E4.toInt(), 0.7f * fadeIn) }; light = false
    }
}
