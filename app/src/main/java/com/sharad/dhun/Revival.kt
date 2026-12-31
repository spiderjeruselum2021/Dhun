package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* The classics, drawn again with body and light: they stand in the "backdrop" of Gallery.kt and move with the same springs as the painted scenes. */

class RevivalStage(private val rnd: Random) : Halls() {
    private val air = Effect("backdrop"); private val pi = PI.toFloat()
    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        live(air); air.put("calmness", when (style) { VizStyle.Gauss -> 1.3f; VizStyle.Rose -> 1.2f; else -> 1f }); air.put("kind", behind(style)); if (!give(air)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.18f), DARK); eye = 7f; midX = cx; midY = cy; dusk = blend(DARK, tone(0.5f), 0.06f); pace = (pace + dt * (0.25f + 0.9f * m.loud + 0.5f * max(0f, hop))) % 9000f
        when (style) { VizStyle.Newton -> newton(); VizStyle.Gauss -> gauss(); VizStyle.Fourier -> fourier(); VizStyle.Lorenz -> lorenz(); VizStyle.Huygens -> huygens(); VizStyle.Hopf -> hopf(); VizStyle.Tables -> tables(); else -> rose() }
        light = false; allLights(); unfilm(); e.add = false
    }
    private var pace = 0f
    /** The colours of the rainbow, or of the palette when it has a rainbow of its own. */
    private val prism = intArrayOf(0xFFFF2A3C.toInt(), 0xFFFF8A1E.toInt(), 0xFFFFE03A.toInt(), 0xFF3EE86A.toInt(), 0xFF2CC8FF.toInt(), 0xFF4A5CFF.toInt(), 0xFFB04CFF.toInt())
    private fun spectrum(a: Float): Int { val x = a.coerceIn(0f, 1f) * 6; val i = min(5, x.toInt()); return blend(prism[i], prism[i + 1], x - i) }

    // ---- White light through a glass prism

    private fun newton() {
        val up = h > w; film(0f, 0f, 1f / (1f + 0.03f * hop - 0.06f * m.build + 0.08f * wow)); val r = min(s * 0.300f, h * 0.27f) * (1 + 0.05f * wow); val x0 = if (up) cx else cx - w * 0.12f; val y0 = if (up) cy - h * 0.10f else cy + h * 0.02f; val a = (if (up) -1.36f else 3.36f) + 0.10f * sin(clock * 0.31f) + 0.05f * hop; val corner = TAU / 6
        val into = (55f + 4f * sin(clock * 0.27f)) * TAU / 360; val gx = x0 + cos(a) * r * 0.5f; val gy = y0 + sin(a) * r * 0.5f; val back = a - into; val bx = cos(back); val by = sin(back); val long = far * 1.4f; val out1 = a + corner * 2; val ox = x0 + cos(out1) * r * 0.5f; val oy = y0 + sin(out1) * r * 0.5f; val ex = -sin(out1); val ey = cos(out1)
        light = true
        // The beam: a soft core of white, with dust that lights up in it
        val beam = s * (0.012f + 0.014f * calm(0.1f) + 0.006f * hop + 0.030f * wow); for (k in 0 until 4) bar(gx, gy, gx + bx * long, gy + by * long, beam * floatArrayOf(7f, 3.4f, 1.7f, 0.7f)[k], fade(-1, floatArrayOf(0.05f, 0.10f, 0.26f, 0.85f)[k] * (0.65f + 0.35f * m.loud)))
        for (i in 0 until 70) { val t = fract(pick(i, 1) - clock * (0.02f + 0.03f * pick(i, 2)) - pace * 0.02f); val o = (pick(i, 3) - 0.5f) * beam * 5f; glow(gx + bx * long * t - by * o, gy + by * long * t + bx * o, s * (0.003f + 0.006f * pick(i, 4)), -1, (0.25f + 0.6f * m.level(pick(i, 5))) * (1 - abs(o) / beam / 2.6f)) }
        // Snell's law, on the way in and on the way out, for every colour by itself
        val bands = 44; val ang = FloatArray(bands + 1); val sx = FloatArray(bands + 1); val sy = FloatArray(bands + 1)
        for (b in 0..bands) { val q1 = b / bands.toFloat(); val glass = 1.42f + (0.27f + 0.12f * wow) * q1; val inside = asin(sin(into) / glass); val leave = asin((glass * sin(corner - inside)).coerceIn(-1f, 1f)); ang[b] = out1 + leave + (q1 - 0.45f) * (0.10f * sin(clock * 0.4f) + 0.10f * hop + 1.25f * smooth(wow)); val o = (q1 - 0.5f) * r * 0.42f; sx[b] = ox + ex * o; sy[b] = oy + ey * o }
        val parts = 9; for (b in 0 until bands) { val q1 = (b + 0.5f) / bands; val l = m.level(q1); val g = calm(q1); val c = blend(spectrum(q1), tone(q1), if (arc >= 0) 0f else 0.12f); val len = far * 1.75f
            for (j in 0 until parts) { val t0 = j / parts.toFloat(); val t1 = (j + 1f) / parts; val on0 = (0.10f + 0.50f * l + 0.22f * g + 0.35f * wow) * (1 - t0).pow(1.35f); val on1 = (0.10f + 0.50f * l + 0.22f * g + 0.35f * wow) * (1 - t1).pow(1.35f); val u0 = len * t0; val u1 = len * t1; q(sx[b] + cos(ang[b]) * u0, sy[b] + sin(ang[b]) * u0, sx[b + 1] + cos(ang[b + 1]) * u0, sy[b + 1] + sin(ang[b + 1]) * u0, sx[b + 1] + cos(ang[b + 1]) * u1, sy[b + 1] + sin(ang[b + 1]) * u1, sx[b] + cos(ang[b]) * u1, sy[b] + sin(ang[b]) * u1, fade(c, on0), fade(c, on1)) }
            // Its way inside the glass
            if (b % 2 == 0) bar(gx, gy, sx[b], sy[b], r * 0.022f, fade(c, 0.16f + 0.25f * l)) }
        // Dust in every colour, carried outwards by its own note
        for (i in 0 until 190) { val q1 = pick(i, 11); val b = (q1 * bands).toInt().coerceIn(0, bands); val l = m.level(q1); val t = fract(pick(i, 12) + pace * (0.05f + 0.07f * pick(i, 13))); val u = far * 1.5f * t; val wob = sin(clock * 1.3f + i) * s * 0.004f; glow(sx[b] + cos(ang[b]) * u - sin(ang[b]) * wob, sy[b] + sin(ang[b]) * u + cos(ang[b]) * wob, s * (0.0035f + 0.0075f * l), blend(spectrum(q1), -1, 0.35f), smooth(t * 6) * (1 - t) * (0.20f + 0.8f * l)) }
        light = false
        // The prism, a solid piece of glass: its back edge shows through the front
        val dx = r * 0.20f; val dy = -r * 0.16f; val px = FloatArray(3); val py = FloatArray(3); for (k in 0..2) { val b = a + corner + k * TAU / 3; px[k] = x0 + cos(b) * r; py[k] = y0 + sin(b) * r }
        for (k in 0..2) { val j = (k + 1) % 3; val g = 0.10f + 0.12f * (0.5f + 0.5f * sin(k * 2.1f + clock * 0.4f)); q(px[k], py[k], px[j], py[j], px[j] + dx, py[j] + dy, px[k] + dx, py[k] + dy, fade(blend(tone(0.3f), -1, 0.5f), g), fade(-1, g * 0.5f)); hair(px[k] + dx, py[k] + dy, px[j] + dx, py[j] + dy, s * 0.0022f, -1, 0.30f); hair(px[k], py[k], px[k] + dx, py[k] + dy, s * 0.0026f, -1, 0.45f) }
        n = 0; tri(px[0], py[0], px[1], py[1], px[2], py[2], fade(tone(0.2f), 0.10f), fade(-1, 0.20f), fade(tone(0.8f), 0.12f)); paint(); val sheen = fract(clock * 0.10f + 0.3f); for (k in 0..1) { val t0 = (sheen + k * 0.07f).coerceAtMost(1f); val t1 = (t0 + 0.04f).coerceAtMost(1f); q(mixed(px[0], px[1], t0), mixed(py[0], py[1], t0), mixed(px[0], px[1], t1), mixed(py[0], py[1], t1), mixed(px[0], px[2], t1), mixed(py[0], py[2], t1), mixed(px[0], px[2], t0), mixed(py[0], py[2], t0), fade(-1, 0.16f * sin(sheen * pi)), fade(-1, 0.05f)) }
        for (k in 0..2) { val j = (k + 1) % 3; n = 0; p(px[k], py[k]); p(px[j], py[j]); glowing(s * 0.0034f, blend(tone(k / 2f), -1, 0.65f), 0.85f) }; light = true; for (k in 0..2) glow(px[k], py[k], s * (0.020f + 0.018f * m.hat), -1, 0.5f); glow(gx, gy, s * (0.04f + 0.03f * m.kick), -1, 0.65f); glow(ox, oy, s * (0.05f + 0.03f * m.kick), tone(0.6f), 0.40f); light = false
    }

    // ---- Bells of Gauss: a range of hills under a moon, one hill for every part of the sound

    private val ground = Array(2) { FloatArray(121) }; private val lineY = FloatArray(121); private val lineX = FloatArray(121); private val oldY = FloatArray(121); private val oldX = FloatArray(121); private val oldC = IntArray(121)
    /** A moon with seas and pits, lit from one side. */
    private fun globe(x: Float, y: Float, r: Float) {
        fun noise(a: Float, b: Float): Float { val i = kotlin.math.floor(a); val j = kotlin.math.floor(b); val f = smooth(a - i); val g = smooth(b - j); 
            fun at1(u: Float, v: Float) = fract(sin(u * 12.99f + v * 78.23f) * 437.58f)
            return mixed(mixed(at1(i, j), at1(i + 1, j), f), mixed(at1(i, j + 1), at1(i + 1, j + 1), f), g) }
        val pale = blend(tone(0.85f), -1, 0.78f); val rings = 16; val many = 56
        fun ink(d: Float, a: Float): Int { val u = cos(a) * d; val v = sin(a) * d; val z = sqrt(max(0f, 1 - d * d)); val day = max(0f, u * 0.52f - v * 0.46f + z * 0.72f); val k = 2.1f / (0.55f + z); val sea = smooth((noise(u * k * 1.3f + 7f, v * k * 1.3f + 3f) * 0.65f + noise(u * k * 3f, v * k * 3f + 9f) * 0.35f - 0.44f) * 5f); val pits = noise(u * k * 8f + 20f, v * k * 8f) - 0.5f; return blend(dusk, pale, (0.10f + 0.95f * day.pow(0.8f)) * (1f - 0.34f * sea + 0.16f * pits)) }
        for (j in 0 until rings) { val d0 = sin(j * pi / 2 / rings); val d1 = sin((j + 1) * pi / 2 / rings); for (i in 0 until many) { val a = i * TAU / many; val b = (i + 1) * TAU / many; n = 0; tri(x + cos(a) * d0 * r, y + sin(a) * d0 * r, x + cos(a) * d1 * r, y + sin(a) * d1 * r, x + cos(b) * d1 * r, y + sin(b) * d1 * r, ink(d0, a), ink(d1, a), ink(d1, b)); tri(x + cos(a) * d0 * r, y + sin(a) * d0 * r, x + cos(b) * d1 * r, y + sin(b) * d1 * r, x + cos(b) * d0 * r, y + sin(b) * d0 * r, ink(d0, a), ink(d1, b), ink(d0, b)); paint() } }
    }
    private fun gauss() {
        val up = h > w; val hz = h * (if (up) 0.40f else 0.40f); val mx = cx + s * 0.16f; val my = hz - s * (if (up) 0.34f else 0.20f); val mr = s * (0.115f + 0.008f * hop); val cols = 120; val rows = 54
        light = true; glow(mx, my, mr * 4.5f, tone(0.7f), 0.20f + 0.12f * m.kick); glow(mx, my, mr * 1.8f, blend(tone(0.8f), -1, 0.6f), 0.30f); light = false; globe(mx, my, mr)
        // Rows from the horizon to our feet; the land glides towards us
        val run = fract(pace * 0.55f); val base = kotlin.math.floor(pace * 0.55f); val fog = blend(tone(0.55f), DARK, 0.55f); val half = (w / s) * 0.5f
        for (r in 0..rows) { val near = (r + run) / rows; val z = 5.4f * (1 - near).coerceAtLeast(0f).pow(1.6f) + 0.24f; val row = base - r; val deep = ((z - 0.24f) / 5.4f).coerceIn(0f, 1f)
            for (i in 0..cols) { val u = (i / cols.toFloat() * 2 - 1) * (half * z * 0.82f + 0.35f); var y = 0f; val across = u / 0.62f; val away = row / 9.5f; val ci = kotlin.math.floor(across).toInt(); val cj = kotlin.math.floor(away).toInt(); for (ii in -1..1) for (jj in -1..1) { val id = Math.floorMod(ci + ii, 97) + Math.floorMod(cj + jj, 89) * 97; val hx = ci + ii + 0.25f + 0.5f * pick(id, 41); val hz1 = cj + jj + 0.25f + 0.5f * pick(id, 42); val d1 = (across - hx) / (0.24f + 0.13f * pick(id, 43)); val d2 = (away - hz1) / (0.24f + 0.12f * pick(id, 44)); val e1 = d1 * d1 + d2 * d2; if (e1 < 7f) y += (0.10f + 1.35f * calm(pick(id, 45)) + 0.10f * hop + 0.45f * wow) * exp(-e1) }
                y += 0.025f * sin(u * 5f + row * 0.3f) + 0.018f * sin(u * 13f - row * 0.5f)
                lineX[i] = cx + u / z * s / 0.82f; lineY[i] = hz + (0.52f - y * 0.62f * (0.66f + 0.34f * smooth((z - 0.24f) * 0.9f))) / z * s * 0.62f; val l = m.level(abs(i / 60f - 1)); val c = blend(tone((0.06f + y * 0.85f).coerceIn(0f, 1f)), -1, 0.45f * (y - 0.6f).coerceIn(0f, 1f)); oldC[i] = blend(blend(c, dusk, (0.62f - 0.45f * min(1f, y) - 0.35f * l * min(1f, y * 2)).coerceIn(0f, 1f)), fog, deep * 0.80f)
                if (r > 0 && i > 0) { val slope = ((lineY[i] - lineY[i - 1]) / (lineX[i] - lineX[i - 1] + 1e-3f)).coerceIn(-1.5f, 1.5f); val body = blend(dusk, oldC[i], (0.40f - 0.30f * slope + 0.10f * (1 - deep)).coerceIn(0.08f, 0.80f)); q(oldX[i - 1], oldY[i - 1], oldX[i], oldY[i], lineX[i], lineY[i] + 1f, lineX[i - 1], lineY[i - 1] + 1f, body, blend(body, dusk, 0.35f)) } }
            if (r > 0) for (i in 1..cols) { val on = (0.30f + 0.55f * (1 - deep)) * smooth(near * 5f); hair(lineX[i - 1], lineY[i - 1], lineX[i], lineY[i], max(0.9f, s * 0.0034f * (1.2f - deep)), oldC[i], on) }
            lineX.copyInto(oldX); lineY.copyInto(oldY) }
        for (i in 1..cols) q(oldX[i - 1], oldY[i - 1], oldX[i], oldY[i], oldX[i], max(oldY[i], h + 2f), oldX[i - 1], max(oldY[i - 1], h + 2f), blend(dusk, oldC[i], 0.30f), blend(dusk, oldC[i], 0.12f))
        light = true; for (i in 0 until 60) { val u = fract(pick(i, 21) + clock * 0.006f * (1 + pick(i, 22))); val l = m.level(pick(i, 23)); glow(u * w, hz + (h - hz) * pick(i, 24).pow(1.6f) - s * 0.10f * l, s * (0.003f + 0.008f * l), tone(pick(i, 25)), 0.10f + 0.75f * l) }; light = false
    }

    // ---- Circles on circles draw a figure

    private val arms = FloatArray(5); private val pen = FloatArray(2); private val trailX = FloatArray(260); private val trailY = FloatArray(260); private var trailN = 0; private var corners = 5f; private var angle = 0f; private val ages = ArrayList<FloatArray>(); private var lastBeat = -1
    private val figures = floatArrayOf(5f, 3f, 6f, 4f, 7f, 8f)
    private fun speedOf(k: Int, f: Float) = when (k) { 0 -> 1f; 1 -> 1 - f; 2 -> 1 + f; 3 -> 1 - 2 * f; else -> 1 + 2 * f }
    private fun off(k: Int) = if (k == 0) 0f else 0.8f * sin(clock * (0.11f + 0.03f * k) + k * 1.7f)
    private fun figure(a: Float, f: Float) { var x = 0f; var y = 0f; for (k in 0..4) { val v = speedOf(k, f); val o = off(k); x += arms[k] * cos(v * a + o); y += arms[k] * sin(v * a + o) }; pen[0] = x; pen[1] = y }
    private fun fourier() {
        film(camX * s * 0.6f, camY * s * 0.6f, 1f / (1f + 0.04f * hop - 0.12f * m.build + 0.16f * wow)); val f = figures[(beat / 16) % figures.size]; if (f != corners) { corners = f; trailN = 0 }; val big = min(s * 0.47f, h * 0.45f); val aims = floatArrayOf(0.58f, 0.10f + 0.30f * calm(0.10f), 0.05f + 0.20f * calm(0.38f), 0.012f + 0.045f * calm(0.66f), 0.008f + 0.035f * calm(0.92f)); for (k in 0..4) arms[k] += (big * aims[k] - arms[k]) * min(1f, dt * 5f)
        if (beat != lastBeat) { lastBeat = beat; if (beat % 2 == 0) { val o = FloatArray(2 * 121 + 1); for (i in 0..120) { figure(i * TAU / 120, f); o[i * 2 + 1] = pen[0]; o[i * 2 + 2] = pen[1] }; ages += o } }
        light = true
        // Earlier figures drift outwards and fade
        for (o in ages) { o[0] += dt * 0.42f; val t = o[0]; n = 0; for (i in 0 until 120) p(cx + o[i * 2 + 1] * (1 + t * 1.5f), cy + o[i * 2 + 2] * (1 + t * 1.5f)); line(s * 0.0032f, fade(tone(fract(t * 0.8f + 0.1f)), (1 - t) * 0.45f), true) }; ages.removeAll { it[0] > 1f }
        // The whole figure: a sheet of light with a bright rim, its colour running round it
        val steps = 420; n = 0; for (i in 0 until steps) { figure(i * TAU / steps, f); val x1 = pen[0]; val y1 = pen[1]; val q1 = pong(i * f / steps * 2 / f * 2); val l = m.level(pong(i / (steps / 2f))); figure((i + 1) * TAU / steps, f); tri(cx, cy, cx + x1, cy + y1, cx + pen[0], cy + pen[1], fade(tone(q1), 0.02f), fade(tone(q1), 0.05f + 0.16f * l), fade(tone(q1), 0.05f + 0.16f * l)); if (n > 80000) paint() }; paint()
        for (i in 0..steps) { figure(i * TAU / steps, f); val l = m.level(pong(i / (steps / 2f))); tx[i] = cx + pen[0]; ty[i] = cy + pen[1]; tc[i] = fade(blend(tone(pong(i * 4f / steps)), -1, 0.25f * l), 0.30f + 0.55f * l) }; for (i in 0..steps) tc[i] = fade(tc[i], ((tc[i] ushr 24) / 255f) * 0.32f); thread(steps + 1, s * 0.018f); for (i in 0..steps) tc[i] = fade(tc[i], min(1f, ((tc[i] ushr 24) / 255f) * 3.1f)); thread(steps + 1, s * 0.0042f)
        // The pen and the ink that is still wet
        val old = angle; angle += dt * (0.9f + 1.5f * m.loud + 1.0f * max(0f, hop)); val parts = 6; for (j in 1..parts) { figure(mixed(old, angle, j / parts.toFloat()), f); System.arraycopy(trailX, 0, trailX, 1, 259); System.arraycopy(trailY, 0, trailY, 1, 259); trailX[0] = cx + pen[0]; trailY[0] = cy + pen[1]; trailN = min(260, trailN + 1) }
        if (trailN > 3) { for (i in 0 until trailN) { val t = i / 260f; tx[i] = trailX[i]; ty[i] = trailY[i]; tc[i] = fade(blend(tone(0.9f - 0.8f * t), -1, 0.7f * (1 - t)), (1 - t).pow(1.4f)) }; thread(trailN, s * 0.022f); for (i in 0 until trailN) tc[i] = fade(blend(tc[i], -1, 0.6f), (tc[i] ushr 24) / 255f); thread(trailN, s * 0.007f) }
        // The wheels themselves: rims, spokes and hubs, each turning at its own speed
        var x = cx; var y = cy; for (k in 0..4) { val v = speedOf(k, f); val r = arms[k]; val l = m.level(k / 4f); val c = tone(k / 4f); n = 0; for (i in 0 until 64) { val a = i * TAU / 64; p(x + cos(a) * r, y + sin(a) * r) }; line(s * (0.0016f + 0.0022f * l), fade(c, 0.30f + 0.5f * l), true); val teeth = 24; n = 0; for (i in 0 until teeth) { val a = i * TAU / teeth + v * angle + off(k); p(x + cos(a) * r, y + sin(a) * r); p(x + cos(a) * r * 0.93f, y + sin(a) * r * 0.93f) }; lines(s * 0.0014f, fade(c, 0.35f)); val nx1 = x + r * cos(v * angle + off(k)); val ny1 = y + r * sin(v * angle + off(k)); bar(x, y, nx1, ny1, s * 0.0038f, fade(blend(c, -1, 0.5f), 0.9f)); glow(x, y, s * (0.012f + 0.012f * l), c, 0.7f); x = nx1; y = ny1 }; glow(x, y, s * (0.045f + 0.030f * m.kick), tone(0.9f), 0.7f); glow(x, y, s * 0.014f, -1, 1f); light = false
    }

    // ---- The butterfly of Lorenz, with sparks that ride it

    private val storm by lazy { val o = FloatArray(3 * 9000); var x = 0.1; var y = 0.0; var z = 20.0; repeat(3000) { val dx = 10 * (y - x); val dy = x * (28 - z) - y; val dz = x * y - 8.0 / 3 * z; x += dx * 0.004; y += dy * 0.004; z += dz * 0.004 }; for (i in 0 until 9000) { repeat(2) { val dx = 10 * (y - x); val dy = x * (28 - z) - y; val dz = x * y - 8.0 / 3 * z; x += dx * 0.0035; y += dy * 0.0035; z += dz * 0.0035 }; o[i * 3] = (x / 24).toFloat(); o[i * 3 + 1] = ((z - 25) / 24).toFloat(); o[i * 3 + 2] = (y / 24).toFloat() }; o }
    private fun lorenz() {
        turnTo(clock * 0.16f + 0.10f * hop, 0.20f + 0.32f * sin(clock * 0.13f)); val up = h > w; unit = min(w * 0.46f, h * 0.40f) * (1 + 0.04f * hop - 0.10f * m.build + 0.22f * wow); eye = 3.6f; if (up) unit = w * 0.52f; light = true
        glow(cx, cy, unit * 1.3f, tone(0.5f), 0.08f + 0.10f * m.kick)
        fun see(i: Int) { val k = i * 3; if (up) space(storm[k] * 0.86f, storm[k + 1] * 1.25f, storm[k + 2]) else space(storm[k] * 1.25f, storm[k + 1], storm[k + 2]) }
        // The path as a fine thread; near parts are bright and far ones dim, and waves of light run along it
        val chunk = 200; var j = 0; while (j < 5400) { for (i in 0..chunk) { see(j + i); val t = (j + i) / 5400f; val l = m.level(pong(t * 6)); val near = ((at[2] - 0.80f) / 0.55f).coerceIn(0f, 1f); val wave = max(0f, 1 - abs(fract(t * 5 - pace * 0.22f) - 0.5f) * 7f); tx[i] = at[0]; ty[i] = at[1]; tc[i] = fade(blend(tone(pong(t * 4 + clock * 0.02f)), -1, 0.12f * wave * l), (0.02f + 0.075f * near + 0.08f * l * near + 0.20f * wave * (0.3f + l) * near)) }; thread(chunk + 1, s * 0.0028f); j += chunk }
        // Sparks: each draws the last moments of its way behind it
        val many = 330; for (i in 0 until many) { val l = m.level(i / (many - 1f)); val head = ((pick(i, 1) * 8800f + pace * 260f) % 8800f).toInt(); val tail = 10; var ox = 0f; var oy = 0f; val c = blend(tone(i / (many - 1f)), -1, 0.22f); for (k in 0..tail) { val a = head - k * 5; if (a < 0) break; see(a); if (k > 0) bar(ox, oy, at[0], at[1], s * (0.0020f + 0.0034f * l) * at[2] * (1 - k / 14f), fade(c, (1 - k / (tail + 1f)) * (0.07f + 0.40f * l))); if (k == 0) glow(at[0], at[1], s * (0.006f + 0.014f * l) * at[2], c, 0.35f + 0.6f * l); ox = at[0]; oy = at[1] } }
        light = false
    }

    // ---- Huygens' pendulums: hung on one beam, each a little shorter than the last

    private val swingAmp = FloatArray(30)
    private fun huygens() {
        val many = 26; val up = h > w; turnTo((if (h > w) 0.10f else 0.24f) + 0.09f * sin(clock * 0.13f), 0.16f + 0.05f * sin(clock * 0.17f)); unit = if (up) w * 0.30f else h * 0.33f; eye = 6.2f; midY = cy + (if (up) h * 0.05f else h * 0.06f); val top = if (up) 2.35f else 1.35f; val floor = if (up) -1.75f else -1.05f; val cycle = pace * 0.030f
        fun depth(i: Int) = 1.7f - 6.4f * i / (many - 1f)
        // The floor takes their light
        light = true; for (i in 0 until many) { val l = m.level(i / (many - 1f)); swingAmp[i] += ((0.55f + 0.55f * calm(i / (many - 1f)) + 0.2f * wow) * (if (up) 0.38f else 0.92f) - swingAmp[i]) * min(1f, dt * 1.6f); val long = (top - floor) * (0.86f - 0.30f * i / (many - 1f)); val a = swingAmp[i] * sin(cycle * TAU * (18 + i * 0.75f)); space(sin(a) * long, floor, depth(i)); val x = at[0]; val y = at[1]; val z = unit * at[2]; val k = 20; val c = tone(pong(i / 13f)); for (j in 0 until k) { val b0 = j * TAU / k; val b1 = (j + 1) * TAU / k; q(x, y, x, y, x + cos(b1) * z * 0.42f, y + sin(b1) * z * 0.12f, x + cos(b0) * z * 0.42f, y + sin(b0) * z * 0.12f, fade(c, 0.12f + 0.40f * l), fade(c, 0f)) } }; light = false
        // The beam, then from the farthest to the nearest: string, ball, and the path it swings on
        space(0f, top, depth(many - 1) - 0.3f); val bx = at[0]; val by = at[1]; val b0 = at[2]; space(0f, top, depth(0) + 0.3f); val steel = 0xFF8890A8.toInt(); q(bx - unit * 0.05f * b0, by - unit * 0.10f * b0, bx + unit * 0.05f * b0, by - unit * 0.10f * b0, at[0] + unit * 0.07f * at[2], at[1] - unit * 0.10f * at[2], at[0] - unit * 0.07f * at[2], at[1] - unit * 0.10f * at[2], lit(steel, 0.35f), lit(steel, 1.0f)); q(bx - unit * 0.05f * b0, by - unit * 0.10f * b0, at[0] - unit * 0.07f * at[2], at[1] - unit * 0.10f * at[2], at[0] - unit * 0.07f * at[2], at[1] + unit * 0.02f * at[2], bx - unit * 0.05f * b0, by + unit * 0.02f * b0, lit(steel, 0.55f), lit(steel, 0.30f))
        for (i in many - 1 downTo 0) { val q1 = i / (many - 1f); val l = m.level(q1); val long = (top - floor) * (0.86f - 0.30f * q1); val c = tone(pong(i / 13f)); val far1 = (i / (many - 1f)) * 0.55f
            fun angleAt(back: Float) = swingAmp[i] * sin((cycle * TAU - back) * (18 + i * 0.75f))
            val a = angleAt(0f); space(0f, top, depth(i)); val hx = at[0]; val hy = at[1]; light = true
            for (k in 7 downTo 1) { val b = angleAt(k * 0.0075f); space(sin(b) * long, top - cos(b) * long, depth(i)); glow(at[0], at[1], unit * at[2] * 0.15f, c, 0.10f * (1 - k / 8f) * (0.5f + l)) }
            space(sin(a) * long, top - cos(a) * long, depth(i)); val x = at[0]; val y = at[1]; val r = unit * at[2] * (0.115f + 0.018f * hop); hair(hx, hy, x, y, max(1f, s * 0.0022f * at[2]), blend(c, -1, 0.5f), 0.55f * (1 - far1)); glow(x, y, r * (2.0f + 1.0f * l), c, 0.10f + 0.40f * l); light = false; oval(x, y, r, r, 0f, blend(blend(c, -1, 0.30f + 0.45f * l), dusk, far1 * 0.6f), blend(lit(c, 0.35f + 0.5f * l), dusk, far1), 0.42f); oval(x - r * 0.34f, y - r * 0.40f, r * 0.20f, r * 0.15f, -0.6f, fade(-1, 0.85f * (1 - far1)), fade(-1, 0.1f), 0f) }
    }

    // ---- Hopf's rings: every two of them are linked, none ever touch

    private var flip = 0f; private var flipNow = 0f; private var flipped = false
    private fun hopf() {
        // A drop turns the whole torus inside out, once
        if (wow > 0.9f && !flipped) { flipped = true; flip += 1f }; if (wow < 0.3f) flipped = false; flipNow += (flip - flipNow) * min(1f, dt * 1.5f); if (flip > 60f) { flip -= 60f; flipNow -= 60f }
        val steps = 76; val size = min(w * 0.158f, h * 0.140f) * (1 + 0.06f * hop - 0.10f * m.build + 0.22f * wow); val spin = pace * 0.55f; val ca = cos(clock * 0.21f); val sa = sin(clock * 0.21f); val tip = 0.55f + 0.35f * sin(clock * 0.16f); val ct = cos(tip); val st = sin(tip)
        light = true; glow(cx, cy, size * 4.2f, tone(0.5f), 0.08f + 0.10f * m.kick); light = false; val kx = FloatArray(steps + 1); val ky = FloatArray(steps + 1); val kz = FloatArray(steps + 1)
        for (band in 0 until 3) { val lat = 0.62f + band * 0.62f + 0.14f * sin(clock * 0.3f + band) + TAU * flipNow; val a = cos(lat / 2); val b = sin(lat / 2); val many = 30 + band * 12
            for (k in 0 until many) { val psi = k * TAU / many + spin * (if (band % 2 == 0) 1 else -1) * 0.6f; val part = (band + k / many.toFloat()) / 3f; val l = m.level(part); val g1 = calm(part)
                for (i in 0..steps) { val xi = i * TAU / steps; val x = a * cos(xi); val y = a * sin(xi); val u = b * cos(xi + psi); val v = b * sin(xi + psi); val g = 1 / max(0.10f, 1 - v); val px = x * g; val py = y * g; val pz = u * g; val far1 = 1 / (1 + 0.17f * hypot(px, hypot(py, pz))); val x1 = (px * ca - py * sa) * far1; val y1 = (px * sa + py * ca) * far1; val z1 = pz * far1; val y2 = y1 * ct - z1 * st; val z2 = y1 * st + z1 * ct; val near = 1 / (1.35f - 0.12f * z2); kx[i] = cx + x1 * size * near * 1.9f; ky[i] = cy + y2 * size * near * 1.9f; kz[i] = z2 }
                // One thread of light for every ring: faint where it is far away, with a pulse running round it
                val c = tone(pong(k * 2f / many + band * 0.27f + clock * 0.02f)); val on = 0.20f + 0.80f * l
                for (i in 0..steps) { val near = ((kz[i] + 2.4f) / 4.8f).coerceIn(0f, 1f); val run = max(0f, 1 - abs(fract(i / steps.toFloat() - pace * 0.35f + part * 2) - 0.5f) * 7f); tx[i] = kx[i]; ty[i] = ky[i]; tc[i] = fade(blend(c, -1, (0.55f * run * l + 0.12f * near).coerceIn(0f, 1f)), ((0.05f + 0.62f * near * near) * on * (0.75f + 0.5f * g1) + 0.55f * run * l * near).coerceIn(0f, 1f)) }
                light = true; thread(steps + 1, s * (0.0013f + 0.0020f * l)); light = false } }
        light = false
    }

    // ---- Times tables

    private var leap = 0f; private var leapNow = 0f; private var leapt = false
    private fun tables() {
        if (wow > 0.9f && !leapt) { leapt = true; leap += 0.27f }; if (wow < 0.3f) leapt = false; leapNow += (leap - leapNow) * min(1f, dt * 2.6f); val pg = pong(pace * 0.016f + leapNow); val at1 = 2 + 4 * pg; val points = 240; val times = at1 - 0.13f * sin(TAU * at1); val r = min(s * 0.415f, h * 0.40f) * (1 + 0.03f * hop - 0.08f * m.build + 0.10f * wow); val turn = -TAU / 4 + 0.05f * sin(clock * 0.2f); light = true; glow(cx, cy, r * 1.25f, tone(0.5f), 0.06f + 0.08f * m.kick); val wave = 1 - hit
        // Each thread is dim where it is tied to the rim, and a pulse runs along it on the beat
        for (i in 1 until points) { val a = i * TAU / points + turn; val b = i * times * TAU / points + turn; val ax = cx + cos(a) * r; val ay = cy + sin(a) * r; val bx = cx + cos(b) * r; val by = cy + sin(b) * r; val long = hypot(bx - ax, by - ay) / (2 * r); val l = m.level(long); val c = tone(pong(long * 1.3f + clock * 0.02f)); val parts = 7
            for (j in 0..parts) { val t = j / parts.toFloat(); val mid = sin(t * pi); val go1 = max(0f, 1 - abs(t - wave) * 3.2f) * hit; tx[j] = mixed(ax, bx, t); ty[j] = mixed(ay, by, t); tc[j] = fade(blend(c, -1, 0.35f * go1), (0.13f + 0.26f * l) * (0.35f + 0.65f * mid) + 0.45f * go1 * (0.3f + l)) }; thread(parts + 1, s * (0.0017f + 0.0014f * l)) }
        n = 0; for (i in 0 until 160) { val a = i * TAU / 160; p(cx + cos(a) * r, cy + sin(a) * r) }; glowing(s * 0.0032f, tone(0.5f), 0.55f + 0.3f * m.kick, true)
        for (i in 0 until points step 2) { val a = i * TAU / points + turn; val l = m.level(1 - abs(i / (points / 2f) - 1)); val g = calm(1 - abs(i / (points / 2f) - 1)); val r0 = r * 1.03f; val r1 = r0 + min(s * 0.075f + (far - r) * 0.34f * (abs(sin(a)).pow(2f) * (if (h > w) 1f else 0f) + abs(cos(a)).pow(2f) * (if (w > h) 1f else 0f)), far) * (0.06f + 0.94f * g); val c = tone(pong(i / 60f)); bar(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, s * 0.0062f, fade(c, 0.35f + 0.5f * l)); glow(cx + cos(a) * r, cy + sin(a) * r, s * (0.004f + 0.010f * l), blend(c, -1, 0.5f), 0.5f + 0.5f * l) }
        light = false; val near = kotlin.math.round(times); val show = smooth(1 - abs(times - near) * 9f); if (show > 0.02f) words("× ${near.toInt()}", cx, cy + r + (if (h > w) s * 0.30f else -r * 0.02f), s * 0.045f, fade(-1, 0.55f * show))
    }

    // ---- Roses: r = cos(k a), as flowers with petals one can see through

    private val kinds = arrayOf(floatArrayOf(5f, 1f), floatArrayOf(4f, 1f), floatArrayOf(7f, 3f), floatArrayOf(3f, 1f), floatArrayOf(5f, 3f), floatArrayOf(7f, 1f), floatArrayOf(3f, 2f), floatArrayOf(6f, 1f)); private var roseAt = 0; private var bloom = 0f; private var roseSpin = 0f
    private fun rose() {
        val now = (beat / 16) % kinds.size; if (now != roseAt && bloom >= 1f) { bloom -= dt * 0f; closing = true }; if (closing) { bloom -= dt * 1.6f; if (bloom <= 0f) { closing = false; bloom = 0f; roseAt = now } } else bloom = min(1f, bloom + dt * 0.55f); roseSpin += dt * (0.05f + 0.16f * m.loud + 0.22f * max(0f, hop)); val (k0, d0) = kinds[roseAt]; val k = k0 / d0; val turns = if (k0.toInt() * d0.toInt() % 2 == 1) d0.toInt() else 2 * d0.toInt(); val size = min(s * 0.54f, h * 0.49f) * (1 + 0.05f * hop - 0.10f * m.build + 0.15f * wow)
        light = true; glow(cx, cy, size * 1.6f, tone(0.5f), 0.10f + 0.10f * m.kick); light = false; val layers = 6; val steps = (56 * k0.toInt() * 2).coerceIn(260, 760)
        for (layer in 0 until layers) { val part = layer / (layers - 1f); val open = smooth(bloom * 1.9f - part * 0.9f); if (open < 0.01f) continue; val l = m.level(1 - part); val g = calm(1 - part); val r = size * (1.0f - 0.145f * layer) * (0.80f + 0.26f * g) * (0.25f + 0.75f * open); val turn = roseSpin * (if (layer % 2 == 0) 1 else -1) * (0.5f + 0.14f * layer) + layer * 0.37f; val c = tone(pong(part * 1.4f + clock * 0.015f)); val deep = lit(c, 0.18f); val see = (0.62f + 0.22f * l) * open
            var ox = 0f; var oy = 0f; var oc = 0f; for (i in 0..steps) { val a = i * turns * TAU / steps; val v = cos(k * a); val rr = r * abs(v).pow(0.82f); val b = a + turn + (if (v < 0) pi else 0f); val x = cos(b); val y = sin(b)
                if (i > 0) { val curl = abs(v); val across1 = sin(k * a) * (if (v < 0) -1 else 1); val shade1 = 0.80f + 0.48f * (across1 * cos(b + 2.2f)) + 0.20f * curl * curl; val rings = 5; for (j in 0 until rings) { val t0 = j / rings.toFloat(); val t1 = (j + 1f) / rings; val c0 = blend(deep, lit(c, shade1 * (0.45f + 0.75f * t0)), t0.pow(0.7f)); val hollow = 1f - 0.40f * sin(t1 * pi).pow(2f) * curl; val c1 = blend(blend(deep, lit(c, shade1 * hollow * (0.45f + 0.85f * t1)), t1.pow(0.7f)), -1, (0.30f * l * t1 * curl + 0.38f * smooth((t1 - 0.74f) * 4f) * curl).coerceIn(0f, 1f)); q(cx + ox * oc * t0, cy + oy * oc * t0, cx + x * rr * t0, cy + y * rr * t0, cx + x * rr * t1, cy + y * rr * t1, cx + ox * oc * t1, cy + oy * oc * t1, fade(c0, see * (0.35f + 0.65f * t0)), fade(c1, see)) }
                    hair(cx + ox * oc, cy + oy * oc, cx + x * rr, cy + y * rr, s * (0.0024f + 0.0022f * l), blend(c, -1, 0.35f + 0.4f * l), (0.45f + 0.5f * l) * open); if (i % 7 == 0 && curl > 0.3f) hair(cx + x * rr * 0.12f, cy + y * rr * 0.12f, cx + x * rr * 0.90f, cy + y * rr * 0.90f, 1f, blend(c, -1, 0.4f), 0.16f * open) }
                ox = x; oy = y; oc = rr } }
        // The heart of the flower, and pollen
        oval(cx, cy, size * 0.060f, size * 0.060f, 0f, 0xFFFFE08A.toInt(), 0xFFB06A1E.toInt()); light = true; for (i in 0 until 34) { val a = i * 2.39996f + roseSpin; val d = size * 0.011f * sqrt(i.toFloat()) * (1.6f + 0.5f * hop); glow(cx + cos(a) * d, cy + sin(a) * d, size * 0.016f, 0xFFFFD060.toInt(), 0.6f + 0.4f * m.level(i / 33f)) }
        for (i in 0 until 90) { val a = i * 2.39996f + roseSpin * 0.6f; val t = fract(pick(i, 1) + pace * 0.07f); val d = size * (0.1f + 1.5f * t); val l = m.level(pick(i, 2)); glow(cx + cos(a + t) * d, cy + sin(a + t) * d, s * (0.003f + 0.007f * l), tone(pick(i, 3)), smooth(t * 6) * (1 - t) * (0.25f + 0.75f * l)) }; light = false
    }
    private var closing = false
}
