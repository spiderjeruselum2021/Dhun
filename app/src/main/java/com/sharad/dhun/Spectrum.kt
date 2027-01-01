package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/* The maths behind the visuals. No Android code, so it can be unit tested. */

/** The last few seconds of sound, written by the player and read by the screen. */
class SoundRing(bits: Int = 18) {
    private val buf = FloatArray(1 shl bits)
    private val mask = (1L shl bits) - 1
    @Volatile var written = 0L; private set
    @Volatile private var validFrom = 0L
    @Volatile var rate = 44100

    fun add(v: Float) { buf[(written and mask).toInt()] = v; written++ }

    /** After a jump, older sound no longer belongs to what is playing. */
    fun cut() { validFrom = written }

    /** Fills [out] with the samples that end at [end]; anything not available is silence. */
    fun read(out: FloatArray, end: Long) {
        val first = end - out.size
        val w = written
        for (i in out.indices) {
            val p = first + i
            out[i] = if (p < validFrom || p >= w || p < 0 || w - p > mask) 0f else buf[(p and mask).toInt()]
        }
    }
}

class Spectrum(private val n: Int = 2048) {
    private val window = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / (n - 1))).toFloat() }
    private val cosT = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }
    private val sinT = FloatArray(n / 2) { sin(2 * PI * it / n).toFloat() }
    private val re = FloatArray(n)
    private val im = FloatArray(n)
    private val mag = FloatArray(n / 2)

    /** Levels from 0 to 1 for [out].size bars, low notes first, spaced the way we hear pitch. */
    fun bars(samples: FloatArray, rate: Int, gain: Float, out: FloatArray) {
        for (i in 0 until n) { re[i] = samples[samples.size - n + i] * window[i]; im[i] = 0f }
        fft()
        for (i in mag.indices) mag[i] = hypot(re[i], im[i]) * 4f / n
        val lo = 45.0
        val hi = min(15000.0, rate * 0.45)
        val hz = rate.toDouble() / n
        for (b in out.indices) {
            val f0 = lo * (hi / lo).pow(b.toDouble() / out.size)
            val f1 = lo * (hi / lo).pow((b + 1.0) / out.size)
            val i0 = f0 / hz
            val i1 = f1 / hz
            var m = 0f
            if (i1 - i0 < 1) {
                val x = (i0 + i1) / 2
                val k = x.toInt().coerceIn(0, mag.size - 2)
                val t = (x - k).toFloat()
                m = mag[k] * (1 - t) + mag[k + 1] * t
            } else for (k in i0.toInt()..min(i1.toInt(), mag.size - 1)) m = max(m, mag[k])
            // Treble is naturally quieter, so it is lifted to keep the right-hand bars alive.
            val lift = 3.0 * log10(f0 / 100) / log10(2.0)
            val db = 20 * log10(m.toDouble() + 1e-7) + lift
            out[b] = (((db + 58) / 58) * gain).toFloat().coerceIn(0f, 1f)
        }
    }

    /** Plain strengths of each frequency for the stretch of [x] starting at [from]. */
    fun magnitudes(x: FloatArray, from: Int, out: FloatArray) {
        for (i in 0 until n) { re[i] = x[from + i] * window[i]; im[i] = 0f }
        fft()
        for (i in out.indices) out[i] = hypot(re[i], im[i]) * 4f / n
    }

    private fun fft() {
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val a = re[i]; re[i] = re[j]; re[j] = a; val b = im[i]; im[i] = im[j]; im[j] = b }
        }
        var len = 2
        while (len <= n) {
            val half = len / 2
            val step = n / len
            var i = 0
            while (i < n) {
                for (k in 0 until half) {
                    val c = cosT[k * step]; val s = -sinT[k * step]
                    val x = re[i + k + half] * c - im[i + k + half] * s
                    val y = re[i + k + half] * s + im[i + k + half] * c
                    re[i + k + half] = re[i + k] - x; im[i + k + half] = im[i + k] - y
                    re[i + k] += x; im[i + k] += y
                }
                i += len
            }
            len = len shl 1
        }
    }
}

/** Bars jump up with the beat and fall back smoothly, with a cap that hangs for a moment before dropping. */
class Levels(val size: Int) {
    val target = FloatArray(size)
    val bar = FloatArray(size)
    val cap = FloatArray(size)
    private val hold = FloatArray(size)
    private val speed = FloatArray(size)

