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

/* A panda with two blades of light, in a bamboo grove at night. Blocks fly in on the beat and are cut at that very moment.
   Everything has a real place in space: x to the right, y up, z towards us, in units of about a third of the panda's height. The panda
   itself is the "panda" program in Effects.kt, which looks from the same place. */

class PandaStage(private val rnd: Random) : Figures() {

    private class Block(val side: Int, var due: Float, val spin: Float, val both: Boolean) { var sure = false; var struck = false; var age = 0f }
    /** Something small that flies. [kind] is 0 for a spark, 1 for a splinter, 2 for an ember. */
    private class Mote(val kind: Int, var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int, val size: Float, val life: Float) { var age = 0f; val turn = x * 7f + y * 13f }
    /** Half a block, tumbling. */
    private class Half(val body: Array<Facet>, var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int, val turn: FloatArray, val rx: Float, val ry: Float, val rz: Float) { var age = 0f }
    private class Ring(val x: Float, val y: Float, val z: Float, val c: Int, val big: Float) { var age = 0f }
    private class Arm { var a = 0f; var from = 0f; var to = 0f; var strike = 9f; val past = FloatArray(9); val since = FloatArray(9) { 9f }; var hit = 0f }

    private val blocks = ArrayList<Block>(); private val motes = ArrayList<Mote>(); private val halves = ArrayList<Half>(); private val rings = ArrayList<Ring>(); private val arms = Array(2) { Arm() }
    private val steps = FloatArray(7); private var stepN = 0; private var sinceSoon = 9f; private var gapNow = 0.5f; private var turnNext = 0; private var count = 0
    private var bend = 0f; private var joy = 0f; private var clock = 0f; private var bounce = 0f; private var look = 0f; private var shut = 0f; private var boom = 0f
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
    private val at = FloatArray(3)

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
    private fun pose(a: Float) {
        val f = mixed(1.04f, -0.74f, a); val g = mixed(1.52f, -1.12f, a); val out = max(0f, cos(f))
        hold[0] = 0.60f + 0.62f * cos(f); hold[1] = 1.38f + 0.64f * sin(f); hold[2] = 0.28f + 0.42f * out
        val x = cos(g); val y = sin(g); val z = 0.10f + 0.24f * max(0f, cos(g)); val d = sqrt(x * x + y * y + z * z); hold[3] = x / d; hold[4] = y / d; hold[5] = z / d
    }
    private fun place(i: Int) {
        val z = if (i == 0) -1 else 1; pose(arms[i].a); body(shoulder[i], z * 0.47f, 1.36f, 0.04f); body(hand[i], z * hold[0], hold[1], hold[2])
        body(elbow[i], z * ((0.47f + hold[0]) / 2 + 0.05f), (1.36f + hold[1]) / 2 - 0.15f, hold[2] / 2 - 0.04f)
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
        u = min(w * 0.192f, h * 0.258f); feet = cy + u * 1.42f; hue[0] = tone(0f); hue[1] = tone(1f); camX = 0.42f * sin(clock * 0.24f) + 0.10f * bend
        swing(dt, quiet); for (b in ArrayList(blocks)) if (b.due <= 0f) { blocks.remove(b); cut(b) }
        fly(dt)
        bend *= exp(-dt * 5f); joy = max(0f, joy - dt); bounce = max(0f, bounce - dt * 3.2f); boom = max(0f, boom - dt * 1.6f)
        var side = 0f; var soonest = 0.9f; for (b in blocks) if (b.due < soonest) { soonest = b.due; side = if (b.side == 0) -1f else 1f }
        look += (side - look) * min(1f, dt * 9f); val blink = if (quiet || fract(clock / 3.7f) > 0.965f) 1f else 0f; shut += (blink - shut) * min(1f, dt * 14f)
        val lean = bend * 0.10f + 0.020f * sin(clock * 1.7f); leanC = cos(lean); leanS = sin(lean); dip = 0.055f * m.kick + 0.05f * bounce * bounce + 0.012f * sin(clock * 2.4f); for (i in 0..1) place(i)

        sky(); grove(); floor(); lanes()
        // Whatever flies behind the panda, then the panda, then the rest
        flying(true)
        if (!model(lean)) bear(u, feet, hue, quiet) else hilts()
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
        val happy = smooth(joy * 6f); val tilt = lean * 0.6f + bend * 0.08f; val yaw = 0.16f * look + 0.05f * sin(clock * 0.9f); val shutNow = if (happy > 0.02f) 0f else shut
        x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("camx", camX)
        x.put("view", u / w, feet / h, 0.62f + 0.35f * m.kick + 1.25f * arms[0].hit * arms[0].hit, 0.62f + 0.35f * m.kick + 1.25f * arms[1].hit * arms[1].hit)
        x.put("limb", *limbs); x.put("bone", *bones); x.put("along1", *ways); x.put("grip", *grips); x.put("tip", *tips)
        // Turns a place in space into one on the upright body and on the head. Columns first, as the graphics chip wants them.
        val by = -(0.25f - dip); x.put("bodyturn", leanC, leanS, 0f, -leanS, leanC, 0f, 0f, 0f, 1f); x.put("bodyat", -leanS * by, leanC * by + 0.25f, 0f)
        val ct = cos(lean + tilt); val st = sin(lean + tilt); val ca = cos(yaw); val sa = sin(yaw); val c0 = cos(tilt); val s0 = sin(tilt)
        val hx = -leanS * by - 0.05f * bend; val hy = leanC * by + 0.25f - 2.04f + 0.05f * m.kick; val hz = -0.04f; val ox = c0 * hx - s0 * hy; val oy = s0 * hx + c0 * hy
        x.put("headturn", ca * ct, st, sa * ct, -ca * st, ct, -sa * st, -sa, 0f, ca); x.put("headat", ca * ox - sa * hz, oy, sa * ox + ca * hz)
        x.put("look", look, happy, if (happy > 0.02f) happy else -shutNow, 0.505f - 0.17f * max(happy, shutNow)); x.put("feet1", if (bend < 0) abs(bend) * 0.10f else 0f, if (bend > 0) abs(bend) * 0.10f else 0f)
        return give(x)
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
        for (b in blocks) if (!b.struck && b.due < early) { b.struck = true; val r = arms[b.side]; r.from = r.a; r.to = if (r.to > 0.5f) 0f else 1f; r.strike = 0f }
        for (i in 0..1) {
            val r = arms[i]; r.strike += dt; r.hit = max(0f, r.hit - dt * 3.5f); for (k in 0..8) r.since[k] += dt
            System.arraycopy(r.past, 0, r.past, 1, 8); System.arraycopy(r.since, 0, r.since, 1, 8); r.past[0] = r.a; r.since[0] = 0f
            val q = r.strike / 0.15f; var next = 9f; for (b in blocks) if (b.side == i && !b.struck) next = min(next, b.due)
            val back = smooth(1 - (next - early) / 0.30f) * 0.12f * (if (r.to > 0.5f) 1 else -1); val rest = if (quiet) 0.08f * sin(clock * 1.3f + i * 2) else 0f
            r.a = if (q < 1) mixed(r.from, r.to, smooth(q)) else { val z = r.strike - 0.15f; r.to + (if (r.to > r.from) 1 else -1) * 0.13f * exp(-z * 9f) * sin(z * 26f) + (if (next < 8f) back else rest) }
            // Embers fall from a blade while it is quick
            if (q < 1.2f && motes.size < 330) repeat(2) { val c = hue[i]; val on = 0.4f + 0.6f * rnd.nextFloat(); motes += Mote(2, mixed(grip[i][0], tip[i][0], on), mixed(grip[i][1], tip[i][1], on), mixed(grip[i][2], tip[i][2], on), (rnd.nextFloat() - 0.5f) * 0.8f, 0.4f * rnd.nextFloat(), (rnd.nextFloat() - 0.5f) * 0.6f, c, 0.016f + 0.012f * rnd.nextFloat(), 0.7f + 0.6f * rnd.nextFloat()) }
        }
    }

