package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* Two visuals seen through your own eyes: an endless house of stairs, and two blades of light that cut cubes on the beat. Gallery.kt draws the places, this file moves the body. */

/** How high the landing (i, k) lies, 0 or 1. The program "stairs" builds the house from the same rule, so the feet stay on the steps. */
internal fun landing(i: Int, k: Int): Int { val j = Math.floorMod(i + 2 * k, 4); return if (j == 1 || j == 2) 1 else 0 }

class StairStage(private val rnd: Random) : Halls() {
    companion object { const val CELL = 8f; const val RISE = 3.5f; const val STOREY = 10.5f; const val THICK = 0.6f; const val HEAD = 1.62f }
    private val place = Effect("stairs"); private val wayX = intArrayOf(0, 1, 0, -1); private val wayZ = intArrayOf(1, 0, -1, 0)
    private var i = 0; private var k = 0; private var way = 0; private var next = -1; private var gone = 4f; private var floor0 = 0f; private var speed = 1.6f
    private var x = 0f; private var y = HEAD; private var z = 0f; private var first = true
    private var yaw = 0f; private var yawV = 0f; private var tip = 0f; private var roll = 0f; private var over = 0f; private var overAim = 0f; private var flips = 0; private var struck = false; private var wave = 40f; private var paced = 0f; private var since = 0f

    private fun slope(a: Int, b: Int, w: Int) = landing(a + wayX[w], b + wayZ[w]) - landing(a, b)
    /** Never straight back, and rather a change: after a climb a level walk or a way down. */
    private fun choose(): Int {
        val a = i + wayX[way]; val b = k + wayZ[way]; val now = slope(i, k, way); val open = listOf(way, (way + 1) % 4, (way + 3) % 4)
        val good = open.filter { slope(a, b, it) != now }; return if (good.isNotEmpty() && rnd.nextInt(5) > 0) good.random(rnd) else open.random(rnd)
    }

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        live(place); since += dt
        // Two steps to a beat, faster when the music is loud
        val gap = tempo.gap.coerceIn(0.35f, 0.9f); val want = (if (tempo.quiet) 1.0f else 0.4f * 2 / gap * (0.80f + 0.45f * m.loud)) + 2.2f * wow; speed += (want - speed) * min(1f, dt * 1.8f); gone += speed * dt; paced += speed * dt
        if (next < 0 && gone > CELL - 2.6f) next = choose()
        if (gone >= CELL) { gone -= CELL; floor0 += RISE * slope(i, k, way); i += wayX[way]; k += wayZ[way]; if (next >= 0) way = next; next = -1 }
        // Far from the start the numbers would lose their precision. The house repeats itself, so nobody notices a jump by a whole period.
        if (abs(i) >= 64) { val d = if (i > 0) -64 else 64; i += d; x += d * CELL }; if (abs(k) >= 64) { val d = if (k > 0) -64 else 64; k += d; z += d * CELL }
        // A drop turns the house upside down: a leap to the ceiling, where the same stairs hang the other way up
        if (wow > 0.9f && !struck && since > 6f) { struck = true; flips++; overAim = 1f - overAim; since = 0f }; if (wow < 0.3f) struck = false
        over += (overAim - over).coerceIn(-dt * 0.72f, dt * 0.72f); val leap = smooth(over); val rolled = (flips - (if (flips % 2 == 1) 1 - leap else leap)) * PI.toFloat()
        val up = slope(i, k, way); val along = ((gone - 1.2f) / 5.6f).coerceIn(0f, 1f); val ground = floor0 + RISE * up * along + (if (up != 0 && gone > 1.2f && gone < 6.8f) 0.10f else 0f)
        val stride = paced / 0.8f * PI.toFloat(); val bob = 0.030f * abs(sin(stride)) - 0.018f * hop; val toX = i * CELL + wayX[way] * gone; val toZ = k * CELL + wayZ[way] * gone; val toY = ground + mixed(HEAD, STOREY - THICK - HEAD, leap)
        val r = min(1f, dt * 4.6f); if (first) { first = false; x = toX; y = toY; z = toZ; yaw = 0f } else { x += (toX - x) * r; y += (toY - y) * min(1f, dt * 6.5f); z += (toZ - z) * r }
        // The storeys repeat too
        if (abs(y) > STOREY * 40) { val d = if (y > 0) -STOREY * 30 else STOREY * 30; y += d; floor0 += d }
        // The head turns before the feet do, and looks where the stairs lead
        val look = if (next >= 0 && gone > CELL - 1.9f) next else way; var aim = look * PI.toFloat() / 2 - yaw; while (aim > PI) aim -= TAU; while (aim < -PI) aim += TAU; yawV += (aim * 9f - yawV * 5.6f) * dt; yaw += yawV * dt
        val seen = (if (gone > CELL - 1.9f && next >= 0) slope(i + wayX[way], k + wayZ[way], next) else up) * (if (over > 0.5f) -1 else 1); tip += ((if (seen > 0) 0.16f else if (seen < 0) -0.44f else -0.10f) - tip) * min(1f, dt * 1.7f); roll += (rolled - roll) * min(1f, dt * 9f)
        val yw = yaw + 0.13f * sin(clock * 0.31f) + 0.05f * sin(clock * 0.73f); val pt = tip + 0.05f * sin(clock * 0.43f) - 0.010f * hop; val rl = roll + 0.012f * sin(stride) - 0.10f * yawV
        val fx = sin(yw); val fz = cos(yw); val cr = cos(rl); val sr = sin(rl)
        // Up and right, first rolled about the way we face, then all three tipped up or down
        val ux = fz * sr; val uy = cr; val uz = -fx * sr; val rx = fz * cr; val ry = -sr; val rz = -fx * cr; val cp = cos(pt); val sp = sin(pt)
        wave = if (hit > 0.95f) 0f else min(60f, wave + dt * 26f)
        place.put("eye", x, y + bob * (if (over > 0.5f) -1 else 1), z); place.put("ahead", fx * cp + ux * sp, uy * sp, fz * cp + uz * sp); place.put("above", ux * cp - fx * sp, uy * cp, uz * cp - fz * sp); place.put("aside", rx, ry, rz); place.put("wave", wave); place.put("wow", wow)
        if (!give(place)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.4f), DARK)
        light = false; e.add = false
    }
}

