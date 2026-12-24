package com.sharad.dhun

import java.text.Normalizer
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.random.Random

/* Pure logic with no Android dependencies, so it can be unit tested on a computer. */

const val UNKNOWN = "Unknown artist"

data class Song(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String = "",
    val genre: String = "",
    val year: Int = 0,
    val track: Int = 0,
    val durationMs: Long = 0,
    val addedSec: Long = 0,
    val modifiedSec: Long = 0,
    val size: Long = 0,
) {
    val folder: String get() = path.substringBeforeLast('/')
    val fileName: String get() = path.substringAfterLast('/')
    val hasArtist: Boolean get() = artist != UNKNOWN && artist.isNotBlank()
    /** Android reports the folder name as the album when the file has none. */
    val hasAlbum: Boolean get() = album.isNotBlank() && album != folder.substringAfterLast('/')
    val artists: List<String> get() = splitArtists(artist)
}

data class Play(
    val path: String,
    val title: String,
    val artist: String,
    val genre: String,
    val ts: Long,
    val listenedMs: Long,
    val durationMs: Long,
    val skipped: Boolean,
) {
    /** Heard at least half the song, or four minutes of a long one. */
    val counted: Boolean get() = listenedMs >= min(240_000L, durationMs / 2) && listenedMs > 0
}

data class Match(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val year: String,
    val track: String,
    val durationMs: Long,
    val coverUrl: String,
    val source: String,
    val score: Double = 0.0,
) {
    val strong: Boolean get() = score >= 0.80
}

/** null = leave this field as it is; "" = clear it. */
data class TagEdit(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val track: String? = null,
    val cover: ByteArray? = null,
    val removeCover: Boolean = false,
)

data class Mix(val key: String, val title: String, val reason: String, val songs: List<Song>)

// ---------- text ----------

