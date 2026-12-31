package com.sharad.dhun

import kotlin.math.abs
import kotlin.random.Random

/* Which visuals suit a song. No Android code, so it can be tested. */

/** What is known about a song. [mood] is one of [MOODS], and [bpm] is 0 when it has no clear beat. */
data class Trait(val category: String?, val mood: String?, val bpm: Int) {
    /** How lively it is, from 0 to 1, or null when it has not been measured. */
    val lively get() = when (MOODS.indexOf(mood)) { 0 -> 0.15f; 1 -> 0.40f; 2 -> 0.66f; 3 -> 0.92f; else -> null }
    val words get() = listOfNotNull(category, mood).joinToString(" · ")
}

/** Visuals for one kind of music: for its quiet passages, and for its loud ones. */
private class Suit(val calm: List<VizStyle>, val wild: List<VizStyle>)

private val filmy = Suit(listOf(VizStyle.Harbour, VizStyle.Rangoli, VizStyle.Palace, VizStyle.Apsaras, VizStyle.Boats, VizStyle.Silk, VizStyle.Blossom), listOf(VizStyle.Holi, VizStyle.Mirrorball, VizStyle.Crowd, VizStyle.Dancefloor, VizStyle.Indraloka, VizStyle.Kaleido, VizStyle.Rangoli))
private val rooted = Suit(listOf(VizStyle.Harbour, VizStyle.Boats, VizStyle.Sitar, VizStyle.Lake, VizStyle.Worldtree, VizStyle.Aurora, VizStyle.Raga), listOf(VizStyle.Fire, VizStyle.Holi, VizStyle.Tala, VizStyle.Apsaras, VizStyle.Rangoli, VizStyle.Comets))
private val sacred = Suit(listOf(VizStyle.Summit, VizStyle.Harbour, VizStyle.Rangoli, VizStyle.Raga, VizStyle.Sitar, VizStyle.Lake, VizStyle.Palace, VizStyle.Boats, VizStyle.Fibonacci), listOf(VizStyle.Indraloka, VizStyle.Tala, VizStyle.Apsaras, VizStyle.Golden, VizStyle.Fire))
private val tender = Suit(listOf(VizStyle.Ripples, VizStyle.Rainy, VizStyle.Boats, VizStyle.Blossom, VizStyle.Lake, VizStyle.Strands, VizStyle.Aurora), listOf(VizStyle.Petals, VizStyle.Street, VizStyle.Veils, VizStyle.Jellyfish, VizStyle.Fire))
private val pop = Suit(listOf(VizStyle.Vinyl, VizStyle.Glass, VizStyle.Chrome, VizStyle.Threads, VizStyle.Groove), listOf(VizStyle.Crowd, VizStyle.City, VizStyle.Lightroom, VizStyle.Blades, VizStyle.Kaleido, VizStyle.Gielis, VizStyle.Dancefloor))
private val dance = Suit(listOf(VizStyle.Ledtunnel, VizStyle.Reactor, VizStyle.Hologram, VizStyle.Mirrors, VizStyle.Tunnel), listOf(VizStyle.Lasers, VizStyle.Crowd, VizStyle.Dancefloor, VizStyle.Squares, VizStyle.Tesla, VizStyle.Lightroom, VizStyle.Rain))
private val street = Suit(listOf(VizStyle.Vinyl, VizStyle.Street, VizStyle.Groove, VizStyle.Rainy), listOf(VizStyle.City, VizStyle.Skyline, VizStyle.Pillars, VizStyle.Rain, VizStyle.Blocks))
private val rock = Suit(listOf(VizStyle.Ridges, VizStyle.Web, VizStyle.Euler, VizStyle.Tunnel), listOf(VizStyle.Fire, VizStyle.Tesla, VizStyle.Lasers, VizStyle.Stairs, VizStyle.Crowd, VizStyle.Warp))
private val screen = Suit(listOf(VizStyle.Summit, VizStyle.Creation, VizStyle.Nebula, VizStyle.Moons, VizStyle.Symphony, VizStyle.Lake, VizStyle.Aurora), listOf(VizStyle.Cathedral, VizStyle.Horizon, VizStyle.Collision, VizStyle.Einstein, VizStyle.Tunnel, VizStyle.Fire))
private val games = Suit(listOf(VizStyle.Falling, VizStyle.Blossom, VizStyle.Moons, VizStyle.Conway, VizStyle.Rain), listOf(VizStyle.Samurai, VizStyle.Stairs, VizStyle.Blades, VizStyle.Cathedral, VizStyle.Warp, VizStyle.City, VizStyle.Neon))
private val still = Suit(listOf(VizStyle.Ripples, VizStyle.Lissajous, VizStyle.Lorenz, VizStyle.Fibonacci, VizStyle.Silk, VizStyle.Ocean, VizStyle.Mandelbrot, VizStyle.Aurora), listOf(VizStyle.Penrose, VizStyle.Chladni, VizStyle.Poincare, VizStyle.River, VizStyle.Turing))
private val jazz = Suit(listOf(VizStyle.Vinyl, VizStyle.Rainy, VizStyle.Skyline, VizStyle.Ripples), listOf(VizStyle.Groove, VizStyle.Fifths, VizStyle.Mirrorball, VizStyle.Street))
private val small = Suit(listOf(VizStyle.Falling, VizStyle.Jellyfish, VizStyle.Fibonacci, VizStyle.Blossom), listOf(VizStyle.Blades, VizStyle.Stairs, VizStyle.Paint, VizStyle.Kaleido, VizStyle.Holi))
private val open = Suit(listOf(VizStyle.Boats, VizStyle.Worldtree, VizStyle.Lake, VizStyle.Fire, VizStyle.Tree), listOf(VizStyle.Fire, VizStyle.Samurai, VizStyle.Kaleido, VizStyle.Comets, VizStyle.Paint))

