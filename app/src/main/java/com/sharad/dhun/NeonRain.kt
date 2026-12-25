package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* "Neon rain": a dancer with headphones on a wet street at night. Only geometry and timing, so it can be tested and previewed off a phone. */

/** What the scene is drawn with. Points are x, y pairs. */
interface Pen {
    fun fill(p: FloatArray, n: Int, argb: Int)
    fun line(p: FloatArray, n: Int, width: Float, argb: Int)
    /** A soft spot of light, added to what is underneath. */
    fun glow(x: Float, y: Float, rx: Float, ry: Float, argb: Int)
    fun fade(x: Float, y: Float, w: Float, h: Float, top: Int, bottom: Int)
}

/** Angles in degrees: 0 hangs down, 90 points outwards, 180 points up. Lengths are parts of her height. */
class Pose(
    val hip: Float = 0f, val drop: Float = 0f, val lean: Float = 0f, val chest: Float = 0f, val head: Float = 0f, val turn: Float = 0f,
    val la: Float = 20f, val lf: Float = 35f, val ra: Float = 20f, val rf: Float = 35f, val lx: Float = -0.075f, val rx: Float = 0.075f, val ly: Float = 0f, val ry: Float = 0f,
) {
    fun mirror() = Pose(-hip, drop, -lean, -chest, -head, -turn, ra, rf, la, lf, -rx, -lx, ry, ly)
    fun to(o: Pose, t: Float): Pose {
        fun m(a: Float, b: Float) = a + (b - a) * t
        val up = 0.05f * 4 * t * (1 - t)
        return Pose(m(hip, o.hip), m(drop, o.drop), m(lean, o.lean), m(chest, o.chest), m(head, o.head), m(turn, o.turn), m(la, o.la), m(lf, o.lf), m(ra, o.ra), m(rf, o.rf),
            m(lx, o.lx), m(rx, o.rx), m(ly, o.ly) + (if (abs(lx - o.lx) > 0.02f) up else 0f), m(ry, o.ry) + (if (abs(rx - o.rx) > 0.02f) up else 0f))
    }
}

private val sway = Pose(hip = -0.04f, drop = 0.028f, lean = 5f, chest = -7f, head = 8f, turn = -14f, la = 38f, lf = 118f, ra = 26f, rf = -42f, lx = -0.085f, rx = 0.08f)
private val high = Pose(hip = -0.045f, drop = 0.02f, lean = 7f, chest = -10f, head = -9f, turn = 10f, la = 148f, lf = 196f, ra = 158f, rf = 142f, lx = -0.08f, rx = 0.09f)
private val step = Pose(hip = -0.10f, drop = 0.045f, lean = -5f, chest = 6f, head = -6f, turn = -22f, la = 84f, lf = 62f, ra = 70f, rf = 128f, lx = -0.20f, rx = 0.02f)
private val strike = Pose(hip = 0.055f, drop = 0.018f, lean = -8f, chest = 11f, head = 10f, turn = 20f, la = 168f, lf = 152f, ra = 52f, rf = -48f, lx = -0.10f, rx = 0.07f)
private val low = Pose(hip = 0f, drop = 0.085f, lean = 0f, chest = 4f, head = 0f, turn = -8f, la = 62f, lf = 146f, ra = 62f, rf = 146f, lx = -0.13f, rx = 0.13f)
private val tuck = Pose(drop = 0.005f, la = 34f, lf = -62f, ra = 34f, rf = -62f, lx = -0.035f, rx = 0.035f)

private fun Pose.turned(by: Float) = Pose(hip, drop, lean, chest, head, turn + by, la, lf, ra, rf, lx, rx, ly, ry)

/** Sixteen beats, one pose on each. */
private val routine: List<Pose> = listOf(
    sway, sway.mirror(), sway, sway.mirror(), high, high.mirror(), high, high.mirror(),
    step, sway.mirror(), step.mirror(), sway, tuck.turned(180f), Pose(la = 96f, lf = 88f, ra = 96f, rf = 88f, drop = 0.02f).turned(360f), low.turned(360f), strike.turned(360f),
)

/** The pose at a moment, counted in beats. She reaches each pose a little before the beat and settles into it. */
fun poseAt(beats: Float): Pose {
    val i = floor(beats).toInt()
    val t = beats - i
    val a = routine[i.mod(16)]
    var b = routine[(i + 1).mod(16)]
    if (i.mod(16) == 15) b = b.turned(360f)
    val e = (t / 0.86f).coerceAtMost(1f)
    val s = e * e * (3 - 2 * e)
    val p = a.to(b, s)
    val bounce = 0.02f * sin(PI.toFloat() * t).let { it * it }
    return Pose(p.hip, p.drop + 0.012f - bounce * 0.6f, p.lean, p.chest, p.head + 3 * sin(PI.toFloat() * 2 * t), p.turn, p.la, p.lf, p.ra, p.rf, p.lx, p.rx, p.ly, p.ry)
}

private fun mixed(a: Int, b: Int, t: Float): Int {
    fun c(s: Int) = (((a ushr s) and 255) + (((b ushr s) and 255) - ((a ushr s) and 255)) * t.coerceIn(0f, 1f)).roundToInt() shl s
    return c(24) or c(16) or c(8) or c(0)
}
private fun Int.at(alpha: Float): Int = (this and 0xFFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24)
private fun rnd(i: Int, j: Int = 0): Float { val x = sin(i * 127.1f + j * 311.7f) * 43758.547f; return x - floor(x) }