    fun step(dt: Float, fall: Float) {
        for (i in 0 until size) {
            val t = target[i]
            bar[i] = if (t > bar[i]) bar[i] + (t - bar[i]) * min(1f, dt * 28) else max(t, bar[i] - dt * fall)
            if (bar[i] >= cap[i]) { cap[i] = bar[i]; hold[i] = 0.35f; speed[i] = 0f }
            else if (hold[i] > 0) hold[i] -= dt
            else { speed[i] += dt * 2.2f; cap[i] = max(bar[i], cap[i] - speed[i] * dt) }
        }
    }

    // Asked for many times in every picture, so nothing is made along the way
    val loud: Float get() = mean(size)
    val bass: Float get() = mean(max(1, size / 6))
    private fun mean(n: Int): Float { var s = 0f; for (i in 0 until n) s += bar[i]; return s / n }
}

/** Follows the sound being heard, which is a little behind the sound being prepared. */
class PlayHead {
    private var at = -1.0
    fun advance(dt: Float, written: Long, rate: Int, delaySec: Float): Long {
        val want = written - delaySec.toDouble() * rate
        at += dt * rate
        at = if (at < 0 || abs(want - at) > rate * 0.25) want else at + (want - at) * 0.06
        return at.toLong()
    }
}

/** Where a wave should start being drawn so that it stands still instead of jittering. */
fun waveStart(s: FloatArray, room: Int): Int {
    for (i in 1 until room) if (s[i - 1] < 0 && s[i] >= 0) return i
    return 0
}

/**
 * The colours of the rainbow from red (0) to violet (1), all moved round the circle by [phase]. "tone" in Effects.kt works them out in the same way.
 * Yellow and cyan look lighter than blue, so blue is lifted a little.
 */
fun rainbow(q: Float, phase: Float): Int {
    val x = q.coerceIn(0f, 1f) * 0.84f + phase; var c = 0xFF
    for (k in 0..2) c = (c shl 8) or ((0.55f + 0.60f * cos(2 * PI.toFloat() * (x - k / 3f))).coerceIn(0.08f, 1f) * 255).toInt()
    return c
}

/** Which family a visual belongs to. */
enum class Family(val label: String) { Stage("Stage"), India("India"), Worlds("Worlds"), Nature("Nature"), Space("Space"), Flow("Flow"), Patterns("Patterns"), Shapes("Shapes"), Science("Science"), Meters("Meters") }

