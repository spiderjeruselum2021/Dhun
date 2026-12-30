package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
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

/** A mine cart races through lava country with a panda in it. The land itself is the "ride" program in Effects.kt; both know the same hills and the same track. */
class RideStage(private val rnd: Random) : Space() {
    private val tempo = Tempo(3.4f); private var clock = 0f; private var gone = 12f; private var pace = 7f; private var flare = 0f; private var shake = 0f
    private var hop = 0f; private var air = -1f; private var long = 1f; private var bank = 0f; private var joy = 0f; private var flash = 0f
    private class Bit(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int, val r: Float, val life: Float, val kind: Int) { var age = 0f }
    private val bits = ArrayList<Bit>()
    /** A fountain of lava beside the track. */
    private class Vent(val x: Float, val z: Float, val big: Float) { var age = 0f }
    private val vents = ArrayList<Vent>()

    // ---- The land, the same as in the program

    private fun railX(z: Float) = 2.4f * sin(z * 0.08f) + 1.2f * sin(z * 0.19f + 1.3f)
    private fun railY(z: Float) = 1.2f * sin(z * 0.07f + 0.6f) + 0.6f * sin(z * 0.16f)
    private fun step(a: Float, b: Float, x: Float) = smooth((x - a) / (b - a))
    private fun land(x: Float, z: Float): Float { val d = abs(x - railX(z)); return railY(z) - 0.80f - 1.7f * step(0.1f, 0.9f, sin(z * 0.05f + 2f)) + step(1f, 8f, d) * (1.2f * sin(x * 0.41f + z * 0.17f) * sin(z * 0.23f - x * 0.2f) + 0.5f * sin(x * 0.9f + 1f) * sin(z * 0.61f) + 0.20f * d) }

    // ---- The view

    private val eye3 = FloatArray(3); private val rx = FloatArray(3); private val uy = FloatArray(3); private val fz = FloatArray(3); private var lens = 1f; private var lensY = 0.5f; private var depth = 1f
    private fun aim(ex: Float, ey: Float, ez: Float, tx: Float, ty: Float, tz: Float) {
        eye3[0] = ex; eye3[1] = ey; eye3[2] = ez; var a = tx - ex; var b = ty - ey; var c = tz - ez; var d = sqrt(a * a + b * b + c * c); a /= d; b /= d; c /= d; fz[0] = a; fz[1] = b; fz[2] = c
        d = hypot(c, a); val rx0 = c / d; val rz0 = -a / d; val ux = b * rz0; val uy0 = c * rx0 - a * rz0; val uz = -b * rx0
        rx[0] = rx0; rx[1] = 0f; rx[2] = rz0; uy[0] = ux; uy[1] = uy0; uy[2] = uz
    }
    /** Puts the place on the screen into [at]. False when it is behind the camera. The third number is pixels to one unit there. */
    private fun cam(x: Float, y: Float, z: Float): Boolean {
        val a = x - eye3[0]; val b = y - eye3[1]; val c = z - eye3[2]; depth = a * fz[0] + b * fz[1] + c * fz[2]; if (depth < 0.22f) return false
        val k = w * lens / depth; at[0] = cx + (a * rx[0] + c * rx[2]) * k; at[1] = h * lensY - (a * uy[0] + b * uy[1] + c * uy[2]) * k; at[2] = k; return abs(at[0]) < 12000 && abs(at[1]) < 12000
    }
    /** Whether hills hide a place from the camera. */
    private fun hidden(x: Float, y: Float, z: Float): Boolean { for (i in 1..9) { val t = i / 10f; val a = eye3[0] + (x - eye3[0]) * t; val b = eye3[1] + (y - eye3[1]) * t; val c = eye3[2] + (z - eye3[2]) * t; if (b < land(a, c) - 0.05f) return true }; return false }
    private fun air(c: Int, d: Float) = blend(c, 0xFFD0906F.toInt(), 1 - exp(-(d / 46f).pow(1.6f)))

    private val f4 = FloatArray(8)
    /** A flat piece with four corners in space, which has to be in front of the camera. */
    private fun sheet(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, a: Int, b: Int): Boolean {
        if (!cam(x0, y0, z0)) return false; f4[0] = at[0]; f4[1] = at[1]; if (!cam(x1, y1, z1)) return false; f4[2] = at[0]; f4[3] = at[1]; if (!cam(x2, y2, z2)) return false; f4[4] = at[0]; f4[5] = at[1]; if (!cam(x3, y3, z3)) return false
        q(f4[0], f4[1], f4[2], f4[3], f4[4], f4[5], at[0], at[1], a, b); return true
    }
    /** A beam of wood or iron between two places, with a lit top and a darker side. */
    private fun beam(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, wide: Float, top: Int, side: Int) {
        if (!cam(ax, ay, az)) return; val x0 = at[0]; val y0 = at[1]; val r0 = at[2] * wide / 2; if (!cam(bx, by, bz)) return; val x1 = at[0]; val y1 = at[1]; val r1 = at[2] * wide / 2; val d = hypot(x1 - x0, y1 - y0) + 1e-3f; var u = -(y1 - y0) / d; var v = (x1 - x0) / d; if (u * 0.6f + v > 0) { u = -u; v = -v }
        q(x0 + u * r0, y0 + v * r0, x1 + u * r1, y1 + v * r1, x1 - u * r1 * 0.1f, y1 - v * r1 * 0.1f, x0 - u * r0 * 0.1f, y0 - v * r0 * 0.1f, blend(top, -1, 0.10f), top); q(x0 - u * r0 * 0.1f, y0 - v * r0 * 0.1f, x1 - u * r1 * 0.1f, y1 - v * r1 * 0.1f, x1 - u * r1, y1 - v * r1, x0 - u * r0, y0 - v * r0, side, blend(side, DARK, 0.3f))
        rim(x0 + u * r0, y0 + v * r0, x1 + u * r1, y1 + v * r1, (x0 + x1) / 2, (y0 + y1) / 2, top); rim(x0 - u * r0, y0 - v * r0, x1 - u * r1, y1 - v * r1, (x0 + x1) / 2, (y0 + y1) / 2, side)
    }