private const val INK = 0xFF0B0C1E.toInt()

class Dancer {
    /** Beats danced so far. */
    var beats = 0f; private set
    private var pace = 1.9f
    private var since = 0f
    private val hx = FloatArray(12); private val hy = FloatArray(12)
    private val vx = FloatArray(12); private val vy = FloatArray(12)
    private var hung = false
    private var swing = 0f

    /** Keeps dancing at the pace of the music: a beat that comes early or late pulls the steps towards it. */
    fun step(dt: Float, playing: Boolean, beat: Boolean, speed: Float = 1f) {
        since += dt
        if (beat) {
            if (since in 0.3f..1.1f) pace += (1 / since - pace) * 0.12f
            since = 0f
            val off = beats - beats.roundToInt()
            beats -= off * 0.3f
        }
        swing += ((if (playing) 1f else 0f) - swing) * min(1f, dt * 3)
        beats += dt * pace.coerceIn(1.3f, 2.4f) * speed * swing
        hair(dt)
    }

    private fun hair(dt: Float) {
        val j = joints(poseAt(beats))
        val ax = j[HX] - 0.052f * sin(j[TURN]) - 0.012f; val ay = j[HY] - 0.042f
        if (!hung) { for (i in hx.indices) { hx[i] = ax; hy[i] = ay + i * 0.034f }; hung = true }
        val h = min(dt, 0.033f)
        for (i in 1 until hx.size) {
            val nx = hx[i] + (hx[i] - vx[i].let { if (it == 0f) hx[i] else it }) * 0.94f; val ny = hy[i] + (hy[i] - vy[i].let { if (it == 0f) hy[i] else it }) * 0.94f + 1.9f * h * h
            vx[i] = hx[i]; vy[i] = hy[i]; hx[i] = nx; hy[i] = ny
        }
        hx[0] = ax; hy[0] = ay
        repeat(5) {
            for (i in 1 until hx.size) {
                val dx = hx[i] - hx[i - 1]; val dy = hy[i] - hy[i - 1]; val d = hypot(dx, dy).coerceAtLeast(1e-4f); val k = (d - 0.034f) / d
                if (i == 1) { hx[1] -= dx * k; hy[1] -= dy * k } else { hx[i] -= dx * k * 0.5f; hy[i] -= dy * k * 0.5f; hx[i - 1] += dx * k * 0.5f; hy[i - 1] += dy * k * 0.5f }
            }
        }
    }

    // Everything below is measured in her heights, with the floor at 0 and up being negative.
    private fun joints(p: Pose): FloatArray {
        val o = FloatArray(35)
        fun set(k: Int, x: Float, y: Float) { o[k] = x; o[k + 1] = y }
        val th = p.turn * PI.toFloat() / 180
        val face = cos(th)
        val px = p.hip; val py = -0.525f + p.drop * 0.9f
        fun rad(d: Float) = d * PI.toFloat() / 180
        // Spine: pelvis, waist, chest top, each leaning by its own amount
        val wx = px + 0.115f * sin(rad(p.lean)); val wy = py - 0.115f * cos(rad(p.lean))
        val cx = wx + 0.175f * sin(rad(p.chest)); val cy = wy - 0.175f * cos(rad(p.chest))
        val nx = cx + 0.046f * sin(rad(p.chest + p.head)); val ny = cy - 0.046f * cos(rad(p.chest + p.head))
        val hx = nx + 0.066f * sin(rad(p.chest * 0.5f + p.head)); val hy = ny - 0.066f * cos(rad(p.chest * 0.5f + p.head))
        set(PX, px, py); set(WX, wx, wy); set(CX, cx, cy); set(NX, nx, ny); set(HX, hx, hy)
        val sw = 0.074f * face; val sa = rad(p.chest)
        for (side in 0..1) {
            val s = if (side == 0) -1f else 1f
            val sx = cx + s * sw * cos(sa); val sy = cy + 0.016f + s * sw * sin(sa)
            val a = rad(if (side == 0) p.la else p.ra); val f = rad(if (side == 0) p.lf else p.rf)
            // Seen from the side, arms held out to the side look shorter
            val wide = s * (if (abs(face) < 0.35f) 0.35f * (if (face < 0) -1 else 1) else face)
            val ex = sx + 0.15f * sin(a) * wide; val ey = sy + 0.15f * cos(a)
            val qx = ex + 0.14f * sin(f) * wide; val qy = ey + 0.14f * cos(f)
            val k = if (side == 0) LS else RS
            set(k, sx, sy); set(k + 2, ex, ey); set(k + 4, qx, qy)
            val hipx = px + s * 0.043f * face
            val fx = (if (side == 0) p.lx else p.rx) * (0.35f + 0.65f * abs(face)) * (if (face < 0) -1 else 1); val fy = -0.045f - (if (side == 0) p.ly else p.ry)
            // The knee goes wherever thigh and shin meet, bending outwards
            var dx = fx - hipx; var dy = fy - (py + 0.02f)
            val d = min(hypot(dx, dy), 0.4745f); val l = hypot(dx, dy).coerceAtLeast(1e-4f); dx /= l; dy /= l
            val up = d / 2 + (0.24f * 0.24f - 0.235f * 0.235f) / (2 * d); val out = sqrt(max(0f, 0.24f * 0.24f - up * up))
            val knee = s * (if (face < 0) -1 else 1)
            val g = if (side == 0) LH else RH
            set(g, hipx, py + 0.02f); set(g + 2, hipx + dx * up + dy * out * knee * 0.5f, py + 0.02f + dy * up - dx * out * knee * 0.5f); set(g + 4, fx, fy)
        }
        o[TURN] = th
        return o
    }

