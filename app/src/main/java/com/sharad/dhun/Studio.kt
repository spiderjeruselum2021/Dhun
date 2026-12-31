package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* The meters, made of glass, light and silk, and a cherry tree under the moon. No Android code. */

/** The meters that [ClassicStage] draws. */
val METERS = setOf(VizStyle.Wave, VizStyle.Ring, VizStyle.Edges, VizStyle.Mirror, VizStyle.Blocks)

class ClassicStage : Halls() {
    private val none = Effect("backdrop"); private val rows = Array(40) { FloatArray(97) }; private var first = 0; private var since = 0f
    private val past = Array(24) { FloatArray(64) }; private var pastAt = 0; private var sincePast = 0f; private val waves = FloatArray(6) { 9f }; private var waveAt = 0; private var seen = 0

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        live(none); air()
        if (beat != seen) { seen = beat; waves[waveAt++ % waves.size] = 0f }; for (i in waves.indices) waves[i] += dt
        sincePast += dt; if (sincePast > 0.05f) { sincePast = 0f; pastAt = (pastAt + 1) % past.size; for (i in 0..63) past[pastAt][i] = m.level(i / 63f) }
        when (style) { VizStyle.Wave -> silk(); VizStyle.Ring -> ring(); VizStyle.Edges -> frame(); VizStyle.Mirror -> twins(); else -> lamps() }
        light = false; allLights(); unfilm(); e.add = false
    }
    /** How loud a place was [ago] steps of a twentieth of a second ago. */
    private fun then(q: Float, ago: Int): Float { val r = past[Math.floorMod(pastAt - ago, past.size)]; val x = q.coerceIn(0f, 1f) * 63; val i = min(62, x.toInt()); return mixed(r[i], r[i + 1], x - i) }

    // ---- The sound as a sheet of silk: the newest wave in front, the older ones running away behind it

    private fun silk() {
        val k = rows.size; val p1 = 97; since += dt; if (since > 1 / 26f) { since = 0f; val old = rows[first]; first = (first + k - 1) % k; val new = rows[first]; for (i in 0 until p1) new[i] = 0.5f * old[i] + 0.25f * old[max(0, i - 1)] + 0.25f * old[min(p1 - 1, i + 1)]; for (r in 1 until 12) { val a = rows[(first + r) % k]; var was = a[0]; for (i in 1 until p1 - 1) { val v = a[i]; a[i] = 0.84f * v + 0.08f * was + 0.08f * a[i + 1]; was = v } } }; val step1 = since * 26f; val now = rows[first]
        for (i in 0 until p1) { val u = i / (p1 - 1f); val x = u * 128; var sum = 0f; var w1 = 0f; for (j in -3..3) { val at1 = (x + j).coerceIn(0f, 128f); val a = min(127, at1.toInt()); val g = 4f - abs(j); sum += mixed(m.wave[a], m.wave[a + 1], at1 - a) * g; w1 += g }; now[i] += (sum / w1 - now[i]) * min(1f, dt * 16f) }
        val up = h > w; val front = h * (if (up) 0.66f else 0.72f); val back = h * (if (up) 0.24f else 0.22f); val turn1 = 0.10f * sin(clock * 0.17f)
        val gx = FloatArray(p1); val gy = FloatArray(p1); val gc = IntArray(p1); val ox = FloatArray(p1); val oy = FloatArray(p1); val oc = IntArray(p1); val amp = h * (if (up) 0.20f else 0.30f) * (1 + 0.25f * wow)
        for (r in k - 1 downTo 0) {
            val z = min(1f, (r + (if (r == 0) 0f else step1)) / (k - 1f)); val row = rows[(first + r) % k]; val next = rows[(first + max(0, r - 1)) % k]; val near = (1 - z).pow(1.55f); val y0 = mixed(back, front, near); val half = w * (0.30f + 0.36f * near); val mid = cx + w * turn1 * (1 - near); val tall1 = amp * (0.22f + 0.78f * near); val l = m.level(z); val on = smooth((1 - z) * 6f) * (0.55f + 0.45f * near)
            for (i in 0 until p1) {
                val u = i / (p1 - 1f); val ends = smooth(min(u, 1 - u) * 7f); val swell = 0.10f * sin(u * 5.5f + clock * 0.7f + z * 7f) * (1 - z * 0.4f); val v = row[i] * ends * (1f - 0.35f * z) + swell; gx[i] = mid + (u * 2 - 1) * half; gy[i] = y0 - v * tall1
                // Silk shines where it turns towards the lamp
                val a = max(0, i - 1); val b = min(p1 - 1, i + 1); val slope = (row[b] - row[a]) * 2.6f + 0.9f * cos(u * 5.5f + clock * 0.7f + z * 7f) * 0.25f; val lean = (next[i] - row[i]) * 2.2f; val day = 0.34f - 0.55f * slope + 0.55f * lean; val sheen = exp(-(slope * 1.7f + 0.42f + lean).pow(2) * 5.5f)
                gc[i] = fade(blend(lit(tone(pong(z * 1.5f + u * 0.45f + clock * 0.03f)), (0.30f + 0.85f * day + 0.35f * l).coerceIn(0.16f, 1.25f)), -1, (0.42f * sheen).coerceIn(0f, 1f)), on * ends * (0.62f + 0.30f * near))
            }
            if (r < k - 1) for (i in 0 until p1 - 1) q(ox[i], oy[i], ox[i + 1], oy[i + 1], gx[i + 1], gy[i + 1], gx[i], gy[i], oc[i], gc[i])
            if (r % 3 == 0 && r > 0) for (i in 0 until p1 - 1) hair(gx[i], gy[i], gx[i + 1], gy[i + 1], max(1f, s * 0.0026f * (0.4f + near)), blend(gc[i] or (0xFF shl 24), -1, 0.4f), (gc[i] ushr 24) / 255f * 0.55f)
            gx.copyInto(ox); gy.copyInto(oy); gc.copyInto(oc)
        }
        // What the floor gives back of the front edge, and then the living line itself, white-hot
        for (i in 0 until p1 - 1) { val c = tone(pong(i / 48f + clock * 0.03f)); val e0 = smooth(min(i / 96f, 1 - i / 96f) * 7f); q(gx[i], gy[i], gx[i + 1], gy[i + 1], gx[i + 1], front + (front - gy[i + 1]) * 0.35f + h * 0.17f, gx[i], front + (front - gy[i]) * 0.35f + h * 0.17f, fade(c, 0.40f * e0), fade(c, 0f)) }
        light = true; for (i in 0 until p1) { val c = tone(pong(i / 48f + clock * 0.03f)); tx[i] = gx[i]; ty[i] = gy[i]; tc[i] = fade(c, 0.34f * smooth(min(i / 96f, 1 - i / 96f) * 7f)) }; thread(p1, s * (0.050f + 0.030f * m.kick)); for (i in 0 until p1) tc[i] = fade(blend(tone(pong(i / 48f + clock * 0.03f)), -1, 0.35f), 0.75f * smooth(min(i / 96f, 1 - i / 96f) * 7f)); thread(p1, s * 0.016f); for (i in 0 until p1) tc[i] = fade(-1, smooth(min(i / 96f, 1 - i / 96f) * 7f)); thread(p1, s * 0.0062f); light = false
    }

    // ---- A ring of glass bars round a band of polished metal

    private fun ring() {
        val k = m.bars.size * 2; val r = s * 0.272f * (1 + 0.012f * hop + 0.05f * wow); val room = s * 0.205f
        light = true; glow(cx, cy, s * 0.62f, tone(0.4f), 0.14f + 0.16f * m.kick); for (t in waves) if (t < 1.6f) { n = 0; for (i in 0 until 90) { val a = i * TAU / 90; val z = r + s * 0.44f * t; p(cx + cos(a) * z, cy + sin(a) * z) }; line(s * 0.010f * (1.6f - t), fade(tone(0.6f), 0.20f * (1 - t / 1.6f)), true) }; light = false
        val turn = 0.05f * sin(clock * 0.2f)
        // Echoes of a moment ago stand behind, wider and darker
        for (layer in 2 downTo 0) for (i in 0 until k) {
            val j = if (i < k / 2) i else k - 1 - i; val q1 = j / (k / 2 - 1f); val l = if (layer == 0) m.level(q1) else then(q1, layer * 3); val a = TAU / 4 + turn + (i + 0.5f) * TAU / k; val half = TAU / k * (if (layer == 0) 0.36f else 0.42f); val r0 = r * 1.055f; val r1 = r0 + room * (0.035f + l * (1 + 0.16f * layer)) + layer * s * 0.012f; val c = tone((l * 0.75f + 0.25f * q1).coerceIn(0f, 1f)); val on = floatArrayOf(1f, 0.30f, 0.16f)[layer]
            fun x(b: Float, z: Float) = cx + cos(a + b) * z
            fun y(b: Float, z: Float) = cy + sin(a + b) * z
            val day = 0.75f + 0.35f * (cos(a) * -0.5f + sin(a) * -0.8f); val thin = r0 / r1; val low = fade(lit(c, 0.28f * day), on); val top = fade(blend(lit(c, 0.85f + 0.5f * l), -1, 0.15f + 0.35f * l), on)
            q(x(-half, r0), y(-half, r0), x(half, r0), y(half, r0), x(half * thin, r1), y(half * thin, r1), x(-half * thin, r1), y(-half * thin, r1), low, top)
            if (layer == 0) { q(x(-half * 0.70f, r0), y(-half * 0.70f, r0), x(-half * 0.30f, r0), y(-half * 0.30f, r0), x(-half * 0.30f * thin, r1 - s * 0.004f), y(-half * 0.30f * thin, r1 - s * 0.004f), x(-half * 0.70f * thin, r1 - s * 0.004f), y(-half * 0.70f * thin, r1 - s * 0.004f), fade(-1, 0.10f), fade(-1, 0.60f)); q(x(half * 0.62f, r0), y(half * 0.62f, r0), x(half, r0), y(half, r0), x(half * thin, r1), y(half * thin, r1), x(half * 0.62f * thin, r1), y(half * 0.62f * thin, r1), fade(dusk, 0.5f), fade(dusk, 0.35f))
                later(x(0f, r1), y(0f, r1), s * (0.014f + 0.045f * l), c, 0.25f + 0.45f * l); m.tops?.let { t -> val z = r0 + room * (0.06f + 1.02f * max(l, t[j.coerceIn(0, t.size - 1)])); hair(x(-half, z), y(-half, z), x(half, z), y(half, z), s * 0.0045f, blend(tone(1f), -1, 0.4f), 0.9f) } }
        }
        // The band: a round bar of metal that mirrors a lamp above, a softer one below, and the colours of the music
        val many = 96; val bands = 9; val r0 = r * 0.925f; val r1 = r * 1.045f
        for (j in 0 until bands) { val v0 = j / bands.toFloat(); val v1 = (j + 1f) / bands; val nr = (v0 + v1) - 1; for (i in 0 until many) { val a = i * TAU / many; val b = (i + 1) * TAU / many
            fun ink(a: Float): Int { val nx1 = cos(a) * nr; val ny1 = sin(a) * nr; val nz = sqrt(max(0f, 1 - nr * nr)); val lamp = max(0f, nx1 * -0.42f + ny1 * -0.62f + nz * 0.66f); val under = max(0f, ny1 * 0.8f + nx1 * 0.3f); val base = blend(0xFF2A2E3E.toInt(), tone(pong(a / TAU * 2 + 0.25f)), 0.35f); val l = m.level(abs(fract(a / TAU + 0.25f) * 2 - 1)); return blend(blend(lit(base, 0.25f + 0.9f * lamp), tone(0.8f), 0.55f * under * under), -1, (lamp.pow(14f) * 0.95f + 0.30f * l * nz).coerceIn(0f, 1f)) }
            val ca = ink(a); val cb = ink(b); val z0 = mixed(r0, r1, v0); val z1 = mixed(r0, r1, v1); q(cx + cos(a) * z0, cy + sin(a) * z0, cx + cos(a) * z1, cy + sin(a) * z1, cx + cos(b) * z1, cy + sin(b) * z1, cx + cos(b) * z0, cy + sin(b) * z0, ca, cb) } }
    }

    // ---- A frame of light tubes whose glow spills inwards

    private val fx = FloatArray(400); private val fy = FloatArray(400); private val nxs = FloatArray(400); private val nys = FloatArray(400)
    private fun frame() {
        val many = 320; val inset = s * 0.030f; val a1 = w / 2 - inset; val b1 = h / 2 - inset; val r = s * 0.10f; val sx = a1 - r; val sy = b1 - r; val arc1 = r * TAU / 4; val round = 4 * (sx + sy) + 4 * arc1
        // Even steps along a rectangle with round corners, from the middle of the top, and the way inwards at each
        for (i in 0 until many) { var d = i * round / many; var x = 0f; var y = 0f; var a = 0f
            fun side(long: Float, x0: Float, y0: Float, dx: Float, dy: Float, way: Float): Boolean { if (d <= long) { x = x0 + dx * d; y = y0 + dy * d; a = way; return true }; d -= long; return false }
            fun corner(x0: Float, y0: Float, from: Float): Boolean { if (d <= arc1) { a = from + d / r; x = x0 + cos(a) * r; y = y0 + sin(a) * r; return true }; d -= arc1; return false }
            val pi = PI.toFloat(); side(sx, 0f, -b1, 1f, 0f, -pi / 2) || corner(sx, -sy, -pi / 2) || side(2 * sy, a1, -sy, 0f, 1f, 0f) || corner(sx, sy, 0f) || side(2 * sx, sx, b1, -1f, 0f, pi / 2) || corner(-sx, sy, pi / 2) || side(2 * sy, -a1, sy, 0f, -1f, pi) || corner(-sx, -sy, pi) || side(sx + 1f, -sx, -b1, 1f, 0f, 1.5f * pi)
            fx[i] = cx + x; fy[i] = cy + y; nxs[i] = -x / a1; nys[i] = -y / b1; if (a > 99f) nxs[i] = 0f }
        val deep = s * 0.44f * (1 + 0.35f * wow); val flow = clock * 0.03f
        light = true
        for (layer in 0..2) {
            // Three curtains of light: the slow one reaches furthest in, the quick one stays close to the tube
            fun q1(i: Int) = abs(fract(i * 2f / many + (layer - 1) * 0.06f * sin(clock * 0.2f)) * 2 - 1)
            fun reach(i: Int): Float { val q = q1(i); val l = if (layer == 0) (calm(q) * 2 + calm(q - 0.05f) + calm(q + 0.05f) + calm(q - 0.09f) + calm(q + 0.09f)) / 6 else if (layer == 1) (m.level(q) * 2 + m.level(q - 0.035f) + m.level(q + 0.035f)) / 4 else (then(q, 2) * 2 + then(q - 0.03f, 2) + then(q + 0.03f, 2)) / 4; return deep * (0.10f + (if (layer == 0) 0.80f else if (layer == 1) 0.62f else 0.40f) * l + 0.05f * sin(i * TAU * 3 / many + clock * (0.9f + 0.3f * layer) + layer * 2)) }
            fun hue1(i: Int) = tone(pong(i * 4f / many + layer * 0.33f + flow))
            var d0 = reach(0); for (i in 0 until many) { val j = (i + 1) % many; val d1 = reach(j); val c = hue1(i); val l = m.level(q1(i)); val hot = fade(blend(c, -1, 0.10f), (0.42f + 0.46f * l) * (1 - 0.14f * layer)); val mid = 0.30f
                q(fx[i], fy[i], fx[j], fy[j], fx[j] + nxs[j] * d1 * mid, fy[j] + nys[j] * d1 * mid, fx[i] + nxs[i] * d0 * mid, fy[i] + nys[i] * d0 * mid, hot, fade(c, 0.22f + 0.24f * l)); q(fx[i] + nxs[i] * d0 * mid, fy[i] + nys[i] * d0 * mid, fx[j] + nxs[j] * d1 * mid, fy[j] + nys[j] * d1 * mid, fx[j] + nxs[j] * d1, fy[j] + nys[j] * d1, fx[i] + nxs[i] * d0, fy[i] + nys[i] * d0, fade(c, 0.22f + 0.24f * l), fade(c, 0.02f)); d0 = d1 }
            // Its edge is a fine thread
            n = 0; for (i in 0 until many) { val d = reach(i); p(fx[i] + nxs[i] * d, fy[i] + nys[i] * d) }; line(s * 0.0030f, fade(blend(tone(0.3f + 0.3f * layer), -1, 0.45f), 0.38f + 0.30f * m.loud), true)
        }
        // Rings of light leave the tube on every beat and run to the middle
        for (t in waves) if (t < 1.3f) { val d = s * 0.42f * t; n = 0; for (i in 0 until many step 2) p(fx[i] + nxs[i] * d, fy[i] + nys[i] * d); line(s * 0.006f, fade(tone(0.7f), 0.30f * (1 - t / 1.3f)), true) }
        light = false
        // The tubes: glass, with a white core
        for (k in 0..1) { val d = k * s * 0.026f; n = 0; for (i in 0 until many) p(fx[i] + nxs[i] * d, fy[i] + nys[i] * d); glowing(s * (if (k == 0) 0.0085f else 0.0045f), tone(if (k == 0) 0.25f else 0.8f), 0.85f + 0.15f * m.kick, true); n = 0; for (i in 0 until many) p(fx[i] + nxs[i] * d, fy[i] + nys[i] * d); line(s * (if (k == 0) 0.0036f else 0.0018f), fade(-1, 0.75f + 0.25f * m.kick), true) }
    }

    // ---- Two rows of glass that grow from one line, with their own past receding behind them

    private fun twins() {
        val k = m.bars.size; val base = cy; val full = h * 0.43f * (1 + 0.05f * hop + 0.06f * wow)
        for (layer in 6 downTo 0) {
            val z = 1f / (1 + 0.155f * layer); val wide = w * 0.985f * z; val gap = wide * 0.26f / k; val bw = (wide - gap * (k + 1)) / k; val left = cx - wide / 2 + w * 0.02f * sin(clock * 0.23f) * (1 - z); val on = if (layer == 0) 1f else 0.34f * z * z
            for (i in 0 until k) {
                // Low notes in the middle, high ones towards both sides
                val j = (abs(i - (k - 1) / 2f) * 2).toInt().coerceIn(0, k - 1); val q1 = j / (k - 1f); val l = if (layer == 0) m.bars[j].coerceIn(0f, 1f) else then(q1, layer * 2); val x0 = left + gap + i * (bw + gap); val x1 = x0 + bw; val tall1 = max(bw * 0.5f, l * full * z); val c = tone((0.15f + 0.85f * l).coerceIn(0f, 1f)); val c0 = tone(0.10f + 0.5f * q1)
                for (way in intArrayOf(-1, 1)) { val y0 = base + way * s * 0.004f; val y1 = base + way * tall1; val deep1 = if (way > 0) 0.72f else 1f; val low = fade(lit(c0, (0.34f + 0.5f * l) * deep1), on); val top = fade(blend(lit(c, 1.0f * deep1), -1, (0.18f + 0.30f * l) * deep1), on)
                    q(x0, y0, x1, y0, x1, y1, x0, y1, low, top); if (layer > 0) continue
                    // Glass: a bright line inside its left edge, a shadow on the right, a lit rim on top
                    q(x0 + bw * 0.14f, y0, x0 + bw * 0.32f, y0, x0 + bw * 0.32f, y1 - way * bw * 0.25f, x0 + bw * 0.14f, y1 - way * bw * 0.25f, fade(-1, 0.10f), fade(-1, 0.58f * deep1)); q(x0 + bw * 0.74f, y0, x1, y0, x1, y1, x0 + bw * 0.74f, y1, fade(dusk, 0.45f), fade(dusk, 0.32f)); hair(x0, y1, x1, y1, s * 0.0036f, -1, 0.45f + 0.5f * l)
                    later((x0 + x1) / 2, y1, bw * (1.3f + 1.6f * l), c, 0.22f + 0.40f * l); m.tops?.let { t -> val y = base + way * (max(tall1, t[j.coerceIn(0, t.size - 1)] * full) + s * 0.016f); hair(x0, y, x1, y, s * 0.0055f, blend(tone(1f), -1, 0.35f), 0.9f) } }
            }
        }
        light = true; bar(0f, base, w, base, s * 0.016f, fade(tone(0.4f), 0.30f + 0.3f * m.kick)); bar(0f, base, w, base, s * 0.0040f, fade(-1, 0.55f + 0.4f * m.kick)); light = false
    }

    // ---- A wall of little lamps

    private fun lamps() {
        val k = m.bars.size; val cw = w / k; val floor = h * 0.90f; val rowsN = (floor / cw * 1.22f).toInt().coerceIn(8, 46); val ch = floor / rowsN; val inn = min(cw, ch) * 0.10f; val cut = min(cw, ch) * 0.17f
        for (i in 0 until k) { val l = m.bars[i].coerceIn(0f, 1f); val lit1 = l * rowsN * 0.97f; val top = m.tops?.let { (it[i.coerceIn(0, it.size - 1)] * rowsN * 0.97f).toInt() } ?: -1
            for (r in 0 until rowsN) {
                val x0 = i * cw + inn; val x1 = (i + 1) * cw - inn; val y1 = floor - r * ch - inn; val y0 = floor - (r + 1) * ch + inn; val v = (lit1 - r).coerceIn(0f, 1f); val on = if (r == top && top > 0) 1f else v; val c = tone(r / (rowsN - 1f)); val wash = 0.05f * exp(-abs(r - lit1) * 0.45f)
                val face = lit(c, 0.10f + wash + 0.95f * on); val a0 = lit(c, 0.20f + wash * 1.5f + 1.25f * on); val z0 = lit(c, 0.05f + 0.50f * on)
                // Four slanted sides and a face: light on the upper two, shadow on the lower two
                q(x0, y0, x1, y0, x1 - cut, y0 + cut, x0 + cut, y0 + cut, a0, blend(a0, face, 0.6f)); q(x0, y0, x0, y1, x0 + cut, y1 - cut, x0 + cut, y0 + cut, blend(a0, face, 0.35f), face); q(x0, y1, x1, y1, x1 - cut, y1 - cut, x0 + cut, y1 - cut, z0, blend(z0, face, 0.6f)); q(x1, y0, x1, y1, x1 - cut, y1 - cut, x1 - cut, y0 + cut, blend(z0, face, 0.35f), face)
                q(x0 + cut, y0 + cut, x1 - cut, y0 + cut, x1 - cut, y1 - cut, x0 + cut, y1 - cut, blend(face, -1, 0.42f * on), face)
                if (on > 0.5f && (r >= lit1 - 2.2f || r % 5 == 0)) later((x0 + x1) / 2, (y0 + y1) / 2, max(cw, ch) * (1.4f + 0.7f * m.kick), c, 0.34f * on)
                // The lowest ones shine on the floor
                if (r < 7) { val f0 = floor + r * ch * 0.62f; q(x0, f0, x1, f0, x1, f0 + ch * 0.55f, x0, f0 + ch * 0.55f, fade(face, 0.30f * (1 - r / 7f) * on + 0.03f), fade(face, 0.22f * (1 - (r + 1) / 7f) * on)) }
            }
        }
        hair(0f, floor, w, floor, 1.5f, -1, 0.18f + 0.3f * m.kick)
    }
}