    private val lands = Effect("ride")

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; flare = max(0f, flare - dt * 2.6f); shake = max(0f, shake - dt * 3f); joy = max(0f, joy - dt); flash = max(0f, flash - dt * 4f)
        tempo.step(dt, m.soon) { arrive(it) }
        pace += ((5.6f + 4.0f * m.loud) * (if (tempo.quiet) 0.45f else 1f) - pace) * min(1f, dt * 0.8f); gone += pace * dt; if (gone > 3141.6f) { gone -= 3141.593f; vents.clear(); bits.clear() }
        // A jump: up on one beat and down two beats later
        if (air >= 0) { air += dt / long; hop = 4 * 1.15f * air * (1 - air); if (air >= 1f) { air = -1f; hop = 0f; land1() } }
        val turn = (railX(gone + 0.6f) - railX(gone - 0.6f)) / 1.2f; bank += ((railX(gone + 1.2f) - 2 * railX(gone) + railX(gone - 1.2f)) * 1.6f - bank) * min(1f, dt * 6f)
        val tallNow = h > w; val back = if (tallNow) 5.3f else 4.3f; val z0 = gone - back; val side = railX(gone) * 0.72f + railX(z0) * 0.28f; val ex = side + sin(clock * 0.31f) * 0.55f; val rock = shake * shake * 0.10f
        var ey = max(railY(gone) + (if (tallNow) 2.25f else 1.75f) + hop * 0.55f + 0.12f * sin(clock * 0.43f), land(ex, z0) + 0.7f); ey += rock * sin(clock * 61f)
        lens = if (tallNow) 1.02f else 0.80f; lensY = if (tallNow) 0.50f else 0.47f; aim(ex + rock * sin(clock * 47f), ey, z0, railX(gone + 6f) * 0.8f + railX(gone) * 0.2f, railY(gone + 5f) + 0.55f + hop * 0.35f, gone + 6f)

        val x = lands; x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("eye1", eye3[0], eye3[1], eye3[2]); x.put("up1", uy[0] / lens, uy[1] / lens, uy[2] / lens); x.put("ahead1", fz[0], fz[1], fz[2]); x.put("lens", 0.5f, lensY); x.put("flash", flash)
        // The program measures across the screen in widths, so a longer lens makes its steps smaller
        x.put("right1", rx[0] / lens, 1f, rx[2] / lens)
        pour(); n = 0; if (!give(x)) plain()

