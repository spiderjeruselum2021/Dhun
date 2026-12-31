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

/* Surfaces with a real place in space: a strip with one side, a bottle without an inside, knots, the five regular solids, and a ringing ball. */

class SolidStage : Space() {
    private var clock = 0f; private var round = 0f; private val tempo = Tempo(2f); private var hit = 0f; private var beat = 0

    // ---- A lit surface: a net of [rows] by [cols] points, drawn from far to near

    private val most = 9800
    private val px = FloatArray(most); private val py = FloatArray(most); private val pz = FloatArray(most); private val fx = FloatArray(most); private val fy = FloatArray(most); private val fz = FloatArray(most)
    private val sx = FloatArray(most); private val sy = FloatArray(most); private val deep = FloatArray(most); private val tint = IntArray(most); private val face1 = FloatArray(most); private val order = LongArray(most); private var cells = 0
    private val lampX = -0.42f; private val lampY = 0.70f; private val lampZ = 0.58f

    /** Turns a point as the view is turned, but leaves it in space. Used for the light. */
    private var c1 = 1f; private var s1 = 0f; private var c2 = 1f; private var s2 = 0f
    private fun look(a: Float, b: Float) { turnTo(a, b); c1 = cos(a); s1 = sin(a); c2 = cos(b); s2 = sin(b) }

