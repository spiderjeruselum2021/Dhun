package com.sharad.dhun

import kotlin.math.abs

/* Finds copies of the same song. Pure logic, so it can be unit tested. */

/** Why files are listed together, strongest reason first. */
enum class Same(val label: String) {
    Bytes("Exact copies"), Sound("Same recording"), Details("Same song and length"), Name("Same name, please check")
}

data class DupGroup(val why: Same, val songs: List<Song>, val note: String = "") {
    constructor(exact: Boolean, songs: List<Song>) : this(if (exact) Same.Bytes else Same.Details, songs)
    val exact: Boolean get() = why == Same.Bytes
    /** Best first: the copy worth keeping. */
    val best: Song get() = songs.first()
}

private val bracket = Regex("""[\[(][^\])]*[\])]""")
private val versionWords = setOf(
    "remix", "live", "acoustic", "instrumental", "karaoke", "cover", "unplugged", "slowed", "reverb", "lofi", "lo", "reprise", "female", "male", "duet",
    "sad", "extended", "edit", "mix", "mashup", "demo", "orchestral", "piano", "dj", "sped", "nightcore", "8d", "remastered", "bonus", "part", "pt",
)
private val vague = setOf("track", "audio", "unknown", "recording", "aud", "song", "title", "untitled", "new", "music", "voice")

private val copyMark = Regex("""(?:\s*[\[(]\d{1,2}[\])]|\s*[-_ ]\s*copy(?:\s*[\[(]?\d*[\])]?)?|\s+copy\s*\d*|^copy of\s+)\s*$|^copy of\s+""", RegexOption.IGNORE_CASE)
private val anyExt = Regex("""\.[A-Za-z0-9]{2,4}$""")

private fun wordsOf(s: String): String = tokens(cleanName(s)).sorted().joinToString(" ")

/** A name without its ending, "(1)", "copy" and download-site clutter. */
fun plainName(raw: String): String {
    var s = raw.replace(anyExt, "")
    repeat(2) { s = s.replace(copyMark, "") }
    return wordsOf(s.ifBlank { raw })
}

private class Key(val song: Song) {
    private val clean = cleanName(song.title)
    val artist = song.artists.flatMap { tokens(it) }.toSet()
    /** Remix, live and so on: these are different recordings, not copies. */
    val version = tokens(clean).filter { it in versionWords }.toSet()
    val title = tokens(clean.replace(bracket, " ").replace('|', ' ')).ifEmpty { tokens(clean) } - versionWords
    /** Every way this file is named, with the order of the words left out: "Artist - Title" and "Title - Artist" are alike. */
    val file = plainName(song.fileName)
    val weak = title.isEmpty() || title.all { it in vague || it.all { c -> c.isDigit() } }
    val names = setOf(file, plainName(song.title), if (song.hasArtist) wordsOf(song.title + " " + song.artist) else "", (title.sorted() + version.sorted()).joinToString(" ")).filter { it.isNotEmpty() }.toSet()
}

private fun sameSong(a: Key, b: Key): Boolean {
    if (a.version != b.version || a.weak || b.weak) return false
    val gap = abs(a.song.durationMs - b.song.durationMs)
    if (a.song.hasArtist && b.song.hasArtist)
        return gap <= 3000 && a.artist.any { it in b.artist } && (a.title - a.artist).ifEmpty { a.title } == (b.title - b.artist).ifEmpty { b.title }
    // One file has no artist: its name often holds "Artist - Title".
    if (a.song.hasArtist != b.song.hasArtist) {
        val (known, bare) = if (a.song.hasArtist) a to b else b to a
        return gap <= 3000 && (bare.title - known.artist).ifEmpty { bare.title } == (known.title - known.artist).ifEmpty { known.title }
    }
    return gap <= 1500 && a.title == b.title
}

/** Lossless first, then higher quality, then the copy with better details, then the older one. */
fun bestFirst(songs: List<Song>, plays: Map<String, Int> = emptyMap()): List<Song> = songs.sortedWith(
    compareByDescending<Song> { it.fileName.substringAfterLast('.').lowercase() in setOf("flac", "wav", "alac", "aiff") }
        .thenByDescending { it.kbps / 48 }
        .thenByDescending { it.hasArtist }.thenByDescending { it.hasAlbum }
        .thenByDescending { plays[it.path] ?: 0 }.thenBy { it.addedSec }.thenBy { it.path.length }
)

val Song.kbps: Int get() = if (durationMs > 0) (size * 8 / durationMs).toInt() else 0

/** The same name, or one name inside the other, for files whose details don't agree well enough for [sameSong]. */
private fun sameName(a: Key, b: Key, loose: Boolean): Boolean {
    val gap = abs(a.song.durationMs - b.song.durationMs)
    if (a.weak || b.weak) return gap <= 3000 && a.file == b.file
    if (a.file == b.file) return true
    // Different singers of one title are different songs.
    if (!loose && a.song.hasArtist && b.song.hasArtist && a.artist.none { it in b.artist }) return false
    if (a.names.any { it in b.names }) return true
    val (small, large) = if (a.title.size <= b.title.size) a to b else b to a
    return gap <= 3000 && a.version == b.version && small.title.size >= 2 && small.title.sumOf { it.length } >= 7 && large.title.containsAll(small.title)
}