    private val buf = FloatArray(900)
    private var pen: Pen? = null
    private var ox = 0f; private var oy = 0f; private var u = 1f
    private var warm = 0; private var cool = 0; private var rim = 0f

    /** A shape in body lengths, lit from both sides: the two coloured copies peep out from behind the dark one. */
    private fun part(pts: FloatArray, n: Int, argb: Int, light: Float = 1f) {
        val e = pen!!
        if (light > 0) {
            for (i in 0 until n) { buf[i * 2] = ox + pts[i * 2] * u - rim * light; buf[i * 2 + 1] = oy + pts[i * 2 + 1] * u - rim * 0.25f }
            e.fill(buf, n, warm)
            for (i in 0 until n) buf[i * 2] = ox + pts[i * 2] * u + rim * light
            e.fill(buf, n, cool)
        }
        for (i in 0 until n) { buf[i * 2] = ox + pts[i * 2] * u; buf[i * 2 + 1] = oy + pts[i * 2 + 1] * u }
        e.fill(buf, n, argb)
    }

    /** A limb: a smooth outline through points with a thickness at each. */
    private fun limb(p: FloatArray, r: FloatArray): FloatArray {
        val n = r.size; val per = if (n > 4) 4 else 8; val fine = (n - 1) * per + 1
        val x = FloatArray(fine); val y = FloatArray(fine); val w = FloatArray(fine)
        for (i in 0 until fine) {
            val k = min(i / per, n - 2); val t = (i - k * per) / per.toFloat()
            fun s(a: (Int) -> Float): Float { val p0 = a(max(0, k - 1)); val p1 = a(k); val p2 = a(k + 1); val p3 = a(min(n - 1, k + 2)); return 0.5f * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t) }
            // Joints keep some of their corner: half way between a curve and a straight line
            x[i] = 0.72f * s { p[it * 2] } + 0.28f * (p[k * 2] + (p[k * 2 + 2] - p[k * 2]) * t); y[i] = 0.72f * s { p[it * 2 + 1] } + 0.28f * (p[k * 2 + 1] + (p[k * 2 + 3] - p[k * 2 + 1]) * t); w[i] = s { r[it] }
        }
        val cap = 9
        val out = FloatArray((fine * 2 + cap * 2) * 2); var q = 0
        fun dir(i: Int): Pair<Float, Float> { val a = max(0, i - 1); val b = min(fine - 1, i + 1); val dx = x[b] - x[a]; val dy = y[b] - y[a]; val l = hypot(dx, dy).coerceAtLeast(1e-5f); return dx / l to dy / l }
        for (i in 0 until fine) { val (dx, dy) = dir(i); out[q++] = x[i] - dy * w[i]; out[q++] = y[i] + dx * w[i] }
        run { val (dx, dy) = dir(fine - 1); for (k in 1..cap) { val a = PI.toFloat() * k / (cap + 1); val c = cos(a); val s = sin(a); out[q++] = x[fine - 1] + (-dy * c + dx * s) * w[fine - 1]; out[q++] = y[fine - 1] + (dx * c + dy * s) * w[fine - 1] } }
        for (i in fine - 1 downTo 0) { val (dx, dy) = dir(i); out[q++] = x[i] + dy * w[i]; out[q++] = y[i] - dx * w[i] }
        run { val (dx, dy) = dir(0); for (k in 1..cap) { val a = PI.toFloat() * k / (cap + 1); val c = cos(a); val s = sin(a); out[q++] = x[0] + (dy * c - dx * s) * w[0]; out[q++] = y[0] + (-dx * c - dy * s) * w[0] } }
        return out
    }
    private fun part(l: FloatArray, argb: Int, light: Float = 1f) = part(l, l.size / 2, argb, light)

    private fun oval(cx: Float, cy: Float, rx: Float, ry: Float, tilt: Float, chin: Float = 0f): FloatArray {
        val n = 48; val o = FloatArray(n * 2); val c = cos(tilt); val s = sin(tilt)
        for (i in 0 until n) { val a = 2 * PI.toFloat() * i / n; val y0 = sin(a); val x = cos(a) * rx * (1 - chin * max(0f, y0) * max(0f, y0)); val y = y0 * ry; o[i * 2] = cx + x * c - y * s; o[i * 2 + 1] = cy + x * s + y * c }
        return o
    }

    private fun stroke(vararg p: Float, width: Float, argb: Int) { for (i in 0 until p.size / 2) { buf[i * 2] = ox + p[i * 2] * u; buf[i * 2 + 1] = oy + p[i * 2 + 1] * u }; pen!!.line(buf, p.size / 2, width * u, argb) }

    /** Draws her standing at [x], [y] and [size] tall. [bass] from 0 to 1 brightens the lights in her clothes. */
    fun draw(e: Pen, x: Float, y: Float, size: Float, colours: IntArray, bass: Float) {
        pen = e; ox = x; oy = y; u = size
        rim = max(1.2f, size * 0.0042f)
        warm = colours[1]; cool = colours[0]
        val j = joints(poseAt(beats))
        val face = cos(j[TURN]); val aside = sin(j[TURN]); val front = face > 0
        val lit = mixed(colours[2], 0xFFFFFFFF.toInt(), 0.25f + 0.5f * bass)
        val coat = mixed(mixed(INK, colours[0], 0.13f), 0xFFFFFFFF.toInt(), 0.05f); val cloth = mixed(INK, colours[1], 0.05f); val hairC = mixed(INK, colours[1], 0.30f)
        val skin = mixed(mixed(0xFFD9A48C.toInt(), colours[1], 0.16f), INK, 0.10f)
        val slim = sqrt(face * face + 0.42f * aside * aside)

        fun tail() { val p = FloatArray(24) { i -> if (i % 2 == 0) hx[i / 2] else hy[i / 2] }; part(limb(p, FloatArray(12) { i -> 0.015f + 0.026f * sin(PI.toFloat() * min(1f, (i + 1.5f) / 9f)) * (1 - i / 16f) - i * 0.0008f }), hairC, 0.8f); for (q in 0..1) { val z = FloatArray(20) { i -> if (i % 2 == 0) hx[i / 2 + 1] + (q - 0.5f) * 0.018f else hy[i / 2 + 1] }; stroke(*z, width = 0.0028f, argb = (if (q == 0) warm else cool).at(0.55f)) } }
        fun leg(k: Int) {
            val a = floatArrayOf(j[k], j[k + 1], j[k + 2], j[k + 3], j[k + 4], j[k + 5])
            // Shoe first, so the wide trouser leg falls over it
            val s = (if (k == LH) -1f else 1f) * face + aside * 0.9f
            val fx = j[k + 4]; val fy = j[k + 5]
            val toe = 0.05f * s.coerceIn(-1f, 1f)
            val shoe = limb(floatArrayOf(fx - toe * 0.35f, fy + 0.02f, fx + toe, fy + 0.027f), floatArrayOf(0.021f, 0.016f))
            part(shoe, mixed(INK, 0xFFFFFFFF.toInt(), 0.16f))
            stroke(fx - toe * 0.75f, fy + 0.043f, fx + toe * 1.3f, fy + 0.043f, width = 0.007f, argb = lit)
            part(limb(a, floatArrayOf(0.047f, 0.0305f, 0.033f)), cloth)
            // A strip of light down the outside of the leg
            val o = (if (k == LH) -1 else 1) * face
            if (abs(o) > 0.3f) stroke(a[0] + 0.034f * o, a[1] + 0.05f, a[2] + 0.021f * o, a[3], a[4] + 0.023f * o, a[5] - 0.012f, width = 0.0035f, argb = lit.at(0.45f + 0.5f * bass))
        }
        fun arm(k: Int) {
            val a = floatArrayOf(j[k], j[k + 1], j[k + 2], j[k + 3], j[k + 4], j[k + 5])
            val dx = (a[4] - a[2]) / 0.14f; val dy = (a[5] - a[3]) / 0.14f
            part(limb(floatArrayOf(a[4] - dx * 0.01f, a[5] - dy * 0.01f, a[4] + dx * 0.022f, a[5] + dy * 0.022f, a[4] + dx * 0.05f, a[5] + dy * 0.05f), floatArrayOf(0.0105f, 0.0135f, 0.0085f)), skin, 0.6f)
            part(limb(a, floatArrayOf(0.028f, 0.0245f, 0.0215f)), coat)
            // Joins the sleeve to the jacket
            part(oval(a[0] + (j[CX] - a[0]) * 0.30f, a[1] + 0.012f + (j[CY] + 0.03f - a[1]) * 0.2f, 0.032f * slim, 0.030f, 0f), coat, 0f)
            // Cuff
            stroke(a[4] - dy * 0.019f - dx * 0.012f, a[5] + dx * 0.019f - dy * 0.012f, a[4] + dy * 0.019f - dx * 0.012f, a[5] - dx * 0.019f - dy * 0.012f, width = 0.006f, argb = lit.at(0.6f + 0.4f * bass))
        }
        fun neck() = part(limb(floatArrayOf(j[CX], j[CY] + 0.004f, j[NX], j[NY] - 0.012f), floatArrayOf(0.018f, 0.0155f)), mixed(skin, INK, 0.38f), 0.4f)
        fun hips() = part(limb(floatArrayOf(j[PX], j[PY] - 0.002f, j[WX] + (j[PX] - j[WX]) * 0.35f, j[WY] + (j[PY] - j[WY]) * 0.35f), floatArrayOf(0.074f * slim + 0.004f, 0.050f * slim + 0.004f)), cloth)
        fun body() {
            val tx = j[CX] - j[WX]; val ty = j[CY] - j[WY]; val l = hypot(tx, ty); val rx = -ty / l; val ry = tx / l
            fun ring(px: Float, py: Float, w: Float) = floatArrayOf(px - rx * w * slim, py - ry * w * slim, px + rx * w * slim, py + ry * w * slim)
            // Fills in where the legs meet
            part(oval(j[PX], j[PY] + 0.002f, 0.050f * slim, 0.038f, 0f), cloth, 0f); part(oval(j[PX], j[PY] - 0.030f, 0.066f * slim, 0.032f, 0f), cloth, 0f)
            // A short loose jacket, wider at the hem than at the waist
            val hem = ring(j[WX] + (j[PX] - j[WX]) * 0.38f, j[WY] + (j[PY] - j[WY]) * 0.30f, 0.067f); val mid = ring(j[WX] + tx * 0.42f, j[WY] + ty * 0.42f, 0.066f); val top = ring(j[CX], j[CY] + 0.012f, 0.088f); val neck = ring(j[CX] + (j[NX] - j[CX]) * 0.45f, j[CY] + (j[NY] - j[CY]) * 0.62f, 0.026f)
            val corners = floatArrayOf(hem[0], hem[1], mid[0], mid[1], top[0], top[1], neck[0], neck[1], neck[2], neck[3], top[2], top[3], mid[2], mid[3], hem[2], hem[3])
            part(rounded(corners), coat)
            stroke(hem[0], hem[1], (hem[0] + hem[2]) / 2, (hem[1] + hem[3]) / 2 + 0.006f, hem[2], hem[3], width = 0.0065f, argb = lit.at(0.6f + 0.4f * bass))
            if (front) {
                // Zip and collar, sliding round as she turns
                val s = aside * 0.05f
                stroke(j[CX] + s * 0.5f, j[CY] - 0.012f, j[WX] + tx * 0.4f + s, j[WY] + ty * 0.4f, (hem[0] + hem[2]) / 2 + s, (hem[1] + hem[3]) / 2, width = 0.0032f, argb = lit.at(0.55f))
            } else {
                // A bright equaliser on her back
                for (i in -2..2) { val h = 0.018f + 0.045f * abs(sin(beats * 2.1f + i * 1.3f)) * (0.35f + bass); val bx = j[WX] + tx * 0.42f + rx * i * 0.018f * slim; val by = j[WY] + ty * 0.42f + 0.03f; stroke(bx, by, bx, by - h, width = 0.009f, argb = lit) }
            }
        }
        fun head() {
            val tilt = kotlin.math.atan2(j[HX] - j[NX], -(j[HY] - j[NY]))
            val c = cos(tilt); val s = sin(tilt); val hX = j[HX]; val hY = j[HY]
            fun at(x: Float, y: Float) = floatArrayOf(hX + x * c - y * s, hY + x * s + y * c)
            part(oval(hX - aside * 0.008f, hY - 0.009f, 0.057f, 0.063f, tilt), hairC)
            if (face > -0.25f) {
                val f = at(aside * 0.022f, 0.008f)
                part(oval(f[0], f[1], 0.043f * (0.74f + 0.26f * max(0f, face)), 0.054f, tilt, 0.40f), skin, 0f)
                // Eyes closed, lost in the music
                for (e0 in intArrayOf(-1, 1)) {
                    val ex = e0 * 0.0175f * max(0.25f, face) + aside * 0.034f
                    if (abs(ex - aside * 0.022f) > 0.036f) continue
                    val a = at(ex - 0.0085f, 0.007f); val b = at(ex, 0.0115f); val d = at(ex + 0.0085f, 0.007f)
                    stroke(a[0], a[1], b[0], b[1], d[0], d[1], width = 0.0028f, argb = INK)
                    val g = at(ex - 0.009f, -0.007f); val h = at(ex + 0.009f, -0.008f); stroke(g[0], g[1], h[0], h[1], width = 0.0022f, argb = hairC.at(0.8f))
                }
                val m1 = at(aside * 0.036f - 0.008f, 0.037f); val m2 = at(aside * 0.037f, 0.0395f); val m3 = at(aside * 0.036f + 0.008f, 0.036f)
                stroke(m1[0], m1[1], m2[0], m2[1], m3[0], m3[1], width = 0.0036f, argb = mixed(colours[1], INK, 0.35f))
                val n1 = at(aside * 0.044f, 0.012f); val n2 = at(aside * 0.046f + 0.003f, 0.0245f); stroke(n1[0], n1[1], n2[0], n2[1], width = 0.0018f, argb = mixed(skin, INK, 0.4f))
                for (e0 in intArrayOf(-1, 1)) { val a = at(e0 * 0.047f + aside * 0.012f, -0.02f); val b = at(e0 * 0.051f + aside * 0.012f, 0.025f); val d = at(e0 * 0.043f + aside * 0.010f, 0.066f); part(limb(floatArrayOf(a[0], a[1], b[0], b[1], d[0], d[1]), floatArrayOf(0.010f, 0.0095f, 0.002f)), hairC, 0.35f) }
                // Fringe swept to one side, with a strand by each cheek
                val fr = listOf(at(-0.05f, 0.014f), at(-0.046f, -0.03f), at(-0.02f, -0.062f), at(0.02f, -0.062f), at(0.046f, -0.03f), at(0.051f, 0.016f), at(0.043f + aside * 0.01f, -0.006f), at(0.024f + aside * 0.02f, -0.016f), at(-0.006f + aside * 0.022f, -0.013f), at(-0.03f + aside * 0.015f, 0.0f), at(-0.0405f + aside * 0.008f, 0.03f))
                part(rounded(FloatArray(fr.size * 2) { fr[it / 2][it % 2] }), hairC, 0f)
            }
            // Headphones
            val band = FloatArray(18); for (i in 0..8) { val a = PI.toFloat() * (1 + i / 8f); val q = at(cos(a) * 0.057f * max(0.3f, slim), sin(a) * 0.066f - 0.004f); band[i * 2] = q[0]; band[i * 2 + 1] = q[1] }
            stroke(*band, width = 0.009f, argb = mixed(INK, 0xFFFFFFFF.toInt(), 0.22f))
            for (e0 in intArrayOf(-1, 1)) {
                val q = at(e0 * 0.055f * face, 0.004f); val near = e0 * aside < 0.35f
                if (abs(face) < 0.5f && !near) continue
                val w = 0.011f + 0.014f * abs(aside)
                part(oval(q[0], q[1], w, 0.024f, tilt), mixed(INK, 0xFFFFFFFF.toInt(), 0.2f))
                pen!!.glow(ox + q[0] * u, oy + q[1] * u, 0.05f * u, 0.05f * u, lit.at(0.25f + 0.5f * bass))
                val z = oval(q[0], q[1], w * 0.55f, 0.013f, tilt); val r = FloatArray(z.size + 2) { z[it % z.size] }; stroke(*r, width = 0.004f, argb = lit)
            }
        }

        // Far things first. When she faces away, her hair hangs in front of her.
        val farArm = if (aside > 0) LS else RS; val nearArm = if (aside > 0) RS else LS
        val farLeg = if (aside > 0) LH else RH; val nearLeg = if (aside > 0) RH else LH
        if (front) tail()
        if (abs(aside) > 0.45f || !front) arm(farArm)
        hips(); leg(farLeg); leg(nearLeg); neck(); body()
        if (!(abs(aside) > 0.45f || !front)) arm(farArm)
        if (front) { head(); arm(nearArm) } else { arm(nearArm); head(); tail() }
        pen = null
    }

    /** Rounds off the corners of a closed outline. */
    private fun rounded(p: FloatArray): FloatArray {
        var a = p
        repeat(4) {
            val n = a.size / 2; val o = FloatArray(n * 4)
            for (i in 0 until n) { val x0 = a[i * 2]; val y0 = a[i * 2 + 1]; val k = (i + 1) % n; val x1 = a[k * 2]; val y1 = a[k * 2 + 1]; o[i * 4] = x0 * 0.8f + x1 * 0.2f; o[i * 4 + 1] = y0 * 0.8f + y1 * 0.2f; o[i * 4 + 2] = x0 * 0.2f + x1 * 0.8f; o[i * 4 + 3] = y0 * 0.2f + y1 * 0.8f }
            a = o
        }
        return a
    }

    /** Where her feet are, for the splashes: x and how far off the floor. */
    fun feet(): FloatArray { val j = joints(poseAt(beats)); return floatArrayOf(j[LH + 4], -j[LH + 5] - 0.045f, j[RH + 4], -j[RH + 5] - 0.045f) }

    /** Longest stretch between joints that should stay a fixed distance apart, for the tests. */
    fun limbs(at: Float): FloatArray { val j = joints(poseAt(at))
        fun d(a: Int, b: Int) = hypot(j[a] - j[b], j[a + 1] - j[b + 1])
        return floatArrayOf(d(LH, LH + 2), d(LH + 2, LH + 4), d(RH, RH + 2), d(RH + 2, RH + 4)) }

    private companion object { const val PX = 0; const val PY = 1; const val WX = 2; const val WY = 3; const val CX = 4; const val CY = 5; const val NX = 6; const val NY = 7; const val HX = 8; const val HY = 9; const val LS = 10; const val RS = 16; const val LH = 22; const val RH = 28; const val TURN = 34 }
}

