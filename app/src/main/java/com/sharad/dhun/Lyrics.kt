package com.sharad.dhun

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.math.abs

// ---------- text, without any Android code, so it can be unit tested ----------

data class LyricLine(val ms: Long, val text: String)

/** [times] is false when only the words are known. */
data class Words(val lines: List<LyricLine>, val times: Boolean)

private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
private val wordStamp = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
private val note = Regex("""^\s*\[(ar|ti|al|by|re|ve|au|la|length|offset|tool|id|#)\s*:.*]\s*$""", RegexOption.IGNORE_CASE)
private val offsetNote = Regex("""\[offset\s*:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

/** Reads the usual "[01:23.45] words" format. Text without times is kept as it is. */
fun parseLyrics(s: String): Words {
    val rows = s.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val offset = offsetNote.find(s)?.groupValues?.get(1)?.toLongOrNull() ?: 0
    val timed = ArrayList<LyricLine>()
    for (row in rows) {
        var rest = row.trimStart()
        val at = ArrayList<Long>()
        while (true) {
            val m = stamp.matchAt(rest, 0) ?: break
            val (min, sec, part) = m.destructured
            at += min.toLong() * 60_000 + sec.toLong() * 1000 + part.padEnd(3, '0').toLong()
            rest = rest.substring(m.range.last + 1).trimStart()
        }
        val words = rest.replace(wordStamp, "").replace(Regex(" {2,}"), " ").trim()
        // A positive offset means the words should appear sooner.
        at.forEach { timed += LyricLine((it - offset).coerceAtLeast(0), words) }
    }
    if (timed.size > 1 && timed.any { it.ms > 0 }) return Words(timed.sortedBy { it.ms }, true)
    val plain = rows.filter { !note.matches(it) }.map { LyricLine(0, it.replace(stamp, "").replace(wordStamp, "").trim()) }
    return Words(plain.dropWhile { it.text.isEmpty() }.dropLastWhile { it.text.isEmpty() }, false)
}

/** The line being sung, or -1 before the first one. */
fun lineAt(lines: List<LyricLine>, ms: Long): Int {
    var lo = 0
    var hi = lines.size
    while (lo < hi) { val mid = (lo + hi) / 2; if (lines[mid].ms <= ms) lo = mid + 1 else hi = mid }
    return lo - 1
}

// ---------- finding and keeping ----------

/** [shift] moves the words later (positive) or sooner (negative), in milliseconds. */
data class Lyric(val text: String, val source: String, val shift: Long = 0)

data class LyricFind(val match: Match, val synced: String, val plain: String, val instrumental: Boolean) {
    val strong: Boolean get() = match.strong
}

object Lyrics {
    private lateinit var prefs: SharedPreferences
    /** Whether the player shows the words instead of the cover. */
    var showing by mutableStateOf(false); private set

    fun load(p: SharedPreferences) { prefs = p; showing = p.getBoolean("lyrics", false) }
    fun show(on: Boolean) { showing = on; prefs.edit().putBoolean("lyrics", on).apply() }

    /** Kept inside Dhun; the song files are not changed. */
    private fun file(ctx: Context, path: String): File {
        val id = MessageDigest.getInstance("SHA-1").digest(path.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(File(ctx.filesDir, "lyrics").apply { mkdirs() }, "$id.json")
    }

    suspend fun keep(ctx: Context, path: String, l: Lyric) = withContext(Dispatchers.IO) {
        runCatching { file(ctx, path).writeText(JSONObject().put("text", l.text).put("source", l.source).put("shift", l.shift).toString()) }
        Unit
    }

    suspend fun forget(ctx: Context, path: String) = withContext(Dispatchers.IO) { file(ctx, path).delete(); Unit }

    /** What is already on the phone: chosen earlier, then beside the song, then inside it. */
    suspend fun here(ctx: Context, song: Song): Lyric? = withContext(Dispatchers.IO) {
        runCatching { JSONObject(file(ctx, song.path).readText()).let { Lyric(it.getString("text"), it.getString("source"), it.optLong("shift")) } }.getOrNull()
            ?: runCatching { File(song.path.substringBeforeLast('.') + ".lrc").takeIf { it.canRead() && it.length() < 500_000 }?.readText() }.getOrNull()?.takeIf { it.isNotBlank() }?.let { Lyric(it, "from the .lrc file") }
            ?: Tags.read(song.path).let { t -> t["LYRICS"] ?: t["UNSYNCEDLYRICS"] ?: t["SYNCEDLYRICS"] }?.takeIf { it.isNotBlank() }?.let { Lyric(it, "from the song file") }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun ask(song: Song, query: String): List<LyricFind> {
        val a = JSONArray(String(Online.bytes("https://lrclib.net/api/search?$query"), Charsets.UTF_8))
        fun JSONObject.str(k: String) = if (isNull(k)) "" else optString(k)
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
            val m = Match(
                title = o.str("trackName"), artist = o.str("artistName"), album = o.str("albumName"), genre = "", year = "", track = "",
                durationMs = (o.optDouble("duration", 0.0) * 1000).toLong(), coverUrl = "", source = "LRCLIB",
            )
            LyricFind(m.copy(score = scoreMatch(song, m)), o.str("syncedLyrics"), o.str("plainLyrics"), o.optBoolean("instrumental"))
        }.filter { it.synced.isNotBlank() || it.plain.isNotBlank() || it.instrumental }
    }

    /** Best first. Only the song's name and artist are sent. Throws IOException if the service can't be reached. */
    suspend fun search(song: Song, words: String? = null): List<LyricFind> {
        val found = ArrayList<LyricFind>()
        if (words == null && song.hasArtist) {
            val title = cleanName(song.title).replace(Regex("""[\[(][^\])]*[\])]"""), " ").trim().ifBlank { song.title }
            found += ask(song, "track_name=${enc(title)}&artist_name=${enc(song.artists.first())}")
        }
        if (found.none { it.strong }) found += ask(song, "q=${enc(words ?: searchText(song))}")
        return LyricPick.order(song, found)
    }
}

object LyricPick {
    fun order(song: Song, list: List<LyricFind>): List<LyricFind> = list
        .sortedWith(compareByDescending<LyricFind> { it.strong }.thenByDescending { fits(song, it) }.thenByDescending { it.match.score })
        .distinctBy { norm(it.match.title) + "|" + norm(it.match.artist) + "|" + it.match.durationMs / 1000 + "|" + it.synced.isBlank() }.take(15)

    /** Line times only suit a recording of the same length. */
    fun fits(song: Song, f: LyricFind) = f.synced.isNotBlank() && abs(f.match.durationMs - song.durationMs) <= 4000

    /** [chosen] by hand: the times are kept even if the length differs, since they can be adjusted. */
    fun use(song: Song, f: LyricFind, chosen: Boolean): Lyric = when {
        f.synced.isNotBlank() && (chosen || fits(song, f)) -> Lyric(f.synced, "from LRCLIB")
        f.plain.isNotBlank() -> Lyric(f.plain, "from LRCLIB")
        f.synced.isNotBlank() -> Lyric(parseLyrics(f.synced).lines.joinToString("\n") { it.text }, "from LRCLIB")
        else -> Lyric("", "instrumental")
    }
}

// ---------- screen ----------

private sealed interface Found {
    data object Looking : Found
    data object Nothing : Found
    data object NoInternet : Found
    data class Maybe(val list: List<LyricFind>) : Found
    data class Here(val lyric: Lyric) : Found
}

@Composable
fun LyricsPanel(vm: Vm, song: Song, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    var state by remember(song.path) { mutableStateOf<Found>(Found.Looking) }
    var again by remember { mutableIntStateOf(0) }
    var options by remember(song.path) { mutableStateOf(false) }
    var choosing by remember(song.path) { mutableStateOf(false) }
    var writing by remember(song.path) { mutableStateOf(false) }

    LaunchedEffect(song.path, again) {
        state = Found.Looking
        state = Lyrics.here(ctx, song)?.let { Found.Here(it) } ?: try {
            val list = Lyrics.search(song)
            val best = list.firstOrNull()
            when {
                best == null -> Found.Nothing
                best.strong -> LyricPick.use(song, best, false).let { Lyrics.keep(ctx, song.path, it); Found.Here(it) }
                else -> list.filter { it.match.score >= 0.4 }.let { if (it.isEmpty()) Found.Nothing else Found.Maybe(it) }
            }
        } catch (e: IOException) {
            Found.NoInternet
        } catch (e: org.json.JSONException) {
            Found.NoInternet
        }
    }
    fun take(l: Lyric) { state = Found.Here(l); scope.launch { Lyrics.keep(ctx, song.path, l) } }

    Column(modifier) {
        when (val s = state) {
            Found.Looking -> Middle(Modifier.weight(1f)) { CircularProgressIndicator(); Text("Looking for lyrics", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodyMedium) }
            Found.Nothing -> Middle(Modifier.weight(1f)) {
                Text("No lyrics found", style = MaterialTheme.typography.titleLarge)
                Text("Search with other words, or paste the lyrics yourself.", Modifier.padding(top = 6.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = c.onSurfaceVariant)
                Row { TextButton({ choosing = true }) { Text("Search") }; TextButton({ writing = true }) { Text("Paste lyrics") } }
            }
            Found.NoInternet -> Middle(Modifier.weight(1f)) {
                Text("Couldn't reach the lyrics service", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text("Check your internet connection. Lyrics you have already seen work without it.", Modifier.padding(top = 6.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = c.onSurfaceVariant)
                Row { TextButton({ again++ }) { Text("Try again") }; TextButton({ writing = true }) { Text("Paste lyrics") } }
            }
            is Found.Maybe -> Column(Modifier.weight(1f)) {
                Text("Is it one of these?", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                LazyColumn(Modifier.weight(1f)) { items(s.list) { f -> FindRow(f) { take(LyricPick.use(song, f, true)) } } }
                Row { TextButton({ choosing = true }) { Text("Search") }; TextButton({ writing = true }) { Text("Paste lyrics") } }
            }
            is Found.Here -> {
                val words = remember(s.lyric.text) { parseLyrics(s.lyric.text) }
                if (words.lines.isEmpty()) Middle(Modifier.weight(1f)) { Text("No words in this one", style = MaterialTheme.typography.titleLarge); Text("It is listed as instrumental.", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
                else if (words.times) Following(vm, words.lines, s.lyric.shift, Modifier.weight(1f))
                else Plain(words.lines, Modifier.weight(1f))
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Lyrics ${s.lyric.source}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton({ options = true }) { Text("Lyrics options") }
                }
                if (options) Options(s.lyric, words.times, { take(it) }, choose = { options = false; choosing = true }, write = { options = false; writing = true },
                    drop = { options = false; scope.launch { Lyrics.forget(ctx, song.path); again++ } }) { options = false }
            }
        }
    }
    if (choosing) Chooser(song, { choosing = false; take(LyricPick.use(song, it, true)) }) { choosing = false }
    if (writing) Writer((state as? Found.Here)?.lyric, { writing = false; take(it) }) { writing = false }
}

@Composable
private fun Middle(modifier: Modifier, content: @Composable () -> Unit) =
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.Center, Alignment.CenterHorizontally) { content() }

/** Keeps the line being sung in view. Tapping a line jumps to it. */
@Composable
private fun Following(vm: Vm, lines: List<LyricLine>, shift: Long, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    var ms by remember { mutableLongStateOf(vm.position) }
    LaunchedEffect(vm.now, vm.playing) { while (true) { ms = vm.position; delay(100) } }
    val cur = lineAt(lines, ms - shift + 150)
    val list = rememberLazyListState()
    val held by list.interactionSource.collectIsDraggedAsState()
    var free by remember { mutableStateOf(false) }
    // After scrolling by hand, the words stay put for a few seconds before following the song again.
    LaunchedEffect(held) { if (held) free = true else if (free) { delay(4000); free = false } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val h = maxHeight
        val up = with(LocalDensity.current) { (h * 0.32f).roundToPx() }
        LaunchedEffect(cur, free, lines, up) { if (!free) list.animateScrollToItem((cur + 1).coerceAtLeast(0), -up) }
        LazyColumn(Modifier.fillMaxSize(), list) {
            // An empty row on top, so that the first line has somewhere to come from.
            item { Box(Modifier.padding(top = h * 0.32f)) }
            itemsIndexed(lines) { i, l ->
                val ink by animateColorAsState(if (i == cur) c.onBackground else c.onSurfaceVariant.copy(alpha = if (i < cur) 0.55f else 0.8f), label = "line")
                Text(
                    l.text.ifEmpty { "♪" }, Modifier.fillMaxWidth().clickable(onClickLabel = "Play from here") { vm.seek((l.ms + shift).coerceAtLeast(0)); free = false }.padding(horizontal = 4.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = if (i == cur) FontWeight.Bold else FontWeight.Medium, color = ink,
                )
            }
            item { Box(Modifier.padding(top = h * 0.6f)) }
        }
    }
}

@Composable
private fun Plain(lines: List<LyricLine>, modifier: Modifier) = LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 10.dp)) {
    items(lines) { Text(it.text, Modifier.padding(horizontal = 4.dp, vertical = 3.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground) }
}

@Composable
private fun FindRow(f: LyricFind, pick: () -> Unit) {
    val m = f.match
    Column(Modifier.fillMaxWidth().clickable(onClick = pick).padding(vertical = 10.dp)) {
        Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            listOf(m.artist, time(m.durationMs), if (f.synced.isNotBlank()) "follows the song" else if (f.instrumental) "instrumental" else "words only").filter { it.isNotBlank() }.joinToString(", "),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Options(l: Lyric, times: Boolean, set: (Lyric) -> Unit, choose: () -> Unit, write: () -> Unit, drop: () -> Unit, close: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            Text("Lyrics", Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.headlineSmall)
            if (times) {
                Text("If the words are ahead of the singing, choose Later. If they lag behind, choose Sooner.", Modifier.padding(horizontal = 24.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton({ set(l.copy(shift = l.shift - 500)) }) { Text("Sooner") }
                    Text(if (l.shift == 0L) "On time" else "%.1f s %s".format(abs(l.shift) / 1000f, if (l.shift > 0) "later" else "sooner"), style = MaterialTheme.typography.titleMedium)
                    TextButton({ set(l.copy(shift = l.shift + 500)) }) { Text("Later") }
                }
            }
            SheetItem(Ic.Search, "Find other lyrics", choose)
            SheetItem(Ic.Edit, "Edit or paste lyrics", write)
            SheetItem(Ic.Refresh, "Start again for this song", drop)
        }
    }
}

@Composable
private fun Chooser(song: Song, pick: (LyricFind) -> Unit, close: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var words by remember { mutableStateOf(searchText(song)) }
    var list by remember { mutableStateOf<List<LyricFind>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf(false) }
    fun look() { scope.launch {
        busy = true; problem = false
        try { list = Lyrics.search(song, words) } catch (e: IOException) { problem = true } catch (e: org.json.JSONException) { problem = true } finally { busy = false }
    } }
    LaunchedEffect(Unit) { look() }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 24.dp).imePadding()) {
            Text("Find lyrics", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(words, { words = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Song and artist") }, singleLine = true)
            Button({ look() }, Modifier.padding(vertical = 8.dp), enabled = !busy && words.isNotBlank()) { Text(if (busy) "Searching" else "Search") }
            val l = list
            if (problem) Text("Couldn't reach the lyrics service. Check your internet connection.", Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
            else if (l != null && l.isEmpty()) Text("Nothing found. Try fewer words, or the song's name in another script.", Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
            LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(bottom = 28.dp)) { items(l.orEmpty()) { f -> FindRow(f) { pick(f) } } }
        }
    }
}

@Composable
private fun Writer(old: Lyric?, save: (Lyric) -> Unit, close: () -> Unit) {
    var text by remember { mutableStateOf(old?.text.orEmpty()) }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp).imePadding()) {
            Text("Edit or paste lyrics", style = MaterialTheme.typography.headlineSmall)
            Text("Lines that start with a time, such as [01:15.20], follow the song.", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().padding(top = 8.dp).weight(1f, fill = false).heightIn(min = 160.dp, max = 420.dp), label = { Text("Lyrics") })
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.End) {
                TextButton(close) { Text("Cancel") }
                Button({ save(Lyric(text.trim(), if (old != null && old.text == text) old.source else "added by you", old?.shift ?: 0)) }, enabled = text.isNotBlank()) { Text("Save") }
            }
        }
    }
}