private val artistSplit = Regex("""\s*[,;]\s*|\s+/\s+|\s+(?:feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE)

fun splitArtists(s: String): List<String> =
    if (s.isBlank() || s == UNKNOWN) emptyList()
    else s.split(artistSplit).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { norm(it) }

private val latinMarks = Regex("[\\u0300-\\u036f]")
private val notWord = Regex("[^\\p{L}\\p{N}\\p{M}]+")

/** Lower case, accents removed, punctuation collapsed. Vowel signs in Indian scripts are kept. */
fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(latinMarks, "").lowercase().replace(notWord, " ").trim()

fun tokens(s: String): Set<String> = norm(s).split(' ').filter { it.isNotEmpty() }.toSet()

private const val JUNK =
    "official|video|audio|lyrics?|lyrical|full song|full hd|hd|hq|4k|1080p|720p|kbps|mp3|visualizer|out now|download|www|jukebox|with lyrics"
private val junkBrackets = Regex("""[\[(][^\])]*\b(?:$JUNK)\b[^\])]*[\])]""", RegexOption.IGNORE_CASE)
private val kbps = Regex("""\b\d{2,3}\s*kbps\b""", RegexOption.IGNORE_CASE)
private val site = Regex("""[\[(]?\b(?:www\.)?[\w-]+\.(?:com|in|net|org|info|mobi|co|pk|se|cc|me|fm|io)\b[\])]?""", RegexOption.IGNORE_CASE)
private val knownSites = Regex("""\b(?:pagalworld|djpunjab|mr-?jatt|songspk|pagalnew|y2mate|ytmp3|snaptube|vidmate|savefrom)\b""", RegexOption.IGNORE_CASE)
private val junkWords = Regex("""\b(?:official\s+(?:music\s+)?(?:video|audio)|(?:full|lyrical|lyrics?)\s+(?:video|song|audio)|with lyrics)\b""", RegexOption.IGNORE_CASE)
private val trackNo = Regex("""^\s*(?:0\d|\d{1,3}\s*[.)\-]|\d{1,2}\s+-)\s*[.)\-]?\s*""")
private val ext = Regex("""\.(?:mp3|m4a|flac|ogg|opus|wav|aac|wma|mp4)$""", RegexOption.IGNORE_CASE)
private val spaces = Regex("\\s+")
private val edges = charArrayOf(' ', '-', '|', '.', ',', '~')

/** Strips download-site clutter from a file name or messy title. */
fun cleanName(raw: String): String {
    var s = raw.replace(ext, "").replace('_', ' ')
    s = s.replace(junkBrackets, " ").replace(site, " ").replace(kbps, " ")
        .replace(knownSites, " ").replace(junkWords, " ")
    s = s.replace(Regex("""[\[(]\s*[\])]"""), " ")
    val cut = s.replace(trackNo, "")
    if (cut.any { it.isLetter() }) s = cut
    s = s.replace(spaces, " ").trim(*edges)
    return s.ifBlank { raw.replace(ext, "").trim() }
}

/** Search text for the online lookup. */
fun searchText(song: Song): String {
    val title = cleanName(if (song.title.isBlank()) song.fileName else song.title)
    val segs = title.split('|').map { it.trim(*edges) }.filter { it.isNotEmpty() }.take(2)
    val base = segs.joinToString(" ").replace(" - ", " ").replace(Regex("""[\[(][^\])]*[\])]"""), " ")
    val extra = if (song.hasArtist && !norm(base).contains(norm(song.artists.first()))) " " + song.artists.first() else ""
    return (base + extra).replace(spaces, " ").trim()
}

/** 0..1: how well an online result fits the file. Length is the most reliable clue. */
fun scoreMatch(song: Song, m: Match): Double {
    val have = tokens(cleanName(song.title)) + tokens(cleanName(song.fileName)) +
        (if (song.hasArtist) tokens(song.artist) else emptySet())
    val bareTitle = m.title.replace(Regex("""[\[(][^\])]*[\])]"""), " ")
    fun cover(s: String): Double {
        val t = tokens(s)
        return if (t.isEmpty()) 0.0 else t.count { it in have }.toDouble() / t.size
    }
    val title = maxOf(cover(m.title), if (bareTitle.isBlank()) 0.0 else cover(bareTitle))
    val artist = splitArtists(m.artist).maxOfOrNull { cover(it) } ?: 0.0
    val diff = abs(song.durationMs - m.durationMs) / 1000.0
    val length = when {
        song.durationMs == 0L || m.durationMs == 0L -> 0.4
        diff <= 3 -> 1.0
        diff <= 8 -> 0.7
        diff <= 20 -> 0.3
        else -> 0.0
    }
    // A result whose title is not in the file name is never a good match, whatever its length.
    return if (title < 0.5) title * 0.5 else 0.45 * title + 0.25 * artist + 0.30 * length
}

/** Good existing details are kept; only gaps are filled. Unknown-artist files are replaced fully. */
fun mergeMatch(song: Song, m: Match): TagEdit {
    fun s(x: String) = x.ifBlank { null }
    val full = !song.hasArtist
    return TagEdit(
        title = if (full) s(m.title) else null,
        artist = if (full) s(m.artist) else null,
        album = if (full || !song.hasAlbum) s(m.album) else null,
        genre = if (song.genre.isBlank()) s(m.genre) else null,
        year = if (song.year == 0) s(m.year) else null,
        track = if (full && song.track == 0) s(m.track) else null,
    )
}

// ---------- categories ----------

private val styles: List<Pair<String, List<String>>> = listOf(
    "Devotional" to listOf("devotional", "bhajan", "bhakti", "kirtan", "borgeet", "naam", "spiritual", "gospel", "christian", "worship", "religious", "sufi", "qawwali"),
    "Assamese" to listOf("assamese", "assam", "bihu", "axomiya"),
    "Ghazal" to listOf("ghazal", "ghazals"),
    "Indian classical" to listOf("indian classical", "hindustani", "carnatic", "raga", "raag"),
    "Bollywood" to listOf("bollywood", "hindi film", "filmi", "indian film", "hindi"),
    "Indian pop" to listOf("indian pop", "indipop", "indi pop", "indie hindi"),
    "Regional Indian" to listOf("regional indian", "bengali", "punjabi", "tamil", "telugu", "marathi", "malayalam", "kannada", "gujarati", "bhojpuri", "odia", "khasi", "garo", "nepali", "manipuri", "haryanvi", "rajasthani", "indian"),
    "K-pop" to listOf("k pop", "kpop"),
    "Anime" to listOf("anime", "anison"),
    "Game soundtracks" to listOf("video game", "video games", "game", "games", "gaming", "chiptune", "8 bit", "8bit", "vgm", "gamerip"),
    "TV and series" to listOf("tv soundtrack", "television", "tv", "serial", "series"),
    "Musicals" to listOf("musical", "musicals", "broadway", "show tunes"),
    "Movie soundtracks" to listOf("soundtrack", "soundtracks", "original score", "score", "ost", "film", "films", "movie", "movies", "cinematic"),
    "Hip-hop" to listOf("hip hop", "hiphop", "rap", "trap", "drill"),
    "Metal" to listOf("metal", "metalcore", "heavy metal"),
    "Dance and electronic" to listOf("electronic", "electronica", "dance", "edm", "house", "techno", "trance", "dubstep", "electro", "disco", "drum bass", "synthwave", "remix"),
    "Rock and alternative" to listOf("rock", "punk", "grunge", "alternative", "indie", "emo", "britpop"),
    "Jazz and blues" to listOf("jazz", "blues", "swing", "bossa nova"),
    "R&B and soul" to listOf("r b", "rnb", "soul", "funk", "motown"),
    "Western classical" to listOf("classical", "opera", "baroque", "orchestral", "symphony"),
    "Folk and country" to listOf("folk", "country", "acoustic", "singer songwriter", "americana", "bluegrass"),
    "Latin and reggae" to listOf("latin", "reggae", "reggaeton", "salsa", "ska", "dancehall"),
    "Calm and instrumental" to listOf("instrumental", "ambient", "new age", "lo fi", "lofi", "chill", "chillout", "meditation", "easy listening", "relaxation"),
    "Children" to listOf("children", "children s", "kids", "nursery"),
    "Pop" to listOf("pop", "synthpop", "dance pop", "top 40"),
    "World" to listOf("world", "worldwide", "ethnic"),
)
private val notAGenre = setOf("", "unknown", "other", "others", "music", "genre", "misc", "miscellaneous", "none", "default", "undefined", "blues country", "audio", "songs", "mp3")

/** Groups the hundreds of genre names found in music files into a few easy ones. null = can't tell. */
fun styleOf(genre: String): String? {
    val g = norm(genre)
    if (g in notAGenre || g.none { it.isLetter() } || "www" in g || genre.contains(".com", true)) return null
    val padded = " $g "
    return styles.firstOrNull { (_, words) -> words.any { " $it " in padded } }?.first ?: genre.trim()
}

private val filmStays = setOf("Bollywood", "Assamese", "Regional Indian", "Devotional", "Ghazal", "Indian pop", "Indian classical")
private val gameNames = listOf(
    "final fantasy", "zelda", "skyrim", "elder scrolls", "witcher", "halo", "minecraft", "undertale", "genshin", "honkai", "elden ring", "dark souls", "god of war",
    "assassin s creed", "grand theft auto", "gta", "need for speed", "call of duty", "pubg", "valorant", "league of legends", "hollow knight", "doom", "nier", "persona",
    "resident evil", "silent hill", "red dead", "cyberpunk 2077", "pokemon", "super mario", "sonic", "street fighter", "mortal kombat", "tekken", "metal gear", "mass effect",
    "fallout", "stardew valley", "celeste", "hades", "ori and the", "death stranding", "ghost of tsushima", "uncharted", "tomb raider", "bioshock", "fifa", "prince of persia", "age of empires", "counter strike",
)

/** Album and title often say what the music was made for, even when the genre does not. */
fun screenStyle(title: String, album: String): String? {
    val t = " " + norm("$album $title") + " "
    fun has(vararg w: String) = w.any { " $it " in t }
    val track = has("soundtrack", "soundtracks", "ost", "o s t", "original score", "theme", "bgm")
    return when {
        has("anime", "anison") -> "Anime"
        has("game soundtrack", "game ost", "game score", "original game", "video game", "video games", "videogame", "gamerip", "chiptune", "game music") || (track && gameNames.any { " $it " in t }) -> "Game soundtracks"
        has("broadway", "cast recording", "west end") -> "Musicals"
        has("tv soundtrack", "television soundtrack", "tv series", "tv serial", "netflix", "original series soundtrack", "series soundtrack", "web series", "tv show") ||
            (track && Regex(" season \\d").containsMatchIn(t)) -> "TV and series"
        has("motion picture", "film soundtrack", "movie soundtrack", "film score", "original film", "the movie", "original soundtrack", "original score", "soundtrack", "ost", "o s t") -> "Movie soundtracks"
        else -> null
    }
}

/** Genre and wording together. Indian film songs stay with Bollywood or their language. */
fun styleFrom(genre: String, title: String, album: String): String? {
    val g = styleOf(genre)
    val s = screenStyle(title, album) ?: return g
    return if (g in filmStays) g else if (s == "Movie soundtracks" && g in setOf("Anime", "Game soundtracks", "TV and series", "Musicals")) g else s
}

/** The person's own choice wins, then the wording and genre stored in the file. Letters used only in Assamese settle the rest. */
fun categoryOf(s: Song, chosen: Map<String, String>): String? =
    chosen[s.path] ?: styleFrom(s.genre, s.title + " " + s.fileName.substringBeforeLast('.'), s.album)
        ?: if ((s.title + s.artist + s.album).any { it == 'ৰ' || it == 'ৱ' }) "Assamese" else null

/** For songs without a category: what most of the same artist's songs are. */
fun guessCategories(songs: List<Song>, known: Map<String, String>): Map<String, String> {
    val byArtist = HashMap<String, HashMap<String, Int>>()
    for (s in songs) known[s.path]?.let { c -> s.artists.forEach { byArtist.getOrPut(norm(it)) { HashMap() }.merge(c, 1, Int::plus) } }
    return songs.filter { it.path !in known }.mapNotNull { s ->
        s.artists.firstNotNullOfOrNull { a ->
            val m = byArtist[norm(a)] ?: return@firstNotNullOfOrNull null
            val top = m.maxBy { it.value }
            if (top.value >= 2 && top.value >= 0.7 * m.values.sum()) top.key else null
        }?.let { s.path to it }
    }.toMap()
}

fun decadeOf(s: Song): String = if (s.year in 1900..2099) "${s.year / 10 * 10}s" else "Year not known"

// ---------- suggestions ----------

private const val DAY = 86_400_000L

class Taste(val songs: List<Song>, val plays: List<Play>, val now: Long, private val tz: TimeZone = TimeZone.getDefault(), private val moods: Map<String, String> = emptyMap()) {
    val byPath = songs.associateBy { it.path }
    val lastPlayed = HashMap<String, Long>()
    val counted = HashMap<String, Int>()
    private val songScore = HashMap<String, Double>()
    private val allTimeScore = HashMap<String, Double>()
    private val artistScore = HashMap<String, Double>()
    private val genreScore = HashMap<String, Double>()
    private val hourFit = HashMap<String, Double>()
    private val hourArtist = HashMap<String, Double>()
    private val together = HashMap<String, HashMap<String, Double>>()
    private val hourNow = hourOf(now)

    init {
        var prev: Play? = null
        for (p in plays.sortedBy { it.ts }) {
            val value = when {
                p.counted -> 1.0
                p.skipped -> -0.7
                else -> 0.1
            }
            val age = ((now - p.ts).coerceAtLeast(0)) / DAY.toDouble()
            val v = value * exp(-ln(2.0) * age / 45.0)
            songScore.merge(p.path, v, Double::plus)
            allTimeScore.merge(p.path, value, Double::plus)
            // Current file details win, so corrected tags also improve old history.
            val s = byPath[p.path]
            val artists = s?.artists ?: splitArtists(p.artist)
            artists.forEach { artistScore.merge(norm(it), v / artists.size, Double::plus) }
            val g = norm(s?.genre ?: p.genre)
            if (g.isNotEmpty()) genreScore.merge(g, v, Double::plus)
            if (p.counted) {
                counted.merge(p.path, 1, Int::plus)
                lastPlayed.merge(p.path, p.ts) { a, b -> maxOf(a, b) }
                val d = abs(hourOf(p.ts) - hourNow).let { min(it, 24 - it) }
                if (d <= 2) {
                    hourFit.merge(p.path, v, Double::plus)
                    artists.forEach { hourArtist.merge(norm(it), v, Double::plus) }
                }
                prev?.let { q ->
                    if (q.path != p.path && p.ts - q.ts < 30 * 60_000L + q.durationMs) {
                        together.getOrPut(q.path) { HashMap() }.merge(p.path, 1.0, Double::plus)
                        together.getOrPut(p.path) { HashMap() }.merge(q.path, 1.0, Double::plus)
                    }
                }
                prev = p
            }
        }
    }

    private fun hourOf(t: Long): Int = Calendar.getInstance(tz).run { timeInMillis = t; get(Calendar.HOUR_OF_DAY) }

    private fun squash(x: Double) = x / (1 + abs(x))

    /** How much this person is likely to enjoy a song, even one never played. */
    fun affinity(s: Song): Double {
        val a = s.artists.maxOfOrNull { artistScore[norm(it)] ?: 0.0 } ?: 0.0
        val g = genreScore[norm(s.genre)] ?: 0.0
        return 1.4 * squash(songScore[s.path] ?: 0.0) + 1.0 * squash(a / 3) + 0.5 * squash(g / 6)
    }

    fun topArtists(n: Int): List<String> {
        val names = HashMap<String, String>()
        songs.forEach { s -> s.artists.forEach { names.putIfAbsent(norm(it), it) } }
        val liked = artistScore.filter { it.value > 0.3 && it.key in names }.entries.sortedByDescending { it.value }.map { names.getValue(it.key) }
        if (liked.size >= n) return liked.take(n)
        val common = songs.flatMap { it.artists }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        return (liked + common).distinctBy { norm(it) }.take(n)
    }

    fun similar(seed: Song, n: Int = 40): List<Song> {
        val near = together[seed.path] ?: emptyMap<String, Double>()
        val sa = seed.artists.map { norm(it) }.toSet()
        val rnd = Random(seed.path.hashCode() + now / DAY)
        val ranked = songs.asSequence().filter { it.path != seed.path }.mapNotNull { s ->
            var x = 0.0
            if (s.artists.any { norm(it) in sa }) x += 1.0
            if (seed.genre.isNotBlank() && norm(s.genre) == norm(seed.genre)) x += 0.6
            if (seed.hasAlbum && s.album == seed.album) x += 0.3
            if (seed.year > 0 && s.year > 0 && abs(s.year - seed.year) <= 4) x += 0.2
            x += 1.5 * squash(near[s.path] ?: 0.0)
            if (x == 0.0) null else s to x + 0.3 * affinity(s) + rnd.nextDouble() * 0.25
        }.sortedByDescending { it.second }.map { it.first }.take(n).toList()
        return spread(ranked)
    }

    fun mixes(): List<Mix> {
        if (songs.isEmpty()) return emptyList()
        val rnd = Random(now / DAY)
        val out = ArrayList<Mix>()
        val total = counted.values.sum()
        fun add(key: String, title: String, reason: String, list: List<Song>, min: Int = 5) {
            if (list.size >= min) out += Mix(key, title, reason, spread(list))
        }

        if (total < 10) {
            add("start", "Start here", "A shuffle of your library. Suggestions sharpen as you listen.", songs.shuffled(rnd).take(40), 1)
        } else {
            val part = when (hourNow) { in 5..11 -> "morning"; in 12..16 -> "afternoon"; in 17..20 -> "evening"; else -> "night" }
            val recentCut = now - 3 * 3_600_000L
            val ranked = songs.asSequence().filter { (lastPlayed[it.path] ?: 0) < recentCut }.map { s ->
                val h = squash(hourFit[s.path] ?: 0.0) + 0.6 * squash((s.artists.maxOfOrNull { hourArtist[norm(it)] ?: 0.0 } ?: 0.0) / 2)
                s to affinity(s) + 1.2 * h + rnd.nextDouble() * 0.6
            }.sortedByDescending { it.second }.map { it.first }.take(40).toList()
            add("now", "Your $part mix", "Shaped by what you play at this time of day", ranked)
        }

        val month = plays.filter { it.counted && now - it.ts < 30 * DAY }.groupingBy { it.path }.eachCount()
        add("repeat", "On repeat", "Your most played in the last 30 days",
            month.filter { it.value >= 2 }.entries.sortedByDescending { it.value }.mapNotNull { byPath[it.key] }.take(30))

        add("forgotten", "Forgotten favourites", "You loved these, but not in the last six weeks",
            songs.filter { (allTimeScore[it.path] ?: 0.0) >= 2 && now - (lastPlayed[it.path] ?: now) > 42 * DAY }
                .sortedByDescending { allTimeScore[it.path] }.take(30), 3)

        if (total >= 10) {
            add("unheard", "Never played, likely to land", "Unplayed songs by artists and genres you like",
                songs.filter { it.path !in songScore }.map { it to affinity(it) }.filter { it.second > 0.05 }
                    .sortedByDescending { it.second + rnd.nextDouble() * 0.3 }.map { it.first }.take(40))
        }

        for (name in topArtists(4)) {
            val own = songs.filter { s -> s.artists.any { norm(it) == norm(name) } }
            if (own.size < 3) continue
            val seed = own.maxByOrNull { affinity(it) } ?: continue
            val list = (own.shuffled(rnd).take(15) + similar(seed, 25)).distinctBy { it.path }
            add("artist:" + norm(name), "$name and similar", "Built around $name", list)
        }

        fun liked(list: List<Song>) = list.map { it to affinity(it) + rnd.nextDouble() * 0.8 }.sortedByDescending { it.second }.map { it.first }.take(40)
        val late = hourNow >= 21 || hourNow < 5
        for (m in if (late) listOf("Calm", "High energy") else listOf("High energy", "Calm"))
            add("mood:$m", if (m == "Calm") "Wind down" else "Turn it up", if (m == "Calm") "Your calmest songs, judged by their sound" else "Your liveliest songs, judged by their sound", liked(songs.filter { moods[it.path] == m }), 8)
        // Favourite categories, or the biggest ones before there is any history.
        val sizes = songs.filter { it.genre.isNotBlank() }.groupBy { it.genre }.filter { it.value.size >= 8 }
        for ((name, list) in sizes.entries.sortedWith(compareByDescending<Map.Entry<String, List<Song>>> { genreScore[norm(it.key)] ?: 0.0 }.thenByDescending { it.value.size }).take(3))
            add("cat:" + norm(name), "$name mix", "The ones you're most likely to enjoy today", liked(list), 8)
        return out
    }

    /** Avoids the same artist back to back where another song is available. */
    private fun spread(list: List<Song>): List<Song> {
        val left = list.toMutableList()
        val out = ArrayList<Song>(list.size)
        while (left.isNotEmpty()) {
            val last = out.lastOrNull()?.artist
            val i = left.take(12).indexOfFirst { it.artist != last }.let { if (it < 0) 0 else it }
            out += left.removeAt(i)
        }
        return out
    }
}

// ---------- listening stats ----------

data class Ranked(val name: String, val plays: Int, val minutes: Int, val path: String? = null)

data class Report(
    val minutes: Int,
    val plays: Int,
    val skips: Int,
    val differentSongs: Int,
    val firstTimes: Int,
    val songs: List<Ranked>,
    val artists: List<Ranked>,
    val genres: List<Ranked>,
    val minutesByHour: List<Int>,
    val bestDayStreak: Int,
)

fun report(all: List<Play>, byPath: Map<String, Song>, from: Long, to: Long, tz: TimeZone = TimeZone.getDefault()): Report {
    val plays = all.filter { it.ts in from until to }
    val before = all.asSequence().filter { it.counted && it.ts < from }.map { it.path }.toHashSet()
    val cal = Calendar.getInstance(tz)
    val hourMs = LongArray(24)
    val days = java.util.TreeSet<Long>()
    class Acc { var n = 0; var ms = 0L; var name = ""; var path: String? = null }
    val s = HashMap<String, Acc>(); val a = HashMap<String, Acc>(); val g = HashMap<String, Acc>()
    fun HashMap<String, Acc>.add(key: String, name: String, p: Play, path: String? = null) {
        if (key.isEmpty()) return
        val x = getOrPut(key) { Acc() }
        x.name = name; x.path = path; x.ms += p.listenedMs; if (p.counted) x.n++
    }
    for (p in plays) {
        val song = byPath[p.path]
        cal.timeInMillis = p.ts
        hourMs[cal.get(Calendar.HOUR_OF_DAY)] += p.listenedMs
        if (p.counted) days += Math.floorDiv(p.ts + tz.getOffset(p.ts), DAY)
        s.add(p.path, song?.title ?: p.title, p, p.path)
        (song?.artists ?: splitArtists(p.artist)).forEach { a.add(norm(it), it, p) }
        val genre = song?.genre ?: p.genre
        g.add(norm(genre), genre, p)
    }
    fun top(m: Map<String, Acc>) = m.values.filter { it.n > 0 }
        .sortedWith(compareByDescending<Acc> { it.n }.thenByDescending { it.ms })
        .map { Ranked(it.name, it.n, (it.ms / 60_000).toInt(), it.path) }
    var best = 0; var run = 0; var last = Long.MIN_VALUE
    for (d in days) { run = if (d == last + 1) run + 1 else 1; last = d; best = maxOf(best, run) }
    val heard = plays.filter { it.counted }.map { it.path }.toSet()
    return Report(
        minutes = (plays.sumOf { it.listenedMs } / 60_000).toInt(),
        plays = plays.count { it.counted },
        skips = plays.count { it.skipped },
        differentSongs = heard.size,
        firstTimes = heard.count { it !in before },
        songs = top(s), artists = top(a), genres = top(g),
        minutesByHour = hourMs.map { (it / 60_000).toInt() },
        bestDayStreak = best,
    )
}