/** The street she dances on. */
class Street(val w: Float, val h: Float) {
    private class Sign(val x: Float, val y: Float, val w: Float, val h: Float, val tone: Int, val band: Float, val marks: List<FloatArray>)

    val floor = h * (if (w > h) 0.86f else 0.80f)
    private val sky = h * (if (w > h) 0.60f else 0.60f)
    val size = min(h * (if (w > h) 0.76f else 0.60f), w * 1.2f)
    private val mid = w / 2
    private val signs = ArrayList<Sign>()
    private val p = FloatArray(64)

    init {
        // Signs in a made-up script, hung down both sides of the street and shrinking into the distance
        val k = min(w, h) / 100f
        for (side in intArrayOf(-1, 1)) for (i in 0 until 5) {
            val far = i / 5f + 0.05f * side
            val out = (w / 2) * (0.93f - 0.63f * far)
            val s = k * (1.2f - 0.85f * far)
            val tall = rnd(i, side + 5) > 0.35f
            val sw = s * (if (tall) 8f else 17f); val sh = s * (if (tall) 25f + 9 * rnd(i, 7) else 9f)
            val x = mid + side * (out - sw / 2); var y = h * (0.10f + 0.30f * far + 0.12f * rnd(i * 3 + side, 2)) + (if (i % 2 == 0) h * 0.12f * (1 - far) else 0f)
            if (signs.any { abs(it.x - x) < (it.w + sw) * 0.55f && y < it.y + it.h * 1.12f && it.y < y + sh * 1.12f }) y = signs.filter { abs(it.x - x) < (it.w + sw) * 0.55f }.maxOf { it.y + it.h } + s * 5
            if (y + sh > sky) continue
            val rows = if (tall) 3 else 1; val cols = if (tall) 1 else 3
            val marks = ArrayList<FloatArray>()
            for (r in 0 until rows) for (c in 0 until cols) {
                val cw = sw * 0.72f / cols; val ch = sh * 0.80f / rows; val x0 = x - sw * 0.36f + c * cw; val y0 = y + sh * 0.10f + r * ch
                fun px(v: Int) = x0 + cw * (0.14f + 0.36f * v)
                fun py(v: Int) = y0 + ch * (0.12f + 0.38f * v)
                repeat(3) { q -> val z = i * 31 + r * 7 + c * 5 + q + side * 13; val a = (rnd(z, 1) * 9).toInt(); val b = (a + 1 + (rnd(z, 2) * 7).toInt()) % 9; val d = (b + 1 + (rnd(z, 3) * 7).toInt()) % 9
                    marks += floatArrayOf(px(a % 3), py(a / 3), px(b % 3), py(a / 3), px(b % 3), py(b / 3)).let { if (q == 2) floatArrayOf(px(b % 3), py(b / 3), px(d % 3), py(d / 3)) else it } }
            }
            signs += Sign(x, y, sw, sh, (i + (if (side > 0) 1 else 0)) % 3, (i * 2 + (if (side > 0) 1 else 0)) / 10f, marks)
        }
        signs.sortBy { it.w * it.h }
    }

