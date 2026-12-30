package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/* Eighteen Greek letters and the sign for infinity, each with a small working model of what it stands for. A twentieth card shows the music itself. */

/** The size of Riemann's zeta function at one half plus [t] times i, from a fast series by Borwein. */
fun zetaOnLine(t: Double): Double {
    val n = 40; val d = DoubleArray(n + 1); var sum = 0.0; var term = 1.0 / n
    for (i in 0..n) { sum += term; d[i] = n * sum; term *= 4.0 * (n + i) * (n - i) / ((2 * i + 1.0) * (2 * i + 2.0)) }
    var re = 0.0; var im = 0.0
    for (k in 0 until n) { val c = (if (k % 2 == 0) 1 else -1) * (d[k] - d[n]) / sqrt(k + 1.0); val a = -t * ln(k + 1.0); re += c * cos(a); im += c * sin(a) }
    re /= -d[n]; im /= -d[n]
    // Divided by 1 - 2^(1 - s)
    val a = -t * ln(2.0); val x = 1 - sqrt(2.0) * cos(a); val y = -sqrt(2.0) * sin(a); return sqrt((re * re + im * im) / (x * x + y * y))
}

class GreekStage : Space() {
    private class Card(val sign: String, val name: String, val idea: String, val rule: String)
    private val cards = listOf(
        Card("α", "alpha", "Fine-structure constant", "α ≈ 1/137"), Card("β", "beta", "Beta decay", "n → p + e⁻ + ν"), Card("γ", "gamma", "Gamma rays", "E = hν"), Card("δ", "delta", "Small change", "δy / δx"),
        Card("ε", "epsilon", "Permittivity", "C = εA / d"), Card("ζ", "zeta", "Riemann zeta function", "|ζ(½ + it)|"), Card("η", "eta", "Efficiency", "η = 1 − Tc / Th"), Card("λ", "lambda", "Wavelength", "v = fλ"),
        Card("μ", "mu", "Friction", "f ≤ μN"), Card("π", "pi", "Circle constant", "C = πd"), Card("ρ", "rho", "Density", "ρ = m / V"), Card("σ", "sigma", "Standard deviation", "68% within ±σ"),
        Card("τ", "tau", "Time constant", "V = V₀(1 − e^(−t/τ))"), Card("Φ", "phi", "Magnetic flux", "Φ = BA cos φ"), Card("χ", "chi", "Susceptibility", "M = χH"), Card("ψ", "psi", "Wavefunction", "iħ ∂ψ/∂t = Hψ"),
        Card("ω", "omega", "Angular velocity", "v = ωr"), Card("ν", "nu", "Frequency", "ν = 1 / T"), Card("∞", "infinity", "Unbounded growth", "Σ 1/n → ∞"), Card("♪", "music", "What you are hearing", "the song itself"))
    private val tempo = Tempo(0.6f); private var clock = 0f; private var flare = 0f; private var beat = 0; private var move = 0f
    private var from = -1; private var to = -1; private var way = 1f; private var stay = 0f; private var seen = 0
    private val zeta by lazy { FloatArray(260) { zetaOnLine(it * 45.0 / 259).toFloat() } }
    private val wave = FloatArray(160); private var waveAt = 0
    private val bell = FloatArray(17); private var falls = 0
    private var slide = 0f; private var stuck = 0f; private var grow = 1.0
    private val phase = FloatArray(20)

    // The card being drawn: its middle, its size, how strongly it is lit and its own band of the music
    private var ox = 0f; private var oy = 0f; private var z = 1f; private var on = 1f; private var l = 0f; private var tint = 0; private var ink2 = 0; private var ink3 = 0
    private fun gx(a: Float) = ox + a * z
    private fun gy(b: Float) = oy - b * z
    private fun g(a: Float, b: Float) = p(gx(a), gy(b))
    private fun neon(wide: Float, c: Int, strength: Float = 1f, closed: Boolean = false) = glowing(max(0.9f, z * wide), c, strength * on, closed)
    private fun rule(a: Float, b: Float, c: Float, d: Float, wide: Float, k: Int, strength: Float = 1f) = bar(gx(a), gy(b), gx(c), gy(d), max(1f, z * wide), fade(k, strength * on))
    private fun ball(a: Float, b: Float, r: Float, c: Int, halo: Float = 1f) { light = true; glow(gx(a), gy(b), z * r * 3.6f, c, 0.55f * halo * on); light = false; oval(gx(a), gy(b), max(1.2f, z * r), max(1.2f, z * r), 0f, fade(blend(c, -1, 0.65f), on), fade(c, on)); pour(); light = true }
    private fun arrow(a: Float, b: Float, c: Float, d: Float, wide: Float, k: Int, strength: Float = 1f) { rule(a, b, c, d, wide, k, strength); val e = sqrt((c - a) * (c - a) + (d - b) * (d - b)) + 1e-4f; val u = (c - a) / e * wide * 5; val v = (d - b) / e * wide * 5; q(gx(c + u * 0.4f), gy(d + v * 0.4f), gx(c - u - v * 0.6f), gy(d - v + u * 0.6f), gx(c - u * 0.7f), gy(d - v * 0.7f), gx(c - u + v * 0.6f), gy(d - v - u * 0.6f), fade(k, strength * on), fade(k, strength * on)) }
    private fun box(a: Float, b: Float, c: Float, d: Float, top: Int, low: Int) = q(gx(a), gy(d), gx(c), gy(d), gx(c), gy(b), gx(a), gy(b), fade(top, on), fade(low, on))
    private fun axes() { rule(-0.82f, -0.52f, 0.86f, -0.52f, 0.012f, -1, 0.40f); rule(-0.82f, -0.52f, -0.82f, 0.56f, 0.012f, -1, 0.40f) }
    private fun note(t: String, a: Float, b: Float, tall: Float, c: Int, strength: Float = 1f) { pour(); val was = light; light = false; words(t, gx(a), gy(b), z * tall, fade(c, strength * on), true); light = was }