/** [maths] is true for everything in Patterns.kt and Physics.kt. Those marked [chip] can only be drawn by the graphics chip, on Android 13 or later. */
enum class VizStyle(val label: String, val maths: Boolean = false, val chip: Boolean = false, val physics: Boolean = false, val club: Boolean = false) { Bars("Bars"), Mirror("Mirror bars"), Wave("Wave"), Ring("Ring"), Swirl("Swirl"),
    Blocks("Blocks"), Ridges("Mountains"),
    Edges("Edge burst"), Pools("Colour pools"), Glitch("Glitch"), Chrome("Liquid chrome"),
    Falling("Falling"), Neon("Neon rain"), Video("Your videos"),
    Pythagoras("Pythagoras squares", true), Fibonacci("Fibonacci seeds", true), Newton("Newton light", true), Euler("Euler spring", true),
    Gauss("Gauss hills", true), Fourier("Fourier wheels", true), Sierpinski("Sierpiński triangles", true), Cantor("Cantor rings", true),
    Pascal("Pascal numbers", true), Koch("Koch curves", true), Mandelbrot("Mandelbrot dive", true), Lorenz("Lorenz butterfly", true), Voronoi("Voronoi cells", true),
    Hilbert("Hilbert maze", true), Penrose("Penrose tiles", true), Lissajous("Lissajous loops", true), Conway("Conway life", true), Turing("Turing skin", true),
    Poincare("Poincaré tiles", true, true), Apollonius("Apollonius circles", true, true), Julia("Julia sets", true, true), Raphson("Newton roots", true, true), Hopf("Hopf rings", true),
    Tables("Times tables", true), Tesseract("Four dimensions", true),
    Einstein("Einstein black hole", true, true, true), Young("Young double slit", true, true, true), Schrodinger("Schrödinger atom", true, true, true), Chladni("Chladni sand", true, true, true), Fresnel("Fresnel soap film", true, true, true),
    Pendulum("Double pendulum", true, false, true), Huygens("Huygens pendulums", true, false, true), Bodies("Three bodies", true, false, true),
    Dna("DNA sequencing", true, false, true),
    Paint("Dancing paint", true, false, true), Well("Curved spacetime", true, false, true), Warp("Warp drive", true, false, true), Greek("Greek letters", true, false, true),
    Nebula("Nebula journey", true, true), Collision("Galaxy collision", true),
    Ocean("Glowing ocean", true), Tree("Fractal tree", true),
    Raga("Raga mandala", true), Fifths("Circle of fifths", true), Tala("Teentaal wheel", true), Print("Song fingerprint", true),
    Indraloka("Indraloka", true), Rainy("Rainy window", true, true), Samurai("Samurai field", true),
    Mobius("Möbius strip", true), Knots("Knots", true), Plato("Platonic solids", true),
    Rose("Rose curves", true), Gielis("Superformula", true), Wolfram("Rule 30", true),
    Symphony("Cosmic symphony", true, true), Golden("Golden galaxy", true, true), Bubbles("Spiral universe", true, true), River("Star river", true, true),
    Horizon("Black hole", true, true), Web("Cosmic web", true, true), Creation("Star pillars", true, true), Lake("Milky Way lake", true, true),
    Skyline("Night skyline", true, true), Street("Rain street", true, true), Squares("Neon gates", true, true), Lightroom("Room of lights", true, true), Mirrors("Infinity mirror", true, true), Ledtunnel("Light tunnel", true, true),
     Stardust("Stardust", true, true), Silk("Silk ribbons", true, true), Plume("Smoke of sparks", true, true), Folds("Liquid folds", true, true), Threads("Threads of light", true, true), Veils("Rainbow veils", true, true), Glass("Glass bubble", true, true),
    Pillars("Ring of light", true, true), Hologram("Hologram table", true, true), Drum("Crystal drum", true, true), Reactor("Sound reactor", true, true),
    Cathedral("Star castle", true, true), Moons("Temple of moons", true, true), Palace("Palace of fountains", true, true), Apsaras("Lotus dancers", true, true), Petals("Petal dance", true, true),
    Blossom("Blossom bridge", true, true), Worldtree("World tree", true, true), Jellyfish("Jellyfish reef", true, true),
    Prisms("Prism cube", true, true), Strands("Silk strands", true, true), Comets("Comet trails", true, true),
    City("Neon city", true, true), Mirrorball("Mirror ball", true, true, club = true), Crowd("Club crowd", true, true, club = true), Lasers("Lasers", true, true, club = true), Tesla("Tesla globe", true, true, true),
    Dancefloor("Dance floor", true, true, club = true), Vinyl("Spinning record", true, true, club = true), Groove("Seventies groove", true, true, club = true),
    Fire("Fire", true, true), Aurora("Northern lights", true, true), Tunnel("Wormhole", true, true), Kaleido("Kaleidoscope", true, true), Ripples("Moonlit water", true, true), Rain("Data rain", true, true),
    Rangoli("Rangoli and lamps", true, true), Holi("Holi", true, true), Boats("River at dusk", true, true), Sitar("Sitar strings", true, true), Stairs("Endless stairs", true, true), Blades("Light blades", true, true, club = true),
    Harbour("Temple harbour", true, true), Summit("Golden peak", true, true),
    Planets("One sun", true, true), Cloudsea("Cloud planets", true, true);

    /** Whether this one is a scene with colours of its own. */
    val painted get() = this in PAINTS
    /** The shelf it stands on. */
    val family get() = STANDS.getValue(this)
}

/** False on devices that cannot run the little programs behind some visuals. Those visuals are then left out. */
var chipVisuals = true

