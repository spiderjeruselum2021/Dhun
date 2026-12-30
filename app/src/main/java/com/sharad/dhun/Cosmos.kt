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

/* Physics on a large scale: a pendulum that paints, clocks round a black hole, and a warp drive. */

/** A bucket with holes in it swings over a black canvas and spins as it goes. What it leaves behind is a picture of its two movements at once. */
class PaintStage(private val rnd: Random) : Space() {
    /** Paint that is already on the canvas. It is worked out once and then only drawn again. */
    private class Sheet { val xy = FloatArray(24000); val ink = IntArray(12000); var n = 0 }
    private val sheets = ArrayList<Sheet>()
    private var seenW = 0f; private var seenH = 0f
    private val holes = 9
    private var stage = 0; private var clock = 0f; private var age = 0f; private var swing = 0f; private var spin = 0f; private var wipe = 0f
    private var long = 1f; private var wide = 0.7f; private var slant = 0f; private var shrink = 0.9f; private var turns = 11f; private var way = 1f; private var pail = 0.3f; private var part = 0f
    private val tempo = Tempo(0.6f); private var splash = 0f
    private val lastX = FloatArray(holes + 1); private val lastY = FloatArray(holes + 1); private val lastU = FloatArray(holes + 1); private val lastV = FloatArray(holes + 1); private val lastR = FloatArray(holes + 1); private val flow = FloatArray(holes + 1); private var fresh = true
    private class Drop(var x: Float, var y: Float, var z: Float, val vx: Float, val vy: Float, var vz: Float, val c: Int, val r: Float)
    private val drops = ArrayList<Drop>()
    private var pigments = IntArray(holes)
    /** The middle line of the paint of every hole, five numbers to a piece: from, to, and how thick. The living light is drawn along it. */
    private val veins = Array(holes) { FloatArray(5 * 900) }; private val veinN = IntArray(holes)
    private val jets = 64; private val jetNow = FloatArray(64); private val jetTop = FloatArray(64); private val jetFall = FloatArray(64); private val pulse = FloatArray(holes)

    private var ux = 1f; private var uy = 1f; private var lean = 0f
    /** From the canvas, or a place above it, to the screen. The canvas leans back a little. */
    private fun board(x: Float, y: Float, up: Float): FloatArray {
        val cl = cos(lean); val sl = sin(lean); val y1 = y * cl + up * sl; val d = -y * sl + up * cl; val k = 5.2f / (5.2f - d); at[0] = cx + x * unit * k; at[1] = midY - y1 * unit * k; at[2] = k; return at
    }
    private fun add(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, dx: Float, dy: Float, a: Int, b: Int) {
        var t = sheets.lastOrNull(); if (t == null || t.n + 12 > t.xy.size) { t = Sheet(); sheets += t }
        val i = t.n / 2; val o = t.xy; val n = t.n; t.ink[i] = a; t.ink[i + 1] = a; t.ink[i + 2] = b; t.ink[i + 3] = a; t.ink[i + 4] = b; t.ink[i + 5] = b
        o[n] = ax; o[n + 1] = ay; o[n + 2] = bx; o[n + 3] = by; o[n + 4] = x; o[n + 5] = y; o[n + 6] = ax; o[n + 7] = ay; o[n + 8] = x; o[n + 9] = y; o[n + 10] = dx; o[n + 11] = dy; t.n += 12
    }

    private fun begin1() {
        // A new picture: another orbit, another number of turns, another bucket
        sheets.clear(); veinN.fill(0); stage = 0; age = 0f; swing = rnd.nextFloat() * TAU; spin = 0f; fresh = true; long = 0.92f + 0.10f * rnd.nextFloat(); wide = 0.44f + 0.14f * rnd.nextFloat(); slant = (rnd.nextFloat() - 0.5f) * 0.35f; shrink = 0.80f + 0.12f * rnd.nextFloat(); turns = 3.6f + 2.2f * rnd.nextFloat(); way = if (rnd.nextBoolean()) 1f else -1f; pail = 0.21f + 0.06f * rnd.nextFloat(); part = 0f
        for (i in 0 until holes) { val q = i / (holes - 1f); pigments[i] = vivid(when (i % 3) { 0 -> tone(q); 1 -> blend(tone(fract(q + 0.33f)), -1, 0.22f); else -> tone(fract(q + 0.62f)) }) }
    }

    /** The same colour with nothing grey in it. */
    private fun vivid(c: Int): Int { val a = c shr 16 and 255; val b = c shr 8 and 255; val d = c and 255; val top = max(a, max(b, d)); val low = min(a, min(b, d)) * 0.55f; val k = 255f / max(1f, top - low); return 0xFF000000.toInt() or (((a - low) * k).toInt().coerceIn(0, 255) shl 16) or (((b - low) * k).toInt().coerceIn(0, 255) shl 8) or ((d - low) * k).toInt().coerceIn(0, 255) }

    /** Where the bucket hangs after [a] radians of its swing. */
    private fun hang(a: Float, o: FloatArray) { val k = shrink.toDouble().pow((a / TAU).toDouble()).toFloat(); val x = cos(a) * long * k; val y = sin(a) * wide * k; val t = slant + a * 0.045f; val c = cos(t); val s = sin(t); val r = if (h > w) 1 else 0; val px = x * c - y * s; val py = x * s + y * c; o[0] = (if (r == 1) py else px) * ux; o[1] = (if (r == 1) px else py) * uy }
    private val here = FloatArray(2); private val sunk = FloatArray(2)