    private fun cut(b: Block) {
        val z = if (b.side == 0) -1 else 1; val down = arms[b.side].to > 0.5f; val c = hue[b.side]; val x = z * hitX; arms[b.side].hit = 1f; bend = z * 1f; joy = 0.42f; bounce = 1f; if (b.both) boom = 1f
        val push = if (down) -1.0f else 1.0f; val turn = FloatArray(9); turned(turn, 0.25f, b.spin * 0.6f + z * 0.18f, b.spin * 0.4f)
        val pair = if ((z > 0) == down) splitA else splitB
        for (k in 0..1) { val way = if (k == 0) 1f else -1f; halves += Half(pair[k], x, hitY, hitZ, z * (0.7f + 0.9f * rnd.nextFloat()), way * 1.35f + push * 0.7f, 0.5f + 0.9f * rnd.nextFloat(), c, turn, way * (2.5f + 3f * rnd.nextFloat()), (rnd.nextFloat() - 0.5f) * 5f, way * z * (1.5f + 2.5f * rnd.nextFloat())) }
        rings += Ring(x, hitY, hitZ, c, if (b.both) 1.5f else 1f); val power = 0.75f + 0.5f * m.bass
        repeat((30 * power).toInt()) {
            // Most sparks follow the blade, some go anywhere
            val a = rnd.nextFloat() * TAU; val v = (1.2f + 4.4f * rnd.nextFloat() * rnd.nextFloat()) * power; val t = rnd.nextFloat() * 2 - 1; val o = sqrt(1 - t * t); val with = if (it % 3 == 0) 0f else 2.4f * rnd.nextFloat()
            motes += Mote(0, x, hitY + t * 0.15f, hitZ, cos(a) * o * v + z * with * 0.5f, t * v + push * with + 0.8f, sin(a) * o * v * 0.8f, if (it % 4 == 0) blend(c, -1, 0.7f) else c, 0.010f + 0.012f * rnd.nextFloat(), 0.45f + 0.6f * rnd.nextFloat())
        }
        repeat(9) { val a = rnd.nextFloat() * TAU; motes += Mote(1, x, hitY, hitZ, cos(a) * 1.8f + z * 0.8f, sin(a) * 1.8f + push + 0.8f, 1.6f * rnd.nextFloat(), c, 0.05f + 0.06f * rnd.nextFloat(), 0.8f + 0.5f * rnd.nextFloat()) }
        repeat(9) { motes += Mote(2, x + (rnd.nextFloat() - 0.5f) * 0.5f, hitY + (rnd.nextFloat() - 0.5f) * 0.5f, hitZ, (rnd.nextFloat() - 0.5f) * 1.1f, 0.3f + 0.9f * rnd.nextFloat(), (rnd.nextFloat() - 0.5f), c, 0.018f + 0.016f * rnd.nextFloat(), 1.0f + 1.0f * rnd.nextFloat()) }
        // Two fountains of sparks behind the panda whenever both blades cut at once
        if (b.both) repeat(26) { val v = 3.6f + 2.4f * rnd.nextFloat(); motes += Mote(0, z * 1.55f + (rnd.nextFloat() - 0.5f) * 0.24f, 0.9f * rnd.nextFloat() * rnd.nextFloat(), -1.7f, (rnd.nextFloat() - 0.5f) * 1.1f, v, (rnd.nextFloat() - 0.5f) * 0.8f, if (it % 3 == 0) blend(c, -1, 0.6f) else c, 0.012f + 0.010f * rnd.nextFloat(), 0.9f + 0.6f * rnd.nextFloat()) }
        while (motes.size > 380) motes.removeAt(0)
    }

