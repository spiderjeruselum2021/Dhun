package com.sharad.dhun

import kotlin.math.abs

/* Finds copies of the same song. Pure logic, so it can be unit tested. */

data class DupGroup(val exact: Boolean, val songs: List<Song>) {
    /** Best first: the copy worth keeping. */
    val best: Song get() = songs.first()
}

private val bracket = Regex("""[\[(][^\])]*[\])]""")
private val versionWords = setOf(
    "remix", "live", "acoustic", "instrumental", "karaoke", "cover", "unplugged", "slowed", "reverb", "lofi", "lo", "reprise", "female", "male", "duet",
    "sad", "extended", "edit", "mix", "mashup", "demo", "orchestral", "piano", "dj", "sped", "nightcore", "8d", "remastered", "bonus", "part", "pt",
)
private val vague = setOf("track", "audio", "unknown", "recording", "aud", "song", "title", "untitled", "new", "music", "voice")

private class Key(val song: Song) {
    private val clean = cleanName(song.title)
    val artist = song.artists.flatMap { tokens(it) }.toSet()
    /** Remix, live and so on: these are different recordings, not copies. */
    val version = tokens(clean).filter { it in versionWords }.toSet()
    val title = tokens(clean.replace(bracket, " ").replace('|', ' ')).ifEmpty { tokens(clean) } - versionWords
    val weak = title.isEmpty() || title.all { it in vague || it.all { c -> c.isDigit() } }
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
        .thenByDescending { it.kbps / 24 }
        .thenByDescending { it.hasArtist }.thenByDescending { it.hasAlbum }
        .thenByDescending { plays[it.path] ?: 0 }.thenBy { it.addedSec }.thenBy { it.path.length }
)

val Song.kbps: Int get() = if (durationMs > 0) (size * 8 / durationMs).toInt() else 0

/** [same] holds groups of files already known to be identical, byte for byte. */
fun findDuplicates(songs: List<Song>, same: List<List<Song>>, plays: Map<String, Int> = emptyMap()): List<DupGroup> {
    val out = same.filter { it.size > 1 }.map { DupGroup(true, bestFirst(it, plays)) }.toMutableList()
    // One of each identical set stands in for the others when looking for other versions of the file.
    val extra = out.flatMap { it.songs.drop(1) }.map { it.path }.toSet()
    val keys = songs.filter { it.path !in extra }.map { Key(it) }.sortedBy { it.song.durationMs }
    val used = BooleanArray(keys.size)
    for (i in keys.indices) {
        if (used[i]) continue
        val g = arrayListOf(keys[i])
        var j = i + 1
        while (j < keys.size && keys[j].song.durationMs - keys[i].song.durationMs <= 3000) {
            if (!used[j] && sameSong(keys[i], keys[j])) { g += keys[j]; used[j] = true }
            j++
        }
        if (g.size > 1) out += DupGroup(false, bestFirst(g.map { it.song }, plays))
    }
    return out.sortedWith(compareByDescending<DupGroup> { it.exact }.thenByDescending { g -> g.songs.drop(1).sumOf { it.size } })
}