    private fun quad(e: Pen, x0: Float, y0: Float, x1: Float, y1: Float, argb: Int) { p[0] = x0; p[1] = y0; p[2] = x1; p[3] = y0; p[4] = x1; p[5] = y1; p[6] = x0; p[7] = y1; e.fill(p, 4, argb) }
    private fun line(e: Pen, x0: Float, y0: Float, x1: Float, y1: Float, wd: Float, argb: Int) { p[0] = x0; p[1] = y0; p[2] = x1; p[3] = y1; e.line(p, 2, wd, argb) }

    /** Everything that stays still. Drawn once and kept. */
    fun still(e: Pen, c: IntArray) {
        val k = min(w, h) / 100f
        val haze = mixed(mixed(INK, c[0], 0.42f), c[1], 0.22f)
        e.fade(0f, 0f, w, sky, 0xFF05060F.toInt(), haze)
        e.glow(mid, sky, w * 0.5f, h * 0.28f, mixed(c[0], c[1], 0.4f).at(0.5f))
        // Towers in the mist
        for (i in 0 until 9) { val x = mid + (i - 4) * w * 0.05f + w * 0.02f * rnd(i, 4); val t = sky - h * (0.10f + 0.22f * rnd(i, 9)); quad(e, x - w * 0.028f, t, x + w * 0.028f, sky, mixed(haze, INK, 0.30f + 0.2f * rnd(i, 3))); line(e, x, t, x, t - h * 0.02f * rnd(i, 6), k * 0.25f, mixed(haze, INK, 0.4f)) }
        // Buildings, far to near
        for (i in 6 downTo 0) for (side in intArrayOf(-1, 1)) {
            val far = i / 7f
            val inner = mid + side * (w / 2) * (0.90f - 0.72f * far); val outer = mid + side * w * 0.75f
            val top = h * (-0.05f + 0.42f * far - 0.08f * rnd(i, side + 3)); val foot = sky + (floor - sky) * (1 - far) * 0.55f
            val tone = mixed(INK, haze, 0.10f + 0.62f * far)
            quad(e, inner, top, outer, foot, tone)
            line(e, inner, top, inner, foot, k * 0.35f, mixed(tone, c[if (side < 0) 1 else 0], 0.35f))
            val cell = k * (4.6f - 3.4f * far); var y = top + cell; var r = 0
            while (y < foot - cell * 2.2f) {
                for (q in 0 until 7) { val z = rnd(i * 91 + r * 13 + q, side + 8); if (z < 0.36f) { val x = inner + side * (cell * 0.7f + q * cell * 1.25f); quad(e, x - cell * 0.36f, y, x + cell * 0.36f, y + cell * 0.62f, mixed(tone, if (z < 0.09f) 0xFFFFD9A0.toInt() else c[(z * 60).toInt() % 3], 0.16f + 0.42f * rnd(r, q + i))) } }
                y += cell * 1.45f; r++
            }
        }
        // Mist where the street meets the houses
        for (q in 0..4) e.glow(w * (0.1f + 0.2f * q), sky, w * 0.26f, h * 0.075f, mixed(haze, c[q % 2], 0.35f).at(0.55f))
        // Cables overhead
        for (i in 0 until 4) { val y0 = h * (0.03f + 0.06f * i); val y1 = h * (0.06f + 0.05f * rnd(i, 1)); for (q in 0..16) { val t = q / 16f; p[q * 2] = w * t; p[q * 2 + 1] = y0 + (y1 - y0) * t + h * 0.05f * 4 * t * (1 - t) * (0.6f + rnd(i, 2)) }; e.line(p, 17, k * 0.3f, 0xFF04050C.toInt()) }
        // Wet road
        e.fade(0f, sky, w, h - sky, mixed(haze, INK, 0.45f), 0xFF05060F.toInt())
        e.glow(mid, sky, w * 0.42f, h * 0.10f, mixed(c[0], c[1], 0.5f).at(0.45f))
        for (s in signs) { val y = sky + (h - sky) * (0.18f + 0.5f * s.w / (k * 17)); for (q in 0 until 7) { val z = rnd(q, (s.x).toInt()); line(e, s.x + (z - 0.5f) * s.w * 1.6f, y + (q - 2) * h * 0.022f, s.x + (z - 0.5f) * s.w * 1.6f + s.w * (0.3f + 0.6f * rnd(q, 4)), y + (q - 2) * h * 0.022f, k * 0.7f, c[s.tone].at(0.10f + 0.10f * rnd(q, 8))) } }
        for (i in 0 until 26) { val t = rnd(i, 21); val y = sky + (h - sky) * (0.08f + 0.9f * t * t); val x = w * rnd(i, 22); line(e, x, y, x + w * (0.02f + 0.10f * t), y, k * (0.12f + 0.35f * t), mixed(0xFFFFFFFF.toInt(), c[i % 3], 0.6f).at(0.10f)) }
        for (s in signs) {
            line(e, s.x, s.y - s.h * 0.05f, s.x, s.y - s.h * 0.35f, k * 0.35f, 0xFF04050C.toInt())
            quad(e, s.x - s.w / 2, s.y, s.x + s.w / 2, s.y + s.h, mixed(0xFF06070F.toInt(), c[s.tone], 0.10f))
        }
        // A pool of light where she dances
        e.glow(mid, floor, size * 0.52f, size * 0.10f, mixed(c[2], c[1], 0.5f).at(0.30f))
    }

