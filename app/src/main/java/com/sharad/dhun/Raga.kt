package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/* Pictures of the music itself: its notes as a mandala, its harmony on the circle of fifths, its beats on a wheel, and a whole song in one disc. */

/** The chord that fits the twelve [notes] best: 0 to 11 for major, from C, 12 to 23 for minor, or -1 when nothing fits. */
fun chordOf(notes: FloatArray): Int {
    var sum = 0f; for (v in notes) sum += v; if (sum < 0.6f) return -1
    var best = -1; var top = 0f
    for (k in 0 until 24) { val r = k % 12; val third = if (k < 12) 4 else 3; val fit = (notes[r] * 1.1f + notes[(r + third) % 12] + notes[(r + 7) % 12]) - 0.45f * (sum - notes[r] - notes[(r + third) % 12] - notes[(r + 7) % 12]) / 3; if (notes[r] > 0.15f && notes[(r + 7) % 12] + notes[(r + third) % 12] > 0.3f && fit > top) { top = fit; best = k } }
    return if (top > 0.8f) best else -1
}

class MusicStage : Space() {
    private var clock = 0f; private val tempo = Tempo(2f); private var hit = 0f; private var beat = -1; private var home = 0f; private var spin = 0f

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; hit = max(0f, hit - dt * 2.4f); tempo.step(dt, m.soon) { hit = 1f; beat++ }; spin += dt * (0.05f + 0.16f * m.loud)
        when (style) { VizStyle.Raga -> raga(dt); VizStyle.Fifths -> fifths(dt); VizStyle.Tala -> tala(dt); else -> print(dt) }
        light = false; pour(); e.add = false
    }
    private fun back(c: Int) { light = true; for (i in 0 until 60) glow(fract(i * 0.618f + 0.1f) * w, fract(i * 0.377f + 0.07f * i) * h, s * (0.004f + 0.003f * fract(i * 0.7f)), -1, 0.15f + 0.45f * m.level(fract(i * 0.29f))); glow(cx, cy, s * 0.72f, c, 0.14f + 0.10f * m.kick)
        // Rings of beads fill the rest of the screen and carry each beat outwards
        var r = s * 0.60f; var k = 0; while (r < far * 1.05f) { val l = m.level(k * s * 0.062f / max(s * 0.2f, far - s * 0.62f)); val many = (r / s * 58).toInt(); val wave = exp(-abs((r - s * 0.5f) / (far - s * 0.4f) - (1 - hit)) * 7f) * hit; for (i in 0 until many) { val a = i * TAU / many + spin * (if (k % 2 == 0) 0.25f else -0.25f); val x = cx + cos(a) * r; val y = cy + sin(a) * r; if (x < 0 || y < 0 || x > w || y > h) continue; val big = s * (0.003f + 0.026f * l + 0.012f * wave) * (if (i % 4 == 0) 1.6f else 1f); glow(x, y, big, tone(pong(k * 0.17f + i / many.toFloat() * 2)), 0.06f + 0.94f * l + 0.5f * wave) }; r += s * 0.062f; k++ }
        light = false }
    private fun ring(r: Float, wide: Float, c: Int, k: Int = 120) { n = 0; for (i in 0 until k) { val a = i * TAU / k; p(cx + cos(a) * r, cy + sin(a) * r) }; line(wide, c, true) }

    /** One petal, pointing outwards from the middle: from [r0] to [r1], [half] wide as an angle. */
    private fun petal(a: Float, r0: Float, r1: Float, half: Float, c: Int, on: Float, edge: Int) {
        val k = 12; var ox = 0f; var oy = 0f; var px = 0f; var py = 0f; val ca = cos(a); val sa = sin(a); val mid = (r0 + r1) / 2
        for (i in 0..k) { val t = i / k.toFloat(); val r = mixed(r0, r1, t); val b = half * sin(PI.toFloat() * t.pow(0.80f)).coerceAtLeast(0f) * (1 - 0.18f * t) * mid; val x = cx + ca * r - sa * b; val y = cy + sa * r + ca * b; val x2 = cx + ca * r + sa * b; val y2 = cy + sa * r - ca * b; val mx = cx + ca * r; val my = cy + sa * r
            if (i > 0) { val u = (i - 1) / k.toFloat(); val r2 = mixed(r0, r1, u); val nx = cx + ca * r2; val ny = cy + sa * r2; val a0 = fade(blend(c, -1, 0.10f + 0.30f * t), on * 0.95f); val a1 = fade(blend(c, DARK, 0.35f), on * 0.75f); q(nx, ny, mx, my, x, y, ox, oy, a0, a1); q(nx, ny, mx, my, x2, y2, px, py, a0, a1); bar(ox, oy, x, y, s * 0.0024f, fade(edge, on)); bar(px, py, x2, y2, s * 0.0024f, fade(edge, on)) }; ox = x; oy = y; px = x2; py = y2 }
    }

    // ---- The raga mandala

    private val swaras = arrayOf("Sa", "re", "Re", "ga", "Ga", "Ma", "ma", "Pa", "dha", "Dha", "ni", "Ni"); private val worn = FloatArray(12); private val waves = ArrayList<FloatArray>()
    private fun raga(dt: Float) {
        // Sa stands at the top. When the resting note changes the whole circle turns, slowly.
        var off = m.home - home; off -= 12 * floor((off + 6) / 12); home += off * min(1f, dt * 1.2f); back(tone(0.4f)); val big = min(s * 0.47f, s * 0.47f); fun note(i: Int) = m.notes[Math.floorMod(i + m.home, 12)]
        for (i in 0 until 12) { worn[i] += (note(i) - worn[i]) * min(1f, dt * 0.35f); if (note(i) > 0.75f && waves.none { it[0].toInt() == i && it[1] < 0.35f }) waves += floatArrayOf(i.toFloat(), 0f) }
        for (v in waves) v[1] += dt * 0.55f; waves.removeAll { it[1] > 1f }
        // Outer lace: small petals and beads that turn against each other
        for (lap in 0..1) { val many = if (lap == 0) 48 else 36; val r0 = big * (if (lap == 0) 0.94f else 0.84f); for (i in 0 until many) { val a = i * TAU / many + spin * (if (lap == 0) 0.35f else -0.5f); val l = m.level(abs(fract(i / many.toFloat()) * 2 - 1)); petal(a, r0, r0 * (1.05f + 0.13f * l + 0.03f * hit), 0.045f, tone(pong(i * 0.08f + lap * 0.4f + clock * 0.03f)), 0.35f + 0.5f * l, blend(tone(0.8f), -1, 0.3f)) } }
        ring(big * 0.93f, s * 0.0035f, fade(blend(tone(0.8f), -1, 0.35f), 0.75f)); ring(big * 0.82f, s * 0.0022f, fade(tone(0.6f), 0.6f))
        light = true; for (i in 0 until 72) { val a = i * TAU / 72 - spin * 0.2f; val l = m.level(fract(i / 24f)); glow(cx + cos(a) * big * 0.875f, cy + sin(a) * big * 0.875f, s * (0.006f + 0.010f * l), tone(pong(i * 0.06f)), 0.35f + 0.6f * l) }; light = false
        // The twelve notes as petals in three layers. Those used often in this song stay a little open.
        for (lay in 0..2) for (i in 0 until 12) { val a = -TAU / 4 + (i + home - m.home + (if (off > 0) 0f else 0f)) * TAU / 12 * 1f; val v = note(i); val c = tone(pong(i / 12f * 2)); val open = 0.30f + 0.25f * worn[i] + 0.45f * v; val r1 = big * (floatArrayOf(0.80f, 0.60f, 0.40f)[lay]) * (0.62f + 0.42f * open) ; petal(a + (if (lay == 1) TAU / 24 else 0f), big * 0.10f, r1, floatArrayOf(0.30f, 0.27f, 0.32f)[lay] * (0.75f + 0.35f * v), blend(c, DARK, 0.42f - 0.40f * v + 0.08f * lay), 0.55f + 0.45f * v, blend(c, -1, 0.25f + 0.5f * v)) }
        light = true; for (v in waves) { val i = v[0].toInt(); val a = -TAU / 4 + i * TAU / 12; val r = big * (0.45f + 0.75f * v[1]); val on = (1 - v[1]).pow(1.5f); val c = tone(pong(i / 12f * 2)); for (k in -4..4) glow(cx + cos(a + k * 0.045f) * r, cy + sin(a + k * 0.045f) * r, s * 0.030f, c, on * 0.35f * (1 - abs(k) / 5f)) }; light = false
        // Names of the notes, bright while they sound
        for (i in 0 until 12) { val a = -TAU / 4 + (i + home - m.home) * TAU / 12; val v = note(i); val r = big * 0.70f; val tall = s * (0.030f + 0.012f * v); if (v > 0.05f || worn[i] > 0.12f || i == 0) words(swaras[i], cx + cos(a) * r, cy + sin(a) * r, tall, fade(-1, 0.40f + 0.60f * v), true) }
        // The heart, which beats
        val heart = big * (0.115f + 0.030f * hit + 0.02f * m.bass); light = true; glow(cx, cy, heart * 3.4f, tone(0.9f), 0.40f + 0.35f * hit); light = false; for (i in 0 until 16) petal(i * TAU / 16 + spin, heart * 0.25f, heart * 1.45f, 0.20f, tone(pong(i / 8f)), 0.9f, blend(tone(0.9f), -1, 0.5f)); oval(cx, cy, heart * 0.55f, heart * 0.55f, 0f, blend(tone(0.9f), -1, 0.6f), tone(0.6f)); words(swaras[0], cx, cy, heart * 0.62f, fade(DARK, 0.9f), true)
    }

    // ---- The circle of fifths

    private val keys = arrayOf("C", "D♭", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B"); private var chord = -1; private var held = 0f; private var guess = -1; private val lit = FloatArray(24); private val corners = Array(3) { floatArrayOf(0f, 0f) }; private var webOn = 0f
    private fun fifths(dt: Float) {
        back(tone(0.35f)); val now = chordOf(m.notes); if (now == guess) held += dt else { guess = now; held = 0f }; if (held > 0.12f && now >= 0) chord = now; val r2 = s * 0.455f; val r1 = s * 0.350f; val r0 = s * 0.245f; fun place(k: Int) = -TAU / 4 + (k * 7 % 12) * TAU / 12
        for (k in 0 until 24) lit[k] += ((if (k == chord && now >= 0) 1f else 0f) - lit[k]) * min(1f, dt * 9f)
        for (i in 0 until 12) for (minor in 0..1) {
            // Twelve major keys outside, and inside each its relative minor, three half steps below
            val key = if (minor == 0) i else (i + 9) % 12; val a = place(i); val half = TAU / 24 * 0.94f; val v = m.notes[key]; val on = lit[key + 12 * minor]; val push = s * 0.016f * on * (1 + 0.6f * hit); val a0 = (if (minor == 0) r1 else r0) + push; val a1 = (if (minor == 0) r2 else r1 - s * 0.006f) + push; val base = tone(pong((i * 7 % 12) / 6f)); val c0 = blend(blend(DARK, base, (if (minor == 0) 0.30f else 0.20f) + 0.45f * v + 0.4f * on), -1, 0.45f * on); val c1 = blend(DARK, c0, 0.70f)
            for (j in 0 until 8) { val b0 = a - half + 2 * half * j / 8; val b1 = a - half + 2 * half * (j + 1) / 8; q(cx + cos(b0) * a1, cy + sin(b0) * a1, cx + cos(b1) * a1, cy + sin(b1) * a1, cx + cos(b1) * a0, cy + sin(b1) * a0, cx + cos(b0) * a0, cy + sin(b0) * a0, c0, c1) }
            n = 0; for (j in 0..8) { val b = a - half + 2 * half * j / 8; p(cx + cos(b) * a1, cy + sin(b) * a1) }; for (j in 8 downTo 0) { val b = a - half + 2 * half * j / 8; p(cx + cos(b) * a0, cy + sin(b) * a0) }; line(s * 0.0022f, fade(blend(base, -1, 0.3f + 0.5f * on), 0.55f + 0.45f * on), true)
            val r = (a0 + a1) / 2; words(keys[key] + (if (minor == 1) "m" else ""), cx + cos(a) * r, cy + sin(a) * r, s * (if (minor == 0) 0.048f else 0.032f) * (1 + 0.25f * on), fade(-1, 0.65f + 0.35f * max(on, v)), false)
        }
        // How loud each note is, outside the ring
        light = true; for (i in 0 until 12) { val a = place(i); val v = m.notes[i]; for (j in -3..3) { val b = a + j * TAU / 110; val l = v * (1 - abs(j) * 0.16f); val z = r2 + s * 0.018f; bar(cx + cos(b) * z, cy + sin(b) * z, cx + cos(b) * (z + s * 0.10f * l + s * 0.004f), cy + sin(b) * (z + s * 0.10f * l + s * 0.004f), s * 0.007f, fade(tone(pong((i * 7 % 12) / 6f)), 0.35f + 0.65f * l)) } }; light = false
        // The whole sound runs round the outside, from bass at the bottom to treble at the top
        light = true; for (i in 0 until 144) { val a = TAU / 4 + i * TAU / 144; val l = m.level(1 - abs(i / 72f - 1)); val z = r2 + s * 0.022f; streak(cx + cos(a) * (z + s * 0.24f * l), cy + sin(a) * (z + s * 0.24f * l), cx + cos(a) * z, cy + sin(a) * z, s * 0.0040f, blend(tone(pong(i / 72f)), -1, 0.25f * l), 0.15f + 0.75f * l) }
        // Inside it, nine rings swell from the middle outwards, each with its own part of the sound
        for (k in 0 until 9) { val l = m.level(k / 8f); n = 0; for (i in 0 until 90) { val a = i * TAU / 90; val z = r0 * (0.16f + 0.088f * k); p(cx + cos(a) * z, cy + sin(a) * z) }; line(s * (0.0012f + 0.017f * l), fade(tone(k / 8f), 0.08f + 0.42f * l), true) }; light = false
        // Threads between the notes that sound together, thicker for a better match
        e.add = true; for (i in 0 until 12) for (j in i + 1 until 12) { val v = min(m.notes[i], m.notes[j]); if (v < 0.22f) continue; val step = (j - i).let { min(it, 12 - it) }; val sweet = floatArrayOf(0f, 0.15f, 0.30f, 0.65f, 0.75f, 1f, 0.12f)[step]; val a = place(i); val b = place(j); val z = r0 * 0.965f; val x0 = cx + cos(a) * z; val y0 = cy + sin(a) * z; val x1 = cx + cos(b) * z; val y1 = cy + sin(b) * z; n = 0; for (k in 0..18) { val t = k / 18f; val u = 1 - t; p(u * u * x0 + 2 * u * t * cx + t * t * x1, u * u * y0 + 2 * u * t * cy + t * t * y1) }; glowing(s * (0.0012f + 0.0045f * sweet * v), blend(tone(pong((i * 7 % 12) / 6f)), tone(pong((j * 7 % 12) / 6f)), 0.5f), v * (0.25f + 0.75f * sweet)) }; e.add = false
        // The chord as a triangle whose corners glide
        webOn += ((if (now >= 0 && chord >= 0) 1f else 0f) - webOn) * min(1f, dt * 5f); if (chord >= 0) { val root = chord % 12; val third = if (chord < 12) 4 else 3; val set = intArrayOf(root, (root + third) % 12, (root + 7) % 12); for (k in 0..2) { val a = place(set[k]); corners[k][0] += (cos(a) * r0 * 0.90f - corners[k][0]) * min(1f, dt * 8f); corners[k][1] += (sin(a) * r0 * 0.90f - corners[k][1]) * min(1f, dt * 8f) }
            val c = tone(pong((root * 7 % 12) / 6f)); n = 0; tri(cx + corners[0][0], cy + corners[0][1], cx + corners[1][0], cy + corners[1][1], cx + corners[2][0], cy + corners[2][1], fade(c, 0.40f * webOn), fade(c, 0.12f * webOn), fade(c, 0.20f * webOn)); paint(); e.add = true; for (k in 0..2) p(cx + corners[k][0], cy + corners[k][1]); glowing(s * (0.004f + 0.003f * hit), blend(c, -1, 0.3f), 0.9f * webOn, true); e.add = false
            light = true; for (k in 0..2) glow(cx + corners[k][0], cy + corners[k][1], s * (0.035f + 0.03f * hit), -1, 0.6f * webOn); light = false; words(keys[root] + (if (chord < 12) " major" else " minor"), cx, cy, s * 0.060f, fade(-1, 0.35f + 0.65f * webOn), false) }
    }

    // ---- Teentaal

    private val bols = "Dha Dhin Dhin Dha Dha Dhin Dhin Dha Dha Tin Tin Ta Ta Dhin Dhin Dha".split(' '); private var hand = 0f
    private fun tala(dt: Float) {
        val at = Math.floorMod(max(0, beat), 16); val aim = max(0, beat).toFloat(); hand += (aim - hand) * min(1f, dt * 16f); if (aim - hand > 3) hand = aim; back(tone(if (at in 8..11) 0.1f else 0.45f)); val r = s * 0.370f; val turn = -TAU / 4
        // Four parts of four beats. The third is the empty one, shown by an open hand.
        for (k in 0 until 4) { val a = turn + (k * 4 - 0.5f) * TAU / 16; val b = a + 4 * TAU / 16; val on = if (at / 4 == k) 1f else 0f; val c = tone(floatArrayOf(0f, 0.45f, 0.15f, 0.9f)[k]); n = 0; for (j in 0 until 24) { val u = mixed(a, b, j / 24f); val v = mixed(a, b, (j + 1) / 24f); val i0 = s * 0.10f; val i1 = r * (0.80f + 0.02f * hit * on); val o0 = fade(c, 0.04f + 0.06f * on); val o1 = fade(c, (if (k == 2) 0.10f else 0.20f) + (0.24f + 0.25f * hit) * on); tri(cx + cos(u) * i0, cy + sin(u) * i0, cx + cos(u) * i1, cy + sin(u) * i1, cx + cos(v) * i1, cy + sin(v) * i1, o0, o1, o1); tri(cx + cos(u) * i0, cy + sin(u) * i0, cx + cos(v) * i1, cy + sin(v) * i1, cx + cos(v) * i0, cy + sin(v) * i0, o0, o1, o0) }; paint(); val mark = arrayOf("×", "2", "0", "3")[k]; val mid = (a + b) / 2; words(mark, cx + cos(mid) * r * 0.55f, cy + sin(mid) * r * 0.55f, s * (0.075f + 0.02f * hit * on), fade(blend(c, -1, 0.5f), 0.35f + 0.6f * on), false); bar(cx + cos(a) * s * 0.11f, cy + sin(a) * s * 0.11f, cx + cos(a) * r * 0.82f, cy + sin(a) * r * 0.82f, s * 0.0025f, fade(-1, 0.25f)) }
        ring(r * 0.83f, s * 0.003f, fade(-1, 0.30f)); ring(r * 1.17f, s * 0.003f, fade(-1, 0.30f))
        // The sound itself runs round the rim
        light = true; for (i in 0 until 128) { val a = turn + i * TAU / 128; val l = m.level(1 - abs(fract(i / 64f + 0.5f) * 2 - 1)); val z = r * 1.19f; bar(cx + cos(a) * z, cy + sin(a) * z, cx + cos(a) * (z + s * (0.003f + 0.21f * l)), cy + sin(a) * (z + s * (0.003f + 0.21f * l)), s * 0.010f, fade(tone(pong(i / 32f)), 0.25f + 0.65f * l)) }
        // Within the wheel the skin of a great drum trembles: rings from low notes in the middle to high ones at its edge
        for (k in 0 until 11) { val l = m.level(k / 10f); val z = r * (0.31f + 0.050f * k); n = 0; for (i in 0 until 96) { val a = i * TAU / 96; val v = z + s * 0.016f * l * sin(a * (6 + k) + clock * 7f); p(cx + cos(a) * v, cy + sin(a) * v) }; line(s * (0.0010f + 0.013f * l), fade(tone(k / 10f), 0.06f + 0.44f * l), true) }; light = false
        // Sixteen drum heads
        for (i in 0 until 16) { val a = turn + i * TAU / 16; val on = if (i == at) hit else 0f; val past = fract((at - i) / 16f) ; val tail = exp(-past * 9f); val x = cx + cos(a) * r; val y = cy + sin(a) * r; val open = bols[i].startsWith("T"); val c = tone(floatArrayOf(0f, 0.45f, 0.15f, 0.9f)[i / 4]); val z = s * (0.047f + 0.016f * on); if (on > 0.02f || tail > 0.3f) { light = true; glow(x, y, z * (2.0f + 1.4f * on), c, 0.75f * max(on, tail * 0.35f)); light = false }
            oval(x, y, z, z, 0f, blend(blend(0xFFF2E3C8.toInt(), DARK, 0.45f - 0.45f * max(on, tail * 0.6f)), c, 0.18f), blend(c, DARK, 0.35f), 0.15f); if (!open) oval(x, y, z * 0.46f, z * 0.46f, 0f, 0xFF1A1216.toInt(), 0xFF2E2226.toInt(), 0.1f) else { n = 0; for (j in 0 until 24) { val b = j * TAU / 24; p(x + cos(b) * z * 0.46f, y + sin(b) * z * 0.46f) }; line(s * 0.003f, fade(DARK, 0.7f), true) }
            if (on > 0.02f) { e.add = true; n = 0; for (j in 0 until 32) { val b = j * TAU / 32; p(x + cos(b) * z * (1 + 1.3f * (1 - on)), y + sin(b) * z * (1 + 1.3f * (1 - on))) }; line(s * 0.004f, fade(c, on), true); e.add = false }
            words(bols[i], cx + cos(a) * r * 1.0f, y + z * 1.34f, s * 0.026f, fade(-1, 0.55f + 0.45f * max(on, tail * 0.5f)), false) }
        // The hand that goes round, and what is played now
        val a = turn + hand * TAU / 16; light = true; for (i in 0..10) glow(cx + cos(a - i * 0.03f) * r * 0.80f, cy + sin(a - i * 0.03f) * r * 0.80f, s * 0.03f * (1 - i / 14f), -1, 0.5f * (1 - i / 11f)); light = false; oval(cx, cy, s * (0.105f + 0.012f * hit), s * (0.105f + 0.012f * hit), 0f, blend(DARK, tone(0.5f), 0.35f + 0.3f * hit), blend(DARK, tone(0.5f), 0.15f)); words(if (beat < 0) "…" else bols[at], cx, cy - s * 0.012f, s * (0.058f + 0.010f * hit), -1, true); if (beat >= 0) words("${at + 1}", cx, cy + s * 0.050f, s * 0.028f, fade(-1, 0.65f), false)
    }

    // ---- The fingerprint of a song

    private val turns = 3; private val per = 200; private val bands = 9; private val kept = FloatArray(turns * per * bands); private val hits = FloatArray(turns * per); private var laid = 0; private var since = 0f; private val sum = FloatArray(9); private var sumN = 0; private var sumHit = 0f; private var silent = 0f
    private fun print(dt: Float) {
        // The disc holds the whole song: its three laps are exactly as long as the music. When the length is not known, a step takes 0.4 seconds. A long silence starts a new one.
        val step1 = if (m.length > 40f) m.length / (turns * per) else 0.4f; silent = if (m.loud < 0.02f) silent + dt else 0f; if (silent > 1.2f && laid > 0) { laid = 0; kept.fill(0f); hits.fill(0f); silent = 0f }
        if (m.loud > 0.02f) { since += dt; sumN++; for (b in 0 until bands) sum[b] += m.level(b / (bands - 1f)); sumHit = max(sumHit, hit); if (since >= step1) { val k = laid % (turns * per); for (b in 0 until bands) { kept[k * bands + b] = sum[b] / sumN; sum[b] = 0f }; hits[k] = sumHit; sumHit = 0f; sumN = 0; since = 0f; laid++ } }
        air(); val r0 = s * 0.085f; val empty = s * 0.122f / 7f; for (k in 0 until 21) ring(r0 + empty * k, s * 0.0011f, fade(tone(k / 20f), 0.10f + 0.10f * m.level(k / 20f))); val lane = s * 0.122f; val turn = -TAU / 4 + spin * 0.25f; n = 0; val total = min(laid, turns * per)
        // The part that is still to come shimmers faintly with the sound of this moment, until the song writes over it
        val wide1 = 6; for (g in (total + wide1 - 1) / wide1 until turns * per / wide1) { val k = g * wide1; val a = turn + k * TAU / per; val b = a + TAU / per * wide1 * 0.86f; val base = r0 + lane * (k / per + (k % per) / per.toFloat()); val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b)
            for (j in 0 until bands step 2) { val some = fract(sin(g * 12.99f + j * 78.23f) * 437.58f); val v = m.level(j / (bands - 1f)) * (0.35f + 0.65f * some); if (v < 0.10f) continue; val i0 = base + lane * 0.90f * j / bands; val i1 = i0 + lane * 1.80f / bands * (0.25f + 0.55f * v); val c = fade(tone(pong(j / (bands - 1f) * 0.8f + k / 900f)), 0.10f + 0.34f * v); tri(cx + ca * i0, cy + sa * i0, cx + ca * i1, cy + sa * i1, cx + cb * i1, cy + sb * i1, c); tri(cx + ca * i0, cy + sa * i0, cx + cb * i1, cy + sb * i1, cx + cb * i0, cy + sb * i0, c) }
            if (n > 88000) paint() }
        for (k in 0 until total) { val lap = k / per; val a = turn + k * TAU / per; val b = a + TAU / per * 0.94f; val base = r0 + lane * (lap + (k % per) / per.toFloat()); val fresh = exp(-Math.floorMod(laid - 1 - k, turns * per) * 0.10f); val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b)
            for (j in 0 until bands) { val v = kept[k * bands + j]; if (v < 0.06f) continue; val now = m.level(j / (bands - 1f)); val i0 = base + lane * 0.90f * j / bands; val i1 = i0 + lane * 0.90f / bands * (0.35f + 0.65f * v) * (1 + 0.9f * fresh); val c = blend(shade(pong(j / (bands - 1f) * 0.8f + lap * 0.23f + k / 900f), 0.10f + 0.50f * v + 0.95f * now * v), -1, 0.65f * fresh + 0.55f * now * v); tri(cx + ca * i0, cy + sa * i0, cx + ca * i1, cy + sa * i1, cx + cb * i1, cy + sb * i1, c); tri(cx + ca * i0, cy + sa * i0, cx + cb * i1, cy + sb * i1, cx + cb * i0, cy + sb * i0, c) }
            if (n > 88000) paint() }
        paint(); for (k in 0..3) ring(r0 + lane * k, s * 0.0016f, fade(tone(k / 3f), 0.22f)); light = true
        // Where the song is now, and its sound rising from the edge
        if (total > 0) { val k = (laid - 1) % (turns * per); val a = turn + (k + since / step1) * TAU / per; val base = r0 + lane * (k / per + (k % per) / per.toFloat()); for (j in 0 until 12) { val z = base + lane * j / 12f; glow(cx + cos(a) * z, cy + sin(a) * z, s * (0.018f + 0.03f * m.level(j / 11f)), tone(j / 11f), 0.6f) } }
        val rim1 = s * 0.468f; for (i in 0 until 160) { val a = turn + i * TAU / 160; val l = m.level(abs(fract(i / 80f) * 2 - 1)); bar(cx + cos(a) * rim1, cy + sin(a) * rim1, cx + cos(a) * (rim1 + s * (0.002f + 0.22f * l)), cy + sin(a) * (rim1 + s * (0.002f + 0.22f * l)), s * 0.008f, fade(tone(pong(i / 40f)), 0.35f + 0.6f * l)) }
        glow(cx, cy, r0 * (1.1f + 0.7f * hit), tone(0.8f), 0.5f + 0.4f * hit); light = false; oval(cx, cy, r0 * 0.55f, r0 * 0.55f, 0f, blend(tone(0.7f), -1, 0.4f + 0.4f * hit), tone(0.3f))
    }
}