    private fun fly(dt: Float) {
        for (x in motes) {
            x.age += dt; x.x += x.vx * dt; x.y += x.vy * dt; x.z += x.vz * dt
            if (x.kind == 2) { x.vx += sin(clock * 3f + x.turn) * dt * 1.2f; x.vy += (0.25f - x.vy) * min(1f, dt * 1.5f); x.vx *= 1 - min(0.5f, dt * 1.2f) } else x.vy -= dt * 6.2f
            // Sparks and splinters bounce on the floor
            if (x.y < 0.01f && x.vy < 0) { x.y = 0.01f; x.vy *= -0.42f; x.vx *= 0.7f; x.vz *= 0.7f }
        }
        motes.removeAll { it.age > it.life || it.z > 5.8f }
        for (x in halves) { x.age += dt; x.x += x.vx * dt; x.y += x.vy * dt; x.z += x.vz * dt; x.vy -= dt * 5.6f; if (x.y < 0.16f && x.vy < 0) { x.y = 0.16f; x.vy *= -0.38f; x.vx *= 0.7f } }
        halves.removeAll { it.age > 1.05f }; for (x in rings) x.age += dt; rings.removeAll { it.age > 0.5f }
    }

    // ---- Solid blocks

    /** One flat side: its corners, the way it faces, and whether it is a face (0), a bevel (1) or a fresh cut (2). */
    private class Facet(val v: FloatArray, val nx: Float, val ny: Float, val nz: Float, val kind: Int)
    private val half0 = 0.285f
    private val cube: Array<Facet> = run {
        val a = half0; val b = a * 0.80f; val out = ArrayList<Facet>(); fun s(i: Int) = if (i == 0) -1f else 1f
        fun axis(k: Int, x: Float, y: Float, z: Float) = when (k) { 0 -> floatArrayOf(x, y, z); 1 -> floatArrayOf(z, x, y); else -> floatArrayOf(y, z, x) }
        for (k in 0..2) for (i in 0..1) { val n = axis(k, s(i), 0f, 0f); val v = arrayOf(axis(k, a * s(i), -b, -b), axis(k, a * s(i), b, -b), axis(k, a * s(i), b, b), axis(k, a * s(i), -b, b)); out += Facet(FloatArray(12) { v[it / 3][it % 3] }, n[0], n[1], n[2], 0) }
        val r = sqrt(0.5f); for (k in 0..2) for (i in 0..1) for (j in 0..1) { val n = axis(k, s(i) * r, s(j) * r, 0f); val v = arrayOf(axis(k, a * s(i), b * s(j), -b), axis(k, b * s(i), a * s(j), -b), axis(k, b * s(i), a * s(j), b), axis(k, a * s(i), b * s(j), b)); out += Facet(FloatArray(12) { v[it / 3][it % 3] }, n[0], n[1], n[2], 1) }
        val c = sqrt(1 / 3f); for (i in 0..1) for (j in 0..1) for (k in 0..1) out += Facet(floatArrayOf(a * s(i), b * s(j), b * s(k), b * s(i), a * s(j), b * s(k), b * s(i), b * s(j), a * s(k)), c * s(i), c * s(j), c * s(k), 1)
        out.toTypedArray()
    }
    private val splitA = arrayOf(sliced(0.36f, 0.92f, 0.16f), sliced(-0.36f, -0.92f, -0.16f)); private val splitB = arrayOf(sliced(-0.36f, 0.92f, 0.16f), sliced(0.36f, -0.92f, -0.16f))

