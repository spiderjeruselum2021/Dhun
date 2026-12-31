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

/* Painted scenes with someone in them: dancers over a lotus pond, a dancer in a storm of petals, a traveller on a bridge, and a jellyfish. */

class DanceStage(private val rnd: Random) : Halls() {
    private val made = HashMap<VizStyle, Effect>()
    private val pi = PI.toFloat()
    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        val x = made.getOrPut(style) { Effect(style.name.lowercase()) }; live(x); who = 0
        // The next pose is chosen a little before its beat, so that it arrives on it
        val nextDue = due; if (nextDue < 0.26f && !chosen && (tempo.gap > 0.55f || (beat + 1) % 2 == 0)) { chosen = true; turn1++ }; if (nextDue > 0.30f) chosen = false
        if (!give(x)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.4f), DARK)
        when (style) { VizStyle.Apsaras -> apsaras(); VizStyle.Petals -> petals(); VizStyle.Blossom -> { follow(); blossom() }; VizStyle.Jellyfish -> reef(); else -> {} }
        light = false; allLights(); unfilm(); e.add = false
    }

    // ---- Poses. The dancer decides only where hands, feet and hips should go; springs carry them there, and elbows and knees follow from the length of the bones

    private var chosen = false; private var turn1 = 0; private var who = 0
    // Front hands left and right, back hands left and right, hip, feet left and right, in parts of the dancer's height
    private val poses = arrayOf(
        floatArrayOf(-0.13f, 1.00f, 0.31f, 0.93f, -0.34f, 0.62f, 0.12f, 0.72f, -0.045f, -0.03f, 0.00f, 0.20f, 0.10f),
        floatArrayOf(-0.32f, 0.92f, 0.12f, 1.01f, -0.10f, 0.70f, 0.35f, 0.62f, 0.045f, -0.20f, 0.10f, 0.03f, 0.00f),
        floatArrayOf(-0.04f, 1.03f, 0.04f, 1.03f, -0.33f, 0.76f, 0.33f, 0.76f, -0.020f, -0.03f, 0.00f, 0.09f, 0.16f),
        floatArrayOf(-0.36f, 0.77f, 0.05f, 0.69f, -0.26f, 0.50f, 0.34f, 0.88f, 0.040f, -0.13f, 0.00f, 0.12f, 0.02f),
        floatArrayOf(-0.05f, 0.69f, 0.36f, 0.77f, -0.34f, 0.88f, 0.26f, 0.50f, -0.040f, -0.12f, 0.02f, 0.13f, 0.00f),
        floatArrayOf(-0.30f, 0.66f, 0.30f, 0.66f, -0.27f, 0.98f, 0.27f, 0.98f, 0.030f, -0.10f, 0.15f, 0.03f, 0.00f),
        floatArrayOf(-0.24f, 1.00f, 0.20f, 0.60f, -0.35f, 0.72f, 0.33f, 0.80f, 0.050f, -0.17f, 0.00f, 0.08f, 0.04f),
        floatArrayOf(-0.20f, 0.60f, 0.24f, 1.00f, -0.33f, 0.80f, 0.35f, 0.72f, -0.050f, -0.08f, 0.04f, 0.17f, 0.00f),
        floatArrayOf(-0.03f, 0.74f, 0.03f, 0.74f, -0.30f, 0.94f, 0.30f, 0.94f, 0.000f, -0.05f, 0.00f, 0.05f, 0.00f),
        floatArrayOf(-0.33f, 0.88f, 0.33f, 0.88f, -0.22f, 0.55f, 0.22f, 0.55f, -0.045f, 0.00f, 0.00f, 0.24f, 0.13f),
        floatArrayOf(0.10f, 0.90f, 0.35f, 0.84f, -0.30f, 0.70f, 0.20f, 0.98f, 0.048f, -0.24f, 0.12f, 0.02f, 0.00f))
    /** One dancer's joints: angle and reach of four arms, which way each elbow bends, hip and feet, all on springs. */
    private inner class Limbs(val id: Int) { val x = FloatArray(20); val v = FloatArray(20); val aim = FloatArray(20); var now = -1; var wait = 0f; val chain = FloatArray(4 * 9); var strung = false; val push = FloatArray(4) }
    private val limbs = ArrayList<Limbs>()
    private val b = FloatArray(25); private lateinit var self: Limbs
    private val shoulderX = floatArrayOf(-0.066f, 0.066f, -0.066f, 0.066f)
    private fun pose(lag: Int) {
        while (limbs.size <= who) limbs += Limbs(limbs.size); val f = limbs[who++]; self = f; val at0 = f.now
        val want = turn1 * (if (f.id % 2 == 0) 3 else 4) + lag * 5; if (f.now != want) { f.wait -= dt; if (f.now < 0 || f.wait <= 0f) { f.now = want; f.wait = 0.05f * (f.id % 4) } }
        val g = poses[((f.now % poses.size) + poses.size) % poses.size]; val beatWave = cos(pi * (beat % 2 + (1 - due / tempo.gap).coerceIn(0f, 1f)))
        for (i in 0..3) { val hx = g[i * 2] - shoulderX[i]; val hy = g[i * 2 + 1] - 0.765f; val far0 = hypot(hx, hy).coerceIn(0.10f, 0.302f); var a = kotlin.math.atan2(hy, hx); val old = f.x[i]; while (a - old > pi) a -= TAU; while (a - old < -pi) a += TAU; f.aim[i] = a + 0.10f * beatWave * (if (i % 2 == 0) 1 else -1) + 0.05f * sin(clock * 1.1f + i * 1.9f + lag); f.aim[4 + i] = far0 + 0.012f * sin(clock * 1.6f + i); val side = if (i % 2 == 0) -1f else 1f; f.aim[8 + i] = if (hy > 0.02f) side else -side }
        f.aim[12] = g[8] * 1.15f + 0.016f * beatWave; for (i in 0..3) f.aim[13 + i] = g[9 + i]
        if (at0 < 0) f.aim.copyInto(f.x)
        // Hips lead, arms follow, hands come last and swing a little too far
        val steps = if (dt > 0.02f) 2 else 1; val h1 = dt / steps; repeat(steps) { for (i in 0 until 17) { val k = when { i < 4 -> 74f; i < 8 -> 95f; i < 12 -> 60f; i == 12 -> 120f; else -> 130f }; val c = when { i < 4 -> 10.5f; i < 12 -> 14f; i == 12 -> 15f; else -> 19f }; f.v[i] += ((f.aim[i] - f.x[i]) * k - f.v[i] * c) * h1; f.x[i] += f.v[i] * h1 } }
        val up = 0.15f; val fore = 0.16f
        for (i in 0..3) { val r = f.x[4 + i].coerceIn(0.05f, up + fore - 0.002f); val a = f.x[i]; val along = (up * up - fore * fore + r * r) / (2 * r); val out1 = sqrt(max(0f, up * up - along * along)) * f.x[8 + i].coerceIn(-1f, 1f); val ca = cos(a); val sa = sin(a); val sx = shoulderX[i] + f.x[12] * 0.4f * 0f; b[i * 4] = sx + ca * along - sa * out1 * -1f; b[i * 4 + 1] = 0.765f + sa * along - ca * out1; b[i * 4 + 2] = sx + ca * r; b[i * 4 + 3] = 0.765f + sa * r }
        b[16] = f.x[12]
        // Legs: the hip sinks as she bends her knees, and the feet stay where they are
        sink = 0.055f * (ready * 0.8f - hop * 0.55f).coerceIn(-0.4f, 1f) + 0.030f; val hy = 0.50f - sink
        for (k in 0..1) { val side = k * 2 - 1f; val hx = b[16] + side * 0.035f; val fx = f.x[13 + k * 2]; val fy = max(0f, f.x[14 + k * 2]); val d = hypot(fx - hx, fy - hy).coerceIn(0.10f, 0.484f); val ux = (fx - hx) / d; val uy = (fy - hy) / d; val along = d / 2; val out1 = sqrt(max(0f, 0.243f * 0.243f - along * along)); b[17 + k * 4] = hx + ux * along + (if (side > 0) -uy else uy) * out1; b[18 + k * 4] = hy + uy * along + (if (side > 0) ux else -ux) * out1; b[19 + k * 4] = hx + ux * d; b[20 + k * 4] = hy + uy * d }
    }
    private var sink = 0f
    private fun drag0(i: Int) = self.v[i / 4]
    /** A rope of eight points that hangs from (ax, ay), for hair. It is thrown about by every move of the head. */
    private fun chain(f: Limbs, ax: Float, ay: Float, long: Float, wx: Float, wy: Float) {
        val c = f.chain; val k = 9; if (!f.strung) { f.strung = true; for (i in 0 until k) { c[i * 4] = ax + wx * i * long / 8; c[i * 4 + 1] = ay + long * i / 8; c[i * 4 + 2] = c[i * 4]; c[i * 4 + 3] = c[i * 4 + 1] } }
        if (hypot(c[0] - ax, c[1] - ay) > long * 2) { val dx = ax - c[0]; val dy = ay - c[1]; for (i in 0 until k) { c[i * 4] += dx; c[i * 4 + 1] += dy; c[i * 4 + 2] += dx; c[i * 4 + 3] += dy } }
        val keep = 0.12f.pow(dt); for (i in 1 until k) { val x = c[i * 4]; val y = c[i * 4 + 1]; val t = i / 8f; val gust = 0.75f + 0.45f * sin(clock * 2.3f - t * 3f + f.id) + 0.8f * max(0f, hop); c[i * 4] = x + (x - c[i * 4 + 2]) * keep + wx * long * gust * dt * dt; c[i * 4 + 1] = y + (y - c[i * 4 + 3]) * keep + (wy + 0.4f * sin(clock * 3.1f - t * 4f)) * long * dt * dt; c[i * 4 + 2] = x; c[i * 4 + 3] = y }
        c[0] = ax; c[1] = ay; val seg = long / 8; repeat(5) { for (i in 1 until k) { val dx = c[i * 4] - c[i * 4 - 4]; val dy = c[i * 4 + 1] - c[i * 4 - 3]; val d = hypot(dx, dy) + 1e-3f; val o1 = (d - seg) / d; if (i == 1) { c[4] -= dx * o1; c[5] -= dy * o1 } else { c[i * 4] -= dx * o1 * 0.5f; c[i * 4 + 1] -= dy * o1 * 0.5f; c[i * 4 - 4] += dx * o1 * 0.5f; c[i * 4 - 3] += dy * o1 * 0.5f } } }
    }
    /** One lock of the hair on that rope: [u] from -1 to 1 says where it lies. */
    private fun lock(f: Limbs, u: Float, spread: Float, r: Float, short: Float, tint: (Float) -> Int) {
        val c = f.chain; val a = FloatArray(7 * 3); for (i in 0..6) { val t = i / 6f * 8 * short; val j = min(7, t.toInt()); val q1 = t - j; val x = mixed(c[j * 4], c[j * 4 + 4], q1); val y = mixed(c[j * 4 + 1], c[j * 4 + 5], q1); val dx = c[j * 4 + 4] - c[j * 4]; val dy = c[j * 4 + 5] - c[j * 4 + 1]; val d = hypot(dx, dy) + 1e-3f; val o1 = u * spread * (0.22f + 0.78f * smooth(i / 6f * 1.3f)) + spread * 0.16f * sin(i * 1.3f - clock * 2.4f + u * 5f) * i / 6f; a[i * 3] = x - dy / d * o1; a[i * 3 + 1] = y + dx / d * o1; a[i * 3 + 2] = r * (1.05f - (i / 6f).pow(1.8f)) }
        form(a, 6, 1f, tint)
    }

    /** A sheet of cloth that hangs from the line a–b and blows about. Every so often there is a small flower on it when [bloom] is given. */
    private fun sheet(ax: Float, ay: Float, bx: Float, by: Float, fx: Float, fy: Float, gx: Float, gy: Float, wave: Float, phase: Float, c0: Int, c1: Int, hem: Int, bloom: Int = 0, see: Float = 1f) {
        val cols = 9; val rows = 11
        // Seen edge-on a sheet would be a spike: it always shows some of its width
        val ex = bx - ax; val ey = by - ay; val el = hypot(ex, ey) + 1e-3f; val fl = hypot(fx, fy) + 1e-3f; val cross = (ex * fy - ey * fx) / (el * fl); val side1 = if (cross < 0) -1f else 1f; val lack = (0.38f - abs(cross)).coerceAtLeast(0f) * el * side1; val wx = fy / fl * lack; val wy = -fx / fl * lack
        fun X(u: Float, v: Float): Float { val k = sin(v * 4.2f - clock * 2.6f + phase + u * 2.5f) * wave * v; return mixed(ax, bx, u) + wx * u * (0.3f + 0.7f * v) + mixed(fx, gx, u) * v + k * 0.6f }
        fun Y(u: Float, v: Float): Float = mixed(ay, by, u) + wy * u * (0.3f + 0.7f * v) + mixed(fy, gy, u) * v + cos(v * 3.4f - clock * 2.2f + phase + u * 3.1f) * wave * v * 0.7f
        for (r in 0 until rows) for (c in 0 until cols) { val u0 = c / cols.toFloat(); val u1 = (c + 1f) / cols; val v0 = r / rows.toFloat(); val v1 = (r + 1f) / rows; val fold = 0.80f + 0.26f * sin(u0 * 13f + phase * 3 + sin(v0 * 4.2f - clock * 2.6f + phase) * 1.8f * v0); val base = if (r == rows - 1) hem else blend(c0, c1, v0); val low = if (r == rows - 1) hem else blend(c0, c1, v1); q(X(u0, v0), Y(u0, v0), X(u1, v0), Y(u1, v0), X(u1, v1), Y(u1, v1), X(u0, v1), Y(u0, v1), fade(lit(base, fold), see), fade(lit(low, fold), see)) }
        // Soft edges all round
        for (z in 0..1) for (r in 0 until rows) { val v0 = r / rows.toFloat(); val v1 = (r + 1f) / rows; hair(X(z.toFloat(), v0), Y(z.toFloat(), v0), X(z.toFloat(), v1), Y(z.toFloat(), v1), 1.2f, lit(blend(c0, c1, v0), 0.95f), see * 0.8f) }
        for (c in 0 until cols) hair(X(c / cols.toFloat(), 1f), Y(c / cols.toFloat(), 1f), X((c + 1f) / cols, 1f), Y((c + 1f) / cols, 1f), 1.6f, lit(hem, 1.15f), see * 0.9f)
        if (bloom != 0) for (i in 0 until 12) { val u = 0.12f + 0.76f * pick(i, 31); val v = 0.12f + 0.74f * pick(i, 32); val z = hypot(fx, fy) * 0.045f * (0.8f + 0.7f * pick(i, 33)); flower(X(u, v), Y(u, v), z, i * 1f, if (i % 3 == 0) -1 else if (i % 3 == 1) bloom else 0xFFFFD27A.toInt(), 0.92f) }
    }
    private fun flower(x: Float, y: Float, r: Float, turn: Float, c: Int, on: Float) {
        if (x < -r || y < -r || x > w + r || y > h + r) return
        val deep = fade(blend(c, 0xFFC03A6A.toInt(), 0.42f), on); val pale = fade(c, on)
        for (k in 0 until 5) { val a = turn + k * TAU / 5; val ca = cos(a); val sa = sin(a); q(x, y, x + (ca * 0.62f - sa * 0.40f) * r, y + (sa * 0.62f + ca * 0.40f) * r, x + ca * r, y + sa * r, x + (ca * 0.62f + sa * 0.40f) * r, y + (sa * 0.62f - ca * 0.40f) * r, pale, pale); q(x, y, x, y, x + (ca * 0.55f - sa * 0.16f) * r, y + (sa * 0.55f + ca * 0.16f) * r, x + (ca * 0.55f + sa * 0.16f) * r, y + (sa * 0.55f - ca * 0.16f) * r, deep, pale) }
        if (r > 3) oval(x, y, r * 0.13f, r * 0.13f, 0f, fade(0xFFFFE08A.toInt(), on), fade(0xFFE8A040.toInt(), on))
    }
    private fun petal(x: Float, y: Float, a: Float, long: Float, wide: Float, c0: Int, c1: Int, bend: Float = 0f, see: Float = 1f) {
        val ux = sin(a); val uy = -cos(a); val rows = 9; var lx = x; var ly = y; var lw = 0f; var la = c0
        for (i in 1..rows) { val t = i / rows.toFloat(); val k = bend * t * t; val px = x + (ux - uy * k) * long * t; val py = y + (uy + ux * k) * long * t; val pw = wide * sin(pi * t.pow(0.72f)).coerceAtLeast(0f).pow(0.85f); val c = blend(c0, c1, smooth(t * 1.05f)); val vx = -uy; val vy = ux
            for (z in intArrayOf(-1, 1)) { val g = if (z < 0) 1.12f else 0.84f; q(lx, ly, px, py, px + vx * pw * z, py + vy * pw * z, lx + vx * lw * z, ly + vy * lw * z, fade(lit(la, g * 0.92f), see), fade(lit(c, g * 1.10f), see)); hair(lx + vx * lw * z, ly + vy * lw * z, px + vx * pw * z, py + vy * pw * z, 1.2f, blend(c, -1, 0.45f), 0.75f * see) }
            lx = px; ly = py; lw = pw; la = c }
        for (z in -1..1) hair(x, y, x + (ux - uy * bend * 0.6f) * long * 0.8f - uy * z * wide * 0.4f, y + (uy + ux * bend * 0.6f) * long * 0.8f + ux * z * wide * 0.4f, 0.9f, blend(c1, 0xFF8A1A4A.toInt(), 0.4f), 0.28f * see)
    }
    private fun lotus(x: Float, y: Float, z: Float, open: Float, on: Float, pink: Int) {
        val pale = blend(pink, 0xFFFFF0D8.toInt(), 0.75f); if (z > s * 0.1f) { light = true; glow(x, y - z * 0.4f, z * 1.9f, blend(pink, 0xFFFFD080.toInt(), 0.5f), 0.18f + 0.55f * on); light = false }
        for (k in 0 until 9) { val u = k / 4f - 1; petal(x + u * z * 0.12f, y, u * (0.55f + 0.35f * open), z * (1.02f - 0.10f * abs(u)), z * 0.20f, blend(pale, pink, 0.25f), blend(pink, 0xFFB02A6A.toInt(), 0.25f), -u * 0.12f) }
        if (z > s * 0.1f) { light = true; glow(x, y - z * 0.42f, z * 0.75f, 0xFFFFE8A0.toInt(), 0.35f + 0.6f * on); light = false } else later(x, y - z * 0.42f, z * 0.8f, 0xFFFFD090.toInt(), 0.35f * on)
        for (k in 0 until 8) { val i = if (k % 2 == 0) k / 2 else 7 - k / 2; val u = i / 3.5f - 1; petal(x + u * z * 0.16f, y + z * 0.02f, u * (0.95f + 0.38f * open), z * (0.98f - 0.05f * abs(u)), z * 0.21f, pale, pink, u * 0.20f) }
        for (k in 0 until 6) { val i = if (k % 2 == 0) k / 2 else 5 - k / 2; val u = i / 2.5f - 1; petal(x + u * z * 0.10f, y + z * 0.05f, u * (0.62f + 0.50f * open), z * (0.62f + 0.06f * abs(u)), z * 0.20f, blend(pale, -1, 0.2f), blend(pink, -1, 0.10f), u * 0.30f) }
    }

    /** One dancer. [y] is where her feet would be, [z] her height. */
    private fun lady(x: Float, y: Float, z: Float, side: Int, lag: Int, skin: Int, cloth: Int, cloth2: Int, many: Boolean, hazy: Float, wind: Float) {
        pose(lag); val gold = 0xFFF2B84A.toInt(); val hairs = 0xFF1C0F14.toInt(); val far0 = 0xFFE8B070.toInt()
        fun mist(c: Int) = blend(c, far0, hazy)
        fun X(a: Float) = x + side * a * z
        fun Y(a: Float) = y - (a - sink * smooth((a - 0.10f) / 0.42f)) * z
        fun hand(ex: Float, ey: Float, hx: Float, hy: Float) { val d = hypot(hx - ex, hy - ey) + 1e-3f; val ux = (hx - ex) / d; val uy = (hy - ey) / d; for (k in -1..2) { val a = k * 0.34f; val vx = ux * cos(a) - uy * sin(a); val vy = ux * sin(a) + uy * cos(a); bar(hx, hy, hx + vx * z * 0.040f, hy + vy * z * 0.040f, z * 0.0075f, mist(lit(skin, 0.95f))) }; oval(hx, hy, z * 0.013f, z * 0.013f, 0f, mist(skin), mist(lit(skin, 0.7f))) }
        fun K(a: Float) = y - a * z
        fun arm(i: Int, s1: Int) { val sx = X(s1 * 0.066f + b[16] * 0.4f); val sy = Y(0.765f); val ex = X(b[i]); val ey = Y(b[i + 1]); val hx = X(b[i + 2]); val hy = Y(b[i + 3]); form(floatArrayOf(sx, sy, z * 0.021f, mixed(sx, ex, 0.5f), mixed(sy, ey, 0.5f), z * 0.021f, ex, ey, z * 0.016f, mixed(ex, hx, 0.5f), mixed(ey, hy, 0.5f), z * 0.015f, hx, hy, z * 0.010f), 6) { mist(skin) }; hand(ex, ey, hx, hy)
            for (t in floatArrayOf(0.45f, 0.55f)) { val ax = mixed(sx, ex, t); val ay = mixed(sy, ey, t); val d = hypot(ex - sx, ey - sy) + 1e-3f; bar(ax - (ey - sy) / d * z * 0.021f, ay + (ex - sx) / d * z * 0.021f, ax + (ey - sy) / d * z * 0.021f, ay - (ex - sx) / d * z * 0.021f, z * 0.007f, mist(gold)) }
            for (t in floatArrayOf(0.80f, 0.87f, 0.94f)) { val ax = mixed(ex, hx, t); val ay = mixed(ey, hy, t); val d = hypot(hx - ex, hy - ey) + 1e-3f; bar(ax - (hy - ey) / d * z * 0.014f, ay + (hx - ex) / d * z * 0.014f, ax + (hy - ey) / d * z * 0.014f, ay - (hx - ex) / d * z * 0.014f, z * 0.005f, mist(lit(gold, 1.2f))) } }
        val hip = b[16]; val chest = -hip * 0.35f; val head = hip * 0.6f; rimLight = mist(0xFFFFE0A0.toInt())
        // Long scarves behind her
        for (k in 0..1) { val s1 = if (k == 0) -1 else 1; val a = wind + 0.10f * sin(clock * 0.9f + k * 2 + lag); val kx = floatArrayOf(b[8 + 4 * k] * 0.9f, s1 * (0.30f + 0.10f * a), s1 * (0.40f + 0.12f * a), s1 * (0.33f + 0.24f * a), s1 * (0.52f + 0.26f * a)); val ky = floatArrayOf(b[9 + 4 * k], 0.62f + 0.06f * sin(clock * 1.3f + k), 0.40f + 0.05f * sin(clock * 1.5f + k + 1), 0.20f + 0.05f * cos(clock * 1.2f + k), 0.02f)
            for (j in 0 until 13) { val v = j / 12f - 0.5f; for (i in 0..40) { val t = i / 10f; val o1 = min(3, t.toInt()); val f = t - o1; val i0 = max(0, o1 - 1); val i3 = min(4, o1 + 2); 
                fun cr(p0: Float, p1: Float, p2: Float, p3: Float) = 0.5f * (2 * p1 + (p2 - p0) * f + (2 * p0 - 5 * p1 + 4 * p2 - p3) * f * f + (3 * p1 - p0 - 3 * p2 + p3) * f * f * f)
                val u = i / 40f; val twist = v * 0.085f * sin(u * 7f - clock * 1.4f + k * 2 + lag) * smooth(u * 5); tx[i] = X(cr(kx[i0], kx[o1], kx[o1 + 1], kx[i3]) + twist); ty[i] = Y(cr(ky[i0], ky[o1], ky[o1 + 1], ky[i3]) + twist * 0.7f + v * 0.030f * smooth(u * 5)); tc[i] = fade(mist(blend(cloth2, -1, 0.45f)), (if (j == 0 || j == 12) 0.75f else 0.26f) * smooth((1 - u) * 5)) }; thread(41, max(1f, z * (if (j == 0 || j == 12) 0.004f else 0.0075f))) } }
        // Hair that flies
        val rope = self; chain(rope, X(head - 0.02f), Y(0.900f), z * 0.36f, -side * (1.6f + 2.2f * wind), 3.4f); for (k in 0 until 9) { val u = (if (k % 2 == 0) k else -k - 1) / 9f; lock(rope, u, z * 0.050f, z * 0.017f, 0.86f + 0.14f * pick(k, 3)) { mist(blend(hairs, 0xFF6A4030.toInt(), 0.12f + 0.30f * abs(sin(it * 4f + k)))) } }
        if (many) { arm(8, -1); arm(12, 1) }
        // Legs under a skirt of pleats
        for (s1 in 0..1) { val k = 17 + s1 * 4; form(floatArrayOf(X(hip + (s1 * 2 - 1) * 0.035f), Y(0.50f), z * 0.052f, X(b[k]), K(b[k + 1]), z * 0.034f, X(mixed(b[k], b[k + 2], 0.6f)), K(mixed(b[k + 1], b[k + 3], 0.6f)), z * 0.023f, X(b[k + 2]), K(b[k + 3]), z * 0.012f), 7) { mist(skin) }; val fx = X(b[k + 2]); val fy = K(b[k + 3]); form(floatArrayOf(fx, fy, z * 0.012f, fx + side * (s1 * 2 - 1) * z * 0.025f, fy + z * 0.016f, z * 0.011f, fx + side * (s1 * 2 - 1) * z * 0.052f, fy + z * 0.022f, z * 0.005f), 4) { mist(skin) }; for (j in 0..1) bar(fx - z * 0.016f, fy - z * (0.012f + 0.012f * j), fx + z * 0.016f, fy - z * (0.012f + 0.012f * j), z * 0.006f, mist(gold)) }
        val folds = 13; for (o1 in 0 until folds) { val i = if (o1 % 2 == 0) o1 / 2 else folds - 1 - o1 / 2; val u = i / (folds - 1f) * 2 - 1; val sway = 0.03f * sin(clock * 1.8f + u * 2 + lag) - 0.05f * hip * 6 * 0.3f; val kx = if (u < 0) mixed(hip, b[17], -u) else mixed(hip, b[21], u); val shut = 0.04f + 0.05f * abs(u); form(floatArrayOf(X(hip + u * 0.055f), Y(0.545f), z * 0.014f, X(kx * 0.8f + u * 0.07f), Y(0.40f), z * 0.026f, X(kx * 0.9f + u * (0.11f + 0.04f * wind) + sway), Y(0.24f), z * 0.032f, X(kx * 0.8f + u * (0.17f + 0.10f * wind) + sway * 2), Y(0.10f + shut), z * 0.030f), 8) { val c = blend(cloth, cloth2, smooth(it * 1.1f) * 0.75f); mist(if (it > 0.90f) gold else lit(c, 0.92f + 0.20f * (if (i % 2 == 0) 1 else -1))) } }
        // Body
        form(floatArrayOf(X(hip), Y(0.50f), z * 0.076f, X(hip * 0.9f), Y(0.555f), z * 0.070f, X(hip * 0.3f), Y(0.625f), z * 0.046f, X(chest), Y(0.70f), z * 0.060f, X(chest * 0.8f), Y(0.755f), z * 0.062f, X(chest * 0.4f), Y(0.790f), z * 0.034f, X(head * 0.4f), Y(0.835f), z * 0.019f, X(head * 0.8f), Y(0.865f), z * 0.018f), 8) { mist(skin) }
        form(floatArrayOf(X(hip * 0.95f), Y(0.515f), z * 0.082f, X(hip * 0.9f), Y(0.545f), z * 0.076f, X(hip * 0.75f), Y(0.572f), z * 0.066f), 5) { mist(gold) }; for (i in -4..4) { val u = i / 4f; bar(X(hip + u * 0.072f), Y(0.520f - 0.012f * (1 - u * u)), X(hip + u * 0.075f), Y(0.470f - 0.030f * (1 - u * u) + 0.006f * sin(clock * 5 + i)), z * 0.008f, mist(lit(gold, 0.85f + 0.4f * m.level(abs(u))))) }
        form(floatArrayOf(X(chest * 0.9f), Y(0.668f), z * 0.050f, X(chest), Y(0.700f), z * 0.064f, X(chest * 0.95f), Y(0.735f), z * 0.063f), 5) { mist(cloth) }; hair(X(chest * 0.9f - 0.05f), Y(0.668f), X(chest * 0.9f + 0.05f), Y(0.668f), z * 0.007f, mist(gold), 1f)
        for (r in 0..2) { n = 0; for (i in 0..12) { val a = pi * i / 12; p(X(chest * 0.5f + cos(a) * (0.030f + 0.013f * r)), Y(0.800f - sin(a) * (0.018f + 0.028f * r))) }; line(z * 0.006f, mist(lit(gold, 1.0f + 0.12f * r))) }
        arm(0, -1); arm(4, 1)
        // The head, turned a little and bowed towards the music
        val tilt = (0.16f * sin(clock * 0.8f + lag) - hip * 3) * side; val hx = X(head); val hy = Y(0.915f); val r = z * 0.047f; val ct = cos(tilt); val st = sin(tilt)
        fun fx(a: Float, c: Float) = hx + (a * side * ct - c * st) * r
        fun fy(a: Float, c: Float) = hy + (a * side * st + c * ct) * r
        oval(fx(-0.12f, -0.20f), fy(-0.12f, -0.20f), r * 1.08f, r * 1.12f, tilt, mist(hairs), mist(hairs)); form(floatArrayOf(fx(0.02f, -0.85f), fy(0.02f, -0.85f), r * 0.55f, fx(0.05f, -0.30f), fy(0.05f, -0.30f), r * 0.80f, fx(0.08f, 0.25f), fy(0.08f, 0.25f), r * 0.72f, fx(0.12f, 0.78f), fy(0.12f, 0.78f), r * 0.42f, fx(0.14f, 1.02f), fy(0.14f, 1.02f), r * 0.16f), 8) { mist(lit(skin, 1.06f)) }
        for (s1 in intArrayOf(-1, 1)) { val a = 0.12f + s1 * 0.36f; n = 0; for (i in 0..6) { val t = i / 6f - 0.5f; p(fx(a + t * 0.42f, -0.02f + 0.10f * (1 - 4 * t * t)), fy(a + t * 0.42f, -0.02f + 0.10f * (1 - 4 * t * t))) }; line(r * 0.09f, mist(0xFF1A0E10.toInt())); n = 0; for (i in 0..5) { val t = i / 5f - 0.5f; p(fx(a + t * 0.46f, -0.26f - 0.08f * (1 - 4 * t * t)), fy(a + t * 0.46f, -0.26f - 0.08f * (1 - 4 * t * t))) }; line(r * 0.06f, mist(0xFF2A1814.toInt())); oval(fx(0.06f + s1 * 0.80f, 0.32f), fy(0.06f + s1 * 0.80f, 0.32f) + r * 0.1f, r * 0.10f, r * 0.20f, 0f, mist(lit(gold, 1.3f)), mist(gold)) }
        bar(fx(0.15f, 0.02f), fy(0.15f, 0.02f), fx(0.19f, 0.30f), fy(0.19f, 0.30f), r * 0.045f, mist(lit(skin, 0.72f))); oval(fx(0.14f, 0.55f), fy(0.14f, 0.55f), r * 0.17f, r * 0.075f, tilt, mist(0xFFC03038.toInt()), mist(0xFF8A1C28.toInt())); oval(fx(0.12f, -0.42f), fy(0.12f, -0.42f), r * 0.055f, r * 0.055f, 0f, mist(0xFFE02838.toInt()), mist(0xFFC01828.toInt()))
        // The crown: tiers of gold with a stone in each
        form(floatArrayOf(fx(0.02f, -0.62f), fy(0.02f, -0.62f), r * 0.86f, fx(0f, -0.92f), fy(0f, -0.92f), r * 0.80f, fx(0f, -1.25f), fy(0f, -1.25f), r * 0.56f, fx(0f, -1.60f), fy(0f, -1.60f), r * 0.40f, fx(0f, -1.95f), fy(0f, -1.95f), r * 0.18f, fx(0f, -2.30f), fy(0f, -2.30f), r * 0.03f), 6) { mist(lit(gold, 0.86f + 0.35f * abs(sin(it * 22f)))) }
        for (i in -3..3) { petal(fx(i * 0.26f, -0.70f), fy(i * 0.26f, -0.70f), tilt + i * 0.16f, r * 0.48f, r * 0.12f, mist(gold), mist(lit(gold, 1.4f))) }; oval(fx(0.02f, -0.86f), fy(0.02f, -0.86f), r * 0.13f, r * 0.16f, 0f, mist(0xFFE82848.toInt()), mist(0xFF901830.toInt())); rimLight = 0
        if (z > s * 0.2f) { later(fx(0f, -2.3f), fy(0f, -2.3f), r * (0.6f + 1.2f * m.hat), 0xFFFFE8B0.toInt(), 0.7f) }
    }

    // ---- Dancers over a lotus pond

    private fun apsaras() {
        val tall = h / s; val shore = cy + 0.27f * h; val mid = cx; val up = h > w; val gold = 0xFFFFC860.toInt(); val pink = blend(0xFFF0508A.toInt(), tone(1f), 0.5f); dusk = 0xFF4A2A30.toInt(); sunX = 0f; sunY = -1f
        // Two who fly, far back
        for (side in intArrayOf(-1, 1)) { val x = mid + side * min(w * 0.34f, s * 0.52f) + sin(clock * 0.31f + side) * s * 0.02f; val fy = cy - s * (if (up) 0.30f * tall / 1.9f else 0.10f) + cos(clock * 0.5f + side) * s * 0.04f; stand(side * (0.62f + 0.16f * sin(clock * 0.45f + side)) + 0.10f * hop, x, fy - s * 0.12f); lady(x, fy, s * 0.23f, -side, if (side < 0) 1 else 2, 0xFFD89A68.toInt(), 0xFFF0C890.toInt(), 0xFFFFF0D8.toInt(), false, 0.42f, 0.9f); upright() }
        // Two at the sides, and one more pair where there is room
        for (pair in (if (w > h * 1.15f) 1 else 0) downTo 0) for (side in intArrayOf(-1, 1)) { val x = mid + side * s * (0.305f + 0.26f * pair); lady(x, shore + s * (0.015f - 0.03f * pair) - s * 0.045f * max(0f, hop) * (if (side > 0) 1f else 0.4f), s * (0.46f - 0.03f * pair), -side, 1 + pair + (if (side < 0) 1 else 0), 0xFFC88858.toInt(), if (side < 0) 0xFFB07A3A.toInt() else 0xFF8A6AB0.toInt(), 0xFFFFF0D0.toInt(), false, 0.14f, 0.5f) }
        lotus(mid, shore + s * 0.150f, s * (0.205f + 0.022f * hop + 0.05f * wow), calm(0.08f) + 0.5f * wow, 0.55f * m.kick, pink)
        lady(mid, shore + s * 0.030f - s * 0.040f * max(0f, hop) - s * 0.10f * wow, s * 0.66f, 1, 0, 0xFFD09060.toInt(), 0xFFC02838.toInt(), 0xFFFFF4E0.toInt(), true, 0f, 0.6f + 0.6f * m.loud)
        // The front petals close over her feet again
        for (k in 0 until 5) { val i = if (k % 2 == 0) k / 2 else 4 - k / 2; val u = i / 2f - 1; petal(mid + u * s * 0.02f, shore + s * 0.160f, u * (0.62f + 0.50f * calm(0.08f)), s * 0.125f, s * 0.042f, 0xFFFFF0E0.toInt(), blend(pink, -1, 0.10f), u * 0.30f) }
        // Leaves and flowers on the water: one flower for every part of the sound
        for (k in 0 until 11) { val o1 = k; val u = pick(k, 1) * 2 - 1; val d = 0.05f + 0.20f * (k / 10f) * tall * 0.62f; val x = mid + u * w * 0.52f; val y = shore + d * s; if (abs(x - mid) < s * 0.22f) continue; val z = s * (0.045f + 0.13f * d); val l = m.level(o1 / 10f); val bob = sin(clock * 0.9f + k) * s * 0.003f; oval(x - z * 0.8f, y + bob + z * 0.10f, z * 1.15f, z * 0.26f, 0f, 0xFF4A7A48.toInt(), 0xFF1C4038.toInt()); hair(x - z * 1.7f, y + bob + z * 0.12f, x + z * 0.1f, y + bob + z * 0.08f, 1.2f, 0xFF9AC080.toInt(), 0.5f); lotus(x, y + bob, z * (0.90f + 0.35f * calm(o1 / 10f)), calm(o1 / 10f), l, if (k % 3 == 0) blend(pink, -1, 0.35f) else pink) }
        // Carved columns and an arch frame it all
        val r = s * (if (up) 0.052f else 0.075f); for (side in intArrayOf(-1, 1)) pillar(if (side < 0) r * 0.75f else w - r * 0.75f, h * 0.985f, if (up) h * 0.13f else h * 0.12f, r)
        val top = if (up) h * 0.13f else h * 0.12f; val scallops = 9; n = 0
        for (k in 0 until scallops) { val u0 = k / scallops.toFloat(); val u1 = (k + 1f) / scallops; val steps = 10; for (i in 0 until steps) { val a = mixed(u0, u1, i / steps.toFloat()); val c = mixed(u0, u1, (i + 1f) / steps); fun low(u: Float): Float { val arch = 1 - (2 * u - 1).pow(2); return top * (1.02f - 0.72f * sqrt(arch)) - abs(sin(u * scallops * pi)) * top * 0.10f }; val y0 = low(a); val y1 = low(c); q(a * w, y0, c * w, y1, c * w, -2f, a * w, -2f, 0xFF7A4A1C.toInt(), 0xFF2A1810.toInt()); hair(a * w, y0, c * w, y1, s * 0.006f, gold, 0.95f); hair(a * w, y0 - s * 0.014f, c * w, y1 - s * 0.014f, s * 0.0025f, 0xFFFFF0C0.toInt(), 0.7f) }
            val x = u0 * w; val arch = 1 - (2 * u0 - 1).pow(2); val y = top * (1.02f - 0.72f * sqrt(arch)); if (k > 0) { val l = m.level(abs(2 * u0 - 1)); oval(x, y + s * 0.012f, s * 0.010f, s * 0.014f, 0f, 0xFFFFE8A0.toInt(), 0xFFB07020.toInt()); later(x, y + s * 0.012f, s * (0.02f + 0.04f * l), gold, 0.3f + 0.7f * l) } }
        for (k in 0 until 26) { val u = (k + 0.5f) / 26; val arch = 1 - (2 * u - 1).pow(2); val y = top * (1.02f - 0.72f * sqrt(arch)) - s * 0.050f; if (y > s * 0.02f) flower(u * w, y, s * 0.018f, k * 0.6f, lit(gold, 0.75f + 0.5f * m.level(u)), 0.95f) }
        // Petals and sparks of gold in the air
        light = true; for (i in 0 until 90) { val life = fract(pick(i, 21) + clock * (0.03f + 0.04f * pick(i, 22))); val x = pick(i, 23) * w + sin(clock * 0.7f + i) * s * 0.03f; val y = shore - life * (shore + s * 0.1f); val l = m.level(pick(i, 24)); glow(x, y, s * (0.003f + 0.007f * l), gold, sin(life * pi) * (0.25f + 0.75f * l)) }; light = false
        for (i in 0 until 18) { val life = fract(pick(i, 25) + clock * (0.03f + 0.03f * pick(i, 26))); petal(pick(i, 27) * w + sin(clock * 0.6f + i) * s * 0.06f, life * h, clock * (0.5f + pick(i, 28)) + i, s * 0.020f, s * 0.007f, 0xFFFFE8E8.toInt(), pink, 0.4f, sin(life * pi) * 0.9f) }
    }
    private fun pillar(x: Float, y0: Float, y1: Float, r: Float) {
        val rows = 74; val cols = 16; val gold = 0xFFD89A40.toInt()
        fun wide(v: Float): Float { val base = if (v < 0.10f) 1.55f - 2.6f * v + 0.10f * sin(v * 180f) else if (v > 0.90f) 1.05f + 5.0f * (v - 0.90f) + 0.08f * sin(v * 200f) else 1f + 0.045f * sin(v * 95f); return r * base }
        for (j in 0 until rows) { val v0 = j / rows.toFloat(); val v1 = (j + 1f) / rows; val ya = mixed(y0, y1, v0); val yb = mixed(y0, y1, v1); val a = wide(v0); val b1 = wide(v1); val l = m.level(v0)
            for (c in 0 until cols) { val u0 = c * 2f / cols - 1; val u1 = (c + 1) * 2f / cols - 1; val um = (u0 + u1) / 2; val f0 = sin(u0 * 1.5707f); val f1 = sin(u1 * 1.5707f); val face = (if (x < cx) um else -um); val carve = when { j % 12 in 1..3 -> if (c % 2 == 0) 1.12f else 0.86f; j % 12 == 6 -> 1.25f; else -> 0.94f + 0.16f * sin(c * 1.57f + j * 0.52f) }; val day = (0.30f + 0.62f * max(0f, face * 0.8f + 0.5f * sqrt(1 - um * um))) * carve + 0.20f * l; q(x + a * f0, ya, x + a * f1, ya, x + b1 * f1, yb, x + b1 * f0, yb, lit(gold, day), lit(gold, day * 1.08f)) }
            if (j % 6 == 0) { hair(x - a, ya, x + a, ya, s * 0.003f, 0xFFFFE8A8.toInt(), 0.75f); if (j % 12 == 0) for (c in -2..2) { val u = sin(c * 0.5f); oval(x + a * u, ya - (y0 - y1) / rows * 1.4f, r * 0.15f * cos(c * 0.5f), r * 0.17f, 0f, blend(0xFFE04058.toInt(), 0xFFFFF0B0.toInt(), l), 0xFF7A2030.toInt()) } } }
    }

    // ---- One dancer in a whirl of cherry petals

    private fun petals() {
        dusk = 0xFF6A3A52.toInt(); sunX = -0.4f; sunY = -0.9f; val up = h > w; val z = s * (if (up) 0.80f else 0.78f); val x = cx + sin(clock * 0.4f) * s * 0.012f; val y = cy + z * 0.47f - s * 0.085f * max(0f, hop) - s * (if (up) 0.10f else 0.03f) * wow + sin(clock * 0.7f) * s * 0.012f; val pink = blend(0xFFF08CB0.toInt(), tone(0f), 0.4f); val reach1 = if (up) 1.0f else 1.25f
        // The whirl is a rope of petals winding out from under her feet and round behind her head
        fun rope(i: Int, front: Boolean) { val u = fract(i / 2600f + go * 0.022f); val a = u * 11.5f - 1.2f - go * 0.10f; val turnR = s * (0.10f + 0.40f * u.pow(0.75f)) * reach1 * (1 - 0.20f * m.build + 0.22f * wow + 0.05f * hop); val high = mixed(0.44f, -0.52f, u) * s * (if (up) 1.05f else 0.92f); val dz = sin(a); if ((dz > 0) != front) return; if (front && u in 0.55f..0.95f && abs(cos(a)) * turnR < s * 0.20f) return; val l = calm(u); val fat = s * (0.026f + 0.052f * u) * (0.70f + 0.85f * l) * (1 + 0.25f * hop + 1.6f * wow); val g = pick(i, 1) * TAU; val e1 = sqrt(pick(i, 2)) * fat * (if (pick(i, 9) > 0.92f) 2.4f else 1f); val px = cx + cos(a) * turnR + cos(g) * e1; val py = cy + high + dz * turnR * 0.30f + sin(g) * e1; val near = 1f + 0.55f * dz; val r = s * (0.0080f + 0.0075f * pick(i, 3)) * near * (1 + 0.5f * l); val b1 = clock * (1.2f + 2 * pick(i, 4)) + i; val c = blend(blend(pink, 0xFFE0608E.toInt(), pick(i, 5) * 0.7f), -1, 0.15f + 0.65f * pick(i, 6) * (0.6f + 0.5f * l)); val ca = cos(b1) * r; val sa = sin(b1) * r; val f = 0.35f + 0.35f * cos(b1 * 1.3f); val on = (if (front) 0.96f else 0.72f) * smooth(u * 12) * smooth((1 - u) * 7); q(px - ca, py - sa, px + sa * f, py - ca * f, px + ca, py + sa, px - sa * f, py + ca * f, fade(c, on), fade(lit(c, 0.88f), on)) }
        light = true; for (k in 0 until 26) { val u = k / 25f; val a = u * 11.5f - 1.2f - go * 0.10f; val r = s * (0.10f + 0.40f * u.pow(0.75f)) * reach1; glow(cx + cos(a) * r, cy + mixed(0.44f, -0.52f, u) * s * (if (up) 1.05f else 0.92f) + sin(a) * r * 0.30f, s * (0.07f + 0.06f * m.level(u)), 0xFFFFD8E4.toInt(), 0.06f + 0.13f * m.level(u)) }; light = false
        for (i in 0 until 2600) rope(i, false)
        stand(0.10f * sin(clock * 0.5f) - (if (limbs.isEmpty()) 0f else limbs[0].x[12]) * 2.6f + 0.05f * hop * (if (turn1 % 2 == 0) 1 else -1), x, y - z * 0.30f, 1 - 0.04f * hop, 1 + 0.05f * hop); val pinkCloth = blend(0xFFE0457E.toInt(), tone(0f), 0.30f); lady(x, y, z * 0.96f, if (turn1 % 2 == 0) 1 else -1, 0, 0xFFE8B088.toInt(), pinkCloth, 0xFFFFE4EC.toInt(), false, 0f, 0.7f + 0.6f * m.loud + 0.8f * wow); upright()
        for (i in 0 until 2600) rope(i, true)
        // Lines of speed at the corners on strong beats, and big soft petals close to us
        val rush = hit * m.loud; if (rush > 0.05f) for (i in 0 until 56) { val a = i * TAU / 56 + 0.05f * pick(i, beat); val r0 = far * (0.80f + 0.16f * pick(i, beat + 3)); q(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a + 0.010f) * far * 1.1f, cy + sin(a + 0.010f) * far * 1.1f, cx + cos(a - 0.010f) * far * 1.1f, cy + sin(a - 0.010f) * far * 1.1f, fade(0xFF5A2A40.toInt(), 0f), fade(0xFF5A2A40.toInt(), 0.75f * rush)) }
        for (i in 0 until 34) { val near = pick(i, 41); val life = fract(pick(i, 42) + clock * (0.05f + 0.12f * near) + go * 0.012f); val px = mixed(-0.1f, 1.1f, fract(pick(i, 43) + life * 0.6f)) * w + sin(clock + i) * s * 0.02f; val py = life * (h + s * 0.2f) - s * 0.1f; val r = s * (0.014f + 0.075f * near.pow(4)); petal(px, py, clock * (0.4f + pick(i, 44)) + i * 2f, r * 2, r * 0.62f, 0xFFFFE8F0.toInt(), blend(pink, 0xFFE87AA4.toInt(), 0.4f), 0.5f, (if (near > 0.85f) 0.55f else 0.9f) * smooth((1 - life) * 6)) }
    }
    private fun kimono(x: Float, y: Float, z: Float) {
        pose(0); val skin = 0xFFFFE0CC.toInt(); val rose = blend(0xFFE8638E.toInt(), tone(0f), 0.35f); val violet = 0xFF9A7AD0.toInt(); val peach = 0xFFFFB48A.toInt(); val teal = 0xFF5AB8C0.toInt(); val black = 0xFF241418.toInt(); val belt = 0xFFD83A5C.toInt(); val gust = 0.6f + 0.7f * m.loud + 0.5f * hit
        fun X(a: Float) = x + a * z
        fun Y(a: Float) = y - (a - sink * smooth((a - 0.10f) / 0.42f)) * z
        fun K(a: Float) = y - a * z
        val hip = b[16]; val head = hip * 0.5f; rimLight = 0xFFFFF4F0.toInt()
        // Hair, lock by lock, on a rope that is thrown about by every move
        val rope = self; chain(rope, X(head + 0.03f), Y(0.965f), z * 0.46f, 3.6f + 3.0f * gust, -0.6f + 2.4f * (1 - m.loud)); for (k in 0 until 15) { val u = (if (k % 2 == 0) k else -k - 1) / 15f; lock(rope, u, z * 0.085f, z * 0.021f, 0.78f + 0.22f * pick(k, 88)) { blend(black, 0xFF8A5058.toInt(), 0.06f + 0.40f * abs(sin(it * 5f + k * 1.3f)) * it) } }
        // The far sleeve
        fun sleeve(i: Int, s1: Int, back: Boolean) { val sx = X(s1 * 0.060f); val sy = Y(0.765f); val ex = X(b[i]); val ey = Y(b[i + 1]); val hx = X(b[i + 2]); val hy = Y(b[i + 3]); val d = hypot(hx - ex, hy - ey) + 1e-3f; form(floatArrayOf(hx - (hx - ex) / d * z * 0.03f, hy - (hy - ey) / d * z * 0.03f, z * 0.013f, hx, hy, z * 0.012f, hx + (hx - ex) / d * z * 0.035f, hy + (hy - ey) / d * z * 0.035f, z * 0.006f), 5) { skin }; for (k in -1..1) bar(hx, hy, hx + ((hx - ex) * cos(k * 0.35f) - (hy - ey) * sin(k * 0.35f)) / d * z * 0.045f, hy + ((hy - ey) * cos(k * 0.35f) + (hx - ex) * sin(k * 0.35f)) / d * z * 0.045f, z * 0.007f, skin)
            val drop = z * (0.21f + 0.03f * m.level(if (s1 < 0) 0.2f else 0.7f)); val drag = self.v[i / 4]; val blow = s1 * z * 0.13f * gust - (-sin(self.x[i / 4])) * drag * z * 0.028f; sheet(mixed(sx, ex, 0.55f), mixed(sy, ey, 0.55f), mixed(ex, hx, 0.88f), mixed(ey, hy, 0.88f), blow, drop, blow * 1.8f, drop * 1.15f, z * 0.022f, i * 0.9f, if (back) lit(rose, 0.85f) else rose, blend(violet, peach, if (back) 0.2f else 0.55f), teal, 0xFFFFB0C8.toInt()); form(floatArrayOf(sx, sy, z * 0.040f, mixed(sx, ex, 0.6f), mixed(sy, ey, 0.6f), z * 0.042f, ex, ey, z * 0.042f, mixed(ex, hx, 0.88f), mixed(ey, hy, 0.88f), z * 0.040f), 7) { blend(rose, peach, it * 0.4f) } }
        sleeve(4, 1, true)
        // Legs, sandals and the skirts of the robe, layer on layer
        for (s1 in 0..1) { val k = 17 + s1 * 4; val fx = X(b[k + 2]); val fy = K(b[k + 3]); form(floatArrayOf(X(hip + (s1 * 2 - 1) * 0.03f), Y(0.48f), z * 0.050f, X(b[k]), K(b[k + 1]), z * 0.034f, X(mixed(b[k], b[k + 2], 0.55f)), K(mixed(b[k + 1], b[k + 3], 0.55f)), z * 0.025f, fx, fy, z * 0.013f), 7) { skin }; form(floatArrayOf(fx, fy - z * 0.030f, z * 0.017f, fx, fy, z * 0.016f, fx + (s1 * 2 - 1) * z * 0.030f, fy + z * 0.016f, z * 0.013f, fx + (s1 * 2 - 1) * z * 0.056f, fy + z * 0.022f, z * 0.006f), 4) { -1 }; bar(fx - z * 0.02f, fy + z * 0.028f, fx + (s1 * 2 - 1) * z * 0.06f, fy + z * 0.032f, z * 0.010f, 0xFF8A2A3A.toInt()) }
        for (k in 0 until 6) { val o1 = intArrayOf(0, 5, 1, 4, 2, 3)[k]; val u0 = o1 / 3f - 1; val u1 = (o1 + 1) / 3f - 1; val l = m.level(o1 / 5f); val c = if (o1 % 2 == 0) rose else blend(peach, rose, 0.35f); sheet(X(hip + u0 * 0.068f), Y(0.555f), X(hip + u1 * 0.068f), Y(0.555f), u0 * z * (0.19f + 0.06f * gust), z * (0.31f - 0.05f * abs(u0) * gust), u1 * z * (0.19f + 0.06f * gust), z * (0.31f - 0.05f * abs(u1) * gust + 0.01f * l), z * 0.020f * gust, o1 * 1.3f, c, blend(c, violet, 0.55f), if (o1 % 2 == 0) teal else 0xFFFFE0A0.toInt(), if (o1 % 2 == 0) -1 else 0xFFFFC0D0.toInt()) }
        // Body: crossed collars and a wide sash with a bow behind
        for (s1 in intArrayOf(-1, 1)) sheet(X(hip * 0.5f + s1 * 0.03f), Y(0.63f), X(hip * 0.5f + s1 * 0.05f), Y(0.575f), s1 * z * 0.13f, z * (0.02f - 0.05f * gust), s1 * z * 0.12f, z * 0.10f, z * 0.014f, s1 * 2f, belt, blend(belt, peach, 0.5f), 0xFFFFD890.toInt())
        form(floatArrayOf(X(hip), Y(0.52f), z * 0.076f, X(hip * 0.6f), Y(0.60f), z * 0.062f, X(0f), Y(0.70f), z * 0.066f, X(0f), Y(0.765f), z * 0.064f, X(head * 0.4f), Y(0.80f), z * 0.036f), 7) { blend(rose, peach, 0.25f * it) }; form(floatArrayOf(X(hip * 0.85f), Y(0.550f), z * 0.074f, X(hip * 0.6f), Y(0.60f), z * 0.066f, X(hip * 0.35f), Y(0.645f), z * 0.066f), 6) { belt }; for (j in 0..2) hair(X(hip * (0.8f - 0.2f * j) - 0.066f), Y(0.565f + 0.032f * j), X(hip * (0.8f - 0.2f * j) + 0.066f), Y(0.568f + 0.032f * j), z * 0.005f, 0xFFFFD890.toInt(), 0.9f)
        form(floatArrayOf(X(head * 0.3f), Y(0.755f), z * 0.012f, X(head * 0.6f), Y(0.82f), z * 0.018f, X(head * 0.9f), Y(0.87f), z * 0.018f), 5) { skin }; for (s1 in intArrayOf(-1, 1)) { form(floatArrayOf(X(head * 0.5f + s1 * 0.026f), Y(0.822f), z * 0.010f, X(s1 * 0.034f), Y(0.770f), z * 0.013f, X(-s1 * 0.020f), Y(0.690f), z * 0.013f, X(-s1 * 0.045f), Y(0.650f), z * 0.009f), 6) { if (s1 < 0) -1 else 0xFFFFD0DC.toInt() } }
        sleeve(0, -1, false)
        // Her face
        val tilt = -0.18f + 0.10f * sin(clock * 0.8f) - hip * 2; val r = z * 0.054f; val hx = X(head); val hy = Y(0.925f); val ct = cos(tilt); val st = sin(tilt)
        fun fx(a: Float, c: Float) = hx + (a * ct - c * st) * r
        fun fy(a: Float, c: Float) = hy + (a * st + c * ct) * r
        oval(fx(0.10f, -0.28f), fy(0.10f, -0.28f), r * 1.16f, r * 1.12f, tilt, 0xFF3A2228.toInt(), black); form(floatArrayOf(fx(0f, -0.75f), fy(0f, -0.75f), r * 0.62f, fx(-0.02f, -0.20f), fy(-0.02f, -0.20f), r * 0.88f, fx(-0.05f, 0.30f), fy(-0.05f, 0.30f), r * 0.80f, fx(-0.09f, 0.76f), fy(-0.09f, 0.76f), r * 0.42f, fx(-0.10f, 0.98f), fy(-0.10f, 0.98f), r * 0.12f), 8) { lit(skin, 1.04f) }
        for (s1 in intArrayOf(-1, 1)) { val a = -0.08f + s1 * 0.38f; val open = if (fract(clock * 0.21f) < 0.04f) 0.15f else 1f; oval(fx(a, 0.16f), fy(a, 0.16f), r * 0.155f, r * 0.21f * open, tilt, 0xFFB04058.toInt(), 0xFF401824.toInt(), 0f); oval(fx(a, 0.18f), fy(a, 0.18f), r * 0.075f, r * 0.11f * open, tilt, 0xFF200C12.toInt(), 0xFF200C12.toInt(), 0f); if (open > 0.5f) { oval(fx(a - 0.06f, 0.07f), fy(a - 0.06f, 0.07f), r * 0.055f, r * 0.065f, 0f, -1, -1, 0f); oval(fx(a + 0.06f, 0.26f), fy(a + 0.06f, 0.26f), r * 0.03f, r * 0.035f, 0f, 0xFFFFC0D0.toInt(), 0xFFFFC0D0.toInt(), 0f) }; n = 0; for (i in 0..7) { val t = i / 7f - 0.5f; p(fx(a + t * 0.46f, 0.02f - 0.10f * (1 - 4 * t * t)), fy(a + t * 0.46f, 0.02f - 0.10f * (1 - 4 * t * t))) }; line(r * 0.085f, black); n = 0; for (i in 0..5) { val t = i / 5f - 0.5f; p(fx(a + t * 0.40f, -0.24f - 0.05f * (1 - 4 * t * t)), fy(a + t * 0.40f, -0.24f - 0.05f * (1 - 4 * t * t))) }; line(r * 0.045f, 0xFF5A2A30.toInt()); glow(fx(a * 1.30f, 0.44f), fy(a * 1.30f, 0.44f), r * 0.24f, 0xFFFF7A94.toInt(), 0.45f) }
        bar(fx(-0.10f, 0.40f), fy(-0.10f, 0.40f), fx(-0.13f, 0.46f), fy(-0.13f, 0.46f), r * 0.035f, 0xFFD89080.toInt()); n = 0; for (i in 0..6) { val t = i / 6f - 0.5f; p(fx(-0.09f + t * 0.26f, 0.64f - 0.06f * 4 * t * t), fy(-0.09f + t * 0.26f, 0.64f - 0.06f * 4 * t * t)) }; line(r * 0.055f, 0xFFD04860.toInt())
        // The fringe, two locks beside the face, and flowers in her hair
        for (k in 0 until 11) { val u = k / 10f * 2 - 1; form(floatArrayOf(fx(0.10f + u * 0.25f, -1.12f), fy(0.10f + u * 0.25f, -1.12f), r * 0.20f, fx(u * 0.62f, -0.78f), fy(u * 0.62f, -0.78f), r * 0.17f, fx(u * 0.82f - 0.04f, -0.34f + 0.30f * u * u), fy(u * 0.82f - 0.04f, -0.34f + 0.30f * u * u), r * 0.03f), 6) { blend(black, 0xFF7A4450.toInt(), 0.28f * sin(it * pi)) } }
        for (s1 in intArrayOf(-1, 1)) form(floatArrayOf(fx(s1 * 0.80f, -0.60f), fy(s1 * 0.80f, -0.60f), r * 0.18f, fx(s1 * 0.96f, 0.05f), fy(s1 * 0.96f, 0.05f), r * 0.14f, fx(s1 * 0.88f + 0.10f * sin(clock * 2), 0.75f), fy(s1 * 0.88f, 0.75f), r * 0.10f, fx(s1 * 0.78f + 0.26f * sin(clock * 2 + 0.5f), 1.30f), fy(s1 * 0.78f, 1.30f), r * 0.02f), 6) { blend(black, 0xFF7A4450.toInt(), 0.3f * it) }
        for (k in 0..3) flower(fx(0.70f + 0.26f * cos(k * 1.7f), -0.80f + 0.24f * sin(k * 1.7f)), fy(0.70f + 0.26f * cos(k * 1.7f), -0.80f + 0.24f * sin(k * 1.7f)), r * (0.24f + 0.05f * hit), k * 0.7f, if (k % 2 == 0) 0xFFFFD0DE.toInt() else 0xFFFF8AAC.toInt(), 1f); rimLight = 0
    }

    // ---- A round bridge, a traveller with a horse, and swallows

    private class Shoot(val ax: Float, val ay: Float, val bx: Float, val by: Float, val r: Float)
    private val shoots = ArrayList<Shoot>(); private val buds = ArrayList<FloatArray>()
    private fun growBranches() {
        val r = Random(5)
        fun go1(x: Float, y: Float, a: Float, long: Float, wide: Float, d: Int) { var px = x; var py = y; var t = a; var u = wide; for (i in 0 until 5) { t += (r.nextFloat() - 0.5f) * 0.55f; val nx = px + cos(t) * long / 5; val ny = py + sin(t) * long / 5; shoots += Shoot(px, py, nx, ny, u); px = nx; py = ny; u *= 0.88f; if (d < 3 && r.nextFloat() < 0.62f) go1(px, py, t + (if (r.nextBoolean()) 1 else -1) * (0.45f + 0.5f * r.nextFloat()), long * (0.50f + 0.2f * r.nextFloat()), u * 0.55f, d + 1); if (d >= 1) repeat(if (d > 1) 3 else 2) { buds += floatArrayOf(px + (r.nextFloat() - 0.5f) * 0.06f, py + (r.nextFloat() - 0.5f) * 0.06f, r.nextFloat(), r.nextFloat()) } } }
        go1(0.06f, 0.02f, 2.75f, 0.62f, 0.016f, 0); go1(0.05f, 0.22f, 2.95f, 0.50f, 0.013f, 0); go1(0.05f, -0.10f, 2.55f, 0.70f, 0.012f, 0); go1(0.04f, 0.48f, 2.85f, 0.34f, 0.009f, 1)
    }
    private fun blossom() {
        if (shoots.isEmpty()) growBranches(); val R = min(s * 0.33f, h * 0.27f); val x0 = cx - s * 0.02f; val water = min(h * 0.705f, h - R * 1.05f); val moss = 0xFF4A6652.toInt(); val dark1 = 0xFF26382F.toInt(); val rose = blend(0xFFF08AA8.toInt(), tone(1f), 0.5f); dusk = 0xFF2A2C46.toInt(); flat = 0.4f
        // Light through the arch, and its mirror image: together a full moon
        light = true; glow(x0, water, R * 1.15f, 0xFFDCE8FF.toInt(), 0.16f + 0.24f * m.kick); light = false; for (k in 0 until 40) { val a = k * TAU / 40; val b1 = (k + 1) * TAU / 40; q(x0, water, x0, water, x0 + cos(b1) * R, water + sin(b1) * R, x0 + cos(a) * R, water + sin(a) * R, fade(0xFFF4F6FF.toInt(), 0.55f), fade(0xFFB8CCEC.toInt(), 0.40f)) }
        for (mirror in 1 downTo 0) { val back = mirror == 1; val on = if (back) 0.42f else 1f
            fun px(a: Float, r: Float): Float = x0 + cos(a) * r + (if (back) sin(sin(a) * r / s * 60 + clock * 1.6f) * s * 0.005f else 0f)
            fun py(a: Float, r: Float): Float = if (back) water + sin(a) * r else water - sin(a) * r
            fun top(a: Float): Float = R * (1.13f + 0.20f * (1 - sin(a)).pow(2f) * 1.6f)
            val k = 60; for (i in 0 until k) { val a = pi * i / k; val b1 = pi * (i + 1) / k; for (r in 0 until 4) { val f0 = r / 4f; val f1 = (r + 1) / 4f; val stone = blend(blend(moss, 0xFF6A7488.toInt(), pick(i / 3, r)), dark1, 0.55f * (1 - f0)); q(px(a, mixed(R, top(a), f0)), py(a, mixed(R, top(a), f0)), px(b1, mixed(R, top(b1), f0)), py(b1, mixed(R, top(b1), f0)), px(b1, mixed(R, top(b1), f1)), py(b1, mixed(R, top(b1), f1)), px(a, mixed(R, top(a), f1)), py(a, mixed(R, top(a), f1)), fade(stone, on * 0.95f), fade(lit(stone, 1.12f), on * 0.95f)) } }
            // Moss, leaves and flowers dabbed on with a small brush
            for (i in 0 until (if (back) 260 else 620)) { val a = pi * pick(i, 1); val r = mixed(R * 0.99f, top(a) * 1.04f, sqrt(pick(i, 2))); val z = s * (0.004f + 0.009f * pick(i, 3)); val c = when { pick(i, 4) > 0.86f -> rose; pick(i, 4) > 0.80f -> 0xFFF4E8F4.toInt(); pick(i, 4) > 0.45f -> moss; pick(i, 4) > 0.25f -> 0xFF6E8E6A.toInt(); else -> dark1 }; val t = pick(i, 5) * TAU; val u = cos(t) * z; val v = sin(t) * z; val x = px(a, r); val y = py(a, r); q(x - u, y - v, x + v * 0.5f, y - u * 0.5f, x + u, y + v, x - v * 0.5f, y + u * 0.5f, fade(c, on * 0.85f), fade(lit(c, 0.8f), on * 0.7f)) }
            if (!back) for (i in 0 until 26) { val a = pi * (0.06f + 0.88f * pick(i, 11)); val l = m.level(i / 25f); val long = s * (0.02f + 0.05f * pick(i, 12) + 0.11f * l); val x = px(a, R * 1.0f); val y = py(a, R * 1.0f); for (j in 0 until 6) { val t = j / 6f; val sway = sin(clock * 1.1f + i + t * 2) * s * 0.006f * t; hair(x + sway, y + long * t, x + sin(clock * 1.1f + i + (t + 0.17f) * 2) * s * 0.006f * (t + 0.17f), y + long * (t + 0.17f), 1.5f, moss, 0.8f); glow(x + sway + s * 0.003f, y + long * t, s * 0.006f, if (j == 5) rose else 0xFF6E8E6A.toInt(), 0.8f) } } }
        for (i in 0 until 15) { val y = water + s * (0.004f + 0.022f * i); val l = m.level(i / 14f); val half1 = R * (1.35f - 0.03f * i) * (0.6f + 0.5f * pick(i, 13)); hair(x0 - half1 + sin(clock * 0.5f + i) * s * 0.02f, y, x0 + half1 * pick(i, 14), y, 1.6f, -1, 0.10f + 0.35f * l) }
        // They cross at their own pace and come back later
        val way = fract(clock * 0.022f) * 1.5f - 0.25f; if (way in 0f..1f) { val z = R * 0.34f; val wide = R * 1.50f; val x = x0 + mixed(-wide * 0.50f, wide * 0.55f, way); val on = smooth(way * 8) * smooth((1 - way) * 8)
            fun deck(px: Float): Float { var r = R * 1.2f; repeat(6) { val a = kotlin.math.acos(((px - x0) / r).coerceIn(-1f, 1f)); r = R * (1.13f + 0.20f * (1 - sin(a)).pow(2f) * 1.6f) }; val c = ((px - x0) / r).coerceIn(-1f, 1f); return water - sqrt(1 - c * c) * r }
            val hx = x - z * 0.55f; val hy = deck(hx); stand(kotlin.math.atan2(deck(hx + z * 0.30f) - deck(hx - z * 0.30f), z * 0.60f).coerceIn(-0.36f, 0.36f), hx, hy); horse(hx, hy + z * 0.02f, z, on); upright(); val px = x + z * 0.40f; walker(px, deck(px) + z * 0.01f, z, on) }
        // Branches with their flowers: each flower belongs to one note
        val bx = w; val by = h * 0.10f; val big = min(s * 1.12f, h * 0.9f); val sway = sin(clock * 0.6f) * 0.008f + 0.030f * hop + 0.012f * sin(clock * 1.7f) * calm(0.1f)
        for (t in shoots) { val r = t.r * big; bar(bx + (t.ax + t.ay * sway * 4) * big, by + t.ay * big, bx + (t.bx + t.by * sway * 4) * big, by + t.by * big, max(1f, r), 0xFF5A4454.toInt()); if (r > 4) bar(bx + t.ax * big - r * 0.2f, by + t.ay * big - r * 0.25f, bx + t.bx * big - r * 0.2f, by + t.by * big - r * 0.25f, r * 0.3f, 0xFF9A8496.toInt()) }
        val every = max(1, buds.size / 420); for (i in buds.indices step every) { val f = buds[i]; val l = m.level(f[2]); val soft1 = calm(f[2]); val z = s * (0.0085f + 0.0085f * f[3]) * (0.55f + 1.25f * soft1 + 0.12f * hop); val x = bx + (f[0] + f[1] * sway * 4) * big; val y = by + f[1] * big; if (i / every % 4 == 0) glow(x, y, z * 2.6f, rose, 0.25f + 0.2f * l); flower(x, y, z, f[3] * 6 + 0.1f * sin(clock + i), blend(if (f[3] > 0.6f) 0xFFFFF0F4.toInt() else if (f[3] > 0.25f) rose else 0xFFD86A90.toInt(), -1, 0.35f * l), 0.94f) }
        // Swallows, and white birds low over the water
        for (i in 0 until 5) { val u = fract(clock * (0.030f + 0.012f * pick(i, 51)) + pick(i, 52)); val dir = if (i % 2 == 0) 1 else -1; val x = (if (dir > 0) u else 1 - u) * (w + s * 0.4f) - s * 0.2f; val y = h * (0.10f + 0.30f * pick(i, 53)) + sin(clock * 0.9f + i * 2) * s * 0.05f; swallow(x, y, s * (0.040f + 0.035f * pick(i, 54)), dir, clock * (7f + 3 * pick(i, 55)) + i, if (i == 3) 0xFFF4F4FA.toInt() else 0xFF20202E.toInt()) }
        for (i in 0 until 4) { val u = fract(clock * 0.026f + pick(i, 56)); swallow(u * (w + s * 0.3f) - s * 0.15f, water - s * (0.03f + 0.07f * pick(i, 57)) + sin(clock + i) * s * 0.02f, s * 0.026f, 1, clock * 6 + i * 2, 0xFFF8F8FF.toInt()) }
        for (i in 0 until 44 + (110 * wow).toInt()) { val life = fract(pick(i, 61) + clock * (0.022f + 0.030f * pick(i, 62)) + go * 0.012f); val x = fract(pick(i, 63) - life * 0.35f + 1) * w + sin(clock * 0.8f + i) * s * 0.03f; petal(x, life * h, clock * (0.6f + pick(i, 64)) + i, s * (0.010f + 0.010f * pick(i, 65)), s * 0.005f, 0xFFFFF0F4.toInt(), rose, 0.4f, sin(life * pi) * 0.95f) }
        flat = 0f
    }
    private fun horse(x: Float, y: Float, z: Float, on: Float) {
        val c = 0xFF343848.toInt(); val t = clock * 2.6f
        fun f(a: Float, b1: Float) = floatArrayOf(x + a * z, y - b1 * z)
        fun part(vararg v: Float) { val a = FloatArray(v.size); for (i in v.indices step 3) { a[i] = x + v[i] * z; a[i + 1] = y - v[i + 1] * z; a[i + 2] = v[i + 2] * z }; form(a, 6, on) { c } }
        for (i in 0..3) { val a = t + i * pi * 0.5f; val fx = if (i < 2) 0.26f else -0.26f; val swing = sin(a) * 0.11f; val lift = max(0f, cos(a)) * 0.09f; part(fx, 0.52f, 0.060f, fx + swing * 0.4f + (if (i < 2) 0.02f else -0.03f), 0.28f, 0.032f, fx + swing, 0.03f + lift, 0.020f, fx + swing + 0.03f, 0.0f + lift, 0.024f) }
        part(-0.34f, 0.60f, 0.09f, -0.22f, 0.60f, 0.135f, 0.05f, 0.58f, 0.125f, 0.26f, 0.62f, 0.125f, 0.34f, 0.68f, 0.08f); part(0.26f, 0.66f, 0.10f, 0.40f, 0.86f, 0.065f, 0.50f, 1.00f + 0.02f * sin(t * 2), 0.052f); part(0.47f, 1.02f + 0.02f * sin(t * 2), 0.055f, 0.58f, 0.96f, 0.045f, 0.68f, 0.86f, 0.030f); part(0.47f, 1.04f, 0.02f, 0.485f, 1.12f, 0.006f); part(-0.38f, 0.66f, 0.03f, -0.50f, 0.52f + 0.03f * sin(t), 0.035f, -0.52f + 0.04f * sin(t), 0.24f, 0.012f)
        for (i in 0 until 7) { val u = i / 6f; hair(x + mixed(0.24f, 0.46f, u) * z, y - mixed(0.76f, 1.06f, u) * z, x + (mixed(0.24f, 0.46f, u) - 0.09f) * z, y - (mixed(0.76f, 1.06f, u) - 0.05f + 0.02f * sin(t + i)) * z, z * 0.022f, 0xFF20222E.toInt(), on) }
        hair(x + 0.62f * z, y - 0.92f * z, x + 0.92f * z, y - 0.60f * z, 1.2f, 0xFF5A5060.toInt(), on)
    }
    private fun walker(x: Float, y: Float, z: Float, on: Float) {
        val sway = sin(clock * 2.6f) * 0.02f; for (k in 0..4) { val u = k / 4f; form(floatArrayOf(x, y - z * 0.98f, z * 0.05f, x - z * 0.02f, y - z * 0.70f, z * 0.07f, x + z * (u - 0.6f) * 0.16f, y - z * 0.34f, z * 0.055f, x + z * ((u - 0.7f) * 0.34f + sway), y - z * 0.02f, z * 0.045f), 6, on) { blend(0xFFF0EEF8.toInt(), 0xFF8E9AC8.toInt(), it * 0.8f) } }
        form(floatArrayOf(x, y - z * 0.94f, z * 0.035f, x - z * 0.10f, y - z * 0.80f, z * 0.045f, x - z * 0.18f, y - z * 0.64f, z * 0.03f), 5, on) { 0xFFD8DCF0.toInt() }; form(floatArrayOf(x + z * 0.01f, y - z * 1.18f, z * 0.050f, x, y - z * 1.10f, z * 0.062f, x, y - z * 1.02f, z * 0.035f), 5, on) { 0xFF2A2634.toInt() }; form(floatArrayOf(x - z * 0.02f, y - z * 1.14f, z * 0.04f, x - z * 0.08f, y - z * 0.98f, z * 0.03f, x - z * (0.12f + sway), y - z * 0.80f, z * 0.008f), 5, on) { 0xFF2A2634.toInt() }
        // A paper umbrella
        val ux = x + z * 0.06f; val uy = y - z * 1.62f; hair(ux, uy, x + z * 0.05f, y - z * 0.80f, z * 0.02f, 0xFF6A4A40.toInt(), on); for (k in 0 until 10) { val a = pi * (1 + k / 10f); val b1 = pi * (1 + (k + 1) / 10f); q(ux + cos(a) * z * 0.46f, uy + z * 0.17f + sin(a) * z * 0.05f, ux + cos(b1) * z * 0.46f, uy + z * 0.17f + sin(b1) * z * 0.05f, ux, uy - z * 0.06f, ux, uy - z * 0.06f, fade(if (k % 2 == 0) 0xFFD8607A.toInt() else 0xFFE88A9C.toInt(), on), fade(0xFFF8C8D0.toInt(), on)) }
    }
    private fun swallow(x: Float, y: Float, z: Float, dir: Int, beat1: Float, c: Int) {
        val flap = sin(beat1) * (if (sin(beat1 * 0.13f) > -0.2f) 1f else 0.2f); form(floatArrayOf(x + dir * z * 0.42f, y - z * 0.02f, z * 0.03f, x + dir * z * 0.30f, y, z * 0.085f, x, y + z * 0.04f, z * 0.10f, x - dir * z * 0.32f, y + z * 0.06f, z * 0.035f), 6) { c }
        for (s1 in intArrayOf(-1, 1)) { val up = -flap * 0.55f - 0.18f * s1; form(floatArrayOf(x + dir * z * 0.12f, y, z * 0.085f, x + dir * z * 0.05f, y + up * z * 0.7f, z * 0.095f, x - dir * z * (0.22f + 0.1f * abs(flap)), y + up * z * 1.35f, z * 0.055f, x - dir * z * (0.70f - 0.15f * s1), y + up * z * 1.55f, z * 0.006f), 6) { lit(c, if (s1 > 0) 0.9f else 1.1f) }; form(floatArrayOf(x - dir * z * 0.28f, y + z * 0.06f, z * 0.035f, x - dir * z * 0.55f, y + z * (0.06f + 0.05f * s1), z * 0.022f, x - dir * z * 0.95f, y + z * (0.08f + 0.17f * s1), z * 0.003f), 5) { c } }
        if (z > s * 0.03f && c != 0xFFF8F8FF.toInt()) oval(x + dir * z * 0.18f, y + z * 0.09f, z * 0.13f, z * 0.045f, 0f, 0xFFF0EEF4.toInt(), 0xFFB8B8C8.toInt())
    }

    // ---- A great jellyfish over a garden of coral

    private var jy = 0f; private var jv = 0f; private var jt = 0f
    private fun reef() {
        dusk = 0xFF04101F.toInt(); val up = h > w; for (k in 0 until 3) { val far1 = pick(k, 71); val x = w * fract(0.12f + 0.36f * k + clock * 0.004f); val y = h * (0.24f + 0.16f * far1) + sin(clock * 0.3f + k) * s * 0.03f; medusa(x, y, s * (0.040f + 0.03f * far1), 0.40f, k + 2, m.level(0.3f + 0.3f * k)) }
        val push = max(0f, hop) * 0.62f; jv += (-push * 1.5f - jy * 1.3f + 0.10f - jv * 1.7f) * dt; jy += jv * dt; jt += (0.22f * sin(clock * 0.21f) - jt) * dt; for (k in 0 until (9 * wow + 0.95f).toInt()) { val life = fract(clock * 0.10f + k * 0.37f); medusa(w * pick(k, 120) , h * (1.05f - 1.0f * life), s * (0.035f + 0.045f * pick(k, 121)), wow * smooth(life * 5) * smooth((1 - life) * 5) * 0.8f, k + 6, m.level(k / 9f)) }
        medusa(cx + sin(clock * 0.17f) * s * 0.09f, cy - (if (up) h * 0.10f else h * 0.15f) + jy * s, s * (if (up) 0.235f else 0.20f), 1f, 0, m.level(0.15f))
        val base = cy + 0.36f * h; val rose = tone(0.95f); val violet = tone(0.55f)
        // Corals: fans, tubes and soft bushes. Each swells with its own note.
        for (o1 in 0 until 24) { val row = o1 / 23f; val side = if (o1 % 2 == 0) -1 else 1; val u = 0.10f + 0.40f * pick(o1, 72); val x = cx + side * w * u; val y = base + s * (0.02f + 0.16f * row) - s * 0.05f * (u - 0.14f); val z = s * (0.050f + 0.065f * row + 0.03f * pick(o1, 73)); val l = m.level(pick(o1, 74)); val c = lit(when (o1 % 4) { 0 -> rose; 1 -> violet; 2 -> 0xFFFF9A6A.toInt(); else -> 0xFF3AC0C8.toInt() }, 0.40f + 0.25f * row + 0.75f * l)
            when (o1 % 5) {
                0, 3 -> coral(x, y, 0.08f * side, z * (0.62f + 0.35f * l), z * 0.10f, 0, o1, c)
                1 -> for (k in 0 until 7) { val a = (k / 3f - 1) * 0.7f; val long = z * (0.55f + 0.7f * pick(k, o1) + 0.5f * l); val tx1 = x + sin(a) * long; val ty1 = y - cos(a) * long; form(floatArrayOf(x + a * z * 0.25f, y, z * 0.055f, mixed(x, tx1, 0.5f) + a * z * 0.15f, mixed(y, ty1, 0.5f), z * 0.060f, tx1, ty1, z * 0.085f), 5) { blend(lit(c, 0.6f), c, it) }; oval(tx1, ty1, z * 0.085f, z * 0.045f, 0f, lit(c, 0.35f), lit(c, 1.25f), 0f) }
                2 -> for (k in 0 until 26) { val a = (k / 12.5f - 1) * 1.45f; var px = x; var py = y; for (j in 1..7) { val t = j / 7f; val b1 = a * (0.5f + 0.5f * t) + 0.22f * sin(clock * 1.2f + k * 0.5f + t * 3); val nx1 = x + sin(b1) * z * t * (0.95f + 0.3f * l); val ny1 = y - cos(b1) * z * t * (0.85f + 0.3f * l); bar(px, py, nx1, ny1, max(1f, z * 0.045f * (1.1f - t)), fade(blend(lit(c, 0.7f), blend(c, -1, 0.3f), t), 0.95f)); px = nx1; py = ny1 }; if (l > 0.25f) glow(px, py, z * 0.07f, blend(c, -1, 0.4f), l * 0.8f) }
                else -> for (k in 0 until 15) { val a = k * 2.4f; val r = z * 0.13f * sqrt(k.toFloat()) * (0.8f + 0.3f * l); flower(x + cos(a) * r, y - z * 0.30f + sin(a) * r * 0.72f, z * (0.19f + 0.08f * l), a, blend(c, -1, 0.15f + 0.02f * k), 0.96f) }
            } }
        // Small fish pass in a school, and dark kelp stands close to us
        for (i in 0 until 22) { val u = fract(clock * 0.028f + pick(i, 81) * 0.35f); val x = w * 1.15f - u * w * 1.4f; val y = h * (0.42f + 0.10f * sin(clock * 0.35f)) + (pick(i, 82) - 0.5f) * s * 0.20f + sin(clock * 1.4f + i) * s * 0.008f; val z = s * (0.012f + 0.008f * pick(i, 83)); val l = m.level(pick(i, 84)); val c = blend(0xFF3A7AA8.toInt(), 0xFFFFD890.toInt(), 0.15f + 0.8f * l); val tail = sin(clock * 9 + i) * z * 0.4f; q(x - z * 1.3f, y, x, y - z * 0.45f, x + z * 0.9f, y, x, y + z * 0.45f, c, lit(c, 0.7f)); q(x + z * 0.75f, y, x + z * 0.75f, y, x + z * 1.6f, y - z * 0.45f + tail, x + z * 1.6f, y + z * 0.45f + tail, c, lit(c, 0.6f)) }
        for (i in 0 until 5) { val side = if (i % 2 == 0) -1 else 1; val x = (if (side < 0) 0f else w) - side * w * (0.015f + 0.030f * (i / 2)); val long = h * (0.34f + 0.42f * pick(i, 91)) * (1f - 0.10f * (i / 2)); var px = x; var py = h + 4f; val k = 18; for (j in 1..k) { val t = j / k.toFloat(); val b1 = sin(clock * 0.6f + i + t * 3.2f) * s * 0.045f * t * (1 + 0.6f * m.bass); val nx1 = x + b1; val ny1 = h - long * t; bar(px, py, nx1, ny1, s * 0.006f * (1.1f - t), 0xFF05161C.toInt()); for (z in intArrayOf(-1, 1)) petal(nx1, ny1, z * (1.05f + 0.25f * sin(clock * 0.9f + j + i)), s * 0.062f * (1.15f - 0.6f * t), s * 0.013f, 0xFF04141A.toInt(), blend(0xFF0C3038.toInt(), tone(0.1f), 0.12f + 0.25f * m.level(t))); px = nx1; py = ny1 } }
        light = true; for (i in 0 until 46) { val life = fract(pick(i, 95) + clock * (0.04f + 0.05f * pick(i, 96))); val x = pick(i, 97) * w + sin(clock * 1.2f + i) * s * 0.02f; val y = h - life * h * 1.05f; val l = m.level(pick(i, 98)); val z = s * (0.003f + 0.006f * pick(i, 99)); n = 0; for (j in 0..10) { val a = j * TAU / 10; p(x + cos(a) * z, y + sin(a) * z) }; line(1.1f, fade(0xFFA8E0FF.toInt(), 0.15f + 0.6f * l)); glow(x - z * 0.3f, y - z * 0.3f, z * 0.7f, -1, 0.2f + 0.6f * l) }; light = false
    }
    private fun coral(x: Float, y: Float, a: Float, long: Float, wide: Float, d: Int, id: Int, c: Int) {
        val b1 = a + 0.05f * sin(clock * 0.8f + id + d); val nx1 = x + sin(b1) * long; val ny1 = y - cos(b1) * long; form(floatArrayOf(x, y, wide, mixed(x, nx1, 0.5f) + wide * 0.3f * sin(id + d * 2f), mixed(y, ny1, 0.5f), wide * 0.86f, nx1, ny1, wide * 0.72f), 3) { blend(c, -1, 0.10f * d) }
        if (d >= 4 || long < 3) { oval(nx1, ny1, wide * 0.8f, wide * 0.8f, 0f, blend(c, -1, 0.55f), c); return }; val k = if (pick(id + d * 7, 101) > 0.55f) 3 else 2; for (i in 0 until k) coral(nx1, ny1, a + (i / (k - 1f) - 0.5f) * (1.15f + 0.3f * pick(id + i, 102)), long * (0.62f + 0.18f * pick(id * 3 + i, 103)), wide * 0.68f, d + 1, id * 3 + i + 1, c)
    }
    private fun medusa(x: Float, y: Float, big: Float, on: Float, id: Int, l: Float) {
        val blue = tone(0f); val rose = tone(1f); val sq = (0.30f + 0.16f * sin(clock * 1.3f + id) + 1.35f * hop * (if (id == 0) 1f else 0.7f)).coerceIn(-0.15f, 1.15f); val rimR = big * (1.05f - 0.24f * sq); val high = big * (0.72f + 0.20f * sq); val lean = if (id == 0) jt + 0.05f * sin(clock * 0.6f) else 0.16f * sin(clock * 0.4f + id); val ca = cos(lean); val sa = sin(lean); val full = id == 0
        fun X(a: Float, b1: Float) = x + a * ca - b1 * sa
        fun Y(a: Float, b1: Float) = y + a * sa + b1 * ca
        light = true; glow(x, y, big * 2.8f, blend(blue, rose, 0.35f), (0.08f + 0.13f * l + 0.10f * hit) * on); glow(x, y + big * 0.7f, big * 1.1f, rose, (0.12f + 0.25f * m.mid) * on)
        val many = if (full) 34 else 10; for (k in 0 until many) { val u = k / (many - 1f) * 2 - 1; val note = m.level(abs(u)); val long = big * (1.9f + 1.5f * pick(k, 3 + id)) * (1f + (if (id == 0) (-jv * 0.55f).coerceIn(-0.25f, 0.4f) else 0f)); val steps = 30; for (i in 0..steps) { val t = i / steps.toFloat(); val a = u * rimR * 0.97f * (1 - 0.30f * t) + big * (0.05f + 0.13f * note) * t * sin(clock * 2.0f - t * 7 + k * 0.8f) + big * 0.30f * t * t * sin(clock * 0.45f + id); tx[i] = X(a, long * t * (1 - 0.12f * sq)); ty[i] = Y(a, long * t * (1 - 0.12f * sq)); tc[i] = fade(blend(blend(blue, rose, t * 0.8f), -1, 0.25f), (1 - t) * (0.20f + 0.65f * note) * on) }; thread(steps + 1, max(0.8f, big * 0.008f)); if (full && k % 3 == 0) for (j in 0 until 4) { val i = ((fract(clock * 0.22f + j / 4f + pick(k, 8))) * steps).toInt(); glow(tx[i], ty[i], big * (0.016f + 0.03f * note), blend(rose, -1, 0.5f), (0.3f + 0.7f * note) * (1 - i / steps.toFloat())) } }
        // The frilled arms: ruffles of pink that curl as they hang
        for (k in 0 until 5) { val u = (k - 2) * 0.17f; val long = big * (1.9f + 0.7f * pick(k, 5)); val steps = if (full) 46 else 18; for (side in intArrayOf(-1, 1)) { var ox = 0f; var oy = 0f; var or = 0f; for (i in 0..steps) { val t = i / steps.toFloat(); val a = u * rimR * (1 + 0.5f * t) + big * 0.17f * t * sin(clock * 1.5f - t * 5 + k * 1.5f); val b1 = big * 0.10f + long * t; val r = side * big * (0.17f * (1 - t).pow(0.7f) + 0.01f) * (0.62f + 0.45f * sin(i * 1.45f + clock * 2.4f + k + side)) * (0.8f + 0.5f * m.mid); val px = X(a, b1); val py = Y(a, b1); if (i > 0) { val z = fade(blend(rose, -1, 0.08f), 0.24f * (1 - t * 0.85f) * on); val edge = fade(blend(rose, blue, 0.3f), 0.16f * (1 - t) * on); q(ox, oy, px, py, px + r * ca, py + r * sa, ox + or * ca, oy + or * sa, z, edge); hair(ox + or * ca, oy + or * sa, px + r * ca, py + r * sa, max(0.8f, big * 0.007f), blend(rose, -1, 0.30f), 0.45f * (1 - t) * on) }; ox = px; oy = py; or = r } } }
        // The bell: glass with a net of veins, brightest at its hem
        val rows = if (full) 16 else 8; val cols = if (full) 44 else 20
        fun bx(t: Float, a: Float) = sin(a) * rimR * sin(t * 1.62f).pow(0.80f)
        fun by(t: Float, a: Float) = -high * cos(t * 1.57f) + cos(a) * rimR * 0.17f * t + (if (t > 0.85f) big * 0.035f * sin(a * 16) * (t - 0.85f) * 6 else 0f)
        for (side in 0..1) for (r in 0 until rows) for (k in 0 until cols / 2) { val a0 = -pi / 2 + k * TAU / cols + side * pi; val a1 = a0 + TAU / cols; val t0 = r / rows.toFloat(); val t1 = (r + 1f) / rows; val edge = abs(sin((a0 + a1) / 2)).pow(3f); val f = (if (side == 0) 1f else 0.55f) * on * (0.75f + 0.6f * l); val v0 = (0.035f + 0.10f * t0 * t0 + 0.24f * edge) * f; val v1 = (0.035f + 0.10f * t1 * t1 + 0.24f * edge) * f; val c0 = blend(blend(blue, rose, t0 * t0 * 0.95f), -1, 0.05f + 0.2f * edge); val c1 = blend(blend(blue, rose, t1 * t1 * 0.95f), -1, 0.05f + 0.2f * edge)
            q(X(bx(t0, a0), by(t0, a0)), Y(bx(t0, a0), by(t0, a0)), X(bx(t0, a1), by(t0, a1)), Y(bx(t0, a1), by(t0, a1)), X(bx(t1, a1), by(t1, a1)), Y(bx(t1, a1), by(t1, a1)), X(bx(t1, a0), by(t1, a0)), Y(bx(t1, a0), by(t1, a0)), fade(c0, v0), fade(c1, v1)) }
        val ribs = if (full) 23 else 7; for (k in 0 until ribs) { val a = -1.45f + 2.9f * k / (ribs - 1); val note = m.level(abs(a) / 1.45f); for (i in 0..20) { val t = i / 20f; val b1 = a + 0.05f * sin(t * 16 + k * 2.1f); tx[i] = X(bx(t, b1), by(t, b1)); ty[i] = Y(bx(t, b1), by(t, b1)); tc[i] = fade(blend(blue, -1, 0.5f), (0.06f + 0.55f * t * note + 0.10f * t) * on) }; thread(21, max(0.7f, big * 0.0075f)) }
        if (full) { for (r in 1..7) { val t = r / 8f; for (i in 0..44) { val a = -1.5f + 3f * i / 44; val b1 = t + 0.018f * sin(i * 1.9f + r); tx[i] = X(bx(b1, a), by(b1, a)); ty[i] = Y(bx(b1, a), by(b1, a)); tc[i] = fade(blend(blue, -1, 0.4f), (0.07f + 0.26f * m.level(t)) * on) }; thread(45, 1f) }; for (i in 0 until 130) { val a = (pick(i, 11) * 2 - 1) * 1.45f; val t = sqrt(pick(i, 12)); val note = m.level(pick(i, 13)); glow(X(bx(t, a), by(t, a)), Y(bx(t, a), by(t, a)), big * (0.010f + 0.026f * note), blend(if (i % 3 == 0) rose else blue, -1, 0.5f), 0.25f + 0.75f * note) } }
        for (i in 0..(if (full) 70 else 20)) { val a = -pi / 2 + pi * i / (if (full) 70 else 20); val note = m.level(abs(a) / 1.571f); glow(X(bx(1f, a), by(1f, a)), Y(bx(1f, a), by(1f, a)), big * (0.030f + 0.040f * note), blend(rose, -1, 0.15f), (0.16f + 0.45f * note) * on) }; light = false
    }
}
