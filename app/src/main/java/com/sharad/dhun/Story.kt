package com.sharad.dhun

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/* The story of a song: where it is calm, where it builds up, where it breaks loose and where it ends. No Android code, so it can be tested. */

/**
 * Follows how a song goes, over seconds rather than beats. It listens a little ahead of what is heard, so a drop is known by the time it sounds.
 * Give it the plain loudness of the low, middle and high notes, before anything evens them out.
 */
class Story {
    /** How full the music is compared with the rest of this song, from 0 to 1. */
    var energy = 0.4f; private set
    /** How strongly it is building up to something. */
    var build = 0f; private set
    /** 1 at the moment everything breaks loose, fading over about three seconds. */
    var drop = 0f; private set
    /** How far the song has come out of its beginning, and how far it still is from its end. Both are 1 for most of the song. */
    var opening = 1f; private set
    var closing = 1f; private set
    /** Goes up by one whenever a new part of the song begins. */
    var parts = 0; private set
    /** True when the part that has just begun is a loud one. */
    var loudPart = false; private set

    private val low = FloatArray(KEEP); private val all = FloatArray(KEEP); private val high = FloatArray(KEEP)
    private var count = 0; private var wait = 0f; private var topLow = 0f; private var topAll = 0f; private var floor = 1f
    private var sumLow = 0f; private var sumAll = 0f; private var sumHigh = 0f; private var sumN = 0
    private var ready = -1f; private var sinceDrop = 99f; private var sincePart = 0f; private var mood = 0; private var held = 0f

    fun reset() { count = 0; wait = 0f; topLow = 0f; topAll = 0f; floor = 1f; sumN = 0; sumLow = 0f; sumAll = 0f; sumHigh = 0f; ready = -1f; sinceDrop = 99f; sincePart = 0f; mood = 0; held = 0f; build = 0f; drop = 0f; energy = 0.4f; loudPart = false }

    private fun mean(a: FloatArray, from: Int, to: Int): Float { var s = 0f; var n = 0; for (i in from until to) if (i < count) { s += a[(count - 1 - i) % KEEP]; n++ }; return if (n == 0) 0f else s / n }

    /**
     * Moves on by [dt] seconds. [bars] go from low notes to high ones and hold what will be heard [ahead] seconds from now. [beat] is true when a beat is
     * heard just now. [at] and [long] are the place in the song and its length in seconds, or negative when not known.
     */
    fun step(dt: Float, bars: FloatArray, ahead: Float, beat: Boolean, at: Float, long: Float) {
        val n = bars.size; val lows = max(1, n / 6); var a = 0f; var b = 0f; var c = 0f
        for (i in 0 until n) { b += bars[i]; if (i < lows) a += bars[i]; if (i >= n * 6 / 10) c += bars[i] }
        sumLow += a / lows; sumAll += b / n; sumHigh += c / max(1, n - n * 6 / 10); sumN++; wait += dt; sinceDrop += dt; sincePart += dt; drop = max(0f, drop - dt / 3f)
        while (wait >= STEP) { wait -= STEP; if (sumN > 0) { val i = count % KEEP; low[i] = sumLow / sumN; all[i] = sumAll / sumN; high[i] = sumHigh / sumN; count++; sumLow = 0f; sumAll = 0f; sumHigh = 0f; sumN = 0; look(ahead) } else break }
        // What was seen coming begins on the beat, or a moment later when there is none
        if (ready >= 0f) { ready -= dt; if (beat && ready < LATE + 0.08f || ready < 0f) { ready = -1f; drop = 1f; sinceDrop = 0f; part(1) } }
        opening = if (at < 0) 1f else smooth3(at / OPEN); closing = if (at < 0 || long < 40f) 1f else smooth3((long - at) / CLOSE)
    }
    private fun part(kind: Int) { mood = kind; held = 0f; sincePart = 0f; parts++; loudPart = kind == 1 }