    /** The part of the cube on the side of a plane through its middle that (x, y, z) points to, closed with a new side. */
    private fun sliced(x: Float, y: Float, z: Float): Array<Facet> {
        val out = ArrayList<Facet>(); val rim = ArrayList<FloatArray>()
        for (f in cube) {
            val v = ArrayList<Float>(); val k = f.v.size / 3
            for (i in 0 until k) {
                val j = (i + 1) % k; val ax = f.v[i * 3]; val ay = f.v[i * 3 + 1]; val az = f.v[i * 3 + 2]; val bx = f.v[j * 3]; val by = f.v[j * 3 + 1]; val bz = f.v[j * 3 + 2]; val da = ax * x + ay * y + az * z; val db = bx * x + by * y + bz * z
                if (da >= 0) { v += ax; v += ay; v += az }
                if ((da >= 0) != (db >= 0)) { val q = da / (da - db); val o = floatArrayOf(mixed(ax, bx, q), mixed(ay, by, q), mixed(az, bz, q)); v += o[0]; v += o[1]; v += o[2]; rim += o }
            }
            if (v.size >= 9) out += Facet(v.toFloatArray(), f.nx, f.ny, f.nz, f.kind)
        }
        // The new side, its corners put in order round its middle
        val ux = y; val uy = -x; val d = hypot(ux, uy); val px = ux / d; val py = uy / d; val qx = -z * py; val qy = z * px; val qz = x * py - y * px
        val round = rim.sortedBy { kotlin.math.atan2(it[0] * qx + it[1] * qy + it[2] * qz, it[0] * px + it[1] * py) }
        out += Facet(FloatArray(round.size * 3) { round[it / 3][it % 3] }, -x, -y, -z, 2)
        return out.toTypedArray()
    }

