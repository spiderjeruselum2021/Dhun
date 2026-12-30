package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* A panda with two blades of light, in a bamboo grove at night. Peaches fly in on the beat and are cut at that very moment.
   Everything has a real place in space: x to the right, y up, z towards us, in units of about a third of the panda's height. The panda
   itself is the "panda" program in Effects.kt, which looks from the same place. */

class PandaStage(private val rnd: Random) : Shaped() {

    private class Block(val side: Int, var due: Float, val spin: Float, val both: Boolean) { var sure = false; var struck = false; var age = 0f }
    /** Something small that flies. [kind] is 0 for a spark, 1 for a drop of juice, 2 for an ember. */
    private class Mote(val kind: Int, var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int, val size: Float, val life: Float) { var age = 0f; var down = false; val turn = x * 7f + y * 13f }
    /** Half a peach, tumbling. */
    private class Half(val body: Fruit, var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val side: Int, val turn: FloatArray, val rx: Float, val ry: Float, val rz: Float) { var age = 0f }
    private class Ring(val x: Float, val y: Float, val z: Float, val c: Int, val big: Float) { var age = 0f }
    private class Arm { var a = 0f; var from = 0f; var to = 0f; var strike = 9f; val past = FloatArray(9); val since = FloatArray(9) { 9f }; var hit = 0f; var w = 0f; var wV = 0f; var push = 0f; var pushV = 0f; var way = 0 }

    private val blocks = ArrayList<Block>(); private val motes = ArrayList<Mote>(); private val halves = ArrayList<Half>(); private val rings = ArrayList<Ring>(); private val arms = Array(2) { Arm() }
    private val steps = FloatArray(7); private var stepN = 0; private var sinceSoon = 9f; private var gapNow = 0.5f; private var turnNext = 0; private var count = 0
    private var bend = 0f; private var bendV = 0f; private var jump = 0f; private var jumpV = 0f; private var fell = 0f; private var joy = 0f; private var clock = 0f; private var bounce = 0f; private var look = 0f; private var shut = 0f; private var boom = 0f; private var crouch = 0f
    private val flight = 1.9f; private val early = 0.075f

    /** Plans the blocks. [Mood.soon] tells of each beat a moment before it is heard, so the block that belongs to it can be there in time. */
    private fun plan(dt: Float) {
        sinceSoon += dt
        for (b in blocks) { b.due -= dt; b.age += dt }
        if (m.soon >= 0) {
            if (sinceSoon < 1.6f) { System.arraycopy(steps, 0, steps, 1, steps.size - 1); steps[0] = sinceSoon; stepN = min(steps.size, stepN + 1); val a = steps.copyOf(stepN); a.sort(); var g = a[stepN / 2]; while (g < 0.33f) g *= 2; while (g > 0.95f) g /= 2; gapNow = g } else stepN = 0
            sinceSoon = 0f
            var best: Block? = null; for (b in blocks) if (!b.sure && !b.struck && abs(b.due - m.soon) < gapNow * 0.45f && (best == null || abs(b.due - m.soon) < abs(best.due - m.soon))) best = b
            if (best != null) { val off = m.soon - best.due; val at = best.due; for (b in blocks) if (!b.sure && !b.struck) if (abs(b.due - at) < 0.01f) { b.due += off; b.sure = true } else if (b.due > at) b.due += off * 0.6f }
            else if (blocks.none { abs(it.due - m.soon) < 0.2f }) send(m.soon, true)
        }
        // Between beats the next ones are guessed from the tempo
        if (stepN >= 2 && sinceSoon < gapNow * 2.6f) {
            var last = -1f; for (b in blocks) last = max(last, b.due); if (last < 0.05f) last = max(0.05f, gapNow - sinceSoon)
            if (last < flight - gapNow) send(last + gapNow, false)
        }
        // With no beat left to follow, guesses that are still far away are taken back
        if (sinceSoon > 2.5f) { stepN = 0; blocks.removeAll { !it.sure && it.due > 0.5f } }
    }
    private fun send(due: Float, sure: Boolean) {
        if (blocks.size > 14) return
        val both = ++count % 8 == 0
        for (k in 0..if (both) 1 else 0) { blocks += Block(turnNext, due, (rnd.nextFloat() - 0.5f) * 0.5f, both).also { it.sure = sure }; turnNext = 1 - turnNext }
        if (both) turnNext = 1 - turnNext
    }


    // ---- Where things are

    private var u = 1f; private var feet = 0f; private var camX = 0f
    private val eyeY = 2.4f; private val eyeZ = 7f

    /** From a place in space to a place on the screen. The third number is how much bigger things look there than beside the panda. */
    private fun see(x: Float, y: Float, z: Float): FloatArray { val k = eyeZ / max(0.4f, eyeZ - z); at[0] = cx + (camX + (x - camX) * k) * u; at[1] = feet - (eyeY + (y - eyeY) * k) * u; at[2] = k; return at }
    private fun pt(v: FloatArray) = see(v[0], v[1], v[2])
    private fun dot3(x: Float, y: Float, z: Float) { see(x, y, z); p(at[0], at[1]) }

    private val shoulder = Array(2) { FloatArray(3) }; private val elbow = Array(2) { FloatArray(3) }; private val hand = Array(2) { FloatArray(3) }; private val grip = Array(2) { FloatArray(3) }; private val tip = Array(2) { FloatArray(3) }
    private var leanC = 1f; private var leanS = 0f; private var dip = 0f
    private val hold = FloatArray(6)

    /** From the panda's own upright body to the leaning, dipping one. */
    private fun body(o: FloatArray, x: Float, y: Float, z: Float) { val b = y - 0.25f; o[0] = x * leanC + b * leanS; o[1] = 0.25f - dip - x * leanS + b * leanC; o[2] = z }

