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

/* Painted scenes with something solid in them: buildings, dancers, creatures and machines. The air behind them comes from Gallery.kt. */

/** Round shapes, cloth lines and boxes with light and shadow on them. */
abstract class Shaped : Space() {
    /** What shadows turn into, and [lit]: colour [c] in light of strength [l], where 1 is full daylight. */
    protected var dusk = 0xFF0A0C1A.toInt()
    protected fun lit(c: Int, l: Float) = if (l <= 1) blend(dusk, c, max(0f, l)) else blend(c, -1, min(1f, l - 1))

    // Lights that wait until everything solid is drawn, so that they go out together. Switching back and forth for each would be slow.
    private val waiting = FloatArray(2400); private val waitInk = IntArray(480); private var waits = 0
    protected fun later(x: Float, y: Float, r: Float, c: Int, on: Float) { if (waits >= waitInk.size || on < 0.01f) return; val i = waits * 5; waiting[i] = x; waiting[i + 1] = y; waiting[i + 2] = r; waiting[i + 3] = on; waitInk[waits++] = c }
    protected fun allLights() { if (waits == 0) return; light = true; for (k in 0 until waits) { val i = k * 5; glow(waiting[i], waiting[i + 1], waiting[i + 2], waitInk[k], waiting[i + 3]) }; waits = 0; light = false }

    // ---- A smooth round shape along a curve, for arms, cloth, hair, trunks and roots

    private val vx = FloatArray(400); private val vy = FloatArray(400); private val vr = FloatArray(400); private val vc = IntArray(400); private val ux = FloatArray(400); private val uy = FloatArray(400)
    protected var sunX = -0.5f; protected var sunY = -0.8f; protected var rimLight = 0; protected var flat = 0f
    /** [a] holds x, y and half the width at every knot. The curve goes smoothly through them; [tint] gives the colour from start to end. */
    protected fun form(a: FloatArray, per: Int, see: Float = 1f, tint: (Float) -> Int) {
        val k = a.size / 3; val c = min(399, (k - 1) * per)
        for (i in 0..c) {
            val t = i / per.toFloat(); val j = min(k - 2, t.toInt()); val f = t - j; val j0 = max(0, j - 1); val j2 = j + 1; val j3 = min(k - 1, j + 2)
            fun go1(o: Int): Float { val p0 = a[j0 * 3 + o]; val p1 = a[j * 3 + o]; val p2 = a[j2 * 3 + o]; val p3 = a[j3 * 3 + o]; return 0.5f * (2 * p1 + (p2 - p0) * f + (2 * p0 - 5 * p1 + 4 * p2 - p3) * f * f + (3 * p1 - p0 - 3 * p2 + p3) * f * f * f) }
            vx[i] = go1(0); vy[i] = go1(1); vr[i] = max(0.2f, go1(2)); vc[i] = tint(i / c.toFloat())
        }
        for (i in 0..c) { val p0 = max(0, i - 1); val p1 = min(c, i + 1); val dx = vx[p1] - vx[p0]; val dy = vy[p1] - vy[p0]; val d = hypot(dx, dy) + 1e-3f; ux[i] = -dy / d; uy[i] = dx / d }
        var big = 0f; for (i in 0..c) big = max(big, vr[i]); val bands = if (big > 14) 12 else if (big > 5) 8 else 4
        fun shadeOf(i: Int, u: Float): Int { val day = 0.60f + 0.42f * (ux[i] * u * sunX + uy[i] * u * sunY) + 0.16f * sqrt(max(0f, 1 - u * u)); var o = lit(vc[i], mixed(day, 1f, flat)); if (rimLight != 0) o = blend(o, rimLight, smooth((abs(u) - 0.62f) * 2.6f) * ((ux[i] * u * sunX + uy[i] * u * sunY) * 0.6f + 0.45f).coerceIn(0f, 1f)); return if (see < 1) fade(o, see * (vc[i] ushr 24) / 255f) else o }
        for (b in 0 until bands) { val u0 = b * 2f / bands - 1; val u1 = (b + 1) * 2f / bands - 1; val um = (u0 + u1) / 2; var ca = shadeOf(0, um)
            for (i in 0 until c) { val cb = shadeOf(i + 1, um); q(vx[i] + ux[i] * vr[i] * u0, vy[i] + uy[i] * vr[i] * u0, vx[i] + ux[i] * vr[i] * u1, vy[i] + uy[i] * vr[i] * u1, vx[i + 1] + ux[i + 1] * vr[i + 1] * u1, vy[i + 1] + uy[i + 1] * vr[i + 1] * u1, vx[i + 1] + ux[i + 1] * vr[i + 1] * u0, vy[i + 1] + uy[i + 1] * vr[i + 1] * u0, ca, cb); ca = cb } }
        for (z in intArrayOf(-1, 1)) for (i in 0 until c) { val ca = shadeOf(i, z * 0.96f); val r0 = vr[i] * z; val r1 = vr[i + 1] * z; val s0 = (vr[i] + 1.3f) * z; val s1 = (vr[i + 1] + 1.3f) * z; q(vx[i] + ux[i] * r0, vy[i] + uy[i] * r0, vx[i + 1] + ux[i + 1] * r1, vy[i + 1] + uy[i + 1] * r1, vx[i + 1] + ux[i + 1] * s1, vy[i + 1] + uy[i + 1] * s1, vx[i] + ux[i] * s0, vy[i] + uy[i] * s0, ca, ca and 0xFFFFFF) }
    }
    protected fun hair(ax: Float, ay: Float, bx: Float, by: Float, wide: Float, c: Int, on: Float) { if (on > 0.004f) bar(ax, ay, bx, by, wide, fade(c, on)) }

    // ---- Boxes in space, seen from above

    protected val far1 = FloatArray(1)
    protected val bx8 = FloatArray(16)
    /** A box with a glow inside: [low] at its foot, [top] at its head. Only the sides that face us are drawn. */
    protected fun box(x: Float, z: Float, rx: Float, rz: Float, turn: Float, y0: Float, y1: Float, low: Int, top: Int, on: Float, shine: Float) {
        val c = cos(turn); val d = sin(turn)
        for (i in 0 until 8) { val a = if (i % 4 == 0 || i % 4 == 3) -rx else rx; val b = if (i % 4 < 2) -rz else rz; space(x + a * c - b * d, if (i < 4) y0 else y1, z + a * d + b * c); bx8[i * 2] = at[0]; bx8[i * 2 + 1] = at[1] }
        fun X(i: Int) = bx8[i * 2]
        fun Y(i: Int) = bx8[i * 2 + 1]
        for (f in 0 until 4) { val i = f; val j = (f + 1) % 4; val side = (X(j) - X(i)) * (Y(i + 4) - Y(i)) - (Y(j) - Y(i)) * (X(i + 4) - X(i)); if ((side < 0) == (y1 > y0)) { val g = if (f % 2 == 0) 1f else 0.66f
            q(X(i), Y(i), X(j), Y(j), X(j + 4), Y(j + 4), X(i + 4), Y(i + 4), fade(lit(low, g), on), fade(lit(top, g), on)); if (shine > 0) { hair(X(i), Y(i), X(i + 4), Y(i + 4), 1.6f, top, on * shine); hair(X(j), Y(j), X(j + 4), Y(j + 4), 1.6f, top, on * shine) } } }
        q(X(4), Y(4), X(5), Y(5), X(6), Y(6), X(7), Y(7), fade(blend(top, -1, 0.40f), on), fade(blend(top, -1, 0.22f), on))
        if (shine > 0) for (i in 4 until 8) { val j = if (i == 7) 4 else i + 1; hair(X(i), Y(i), X(j), Y(j), 1.6f, -1, on * shine) }
    }
}

abstract class Halls : Shaped() {
    protected var clock = 0f; protected var go = 0f; protected var hit = 0f; protected var beat = 0; protected var dt = 0f; protected val tempo = Tempo(2f)
    /** Seconds to the next beat, and how far the crouch before it has come, 0 to 1. */
    protected var due = 9f; protected var ready = 0f
    /** A spring that sinks before each beat, jumps on it and swings out. Bodies move with this; only lights use [hit]. */
    protected var hop = 0f; private var hopV = 0f
    /** 1 when the song drops, and gone 3 seconds later; and the energy of the song, followed slowly. */
    protected var wow = 0f; protected var grown = 0.4f
    private val slow = FloatArray(28)
    /** Like [Mood.level], but without jitter, for things that have weight. */
    protected fun calm(a: Float): Float { val x = a.coerceIn(0f, 1f) * 27; val i = min(26, x.toInt()); return mixed(slow[i], slow[i + 1], x - i) }
    protected var camX = 0f; protected var camY = 0f; protected var camZ = 1f
    protected open fun landed() {}

    protected fun live(x: Effect) {
        light = false; dt = min(0.05f, m.dt); clock += dt; hit = max(0f, hit - dt * 2.2f); tempo.step(dt, m.soon) { hit = 1f; beat++; hopV += 4.2f + 2.4f * m.bass; landed() }
        due = 9f; for (c in tempo.cues) if (!c.done) due = min(due, c.due); ready = smooth(1 - due / 0.20f); val steps = if (dt > 0.02f) 2 else 1; repeat(steps) { hopV += ((-0.30f * ready - hop) * 210 - hopV * 15) * dt / steps; hop += hopV * dt / steps }
        val aim = if (m.drop > 0) smooth(m.drop * 1.1f) else 0f; wow = if (aim > wow) wow + (aim - wow) * (1 - exp(-dt * 14)) else max(aim, wow - dt * 0.5f); grown += (m.energy - grown) * min(1f, dt * 0.35f)
        for (i in 0..27) { val l = m.level(i / 27f); slow[i] += (l - slow[i]) * min(1f, dt * (if (l > slow[i]) 9f else 2.8f)) }
        go = (go + dt * (0.35f + 1.5f * m.loud + 0.9f * hit * hit)) % 4000f; rimLight = 0; flat = 0f; sunX = -0.5f; sunY = -0.8f
        // The camera is never quite still: it drifts, comes closer while the music builds, and is thrown back by a drop
        camX = 0.020f * sin(clock * 0.23f) + 0.006f * sin(clock * 0.61f + 2f); camY = 0.015f * sin(clock * 0.31f + 1f) - 0.006f * hop; camZ = 0.940f - 0.022f * sin(clock * 0.17f) - 0.070f * m.build + 0.025f * wow - 0.010f * hop
        x.put("cam", camX, camY, camZ); x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("go", go); x.put("hit", hit); x.put("hat", m.hat)
    }
    protected fun follow() = film(camX * s, camY * s, camZ)
    protected fun pick(i: Int, k: Int) = fract(sin(i * 12.9898f + k * 78.233f) * 437.585f)
}

/** Those that take the slow levels and the drop, and nothing else from this file. */
private val FRESH = setOf(VizStyle.Fire, VizStyle.Aurora, VizStyle.Tunnel, VizStyle.Kaleido, VizStyle.Ripples, VizStyle.Rain, VizStyle.Rangoli, VizStyle.Holi, VizStyle.Boats, VizStyle.Sitar)

