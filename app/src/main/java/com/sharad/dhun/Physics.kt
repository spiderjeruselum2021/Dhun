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

/* More mathematics, and the laws of physics, moving with the music. No Android code here either. */

class Physics(private val rnd: Random = Random.Default) : Strokes() {

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        // Trails are kept as places on the screen, so they start again when its shape changes
        if (w != oldW || h != oldH) { oldW = w; oldH = h; pathN = 0; trackN = 0 }
        when (style) {
            VizStyle.Hopf -> hopf(); VizStyle.Tables -> tables(); VizStyle.Tesseract -> tesseract()
            VizStyle.Pendulum -> pendulum(); VizStyle.Huygens -> huygens(); VizStyle.Bodies -> bodies(); VizStyle.Tesla -> if (!globe()) tesla()
            else -> scene(style)
        }
        e.add = false
    }

    private var oldW = 0f; private var oldH = 0f

    // ---- The scenes that the graphics chip works out. See [EFFECTS] for how they look.

    private val made = HashMap<VizStyle, Effect>()
    private var stage = -1; private var now = 0; private var was = 0; private var mixing = 1f

    /** Moves on to the next of [count] figures every [every] beats, with a soft change in between. */
    private fun turnTo(count: Int, every: Int) {
        val s = m.beats / every
        if (s != stage) { if (stage >= 0) { was = now; now = (now + 1) % count; mixing = 0f }; stage = s }
        now %= count; was %= count; mixing = min(1f, mixing + m.dt * 0.8f)
    }
    private val ease get() = mixing * mixing * (3 - 2 * mixing)

    private val plates = arrayOf(floatArrayOf(3f, 5f), floatArrayOf(2f, 7f), floatArrayOf(4f, 7f), floatArrayOf(1f, 6f), floatArrayOf(5f, 8f), floatArrayOf(3f, 8f), floatArrayOf(2f, 5f))
    private val states = arrayOf(intArrayOf(4, 2, 0), intArrayOf(4, 3, 1), intArrayOf(5, 3, 0), intArrayOf(4, 1, 0), intArrayOf(5, 2, 1), intArrayOf(5, 4, 2), intArrayOf(3, 2, 1))
    private val peaks by lazy { FloatArray(states.size) { peak(states[it]) } }

    /** The greatest value of an electron's wave, so that every state can be shown equally bright. */
    private fun peak(q: IntArray): Float {
        val (a, l, u) = q; var best = 1e-6
        for (i in 1..120) for (j in 0..40) {
            val r = i / 2.0; val x = cos(PI * j / 40); val s = sin(PI * j / 40)
            var p = 1.0; for (k in 0 until u) p *= -(2 * k + 1) * s
            var b = 0.0; for (k in u + 1..l) { val c = ((2 * k - 1) * x * p - (k + u - 1) * b) / (k - u); b = p; p = c }
            val h = 2 * r / a; val al = 2 * l + 1; var g = 1.0; var d = 0.0
            for (k in 1..a - l - 1) { val c = ((2 * k - 1 + al - h) * g - (k - 1 + al) * d) / k; d = g; g = c }
            best = max(best, abs(h.pow(l) * exp(-h / 2) * g * p))
        }
        return best.toFloat()
    }

    private fun scene(style: VizStyle) {
        val x = made.getOrPut(style) { Effect(style.name.lowercase()) }; val t = m.t
        x.put("t", t % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud)
        if (style.club) x.put("beats", (m.beats % 64).toFloat())
        when (style) {
            VizStyle.Poincare, VizStyle.Apollonius -> x.put("drift", 0.46f * sin(t * 0.21f), 0.46f * cos(t * 0.17f))
            VizStyle.Julia -> {
                val a = t * 0.13f + 2f; val r = 0.755f + 0.03f * sin(t * 0.31f) + 0.012f * m.kick
                x.put("c", r * cos(a), r * sin(a)); x.put("turn", cos(t * 0.05f), sin(t * 0.05f)); x.put("zoom", 1.15f - 0.25f * sin(t * 0.11f))
            }
            VizStyle.Raphson -> {
                val v = x.numbers.getOrPut("root") { FloatArray(10) }
                for (i in 0 until 5) { val a = i * TAU / 5 + t * 0.1f; val r = 0.75f + 0.22f * sin(t * 0.3f + i * 1.9f); v[i * 2] = r * cos(a); v[i * 2 + 1] = r * sin(a) }
                x.put("rate", 1f + 0.15f * sin(t * 0.2f), 0.35f * sin(t * 0.13f))
            }
            VizStyle.Young -> { x.put("gap", 0.14f + 0.06f * sin(t * 0.25f)); x.put("wave", 0.062f + 0.012f * sin(t * 0.17f)) }
            VizStyle.Einstein -> { val a = 0.15f + 0.11f * sin(t * 0.1f); x.put("tilt", cos(a), sin(a)) }
            VizStyle.Chladni -> { turnTo(plates.size, 8); x.put("mode", plates[was][0], plates[was][1], plates[now][0], plates[now][1]); x.put("mixing", ease) }
            VizStyle.Schrodinger -> {
                turnTo(states.size, 12); val a = states[now]; val b = states[(now + 1) % states.size]; val mix = 0.5f + 0.5f * sin(t * 0.35f)
                x.put("one", a[0].toFloat(), a[1].toFloat(), a[2].toFloat()); x.put("two", b[0].toFloat(), b[1].toFloat(), b[2].toFloat()); x.put("peak", peaks[now], peaks[(now + 1) % states.size])
                // Dims for a moment while the state changes
                val up = 0.25f + 0.75f * ease; x.put("share", up * sqrt(1 - mix), up * sqrt(mix)); x.put("clock", cos(t * 0.9f), sin(t * 0.9f)); x.put("wide", 52f + 8f * sin(t * 0.13f))
            }
            else -> {}
        }
        give(x)
    }

    // ---- Hopf: a ball in four dimensions is made of circles, and every two of them are linked

    private fun hopf() {
        val steps = 72; val size = s * 0.212f * (1 + 0.05f * m.bass); val spin = m.t * 0.35f; val ca = cos(m.t * 0.17f); val sa = sin(m.t * 0.17f); val tip = 0.5f + 0.35f * sin(m.t * 0.13f); val ct = cos(tip); val st = sin(tip)
        e.add = true
        for (band in 0 until 4) {
            val lat = 0.55f + band * 0.52f + 0.18f * sin(m.t * 0.3f + band); val l = m.level(band / 4f + 0.05f); val a = cos(lat / 2); val b = sin(lat / 2); val many = 9 + band * 3
            for (k in 0 until many) {
                val psi = k * TAU / many + spin * (if (band % 2 == 0) 1 else -1) * 0.6f; var light = 0f
                for (i in 0 until steps) {
                    val xi = i * TAU / steps; val x = a * cos(xi); val y = a * sin(xi); val u = b * cos(xi + psi); val v = b * sin(xi + psi)
                    // From four dimensions to three, as a lamp at the pole would throw the shadow
                    val g = 1 / max(0.10f, 1 - v); val px = x * g; val py = y * g; val pz = u * g; val far = 1 / (1 + 0.16f * hypot(px, hypot(py, pz)))
                    val x1 = (px * ca - py * sa) * far; val y1 = (px * sa + py * ca) * far; val z1 = pz * far; val y2 = y1 * ct - z1 * st; val z2 = y1 * st + z1 * ct; val near = 1 / (1.35f - 0.11f * z2)
                    p(cx + x1 * size * near * 1.7f, cy + y2 * size * near * 1.7f); light += near
                }
                val c = tone(pong(k * 2f / many + band * 0.21f + m.t * 0.05f)); val on = (light / steps * 1.3f - 0.45f).coerceIn(0.35f, 1f) * (0.42f + 0.7f * l)
                if (l > 0.30f) glowing(s * (0.0020f + 0.0026f * l), c, on, true) else line(s * 0.0036f, fade(c, on * 1.4f), true)
            }
        }
    }

    // ---- Times tables: join each point on a circle to its double, its triple, and everything between

    private fun tables() {
        // Lingers at whole numbers, where the hearts and petals close, and turns back before the lines become a tangle
        val at = 2 + 9 * pong(m.t * 0.011f); val points = 260; val times = at - 0.13f * sin(TAU * at); val r = s * 0.45f; val turn = -TAU / 4; val groups = 13
        e.add = true
        for (g in 0 until groups) {
            var i = g; val l = m.level(g / (groups - 1f))
            while (i < points) { val a = i * TAU / points + turn; val b = i * times * TAU / points + turn; p(cx + cos(a) * r, cy + sin(a) * r); p(cx + cos(b) * r, cy + sin(b) * r); i += groups }
            val held = n; lines(s * (0.0016f + 0.0020f * l + 0.0022f * m.kick), fade(tone(pong(g / 6.5f + m.t * 0.05f)), 0.16f + 0.45f * l + 0.32f * m.kick)); n = 0; if (held == 0) continue
        }
        for (i in 0 until 160) { val a = i * TAU / 160; p(cx + cos(a) * r, cy + sin(a) * r) }
        glowing(s * 0.004f, tone(0.5f), 0.6f + 0.4f * m.kick, true)
        // The sound itself stands around the circle
        for (g in 0 until 4) {
            for (i in g until 120 step 4) { val a = i * TAU / 120 + turn; val l = m.level(1 - abs(i / 60f - 1)); val r0 = r * 1.035f; val r1 = r0 + (far - r) * (0.03f + 0.62f * l * l); p(cx + cos(a) * r0, cy + sin(a) * r0); p(cx + cos(a) * r1, cy + sin(a) * r1) }
            lines(s * 0.009f, fade(tone(g / 3f), 0.55f))
        }
    }

    // ---- Four dimensions: a cube of cubes, and round it the 24-cell, which has no equal in our space

    private val cube by lazy { shape((0 until 16).map { v -> FloatArray(4) { if (v shr it and 1 == 1) 1f else -1f } }, 2f) }
    private val cell24 by lazy { shape((0 until 4).flatMap { a -> (a + 1 until 4).flatMap { b -> listOf(1f, -1f).flatMap { x -> listOf(1f, -1f).map { y -> FloatArray(4).also { v -> v[a] = x; v[b] = y } } } } }, sqrt(2f)) }
    private class Shape(val corners: List<FloatArray>, val sides: IntArray)
    private fun shape(c: List<FloatArray>, side: Float): Shape {
        val o = ArrayList<Int>()
        for (a in c.indices) for (b in a + 1 until c.size) { var d = 0f; for (k in 0 until 4) d += (c[a][k] - c[b][k]).let { it * it }; if (abs(sqrt(d) - side) < 1e-3f) { o += a; o += b } }
        return Shape(c, o.toIntArray())
    }

    private fun tesseract() {
        val spins = floatArrayOf(m.t * 0.31f, m.t * 0.23f, m.t * 0.17f, 0.4f + m.t * 0.11f); val tall = min(1.45f, h / s); val flat = min(1.45f, w / s)
        fun show(f: Shape, size: Float, back: Boolean) {
            val x = FloatArray(f.corners.size); val y = FloatArray(f.corners.size); val d = FloatArray(f.corners.size)
            for ((i, v) in f.corners.withIndex()) {
                val a = v.copyOf(); val dir = if (back) -1 else 1
                fun spin(p: Int, q: Int, by: Float) { val c = cos(by * dir); val s = sin(by * dir); val u = a[p] * c - a[q] * s; a[q] = a[p] * s + a[q] * c; a[p] = u }
                spin(0, 3, spins[0]); spin(1, 3, spins[1]); spin(0, 2, spins[2]); spin(1, 2, spins[3])
                val g = 1 / (2.9f - a[3]); val z = a[2] * g; val k = g / (1.25f - z * 0.5f) * size; x[i] = cx + a[0] * k * flat; y[i] = cy + a[1] * k * tall; d[i] = ((a[3] + 2) / 4).coerceIn(0f, 1f)
            }
            for (j in f.sides.indices step 2) {
                val a = f.sides[j]; val b = f.sides[j + 1]; val q = (d[a] + d[b]) / 2; val l = m.level(fract(j / f.sides.size.toFloat() * 2)); p(x[a], y[a]); p(x[b], y[b])
                val c = tone(pong(q * 1.6f + m.t * 0.06f + if (back) 0.5f else 0f)); if (back) line(s * (0.0018f + 0.002f * q + 0.007f * l), fade(c, 0.08f + 0.18f * q + 0.62f * l)) else glowing(s * (0.0025f + 0.005f * q) * (0.6f + 1.7f * l), blend(c, -1, 0.5f * l), 0.22f + 0.35f * q + 0.55f * l)
            }
            if (back) return
            for (i in x.indices) { val l = m.level(i / (x.size - 1f)); p(x[i], y[i]); val held = n; flares(held, s * (0.02f + 0.03f * d[i] + 0.03f * m.kick + 0.17f * l), fade(tone(i / (x.size - 1f)), 0.10f + 0.34f * l)); dots(s * (0.010f + 0.020f * d[i]), fade(blend(tone(1f), -1, 0.6f), 0.95f)) }
        }
        e.add = true; val grow = 1 + 0.06f * m.bass + 0.04f * m.kick
        // Rays of sound stand behind it, low notes at the bottom, and the shape throws its shadow over them
        for (i in 0 until 120) { val a = TAU / 4 + i * TAU / 120; val l = m.level(1 - abs(i / 60f - 1)); val r0 = s * 0.40f; val r1 = r0 + (far * 0.96f - r0) * l * l; p(cx + cos(a) * r0, cy + sin(a) * r0); p(cx + cos(a) * r1, cy + sin(a) * r1); lines(s * 0.010f, fade(tone(pong(i / 60f)), 0.10f + 0.40f * l)) }
        show(cell24, s * 0.98f * grow, true); show(cube, s * 0.56f * grow, false); show(cube, s * 0.25f * grow, false)
    }

    // ---- Chaos: seven double pendulums let go almost alike. Within seconds each goes its own way.

    private val swings = 7; private val swing = Array(swings) { DoubleArray(4) }; private val path = Array(swings) { FloatArray(2 * 190) }; private var pathN = 0; private var swingAt = -1; private var sincePath = 0f; private var seen = 0f

    private fun pull(v: DoubleArray, o: DoubleArray) {
        val d = v[0] - v[1]; val k = 3 - cos(2 * d); val g = 9.8
        o[0] = v[2]; o[1] = v[3]
        o[2] = (-3 * g * sin(v[0]) - g * sin(v[0] - 2 * v[1]) - 2 * sin(d) * (v[3] * v[3] + v[2] * v[2] * cos(d))) / k
        o[3] = 2 * sin(d) * (2 * v[2] * v[2] + 2 * g * cos(v[0]) + v[3] * v[3] * cos(d)) / k
    }
    private val k1 = DoubleArray(4); private val k2 = DoubleArray(4); private val k3 = DoubleArray(4); private val k4 = DoubleArray(4); private val tmp = DoubleArray(4)

    private fun pendulum() {
        val now = m.beats / 40
        // The old set fades away before a new one is let go
        seen = if (now != swingAt) seen - m.dt * 1.4f else min(1f, seen + m.dt * 1.4f)
        if (now != swingAt && seen <= 0f) { seen = 0f; swingAt = now; val a = 1.7 + rnd.nextDouble() * 1.2; val b = 1.2 + rnd.nextDouble() * 2.0; for (i in 0 until swings) { swing[i][0] = a + i * 0.004; swing[i][1] = b; swing[i][2] = 0.0; swing[i][3] = 0.0 }; pathN = 0 }
        val time = m.dt * (0.45f + 0.9f * m.loud + 0.9f * m.kick); val parts = 6; val dt = time / parts.toDouble()
        for (v in swing) repeat(parts) {
            pull(v, k1); for (i in 0..3) tmp[i] = v[i] + dt / 2 * k1[i]; pull(tmp, k2); for (i in 0..3) tmp[i] = v[i] + dt / 2 * k2[i]; pull(tmp, k3); for (i in 0..3) tmp[i] = v[i] + dt * k3[i]; pull(tmp, k4)
            for (i in 0..3) v[i] += dt / 6 * (k1[i] + 2 * k2[i] + 2 * k3[i] + k4[i])
        }
        val arm = min(min(w, h) * 0.235f, max(w, h) * 0.2f); val oy = cy - (if (h > w) h * 0.04f else 0f); sincePath += m.dt; val add = sincePath > 1 / 50f; if (add) { sincePath = 0f; if (pathN == 190) for (q in path) System.arraycopy(q, 2, q, 0, 378) else pathN++ }
        e.add = true
        for (i in 0 until swings) {
            val v = swing[i]; val x1 = cx + sin(v[0]).toFloat() * arm; val y1 = oy + cos(v[0]).toFloat() * arm; val x2 = x1 + sin(v[1]).toFloat() * arm; val y2 = y1 + cos(v[1]).toFloat() * arm; val q = path[i]; val c = tone(i / (swings - 1f)); val l = m.level(i / (swings - 1f) * 0.9f)
            if (pathN > 0) { q[pathN * 2 - 2] = x2; q[pathN * 2 - 1] = y2 }
            val chunk = 19
            for (j in 0 until pathN - 1 step chunk) { for (k in j..min(pathN - 1, j + chunk)) p(q[k * 2], q[k * 2 + 1]); val on = ((j + chunk) / pathN.toFloat()).coerceAtMost(1f) * seen; if (on > 0.55f) glowing(s * (0.0018f + 0.004f * l * on + 0.0045f * m.kick * on), c, on * on * (0.40f + 0.4f * l + 0.45f * m.kick)) else line(s * 0.0032f, fade(c, on * on * 0.9f)) }
            p(cx, oy); p(x1, y1); p(x2, y2); line(s * 0.005f, fade(blend(c, -1, 0.3f), 0.55f * seen))
            p(x1, y1); p(x2, y2); val held = n; flares(held, s * (0.050f + 0.10f * m.kick), fade(c, (0.22f + 0.30f * m.kick) * seen)); dots(s * (0.022f + 0.012f * m.kick), fade(blend(c, -1, 0.5f), seen))
        }
        p(cx, oy); dots(s * 0.018f, -1)
    }

    // ---- Huygens: pendulums whose lengths differ by just enough to drift apart and meet again

    private fun huygens() {
        val many = 44; val up = h >= w; val long = max(w, h); val wide = s * 0.40f; val cycle = m.t * 0.022f
        fun place(i: Int, back: Float) { val u = (i + 0.5f) / many; val a = sin((cycle * TAU - back) * (24 + i * 0.5f)) * wide * (0.82f + 0.18f * m.level(u)); val o = u * long; if (up) p(cx + a, o) else p(o, cy + a) }
        e.add = true
        for (g in 9 downTo 1) { for (i in 0 until many) place(i, g * 0.0042f); line(s * 0.004f, fade(tone(pong(g * 0.12f + m.t * 0.05f)), (0.24f + 0.40f * m.kick) * (1 - g / 10f)), keep = true); n = 0 }
        for (i in 0 until many) place(i, 0f)
        glowing(s * (0.003f + 0.003f * m.bass + 0.005f * m.kick), tone(0.5f), 0.65f + 0.35f * m.kick)
        for (i in 0 until many) {
            val u = (i + 0.5f) / many; val l = m.level(1 - abs(u * 2 - 1)); val c = tone(pong(u * 2 + m.t * 0.05f)); val fat = long / many
            for (g in 7 downTo 1) { place(i, g * 0.0026f); dots(fat * (0.62f - 0.05f * g), fade(c, 0.13f * (1 - g / 8f))) }
            place(i, 0f); val held = n; flares(held, fat * (1.3f + 1.1f * l + 1.6f * m.kick), fade(c, 0.12f + 0.2f * l + 0.28f * m.kick)); e.dots(xy, held, fat * (0.62f + 0.30f * l), fade(c, 0.9f)); dots(fat * (0.26f + 0.16f * l), -1)
        }
    }

    // ---- Three bodies chasing each other round one figure of eight, in space that bends around them

    private val body = doubleArrayOf(-0.97000436, 0.24308753, 0.0, 0.0, 0.97000436, -0.24308753); private val speed = doubleArrayOf(0.466203685, 0.43236573, -0.93240737, -0.86473146, 0.466203685, 0.43236573)
    private val force = DoubleArray(6); private val tracks = Array(3) { FloatArray(2 * 120) }; private var trackN = 0; private var sinceTrack = 0f

    private fun gravity() {
        force.fill(0.0)
        for (a in 0 until 3) for (b in 0 until 3) if (a != b) { val dx = body[b * 2] - body[a * 2]; val dy = body[b * 2 + 1] - body[a * 2 + 1]; val d = dx * dx + dy * dy; val g = 1 / (d * sqrt(d)); force[a * 2] += dx * g; force[a * 2 + 1] += dy * g }
    }

    private fun bodies() {
        val dt = min(0.12f, m.dt * (0.5f + 1.4f * m.loud)) / 16.0
        repeat(16) { gravity(); for (i in 0 until 6) { speed[i] += force[i] * dt / 2; body[i] += speed[i] * dt }; gravity(); for (i in 0 until 6) speed[i] += force[i] * dt / 2 }
        val up = h > w; val size = min(max(w, h) * 0.36f, s * 1.05f); sinceTrack += m.dt
        if (sinceTrack > 1 / 45f) { sinceTrack = 0f; if (trackN == 120) for (q in tracks) System.arraycopy(q, 2, q, 0, 238) else trackN++ }
        val at = FloatArray(6); for (i in 0 until 3) { val x = body[i * 2].toFloat() * size; val y = body[i * 2 + 1].toFloat() * size; at[i * 2] = cx + if (up) y else x; at[i * 2 + 1] = cy + if (up) x else -y; if (trackN > 0) { tracks[i][trackN * 2 - 2] = at[i * 2]; tracks[i][trackN * 2 - 1] = at[i * 2 + 1] } }
        val gap = s / 15f; val nx = (w / gap / 2).toInt() + 2; val ny = (h / gap / 2).toInt() + 2; val pull = s * (0.055f + 0.05f * m.bass); val soft = s * s * 0.012f
        fun bend(x: Float, y: Float) { var u = x; var v = y; for (i in 0 until 3) { val dx = at[i * 2] - x; val dy = at[i * 2 + 1] - y; val d = dx * dx + dy * dy; val g = pull * s * 0.22f / (d + soft); val k = min(0.75f, g); u += dx * k; v += dy * k }; p(u, v) }
        for (dir in 0..1) for (i in (if (dir == 0) -ny..ny else -nx..nx)) {
            val span = if (dir == 0) nx else ny; for (j in -span * 2..span * 2) { val a = j * gap / 2; val b = i * gap; if (dir == 0) bend(cx + a, cy + b) else bend(cx + b, cy + a) }
            val l = m.level(abs(i) / (if (dir == 0) ny else nx).toFloat()); line(s * 0.0028f, fade(tone(0.15f + 0.35f * l), 0.22f + 0.5f * l))
        }
        e.add = true
        for (i in 0 until 3) {
            val c = tone(i / 2f); val q = tracks[i]; val chunk = 15
            for (j in 0 until trackN - 1 step chunk) { for (k in j..min(trackN - 1, j + chunk)) p(q[k * 2], q[k * 2 + 1]); val on = ((j + chunk) / trackN.toFloat()).coerceAtMost(1f); glowing(s * 0.009f * on, c, on * on) }
            p(at[i * 2], at[i * 2 + 1]); val held = n; flares(held, s * (0.20f + 0.10f * m.kick), fade(c, 0.13f)); flares(held, s * (0.11f + 0.04f * m.kick), fade(c, 0.35f)); e.dots(xy, held, s * 0.062f, fade(blend(c, -1, 0.4f), 0.9f)); dots(s * 0.034f, -1)
        }
    }

    // ---- Tesla: a glass globe full of threads of light, with a wave leaving it on every beat

    private val pulses = FloatArray(16) { if (it % 2 == 0) 9f else 0f }; private var nextPulse = 0; private var pulseBeat = -1

    /** False on devices that cannot draw it, which get [tesla] instead. */
    private fun globe(): Boolean {
        for (i in 0 until 8) pulses[i * 2] = min(30f, pulses[i * 2] + m.dt)
        if (m.beats != pulseBeat) { pulseBeat = m.beats; pulses[nextPulse * 2] = 0f; pulses[nextPulse * 2 + 1] = 0.5f + 0.7f * m.bass; nextPulse = (nextPulse + 1) % 8 }
        val x = made.getOrPut(VizStyle.Tesla) { Effect("tesla") }
        x.put("t", m.t % 3600f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("orb", 0.31f + 0.008f * m.kick + 0.008f * m.bass)
        pulses.copyInto(x.numbers.getOrPut("wave") { FloatArray(16) })
        return give(x)
    }

    // The simpler coil: sparks that find their way to the edge

    private val arcs = 9; private val steps = 49; private val sparks = Array(arcs) { FloatArray(steps * 2) }; private val aim = FloatArray(arcs) { it * TAU / arcs }; private val strength = FloatArray(arcs); private var sinceSpark = 1f

    private fun tesla() {
        sinceSpark += m.dt; val fresh = sinceSpark > 0.055f; if (fresh) sinceSpark = 0f; val r0 = s * (0.085f + 0.012f * m.kick)
        e.add = true
        for (i in 0 until arcs) {
            val l = m.level(i / (arcs - 1f)); val q = sparks[i]; strength[i] = max(l, strength[i] - m.dt * 2.2f)
            if (fresh) {
                aim[i] += (rnd.nextFloat() - 0.5f) * 0.34f + 0.012f; if (m.kick > 0.93f && rnd.nextFloat() < 0.35f) aim[i] = rnd.nextFloat() * TAU
                val a = aim[i]; val reach = (far * 1.02f - r0) * min(1f, 0.22f + 1.15f * strength[i]); q[0] = cos(a) * r0; q[1] = sin(a) * r0; val b = a + (rnd.nextFloat() - 0.5f) * 0.5f; q[steps * 2 - 2] = q[0] + cos(b) * reach; q[steps * 2 - 1] = q[1] + sin(b) * reach
                // Halve each piece again and again, pushing the middle aside a little less each time
                var gap = steps - 1; var push = reach * 0.17f
                while (gap > 1) { for (k in 0 until steps - 1 step gap) { val c = k + gap / 2; if (gap % 2 == 0) { val dx = q[(k + gap) * 2] - q[k * 2]; val dy = q[(k + gap) * 2 + 1] - q[k * 2 + 1]; val d = hypot(dx, dy) + 1e-3f; val o = (rnd.nextFloat() - 0.5f) * 2 * push; q[c * 2] = (q[k * 2] + q[(k + gap) * 2]) / 2 - dy / d * o; q[c * 2 + 1] = (q[k * 2 + 1] + q[(k + gap) * 2 + 1]) / 2 + dx / d * o } else for (z in 1 until gap) { val t = z / gap.toFloat(); val o = (rnd.nextFloat() - 0.5f) * push; q[(k + z) * 2] = q[k * 2] + (q[(k + gap) * 2] - q[k * 2]) * t + o; q[(k + z) * 2 + 1] = q[k * 2 + 1] + (q[(k + gap) * 2 + 1] - q[k * 2 + 1]) * t + o } }; if (gap % 2 == 1) break; gap /= 2; push *= 0.56f }
            }
            val c = tone(pong(i * 0.26f + m.t * 0.05f)); val on = (0.25f + 0.9f * strength[i]).coerceAtMost(1f)
            for (k in 0 until steps) p(cx + q[k * 2], cy + q[k * 2 + 1])
            line(s * (0.020f + 0.045f * strength[i]), fade(c, 0.05f + 0.07f * on), keep = true); glowing(s * (0.002f + 0.0055f * strength[i]), c, on)
            // Two side branches, copies of the main path bent away
            for (b in 0..1) { val from = 12 + b * 14 + i % 5; val turn = (if (b == 0) 0.7f else -0.6f); val ct = cos(turn) * 0.62f; val st = sin(turn) * 0.62f; for (k in from until min(steps, from + 16)) { val dx = q[k * 2] - q[from * 2]; val dy = q[k * 2 + 1] - q[from * 2 + 1]; p(cx + q[from * 2] + dx * ct - dy * st, cy + q[from * 2 + 1] + dx * st + dy * ct) }; glowing(s * (0.0014f + 0.0025f * strength[i]), c, on * 0.6f) }
        }
        p(cx, cy); val held = n
        flares(held, r0 * (6.5f + 3.5f * m.kick), fade(tone(0.4f), 0.35f + 0.25f * m.loud))
        e.dots(xy, held, r0 * 2, fade(blend(tone(0.5f), DARK, 0.45f), 1f)); e.dots(xy, held, r0 * 1.5f, fade(tone(0.6f), 0.5f)); dots(r0 * (0.7f + 0.5f * m.kick), fade(-1, 0.9f))
    }
}
