package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/* What the big scenes share: lights, sparks, a view into space, and a planner that knows the next beats. */

/** Something that has to happen on a beat. [n] counts them, and [due] is in seconds from now. */
class Cue(val n: Int, var due: Float) { var sure = false; var done = false; var age = 0f; var a = 0f; var b = 0f }

/** Plans [ahead] seconds of beats. [Mood.soon] tells of each one a moment before it is heard; the ones after that are guessed from the tempo and corrected on the way. */
class Tempo(private val ahead: Float) {
    val cues = ArrayList<Cue>()
    /** Seconds from one beat to the next. */
    var gap = 0.5f
        private set
    private val steps = FloatArray(7); private var have = 0; private var since = 9f; private var count = 0
    val quiet get() = since > 2.5f

    /** Moves on by [dt] and hands every beat to [now] when it arrives. */
    fun step(dt: Float, soon: Float, now: (Cue) -> Unit) {
        since += dt; for (c in cues) { c.due -= dt; c.age += dt }
        if (soon >= 0) {
            if (since < 1.6f) { System.arraycopy(steps, 0, steps, 1, steps.size - 1); steps[0] = since; have = min(steps.size, have + 1); val a = steps.copyOf(have); a.sort(); var g = a[have / 2]; while (g < 0.33f) g *= 2; while (g > 0.95f) g /= 2; gap = g } else have = 0
            since = 0f; var best: Cue? = null
            for (c in cues) if (!c.sure && !c.done && abs(c.due - soon) < gap * 0.45f && (best == null || abs(c.due - soon) < abs(best.due - soon))) best = c
            if (best != null) { val off = soon - best.due; val at = best.due; for (c in cues) if (!c.sure && !c.done) { if (c === best) { c.due = soon; c.sure = true } else if (c.due > at) c.due += off * 0.6f } }
            else if (cues.none { !it.done && abs(it.due - soon) < 0.2f }) cues += Cue(count++, soon).also { it.sure = true }
        }
        if (have >= 2 && since < gap * 2.6f) while (cues.size < 24) {
            var last = -1f; for (c in cues) if (!c.done) last = max(last, c.due); if (last < 0.05f) last = max(0.05f, gap - since)
            if (last + gap > ahead) break; cues += Cue(count++, last + gap)
        }
        if (since > 2.5f) { have = 0; cues.removeAll { !it.sure && !it.done && it.due > 0.5f } }
        for (c in cues) if (!c.done && c.due <= 0) { c.done = true; now(c) }
        cues.removeAll { it.done && it.due < -1.5f }
    }
}

abstract class Space : Figures() {
    /** Whether light adds up where shapes overlap. Whatever is waiting is drawn first, so many small shapes go out together. */
    protected var light = false
        set(v) { if (field != v) { pour(); field = v }; e.add = v }
    protected fun bar(ax: Float, ay: Float, bx: Float, by: Float, wide: Float, c: Int) {
        val d = hypot(bx - ax, by - ay) + 1e-3f; val r = wide * 0.7f + 0.5f; val x = -(by - ay) / d * r; val y = (bx - ax) / d * r; val none = c and 0xFFFFFF
        q(ax, ay, bx, by, bx + x, by + y, ax + x, ay + y, c, none); q(ax, ay, bx, by, bx - x, by - y, ax - x, ay - y, c, none)
    }