    /** Signs that shine with the music, each with its own part of it. */
    fun lights(e: Pen, c: IntArray, level: (Float) -> Float, time: Float) {
        for ((i, s) in signs.withIndex()) {
            val l = level(s.band)
            // One of them has a loose wire
            val on = if (i == 6 && sin(time * 31) * sin(time * 7.3f) > 0.72f) 0.15f else 0.38f + 0.62f * min(1f, l * 1.3f)
            val col = c[s.tone]
            e.glow(s.x, s.y + s.h / 2, s.w * 1.5f + s.h * 0.35f, s.h * 0.95f, col.at(0.34f * on))
            p[0] = s.x - s.w / 2; p[1] = s.y; p[2] = s.x + s.w / 2; p[3] = s.y; p[4] = p[2]; p[5] = s.y + s.h; p[6] = p[0]; p[7] = p[5]; p[8] = p[0]; p[9] = p[1]
            val t = max(1f, min(s.w, s.h) * 0.055f)
            e.line(p, 5, t, col.at(on))
            for (m in s.marks) { e.line(m, m.size / 2, t * 2.6f, col.at(0.35f * on)); e.line(m, m.size / 2, t * 1.15f, mixed(col, 0xFFFFFFFF.toInt(), 0.62f).at(0.3f + 0.7f * on)) }
            e.glow(s.x, sky + (h - sky) * (0.22f + 0.45f * s.w / (min(w, h) * 0.17f)), s.w * 0.9f, h * 0.09f, col.at(0.20f * on))
        }
    }