    private fun look(ahead: Float) {
        val nowLow = mean(low, 0, 2); val nowAll = mean(all, 0, 2); topLow = max(topLow * 0.9995f, mean(low, 0, 12)); topAll = max(topAll * 0.9995f, mean(all, 0, 12)); if (count > 12) floor = min(floor + 0.00004f, mean(all, 0, 12))
        val slow = mean(all, 0, 16); val span = max(0.06f, topAll - floor); val e = if (topAll < 0.03f) 0f else ((slow - topAll + span) / span).coerceIn(0f, 1f); energy += (e - energy) * 0.10f
        if (count < 40) return
        // Building up: louder and brighter than a few seconds ago while the bass holds back
        val rise = ((mean(all, 0, 14) - mean(all, 40, 70)) * 7f).coerceIn(0f, 1f); val bright = ((mean(high, 0, 14) - mean(high, 40, 70)) * 7f).coerceIn(0f, 1f); val held1 = ((topLow - mean(low, 0, 14)) / max(0.05f, topLow) * 3.2f).coerceIn(0f, 1f)
        val want = if (topLow < 0.05f || sinceDrop < 4f) 0f else held1 * (0.65f * bright + 0.55f * rise).coerceIn(0f, 1f); build += (want - build) * (if (want > build) 0.05f else 0.10f)
        // Breaking loose: the bass is back at full strength after some seconds without it
        val wasLow = mean(low, 4, 40); val wasAll = mean(all, 4, 30)
        // In steady music an equally strong kick was heard a moment ago, so it has to beat the best of the last two seconds
        var best = 0f; for (i in 3..20) best = max(best, mean(low, i, i + 2))
        if (ready < 0f && sinceDrop > 9f && nowLow > topLow * 0.86f && nowLow - wasLow > max(0.09f, topLow * 0.14f) && nowLow > best * 1.08f && (nowAll > topAll * 0.30f)) ready = max(0f, ahead - 2 * STEP) + LATE
        // Quieter or fuller for a while: another part, without a bang
        val kind = if (energy < 0.32f) -1 else if (energy > 0.62f) 1 else 0; if (kind != 0 && kind != mood && sincePart > 12f) { held += STEP; if (held > 2.5f) part(kind) } else held = 0f
    }
    private fun smooth3(x: Float): Float { val q = x.coerceIn(0f, 1f); return q * q * (3 - 2 * q) }

    companion object { private const val STEP = 0.1f; private const val KEEP = 80; private const val LATE = 0.25f; private const val OPEN = 9f; private const val CLOSE = 11f }
}

/** What the whole picture does with the story: how much larger it is, how fast its time runs, and how much light is held back at the edges. */
class Telling {
    var zoom = 1f; private set
    var pace = 1f; private set
    var shade = 0f; private set
    private var push = 0f; private var speed = 0f

    /** [on] is false when the story should not show. [soft] is for eyes that are sensitive to flashing. */
    fun step(dt: Float, s: Story, on: Boolean, soft: Boolean) {
        val far = if (on) s.opening * s.closing else 1f; val b = if (on) s.build else 0f; val d = if (on) s.drop else 0f; val e = if (on) s.energy else 0.6f
        // The picture leans in while the music builds, and springs back when it breaks loose
        val aim = 0.085f * b - (if (soft) 0.02f else 0.05f) * d * d + 0.03f * (e - 0.6f) - 0.05f * (1 - far); speed += ((aim - push) * 34f - speed * 9f) * min(dt, 0.04f); push += speed * min(dt, 0.04f)
        // Drawn smaller than the screen it would show its edges
        zoom = max(1f, 1f + push)
        val goal = (0.60f + 0.55f * e + 0.55f * b + (if (soft) 0.3f else 1.1f) * d) * (0.35f + 0.65f * far); pace = if (on) goal else 1f
        val dark = (0.55f * (1 - far) + 0.42f * b * b + 0.22f * (0.45f - e).coerceAtLeast(0f)) * (1 - d); shade += ((if (on) dark else 0f) - shade) * min(1f, dt * 4f)
    }
}

/** Sparks, rings and gathering light that the story lays over any visual. */
class StoryLight(private val rnd: Random = Random.Default) : Space() {
    private class Spark(var x: Float, var y: Float, var u: Float, var v: Float, val c: Float, val long: Float) { var age = 0f }
    private val sparks = ArrayList<Spark>(); private var had = 0f; private var clock = 0f
    val busy get() = sparks.isNotEmpty()