    /** One short piece of a stream landing: dark at its edges, with a wet shine along the side that faces the lamp. */
    private fun lay(i: Int, x: Float, y: Float, r: Float, c: Int) {
        board(x, y, 0f); val sx = at[0]; val sy = at[1]; val k = at[2] * unit * r; val px = lastX[i]; val py = lastY[i]; val dx = sx - px; val dy = sy - py; val d = hypot(dx, dy)
        if (fresh || d < 0.8f) { if (fresh) { lastX[i] = sx; lastY[i] = sy; lastU[i] = 0f; lastV[i] = 0f; lastR[i] = k }; return }
        val u = -dy / d; val v = dx / d
        // Straight stretches need few pieces, bends need many
        if (d < unit * 0.05f && u * lastU[i] + v * lastV[i] > 0.9925f) return
        var pu = lastU[i]; var pv = lastV[i]; if (pu == 0f && pv == 0f) { pu = u; pv = v }; val r0 = lastR[i]; val none = c and 0xFFFFFF
        val dark = blend(c, DARK, 0.30f); val lamp = if (-u * 0.55f - v * 0.83f > 0) 1f else -1f; val shine = blend(c, -1, 0.62f)
        fun strip(a: Float, b: Float, ca: Int, cb: Int, ea: Float = 0f, eb: Float = 0f) = add(px + pu * (r0 * a + ea), py + pv * (r0 * a + ea), sx + u * (k * a + ea), sy + v * (k * a + ea), sx + u * (k * b + eb), sy + v * (k * b + eb), px + pu * (r0 * b + eb), py + pv * (r0 * b + eb), ca, cb)
        if (i < holes && veinN[i] + 5 <= veins[i].size) { val o = veins[i]; val at0 = veinN[i]; o[at0] = px; o[at0 + 1] = py; o[at0 + 2] = sx; o[at0 + 3] = sy; o[at0 + 4] = (k + r0) / 2; veinN[i] += 5 }
        if (k < 1.6f) { strip(-1f, 0f, none, c, -0.9f, 0f); strip(0f, 1f, c, none, 0f, 0.9f) }
        else { strip(-1f, -1f, none, dark, -1.2f, 0f); strip(-1f, -0.45f * lamp - 0.0f, dark, if (lamp > 0) shine else c); strip(-0.45f * lamp, 1f, if (lamp > 0) shine else c, dark); strip(1f, 1f, dark, none, 0f, 1.2f); val g = -0.42f * lamp; strip(g - 0.13f, g, none, shine); strip(g, g + 0.13f, shine, none) }
        lastX[i] = sx; lastY[i] = sy; lastU[i] = u; lastV[i] = v; lastR[i] = k
    }
    /** A drop that has hit the canvas, stretched the way it flew. */
    private fun blot(x: Float, y: Float, vx: Float, vy: Float, r: Float, c: Int) {
        board(x, y, 0f); val sx = at[0]; val sy = at[1]; val k = at[2] * unit * r; if (k < 0.5f) return; val v = hypot(vx, vy); val far = 1.2f + min(6f, v * 2.6f); val a = atan2(-vy * cos(lean), vx); val ca = cos(a); val sa = sin(a); val none = c and 0xFFFFFF; val dark = blend(c, DARK, 0.30f); val steps = if (k > 5) 12 else 7
        var px = 0f; var py = 0f; var qx = 0f; var qy = 0f
        for (i in 0..steps) { val t = i * TAU / steps; val lx = cos(t) * (if (cos(t) < 0) far * 1.15f else 1f); val ly = sin(t) * (if (cos(t) < 0) (1 + cos(t) * 0.75f) else 1f); val x1 = sx + (lx * ca - ly * sa) * k; val y1 = sy + (lx * sa + ly * ca) * k; val x2 = sx + (lx * ca - ly * sa) * (k + 1.1f); val y2 = sy + (lx * sa + ly * ca) * (k + 1.1f); if (i > 0) { add(sx, sy, sx, sy, x1, y1, px, py, c, dark); add(px, py, x1, y1, x2, y2, qx, qy, dark, none) }; px = x1; py = y1; qx = x2; qy = y2 }
        if (k > 2.4f) { val gx = sx - k * 0.28f; val gy = sy - k * 0.32f; val z = k * 0.24f; val g = blend(c, -1, 0.75f); add(gx - z, gy, gx, gy - z, gx + z, gy, gx, gy + z, g, g) }
    }

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt
        lean = if (h > w) 0.50f else 0.62f; unit = min(w * 0.60f, h * (if (h > w) 0.40f else 0.52f)); midY = cy + h * (if (h > w) 0.02f else 0.01f); ux = 1f; uy = if (h > w) min(1.5f, h / w * 0.72f) else 1.0f; if (h <= w) ux = min(1.6f, w / h * 0.78f)
        if (w != seenW || h != seenH) { seenW = w; seenH = h; begin1() }
        tempo.step(dt, m.soon) { splash = 1f; if (stage in 0..1) burst(if (it.n % 4 == 0) 70 else 34) }
        splash = max(0f, splash - dt * 3f)
        // The easel: a black canvas under one soft lamp
        q(0f, 0f, w, 0f, w, h * 0.5f, 0f, h * 0.5f, 0xFF08080E.toInt(), 0xFF101019.toInt()); q(0f, h * 0.5f, w, h * 0.5f, w, h, 0f, h, 0xFF101019.toInt(), 0xFF06060A.toInt()); pour()
        light = true; glow(cx, midY, far * 0.85f, blend(tone(0.5f), -1, 0.3f), 0.07f + 0.05f * m.kick); light = false; pour()

        age += dt; val speed = (0.62f + 0.62f * m.loud + 0.55f * m.kick) * (if (tempo.quiet) 0.6f else 1f)
        val white = stage == 0
        for (i in 0 until holes) { val l = m.level(i / (holes - 1f)); flow[i] += (l * (0.35f + 0.65f * l) - flow[i]) * min(1f, dt * 20f); pulse[i] += (l - pulse[i]) * min(1f, dt * (if (l > pulse[i]) 30f else 9f)) }
        if (stage <= 1) {
            // Small steps, so that the curves stay smooth however fast it spins
            var go = speed * dt * (if (white) 1.9f else 0.95f); val rate = if (white) turns * 2.7f else turns; val fine = 0.030f / (rate + 1)
            while (go > 0) {
                val a = min(go, fine); go -= a; swing += a; part += a; spin += a * rate * way; hang(swing, here)
                if (white) { val f = 0.0025f + 0.012f * m.loud * m.loud + 0.004f * m.kick; val r = pail * (0.72f + 0.62f * m.bass); lay(holes, here[0] + cos(spin) * r, here[1] + sin(spin) * r, f, 0xFFE9EAF2.toInt()) }
                else for (i in 0 until holes) { val t = spin + i * TAU / holes; val r = reach(i); lay(i, here[0] + cos(t) * r, here[1] + sin(t) * r, 0.0028f + 0.0330f * flow[i], pigments[i]) }
                fresh = false
                if (part > TAU * (if (white) 0.95f else 1.9f)) { stage++; part = 0f; age = 0f; fresh = true; if (stage == 1) swing -= 0.35f; break }
            }
        } else if (stage == 2) { swing += speed * dt * 0.9f; hang(swing, here); if (age > 4.5f && (splash > 0.9f || age > 6f)) { stage = 3; age = 0f } }
        else { wipe = age / 1.15f; if (wipe >= 1f) begin1() }