/** What stands on which shelf, in the order in which it is shown there. Every visual has exactly one place. */
val SHELVES: Map<Family, List<VizStyle>> by lazy {
    mapOf(
        Family.Stage to listOf(VizStyle.Blades, VizStyle.Crowd, VizStyle.Lasers, VizStyle.Mirrorball, VizStyle.Dancefloor, VizStyle.Vinyl, VizStyle.Groove, VizStyle.Lightroom, VizStyle.Ledtunnel, VizStyle.Squares, VizStyle.Mirrors, VizStyle.Pillars, VizStyle.Hologram, VizStyle.Drum, VizStyle.Reactor),
        Family.India to listOf(VizStyle.Rangoli, VizStyle.Harbour, VizStyle.Summit, VizStyle.Boats, VizStyle.Holi, VizStyle.Sitar, VizStyle.Apsaras, VizStyle.Palace, VizStyle.Indraloka, VizStyle.Raga, VizStyle.Tala),
        Family.Worlds to listOf(VizStyle.Video, VizStyle.City, VizStyle.Cathedral, VizStyle.Skyline, VizStyle.Street, VizStyle.Moons, VizStyle.Stairs, VizStyle.Samurai, VizStyle.Rainy, VizStyle.Petals, VizStyle.Falling, VizStyle.Neon),
        Family.Nature to listOf(VizStyle.Fire, VizStyle.Aurora, VizStyle.Jellyfish, VizStyle.Lake, VizStyle.Blossom, VizStyle.Worldtree, VizStyle.Ripples, VizStyle.Ocean, VizStyle.Tree),
        Family.Space to listOf(VizStyle.Planets, VizStyle.Cloudsea, VizStyle.Creation, VizStyle.Horizon, VizStyle.Golden, VizStyle.Einstein, VizStyle.Tunnel, VizStyle.River, VizStyle.Web, VizStyle.Collision, VizStyle.Symphony, VizStyle.Bubbles, VizStyle.Nebula, VizStyle.Well, VizStyle.Warp, VizStyle.Bodies),
        Family.Flow to listOf(VizStyle.Silk, VizStyle.Veils, VizStyle.Strands, VizStyle.Comets, VizStyle.Glass, VizStyle.Chrome, VizStyle.Threads, VizStyle.Stardust, VizStyle.Plume, VizStyle.Folds, VizStyle.Pools, VizStyle.Fresnel, VizStyle.Prisms, VizStyle.Swirl),
        Family.Patterns to listOf(VizStyle.Kaleido, VizStyle.Turing, VizStyle.Penrose, VizStyle.Poincare, VizStyle.Mandelbrot, VizStyle.Julia, VizStyle.Raphson, VizStyle.Apollonius, VizStyle.Voronoi, VizStyle.Pythagoras, VizStyle.Koch, VizStyle.Sierpinski, VizStyle.Pascal, VizStyle.Cantor, VizStyle.Hilbert, VizStyle.Conway, VizStyle.Wolfram),
        Family.Shapes to listOf(VizStyle.Tesseract, VizStyle.Gielis, VizStyle.Knots, VizStyle.Hopf, VizStyle.Lissajous, VizStyle.Lorenz, VizStyle.Euler, VizStyle.Rose, VizStyle.Fibonacci, VizStyle.Tables, VizStyle.Mobius, VizStyle.Plato, VizStyle.Gauss, VizStyle.Fourier),
        Family.Science to listOf(VizStyle.Tesla, VizStyle.Dna, VizStyle.Chladni, VizStyle.Young, VizStyle.Schrodinger, VizStyle.Paint, VizStyle.Pendulum, VizStyle.Huygens, VizStyle.Newton, VizStyle.Greek),
        Family.Meters to listOf(VizStyle.Rain, VizStyle.Bars, VizStyle.Mirror, VizStyle.Blocks, VizStyle.Ridges, VizStyle.Ring, VizStyle.Wave, VizStyle.Edges, VizStyle.Glitch, VizStyle.Fifths, VizStyle.Print),
    )
}
private val STANDS: Map<VizStyle, Family> by lazy { SHELVES.flatMap { (f, l) -> l.map { it to f } }.toMap() }

/** Visuals that have gone, and the one that took their place. Saved settings and favourites follow. */
private val GONE = mapOf("Spotlights" to "Lasers", "Stars" to "River", "Plasma" to "Folds", "Fountain" to "Palace", "Plates" to "Chladni", "Panda" to "Blades", "Ride" to "Stairs")
fun styleNamed(name: String): VizStyle? = (GONE[name] ?: name).let { n -> VizStyle.entries.find { it.name == n } }

/** Every visual this device can show. "Your videos" is separate, because it needs a video first. */
fun visuals() = VizStyle.entries.filter { it != VizStyle.Video && (chipVisuals || !it.chip) }