    /** The hand, and the way the blade points, for an arm that goes from raised (0) to lowered (1). */
    private fun pose(a: Float, w: Float = a, way: Int = 0) {
        // [w] is the wrist, which follows the arm and flicks past it; [way] bends the path of the cut: wide, or close in front of the body
        val f = mixed(1.04f, -0.74f, a); val g = mixed(1.52f, -1.12f, w); val out = max(0f, cos(f)); val mid = (4 * a * (1 - a)).coerceIn(0f, 1f); val reach = if (way == 1) 0.10f else if (way == 2) -0.07f else 0f
        hold[0] = 0.60f + (0.62f + reach * mid) * cos(f); hold[1] = 1.38f + 0.64f * sin(f) + (if (way == 2) 0.07f * mid else 0f); hold[2] = 0.28f + 0.42f * out + (if (way == 2) 0.16f * mid else 0f)
        val x = cos(g); val y = sin(g); val z = 0.10f + 0.24f * max(0f, cos(g)); val d = sqrt(x * x + y * y + z * z); hold[3] = x / d; hold[4] = y / d; hold[5] = z / d
    }
    private fun place(i: Int) {
        val z = if (i == 0) -1 else 1; val r = arms[i]; pose(r.a, r.w, r.way)
        // The shoulder is pushed forward and up by its own blow, and drawn back by the other's
        val sx = 0.47f + 0.02f * r.push; val sy = 1.36f + 0.05f * (hold[1] - 1.38f) + 0.03f * r.push; val sz = 0.04f + 0.13f * r.push - 0.08f * arms[1 - i].push; body(shoulder[i], z * sx, sy, sz); body(hand[i], z * hold[0], hold[1], hold[2])
        // Two bones of fixed length: the elbow lies on the ring that both can reach, outwards and down
        val dx = hold[0] - sx; val dy = hold[1] - sy; val dz = hold[2] - sz; val d = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f); val up = max(0.47f, d * 0.505f); val fore = max(0.46f, d * 0.505f); val along1 = (up * up - fore * fore + d * d) / (2 * d); val bow = sqrt(max(0f, up * up - along1 * along1)); val ux = dx / d; val uy = dy / d; val uz = dz / d
        var px = 0.55f; var py = -0.80f + 0.25f * r.push; var pz = -0.35f; val k = px * ux + py * uy + pz * uz; px -= k * ux; py -= k * uy; pz -= k * uz; val o = bow / sqrt(px * px + py * py + pz * pz + 1e-5f); body(elbow[i], z * (sx + ux * along1 + px * o), sy + uy * along1 + py * o, sz + uz * along1 + pz * o)
        body(grip[i], z * (hold[0] + hold[3] * 0.24f), hold[1] + hold[4] * 0.24f, hold[2] + hold[5] * 0.24f); body(tip[i], z * (hold[0] + hold[3] * 1.52f), hold[1] + hold[4] * 1.52f, hold[2] + hold[5] * 1.52f)
    }

    private val hitX = 1.74f; private val hitY = 1.42f; private val hitZ = 0.80f
    private val spot = FloatArray(3)
    /** The straight line a block follows: [go] is 0 where it appears and 1 where it is cut. */
    private fun along(go: Float, side: Int) {
        val z = if (side == 0) -1 else 1; val z0 = 5.15f; val k = eyeZ / (eyeZ - z0); val sx = (if (h > w) w * 0.285f else max(w * 0.36f, hitX * u * 1.25f)) / u; val sy = (max(h * 1.0f, feet + u * 0.9f) - feet) / u
        val x0 = (sx + camX * z * (k - 1)) / k; val y0 = eyeY - (sy + eyeY) / k; val q = go.coerceIn(0f, 1.15f)
        spot[0] = z * mixed(x0, hitX, q); spot[1] = mixed(y0, hitY, q); spot[2] = mixed(z0, hitZ, q)
    }

    // ---- One picture

    private val panda = Effect("panda"); private val limbs = FloatArray(12); private val bones = FloatArray(12); private val ways = FloatArray(12); private val grips = FloatArray(6); private val tips = FloatArray(6); private val hue = IntArray(2)

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; plan(dt); val quiet = sinceSoon > 2.5f
        u = min(w * 0.172f, h * 0.240f); feet = cy + u * 1.42f; hue[0] = tone(0f); hue[1] = tone(1f); camX = 0.42f * sin(clock * 0.24f) + 0.10f * bend
        swing(dt, quiet); for (b in ArrayList(blocks)) if (b.due <= 0f) { blocks.remove(b); cut(b) }
        fly(dt)
        run { val k = if (dt > 0.02f) 2 else 1; repeat(k) { bendV += (-bend * 150 - bendV * 13) * dt / k; bend += bendV * dt / k } }; if (m.drop > 0.95f && fell < 0.5f) jumpV = 3.6f; fell = m.drop; if (jump <= 0f && jumpV <= 0f && m.drop > 0.25f && bounce > 0.95f) jumpV = 2.4f; jumpV -= dt * 11f; jump = max(0f, jump + jumpV * dt); if (jump == 0f) jumpV = min(0f, jumpV).coerceAtLeast(0f); joy = max(0f, joy - dt); bounce = max(0f, bounce - dt * 3.2f); boom = max(0f, boom - dt * 1.6f)
        var side = 0f; var soonest = 0.9f; for (b in blocks) if (b.due < soonest) { soonest = b.due; side = if (b.side == 0) -1f else 1f }
        look += (side - look) * min(1f, dt * 9f); val blink = if (quiet || fract(clock / 3.7f) > 0.965f) 1f else 0f; shut += (blink - shut) * min(1f, dt * 14f)
        val lean = bend * 0.10f + 0.020f * sin(clock * 1.7f); leanC = cos(lean); leanS = sin(lean); var near1 = 9f; for (b in blocks) if (!b.struck) near1 = min(near1, b.due); crouch += (smooth(1 - near1 / 0.28f) - crouch) * min(1f, dt * 20f); dip = 0.055f * crouch + 0.045f * bounce * bounce - 0.035f * bounce * (1 - bounce) * 4 + 0.012f * sin(clock * 2.4f) - jump; for (i in 0..1) place(i)

        sky(); grove(); floor(); crowd(); lanes()
        // Whatever flies behind the panda, then the panda, then the rest
        flying(true)
        if (!model(lean)) bear(u, feet, hue, quiet) else { wear(); hilts() }
        for (i in 0..1) blade(i)
        for (b in blocks.sortedBy { it.due }) block(b)
        for (x in halves) half(x)
        flying(false); flashes()
        light = false; pour()
    }

    private fun model(lean: Float): Boolean {
        light = false; pour(); n = 0
        val x = panda
        for (i in 0..1) {
            grip[i].copyInto(grips, i * 3); tip[i].copyInto(tips, i * 3)
            // Each arm is two straight pieces: where it starts, where it goes, and the same divided by its length squared
            for (k in 0..1) { val a = if (k == 0) shoulder[i] else elbow[i]; val b = if (k == 0) elbow[i] else hand[i]; val o = i * 6 + k * 3; var d = 1e-5f; for (c in 0..2) { limbs[o + c] = a[c]; bones[o + c] = b[c] - a[c]; d += bones[o + c] * bones[o + c] }; for (c in 0..2) ways[o + c] = bones[o + c] / d }
        }
        val happy = smooth(joy * 5f) * 0.9f; val tilt = lean * 0.6f + bend * 0.08f; val yaw = 0.16f * look + 0.05f * sin(clock * 0.9f); val shutNow = shut
        x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("camx", camX)
        x.put("view", u / w, feet / h, 0.62f + 0.35f * m.kick + 1.25f * arms[0].hit * arms[0].hit, 0.62f + 0.35f * m.kick + 1.25f * arms[1].hit * arms[1].hit)
        x.put("limb", *limbs); x.put("bone", *bones); x.put("along1", *ways); x.put("grip", *grips); x.put("tip", *tips)
        // Turns a place in space into one on the upright body and on the head. Columns first, as the graphics chip wants them.
        val by = -(0.25f - dip); x.put("bodyturn", leanC, leanS, 0f, -leanS, leanC, 0f, 0f, 0f, 1f); x.put("bodyat", -leanS * by, leanC * by + 0.25f, 0f)
        val ct = cos(lean + tilt); val st = sin(lean + tilt); val ca = cos(yaw); val sa = sin(yaw); val c0 = cos(tilt); val s0 = sin(tilt)
        val hx = -leanS * by - 0.05f * bend; val hy = leanC * by + 0.25f - 1.90f + 0.04f * m.kick; val hz = -0.04f; val ox = c0 * hx - s0 * hy; val oy = s0 * hx + c0 * hy
        x.put("headturn", ca * ct, st, sa * ct, -ca * st, ct, -sa * st, -sa, 0f, ca); x.put("headat", ca * ox - sa * hz, oy, sa * ox + ca * hz)
        x.put("look", look, happy, 0f, 0.330f - 0.10f * shutNow); x.put("feet1", jump + (if (bend < 0) abs(bend) * 0.16f else 0f), jump + (if (bend > 0) abs(bend) * 0.16f else 0f))
        val m1 = floatArrayOf(ca * ct, st, sa * ct, -ca * st, ct, -sa * st, -sa, 0f, ca); m1.copyInto(headM); headA[0] = ca * ox - sa * hz; headA[1] = oy; headA[2] = sa * ox + ca * hz
        return give(x)
    }

    private val headM = FloatArray(9); private val headA = FloatArray(3)
    /** From the head's own place in space to a place on the screen. */
    private fun onHead(a: Float, b: Float, c: Float): FloatArray { val x = a - headA[0]; val y = b - headA[1]; val z = c - headA[2]; return see(headM[0] * x + headM[1] * y + headM[2] * z, headM[3] * x + headM[4] * y + headM[5] * z, headM[6] * x + headM[7] * y + headM[8] * z) }
    private val spot1 = FloatArray(3)
    private fun onBody(a: Float, b: Float, c: Float): FloatArray { body(spot1, a, b, c); return pt(spot1) }
    private fun curve(per: Int, onhead: Boolean, k: FloatArray, tint: (Float) -> Int) { val a = FloatArray(k.size / 4 * 3); for (i in 0 until k.size / 4) { val v = if (onhead) onHead(k[i * 4], k[i * 4 + 1], k[i * 4 + 2]) else onBody(k[i * 4], k[i * 4 + 1], k[i * 4 + 2]); a[i * 3] = v[0]; a[i * 3 + 1] = v[1]; a[i * 3 + 2] = k[i * 4 + 3] * u * v[2] }; form(a, per, 1f, tint) }

    /** What the panda wears: a belt with a gold clasp, a silk scarf, and headphones whose lights are an equaliser. */
    private fun wear() {
        pour(); dusk = 0xFF0C0A18.toInt(); sunX = -0.45f; sunY = -0.8f; rimLight = blend(tone(0.5f), -1, 0.35f); val silk = blend(0xFFD8263A.toInt(), hue[1], 0.18f); val gold = 0xFFF0B850.toInt(); val dark = 0xFF2A2C40.toInt(); val sway = bend * 0.10f
        // Belt: three cords twisted together, and a clasp with a note on it
        for (j in 0..2) { val y = 0.655f - 0.045f * j; curve(7, false, floatArrayOf(-0.615f, y + 0.135f, 0.06f, 0.012f, -0.51f, y + 0.055f, 0.34f, 0.024f, -0.33f, y + 0.012f, 0.50f, 0.028f, 0f, y - 0.015f, 0.575f, 0.029f, 0.33f, y + 0.012f, 0.50f, 0.028f, 0.51f, y + 0.055f, 0.34f, 0.024f, 0.615f, y + 0.135f, 0.06f, 0.012f)) { t -> lit(silk, 0.80f + 0.22f * sin(t * 60f + j * 2f)) } }
        for (z in 0..1) { val a = sin(clock * 2.3f + z) * 0.03f + sway; curve(8, false, floatArrayOf(0.03f, 0.58f, 0.60f, 0.030f, 0.06f + 0.05f * z + a * 0.5f, 0.42f, 0.64f, 0.042f, 0.05f + 0.10f * z + a, 0.27f, 0.68f, 0.046f, 0.09f + 0.13f * z + a * 1.8f, 0.13f + 0.05f * m.kick, 0.71f, 0.044f)) { t -> if (t > 0.88f || t in 0.76f..0.80f) gold else lit(silk, 0.95f - 0.1f * z) } }
        val c1 = onBody(0f, 0.605f, 0.62f); val x0 = c1[0]; val y0 = c1[1]; val r = u * 0.088f * c1[2] * (1 + 0.06f * m.kick); oval(x0, y0, r, r, 0f, lit(gold, 1.15f), lit(gold, 0.45f)); oval(x0, y0, r * 0.74f, r * 0.74f, 0f, 0xFF7A1424.toInt(), 0xFF3A0A16.toInt()); oval(x0 - r * 0.20f, y0 + r * 0.26f, r * 0.21f, r * 0.15f, -0.3f, gold, lit(gold, 0.8f)); bar(x0 - r * 0.02f, y0 + r * 0.24f, x0 - r * 0.02f, y0 - r * 0.46f, r * 0.10f, gold); bar(x0 - r * 0.02f, y0 - r * 0.44f, x0 + r * 0.30f, y0 - r * 0.20f, r * 0.13f, gold)
        for (k in 0 until 16) { val a = k * TAU / 16; oval(x0 + cos(a) * r * 0.87f, y0 + sin(a) * r * 0.87f, r * 0.055f, r * 0.055f, 0f, 0xFFFFF0C0.toInt(), lit(gold, 0.7f)) }
        // Scarf: folds round the neck, a knot, and two ends that fly up on the beat
        for (z in 0..1) { val s1 = if (z == 0) -1 else 1; val up = 0.10f * bounce + 0.06f * m.kick; val a = 0.03f * sin(clock * 2.1f + z * 2) + sway * 1.4f; curve(9, false, floatArrayOf(0.10f, 1.40f, 0.52f, 0.035f, 0.17f + 0.04f * s1 + a * 0.5f, 1.25f, 0.60f, 0.058f, 0.19f + 0.09f * s1 + a, 1.08f + up * 0.5f, 0.63f, 0.070f, 0.24f + 0.13f * s1 + a * 1.8f, 0.92f + up, 0.66f, 0.060f)) { t -> if (t > 0.90f || t in 0.80f..0.84f) gold else lit(silk, 1.0f + 0.10f * s1 + 0.16f * sin(t * 24f)) } }
        for (j in 0..3) { val y = 1.500f - 0.047f * j; val d = 0.012f * j; curve(7, false, floatArrayOf(-0.43f, y + 0.135f, -0.08f, 0.010f, -0.375f, y + 0.060f, 0.13f + d, 0.028f, -0.25f, y - 0.005f, 0.33f + d, 0.034f, 0f, y - 0.050f, 0.455f + d, 0.037f, 0.25f, y - 0.005f, 0.33f + d, 0.034f, 0.375f, y + 0.060f, 0.13f + d, 0.028f, 0.43f, y + 0.135f, -0.08f, 0.010f)) { t -> lit(silk, 0.86f + 0.10f * j + 0.12f * sin(t * 34f + j * 1.7f)) } }
        for (k in 0 until 13) { val t = k / 12f * 2 - 1; val v = onBody(t * 0.33f, 1.385f + 0.075f * t * t, 0.52f - 0.17f * t * t); val z = u * 0.018f * v[2]; val l = m.level(abs(t)); oval(v[0], v[1], z, z, 0f, lit(gold, 0.95f + 0.6f * l), lit(gold, 0.5f)) }
        val kn = onBody(0.10f, 1.41f, 0.56f); oval(kn[0], kn[1], u * 0.060f * kn[2], u * 0.050f * kn[2], 0.4f, lit(silk, 1.15f), lit(silk, 0.55f)); hair(kn[0] - u * 0.04f, kn[1] - u * 0.012f, kn[0] + u * 0.04f, kn[1] + u * 0.014f, u * 0.008f, lit(silk, 0.45f), 0.7f)
        // Headphones: a padded band over the head, and a cup on each side
        val arc1 = FloatArray(9 * 4); for (k in 0..8) { val a = (k / 8f * 2 - 1) * 1.36f; arc1[k * 4] = sin(a) * 0.500f; arc1[k * 4 + 1] = cos(a) * 0.395f + 0.012f; arc1[k * 4 + 2] = 0.06f; arc1[k * 4 + 3] = 0.036f }
        curve(6, true, arc1) { t -> if (abs(t - 0.5f) < 0.17f) lit(0xFF44485E.toInt(), 0.95f + 0.25f * sin(t * 170f)) else lit(0xFFB8BED4.toInt(), 0.95f) }; for (k in 0..8) arc1[k * 4 + 3] = 0.009f; curve(6, true, arc1) { t -> blend(hue[0], hue[1], t) }
        for (i in 0..1) { val s1 = if (i == 0) -1 else 1; val ink = hue[i]
            curve(6, true, floatArrayOf(s1 * 0.440f, 0.130f, 0.09f, 0.052f, s1 * 0.452f, 0.075f, 0.10f, 0.074f, s1 * 0.458f, -0.02f, 0.10f, 0.082f, s1 * 0.452f, -0.115f, 0.10f, 0.074f, s1 * 0.440f, -0.170f, 0.09f, 0.052f)) { dark }
            curve(6, true, floatArrayOf(s1 * 0.505f, 0.100f, 0.11f, 0.030f, s1 * 0.522f, 0.050f, 0.12f, 0.046f, s1 * 0.528f, -0.02f, 0.12f, 0.050f, s1 * 0.522f, -0.090f, 0.12f, 0.046f, s1 * 0.505f, -0.140f, 0.11f, 0.030f)) { lit(0xFFD4D9EC.toInt(), 0.95f) }
            pour(); light = true; for (k in 0 until 7) { val q1 = k / 6f; val l = m.level(if (i == 0) q1 * 0.5f else 0.5f + q1 * 0.5f); val v = onHead(s1 * 0.532f, -0.125f + 0.21f * q1, 0.175f); val x1 = v[0]; val y1 = v[1]; val z = u * v[2]; hair(x1 - z * 0.034f, y1, x1 + z * (-0.034f + 0.068f * (0.25f + 0.75f * l)), y1, z * 0.018f, ink, 0.55f + 0.45f * l); glow(x1, y1, z * (0.05f + 0.06f * l), ink, 0.20f + 0.65f * l) }
            val v = onHead(s1 * 0.50f, -0.02f, 0.1f); glow(v[0], v[1], u * (0.26f + 0.14f * m.kick), ink, 0.16f + 0.34f * m.kick); light = false }
        // Whiskers, and fine hairs on the ears
        for (s1 in intArrayOf(-1, 1)) for (k in 0..3) { val a = onHead(s1 * 0.10f, -0.115f - 0.018f * k, 0.46f); val ax = a[0]; val ay = a[1]; val b = onHead(s1 * (0.30f - 0.012f * k), -0.075f - 0.045f * k + 0.006f * sin(clock * 3 + k), 0.44f); hair(ax, ay, b[0], b[1], 1.1f, 0xFFF0EEF8.toInt(), 0.34f) }
        rimLight = 0; pour()
    }

    /** The metal grips, from the hands to where the light begins. */
    private fun hilts() {
        for (i in 0..1) { val a = hand[i]; val b = grip[i]; see(mixed(a[0], b[0], 0.55f), mixed(a[1], b[1], 0.55f), mixed(a[2], b[2], 0.55f)); val ax = at[0]; val ay = at[1]; pt(b); val bx = at[0]; val by = at[1]; val k = u * at[2]
            bar(ax, ay, bx, by, k * 0.125f, 0xFF5B5F7C.toInt()); bar(ax, ay, bx, by, k * 0.055f, 0xFFD6DAEE.toInt()); oval(bx, by, k * 0.088f, k * 0.088f, 0f, 0xFFC4C9E2.toInt(), blend(0xFF4A4D68.toInt(), hue[i], 0.35f)) }
        pour()
    }

    // ---- The panda's arms, and what it cuts

    private fun swing(dt: Float, quiet: Boolean) {
        // Every arm strikes a moment before its block is due, so the blade meets it exactly on the beat
        for (b in blocks) if (!b.struck && b.due < early) { b.struck = true; val r = arms[b.side]; r.from = r.a; r.to = if (r.to > 0.5f) 0f else 1f; r.strike = 0f; r.way = rnd.nextInt(3) }
        for (i in 0..1) {
            val r = arms[i]; r.strike += dt; r.hit = max(0f, r.hit - dt * 3.5f); for (k in 0..8) r.since[k] += dt
            System.arraycopy(r.past, 0, r.past, 1, 8); System.arraycopy(r.since, 0, r.since, 1, 8); r.past[0] = r.w; r.since[0] = 0f
            val q = r.strike / 0.15f; var next = 9f; for (b in blocks) if (b.side == i && !b.struck) next = min(next, b.due)
            val back = smooth(1 - (next - early) / 0.30f) * 0.12f * (if (r.to > 0.5f) 1 else -1); val rest = if (quiet) 0.08f * sin(clock * 1.3f + i * 2) else 0f
            r.a = if (q < 1) mixed(r.from, r.to, smooth(q)) else { val z = r.strike - 0.15f; r.to + (if (r.to > r.from) 1 else -1) * 0.13f * exp(-z * 9f) * sin(z * 26f) + (if (next < 8f) back else rest) }
            // The wrist is on a spring, so the blade trails at the start of a blow and whips through at its end; the shoulder gives way
            repeat(3) { r.wV += ((r.a - r.w) * 2600 - r.wV * 72) * dt / 3; r.w = (r.w + r.wV * dt / 3).coerceIn(-0.35f, 1.35f); r.pushV += (((if (q < 1.3f) 1f else 0f) - r.push) * 260 - r.pushV * 20) * dt / 3; r.push += r.pushV * dt / 3 }
            // Embers fall from a blade while it is quick
            if (q < 1.2f && motes.size < 330) repeat(2) { val c = hue[i]; val on = 0.4f + 0.6f * rnd.nextFloat(); motes += Mote(2, mixed(grip[i][0], tip[i][0], on), mixed(grip[i][1], tip[i][1], on), mixed(grip[i][2], tip[i][2], on), (rnd.nextFloat() - 0.5f) * 0.8f, 0.4f * rnd.nextFloat(), (rnd.nextFloat() - 0.5f) * 0.6f, c, 0.016f + 0.012f * rnd.nextFloat(), 0.7f + 0.6f * rnd.nextFloat()) }
        }
    }

    private fun cut(b: Block) {
        val z = if (b.side == 0) -1 else 1; val down = arms[b.side].to > 0.5f; val c = hue[b.side]; val x = z * hitX; arms[b.side].hit = 1f; bendV += z * (if (b.both) 6f else 15f); joy = 0.42f; bounce = 1f; if (b.both) boom = 1f
        val push = if (down) -1.0f else 1.0f; val turn = FloatArray(9); turned(turn, 0.30f, b.spin * 0.6f - z * 0.5f, -z * 0.25f)
        val pair = if ((z > 0) == down) splitA else splitB
        for (k in 0..1) { val way = if (k == 0) 1f else -1f; halves += Half(pair[k], x, hitY, hitZ, z * (0.7f + 0.9f * rnd.nextFloat()), way * 1.35f + push * 0.7f, 0.5f + 0.9f * rnd.nextFloat(), b.side, turn, way * (2.5f + 3f * rnd.nextFloat()), (rnd.nextFloat() - 0.5f) * 5f, way * z * (1.5f + 2.5f * rnd.nextFloat())) }
        rings += Ring(x, hitY, hitZ, c, if (b.both) 1.5f else 1f); val power = 0.75f + 0.5f * m.bass
        repeat((30 * power).toInt()) {
            // Most sparks follow the blade, some go anywhere
            val a = rnd.nextFloat() * TAU; val v = (1.2f + 4.4f * rnd.nextFloat() * rnd.nextFloat()) * power; val t = rnd.nextFloat() * 2 - 1; val o = sqrt(1 - t * t); val with = if (it % 3 == 0) 0f else 2.4f * rnd.nextFloat()
            motes += Mote(0, x, hitY + t * 0.15f, hitZ, cos(a) * o * v + z * with * 0.5f, t * v + push * with + 0.8f, sin(a) * o * v * 0.8f, if (it % 4 == 0) blend(c, -1, 0.7f) else c, 0.010f + 0.012f * rnd.nextFloat(), 0.45f + 0.6f * rnd.nextFloat())
        }
        repeat((24 * power).toInt()) { val a = rnd.nextFloat() * TAU; val v = 0.6f + 2.2f * rnd.nextFloat(); motes += Mote(1, x + cos(a) * 0.12f, hitY + sin(a) * 0.08f, hitZ, cos(a) * v + z * 0.6f, sin(a) * v * 0.8f + push * 0.6f + 1.3f, 1.4f * (rnd.nextFloat() - 0.2f), blend(kind(b.side)[if (it % 3 == 0) 3 else 2], kind(b.side)[5], 0.35f), 0.018f + 0.034f * rnd.nextFloat() * rnd.nextFloat(), 0.8f + 0.6f * rnd.nextFloat()) }
        repeat(9) { motes += Mote(2, x + (rnd.nextFloat() - 0.5f) * 0.5f, hitY + (rnd.nextFloat() - 0.5f) * 0.5f, hitZ, (rnd.nextFloat() - 0.5f) * 1.1f, 0.3f + 0.9f * rnd.nextFloat(), (rnd.nextFloat() - 0.5f), c, 0.018f + 0.016f * rnd.nextFloat(), 1.0f + 1.0f * rnd.nextFloat()) }
        // Two fountains of sparks behind the panda whenever both blades cut at once
        if (b.both) repeat(26) { val v = 3.6f + 2.4f * rnd.nextFloat(); motes += Mote(0, z * 1.55f + (rnd.nextFloat() - 0.5f) * 0.24f, 0.9f * rnd.nextFloat() * rnd.nextFloat(), -1.7f, (rnd.nextFloat() - 0.5f) * 1.1f, v, (rnd.nextFloat() - 0.5f) * 0.8f, if (it % 3 == 0) blend(c, -1, 0.6f) else c, 0.012f + 0.010f * rnd.nextFloat(), 0.9f + 0.6f * rnd.nextFloat()) }
        while (motes.size > 380) motes.removeAt(0)
    }

    private fun fly(dt: Float) {
        for (x in motes) {
            x.age += dt; x.x += x.vx * dt; x.y += x.vy * dt; x.z += x.vz * dt
            if (x.kind == 2) { x.vx += sin(clock * 3f + x.turn) * dt * 1.2f; x.vy += (0.25f - x.vy) * min(1f, dt * 1.5f); x.vx *= 1 - min(0.5f, dt * 1.2f) } else x.vy -= dt * 6.2f
            // Drops of juice stay where they land, sparks bounce
            if (x.kind == 1 && x.y < 0.01f && x.vy < 0) { x.y = 0.005f; x.vy = 0f; x.vx = 0f; x.vz = 0f; x.down = true } else if (x.down) { x.y = 0.005f; x.vy = 0f }
            else if (x.y < 0.01f && x.vy < 0) { x.y = 0.01f; x.vy *= -0.42f; x.vx *= 0.7f; x.vz *= 0.7f }
        }
        motes.removeAll { it.age > it.life || it.z > 5.8f }
        for (x in halves) { x.age += dt; x.x += x.vx * dt; x.y += x.vy * dt; x.z += x.vz * dt; x.vy -= dt * 5.6f; if (x.y < 0.16f && x.vy < 0) { x.y = 0.16f; x.vy *= -0.38f; x.vx *= 0.7f } }
        halves.removeAll { it.age > 1.05f }; for (x in rings) x.age += dt; rings.removeAll { it.age > 0.5f }
    }

    // ---- Peaches

    /** A round body made of [rows] rings of [segs] points round an axis, with the way each point faces and where it sits on the fruit. A half also has its cut side. */
    private class Fruit(val rows: Int, val segs: Int, val v: FloatArray, val f: FloatArray, val red: FloatArray, val dark: FloatArray, val ax: Float, val ay: Float, val az: Float, val cut: Boolean, val stone: Boolean)
    private val whole0 = 0.315f

    /** How far the skin is from the middle, towards (x, y, z): a hollow at the stem, a small tip below, and a furrow down the front. */
    private fun skin(x: Float, y: Float, z: Float): Float { val up = kotlin.math.acos(y.coerceIn(-1f, 1f)); val down = PI.toFloat() - up; val round = kotlin.math.atan2(x, z); return whole0 * (1f - 0.26f * exp(-up * up / 0.13f) + 0.17f * exp(-down * down / 0.05f) - 0.13f * exp(-round * round / 0.05f) * sin(up) + 0.03f * sin(up)) }

    private fun fruit(ax: Float, ay: Float, az: Float, half: Boolean, stone: Boolean): Fruit {
        val d = sqrt(ax * ax + ay * ay + az * az); val nx = ax / d; val ny = ay / d; val nz = az / d; val h = hypot(nx, ny).coerceAtLeast(1e-3f); val px = ny / h; val py = -nx / h; val qx = -nz * py; val qy = nz * px; val qz = nx * py - ny * px
        val rows = if (half) 7 else 12; val segs = 20; val v = FloatArray((rows + 1) * segs * 3); val f = FloatArray(v.size); val red = FloatArray((rows + 1) * segs); val dark = FloatArray(red.size)
        fun at(a: Float, b: Float, o: FloatArray, i: Int) { val s = sin(a); val c = cos(a); val u = s * cos(b); val w = s * sin(b); val x = nx * c + px * u + qx * w; val y = ny * c + py * u + qy * w; val z = nz * c + qz * w; val r = skin(x, y, z); o[i] = x * r; o[i + 1] = y * r; o[i + 2] = z * r }
        val t = FloatArray(12)
        for (i in 0..rows) for (j in 0 until segs) {
            val a = i * PI.toFloat() * (if (half) 0.5f else 1f) / rows; val b = j * TAU / segs; val k = (i * segs + j) * 3; at(a, b, v, k); val e = 0.04f; val a1 = a.coerceIn(0.05f, PI.toFloat() - 0.05f)
            at(a1 + e, b, t, 0); at(a1 - e, b, t, 3); at(a1, b + e, t, 6); at(a1, b - e, t, 9); val ux = t[0] - t[3]; val uy = t[1] - t[4]; val uz = t[2] - t[5]; val wx = t[6] - t[9]; val wy = t[7] - t[10]; val wz = t[8] - t[11]
            var fx = uy * wz - uz * wy; var fy = uz * wx - ux * wz; var fz = ux * wy - uy * wx; val l = sqrt(fx * fx + fy * fy + fz * fz) + 1e-9f; val s = if (fx * v[k] + fy * v[k + 1] + fz * v[k + 2] < 0) -1 else 1; fx *= s / l; fy *= s / l; fz *= s / l; f[k] = fx; f[k + 1] = fy; f[k + 2] = fz
            // The blush sits on one cheek, with a ragged edge; the furrow and the hollow are darker
            val x = v[k] / whole0; val y = v[k + 1] / whole0; val z = v[k + 2] / whole0; red[i * segs + j] = smooth(0.52f + 0.55f * (x * 0.62f + y * 0.10f + z * 0.55f) + 0.10f * sin(x * 9f + y * 5f) + 0.08f * sin(y * 11f - z * 6f)); val g = kotlin.math.atan2(x, z); dark[i * segs + j] = max(0.55f * exp(-g * g / 0.02f) * hypot(x, z).coerceAtMost(1f), if (y > 0) 0.65f * exp(-(x * x + z * z) / 0.05f) else 0f)
        }
        return Fruit(rows, segs, v, f, red, dark, nx, ny, nz, half, stone)
    }
    private val whole = fruit(0f, 1f, 0f, false, false)
    private val splitA = arrayOf(fruit(0.40f, 0.90f, 0.10f, true, true), fruit(-0.40f, -0.90f, -0.10f, true, false)); private val splitB = arrayOf(fruit(-0.40f, 0.90f, 0.10f, true, true), fruit(0.40f, -0.90f, -0.10f, true, false))

    // Left are the ripe ones, right the green ones: cheek, blush, flesh, the flesh near the stone, the stone, and the light they give off
    private val ripe = intArrayOf(0xFFFFB24E.toInt(), 0xFFEE3F4E.toInt(), 0xFFFFD27A.toInt(), 0xFFD8323F.toInt(), 0xFF7A3B22.toInt(), 0xFFFF7A5E.toInt())
    private val green = intArrayOf(0xFFC9E26A.toInt(), 0xFF5FAE3C.toInt(), 0xFFEDF5B4.toInt(), 0xFFB7CF62.toInt(), 0xFF8A6A3C.toInt(), 0xFF9BEA62.toInt())
    private fun kind(side: Int) = if (side == 0) ripe else green

    private fun turned(o: FloatArray, a: Float, b: Float, c: Float) {
        val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b); val cc = cos(c); val sc = sin(c)
        o[0] = cc * cb; o[1] = cc * sb * sa - sc * ca; o[2] = cc * sb * ca + sc * sa; o[3] = sc * cb; o[4] = sc * sb * sa + cc * ca; o[5] = sc * sb * ca - cc * sa; o[6] = -sb; o[7] = cb * sa; o[8] = cb * ca
    }
    private val one = FloatArray(9); private val two = FloatArray(9)
    private val scr = FloatArray(13 * 20 * 2); private val inks = IntArray(13 * 20); private val vis = FloatArray(13 * 20)

    /** Draws a peach or half of one, turned by [r]. [c] holds its colours and [heat] says how fresh its cut is. */
    private fun peach(b: Fruit, x: Float, y: Float, z: Float, r: FloatArray, size: Float, c: IntArray, blade: Int, on: Float, heat: Float) {
        val moon = blend(tone(0.5f), -1, 0.45f); val s = b.segs
        val vx = camX - x; val vy = eyeY - y; val vz = eyeZ - z; val far = sqrt(vx * vx + vy * vy + vz * vz); val ex = vx / far; val ey = vy / far; val ez = vz / far
        fun turnX(a: Float, d: Float, e: Float) = a * r[0] + d * r[1] + e * r[2]
        fun turnY(a: Float, d: Float, e: Float) = a * r[3] + d * r[4] + e * r[5]
        fun turnZ(a: Float, d: Float, e: Float) = a * r[6] + d * r[7] + e * r[8]
        fun put(a: Float, d: Float, e: Float): FloatArray = see(x + turnX(a, d, e) * size, y + turnY(a, d, e) * size, z + turnZ(a, d, e) * size)
        // The stem and its leaf go first when they are on the far side
        val back = turnX(0f, 1f, 0f) * ex + turnY(0f, 1f, 0f) * ey + turnZ(0f, 1f, 0f) * ez < 0.05f; val leafy = !b.cut || b.ay > 0; pour(); n = 0
        if (leafy && back) leaf(::put, c, on, size)
        val capX = turnX(-b.ax, -b.ay, -b.az); val capY = turnY(-b.ax, -b.ay, -b.az); val capZ = turnZ(-b.ax, -b.ay, -b.az)
        for (i in 0 until (b.rows + 1) * s) {
            val k = i * 3; put(b.v[k], b.v[k + 1], b.v[k + 2]); scr[i * 2] = at[0]; scr[i * 2 + 1] = at[1]
            val fx = turnX(b.f[k], b.f[k + 1], b.f[k + 2]); val fy = turnY(b.f[k], b.f[k + 1], b.f[k + 2]); val fz = turnZ(b.f[k], b.f[k + 1], b.f[k + 2]); val face = fx * ex + fy * ey + fz * ez; vis[i] = face
            // A soft lamp high on the left, the moon on its fuzzy edge, and a wide gentle shine
            val day = max(0f, (fx * -0.40f + fy * 0.72f + fz * 0.56f + 0.35f) / 1.35f); val edge = 1 - max(0f, face); val fuzz = edge * edge * edge; val sh = max(0f, fx * (ex - 0.40f) * 0.55f + fy * (ey + 0.72f) * 0.55f + fz * (ez + 0.56f) * 0.55f); val shine = sh * sh * sh * sh * sh * sh
            val blush = if (blade == 1) 0.62f * smooth((b.red[i] - 0.80f) * 5f) else 0f; val skin = blend(blend(blend(c[0], c[1], b.red[i]), 0xFFF08A62.toInt(), blush), blend(c[1], DARK, 0.6f), b.dark[i] * 0.75f); var ink = blend(DARK, skin, 0.50f + 0.62f * day); ink = blend(ink, blend(skin, moon, 0.35f), 0.45f * fuzz); inks[i] = fade(blend(ink, -1, 0.30f * shine), on)
        }
        // Which way round the corners of a side go on the screen tells whether it faces us. Judging by its slope alone fails close to the eye.
        var most = 0f; var sign = 1f
        fun turn(a: Int, d: Int, f: Int) = (scr[d * 2] - scr[a * 2]) * (scr[f * 2 + 1] - scr[a * 2 + 1]) - (scr[d * 2 + 1] - scr[a * 2 + 1]) * (scr[f * 2] - scr[a * 2])
        for (i in 1 until b.rows) for (j in 0 until s) { val a = i * s + j; if (vis[a] > most) { val z = turn(a, i * s + (j + 1) % s, (i + 1) * s + (j + 1) % s); if (z != 0f) { most = vis[a]; sign = if (z > 0) 1f else -1f } } }
        // A thin soft edge first, so the fruit looks downy and its outline is never jagged
        see(x, y, z); val mx = at[0]; val my = at[1]
        for (pass in 0..1) for (i in 0 until b.rows) for (j in 0 until s) {
            val a = i * s + j; val d = i * s + (j + 1) % s; val e = a + s; val f = d + s; if (max(turn(a, d, f) * sign, turn(a, f, e) * sign) <= 0f) continue
            if (pass == 0) { val o = 1.014f
            fun ox(k: Int) = mx + (scr[k * 2] - mx) * o
            fun oy(k: Int) = my + (scr[k * 2 + 1] - my) * o
            val soft = fade(blend(DARK, c[1], 0.80f), 0.45f * on); if (vis[a] < 0.70f) { tri(ox(a), oy(a), ox(d), oy(d), ox(f), oy(f), soft); tri(ox(a), oy(a), ox(f), oy(f), ox(e), oy(e), soft) } }
            else { tri(scr[a * 2], scr[a * 2 + 1], scr[d * 2], scr[d * 2 + 1], scr[f * 2], scr[f * 2 + 1], inks[a], inks[d], inks[f]); tri(scr[a * 2], scr[a * 2 + 1], scr[f * 2], scr[f * 2 + 1], scr[e * 2], scr[e * 2 + 1], inks[a], inks[f], inks[e]) }
        }
        if (b.cut && capX * ex + capY * ey + capZ * ez > 0) {
            // The cut side: skin, pale flesh, red near the middle, and the stone or the hollow it left
            val o = b.rows * s * 3; val lit = 0.62f + 0.38f * max(0f, capX * -0.40f + capY * 0.72f + capZ * 0.56f)
            fun wet(k: Int, q: Float) = fade(blend(blend(DARK, k, lit), -1, 0.10f + 0.45f * heat * q), on)
            val steps = floatArrayOf(1.0f, 0.955f, 0.60f, 0.43f, 0.36f, 0.31f, 0f); val stone = b.stone; val col = intArrayOf(wet(blend(c[0], c[1], 0.6f), 0f), wet(c[2], 1f), wet(blend(c[2], c[0], 0.5f), 1f), wet(c[3], 0.4f), wet(blend(c[3], c[4], 0.5f), 0f), wet(if (stone) blend(c[4], -1, 0.10f) else blend(c[4], DARK, 0.45f), 0f), wet(if (stone) blend(c[4], -1, 0.34f) else blend(c[4], DARK, 0.72f), 0f))
            for (q in 0 until steps.size - 1) for (j in 0 until s) {
                val k = (j + 1) % s; val oval1 = if (q >= 2) 1 + 0.16f * cos(j * TAU / s * 2) else 1f; val oval2 = if (q >= 2) 1 + 0.16f * cos(k * TAU / s * 2) else 1f; val i0 = steps[q]; val i1 = steps[q + 1]; val grain = if (q == 4 && j % 2 == 0) blend(col[4], DARK, 0.35f) else col[q]; val lift = if (stone && q >= 5) 0.05f else 0f
                fun spot(jj: Int, f: Float, up: Float) { val a = o + jj * 3; put(b.v[a] * f - b.ax * up, b.v[a + 1] * f - b.ay * up, b.v[a + 2] * f - b.az * up) }
                spot(j, i0 * oval1, 0f); val ax = at[0]; val ay = at[1]; spot(k, i0 * oval2, 0f); val bx = at[0]; val by = at[1]; spot(k, i1 * oval2, lift); val cx1 = at[0]; val cy1 = at[1]; spot(j, i1 * oval1, lift); tri(ax, ay, bx, by, cx1, cy1, grain, grain, col[q + 1]); tri(ax, ay, cx1, cy1, at[0], at[1], grain, col[q + 1], col[q + 1])
            }
        }
        if (leafy && !back) leaf(::put, c, on, size)
        paint()
        if (heat > 0.05f && b.cut && capX * ex + capY * ey + capZ * ez > 0) { light = true; for (j in 0 until s) { val a = (b.rows * s + j) * 2; p(scr[a], scr[a + 1]) }; glowing(u * 0.022f, hue[blade], heat * on, true); n = 0; light = false }
    }

    private fun leaf(put: (Float, Float, Float) -> FloatArray, c: IntArray, on: Float, size: Float) {
        val top = whole0 * 0.72f; val a = put(0f, top, 0f); val ax = a[0]; val ay = a[1]; put(0.015f, top + 0.13f, 0.01f); val bx = at[0]; val by = at[1]; val d = hypot(bx - ax, by - ay) + 1e-3f; val r = 0.018f * u * size * at[2]; val ox = -(by - ay) / d * r; val oy = (bx - ax) / d * r; val wood = fade(0xFF7A5530.toInt(), on)
        tri(ax - ox, ay - oy, ax + ox, ay + oy, bx + ox, by + oy, wood); tri(ax - ox, ay - oy, bx + ox, by + oy, bx - ox, by - oy, wood)
        val wave = 0.03f * sin(clock * 5f); val dark = fade(0xFF1F6B35.toInt(), on); val pale = fade(0xFF7FD45A.toInt(), on); var lx = 0f; var ly = 0f; var rx = 0f; var ry = 0f; var mx = 0f; var my = 0f
        for (i in 0..6) {
            val t = i / 6f; val wide = 0.085f * sin(PI.toFloat() * t.coerceIn(0.04f, 0.985f)) * (1.15f - 0.4f * t); val x = 0.02f + 0.36f * t; val y = top + 0.09f + 0.10f * sin(t * 2.4f) - 0.05f * t + wave * t
            put(x, y, 0.02f); val m1 = at[0]; val m2 = at[1]; put(x, y + 0.03f, 0.02f + wide); val l1 = at[0]; val l2 = at[1]; put(x, y + 0.03f, 0.02f - wide); val r1 = at[0]; val r2 = at[1]
            if (i > 0) { tri(mx, my, m1, m2, l1, l2, dark, dark, pale); tri(mx, my, l1, l2, lx, ly, dark, pale, pale); tri(mx, my, m1, m2, r1, r2, pale, pale, dark); tri(mx, my, r1, r2, rx, ry, pale, dark, dark) }; lx = l1; ly = l2; rx = r1; ry = r2; mx = m1; my = m2
        }
    }

    private fun block(b: Block) {
        val go = 1 - b.due / flight; if (go < 0) return
        val on = smooth(min(go * 7f, b.age * 6f)); along(go, b.side); val x = spot[0]; val y = spot[1]; val z = spot[2]; val side = if (b.side == 0) -1 else 1; val rest = 1 - smooth(go)
        turned(one, 0.30f + rest * (4.2f + b.spin * 3), b.spin * 0.6f - side * 0.5f + rest * side * 3.4f, -side * 0.25f + rest * b.spin * 4)
        see(x, y, z); val sx = at[0]; val sy = at[1]; val k = at[2]
        light = true
        // The streak behind it, its glow, and its light on the floor
        along(go - 0.14f, b.side); if (go > 0.14f) { see(spot[0], spot[1], spot[2]); val tx = at[0]; val ty = at[1]; shaft(sx, sy, tx, ty, u * k * 0.20f, u * at[2] * 0.06f, kind(b.side)[5], 0.34f * on) }
        glow(sx, sy, u * k * 0.85f, kind(b.side)[5], 0.26f * on); pool(x, z, 0.85f, kind(b.side)[5], 0.26f * on); light = false
        peach(whole, x, y, z, one, 0.75f + 0.25f * on, kind(b.side), b.side, on, 0f)
    }

    private fun half(x: Half) {
        val on = 1 - smooth((x.age - 0.55f) / 0.5f); turned(one, x.rx * x.age, x.ry * x.age, x.rz * x.age); for (i in 0..2) for (j in 0..2) two[i * 3 + j] = one[i * 3] * x.turn[j] + one[i * 3 + 1] * x.turn[3 + j] + one[i * 3 + 2] * x.turn[6 + j]
        light = true; pool(x.x, x.z, 0.6f, kind(x.side)[5], 0.18f * on); light = false
        peach(x.body, x.x, x.y, x.z, two, 1f, kind(x.side), x.side, on, max(0f, 1 - x.age * 2.2f))
    }

    // ---- Lights and small things

    /** Light lying on the floor. */
    private fun pool(x: Float, z: Float, r: Float, c: Int, on: Float) {
        if (on < 0.004f) return; val none = c and 0xFFFFFF; val a = fade(c, on); val b = fade(c, on * 0.36f); see(x, 0f, z); val mx = at[0]; val my = at[1]; var px = 0f; var py = 0f; var ax = 0f; var ay = 0f
        for (i in 0..20) { val t = i * TAU / 20; see(x + cos(t) * r, 0f, z + sin(t) * r); val nx = at[0]; val ny = at[1]; see(x + cos(t) * r * 0.4f, 0f, z + sin(t) * r * 0.4f); val bx = at[0]; val by = at[1]; if (i > 0) { q(mx, my, mx, my, bx, by, ax, ay, a, b); q(ax, ay, bx, by, nx, ny, px, py, b, none) }; px = nx; py = ny; ax = bx; ay = by }
    }
    private fun flying(back: Boolean) {
        light = true
        for (x in motes) {
            if ((x.z < -0.2f) != back) continue
            val on = (1 - x.age / x.life).let { it * (2 - it) }; see(x.x, x.y, x.z); val sx = at[0]; val sy = at[1]; val k = at[2] * u
            when (x.kind) {
                0 -> { val tail = min(0.050f, x.age * 0.7f); see(x.x - x.vx * tail, x.y - x.vy * tail, x.z - x.vz * tail); streak(sx, sy, at[0], at[1], max(0.8f, x.size * k), x.c, on); if (x.y < 0.7f) { see(x.x, -x.y, x.z); glow(at[0], at[1], x.size * k * 4, x.c, 0.22f * on) } }
                1 -> {}
                else -> { val f = 0.6f + 0.4f * sin(x.age * 17f + x.turn); glow(sx, sy, x.size * k * 4.2f, x.c, 0.55f * on * f); glow(sx, sy, x.size * k * 1.3f, blend(x.c, -1, 0.7f), on * f) }
            }
        }
        light = false
        for (x in motes) if (x.kind == 1 && (x.z < -0.2f) == back) {
            val on = min(1f, (1 - x.age / x.life) * 2.5f); see(x.x, x.y, x.z); val sx = at[0]; val sy = at[1]; val k = at[2] * u * x.size; val shine = blend(x.c, -1, 0.75f)
            if (x.down) oval(sx, sy, k * 2.2f, k * 0.6f, 0f, fade(blend(x.c, -1, 0.3f), 0.7f * on), fade(x.c, 0.5f * on), 0f)
            else { val fast = min(1.9f, 1 + 0.16f * hypot(x.vx, x.vy)); oval(sx, sy, k * fast, k / fast.coerceAtMost(1.5f), kotlin.math.atan2(-x.vy, x.vx), fade(blend(x.c, -1, 0.25f), on), fade(x.c, on), 0f); if (k > 2.5f) oval(sx - k * 0.25f, sy - k * 0.3f, k * 0.28f, k * 0.22f, 0f, fade(shine, on), fade(shine, 0.7f * on), 0f) }
        }
        light = true
        // Fireflies wander all the time, and leaves come down slowly
        for (i in 0 until 20) { val z = -3.4f + 6.0f * fract(i * 0.618f); if ((z < -0.2f) != back) continue; val x = (fract(i * 0.377f) - 0.5f) * 6.4f + 0.4f * sin(clock * 0.5f + i * 2f); val y = 0.35f + 3.2f * fract(i * 0.733f) + 0.25f * sin(clock * 0.8f + i); val on = max(0f, sin(clock * 1.4f + i * 1.7f)) * (0.35f + 0.5f * m.level(fract(i * 0.29f))); see(x, y, z); glow(at[0], at[1], u * 0.10f * at[2], tone(fract(i * 0.21f)), on); glow(at[0], at[1], u * 0.022f * at[2], -1, on) }
        light = false
        for (i in 0 until 22) {
            val z = -2.6f + 5.4f * fract(i * 0.618f + 0.2f); if ((z < -0.2f) != back) continue; val q = fract(clock * (0.055f + 0.02f * fract(i * 0.37f)) + i * 0.29f); val y = 5.4f * (1 - q) - 0.2f; val x = (fract(i * 0.733f) - 0.5f) * 5.6f + 0.5f * sin(clock * 0.9f + i * 2.1f); val f = cos(clock * 1.9f + i); val on = smooth(q * 8) * smooth((y + 0.1f) * 3)
            see(x, y, z); val petal = i % 4 != 0; val c = if (petal) 0xFFFFA9C6.toInt() else 0xFF7FC75A.toInt(); val r = (if (petal) 0.075f else 0.115f) * u * at[2]; val a = 0.6f * sin(clock * 1.1f + i * 1.3f) + 0.5f; oval(at[0], at[1], r, max(r * 0.10f, r * (if (petal) 0.62f else 0.30f) * abs(f)), a, fade(blend(blend(DARK, c, 0.80f), -1, 0.25f * max(0f, f)), on), fade(blend(DARK, c, 0.55f), on), 0f)
        }
        pour()
    }

    /** What a cut throws out: a flash, a flat streak of light and a ring that grows. */
    private fun flashes() {
        light = true
        for (x in rings) {
            val q = x.age / 0.5f; val on = (1 - q) * (1 - q); see(x.x, x.y, x.z); val sx = at[0]; val sy = at[1]; val k = u * at[2]; val early1 = max(0f, 1 - x.age / 0.16f)
            glow(sx, sy, k * (0.9f + 1.1f * q) * x.big, x.c, 0.60f * on); glow(sx, sy, k * 0.42f, -1, early1 * early1)
            for (s in intArrayOf(-1, 1)) { val len = k * 1.35f * early1 * x.big; val r = k * 0.034f * early1; if (r > 0.3f) { q(sx, sy - r, sx, sy + r, sx + s * len, sy, sx + s * len, sy, fade(blend(x.c, -1, 0.7f), early1), x.c and 0xFFFFFF) } }; pour()
            // The ring lies across the blade's path
            for (i in 0 until 48) { val a = i * TAU / 48; val r = (0.25f + 1.25f * (1 - (1 - q) * (1 - q))) * x.big; val z = if (x.x < 0) -1 else 1; dot3(x.x + cos(a) * r * 0.42f + z * sin(a) * r * 0.20f, x.y + sin(a) * r, x.z + cos(a) * r * 0.85f) }; glowing(k * 0.020f * (1 - q) + 0.5f, blend(x.c, -1, 0.3f), on, true)
        }
        light = false
    }

    private fun blade(i: Int) {
        val z = if (i == 0) -1 else 1; val r = arms[i]; val c = hue[i]; light = true; pour(); n = 0
        fun end(o: Float) { val x = z * (hold[0] + hold[3] * o); val y = hold[1] + hold[4] * o - 0.25f; see(x * leanC + y * leanS, 0.25f - dip - x * leanS + y * leanC, hold[2] + hold[5] * o) }
        // The sheet of light it leaves behind while it is quick
        var a = r.w; var t = 0f
        for (k in 0..7) {
            val b = r.past[k]; val t1 = r.since[k] + m.dt; if (t1 > 0.11f) break
            if (abs(a - b) > 0.004f) for (j in 0 until 5) {
                fun strength(q: Float): Float { val o = max(0f, 1 - mixed(t, t1, q) / 0.11f); return o * o * (3 - 2 * o) }
                val o0 = strength(j / 5f); val o1 = strength((j + 1) / 5f); val none = c and 0xFFFFFF; val pale = blend(c, -1, 0.35f); pose(mixed(a, b, j / 5f), mixed(a, b, j / 5f), r.way); end(0.95f); val ax = at[0]; val ay = at[1]; end(1.25f); val bx = at[0]; val by = at[1]; end(1.52f); val dx = at[0]; val dy = at[1]
                pose(mixed(a, b, (j + 1) / 5f), mixed(a, b, (j + 1) / 5f), r.way); end(0.95f); val ex = at[0]; val ey = at[1]; end(1.25f); val fx = at[0]; val fy = at[1]; end(1.52f); val gx = at[0]; val gy = at[1]
                val m0 = fade(c, 0.30f * o0); val m1 = fade(c, 0.34f * o1); val e0 = fade(pale, 0.60f * o0); val e1 = fade(pale, 0.60f * o1)
                tri(ax, ay, ex, ey, fx, fy, none, none, m1); tri(ax, ay, fx, fy, bx, by, none, m1, m0); tri(bx, by, fx, fy, gx, gy, m0, m1, e1); tri(bx, by, gx, gy, dx, dy, m0, e1, e0)
            }
            a = b; t = t1
        }
        paint(); pt(grip[i]); val ax = at[0]; val ay = at[1]; val k0 = at[2]; pt(tip[i]); val bx = at[0]; val by = at[1]; val k1 = at[2]; val k = u * (k0 + k1) / 2; val hot = r.hit * r.hit
        fun q0(o: Float) { p(mixed(ax, bx, o), mixed(ay, by, o)) }
        // Its light on the floor
        pool((grip[i][0] + tip[i][0]) / 2, (grip[i][2] + tip[i][2]) / 2, 1.15f, c, (0.26f + 0.14f * m.kick + 0.4f * hot))
        for (o in 0..9) glow(mixed(ax, bx, o / 9f), mixed(ay, by, o / 9f), k * (0.26f + 0.05f * m.kick), c, 0.20f)
        for (o in 0..4) glow(mixed(ax, bx, 0.1f + o * 0.2f), mixed(ay, by, 0.1f + o * 0.2f), k * (0.52f + 0.14f * m.kick + 0.35f * hot), c, 0.13f + 0.14f * hot)
        q0(0f); q0(1f); glowing(k * 0.075f, c, 0.95f); light = false
        q0(0.01f); q0(0.5f); q0(0.99f); line(k * 0.062f, blend(c, -1, 0.72f), keep = true); line(k * 0.034f, -1); oval(mixed(ax, bx, 0.99f), mixed(ay, by, 0.99f), k * 0.031f, k * 0.031f, 0f, -1, blend(c, -1, 0.72f), 0f); pour()
        // A bead of light runs along it on every beat
        if (m.kick > 0.05f) { light = true; val o = 1 - m.kick; glow(mixed(ax, bx, o), mixed(ay, by, o), k * 0.20f, blend(c, -1, 0.5f), 0.8f * m.kick); light = false }
    }

    // ---- The place

    private fun sky() {
        val far = feet - u * 0.9f; q(0f, 0f, w, 0f, w, far, 0f, far, blend(DARK, tone(0.4f), 0.02f), blend(DARK, tone(0.5f), 0.17f + 0.07f * m.kick)); pour()
        for (i in 0 until 40) { val x = w * fract(i * 0.618f + 0.1f); val y = far * fract(i * 0.377f) * 0.9f; p(x, y); dots(u * (0.010f + 0.012f * fract(i * 0.71f)), fade(-1, 0.20f + 0.35f * abs(sin(clock * 0.7f + i * 2f)) * fract(i * 0.53f))) }
        // The moon: a ball lit from one side, with its seas, and rays of loudness round it
        see(0f, 2.55f, -9f); val mx = at[0]; val my = at[1]; val r = u * 1.42f * (1 + 0.02f * m.kick); light = true; glow(mx, my, r * 2.6f, tone(0.5f), 0.22f + 0.14f * m.kick); light = false
        val face = blend(tone(0.55f), -1, 0.62f); val rim = blend(DARK, tone(0.5f), 0.74f + 0.16f * m.kick); oval(mx, my, r, r, -0.5f, face, rim, 0.45f)
        for (i in 0 until 7) { val a = i * 2.4f + 0.6f; val d = r * (0.24f + 0.52f * fract(i * 0.618f)); val z = r * (0.10f + 0.13f * fract(i * 0.37f)); oval(mx + cos(a) * d, my + sin(a) * d * 0.95f, z, z * 0.86f, a, fade(rim, 0.36f), fade(rim, 0.10f), 0f) }; pour()
        light = true
        for (i in 0 until 72) { val a = -TAU / 4 + (i - 35.5f) * TAU / 72; val l = m.level(abs(fract(i / 36f) * 2 - 1)); val r0 = r * 1.08f; val r1 = r0 + u * (0.03f + 1.25f * l); bar(mx + cos(a) * r0, my + sin(a) * r0, mx + cos(a) * r1, my + sin(a) * r1, u * 0.030f, fade(tone(abs(i - 35.5f) / 36f), 0.30f + 0.6f * l)) }
        light = false; night(mx, my, r); light = true
        // Beams that sway above the grove
        for (i in 0 until 4) { val s = if (i % 2 == 0) -1 else 1; val c = tone(i / 3f); val l = m.level(0.1f + i * 0.25f); val a = s * (0.30f + 0.22f * (i / 2)) + 0.26f * sin(clock * (0.5f + 0.11f * i) + i * 1.9f); see(-s * (1.2f + 1.5f * (i / 2)), 0.2f, -4.4f); val x = at[0]; val y = at[1]; val len = u * 7f; val dx = sin(a) * len; val dy = -cos(a) * len; val r1 = u * 0.9f; val on = 0.10f + 0.30f * l * l + 0.12f * m.kick
            shaft(x, y, x + dx, y + dy, u * 0.10f, r1, c, on * 1.25f) }
        pour(); light = false
    }

    private class Burst(val x: Float, val y: Float, val c: Int, val seed: Float) { var age = 0f }
    private val bursts = ArrayList<Burst>(); private var burstBeat = -1

    /** Everything that lives in the sky and on the hills: clouds, cranes, lanterns, shooting stars, fireworks and a pagoda. */
    private fun night(mx: Float, my: Float, r: Float) {
        val sea = feet - u * 0.95f; val haze = blend(DARK, tone(0.5f), 0.20f + 0.06f * m.kick)
        // Hills far away, the nearer ones darker
        for (row in 0..1) { val base = sea + u * 0.10f; var px = 0f; var py = 0f; val ink = blend(haze, DARK, 0.25f + 0.35f * row); val k = 26; for (i in 0..k) { val x = w * i / k; val q = (x - cx) / u + camX * (0.10f + 0.10f * row) + row * 5.3f; val y = base - u * ((if (row == 0) 0.95f else 0.55f) + 0.34f * sin(q * 0.9f + row) + 0.16f * sin(q * 2.3f + 1f)); if (i > 0) q(px, py, x, y, x, base, px, base, ink, blend(ink, haze, 0.7f)); px = x; py = y } }
        // A pagoda on the hill, its windows lit by the music
        for (side in intArrayOf(-1, 1)) { val x = cx + side * u * (if (h > w) 1.95f else 3.5f) - camX * u * 0.16f; val ink = blend(DARK, haze, 0.30f); var y = sea - u * 0.30f; for (f in 0..4) { val wide = u * (0.36f - 0.055f * f); val tall = u * 0.20f; q(x - wide * 0.7f, y, x + wide * 0.7f, y, x + wide * 0.62f, y - tall, x - wide * 0.62f, y - tall, ink, ink); for (z in intArrayOf(-1, 1)) { q(x, y - tall * 1.55f, x, y - tall * 0.95f, x + z * wide * 1.12f, y - tall * 0.98f, x + z * wide * 1.12f, y - tall * 1.06f, ink, blend(ink, tone(0.5f), 0.25f)) }; val l = m.level(f / 5f + 0.05f); for (z in -1..1) { val a = x + z * wide * 0.36f; q(a - wide * 0.10f, y - tall * 0.2f, a + wide * 0.10f, y - tall * 0.2f, a + wide * 0.10f, y - tall * 0.72f, a - wide * 0.10f, y - tall * 0.72f, fade(0xFFFFC978.toInt(), 0.35f + 0.65f * l), fade(0xFFFFE2A8.toInt(), 0.35f + 0.65f * l)) }; y -= tall * 1.12f } ; bar(x, y, x, y - u * 0.16f, u * 0.02f, ink) }
        pour()
        // Clouds drift past the moon
        for (i in 0 until 6) { val z = 0.7f + 0.5f * fract(i * 0.618f); val span = w + u * 5f; val x = fract(clock * 0.010f * z + i * 0.377f) * span - u * 2.5f; val y = my + r * (-1.5f + 0.52f * i) * (if (h > w) 1.1f else 0.65f); if (y > sea - u * 0.4f) continue; val c = blend(blend(DARK, tone(0.5f), 0.42f), -1, 0.16f); for (j in 0..4) { val a = j - 2f; oval(x + a * u * 0.52f * z, y + abs(a) * u * 0.035f, u * (0.62f - 0.10f * abs(a)) * z, u * (0.13f - 0.018f * abs(a)) * z, 0f, fade(c, 0.20f), c and 0xFFFFFF, 0.3f) } }
        // Cranes cross the sky in a wedge
        val trip = fract(clock / 26f); for (i in 0 until 7) { val row = (i + 1) / 2; val z = if (i % 2 == 0) 1 else -1; val x = -u + (w + u * 3) * trip * 1.15f - row * u * 0.42f; val y = my - r * 0.45f + z * row * u * 0.17f - u * 0.5f * sin(trip * PI.toFloat()) + u * 0.05f * sin(clock * 1.3f + i); val a = sin(clock * 5.2f + i * 0.7f); val k = u * 0.24f; val c = blend(tone(0.5f), -1, 0.82f); val dim = blend(c, DARK, 0.35f)
            for (s in intArrayOf(-1, 1)) { val lift = -a * k * 0.62f; val ex = x - k * 0.10f - s * k * 0.05f; val inkW = if (s < 0) dim else c; q(x - k * 0.16f, y, x + k * 0.18f, y, ex + k * 0.16f, y + lift * 0.75f - k * 0.10f * s, ex - k * 0.16f, y + lift * 0.70f - k * 0.10f * s, inkW, inkW); q(ex - k * 0.16f, y + lift * 0.70f - k * 0.10f * s, ex + k * 0.16f, y + lift * 0.75f - k * 0.10f * s, ex - k * 0.22f, y + lift * 1.35f - k * 0.14f * s, ex - k * 0.22f, y + lift * 1.35f - k * 0.14f * s, inkW, blend(inkW, DARK, 0.5f)) }
            oval(x, y, k * 0.30f, k * 0.075f, 0f, c, c, 0f); bar(x + k * 0.25f, y, x + k * 0.62f, y - k * 0.05f, k * 0.06f, c); bar(x - k * 0.25f, y, x - k * 0.62f, y + k * 0.05f, k * 0.035f, dim) }
        pour(); light = true
        // Now and then a shooting star
        for (i in 0..1) { val q = fract(clock / (7.3f + 4.1f * i) + i * 0.4f) * 9f; if (q < 1f) { val n1 = kotlin.math.floor(clock / (7.3f + 4.1f * i) + i * 0.4f); val x0 = w * (0.15f + 0.6f * fract(n1 * 0.618f + i * 0.3f)); val y0 = max(h * 0.03f, my - r * (2.3f - 1.2f * fract(n1 * 0.377f))); val d = u * 2.6f; val x = x0 + d * q; val y = y0 + d * 0.42f * q; streak(x, y, x - u * 0.9f, y - u * 0.38f, u * 0.022f, blend(tone(0.8f), -1, 0.5f), sin(q * PI.toFloat())) } }
        // Fireworks open above the grove on every eighth beat, and when both blades cut at once
        if (m.beats != burstBeat) { if (burstBeat >= 0 && (m.beats % 8 == 0 || boom > 0.95f) && bursts.size < 5) repeat(if (boom > 0.95f) 2 else 1) { bursts += Burst(w * (0.12f + 0.76f * rnd.nextFloat()), max(h * 0.07f, my - r * (0.7f + 1.6f * rnd.nextFloat())), tone(rnd.nextFloat()), rnd.nextFloat()) }; burstBeat = m.beats }
        for (b in bursts) { b.age += min(0.05f, m.dt); val q = b.age / 1.9f; val out = (1 - exp(-b.age * 3.2f)); val on = (1 - q) * (1 - q * 0.5f); val big = u * (0.95f + 0.5f * b.seed); glow(b.x, b.y, big * 1.3f * out, b.c, 0.34f * max(0f, 1 - b.age * 1.7f))
            for (i in 0 until 44) { val ring = if (i % 2 == 0) 1f else 0.62f; val a = i * TAU / 44 + b.seed * 6f; val v = big * ring * (0.88f + 0.20f * fract(i * 0.618f)); val x = b.x + cos(a) * v * out; val y = b.y + sin(a) * v * out + u * 0.22f * b.age * b.age; val o0 = 1 - exp(-max(0f, b.age - 0.16f) * 3.2f); val g = max(0f, b.age - 0.16f); val twinkle = if (q > 0.45f) 0.45f + 0.55f * abs(sin(b.age * 23f + i * 2f)) else 1f; streak(x, y, b.x + cos(a) * v * o0, b.y + sin(a) * v * o0 + u * 0.22f * g * g, u * 0.018f, if (ring < 1f) blend(b.c, -1, 0.55f) else b.c, on.coerceIn(0f, 1f) * twinkle) } }
        bursts.removeAll { it.age > 1.85f }; light = false
        // Paper lanterns rise, glowing a little brighter with their own note
        for (i in 0 until 14) {
            val z = 0.45f + 0.75f * fract(i * 0.618f + 0.2f); val q = fract(clock * 0.013f * (0.7f + z * 0.6f) + i * 0.271f); val x = w * fract(i * 0.377f + 0.07f) + u * 0.22f * sin(clock * 0.35f + i * 2f) - camX * u * 0.3f * z; val y = sea - (sea + u) * q; val k = u * 0.17f * z; val on = smooth(q * 9f) * smooth((1 - q) * 9f); val l = m.level(fract(i * 0.29f)); val lean = 0.10f * sin(clock * 0.8f + i); val hot = blend(0xFFFFB04A.toInt(), -1, 0.15f + 0.30f * l); val rim = 0xFFC8442E.toInt()
            light = true; glow(x, y, k * (2.4f + 3.6f * l), blend(0xFFFF9A3C.toInt(), tone(fract(i * 0.29f)), 0.35f), (0.08f + 0.85f * l) * on); light = false
            q(x - k * 0.62f + lean * k, y - k, x + k * 0.62f + lean * k, y - k, x + k * 0.46f, y + k * 0.85f, x - k * 0.46f, y + k * 0.85f, fade(blend(rim, hot, 0.35f + 0.3f * l), 0.95f * on), fade(hot, on)); oval(x + lean * k, y - k, k * 0.62f, k * 0.20f, 0f, fade(blend(rim, hot, 0.4f), on), fade(rim, on), 0f); oval(x, y + k * 0.85f, k * 0.46f, k * 0.14f, 0f, fade(-1, on), fade(hot, on), 0f)
        }
        pour()
    }

    /** Small pandas at the edge of the grove, hopping to the beat with sticks of light. */
    private fun crowd() {
        for (i in 0 until 8) {
            val s = if (i % 2 == 0) -1 else 1; val z = -1.25f - 0.45f * ((i / 2) % 2); val x = s * (1.62f + 0.52f * (i / 2)); val beat = m.kick; val hop = 0.15f * sin(PI.toFloat() * (1 - beat).coerceIn(0f, 1f)) * (if ((m.beats + i) % 2 == 0) 1f else 0.35f) * (if (beat > 0.01f) 1f else 0f); see(x, hop, z); val k = u * at[2] * 0.38f; val sx = at[0]; val sy = at[1]; if (sx < -k * 2 || sx > w + k * 2) continue
            val c = tone(fract(i * 0.29f + 0.1f)); val white = blend(blend(DARK, -1, 0.30f), c, 0.14f + 0.20f * beat); val grey = blend(white, DARK, 0.6f); val black = 0xFF14131F.toInt(); val rim = blend(black, tone(0.5f), 0.34f); val lean = 0.10f * sin(clock * 3f + i); val wave = sin(clock * 6.3f + i * 1.3f) * 0.42f
            see(x, 0f, z); oval(at[0], at[1], k * 0.62f, k * 0.12f, 0f, fade(DARK, 0.7f), DARK and 0xFFFFFF, 0f)
            for (q in intArrayOf(-1, 1)) oval(sx + q * k * 0.26f, sy - k * 0.12f, k * 0.20f, k * 0.15f, 0f, black, rim)
            oval(sx, sy - k * 0.52f, k * 0.44f, k * 0.46f, lean, white, grey); oval(sx + lean * k * 0.2f, sy - k * 0.80f, k * 0.40f, k * 0.17f, lean, black, rim)
            val hx = sx + lean * k * 0.6f; val hy = sy - k * 1.18f
            for (q in intArrayOf(-1, 1)) { val a = -TAU / 4 + q * 0.50f + wave; val ax = sx + q * k * 0.34f; val ay = sy - k * 0.84f; val bx = ax + cos(a) * k * 0.52f; val by = ay + sin(a) * k * 0.52f; bar(ax, ay, bx, by, k * 0.20f, black); oval(bx, by, k * 0.11f, k * 0.11f, 0f, black, rim, 0f); val tx = bx + cos(a) * k * 0.62f; val ty = by + sin(a) * k * 0.62f; light = true; val ink = tone(fract(i * 0.29f + 0.5f + 0.25f * q)); for (o in 0..2) glow(mixed(bx, tx, o / 2f), mixed(by, ty, o / 2f), k * 0.26f, ink, 0.32f + 0.25f * beat); bar(bx, by, tx, ty, k * 0.085f, blend(ink, -1, 0.55f)); light = false }
            for (q in intArrayOf(-1, 1)) oval(hx + q * k * 0.30f, hy - k * 0.28f, k * 0.12f, k * 0.12f, 0f, black, rim)
            oval(hx, hy, k * 0.40f, k * 0.36f, lean, white, grey)
        }
        pour()
    }

    private val stalks = Array(30) { i -> val z = -1.5f - 3.6f * fract(i * 0.618f + 0.11f); val s = if (i % 2 == 0) -1 else 1; floatArrayOf(s * (1.25f + 0.29f * (i / 2) + 0.12f * fract(i * 0.37f)) * (1 + (-z - 1.5f) * 0.10f), z, 0.055f + 0.035f * fract(i * 0.71f), 2.7f + 1.7f * fract(i * 0.53f), (i / 2) / 14f) }.also { a -> a.sortBy { it[1] } }

    /** Bamboo in rows, nearer stems in front, lit from below by the music and from the middle by the moon. */
    private fun grove() {
        val haze = blend(DARK, tone(0.5f), 0.19f + 0.06f * m.kick)
        for (v in stalks) {
            val x = v[0]; val z = v[1]; see(x, 0f, z); val k = at[2] * u; val sx = at[0]; val sy = at[1]; val r = v[2] * k; if (sx < -k || sx > w + k) continue
            val c = tone(v[4]); val l = m.level(v[4] * 0.95f); val fog = ((-z - 1.2f) / 5.2f).coerceIn(0f, 0.72f); val lit = v[3] * (0.06f + 0.94f * l); val side = if (x > 0) -1 else 1; val near = if (x < 0) arms[0].hit else arms[1].hit; val sway = 0.03f * sin(clock * 0.8f + x * 3)
            var y = 0f; val seg = 0.38f + 0.12f * fract(x * 7.3f)
            while (y < v[3]) {
                val top = min(v[3], y + seg); val on = ((lit - y) / seg).coerceIn(0f, 1f); val ink = blend(blend(blend(DARK, c, 0.26f + 0.30f * near), blend(c, -1, 0.10f), on * (0.95f - 0.25f * y / v[3])), haze, fog); val edge = blend(ink, DARK, 0.62f); val shine = blend(ink, blend(tone(0.5f), -1, 0.5f), 0.30f + 0.25f * on)
                val y0 = sy - y * k; val y1 = sy - (top - 0.025f) * k; val x0 = sx + sway * y * k; val x1 = sx + sway * top * k
                // A round stem: dark, light, bright towards the moon, dark
                q(x0 - r, y0, x1 - r, y1, x1 - r * 0.35f, y1, x0 - r * 0.35f, y0, if (side < 0) shine else edge, ink); q(x0 - r * 0.35f, y0, x1 - r * 0.35f, y1, x1 + r * 0.35f, y1, x0 + r * 0.35f, y0, ink, ink); q(x0 + r * 0.35f, y0, x1 + r * 0.35f, y1, x1 + r, y1, x0 + r, y0, ink, if (side > 0) shine else edge)
                q(x1 - r * 1.2f, y1, x1 + r * 1.2f, y1, x1 + r * 1.1f, y1 - k * 0.030f, x1 - r * 1.1f, y1 - k * 0.030f, shine, edge)
                // Side leaves here and there
                if (fract(y * 3.7f + x * 5.1f) > 0.55f && y > 0.8f) for (s in intArrayOf(-1, 1)) { val a = -0.35f * s + 0.12f * sin(clock * 1.5f + y + x) + (if (s < 0) PI.toFloat() else 0f); val len = k * 0.30f; oval(x1 + cos(a) * len * 0.5f, y1 + sin(a) * len * 0.5f, len * 0.5f, len * 0.10f, a, blend(blend(DARK, c, 0.36f + 0.4f * l), haze, fog), blend(blend(DARK, c, 0.18f + 0.25f * l), haze, fog), 0f) }
                y += seg
            }
            for (f in 0..5) { val a = -TAU / 4 + (f - 2.5f) * 0.52f + 0.10f * sin(clock * 1.6f + x * 4 + f); val y0 = sy - v[3] * k + (f % 3) * k * 0.10f; val x0 = sx + sway * v[3] * k; val len = k * (0.42f + 0.07f * (f % 3)); oval(x0 + cos(a) * len * 0.5f, y0 + sin(a) * len * 0.5f, len * 0.5f, len * 0.095f, a, blend(blend(DARK, c, 0.40f + 0.42f * l), haze, fog), blend(blend(DARK, c, 0.18f + 0.28f * l), haze, fog), 0f) }
            pour()
        }
        // Mist between the stems
        light = true; for (i in 0 until 5) { see((i - 2) * 1.7f + 0.8f * sin(clock * 0.13f + i * 2f), 0.35f, -2.6f); val c = tone(i / 4f); val r = u * 1.5f; val on = 0.10f + 0.08f * m.bass; glow(at[0], at[1], r, c, on) }; light = false
    }

    private fun floor() {
        see(0f, 0f, -4.9f); val back = at[1]; val c = tone(0.5f)
        val soft = back - u * 0.35f; q(0f, soft, w, soft, w, back, 0f, back, blend(DARK, c, 0.19f + 0.08f * m.kick) and 0xFFFFFF, blend(DARK, c, 0.19f + 0.08f * m.kick)); q(0f, back, w, back, w, feet, 0f, feet, blend(DARK, c, 0.19f + 0.08f * m.kick), blend(DARK, c, 0.11f + 0.05f * m.kick)); q(0f, feet, w, feet, w, h, 0f, h, blend(DARK, c, 0.11f + 0.05f * m.kick), blend(DARK, tone(0.3f), 0.03f)); pour()
        // The front stems again: their feet hide nothing, so only their light is seen in the polished floor
        light = true
        for (v in stalks) { see(v[0], 0f, v[1]); val x = at[0]; val y = at[1]; val k = at[2] * u; val l = m.level(v[4] * 0.95f); val r = v[2] * k * 1.2f; val b = tone(v[4]); shaft(x, y, x, y + k * (0.5f + 3.2f * l), r, r * 2.2f, b, 0.12f + 0.40f * l) }
        pour(); pool(0f, -1.5f, 2.4f, blend(tone(0.5f), -1, 0.3f), 0.20f + 0.14f * m.kick)
        // Tiles, drawn as lines that fade away from the panda
        for (i in -7..7) { val x = i * 0.7f; val on = 0.13f * (1 - abs(i) / 9f) + 0.10f * m.kick; dot3(x, 0f, -3.4f); dot3(x, 0f, 0f); dot3(x, 0f, 3.6f); line(max(0.8f, u * 0.008f), fade(tone(pong(i / 7f)), on)) }
        for (i in 0..9) { val z = -3.4f + i * 0.7f; dot3(-5f, 0f, z); dot3(5f, 0f, z); line(max(0.8f, u * 0.008f), fade(c, 0.09f + 0.10f * m.kick)) }
        // The round stage, and the wave that leaves it on every beat
        for (i in 0..3) { val r = 1.12f + i * 0.26f; val l = m.level(i * 0.27f); round(r, 0f); if (i == 0) glowing(u * 0.020f, blend(c, -1, 0.3f), 0.55f + 0.45f * m.kick, true) else line(u * 0.016f, fade(tone(i / 3f), 0.16f + 0.65f * l), true) }
        for (i in 0 until 48) { val a = i * TAU / 48 + clock * 0.12f; val l = m.level(abs(i - 24) / 24f); see(cos(a) * 1.20f, 0f, sin(a) * 1.20f); val x = at[0]; val y = at[1]; see(cos(a) * (1.24f + 0.30f * l), 0f, sin(a) * (1.24f + 0.30f * l)); bar(x, y, at[0], at[1], u * 0.030f, fade(tone(abs(i - 24) / 24f), 0.25f + 0.6f * l)) }
        if (m.kick > 0.03f) { round(1.1f + 3.0f * (1 - m.kick), 0f); glowing(u * 0.026f * m.kick + 0.5f, c, 0.75f * m.kick, true) }
        if (boom > 0) { val q = 1 - boom; round(1.1f + 4.2f * q, 0f); glowing(u * 0.05f * boom + 0.5f, blend(c, -1, 0.4f), boom, true) }
        light = false
    }
    private fun round(r: Float, y: Float) { for (i in 0 until 60) { val a = i * TAU / 60; dot3(cos(a) * r, y, sin(a) * r) } }

    private fun lanes() {
        light = true
        for (side in 0..1) {
            val c = hue[side]
            for (d in intArrayOf(-1, 1)) { for (i in 0..14) { along(i / 14f, side); dot3(spot[0] + d * 0.34f, spot[1] - 0.42f, spot[2]) }; glowing(u * 0.012f, c, 0.26f + 0.4f * m.kick) }
            for (i in 0 until 14) { val f = 1 - i / 14f; along(i / 14f, side); val y = spot[1] - 0.42f; see(spot[0] - 0.34f, y, spot[2]); val ax = at[0]; val ay = at[1]; see(spot[0] + 0.34f, y, spot[2]); val bx = at[0]; val by = at[1]; along((i + 1) / 14f, side); val y1 = spot[1] - 0.42f; see(spot[0] + 0.34f, y1, spot[2]); val ex = at[0]; val ey = at[1]; see(spot[0] - 0.34f, y1, spot[2]); q(ax, ay, bx, by, ex, ey, at[0], at[1], fade(c, 0.05f + 0.05f * f), fade(c, 0.05f + 0.05f * f)) }; pour()
            // Rungs that travel with the blocks, so the speed can be felt
            for (i in 0 until 9) { val go = fract(i / 9f + clock / flight); along(go, side); val y = spot[1] - 0.42f; val k = see(spot[0] - 0.34f, y, spot[2])[2]; val ax = at[0]; val ay = at[1]; see(spot[0] + 0.34f, y, spot[2]); bar(ax, ay, at[0], at[1], max(1f, u * 0.014f * k), fade(c, 0.42f * smooth(go * 5) * (1 - go * 0.5f))) }
        }
        light = false
    }

    /** A flat drawing of the panda, for devices that cannot work out the modelled one. */
    private fun bear(u: Float, feet: Float, hue: IntArray, quiet: Boolean) {
        val white = 0xFFFBFAFF.toInt(); val grey = blend(0xFFB4B0D4.toInt(), tone(0.5f), 0.18f); val black = 0xFF211F2E.toInt(); val rim = blend(0xFF3A3852.toInt(), tone(0.5f), 0.22f)
        val dip = u * (0.055f * m.kick + 0.05f * bounce * bounce) + u * 0.012f * sin(clock * 2.4f); val lean = bend * 0.10f + 0.018f * sin(clock * 1.7f); val cl = cos(lean); val sl = sin(lean); val base = feet - u * 0.25f
        // Everything above the feet leans and dips together
        fun x(a: Float, b: Float) = cx + (a * cl + (b - 0.25f) * sl) * u
        fun y(a: Float, b: Float) = base + (a * sl - (b - 0.25f) * cl) * u + dip
        // Feet and legs
        for (z in intArrayOf(-1, 1)) {
            val tap = if (z * bend > 0) abs(bend) * 0.10f else 0f
            limb(x(z * 0.34f, 0.55f), y(z * 0.34f, 0.55f), (x(z * 0.34f, 0.55f) + cx + z * u * 0.44f) / 2, (y(z * 0.34f, 0.55f) + feet - u * (0.20f + tap)) / 2, cx + z * u * 0.44f, feet - u * (0.20f + tap), u * 0.28f, u * 0.22f, black, rim)
            oval(cx + z * u * 0.50f, feet - u * (0.13f + tap), u * 0.31f, u * 0.19f, z * -0.08f, black, rim); oval(cx + z * u * 0.53f, feet - u * (0.10f + tap), u * 0.13f, u * 0.075f, 0f, blend(0xFFE9A6B8.toInt(), black, 0.25f), blend(0xFFE9A6B8.toInt(), black, 0.45f), 0f)
        }
        oval(x(0f, 0.92f), y(0f, 0.92f), u * 0.70f, u * 0.72f, lean, white, grey)
        // The dark band across the shoulders
        limb(x(-0.44f, 1.36f), y(-0.44f, 1.36f), x(0f, 1.36f), y(0f, 1.36f), x(0.44f, 1.36f), y(0.44f, 1.36f), u * 0.23f, u * 0.23f, black, rim)
        oval(x(0f, 0.80f), y(0f, 0.80f), u * 0.44f, u * 0.44f, lean, white, blend(white, grey, 0.35f), 0f); pour()

        for (i in 0..1) { val a = pt(shoulder[i]); val ax = a[0]; val ay = a[1]; val b = pt(elbow[i]); val bx = b[0]; val by = b[1]; val c = pt(hand[i]); limb(ax, ay, bx, by, c[0], c[1], u * 0.215f, u * 0.165f, black, blend(rim, hue[i], 0.30f)) }

        // The head nods with the beat and turns towards the cut
        val tilt = lean * 1.5f + bend * 0.07f; val hx = x(bend * 0.05f, 2.04f); val hy = y(bend * 0.05f, 2.04f) + u * 0.05f * m.kick; val ct = cos(tilt); val st = sin(tilt)
        fun fx(a: Float, b: Float) = hx + (a * ct + b * st) * u
        fun fy(a: Float, b: Float) = hy + (a * st - b * ct) * u
        for (z in intArrayOf(-1, 1)) { oval(fx(z * 0.52f, 0.46f), fy(z * 0.52f, 0.46f), u * 0.235f, u * 0.235f, tilt, black, rim); oval(fx(z * 0.50f, 0.44f), fy(z * 0.50f, 0.44f), u * 0.12f, u * 0.12f, tilt, blend(black, hue[if (z < 0) 0 else 1], 0.42f), black, 0f) }
        oval(hx, hy, u * 0.74f, u * 0.60f, tilt, white, grey)
        // Headphones, whose lights follow the music
        for (i in 0..24) { val a = PI.toFloat() * (1 + i / 24f); p(fx(cos(a) * 0.76f, -sin(a) * 0.70f), fy(cos(a) * 0.76f, -sin(a) * 0.70f)) }; line(u * 0.10f, 0xFF3A3956.toInt(), keep = true); line(u * 0.030f, blend(tone(0.5f), -1, 0.35f))
        for (z in intArrayOf(-1, 1)) { val c = hue[if (z < 0) 0 else 1]; oval(fx(z * 0.77f, -0.02f), fy(z * 0.77f, -0.02f), u * 0.135f, u * 0.25f, tilt, 0xFF4A4970.toInt(), 0xFF25243A.toInt()); oval(fx(z * 0.80f, -0.02f), fy(z * 0.80f, -0.02f), u * (0.06f + 0.02f * m.kick), u * (0.13f + 0.04f * m.kick), tilt, blend(c, -1, 0.5f), c, 0f) }
        for (z in intArrayOf(-1, 1)) {
            oval(fx(z * 0.285f, 0.02f), fy(z * 0.285f, 0.02f), u * 0.165f, u * 0.215f, tilt + z * 0.55f, black, 0xFF38364F.toInt())
            val ex = z * 0.265f; val ey = 0.045f; val wink = quiet || fract(clock / 3.7f) > 0.965f
            if (joy > 0f && !quiet) { for (i in 0..10) { val a = PI.toFloat() * (1 + i / 10f); p(fx(ex + cos(a) * 0.085f, ey - 0.04f - sin(a) * 0.085f), fy(ex + cos(a) * 0.085f, ey - 0.04f - sin(a) * 0.085f)) }; line(u * 0.036f, -1) }
            else if (wink) { p(fx(ex - 0.08f, ey), fy(ex - 0.08f, ey)); p(fx(ex, ey - 0.03f), fy(ex, ey - 0.03f)); p(fx(ex + 0.08f, ey), fy(ex + 0.08f, ey)); line(u * 0.030f, 0xFFD9D6EE.toInt()) }
            else {
                // It watches the block that comes next
                var side = 0f; var soonest = 0.8f; for (b in blocks) if (b.due < soonest) { soonest = b.due; side = if (b.side == 0) -1f else 1f }
                oval(fx(ex, ey), fy(ex, ey), u * 0.088f, u * 0.098f, tilt, -1, 0xFFE6E2F6.toInt(), 0f); oval(fx(ex + side * 0.028f, ey - 0.018f), fy(ex + side * 0.028f, ey - 0.018f), u * 0.058f, u * 0.066f, tilt, 0xFF15131F.toInt(), 0xFF15131F.toInt(), 0f); oval(fx(ex + 0.025f, ey + 0.03f), fy(ex + 0.025f, ey + 0.03f), u * 0.021f, u * 0.021f, 0f, -1, -1, 0f)
            }
            val pink = 0xFFFF8FAE.toInt(); pour(); glow(fx(z * 0.47f, -0.20f), fy(z * 0.47f, -0.20f), u * 0.20f, pink, 0.55f)
        }
        oval(fx(0f, -0.20f), fy(0f, -0.20f), u * 0.23f, u * 0.155f, tilt, white, blend(white, grey, 0.45f)); oval(fx(0f, -0.125f), fy(0f, -0.125f), u * 0.082f, u * 0.055f, tilt, 0xFF3B384E.toInt(), 0xFF1B1926.toInt())
        if (joy > 0.05f) { oval(fx(0f, -0.265f), fy(0f, -0.265f), u * 0.085f, u * 0.075f * min(1f, joy * 5), tilt, 0xFFF0708C.toInt(), 0xFF7E2B45.toInt(), 0f) }
        else for (z in intArrayOf(-1, 1)) { for (i in 0..8) { val a = PI.toFloat() * i / 8f; p(fx(z * 0.052f + cos(a) * 0.052f, -0.205f - sin(a) * 0.045f), fy(z * 0.052f + cos(a) * 0.052f, -0.205f - sin(a) * 0.045f)) }; line(u * 0.020f, 0xFF2B2938.toInt()) }
        pour()
        for (i in 0..1) { val c = pt(hand[i]); oval(c[0], c[1], u * 0.185f, u * 0.185f, 0f, black, blend(rim, hue[i], 0.45f)); val bx = c[0]; val by = c[1]; val g = pt(grip[i]); p(bx, by); p(g[0], g[1]); line(u * 0.10f, 0xFF8C8FB0.toInt()) }
        pour()
    }
}
