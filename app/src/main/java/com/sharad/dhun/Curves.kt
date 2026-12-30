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
import kotlin.random.Random

/* Flat figures that draw themselves: roses, a spirograph, the superformula, Rule 30, and a tree that repeats itself. */

class CurveStage(private val rnd: Random) : Space() {
    private var clock = 0f; private val tempo = Tempo(2f); private var hit = 0f; private var beat = 0; private var fresh = false; private var gap = 0.5f

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; hit = max(0f, hit - dt * 2.2f); fresh = false; tempo.step(dt, m.soon) { hit = 1f; beat++; fresh = true }; gap = tempo.gap
        when (style) { VizStyle.Rose -> rose(dt); VizStyle.Spiro -> spiro(dt); VizStyle.Gielis -> gielis(dt); VizStyle.Wolfram -> wolfram(dt); else -> tree(dt) }
        light = false; pour(); e.add = false
    }

    // ---- Roses: r = cos(k a). A whole k gives petals, a fraction gives petals that overlap

    private val kinds = arrayOf(intArrayOf(5, 1), intArrayOf(7, 3), intArrayOf(4, 1), intArrayOf(5, 4), intArrayOf(8, 5), intArrayOf(7, 1), intArrayOf(3, 2), intArrayOf(9, 7), intArrayOf(6, 1), intArrayOf(8, 3))
    private var roseAt = 0; private var roseWas = 0; private var bloom = 1f; private var spin = 0f
    private fun rose(dt: Float) {
        val now = Math.floorMod(beat / 8, kinds.size); if (now != roseAt) { roseWas = roseAt; roseAt = now; bloom = 0f }; bloom = min(1f, bloom + dt * 1.0f); spin += dt * (0.10f + 0.35f * m.loud + 0.5f * hit); val q = smooth(bloom); val size = s * 0.45f * (0.94f + 0.08f * hit)
        light = true; glow(cx, cy, s * 0.55f, tone(0.5f), 0.12f + 0.12f * m.kick); light = false; e.add = true
        for (pass in 0..1) { val (a0, d0) = kinds[if (pass == 0) roseWas else roseAt]; val on = if (pass == 0) 1 - q else q; if (on < 0.02f) continue; val k = a0 / d0.toFloat(); val turns = if (a0 * d0 % 2 == 1) d0 else 2 * d0; val steps = min(1400, 150 * turns)
            for (layer in 6 downTo 0) { val l = m.level(layer / 6.5f); val r = size * (0.30f + 0.70f * (layer + 1) / 7f) * (0.80f + 0.34f * l) * (0.55f + 0.45f * on); val turn = spin * (if (layer % 2 == 0) 1 else -1) * (0.4f + 0.1f * layer) + layer * 0.21f; val c = tone(pong(layer / 6f + clock * 0.03f))
                // Petals are filled with a breath of colour, then outlined
                if (layer % 3 == 0) { n = 0; for (i in 0 until steps step 3) { val a = i * turns * TAU / steps; val b = min(steps, i + 3) * turns * TAU / steps; val ra = r * cos(k * a); val rb = r * cos(k * b); tri(cx, cy, cx + ra * cos(a + turn), cy + ra * sin(a + turn), cx + rb * cos(b + turn), cy + rb * sin(b + turn), fade(c, 0.02f), fade(c, (0.05f + 0.10f * l + 0.10f * hit) * on), fade(c, (0.05f + 0.10f * l + 0.10f * hit) * on)) }; paint() }
                n = 0; val chunk = 1000; var i = 0; while (i < steps) { val to = min(steps, i + chunk); for (j in i..to) { val a = j * turns * TAU / steps; val x = r * cos(k * a); p(cx + x * cos(a + turn), cy + x * sin(a + turn)) }; if (layer % 2 == 0) glowing(s * (0.0016f + 0.0030f * l + 0.0022f * hit), c, on * (0.42f + 0.4f * l) / d0.toFloat().pow(0.55f)) else line(s * 0.0020f, fade(c, on * (0.26f + 0.4f * l) / d0.toFloat().pow(0.55f))); i = to } }
        }
        // Pollen that leaves on the beat
        light = true; for (i in 0 until 60) { val a = i * 2.39996f + spin; val r = size * (0.10f + 1.25f * fract(i * 0.618f + clock * 0.10f)); glow(cx + cos(a) * r, cy + sin(a) * r, s * (0.006f + 0.006f * hit), tone(fract(i * 0.29f)), 0.75f * (1 - r / size / 1.4f)) }
    }

    // ---- Spirograph: the ring, the wheel and the pen are all there

    private val gears = arrayOf(floatArrayOf(96f, 52f, 0.72f), floatArrayOf(105f, 80f, 0.86f), floatArrayOf(96f, 40f, 0.92f), floatArrayOf(105f, 75f, 0.70f), floatArrayOf(96f, 84f, 0.90f), floatArrayOf(105f, 60f, 0.88f), floatArrayOf(96f, 60f, 0.55f), floatArrayOf(105f, 66f, 0.80f))
    private var gear = 0; private var way = 0f; private var full = 1f; private var layer = 0; private val ink1 = FloatArray(3200 * 3); private var inkN = 0; private var old = FloatArray(3200 * 3); private var oldN = 0; private var oldOn = 0f
    private fun lcm(a: Int, b: Int): Int { var x = a; var y = b; while (y > 0) { val t = x % y; x = y; y = t }; return a / x * b }
    private fun pen(t: Float, big: Float, small: Float, arm: Float, o: FloatArray) { val d = 1 - small / big; val a = t * (big - small) / small; o[0] = d * cos(t) + arm * small / big * cos(a); o[1] = d * sin(t) - arm * small / big * sin(a) }
    private val dot = FloatArray(2)
    private fun spiro(dt: Float) {
        val (big, small, arm) = gears[gear]; full = lcm(big.toInt(), small.toInt()) / big * TAU; val pace = (1.2f + 3.6f * m.loud + 5.5f * hit * hit) * dt * full / TAU / 9f * 3.2f; val r = s * 0.42f; oldOn = max(0f, oldOn - dt * 0.5f)
        val samples = min(3190, (full / TAU * 210).toInt()); val parts = 40; for (i in 0 until parts) { way += pace / parts; if (inkN <= samples) { if (way >= full * inkN / samples) { pen(min(way, full), big, small, arm, dot); ink1[inkN * 3] = dot[0]; ink1[inkN * 3 + 1] = dot[1]; ink1[inkN * 3 + 2] = m.loud * 0.6f + 0.4f * hit; inkN++ } } }
        if (way >= full + 1.5f) { ink1.copyInto(old); oldN = inkN; oldOn = 1f; inkN = 0; way = 0f; gear = (gear + 1) % gears.size; layer++ }
        light = true; glow(cx, cy, s * 0.6f, tone(0.4f), 0.10f + 0.10f * m.kick); light = false; e.add = true
        if (oldOn > 0.01f) { val z = 1 + (1 - oldOn) * 0.5f; n = 0; for (i in 0 until oldN step 2) p(cx + old[i * 3] * r * z, cy + old[i * 3 + 1] * r * z); line(s * 0.002f, fade(tone(0.5f), oldOn * 0.5f)) }
        // The ink changes colour along the way and shines where it is fresh
        val chunk = 40; var i = 0; while (i < inkN - 1) { val to = min(inkN - 1, i + chunk); n = 0; for (j in i..to) p(cx + ink1[j * 3] * r, cy + ink1[j * 3 + 1] * r); val new = exp(-(inkN - to) / 110f); val c = tone(pong(i / 420f + layer * 0.37f)); glowing(max(1f, s * 0.0016f) + s * (0.0032f * ink1[i * 3 + 2] + 0.0030f * new + 0.0012f * m.kick), c, 0.55f + 0.45f * new); i = to }
        e.add = false
        // The ring with its teeth, and the wheel
        val steel = blend(tone(0.5f), 0xFFB9C0D4.toInt(), 0.7f); val teeth = big.toInt(); n = 0; for (k in 0..teeth * 4) { val a = k * TAU / teeth / 4; val z = if (k % 4 < 2) 1.012f else 1.034f; p(cx + cos(a) * r * z, cy + sin(a) * r * z) }; line(s * 0.0022f, fade(steel, 0.55f)); n = 0; for (k in 0..120) { val a = k * TAU / 120; p(cx + cos(a) * r * 1.085f, cy + sin(a) * r * 1.085f) }; line(s * 0.0035f, fade(steel, 0.45f))
        val t = min(way, full); val wx = cx + cos(t) * r * (1 - small / big); val wy = cy + sin(t) * r * (1 - small / big); val wr = r * small / big; val turn = -t * (big - small) / small; n = 0; val tk = small.toInt(); for (k in 0..tk * 4) { val a = k * TAU / tk / 4 + turn; val z = if (k % 4 < 2) 1.0f else 1.0f + 0.022f * big / small; p(wx + cos(a) * wr * z, wy + sin(a) * wr * z) }; line(s * 0.0022f, fade(steel, 0.70f))
        for (k in 0 until 5) { val a = turn + k * TAU / 5; bar(wx, wy, wx + cos(a) * wr * 0.95f, wy + sin(a) * wr * 0.95f, s * 0.003f, fade(steel, 0.35f)) }; oval(wx, wy, s * 0.012f, s * 0.012f, 0f, steel, blend(steel, DARK, 0.6f))
        pen(t, big, small, arm, dot); val x = cx + dot[0] * r; val y = cy + dot[1] * r; light = true; glow(x, y, s * (0.05f + 0.06f * hit), tone(1f), 0.8f); glow(x, y, s * 0.018f, -1, 1f)
        // Sparks fly off the pen on the beat
        if (hit > 0.05f) for (k in 0 until 14) { val a = k * TAU / 14 + beat; val d = s * 0.13f * (1 - hit); glow(x + cos(a) * d, y + sin(a) * d, s * 0.010f, tone(fract(k * 0.3f)), hit) }
    }

    // ---- Superformula

    private val forms = arrayOf(floatArrayOf(3f, 4.5f, 10f, 10f), floatArrayOf(5f, 2f, 7f, 7f), floatArrayOf(6f, 1f, 7f, 8f), floatArrayOf(4f, 12f, 15f, 15f), floatArrayOf(7f, 2f, 8f, 4f), floatArrayOf(12f, 15f, 20f, 3f), floatArrayOf(5f, 3f, 6f, 6f), floatArrayOf(8f, 0.6f, 1.0f, 1.4f), floatArrayOf(16f, 0.5f, 0.5f, 16f), floatArrayOf(2f, 0.9f, 1.8f, 1.8f))
    private val shapeNow = FloatArray(4) { forms[0][it] }; private var formSpin = 0f; private val rad = FloatArray(361)
    private fun outline(k: FloatArray) { var top = 1e-6f; for (i in 0..360) { val a = i * TAU / 360; val b = k[0] * a / 4; val r = (abs(cos(b)).pow(k[2]) + abs(sin(b)).pow(k[3])).coerceAtLeast(1e-9f).pow(-1 / k[1]); rad[i] = min(r, 40f); top = max(top, rad[i]) }; for (i in 0..360) rad[i] /= top }
    private val mixedForm = FloatArray(361) { 0.5f }
    private fun gielis(dt: Float) {
        val aim = forms[Math.floorMod(beat / 8, forms.size)]; outline(aim); for (i in 0..360) mixedForm[i] += (rad[i] - mixedForm[i]) * min(1f, dt * 2.6f); formSpin += dt * (0.10f + 0.30f * m.loud + 0.7f * hit); val big = s * 0.47f
        light = true; glow(cx, cy, s * 0.6f, tone(0.5f), 0.12f + 0.14f * m.kick); light = false; e.add = true; val rings = 15
        for (g in rings downTo 0) { val q = fract(g / (rings + 1f) + clock * 0.045f); val l = m.level(q); val r = big * (0.06f + 1.25f * q.pow(1.2f)) * (1 + 0.06f * hit); val turn = formSpin + q * 1.6f * sin(clock * 0.21f); val c = tone(pong(q * 1.6f + clock * 0.02f)); val on = min(1f, q * 7) * min(1f, (1 - q) * 3.5f)
            // Between two outlines a sheet of colour, so the figure looks like stacked glass
            if (g % 2 == 0) { n = 0; for (i in 0 until 360 step 3) { val j = i + 3; val a = i * TAU / 360 + turn; val b = j * TAU / 360 + turn; val r0 = r * mixedForm[i]; val r1 = r * mixedForm[j]; val z = 0.80f; tri(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(b) * r1, cy + sin(b) * r1, cx + cos(b) * r1 * z, cy + sin(b) * r1 * z, fade(c, on * (0.14f + 0.34f * l)), fade(c, on * (0.14f + 0.34f * l)), fade(c, 0f)); tri(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(b) * r1 * z, cy + sin(b) * r1 * z, cx + cos(a) * r0 * z, cy + sin(a) * r0 * z, fade(c, on * (0.14f + 0.34f * l)), fade(c, 0f), fade(c, 0f)) }; paint() }
            n = 0; for (i in 0 until 360) { val a = i * TAU / 360 + turn; val z = r * mixedForm[i] * (1 + 0.05f * l * sin(i * 0.35f + clock * 6)); p(cx + cos(a) * z, cy + sin(a) * z) }; glowing(s * (0.0014f + 0.0038f * l + 0.0026f * m.kick), c, on * (0.45f + 0.55f * l), true) }
    }

    // ---- Rule 30, with its cousins 90 and 110 in between. New rows come with the music.

    private var cols = 0; private var rowsN = 0; private var cells = Array(0) { ByteArray(0) }; private var heat = Array(0) { FloatArray(0) }; private var topRow = 0; private var slide = 0f; private var rule = 30
    private fun wolfram(dt: Float) {
        val cell = max(5f, s / 80f); val c1 = (w / cell).toInt() + 3; val r1 = (h / cell).toInt() + 4
        if (c1 != cols || r1 != rowsN) { cols = c1; rowsN = r1; cells = Array(rowsN) { ByteArray(cols) }; heat = Array(rowsN) { FloatArray(cols) }; topRow = 0; cells[0][cols / 2] = 1; repeat(rowsN - 1) { grow() } }
        val now = intArrayOf(30, 30, 110, 30, 90, 30, 45)[Math.floorMod(beat / 32, 7)]; if (now != rule) { rule = now; cells[topRow].fill(0); cells[topRow][cols / 2] = 1; heat[topRow][cols / 2] = 1f }
        slide += dt * (3.0f + 11f * m.loud + 10f * hit); while (slide >= 1f) { slide -= 1f; grow() }; if (fresh) { val k = rnd.nextInt(cols); cells[topRow][k] = (1 - cells[topRow][k]).toByte(); for (i in -3..3) if (k + i in 0 until cols) heat[topRow][k + i] = 1f }
        n = 0; val x0 = (w - cols * cell) / 2; val inn = cell * 0.10f
        for (r in 0 until rowsN) { val row = Math.floorMod(topRow - r, rowsN); val y = h - (r - 0f) * cell - cell * slide; val age = r / rowsN.toFloat(); val l = m.level(1 - age); val wave = exp(-abs(age - (1 - m.kick)) * 11f) * m.kick
            for (c in 0 until cols) { val x = x0 + c * cell; val on = cells[row][c].toInt(); val z = heat[row][c]; if (z > 0.01f) heat[row][c] = z * (1 - min(1f, dt * 2.2f))
                if (on == 1) { val q = pong(c / cols.toFloat() * 1.3f + age * 0.8f + clock * 0.03f); val a = shade(q, 0.34f + 0.62f * l + 0.55f * wave + 0.4f * z); val b = blend(a, DARK, 0.30f); val g = inn * (1 - 0.6f * l); tri(x + g, y + g, x + cell - g, y + g, x + cell - g, y + cell - g, a, a, b); tri(x + g, y + g, x + cell - g, y + cell - g, x + g, y + cell - g, a, b, b) }
                else if ((r + c) % 2 == 0) { val b = shade(0.1f, 0.06f + 0.05f * l + 0.10f * wave); tri(x + cell * 0.42f, y + cell * 0.42f, x + cell * 0.58f, y + cell * 0.42f, x + cell * 0.5f, y + cell * 0.6f, b) }
                if (n > 90000) paint() } }
        paint(); light = true; glow(cx, h, w * 0.7f, tone(0.6f), 0.10f + 0.22f * m.kick); light = false
        // The rule itself, as eight little pictures. Left out where there is no room for them.
        if (h > s * 1.15f || w > s * 1.15f) { val u = s * 0.017f; val wide = u * 4.6f; val left = cx - wide * 4 + wide * 0.5f; val y = s * 0.13f; q(left - wide * 0.7f, y - u * 2.2f, left + wide * 7.7f, y - u * 2.2f, left + wide * 7.7f, y + u * 3.4f, left - wide * 0.7f, y + u * 3.4f, fade(DARK, 0.80f), fade(DARK, 0.80f)); for (k in 0 until 8) { val v = 7 - k; val x = left + k * wide; for (b in 0..2) { val on = (v shr (2 - b)) and 1; val c = if (on == 1) tone(0.8f) else blend(DARK, -1, 0.22f); val px1 = x + (b - 1) * u * 1.15f; q(px1 - u / 2, y - u / 2, px1 + u / 2, y - u / 2, px1 + u / 2, y + u / 2, px1 - u / 2, y + u / 2, c, c) }; val on = (rule shr v) and 1; val c = if (on == 1) blend(tone(0.3f), -1, 0.3f + 0.4f * hit) else blend(DARK, -1, 0.22f); q(x - u / 2, y + u * 0.75f, x + u / 2, y + u * 0.75f, x + u / 2, y + u * 1.75f, x - u / 2, y + u * 1.75f, c, c) } }
    }
    private fun grow() { val a = cells[topRow]; topRow = (topRow + 1) % rowsN; val b = cells[topRow]; val t = heat[topRow]; for (c in 0 until cols) { val v = (a[(c + cols - 1) % cols].toInt() shl 2) or (a[c].toInt() shl 1) or a[(c + 1) % cols].toInt(); b[c] = ((rule shr v) and 1).toByte(); t[c] = 0f } }

    // ---- The tree

    private class Leaf(var x: Float, var y: Float, var vx: Float, var vy: Float, val c: Float, val turn: Float) { var age = 0f }
    private val leaves = ArrayList<Leaf>(); private val tips = FloatArray(2 * 1100); private var tipN = 0; private var gust = 0f
    private fun pick(i: Int, k: Int) = fract(sin(i * 12.9898f + k * 78.233f) * 437.585f)
    private fun branch(x: Float, y: Float, a: Float, long: Float, thick: Float, deep: Int, id: Int) {
        // Every branch bends a little with the wind, thin ones more
        val bend = a + (0.012f + 0.010f * (9 - deep)) * (sin(clock * 1.3f + id * 0.7f + deep) * (0.5f + 1.6f * m.mid) + gust * 1.3f); val x1 = x + cos(bend) * long; val y1 = y + sin(bend) * long; val age = 1 - deep / 9f; val l = m.level(age)
        val bark = blend(blend(0xFF2B1C22.toInt(), tone(0.15f), 0.18f), tone(pong(age * 1.2f + 0.1f)), age * age * 0.75f); val lit = blend(bark, blend(tone(0.8f), -1, 0.3f), 0.22f + 0.40f * l * age)
        val d = hypot(x1 - x, y1 - y) + 1e-3f; val u = -(y1 - y) / d; val v = (x1 - x) / d; val r0 = thick / 2; val r1 = thick * 0.36f; val dim = blend(bark, DARK, 0.45f)
        q(x - u * r0, y - v * r0, x1 - u * r1, y1 - v * r1, x1 + u * r1 * 0.2f, y1 + v * r1 * 0.2f, x + u * r0 * 0.2f, y + v * r0 * 0.2f, lit, bark); q(x + u * r0 * 0.2f, y + v * r0 * 0.2f, x1 + u * r1 * 0.2f, y1 + v * r1 * 0.2f, x1 + u * r1, y1 + v * r1, x + u * r0, y + v * r0, bark, dim); if (thick > 2f) { rim(x - u * r0, y - v * r0, x1 - u * r1, y1 - v * r1, x, y, lit); rim(x + u * r0, y + v * r0, x1 + u * r1, y1 + v * r1, x, y, dim) }
        if (deep == 0) { if (tipN < tips.size - 2) { tips[tipN++] = x1; tips[tipN++] = y1 }; return }
        val open = 0.36f + 0.16f * pick(id, 1) + 0.05f * m.bass; val lean = (pick(id, 2) - 0.5f) * 0.30f; branch(x1, y1, a - open + lean, long * (0.70f + 0.12f * pick(id, 3)), thick * 0.70f, deep - 1, id * 2); branch(x1, y1, a + open + lean, long * (0.68f + 0.12f * pick(id, 4)), thick * 0.68f, deep - 1, id * 2 + 1)
        if (deep in 4..6 && pick(id, 5) > 0.5f) branch(mixed(x, x1, 0.7f), mixed(y, y1, 0.7f), a + (if (id % 2 == 0) 0.75f else -0.75f), long * 0.55f, thick * 0.42f, deep - 3, id * 2 + 77)
    }
    private fun tree(dt: Float) {
        gust += ((if (hit > 0.5f) (if (beat % 2 == 0) 0.9f else -0.9f) else 0f) - gust) * min(1f, dt * 5f); val ground = h * (if (h > w) 0.86f else 0.90f); val tall = min(h * 0.200f, w * (if (h > w) 0.285f else 0.12f)) * 1.0f
        // Dusk, a moon, and hills
        q(0f, 0f, w, 0f, w, ground, 0f, ground, blend(DARK, tone(0.0f), 0.05f), blend(DARK, tone(0.35f), 0.34f + 0.10f * m.loud)); q(0f, ground, w, ground, w, h, 0f, h, blend(DARK, tone(0.35f), 0.12f), blend(DARK, 0xFF000000.toInt(), 0.5f)); val mx = cx + s * 0.06f; val my = ground - tall * 2.55f; val mr = s * 0.30f * (1 + 0.03f * m.kick)
        light = true; glow(mx, my, mr * 2.6f, tone(0.7f), 0.26f + 0.16f * m.kick); light = false; oval(mx, my, mr, mr, 0f, blend(tone(0.75f), -1, 0.62f), blend(tone(0.6f), -1, 0.30f), 0.1f)
        light = true; for (i in 0 until 60) glow(fract(i * 0.618f) * w, fract(i * 0.377f + 0.2f) * ground * 0.8f, s * 0.006f, -1, 0.15f + 0.6f * m.level(fract(i * 0.29f))); light = false
        for (k in 0..2) { var ox = 0f; var oy = 0f; for (i in 0..40) { val x = i * w / 40; val y = ground - s * (0.10f - 0.035f * k) * (0.5f + 0.5f * sin(i * 0.23f + k * 2.1f) * cos(i * 0.11f + k)) + s * 0.02f * k; if (i > 0) q(ox, oy, x, y, x, h, ox, h, blend(blend(DARK, tone(0.35f), 0.30f - 0.09f * k), DARK, 0.1f), DARK); ox = x; oy = y } }
        tipN = 0; branch(cx, ground + s * 0.03f, -TAU / 4, tall, s * 0.050f, 9, 1); for (k in 0 until 7) { val a = -TAU / 4 + (k - 3) * 0.42f; val x = cx + (k - 3) * s * 0.012f; q(x - s * 0.012f, ground - s * 0.03f, x + s * 0.012f, ground - s * 0.03f, x + cos(a) * s * 0.07f + s * 0.004f, ground + s * 0.045f, x + cos(a) * s * 0.07f - s * 0.004f, ground + s * 0.045f, 0xFF2B1C22.toInt(), 0xFF140D14.toInt()) }
        // Blossom at the ends of the twigs: each opens with its own part of the music
        for (i in 0 until tipN step 2) { val l = m.level(pick(i, 1)); val r = s * (0.0065f + 0.011f * l + 0.007f * hit * pick(i, 2)); val c = blend(tone(0.45f + 0.55f * pick(i, 3)), -1, 0.15f + 0.35f * l); val x = tips[i]; val y = tips[i + 1]; for (k in 0 until 5) { val a = k * TAU / 5 + i; val b = a + 0.62f; q(x, y, x + cos(a - 0.3f) * r * 0.7f, y + sin(a - 0.3f) * r * 0.7f, x + cos(a) * r, y + sin(a) * r, x + cos(b - 0.3f) * r * 0.7f, y + sin(b - 0.3f) * r * 0.7f, blend(c, -1, 0.3f), fade(c, 0.92f)) } }
        light = true; for (i in 0 until tipN step 6) glow(tips[i], tips[i + 1], s * (0.030f + 0.03f * hit), tone(0.6f), 0.07f + 0.14f * m.level(pick(i, 1)) + 0.10f * hit); light = false
        if (fresh && tipN > 8) repeat(16) { val i = rnd.nextInt(tipN / 2) * 2; leaves += Leaf(tips[i], tips[i + 1], (rnd.nextFloat() - 0.4f) * s * 0.10f, s * 0.02f, 0.45f + 0.55f * rnd.nextFloat(), rnd.nextFloat() * 6) }
        for (l in leaves) { l.age += dt; if (l.y < ground + s * 0.06f * fract(l.turn)) { l.x += (l.vx + s * 0.05f * sin(clock * 2 + l.turn * 3) + gust * s * 0.10f) * dt; l.y += (l.vy + s * 0.055f) * dt }; val r = s * 0.010f; val a = l.turn + sin(clock * 3 + l.turn) * 1.2f; val f = 0.35f + 0.65f * abs(sin(clock * 2.3f + l.turn)); val c = fade(tone(l.c), min(1f, (9f - l.age) * 0.5f)); val ux = cos(a) * r; val uy = sin(a) * r; q(l.x - ux, l.y - uy, l.x - uy * f * 0.6f, l.y + ux * f * 0.6f, l.x + ux, l.y + uy, l.x + uy * f * 0.6f, l.y - ux * f * 0.6f, blend(c, -1, 0.25f), c) }
        leaves.removeAll { it.age > 9f }; while (leaves.size > 260) leaves.removeAt(0)
    }
}