/** The idea behind each visual, in one line. */
val IDEAS = mapOf(
    VizStyle.Bars to "The plain equaliser: low notes on the left, high ones on the right.",
    VizStyle.Mirror to "Glass bars that grow both ways from one line, with their own past behind them.",
    VizStyle.Wave to "The sound itself, woven into a sheet of silk that runs away behind it.",
    VizStyle.Ring to "The cover in a ring of metal, with a glass bar for every note.",
    VizStyle.Swirl to "Each moment of the sound is wound into a spiral and drifts away.",
    VizStyle.Blocks to "Lamps piled up like on an old hi-fi.",
    VizStyle.Ridges to "The last seconds of the song as a range of glowing mountains.",
    VizStyle.Edges to "Tubes of light round the screen. Every note spills its colour inwards.",
    VizStyle.Pools to "Slow pools of colour that push against each other.",
    VizStyle.Glitch to "The cover torn into slices. Every beat pulls its colours apart.",
    VizStyle.Chrome to "Liquid metal that flows with the bass.",
    VizStyle.Falling to "A small figure falls towards a galaxy, pixel by pixel.",
    VizStyle.Neon to "A dancer in a rainy city of neon, keeping time with the song.",
    VizStyle.Fire to "A camp fire. Every tongue of flame is a note, bass in the middle, and the hi-hats throw the sparks.",
    VizStyle.Aurora to "Curtains of light over a frozen lake. Each fold belongs to a note.",
    VizStyle.Tunnel to "A fall through a throat of glowing gas. The bass sends rings of pressure past you.",
    VizStyle.Kaleido to "Cut glass between three mirrors. Every stone lights up with its own note.",
    VizStyle.Ripples to "Lamps on a far shore, and a ring on the water for every beat.",
    VizStyle.Rain to "Six curtains of falling signs. Each column belongs to a note.",
    VizStyle.Rangoli to "Coloured powder poured into a new drawing for every part of the song, ringed by sixteen oil lamps that burn with the notes.",
    VizStyle.Holi to "Every beat throws a handful of colour into the evening sun. At a drop the whole square disappears in it.",
    VizStyle.Boats to "Country boats on a wide river at sunset. Each lantern is a note, and a drop sends up the birds.",
    VizStyle.Sitar to "Close above the strings. Each one swings for its own note, and the thin ones below sing along.",
    VizStyle.City to "A flight between the towers of a wet neon city. Each house has a note of its own and lights up as high as that note is loud; the traffic, the screens and the koi of light play along.",
    VizStyle.Pythagoras to "On a right-angled triangle, the two small squares together equal the big one.",
    VizStyle.Fibonacci to "Seeds placed one golden angle apart, the way a sunflower packs them.",
    VizStyle.Newton to "Glass bends each colour by its own amount, so white light opens into a rainbow.",
    VizStyle.Euler to "A turning point drawn out in time becomes a spring of sines and cosines.",
    VizStyle.Gauss to "The bell curve: where many small chances add up.",
    VizStyle.Fourier to "Any closed curve can be drawn by circles turning on circles.",
    VizStyle.Sierpinski to "A triangle made of three half-size copies of itself.",
    VizStyle.Cantor to "Remove the middle third, then the middle of what is left, for ever.",
    VizStyle.Pascal to "Each number is the sum of the two above it. Colours show what remains after dividing.",
    VizStyle.Koch to "A curve of endless length around a limited space.",
    VizStyle.Mandelbrot to "Square a number, add where you started, repeat. The dark part never escapes.",
    VizStyle.Lorenz to "Weather in three equations: a path that never repeats and never leaves.",
    VizStyle.Voronoi to "Every place belongs to its nearest point.",
    VizStyle.Hilbert to "One line that visits every place in a square.",
    VizStyle.Penrose to "Two tiles that cover the plane without ever repeating.",
    VizStyle.Lissajous to "Two swings at once, in the simple ratios that make musical chords.",
    VizStyle.Conway to "Cells live with two or three neighbours and are born with three.",
    VizStyle.Turing to "Two substances that spread and react, the way a leopard may get its spots.",
    VizStyle.Poincare to "Seven-sided tiles of equal size, possible only where space itself is curved.",
    VizStyle.Apollonius to "Between three circles that all touch, there is always room for one more.",
    VizStyle.Julia to "The Mandelbrot rule with the added number held still. Each number has its own shape.",
    VizStyle.Raphson to "Newton's way of solving an equation. Colour shows which answer each point falls into.",
    VizStyle.Hopf to "The surface of a four-dimensional ball is made of circles, and every two of them are linked.",
    VizStyle.Tables to "Join each number on a circle to its double and a heart appears. Other multiples draw petals.",
    VizStyle.Tesseract to "The shadow of a four-dimensional cube as it turns.",
    VizStyle.Einstein to "Gravity bends light, so you see the far side of the glowing disc above the black hole.",
    VizStyle.Young to "Waves through two slits add up in some places and cancel in others.",
    VizStyle.Schrodinger to "Where the electron in a hydrogen atom is likely to be found.",
    VizStyle.Chladni to "Sand on a singing plate gathers along the lines that stay still.",
    VizStyle.Fresnel to "Light reflected from the front and back of a soap film adds up into colours.",
    VizStyle.Pendulum to "Seven double pendulums start almost alike, and soon each goes its own way: chaos.",
    VizStyle.Huygens to "Pendulums of slightly different lengths drift apart and meet again.",
    VizStyle.Bodies to "Three stars can share one figure-of-eight orbit, bending space as they go.",
    VizStyle.Tesla to "High voltage finds many ways through thin gas to the glass, and lights each one up.",
    VizStyle.Mirrorball to "Hundreds of small mirrors send spots of light wandering round the room.",
    VizStyle.Dancefloor to "A round floor of glass blocks. Each one belongs to a note and rises as high as that note is loud; every drop sends a wave through them.",
    VizStyle.Crowd to "The great screen, the lamps and hundreds of hands, all on the same beat. At a drop, everybody jumps.",
    VizStyle.Lasers to "Fans of laser light cut through the smoke. Every beam in a fan belongs to one note.",
    VizStyle.Vinyl to "A record on a real deck. The light gathers in its fine grooves, the music glows in them, and the mixer shows every note.",
    VizStyle.Groove to "A lava lamp in a room from the seventies. Loud notes swell the wax, and the stripes on the wall grow with the sound.",
    VizStyle.Dna to "The real human gene for insulin, read one letter at a time. A pairs with T, and C with G.",
    VizStyle.Video to "Videos from your own device, one after another, changing with the music.",
    VizStyle.Planets to "Planets in a disc of dust. Every beat sends a wave of light out from their sun, and every orbit glows with its own part of the music.",
    VizStyle.Cloudsea to "A flight over planets covered in cloud. Lightning follows the notes, and the sky changes at the big moments.",
    VizStyle.Harbour to "An old city of temples at sunset. The oars dip and the lamps go out on the beat.",
    VizStyle.Summit to "A temple under a holy mountain. The ring of light round the sun is made of the music.",
    VizStyle.Blades to "Two blades of light in your own hands. It hears each beat a moment before you do, so every cube falls apart on it.",
    VizStyle.Paint to "Jets of paint dance as if on a loudspeaker, low notes in front. The loops are poured by the music too: each colour is one band.",
    VizStyle.Well to "Three clocks circle a black hole. The closer one is to it, the slower its time runs.",
    VizStyle.Warp to "Natário's warp drive: space slides round the ship without being squeezed. Every bright line sets out on a beat.",
    VizStyle.Greek to "Eighteen Greek letters and infinity in glass, with what each stands for moving behind it.",
    VizStyle.Stairs to "You walk through a house of stairs that never ends: up, along and down. At a drop it turns upside down.",
    VizStyle.Nebula to "Gas and dust where stars are born. At a drop the light of the young stars runs out through it.",
    VizStyle.Collision to "Two galaxies meet. Every star follows the pull of both, and long tails are torn out.",
    VizStyle.Ocean to "Jellyfish swim with the beat among plankton that glows with the music.",
    VizStyle.Tree to "Every branch is a smaller copy of the tree. A drop blows all the blossom off, and it buds again.",
    VizStyle.Raga to "The petals are the twelve notes. Sa is taken to be the note heard most.",
    VizStyle.Fifths to "Neighbouring keys share all but one note. The shape joins the notes you hear.",
    VizStyle.Tala to "Sixteen beats in four parts: Dha Dhin Dhin Dha. It counts the beats it hears, so its first may not be the song's.",
    VizStyle.Print to "The whole song wound into one disc, low notes inside. No two songs look alike.",
    VizStyle.Indraloka to "The floating city of Indra, with its towers, falls, dancers and flying chariots.",
    VizStyle.Rainy to "Drops run down the glass and bend the city behind them. Snares bring lightning.",
    VizStyle.Samurai to "Wind crosses the grass with the music, and each beat sends a gust.",
    VizStyle.Mobius to "A strip with a half twist has only one side: follow the light and see.",
    VizStyle.Knots to "Loops that can't be undone without cutting. Each has its own number of crossings.",
    VizStyle.Plato to "Only five solids have the same face everywhere. There can be no sixth.",
    VizStyle.Rose to "The radius swings as the angle turns, and petals appear.",
    VizStyle.Gielis to "One formula with a few numbers makes stars, flowers, shells and squares.",
    VizStyle.Wolfram to "Each cell looks only at the three above it. From that simple rule comes chaos.",
    VizStyle.Symphony to "It travels with the song: a dark cloud, a golden figure, a whirlpool, a bursting star, and one quiet galaxy at the end.",
    VizStyle.Golden to "Its arms open by the golden ratio with every quarter turn, like the squares drawn over it.",
    VizStyle.Bubbles to "Galaxies like beads on one endless spiral.",
    VizStyle.River to "Three streams of dust, for bass, middle and treble, that scatter as they go.",
    VizStyle.Horizon to "The disc seen from its edge. A drop throws a jet out of both poles.",
    VizStyle.Web to "Matter gathers along threads, with clusters of galaxies where they meet.",
    VizStyle.Creation to "Towers of gas and dust where stars are being born, lit from one side.",
    VizStyle.Lake to "The Milky Way over a still lake. The water trembles with the bass.",
    VizStyle.Skyline to "Every tower is a meter: its windows light up as high as its part of the music.",
    VizStyle.Street to "Neon signs on a wet street, each one with its own part of the sound.",
    VizStyle.Squares to "Gates of light, each turned a little further than the last.",
    VizStyle.Lightroom to "Lamps on every wall, repeated without end.",
    VizStyle.Mirrors to "Two rings between two mirrors, seen again and again. A drop pulls them apart.",
    VizStyle.Ledtunnel to "Hoops of light come closer, and the blue columns between them show the sound.",
    VizStyle.Stardust to "Where the flow folds over itself, the dust piles up into threads.",
    VizStyle.Silk to "Nine ribbons of fine net, from low notes to high.",
    VizStyle.Plume to "Two clouds of sparks that twist round each other.",
    VizStyle.Folds to "A thin film whose colour depends on how it leans.",
    VizStyle.Threads to "Thirty-four threads, one for each step from bass to treble.",
    VizStyle.Veils to "Folded nets that shine where their threads lie close together.",
    VizStyle.Glass to "Every cell of the bubble has a film of its own thickness, and so its own rainbow.",
    VizStyle.Pillars to "Every pillar is one note. The ring runs from the low notes to the high ones and back.",
    VizStyle.Hologram to "Rings, cubes and a wave of threads, all made of light and all moved by the song.",
    VizStyle.Drum to "Straight lines that only touch a circle draw the round window in the middle.",
    VizStyle.Reactor to "The sound itself, bent into a ring and hung up in a dark laboratory.",
    VizStyle.Cathedral to "Every window has its own note, so the whole castle lights up with the song.",
    VizStyle.Moons to "The signs on the columns glow when their note sounds.",
    VizStyle.Palace to "The fountains are the equaliser: low notes by the path, high notes at the sides.",
    VizStyle.Apsaras to "The dancers change their pose on the beat, and each lotus opens to one note.",
    VizStyle.Petals to "She dances on the beat while the whirl of petals swells with the notes.",
    VizStyle.Blossom to "Each blossom belongs to one note. Wait a while and a traveller crosses the bridge.",
    VizStyle.Worldtree to "Low notes light the trunk, and high notes the outermost leaves.",
    VizStyle.Jellyfish to "It swims with the beat, and every coral answers to its own note.",
    VizStyle.Prisms to "Clear pyramids split white light into its colours. The points grow with the notes.",
    VizStyle.Strands to "Each bundle follows the same current, and spreads out when its note is loud.",
    VizStyle.Comets to "Trails of light, blue and orange, that rush along with the music.",
)