        for (x in sheets) e.mesh(x.xy, x.n, x.ink)
        alive(dt); jet(dt, true)
        // Wet paint catches the light where it has just fallen
        light = true; hang(swing, here); val gone = if (stage == 2) smooth(age / 1.6f) else if (stage == 3) 1f else 0f; val lift = 0.52f + 2.2f * gone
        board(here[0], here[1], 0f); glow(at[0], at[1], unit * 0.62f, blend(tone(fract(clock * 0.05f)), -1, 0.5f), (0.10f + 0.16f * splash) * (1 - gone)); light = false
        fly(dt); if (stage != 3 && gone < 0.98f) bucket(lift, white, 1 - gone); jet(dt, false); if (stage == 3) squeegee(wipe)
        pour()
    }

    /** How far from the middle a stream lands: every hole has its own ring, and a loud band is flung further out. */
    private fun reach(i: Int) = pail * (0.55f + 0.34f * ((i * 5) % holes) / (holes - 1f)) * (0.78f + 0.62f * pulse[i])

    /** Paint on the canvas lights up and swells with its own part of the music, for as long as it lies there. */
    private fun alive(dt: Float) {
        for (i in 0 until holes) {
            val l = pulse[i]; if (l < 0.10f) continue; val o = veins[i]; val c = blend(pigments[i], -1, 0.10f + 0.62f * l * l); val a = fade(c, min(0.95f, 1.35f * (l - 0.08f))); val none = pigments[i] and 0xFFFFFF; val many = veinN[i] / 5; val run = fract(clock * 0.55f + i * 0.37f)
            for (k in 0 until many) {
                val j = k * 5; val px = o[j]; val py = o[j + 1]; val sx = o[j + 2]; val sy = o[j + 3]; val d = hypot(sx - px, sy - py); if (d < 0.5f || d > unit * 0.5f) continue
                // A ripple of thickness runs along the paint, away from where the bucket is
                val wave = 1 + 0.45f * sin((k.toFloat() / 14f - run * 2f) * TAU); val r = min(o[j + 4] * (0.70f + 0.85f * l * wave), o[j + 4] + unit * 0.012f) + 0.6f; val u = -(sy - py) / d * r; val v = (sx - px) / d * r
                q(px, py, sx, sy, sx + u, sy + v, px + u, py + v, a, none); q(px, py, sx, sy, sx - u, sy - v, px - u, py - v, a, none)
            }
        }
        light = false; pour()
    }

    /**
     * Paint that dances as if a loudspeaker lay under the canvas: a ring of jets, low notes in front, high ones behind, the same on both sides.
     * Over each hangs a drop that stays at the highest point for a moment and then falls. The far half is drawn before the bucket, the near half after it.
     */
    private fun jet(dt: Float, far1: Boolean) {
        val rx = if (h > w) 0.74f else 1.18f * min(1.25f, w / h * 0.62f); val ry = if (h > w) min(1.18f, h / w * 0.56f) else 0.80f; val tall = if (h > w) 1.05f else 0.80f; val gone = if (stage == 3) 1 - smooth(wipe * 1.6f) else 1f; if (gone <= 0.01f) return
        for (step in 0 until jets) {
            // From the back to the front, left and right in turn
            val i = if (step % 2 == 0) step / 2 else jets - 1 - step / 2; val a = TAU / 4 + (i + 0.5f) * TAU / jets; val back = sin(a) > 0.05f; if (back != far1) continue
            val part = 1 - (sin(a) + 1) / 2; val note = 1 - part // front is low
            val l = m.level(note); if (far1 || !back) { val v = jetNow[i]; val aim = l * (0.30f + 0.70f * l); jetNow[i] = v + (aim - v) * min(1f, dt * (if (aim > v) 32f else 11f)); if (jetNow[i] >= jetTop[i]) { jetTop[i] = jetNow[i]; jetFall[i] = -0.28f } else { jetFall[i] += dt; if (jetFall[i] > 0) jetTop[i] = max(jetNow[i], jetTop[i] - jetFall[i] * dt * 4.5f) } }
            val x = cos(a) * rx; val y = sin(a) * ry; val c = pigments[(note * (holes - 1) + 0.5f).toInt().coerceIn(0, holes - 1)]; val dark = blend(c, DARK, 0.45f); val shine = blend(c, -1, 0.70f); val high = (0.015f + tall * jetNow[i]) * gone; val wob = 0.012f * sin(clock * 13f + i * 1.9f) * jetNow[i]
            // The film of paint that is pulled up between two neighbours, like the crown of a splash
            val i2 = (i + 1) % jets; val a2 = TAU / 4 + (i2 + 0.5f) * TAU / jets; val film = (0.012f + tall * min(jetNow[i], jetNow[i2]) * 0.50f) * gone; val am = (a + (if (i2 == 0) a2 + TAU else a2)) / 2
            board(cos(am) * rx, sin(am) * ry, film * 0.62f); val mx = at[0]; val my = at[1]; board(x, y, film); val fx = at[0]; val fy = at[1]; board(x, y, 0f); val bx = at[0]; val by = at[1]; board(cos(a2) * rx, sin(a2) * ry, film); val gx2 = at[0]; val gy2 = at[1]; board(cos(a2) * rx, sin(a2) * ry, 0f); val hx = at[0]; val hy = at[1]; val low = unit * at[2] * 0.020f
            q(fx, fy, mx, my, (bx + hx) / 2, (by + hy) / 2 + low, bx, by + low, blend(c, -1, 0.28f), dark); q(mx, my, gx2, gy2, hx, hy + low, (bx + hx) / 2, (by + hy) / 2 + low, blend(c, -1, 0.28f), dark)
            // The spike itself: broad where it leaves the film, slender above, with a round head
            var ox = bx; var oy = by + low; var or = unit * at[2] * 0.050f
            for (j in 1..9) { val t = j / 9f; board(x + wob * t * t * 2, y, high * t); val r = unit * at[2] * (0.015f + 0.035f * (1 - t).pow(2.6f) + 0.006f * jetNow[i] * t); val nx = at[0]; val ny = at[1]; q(ox - or, oy, nx - r, ny, nx - r * 0.35f, ny, ox - or * 0.35f, oy, c, shine); q(ox - or * 0.35f, oy, nx - r * 0.35f, ny, nx + r * 0.15f, ny, ox + or * 0.15f, oy, shine, c); q(ox + or * 0.15f, oy, nx + r * 0.15f, ny, nx + r, ny, ox + or, oy, c, dark); ox = nx; oy = ny; or = r }
            oval(ox, oy, or * 1.12f, or * 1.12f, 0f, blend(c, -1, 0.35f), c, 0.35f)
            if (jetTop[i] > 0.06f) { board(x + wob, y, (0.055f + tall * jetTop[i]) * gone); val r = unit * at[2] * 0.017f; oval(at[0], at[1], r, r * 1.15f, 0f, shine, c, 0.35f) }
            if (jetNow[i] > 0.45f) { light = true; glow(ox, oy, unit * 0.13f * jetNow[i], c, 0.45f * (jetNow[i] - 0.3f)); light = false }
        }
        pour()
    }

    private fun burst(k: Int) {
        val t0 = 1 / holes.toFloat()
        repeat(k) { val i = rnd.nextInt(holes); val a = spin + i * TAU * t0 + (rnd.nextFloat() - 0.5f) * 0.9f; val v = (0.35f + 1.9f * rnd.nextFloat() * rnd.nextFloat()) * (0.7f + 0.8f * m.bass); val out = if (rnd.nextFloat() < 0.8f) 1f else -0.5f; val side = way * 0.9f
            drops += Drop(here[0] + cos(a) * pail, here[1] + sin(a) * pail, 0.30f + 0.12f * rnd.nextFloat(), (cos(a) * out - sin(a) * side) * v, (sin(a) * out + cos(a) * side) * v, 0.5f + 0.9f * rnd.nextFloat(), if (stage == 0) 0xFFE9EAF2.toInt() else pigments[i], (0.0032f + 0.013f * rnd.nextFloat().pow(4)) * (if (stage == 0) 0.6f else 1f)) }
    }
    private fun fly(dt: Float) {
        for (x in drops) {
            x.x += x.vx * dt; x.y += x.vy * dt; x.z += x.vz * dt; x.vz -= 5.5f * dt
            if (x.z <= 0) { if (sheets.size < 60) { blot(x.x, x.y, x.vx, x.vy, x.r, x.c); if (x.r > 0.008f) repeat(5) { val a = rnd.nextFloat() * TAU; val d = x.r * (1.6f + 2.4f * rnd.nextFloat()); blot(x.x + cos(a) * d + x.vx * 0.02f, x.y + sin(a) * d + x.vy * 0.02f, x.vx, x.vy, x.r * 0.22f, x.c) } } }
            else { board(x.x, x.y, x.z); val k = max(1f, at[2] * unit * x.r); oval(at[0], at[1], k, k, 0f, blend(x.c, -1, 0.35f), x.c); board(x.x, x.y, 0f); oval(at[0], at[1], k * 1.4f, k * 0.8f, 0f, 0x50000000, 0, 0f) }
        }
        drops.removeAll { it.z <= 0 }
    }

    private fun bucket(up: Float, white: Boolean, on: Float) {
        val r = 0.155f; val tall = 0.30f; val x = here[0]; val y = here[1]; hang(swing + 0.12f, sunk); val tipX = -x * 0.10f; val tipY = -y * 0.10f
        fun ring(z: Float, r1: Float, k: Int, o: FloatArray) { for (i in 0 until k) { val a = i * TAU / k; board(x + cos(a) * r1 + tipX * z, y + sin(a) * r1 + tipY * z, up + z); o[i * 2] = at[0]; o[i * 2 + 1] = at[1] } }
        // Its shadow on the canvas
        for (j in 0 until 24) { val a = j * TAU / 24; val b = (j + 1) * TAU / 24; board(x + 0.12f * up, y - 0.10f * up, 0f); val sx = at[0]; val sy = at[1]; board(x + 0.12f * up + cos(a) * r * 1.5f, y - 0.10f * up + sin(a) * r * 1.5f, 0f); val ax = at[0]; val ay = at[1]; board(x + 0.12f * up + cos(b) * r * 1.5f, y - 0.10f * up + sin(b) * r * 1.5f, 0f); q(sx, sy, sx, sy, at[0], at[1], ax, ay, fade(0xFF000000.toInt(), 0.62f * on), 0) }
        // The streams, thrown a little sideways by the spin, so each one falls in a curve
        val count = if (white) 1 else holes
        if (on > 0.99f) for (i in 0 until count) {
            val t = spin + i * TAU / holes; val c = if (white) 0xFFE9EAF2.toInt() else pigments[i]; val land = if (white) pail * (0.72f + 0.62f * m.bass) else reach(i); val thick = (if (white) 0.0045f + 0.010f * m.loud else 0.0028f + 0.0300f * flow[i]) * unit
            for (j in 0..12) { val q = j / 12f; val a = t - way * 0.75f * (1 - q); val d = mixed(r * 0.80f, land, q); board(x + cos(a) * d, y + sin(a) * d, up * (1 - q * q)); p(at[0], at[1]) }; line(max(1.2f, thick * 1.6f), c, keep = true); line(max(0.8f, thick * 0.5f), blend(c, -1, 0.6f))
        }
        val k = 30; val low = FloatArray(k * 2); val top = FloatArray(k * 2); val lip = FloatArray(k * 2); ring(0f, r * 0.86f, k, low); ring(tall, r, k, top); ring(tall + 0.03f, r * 1.05f, k, lip)
        // Only the side that faces us, lit from the left
        for (i in 0 until k) { val j = (i + 1) % k; val a = (i + 0.5f) * TAU / k; if (sin(a) > 0.35f) continue; val l = (0.52f + 0.46f * max(0f, -cos(a) * 0.65f - sin(a) * 0.60f)).coerceIn(0f, 1f); val c = fade(blend(DARK, 0xFFF4F5FA.toInt(), l), on); val under = fade(blend(DARK, 0xFFF4F5FA.toInt(), l * 0.72f), on)
            q(top[i * 2], top[i * 2 + 1], top[j * 2], top[j * 2 + 1], low[j * 2], low[j * 2 + 1], low[i * 2], low[i * 2 + 1], c, under); q(lip[i * 2], lip[i * 2 + 1], lip[j * 2], lip[j * 2 + 1], top[j * 2], top[j * 2 + 1], top[i * 2], top[i * 2 + 1], fade(blend(DARK, -1, min(1f, l + 0.12f)), on), c)
            // Paint has run down the outside, and turns with the bucket
            val g = fract((a - spin) / TAU) * holes; val n1 = g.toInt() % holes; if (!white && fract(g) < 0.42f) { val f = 0.35f + 0.6f * fract(n1 * 0.618f); val px = mixed(top[i * 2], low[i * 2], f); val py = mixed(top[i * 2 + 1], low[i * 2 + 1], f); val rx = mixed(top[j * 2], low[j * 2], f); val ry = mixed(top[j * 2 + 1], low[j * 2 + 1], f); val run = fade(blend(DARK, pigments[n1], l + 0.1f), on); q(top[i * 2], top[i * 2 + 1], top[j * 2], top[j * 2 + 1], rx, ry, px, py, run, run) } }
        // What is inside
        board(x + tipX * tall, y + tipY * tall, up + tall); val mx = at[0]; val my = at[1]; for (i in 0 until k) { val j = (i + 1) % k; val c = if (white) 0xFFD4D6E2.toInt() else pigments[(fract((i * TAU / k - spin * 0.6f) / TAU) * holes).toInt() % holes]; q(mx, my, mx, my, lip[j * 2], lip[j * 2 + 1], lip[i * 2], lip[i * 2 + 1], fade(blend(c, DARK, 0.15f), on), fade(blend(c, DARK, 0.55f), on)) }; pour()
        n = 0; for (i in 0 until k) p(lip[i * 2], lip[i * 2 + 1]); line(max(1.5f, unit * 0.012f), fade(0xFFFFFFFF.toInt(), on), true)
        // Handle and rope
        for (j in 0..14) { val a = j * PI.toFloat() / 14; val b = spin * 0.25f; board(x + cos(a) * r * cos(b) + tipX * 0.8f, y + cos(a) * r * sin(b) + tipY * 0.8f, up + tall + sin(a) * 0.22f); p(at[0], at[1]) }; line(max(1.5f, unit * 0.012f), fade(0xFFB9BCCB.toInt(), on))
        board(x + tipX * 0.8f, y + tipY * 0.8f, up + tall + 0.22f); val rx = at[0]; val ry = at[1]; bar(rx, ry, mixed(rx, cx, 0.75f), -h * 0.05f, max(1.5f, unit * 0.010f), fade(0xFFD9D2C4.toInt(), on)); pour()
    }

    /** Black paint is drawn over everything for the next picture. */
    private fun squeegee(q: Float) {
        val y = -h * 0.12f + (h * 1.2f) * smooth(q); val k = 40; val black = 0xFF0B0B12.toInt()
        for (i in 0 until k) { val x0 = w * i / k; val x1 = w * (i + 1) / k
            fun wave(x: Float) = y + unit * 0.05f * (sin(x / unit * 9f + clock * 3f) + 0.6f * sin(x / unit * 23f))
            q(x0, 0f, x1, 0f, x1, wave(x1), x0, wave(x0), 0xFF08080E.toInt(), black); q(x0, wave(x0), x1, wave(x1), x1, wave(x1) + unit * 0.03f, x0, wave(x0) + unit * 0.03f, 0xFF3A3A4C.toInt(), 0x000B0B12) }
        bar(-10f, y + unit * 0.04f, w + 10f, y + unit * 0.04f, unit * 0.075f, 0xFFA9ADBD.toInt()); bar(-10f, y + unit * 0.03f, w + 10f, y + unit * 0.03f, unit * 0.02f, -1); pour()
    }
}