class BladeStage(private val rnd: Random) : Halls() {
    companion object { const val MOST = 14; const val CUT = 1.55f; const val PACE = 8.5f; const val EYE = 1.55f; const val DOWN = 0.055f; const val FOCUS = 0.92f }
    private val place = Effect("blades"); private val spots = FloatArray(MOST * 4); private val turns = FloatArray(MOST * 4)
    /** A cube on its way. [hand] is 0 for the left blade and 1 for the right one, [way] the direction of the cut, and [due] the seconds until it has to fall apart. */
    private class Cube(val cue: Cue?, val late: Float, val hand: Int, val x: Float, val y: Float, val way: Float, var due: Float) { var cut = false; var age = 0f; var vx = 0f; var vy = 0f; var spin = 0f }
    private class Spark(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int, val long: Float) { var age = 0f }
    private val cubes = ArrayList<Cube>(); private val sparks = ArrayList<Spark>(); private val known = HashSet<Int>(); private var turnOf = 0
    /** Where the tip and the grip of each blade are: x, y, z, and the same for the last moments. */
    private val tips = arrayOf(floatArrayOf(-0.35f, 1.9f, 1.6f), floatArrayOf(0.35f, 1.9f, 1.6f)); private val grips = arrayOf(floatArrayOf(-0.30f, 1.0f, 0.62f), floatArrayOf(0.30f, 1.0f, 0.62f))
    private val past = Array(2) { FloatArray(16 * 6) }; private var pastN = 0; private var sincePast = 0f; private val flash = FloatArray(2); private var sway = 0f; private var go1 = 0f

    private fun see(x: Float, y: Float, z: Float): Float { val dy = y - EYE - 0.012f * hop; val dx = x - sway; val c = cos(DOWN); val d = sin(DOWN); val pz = z * c - dy * d; val py = dy * c + z * d; val k = FOCUS / max(0.08f, pz); at[0] = cx + dx * k * s; at[1] = cy - py * k * s; return k * s }