enum class VizAuto(val label: String) { Off("Never"), Song("With every song"), Half("Every 30 seconds"), Journey("Journey") }

enum class VizColours(val label: String, val stops: List<Int>?) {
    Cover("From cover", null),
    Classic("Classic", listOf(0xFF19C22E.toInt(), 0xFFF5E31B.toInt(), 0xFFF0301C.toInt())),
    Marigold("Marigold", listOf(0xFFE0386F.toInt(), 0xFFF2A900.toInt(), 0xFFFFF0B8.toInt())),
    Ocean("Ocean", listOf(0xFF2757E8.toInt(), 0xFF15C2C9.toInt(), 0xFFC9FFF1.toInt())),
    Neon("Neon", listOf(0xFF8A2BFF.toInt(), 0xFFFF2BC2.toInt(), 0xFF35F2FF.toInt())),
    Ember("Ember", listOf(0xFFB3150A.toInt(), 0xFFFF7A00.toInt(), 0xFFFFE27A.toInt())),
    Cyber("Cyber", listOf(0xFF00CFE6.toInt(), 0xFFFF2A6D.toInt(), 0xFFFFE62E.toInt())),
    Steel("Chrome", listOf(0xFF6D7C99.toInt(), 0xFFC3D0E4.toInt(), 0xFFFFFFFF.toInt())),
    Polar("Northern lights", listOf(0xFF19D9A0.toInt(), 0xFF3F9BFF.toInt(), 0xFFC06BFF.toInt())),
    Galaxy("Galaxy", listOf(0xFF2B5C9E.toInt(), 0xFFE8965A.toInt(), 0xFFFFE6BE.toInt())),
    Rainbow("Rainbow", null),
    Mine("My colours", null),
}