/** A black hole in the middle of a sheet of space, with three ships that each carry a clock. All numbers are those of Schwarzschild's solution. */
class WellStage(private val rnd: Random) : Space() {
    private val tempo = Tempo(0.6f); private var clock = 0f
    private class Wave { var age = 0f; var big = 1f }
    private val waves = ArrayList<Wave>()
    private val rs = 0.30f
    /** How fast a clock runs on a circular orbit at [r], compared with one far away. */
    private fun rate(r: Float) = sqrt(1 - 1.5f * rs / r)
    private val orbits = floatArrayOf(rs * 2.72f, rs * 4.17f, rs * 5.76f); private val spot = floatArrayOf(0.4f, 2.6f, 4.4f); private val hands = FloatArray(4); private var flare = 0f
    private val stars = FloatArray(260 * 3) { rnd.nextFloat() }; private val motes = FloatArray(420 * 3) { rnd.nextFloat() }

    private fun sheet(r: Float): Float {
        var y = -0.62f / (r + 0.27f) + 0.16f; for (v in waves) { val d = r - v.age * 1.55f; y += 0.085f * v.big * exp(-d * d * 22f) * exp(-v.age * 0.9f) * sin(d * 16f + 1.3f) }
        return y + 0.035f * (m.level((r / 3f).coerceAtMost(1f)) - 0.3f)
    }

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; flare = max(0f, flare - dt * 2.4f)
        tempo.step(dt, m.soon) { flare = 1f; waves += Wave().also { x -> x.big = 0.55f + 0.75f * m.bass } }
        for (v in waves) v.age += dt; waves.removeAll { it.age > 2.6f }
        eye = 7.2f; unit = min(w * 0.265f, h * 0.255f); midX = cx; midY = cy + unit * 0.05f; val down = 0.62f + 0.36f * sin(clock * 0.11f - 0.4f); turnTo(clock * 0.13f, down)
        val gold = blend(tone(1f), 0xFFFFC46A.toInt(), 0.45f); val blue = tone(0f)
        q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.15f), 0.05f), blend(DARK, tone(0.6f), 0.03f)); pour()
        space(0f, 0.30f, 0f); val hx = at[0]; val hy = at[1]; val hole = rs * 1.05f * unit * at[2]

        // Stars and thin clouds. Light that passes near the hole is bent outwards, so the stars crowd into a ring round it.
        light = true; for (i in 0 until 4) glow(w * fract(i * 0.618f + 0.2f + clock * 0.002f), h * fract(i * 0.377f + 0.1f), s * 0.75f, tone(i / 3f), 0.055f + 0.05f * m.level(i / 4f))
        val bend = hole * hole * 3.4f
        for (i in 0 until 260) {
            val x = w * fract(stars[i * 3] + clock * 0.0035f) - hx; val y = h * stars[i * 3 + 1] - hy; val d = hypot(x, y) + 1e-3f; val r = (d + sqrt(d * d + 4 * bend)) / 2; val z = stars[i * 3 + 2]; val on = (0.30f + 0.7f * z * z) * (0.75f + 0.25f * sin(clock * (1f + z * 3f) + i)); val sx = hx + x / d * r; val sy = hy + y / d * r; val k = max(0.8f, s * 0.0016f * (0.6f + 1.6f * z * z)); val long = 1 + min(5f, bend / (d * d) * 1.5f)
            if (long > 1.5f) bar(sx - y / d * k * long, sy + x / d * k * long, sx + y / d * k * long, sy - x / d * k * long, k, fade(-1, on * 0.8f)) else { val c = blend(-1, tone(fract(i * 0.377f)), 0.35f); q(sx - k, sy, sx, sy - k, sx + k, sy, sx, sy + k, fade(c, on), fade(c, on)); if (z > 0.93f) glow(sx, sy, k * 7f, c, on * 0.5f) }
        }
        pour()

        // The sheet of space
        val lines = 13; val gap = 0.225f; val k = 58; val edge = lines * gap
        for (turn in 0..1) for (i in -lines..lines) {
            val fixed = i * gap
            for (j in 0..k) { val o = (j / k.toFloat() * 2 - 1) * edge; val x = if (turn == 0) fixed else o; val z = if (turn == 0) o else fixed; val r = hypot(x, z); space(x, sheet(r), z); tx[j] = at[0]; ty[j] = at[1]
                var on = smooth((edge - r) / (edge * 0.42f)) * (0.34f + 0.30f * m.level((r / edge).coerceIn(0f, 1f))); var hot = 0f; for (v in waves) { val d = r - v.age * 1.55f; hot = max(hot, exp(-d * d * 30f) * exp(-v.age * 0.8f) * v.big) }
                on = min(1f, on + 0.75f * hot); val c = blend(blend(gold, blue, smooth((r - 0.35f) / 1.35f)), -1, 0.45f * hot); tc[j] = fade(c, on * (if (at[2] > 0) min(1.25f, at[2]) * 0.8f else 0f)) }
            thread(k + 1, max(1f, unit * 0.0070f))
        }
        pour(); glowAt(0f, sheet(0.12f), 0f, unit * 0.9f, gold, 0.22f + 0.30f * flare)

        // Orbits, then whatever is behind the hole, the hole itself, and what is in front
        for (i in 0..2) { val r = orbits[i]; val c = colour(i, gold, blue); for (j in 0..90) { val a = j * TAU / 90; val back = fract((spot[i] - a) / TAU); space(cos(a) * r, sheet(r) + 0.03f, sin(a) * r); tx[j] = at[0]; ty[j] = at[1]; tc[j] = fade(blend(c, -1, 0.3f * (1 - back)), 0.22f + 0.78f * (1 - back).pow(5)) }; thread(91, max(1.3f, unit * 0.013f)) }
        for (i in 0..2) { spot[i] += dt * 0.95f * (orbits[2] / orbits[i]).pow(1.5f) * (0.55f + 0.75f * m.loud + 0.35f * m.kick); hands[i] += dt / tempo.gap / 8f * rate(orbits[i]) }; hands[3] += dt / tempo.gap / 8f
        disc(false, gold); ships(false, gold, blue); core(hx, hy, hole, gold); disc(true, gold); ships(true, gold, blue)
        light = false; pour()
    }
    private fun glowAt(x: Float, y: Float, z: Float, r: Float, c: Int, on: Float) { space(x, y, z); glow(at[0], at[1], r * at[2], c, on) }
    private fun colour(i: Int, gold: Int, blue: Int) = when (i) { 0 -> gold; 1 -> 0xFFF3F0FF.toInt(); else -> blue }

    /** Hot dust circling the hole, faster the nearer it is, and brighter where it comes towards us. */
    private fun disc(front: Boolean, gold: Int) {
        for (i in 0 until 420) {
            val u = motes[i * 3]; val r = 0.40f + 0.36f * u * u; val a = motes[i * 3 + 1] * TAU + clock * 2.1f * (0.42f / r).pow(1.5f); val y = 0.30f + (motes[i * 3 + 2] - 0.5f) * 0.035f; val x = cos(a) * r; val z = sin(a) * r; space(x, y, z); val sx = at[0]; val sy = at[1]; val k = at[2]; val near = k > eye / (eye - 0.30f * 0.0f) * 1f
            if (near != front) continue
            val long = 0.10f + 0.10f * m.high; space(cos(a - long) * r, y, sin(a - long) * r); val come = 0.5f + 0.5f * sin(a + clock * 0.13f); val l = m.level(u); bar(sx, sy, at[0], at[1], unit * 0.010f * k, fade(blend(gold, -1, 0.5f * (1 - u) + 0.3f * come), (0.10f + 0.34f * l + 0.25f * flare) * (0.35f + 0.9f * come)))
        }
        pour()
    }
    /** The hole: nothing comes out of it, but light that just escapes makes a thin ring, and the far side of the disc is bent up over the top. */
    private fun core(x: Float, y: Float, r: Float, gold: Int) {
        glow(x, y, r * 3.4f, gold, 0.24f + 0.30f * flare)
        for (j in 0..60) { val a = PI.toFloat() * (1 + j / 60f); val z = r * (1.30f + 0.10f * m.bass); tx[j] = x + cos(a) * z * 1.12f; ty[j] = y + sin(a) * z; tc[j] = fade(blend(gold, -1, 0.25f), (0.55f + 0.35f * flare) * sin(a - PI.toFloat()).pow(0.6f)) }; thread(61, r * 0.16f); pour()
        light = false; oval(x, y, r, r, 0f, 0xFF000000.toInt(), 0xFF000000.toInt(), 0f); pour(); light = true
        for (j in 0..80) { val a = j * TAU / 80; val b = 0.72f + 0.28f * sin(a + 0.7f); tx[j] = x + cos(a) * r * 1.03f; ty[j] = y + sin(a) * r * 1.03f; tc[j] = fade(blend(gold, -1, 0.55f), b) }; thread(81, r * 0.055f); n = 0; for (j in 0 until 80) p(tx[j], ty[j]); glowing(r * (0.05f + 0.04f * flare), gold, 0.75f + 0.25f * flare, true)
    }

    private fun ships(front: Boolean, gold: Int, blue: Int) {
        for (i in 0..2) {
            val r = orbits[i]; val a = spot[i]; val y = sheet(r) + 0.05f; val x = cos(a) * r; val z = sin(a) * r; space(x, y, z); if ((at[2] > 1f) != front) continue
            val sx = at[0]; val sy = at[1]; val k = unit * at[2]; val c = colour(i, gold, blue); val size = k * 0.105f; space(cos(a + 0.06f) * r, y, sin(a + 0.06f) * r); val d = hypot(at[0] - sx, at[1] - sy) + 1e-3f; val ux = (at[0] - sx) / d; val uy = (at[1] - sy) / d; val vx = -uy; val vy = ux
            fun px(f: Float, g: Float) = sx + (ux * f + vx * g) * size
            fun py(f: Float, g: Float) = sy + (uy * f + vy * g) * size
            light = true; shaft(px(-0.8f, 0f), py(-0.8f, 0f), px(-3.4f - 2.4f * flare - 1.5f * m.loud, 0f), py(-3.4f - 2.4f * flare - 1.5f * m.loud, 0f), size * 0.30f, size * 0.10f, c, 0.95f); glow(sx, sy, size * 3.2f, c, 0.30f + 0.25f * flare); light = false
            // A small ship: a hull with a lit and a shaded side, swept wings and a window
            val lit = blend(-1, c, 0.12f); val dim = blend(blend(DARK, -1, 0.52f), c, 0.25f); val edge = blend(DARK, c, 0.55f)
            for (g in intArrayOf(-1, 1)) { val f = if (g * vy < 0) lit else dim; tri(px(0.1f, 0.22f * g), py(0.1f, 0.22f * g), px(-1.0f, 0.95f * g), py(-1.0f, 0.95f * g), px(-0.72f, 0.18f * g), py(-0.72f, 0.18f * g), edge, blend(edge, -1, 0.4f), edge); tri(px(1.5f, 0f), py(1.5f, 0f), px(0.35f, 0.26f * g), py(0.35f, 0.26f * g), px(-0.85f, 0f), py(-0.85f, 0f), f); tri(px(0.35f, 0.26f * g), py(0.35f, 0.26f * g), px(-0.95f, 0.22f * g), py(-0.95f, 0.22f * g), px(-0.85f, 0f), py(-0.85f, 0f), f) }
            paint(); oval(px(0.55f, 0f), py(0.55f, 0f), size * 0.26f, size * 0.12f, atan2(uy, ux), blend(c, -1, 0.4f), blend(DARK, c, 0.7f)); pour()
            // Its clock
            val r1 = max(9f, k * 0.135f); val gx = sx; val gy = sy - size * 1.5f - r1 * 1.35f; dial(gx, gy, r1, c, hands[i]); words("%.2f×".format(java.util.Locale.ROOT, rate(r)), gx + r1 * 2.35f, gy, r1 * 1.05f, blend(c, -1, 0.35f)); light = true
        }
    }
    private fun dial(x: Float, y: Float, r: Float, c: Int, turn: Float) {
        light = false; oval(x, y, r, r, 0f, blend(DARK, c, 0.12f), blend(DARK, c, 0.05f), 0f); pour(); light = true
        n = 0; for (i in 0 until 40) { val a = i * TAU / 40; p(x + cos(a) * r, y + sin(a) * r) }; glowing(max(1f, r * 0.085f), c, 0.9f, true)
        for (i in 0 until 12) { val a = i * TAU / 12; val k = if (i % 3 == 0) 0.66f else 0.78f; bar(x + cos(a) * r * k, y + sin(a) * r * k, x + cos(a) * r * 0.90f, y + sin(a) * r * 0.90f, max(0.8f, r * 0.06f), fade(c, 0.75f)) }
        val a = fract(turn) * TAU - TAU / 4; bar(x, y, x + cos(a) * r * 0.74f, y + sin(a) * r * 0.74f, max(1.2f, r * 0.11f), -1); pour(); light = false
    }
}