    private fun plan() {
        for (c in tempo.cues) if (!c.done && c.due > 0.45f && known.add(c.n)) {
            val lively = 0.35f * m.loud + 0.65f * m.energy; val hand = turnOf++ % 2; val twin = c.n % 8 == 0 || lively > 0.72f && c.n % 4 == 2
            add(c, 0f, hand); if (twin) add(c, 0f, 1 - hand); else if (lively > 0.45f && pick(c.n, 5) < 0.25f + 0.7f * lively) { add(c, 0.5f, 1 - hand); turnOf++ }
        }
        if (known.size > 400) known.clear()
    }
    private fun add(c: Cue, late: Float, hand: Int) {
        val seed = c.n * 2 + (if (late > 0) 1 else 0) + hand * 1000; val out = pick(seed, 1) > 0.45f; val x = (if (hand == 0) -1 else 1) * (if (out) 0.56f else 0.21f); val row = (pick(seed, 2) * 3).toInt().coerceAtMost(2)
        // Mostly down, up from below, across, and now and then on the slant
        val steps = when (row) { 0 -> intArrayOf(2, 2, 1, 3); 1 -> intArrayOf(6, 6, 7, 5, if (hand == 0) 4 else 0); else -> intArrayOf(6, 6, 6, 5, 7) }; val way = steps[(pick(seed, 3) * steps.size).toInt().coerceAtMost(steps.size - 1)] * TAU / 8
        cubes += Cube(c, late, hand, x, 1.02f + 0.38f * row, way, c.due + late * tempo.gap)
    }

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        live(place); plan(); go1 = (go1 + dt * PACE) % 2400f; sway = 0.045f * sin(clock * 0.37f); for (j in 0..1) flash[j] = max(0f, flash[j] - dt * 5f)
        for (c in cubes) { if (!c.cut) { c.due -= dt; val cue = c.cue; if (cue != null && !cue.done) c.due += (cue.due + c.late * tempo.gap - c.due) * min(1f, dt * 14f); if (c.due <= 0f) slice(c) } else c.age += dt }
        cubes.removeAll { it.cut && it.age > 0.60f }
        swing(); fill()
        place.put("wow", wow); place.put("run", go1); place.put("sway", sway, EYE + 0.012f * hop); place.put("left", tips[0][0], tips[0][1], flash[0]); place.put("right", tips[1][0], tips[1][1], flash[1])
        if (!give(place)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.4f), DARK)
        for (hand in 0..1) blade(hand); burst(); light = false; e.add = false
    }

    /** The moment of the cut: two halves, a flash and a shower of sparks. */
    private fun slice(c: Cube) {
        c.cut = true; c.age = -c.due; flash[c.hand] = 1f; val ink = tone(if (c.hand == 0) 0f else 1f); val dx = cos(c.way); val dy = sin(c.way); c.vx = dx * 1.5f; c.vy = dy * 1.2f + 0.7f; c.spin = 5f + 5f * rnd.nextFloat()
        repeat(34) { val u = rnd.nextFloat() - 0.5f; val a = rnd.nextFloat() * TAU; val f = 0.6f + 2.6f * rnd.nextFloat() * rnd.nextFloat(); sparks += Spark(c.x + dx * u * 0.34f, c.y + dy * u * 0.34f, CUT - 0.10f, cos(a) * f + dx * 1.8f, sin(a) * f + dy * 1.8f + 0.5f, -1.2f * rnd.nextFloat(), if (it % 3 == 0) -1 else ink, 0.35f + 0.45f * rnd.nextFloat()) }
        while (sparks.size > 260) sparks.removeAt(0)
    }

    /** Each hand goes to where its next cube will be, lifts the blade on the far side, and draws it through on the very beat. */
    private fun swing() {
        for (hand in 0..1) {
            val to = cubes.filter { it.hand == hand && (!it.cut || it.age < 0.11f) }.minByOrNull { if (it.cut) -1f else it.due }; val side = if (hand == 0) -1 else 1; val t = tips[hand]; val g = grips[hand]; val ax: Float; val ay: Float; val fast: Float
            if (to == null || to.due > 1.1f) { ax = side * (0.40f + 0.05f * sin(clock * 0.9f + hand)); ay = 1.80f + 0.05f * sin(clock * 1.1f + hand * 2) + 0.03f * hop; fast = 5f }
            else { val at1 = if (to.cut) -to.age else to.due; val reach = if (at1 > 0.16f) -0.50f - 0.12f * smooth((0.5f - at1) * 3) else mixed(0.52f, -0.62f, smooth((at1 + 0.11f) / 0.27f)); ax = to.x + cos(to.way) * reach; ay = to.y + sin(to.way) * reach; fast = if (at1 > 0.16f) 11f else 60f }
            val r = min(1f, dt * fast); t[0] += (ax - t[0]) * r; t[1] += (ay - t[1]) * r; t[2] = CUT + 0.12f
            val gx = side * 0.29f + (t[0] - side * 0.35f) * 0.30f; val gy = 0.98f + (t[1] - 1.45f) * 0.26f; val r1 = min(1f, dt * 16f); g[0] += (gx - g[0]) * r1; g[1] += (gy - g[1]) * r1; g[2] = 0.66f
        }
        sincePast += dt; if (sincePast > 0.011f) { sincePast = 0f; for (hand in 0..1) { val a = past[hand]; System.arraycopy(a, 0, a, 6, 90); for (j in 0..2) { a[j] = tips[hand][j]; a[3 + j] = mixed(grips[hand][j], tips[hand][j], 0.42f) } }; pastN = min(16, pastN + 1) }
    }

    /** Hands the nearest cubes and halves to the program. */
    private fun fill() {
        spots.fill(0f); turns.fill(0f); var j = 0
        for (c in cubes.sortedBy { if (it.cut) 0f else it.due }) {
            if (j >= MOST) break; val z = CUT + c.due.coerceAtLeast(0f) * PACE; if (!c.cut) { if (z > 21f) continue; spots[j * 4] = c.x; spots[j * 4 + 1] = c.y; spots[j * 4 + 2] = z; spots[j * 4 + 3] = 0.165f * (1 + 0.05f * m.hop); turns[j * 4] = c.way + TAU / 4; turns[j * 4 + 1] = 0f; turns[j * 4 + 2] = 0f; turns[j * 4 + 3] = c.hand.toFloat(); j++; continue }
            for (half in intArrayOf(-1, 1)) { if (j >= MOST) break; val a = c.age; val nx1 = -sin(c.way) * half; val ny1 = cos(c.way) * half; spots[j * 4] = c.x + nx1 * (0.02f + 1.55f * a) + c.vx * 0.22f * a; spots[j * 4 + 1] = c.y + ny1 * (0.02f + 1.55f * a) + c.vy * 0.5f * a - 3.4f * a * a; spots[j * 4 + 2] = CUT - 0.35f * a; spots[j * 4 + 3] = 0.165f; turns[j * 4] = c.way + TAU / 4 + half * a * c.spin * 0.22f; turns[j * 4 + 1] = half * a * c.spin * 0.30f; turns[j * 4 + 2] = half.toFloat(); turns[j * 4 + 3] = c.hand + min(0.49f, a * 0.55f); j++ }
        }
        spots.copyInto(place.numbers.getOrPut("spot") { FloatArray(MOST * 4) }); turns.copyInto(place.numbers.getOrPut("pose") { FloatArray(MOST * 4) })
    }

    /** A tapering beam between two places, bright along its middle and soft at its sides. */
    private fun beam(a: FloatArray, b: FloatArray, r: Float, c: Int, on: Float) {
        val k0 = see(a[0], a[1], a[2]); val x0 = at[0]; val y0 = at[1]; val k1 = see(b[0], b[1], b[2]); val x1 = at[0]; val y1 = at[1]; val d = kotlin.math.hypot(x1 - x0, y1 - y0) + 1e-3f; val ux = -(y1 - y0) / d; val uy = (x1 - x0) / d; val r0 = r * k0; val r1 = r * k1; val hot = fade(c, on); val none = c and 0xFFFFFF
        for (side in intArrayOf(-1, 1)) { q(x0, y0, x1, y1, x1 + ux * r1 * side, y1 + uy * r1 * side, x0 + ux * r0 * side, y0 + uy * r0 * side, hot, none); // A round end
            for (j in 0 until 6) { val p0 = j * TAU / 24 * side; val p1 = (j + 1) * TAU / 24 * side; fun ex(p: Float) = x1 + (ux * cos(p) * side + (x1 - x0) / d * abs(sin(p))) * r1
                fun ey(p: Float) = y1 + (uy * cos(p) * side + (y1 - y0) / d * abs(sin(p))) * r1
                q(x1, y1, x1, y1, ex(p1), ey(p1), ex(p0), ey(p0), hot, none) } }
    }
    private val end1 = FloatArray(3); private val end2 = FloatArray(3)
    private fun blade(hand: Int) {
        val c = tone(if (hand == 0) 0f else 1f); val g = grips[hand]; val t = tips[hand]; val a = past[hand]; light = true
        // The fan of light it leaves behind
        for (j in 0 until pastN - 1) { val o0 = j * 6; val o1 = o0 + 6; val far1 = abs(a[o0] - a[o1]) + abs(a[o0 + 1] - a[o1 + 1]); if (far1 < 0.004f) continue; val on0 = (1 - j / 15f); val on1 = (1 - (j + 1) / 15f); val push = min(1f, far1 * 9f); see(a[o0], a[o0 + 1], a[o0 + 2]); val x0 = at[0]; val y0 = at[1]; see(a[o0 + 3], a[o0 + 4], a[o0 + 5]); val x1 = at[0]; val y1 = at[1]; see(a[o1 + 3], a[o1 + 4], a[o1 + 5]); val x2 = at[0]; val y2 = at[1]; see(a[o1], a[o1 + 1], a[o1 + 2]); q(x0, y0, at[0], at[1], x2, y2, x1, y1, fade(blend(c, -1, 0.40f * on0 * on0), 0.55f * on0 * on1 * push), fade(c, 0.05f * on0 * push)) }
        // The blade itself: a wide glow, the coloured light, and a white core
        for (j in 0..2) end1[j] = mixed(g[j], t[j], 0.10f); val pulse = 0.9f + 0.10f * sin(clock * 47f + hand) + 0.35f * flash[hand] + 0.15f * m.kick
        beam(end1, t, 0.150f, c, 0.22f * pulse); beam(end1, t, 0.052f, c, 0.80f * pulse); beam(end1, t, 0.030f, blend(c, -1, 0.55f), 0.95f); beam(end1, t, 0.019f, -1, 1f); light = false
        // The grip, in the light of its own blade
        for (j in 0..2) end2[j] = g[j] + (g[j] - t[j]) * 0.30f; end2[2] = max(0.34f, end2[2]); val steel = 0xFF3A3F4C.toInt(); sunX = if (hand == 0) -0.7f else 0.7f; sunY = -0.5f; rimLight = c; dusk = 0xFF07080E.toInt()
        val k0 = see(end1[0], end1[1], end1[2]); val x0 = at[0]; val y0 = at[1]; val k1 = see(end2[0], end2[1], end2[2]); val x1 = at[0]; val y1 = at[1]; fun pt(u: Float, r: Float) = floatArrayOf(mixed(x0, x1, u), mixed(y0, y1, u), r * mixed(k0, k1, u))
        form(pt(0f, 0.034f) + pt(0.07f, 0.036f) + pt(0.10f, 0.028f) + pt(0.55f, 0.028f) + pt(1f, 0.030f), 6) { lit(steel, 1.05f - 0.3f * it) }
        for (j in 0 until 6) { val u = 0.18f + j * 0.12f; val v = pt(u, 0.029f); val d = kotlin.math.hypot(x1 - x0, y1 - y0) + 1e-3f; val ux = -(y1 - y0) / d * v[2]; val uy = (x1 - x0) / d * v[2]; hair(v[0] - ux, v[1] - uy, v[0] + ux, v[1] + uy, v[2] * 0.20f, 0xFF0A0B10.toInt(), 0.9f) }; val b = pt(0.12f, 0.010f); glow(b[0], b[1], b[2] * 1.6f, blend(c, -1, 0.5f), 1f)
        light = true; glow(x0, y0, k0 * 0.085f, c, 0.55f * pulse); light = false; rimLight = 0
    }
    private fun burst() {
        light = true; for (c in cubes) if (c.cut && c.age < 0.20f) { val on = 1 - c.age / 0.20f; val ink = tone(if (c.hand == 0) 0f else 1f); val r = 0.30f + 1.5f * c.age; see(c.x - cos(c.way) * r, c.y - sin(c.way) * r, CUT - 0.17f); val x0 = at[0]; val y0 = at[1]; val k = see(c.x + cos(c.way) * r, c.y + sin(c.way) * r, CUT - 0.17f); streak(at[0], at[1], x0, y0, k * 0.020f * on, blend(ink, -1, 0.7f), on); see(c.x, c.y, CUT - 0.17f); glow(at[0], at[1], k * (0.20f + 0.9f * c.age), blend(ink, -1, 0.35f), 0.60f * on * on) }
        for (f in sparks) { f.age += dt; f.vy -= 3.4f * dt; val drag = 1 - min(1f, dt * 1.6f); f.vx *= drag; f.vy *= drag; f.x += f.vx * dt; f.y += f.vy * dt; f.z += f.vz * dt; if (f.y < 0.02f) { f.y = 0.02f; f.vy = abs(f.vy) * 0.4f }; if (f.z < 0.3f || f.age > f.long) continue; val on = 1 - f.age / f.long; val k = see(f.x, f.y, f.z); val x0 = at[0]; val y0 = at[1]; see(f.x - f.vx * 0.035f, f.y - f.vy * 0.035f, f.z); streak(x0, y0, at[0], at[1], k * 0.0052f, blend(f.c, 0xFFFFB050.toInt(), 0.4f * f.age / f.long), on) }
        sparks.removeAll { it.age > it.long || it.z < 0.3f }; light = false
    }
}