    /** Rain in three depths, and rings where it lands. [near] picks the drops in front of her or behind. */
    fun rain(e: Pen, c: IntArray, time: Float, strength: Float, near: Boolean, rings: Boolean = true) {
        val k = min(w, h) / 100f
        val slant = 0.10f
        val col = mixed(c[0], 0xFFFFFFFF.toInt(), 0.72f)
        val n = if (near) 46 else 120
        for (i in 0 until n) {
            val d = if (near) 1f else 0.35f + 0.4f * rnd(i, 31)
            val len = h * (0.05f + 0.05f * rnd(i, 32)) * d * 1.25f
            val y = ((rnd(i, 33) + time * (1.5f + 0.5f * rnd(i, 34)) * (0.5f + 0.6f * d)) % 1f) * (h + len * 2) - len
            val round = floor(rnd(i, 33) + time * (1.5f + 0.5f * rnd(i, 34)) * (0.5f + 0.6f * d)).toInt()
            val x = w * (1.15f * rnd(i, 35 + round % 50)) - slant * y
            line(e, x, y, x - slant * len, y + len, k * (if (near) 0.42f else 0.2f + 0.12f * d), col.at((if (near) 0.20f else 0.13f + 0.14f * d) * (0.7f + 0.6f * strength)))
        }
        if (near || !rings) return
        for (i in 0 until 34) {
            val t = time * 1.7f + rnd(i, 41); val a = t - floor(t); val z = floor(t).toInt() % 97
            val q = rnd(i, 42 + z); val y = sky + (h - sky) * (0.06f + 0.92f * q); val x = w * rnd(i, 43 + z * 2); val r = k * (0.8f + 4.2f * q) * a
            for (m in 0..12) { val b = 2 * PI.toFloat() * m / 12; p[m * 2] = x + r * cos(b); p[m * 2 + 1] = y + r * 0.28f * sin(b) }
            e.line(p, 13, k * 0.16f * (0.6f + q), col.at(0.38f * (1 - a)))
        }
    }

    /** Water thrown up when she lands a step. */
    fun splash(e: Pen, c: IntArray, feet: FloatArray, kick: Float) {
        if (kick <= 0.02f) return
        val k = size / 100f; val a = 1 - kick
        for (f in 0..1) { if (feet[f * 2 + 1] > 0.015f) continue
            val x = mid + feet[f * 2] * size
            for (i in 0 until 9) { val b = PI.toFloat() * (1.08f + 0.84f * i / 8); val v = k * (4 + 5 * rnd(i, f)) ; val px = x + cos(b) * v * (0.5f + 1.8f * a); val py = floor + sin(b) * v * 1.6f * a + v * 1.9f * a * a; line(e, px, py, px + cos(b) * k * 0.5f, py + sin(b) * k * 0.5f, k * 0.35f, mixed(c[0], 0xFFFFFFFF.toInt(), 0.7f).at(0.75f * kick)) }
        }
    }
}