/** Space flowing round a warp bubble, after José Natário. Nothing is drawn by hand here: every line is carried along by the flow, which never squeezes or stretches an area. */
class WarpStage : Space() {
    private val tempo = Tempo(0.6f); private var clock = 0f; private var flare = 0f; private var beat = 0; private var thin = 0f
    private class Line(val a: FloatArray, val b: FloatArray, val kind: Int) { var age = 0f }
    private val lines = ArrayList<Line>(); private val cells = ArrayList<Line>(); private val fronts = ArrayList<Line>(); private val ways = ArrayList<Line>()
    private val dust = FloatArray(170 * 2); private var ready = 0f
    private val R = 0.62f; private val speed = 0.95f; private val lightSpeed = 0.56f; private val go = FloatArray(2)
    private var tall = false; private var span = 3f; private var sidew = 2f

    /** How space moves past the ship at (a, b): not at all inside the bubble, and freely outside. It comes from one stream function, so no area ever changes. */
    private fun flow(a: Float, b: Float) {
        val r = hypot(a, b) + 1e-4f; val x = ((r - R) / 0.56f).coerceIn(0f, 1f); val g = x * x * x * (x * (x * 6 - 15) + 10); val dg = 30 * x * x * (1 - x) * (1 - x) / 0.56f
        go[0] = -speed * (g + b * b * dg / r); go[1] = speed * a * b * dg / r
    }
    private fun carry(l: Line, dt: Float) { for (i in l.a.indices) { flow(l.a[i], l.b[i]); val a = l.a[i] + go[0] * dt / 2; val b = l.b[i] + go[1] * dt / 2; flow(a, b); l.a[i] += go[0] * dt; l.b[i] += go[1] * dt }; l.age += dt }
    private fun sx(a: Float, b: Float) = midX + (if (tall) b else a) * unit
    private fun sy(a: Float, b: Float) = midY - (if (tall) a else b) * unit
    private val pts = 150
    private fun wall(kind: Int) = Line(FloatArray(pts) { span }, FloatArray(pts) { val t = it / (pts - 1f) * 2 - 1; val k = abs(t).pow(2.1f) * sidew; if (t < 0) -k else k }, kind)