/** A cherry tree in front of the moon. Every branch is a smaller copy of the whole tree. */
class Grove(private val rnd: Random) : Halls() {
    private val sky = Effect("tree"); private var gust = 0f; private var seen = 0; private var bloom = 1f; private var blown = false; private var rest = 0f
    private class Leaf(var x: Float, var y: Float, var vx: Float, var vy: Float, val c: Float, val turn: Float, val big: Float) { var age = 0f }
    private val leaves = ArrayList<Leaf>()
    private val most = 900; private val seg = FloatArray(most * 7); private val deepOf = IntArray(most); private val idOf = IntArray(most); private var segs = 0
    private val tips = FloatArray(1400); private var tipN = 0
    private fun grow(x: Float, y: Float, a: Float, long: Float, thick: Float, deep: Int, id: Int) {
        // Every branch bends a little with the wind, thin ones more, and none is quite straight
        val bend = a + (0.010f + 0.010f * (9 - deep)) * (sin(clock * 1.3f + id * 0.7f + deep) * (0.5f + 1.6f * m.mid) + gust * 1.3f); val x1 = x + cos(bend) * long; val y1 = y + sin(bend) * long; val bow = (pick(id, 9) - 0.5f) * long * 0.34f
        if (segs < most) { val i = segs * 7; seg[i] = x; seg[i + 1] = y; seg[i + 2] = (x + x1) / 2 - sin(bend) * bow; seg[i + 3] = (y + y1) / 2 + cos(bend) * bow; seg[i + 4] = x1; seg[i + 5] = y1; seg[i + 6] = thick; deepOf[segs] = deep; idOf[segs++] = id }
        if (deep == 0) { if (tipN < tips.size - 2) { tips[tipN++] = x1; tips[tipN++] = y1 }; return }
        val open = 0.36f + 0.18f * pick(id, 1) + 0.04f * calm(0.1f); val lean = (pick(id, 2) - 0.5f) * 0.34f; grow(x1, y1, a - open + lean, long * (0.68f + 0.14f * pick(id, 3)), thick * 0.70f, deep - 1, id * 2); grow(x1, y1, a + open + lean, long * (0.66f + 0.14f * pick(id, 4)), thick * 0.66f, deep - 1, id * 2 + 1)
        if (deep in 4..6 && pick(id, 5) > 0.5f) grow(mixed(x, x1, 0.7f), mixed(y, y1, 0.7f), a + (if (id % 2 == 0) 0.75f else -0.75f), long * 0.55f, thick * 0.40f, deep - 3, id * 2 + 77)
    }
    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        live(sky); val up = h > w; val g = (if (up) 0.355f else 0.38f) * h / s; sky.put("ground", g); sky.put("wow", wow); val fresh = beat != seen; seen = beat
        dusk = 0xFF0C0814.toInt(); if (!give(sky)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.35f), 0.10f), blend(DARK, tone(0.35f), 0.42f))
        follow(); val ground = cy + g * s; gust += ((if (hit > 0.5f) (if (beat % 2 == 0) 0.8f else -0.8f) else 0f) + 2.4f * wow - gust) * min(1f, dt * 4f); val tall = min(h * 0.200f, w * (if (up) 0.285f else 0.125f))
        // A drop blows all the blossom off in one gust. Then it buds again.
        if (wow > 0.9f && !blown && bloom > 0.4f) { blown = true; rest = 1.6f; for (i in 0 until tipN step 2) repeat(if (i % 4 == 0) 2 else 1) { if (leaves.size < 620) leaves += Leaf(tips[i], tips[i + 1], s * (0.25f + 0.75f * rnd.nextFloat()), -s * (0.02f + 0.30f * rnd.nextFloat()), 0.35f + 0.65f * rnd.nextFloat(), rnd.nextFloat() * 6, 0.8f + 0.9f * rnd.nextFloat()) }; bloom = 0f }
        if (wow < 0.3f) blown = false; rest -= dt; if (rest < 0) bloom = min(1f, bloom + dt * 0.16f)
        segs = 0; tipN = 0; grow(cx - s * 0.01f, ground + s * 0.015f, -TAU / 4 + 0.04f, tall, s * 0.074f, 9, 1)
        // Blossom far back in the crown, soft and dark, so that it has depth
        val pink = blend(tone(0.7f), 0xFFFFC4D8.toInt(), 0.35f); if (bloom > 0.02f) for (i in 0 until tipN step 10) { val l = calm(pick(i, 1)); val z = s * (0.030f + 0.022f * pick(i, 6) + 0.014f * l) * bloom; glow(tips[i] + s * 0.006f, tips[i + 1] + s * 0.010f, z * 1.5f, lit(pink, 0.30f + 0.22f * l), 0.75f * bloom) }
        // The wood: lit at its edges by the moon behind it
        val wood = blend(0xFF3A2630.toInt(), tone(0.2f), 0.14f); sunX = -0.45f; sunY = -0.75f; rimLight = blend(tone(0.75f), -1, 0.35f)
        for (k in 0 until 8) { val a = (k - 3.5f) * 0.30f; val x = cx + (k - 3.5f) * s * 0.0085f; val z = s * (0.075f + 0.05f * pick(k, 71)); form(floatArrayOf(x, ground - s * 0.050f, s * 0.013f, x + sin(a) * z * 0.45f, ground - s * 0.006f, s * 0.011f, x + sin(a) * z * 1.35f, ground + s * 0.022f + cos(a) * z * 0.16f, s * 0.003f), 5) { lit(wood, 0.62f) } }
        for (j in 0 until segs) { val i = j * 7; val deep = deepOf[j]; val id = idOf[j]; val th = seg[i + 6]; val age = 1 - deep / 9f; val l = m.level(age); val c = blend(lit(wood, 0.66f + 0.35f * l * age), tone(pong(age * 1.2f + 0.1f)), age * age * 0.45f)
            if (th > s * 0.008f) { val flare1 = if (deep == 9) 1.35f else 1f; form(floatArrayOf(seg[i], seg[i + 1], th / 2 * flare1, seg[i + 2], seg[i + 3], th * 0.42f, seg[i + 4], seg[i + 5], th * 0.35f), if (deep > 6) 7 else 3) { c }
                // Bark: broken, winding lines, and a few knots
                if (deep > 5) for (b in 0 until (if (deep == 9) 13 else 7)) { val u = (pick(b + id * 17, 11) - 0.5f) * 1.7f; val t0 = 0.85f * pick(b + id * 17, 12); val t1 = min(1f, t0 + 0.18f + 0.25f * pick(b + id * 17, 13)); fun pt(t: Float, o: Int): Float { val a = 1 - t; return a * a * seg[i + o] + 2 * a * t * seg[i + 2 + o] + t * t * seg[i + 4 + o] }
                    val dx = seg[i + 4] - seg[i]; val dy = seg[i + 5] - seg[i + 1]; val d = hypot(dx, dy) + 1e-3f; var px = 0f; var py = 0f; for (v in 0..5) { val t = mixed(t0, t1, v / 5f); val o1 = (u + 0.18f * sin(v * 1.9f + b * 2.3f)) * th * mixed(0.44f, 0.33f, t); val x = pt(t, 0) - dy / d * o1; val y = pt(t, 1) + dx / d * o1; if (v > 0) { hair(px, py, x, y, max(1f, th * 0.045f), 0xFF0A0508.toInt(), 0.55f * sin(v / 5.5f * PI.toFloat())); hair(px - th * 0.03f, py - th * 0.03f, x - th * 0.03f, y - th * 0.03f, 1f, rimLight, 0.16f * sin(v / 5.5f * PI.toFloat())) }; px = x; py = y } } }
            else { val c1 = blend(c, rimLight, 0.22f); bar(seg[i], seg[i + 1], seg[i + 2], seg[i + 3], max(1.1f, th * 0.9f), c1); bar(seg[i + 2], seg[i + 3], seg[i + 4], seg[i + 5], max(1.0f, th * 0.75f), c1) } }
        rimLight = 0
        // Blossom: every flower opens with its own part of the music
        for (i in 0 until tipN step 2) { val l = m.level(pick(i, 1)); val own = smooth(bloom * 1.6f - 0.6f * pick(i, 8)); if (own < 0.03f) continue; val r = s * (0.0085f + 0.010f * l + 0.006f * hit * pick(i, 2)) * own; val c = blend(blend(tone(0.45f + 0.55f * pick(i, 3)), 0xFFFFC4D8.toInt(), 0.30f), -1, 0.22f + 0.40f * l); val x = tips[i]; val y = tips[i + 1]; val low = lit(c, 0.62f)
            for (k in 0 until 5) { val a = k * TAU / 5 + i; val b = a + 0.62f; val day = 0.72f - 0.28f * sin(b); val c1 = lit(c, day); q(x, y, x + cos(b - 0.62f) * r * 0.72f, y + sin(b - 0.62f) * r * 0.72f, x + cos(b) * r * 1.1f, y + sin(b) * r * 1.1f, x + cos(b + 0.62f) * r * 0.72f, y + sin(b + 0.62f) * r * 0.72f, low, c1) }; if (r > 3f) glow(x, y, r * 0.34f, 0xFFFFE08A.toInt(), 0.9f) }
        light = true; for (i in 0 until tipN step 6) glow(tips[i], tips[i + 1], s * (0.030f + 0.03f * hit), tone(0.7f), bloom * (0.07f + 0.16f * m.level(pick(i, 1)) + 0.10f * hit)); light = false
        if (fresh && tipN > 8 && bloom > 0.3f) repeat(14) { val i = rnd.nextInt(tipN / 2) * 2; leaves += Leaf(tips[i], tips[i + 1], (rnd.nextFloat() - 0.4f) * s * 0.10f, s * 0.02f, 0.45f + 0.55f * rnd.nextFloat(), rnd.nextFloat() * 6, 0.7f + 0.6f * rnd.nextFloat()) }
        for (f in leaves) { f.age += dt; f.vx *= 1 - min(1f, dt * 0.9f); f.vy += (s * 0.055f - f.vy) * min(1f, dt * 0.9f); if (f.y < ground + s * (0.02f + 0.16f * fract(f.turn))) { f.x += (f.vx + s * 0.05f * sin(clock * 2 + f.turn * 3) + gust * s * 0.10f) * dt; f.y += f.vy * dt }; val r = s * 0.0105f * f.big; val a = f.turn + sin(clock * 3 + f.turn) * 1.2f; val k = 0.35f + 0.65f * abs(sin(clock * 2.3f + f.turn)); val c = fade(blend(tone(f.c), 0xFFFFC4D8.toInt(), 0.35f), min(1f, (9f - f.age) * 0.5f)); val x1 = cos(a) * r; val y1 = sin(a) * r; q(f.x - x1, f.y - y1, f.x - y1 * k * 0.6f, f.y + x1 * k * 0.6f, f.x + x1, f.y + y1, f.x + y1 * k * 0.6f, f.y - x1 * k * 0.6f, blend(c, -1, 0.35f), c) }
        leaves.removeAll { it.age > 9f || it.x > w * 1.2f }; while (leaves.size > 640) leaves.removeAt(0)
        light = false; allLights(); unfilm(); e.add = false
    }
}