class HallStage(private val rnd: Random) : Halls() {
    private val made = HashMap<VizStyle, Effect>(); private var last: VizStyle? = null
    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        val x = made.getOrPut(style) { Effect(style.name.lowercase()) }; val tall = max(1f, h / w); live(x)
        val g = when (style) { VizStyle.Reactor -> 0.30f * tall; VizStyle.Palace -> 0.10f * tall; else -> 0.24f * tall }
        if (style == VizStyle.Moons || style == VizStyle.Worldtree || style == VizStyle.Reactor || style == VizStyle.Palace) x.put("ground", g)
        if (style == VizStyle.City) flight(x)
        if (style == VizStyle.Mirrorball || style == VizStyle.Crowd || style == VizStyle.Lasers || style == VizStyle.Tesla || style == VizStyle.Dancefloor || style == VizStyle.Vinyl || style == VizStyle.Groove || style in FRESH) {
            x.put("wow", wow)
            if (style == VizStyle.Mirrorball) { spin = (spin + dt * (0.16f + 0.45f * m.loud + 0.30f * max(0f, hop) + 1.5f * wow)) % (200 * TAU); x.put("spin", spin) }
            if (style == VizStyle.Lasers || style == VizStyle.Crowd || style == VizStyle.Dancefloor) { val k = beat / 16 % 4; fan1 += ((if (k == 1 || k == 3) 1f else 0f) - fan1) * min(1f, dt * 1.6f); fan2 += ((if (k >= 2) 1f else 0f) - fan2) * min(1f, dt * 1.6f); x.put("figure", fan1, fan2) }
            if (style == VizStyle.Dancefloor || style == VizStyle.Groove || style in FRESH) { val v = x.numbers.getOrPut("slow") { FloatArray(16) }; for (i in 0..15) v[i] = calm(i / 15f) }
            if (style == VizStyle.Vinyl) { // A record keeps its speed: the music only nudges it, and the needle wanders inwards
                spin = (spin + dt * (2.6f + 0.5f * m.loud + 0.35f * hop + 2.0f * wow)) % (200 * TAU); x.put("spin", spin); x.put("arm", 0.93f - 0.44f * fract(clock / 240f) + 0.004f * hop) }
            if (style == VizStyle.Ripples || style == VizStyle.Holi || style == VizStyle.Rangoli) {
                // Every beat leaves something behind: a ring on the water, or a handful of powder
                for (i in 0 until 8) puffs[i * 4 + 2] = min(40f, puffs[i * 4 + 2] + dt)
                if (beat != puffBeat && (style != VizStyle.Rangoli || beat % 4 == 0 || wow > 0.5f)) { puffBeat = beat; val i = (puffAt++ % 8) * 4; val side = pick(puffAt, 61) * 2 - 1
                    if (style == VizStyle.Ripples) { puffs[i] = side * 1.25f; puffs[i + 1] = 2.0f + 3.6f * pick(puffAt, 62); puffs[i + 2] = 0f; puffs[i + 3] = 0.45f + 0.65f * m.bass } else { puffs[i] = side * 0.95f; puffs[i + 1] = pick(puffAt, 62) * 2 - 1; puffs[i + 2] = 0f; puffs[i + 3] = if (style == VizStyle.Holi) (puffAt * 5 % 6 + 0.5f) / 6f else pick(puffAt, 63) } }
                puffs.copyInto(x.numbers.getOrPut(if (style == VizStyle.Ripples) "drops" else "bursts") { FloatArray(32) }) }
            if (style == VizStyle.Rangoli) { // Another drawing with every part of the song: at a drop, or after a while on a beat
                poured = min(1.25f, poured + dt * 0.42f); stayed += dt; if (stayed > 9f && (m.drop > 0.9f || beat != patternBeat && beat % 32 == 0)) { stayed = 0f; seed0 = seed1; seed1 = 1f + (seed1 * 7 + 3) % 59; poured = 0f }; patternBeat = beat; x.numbers.getOrPut("part") { FloatArray(4) }.let { it[0] = seed0; it[1] = seed1; it[2] = poured; it[3] = 0f } }
            if (style == VizStyle.Groove) wax(x.numbers.getOrPut("blob") { FloatArray(40) })
            if (style == VizStyle.Tesla) { for (i in 0 until 8) rings[i * 2] = min(30f, rings[i * 2] + dt); if (beat != ringBeat) { ringBeat = beat; rings[beat % 8 * 2] = 0f; rings[beat % 8 * 2 + 1] = 0.45f + 0.75f * m.bass }; rings.copyInto(x.numbers.getOrPut("wave") { FloatArray(16) }) }
        }
        if (!give(x)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.4f), DARK)
        eye = 6f; midX = cx; midY = cy; if (style == VizStyle.Palace || style == VizStyle.Moons || style == VizStyle.Worldtree || style == VizStyle.Reactor || style == VizStyle.City || style == VizStyle.Crowd || style == VizStyle.Holi) follow()
        when (style) {
            VizStyle.Pillars -> pillars(); VizStyle.Hologram -> hologram(); VizStyle.Cathedral -> cathedral(); VizStyle.Drum -> drum(); VizStyle.Reactor -> reactor(cy + g * s); VizStyle.Palace -> fountains(cy + g * s)
            VizStyle.Moons -> temple(cy + g * s); VizStyle.Worldtree -> worldtree(cy + g * s); VizStyle.Prisms -> prisms(); VizStyle.Strands -> strands(false); VizStyle.Comets -> strands(true); VizStyle.City -> city(); VizStyle.Crowd -> crowd(false); VizStyle.Holi -> crowd(true); else -> {}
        }
        light = false; allLights(); unfilm(); e.add = false
    }

    // ---- A flight through the city. The towers are in Gallery.kt; the traffic and the koi are drawn here, seen by the same eye.

    private var way = 3.3f; private var speed = 0.6f; private var high = 1.5f; private var eyeX = 0f; private var yaw = 0f; private var pitch = 0f; private var roll = 0f
    private fun flight(x: Effect) {
        // The flight has weight: it gathers speed with the music, climbs slowly while it builds and dives when it drops
        speed += (0.38f + 1.35f * m.loud + 0.5f * max(0f, hop) + 2.9f * wow - 0.25f * m.build - speed) * min(1f, dt * 2.4f); way = (way + dt * speed) % 3200f
        val aim = 1.45f + 0.40f * sin(clock * 0.11f) + 0.35f * grown + 1.15f * m.build - 0.95f * wow; high += (aim - high) * min(1f, dt * (if (wow > 0.1f) 2.2f else 0.8f)); val y = high + 0.022f * hop
        val a = clock * 0.19f; eyeX = 0.17f * sin(a) + 0.05f * sin(a * 2.3f + 1f); val side = 0.17f * cos(a) + 0.115f * cos(a * 2.3f + 1f)
        yaw = 0.10f * side / 0.2f * 0.6f - 0.22f * eyeX; roll = -0.30f * side - 0.012f * hop; pitch = 0.05f - 0.10f * (high - 1.5f) + 0.03f * sin(clock * 0.17f)
        x.put("eyeAt", eyeX, y, way); x.put("aim", yaw, pitch, roll); x.put("wow", wow); x.put("wave", wow); eyeY = y
    }
    private var eyeY = 1.5f
    /** Where a place in the city is on the screen. [z] counts from us along the avenue. Gives how far away it is, or less than 0 if it is behind us. */
    private fun see(x: Float, y: Float, z: Float): Float {
        val dx = x - eyeX; val dy = y - eyeY; val cy1 = cos(yaw); val sy1 = sin(yaw); val px = dx * cy1 - z * sy1; val z1 = z * cy1 + dx * sy1; val cp = cos(pitch); val sp = sin(pitch); val py = dy * cp - z1 * sp; val pz = z1 * cp + dy * sp
        if (pz < 0.12f) return -1f; val u = px / pz * 0.92f; val v = -py / pz * 0.92f; val cr = cos(roll); val sr = sin(roll); at[0] = cx + (u * cr + v * sr) * s; at[1] = cy + (v * cr - u * sr) * s; return pz
    }
    private val hull = FloatArray(16); private val koi = FloatArray(80 * 3)
    /** One flying car: a wedge of dark metal with lamps, a trail of light behind it and its glow on what is below. */
    private fun car(x: Float, y: Float, z: Float, toUs: Boolean, c: Int, on: Float, trail: Float) {
        val nose = if (toUs) -0.085f else 0.085f; val d = see(x, y, z); if (d < 0) return; val px = at[0]; val py = at[1]; val clear = exp(-d * 0.055f) * smooth((d - 0.50f) * 2.5f); val lamp = if (toUs) 0xFFFFF0D8.toInt() else blend(0xFFFF2A30.toInt(), c, 0.25f); val near = s * 0.92f / d
        if (see(x, y, z - nose * (1f + trail * 9f)) > 0) { light = true; streak(px, py, at[0], at[1], near * 0.014f + 0.6f, c, on * clear * 0.75f); light = false }
        if (d < 5f) {
            for (i in 0 until 8) { val top = i >= 4; val sx = if (i % 4 == 0 || i % 4 == 3) -1f else 1f; val front = i % 4 >= 2; see(x + sx * (if (top) 0.026f else 0.042f), y + (if (top) 0.030f else 0f), z + nose * (if (front) (if (top) 0.25f else 1f) else (if (top) -0.55f else -0.9f))); hull[i * 2] = at[0]; hull[i * 2 + 1] = at[1] }
            fun face(a: Int, b: Int, e1: Int, f: Int, k: Int) = q(hull[a * 2], hull[a * 2 + 1], hull[b * 2], hull[b * 2 + 1], hull[e1 * 2], hull[e1 * 2 + 1], hull[f * 2], hull[f * 2 + 1], fade(k, clear), fade(k, clear))
            val body = blend(0xFF12141F.toInt(), c, 0.16f); face(0, 1, 2, 3, blend(body, c, 0.35f + 0.4f * on)); face(if (toUs) 0 else 3, if (toUs) 1 else 2, if (toUs) 5 else 6, if (toUs) 4 else 7, blend(body, -1, 0.05f)); val left = x > eyeX; face(if (left) 0 else 1, if (left) 3 else 2, if (left) 7 else 6, if (left) 4 else 5, blend(body, -1, 0.14f))
            face(if (toUs) 3 else 0, if (toUs) 2 else 1, if (toUs) 6 else 5, if (toUs) 7 else 4, blend(body, 0xFF9CC8FF.toInt(), 0.20f)); face(4, 5, 6, 7, blend(body, -1, 0.24f))
        }
        val back = -0.9f * nose; val face1 = if (toUs) nose else back; for (k in intArrayOf(-1, 1)) if (see(x + k * 0.030f, y + 0.007f, z + face1) > 0) later(at[0], at[1], near * (if (toUs) 0.050f else 0.036f) * (0.7f + 0.5f * on) + 1f, lamp, clear * (0.45f + 0.55f * on))
        later(px, py + near * 0.012f, near * 0.085f, c, clear * 0.30f * on)
    }
    private fun city() {
        // Six lanes of traffic, two on the road and four in the air. Each belongs to a part of the sound: the bass drives below, the treble flies on top.
        for (l in 5 downTo 0) {
            val toUs = l % 2 == 0; val x = (if (toUs) -1f else 1f) * (if (l < 2) 0.20f else 0.30f - 0.05f * (l / 2 - 1)); val y = when (l / 2) { 0 -> 0.018f; 1 -> 0.80f; else -> 1.95f }; val gap = if (l < 2) 1.7f else 2.6f; val q0 = (l + 0.5f) / 6f; val on = m.level(q0); val slow1 = calm(q0)
            lane[l] = (lane[l] + dt * ((if (toUs) -1f else 1f) * (0.9f + 0.9f * m.loud + 1.5f * wow) - 0f)) % (gap * 512); val first = kotlin.math.floor((way - lane[l]) / gap).toInt()
            for (k in 11 downTo -1) { val i = first + k; val z = i * gap + lane[l] - way + gap * 0.6f * (pick(i and 511, l) - 0.5f); if (z < 0.2f || z > 24f || pick(i and 511, l + 20) > 0.45f + 0.5f * slow1) continue
                car(x + 0.03f * (pick(i and 511, l + 9) - 0.5f), y + (if (l < 2) 0f else 0.10f * pick(i and 511, l + 5) + 0.012f * sin(clock * 2f + i) + 0.02f * hop), z, toUs, tone(pick(i and 511, l + 30)), 0.25f + 0.9f * on, 0.25f + 0.9f * slow1 + 1.6f * wow) }
        }
        light = false; allLights(); fish()
    }
    private val lane = FloatArray(6)
    /** A koi made of light that swims ahead of us between the houses. It follows its own path, so its body bends as it turns; each rib is one note. */
    private var swim = 0f
    private fun fish() {
        swim += dt * (0.55f + 0.85f * m.loud + 0.5f * max(0f, hop) + 1.6f * wow); val k = 64; val white = 0xFFFFF4E8.toInt(); val span = 1.34f / (k - 1)
        // Back along the path from the nose, one short step after another, so that the fish is always as long as it is
        val my = eyeY + 0.30f + 0.10f * wow; val mz = 2.55f - 0.5f * wow; var a = swim
        for (i in 0 until k) {
            val u = i / (k - 1f); val sway = 0.036f * u * (0.6f + 0.8f * m.loud) * sin(clock * 4.2f - u * 6.5f); val dx = 0.40f * cos(a); val dy = -0.31f * sin(a * 0.5f + 0.6f); val d = hypot(dx, dy) + 0.02f
            koi[i * 3] = 0.40f * sin(a) - dy / d * sway; koi[i * 3 + 1] = my + 0.66f * cos(a * 0.5f + 0.6f) + dx / d * sway; koi[i * 3 + 2] = mz + 0.20f * sin(a * 0.5f) + 0.08f * u; a -= span / d
        }
        // A shadow behind it, so that it stands out from the lights of the houses
        var whole = true; val knots = FloatArray(9 * 3) { 0f }; for (i in 0 until 9) { val j = i * (k - 1) / 8; val u = i / 8f; val d = see(koi[j * 3], koi[j * 3 + 1], koi[j * 3 + 2]); if (d < 0) { whole = false; break }; knots[i * 3] = at[0]; knots[i * 3 + 1] = at[1]; knots[i * 3 + 2] = s * 0.92f / d * (0.022f + 0.125f * smooth(u * 4.4f + 0.10f) * (1 - smooth((u - 0.20f) / 0.76f) * 0.88f)) }
        if (whole) { flat = 1f; form(knots, 6, 0.70f) { 0xFF0A0818.toInt() }; flat = 0f }
        light = true
        fun side(i: Int, o: Int): Float { val p0 = max(0, i - 2) * 3; val p1 = min(k - 1, i + 2) * 3; val dx = koi[p1] - koi[p0]; val dy = koi[p1 + 1] - koi[p0 + 1]; val d = hypot(dx, dy) + 1e-4f; return if (o == 0) -dy / d else if (o == 1) dx / d else if (o == 2) dx / d else dy / d }
        for (i in k - 1 downTo 0) {
            val u = i / (k - 1f); val r = (0.020f + 0.132f * smooth(u * 4.4f + 0.10f) * (1 - smooth((u - 0.20f) / 0.76f) * 0.88f)) * (0.90f + 0.36f * calm(u) + 0.08f * hop) * (if (i == 0) 0.6f else 1f); val x = koi[i * 3]; val y = koi[i * 3 + 1]; val z = koi[i * 3 + 2]; val nx = side(i, 0); val ny = side(i, 1); val l = m.level(u); val scan = 0.78f + 0.22f * sin(u * 46f - clock * 9f); val many = 19
            // Its coat: three red patches on white, with ragged edges
            for (part in 0..1) { n = 0; for (j in 0 until many) { val v = (j + 0.5f * (i % 2)) / (many - 0.5f) * 2 - 1; val red = sin(u * 13f + 0.4f) + 0.7f * sin(v * 3.1f + u * 21f) > 0.15f; if (red != (part == 1)) continue; val c1 = sin(v * 1.5f) * r; if (see(x + nx * c1, y + ny * c1, z - cos(v * 1.5f) * r * 0.8f) > 0) p(at[0], at[1]) }
                dots(max(1.5f, s * 0.0062f * (0.75f + 0.55f * l)), fade(if (part == 1) blend(0xFFFF3B1E.toInt(), tone(0.8f), 0.35f) else blend(white, tone(0f), 0.30f), ((0.20f + 0.72f * l) * scan * (0.80f + 0.20f * hit)).coerceIn(0f, 1f))) }
            if (i % 5 == 2 && see(x, y, z) > 0) glow(at[0], at[1], s * (0.03f + 0.60f * r), tone(if (i % 2 == 0) 0.9f else 0.1f), 0.05f + 0.16f * l)
        }
        // Fins like a veil, whiskers and eyes. Everything soft hangs back behind the turn.
        fun ray(i0: Int, from: Float, out: Float, back: Float, soft: Float, c: Int, on: Float) {
            val b = i0 * 3; val nx = side(i0, 0); val ny = side(i0, 1); val bx = side(i0, 2); val by = side(i0, 3); var ok = true
            for (i in 0 until 12) { val v = i / 11f; val f = back * v; val g = from + out * smooth(v * 1.1f) + soft * v * v * sin(clock * 3.4f - v * 3.4f + from * 20 + out * 5); if (see(koi[b] + bx * f + nx * g, koi[b + 1] + by * f + ny * g, koi[b + 2] - 0.02f) < 0) ok = false; tx[i] = at[0]; ty[i] = at[1]; tc[i] = fade(blend(white, c, smooth(v * 1.6f)), (on * (1 - v * 0.80f)).coerceIn(0f, 1f)) }
            if (ok) thread(12, s * 0.0024f)
        }
        val tail = 0.40f + 0.60f * m.high; for (i in 0 until 23) { val v = i / 22f * 2 - 1; ray(k - 2, v * 0.012f, v * (0.17f + 0.07f * m.high), 0.40f - 0.13f * (1 - abs(v)), 0.055f, tone(0.70f + 0.30f * abs(v)), tail) }
        for (z in intArrayOf(-1, 1)) { for (i in 0 until 13) { val v = i / 12f; ray(15, z * 0.10f, z * (0.23f + 0.09f * m.mid + 0.03f * hop - 0.17f * v), 0.05f + 0.19f * v, 0.018f, tone(0.50f + 0.4f * v), 0.36f + 0.64f * m.mid) }; for (i in 0 until 7) { val v = i / 6f; ray(35, z * 0.055f, z * (0.13f - 0.08f * v), 0.05f + 0.11f * v, 0.014f, tone(0.6f + 0.3f * v), 0.18f + 0.55f * m.mid) }; ray(1, z * 0.02f, z * 0.10f, 0.05f, 0.03f, white, 0.7f)
            if (see(koi[15] + side(5, 0) * z * 0.062f, koi[16] + side(5, 1) * z * 0.062f, koi[17] - 0.05f) > 0) glow(at[0], at[1], s * 0.017f, -1, 0.85f) }
        light = false
    }

    // ---- The crowd in front of the stage. The stage is in Gallery.kt.

    private val puffs = FloatArray(32) { if (it % 4 == 2) 30f else 0f }; private var puffAt = 0; private var puffBeat = -1; private var poured = 1.25f; private var stayed = 0f; private var seed0 = 3f; private var seed1 = 8f; private var patternBeat = -1
    private val waxY = FloatArray(10) { 0.30f - 0.07f * it }; private val waxV = FloatArray(10); private val warm = FloatArray(10) { pick(it, 11) }; private val waxR = FloatArray(10) { 0.03f }
    /** Lumps of wax: warm ones rise, cool ones sink, and loud notes make their own lump swell. */
    private fun wax(o: FloatArray) {
        for (i in 0 until 10) {
            val q0 = i / 9f; val size = 0.030f + 0.026f * pick(i, 12); val l = calm(q0)
            warm[i] = (warm[i] + dt * (if (waxY[i] > 0.22f) 0.20f + 0.75f * l + 0.5f * m.bass else if (waxY[i] < -0.24f) -0.42f else -0.055f + 0.10f * l)).coerceIn(-0.2f, 1.2f)
            val push = (0.5f - warm[i]) * 0.34f * (0.7f + 0.9f * m.loud) - 0.55f * wow; waxV[i] += (push - waxV[i]) * min(1f, dt * 1.6f); waxY[i] += waxV[i] * dt
            if (waxY[i] > 0.32f) { waxY[i] = 0.32f; waxV[i] = min(0f, waxV[i]) }; if (waxY[i] < -0.35f) { waxY[i] = -0.35f; waxV[i] = max(0f, waxV[i]) }
            val r = size * (0.62f + 0.75f * l + 0.10f * hop) * (0.75f + 0.45f * smooth((waxY[i] + 0.35f) / 0.5f)); waxR[i] += (r - waxR[i]) * min(1f, dt * 5f)
            val u = ((0.40f - waxY[i]) / 0.82f).coerceIn(0f, 1f); val room = max(0f, 0.155f + 0.040f * sin(u * 2.6f + 0.35f) - 0.110f * u * u - waxR[i] * 1.15f); o[i * 4] = room * sin(i * 2.4f + clock * (0.10f + 0.05f * pick(i, 13))) * 0.92f; o[i * 4 + 1] = waxY[i]; o[i * 4 + 2] = waxR[i]; o[i * 4 + 3] = q0
        }
    }
    private var spin = 0f; private var fan1 = 0f; private var fan2 = 0f; private val rings = FloatArray(16) { if (it % 2 == 0) 9f else 0f }; private var ringBeat = -1
    private var arms = 0.5f; private val pose = FloatArray(340)

    /** Somebody seen from behind. [z] is the height of the head, [y] its middle; [k] says who it is, [up] how high the arms are and [kind] what they do. */
    private fun fan(x: Float, y: Float, z: Float, k: Int, up: Float, kind: Int, lean: Float, skin: Int, glow1: Int) {
        val far1 = z < s * 0.045f; rimLight = glow1; sunX = ((cx - x) / (s * 0.5f)).coerceIn(-0.7f, 0.7f); sunY = -0.85f; flat = 0.55f; val lx = lean * z
        val per = if (far1) 3 else 6; val coat = blend(skin, 0xFF000004.toInt(), 0.25f); val nx = x + lx * 0.4f
        // Arms that hang down or wave stand behind the body, raised ones are drawn after it
        rimLight = 0; form(floatArrayOf(nx, y + z * 1.45f, z * 0.80f, x, y + z * 2.3f, z * 1.12f, x - lx * 0.3f, y + z * 5.2f, z * 1.10f), per) { coat }; rimLight = glow1
        form(floatArrayOf(nx - z * 1.34f, y + z * 3.0f, z * 0.20f, nx - z * 1.24f, y + z * 2.05f, z * 0.27f, nx - z * 0.86f, y + z * 1.47f, z * 0.32f, nx - z * 0.34f, y + z * 1.16f, z * 0.30f, nx, y + z * 1.08f, z * 0.30f, nx + z * 0.34f, y + z * 1.16f, z * 0.30f, nx + z * 0.86f, y + z * 1.47f, z * 0.32f, nx + z * 1.24f, y + z * 2.05f, z * 0.27f, nx + z * 1.34f, y + z * 3.0f, z * 0.20f), if (far1) 2 else 4) { coat }
        form(floatArrayOf(nx, y + z * 0.95f, z * 0.24f, x + lx, y + z * 0.25f, z * 0.21f), per) { skin }
        val hx = x + lx; val hair = blend(skin, 0xFF000002.toInt(), 0.45f)
        form(floatArrayOf(hx - lx * 0.1f, y - z * 0.56f, z * 0.05f, hx, y - z * 0.40f, z * 0.29f, hx, y - z * 0.08f, z * 0.40f, hx, y + z * 0.24f, z * 0.33f, hx, y + z * 0.44f, z * 0.17f), per) { hair }
        val swing = z * 0.22f * sin(clock * 5f + k) * (0.3f + max(0f, hop))
        when (k % 7) {
            1, 4 -> form(floatArrayOf(hx, y - z * 0.52f, z * 0.22f, hx, y - z * 0.12f, z * 0.43f, hx - swing * 0.3f, y + z * 0.55f, z * 0.43f, hx - swing, y + z * 1.30f, z * 0.36f, hx - swing * 1.4f, y + z * 1.80f, z * 0.10f), per) { hair }
            2 -> { form(floatArrayOf(hx, y - z * 0.30f, z * 0.14f, hx - swing * 0.6f, y + z * 0.35f, z * 0.17f, hx - swing * 1.8f, y + z * 1.25f, z * 0.06f), per) { hair } }
            3 -> oval(hx, y - z * 0.68f, z * 0.20f, z * 0.18f, 0f, hair, blend(hair, glow1, 0.55f))
            5 -> { form(floatArrayOf(hx - z * 0.44f, y - z * 0.16f, z * 0.05f, hx, y - z * 0.24f, z * 0.10f, hx + z * 0.44f, y - z * 0.16f, z * 0.05f), per) { hair } }
            6 -> for (i in 0 until (if (far1) 5 else 9)) { val a = i * TAU / (if (far1) 5 else 9); oval(hx + cos(a) * z * 0.36f, y - z * 0.18f + sin(a) * z * 0.34f, z * 0.24f, z * 0.24f, 0f, hair, blend(hair, glow1, if (sin(a) < 0) 0.42f else 0.05f)) }
        }
        for (d in intArrayOf(-1, 1)) {
            val mine = when (kind) { 0 -> up; 1 -> if (d == (if (k % 2 == 0) 1 else -1)) up else 0f; 2 -> if (d == 1) 0.72f else 0f; 3 -> 0f; else -> up }; if (mine < 0.06f) continue
            // The shoulder turns the arm up, the elbow stays bent a little, and the hand comes last
            val a0 = mixed(0.9f, -1.22f - 0.12f * pick(k, 5), mine); val sway1 = 0.16f * sin(clock * 2.6f + k * 1.3f) * mine; val sx = nx + d * z * 0.98f; val sy = y + z * 1.55f; val ex = sx + d * cos(a0 + 0.42f) * z * 1.22f; val ey = sy + sin(a0 + 0.42f) * z * 1.22f; val a1 = if (kind == 4) mixed(a0, -2.15f, mine) else a0 - 0.52f - 0.25f * pick(k, 6) + sway1 * d; val wx = ex + d * cos(a1) * z * 1.18f; val wy = ey + sin(a1) * z * 1.18f
            form(floatArrayOf(sx - d * z * 0.10f, sy + z * 0.10f, z * 0.30f, mixed(sx, ex, 0.5f), mixed(sy, ey, 0.5f) + z * 0.03f, z * 0.235f, ex, ey, z * 0.185f, mixed(ex, wx, 0.4f), mixed(ey, wy, 0.4f), z * 0.185f, wx, wy, z * 0.105f), per) { u -> if (u < 0.36f && k % 3 != 0) coat else skin }
            val hxx = d * cos(a1); val hyy = sin(a1); val px = wx + hxx * z * 0.20f; val py = wy + hyy * z * 0.20f
            if (kind == 1 && k % 3 == 0) form(floatArrayOf(wx, wy, z * 0.12f, px, py, z * 0.20f, px + hxx * z * 0.18f, py + hyy * z * 0.18f, z * 0.15f), 3) { skin } else {
                form(floatArrayOf(wx, wy, z * 0.11f, px, py, z * 0.165f, px + hxx * z * 0.16f, py + hyy * z * 0.16f, z * 0.145f), 3) { skin }
                if (!far1) { for (f in 0 until 4) { val b = (f - 1.5f) * (if (kind == 2) 0.10f else 0.20f); val c1 = hxx * cos(b) - hyy * sin(b); val c2 = hxx * sin(b) + hyy * cos(b); val r0 = z * 0.24f; val r1 = z * (0.52f + 0.05f * (1.5f - abs(f - 1.5f))); val ox = -hyy * (f - 1.5f) * z * 0.075f; val oy = hxx * (f - 1.5f) * z * 0.075f; form(floatArrayOf(px + c1 * r0 + ox, py + c2 * r0 + oy, z * 0.048f, px + c1 * r1 + ox, py + c2 * r1 + oy, z * 0.034f), 2) { skin } }
                    val b = -d * 0.95f; val c1 = hxx * cos(b) - hyy * sin(b); val c2 = hxx * sin(b) + hyy * cos(b); form(floatArrayOf(px, py, z * 0.06f, px + c1 * z * 0.34f, py + c2 * z * 0.34f, z * 0.04f), 2) { skin } }
            }
            if (kind == 2) { // A phone that films the stage: its picture is a small bright copy of the great screen
                val u1 = z * 0.30f; val v1 = z * 0.54f; val mx = px + hxx * z * 0.30f; val my = py - z * 0.42f; q(mx - u1, my - v1, mx + u1, my - v1, mx + u1, my + v1, mx - u1, my + v1, 0xFF050508.toInt(), 0xFF050508.toInt()); val g = 0.86f; q(mx - u1 * g, my - v1 * 0.92f, mx + u1 * g, my - v1 * 0.92f, mx + u1 * g, my + v1 * 0.92f, mx - u1 * g, my + v1 * 0.92f, blend(tone(0.2f), DARK, 0.45f), blend(tone(0.7f), DARK, 0.25f))
                oval(mx, my, u1 * 0.52f, u1 * 0.52f, 0f, blend(tone(0.5f), -1, 0.3f + 0.5f * hit), tone(0.8f)); later(mx, my, z * 1.0f, tone(0.5f), 0.22f)
            }
        }
        rimLight = 0; flat = 0f
    }
    /** [day] is the festival in the open air, in the evening sun and covered in colour. */
    private fun powder(k: Int) = when (k) { 0 -> 0xFFFA1A73.toInt(); 1 -> 0xFFFFB80D.toInt(); 2 -> 0xFF1AB852.toInt(); 3 -> 0xFF1A80F2.toInt(); 4 -> 0xFF9433E0.toInt(); else -> 0xFFFF6614.toInt() }
    private fun crowd(day: Boolean) {
        val tall = h / s; val low = if (day) cy + (tall * 0.5f - (0.42f + 0.06f * (tall - 1))) * s else cy + (tall * 0.5f - (0.52f + 0.10f * (tall - 1))) * s; val below = h - low; dusk = 0xFF010104.toInt()
        val aim = (0.58f + 0.45f * m.energy + 0.35f * m.loud + 0.35f * m.build + 1.2f * wow).coerceIn(0f, 1f); arms += (aim - arms) * min(1f, dt * 1.8f)
        val sizes = floatArrayOf(0.0150f, 0.0200f, 0.0275f, 0.038f, 0.053f, 0.074f, 0.102f, 0.140f); val at1 = floatArrayOf(0.05f, 0.090f, 0.145f, 0.22f, 0.325f, 0.465f, 0.65f, 0.90f); var id = 0; val half = w / 2 + s * 0.1f
        for (r in (if (day) 3 else 0) until 8) {
            val z = s * sizes[r]; val gap = z * (if (r < 3) 2.30f else 2.55f); val many = min(26, (half * 2 / gap).toInt() + 1); val y0 = low + below * at1[r]
            for (i in 0 until many) {
                val k = r * 40 + i; val x = cx + ((i + 0.5f * (r % 2) - (many - 1) / 2f) + 0.42f * (pick(k, 1) - 0.5f)) * gap; val note = min(1f, abs(x - cx) / half); val g = calm(note); val late = 0.5f + 0.5f * sin(k * 2.1f)
                // Everybody jumps a little differently, and with the note above them
                val lift = (0.30f * hop * (0.6f + 0.8f * g) + 0.30f * g + 0.9f * wow * abs(sin(clock * 7.4f + late * 0.7f))) * z * (0.7f + 0.6f * pick(k, 2)); val p1 = pick(k, 3); val kind = if (day && p1 in 0.62f..0.76f) 0 else if (p1 < 0.38f) 0 else if (p1 < 0.62f) 1 else if (p1 < 0.76f && r in 3..5) 2 else if (p1 < 0.88f) 3 else 4
                val want = (arms * 1.35f - 0.35f * pick(k, 4) + 0.35f * g + 0.10f * hop).coerceIn(0f, 1f); pose[k] += (want - pose[k]) * min(1f, dt * 5f)
                val depth = r / 7f; val body = blend(blend(tone(0.35f), 0xFF05050C.toInt(), 0.80f), 0xFF030307.toInt(), smooth(depth * 1.6f)); val rim = blend(0xFF05050C.toInt(), blend(tone(note), -1, 0.15f), ((0.30f + 0.85f * m.level(note) + 0.25f * hit) * (1 - 0.42f * depth)).coerceIn(0f, 1f))
                val dyed = powder((k * 5) % 6); fan(x, y0 - lift + z * 0.5f * (pick(k, 7) - 0.5f), z, k, pose[k], kind, 0.10f * sin(clock * 2.2f + k * 0.9f) + 0.05f * hop, if (day) blend(blend(0xFF3A2024.toInt(), dyed, 0.34f), 0xFF160C12.toInt(), 0.30f + 0.45f * depth) else body, if (day) blend(dyed, 0xFFFFD9A0.toInt(), 0.55f) else rim)
            }
            allLights()
            // Mist hangs between the rows, so that the far ones fade into the light
            if (day && r < 7) { val y1 = y0 + z * 1.0f; for (j in 0..5) { val c = powder((j + r) % 6); val x1 = w * (j / 5f) + sin(clock * 0.3f + r * 2 + j) * s * 0.05f; light = false; for (v in 0..2) glow(x1 + (v - 1) * s * 0.10f, y1 + z * 1.2f, s * (0.13f + 0.05f * r), c, 0.10f + 0.16f * calm(j / 5f)) } }
            if (!day && r < 6) { val y1 = y0 + z * 1.0f; val c = fade(blend(tone(0.45f), tone(0.8f), r / 6f), (0.15f - 0.022f * r) * (0.5f + 0.9f * m.loud)); q(0f, y1 - z * 2.2f, w, y1 - z * 2.2f, w, y1 + z * 2.4f, 0f, y1 + z * 2.4f, c and 0xFFFFFF, c) }
        }
        // Paper snow after a drop
        if (!day && wow > 0.02f) for (i in 0 until 110) { val fall = fract(pick(i, 1) + clock * (0.16f + 0.10f * pick(i, 2))); val x = pick(i, 3) * w + s * 0.04f * sin(clock * 2 + i); val y = fall * h; val a = clock * (3f + 4 * pick(i, 4)) + i; val r = s * (0.004f + 0.006f * pick(i, 5)); val c1 = cos(a) * r; val s1 = sin(a * 0.7f) * r; q(x - c1, y - s1, x + c1 * 0.4f, y - r, x + c1, y + s1, x - c1 * 0.4f, y + r, fade(blend(tone(pick(i, 6)), -1, 0.35f * abs(cos(a))), min(1f, wow * 1.6f)), fade(tone(pick(i, 6)), min(1f, wow * 1.6f))) }
    }

    // ---- A ring of glowing pillars, red on one side and blue on the other

    private val order = Array(400) { it }; private val deep = FloatArray(400)
    private fun sorted(k: Int) { java.util.Arrays.sort(order, 0, k, compareBy { deep[it] }) }
    private val tallest = FloatArray(80)
    private fun pillars() {
        turnTo(clock * 0.16f + 0.10f * hop, 0.70f + 0.12f * sin(clock * 0.21f) - 0.10f * hop - 0.12f * wow); unit = min(s * 0.425f, h * 0.31f); eye = 4.2f; midY = cy + s * 0.12f; val ring = 1f - 0.24f * m.build + 0.17f * wow + 0.04f * hop; val k = 60; dusk = 0xFF16040E.toInt(); val red = blend(0xFFFF2424.toInt(), tone(1f), 0.6f); val blue = blend(0xFF3A58FF.toInt(), tone(0f), 0.6f)
        fun place(i: Int): Float = i * TAU / k
        for (i in 0 until k) { val q = i / k.toFloat(); val l = m.level(if (q < 0.5f) q * 2 else 2 - q * 2); val aim = 0.035f + 1.25f * l * l * (0.75f + 0.25f * pick(i, 1)) + 0.10f * hit * l + 0.09f * (1 - m.loud) * (0.5f + 0.5f * sin(i * TAU / k * 3 - clock * 2.1f)) + 0.45f * wow * (0.5f + 0.5f * sin(i * TAU / k * 2 - clock * 7f)); tallest[i] += (aim - tallest[i]) * min(1f, dt * (if (aim > tallest[i]) 26f else 7f)); order[i] = i; space(cos(place(i)) * ring, 0f, sin(place(i)) * ring); deep[i] = at[2] }
        for (i in k until order.size) order[i] = i
        sorted(k)
        fun ink(i: Int): Int { space(cos(place(i)) * ring, 0f, sin(place(i)) * ring); return blend(red, blue, smooth((at[0] - cx) / (s * 0.5f) + 0.5f)) }
        light = true; for (i in 0 until k step 2) { val a = place(i); space(cos(a) * ring, 0f, sin(a) * ring); glow(at[0], at[1], s * (0.05f + 0.16f * tallest[i]), ink(i), 0.10f + 0.30f * tallest[i]) }
        // What the floor gives back
        for (o1 in 0 until k) { val i = order[o1]; val a = place(i); val c = ink(i); box(cos(a) * ring, sin(a) * ring, 0.030f, 0.030f, a, 0f, -tallest[i] * 0.80f, fade(c, 1f), c, 0.26f, 0f) }
        light = false
        for (o1 in 0 until k) { val i = order[o1]; val a = place(i); val c = ink(i); val hot = tallest[i].coerceIn(0f, 1f); box(cos(a) * ring, sin(a) * ring, 0.036f, 0.036f, a, 0f, tallest[i], lit(c, 0.85f), blend(c, -1, 0.20f + 0.22f * hot), 0.94f, 0.45f)
            space(cos(a) * ring, tallest[i], sin(a) * ring); later(at[0], at[1], s * (0.018f + 0.045f * hot), blend(c, -1, 0.3f), 0.18f + 0.34f * hot) }
        // Two little rings of light turn in the middle
        light = true; for (r in 0 until 3) { val rad = (0.20f + 0.13f * r) * (1 + 0.16f * hop + 0.5f * wow); val way = if (r % 2 == 0) 1 else -1; for (i in 0 until 36) { val a = i * TAU / 36 + way * go * (0.35f - 0.07f * r); val on = m.level(fract(i / 36f * 2)); if ((i + r * 5) % 12 > 8) continue
            space(cos(a) * rad, 0.02f + 0.16f * on * on, sin(a) * rad); val c = blend(red, blue, smooth((at[0] - cx) / (s * 0.26f) + 0.5f)); glow(at[0], at[1], s * (0.007f + 0.010f * on), blend(c, -1, 0.3f), 0.30f + 0.7f * on) } }
        light = false
    }

    // ---- A table of light: rings, wire cubes and a wave of threads over it

    private fun hologram() {
        turnTo(0.785f + 0.50f * sin(clock * 0.13f), 0.58f + 0.10f * sin(clock * 0.19f)); unit = min(s * 0.25f, max(w, h) * 0.165f); eye = 9f; midY = cy + unit * 0.9f; val cyan = blend(0xFF2CF0E8.toInt(), tone(0f), 0.5f); val violet = blend(0xFFB04CF0.toInt(), tone(1f), 0.5f); dusk = 0xFF04050E.toInt()
        // The slabs it stands on
        for (i in -2..2) for (j in -2..2) { if (abs(i) + abs(j) > 3) continue; val x = i * 2.1f; val z = j * 2.1f; val y0 = -0.10f - 0.10f * pick(i + 9, j + 9) - 0.06f * m.bass * pick(i + 3, j + 5); val hot = m.level(pick(i + 7, j + 2)); fun X(a: Float, b: Float) { space(x + a, y0, z + b) }
            X(-1f, -1f); val ax = at[0]; val ay = at[1]; X(1f, -1f); val b1 = at[0]; val b2 = at[1]; X(1f, 1f); val c1 = at[0]; val c2 = at[1]; X(-1f, 1f); val d1 = at[0]; val d2 = at[1]; q(ax, ay, b1, b2, c1, c2, d1, d2, 0xFF0A0C1C.toInt(), 0xFF0E1226.toInt())
            q(d1, d2, c1, c2, c1, c2 + unit * 0.10f, d1, d2 + unit * 0.10f, 0xFF060814.toInt(), 0xFF030409.toInt()); q(b1, b2, c1, c2, c1, c2 + unit * 0.10f, b1, b2 + unit * 0.10f, 0xFF080A18.toInt(), 0xFF030409.toInt())
            hair(d1, d2, c1, c2, 1.4f, cyan, 0.10f + 0.35f * hot); hair(b1, b2, c1, c2, 1.4f, cyan, 0.10f + 0.35f * hot); if ((i + j * 3 + 20) % 4 == 0) { light = true; n = 0; for ((a, b) in listOf(-0.8f to 0.9f, 0.55f to 0.9f, 0.9f to 0.55f, 0.9f to -0.8f)) { X(a, b); p(at[0], at[1]) }; glowing(s * 0.0032f, cyan, 0.35f + 0.65f * hot); light = false } }
        light = true
        fun ring(r: Float, y: Float, from: Float, to: Float, wide: Float, c: Int, on: Float) { n = 0; val k = max(6, ((to - from) / TAU * 72).toInt()); for (i in 0..k) { val a = from + (to - from) * i / k; space(cos(a) * r, y, sin(a) * r); p(at[0], at[1]) }; line(wide, fade(c, on)) }
        for (i in 0 until 9) { val r = (0.42f + 0.10f * i) * (1 + 0.09f * hop - 0.25f * m.build + 0.35f * wow); val l = m.level(i / 8f); val a = go * (0.5f - 0.09f * i) * (if (i % 2 == 0) 1 else -1); ring(r, 0.02f + 0.03f * i * m.kick, a, a + TAU * (0.45f + 0.5f * l), s * (0.0030f + 0.0062f * l), blend(violet, -1, 0.20f + 0.35f * l), 0.55f + 0.45f * l) }
        ring(1.62f, 0f, 0f, TAU, s * 0.0026f, violet, 0.85f); ring(2.15f, 0f, 0f, TAU, s * 0.0020f, violet, 0.55f); ring(2.75f, 0f, 0f, TAU, s * 0.0018f, cyan, 0.38f)
        n = 0; for (i in 0 until 120) { val a = i * TAU / 120; val l = m.level(pong(i / 60f)); val r = 1.66f + 0.42f * l * l + (if (i % 5 == 0) 0.05f else 0f); space(cos(a) * 1.62f, 0f, sin(a) * 1.62f); val x = at[0]; val y = at[1]; space(cos(a) * r, 0f, sin(a) * r); p(x, y); p(at[0], at[1]) }; lines(s * 0.0013f, fade(violet, 0.65f))
        n = 0; for (i in 0 until 48) { val a = i * TAU / 48 + 0.05f * go; val r = 2.18f + 0.35f * pick(i, 4) * m.level(i / 47f); space(cos(a) * 2.15f, 0f, sin(a) * 2.15f); val x = at[0]; val y = at[1]; space(cos(a) * r, 0f, sin(a) * r); p(x, y); p(at[0], at[1]) }; lines(s * 0.0012f, fade(cyan, 0.45f))
        space(0f, 0.1f, 0f); glow(at[0], at[1], unit * 1.1f, violet, 0.25f + 0.35f * m.kick)
        // Cubes of glass that ride on the notes
        for (i in 0 until 11) { val a = i * 2.399f + clock * (0.05f + 0.05f * pick(i, 2)); val r = (0.85f + 0.155f * i) * (1 + 0.35f * wow); val l = m.level(i / 10f); val soft1 = calm(i / 10f); val z = (0.13f + 0.12f * pick(i, 1)) * (1 + 0.35f * soft1); val tumble = clock * (0.4f + 0.6f * pick(i, 3)) + 1.2f * hop * (if (i % 2 == 0) 1 else -1) + 5f * wow; val tc1 = cos(tumble); val ts1 = sin(tumble); val y = 0.35f + 0.12f * i + 0.75f * soft1 + 0.05f * sin(clock * 0.7f + i); val c = if (i % 4 == 1) cyan else violet; val x = cos(a) * r; val zz = sin(a) * r; val lid = if (i % 3 == 0) 0.35f else 1f
            n = 0; fun v(a1: Int, b1: Int, c1: Int) { space(x + (a1 * tc1 - c1 * ts1) * z * 1.1f, y + b1 * z * lid, zz + (a1 * ts1 + c1 * tc1) * z * 1.1f); p(at[0], at[1]) }
            for (u in intArrayOf(-1, 1)) for (t in intArrayOf(-1, 1)) { v(-1, u, t); v(1, u, t); v(u, -1, t); v(u, 1, t); v(u, t, -1); v(u, t, 1) }
            val keep = n; for (f in 0 until keep / 4) { val o1 = f * 4; bar(xy[o1], xy[o1 + 1], xy[o1 + 2], xy[o1 + 3], s * (0.0028f + 0.0030f * l), fade(blend(c, -1, 0.25f), 0.60f + 0.40f * l)) }; n = 0
            space(x, y + z * lid, zz); val tx1 = at[0]; val ty1 = at[1]; space(x, y - z * lid, zz); glow((tx1 + at[0]) / 2, (ty1 + at[1]) / 2, unit * z * 2.1f, c, 0.10f + 0.40f * l); space(x, 0f, zz); hair(at[0], at[1], tx1, ty1, 1.1f, c, 0.10f + 0.25f * l) }
        // The wave: many threads side by side, with pearls on them
        for (r in 0 until 2) for (j in 0 until 20) {
            val z = (j / 19f - 0.5f) * 0.62f + (if (r == 0) 0.55f else -1.6f); val steps = 84; val c = if (r == 0) cyan else blend(cyan, violet, 0.35f)
            for (i in 0..steps) { val u = i / steps.toFloat(); val x = (u - 0.5f) * 6.4f; val l = calm(pong(u * 2)); val y = 0.85f + 0.10f * hop + r * 0.5f + (0.30f + 0.75f * l) * sin(u * 11f - go * 1.1f + r * 2 + z * 0.8f) * (0.35f + 0.65f * sin(u * PI.toFloat())) + 0.10f * sin(u * 23f + go + j * 0.12f); val tw = z + 0.22f * sin(u * 7f + go * 0.4f) * (j / 19f - 0.5f); space(x, y, tw); tx[i] = at[0]; ty[i] = at[1]; tc[i] = fade(blend(c, -1, 0.35f * l), (0.24f + 0.62f * l) * smooth(u * 7) * smooth((1 - u) * 7) * (if (r == 0) 1f else 0.5f)) }
            if (j % 2 == 0) { n = 0; for (i in 2..steps - 2 step 2) p(tx[i], ty[i]); dots(s * 0.0045f, fade(blend(c, -1, 0.45f), if (r == 0) 0.75f else 0.35f)) }
            thread(steps + 1, s * 0.0024f)
        }
        light = false
    }

    // ---- A castle on an island between the stars

    private class Tower(val x: Float, val z: Float, val r: Float, val y0: Float, val y1: Float, val tip: Float, val sides: Int, val turn: Float, val id: Int)
    private val castle: List<Tower> by lazy {
        val l = ArrayList<Tower>(); var id = 0; val q4 = (PI / 4).toFloat()
        fun add(x: Float, z: Float, r: Float, y0: Float, y1: Float, tip: Float, sides: Int = 8, turn: Float = 0f) { l += Tower(x, z, r, y0, y1, tip, sides, turn, id++) }
        add(0f, 0f, 2.25f, -0.55f, 0f, 0f, 4, q4); add(0f, 0f, 1.62f, 0f, 0.52f, 0f, 4, q4); add(0f, 0f, 1.12f, 0.52f, 1.12f, 0f, 4, q4); add(0f, 0f, 0.70f, 1.12f, 1.85f, 0f, 4, q4)
        for (i in intArrayOf(-1, 1)) for (j in intArrayOf(-1, 1)) { add(i * 1.55f, j * 1.55f, 0.20f, -0.55f, 0.55f, 0.75f); add(i * 1.12f, j * 1.12f, 0.19f, 0f, 1.20f, 0.85f); add(i * 0.77f, j * 0.77f, 0.17f, 0.52f, 1.90f, 0.95f); add(i * 0.46f, j * 0.46f, 0.13f, 1.12f, 2.55f, 0.95f) }
        for (k in 0 until 4) { val a = k * TAU / 4; val c = cos(a); val d = sin(a); add(c * 1.58f, d * 1.58f, 0.13f, -0.55f, 0.30f, 0.62f); add(c * 1.14f, d * 1.14f, 0.15f, 0f, 0.92f, 0.70f); add(c * 0.80f, d * 0.80f, 0.13f, 0.52f, 1.62f, 0.80f)
            for (u in intArrayOf(-1, 1)) { add(c * 1.58f - d * u * 0.80f, d * 1.58f + c * u * 0.80f, 0.075f, -0.55f, 0.10f, 0.42f, 6); add(c * 1.14f - d * u * 0.56f, d * 1.14f + c * u * 0.56f, 0.075f, 0f, 0.72f, 0.45f, 6) } }
        add(0f, 0f, 0.30f, 1.85f, 2.95f, 1.55f); l
    }
    private fun cathedral() {
        turnTo(0.62f + 0.62f * sin(clock * 0.11f), 0.36f + 0.05f * sin(clock * 0.19f)); unit = if (h > w) min(s * 0.182f, h * 0.115f) else s * 0.138f; eye = 11f; val bob = unit * (0.06f * sin(clock * 0.7f) - 0.10f * hop); midY = cy + bob + 0.02f * h + unit * (if (h > w) 1.35f else 1.45f); dusk = 0xFF070A16.toInt(); val stone = 0xFF5A6A86.toInt(); val fire = blend(0xFFFF8A2C.toInt(), tone(1f), 0.5f); val ice = blend(0xFF2CD8E0.toInt(), tone(0f), 0.5f)
        light = true; space(0f, 1.1f, 0f); glow(at[0], at[1], unit * 3.0f, blend(fire, tone(0.5f), 0.4f), 0.22f + 0.25f * m.kick)
        // The rock below, and light that pours from it
        for (i in 0 until 26) { val a = i * TAU / 26; val r = 1.55f / max(abs(cos(a)), abs(sin(a))).coerceAtLeast(0.72f); val l = m.level(pong(i / 13f)); space(cos(a) * r, -0.55f, sin(a) * r); val x = at[0]; val y = at[1]; shaft(x, y, x + (x - cx) * 0.05f, y + unit * (1.2f + 2.4f * l), unit * 0.06f, unit * 0.13f, if (i % 5 == 0) fire else ice, 0.10f + 0.55f * l) }
        light = false
        for (i in 0 until 60) { val a = i * TAU / 60; val r = 1.5f / max(abs(cos(a)), abs(sin(a))).coerceAtLeast(0.72f) * (0.55f + 0.45f * pick(i, 1)); space(cos(a) * r, -0.55f, sin(a) * r); val x = at[0]; val y = at[1]; val z = unit * (0.35f + 0.75f * pick(i, 2)); val wide = unit * 0.13f; q(x - wide, y, x + wide, y, x + wide * 0.1f, y + z, x - wide * 0.1f, y + z, lit(stone, 0.30f + 0.2f * pick(i, 3)), lit(ice, 0.10f)) }
        // Two bridges reach out into nothing
        for ((bi, a) in floatArrayOf(0f, TAU / 4).withIndex()) { val c = cos(a); val d = sin(a); for (k in 0 until 9) { val r = 1.65f + k * 0.21f; for (u in intArrayOf(-1, 1)) { space(c * r - d * u * 0.10f, -0.42f, d * r + c * u * 0.10f); val x = at[0]; val y = at[1]; space(c * (r + 0.21f) - d * u * 0.10f, -0.42f, d * (r + 0.21f) + c * u * 0.10f); q(x, y - unit * 0.10f, at[0], at[1] - unit * 0.10f, at[0], at[1] + unit * 0.05f, x, y + unit * 0.05f, lit(stone, if (u > 0) 0.75f else 0.4f), lit(stone, 0.2f)); val l = m.level((k + bi * 4) / 13f); if (u > 0) { q(x, y + unit * 0.05f, x + unit * 0.035f, y + unit * 0.05f, x + unit * 0.02f, y + unit * (0.30f + 0.2f * pick(k, 5)), x, y + unit * (0.30f + 0.2f * pick(k, 5)), lit(stone, 0.35f), lit(stone, 0.1f)); light = true; glow(x, y - unit * 0.14f, unit * (0.05f + 0.10f * l), fire, 0.3f + 0.7f * l); light = false } } } }
        val k = castle.size; for (i in 0 until k) { val t = castle[i]; order[i] = i; space(t.x, t.y0, t.z); deep[i] = if (t.sides == 4) -10f + t.y0 else at[2] + t.y0 * 0.0f }
        for (i in k until order.size) order[i] = i
        sorted(k)
        // Towers behind the keep come before it; each storey hides what stands behind
        val storeys = castle.filter { it.sides == 4 }; val done = HashSet<Int>()
        for (o1 in 0 until k) { val t = castle[order[o1]]; if (t.sides != 4 && t.id != k - 1 && deep[order[o1]] < 1f) { tower(t, stone, fire, ice); done += t.id } }
        for (b in storeys) tower(b, stone, fire, ice)
        tower(castle[k - 1], stone, fire, ice)
        for (o1 in 0 until k) { val t = castle[order[o1]]; if (t.sides != 4 && t.id != k - 1 && t.id !in done) tower(t, stone, fire, ice) }
    }
    private fun tower(t: Tower, stone: Int, fire: Int, ice: Int) {
        val big = t.sides == 4; val part = 1 + wow * (if (big) 0.02f else 0.30f); val lift = if (t.r > 0.29f && !big) wow * 0.16f * 1.67f + 0.06f * hop else if (big) wow * 0.16f * (t.y0 + 0.55f) + 0.02f * hop * (t.y0 + 1) else 0.20f * calm(pick(t.id, 4)) + wow * (0.25f + 0.55f * pick(t.id, 5)) + 0.03f * hop; val tx0 = t.x * part; val tz0 = t.z * part; val ya0 = t.y0 + lift - (if (big) 0f else 0.10f); val ya1 = t.y1 + lift; val top = if (t.tip > 0) t.r * 1.12f else t.r
        for (i in 0 until t.sides) {
            val a0 = t.turn + i * TAU / t.sides; val a1 = a0 + TAU / t.sides; val am = (a0 + a1) / 2
            space(tx0 + cos(a0) * t.r, ya0, tz0 + sin(a0) * t.r); val x0 = at[0]; val y0 = at[1]; space(tx0 + cos(a1) * t.r, ya0, tz0 + sin(a1) * t.r); val x1 = at[0]; val y1 = at[1]; space(tx0 + cos(a1) * top, ya1, tz0 + sin(a1) * top); val x2 = at[0]; val y2 = at[1]; space(tx0 + cos(a0) * top, ya1, tz0 + sin(a0) * top); val x3 = at[0]; val y3 = at[1]
            if ((x1 - x0) * (y3 - y0) - (y1 - y0) * (x3 - x0) < 0) continue
            val mid = (x0 + x1) / 2; space(tx0, ya0, tz0); val lean = ((mid - at[0]) / (unit * t.r * 0.95f)).coerceIn(-1f, 1f); val warm = blend(stone, fire, 0.10f + 0.22f * max(0f, lean)); val cold = blend(warm, ice, 0.30f * max(0f, -lean)); val g = 0.50f + 0.34f * abs(lean - 0.1f) + 0.12f * pick(t.id, i)
            q(x0, y0, x1, y1, x2, y2, x3, y3, lit(blend(cold, fire, 0.22f), g * 0.75f), lit(cold, g * 1.05f))
            fun X(u: Float, v: Float) = mixed(mixed(x0, x1, u), mixed(x3, x2, u), v)
            fun Y(u: Float, v: Float) = mixed(mixed(y0, y1, u), mixed(y3, y2, u), v)
            // Edges, string courses and rows of pointed windows
            hair(x0, y0, x3, y3, 1.1f, lit(cold, 1.25f), 0.65f); for (r in 1..(if (big) 2 else 3)) { val v = r / (if (big) 2f else 3f); hair(X(0f, v), Y(0f, v), X(1f, v), Y(1f, v), 1.3f, lit(cold, 1.3f), 0.55f) }
            val cols = if (big) max(5, (t.r * 8).toInt()) else 1; val rows = if (big) 2 else max(2, ((t.y1 - t.y0) * 5f).toInt()); val wide = abs(x1 - x0) / cols
            if (wide > 1.2f) for (c in 0 until cols) { if (big) { val u = c / cols.toFloat(); q(X(u, 0f) - wide * 0.09f, Y(u, 0f), X(u, 0f) + wide * 0.09f, Y(u, 0f), X(u, 1.06f) + wide * 0.05f, Y(u, 1.06f), X(u, 1.06f) - wide * 0.05f, Y(u, 1.06f), lit(cold, g * 0.8f), lit(cold, g * 1.4f)); val y = Y(u, 1.06f); q(X(u, 1f) - wide * 0.09f, y, X(u, 1f) + wide * 0.09f, y, X(u, 1f), y - wide * 0.75f, X(u, 1f), y - wide * 0.75f, lit(cold, g * 1.4f), lit(ice, 0.7f)) }
                for (r in 0 until rows) { val u = (c + 0.5f) / cols; val l = m.level(fract(c * 0.137f + r * 0.29f + t.id * 0.113f)); val on = 0.20f + 0.80f * l; val v0 = (r + 0.16f) / rows; val v1 = (r + 0.62f) / rows; val v2 = (r + 0.84f) / rows; val du = 0.24f / cols * (if (big) 1f else 0.9f); val ink = if ((r + t.id + c) % (if (big) 5 else 3) == 0) ice else fire; val hot = blend(dusk, blend(ink, -1, 0.35f * l), on); val low = blend(dusk, ink, on * 0.75f)
                    q(X(u - du, v0), Y(u - du, v0), X(u + du, v0), Y(u + du, v0), X(u + du, v1), Y(u + du, v1), X(u - du, v1), Y(u - du, v1), hot, low); tri3(X(u - du, v1), Y(u - du, v1), X(u + du, v1), Y(u + du, v1), X(u, v2), Y(u, v2), low); if (l > 0.35f && wide > 4) { later(X(u, (v0 + v1) / 2), Y(u, (v0 + v1) / 2), wide * 0.75f, ink, l * 0.38f) } } }
        }
        if (t.tip > 0) { // The spire, its crockets and a light at the point
            space(tx0, ya1 + t.tip, tz0); val tx1 = at[0]; val ty1 = at[1]; val l = m.level(pick(t.id, 7))
            for (i in 0 until t.sides) { val a0 = t.turn + i * TAU / t.sides; val a1 = a0 + TAU / t.sides; space(tx0 + cos(a0) * top * 1.08f, ya1, tz0 + sin(a0) * top * 1.08f); val x0 = at[0]; val y0 = at[1]; space(tx0 + cos(a1) * top * 1.08f, ya1, tz0 + sin(a1) * top * 1.08f); val x1 = at[0]; val y1 = at[1]; if ((x1 - x0) * (ty1 - y0) - (y1 - y0) * (tx1 - x0) < 0) continue
                val lean = (((x0 + x1) / 2 - tx1) / (unit * top)).coerceIn(-1f, 1f); val c = lit(blend(blend(0xFF3C4C74.toInt(), ice, 0.25f * max(0f, -lean)), fire, 0.25f * max(0f, lean)), 0.55f + 0.45f * abs(lean)); q(x0, y0, x1, y1, tx1, ty1, tx1, ty1, c, lit(c, 1.3f)); hair(x0, y0, tx1, ty1, 1f, lit(c, 1.5f), 0.7f)
                val z = unit * t.r * 0.55f; q(x0 - z * 0.14f, y0, x0 + z * 0.14f, y0, x0, y0 - z * 1.3f, x0, y0 - z * 1.3f, lit(c, 1.1f), lit(ice, 0.8f)) }
            hair(tx1, ty1, tx1, ty1 - unit * 0.12f, 1.2f, 0xFFB8C8E0.toInt(), 0.9f); if (t.id % 2 == 0) { val f = unit * 0.055f; val long = unit * (0.26f + 0.10f * pick(t.id, 6)); val red = lit(if (t.id % 4 == 0) fire else ice, 0.75f); for (k in 0 until 7) { val a = k / 7f; val b = (k + 1) / 7f; 
                fun wy(q1: Float) = sin(q1 * 6f - clock * (4f + 5f * m.loud) + t.id) * unit * 0.045f * q1 - q1 * unit * 0.03f
                q(tx1 + a * long, ty1 - unit * 0.12f + wy(a), tx1 + b * long, ty1 - unit * 0.12f + wy(b), tx1 + b * long, ty1 - unit * 0.12f + wy(b) + f * (1 - b * 0.75f), tx1 + a * long, ty1 - unit * 0.12f + wy(a) + f * (1 - a * 0.75f), red, lit(red, 0.8f + 0.3f * sin(a * 9 - clock * 5))) } }; later(tx1, ty1 - unit * 0.10f, unit * (0.05f + 0.16f * l), if (t.id % 3 == 0) fire else ice, 0.25f + 0.75f * l)
        } else for (i in 0 until 4) { val a0 = t.turn + i * TAU / 4; val a1 = a0 + TAU / 4; space(tx0 + cos(a0) * t.r, ya1, tz0 + sin(a0) * t.r); val x0 = at[0]; val y0 = at[1]; space(tx0 + cos(a1) * t.r, ya1, tz0 + sin(a1) * t.r); val x1 = at[0]; val y1 = at[1]; space(tx0, ya1, tz0); q(x0, y0, x1, y1, at[0], at[1], at[0], at[1], lit(stone, 0.42f), lit(ice, 0.45f)) }
    }
    private fun tri3(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float, c: Int) { q(ax, ay, bx, by, x, y, x, y, c, c) }

    // ---- A drum of red fins with a star of glass on its lid

    private fun drum() {
        turnTo(clock * 0.13f + go * 0.05f, 0.80f + 0.12f * sin(clock * 0.23f)); unit = min(s * 0.36f, h * 0.30f); eye = 5f; midY = cy + s * 0.02f - s * 0.012f * hop; dusk = 0xFF0A0406.toInt(); val red = blend(0xFFFF3414.toInt(), tone(1f), 0.6f); val teal = blend(0xFF20F0E0.toInt(), tone(0f), 0.6f); val plum = tone(0.5f); val fins = 48; val lid = 0.42f + 0.13f * hop + 0.16f * wow - 0.10f * m.build; val foot = -0.62f
        light = true; space(0f, foot, 0f); glow(at[0], at[1], unit * 1.8f, red, 0.16f + 0.25f * m.bass); light = false
        fun side(r0: Float, a0: Float, r1: Float, a1: Float, y0: Float, y1: Float, c: Int, day: Float) { space(cos(a0) * r0, y0, sin(a0) * r0); val x0 = at[0]; val yy0 = at[1]; space(cos(a1) * r1, y0, sin(a1) * r1); val x1 = at[0]; val yy1 = at[1]; space(cos(a1) * r1, y1, sin(a1) * r1); val x2 = at[0]; val y2 = at[1]; space(cos(a0) * r0, y1, sin(a0) * r0); if ((x1 - x0) * (at[1] - yy0) - (yy1 - yy0) * (at[0] - x0) < 0) return; 
            // Cut crystal with a lamp inside: hottest near its foot, clear and dark towards the top, and a second facet laid across it
            val x3 = at[0]; val y3 = at[1]; val hot = blend(c, 0xFFFFA040.toInt(), 0.18f + 0.22f * day); val k = 0.36f; val ax = mixed(x0, x3, k); val ay = mixed(yy0, y3, k); val bx = mixed(x1, x2, k); val by = mixed(yy1, y2, k); q(x0, yy0, x1, yy1, bx, by, ax, ay, lit(c, day * 0.30f), lit(hot, day * 1.05f)); q(ax, ay, bx, by, x2, y2, x3, y3, lit(hot, day * 1.05f), lit(blend(c, 0xFF401018.toInt(), 0.5f), day * 0.55f)); q(x3, y3, x3, y3, mixed(x3, x2, 0.75f), mixed(y3, y2, 0.75f), mixed(x0, x3, 0.55f), mixed(yy0, y3, 0.55f), fade(0xFFFFD0C0.toInt(), 0.26f * day), fade(-1, 0.01f)); hair(x0, yy0, x3, y3, 1.5f, blend(c, -1, 0.65f), 0.45f + 0.4f * day); hair(x3, y3, x2, y2, 1.6f, -1, 0.35f + 0.5f * day) }
        // Fins, each as tall as its note
        for (pass in 0..1) for (i in 0 until fins) { val a0 = i * TAU / fins; val a1 = (i + 0.62f) * TAU / fins; val a2 = (i + 1) * TAU / fins; val l = m.level(pong(i / (fins / 2f))); val soft1 = calm(pong(i / (fins / 2f))); val r = 1.02f + 0.40f * soft1 * soft1 + 0.10f * wow; val y1 = 0.36f + 0.02f * hop + 0.14f * wow; val y0 = foot - 0.34f * soft1; val near = sin(a0) >= 0; if (pass == 0) side(1f, a1, 1f, a2, foot, y1, red, 0.35f + 0.25f * l) else { side(r, a0, r, a1, y0, y1, red, 0.55f + 0.75f * l); side(r, a1, 1f, a1 + 0.002f, y0, y1, red, 0.30f + 0.4f * l); side(1f, a0 - 0.002f, r, a0, y0, y1, red, 0.45f + 0.6f * l) } }
        // The lid: rings of dark facets, like cut stone
        val rows = 6; val many = 32
        fun lidAt(j: Int, i: Float): FloatArray { val q = j / rows.toFloat(); val r = mixed(1.08f, 0.50f, q); val a = i * TAU / many; return space(cos(a) * r, lid + 0.05f * sin(q * 9f) + 0.12f * q * q + (if (j % 2 == 1) 0.035f else 0f), sin(a) * r) }
        for (j in 0 until rows) for (i in 0 until many) { val f = (j % 2) * 0.5f; lidAt(j, i + f); val x0 = at[0]; val y0 = at[1]; lidAt(j, i + 1 + f); val x1 = at[0]; val y1 = at[1]; lidAt(j + 1, i + 0.5f + f); val x2 = at[0]; val y2 = at[1]; lidAt(j + 1, i + 1.5f + f); val x3 = at[0]; val y3 = at[1]
            val l = m.level(1 - j / (rows - 1f)); val tw = pick(i + j * 40, 1); val spark = max(0f, sin(clock * (0.5f + tw) + tw * 40)).pow(6); val c = if (tw > 0.86f) plum else if (tw > 0.72f) red else if (tw > 0.60f) 0xFF7A8A2C.toInt() else 0xFF16282E.toInt(); q(x0, y0, x1, y1, x2, y2, x2, y2, lit(c, 0.30f + 0.4f * l + 0.5f * spark), lit(blend(c, teal, 0.35f), 0.22f + 0.6f * l)); q(x2, y2, x3, y3, x1, y1, x1, y1, lit(blend(c, 0xFF0C1418.toInt(), 0.5f), 0.35f + 0.5f * spark), lit(blend(c, teal, 0.2f), 0.20f + 0.4f * l)) }
        // The bowl inside
        for (i in 0 until many) { val a0 = i * TAU / many; val a1 = a0 + TAU / many; space(cos(a0) * 0.50f, lid + 0.10f, sin(a0) * 0.50f); val x0 = at[0]; val y0 = at[1]; space(cos(a1) * 0.50f, lid + 0.10f, sin(a1) * 0.50f); val x1 = at[0]; val y1 = at[1]; space(0f, lid - 0.30f, 0f); val l = m.level(pong(i / (many / 2f))); q(x0, y0, x1, y1, at[0], at[1], at[0], at[1], lit(teal, 0.10f + 0.45f * l * (if (i % 2 == 0) 1f else 0.4f)), lit(teal, 0.05f + 0.5f * m.kick)) }
        // The star: straight lines that only touch the hoop, so that a round window appears
        light = true; val rays = 40
        for (i in 0 until rays) { val a = i * TAU / rays + go * 0.09f; val l = m.level(pong(i / (rays / 2f))); val y = lid + 0.16f + 0.05f * hop; for (z in intArrayOf(-1, 1)) { val b = a + z * 1.02f; space(cos(a) * 0.98f, y - 0.05f, sin(a) * 0.98f); val x0 = at[0]; val y0 = at[1]; space(cos(b) * 0.50f, y + 0.04f, sin(b) * 0.50f); streak(at[0], at[1], x0, y0, s * (0.0016f + 0.0034f * l), if (z > 0) teal else blend(teal, plum, 0.6f), (if (z > 0) 0.35f else 0.16f) + 0.60f * l * (if (z > 0) 1f else 0.5f))
            if (z > 0) glow(x0, y0, s * (0.008f + 0.022f * l), blend(teal, -1, 0.4f), 0.35f + 0.65f * l) } }
        for (r in 0 until 4) { n = 0; for (i in 0 until 90) { val a = i * TAU / 90; val l = m.level(pong(i / 45f)); space(cos(a) * (0.50f - 0.012f * r), lid + 0.18f + 0.08f * hop + 0.03f * r * (0.4f + l), sin(a) * (0.50f - 0.012f * r)); p(at[0], at[1]) }; glowing(s * (0.0022f + 0.003f * m.kick), blend(teal, -1, 0.3f), 0.80f - 0.16f * r, true) }
        space(0f, lid + 0.1f, 0f); glow(at[0], at[1], unit * 0.9f, teal, 0.16f + 0.34f * m.kick)
        // Shards fly off on the beat
        for (i in 0 until 40) { val life = fract(clock * (0.16f + 0.14f * pick(i, 1)) + pick(i, 2)); val a = pick(i, 3) * TAU; val r = 0.6f + life * (1.0f + pick(i, 4)); space(cos(a) * r, lid + 0.2f + life * (1.4f * pick(i, 5) + 0.3f) - life * life * 0.6f, sin(a) * r); glow(at[0], at[1], s * 0.008f, if (i % 3 == 0) red else teal, (1 - life) * (0.25f + 0.75f * m.level(pick(i, 6)))) }
        light = false
    }

    // ---- A core of sound that floats in a dark laboratory

    private fun reactor(floor: Float) {
        val x0 = cx; val y0 = cy - 0.02f * s; val aqua = tone(0f); val violet = tone(0.85f); light = true; val rad = s * 0.315f
        for (mirror in 0..1) { val back = mirror == 1; val on = if (back) 0.16f else 1f
            fun Y(y: Float) = if (back) floor + (floor - y) * 0.42f else y
            for (k in 0 until 14) { val f = k / 13f; val steps = 300; for (i in 0..steps) { val a = i * TAU / steps; val l = m.level(pong(i / (steps / 2f) + 0.5f)); val wave = (sin(a * 5 + go * 0.5f) * (0.035f + 0.16f * calm(0.1f)) + sin(a * 9 - go * 0.7f) * (0.020f + 0.12f * calm(0.5f)) + sin(a * 16 + go * 1.1f) * 0.09f * calm(0.9f)) * (0.55f + 0.75f * l) * (0.35f + 0.65f * f) + 0.020f * sin(a * 17 - go + f * 2); val r = rad * (0.84f + 0.10f * f * (1 - 2.2f * abs(wave)) + wave + 0.10f * hop - 0.22f * m.build + 0.22f * wow); tx[i] = x0 + cos(a) * r; ty[i] = Y(y0 + sin(a) * r); tc[i] = fade(blend(aqua, violet, 0.5f + 0.5f * sin(a * 2 + 1.2f + 0.2f * go)), on * (0.16f + 0.55f * l) * (0.45f + 0.55f * f)) }
                thread(steps + 1, s * (0.0013f + (if (k == 13) 0.0016f else 0f)))
                if (!back && k % 4 == 1) { n = 0; for (i in 0 until steps step 3) p(tx[i], ty[i]); dots(s * 0.0032f, fade(blend(violet, -1, 0.3f), 0.55f)) } } }
        // The wave that runs through it from side to side
        val reach1 = min(w * 0.49f, s * 0.60f); for (k in 0 until 11) { val f = k / 5f - 1; val steps = 160; for (i in 0..steps) { val u = i / steps.toFloat() * 2 - 1; val l = m.level(1 - abs(u)); val env = exp(-((abs(u) - 0.80f) * 5.5f).pow(2)) * (0.05f + 0.20f * l) + 0.004f; tx[i] = x0 + u * reach1; ty[i] = y0 + f * env * s * sin(u * 34f - go * 2f * (if (u < 0) -1 else 1)); tc[i] = fade(blend(aqua, violet, abs(f)), (0.18f + 0.6f * l) * smooth((1 - abs(u)) * 12) * (if (abs(u) < 0.45f) 0.25f else 1f)) }; thread(steps + 1, s * 0.0014f) }
        hair(x0 - reach1, y0, x0 + reach1, y0, s * 0.0016f, blend(aqua, -1, 0.5f), 0.65f)
        // Broken rings, one for each part of the sound
        for (r in 0 until 13) { val l = m.level(r / 12f); val z = s * (0.050f + 0.0135f * r) * (1 + 0.10f * hop * (1 - r / 16f) + 0.25f * wow); val way = (if (r % 2 == 0) 1 else -1) * (0.30f + 0.9f * pick(r, 1)); var a = go * way; val parts = 3 + r % 4; for (i in 0 until parts) { val long = TAU / parts * (0.25f + 0.6f * pick(r * 9 + i, 2)) * (0.55f + 0.45f * l); n = 0; val k = 18; for (j in 0..k) p(x0 + cos(a + long * j / k) * z, y0 + sin(a + long * j / k) * z); glowing(s * (0.0014f + 0.0058f * l * pick(r * 9 + i, 3)), if (pick(r * 9 + i, 4) > 0.45f) aqua else violet, 0.22f + 0.75f * l); a += TAU / parts } }
        n = 0; for (i in 0 until 72) { val a = i * TAU / 72 - go * 0.1f; val l = m.level(pong(i / 36f)); p(x0 + cos(a) * s * 0.228f, y0 + sin(a) * s * 0.228f); p(x0 + cos(a) * s * (0.232f + 0.030f * l), y0 + sin(a) * s * (0.232f + 0.030f * l)) }; lines(s * 0.0016f, fade(violet, 0.7f))
        glow(x0, y0, s * (0.20f + 0.08f * m.kick), aqua, 0.35f + 0.35f * m.loud); glow(x0, y0, s * (0.045f + 0.030f * m.kick), -1, 0.9f)
        for (i in 0 until 90) { val a = pick(i, 1) * TAU + go * (0.10f + 0.25f * pick(i, 2)); val r = s * (0.06f + 0.30f * fract(pick(i, 3) + clock * 0.03f)); val l = m.level(pick(i, 4)); glow(x0 + cos(a) * r, y0 + sin(a) * r, s * (0.003f + 0.007f * l), if (i % 2 == 0) aqua else violet, 0.2f + 0.8f * l) }
        // The plate underneath, with its beam
        val wide = min(w * 0.46f, s * 0.44f); for (k in 0 until 3) { val z = wide * (1 - 0.22f * k); val y = floor + s * (0.115f - 0.012f * k); val d = z * 0.24f; n = 0; p(x0 - z, y); p(x0, y - d); p(x0 + z, y); p(x0, y + d); line(s * 0.0024f, fade(aqua, 0.22f + 0.45f * m.level(k / 2f)), true) }
        for (i in 0 until 14) { val u = pick(i, 7) * 1.3f - 0.65f; val v = (pick(i, 8) - 0.5f) * (1 - abs(u)); val l = m.level(pick(i, 9)); val ax = x0 + u * wide; val ay = floor + s * 0.115f + v * wide * 0.24f; val bx = ax + (pick(i, 10) - 0.5f) * wide * 0.4f; hair(ax, ay, bx, ay + (bx - ax) * 0.24f, s * 0.0015f, aqua, 0.12f + 0.5f * l); glow(ax, ay, s * 0.007f, aqua, 0.2f + 0.8f * l) }
        shaft(x0, floor + s * 0.115f, x0, y0 + rad * 0.6f, wide * 0.10f, wide * 0.55f, aqua, 0.10f + 0.22f * m.bass); light = false
    }

    // ---- Fountains in the pools of the palace: every jet is one part of the sound

    private val jets = FloatArray(40)
    private fun fountains(base: Float) {
        val shore = base + 0.034f * s; val water = tone(0f); val warm = 0xFFFFE8B8.toInt(); val rows = 5
        for (r in 0 until rows) { val d = 0.045f + 0.075f * r + 0.022f * r * r; val y = shore + d * s; if (y > h + s * 0.1f) continue; val z = 0.35f + d * 2.4f; val road = 0.075f + d * 0.50f; val gap = 0.085f + 0.13f * d * 2
            for (c in 0 until 6) for (side in intArrayOf(-1, 1)) {
                val x = cx + side * s * (road + gap * (c * 0.92f + 0.30f)); if (x < -s * 0.1f || x > w + s * 0.1f) continue
                val id = (r * 6 + c) % 30; val l = m.level(((c + r * 0.4f) / 7f).coerceIn(0f, 1f)); if (side > 0) jets[id] += (l - jets[id]) * min(1f, dt * (if (l > jets[id]) 16f else 5f)); val v = jets[id]; val high = s * z * (0.050f + 0.330f * v + 0.25f * wow + 0.04f * max(0f, hop)); val sway = (0.10f * sin(clock * 0.7f + id * 0.9f) + 0.05f * sin(clock * 1.9f + id)) * high; val foot = s * z * 0.020f
                light = true; glow(x, y, s * z * (0.030f + 0.020f * v), warm, 0.30f + 0.45f * v); oval1(x, y, s * z * (0.045f + 0.03f * v), blend(water, -1, 0.6f), 0.20f + 0.4f * v); light = false
                // A little stone pillar with a brass mouth
                q(x - foot * 0.42f, y, x + foot * 0.42f, y, x + foot * 0.26f, y - foot * 1.9f, x - foot * 0.26f, y - foot * 1.9f, 0xFF40342A.toInt(), 0xFF151210.toInt()); q(x - foot * 0.36f, y - foot * 1.9f, x + foot * 0.36f, y - foot * 1.9f, x + foot * 0.20f, y - foot * 2.3f, x - foot * 0.20f, y - foot * 2.3f, 0xFFC89048.toInt(), 0xFFFFE0A0.toInt())
                light = true; val top = y - foot * 2.3f; for (k in 0 until 6) { val a0 = k / 6f; val a1 = (k + 1) / 6f; bar(x + sway * a0 * a0, top - high * a0, x + sway * a1 * a1, top - high * a1, s * z * (0.0075f - 0.0042f * a0), fade(blend(water, -1, 0.80f), (0.85f - 0.45f * a0) * (0.5f + 0.5f * v))) }; shaft(x, top, x + sway, top - high * 1.1f, s * z * 0.002f, s * z * 0.014f, warm, 0.20f + 0.30f * v)
                val drops = 16; for (i in 0 until drops) { val t = fract(clock * (1.15f - 0.35f * v) + i / drops.toFloat() + pick(id, side + 3)); val a = (pick(i, id) - 0.5f) * 2; val top1 = 0.72f + 0.28f * pick(i, 5); val up = top - high * top1 * (1 - t * t * (1 + (foot * 2.3f) / max(1f, high * top1))); val px = x + sway * top1 + a * s * z * 0.050f * t * (0.5f + v); val trail = high * 0.10f * t + 1f; bar(px, up - trail, px + a * s * z * 0.004f, up, s * z * 0.0040f, fade(blend(water, -1, 0.85f), (1 - t * 0.55f) * (0.35f + 0.55f * v))); if (t > 0.90f) oval1(px, y, s * z * 0.10f * (t - 0.85f), -1, 0.5f) }
                light = false
            } }
        // When the song is at its height the jets reach over the path and meet
        val over = max(wow, smooth((grown - 0.66f) * 4f)); if (over > 0.02f) { light = true; for (r in 0 until 4) { val d = 0.09f + 0.10f * r + 0.02f * r * r; val y = shore + d * s; val z = 0.35f + d * 2.4f; val half1 = s * (0.085f + d * 0.52f); for (side in intArrayOf(-1, 1)) for (k in 0 until 22) { val a0 = k / 22f; val a1 = (k + 1) / 22f; 
            fun X(t: Float) = cx + side * half1 * (1 - 2 * t)
            fun Y(t: Float) = y - 4 * t * (1 - t) * s * z * 0.30f * over
            val run = fract(a0 * 2 - clock * 1.4f + r * 0.3f); bar(X(a0), Y(a0), X(a1), Y(a1), s * z * 0.0050f, fade(blend(water, -1, 0.75f), over * (0.20f + 0.55f * run * run))) } }; light = false }
        // Fires on the two gate posts, sparks rising, and lamps along the causeway
        light = true; for (side in intArrayOf(-1, 1)) { for (k in 0 until 9) { val d = 0.02f + 0.045f * k + 0.012f * k * k; val y = shore + d * s; val x = cx + side * s * (0.065f + d * 0.47f); val l = m.level(k / 8f); glow(x, y - s * 0.008f * (1 + d * 5), s * (0.008f + 0.028f * d + 0.020f * l), 0xFFFFB050.toInt(), 0.45f + 0.55f * l) }
            val x = cx + side * s * 0.105f; val y = base - s * 0.02f; for (k in 0 until 16) { val t = fract(clock * 1.1f + k / 16f); glow(x + sin(clock * 7 + k * 2f) * s * 0.006f * t, y - t * s * (0.030f + 0.055f * m.bass), s * 0.014f * (1 - t) + 1f, blend(0xFFFFE090.toInt(), 0xFFFF5A14.toInt(), t), (1 - t) * 0.65f) } }
        light = false
    }
    private fun oval1(x: Float, y: Float, r: Float, c: Int, on: Float) { val none = c and 0xFFFFFF; val a = fade(c, on); val k = 22; for (i in 0 until k) { val t = i * TAU / k; val u = (i + 1) * TAU / k; q(x + cos(t) * r * 0.8f, y + sin(t) * r * 0.22f, x + cos(u) * r * 0.8f, y + sin(u) * r * 0.22f, x + cos(u) * r, y + sin(u) * r * 0.28f, x + cos(t) * r, y + sin(t) * r * 0.28f, a, none) } }

    // ---- Columns in the desert under three moons

    private var seen = 0; private val stars1 = ArrayList<FloatArray>()
    private fun temple(floor: Float) {
        unit = min(s * 0.24f, h * 0.20f); eye = 9f; turnTo(-0.42f + 0.34f * sin(clock * 0.13f), 0.10f + 0.03f * sin(clock * 0.09f)); midX = cx + (if (h > w) s * 0.12f else s * 0.38f); midY = floor + unit * 0.12f; dusk = 0xFF1A1622.toInt(); val sand = 0xFFE0A464.toInt()
        // A star falls on every other beat
        if (beat != seen) { seen = beat; if (beat % 2 == 0) stars1 += floatArrayOf(w * (0.1f + 0.8f * rnd.nextFloat()), h * 0.32f * rnd.nextFloat(), 0f, 0.6f + 0.6f * rnd.nextFloat()) }; light = true; for (f in stars1) { f[2] += dt * 1.5f; val t = f[2]; val d = s * 0.55f * f[3]; streak(f[0] - d * t, f[1] + d * 0.45f * t, f[0] - d * max(0f, t - 0.35f), f[1] + d * 0.45f * max(0f, t - 0.35f), s * 0.004f, 0xFFD8E8FF.toInt(), sin(min(1f, t) * PI.toFloat())) }; stars1.removeAll { it[2] > 1f }; light = false
        // Pyramids and shrines far behind
        for (k in 0 until 4) { val x = midX + s * (-0.62f + 0.36f * k); val z = s * (0.16f - 0.025f * k); val y = floor + s * 0.012f; for (r in 0 until 14) { val a = r / 14f; val b = (r + 1) / 14f; val c = blend(0xFF8A6A58.toInt(), 0xFF5A5A74.toInt(), a); q(x - z * (1 - a), y - z * a * 0.95f, x, y - z * a * 0.95f, x, y - z * b * 0.95f, x - z * (1 - b) - z * 0.02f, y - z * b * 0.95f, lit(c, 1.0f), lit(c, 0.85f)); q(x, y - z * a * 0.95f, x + z * (1 - a), y - z * a * 0.95f, x + z * (1 - b), y - z * b * 0.95f, x, y - z * b * 0.95f, lit(c, 0.62f), lit(c, 0.52f)) } }
        dusk = 0xFF20140E.toInt()
        // The platform and its stairs, front to back drawn from the far side
        fun slab(x0: Float, x1: Float, z0: Float, z1: Float, y0: Float, y1: Float, l: Float) {
            space(x0, y1, z0); val a = at[0]; val b = at[1]; space(x1, y1, z0); val c = at[0]; val d = at[1]; space(x1, y1, z1); val e1 = at[0]; val f = at[1]; space(x0, y1, z1); val g = at[0]; val i = at[1]; q(a, b, c, d, e1, f, g, i, lit(sand, l * 0.80f), lit(sand, l * 1.02f)); space(x0, y0, z1); val j = at[0]; val k = at[1]; space(x1, y0, z1); q(g, i, e1, f, at[0], at[1], j, k, lit(sand, l * 0.80f), lit(sand, l * 0.52f)); space(x1, y0, z0); val sx = at[0]; val sy = at[1]; space(x1, y0, z1); q(e1, f, c, d, sx, sy, at[0], at[1], lit(sand, l * 0.52f), lit(sand, l * 0.36f)); hair(g, i, e1, f, 1.2f, lit(sand, l * 1.35f), 0.7f)
        }
        slab(-2.9f, 3.4f, -1.9f, 1.0f, -0.6f, 0.62f, 0.72f)
        for (k in 0 until 30) { val x = -2.8f + 6.1f * k / 29f; space(x, 0.62f, 1.0f); val a = at[0]; val b = at[1]; space(x, 0.02f, 1.0f); hair(a, b, at[0], at[1], 1.1f, dusk, 0.35f) }; for (k in 1 until 5) { space(-2.9f, 0.62f - k * 0.13f, 1.0f); val a = at[0]; val b = at[1]; space(3.4f, 0.62f - k * 0.13f, 1.0f); hair(a, b, at[0], at[1], 1.1f, dusk, 0.35f) }
        // Three gates, each of two rows of columns under one block
        for ((gi, g) in floatArrayOf(-1.9f, 0.25f, 2.35f).withIndex()) { val high = floatArrayOf(2.3f, 2.45f, 3.1f)[gi]; val fat = 0.185f + 0.03f * gi
            for (row in 0..1) { val z = if (row == 0) -1.25f else 0.35f; for (c in 0..2) if (row == 1 || c != 1) column(g + (c - 1) * 0.62f, z, fat, 0.62f, 0.62f + high, sand, gi * 3 + c + row * 9, row == 1) }
            lintel(g, 0.62f + high, 0.98f, 0.50f, sand, gi) }
        for (st in floatArrayOf(-0.85f, 1.30f)) { for (k in 0 until 14) { val y1 = 0.62f - k * 0.048f; slab(st - 0.62f, st + 0.62f, 1.0f + k * 0.105f, 1.0f + (k + 1) * 0.105f, y1 - 0.048f, y1, 0.92f + 0.22f * m.level(k / 13f)) }; for (i in intArrayOf(-1, 1)) { slab(st + i * 0.74f - 0.11f, st + i * 0.74f + 0.11f, 1.0f, 2.5f, -0.05f, 0.30f, 0.80f); lamp(st + i * 0.74f, 0.30f, 2.4f, m.level(0.2f + 0.3f * (i + 1))) } }
        // Travellers, and dust that drifts by
        for (i in 0..6) { val u = -5.2f + 9f * fract(clock * 0.012f + 0.045f * i + (if (i > 4) 0.45f else 0f)); space(u, 0f, 2.7f + 0.12f * (i % 3)); val x = at[0]; val y0 = at[1];  val z = unit * 0.24f; val gait = clock * 5.5f + i * 1.7f; val sway = z * 0.04f; val rise = abs(sin(gait)) * z * 0.035f; val y = y0 - rise; flat = 0.5f; for (k in 0..1) { val st = sin(gait + k * PI.toFloat()); bar(x + st * z * 0.10f, y0 - max(0f, cos(gait + k * PI.toFloat())) * z * 0.05f, x, y - z * 0.25f, z * 0.07f, 0xFF2A2028.toInt()) }; hair(x + z * 0.20f, y0, x + z * 0.16f, y - z * 0.95f, z * 0.025f, 0xFF3A2A20.toInt(), 0.9f); form(floatArrayOf(x + sway, y - z * 0.80f, z * 0.05f, x, y - z * 0.66f, z * 0.13f, x, y - z * 0.30f, z * 0.17f, x - z * (0.08f + 0.04f * sin(gait)), y - z * 0.06f, z * 0.20f), 6) { lit(if (i % 3 == 2) 0xFFB03828.toInt() else 0xFF3A3040.toInt(), 1f - 0.4f * it) }; oval(x + sway, y - z * 0.86f, z * 0.075f, z * 0.085f, 0f, lit(sand, 0.75f), lit(sand, 0.4f)); flat = 0f }
        light = true; for (i in 0 until 70) { val u = fract(pick(i, 1) + clock * (0.012f + 0.02f * pick(i, 2)) + go * 0.004f); val x = u * (w + s * 0.1f) - s * 0.05f; val y = floor + s * (0.16f * pick(i, 3) - 0.55f * pick(i, 4) * pick(i, 5)) + sin(clock * 0.6f + i) * s * 0.01f; val l = m.level(pick(i, 6)); glow(x, y, s * (0.004f + 0.006f * l), 0xFFFFC070.toInt(), 0.15f + 0.75f * l) }; light = false
    }
    private fun column(x: Float, z: Float, r: Float, y0: Float, y1: Float, sand: Int, id: Int, near: Boolean) {
        val l = m.level(fract(id * 0.21f)); val rows = 16; val cols = 11; space(x, y0, z); val bx = at[0]; val by = at[1]; val k0 = at[2]; space(x, y1, z); val tx1 = at[0]; val ty1 = at[1]; val glyph = blend(0xFFFFB84A.toInt(), tone(0.6f), 0.4f)
        fun wide(v: Float) = unit * k0 * r * (1f - 0.10f * v + (if (v < 0.07f) 0.30f * (1 - v / 0.07f) else 0f) + (if (v > 0.84f) 0.42f * smooth((v - 0.84f) / 0.12f) else 0f))
        for (j in 0 until rows) { val v0 = j / rows.toFloat(); val v1 = (j + 1f) / rows; val a = wide(v0); val b = wide(v1); val xa = mixed(bx, tx1, v0); val xb = mixed(bx, tx1, v1); val ya = mixed(by, ty1, v0); val yb = mixed(by, ty1, v1); val band = j == 4 || j == 9 || j == 13; val worn = 0.90f + 0.16f * pick(id * 31 + j, 1)
            for (c in 0 until cols) { val u0 = c * 2f / cols - 1; val u1 = (c + 1) * 2f / cols - 1; val um = (u0 + u1) / 2; val day = (0.20f + 0.95f * max(0f, -um * 0.80f + 0.55f * sqrt(1 - um * um))) * worn * (if (near) 1f else 0.66f) * (if (!band && c % 2 == 0) 0.82f else 1.04f); val f0 = if (abs(u0) < 0.999f) sin(u0 * 1.5708f) else u0; val f1 = if (abs(u1) < 0.999f) sin(u1 * 1.5708f) else u1; val sweep = 0.75f * min(1f, wow * 3) * exp(-((j / 16f + (x + 2.5f) * 0.10f) - 1.6f * (1 - wow)).pow(2) * 40f); val col = blend(lit(sand, day), 0xFFFFE6B0.toInt(), sweep); q(xa + a * f0, ya, xa + a * f1, ya, xb + b * f1, yb, xb + b * f0, yb, lit(col, 0.94f), col)
                if (band && c in 1..cols - 2) { val gx0 = xa + a * mixed(f0, f1, 0.25f); val gx1 = xa + a * mixed(f0, f1, 0.75f); val on = (0.18f + 0.82f * m.level(fract(c * 0.17f + j * 0.31f + id * 0.07f)) + 1.2f * min(1f, wow * 3) * exp(-((j / 13f + (x + 2.5f) * 0.10f) - 1.7f * (1 - wow)).pow(2) * 14f)).coerceAtMost(1f); q(gx0, mixed(ya, yb, 0.2f), gx1, mixed(ya, yb, 0.2f), gx1, mixed(ya, yb, 0.8f), gx0, mixed(ya, yb, 0.8f), blend(col, glyph, on), blend(lit(col, 0.6f), glyph, on * 0.7f)) } }
            hair(xa - a, ya, xa + a, ya, 1.1f, dusk, if (band || j == 5 || j == 10 || j == 14) 0.65f else 0.22f) }
        val a = wide(0f); later(bx - a * 0.2f, by, a * 2.6f, 0xFFFF9A40.toInt(), 0.10f + 0.40f * l)
    }
    private fun lintel(x: Float, y: Float, rx: Float, tall1: Float, sand: Int, id: Int) {
        // Two blocks, the upper one wider, with a carved frieze whose signs light up
        for (k in 0..1) { val y0 = y + k * tall1 * 0.55f; val y1 = y0 + tall1 * (if (k == 0) 0.55f else 0.50f); val a = rx * (if (k == 0) 1f else 1.10f); val z0 = -1.55f - 0.1f * k; val z1 = 0.65f + 0.1f * k
            space(x - a, y0, z1); val ax = at[0]; val ay = at[1]; space(x + a, y0, z1); val bx = at[0]; val by = at[1]; space(x + a, y1, z1); val cx1 = at[0]; val cy1 = at[1]; space(x - a, y1, z1); val dx = at[0]; val dy = at[1]; space(x - a, y0, z0); val ex = at[0]; val ey = at[1]; space(x + a, y0, z0); val gx = at[0]; val gy = at[1]; q(ax, ay, bx, by, gx, gy, ex, ey, lit(sand, 0.40f), lit(sand, 0.22f)); space(x + a, y1, z0); q(bx, by, gx, gy, at[0], at[1], cx1, cy1, lit(sand, 0.36f), lit(sand, 0.46f)); q(ax, ay, bx, by, cx1, cy1, dx, dy, lit(sand, 0.68f), lit(sand, 0.96f))
            hair(dx, dy, cx1, cy1, 1.5f, lit(sand, 1.4f), 0.8f); hair(ax, ay, bx, by, 1.5f, dusk, 0.6f); hair(ax, ay, dx, dy, 1.3f, lit(sand, 1.4f), 0.6f)
            val cols = 13; for (c in 0 until cols) for (r in 0..1) { val u = (c + 0.5f) / cols; val v = 0.30f + 0.36f * r; val on = m.level(fract(c / 13f + r * 0.4f + id * 0.2f + k * 0.13f)); val px = mixed(mixed(ax, bx, u), mixed(dx, cx1, u), v); val py = mixed(mixed(ay, by, u), mixed(dy, cy1, u), v); val z = abs(bx - ax) / cols * 0.30f; val c1 = blend(lit(sand, 0.32f), 0xFFFFC860.toInt(), 0.10f + 0.9f * on * on); when ((c * 7 + r * 3 + id + k) % 4) { 0 -> q(px - z, py - z, px + z, py - z, px + z, py + z, px - z, py + z, c1, c1); 1 -> { bar(px - z, py + z, px, py - z, z * 0.5f, c1); bar(px, py - z, px + z, py + z, z * 0.5f, c1) }; 2 -> { bar(px, py - z, px, py + z, z * 0.6f, c1); bar(px - z, py, px + z, py, z * 0.4f, c1) }; else -> oval(px, py, z * 0.9f, z * 0.7f, 0f, c1, c1) } } }
    }
    private fun lamp(x: Float, y: Float, z: Float, l: Float) { space(x, y, z); val a = at[0]; val b = at[1]; val r = unit * 0.09f; q(a - r, b - r * 0.9f, a + r, b - r * 0.9f, a + r * 0.4f, b, a - r * 0.4f, b, 0xFF8A5A30.toInt(), 0xFF3A2416.toInt()); light = true; for (k in 0 until 10) { val t = fract(clock * 1.2f + k / 10f + x); glow(a + sin(clock * 6 + k) * r * 0.3f * t, b - r - t * r * (2.0f + 3.5f * l), r * (1.1f - t) + 1f, blend(0xFFFFE8A0.toInt(), 0xFFFF6A18.toInt(), t), (1 - t) * 0.6f) }; glow(a, b - r * 2, r * 7, 0xFFFF9A40.toInt(), 0.12f + 0.35f * l); light = false }

    // ---- The great tree of light over a valley of ruins

    private class Twig(val ax: Float, val ay: Float, val bx: Float, val by: Float, val r0: Float, val r1: Float, val d: Int, val q: Float)
    private val twigs = ArrayList<Twig>(); private val leaves = ArrayList<FloatArray>()
    private fun grow() {
        val r = Random(11)
        fun branch(x: Float, y: Float, a: Float, long: Float, wide: Float, d: Int) {
            var px = x; var py = y; var b = a; var u = wide; val bits = if (d < 2) 5 else 3
            for (i in 0 until bits) { b += (r.nextFloat() - 0.5f) * (if (d == 0) 0.10f else 0.42f) - (if (d > 2) (b) * 0.03f else 0f); val nx = px + sin(b) * long / bits; val ny = py + cos(b) * long / bits; val v = u * (if (d == 0) 0.90f else 0.86f); twigs += Twig(px, py, nx, ny, u, v, d, r.nextFloat()); px = nx; py = ny; u = v; if (d in 1..4 && i in 1..2 && r.nextFloat() < 0.60f) branch(px, py, b + (if (r.nextBoolean()) 1 else -1) * (0.55f + 0.4f * r.nextFloat()), long * 0.55f, u * 0.5f, d + 2) }
            if (d >= 6) { repeat(4) { leaves += floatArrayOf(px + (r.nextFloat() - 0.5f) * 0.10f, py + (r.nextFloat() - 0.5f) * 0.08f, r.nextFloat(), r.nextFloat()) }; return }
            val k = if (d == 0) 6 else 2 + (if (r.nextFloat() < 0.35f) 1 else 0); val open = if (d == 0) 1.25f else 0.62f
            for (i in 0 until k) branch(px, py, b + (i / (k - 1f) - 0.5f) * 2 * open * (0.75f + 0.4f * r.nextFloat()), long * (if (d == 0) 0.60f else 0.74f) * (0.8f + 0.35f * r.nextFloat()), u * (if (d == 0) 0.55f else 0.66f), d + 1)
        }
        branch(0f, 0f, 0f, 0.36f, 0.042f, 0); for (i in 0 until 7) { val a = (i / 6f - 0.5f) * 2.6f; twigs += Twig(0f, 0.03f, sin(a) * 0.12f, -0.012f - 0.02f * r.nextFloat(), 0.022f, 0.002f, 1, r.nextFloat()) }
    }
    private fun worldtree(floor: Float) {
        if (twigs.isEmpty()) grow(); val gold = blend(0xFFFFE8A0.toInt(), tone(1f), 0.4f); val amber = blend(0xFFE0A840.toInt(), tone(0.6f), 0.3f); val x0 = cx + 0.05f * s; val y0 = floor - s * 0.02f; val big = min(h * 0.62f, s * 1.02f); light = true; glow(x0, y0 - big * 0.62f, big * 0.75f, gold, 0.09f + 0.10f * m.kick + 0.18f * wow)
        fun X(x: Float, y: Float) = x0 + (x + y * y * (0.040f * sin(clock * 0.7f + x * 2) + 0.045f * hop * (0.6f + x))) * big
        for (t in twigs) { val l = m.level((1 - t.by).coerceIn(0f, 1f)); val c = if (t.d < 2) blend(amber, gold, 0.55f) else gold; val on = (if (t.d < 2) 0.50f else 0.22f) + 0.34f * l; val ax = X(t.ax, t.ay); val ay = y0 - t.ay * big; val bx = X(t.bx, t.by); val by = y0 - t.by * big; val r = (t.r0 + t.r1) / 2 * big * 2; bar(ax, ay, bx, by, max(0.9f, r), fade(c, on * 0.62f)); if (r > 3) { bar(ax, ay, bx, by, r * 0.35f, fade(-1, on * 0.18f)); if (t.d < 4) bar(ax, ay, bx, by, r * 2.6f, fade(amber, on * 0.13f)) } }
        // Leaves of light, brighter where their note sounds
        val full = (0.22f + 0.95f * grown + 0.4f * wow).coerceIn(0f, 1f); for (r in 0 until 6) { n = 0; for (i in r until leaves.size step 6) { val f = leaves[i]; if (f[3] > full) continue; p(X(f[0], f[1]) + sin(clock * (0.8f + f[2]) + i) * s * 0.002f, y0 - f[1] * big + cos(clock * (0.7f + f[3]) + i) * s * 0.002f) }; val l = m.level(r / 5f); dots(s * (0.0045f + 0.0060f * l), fade(blend(gold, if (r % 3 == 2) 0xFFE87A30.toInt() else amber, 0.15f + r % 3 * 0.35f), (0.20f + 0.50f * l) * min(1f, big / s).pow(2))) }
        for (i in 0 until min(170, leaves.size)) { val f = leaves[(i * 37) % leaves.size]; val l = m.level(f[2]); if (l > 0.12f) glow(X(f[0], f[1]), y0 - f[1] * big, s * (0.006f + 0.020f * l), amber, l * 0.40f * min(1f, big / s).pow(2)) }
        light = false; ruins(floor, s); traveller()
        // Leaves that fall slowly past us
        light = true; for (i in 0 until 64) { val life = fract(pick(i, 1) + clock * (0.022f + 0.03f * pick(i, 2))); val x = x0 + (pick(i, 3) - 0.5f) * w * 1.15f + sin(clock * 0.8f + i) * s * 0.03f + life * s * 0.10f; val y = y0 - big * 0.95f + life * (h - y0 + big); val z = s * (0.005f + 0.008f * pick(i, 4)); val a = clock * (0.7f + pick(i, 5)) + i; val c = blend(gold, amber, pick(i, 6)); val on = smooth(life * 6) * smooth((1 - life) * 5) * (0.45f + 0.55f * m.level(pick(i, 7))); val u = cos(a) * z; val v = sin(a) * z; val f = 0.4f * cos(clock * 1.7f + i); q(x - u, y - v, x + v * f, y - u * f, x + u, y + v, x - v * f, y + u * f, fade(c, on), fade(c, on * 0.7f)); glow(x, y, z * 2.4f, c, on * 0.3f) }; light = false
    }
    /** Broken arches and towers, dark against the mist. */
    private fun ruins(floor: Float, z: Float) {
        for (row in 0..1) { val y = floor + z * (0.055f + 0.085f * row); val c = if (row == 0) 0xFF49543E.toInt() else 0xFF222A20.toInt(); val low = blend(c, 0xFF8A9468.toInt(), if (row == 0) 0.45f else 0.18f); val big = z * (0.075f + 0.030f * row); val k = (w / big).toInt() + 2
            for (i in 0 until k) { val id = i + row * 50; val x = i * big + (pick(id, 1) - 0.5f) * big * 0.5f; val kind = pick(id, 2); val tall1 = big * (0.7f + 1.5f * pick(id, 3)); val l = m.level(pick(id, 9)); if (kind < 0.30f) continue
                if (kind < 0.62f) { val wide = big * 0.16f; q(x - wide * 1.2f, y, x + wide * 1.2f, y, x + wide, y - tall1, x - wide, y - tall1 * 0.94f, low, c); for (j in 0 until 3) q(x - wide + j * wide * 0.8f, y - tall1 * 0.92f, x - wide + j * wide * 0.8f + wide * 0.45f, y - tall1 * 0.92f, x - wide + j * wide * 0.8f + wide * 0.45f, y - tall1 - big * 0.12f * pick(id + j, 5), x - wide + j * wide * 0.8f, y - tall1 - big * 0.10f, c, c); light = true; for (j in 0..1) glow(x, y - tall1 * (0.45f + 0.28f * j), big * 0.09f, 0xFFFFC860.toInt(), 0.12f + 0.75f * l); light = false }
                else for (j in 0..2) { val a = x + j * big * 0.42f; val r = big * 0.15f; val top = y - tall1 * 0.55f; q(a - r - big * 0.06f, y, a - r, y, a - r, top, a - r - big * 0.06f, top, low, c); var px = a - r; var py = top; for (b in 1..8) { val t = PI.toFloat() * (1 - b / 8f); val nx1 = a + cos(t) * r; val ny1 = top - sin(t) * r; q(px, py, nx1, ny1, nx1, top - r * 1.35f, px, top - r * 1.35f, c, c); px = nx1; py = ny1 }; if (j == 2) q(a + r, y, a + r + big * 0.06f, y, a + r + big * 0.06f, top - big * 0.05f, a + r, top, low, c) } } }
    }
    private fun traveller() {
        // Someone with a staff and a long cloak has stopped on a rock to look
        val x = w * 0.15f + s * 0.02f; val z = s * 0.15f; val y = h - s * 0.115f; dusk = 0xFF050807.toInt(); sunX = 0.75f; sunY = -0.6f; val rock = 0xFF1C231C.toInt(); q(0f, y + z * 0.10f, x + z * 0.5f, y - z * 0.02f, x + z * 1.5f, h, 0f, h, rock, 0xFF0A0E0B.toInt()); q(0f, y - z * 0.10f, x - z * 0.4f, y, x + z * 0.5f, y, 0f, y + z * 0.3f, 0xFF262E24.toInt(), rock); rimLight = 0xFFD8C878.toInt(); val b = m.bass * 0.10f + 0.05f * sin(clock * 1.1f)
        for (k in 0..4) { val u = k / 4f; form(floatArrayOf(x - z * 0.01f, y - z * 0.80f, z * 0.05f, x - z * (0.04f + 0.10f * u), y - z * 0.52f, z * 0.08f, x - z * (0.06f + (0.22f + b) * u), y - z * 0.24f, z * 0.07f, x - z * (0.05f + (0.42f + 2 * b) * u), y - z * (0.02f + 0.10f * u * (1 + 3 * b)), z * 0.05f), 8) { blend(0xFF34403A.toInt(), 0xFF18201C.toInt(), it) } }
        form(floatArrayOf(x + z * 0.02f, y - z * 0.96f, z * 0.045f, x + z * 0.01f, y - z * 0.90f, z * 0.072f, x - z * 0.01f, y - z * 0.80f, z * 0.060f), 6) { 0xFF2C3832.toInt() }; form(floatArrayOf(x + z * 0.04f, y - z * 0.76f, z * 0.035f, x + z * 0.12f, y - z * 0.62f, z * 0.028f, x + z * 0.20f, y - z * 0.68f, z * 0.020f), 6) { 0xFF2C3832.toInt() }; bar(x + z * 0.24f, y + z * 0.02f, x + z * 0.17f, y - z * 1.18f, z * 0.018f, 0xFF4A4230.toInt()); later(x + z * 0.17f, y - z * 1.20f, z * (0.10f + 0.12f * m.kick), 0xFFFFE090.toInt(), 0.7f); rimLight = 0
    }

    // ---- A cube of little glass pyramids

    private val spans = FloatArray(216)
    /** The colours of the rainbow, from red (0) to violet (1). */
    private fun spectrumOf(q: Float): Int {
        fun c(at: Float) = (255 * (0.5f + 0.5f * cos(TAU * (q * 0.86f - at)))).toInt().coerceIn(0, 255)
        return (255 shl 24) or (c(0f) shl 16) or (c(0.333f) shl 8) or c(0.667f) }
    private fun prisms() {
        turnTo(clock * 0.16f + go * 0.05f + 0.12f * hop, 0.48f + 0.14f * sin(clock * 0.27f)); val k = 5; unit = min(s * 0.300f, h * 0.215f); eye = 7f; midY = cy + unit * 0.05f; val step = 2.15f / k; val all = k * k * k; val rod = 0xFFF8F8FC.toInt()
        fun c(i: Int) = (i - (k - 1) / 2f) * step
        for (i in 0 until all) { val x = i % k; val y = i / k % k; val z = i / (k * k); order[i] = i; space(c(x), c(y), c(z)); deep[i] = at[2]; val d = (x + y * 2 + z) / 16f; val l = m.level(fract(d)); spans[i] += (l - spans[i]) * min(1f, dt * (if (l > spans[i]) 14f else 4f)) }
        for (i in all until order.size) order[i] = i
        sorted(all); val v = FloatArray(15); val vz = FloatArray(5)
        for (o1 in 0 until all) { val i = order[o1]; val x = c(i % k); val y = c(i / k % k); val z = c(i / (k * k)); val l = spans[i]; val r = step * 0.47f; val tip = step * (0.55f + 0.85f * l + 0.10f * hit); val shell = (i % k == 0 || i % k == k - 1 || i / k % k == k - 1 || i / k % k == 0 || i / (k * k) == 0 || i / (k * k) == k - 1); val apart = wow * (0.5f + 0.9f * pick(i, 30)) + 0.10f * hop * (0.6f + 0.8f * pick(i, 31)) - 0.10f * m.build; val lean = (if (shell) 1f + 0.18f * l else 1f) + apart; val spin1 = 5f * wow * (pick(i, 32) - 0.5f) + 0.5f * hop * (pick(i, 33) - 0.5f); val sc = cos(spin1); val ss = sin(spin1)
            for (j in 0..4) { val a = if (j == 4) 0f else (if (j == 0 || j == 3) -r else r); val b = if (j == 4) 0f else (if (j < 2) -r else r); space(x * lean + a * sc - b * ss, y * lean + (if (j == 4) tip * 0.72f else -step * 0.28f), z * lean + a * ss + b * sc); v[j * 2] = at[0]; v[j * 2 + 1] = at[1]; vz[j] = at[2] }
            for (f in 0 until 5) { val a = if (f == 4) 0 else f; val b = if (f == 4) 2 else (f + 1) % 4; val fx = v[b * 2] - v[a * 2]; val fy = v[b * 2 + 1] - v[a * 2 + 1]; val face = abs(fx * (v[9] - v[a * 2 + 1]) - fy * (v[8] - v[a * 2])) / (unit * unit * step * step); val tint = fract(face * 1.7f + pick(i, f) * 0.9f + go * 0.04f + l * 0.4f); val film = blend(tone(tint), spectrumOf(fract(tint * 0.9f + face * 1.3f)), 0.55f); val glare = max(0f, sin(face * 5 + clock * 0.6f + i)).pow(8); val on = (0.20f + 0.44f * l + 0.45f * glare) * (0.72f + 0.35f * (vz[4] - 0.85f) * 3).coerceIn(0.4f, 1.2f)
                if (f == 4) q(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], fade(film, on * 0.5f), fade(blend(film, DARK, 0.4f), on * 0.35f)) else q(v[a * 2], v[a * 2 + 1], v[b * 2], v[b * 2 + 1], v[8], v[9], v[8], v[9], fade(film, min(0.9f, on)), fade(blend(film, -1, 0.12f + 0.75f * glare), min(0.95f, on * 1.35f))) }
            light = true; val split = s * (0.0018f + 0.0050f * l + 0.006f * wow); for (j in 0 until 4) { hair(v[j * 2] - split, v[j * 2 + 1], v[8] - split, v[9], 1.3f, 0xFFFF3040.toInt(), 0.28f + 0.55f * l); hair(v[j * 2] + split, v[j * 2 + 1], v[8] + split, v[9], 1.3f, 0xFF2A60FF.toInt(), 0.28f + 0.55f * l) }; light = false
            for (j in 0 until 4) { hair(v[j * 2], v[j * 2 + 1], v[8], v[9], 1.0f, if (j % 2 == 0) -1 else 0xFFB8A8D0.toInt(), 0.42f + 0.3f * l); val b = (j + 1) % 4; hair(v[j * 2], v[j * 2 + 1], v[b * 2], v[b * 2 + 1], 1.3f, rod, 0.55f) } }
        light = true; for (i in 0 until 26) { val l = spans[(i * 29) % all]; val j = (i * 29) % all; space(c(j % k), c(j / k % k) + step * 0.7f, c(j / (k * k))); glow(at[0], at[1], unit * (0.08f + 0.20f * l), tone(pick(i, 1)), l * l * 0.7f) }; light = false
    }

    // ---- Strands: bundles of soft tubes that follow a current. With [fire] they are trails of light, blue and orange, and much faster.

    private fun flow(x: Float, y: Float, t: Float): Float = sin(x * 2.1f + t * 0.31f) * 1.25f + sin(y * 2.7f - t * 0.23f + x * 0.8f) * 1.15f + 0.7f * sin((x + y) * 4.1f + t * 0.17f + 1.3f) + 0.35f * sin(x * 7.3f - y * 5.9f + t * 0.4f)
    private fun strands(fire: Boolean) {
        val bundles = if (fire) 22 else 15; val per = if (fire) 11 else 12; val steps = if (fire) 54 else 60; val span = max(w, h) / s; val t = go * (if (fire) 0.55f else 0.30f); val blue = tone(0f); val mid = tone(0.5f); val rose = tone(1f); if (fire) light = true
        for (b in 0 until bundles) { val q0 = b / (bundles - 1f); val l = m.level(q0); val g = calm(q0); val long = (if (fire) 1.25f else 1.15f) * (0.68f + 0.28f * g + 0.25f * pick(b, 3) + 0.35f * wow); val wide = 0.030f + 0.10f * g + 0.03f * hop + 0.10f * wow + 0.03f * pick(b, 4); val x0 = (pick(b, 1) - 0.5f) * (w / s) * 1.05f; val y0 = (pick(b, 2) - 0.5f) * (h / s) * 1.0f
            val depth = pick(b, 6); val near = if (depth > 0.8f) 1.9f else 1f
            for (j in 0 until per) { val v = j / (per - 1f) - 0.5f; var x = x0 + v * 0.05f + 0.05f * sin(t * 0.7f + b); var y = y0 + v * 0.03f + 0.05f * cos(t * 0.6f + b * 2); val warm = if (fire) (if ((b * 5 + j) % 7 < 3) 1f else 0f) else (0.5f + 0.5f * sin(b * 1.7f + v * 3)).pow(1.6f)
                for (i in 0 until steps) { val u = i / (steps - 1f); val a = flow(x + v * wide * 3 * u, y + b * 0.07f, t) + v * (1.6f + 2.2f * g) * u * u; x += cos(a) * long / steps; y += sin(a) * long / steps; val side = v * wide * sin(u * PI.toFloat() * 0.9f + 0.1f) * 2; tx[i] = cx + (x - sin(a) * side) * s; ty[i] = cy + (y + cos(a) * side) * s
                    val run = if (fire) max(0f, 1 - abs(fract(u - (clock * (0.40f + 0.3f * pick(b, 7)) + go * 0.25f) + pick(b * 20 + j, 5)) - 0.5f) * 3.2f) else 0f; val c = if (fire) blend(if (warm > 0.5f) rose else blend(blue, mid, u), -1, 0.06f + 0.30f * run * l) else blend(blend(blue, mid, u), rose, (warm * sin(u * PI.toFloat())).coerceIn(0f, 1f)); tc[i] = fade(c, smooth(u * 8) * smooth((1 - u) * 5) * (if (fire) (0.07f + 0.16f * l + 0.55f * run * (0.3f + l)) / near else 0.34f + 0.60f * l)) }
                val r = s * (if (fire) (0.0030f + 0.0085f * pick(b * 9 + j, 8) * (0.5f + 0.9f * g)) * near else 0.0042f + 0.0048f * pick(b, 9) + 0.0022f * g)
                if (!fire) { // A round tube: a dark edge, its colour, and a line of light along the top
                    for (i in 0 until steps) { val c = tc[i]; tc[i] = (blend(0xFF1A1230.toInt(), c or (0xFF shl 24), 0.42f) and 0xFFFFFF) or (c and (0xFF shl 24)) }; thread(steps, r * 1.5f); for (i in 0 until steps) { val u = i / (steps - 1f); val c = blend(blend(blue, mid, u), rose, (warm * sin(u * PI.toFloat())).coerceIn(0f, 1f)); val pulse = max(0f, 1 - abs(fract(u - go * 0.35f + q0 * 3f) - 0.5f) * 6f); tc[i] = (blend(c, -1, 0.08f + 0.70f * pulse * l) and 0xFFFFFF) or (tc[i] and (0xFF shl 24)); tx[i] -= r * 0.12f; ty[i] -= r * 0.16f }; thread(steps, r * 0.80f)
                    if (j % 3 == 1) { n = 0; for (i in 3 until steps - 3 step 2) if (pick(b * 60 + i, j) < 0.35f + 0.5f * l) p(tx[i], ty[i]); dots(r * 0.55f + 1f, fade(blend(rose, -1, 0.6f), 0.35f + 0.6f * l)) }
                } else { thread(steps, r); if (j % 4 == 0) glow(tx[steps - 6], ty[steps - 6], s * (0.008f + 0.030f * l) * near, if (warm > 0.5f) rose else blue, (0.05f + 0.30f * l) / near) } } }
        if (fire) { for (i in 0 until 60) { val life = fract(clock * (0.25f + 0.4f * pick(i, 1)) + pick(i, 2)); val a = pick(i, 3) * TAU; val r = life * s * (0.25f + 0.55f * pick(i, 4)) * (span * 0.6f); val x = cx + cos(a) * r; val y = cy + sin(a) * r; val l = m.level(pick(i, 5)); streak(x, y, x - cos(a) * s * 0.05f * (0.3f + l), y - sin(a) * s * 0.05f * (0.3f + l), s * 0.0022f, if (i % 2 == 0) blue else rose, (1 - life) * (0.2f + 0.8f * l)) }; light = false }
        else { for (k in 0 until 26) { val l = m.level(k / 25f); for (i in 0 until 90) { val u = i / 89f; val a = u * 5.0f + k * 0.018f + go * 0.06f; val r = s * (0.05f + 0.40f * u + 0.0035f * k * (1 + l)); tx[i] = cx + s * 0.06f + cos(a) * r; ty[i] = cy + sin(a) * r * 1.05f; tc[i] = fade(blend(rose, blue, u), (0.05f + 0.28f * l) * smooth(u * 6) * smooth((1 - u) * 4)) }; thread(90, s * 0.0011f); if (k % 3 == 0) { n = 0; for (i in 0 until 90 step 3) p(tx[i], ty[i]); dots(s * 0.0034f, fade(blend(rose, -1, 0.35f), 0.20f + 0.65f * l)) } } }
    }
}