    private fun set() {
        lines.clear(); cells.clear(); fronts.clear(); ways.clear()
        for (i in 0 until 170) { dust[i * 2] = (fract(i * 0.618f) * 2 - 1) * span; dust[i * 2 + 1] = (fract(i * 0.377f) * 2 - 1) * sidew }
        // The paths that space takes, one after the other from the axis outwards
        for (i in -16..16) { if (i == 0) continue; val a = FloatArray(140); val b = FloatArray(140); a[0] = span; b[0] = i * sidew / 16f; for (j in 1 until 140) { var x = a[j - 1]; var y = b[j - 1]; repeat(4) { flow(x, y); val v = hypot(go[0], go[1]).coerceAtLeast(0.05f); val d = 2.2f * span / 139 / 4; val mx = x + go[0] / v * d / 2; val my = y + go[1] / v * d / 2; flow(mx, my); val v1 = hypot(go[0], go[1]).coerceAtLeast(0.05f); x += go[0] / v1 * d; y += go[1] / v1 * d }; a[j] = x; b[j] = y }; ways += Line(a, b, 0) }
        // As if it had been flying for a while
        var t = 0f; var k = 0; while (t < 2 * span / speed + 1.2f) { if (k % 5 == 0) { lines += wall(if (k / 5 % 4 == 0) 1 + (k / 20) % 2 else 0) }; for (l in lines) carry(l, 1 / 40f); t += 1 / 40f; k++ }
        lines.removeAll { it.a[0] < -span * 1.15f }
    }

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; flare = max(0f, flare - dt * 2.6f); tall = h > w * 1.05f
        unit = if (tall) min(w * 0.37f, h * 0.20f) else min(h * 0.34f, w * 0.20f); midX = if (tall) cx else cx + unit * 0.35f; midY = if (tall) cy - unit * 0.35f else cy; val sp = (if (tall) h else w) / unit * 0.5f + 0.5f; val sd = (if (tall) w else h) / unit * 0.5f + 0.15f
        if (abs(sp * 1000 + sd - ready) > 1f) { ready = sp * 1000 + sd; span = sp; sidew = sd; set() }
        val pace = dt * (0.80f + 0.45f * m.loud + 0.35f * m.kick)
        tempo.step(dt, m.soon) {
            beat++; flare = 1f; lines += wall(1 + beat % 2)
            // Small tiles go along, to show that they change their shape but never their size
            if (beat % 4 == 0) for (z in floatArrayOf(-1f, 1f)) for (o in floatArrayOf(0.62f, 1.18f)) if (o < sidew) cells += tile(span - 0.2f, z * o, 0.115f)
            if (beat % 2 == 0) fronts += Line(FloatArray(120) { cos(it * TAU / 120) * 0.05f }, FloatArray(120) { sin(it * TAU / 120) * 0.05f }, 3)
        }
        thin += pace; if (thin > 0.13f) { thin = 0f; lines += wall(0) }
        for (l in lines) carry(l, pace); for (l in cells) carry(l, pace); lines.removeAll { it.a[0] < -span * 1.1f && it.a[pts - 1] < -span * 1.1f }; while (lines.size > 90) lines.removeAt(0); cells.removeAll { it.a[0] < -span * 1.1f || it.age > 9f }
        // Light from the ship moves at its own speed through space that is moving too, so ahead of the ship it gets no further than the wall
        for (l in fronts) { for (i in l.a.indices) { val f = i * TAU / l.a.size; flow(l.a[i], l.b[i]); go[0] += cos(f) * lightSpeed; go[1] += sin(f) * lightSpeed; l.a[i] += go[0] * pace; l.b[i] += go[1] * pace }; l.age += pace }
        fronts.removeAll { it.age > 3.2f }