        fly(dt); scenery(); cart(turn); front(); light = false; pour()
    }

    /** What every beat brings. */
    private fun arrive(c: Cue) {
        flare = 1f; val z = gone; val x = railX(z); val y = railY(z) + hop
        if (c.n % 16 == 12 && air < 0) { air = 0f; long = tempo.gap * 2; joy = tempo.gap * 2; dust(x, y, z, 26) }
        // The nugget is caught and bursts into gold
        repeat(18) { val a = rnd.nextFloat() * TAU; val v = 0.8f + 2.2f * rnd.nextFloat(); bits += Bit(x, y + 0.95f, z + 0.3f, cos(a) * v, sin(a) * v + 1f, pace * 0.8f + (rnd.nextFloat() - 0.3f) * 2, if (it % 3 == 0) 0xFFFFF6C8.toInt() else 0xFFFFC53A.toInt(), 0.016f + 0.018f * rnd.nextFloat(), 0.5f + 0.5f * rnd.nextFloat(), 0) }
        // The ground answers with fire, first on one side and then on the other
        for (k in 0..(if (c.n % 4 == 0) 1 else 0)) { val s = if ((c.n + k) % 2 == 0) -1 else 1; val vz = gone + 7f + 6f * rnd.nextFloat(); val vx = railX(vz) + s * (1.9f + 2.6f * rnd.nextFloat()); vents += Vent(vx, vz, 0.8f + 0.7f * m.bass) }
        if (c.n % 8 == 0) flash = 1f
    }
    private fun land1() { shake = 1f; flash = 0.8f; dust(railX(gone), railY(gone), gone, 44) }
    private fun dust(x: Float, y: Float, z: Float, k: Int) { repeat(k) { val s = if (it % 2 == 0) -1 else 1; bits += Bit(x + s * 0.30f, y + 0.05f, z - 0.2f, s * (0.4f + 1.8f * rnd.nextFloat()), 0.6f + 2.4f * rnd.nextFloat(), pace * 0.55f * rnd.nextFloat(), if (it % 3 == 0) -1 else 0xFFFFB45A.toInt(), 0.010f + 0.012f * rnd.nextFloat(), 0.35f + 0.5f * rnd.nextFloat(), 0) } }

    private fun fly(dt: Float) {
        for (v in vents) { v.age += dt; if (v.age < 0.55f) repeat(3) { val a = rnd.nextFloat() * TAU; val o = 0.25f + 0.5f * rnd.nextFloat(); bits += Bit(v.x, land(v.x, v.z) + 0.1f, v.z, cos(a) * o, (3.2f + 2.6f * rnd.nextFloat()) * v.big, sin(a) * o, if (rnd.nextFloat() < 0.3f) 0xFFFFF0A0.toInt() else if (rnd.nextBoolean()) 0xFFFFA22A.toInt() else 0xFFFF5A1C.toInt(), 0.012f + 0.020f * rnd.nextFloat() * rnd.nextFloat(), 0.9f + 0.6f * rnd.nextFloat(), 1) } }
        vents.removeAll { it.age > 1.8f || it.z < gone - 5 }
        // Sparks under the wheels, more of them in the bends
        if (air < 0 && rnd.nextFloat() < 0.35f + abs(bank) * 1.4f + m.kick * 0.5f) { val s = if (rnd.nextBoolean()) -1 else 1; bits += Bit(railX(gone) + s * 0.27f, railY(gone) + 0.03f, gone - 0.25f, s * 0.9f * rnd.nextFloat(), 0.5f + 1.3f * rnd.nextFloat(), pace * 0.25f, 0xFFFFD98A.toInt(), 0.009f, 0.25f + 0.25f * rnd.nextFloat(), 0) }
        for (b in bits) { b.age += dt; b.x += b.vx * dt; b.y += b.vy * dt; b.z += b.vz * dt; b.vy -= 5.2f * dt; val g = land(b.x, b.z); if (b.y < g) { b.y = g; b.vy *= -0.3f; b.vx *= 0.5f; b.vz *= 0.5f } }
        bits.removeAll { it.age > it.life || it.z < eye3[2] + 0.2f }; while (bits.size > 420) bits.removeAt(0)
    }

    // ---- Along the way, from far to near

    private fun pick(i: Int, k: Int) = fract(sin(i * 12.9898f + k * 78.233f) * 437.585f)
    private fun missing(z: Float): Boolean { for (c in tempo.cues) if (c.n % 16 == 12 && !c.done) { val a = gone + pace * c.due; if (z > a + 0.55f && z < a + pace * tempo.gap * 2 - 0.5f) return true }; if (air >= 0) { val a = gone - air * long * pace; if (z > a + 0.55f && z < a + long * pace - 0.5f) return true }; return false }

    private fun scenery() {
        val last = 54; val first = floor(eye3[2]).toInt()
        for (i in first + last downTo first) {
            val z = i.toFloat(); val x = railX(z)
            for (k in 0..1) { val a = pick(i, k); val s = if (k == 0) -1 else 1; if (a < 0.42f) { val px = x + s * (2.3f + 7.5f * pick(i, k + 4)); val pz = z + pick(i, k + 6) * 0.8f; if (!hidden(px, land(px, pz) + 0.8f, pz)) palm(px, pz, 1.7f + 1.5f * pick(i, k + 8), i * 2 + k) } else if (a < 0.62f) { val px = x + s * (1.5f + 3.5f * pick(i, k + 4)); if (!hidden(px, land(px, z) + 0.3f, z)) crystals(px, z, i * 2 + k) } else if (a < 0.80f) { val px = x + s * (1.3f + 5f * pick(i, k + 4)); if (!hidden(px, land(px, z) + 0.2f, z)) stone(px, z, 0.16f + 0.34f * pick(i, k + 9), i + k) } }
            for (v in vents) if (floor(v.z).toInt() == i) blaze(v)
            track(i); if (i % 26 == 8 && z > gone + 0.4f) gate(z)
            for (c in tempo.cues) if (!c.done) { val cz = gone + pace * c.due; if (floor(cz).toInt() == i && cz < gone + 50) nugget(cz, c.n) }
            for (b in bits) if (b.kind == 1 && floor(b.z).toInt() == i) drop(b)
        }
        light = false; pour()
    }

    private fun track(i: Int) {
        val wood = blend(0xFF8F6F54.toInt(), 0xFF6A5344.toInt(), pick(i, 31)); val dim = 0xFF43322A.toInt(); val iron = 0xFF7F7470.toInt(); val parts = 3
        for (j in parts - 1 downTo 0) {
            val z = i + j / parts.toFloat(); val z1 = z + 1f / parts; if (z1 < eye3[2] + 0.25f) continue; if (missing(z) || missing(z1)) { if (missing(z) != missing(z1)) { val e = if (missing(z)) z1 else z; for (s in intArrayOf(-1, 1)) barrel(railX(e) + s * 0.62f, railY(e), e) }; continue }
            val x = railX(z); val y = railY(z); val x1 = railX(z1); val y1 = railY(z1); if (depthOf(x, y, z) > 14 && hidden(x, y + 0.05f, z)) continue; val d = depth; val a = air(wood, d); val b = air(dim, d); val zm = (z + z1) / 2; val xm = railX(zm); val ym = railY(zm); val shift = (pick(i * 3 + j, 2) - 0.5f) * 0.10f
            // Posts down to the ground where the track runs high
            val g = land(xm, zm); if (ym - g > 0.35f && j == 1) { for (s in intArrayOf(-1, 1)) beam(xm + s * 0.30f, ym - 0.06f, zm, xm + s * 0.46f, g - 0.1f, zm, 0.085f, a, b); if (ym - g > 0.9f) { beam(xm - 0.40f, g + 0.15f, zm, xm + 0.32f, ym - 0.12f, zm, 0.05f, b, b); beam(xm + 0.40f, g + 0.15f, zm, xm - 0.32f, ym - 0.12f, zm, 0.05f, b, b) } }
            // The sleeper: its top, and the end that faces us
            sheet(xm - 0.44f + shift, ym, zm + 0.07f, xm + 0.44f + shift, ym, zm + 0.07f, xm + 0.44f + shift, ym, zm - 0.07f, xm - 0.44f + shift, ym, zm - 0.07f, a, blend(a, b, 0.25f)); sheet(xm - 0.44f + shift, ym, zm - 0.07f, xm + 0.44f + shift, ym, zm - 0.07f, xm + 0.44f + shift, ym - 0.06f, zm - 0.07f, xm - 0.44f + shift, ym - 0.06f, zm - 0.07f, b, blend(b, DARK, 0.3f))
            // Grain in the wood of the nearest ones
            if (d < 7f) for (g in 0..2) { val o = -0.045f + 0.045f * g; sheet(xm - 0.42f + shift, ym + 0.002f, zm + o + 0.008f, xm + 0.42f + shift, ym + 0.002f, zm + o + 0.008f * pick(i, g + 50), xm + 0.42f + shift, ym + 0.002f, zm + o, xm - 0.42f + shift, ym + 0.002f, zm + o - 0.006f, fade(b, 0.55f), fade(b, 0.35f)) }
            for (s in intArrayOf(-1, 1)) { val r = 0.27f * s; val c = air(iron, d); sheet(x + r - 0.025f, y + 0.055f, z, x + r + 0.025f, y + 0.055f, z, x1 + r + 0.025f, y1 + 0.055f, z1, x1 + r - 0.025f, y1 + 0.055f, z1, blend(c, -1, 0.35f + 0.4f * m.kick), blend(c, -1, 0.35f + 0.4f * m.kick)); val o = r - 0.025f * s; sheet(x + o, y + 0.055f, z, x1 + o, y1 + 0.055f, z1, x1 + o, y1, z1, x + o, y, z, blend(c, DARK, 0.35f), blend(c, DARK, 0.55f)) }
        }
    }
    private fun depthOf(x: Float, y: Float, z: Float): Float { cam(x, y, z); return depth }

    private fun barrel(x: Float, y: Float, z: Float) { if (!cam(x, y + 0.17f, z)) return; val k = at[2]; val sx = at[0]; val sy = at[1]; val r = 0.15f * k; for (j in 0..3) { val a = sy + r * (1.15f - j * 0.575f); val c = if (j % 2 == 0) 0xFFF2A21E.toInt() else 0xFF2A1E26.toInt(); q(sx - r, a - r * 0.575f, sx, a - r * 0.575f + r * 0.12f, sx, a + r * 0.12f, sx - r, a, blend(c, DARK, 0.05f), blend(c, DARK, 0.15f)); q(sx, a - r * 0.575f + r * 0.12f, sx + r, a - r * 0.575f, sx + r, a, sx, a + r * 0.12f, c, blend(c, DARK, 0.35f)) }; oval(sx, sy - r * 1.15f, r, r * 0.28f, 0f, 0xFF5A3A2A.toInt(), 0xFF2A1E26.toInt(), 0f) }

    private fun gate(z: Float) {
        val x = railX(z); val y = railY(z); if (hidden(x, y + 1.5f, z)) return; depthOf(x, y, z); val a = air(0xFFB9763F.toInt(), depth); val b = air(0xFF6E3D25.toInt(), depth); val dark = air(0xFF2B1C26.toInt(), depth); val gold = air(0xFFF5A623.toInt(), depth)
        for (s in intArrayOf(-1, 1)) { val px = x + s * 1.05f; beam(px, land(px, z) - 0.1f, z, px, y + 2.15f, z, 0.17f, a, b); for (j in 0..4) beam(px, y + 0.35f + j * 0.13f, z - 0.01f, px, y + 0.48f + j * 0.13f, z - 0.01f, 0.19f, if (j % 2 == 0) gold else dark, if (j % 2 == 0) blend(gold, DARK, 0.4f) else dark); beam(px, y + 1.65f, z, px - s * 0.45f, y + 2.10f, z, 0.10f, a, b) }
        beam(x - 1.35f, y + 2.18f, z, x + 1.35f, y + 2.18f, z, 0.19f, a, b)
        // Lanterns that swing, and flare with the beat
        for (s in intArrayOf(-1, 1)) if (cam(x + s * 0.72f + 0.05f * sin(clock * 2.3f + s), y + 1.72f, z)) { val k = at[2]; val sx = at[0]; val sy = at[1]; bar(sx, sy - 0.32f * k, sx, sy - 0.12f * k, max(1f, 0.02f * k), dark); light = true; glow(sx, sy, k * (0.55f + 0.35f * flare), 0xFFFFB84A.toInt(), 0.45f + 0.45f * flare); light = false; q(sx - 0.08f * k, sy - 0.11f * k, sx + 0.08f * k, sy - 0.11f * k, sx + 0.10f * k, sy + 0.11f * k, sx - 0.10f * k, sy + 0.11f * k, 0xFFFFF3C4.toInt(), 0xFFFFC24E.toInt()); bar(sx - 0.10f * k, sy - 0.12f * k, sx + 0.10f * k, sy - 0.12f * k, max(1f, 0.03f * k), dark) }
    }

    /** A palm whose crown nods with the music. */
    private fun palm(x: Float, z: Float, tall: Float, i: Int) {
        val y = land(x, z); val lean = (pick(i, 11) - 0.5f) * 0.9f; val sway = 0.05f * sin(clock * 1.5f + i) + 0.07f * m.kick * (if (i % 2 == 0) 1 else -1); depthOf(x, y, z); val d = depth; if (d < 2.4f) return; val bark = air(0xFF84694F.toInt(), d); val shade = air(0xFF3A2B28.toInt(), d); val k0 = 6
        for (j in 0 until k0) { val a = j / k0.toFloat(); val b = (j + 1f) / k0; beam(x + (lean + sway) * a * a, y + tall * a, z, x + (lean + sway) * b * b, y + tall * b, z, 0.17f - 0.07f * a, bark, shade) }
        val tx1 = x + lean + sway; val ty1 = y + tall; val leaf = air(0xFF557A34.toInt(), d); val deep = air(0xFF1C3620.toInt(), d); val sun = air(0xFFB2B45A.toInt(), d); val long = 0.80f + 0.25f * pick(i, 12); val fronds = if (d > 26) 6 else 9
        for (f in 0 until fronds) {
            val a = f * TAU / fronds + i; val ca = cos(a); val sa = sin(a); val lift = 0.42f + 0.10f * sin(clock * 2.1f + f + i) + 0.10f * m.kick; var ox = 0f; var oy = 0f; var or = 0f; var ok = false; val lit = 0.5f - 0.5f * ca; val up = blend(leaf, sun, 0.15f + 0.55f * lit); val steps = if (d > 26) 4 else 6
            for (j in 0..steps) { val t = j / steps.toFloat(); val r = long * t; val yy = ty1 + lift * sin(t * 2.6f) * long * 0.62f - t * t * 0.55f * long; val now = cam(tx1 + ca * r, yy, z + sa * r); val sx = at[0]; val sy = at[1]; val wide = 0.17f * at[2] * sin(PI.toFloat() * (0.10f + 0.88f * t)); if (ok && now) { q(ox, oy, sx, sy, sx, sy + wide, ox, oy + or, up, blend(deep, leaf, 0.35f)); q(ox, oy, sx, sy, sx, sy - wide * 0.42f, ox, oy - or * 0.42f, up, sun); if (d < 16) for (g in 1..2) { val u = g / 3f; val px = mixed(ox, sx, u); val py = mixed(oy, sy, u); val pr = mixed(or, wide, u); tri2(px, py + pr * 0.9f, px + (sx - ox) * 0.45f, py + pr * 0.95f, px + (sx - ox) * 0.42f, py + pr * 1.7f, deep) } }; ox = sx; oy = sy; or = wide; ok = now }
        }
        if (cam(tx1, ty1 - 0.06f, z)) { val k = at[2] * 0.055f; for (c in 0..2) oval(at[0] + (c - 1) * k * 1.5f, at[1] + (c % 2) * k, k, k, 0f, air(0xFF8A5638.toInt(), d), air(0xFF43252A.toInt(), d)) }
    }
    private fun tri2(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, c: Int) = q(ax, ay, ax, ay, bx, by, x, y, c, c)

    /** Crystals that light up with their own note. */
    private fun crystals(x: Float, z: Float, i: Int) {
        val y = land(x, z); val c = tone(pick(i, 3)); val l = m.level(pick(i, 5)); depthOf(x, y, z); val d = depth; if (d < 0.8f) return; val near = air(c, d * 0.7f); if (cam(x, y + 0.2f, z)) { light = true; glow(at[0], at[1], at[2] * (0.6f + 0.4f * l), c, 0.16f + 0.45f * l); light = false }
        for (k in 0 until 5) { val a = k * 1.26f + i; val o = 0.17f * (if (k == 0) 0f else 1f); val tall = (0.62f - 0.09f * k) * (0.8f + 0.5f * pick(i, k + 20)); val lx = cos(a) * o; val lean = lx * 1.6f; if (!cam(x + lx, y - 0.05f, z)) continue; val x0 = at[0]; val y0 = at[1]; val r = at[2] * (0.085f - 0.008f * k); if (!cam(x + lx + lean, y + tall, z)) continue; val x1 = at[0]; val y1 = at[1]; val mx = mixed(x0, x1, 0.72f); val my = mixed(y0, y1, 0.72f)
            val a1 = blend(blend(DARK, near, 0.62f + 0.38f * l), -1, 0.05f); val a2 = blend(near, -1, 0.30f + 0.55f * l); q(x0 - r, y0, mx - r, my, mx - r * 0.15f, my + r * 0.3f, x0 - r * 0.15f, y0 + r * 0.3f, a2, near); q(x0 - r * 0.15f, y0 + r * 0.3f, mx - r * 0.15f, my + r * 0.3f, mx + r, my, x0 + r, y0, near, a1); q(mx - r, my, x1, y1, x1, y1, mx - r * 0.15f, my + r * 0.3f, blend(a2, -1, 0.4f), a2); q(mx - r * 0.15f, my + r * 0.3f, x1, y1, x1, y1, mx + r, my, a2, near) }
    }
    private fun stone(x: Float, z: Float, r: Float, i: Int) { val y = land(x, z); if (!cam(x, y + r * 0.4f, z) || depth < 0.8f) return; val k = at[2] * r; val sx = at[0]; val sy = at[1]; val top = air(0xFFA97C62.toInt(), depth); val mid = air(0xFF5B433C.toInt(), depth); val low = air(0xFF241A1C.toInt(), depth); val lean = pick(i, 33) - 0.5f; oval(sx, sy, k * 1.02f, k * 0.70f, lean, mid, low)
        // A worn boulder: a lit shoulder, a dark foot, and cracks
        oval(sx - k * 0.26f, sy - k * 0.22f, k * 0.55f, k * 0.32f, lean, top, mid, 0f); oval(sx + k * 0.42f, sy + k * 0.10f, k * 0.40f, k * 0.34f, lean + 0.5f, blend(mid, low, 0.4f), low)
        if (k > 14f) for (j in 0..3) { val a = pick(i, j + 40) * TAU; val x0 = sx + cos(a) * k * 0.2f; val y0 = sy + sin(a) * k * 0.14f; val a1 = a + pick(i, j + 50) - 0.5f; bar(x0, y0, x0 + cos(a1) * k * 0.5f, y0 + sin(a1) * k * 0.32f, max(1f, k * 0.022f), fade(low, 0.7f)) }
    }

    /** Fire from the ground: a column of flame that rises on the beat and sinks again. */
    private fun blaze(v: Vent) {
        val y = land(v.x, v.z); if (hidden(v.x, y + 0.7f, v.z) || !cam(v.x, y, v.z)) return; val sx = at[0]; val sy = at[1]; val k = at[2]; val up = smooth(v.age / 0.13f) * (1 - smooth((v.age - 0.45f) / 1.2f)); val tall = 2.6f * v.big * up * k; light = true; glow(sx, sy - tall * 0.3f, k * 2.3f * (0.4f + up), 0xFFFF6A1E.toInt(), 0.55f * up); light = false
        // Five tongues of different height, each with a red skin, an orange body and a pale heart
        for (layer in 0..2) for (g in 0 until 5) {
            val o = (g - 2) * 0.17f; val part = (1f - 0.30f * abs(g - 2)) * (0.72f + 0.28f * sin(clock * (7f + g) + g * 2.1f + v.x)); val wide = (0.24f - 0.07f * layer) * k * (0.5f + 0.5f * up); val c = intArrayOf(0xFFF0380E.toInt(), 0xFFFF8F1C.toInt(), 0xFFFFEFA0.toInt())[layer]; val hi = tall * part * (1f - 0.24f * layer); var ox = sx + o * k; var oy = sy; var or = wide * 0.8f
            for (j in 1..8) { val t = j / 8f; val x = sx + o * k * (1 - 0.5f * t) + sin(clock * 8f - t * 6f + g * 1.7f + v.x) * k * 0.13f * t; val yy = sy - hi * t; val r = wide * max(0f, sin(PI.toFloat() * min(1f, 0.32f + 0.68f * t))).pow(0.8f); val a = fade(c, 0.85f * (1 - t * 0.6f) * min(1f, j * 0.34f)); val b = fade(c, 0f); q(ox, oy, x, yy, x - r, yy, ox - or, oy, a, b); q(ox, oy, x, yy, x + r, yy, ox + or, oy, a, b); ox = x; oy = yy; or = r }
        }
    }
    private fun drop(b: Bit) { if (!cam(b.x, b.y, b.z)) return; val sx = at[0]; val sy = at[1]; val k = at[2] * b.r; val on = min(1f, (1 - b.age / b.life) * 2); if (!cam(b.x - b.vx * 0.05f, b.y - b.vy * 0.05f, b.z - b.vz * 0.05f)) return; light = true; glow(sx, sy, max(2f, k * 4.5f), b.c, 0.34f * on); light = false; bar(sx, sy, at[0], at[1], max(1.4f, k * 1.7f), fade(b.c, on)); oval(sx, sy, max(0.9f, k), max(0.9f, k), 0f, fade(blend(b.c, 0xFFFFF3B0.toInt(), 0.6f), on), fade(b.c, on)) }

    /** Gold that hangs over the track exactly where the cart will be on the beat. */
    private fun nugget(z: Float, i: Int) {
        val x = railX(z); val jump = i % 16; val lift = if (jump == 13) 1.1f else 0f; val y = railY(z) + 0.95f + lift + 0.05f * sin(clock * 3f + i); if (hidden(x, y, z) || !cam(x, y, z)) return; val sx = at[0]; val sy = at[1]; val r = at[2] * 0.15f; val d = depth; light = true; glow(sx, sy, r * 3.6f, 0xFFFFB92E.toInt(), 0.40f + 0.3f * m.kick); light = false; val a0 = clock * 2.6f + i; val p0 = 6
        for (j in 0 until p0) { val a = a0 + j * TAU / p0; val b = a + TAU / p0; if (sin((a + b) / 2) > 0.25f) continue; val ax = sx + cos(a) * r; val bx = sx + cos(b) * r; val face = -sin((a + b) / 2); val c = blend(0xFFB8700E.toInt(), 0xFFFFD84F.toInt(), 0.25f + 0.75f * face); val g = blend(c, -1, (max(0f, cos((a + b) / 2 + 2.2f)).pow(6)) * 0.8f); q(ax, sy - r * 0.45f, bx, sy - r * 0.45f, bx, sy + r * 0.45f, ax, sy + r * 0.45f, g, c); q(ax, sy - r * 0.45f, bx, sy - r * 0.45f, sx + cos(b) * r * 0.45f, sy - r, sx + cos(a) * r * 0.45f, sy - r, blend(g, -1, 0.25f), blend(g, -1, 0.5f)); q(ax, sy + r * 0.45f, bx, sy + r * 0.45f, sx + cos(b) * r * 0.45f, sy + r, sx + cos(a) * r * 0.45f, sy + r, c, 0xFF8A4E0C.toInt()) }
        val t = fract(clock * 0.9f + i * 0.37f); if (d < 30 && t < 0.4f) { val o = sin(t / 0.4f * PI.toFloat()); light = true; for (s in 0..1) { val u = if (s == 0) r * 1.1f * o else 0f; val v = if (s == 0) 0f else r * 1.1f * o; bar(sx - r * 0.35f - u, sy - r * 0.45f - v, sx - r * 0.35f + u, sy - r * 0.45f + v, max(1f, r * 0.10f), -1) }; light = false }
    }

    // ---- The cart and its driver, seen from behind

    private fun cart(turn: Float) {
        val z = gone; val x = railX(z); val y = railY(z) + hop; val slope = (railY(z + 0.5f) - railY(z - 0.5f)) + (if (air >= 0) (1 - 2 * air) * 0.55f else 0f); val lean = (bank * 0.30f).coerceIn(-0.35f, 0.35f); val cl = cos(lean); val sl = sin(lean); val jolt = 0.012f * sin(clock * 31f) * (if (air >= 0) 0f else 1f) + 0.03f * m.kick
        // The cart's own space: a to the right, b up, c forwards
        fun pt(a: Float, b: Float, c: Float): Boolean { val a1 = a * cl + b * sl; val b1 = -a * sl + b * cl; return cam(x + a1 + c * turn, y + 0.07f + jolt + b1 + c * slope, z + c) }
        val v = FloatArray(16)
        fun corner(i: Int, a: Float, b: Float, c: Float) { pt(a, b, c); v[i * 2] = at[0]; v[i * 2 + 1] = at[1] }
        fun side(a: Int, b: Int, c: Int, d: Int, top: Int, low: Int) = q(v[a * 2], v[a * 2 + 1], v[b * 2], v[b * 2 + 1], v[c * 2], v[c * 2 + 1], v[d * 2], v[d * 2 + 1], top, low)
        // Its shadow on the track
        if (cam(x, railY(z) + 0.02f, z)) oval(at[0], at[1], at[2] * 0.42f, at[2] * 0.12f, 0f, 0x90000000.toInt(), 0, 0f)
        for (s in intArrayOf(-1, 1)) for (c in floatArrayOf(0.28f, -0.28f)) if (pt(s * 0.27f, 0.02f, c)) { val r = at[2] * 0.105f; val wx = at[0]; val wy = at[1]; oval(wx, wy, r * 0.45f, r, 0f, 0xFF5B5566.toInt(), 0xFF201A28.toInt(), 0f); val a = -gone * 9f; bar(wx - cos(a) * r * 0.3f, wy - sin(a) * r * 0.7f, wx + cos(a) * r * 0.3f, wy + sin(a) * r * 0.7f, max(1f, r * 0.12f), 0xFFB9AFC2.toInt()) }
        val wood = 0xFF99714C.toInt(); val dim = 0xFF573B29.toInt(); val dark = 0xFF241917.toInt()
        // Front and inside first, then the driver, then the back towards us
        corner(0, -0.36f, 0.50f, -0.42f); corner(1, 0.36f, 0.50f, -0.42f); corner(2, 0.36f, 0.50f, 0.42f); corner(3, -0.36f, 0.50f, 0.42f); corner(4, -0.27f, 0.08f, -0.34f); corner(5, 0.27f, 0.08f, -0.34f); corner(6, 0.27f, 0.08f, 0.34f); corner(7, -0.27f, 0.08f, 0.34f)
        side(0, 1, 2, 3, dark, blend(dark, DARK, 0.4f)); side(3, 2, 6, 7, dim, dark); pour()
        if (pt(0f, 0.52f, 0.55f)) { light = true; val gx = at[0]; val gy = at[1]; glow(gx, gy, at[2] * 0.7f, 0xFFFFD88A.toInt(), 0.30f + 0.3f * flare); light = false }
        rider({ a, b, c -> pt(a, b, c) }, lean)
        side(0, 3, 7, 4, blend(wood, dim, 0.5f), dark); side(1, 2, 6, 5, blend(wood, dim, 0.3f), dark)
        for (j in 0..2) { val a = j / 3f; val b = (j + 1f) / 3f; val c = if (j == 1) blend(wood, dim, 0.18f) else wood
            fun mx(p: Int, o: Int, t: Float) = mixed(v[p * 2], v[o * 2], t)
            fun my(p: Int, o: Int, t: Float) = mixed(v[p * 2 + 1], v[o * 2 + 1], t)
            q(mx(0, 4, a), my(0, 4, a), mx(1, 5, a), my(1, 5, a), mx(1, 5, b - 0.03f), my(1, 5, b - 0.03f), mx(0, 4, b - 0.03f), my(0, 4, b - 0.03f), blend(c, -1, 0.10f + 0.10f * flare), blend(c, dim, 0.35f)); q(mx(0, 4, b - 0.03f), my(0, 4, b - 0.03f), mx(1, 5, b - 0.03f), my(1, 5, b - 0.03f), mx(1, 5, b), my(1, 5, b), mx(0, 4, b), my(0, 4, b), dark, dark) }
        val k = hypot(v[2] - v[0], v[3] - v[1]) / 0.72f
        for (t in floatArrayOf(0.10f, 0.90f)) bar(mixed(v[0], v[2], t), mixed(v[1], v[3], t), mixed(v[8], v[10], t), mixed(v[9], v[11], t), k * 0.055f, 0xFF5E5654.toInt()); for (t in floatArrayOf(0.10f, 0.90f)) for (u0 in floatArrayOf(0.15f, 0.5f, 0.85f)) oval(mixed(mixed(v[0], v[2], t), mixed(v[8], v[10], t), u0), mixed(mixed(v[1], v[3], t), mixed(v[9], v[11], t), u0), k * 0.017f, k * 0.017f, 0f, 0xFFC9BDAE.toInt(), 0xFF6E625E.toInt(), 0f)
        bar(v[0], v[1], v[2], v[3], k * 0.042f, 0xFF8D817B.toInt()); bar(v[0], v[1], v[6], v[7], k * 0.030f, 0xFF6B615D.toInt()); bar(v[2], v[3], v[4], v[5], k * 0.030f, 0xFF6B615D.toInt())
        // Two red lamps at the back that brighten with the beat
        for (s in intArrayOf(-1, 1)) if (pt(s * 0.17f, 0.24f, -0.40f)) { light = true; glow(at[0], at[1], at[2] * (0.14f + 0.16f * flare), 0xFFFF4A2A.toInt(), 0.45f + 0.5f * flare); light = false; oval(at[0], at[1], at[2] * 0.030f, at[2] * 0.030f, 0f, 0xFFFFE0B0.toInt(), 0xFFFF4A2A.toInt()) }
        pour()
    }

    /**
     * A round, furry part of a body: tufts that lie downwards over a shaded shape, with single hairs over the edge.
     * [rx] and [ry] are its size in pixels, [top] its colour in the light and [low] in the shade.
     */
    private fun fur(x: Float, y: Float, rx: Float, ry: Float, lean: Float, top: Int, low: Int, seed: Int) {
        oval(x, y, rx, ry, lean, top, low); if (rx < 5f) return; val c = cos(lean); val s1 = sin(lean); val many = (rx * 2.2f).toInt().coerceIn(24, 110)
        fun hair(a: Float, b: Float, u: Float, v: Float, long: Float, wide: Float, ink: Int, on: Float) { val x0 = x + (a * c - b * s1) * 1f; val y0 = y + a * s1 + b * c; val d = hypot(u, v) + 1e-4f; val ux = (u * c - v * s1) / d; val uy1 = (u * s1 + v * c) / d; val x1 = x0 + ux * long; val y1 = y0 + uy1 * long; q(x0 - uy1 * wide, y0 + ux * wide, x0 + uy1 * wide, y0 - ux * wide, x1, y1, x1, y1, fade(ink, on), fade(ink, on * 0.25f)) }
        // The sun stands ahead and to the left, so that side is lit
        for (i in 0 until many * 2) { val r = sqrt(pick(seed, i + 40)); val t = pick(seed + 3, i + 90) * TAU; val a = cos(t) * r * 0.93f; val b = sin(t) * r * 0.90f; val lit = (0.55f - 0.45f * a - 0.45f * b + 0.45f * (pick(seed, i + 7) - 0.5f)).coerceIn(0f, 1f); hair(a * rx, b * ry - ry * 0.05f, a * 0.45f, 1f, ry * (0.14f + 0.10f * pick(seed, i + 13)), rx * 0.018f, blend(low, top, lit), 0.75f) }
        for (i in 0 until many) { val t = (i + pick(seed, i)) * TAU / many; val a = cos(t); val b = sin(t); val lit = (0.62f - 0.5f * a - 0.45f * b).coerceIn(0f, 1f); hair(a * rx * 0.96f, b * ry * 0.96f, a + 0.25f * (pick(seed, i + 5) - 0.5f), b + 0.55f, rx * (0.05f + 0.07f * pick(seed, i + 21)), rx * 0.016f, blend(blend(low, top, lit), 0xFFFFC48A.toInt(), 0.35f * lit), 0.85f) }
        pour()
    }

    /** The panda from behind: broad back, black band over the shoulders, both forelegs on the rim of the cart. */
    private fun rider(pt: (Float, Float, Float) -> Boolean, lean: Float) {
        val white = 0xFFE9DFCF.toInt(); val grey = 0xFF7A6A66.toInt(); val black = 0xFF3A3130.toInt(); val deep = 0xFF0D0B0E.toInt(); val yell = smooth(joy * 5f); val nod = 0.022f * m.kick + 0.008f * sin(clock * 2.3f); val turn = lean * 1.3f
        if (!pt(0f, 0.50f, 0f)) return; val k = at[2]; val bx = at[0]; val by = at[1]
        // Its forelegs hold on in front, and are thrown up when it flies
        for (s in intArrayOf(-1, 1)) { val wave = 0.05f * sin(clock * 15f + s) * yell; pt(s * 0.175f, 0.70f, 0.02f); val ax = at[0]; val ay = at[1]; pt(s * (0.285f + 0.02f * yell), mixed(0.60f, 0.92f, yell), 0.12f); val ex = at[0]; val ey = at[1]; pt(s * (0.30f + wave), mixed(0.52f, 1.13f, yell), 0.30f); val hx = at[0]; val hy = at[1]; limb(ax, ay, ex, ey, hx, hy, k * 0.085f, k * 0.062f, black, deep); fur(mixed(ax, ex, 0.6f), mixed(ay, ey, 0.6f), k * 0.074f, k * 0.092f, s * -0.4f, black, deep, 60 + s); fur(hx, hy, k * 0.062f, k * 0.058f, 0f, black, deep, 70 + s) }
        fur(bx, by, k * 0.255f, k * 0.245f, lean, white, grey, 11)
        pt(0f, 0.655f, 0.01f); fur(at[0], at[1], k * 0.236f, k * 0.150f, lean, black, deep, 23)
        // The head, turned a little into the bend
        pt(0.05f * turn, 0.875f - nod, 0.05f); val hx = at[0]; val hy = at[1]; val hl = lean * 1.2f; val c = cos(hl); val s1 = sin(hl)
        fun ex(a: Float, b: Float) = hx + (a * c + b * s1) * k
        fun ey(a: Float, b: Float) = hy + (a * s1 - b * c) * k
        val flick = 0.012f * m.snap; for (s in intArrayOf(-1, 1)) fur(ex(s * 0.142f, 0.128f + flick), ey(s * 0.142f, 0.128f + flick), k * 0.052f, k * 0.054f, hl + s * 0.3f, black, deep, 80 + s)
        fur(hx, hy, k * 0.190f, k * 0.160f, hl, white, grey, 37)
        // The last light of the sun runs round its left side
        light = true; for (j in 0 until 14) { val a = PI.toFloat() * (0.62f + 0.62f * j / 14f); glow(ex(cos(a) * 0.185f, sin(a) * 0.155f), ey(cos(a) * 0.185f, sin(a) * 0.155f), k * 0.035f, 0xFFFFA860.toInt(), 0.16f + 0.14f * flare) }; light = false; pour()
    }

    /** What is between us and the cart: sparks, embers and, when it is fast, the wind. */
    private fun front() {
        light = true; for (b in bits) if (b.kind == 0) { if (!cam(b.x, b.y, b.z)) continue; val sx = at[0]; val sy = at[1]; val k = at[2] * b.r; val on = min(1f, (1 - b.age / b.life) * 1.8f); if (cam(b.x - b.vx * 0.045f, b.y - b.vy * 0.045f, b.z - (b.vz - pace) * 0.02f)) streak(sx, sy, at[0], at[1], max(0.9f, k), b.c, on) }
        for (i in 0 until 60) { val z = eye3[2] + 0.8f + fract(i * 0.618f - gone / 16f) * 16f; val x = railX(z) + (fract(i * 0.377f) - 0.5f) * 11f + 0.5f * sin(clock * 0.8f + i); val y = land(x, z) + fract(i * 0.733f + clock * 0.11f) * 4.5f; if (!cam(x, y, z)) continue; val on = 0.35f + 0.65f * m.level(fract(i * 0.29f)); val c = if (i % 3 == 0) 0xFFFFE08A.toInt() else 0xFFFF8A3A.toInt(); val k = at[2]; glow(at[0], at[1], max(2f, k * 0.045f), c, on * 0.8f) }
        // Leaves of light rush past when the music is loud
        val fast = ((pace - 7.4f) / 2.2f).coerceIn(0f, 1f); if (fast > 0.02f) for (i in 0 until 26) { val a = i * 2.4f; val t = fract(clock * 1.9f + i * 0.377f); val r = far * (0.30f + 0.75f * t); bar(cx + cos(a) * r, h * lensY + sin(a) * r, cx + cos(a) * r * 1.09f, h * lensY + sin(a) * r * 1.09f, max(1f, s * 0.003f * t), fade(-1, 0.32f * fast * t)) }
        light = false; pour()
    }

    /** A simpler land for devices that cannot work out the full one. */
    private fun plain() {
        q(0f, 0f, w, 0f, w, h * 0.32f, 0f, h * 0.32f, 0xFF3A2468.toInt(), 0xFFB35C93.toInt()); q(0f, h * 0.32f, w, h * 0.32f, w, h, 0f, h, 0xFFB35C93.toInt(), 0xFFFFC088.toInt()); pour()
        val rows = 46; val cols = 26; val xs = FloatArray((cols + 1) * 2); val ys = FloatArray((cols + 1) * 2); val cs = IntArray((cols + 1) * 2)
        n = 0; for (r in rows downTo 0) { val z = eye3[2] + 0.5f + 50f * (r / rows.toFloat()).pow(1.8f); val a = (r % 2) * (cols + 1); val b = ((r + 1) % 2) * (cols + 1); for (c in 0..cols) { val x = railX(z) + (c / cols.toFloat() * 2 - 1).let { it * abs(it) } * min(30f, 2.5f + 1.3f * (z - eye3[2])); val y = land(x, z); cam(x, y, z); xs[a + c] = at[0]; ys[a + c] = at[1]; val v = 1 - (abs(sin(x * 1.3f + sin(z * 0.9f)) + sin(z * 1.1f + x * 0.4f)) * 2.4f).coerceAtMost(1f); val g = sin(x * 0.5f + z * 0.23f) > 0.45f; cs[a + c] = air(blend(if (g) 0xFF2F6B3A.toInt() else 0xFF4A2638.toInt(), 0xFFFF9A2E.toInt(), if (g) 0f else v * (0.6f + 0.4f * m.kick)), z - eye3[2]) }
            if (r < rows) for (c in 0 until cols) { tri(xs[a + c], ys[a + c], xs[a + c + 1], ys[a + c + 1], xs[b + c + 1], ys[b + c + 1], cs[a + c], cs[a + c + 1], cs[b + c + 1]); tri(xs[a + c], ys[a + c], xs[b + c + 1], ys[b + c + 1], xs[b + c], ys[b + c], cs[a + c], cs[b + c + 1], cs[b + c]) } }
        paint()
    }
}
