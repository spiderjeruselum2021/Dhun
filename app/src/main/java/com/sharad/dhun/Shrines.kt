package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/* A harbour city of temples, and a temple under a mountain. Gallery.kt paints both; the boats, birds, flags and floating lamps are drawn here. */

class ShrineStage(private val rnd: Random) : Halls() {
    private val made = HashMap<VizStyle, Effect>()
    /** A lamp in a cup of leaves, or a paper lantern that rises. [u] is where it lies across the river, [d] how far below the horizon. */
    private class Lamp(var u: Float, var d: Float, val sky: Boolean, val seed: Float) { var age = 0f }
    private val lamps1 = ArrayList<Lamp>(); private var seen = 0; private var struck = false; private var row = 0f

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        val x = made.getOrPut(style) { Effect(style.name.lowercase()) }; live(x); x.put("wow", wow); val tall = h / s; val up = h > w
        if (style == VizStyle.Summit) { x.put("lay", if (up) 0.17f else 0.20f); if (!give(x)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.6f), 0.5f), DARK); light = false; e.add = false; return }
        val line = if (up) -0.05f else -0.07f; val sx = if (up) -0.17f else -0.42f; val b0 = if (up) -0.075f else -0.115f; val b1 = if (up) 0.100f else 0.185f; x.put("sun", sx, line - 0.115f, line); x.put("bank", b0, b1)
        // The towers: place, foot, height, and how much haze lies in front of them. The farthest come first.
        val k = if (up) 1f else 1.55f; val t1 = x.numbers.getOrPut("tower") { FloatArray(40) }; var j = 0
        fun tower(a: Float, foot: Float, high: Float, haze: Float) { t1[j++] = a; t1[j++] = line + foot; t1[j++] = high * (if (up) 1f else 0.74f); t1[j++] = haze }
        tower(sx + 0.015f, 0.006f, 0.165f, 0.60f); tower(sx - 0.20f * k, 0.004f, 0.20f, 0.68f); tower(sx + 0.17f * k, 0.004f, 0.19f, 0.70f); tower(sx - 0.31f * k, 0.008f, 0.27f, 0.58f); tower(sx + 0.25f * k, 0.006f, 0.24f, 0.62f)
        tower(0.485f * k + 0.02f, 0.075f, 0.36f, 0.30f); tower(0.155f * k, 0.070f, 0.33f, 0.22f); tower(0.325f * k, 0.085f, 0.56f, 0.10f); tower(0.235f * k, 0.100f, 0.29f, 0.06f); tower(0.425f * k, 0.105f, 0.30f, 0.05f)
        val h1 = x.numbers.getOrPut("hall") { FloatArray(28) }; j = 0
        fun hall(a: Float, foot: Float, wide: Float, haze: Float) { h1[j++] = a; h1[j++] = line + foot; h1[j++] = wide; h1[j++] = haze }
        hall(0.09f * k, 0.052f, 0.115f, 0.34f); hall(0.215f * k, 0.105f, 0.215f, 0.16f); hall(-0.375f * k - (if (up) 0f else 0.20f), 0.085f, 0.155f, 0.22f); hall(0.40f * k, 0.185f, 0.29f, 0.06f); hall(-0.46f * k - (if (up) 0f else 0.26f), 0.210f, 0.27f, 0.03f); hall(0.56f * k + 0.03f, 0.330f, 0.42f, 0.0f); hall(3f, 0f, 0.1f, 0f)
        if (!give(x)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.6f), 0.6f), blend(DARK, tone(0f), 0.4f))
        follow(); dusk = 0xFF1A1018.toInt(); sunX = -0.6f; sunY = -0.5f
        flags(t1); ships(line, sx, b0, b1, tall); water(line, sx, b0, b1); flock(line, tall)
        light = false; allLights(); unfilm(); e.add = false
    }

    private fun flags(t: FloatArray) { for (i in 5 until 10) { val x = cx + t[i * 4] * s; val y = cy + (t[i * 4 + 1] - t[i * 4 + 2]) * s; val z = t[i * 4 + 2] * s * 0.11f; hair(x, y + z * 0.3f, x, y - z * 0.75f, max(1f, z * 0.05f), 0xFF5A3420.toInt(), 0.9f); var px = x; var pa = y - z * 0.75f; var pb = y - z * 0.30f
        for (j in 1..8) { val u = j / 8f; val sway = sin(clock * (3f + 2f * m.loud) - u * 5f + i) * z * 0.13f * u; val nx1 = x + z * 1.15f * u; val a = y - z * 0.75f + sway + z * 0.10f * u; val b = y - z * 0.30f + sway - z * 0.14f * u; val c = lit(0xFFF07A20.toInt(), 0.95f + 0.35f * cos(clock * (3f + 2f * m.loud) - u * 5f + i)); q(px, pa, nx1, a, nx1, b, px, pb, c, lit(c, 0.8f)); px = nx1; pa = a; pb = b } } }

    /** Where something on the river is seen, [u] from -1 at the left bank to 1 at the right one. Gives how large a unit is there. */
    private fun afloat(line: Float, sx: Float, b0: Float, b1: Float, u: Float, d: Float): Float { val mid = (b0 + b1) / 2; val half = (b1 - b0) / 2; at[0] = cx + (sx + (mid + half * u) * (d + 0.05f) / 0.16f) * s; at[1] = cy + (line + d) * s; return d * s }

    private fun ships(line: Float, sx: Float, b0: Float, b1: Float, tall: Float) {
        val deep = tall / 2 - line; row += dt * TAU / 2 / tempo.gap.coerceIn(0.35f, 0.9f) * (if (tempo.quiet) 0.5f else 1f)
        // Far to near. Those with sails go with the wind, the long ones are rowed on the beat.
        for (i in 0 until 9) { val v = (i + 0.5f) / 9; val d = deep * (0.045f + 0.62f * v.pow(1.7f)); val way = if (i % 2 == 0) 1f else -1f; val u = 0.62f * sin(clock * 0.021f * way + i * 2.399f + go * 0.004f * way); val k = afloat(line, sx, b0, b1, u, d); val far0 = 1 - v; val bob = sin(clock * 1.1f + i * 2) * 0.010f + 0.012f * calm(0.1f) * sin(clock * 1.9f + i); val size = k * (if (h > w) 0.30f else 0.42f) * (if (i % 3 == 1) 0.95f else 1f); if (i % 3 == 1) dhow(at[0], at[1] + bob * k, size, way, far0, i) else longboat(at[0], at[1] + bob * k, size, way, far0, i) }
    }
    private fun mist(c: Int, far0: Float) = blend(c, 0xFFF2BC84.toInt(), (far0 * far0 * 0.80f).coerceIn(0f, 0.8f))

    /** The dark shape of a hull on the water, broken by the waves. */
    private fun mirror(x: Float, y: Float, z: Float, deep: Float, far0: Float, i: Int) { for (j in 0 until 7) { val a = j / 7f; val o1 = sin(clock * 2.2f + j * 1.3f + i) * z * 0.05f; val half = z * (0.92f - 0.45f * a); q(x - half + o1, y + deep * a, x + half + o1, y + deep * a, x + half * 0.95f - o1, y + deep * (a + 0.10f), x - half * 0.95f - o1, y + deep * (a + 0.10f), fade(0xFF0C141E.toInt(), 0.42f * (1 - a) * (1 - far0 * 0.7f)), fade(0xFF0C141E.toInt(), 0.10f * (1 - a))) } }
    /** A curved hull with a raised, carved stem and stern. */
    private fun hull(x: Float, y: Float, z: Float, way: Float, far0: Float, high: Float) {
        val wood = 0xFF6A3A22.toInt(); val k = 22; var ox = 0f; var a0 = 0f; var b0 = 0f; for (j in 0..k) { val u = j / k.toFloat() * 2 - 1; val rise = high * abs(u).pow(3.2f) * (if (u * way > 0) 1.25f else 1f); val px = x + u * z; val a = y - z * (0.105f + rise); val b = y + z * 0.045f * (1 - u * u) - z * rise * 0.92f; if (j > 0) { val day = 0.62f - 0.30f * u; q(ox, a0, px, a, px, b, ox, b0, mist(lit(wood, day + 0.35f), far0), mist(lit(wood, day * 0.45f), far0)); hair(ox, a0, px, a, max(1f, z * 0.016f), mist(0xFFD89A5A.toInt(), far0), 0.9f); hair(ox, mixed(a0, b0, 0.45f), px, mixed(a, b, 0.45f), max(0.8f, z * 0.007f), mist(0xFF2A1610.toInt(), far0), 0.6f) }; ox = px; a0 = a; b0 = b }
        for (e1 in intArrayOf(-1, 1)) { val px = x + e1 * z; val rise = high * (if (e1 * way > 0) 1.25f else 1f); val y0 = y - z * (0.09f + rise); form(floatArrayOf(px - e1 * z * 0.02f, y0 + z * 0.05f, z * 0.022f, px + e1 * z * 0.035f, y0 - z * 0.06f, z * 0.020f, px + e1 * z * 0.005f, y0 - z * 0.135f, z * 0.017f, px - e1 * z * 0.050f, y0 - z * 0.120f, z * 0.011f, px - e1 * z * 0.040f, y0 - z * 0.080f, z * 0.006f), 4) { mist(lit(wood, 0.9f), far0) } }
    }
    private fun person(x: Float, y: Float, z: Float, c: Int, far0: Float, lean: Float) { form(floatArrayOf(x, y, z * 0.24f, x + lean * z * 0.35f, y - z * 0.48f, z * 0.20f, x + lean * z * 0.55f, y - z * 0.80f, z * 0.13f), 3) { mist(lit(c, 1.05f - 0.25f * (1 - it)), far0) }; oval(x + lean * z * 0.66f, y - z * 1.02f, z * 0.125f, z * 0.15f, 0f, mist(0xFF6A3E28.toInt(), far0), mist(0xFF2A1610.toInt(), far0)) }
    private val cloths = intArrayOf(0xFFE8752A.toInt(), 0xFFF0B040.toInt(), 0xFFC02A38.toInt(), 0xFFE8DCC8.toInt(), 0xFF2A7A94.toInt(), 0xFFD8487A.toInt())
    private fun longboat(x: Float, y: Float, z: Float, way: Float, far0: Float, i: Int) {
        mirror(x, y + z * 0.03f, z, z * 0.42f, far0, i); val stroke = row + i * 0.0f; val pull = sin(stroke); val many = 6; val fat = z * 0.27f
        // Oars on the far side, the people, the hull, and the oars on our side
        for (j in 0 until many) { val u = (j - (many - 1) / 2f) / many * 1.15f; person(x + u * z, y - z * 0.045f, fat, cloths[(j * 5 + i * 3) % cloths.size], far0, way * 0.22f * pull) }
        hull(x, y, z, way, far0, 0.13f)
        for (j in 0 until many) if (j % 2 == 0) { val u = (j - (many - 1) / 2f) / many * 1.15f; val px = x + u * z + way * z * 0.05f * pull; val reach = z * (0.24f + 0.03f * cos(stroke)); val tipX = px - way * z * 0.17f * pull; val tipY = y + reach * (0.62f + 0.38f * max(0f, cos(stroke))); hair(px, y - z * 0.17f, tipX, tipY, max(1f, z * 0.013f), mist(0xFF8A5A34.toInt(), far0), 1f); oval(tipX, tipY, z * 0.022f, z * 0.055f, 0f, mist(0xFFA8703E.toInt(), far0), mist(0xFF5A3420.toInt(), far0)); if (cos(stroke) > 0.55f) { light = true; glow(tipX, tipY + z * 0.02f, z * 0.10f, 0xFFFFE0B0.toInt(), 0.30f * (1 - far0) * (cos(stroke) - 0.55f)); light = false } }
        later(x + way * z * 0.93f, y - z * 0.36f, z * (0.10f + 0.20f * m.level(fract(i * 0.23f))), 0xFFFFB050.toInt(), 0.35f + 0.65f * m.level(fract(i * 0.23f)))
    }
    private fun dhow(x: Float, y: Float, z: Float, way: Float, far0: Float, i: Int) {
        mirror(x, y + z * 0.03f, z, z * 0.85f, far0, i); val lean = 0.05f * sin(clock * 0.8f + i) + 0.03f * hop; val mx = x - way * z * 0.05f; val top = y - z * 1.45f; val tipX = mx + lean * z
        hair(mx, y - z * 0.1f, tipX, top, max(1.2f, z * 0.024f), mist(0xFF5A3420.toInt(), far0), 1f)
        // The sail: cloth in strips, full of wind, with the low sun shining through it
        val belly = z * (0.20f + 0.16f * calm(0.2f) + 0.05f * sin(clock * 1.3f + i)); val c = if (i % 2 == 0) 0xFFF2C878.toInt() else 0xFFF0DCC0.toInt(); val rows = 12; val cols = 9
        fun sail(u: Float, v: Float): FloatArray { val yard = mixed(0.42f, -0.98f, v); val a = mixed(tipX + way * z * 0.22f * (1 - v), mx - way * z * 0.10f, v); val b = mixed(tipX - way * z * 0.10f, mx + way * z * 0.98f, v); val y1 = mixed(top + z * 0.02f, y - z * 0.24f, v) - z * 0.10f * u * v; return floatArrayOf(mixed(a, b, u) + way * belly * sin(u * PI.toFloat()) * sin(min(1f, v * 1.1f) * PI.toFloat() * 0.75f), y1 + yard * 0f) }
        for (r in 0 until rows) for (k in 0 until cols) { val a = sail(k / cols.toFloat(), r / rows.toFloat()); val b = sail((k + 1f) / cols, r / rows.toFloat()); val d = sail((k + 1f) / cols, (r + 1f) / rows); val g = sail(k / cols.toFloat(), (r + 1f) / rows); val day = 0.78f + 0.34f * sin((k + 0.5f) / cols * PI.toFloat() + 0.5f) - 0.10f * (k % 2); q(a[0], a[1], b[0], b[1], d[0], d[1], g[0], g[1], mist(lit(c, day), far0), mist(lit(c, day * 0.94f), far0)) }
        for (k in 0..cols step 3) for (r in 0 until rows) { val a = sail(k / cols.toFloat(), r / rows.toFloat()); val b = sail(k / cols.toFloat(), (r + 1f) / rows); hair(a[0], a[1], b[0], b[1], max(0.8f, z * 0.008f), mist(0xFF8A5A34.toInt(), far0), 0.55f) }
        val a = sail(0f, 0f); val b = sail(1f, 1f); hair(tipX, top, b[0], b[1], max(1f, z * 0.010f), mist(0xFF5A3420.toInt(), far0), 0.7f); hair(a[0], a[1] - z * 0.02f, sail(1f, 0f)[0], a[1] - z * 0.05f, max(1.2f, z * 0.022f), mist(0xFF5A3420.toInt(), far0), 1f)
        for (j in 0 until 5) person(x + (j - 2f) * z * 0.27f, y - z * 0.05f, z * 0.22f, cloths[(j * 7 + i) % cloths.size], far0, 0.05f * sin(clock + j)); hull(x, y, z, way, far0, 0.20f)
    }

    /** Lamps set out on the water, one on every beat; and at a drop a hundred paper lanterns rise into the evening. */
    private fun water(line: Float, sx: Float, b0: Float, b1: Float) {
        val deep = h / s / 2 - line; if (beat != seen) { seen = beat; lamps1 += Lamp((if (beat % 2 == 0) -1 else 1) * (0.55f + 0.40f * rnd.nextFloat()), deep * (0.80f + 0.25f * rnd.nextFloat()), false, rnd.nextFloat()) }
        if (wow > 0.9f && !struck) { struck = true; repeat(60) { lamps1 += Lamp(rnd.nextFloat() * 2 - 1, deep * (0.06f + 0.9f * rnd.nextFloat()), true, rnd.nextFloat()) } }; if (wow < 0.3f) struck = false
        for (f in lamps1) { f.age += dt; if (f.sky) { val k = afloat(line, sx, b0 * 1.6f, b1 * 1.6f, f.u, f.d); val rise = f.age * (0.10f + 0.10f * f.seed) * (0.4f + f.d / deep); val x = at[0] + sin(clock * 0.6f + f.seed * 20) * k * 0.05f; val y = at[1] - rise * s; val z = k * 0.030f + s * 0.004f; val on = smooth(f.age * 2) * smooth((9f - f.age) * 0.6f); q(x - z * 0.75f, y - z, x + z * 0.75f, y - z, x + z * 0.55f, y + z, x - z * 0.55f, y + z, fade(0xFFE87A28.toInt(), 0.85f * on), fade(0xFFFFE09A.toInt(), on)); later(x, y + z * 0.4f, z * 3.6f, 0xFFFFA040.toInt(), 0.55f * on); continue }
            f.d -= dt * 0.030f * f.d * (1 + m.loud); f.u += dt * 0.012f * sin(f.seed * 9 + clock * 0.3f); val k = afloat(line, sx, b0, b1, f.u, f.d); val x = at[0]; val y = at[1] + sin(clock * 1.7f + f.seed * 9) * k * 0.006f; val z = k * 0.040f; val on = smooth(f.age * 2) * smooth((26f - f.age) * 0.3f); val l = 0.45f + 0.55f * m.level(f.seed)
            for (j in 0 until 6) { val o1 = sin(clock * 3f + j * 1.7f + f.seed * 9) * z * 0.22f; light = true; q(x - z * 0.35f + o1, y + z * (0.4f + j * 0.75f), x + z * 0.35f + o1, y + z * (0.4f + j * 0.75f), x + z * 0.30f - o1, y + z * (0.95f + j * 0.75f), x - z * 0.30f - o1, y + z * (0.95f + j * 0.75f), fade(0xFFFFA840.toInt(), 0.42f * on * l * (1 - j / 6f)), fade(0xFFFFA840.toInt(), 0.20f * on * l * (1 - j / 6f))); light = false }
            oval(x, y, z, z * 0.34f, 0f, fade(0xFF7A8A3A.toInt(), on), fade(0xFF2A3A1E.toInt(), on)); for (j in 0 until 7) { val a = j * TAU / 7; oval(x + cos(a) * z * 0.62f, y - z * 0.10f + sin(a) * z * 0.20f, z * 0.20f, z * 0.13f, 0f, fade(0xFFFFB030.toInt(), on), fade(0xFFE8701A.toInt(), on)) }
            oval(x, y - z * 0.55f, z * 0.13f, z * 0.40f, 0f, fade(0xFFFFF4C0.toInt(), on), fade(0xFFFF9A20.toInt(), on)); later(x, y - z * 0.5f, z * (2.2f + 2.6f * l), 0xFFFFA038.toInt(), 0.55f * on * l) }
        lamps1.removeAll { it.sky && it.age > 9f || !it.sky && (it.age > 26f || it.d < 0.03f) }
    }

    private fun flock(line: Float, tall: Float) {
        for (i in 0 until 26) { val on = if (i < 11) 1f else smooth(wow * 4); if (on < 0.02f) continue; val a = pick(i, 21); val z = s * (0.012f + 0.040f * pick(i, 22).pow(3)); val u = fract(a + clock * (0.010f + 0.012f * pick(i, 23)) + 0.3f * (1 - wow) * (if (i >= 11) 1 else 0)); val x = (u * 1.3f - 0.15f) * w; val y = cy + (line - 0.16f - (0.50f + 0.25f * (tall - 1)) * pick(i, 24)) * s + sin(clock * 0.7f + i) * s * 0.02f; val beat1 = sin(clock * (4.5f + 2.5f * pick(i, 25)) + i * 1.7f); val c = fade(blend(0xFF3A3038.toInt(), 0xFFF0C8A0.toInt(), 0.25f + 0.35f * pick(i, 26)), on)
            form(floatArrayOf(x - z * 0.55f, y + z * 0.04f, z * 0.02f, x, y, z * 0.085f, x + z * 0.45f, y - z * 0.05f, z * 0.05f, x + z * 0.68f, y - z * 0.03f, z * 0.006f), 3) { c }
            for (side in intArrayOf(-1, 1)) { val lift = beat1 * 0.75f + 0.15f; val ex = x - z * 0.05f + side * z * 0.10f; val ey = y - z * lift * 0.62f; val tx1 = x - z * 0.38f + side * z * 0.22f; val ty1 = y - z * lift * 1.25f + z * 0.12f * abs(beat1); q(x + z * 0.18f, y - z * 0.03f, x - z * 0.20f, y + z * 0.02f, ex - z * 0.26f, ey, ex + z * 0.12f, ey, c, lit(c, if (side < 0) 1.15f else 0.85f)); q(ex + z * 0.12f, ey, ex - z * 0.26f, ey, tx1, ty1, tx1, ty1, lit(c, if (side < 0) 1.15f else 0.85f), lit(c, 0.7f)) } }
    }
}