        val red = tone(0.5f); val cyan = tone(0f); val warm = tone(1f)
        q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, cyan, 0.05f), blend(DARK, red, 0.04f)); pour(); light = true
        glow(sx(0f, 0f), sy(0f, 0f), unit * 2.6f, cyan, 0.10f + 0.10f * flare); glow(sx(-1.6f, 0f), sy(-1.6f, 0f), unit * 1.6f, red, 0.08f + 0.06f * m.bass)
        // Dust drifts with space
        for (i in 0 until 170) { val a = dust[i * 2]; val b = dust[i * 2 + 1]; flow(a, b); val x = sx(a, b); val y = sy(a, b); val z = 0.05f + 0.05f * m.loud; val l = 0.25f + 0.6f * m.level(fract(i * 0.29f)); bar(x, y, sx(a - go[0] * z, b - go[1] * z), sy(a - go[0] * z, b - go[1] * z), max(1f, unit * 0.008f * (1 + i % 3)), fade(blend(tone(fract(i * 0.37f)), -1, 0.4f), l)); dust[i * 2] = a + go[0] * pace * 1.0f; dust[i * 2 + 1] = b + go[1] * pace; if (dust[i * 2] < -span || abs(go[0]) < 0.02f) { dust[i * 2] = span; dust[i * 2 + 1] = (fract(i * 0.377f + clock * 0.37f) * 2 - 1) * sidew } }
        // The grid of space
        val step = max(1f, unit * 0.0050f)
        for ((i, l) in ways.withIndex()) { val v = m.level(abs(i - 15.5f) / 16f); for (j in 0 until 140) { tx[j] = sx(l.a[j], l.b[j]); ty[j] = sy(l.a[j], l.b[j]); tc[j] = fade(blend(warm, -1, 0.35f), 0.13f + 0.26f * v) }; thread(140, step) }
        for (l in lines) if (l.kind == 0) { trace(l, blend(cyan, -1, 0.45f), 0.20f + 0.16f * m.loud); thread(pts, step) }
        for (l in lines) if (l.kind > 0) { val c = if (l.kind == 1) cyan else red; val young = exp(-l.age * 1.1f); trace(l, c, 0.20f); thread(pts, unit * 0.13f); trace(l, blend(c, -1, 0.20f + 0.5f * young), 0.95f); thread(pts, unit * (0.018f + 0.016f * young)) }
        pour()
        for (l in cells) cell(l, cyan, warm)
        // Light fronts
        for (l in fronts) { val on = (1 - l.age / 3.2f); for (j in 0..l.a.size) { val i = j % l.a.size; tx[j] = sx(l.a[i], l.b[i]); ty[j] = sy(l.a[i], l.b[i]); tc[j] = fade(blend(cyan, -1, 0.5f), 0.85f * on) }; thread(l.a.size + 1, unit * 0.017f); for (j in 0..l.a.size) tc[j] = fade(cyan, 0.22f * on); thread(l.a.size + 1, unit * 0.09f) }
        pour(); wallOfEnergy(red, cyan, warm); ship(cyan, warm); light = false; pour()
    }
    private fun trace(l: Line, c: Int, on: Float) { val lead = min(l.a[0], l.a[pts - 1]); for (j in 0 until pts) { val held = exp(-max(0f, l.a[j] - lead) * 0.62f); val e = smooth((sidew - abs(l.b[j])) / (sidew * 0.35f) + 0.25f); val behind = smooth((l.a[j] + span) / 0.8f); tx[j] = sx(l.a[j], l.b[j]); ty[j] = sy(l.a[j], l.b[j]); tc[j] = fade(c, on * (0.35f + 0.65f * e) * behind * held) } }
    private fun tile(a: Float, b: Float, r: Float): Line { val x = FloatArray(40); val y = FloatArray(40); for (i in 0 until 40) { val t = i % 10 / 10f * 2 - 1; when (i / 10) { 0 -> { x[i] = t; y[i] = -1f }; 1 -> { x[i] = 1f; y[i] = t }; 2 -> { x[i] = -t; y[i] = 1f }; else -> { x[i] = -1f; y[i] = -t } }; x[i] = a + x[i] * r; y[i] = b + y[i] * r }; return Line(x, y, 2) }
    private fun cell(l: Line, cyan: Int, warm: Int) {
        val q0 = (l.age * 0.28f).coerceIn(0f, 1f); val c = blend(blend(0xFF5CFFA0.toInt(), warm, smooth(q0 * 2)), cyan, smooth(q0 * 2 - 1)); var mx = 0f; var my = 0f; for (i in 0 until 40) { mx += sx(l.a[i], l.b[i]) / 40; my += sy(l.a[i], l.b[i]) / 40 }; val on = 1 - smooth((l.age - 7f) / 2f)
        for (i in 0 until 40) { val j = (i + 1) % 40; q(mx, my, mx, my, sx(l.a[j], l.b[j]), sy(l.a[j], l.b[j]), sx(l.a[i], l.b[i]), sy(l.a[i], l.b[i]), fade(c, 0.15f * on), fade(c, 0.42f * on)) }
        for (i in intArrayOf(3, 5, 7)) { bar(sx(l.a[i], l.b[i]), sy(l.a[i], l.b[i]), sx(l.a[30 - i], l.b[30 - i]), sy(l.a[30 - i], l.b[30 - i]), 1f, fade(c, 0.5f * on)); bar(sx(l.a[10 + i], l.b[10 + i]), sy(l.a[10 + i], l.b[10 + i]), sx(l.a[(40 - i) % 40], l.b[(40 - i) % 40]), sy(l.a[(40 - i) % 40], l.b[(40 - i) % 40]), 1f, fade(c, 0.5f * on)) }
        pour(); n = 0; for (i in 0 until 40) p(sx(l.a[i], l.b[i]), sy(l.a[i], l.b[i])); glowing(unit * 0.014f, c, 0.95f * on, true)
    }
    /** The ring of negative energy that would hold the bubble open. Its spokes are the music, from low notes at the front to high ones at the back. */
    private fun wallOfEnergy(red: Int, cyan: Int, warm: Int) {
        for (i in 0 until 84) { val f = (i + 0.5f) * TAU / 84; val back = abs(f - PI.toFloat()) / PI.toFloat(); val l = m.level(1 - back); val r0 = R * 0.74f; val r1 = R * (0.98f + 0.52f * l * (0.35f + 0.65f * abs(sin(f)))); val x0 = sx(cos(f) * r0, sin(f) * r0); val y0 = sy(cos(f) * r0, sin(f) * r0); val x1 = sx(cos(f) * r1, sin(f) * r1); val y1 = sy(cos(f) * r1, sin(f) * r1); val c = blend(red, warm, abs(sin(f)) * 0.7f); bar(x0, y0, x1, y1, unit * 0.013f, fade(c, 0.45f + 0.5f * l)); val z = unit * (0.010f + 0.012f * l); q(x1 - z, y1, x1, y1 - z, x1 + z, y1, x1, y1 + z, -1, -1) }
        pour(); for (k in 0..1) { n = 0; val r = if (k == 0) R else R * 0.72f; for (i in 0 until 90) { val f = i * TAU / 90; p(sx(cos(f) * r, sin(f) * r), sy(cos(f) * r, sin(f) * r)) }; glowing(unit * (if (k == 0) 0.018f + 0.016f * flare else 0.010f), if (k == 0) 0xFF5CFFB0.toInt() else cyan, 0.8f, true) }
    }
    private fun ship(cyan: Int, warm: Int) {
        val k = 0.30f; light = true; glow(sx(0f, 0f), sy(0f, 0f), unit * 0.62f, cyan, 0.30f + 0.30f * flare); for (z in intArrayOf(-1, 1)) shaft(sx(-0.62f * k, z * 0.30f * k), sy(-0.62f * k, z * 0.30f * k), sx(-(1.3f + 0.5f * flare + 0.4f * m.bass) * k, z * 0.30f * k), sy(-(1.3f + 0.5f * flare + 0.4f * m.bass) * k, z * 0.30f * k), unit * 0.035f, unit * 0.012f, warm, 1f); light = false
        val hull = floatArrayOf(1.25f, 0f, 0.80f, 0.13f, 0.25f, 0.20f, -0.15f, 0.24f, -0.40f, 0.62f, -0.78f, 0.70f, -0.66f, 0.40f, -0.70f, 0.18f, -0.62f, 0f)
        for (z in intArrayOf(-1, 1)) { val lit = if (z > 0) 0.92f else 0.55f; for (i in 0 until hull.size / 2 - 1) { val a = hull[i * 2] * k; val b = hull[i * 2 + 1] * k * z; val c = hull[i * 2 + 2] * k; val d = hull[i * 2 + 3] * k * z; tri(sx(0f, 0f), sy(0f, 0f), sx(a, b), sy(a, b), sx(c, d), sy(c, d), blend(DARK, -1, lit), blend(blend(DARK, -1, lit * 0.8f), cyan, 0.2f), blend(blend(DARK, -1, lit * 0.6f), cyan, 0.3f)) } }
        paint(); n = 0; for (i in 0 until hull.size / 2) p(sx(hull[i * 2] * k, hull[i * 2 + 1] * k), sy(hull[i * 2] * k, hull[i * 2 + 1] * k)); for (i in hull.size / 2 - 2 downTo 1) p(sx(hull[i * 2] * k, -hull[i * 2 + 1] * k), sy(hull[i * 2] * k, -hull[i * 2 + 1] * k)); light = true; glowing(max(1f, unit * 0.007f), cyan, 0.7f, true); light = false
        val a = if (tall) -TAU / 4 else 0f; oval(sx(0.52f * k, 0f), sy(0.52f * k, 0f), unit * 0.070f, unit * 0.026f, a, blend(cyan, -1, 0.6f), blend(DARK, cyan, 0.7f)); bar(sx(0.2f * k, 0f), sy(0.2f * k, 0f), sx(-0.6f * k, 0f), sy(-0.6f * k, 0f), unit * 0.012f, blend(DARK, cyan, 0.5f)); pour()
    }
}
