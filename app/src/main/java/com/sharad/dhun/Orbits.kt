package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/* A young sun whose planets throw their shadows across a disc of dust, and a flight over planets covered in cloud. Gallery.kt paints both; here everything in them is moved. */

class OrbitStage(private val rnd: Random) : Halls() {
    private val made = HashMap<VizStyle, Effect>()
    // How far from the sun, how large, and where each one starts
    private val orbit = floatArrayOf(2.45f, 3.15f, 3.95f, 4.85f, 6.6f, 8.6f, 10.3f, 11.8f)
    private val big = floatArrayOf(0.13f, 0.21f, 0.23f, 0.17f, 0.62f, 0.47f, 0.31f, 0.29f)
    private val turn0 = floatArrayOf(2.75f, 4.15f, 3.45f, 2.55f, 3.85f, 3.0f, 2.55f, 2.15f).also { for (i in it.indices) it[i] += (rnd.nextFloat() - 0.5f) * 0.3f }
    private var years = 0f
    /** Waves of light that run outwards from the sun, one for every beat: how far each has come, and how strong it is. */
    private val waves = FloatArray(8); private var next = 0; private var seen = 0
    // The flight
    private var way = 0f; private var kind = 0; private var since = 0f; private var veil = 1f; private var wasHigh = false; private var turnAt = 0; private val lean = floatArrayOf(-0.20f, 0.24f, -0.27f)

    fun draw(style: VizStyle, easel: Easel, mood: Mood, colours: IntArray) {
        if (!begin(easel, mood, colours)) return
        val x = made.getOrPut(style) { Effect(style.name.lowercase()) }; live(x); x.put("wow", wow)
        if (style == VizStyle.Planets) planets(x) else clouds(x)
        if (!give(x)) q(0f, 0f, w, 0f, w, h, 0f, h, blend(DARK, tone(0.6f), 0.5f), DARK); light = false; e.add = false
    }

    private fun planets(x: Effect) {
        val up = h > w; years += dt * (0.055f + 0.16f * m.loud + 0.10f * hit * hit + 0.5f * wow); val v = x.numbers.getOrPut("world") { FloatArray(32) }
        for (i in 0 until 8) { val a = turn0[i] + years * 3.1f / orbit[i].pow(1.3f); val l = calm(i / 7f); v[i * 4] = cos(a) * orbit[i]; v[i * 4 + 1] = big[i] * 1.25f + 0.16f * max(0f, hop) * (if (i % 2 == beat % 2) 1f else 0.3f); v[i * 4 + 2] = sin(a) * orbit[i] ; v[i * 4 + 3] = big[i] * (1f + 0.30f * l) }
        if (beat != seen) { seen = beat; waves[next * 2] = 1.3f; waves[next * 2 + 1] = 0.45f + 0.55f * m.bass; next = (next + 1) % 4 }
        for (i in 0 until 4) { waves[i * 2] += dt * 6.5f; waves[i * 2 + 1] *= exp(-dt * 0.75f) }; waves.copyInto(x.numbers.getOrPut("wave") { FloatArray(8) })
        // The camera hangs over the disc and circles a little
        val sway = 0.10f * sin(clock * 0.060f); val near = 1f - 0.10f * m.build + 0.07f * wow; val ex = (if (up) -2.7f else -2.2f) + 11.5f * sin(sway); val ez = -11.5f * cos(sway)
        x.put("eye", ex * near, (if (up) 8.6f else 6.4f) * near + 0.5f * sin(clock * 0.083f), ez * near); x.put("aim", if (up) -2.5f else -2.6f, if (up) -0.6f else -0.3f, if (up) -1.0f else -0.4f); x.put("years", years % 1000f); x.put("zoom", if (up) 1.18f else 1.22f)
        val r = x.numbers.getOrPut("rock") { FloatArray(20) }; val t = h / s / 2; val wide = w / s / 2
        for (i in 0 until 5) { val a = pick(i, 3); val u = fract(a + clock * (0.006f + 0.006f * pick(i, 4))); r[i * 4] = (u * 2.5f - 1.25f) * wide; r[i * 4 + 1] = t * (0.62f + 0.34f * pick(i, 5)) + 0.01f * sin(clock * 0.5f + i) - 0.012f * hop; r[i * 4 + 2] = 0.022f + 0.050f * pick(i, 6).pow(2); r[i * 4 + 3] = i * 7.3f + clock * (0.05f + 0.10f * pick(i, 7)) }
    }

    private fun clouds(x: Effect) {
        since += dt; way = (way + dt * (0.32f + 0.95f * m.loud + 0.35f * hit + 1.6f * wow)) % 4000f
        // A new sky at every big moment, and otherwise after a while, always on a beat
        if (wow > 0.85f && !wasHigh && since > 5f) { wasHigh = true; change() } else if (wow < 0.3f) wasHigh = false
        if (beat != turnAt) { turnAt = beat; if (since > 24f) change() }; veil = max(0f, veil - dt * 1.5f)
        x.put("way", way); x.put("kind", kind.toFloat()); x.put("veil", veil); x.put("lean", lean[kind] + 0.025f * sin(clock * 0.11f)); x.put("since", since); x.put("up", if (h > w) 1f else 0f)
        val v = x.numbers.getOrPut("slow") { FloatArray(16) }; for (i in 0..15) v[i] = calm(i / 15f)
    }
    private fun change() { kind = (kind + 1) % 3; since = 0f; veil = 1f }
}