    fun draw(easel: Easel, mood: Mood, colours: IntArray, s: Story, soft: Boolean) {
        if (s.build < 0.04f && s.drop <= 0f && sparks.isEmpty()) { had = 0f; return }
        if (!begin(easel, mood, colours)) return
        val dt = min(0.05f, m.dt); clock += dt; val far1 = far; light = true
        if (s.drop > 0.9f && had < 0.5f) for (i in 0 until (if (soft) 40 else 130)) { val a = rnd.nextFloat() * TAU; val v = 0.25f + 1.15f * rnd.nextFloat() * rnd.nextFloat() + 0.25f; sparks += Spark(cx, cy, kotlin.math.cos(a) * v * far1 * 1.5f, kotlin.math.sin(a) * v * far1 * 1.5f, rnd.nextFloat(), 1.1f + 1.7f * rnd.nextFloat()) }
        had = s.drop
        // While it builds, specks of light are drawn in from the edges, faster and faster
        if (s.build > 0.04f) for (i in 0 until 90) { val q = fract(i * 0.618f + clock * (0.22f + 0.75f * s.build) * (0.7f + 0.6f * fract(i * 0.377f))); val a = i * 2.39996f + q * 0.8f; val r = far1 * (1.02f - 0.74f * q * q); val on = s.build * kotlin.math.sin(q * 3.14159f); val x = cx + kotlin.math.cos(a) * r; val y = cy + kotlin.math.sin(a) * r; val r2 = r + s1() * (0.04f + 0.16f * q * s.build); streak(x, y, cx + kotlin.math.cos(a) * r2, cy + kotlin.math.sin(a) * r2, s1() * 0.0058f, tone(fract(i * 0.29f)), 0.95f * on) }
        if (s.drop > 0f) {
            val t = (1 - s.drop) * 3f // seconds since
            if (!soft) glow(cx, cy, far1 * (0.35f + 0.9f * min(1f, t * 2)), blend(tone(0.7f), -1, 0.5f), 0.55f * exp(-t * 5f))
            light = false; pour(); e.add = true
            for (k in 0..2) { val q = (t - k * 0.11f) / 1.15f; if (q <= 0f || q >= 1f) continue; val r = far1 * 1.15f * (1 - (1 - q) * (1 - q)); n = 0; for (i in 0..96) { val a = i * TAU / 96; p(cx + kotlin.math.cos(a) * r, cy + kotlin.math.sin(a) * r) }; glowing(s1() * (0.010f - 0.002f * k) * (1 - q) + 1f, tone(k / 2f), (1 - q) * (if (soft) 0.35f else 0.85f)) }
            e.add = false; light = true
        }
        for (x in sparks) { x.age += dt; val slow = exp(-dt * 1.5f); x.u *= slow; x.v = x.v * slow + dt * s1() * 0.10f; x.x += x.u * dt; x.y += x.v * dt; val on = (1 - x.age / x.long).coerceAtLeast(0f); val d = sqrt(x.u * x.u + x.v * x.v) + 1e-3f; val long = min(s1() * 0.10f, d * 0.055f) + 1f; streak(x.x, x.y, x.x - x.u / d * long, x.y - x.v / d * long, s1() * 0.0042f, tone(x.c), on * on) }
        sparks.removeAll { it.age >= it.long }
        light = false; pour(); e.add = false
    }
    private fun s1() = s
}