    /**
     * Draws the net held in px, py and pz. [wrapR] and [wrapC] join its ends; [flip] says how the last row meets the first: 0 straight on, 1 upside down as after a half twist, 2 mirrored as in Klein's bottle.
     * [dye] gives the colour of a point, and [glass] how much one sees through it.
     */
    private fun net(rows: Int, cols: Int, wrapR: Boolean, wrapC: Boolean, flip: Int, glass: Float, shine: Float, studio: Float = 0f, dye: (Int, Int) -> Int) {
        val lines = if (wrapR) rows else rows - 1; val across = if (wrapC) cols else cols - 1
        fun over(b: Int) = if (flip == 1) cols - 1 - b else if (flip == 2) cols / 2 - b else b
        fun id(r: Int, c: Int): Int { var a = r; var b = c; if (a >= rows) { a -= rows; b = over(b) }; if (a < 0) { a += rows; b = over(b) }; if (wrapC) b = Math.floorMod(b, cols); return a * cols + b.coerceIn(0, cols - 1) }
        for (r in 0 until rows) for (c in 0 until cols) {
            val i = r * cols + c; val a = id(if (wrapR) r - 1 else max(0, r - 1), c); val b = id(if (wrapR) r + 1 else min(rows - 1, r + 1), c); val d = id(r, if (wrapC) c - 1 else max(0, c - 1)); val e = id(r, if (wrapC) c + 1 else min(cols - 1, c + 1))
            val ux = px[b] - px[a]; val uy = py[b] - py[a]; val uz = pz[b] - pz[a]; val vx = px[e] - px[d]; val vy = py[e] - py[d]; val vz = pz[e] - pz[d]
            var x = uy * vz - uz * vy; var y = uz * vx - ux * vz; var z = ux * vy - uy * vx; val l = sqrt(x * x + y * y + z * z) + 1e-9f; x /= l; y /= l; z /= l
            // Into the view, where the lamp and the eye stand still
            val x1 = x * c1 + z * s1; val z1 = -x * s1 + z * c1; val y1 = y * c2 - z1 * s2; val z2 = y * s2 + z1 * c2; val f = if (z2 < 0) -1 else 1; fx[i] = x1 * f; fy[i] = y1 * f; fz[i] = z2 * f
            space(px[i], py[i], pz[i]); sx[i] = at[0]; sy[i] = at[1]; deep[i] = at[2]
            val day = max(0f, fx[i] * lampX + fy[i] * lampY + fz[i] * lampZ); val hx = lampX; val hy = lampY; val hz = lampZ + 1f; val hl = sqrt(hx * hx + hy * hy + hz * hz); val s = max(0f, (fx[i] * hx + fy[i] * hy + fz[i] * hz) / hl).pow(38f); val rim1 = (1 - fz[i]).pow(2.4f)
            val base = dye(r, c); var o = blend(DARK, base, 0.24f + 0.86f * day); o = blend(o, blend(base, -1, 0.45f), rim1 * (0.45f + 0.45f * m.kick));  o = blend(o, -1, s * shine)
            if (studio > 0) {
                // Polished: it mirrors a long lamp above, a softer one at the side and a dark room, and its colour shifts where it turns away
                val rx = 2 * fz[i] * fx[i]; val ry = 2 * fz[i] * fy[i]; val sky = smooth((ry - 0.02f) * 1.6f); val bar1 = exp(-((ry - 0.62f) * 5.2f).pow(2)) * smooth((rx + 0.95f) * 2f); val bar2 = exp(-((rx - 0.80f) * 6.5f).pow(2)) * 0.6f; val edge = (1 - fz[i]).pow(3f)
                val shift = tone(pong(r / rows.toFloat() * 4 + 0.55f * (1 - fz[i]) + 0.15f)); o = blend(blend(DARK, base, 0.10f + 0.34f * day + 0.22f * sky), shift, 0.55f * smooth((1 - fz[i]) * 1.5f)); o = blend(o, blend(shift, -1, 0.65f), (0.85f * edge).coerceIn(0f, 1f)); o = blend(o, -1, (bar1 * 0.80f + bar2 * 0.45f + s * 0.9f).coerceIn(0f, 1f) * studio); val run = dye(r + rows, c); if (run ushr 24 != 0) o = blend(o, run or (0xFF shl 24), (run ushr 24) / 255f)
            }
            tint[i] = o; face1[i] = z2
        }
        cells = 0
        for (r in 0 until lines) for (c in 0 until across) { val a = id(r, c); val b = id(r, c + 1); val d = id(r + 1, c); val e = id(r + 1, c + 1); if (studio > 0 && flip == 0 && face1[a] + face1[b] + face1[d] + face1[e] < 0.03f) continue; val z = (deep[a] + deep[b] + deep[d] + deep[e]) / 4; if (cells < most) order[cells++] = ((z * 1_000_000).toLong() shl 20) or (r * cols + c).toLong() }
        order.sort(0, cells); pour(); n = 0
        for (k in 0 until cells) {
            val i = (order[k] and 0xFFFFF).toInt(); val r = i / cols; val c = i % cols; val a = id(r, c); val b = id(r, c + 1); val d = id(r + 1, c + 1); val g = id(r + 1, c)
            // Seen on edge, glass is less clear
            fun see(j: Int) = if (glass <= 0) tint[j] else fade(tint[j], (1 - glass) + glass * (1 - fz[j]) * 0.95f)
            tri(sx[a], sy[a], sx[b], sy[b], sx[d], sy[d], see(a), see(b), see(d)); tri(sx[a], sy[a], sx[d], sy[d], sx[g], sy[g], see(a), see(d), see(g))
            if (n > 90000) paint()
        }
        paint()
    }