private fun suitOf(category: String?): Suit? = when (category) {
    "Bollywood", "Indian pop", "Wedding" -> filmy
    "Assamese", "Regional Indian" -> rooted
    "Devotional", "Indian classical", "Ghazal" -> sacred
    "Romantic", "Sad songs" -> tender
    "Pop", "K-pop", "Musicals" -> pop
    "Dance and electronic", "Party", "Workout" -> dance
    "Hip-hop", "R&B and soul" -> street
    "Rock and alternative", "Metal", "Road trip" -> rock
    "Movie soundtracks", "TV and series" -> screen
    "Game soundtracks", "Anime" -> games
    "Calm and instrumental", "Focus", "Western classical" -> still
    "Jazz and blues" -> jazz
    "Children" -> small
    "Folk and country", "World", "Latin and reggae" -> open
    else -> null
}

/** How lively each visual is, from 0 to 1, found from the lists it stands in. One that stands in none is taken to fit anything. */
private val VIM: Map<VizStyle, Float> by lazy {
    val calm = HashMap<VizStyle, Int>(); val wild = HashMap<VizStyle, Int>()
    for (s in listOf(filmy, rooted, sacred, tender, pop, dance, street, rock, screen, games, still, jazz, small, open)) { for (x in s.calm) calm.merge(x, 1, Int::plus); for (x in s.wild) wild.merge(x, 1, Int::plus) }
    for (t in Trip.entries) { for (x in t.calm) calm.merge(x, 1, Int::plus); for (x in t.wild) wild.merge(x, 1, Int::plus) }
    VizStyle.entries.associateWith { val a = calm[it] ?: 0; val b = wild[it] ?: 0; if (a + b == 0) 0.5f else 0.15f + 0.75f * b / (a + b) }
}
fun vim(s: VizStyle) = VIM.getValue(s)

/** These need a steady beat to make sense. */
private val STEADY = setOf(VizStyle.Tala, VizStyle.Dancefloor, VizStyle.Blades, VizStyle.Vinyl)

/** From 0 to about 1: how well a visual suits a song at a moment that is [lively]. */
fun suits(s: VizStyle, song: Trait, lively: Float, liked: Set<VizStyle> = emptySet()): Float {
    var sum = 0f; val suit = suitOf(song.category)
    if (suit != null) { val a = if (lively > 0.5f) suit.wild else suit.calm; val b = if (lively > 0.5f) suit.calm else suit.wild; sum += if (s in a) 0.45f else if (s in b) 0.28f else 0f }
    sum += 0.30f * (1 - abs(vim(s) - lively))
    if (song.bpm > 0) sum += 0.10f * (1 - abs(vim(s) - ((song.bpm - 65) / 85f).coerceIn(0f, 1f))) else if (s in STEADY) sum -= 0.20f
    if (s in liked) sum += 0.15f
    return sum
}

/** The visuals that suit a song best, the best one first. [never] are those the listener does not want suggested. */
fun suggestions(song: Trait, able: List<VizStyle>, many: Int, liked: Set<VizStyle> = emptySet(), never: Set<VizStyle> = emptySet()): List<VizStyle> {
    val lively = song.lively ?: 0.5f; val all = able.filter { it !in never }
    // Some for its quiet passages and some for its loud ones, so that the choice is not all of one kind
    val main = all.sortedByDescending { suits(it, song, lively, liked) }; val other = all.sortedByDescending { suits(it, song, if (lively > 0.5f) 0.25f else 0.75f, liked) }
    return (main.take(many - many / 3) + other).distinct().take(many)
}

/** The next visual for a song: one of the best few by chance, not one of the last seen, and now and then a surprise from the whole collection. */
fun pickFor(song: Trait, lively: Float, past: List<VizStyle>, able: List<VizStyle>, liked: Set<VizStyle>, never: Set<VizStyle>, r: Random): VizStyle {
    val fresh = able.filter { it !in never }.ifEmpty { able }; val open = fresh.filter { it !in past.takeLast(12) }.ifEmpty { fresh.filter { it != past.lastOrNull() } }.ifEmpty { able }
    if (r.nextInt(6) == 0) return open.random(r)
    return open.sortedByDescending { suits(it, song, lively, liked) }.take(8).random(r)
}