/** What kind of places a journey passes through. Each holds quiet places first, and lively ones after them. */
enum class Trip(val label: String, val calm: List<VizStyle>, val wild: List<VizStyle>) {
    Song("Match the song", emptyList(), emptyList()),
    Everywhere("Everywhere", emptyList(), emptyList()),
    Cosmic("Cosmic", listOf(VizStyle.Nebula, VizStyle.Collision, VizStyle.Einstein, VizStyle.Well, VizStyle.Symphony, VizStyle.Creation, VizStyle.Web, VizStyle.Golden, VizStyle.Moons, VizStyle.Reactor), listOf(VizStyle.Cathedral, VizStyle.Warp, VizStyle.Einstein, VizStyle.Nebula, VizStyle.Bodies, VizStyle.Tunnel, VizStyle.Horizon, VizStyle.River, VizStyle.Symphony, VizStyle.Golden)),
    Desi("India", listOf(VizStyle.Rangoli, VizStyle.Boats, VizStyle.Sitar, VizStyle.Raga, VizStyle.Palace, VizStyle.Indraloka), listOf(VizStyle.Holi, VizStyle.Apsaras, VizStyle.Tala, VizStyle.Rangoli, VizStyle.Fire, VizStyle.Indraloka, VizStyle.Kaleido)),
    Maths("Mathematical", listOf(VizStyle.Mandelbrot, VizStyle.Hopf, VizStyle.Fibonacci, VizStyle.Rose, VizStyle.Mobius, VizStyle.Lorenz, VizStyle.Golden, VizStyle.Prisms), listOf(VizStyle.Penrose, VizStyle.Fourier, VizStyle.Poincare, VizStyle.Apollonius, VizStyle.Koch, VizStyle.Wolfram, VizStyle.Tesseract, VizStyle.Squares)),
    Science("Scientific", listOf(VizStyle.Schrodinger, VizStyle.Huygens, VizStyle.Fresnel, VizStyle.Dna, VizStyle.Greek, VizStyle.Web, VizStyle.Reactor), listOf(VizStyle.Chladni, VizStyle.Tesla, VizStyle.Young, VizStyle.Paint, VizStyle.Pendulum, VizStyle.Horizon, VizStyle.Hologram)),
    Peaceful("Peaceful", listOf(VizStyle.Ripples, VizStyle.Boats, VizStyle.Ocean, VizStyle.Rainy, VizStyle.Aurora, VizStyle.Raga, VizStyle.Nebula, VizStyle.Lake, VizStyle.Silk, VizStyle.Bubbles, VizStyle.Blossom, VizStyle.Jellyfish, VizStyle.Strands), listOf(VizStyle.Samurai, VizStyle.Fresnel, VizStyle.Tree, VizStyle.Pools, VizStyle.Indraloka, VizStyle.River, VizStyle.Veils, VizStyle.Worldtree, VizStyle.Petals, VizStyle.Palace)),
    Party("Party", listOf(VizStyle.Mirrorball, VizStyle.Vinyl, VizStyle.Groove, VizStyle.Mirrors, VizStyle.Hologram), listOf(VizStyle.Dancefloor, VizStyle.Crowd, VizStyle.Stairs, VizStyle.Blades, VizStyle.Lasers, VizStyle.Squares, VizStyle.Lightroom, VizStyle.Ledtunnel, VizStyle.Threads, VizStyle.Pillars, VizStyle.Drum, VizStyle.Comets)),
    Dream("Dreamlike", listOf(VizStyle.Turing, VizStyle.Julia, VizStyle.Chrome, VizStyle.Raphson, VizStyle.Swirl, VizStyle.Folds, VizStyle.Stardust, VizStyle.Glass, VizStyle.Jellyfish, VizStyle.Prisms, VizStyle.Strands), listOf(VizStyle.Kaleido, VizStyle.Apollonius, VizStyle.Tunnel, VizStyle.Mandelbrot, VizStyle.Voronoi, VizStyle.Plume, VizStyle.Veils, VizStyle.Threads, VizStyle.Comets, VizStyle.Petals)),
    Worlds("Far worlds", listOf(VizStyle.Indraloka, VizStyle.Ocean, VizStyle.Rainy, VizStyle.Nebula, VizStyle.Lake, VizStyle.Creation, VizStyle.Moons, VizStyle.Palace, VizStyle.Blossom, VizStyle.Worldtree, VizStyle.City), listOf(VizStyle.Cathedral, VizStyle.Apsaras, VizStyle.Samurai, VizStyle.Stairs, VizStyle.City, VizStyle.Blades, VizStyle.Indraloka, VizStyle.Skyline, VizStyle.Street)),
}

/** The next stop of a journey: another place than the last few, quiet or lively as the music is. [able] is everything this device can show. */
fun nextStop(trip: Trip, lively: Boolean, past: List<VizStyle>, able: List<VizStyle>, r: Random): VizStyle {
    val mine = (if (trip == Trip.Everywhere || trip == Trip.Song) able.filter { if (lively) vim(it) >= 0.45f else vim(it) <= 0.55f } else if (lively) trip.wild else trip.calm).filter { it in able }
    val rest = (if (trip == Trip.Everywhere || trip == Trip.Song) able else trip.calm + trip.wild).filter { it in able }
    val now = past.lastOrNull(); val memory = past.takeLast(if (trip == Trip.Everywhere || trip == Trip.Song) 12 else 3)
    return mine.filter { it !in memory }.randomOrNull(r) ?: rest.filter { it !in memory }.randomOrNull(r) ?: rest.filter { it != now }.randomOrNull(r) ?: able.first { it != now }
}