data class Viz(
    val on: Boolean = false,
    val style: VizStyle = VizStyle.Bars,
    val colours: VizColours = VizColours.Classic,
    val hueLow: Float = 200f,
    val hueHigh: Float = 330f,
    val bars: Int = 28,
    val gain: Float = 1f,
    val fall: Float = 1.6f,
    val caps: Boolean = true,
    val delay: Float = 0f,
    val auto: VizAuto = VizAuto.Off,
    /** How easily a sound counts as a beat, and how strongly the picture answers one. */
    val sense: Float = 1f,
    val punch: Float = 1f,
    /** How much changes stand out, and how much each part of the music counts. */
    val life: Float = 0.6f,
    val low: Float = 1f,
    val mid: Float = 1f,
    val high: Float = 1f,
    /** Softer answers to the beat, for eyes that are sensitive to flashing. */
    val gentle: Boolean = false,
    /** Whether the picture follows the story of the song, and where a journey goes. */
    val story: Boolean = true,
    val trip: Trip = Trip.Song,
    /** Whether the painted scenes are shown in the chosen colours instead of their own. */
    val dye: Boolean = false,
) {
    fun save() = listOf(on, style.name, colours.name, hueLow, hueHigh, bars, gain, fall, caps, delay, auto.name, sense, punch, life, low, mid, high, gentle, story, trip.name, dye).joinToString("|")

    companion object {
        fun load(s: String?): Viz = runCatching {
            val p = s!!.split('|')
            Viz(p[0].toBoolean(), (styleNamed(p[1]) ?: VizStyle.Fibonacci.takeIf { p[1].isNotBlank() }!!), VizColours.valueOf(p[2]), p[3].toFloat(), p[4].toFloat(), p[5].toInt().coerceIn(8, 64), p[6].toFloat(), p[7].toFloat(), p[8].toBoolean(), p[9].toFloat(), p.getOrNull(10)?.let { VizAuto.valueOf(it) } ?: VizAuto.Off,
                p.getOrNull(11)?.toFloat() ?: 1f, p.getOrNull(12)?.toFloat() ?: 1f, p.getOrNull(13)?.toFloat() ?: 0.6f, p.getOrNull(14)?.toFloat() ?: 1f, p.getOrNull(15)?.toFloat() ?: 1f, p.getOrNull(16)?.toFloat() ?: 1f, p.getOrNull(17)?.toBoolean() ?: false, p.getOrNull(18)?.toBoolean() ?: true, Trip.entries.find { it.name == p.getOrNull(19) } ?: Trip.Song, p.getOrNull(20)?.toBoolean() ?: false)
        }.getOrDefault(Viz())
    }
}