    fun draw(easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        light = false; val dt = min(0.05f, m.dt); clock += dt; flare = max(0f, flare - dt * 2.4f); stay += dt; tempo.step(dt, m.soon) { beat++; flare = 1f }
        val live = dt * (0.55f + 0.7f * m.loud); for (i in 0 until 20) phase[i] += live + dt * 1.1f * m.level(i / 19f)
        // The whole wall for a while, then a visit to one card after another. It moves on with a beat.
        way = min(1f, way + dt / 1.5f); if (way >= 1f && stay > (if (to < 0) 5f else 8f) && (flare > 0.95f || stay > 12f)) { from = to; to = if (to < 0) seen % 20 else if (seen % 3 == 0) -1 else seen % 20; if (to >= 0) seen++; way = 0f; stay = 0f }
        waveAt = (waveAt + 1) % wave.size; wave[waveAt] = m.loud
        q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.2f), 0.05f), blend(DARK, tone(0.8f), 0.05f)); pour()
        light = true; for (i in 0 until 3) glow(w * (0.2f + 0.3f * i + 0.1f * sin(clock * 0.13f + i)), h * (0.25f + 0.25f * i + 0.08f * cos(clock * 0.11f + i * 2)), s * 0.9f, tone(i / 2f), 0.05f + 0.07f * m.level(i / 2f)); light = false

        val cols = if (h > w * 1.25f) 4 else 5; val rows = 20 / cols; val cw = w / cols; val ch = h / rows
        fun view(i: Int, o: FloatArray) { if (i < 0) { o[0] = cx; o[1] = cy; o[2] = 1f } else { o[0] = (i % cols + 0.5f) * cw; o[1] = (i / cols + 0.5f) * ch; o[2] = min(w / cw * 0.94f, h / ch * 0.90f) } }
        val a = FloatArray(3); val b = FloatArray(3); view(from, a); view(to, b); val e1 = smooth(way); val dive = 1 - 0.35f * sin(PI.toFloat() * e1) * (if (from >= 0 && to >= 0) 1f else 0f); val zoom = exp(mixed(ln(a[2]), ln(b[2]), e1)) * dive; val t = if (abs(a[2] - b[2]) < 0.01f) e1 else ((1 / zoom - 1 / a[2]) / (1 / b[2] - 1 / a[2])).coerceIn(0f, 1f); val lx = mixed(a[0], b[0], t); val ly = mixed(a[1], b[1], t)
        for (i in 0 until 20) {
            val x = cx + ((i % cols + 0.5f) * cw - lx) * zoom; val y = cy + ((i / cols + 0.5f) * ch - ly) * zoom; val hw = cw * zoom * 0.47f; val hh = ch * zoom * 0.47f; if (x + hw < 0 || x - hw > w || y + hh < 0 || y - hh > h) continue
            card(i, x, y, hw, hh, if (i == to || i == from) 1f else 1f)
        }
        light = false; pour()
    }

    private fun card(i: Int, x: Float, y: Float, hw: Float, hh: Float, strength: Float) {
        val c = cards[i]; on = strength; l = m.level(i / 19f); tint = tone(i / 19f); ink2 = tone(fract(i / 19f + 0.45f)); ink3 = blend(tint, -1, 0.6f); val r = min(hw, hh) * 0.13f
        // A pane of dark glass whose edge glows with its own band
        light = false; pour(); n = 0; val top = blend(DARK, tint, 0.13f + 0.14f * l); val low = blend(DARK, tint, 0.05f)
        fun corner(k: Int, d: Float): Pair<Float, Float> { val q0 = k / 9; val a = PI.toFloat() / 2 * (q0 + (k % 9) / 8f); val mx = if (q0 == 0 || q0 == 3) x + hw - r else x - hw + r; val my = if (q0 < 2) y + hh - r else y - hh + r; return Pair(mx + cos(a) * (r + d), my + sin(a) * (r + d)) }
        for (k in 0 until 36) { val p0 = corner(k, 0f); val p1 = corner((k + 1) % 36, 0f); val c0 = blend(low, top, ((y + hh - p0.second) / (2 * hh)).coerceIn(0f, 1f)); val c1 = blend(low, top, ((y + hh - p1.second) / (2 * hh)).coerceIn(0f, 1f)); tri(x, y, p0.first, p0.second, p1.first, p1.second, blend(low, top, 0.5f), c0, c1) }; paint()
        light = true; n = 0; for (k in 0 until 36) { val p0 = corner(k, 0f); p(p0.first, p0.second) }; glowing(max(1f, r * 0.09f), tint, 0.28f + 0.72f * l, true)
        // Heading: the letter, large, with its name and idea
        val tall = min(hh * 0.36f, hw * 0.50f); val head = y - hh + tall * 0.62f; light = false; val lit = blend(tint, -1, 0.35f + 0.5f * l); words(c.sign, x - hw + tall * 0.62f, head, tall * (1f + 0.10f * l), lit, true)
        val small = min(tall * 0.27f, hw * 0.135f); words(c.name, x + hw * 0.24f, head - small * 0.62f, small * 1.05f, fade(-1, 0.62f), true); words(c.idea, x + hw * 0.24f, head + small * 0.72f, min(small, hw * 1.28f / c.idea.length * 2f), fade(-1, 0.92f)); words(c.rule, x, y + hh - small * 1.0f, small * 1.10f, blend(tint, -1, 0.55f), true)
        // The model gets what is left in the middle
        val y0 = head + tall * 0.52f; val y1 = y + hh - small * 1.9f; z = min(hw * 1.02f, (y1 - y0) / 1.28f); ox = x; oy = (y0 + y1) / 2; light = true
        when (i) { 0 -> alpha(); 1 -> beta(); 2 -> gamma(); 3 -> delta(); 4 -> epsilon(); 5 -> zetaCard(); 6 -> eta(); 7 -> lambda(); 8 -> mu(); 9 -> pi(); 10 -> rho(); 11 -> sigma(); 12 -> tau(); 13 -> phi(); 14 -> chi(); 15 -> psi(); 16 -> omega(); 17 -> nu(); 18 -> endless(); else -> song() }
        light = true; pour()
    }

    // ---- The models. Each fits a square from -1 to 1 across and about -0.6 to 0.6 up.

    /** Bohr's atom: on the nth ring an electron goes n cubed times slower. */
    private fun alpha() {
        for (k in 1..3) { val r = 0.145f * k + 0.016f * k * k; n = 0; for (i in 0 until 60) { val a = i * TAU / 60; g(cos(a) * r, sin(a) * r) }; neon(0.006f, tint, 0.30f + 0.3f * l, true)
            val a = phase[0] * 5.2f / (k * k * 0.6f) + k * 2; for (j in 0..22) { val b = a - j * 0.05f; tx[j] = gx(cos(b) * r); ty[j] = gy(sin(b) * r); tc[j] = fade(ink3, (1 - j / 22f) * 0.8f * on) }; thread(23, z * 0.022f); ball(cos(a) * r, sin(a) * r, 0.032f + 0.012f * flare, ink3) }
        for (j in 0 until 6) { val a = j * TAU / 6 + phase[0]; ball(cos(a) * 0.035f, sin(a) * 0.035f, 0.030f, if (j % 2 == 0) ink2 else blend(ink2, -1, 0.4f), 0.4f + 0.6f * l) }
    }
    /** A neutron falls apart on the beat, and the energies of its electrons pile up into a curve. */
    private fun beta() {
        val q0 = 1 - flare; val a = beat * 2.4f; val d = 0.62f * smooth(q0 * 1.2f)
        if (q0 < 0.12f) ball(0f, 0.24f, 0.075f, -1, 1.6f) else { ball(0f - cos(a) * d * 0.25f, 0.24f - sin(a) * d * 0.20f, 0.060f, ink2); arrow(cos(a) * d * 0.4f, 0.24f + sin(a) * d * 0.25f, cos(a) * d, 0.24f + sin(a) * d * 0.5f, 0.016f, tint); ball(cos(a) * d, 0.24f + sin(a) * d * 0.5f, 0.035f, tint); val b = a + 2.3f; rule(0f, 0.24f, cos(b) * d, 0.24f + sin(b) * d * 0.45f, 0.008f, -1, 0.7f * flare + 0.1f) }
        for (i in 0 until 16) { val e = (i + 0.5f) / 16; val v = sqrt(e) * (1 - e) * (1 - e) * 1.5f * (0.70f + 0.6f * m.level(e)); box(-0.8f + e * 1.6f - 0.043f, -0.55f, -0.8f + e * 1.6f + 0.043f, -0.55f + v * 1.05f, tint, blend(DARK, tint, 0.35f)) }
        n = 0; for (i in 0..40) { val e = i / 40f; g(-0.8f + e * 1.6f, -0.55f + sqrt(e) * (1 - e) * (1 - e) * 1.62f) }; neon(0.010f, ink3, 0.9f); rule(-0.85f, -0.55f, 0.85f, -0.55f, 0.010f, -1, 0.4f)
    }
    /** A packet of very short waves leaves a nucleus. */
    private fun gamma() {
        val x0 = -0.7f + 1.6f * fract(phase[2] * 0.42f); rule(-0.9f, 0f, 0.95f, 0f, 0.006f, tint, 0.35f); n = 0; for (i in 0..220) { val x = -0.9f + i * 1.85f / 220; val d = (x - x0) / 0.17f; g(x, exp(-d * d) * (0.26f + 0.34f * l) * sin(x * 74f - phase[2] * 9f)) }; neon(0.010f, tint); for (j in 0 until 5) { val a = j * 1.26f + phase[2]; ball(-0.80f + cos(a) * 0.035f, sin(a) * 0.035f, 0.036f, if (j % 2 == 0) ink2 else ink3, 0.5f + flare) }
    }
    /** The slope between two points becomes the slope at one point. */
    private fun delta() {
        axes()
            fun f(x: Float) = -0.52f + 0.98f * (1 - exp(-(x + 0.82f) * 1.9f)) * (1 - 0.34f * (x + 0.82f).coerceAtLeast(0f) / 1.7f * (x + 0.82f))
            n = 0; for (i in 0..60) { val x = -0.82f + i * 1.6f / 60; g(x, f(x)) }; neon(0.012f, tint)
        val a = -0.42f; val b = a + 0.06f + 0.72f * (0.5f + 0.5f * cos(phase[3] * 1.5f)); val k = (f(b) - f(a)) / (b - a); rule(a - 0.26f, f(a) - k * 0.26f, b + 0.24f, f(b) + k * 0.24f, 0.012f, ink2, 0.95f); rule(a, f(a), b, f(a), 0.010f, -1, 0.7f); rule(b, f(a), b, f(b), 0.010f, -1, 0.7f); ball(a, f(a), 0.030f, ink3); ball(b, f(b), 0.030f, ink2); note("δx", (a + b) / 2, f(a) - 0.09f, 0.13f, -1, 0.8f)
    }
    /** A slab slides between two charged plates, and more charge fits on them. */
    private fun epsilon() {
        val x = 0.55f + 0.75f * sin(phase[4] * 0.9f); box(x - 0.55f, -0.22f, min(0.95f, x + 0.55f), 0.22f, blend(DARK, ink2, 0.55f), blend(DARK, ink2, 0.35f)); for (s in intArrayOf(-1, 1)) { box(-0.66f, s * 0.31f - 0.04f, 0.66f, s * 0.31f + 0.04f, blend(-1, tint, 0.25f), blend(DARK, -1, 0.5f)); for (i in 0 until 9) { val a = -0.58f + i * 0.145f; val lit = 0.4f + 0.6f * l; note(if (s > 0) "+" else "−", a, s * 0.45f, 0.15f, if (s > 0) ink2 else tint, lit) } }
        for (i in 0 until 10) { val a = -0.60f + i * 0.133f; val inside = a > x - 0.55f && a < x + 0.55f; val f = fract(phase[4] * 0.7f + i * 0.13f); rule(a, 0.26f, a, -0.26f, 0.008f, tint, if (inside) 0.25f else 0.65f); ball(a, 0.26f - 0.52f * f, 0.013f, ink3, if (inside) 0.4f else 1f) }
        for (s in intArrayOf(-1, 1)) { n = 0; for (i in 0..20) { val a = -1.45f + 2.9f * i / 20; g(s * (0.66f + cos(a) * (0.16f + 0.10f * l)), sin(a) * 0.33f) }; neon(0.007f, tint, 0.55f) }
    }
    /** The famous curve whose zeros are linked to the primes. */
    private fun zetaCard() {
        axes(); val k = zeta.size; n = 0; for (i in 0 until k) g(-0.82f + i * 1.66f / (k - 1), -0.52f + zeta[i] * 0.31f); neon(0.006f, -1, 0.30f); val now = (fract(phase[5] * 0.075f) * (k - 1)).toInt(); val a0 = max(0, now - 46)
        for (i in a0..now) { tx[i - a0] = gx(-0.82f + i * 1.66f / (k - 1)); ty[i - a0] = gy(-0.52f + zeta[i] * 0.31f); tc[i - a0] = fade(tint, ((i - a0) / 46f) * on) }; if (now > a0) thread(now - a0 + 1, z * 0.034f); ball(-0.82f + now * 1.66f / (k - 1), -0.52f + zeta[now] * 0.31f, 0.034f, ink3, 1f + flare)
        for (t in floatArrayOf(14.135f, 21.022f, 25.011f, 30.425f, 32.935f, 37.586f, 40.919f, 43.327f)) { val i = t / 45f * (k - 1); ball(-0.82f + t / 45f * 1.66f, -0.52f, 0.016f, ink2, if (abs(i - now) < 9) 2.4f else 0.5f) }
    }
    /** Carnot's engine: heat falls from hot to cold, and the part in between is work. */
    private fun eta() {
        axes(); val hot = 0.10f + 0.36f * (0.5f + 0.5f * sin(phase[6] * 0.55f)) + 0.05f * l; val cold = -0.16f; box(-0.42f, -0.51f, 0.42f, cold, blend(DARK, tint, 0.45f), blend(DARK, tint, 0.18f)); box(-0.42f, cold, 0.42f, hot, blend(ink2, -1, 0.15f), blend(DARK, ink2, 0.65f)); n = 0; g(-0.42f, cold); g(0.42f, cold); g(0.42f, hot); g(-0.42f, hot); neon(0.012f, ink2, 0.9f, true)
        val t = fract(phase[6] * 0.36f) * 4; val u = fract(t); val a = when (t.toInt()) { 0 -> -0.42f + 0.84f * u; 1 -> 0.42f; 2 -> 0.42f - 0.84f * u; else -> -0.42f }; val b = when (t.toInt()) { 0 -> hot; 1 -> hot + (cold - hot) * u; 2 -> cold; else -> cold + (hot - cold) * u }; ball(a, b, 0.036f, -1, 1.2f); val e = (hot - cold) / (hot + 0.56f); note("W", 0f, (hot + cold) / 2, 0.20f, DARK or 0xFF000000.toInt(), 0.9f); note("${(e * 100).toInt()}%", 0.70f, (hot + cold) / 2, 0.15f, ink3)
        note("Th", -0.62f, hot, 0.13f, ink2); note("Tc", -0.62f, cold, 0.13f, tint)
    }
    /** A travelling wave, and the distance from crest to crest. */
    private fun lambda() {
        val k = 0.62f - 0.20f * l; val sh = fract(phase[7] * 0.55f); n = 0; for (i in 0..120) { val x = -0.92f + i * 1.84f / 120; g(x, -0.10f + (0.18f + 0.16f * l) * cos((x / k - sh) * TAU)) }; neon(0.018f, tint); val c = (sh - 1.5f + (if (sh > 0.5f) 0f else 1f)) * k; val y = 0.16f + 0.18f * l; for (s in 0..1) { rule(c + s * k, -0.10f, c + s * k, y + 0.12f, 0.007f, -1, 0.45f); ball(c + s * k, -0.10f + 0.18f + 0.16f * l, 0.028f, ink2) }; arrow(c + k / 2, y + 0.10f, c + k - 0.05f, y + 0.10f, 0.014f, ink2); arrow(c + k / 2, y + 0.10f, c + 0.05f, y + 0.10f, 0.014f, ink2); note("λ", c + k / 2, y + 0.24f, 0.19f, ink2)
    }
    /** A block is pulled by a spring over a moving belt. It sticks, then slips with the beat. */
    private fun mu() {
        val slip = smooth(1 - flare); val x = -0.05f + 0.52f * (1 - flare).coerceIn(0f, 1f) * 0.9f; val a = if (flare > 0.75f) 0.42f - (1 - flare) * 1.9f else x; box(-0.92f, -0.10f, 0.92f, -0.02f, blend(DARK, -1, 0.5f), blend(DARK, -1, 0.25f)); val run = fract(clock * 0.5f); for (i in 0 until 12) { val u = -0.92f + (i + run) * 0.153f; if (u < 0.88f) rule(u, -0.10f, u + 0.04f, -0.02f, 0.010f, DARK or 0xFF000000.toInt(), 0.7f) }
        rule(-0.88f, -0.02f, -0.88f, 0.34f, 0.022f, -1, 0.7f); val x1 = a.coerceIn(-0.3f, 0.6f); n = 0; for (i in 0..48) { val u = i / 48f; g(-0.88f + (x1 - 0.13f + 0.88f) * u, 0.12f + 0.055f * sin(u * TAU * 8) * (if (u < 0.04f || u > 0.96f) 0f else 1f)) }; neon(0.010f, -1, 0.7f); box(x1 - 0.13f, -0.02f, x1 + 0.13f, 0.26f, blend(ink2, -1, 0.25f), blend(DARK, ink2, 0.6f)); n = 0; g(x1 - 0.13f, -0.02f); g(x1 + 0.13f, -0.02f); g(x1 + 0.13f, 0.26f); g(x1 - 0.13f, 0.26f); neon(0.008f, ink2, 0.8f, true)
        n = 0; for (i in 0..4) { val u = -0.9f + i * 0.36f; g(u, -0.56f); g(u + 0.33f, -0.24f); g(u + 0.345f, -0.56f) }; neon(0.011f, tint, 0.9f); rule(-0.9f, -0.22f, 0.9f, -0.22f, 0.007f, -1, 0.35f); if (slip < 0.3f) glow(gx(x1), gy(-0.02f), z * 0.35f, ink2, 0.7f * flare)
    }
    /** A wheel rolls out its own rim: a little more than three times its width. */
    private fun pi() {
        val r = 0.245f; val u = 0.5f - 0.5f * cos(phase[9] * 0.55f); val x = -0.80f + u * TAU * r; rule(-0.92f, -0.42f, 0.92f, -0.42f, 0.010f, -1, 0.45f); for (i in 0..3) { rule(-0.80f + i * 2 * r, -0.47f, -0.80f + i * 2 * r, -0.37f, 0.010f, -1, 0.7f); note("${if (i == 0) "0" else if (i == 1) "d" else if (i == 2) "2d" else ""}", -0.80f + i * 2 * r, -0.56f, 0.11f, -1, 0.7f) }; note("πd", -0.80f + TAU * r, -0.56f, 0.13f, ink2)
        n = 0; for (i in 0..60) { val t = i / 60f * u * TAU; g(-0.80f + r * (t - sin(t)), -0.42f + r * (1 - cos(t))) }; neon(0.007f, ink3, 0.6f); n = 0; g(-0.80f, -0.42f); g(x, -0.42f); neon(0.022f, ink2); n = 0; for (i in 0 until 50) { val a = i * TAU / 50; g(x + cos(a) * r, -0.42f + r + sin(a) * r) }; neon(0.018f, tint, 0.7f + 0.3f * l, true); val a = -TAU / 4 - u * TAU; rule(x, -0.42f + r, x + cos(a) * r, -0.42f + r + sin(a) * r, 0.014f, ink3); ball(x + cos(a) * r, -0.42f + r + sin(a) * r, 0.032f, ink2)
    }
    /** Wood floats, ice barely, and metal sinks. The water is stirred by the music. */
    private fun rho() {
        fun top(x: Float) = 0.12f + 0.030f * sin(x * 7 + phase[10] * 3) * (0.4f + 1.6f * l) + 0.02f * sin(x * 13 - phase[10] * 4) * l
        light = false; for (i in 0 until 24) { val a = -0.84f + i * 0.07f; q(gx(a), gy(top(a)), gx(a + 0.07f), gy(top(a + 0.07f)), gx(a + 0.07f), gy(-0.52f), gx(a), gy(-0.52f), fade(blend(tint, -1, 0.1f), 0.62f * on), fade(blend(DARK, tint, 0.35f), 0.85f * on)) }; pour()
        val r = 0.135f; for (k in 0..2) { val x = -0.52f + k * 0.52f; val y = if (k == 0) top(x) + 0.045f else if (k == 1) top(x) - 0.112f else -0.52f + r; val tilt = (if (k < 2) (top(x + 0.1f) - top(x - 0.1f)) * 2.4f else 0f); val c = when (k) { 0 -> 0xFFB87333.toInt(); 1 -> 0xFFD6F2FF.toInt(); else -> 0xFF9AA3B2.toInt() }; val ca = cos(tilt) * r; val sa = sin(tilt) * r; q(gx(x - ca - sa), gy(y + ca - sa), gx(x + ca - sa), gy(y + ca + sa), gx(x + ca + sa), gy(y - ca + sa), gx(x - ca + sa), gy(y - ca - sa), fade(blend(c, -1, 0.35f), on), fade(blend(DARK, c, 0.6f), on)); pour(); words(when (k) { 0 -> "600"; 1 -> "917"; else -> "2700" }, gx(x), gy(y), z * 0.105f, fade(0xFF10131F.toInt(), on)) }
        light = true; n = 0; for (i in 0..40) { val a = -0.84f + i * 0.042f; g(a, top(a)) }; neon(0.012f, ink3, 0.8f); n = 0; g(-0.86f, 0.40f); g(-0.86f, -0.54f); g(0.86f, -0.54f); g(0.86f, 0.40f); neon(0.012f, -1, 0.5f); for (i in 0 until 8) { val f = fract(phase[10] * 0.4f + i * 0.37f); ball(-0.7f + 1.4f * fract(i * 0.618f), -0.5f + 0.55f * f, 0.012f, ink3, 0.6f * (1 - f)) }
    }
    /** Chance piles up into a bell. */
    private fun sigma() {
        for (i in 0 until 17) { val x = (i - 8) / 8f * 0.86f; val v = exp(-x * x / 0.18f) * (0.72f + 0.30f * m.level(i / 16f)); bell[i] += (v - bell[i]) * 0.2f; val near = abs(x) < 0.31f; box(x - 0.043f, -0.52f, x + 0.043f, -0.52f + bell[i] * 1.0f, if (near) ink2 else blend(DARK, tint, 0.75f), if (near) blend(DARK, ink2, 0.45f) else blend(DARK, tint, 0.25f)) }
        n = 0; for (i in 0..70) { val x = -0.92f + i * 1.84f / 70; g(x, -0.52f + 0.93f * exp(-x * x / 0.18f)) }; neon(0.013f, ink3); for (s in intArrayOf(-1, 1)) rule(s * 0.30f, -0.52f, s * 0.30f, 0.34f, 0.009f, -1, 0.6f); arrow(0f, 0.50f, 0.28f, 0.50f, 0.012f, ink2); arrow(0f, 0.50f, -0.28f, 0.50f, 0.012f, ink2); note("±σ", 0.48f, 0.50f, 0.14f, ink2); rule(-0.92f, -0.52f, 0.92f, -0.52f, 0.010f, -1, 0.4f); val f = fract(phase[11] * 0.9f); ball(0.25f * sin(beat * 2.7f), 0.56f - 0.7f * f * f, 0.022f, -1, 1 - f)
    }
    /** A charge fills up, then runs out. After one tau it is 63 per cent of the way. */
    private fun tau() {
        axes(); val c = fract(phase[12] * 0.16f) * 2; val up = c < 1; val u = if (up) c else c - 1
            fun f(x: Float) = if (up) 1 - exp(-x * 4.6f) else exp(-x * 4.6f)
            rule(-0.82f, 0.40f, 0.86f, 0.40f, 0.007f, -1, 0.35f); n = 0; for (i in 0..60) { val x = i / 60f * u; g(-0.82f + x * 1.62f, -0.52f + 0.92f * f(x)) }; neon(0.018f, if (up) tint else ink2); val x1 = 1 / 4.6f; rule(-0.82f + x1 * 1.62f, -0.52f, -0.82f + x1 * 1.62f, -0.52f + 0.92f * f(x1), 0.008f, -1, 0.6f); rule(-0.82f, -0.52f + 0.92f * f(x1), -0.82f + x1 * 1.62f, -0.52f + 0.92f * f(x1), 0.008f, -1, 0.6f); note(if (up) "63%" else "37%", 0.10f, -0.52f + 0.92f * f(x1), 0.14f, ink3); note("τ", -0.82f + x1 * 1.62f, -0.61f, 0.15f, ink3); ball(-0.82f + u * 1.62f, -0.52f + 0.92f * f(u), 0.036f, ink3, 1f + l)
    }
    /** A frame turns in a magnetic field, and catches more or less of it. */
    private fun phi() {
        val a = phase[13] * 1.2f; val c = cos(a); for (i in 0 until 7) { val x = -0.66f + i * 0.22f; arrow(x, 0.02f, x, 0.56f, 0.009f, tint, 0.55f + 0.4f * l) }; val y0 = 0.28f; light = false; val lit = abs(c); val f = blend(DARK, ink2, 0.35f + 0.6f * lit); val h1 = 0.18f * c; q(gx(-0.38f), gy(y0 + h1), gx(0.52f), gy(y0 + h1 + 0.03f), gx(0.38f), gy(y0 - h1), gx(-0.52f), gy(y0 - h1 - 0.03f), fade(f, 0.80f * on), fade(blend(f, DARK, 0.3f), 0.80f * on)); pour(); light = true; n = 0; g(-0.38f, y0 + h1); g(0.52f, y0 + h1 + 0.03f); g(0.38f, y0 - h1); g(-0.52f, y0 - h1 - 0.03f); neon(0.015f, ink2, 1f, true); arrow(0f, y0, sin(a) * 0.26f, y0 + abs(c) * 0.26f + 0.02f, 0.014f, -1)
        rule(-0.85f, -0.36f, 0.85f, -0.36f, 0.007f, -1, 0.4f); n = 0; for (i in 0..70) { val u = i / 70f; g(-0.85f + 1.7f * u, -0.36f + 0.19f * cos(a - (1 - u) * TAU * 1.5f)) }; neon(0.013f, ink2, 0.9f); ball(0.85f, -0.36f + 0.19f * c, 0.030f, ink3)
    }
    /** Iron-like aluminium is drawn into the field, bismuth pushed out of it. */
    private fun chi() {
        rule(-0.86f, 0f, 0.86f, 0f, 0.009f, -1, 0.45f); rule(0f, -0.54f, 0f, 0.54f, 0.009f, -1, 0.45f); val x = 0.74f * sin(phase[14] * 0.9f); n = 0; g(-0.82f, -0.17f); g(0.82f, 0.17f); neon(0.014f, ink2, 0.8f); n = 0; g(-0.82f, 0.47f); g(0.82f, -0.47f); neon(0.014f, tint, 0.8f); rule(x, -0.54f, x, 0.54f, 0.006f, -1, 0.35f); ball(x, x * 0.207f, 0.036f, ink2, 1 + l); ball(x, -x * 0.573f, 0.036f, tint, 1 + l); note("Al", 0.70f, 0.28f, 0.14f, ink2); note("Bi", 0.70f, -0.28f, 0.14f, tint); note("H", 0.92f, 0.08f, 0.13f, -1, 0.7f); note("M", 0.10f, 0.54f, 0.13f, -1, 0.7f)
    }
    /** A free particle: a packet of waves that moves on and spreads out. */
    private fun psi() {
        val t = fract(phase[15] * 0.13f); val x0 = -0.6f + 1.15f * t; val wide = 0.13f * sqrt(1 + 4.5f * t * t); val k = 0.50f * sqrt(0.13f / wide) * (0.75f + 0.45f * l); val f = smooth(t * 12) * smooth((1 - t) * 10); rule(-0.95f, -0.08f, 0.95f, -0.08f, 0.007f, -1, 0.35f); for (i in 0 until 60) { val a = -0.95f + i * 1.9f / 60; val b = a + 1.9f / 60
            fun e(x: Float) = exp(-(x - x0) * (x - x0) / (2 * wide * wide)) * k * f
            q(gx(a), gy(-0.08f + e(a)), gx(b), gy(-0.08f + e(b)), gx(b), gy(-0.08f - e(b)), gx(a), gy(-0.08f - e(a)), fade(tint, 0.20f * on), fade(ink2, 0.20f * on)) }
        for (j in 0..1) { n = 0; for (i in 0..170) { val x = -0.95f + i * 1.9f / 170; val d = (x - x0) / wide; g(x, -0.08f + exp(-d * d / 2) * k * f * (if (j == 0) cos(x * 40f - phase[15] * 6f) else sin(x * 40f - phase[15] * 6f))) }; neon(if (j == 0) 0.013f else 0.007f, if (j == 0) tint else ink2, if (j == 0) 1f else 0.6f) }
    }
    /** Points on one wheel turn together, but the outer ones move faster. */
    private fun omega() {
        val r = 0.50f; light = false; oval(gx(0f), gy(0f), z * r, z * r, 0f, fade(blend(DARK, tint, 0.30f), on), fade(blend(DARK, tint, 0.14f), on), 0f); pour(); light = true; n = 0; for (i in 0 until 60) { val a = i * TAU / 60; g(cos(a) * r, sin(a) * r) }; neon(0.016f, tint, 0.6f + 0.4f * l, true); val a = phase[16] * 2.1f; rule(0f, 0f, cos(a) * r, sin(a) * r, 0.012f, -1, 0.8f)
        for (k in 1..3) { val q0 = r * k / 3; val x = cos(a) * q0; val y = sin(a) * q0; for (j in 0..16) { val b = a - j * 0.055f; tx[j] = gx(cos(b) * q0); ty[j] = gy(sin(b) * q0); tc[j] = fade(ink2, (1 - j / 16f) * 0.7f * on) }; thread(17, z * 0.020f); arrow(x, y, x - sin(a) * 0.15f * k, y + cos(a) * 0.15f * k, 0.014f, ink2); ball(x, y, 0.028f, ink3) }
    }
    /** Something swings, and draws its own time. */
    private fun nu() {
        val f = 2.2f + 3.2f * l; val y = 0.30f * sin(phase[17] * 5f); rule(-0.72f, -0.42f, -0.72f, 0.42f, 0.009f, -1, 0.4f); n = 0; for (i in 0..150) { val u = i / 150f; g(-0.72f + 1.62f * u, 0.30f * sin(phase[17] * 5f - u * TAU * f) * (1 - 0.15f * u)) }; neon(0.015f, tint); ball(-0.72f, y, 0.055f, ink2, 1.2f); val t = 1.62f / f; rule(-0.72f, -0.46f, -0.72f + t, -0.46f, 0.010f, ink3); rule(-0.72f, -0.50f, -0.72f, -0.42f, 0.010f, ink3); rule(-0.72f + t, -0.50f, -0.72f + t, -0.42f, 0.010f, ink3); note("T", -0.72f + t / 2, -0.56f, 0.12f, ink3)
    }
    /** One, plus a half, plus a third... It grows ever slower and never stops. */
    private fun endless() {
        axes(); val u = fract(phase[18] * 0.085f); n = 0; g(-0.82f, -0.42f); g(0.82f, 0.48f); neon(0.006f, -1, 0.35f); n = 0; for (i in 0..50) { val v = u * i / 50f; val terms = exp(v * 13.8f); val sum = if (terms < 40) { var a = 0f; for (k in 1..terms.toInt()) a += 1f / k; a + (terms - terms.toInt()) / (terms.toInt() + 1) } else ln(terms) + 0.5772f + 0.5f / terms; g(-0.82f + 1.64f * v, -0.52f + sum / 14.4f) }; neon(0.018f, tint); val y = -0.52f + (ln(exp(u * 13.8f)) + 0.5772f * smooth(u * 9) + 1f * (1 - smooth(u * 9))) / 14.4f; ball(-0.82f + 1.64f * u, y, 0.036f, ink3, 1 + flare)
        // The sign itself, drawn by a running light
        for (j in 0..40) { val a = phase[18] * 2.4f - j * 0.15f; val d = 1 + sin(a) * sin(a); tx[j] = gx(0.42f + 0.32f * cos(a) / d); ty[j] = gy(-0.22f + 0.32f * sin(a) * cos(a) / d); tc[j] = fade(blend(ink2, -1, 0.3f * (1 - j / 40f)), (1 - j / 46f) * on) }; thread(41, z * 0.030f)
    }
    /** The loudness of the last moments, and the bands of right now. */
    private fun song() {
        for (i in 0 until 24) { val x = -0.86f + i * 0.0748f; val v = m.level(i / 23f); box(x - 0.026f, -0.52f, x + 0.026f, -0.50f + v * 0.80f, tone(i / 23f), blend(DARK, tone(i / 23f), 0.4f)) }; n = 0; for (i in 0 until wave.size) g(-0.88f + i * 1.76f / wave.size, 0.30f + (wave[(waveAt + 1 + i) % wave.size] - 0.3f) * 0.6f); neon(0.012f, ink3, 0.9f)
    }
}