    /** Stars far behind, a soft light, and rings that run outwards on the beat. */
    private fun room(c: Int) {
        light = true; for (i in 0 until 70) { val x = fract(i * 0.618f + 0.1f) * w; val y = fract(i * 0.377f + 0.3f * i) * h; glow(x, y, s * (0.004f + 0.004f * fract(i * 0.71f)), -1, 0.20f + 0.5f * m.level(fract(i * 0.29f))) }
        glow(midX, midY, unit * 2.3f, c, 0.15f + 0.13f * m.kick)
        light = false; pour()
        if (hit > 0.02f) { e.add = true; n = 0; for (i in 0..70) { val a = i * TAU / 70; p(midX + cos(a) * unit * (1.2f + 2.4f * (1 - hit)), midY + sin(a) * unit * (1.2f + 2.4f * (1 - hit))) }; line(s * 0.004f, fade(c, 0.4f * hit)); e.add = false }
    }

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; round += dt * (0.22f + 0.55f * m.loud + 0.5f * m.kick); hit = max(0f, hit - dt * 1.7f); tempo.step(dt, m.soon) { hit = 1f; beat++ }
        if (style == VizStyle.Plato && crystal(dt)) return
        air(); breathe(); midX = cx; midY = cy; eye = 7f; unit = s * 0.30f * (1 + 0.035f * m.kick)
        when (style) { VizStyle.Mobius -> mobius(); VizStyle.Knots -> knots(); else -> plato(dt) }
        light = false; unfilm(); e.add = false
    }

    // ---- Möbius

    private fun strip(a: Float, v: Float, o: FloatArray) { val b = a / 2; val r = 1.12f + v * cos(b); o[0] = r * cos(a); o[1] = v * sin(b); o[2] = r * sin(a) }
    private val spot = FloatArray(3)
    private fun mobius() {
        look(round * 0.5f, 0.75f + 0.25f * sin(clock * 0.23f)); room(tone(0.5f)); val rows = 150; val cols = 13; val run = fract(round * 0.055f) * 2 // two turns to come back
        for (r in 0 until rows) for (c in 0 until cols) { val a = r * TAU / rows; val l = m.level(abs(fract(r / 75f) * 2 - 1)); val v = (c / (cols - 1f) * 2 - 1) * (0.40f + 0.04f * m.calm(0.15f) + 0.02f * m.hop); strip(a, v, spot); val i = r * cols + c; px[i] = spot[0]; py[i] = spot[1]; pz[i] = spot[2] }
        net(rows, cols, true, false, 1, 0f, 0.7f, 0.62f) { r0, c -> if (r0 >= rows) return@net if (c == 0 || c == cols - 1) fade(-1, 0.55f) else 0; val r = r0; val a = r / rows.toFloat(); val side = c / (cols - 1f); val stripe = (if (c % 4 == 0) 1f else 0f); val l = m.level(abs(fract(a * 2) * 2 - 1)); blend(blend(tone(pong(a * 2 + side * 0.25f)), DARK, 0.55f - 0.55f * l + 0.35f * stripe), -1, 0.40f * l * l) }
        // A light that walks along the middle passes every place twice, on both faces, before it is home
        light = true; for (i in 0 until 46) { val q = run - i * 0.010f; val a = q * TAU; val up = 0.07f * (if (Math.floorMod(kotlin.math.floor(q).toInt(), 2) == 0) 1 else -1); strip(a, 0f, spot); val b = a / 2; space(spot[0] - sin(b) * cos(a) * up, spot[1] + cos(b) * up, spot[2] - sin(b) * sin(a) * up); val on = (1 - i / 46f); glow(at[0], at[1], unit * at[2] * (0.05f + 0.12f * on * (1 + 0.6f * m.kick)), if (i < 3) -1 else tone(1f), on * on * 0.75f) }
        light = false
    }

    // ---- Knots: tubes round closed curves, one kind turning into the next

    private fun knot(k: Int, t: Float, o: FloatArray) {
        when (k) {
            0 -> { val r = 2 + cos(3 * t); o[0] = r * cos(2 * t); o[1] = r * sin(2 * t); o[2] = -sin(3 * t) * 1.2f }
            1 -> { val r = 2 + cos(2 * t); o[0] = r * cos(3 * t); o[1] = r * sin(3 * t); o[2] = sin(4 * t) * 1.2f }
            2 -> { val r = 2 + cos(5 * t); o[0] = r * cos(2 * t); o[1] = r * sin(2 * t); o[2] = -sin(5 * t) * 1.1f }
            3 -> { val r = 2.1f + 0.9f * cos(4 * t); o[0] = r * cos(3 * t); o[1] = r * sin(3 * t); o[2] = -sin(4 * t) * 1.2f }
            else -> { val r = 2 + cos(7 * t); o[0] = r * cos(3 * t); o[1] = r * sin(3 * t); o[2] = -sin(7 * t) * 1.0f }
        }
        for (i in 0..2) o[i] *= 0.47f
    }
    private val names = arrayOf("Trefoil", "Figure eight", "Cinquefoil", "Eight crossings", "Fourteen crossings"); private val ka = FloatArray(3); private val kb = FloatArray(3)
    private fun along(t: Float, from: Int, to: Int, q: Float, o: FloatArray) { knot(from, t, ka); knot(to, t, kb); for (i in 0..2) o[i] = mixed(ka[i], kb[i], q) }
    private val here = FloatArray(3); private val next = FloatArray(3); private val side = FloatArray(3)
    private val bendA = FloatArray(3); private val bendB = FloatArray(3); private val path1 = FloatArray(721); private val run1 = FloatArray(721)
    private fun knots() {
        look(round * 0.5f, 0.35f + 0.35f * sin(clock * 0.21f)); val now = beat / 16; val from = Math.floorMod(now - 1, names.size); val to = Math.floorMod(now, names.size); val q = if (now == 0) 1f else smooth((beat % 16 + (1 - hit)) / 3.0f)
        room(tone(0.5f)); val rows = 408; val cols = 24;
        // Equal steps along the curve, however fast its formula runs: wide bends get as many points as they need
        val fine = path1.size - 1; run1[0] = 0f; along(0f, from, to, q, here); for (i in 1..fine) { along(i * TAU / fine, from, to, q, next); run1[i] = run1[i - 1] + sqrt((next[0] - here[0]) * (next[0] - here[0]) + (next[1] - here[1]) * (next[1] - here[1]) + (next[2] - here[2]) * (next[2] - here[2])); next.copyInto(here) }
        var j = 0; for (r in 0..rows) { val want = run1[fine] * r / rows; while (j < fine - 1 && run1[j + 1] < want) j++; path1[min(r, fine)] = (j + (want - run1[j]) / max(1e-6f, run1[j + 1] - run1[j])) * TAU / fine }
        side[0] = 0f; side[1] = 0f; side[2] = 1f; val thick = 0.118f + 0.020f * m.bass + 0.008f * m.hop
        // The sideways direction comes back turned after one round. The first pass measures by how much, the second spreads that along the whole curve.
        var twist = 0f; val first = FloatArray(3)
        for (pass in 0..1) { side[0] = 0f; side[1] = 0f; side[2] = 1f; for (r in 0..(if (pass == 0) rows else rows - 1)) {
            val t = path1[r]; along(t, from, to, q, here); along(t + 0.012f, from, to, q, next); var ax = next[0] - here[0]; var ay = next[1] - here[1]; var az = next[2] - here[2]; val l = sqrt(ax * ax + ay * ay + az * az) + 1e-6f; ax /= l; ay /= l; az /= l
            // The sideways direction is carried along the curve, so the tube never twists suddenly
            val d = side[0] * ax + side[1] * ay + side[2] * az; var bx = side[0] - d * ax; var by = side[1] - d * ay; var bz = side[2] - d * az; val e = sqrt(bx * bx + by * by + bz * bz) + 1e-6f; bx /= e; by /= e; bz /= e; side[0] = bx; side[1] = by; side[2] = bz; val gx = ay * bz - az * by; val gy = az * bx - ax * bz; val gz = ax * by - ay * bx
            along(t - 0.05f, from, to, q, bendA); along(t + 0.05f, from, to, q, bendB)
            // Never thicker than the bend allows, or the inside of the tube would cut through itself
            val px1 = bendB[0] - bendA[0]; val py1 = bendB[1] - bendA[1]; val pz1 = bendB[2] - bendA[2]; val step1 = (px1 * px1 + py1 * py1 + pz1 * pz1) / 4; val qx = bendA[0] + bendB[0] - 2 * here[0]; val qy = bendA[1] + bendB[1] - 2 * here[1]; val qz = bendA[2] + bendB[2] - 2 * here[2]; val most1 = 0.60f * step1 / (sqrt(qx * qx + qy * qy + qz * qz) + 1e-6f)
            val where = 0.5f + 0.5f * cos(r * 3 * TAU / rows); var soft1 = 0f; for (g in -3..3) soft1 += m.calm((where + g * 0.035f).coerceIn(0f, 1f)) / 7; val fat0 = thick * (0.86f + 0.55f * soft1); val fat = fat0 * most1 / (fat0.pow(4) + most1.pow(4)).pow(0.25f)
            if (pass == 0) { if (r == 0) { first[0] = bx; first[1] = by; first[2] = bz } else if (r == rows) twist = kotlin.math.atan2(first[0] * gx + first[1] * gy + first[2] * gz, first[0] * bx + first[1] * by + first[2] * bz); continue }
            for (c in 0 until cols) { val a = c * TAU / cols + twist * r / rows; val u = cos(a) * fat; val v = sin(a) * fat; val i = r * cols + c; px[i] = here[0] + bx * u + gx * v; py[i] = here[1] + by * u + gy * v; pz[i] = here[2] + bz * u + gz * v }
        } }
        net(rows, cols, true, true, 0, 0f, 0.9f, 1f) { r0, c ->
            if (r0 < rows) tone(pong(r0 / rows.toFloat() * 4)) else { // Inlaid lights that wind round the tube and light up with their note
                val r = r0 - rows; val a = r / rows.toFloat(); val l = m.level(abs(fract(a * 3) * 2 - 1)); val on = (if (c % 8 == 0) 1f else 0f) * (0.25f + 0.75f * l); val wave = exp(-abs(fract(a * 2 - round * 0.35f) - 0.5f) * 14f); fade(blend(tone(pong(a * 4 + 0.5f)), -1, 0.35f + 0.5f * wave), (on * (0.55f + 0.45f * wave) + 0.35f * wave * (0.3f + m.loud)).coerceIn(0f, 0.95f)) } }
        val tall = s * 0.036f; val told = beat % 16 * tempo.gap; words(names[to], cx, min(h - tall * 2, cy + unit * 1.95f), tall, fade(-1, 0.75f * q * smooth(4.2f - told)), true)
    }

    // ---- The five regular solids

    private class Shape(val name: String, val v: Array<FloatArray>, val f: Array<IntArray>)
    private fun shape(name: String, v: List<FloatArray>, sides: Int): Shape {
        val pts = v.map { val l = sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2]); FloatArray(3) { k -> it[k] / l } }
        // A face is a set of corners that all lie furthest out in one direction
        val faces = LinkedHashMap<String, IntArray>(); val k = pts.size
        for (a in 0 until k) for (b in a + 1 until k) for (c in b + 1 until k) {
            val ux = pts[b][0] - pts[a][0]; val uy = pts[b][1] - pts[a][1]; val uz = pts[b][2] - pts[a][2]; val vx = pts[c][0] - pts[a][0]; val vy = pts[c][1] - pts[a][1]; val vz = pts[c][2] - pts[a][2]
            var x = uy * vz - uz * vy; var y = uz * vx - ux * vz; var z = ux * vy - uy * vx; val l = sqrt(x * x + y * y + z * z); if (l < 1e-4f) continue; x /= l; y /= l; z /= l; var d = x * pts[a][0] + y * pts[a][1] + z * pts[a][2]; if (d < 0) { x = -x; y = -y; z = -z; d = -d }
            if (pts.any { it[0] * x + it[1] * y + it[2] * z > d + 1e-3f }) continue
            val on = pts.indices.filter { pts[it][0] * x + pts[it][1] * y + pts[it][2] * z > d - 1e-3f }; if (on.size != sides) continue
            // Put them in order round the middle of the face
            val e1 = floatArrayOf(pts[on[0]][0] - x * d, pts[on[0]][1] - y * d, pts[on[0]][2] - z * d); val e2 = floatArrayOf(y * e1[2] - z * e1[1], z * e1[0] - x * e1[2], x * e1[1] - y * e1[0])
            faces[on.joinToString()] = on.sortedBy { i -> kotlin.math.atan2(pts[i][0] * e2[0] + pts[i][1] * e2[1] + pts[i][2] * e2[2], pts[i][0] * e1[0] + pts[i][1] * e1[1] + pts[i][2] * e1[2]) }.toIntArray()
        }
        return Shape(name, pts.toTypedArray(), faces.values.toTypedArray())
    }
    private val solids by lazy {
        val g = 1.618034f
        fun cyc(a: Float, b: Float, c: Float) = listOf(floatArrayOf(a, b, c), floatArrayOf(b, c, a), floatArrayOf(c, a, b))
        val pm = listOf(-1f, 1f); val cube = pm.flatMap { a -> pm.flatMap { b -> pm.map { c -> floatArrayOf(a, b, c) } } }
        listOf(shape("Tetrahedron: fire", listOf(floatArrayOf(1f, 1f, 1f), floatArrayOf(1f, -1f, -1f), floatArrayOf(-1f, 1f, -1f), floatArrayOf(-1f, -1f, 1f)), 3), shape("Cube: earth", cube, 4), shape("Octahedron: air", pm.flatMap { cyc(it, 0f, 0f) }, 3),
            shape("Icosahedron: water", pm.flatMap { a -> pm.flatMap { b -> cyc(0f, a, b * g) } }, 3), shape("Dodecahedron: the heavens", cube + pm.flatMap { a -> pm.flatMap { b -> cyc(0f, a / g, b * g) } }, 5))
    }
    private var shown = 0; private var turned = 0f
    private val vx = FloatArray(20); private val vy = FloatArray(20); private val vz = FloatArray(20); private val ex = FloatArray(20); private val ey = FloatArray(20)
    private fun solid(b: Shape, x: Float, y: Float, z: Float, size: Float, spin: Float, c: Int, open: Float, on: Float) {
        val a1 = cos(spin); val b1 = sin(spin); val a2 = cos(spin * 0.7f + 0.4f); val b2 = sin(spin * 0.7f + 0.4f)
        fun turn(q: FloatArray, o: FloatArray) { val u = q[0] * a1 + q[2] * b1; val v = -q[0] * b1 + q[2] * a1; o[0] = u; o[1] = q[1] * a2 - v * b2; o[2] = q[1] * b2 + v * a2 }
        val pts = Array(b.v.size) { FloatArray(3).also { o -> turn(b.v[it], o) } }
        val mids = b.f.map { f -> FloatArray(3).also { o -> for (i in f) for (k in 0..2) o[k] += pts[i][k] / f.size } }
        pour(); n = 0
        for (k in b.f.indices.sortedBy { mids[it][2] }) {
            val f = b.f[k]; val mid = mids[k]; val l = sqrt(mid[0] * mid[0] + mid[1] * mid[1] + mid[2] * mid[2]); val nx1 = mid[0] / l; val ny1 = mid[1] / l; val nz1 = mid[2] / l; val push = open * (0.03f + 0.24f * m.level(k / b.f.size.toFloat())); val shrink = 1 - 0.10f * min(1f, push * 3)
            for (j in f.indices) { val q = pts[f[j]]; space(x + ((q[0] - mid[0]) * shrink + mid[0] + nx1 * push) * size, y + ((q[1] - mid[1]) * shrink + mid[1] + ny1 * push) * size, z + ((q[2] - mid[2]) * shrink + mid[2] + nz1 * push) * size); ex[j] = at[0]; ey[j] = at[1] }
            space(x + (mid[0] + nx1 * push) * size, y + (mid[1] + ny1 * push) * size, z + (mid[2] + nz1 * push) * size); val mx = at[0]; val my = at[1]
            val front = nz1 > 0; val day = max(0f, nx1 * lampX + ny1 * lampY + nz1 * lampZ); val shine = max(0f, (nx1 * lampX + ny1 * lampY + nz1 * (lampZ + 1)) / 1.78f).pow(20f); val base = blend(c, tone(pong(k * 0.17f)), 0.35f); val ink1 = blend(blend(DARK, base, 0.28f + 0.80f * day), -1, 0.7f * shine); val rimInk = blend(base, -1, 0.35f)
            for (j in f.indices) { val i = (j + 1) % f.size; tri(mx, my, ex[j], ey[j], ex[i], ey[i], fade(blend(ink1, -1, 0.12f + 0.25f * m.kick), (if (front) 0.62f else 0.45f) * on), fade(ink1, (if (front) 0.88f else 0.60f) * on), fade(blend(ink1, DARK, 0.18f), (if (front) 0.88f else 0.60f) * on)) }
            paint(); for (j in f.indices) p(ex[j], ey[j]); line(max(1.2f, unit * size * 0.018f), fade(rimInk, (if (front) 0.95f else 0.40f) * on), true)
        }
    }
    private val glassy = Effect("plato"); private val sides = FloatArray(80); private var grown = 0f; private var which = 0; private var wave = 0f
    /** One solid at a time, in clear glass, worked out for every pixel. It shrinks to nothing and the next one grows. False where the device cannot. */
    private fun crystal(dt: Float): Boolean {
        wave += dt * (0.35f + 1.5f * m.loud); val aim = Math.floorMod(beat / 16, 5); if (aim != which) { grown -= dt * 3.2f; if (grown <= 0f) { grown = 0f; which = aim } } else grown = min(1f, grown + dt * 1.5f)
        val b = solids[which]; val size = 1.02f * smooth(grown) * (1 + 0.035f * m.hop - 0.08f * m.build + 0.12f * m.wow) + 0.001f; val a1 = cos(round * 0.8f); val b1 = sin(round * 0.8f); val tip = 0.42f + 0.30f * sin(clock * 0.23f) + round * 0.31f; val a2 = cos(tip); val b2 = sin(tip)
        for (i in 0 until 20) { if (i >= b.f.size) { sides[i * 4] = 0f; sides[i * 4 + 1] = 0f; sides[i * 4 + 2] = -1f; sides[i * 4 + 3] = 500f; continue }
            var x = 0f; var y = 0f; var z = 0f; for (k in b.f[i]) { x += b.v[k][0]; y += b.v[k][1]; z += b.v[k][2] }; val l = sqrt(x * x + y * y + z * z); val far1 = l / b.f[i].size; x /= l; y /= l; z /= l; val u = x * a1 + z * b1; val v = -x * b1 + z * a1; sides[i * 4] = u; sides[i * 4 + 1] = y * a2 - v * b2; sides[i * 4 + 2] = y * b2 + v * a2; sides[i * 4 + 3] = far1 * size * (if (b.f.size == 4) 1.25f else 1f) }
        val x = glassy; sides.copyInto(x.numbers.getOrPut("face") { FloatArray(80) }); x.put("cam", 0.02f * sin(clock * 0.21f), 0.015f * sin(clock * 0.27f), 0.98f - 0.03f * m.build); x.put("t", clock % 7200f); x.put("kick", m.kick); x.put("bass", m.bass); x.put("loud", m.loud); x.put("go", wave % 4000f); x.put("hit", hit); x.put("hat", m.hat); x.put("wow", m.wow); x.put("edge", which / 4f); if (!give(x)) return false
        val told = (beat % 16) * tempo.gap; val tall = s * 0.036f; words(b.name, cx, cy + s * (if (h > w) 0.66f else 0.45f), tall, fade(-1, 0.8f * smooth(grown) * smooth(4.2f - told)), true); return true
    }
    private fun plato(dt: Float) {
        look(0f, 0.20f + 0.08f * sin(clock * 0.3f)); room(tone(0.5f)); val aim = (beat / 8).toFloat(); turned += (aim - turned) * min(1f, dt * 4f); shown = Math.floorMod(beat / 8, 5); val q = turned - kotlin.math.floor(turned + 0.5f)
        // A ring of five: the one in front is large, and every eight beats the ring moves on
        for (k in (0 until 5).sortedBy { cos((it - turned) * TAU / 5) }) { val a = (k - turned) * TAU / 5; val near = (cos(a) + 1) / 2; val big = 0.27f + 0.78f * near.pow(3f); solid(solids[k], sin(a) * 1.35f, (1 - near) * (if (h > w) 1.55f else 0.95f) * (if (k % 2 == 0) 1 else -1) + 0.05f * sin(clock * 1.3f + k), -1.9f + 2.1f * near, big, round * (0.9f + 0.1f * k) + k, tone(k / 4f), near.pow(4f), 0.45f + 0.55f * near) }
        val tall = s * 0.036f; words(solids[shown].name, cx, min(h - tall * 2, cy + unit * (if (h > w) 2.55f else 1.55f)), tall, fade(-1, 0.75f * (1 - min(1f, abs(q) * 2.5f))), true)
    }

}