/** The same visual in the same colours. Finer settings may differ. */
fun Viz.sameLook(o: Viz) = style == o.style && colours == o.colours && (!style.painted || dye == o.dye) && (colours != VizColours.Mine || (hueLow == o.hueLow && hueHigh == o.hueHigh))

/** Puts on a saved favourite. What belongs to the device or to the moment stays as it is. */
fun Viz.wearing(f: Viz) = f.copy(on = on, delay = delay, auto = auto, gentle = gentle, story = story, trip = trip)

/** The favourite [by] places further on, or the first one when none is showing. */
fun stepFavourite(v: Viz, all: List<Viz>, by: Int): Viz {
    if (all.isEmpty()) return v
    val at = all.indexOfFirst { it.sameLook(v) }
    return v.wearing(all[if (at < 0) 0 else (at + by).mod(all.size)])
}

/** A favourite other than the one showing, if there is another. */
fun rollFavourite(v: Viz, all: List<Viz>, r: kotlin.random.Random): Viz = all.filter { !it.sameLook(v) }.randomOrNull(r)?.let { v.wearing(it) } ?: v

/** A fresh look: always a different style, with everything else rolled too. Bluetooth delay and where it shows are left alone. */
fun rollViz(v: Viz, r: kotlin.random.Random): Viz {
    val low = r.nextFloat() * 360
    return v.copy(
        style = visuals().filter { it != v.style }.random(r),
        colours = VizColours.entries.random(r),
        hueLow = low, hueHigh = (low + 60 + r.nextFloat() * 240) % 360,
        bars = r.nextInt(12, 57), gain = 0.75f + r.nextFloat() * 0.75f, fall = 0.7f + r.nextFloat() * 2.5f, caps = r.nextFloat() < 0.65f,
    )
}