    private fun turned(o: FloatArray, a: Float, b: Float, c: Float) {
        val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b); val cc = cos(c); val sc = sin(c)
        o[0] = cc * cb; o[1] = cc * sb * sa - sc * ca; o[2] = cc * sb * ca + sc * sa; o[3] = sc * cb; o[4] = sc * sb * sa + cc * ca; o[5] = sc * sb * ca - cc * sa; o[6] = -sb; o[7] = cb * sa; o[8] = cb * ca
    }
    private val one = FloatArray(9); private val two = FloatArray(9)
    private val scr = FloatArray(40)

    /** Tinted glass with bright edges and a light inside. [r] turns it, [size] makes it bigger, [heat] is how fresh its cut is. */
    private fun solid(body: Array<Facet>, x: Float, y: Float, z: Float, r: FloatArray, size: Float, c: Int, on: Float, heat: Float) {
        val pale = blend(c, -1, 0.55f); val deep = blend(DARK, c, 0.30f)
        for (pass in 0..1) {
            for (f in body) {
                val a = f.nx * r[0] + f.ny * r[1] + f.nz * r[2]; val b = f.nx * r[3] + f.ny * r[4] + f.nz * r[5]; val d = f.nx * r[6] + f.ny * r[7] + f.nz * r[8]; val k = f.v.size / 3; var mx = 0f; var my = 0f
                val fx = x + (f.v[0] * r[0] + f.v[1] * r[1] + f.v[2] * r[2]) * size; val fy = y + (f.v[0] * r[3] + f.v[1] * r[4] + f.v[2] * r[5]) * size; val fz = z + (f.v[0] * r[6] + f.v[1] * r[7] + f.v[2] * r[8]) * size
                val vx = camX - fx; val vy = eyeY - fy; val vz = eyeZ - fz; val far = sqrt(vx * vx + vy * vy + vz * vz); val face = (a * vx + b * vy + d * vz) / far
                if ((face > 0) != (pass == 1)) continue
                for (i in 0 until k) { val p0 = f.v[i * 3]; val p1 = f.v[i * 3 + 1]; val p2 = f.v[i * 3 + 2]; see(x + (p0 * r[0] + p1 * r[1] + p2 * r[2]) * size, y + (p0 * r[3] + p1 * r[4] + p2 * r[5]) * size, z + (p0 * r[6] + p1 * r[7] + p2 * r[8]) * size); scr[i * 2] = at[0]; scr[i * 2 + 1] = at[1]; mx += at[0]; my += at[1] }
                mx /= k; my /= k
                // Lit from above, brighter where it turns away, and flashing when it catches the lamp
                val hx = vx / far - 0.45f; val hy = vy / far + 0.80f; val hz = vz / far + 0.62f; val hd = sqrt(hx * hx + hy * hy + hz * hz); val gl = max(0f, (a * hx + b * hy + d * hz) / hd); val glint = gl * gl * gl * gl * gl * gl * gl * gl; val lit = 0.42f + 0.34f * max(0f, b) + 0.30f * (1 - abs(face)) + 0.12f * m.kick
                val inner: Int; val outer: Int
                if (pass == 0) { inner = fade(deep, 0.85f * on); outer = fade(blend(DARK, c, 0.55f), 0.9f * on) }
                else if (f.kind == 2) { inner = fade(blend(blend(c, -1, 0.15f), -1, heat), on); outer = fade(blend(c, -1, 0.35f + 0.5f * heat), on) }
                else if (f.kind == 1) { inner = fade(blend(blend(DARK, c, min(1f, lit + 0.45f)), -1, 0.18f + 0.62f * glint), 0.96f * on); outer = inner }
                else { inner = fade(blend(blend(DARK, c, lit * 0.40f), -1, 0.35f * glint), 0.72f * on); outer = fade(blend(blend(DARK, c, lit * 0.92f), -1, 0.55f * glint), 0.93f * on) }
                for (i in 0 until k) { val j = (i + 1) % k; q(mx, my, mx, my, scr[j * 2], scr[j * 2 + 1], scr[i * 2], scr[i * 2 + 1], inner, outer) }
                if (pass == 1) for (i in 0 until k) { val j = (i + 1) % k; rim(scr[i * 2], scr[i * 2 + 1], scr[j * 2], scr[j * 2 + 1], mx, my, outer) }
                // A square of light set into every face
                if (pass == 1 && f.kind == 0 && k == 4 && heat == 0f) { for (i in 0 until k) { val j = (i + 1) % k; bar(mixed(mx, scr[i * 2], 0.60f), mixed(my, scr[i * 2 + 1], 0.60f), mixed(mx, scr[j * 2], 0.60f), mixed(my, scr[j * 2 + 1], 0.60f), max(1.2f, size * u * at[2] * 0.020f), fade(pale, (0.35f + 0.55f * face + 0.3f * m.kick) * on)) } }
                if (f.kind == 2 && pass == 1) { pour(); n = 0; for (i in 0 until k) p(scr[i * 2], scr[i * 2 + 1]); light = true; glowing(u * at[2] * 0.016f, blend(c, -1, heat), on, true); light = false }
            }
            pour()
            // The light inside shines through the front
            if (pass == 0) { light = true; see(x, y, z); glow(at[0], at[1], u * at[2] * size * (0.62f + 0.16f * m.kick), blend(c, -1, 0.35f), (0.50f + 0.4f * m.kick) * on); light = false }
        }
    }

    private fun block(b: Block) {
        val go = 1 - b.due / flight; if (go < 0) return
        val on = smooth(min(go * 7f, b.age * 6f)); along(go, b.side); val x = spot[0]; val y = spot[1]; val z = spot[2]; val side = if (b.side == 0) -1 else 1; val rest = 1 - smooth(go)
        turned(one, 0.25f + rest * (2.6f + b.spin * 3), b.spin * 0.6f + side * 0.18f + rest * side * 3.4f, b.spin * 0.4f + rest * b.spin * 3)
        see(x, y, z); val sx = at[0]; val sy = at[1]; val k = at[2]
        light = true
        // The streak behind it, its glow, and its light on the floor
        along(go - 0.14f, b.side); if (go > 0.14f) { see(spot[0], spot[1], spot[2]); val tx = at[0]; val ty = at[1]; shaft(sx, sy, tx, ty, u * k * 0.20f, u * at[2] * 0.06f, hue[b.side], 0.34f * on) }
        glow(sx, sy, u * k * 0.95f, hue[b.side], 0.24f * on); pool(x, z, 0.85f, hue[b.side], 0.30f * on); light = false
        solid(cube, x, y, z, one, 0.75f + 0.25f * on, hue[b.side], on, 0f)
    }

    private fun half(x: Half) {
        val on = 1 - smooth((x.age - 0.55f) / 0.5f); turned(one, x.rx * x.age, x.ry * x.age, x.rz * x.age); for (i in 0..2) for (j in 0..2) two[i * 3 + j] = one[i * 3] * x.turn[j] + one[i * 3 + 1] * x.turn[3 + j] + one[i * 3 + 2] * x.turn[6 + j]
        light = true; pool(x.x, x.z, 0.6f, x.c, 0.22f * on); light = false
        solid(x.body, x.x, x.y, x.z, two, 1f, x.c, on, max(0.02f, 1 - x.age * 2.2f))
    }

    // ---- Lights and small things

    /** Whether light adds up where shapes overlap. Whatever is waiting is drawn first, so many small shapes go out together. */
    private var light = false
        set(v) { if (field != v) { pour(); field = v }; e.add = v }
    private fun bar(ax: Float, ay: Float, bx: Float, by: Float, wide: Float, c: Int) {
        val d = hypot(bx - ax, by - ay) + 1e-3f; val r = wide * 0.7f + 0.5f; val x = -(by - ay) / d * r; val y = (bx - ax) / d * r; val none = c and 0xFFFFFF
        q(ax, ay, bx, by, bx + x, by + y, ax + x, ay + y, c, none); q(ax, ay, bx, by, bx - x, by - y, ax - x, ay - y, c, none)
    }

    override fun glow(x: Float, y: Float, r: Float, c: Int, on: Float) {
        if (on < 0.004f || x < -r || y < -r || x > w + r || y > h + r) return
        val none = c and 0xFFFFFF; val a = fade(c, on); val b = fade(c, on * 0.36f); val k = if (r > 60) 26 else 12; var px = x + r; var py = y
        for (i in 1..k) { val t = i * TAU / k; val nx = x + cos(t) * r; val ny = y + sin(t) * r; q(x, y, x, y, mixed(x, nx, 0.40f), mixed(y, ny, 0.40f), mixed(x, px, 0.40f), mixed(y, py, 0.40f), a, b); q(mixed(x, px, 0.40f), mixed(y, py, 0.40f), mixed(x, nx, 0.40f), mixed(y, ny, 0.40f), nx, ny, px, py, b, none); px = nx; py = ny }
    }
    /** Light lying on the floor. */
    private fun pool(x: Float, z: Float, r: Float, c: Int, on: Float) {
        if (on < 0.004f) return; val none = c and 0xFFFFFF; val a = fade(c, on); val b = fade(c, on * 0.36f); see(x, 0f, z); val mx = at[0]; val my = at[1]; var px = 0f; var py = 0f; var ax = 0f; var ay = 0f
        for (i in 0..20) { val t = i * TAU / 20; see(x + cos(t) * r, 0f, z + sin(t) * r); val nx = at[0]; val ny = at[1]; see(x + cos(t) * r * 0.4f, 0f, z + sin(t) * r * 0.4f); val bx = at[0]; val by = at[1]; if (i > 0) { q(mx, my, mx, my, bx, by, ax, ay, a, b); q(ax, ay, bx, by, nx, ny, px, py, b, none) }; px = nx; py = ny; ax = bx; ay = by }
    }
    /** A shaft of light: brightest along its middle, and fading away along its length. */
    private fun shaft(ax: Float, ay: Float, bx: Float, by: Float, r0: Float, r1: Float, c: Int, on: Float) {
        val d = hypot(bx - ax, by - ay) + 1e-3f; val x = -(by - ay) / d; val y = (bx - ax) / d; val none = c and 0xFFFFFF; pour(); n = 0
        for (i in 0..3) { val t = i / 4f; val v = (i + 1) / 4f; val a = fade(c, on * (1 - t) * (1 - t)); val b = fade(c, on * (1 - v) * (1 - v)); val px = mixed(ax, bx, t); val py = mixed(ay, by, t); val qx = mixed(ax, bx, v); val qy = mixed(ay, by, v); val p0 = mixed(r0, r1, t); val p1 = mixed(r0, r1, v)
            for (z in intArrayOf(-1, 1)) { tri(px, py, qx, qy, qx + x * p1 * z, qy + y * p1 * z, a, b, none); tri(px, py, qx + x * p1 * z, qy + y * p1 * z, px + x * p0 * z, py + y * p0 * z, a, none, none) } }
        paint()
    }
    private fun streak(ax: Float, ay: Float, bx: Float, by: Float, r: Float, c: Int, on: Float) {
        // Pointed at both ends, widest just behind its head
        val d = hypot(bx - ax, by - ay) + 1e-3f; val x = -(by - ay) / d; val y = (bx - ax) / d; val a = fade(blend(c, -1, 0.65f), on); val none = c and 0xFFFFFF; val g = fade(c, on * 0.55f); val mx = mixed(ax, bx, 0.18f); val my = mixed(ay, by, 0.18f)
        for (s in intArrayOf(-1, 1)) { q(ax, ay, mx, my, mx + x * r * 2.4f * s, my + y * r * 2.4f * s, ax, ay, g, none); q(mx, my, bx, by, bx, by, mx + x * r * 2.4f * s, my + y * r * 2.4f * s, g, none) }
        val t = r * 0.62f; q(mx - x * t, my - y * t, mx + x * t, my + y * t, ax, ay, ax, ay, a, a); q(mx - x * t, my - y * t, mx + x * t, my + y * t, bx, by, bx, by, a, none)
    }

    private fun flying(back: Boolean) {
        light = true
        for (x in motes) {
            if ((x.z < -0.2f) != back) continue
            val on = (1 - x.age / x.life).let { it * (2 - it) }; see(x.x, x.y, x.z); val sx = at[0]; val sy = at[1]; val k = at[2] * u
            when (x.kind) {
                0 -> { val tail = min(0.050f, x.age * 0.7f); see(x.x - x.vx * tail, x.y - x.vy * tail, x.z - x.vz * tail); streak(sx, sy, at[0], at[1], max(0.8f, x.size * k), x.c, on); if (x.y < 0.7f) { see(x.x, -x.y, x.z); glow(at[0], at[1], x.size * k * 4, x.c, 0.22f * on) } }
                1 -> { val a = x.turn + x.age * 9f; val f = cos(x.age * 11f + x.turn); val r = x.size * k; val lit = 0.35f + 0.65f * abs(f); val px = cos(a) * r; val py = sin(a) * r; val ox = -sin(a) * r * 0.55f * f; val oy = cos(a) * r * 0.55f * f; q(sx + px, sy + py, sx + ox, sy + oy, sx - px * 0.7f, sy - py * 0.7f, sx - ox, sy - oy, fade(blend(x.c, -1, 0.7f * lit), on * lit), fade(x.c, on * lit * 0.6f)) }
                else -> { val f = 0.6f + 0.4f * sin(x.age * 17f + x.turn); glow(sx, sy, x.size * k * 4.2f, x.c, 0.55f * on * f); glow(sx, sy, x.size * k * 1.3f, blend(x.c, -1, 0.7f), on * f) }
            }
        }
        pour()
        // Fireflies wander all the time, and leaves come down slowly
        for (i in 0 until 20) { val z = -3.4f + 6.0f * fract(i * 0.618f); if ((z < -0.2f) != back) continue; val x = (fract(i * 0.377f) - 0.5f) * 6.4f + 0.4f * sin(clock * 0.5f + i * 2f); val y = 0.35f + 3.2f * fract(i * 0.733f) + 0.25f * sin(clock * 0.8f + i); val on = max(0f, sin(clock * 1.4f + i * 1.7f)) * (0.35f + 0.5f * m.level(fract(i * 0.29f))); see(x, y, z); glow(at[0], at[1], u * 0.10f * at[2], tone(fract(i * 0.21f)), on); glow(at[0], at[1], u * 0.022f * at[2], -1, on) }
        light = false
        for (i in 0 until 12) {
            val z = -2.6f + 5.4f * fract(i * 0.618f + 0.2f); if ((z < -0.2f) != back) continue; val q = fract(clock * (0.055f + 0.02f * fract(i * 0.37f)) + i * 0.29f); val y = 5.4f * (1 - q) - 0.2f; val x = (fract(i * 0.733f) - 0.5f) * 5.6f + 0.5f * sin(clock * 0.9f + i * 2.1f); val f = cos(clock * 1.9f + i); val on = smooth(q * 8) * smooth((y + 0.1f) * 3)
            see(x, y, z); val c = tone(fract(i * 0.31f)); val r = 0.115f * u * at[2]; val a = 0.6f * sin(clock * 1.1f + i * 1.3f) + 0.5f; oval(at[0], at[1], r, max(r * 0.10f, r * 0.30f * abs(f)), a, fade(blend(blend(DARK, c, 0.65f), -1, 0.25f * max(0f, f)), on), fade(blend(DARK, c, 0.38f), on), 0f)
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
        var a = r.a; var t = 0f
        for (k in 0..7) {
            val b = r.past[k]; val t1 = r.since[k] + m.dt; if (t1 > 0.17f) break
            if (abs(a - b) > 0.004f) for (j in 0 until 5) {
                fun strength(q: Float): Float { val o = max(0f, 1 - mixed(t, t1, q) / 0.17f); return o * o * (3 - 2 * o) }
                val o0 = strength(j / 5f); val o1 = strength((j + 1) / 5f); val none = c and 0xFFFFFF; val pale = blend(c, -1, 0.35f); pose(mixed(a, b, j / 5f)); end(0.55f); val ax = at[0]; val ay = at[1]; end(1.25f); val bx = at[0]; val by = at[1]; end(1.52f); val dx = at[0]; val dy = at[1]
                pose(mixed(a, b, (j + 1) / 5f)); end(0.55f); val ex = at[0]; val ey = at[1]; end(1.25f); val fx = at[0]; val fy = at[1]; end(1.52f); val gx = at[0]; val gy = at[1]
                val m0 = fade(c, 0.34f * o0); val m1 = fade(c, 0.34f * o1); val e0 = fade(pale, 0.60f * o0); val e1 = fade(pale, 0.60f * o1)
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
        for (i in 0 until 72) { val a = -TAU / 4 + (i - 35.5f) * TAU / 72; val l = m.level(abs(i - 35.5f) / 36f); val r0 = r * 1.08f; val r1 = r0 + u * (0.03f + 0.62f * l); bar(mx + cos(a) * r0, my + sin(a) * r0, mx + cos(a) * r1, my + sin(a) * r1, u * 0.030f, fade(tone(abs(i - 35.5f) / 36f), 0.30f + 0.6f * l)) }
        // Beams that sway above the grove
        for (i in 0 until 4) { val s = if (i % 2 == 0) -1 else 1; val c = tone(i / 3f); val l = m.level(0.1f + i * 0.25f); val a = s * (0.30f + 0.22f * (i / 2)) + 0.26f * sin(clock * (0.5f + 0.11f * i) + i * 1.9f); see(-s * (1.2f + 1.5f * (i / 2)), 0.2f, -4.4f); val x = at[0]; val y = at[1]; val len = u * 7f; val dx = sin(a) * len; val dy = -cos(a) * len; val r1 = u * 0.9f; val on = 0.10f + 0.30f * l * l + 0.12f * m.kick
            shaft(x, y, x + dx, y + dy, u * 0.10f, r1, c, on * 1.25f) }
        pour(); light = false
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
        for (v in stalks) { see(v[0], 0f, v[1]); val x = at[0]; val y = at[1]; val k = at[2] * u; val l = m.level(v[4] * 0.95f); val r = v[2] * k * 1.2f; val b = tone(v[4]); shaft(x, y, x, y + k * (0.5f + 1.5f * l), r, r * 2.2f, b, 0.12f + 0.40f * l) }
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