    override fun glow(x: Float, y: Float, r: Float, c: Int, on: Float) {
        if (on < 0.004f || x < -r || y < -r || x > w + r || y > h + r) return
        val none = c and 0xFFFFFF; val a = fade(c, on); val b = fade(c, on * 0.36f); val k = if (r > 60) 26 else if (r > 9) 12 else 7; var px = x + r; var py = y
        for (i in 1..k) { val t = i * TAU / k; val nx = x + cos(t) * r; val ny = y + sin(t) * r; q(x, y, x, y, mixed(x, nx, 0.40f), mixed(y, ny, 0.40f), mixed(x, px, 0.40f), mixed(y, py, 0.40f), a, b); q(mixed(x, px, 0.40f), mixed(y, py, 0.40f), mixed(x, nx, 0.40f), mixed(y, ny, 0.40f), nx, ny, px, py, b, none); px = nx; py = ny }
    }
    /** A shaft of light: brightest along its middle, and fading away along its length. */
    protected fun shaft(ax: Float, ay: Float, bx: Float, by: Float, r0: Float, r1: Float, c: Int, on: Float) {
        val d = hypot(bx - ax, by - ay) + 1e-3f; val x = -(by - ay) / d; val y = (bx - ax) / d; val none = c and 0xFFFFFF; pour(); n = 0
        for (i in 0..3) { val t = i / 4f; val v = (i + 1) / 4f; val a = fade(c, on * (1 - t) * (1 - t)); val b = fade(c, on * (1 - v) * (1 - v)); val px = mixed(ax, bx, t); val py = mixed(ay, by, t); val qx = mixed(ax, bx, v); val qy = mixed(ay, by, v); val p0 = mixed(r0, r1, t); val p1 = mixed(r0, r1, v)
            for (z in intArrayOf(-1, 1)) { tri(px, py, qx, qy, qx + x * p1 * z, qy + y * p1 * z, a, b, none); tri(px, py, qx + x * p1 * z, qy + y * p1 * z, px + x * p0 * z, py + y * p0 * z, a, none, none) } }
        paint()
    }
    protected fun streak(ax: Float, ay: Float, bx: Float, by: Float, r: Float, c: Int, on: Float) {
        // Pointed at both ends, widest just behind its head
        val d = hypot(bx - ax, by - ay) + 1e-3f; val x = -(by - ay) / d; val y = (bx - ax) / d; val a = fade(blend(c, -1, 0.65f), on); val none = c and 0xFFFFFF; val g = fade(c, on * 0.55f); val mx = mixed(ax, bx, 0.18f); val my = mixed(ay, by, 0.18f)
        for (s in intArrayOf(-1, 1)) { q(ax, ay, mx, my, mx + x * r * 2.4f * s, my + y * r * 2.4f * s, ax, ay, g, none); q(mx, my, bx, by, bx, by, mx + x * r * 2.4f * s, my + y * r * 2.4f * s, g, none) }
        val t = r * 0.62f; q(mx - x * t, my - y * t, mx + x * t, my + y * t, ax, ay, ax, ay, a, a); q(mx - x * t, my - y * t, mx + x * t, my + y * t, bx, by, bx, by, a, none)
    }

    // ---- A view into space: x to the right, y up, z towards us, turned by [turnTo] and seen from [eye] units away

    protected val at = FloatArray(3)
    private var ca = 1f; private var sa = 0f; private var cb = 1f; private var sb = 0f
    protected var eye = 6f; protected var unit = 100f; protected var midX = 0f; protected var midY = 0f
    protected fun turnTo(round: Float, down: Float) { ca = cos(round); sa = sin(round); cb = cos(down); sb = sin(down) }
    /** Gives the place on the screen, and how much bigger things look there than at the middle. */
    protected fun space(x: Float, y: Float, z: Float): FloatArray {
        val x1 = x * ca + z * sa; val z1 = -x * sa + z * ca; val y1 = y * cb - z1 * sb; val z2 = y * sb + z1 * cb; val k = eye / max(0.25f, eye - z2)
        at[0] = midX + x1 * k * unit; at[1] = midY - y1 * k * unit; at[2] = k; return at
    }
    protected fun put(x: Float, y: Float, z: Float) { space(x, y, z); p(at[0], at[1]) }

    // A line whose colour changes along the way
    protected val tx = FloatArray(700); protected val ty = FloatArray(700); protected val tc = IntArray(700)
    protected fun thread(k: Int, wide: Float) {
        n = 0; for (i in 0 until k) p(tx[i], ty[i]); sideways(false); n = 0; val r = wide * 0.7f + 0.6f
        for (i in 0 until k - 1) {
            val a = tc[i]; val b = tc[i + 1]; if ((a ushr 24) + (b ushr 24) < 3) continue; val x = tx[i]; val y = ty[i]; val x1 = tx[i + 1]; val y1 = ty[i + 1]
            if ((x < 0 && x1 < 0) || (y < 0 && y1 < 0) || (x > w && x1 > w) || (y > h && y1 > h)) continue
            val c = (a ushr 1 and 0x7F7F7F7F) + (b ushr 1 and 0x7F7F7F7F); val none = c and 0xFFFFFF
            q(x, y, x1, y1, x1 + nx[i + 1] * r, y1 + ny[i + 1] * r, x + nx[i] * r, y + ny[i] * r, c, none); q(x, y, x1, y1, x1 - nx[i + 1] * r, y1 - ny[i + 1] * r, x - nx[i] * r, y - ny[i] * r, c, none)
        }
    }

    protected fun words(t: String, x: Float, y: Float, tall: Float, c: Int, lean: Boolean = false) { pour(); if (tall > 3f && x > -tall * 9 && x < w + tall * 9 && y > -tall && y < h + tall) e.words(t, seenX(x), seenY(y), tall, c, lean) }
}
