package com.sharad.dhun

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A song that is not in the library yet. */
data class Find(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val cover: String,
    val source: String,
    val preview: String,
    val because: String,
) {
    val key: String get() = norm(artist) + "|" + norm(title)
}

/**
 * Looks things up in the public iTunes and Deezer catalogues (no account or key needed).
 * Only song and artist names are sent; listening history never leaves the phone.
 */
object Online {
    private val gate = Mutex()
    private val recent = ArrayDeque<Long>()

    /** Apple allows about 20 searches a minute. */
    private suspend fun appleTurn() = gate.withLock {
        while (true) {
            val now = System.currentTimeMillis()
            while (recent.isNotEmpty() && now - recent.first() > 60_000) recent.removeFirst()
            if (recent.size < 18) break
            delay(60_000 - (now - recent.first()) + 50)
        }
        recent.addLast(System.currentTimeMillis())
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
        setRequestProperty("User-Agent", "Dhun/1.0 (Android)")
    }

    suspend fun bytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        val c = open(url)
        try {
            if (c.responseCode != 200) throw IOException("server answered ${c.responseCode}")
            c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }

    private suspend fun json(url: String) = JSONObject(String(bytes(url), Charsets.UTF_8))
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private suspend fun itunesRaw(q: String, limit: Int, artistOnly: Boolean = false): List<JSONObject> {
        appleTurn()
        val attr = if (artistOnly) "&attribute=artistTerm" else ""
        return json("https://itunes.apple.com/search?media=music&entity=song&country=IN&limit=$limit$attr&term=${enc(q)}").optJSONArray("results").objects()
    }

    private fun bigCover(u: String) = u.replace("100x100bb", "1000x1000bb")

    private suspend fun itunes(q: String): List<Match> = itunesRaw(q, 12).map {
        Match(
            title = it.optString("trackName"), artist = it.optString("artistName"), album = it.optString("collectionName"),
            genre = it.optString("primaryGenreName"), year = it.optString("releaseDate").take(4),
            track = it.optInt("trackNumber").let { n -> if (n > 0) "$n" else "" },
            durationMs = it.optLong("trackTimeMillis"), coverUrl = bigCover(it.optString("artworkUrl100")), source = "Apple Music",
        )
    }

    private suspend fun deezer(q: String): List<Match> = json("https://api.deezer.com/search?limit=12&q=${enc(q)}").optJSONArray("data").objects().map {
        val al = it.optJSONObject("album")
        Match(
            title = it.optString("title"), artist = it.optJSONObject("artist")?.optString("name").orEmpty(), album = al?.optString("title").orEmpty(),
            genre = "", year = "", track = "", durationMs = it.optLong("duration") * 1000,
            coverUrl = al?.optString("cover_xl").orEmpty(), source = "Deezer",
        )
    }

    /** Best matches first. Throws IOException only if neither catalogue could be reached. */
    suspend fun find(song: Song, query: String = searchText(song)): List<Match> {
        var error: Throwable? = null
        suspend fun ask(f: suspend () -> List<Match>): List<Match> = try {
            f().filter { it.title.isNotBlank() }.map { it.copy(score = scoreMatch(song, it)) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
            emptyList()
        }
        val a = ask { itunes(query) }
        val b = if (a.any { it.strong }) emptyList() else ask { deezer(query) }
        if (a.isEmpty() && b.isEmpty()) error?.let { throw IOException(it.message, it) }
        return (a + b).sortedByDescending { it.score }
            .distinctBy { norm(it.title) + "|" + norm(it.artist) + "|" + norm(it.album) }.take(8)
    }

    // ---------- new music ----------

    private fun deezerFind(t: JSONObject, because: String): Find {
        val al = t.optJSONObject("album")
        return Find(
            t.optString("id"), t.optString("title"), t.optJSONObject("artist")?.optString("name").orEmpty(),
            al?.optString("title").orEmpty(), al?.optString("cover_big").orEmpty(), "deezer", t.optString("preview"), because,
        )
    }

    /** Songs by similar artists, and songs by favourite artists that are missing from the library. */
    suspend fun discover(favourites: List<String>, owned: Set<String>, ownedTitles: Set<String>, hidden: Set<String>): List<Find> {
        val groups = ArrayList<List<Find>>()
        var error: Exception? = null
        for (name in favourites) {
            val found = ArrayList<Find>()
            try {
                val hit = json("https://api.deezer.com/search/artist?limit=5&q=${enc(name)}").optJSONArray("data").objects()
                    .firstOrNull { norm(it.optString("name")) == norm(name) }
                if (hit != null) {
                    val id = hit.optString("id")
                    val related = json("https://api.deezer.com/artist/$id/related?limit=12").optJSONArray("data").objects().shuffled().take(3)
                    for (r in related) {
                        json("https://api.deezer.com/artist/${r.optString("id")}/top?limit=4").optJSONArray("data").objects()
                            .mapTo(found) { deezerFind(it, "Because you play $name") }
                    }
                    json("https://api.deezer.com/artist/$id/top?limit=15").optJSONArray("data").objects()
                        .map { deezerFind(it, "More from $name") }
                        .filter { norm(it.title) !in ownedTitles }.take(4).let { found += it }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e
            }
            // Many regional artists are missing from Deezer; Apple's Indian store covers more of them.
            if (found.size < 4) try {
                itunesRaw(name, 25, artistOnly = true).filter { norm(it.optString("artistName")).contains(norm(name)) }
                    .filter { norm(it.optString("trackName")) !in ownedTitles }.take(5).mapTo(found) {
                        Find(
                            it.optString("trackId"), it.optString("trackName"), it.optString("artistName"), it.optString("collectionName"),
                            it.optString("artworkUrl100").replace("100x100bb", "400x400bb"), "itunes", it.optString("previewUrl"), "More from $name",
                        )
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e
            }
            groups += found
        }
        val e = error
        if (groups.all { it.isEmpty() } && e != null) throw IOException(e.message, e)
        // Take turns between favourites so one artist doesn't fill the page.
        val out = ArrayList<Find>()
        for (i in 0 until (groups.maxOfOrNull { it.size } ?: 0)) groups.forEach { g -> g.getOrNull(i)?.let { out += it } }
        return out.filter { it.title.isNotBlank() && it.key !in owned && it.key !in hidden }.distinctBy { it.key }.take(40)
    }

    /** Deezer preview links expire, so a fresh one is requested when needed. */
    suspend fun previewUrl(f: Find): String? = try {
        (if (f.source == "deezer") json("https://api.deezer.com/track/${f.id}").optString("preview") else f.preview).ifBlank { null }
    } catch (e: IOException) {
        null
    }

    fun toJson(list: List<Find>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("id", it.id).put("t", it.title).put("a", it.artist).put("al", it.album).put("c", it.cover).put("s", it.source).put("p", it.preview).put("b", it.because))
        }
    }.toString()

    fun fromJson(s: String): List<Find> = runCatching {
        JSONArray(s).objects().map { Find(it.getString("id"), it.getString("t"), it.getString("a"), it.getString("al"), it.getString("c"), it.getString("s"), it.getString("p"), it.getString("b")) }
    }.getOrDefault(emptyList())
}