/**
 * [same] holds groups of files already known to be identical, byte for byte. [prints] holds what is known about how songs sound:
 * files that sound the same are grouped whatever they are called, and namesakes that sound different are only offered for checking.
 */
fun findDuplicates(songs: List<Song>, same: List<List<Song>>, plays: Map<String, Int> = emptyMap(), prints: Map<String, IntArray> = emptyMap()): List<DupGroup> {
    val out = same.filter { it.size > 1 }.map { DupGroup(Same.Bytes, bestFirst(it, plays)) }.toMutableList()
    // One of each set stands in for the others when looking for weaker reasons.
    val spare = out.flatMap { it.songs.drop(1) }.map { it.path }.toHashSet()
    fun left() = songs.filter { it.path !in spare }
    val gaps = HashMap<Pair<String, String>, Float?>()
    /** null when either song hasn't been listened to. */
    fun gap(a: Song, b: Song): Float? = gaps.getOrPut(if (a.path < b.path) a.path to b.path else b.path to a.path) {
        val x = prints[a.path]; val y = prints[b.path]
        if (x == null || y == null) null else printGap(x, y)
    }
    fun gather(why: Same, pairs: Sequence<Pair<Song, Song>>, note: (List<Song>) -> String = { "" }) {
        val boss = HashMap<String, String>()
        val all = HashMap<String, Song>()
        fun top(p: String): String { var x = p; while (boss[x] != null && boss[x] != x) x = boss.getValue(x); return x }
        for ((a, b) in pairs) { all[a.path] = a; all[b.path] = b; val x = top(a.path); val y = top(b.path); if (x != y) boss[x] = y }
        for (g in all.values.groupBy { top(it.path) }.values) if (g.size > 1) {
            // A group found by details takes in what sound had already matched to one of its songs, so nothing is listed twice.
            val inside = if (why == Same.Details) out.filter { it.why == Same.Sound && it.best in g } else emptyList()
            out -= inside.toSet()
            val o = bestFirst((g + inside.flatMap { it.songs }).distinctBy { it.path }, plays); out += DupGroup(why, o, note(o)); spare += o.drop(1).map { it.path }
        }
    }

    // By sound, wherever it is known
    val pool = left().associateBy { it.path }
    val heard = prints.filterKeys { it in pool }
    gather(Same.Sound, (soundPairs(heard) + namesakes(pool.values.toList(), loose = true).map { it.first.path to it.second.path }).asSequence()
        .map { pool.getValue(it.first) to pool.getValue(it.second) }.filter { (a, b) -> (gap(a, b) ?: 1f) < SAME_SOUND })

    // By details, unless the sound says otherwise
    val keys = left().map { Key(it) }.sortedBy { it.song.durationMs }
    gather(Same.Details, sequence {
        for (i in keys.indices) {
            var j = i + 1
            while (j < keys.size && keys[j].song.durationMs - keys[i].song.durationMs <= 3000) {
                if (sameSong(keys[i], keys[j]) && (gap(keys[i].song, keys[j].song) ?: 0f) < SAME_SOUND) yield(keys[i].song to keys[j].song)
                j++
            }
        }
    })

    // By name alone
    gather(Same.Name, namesakes(left()).asSequence().filter { (a, b) -> gap(a, b).let { g -> g == null || Key(a).file == Key(b).file } }) { g ->
        val apart = (g.maxOf { it.durationMs } - g.minOf { it.durationMs }) / 1000
        listOfNotNull(
            if (g.any { x -> g.any { y -> x !== y && (gap(x, y) ?: 0f) >= SAME_SOUND } }) "They sound different" else null,
            if (apart > 3) "Lengths differ by ${apart / 60}:${"%02d".format(apart % 60)}" else null,
        ).joinToString(". ")
    }
    return out.sortedWith(compareBy<DupGroup> { it.why }.thenByDescending { g -> g.songs.drop(1).sumOf { it.size } })
}

/** Pairs of files with the same or nearly the same name. [loose] pairs are only worth listening to: the singer may be written differently, or be someone else. */
fun namesakes(songs: List<Song>, loose: Boolean = false): List<Pair<Song, Song>> {
    val keys = songs.map { Key(it) }
    val out = LinkedHashSet<Pair<Key, Key>>()
    fun check(l: List<Key>) { for (i in l.indices) for (j in i + 1 until l.size) if (sameName(l[i], l[j], loose)) out += if (l[i].song.path < l[j].song.path) l[i] to l[j] else l[j] to l[i] }
    // Only files that share a whole name, or a word and nearly the same length, can match, so the rest are never compared.
    val byName = HashMap<String, ArrayList<Key>>()
    for (k in keys) for (n in k.names) byName.getOrPut(n) { ArrayList(2) } += k
    byName.values.forEach { check(it) }
    val byWord = HashMap<String, ArrayList<Key>>()
    for (k in keys) if (!k.weak) for (w in k.title) if (w.length > 2) byWord.getOrPut(w) { ArrayList(2) } += k
    for (l in byWord.values) {
        val s = l.sortedBy { it.song.durationMs }
        for (i in s.indices) { var j = i + 1; while (j < s.size && s[j].song.durationMs - s[i].song.durationMs <= 3000) { if (sameName(s[i], s[j], loose)) out += if (s[i].song.path < s[j].song.path) s[i] to s[j] else s[j] to s[i]; j++ } }
    }
    return out.map { it.first.song to it.second.song }
}
