package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/* Outlines for the floating player. Pure maths, so it can be unit tested. */

/** The unusual shapes, and the skins, which draw themselves. */
enum class FloatShape(val label: String, val skin: Boolean = false) {
    Classic("Classic"), Disc("Disc"), Blob("Blob"), Splat("Splat"), Flower("Flower"), Burst("Burst"), Gear("Gear"), Star("Star"), Gem("Gem"),
    Cat("Cat"), Bear("Bear"), Bunny("Bunny"), Imp("Imp"), Ghost("Ghost"), Robot("Robot"), Planet("Planet"), Drop("Drop"), Cloud("Cloud"),
    Metal("Brushed metal", true), Cassette("Cassette", true), Terminal("Terminal", true), HiFi("Hi-fi receiver", true), Glass("Frosted glass", true), Ticker("Edge ticker", true),
    Vinyl("Vinyl", true), Accent("Cover colours", true), Hud("Cyber HUD", true), Handheld("Pixel handheld", true), Paper("Paper", true), Invisible("Invisible", true),
}

const val OUTLINE = 360

/**
 * Distance from the centre to the edge, clockwise from the top, where 1 is the circle that holds the buttons.
 * Every outline stays outside that circle, so the buttons always fit.
 */
fun outline(kind: FloatShape, seed: Int): FloatArray {
    val r = Random(seed * 31 + kind.ordinal)
    val pi = PI.toFloat()
    /** Shortest distance between two directions, in degrees. */
    fun away(a: Float, b: Float): Float { val d = abs(a - b) % 360; return min(d, 360 - d) }
    fun point(a: Float, at: Float, wide: Float) = max(0f, 1 - away(a, at) / wide)
    fun ball(a: Float, at: Float, wide: Float): Float { val d = away(a, at) / wide; return if (d < 1) sqrt(1 - d * d) else 0f }
    fun box(a: Float, power: Float): Float { val s = abs(sin(a * pi / 180)); val c = abs(cos(a * pi / 180)); return (s.pow(power) + c.pow(power)).pow(-1 / power) }

    val waves = List(4) { Triple(r.nextInt(2, 7), r.nextFloat() * 2 * pi, 0.3f + 0.7f * r.nextFloat()) }
    val drops = List(9) { Triple(it * 40f + r.nextFloat() * 24 - 12, 9f + r.nextFloat() * 9, 0.12f + 0.32f * r.nextFloat()) }
    val petals = 5 + (seed.mod(4))
    val spikes = 11 + seed.mod(4) * 2
    val puffs = List(7) { Triple(it * 360f / 7 + r.nextFloat() * 14 - 7, 27f + r.nextFloat() * 7, 0.16f + 0.12f * r.nextFloat()) }
    return FloatArray(OUTLINE) { i ->
        val a = i * 360f / OUTLINE
        val t = a * pi / 180
        when (kind) {
            FloatShape.Classic, FloatShape.Disc -> 1.06f
            FloatShape.Blob -> { val s = waves.sumOf { (sin(it.first * t + it.second) * it.third).toDouble() }.toFloat() / waves.sumOf { it.third.toDouble() }.toFloat(); 1.20f + 0.15f * (s * 1.5f).coerceIn(-1f, 1f) }
            FloatShape.Splat -> 1.05f + drops.maxOf { (at, wide, tall) -> tall * ball(a, at, wide).pow(0.8f) }
            FloatShape.Flower -> 1.05f + 0.24f * abs(cos(t * petals / 2)).pow(0.7f)
            FloatShape.Burst -> { val p = (a * spikes / 360) % 1f; 1.05f + 0.26f * (1 - abs(p * 2 - 1)) }
            FloatShape.Gear -> { val p = (a * 12 / 360 + 0.5f) % 1f; 1.07f + 0.15f * ((0.36f - abs(p - 0.5f)) * 9).coerceIn(0f, 1f) }
            FloatShape.Star -> { val p = (a / 72) % 1f; val q = abs(p * 2 - 1); 1.05f + 0.43f * q.pow(1.5f) }
            FloatShape.Gem -> { val d = away(a % 60, 30f); 1.07f * cos(pi / 6) / cos(d * pi / 180) / cos(pi / 6) }
            FloatShape.Cat -> 1.06f + 0.40f * max(point(a, 38f, 21f), point(a, 322f, 21f))
            FloatShape.Bear -> 1.06f + 0.27f * max(ball(a, 42f, 20f), ball(a, 318f, 20f))
            FloatShape.Bunny -> 1.05f + 0.45f * max(ball(a, 22f, 13f), ball(a, 338f, 13f)).pow(0.55f)
            FloatShape.Imp -> 1.06f + 0.42f * max(point(a, 34f, 15f), point(a, 326f, 15f)).pow(1.5f) + 0.20f * point(a, 180f, 12f)
            FloatShape.Ghost -> if (a < 90 || a > 270) 1.07f else { val b = min(1.07f * box(a, 7f), 1.36f); val foot = away(a, 180f); if (foot < 44) b + 0.07f * cos(foot * pi / 11) else b }
            FloatShape.Robot -> { val b = 1.05f * min(box(a, 6f), 1.28f); max(b, max(if (away(a, 0f) < 2.5f) 1.33f else 0f, 1.23f + 0.12f * ball(a, 0f, 5.5f) - (if (away(a, 0f) < 5.5f) 0f else 1f))) + 0.10f * max(flat(away(a, 90f), 11f), flat(away(a, 270f), 11f)) }
            FloatShape.Planet -> { val e = (a - 72 + 360) % 360; 1.05f + 0.43f * max(ball(e, 0f, 9f), ball(e, 180f, 9f)).pow(0.7f) }
            FloatShape.Drop -> 1.05f + 0.43f * point(a, 0f, 46f).pow(1.8f)
            FloatShape.Cloud -> { val b = 1.05f + puffs.maxOf { (at, wide, tall) -> tall * ball(a, at, wide) }; if (away(a, 180f) < 55) min(b, 1.06f / cos(away(a, 180f) * pi / 180).coerceAtLeast(0.6f)).coerceAtLeast(1.05f) else b }
            else -> 1.06f
        }.coerceIn(1.04f, 1.5f)
    }
}

private fun flat(d: Float, wide: Float) = ((wide - d) / 2).coerceIn(0f, 1f)

/** Always a different shape from the one showing. Classic is left out, since it isn't a surprise. */
fun rollShape(now: FloatShape, r: Random): Pair<FloatShape, Int> = FloatShape.entries.filter { it != now && it != FloatShape.Classic }.random(r) to r.nextInt(1, 10_000)

/** Where a meter needle points, from 0 to 1, with 0 dB (the start of the red) at 0.75. */
fun meter(rms: Float): Float = ((20 * kotlin.math.log10(rms + 1e-6f) + 34) / 32).coerceIn(0f, 1f)

/** Radius of the tape on each cassette reel. The same tape is shared, so the areas add up to a constant. */
fun reels(at: Float, hub: Float, full: Float): Pair<Float, Float> {
    val a = full * full - hub * hub
    return sqrt(hub * hub + a * (1 - at)) to sqrt(hub * hub + a * at)
}
