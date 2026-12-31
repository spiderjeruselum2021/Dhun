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

/* Flat figures that draw themselves: roses, the superformula, Rule 30, and a tree that repeats itself. */

class CurveStage(private val rnd: Random) : Space() {
    private var clock = 0f; private val tempo = Tempo(2f); private var hit = 0f; private var beat = 0; private var fresh = false; private var gap = 0.5f

    private val grove by lazy { Grove(rnd) }
    private val revival by lazy { RevivalStage(rnd) }
    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (style == VizStyle.Tree) return grove.draw(easel, mood, colours)
        if (style == VizStyle.Rose) return revival.draw(style, easel, mood, colours)
        if (!begin(easel, mood, colours)) return
        if (style == VizStyle.Gielis) { air(); breathe() }
        light = false; val dt = min(0.05f, m.dt); clock += dt; hit = max(0f, hit - dt * 2.2f); fresh = false; tempo.step(dt, m.soon) { hit = 1f; beat++; fresh = true }; gap = tempo.gap
        when (style) { VizStyle.Gielis -> gielis(dt); else -> wolfram(dt) }
        light = false; unfilm(); e.add = false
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
        val cell = max(5f, s / 44f); val c1 = (w / cell).toInt() + 3; val r1 = (h / cell).toInt() + 4
        if (c1 != cols || r1 != rowsN) { cols = c1; rowsN = r1; cells = Array(rowsN) { ByteArray(cols) }; heat = Array(rowsN) { FloatArray(cols) }; topRow = 0; cells[0][cols / 2] = 1; repeat(rowsN - 1) { grow() } }
        val now = intArrayOf(30, 30, 110, 30, 90, 30, 45)[Math.floorMod(beat / 32, 7)]; if (now != rule) { rule = now; cells[topRow].fill(0); cells[topRow][cols / 2] = 1; heat[topRow][cols / 2] = 1f }
        slide += dt * (3.0f + 11f * m.loud + 10f * hit); while (slide >= 1f) { slide -= 1f; grow() }; if (fresh) { val k = rnd.nextInt(cols); cells[topRow][k] = (1 - cells[topRow][k]).toByte(); for (i in -3..3) if (k + i in 0 until cols) heat[topRow][k + i] = 1f }
        n = 0; val x0 = (w - cols * cell) / 2; val inn = cell * 0.10f
        for (r in 0 until rowsN) { val row = Math.floorMod(topRow - r, rowsN); val y = h - (r - 0f) * cell - cell * slide; val age = r / rowsN.toFloat(); val l = m.level(1 - age); val wave = exp(-abs(age - (1 - m.kick)) * 11f) * m.kick
            for (c in 0 until cols) { val x = x0 + c * cell; val on = cells[row][c].toInt(); val z = heat[row][c]; if (z > 0.01f) heat[row][c] = z * (1 - min(1f, dt * 2.2f))
                if (on == 1) { val q = pong(c / cols.toFloat() * 1.3f + age * 0.8f + clock * 0.03f); val young = exp(-age * 9f); val a = shade(q, (0.30f + 0.55f * l) * (1 - 0.62f * age) + 0.55f * wave + 0.4f * z + 0.65f * young); val b = blend(a, DARK, 0.30f); val g = inn * (1 - 0.6f * l); tri(x + g, y + g, x + cell - g, y + g, x + cell - g, y + cell - g, a, a, b); tri(x + g, y + g, x + cell - g, y + cell - g, x + g, y + cell - g, a, b, b) }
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
}
