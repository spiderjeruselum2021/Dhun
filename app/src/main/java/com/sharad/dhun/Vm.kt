package com.sharad.dhun

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data object Library : Screen
    data object Discover : Screen
    data object Stats : Screen
    data object Settings : Screen
    data object Fix : Screen
    data object Look : Screen
    data object Sort : Screen
    data object Duplicates : Screen
    data object Bin : Screen
    data class Collection(val kind: Kind, val key: String) : Screen
    data class Edit(val paths: List<String>) : Screen
}

enum class Kind { Album, Artist, Folder, Playlist, Mix, Favourites, Genre, Category, Decade, Mood }
enum class SortBy(val label: String) { Title("Title"), Artist("Artist"), Added("Recently added"), Played("Most played"), Length("Length") }

data class QItem(val uid: Long, val path: String)

enum class FixState { Waiting, Looking, Ready, NotFound, Saving, Saved, Error }

class FixEntry(val song: Song, val needsArt: Boolean) {
    var state by mutableStateOf(FixState.Waiting)
    var options by mutableStateOf<List<Match>>(emptyList())
    var pick by mutableIntStateOf(0)
    var message by mutableStateOf("")
    var urgent = false
    val match: Match? get() = options.getOrNull(pick)
}

class Vm(app: Application) : AndroidViewModel(app) {
    private val db = Db.get(app)
    /** Changes to favourites, playlists and categories are written one after another, in the order they were made. */
    private val disk = Dispatchers.IO.limitedParallelism(1)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // navigation
    val stack = mutableStateListOf<Screen>(Screen.Home)
    var playerOpen by mutableStateOf(false)
    var quizOpen by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    fun go(s: Screen) { playerOpen = false; if (stack.last() != s) stack += s }
    fun tab(s: Screen) { playerOpen = false; stack.clear(); stack += s }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    // library
    var hasAccess by mutableStateOf(false)
    var loading by mutableStateOf(true)
    private var everything: List<Song> = emptyList()
    private var infos: Map<String, FileInfo> = emptyMap()
    var folders by mutableStateOf<List<Pair<String, Int>>>(emptyList())
    var songs by mutableStateOf<List<Song>>(emptyList())
    var byPath by mutableStateOf<Map<String, Song>>(emptyMap())
    private var allByPath: Map<String, Song> = emptyMap()
    /** Also finds songs that the library hides, which can still be playing. */
    fun songAt(path: String): Song? = byPath[path] ?: allByPath[path]
    var plays by mutableStateOf<List<Play>>(emptyList())
    var playCount by mutableStateOf<Map<String, Int>>(emptyMap())
    var favs by mutableStateOf<List<String>>(emptyList())
    var playlists by mutableStateOf<List<Playlist>>(emptyList())
    var categories by mutableStateOf<Map<String, String>>(emptyMap()) // path to category
    var guesses by mutableStateOf<Map<String, String>>(emptyMap())
    private var chosen: Map<String, String> = emptyMap()
    private var onlineGuesses: Map<String, String> = emptyMap()
    var noArt by mutableStateOf<Set<String>>(emptySet())
    var mixes by mutableStateOf<List<Mix>>(emptyList())
    private var taste: Taste? = null
    private var artJob: Job? = null
    private var mixJob: Job? = null

    // settings
    var theme by mutableStateOf(prefs.getString("theme", "system") ?: "system"); private set
    var minSeconds by mutableIntStateOf(prefs.getInt("min", 30)); private set
    var sort by mutableStateOf(SortBy.entries.firstOrNull { it.name == prefs.getString("sort", null) } ?: SortBy.Title); private set

    val viz: Viz get() = Shared.viz
    fun changeViz(v: Viz) = Shared.changeViz(v)

    // player
    private var controller: MediaController? = null
    var now by mutableStateOf<QItem?>(null)
    var playing by mutableStateOf(false)
    var queue by mutableStateOf<List<QItem>>(emptyList())
    var index by mutableIntStateOf(0)
    val shuffle: Boolean get() = Shared.shuffle
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    private var original: List<String> by Shared::original

    private fun start(app: Application) {
        viewModelScope.launch(Dispatchers.IO) { Tags.recover(app) }
        checkAccess()
        viewModelScope.launch { connect() }
        viewModelScope.launch { Events.played.collect { loadPlays() } }
        viewModelScope.launch { Events.unplayable.collect { message = "Couldn't play ${it.ifBlank { "this song" }}" } }
    }

    private val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permissionName: String get() = permission
    var canEdit by mutableStateOf(false)

    // sheets shown over any screen
    var menuFor by mutableStateOf<Song?>(null)
    var addTo by mutableStateOf<List<Song>?>(null)
    var categorise by mutableStateOf<List<Song>?>(null)

    fun checkAccess() {
        val ok = ContextCompat.checkSelfPermission(getApplication(), permission) == PackageManager.PERMISSION_GRANTED
        val gained = ok && !hasAccess
        hasAccess = ok
        canEdit = Environment.isExternalStorageManager()
        if (!ok) loading = false else if (gained) reload()
    }

    fun reload() {
        viewModelScope.launch {
            if (songs.isEmpty()) loading = true
            refreshSongs()
            loadPlays()
            loading = false
            restoreQueue()
            indexArt()
        }
    }

    private suspend fun refreshSongs() {
        val app = getApplication<Application>()
        val r = withContext(disk) { Triple(Library.scan(app), db.favs(), db.playlists()) }
        chosen = withContext(disk) { db.categories() }.mapValues { if (it.value == "Soundtracks") "Movie soundtracks" else it.value }
        sounds = withContext(Dispatchers.IO) { db.sounds() }
        infos = withContext(Dispatchers.IO) { db.infos() }
        everything = r.first
        favs = r.second
        playlists = r.third
        prepareStyles()
        applyFilter()
    }

    /** Genre and year as read from the file, where Android's index is behind. */
    private fun detailed(s: Song): Song = infos[s.path]?.takeIf { it.modified == s.modifiedSec && it.genre != null }?.let { s.copy(genre = it.genre.orEmpty(), year = it.year) } ?: s

    /** What each song's own details say it is; blank when they say nothing. Remembered, because working it out for a whole library takes a moment. */
    private val styles = java.util.concurrent.ConcurrentHashMap<Song, String>()
    private fun styleFor(s: Song): String? = chosen[s.path] ?: styles.getOrPut(s) { categoryOf(s, emptyMap()).orEmpty() }.ifEmpty { null }
    private suspend fun prepareStyles() { val all = everything; withContext(Dispatchers.Default) { for (s in all) { val x = detailed(s); styles.getOrPut(x) { categoryOf(x, emptyMap()).orEmpty() } } } }

    private fun applyFilter() {
        folders = everything.groupingBy { it.folder }.eachCount().toList().sortedBy { it.first.substringAfterLast('/').lowercase() }
        songs = everything.filter { folderOn(it.folder) && it.durationMs >= minSeconds * 1000L }
            .map { detailed(it) }
            .sortedBy { it.title.lowercase() }
        allByPath = everything.associateBy { it.path }
        byPath = songs.associateBy { it.path }
        refreshCategories()
    }

    private fun refreshCategories() {
        moods = moodsOf(sounds.filter { it.value.energy >= 0 && it.key in byPath })
        categories = songs.mapNotNull { s -> styleFor(s)?.let { s.path to it } }.toMap()
        guesses = guessCategories(songs, categories) + onlineGuesses.filterKeys { it !in categories }
    }

    fun folderOn(folder: String): Boolean = when (folder) {
        in prefs.getStringSet("folders_on", emptySet())!! -> true
        in prefs.getStringSet("folders_off", emptySet())!! -> false
        else -> Library.looksLikeMusic(folder)
    }

    fun setFolder(folder: String, on: Boolean) {
        val yes = prefs.getStringSet("folders_on", emptySet())!!.toMutableSet()
        val no = prefs.getStringSet("folders_off", emptySet())!!.toMutableSet()
        if (on) { yes += folder; no -= folder } else { no += folder; yes -= folder }
        prefs.edit().putStringSet("folders_on", yes).putStringSet("folders_off", no).apply()
        applyFilter(); rebuildMixes(); indexArt()
    }

    fun setMin(sec: Int) { minSeconds = sec; prefs.edit().putInt("min", sec).apply(); applyFilter(); rebuildMixes() }
    fun setThemeMode(t: String) { theme = t; prefs.edit().putString("theme", t).apply() }
    fun setSortBy(s: SortBy) { sort = s; prefs.edit().putString("sort", s.name).apply() }

    fun sorted(list: List<Song>): List<Song> = when (sort) {
        SortBy.Title -> list.sortedBy { it.title.lowercase() }
        SortBy.Artist -> list.sortedWith(compareBy({ !it.hasArtist }, { it.artist.lowercase() }, { it.album.lowercase() }, { it.track }))
        SortBy.Added -> list.sortedByDescending { it.addedSec }
        SortBy.Played -> list.sortedByDescending { playCount[it.path] ?: 0 }
        SortBy.Length -> list.sortedByDescending { it.durationMs }
    }

    private suspend fun loadPlays() {
        plays = withContext(Dispatchers.IO) { db.plays() }
        playCount = plays.filter { it.counted }.groupingBy { it.path }.eachCount()
        rebuildMixes()
    }

    private fun rebuildMixes() {
        mixJob?.cancel()
        mixJob = viewModelScope.launch {
            val s = songs.map { x -> categories[x.path]?.let { x.copy(genre = it) } ?: x }; val p = plays; val md = moods
            val (t, m) = withContext(Dispatchers.Default) { Taste(s, p, System.currentTimeMillis(), moods = md).let { it to it.mixes() } }
            taste = t
            mixes = m.map { x -> x.copy(songs = x.songs.mapNotNull { byPath[it.path] }) }
        }
    }

    /** Checks in the background which songs have no cover, and remembers the answer until the file changes. */
    private fun indexArt() {
        artJob?.cancel()
        artJob = viewModelScope.launch {
            val list = songs
            val missing = HashSet<String>()
            withContext(Dispatchers.IO) {
                val known = db.artIndex()
                for (s in list) {
                    yield()
                    val k = known[s.path]
                    val has = if (k != null && k.first == s.modifiedSec) k.second
                    else (Covers.embedded(s.path) != null).also { db.setArt(s.path, s.modifiedSec, it) }
                    if (!has) missing += s.path
                }
            }
            noArt = missing
            val fresh = withContext(Dispatchers.IO) {
                val out = HashMap<String, FileInfo>()
                for (s in list) {
                    yield()
                    if (infos[s.path]?.modified == s.modifiedSec) continue
                    // Marked first, so a damaged file that stops the app is skipped next time.
                    db.setInfo(s.path, FileInfo(s.modifiedSec, null, 0))
                    val t = Tags.read(s.path)
                    val i = if (t.isEmpty()) FileInfo(s.modifiedSec, null, 0)
                    else FileInfo(s.modifiedSec, t["GENRE"].orEmpty(), Regex("\\d{4}").find(t["DATE"].orEmpty())?.value?.toInt() ?: 0)
                    db.setInfo(s.path, i)
                    out[s.path] = i
                }
                out
            }
            if (fresh.isNotEmpty()) {
                infos = infos + fresh
                prepareStyles()
                applyFilter()
                rebuildMixes()
            }
        }
    }

    // ---------- collections ----------

    fun songsOf(c: Screen.Collection): List<Song> = when (c.kind) {
        Kind.Album -> songs.filter { albumKey(it) == c.key }.sortedWith(compareBy({ it.track }, { it.title.lowercase() }))
        Kind.Artist -> songs.filter { s -> if (c.key == UNKNOWN) !s.hasArtist else s.artists.any { it.equals(c.key, true) } }
            .sortedWith(compareBy({ it.album.lowercase() }, { it.track }, { it.title.lowercase() }))
        Kind.Folder -> songs.filter { it.folder == c.key }.sortedBy { it.fileName.lowercase() }
        Kind.Genre -> songs.filter { it.genre.equals(c.key, true) }
        Kind.Category -> songs.filter { categories[it.path] == c.key }
        Kind.Mood -> songs.filter { moods[it.path] == c.key }
        Kind.Decade -> songs.filter { decadeOf(it) == c.key }.sortedBy { it.year }
        Kind.Playlist -> playlists.firstOrNull { "${it.id}" == c.key }?.paths.orEmpty().mapNotNull { byPath[it] }
        Kind.Mix -> mixes.firstOrNull { it.key == c.key }?.songs.orEmpty().mapNotNull { byPath[it.path] }
        Kind.Favourites -> favs.mapNotNull { byPath[it] }
    }

    fun titleOf(c: Screen.Collection): String = when (c.kind) {
        Kind.Album -> songs.firstOrNull { albumKey(it) == c.key }?.album.orEmpty()
        Kind.Folder -> c.key.substringAfterLast('/')
        Kind.Playlist -> playlists.firstOrNull { "${it.id}" == c.key }?.name.orEmpty()
        Kind.Mix -> mixes.firstOrNull { it.key == c.key }?.title.orEmpty()
        Kind.Favourites -> "Favourites"
        else -> c.key
    }

    fun albumKey(s: Song): String = s.album.lowercase() + "|" + (s.albumArtist.ifBlank { if (s.hasAlbum) "" else s.folder }).lowercase()

    // ---------- deleting and duplicates ----------

    /** Android's own confirmation, shown by the main screen. */
    var confirm by mutableStateOf<android.content.IntentSender?>(null)
    private var afterConfirm: (suspend () -> Unit)? = null
    var bin by mutableStateOf<List<Binned>>(emptyList())
    var dups by mutableStateOf<List<DupGroup>?>(null)
    var dupProgress by mutableStateOf<Float?>(null)
    val dupTicks = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    private var dupJob: Job? = null

    fun delete(list: List<Song>, handOver: Map<String, String> = emptyMap()) = viewModelScope.launch {
        val app = getApplication<Application>()
        val paths = list.map { it.path }.toSet()
        val sender = withContext(Dispatchers.IO) { runCatching { Library.uris(app, paths.toList()).takeIf { it.isNotEmpty() }?.let { Library.binRequest(app, it, true) } }.getOrNull() }
        if (sender == null) { message = "Couldn't delete. Refresh the library and try again."; return@launch }
        afterConfirm = {
            controller?.let { c -> for (i in c.mediaItemCount - 1 downTo 0) if (c.getMediaItemAt(i).mediaId in paths) c.removeMediaItem(i) }
            if (handOver.isNotEmpty()) withContext(Dispatchers.IO) { db.handOver(handOver) }
            refreshSongs()
            loadPlays()
            dups = dups?.map { g -> g.copy(songs = g.songs.filter { it.path !in paths }) }?.filter { it.songs.size > 1 }
            paths.forEach { dupTicks.remove(it) }
            fixes.removeAll { it.song.path in paths }
            message = "Moved ${count(paths.size, "song")} to the bin. You can restore ${if (paths.size == 1) "it" else "them"} for 30 days."
        }
        confirm = sender
    }

    fun confirmed(yes: Boolean) {
        val f = afterConfirm
        afterConfirm = null
        if (yes && f != null) viewModelScope.launch { f() }
    }

    fun loadBin() = viewModelScope.launch { bin = withContext(Dispatchers.IO) { runCatching { Library.binned(getApplication()) }.getOrDefault(emptyList()) } }

    fun restore(list: List<Binned>) {
        val sender = runCatching { Library.binRequest(getApplication(), list.map { it.uri }, false) }.getOrNull()
        if (sender == null) { message = "Couldn't restore. Try the bin in the Files app."; return }
        afterConfirm = { refreshSongs(); loadPlays(); loadBin(); indexArt(); message = "Restored ${count(list.size, "song")}" }
        confirm = sender
    }

    /** Songs left to listen to, while copies are being looked for by sound. */
    var dupListen by mutableIntStateOf(0)
    /** Also looks in folders that are switched off, and at short clips. */
    var dupEverywhere by mutableStateOf(false); private set
    val dupHidden: Int get() = everything.size - songs.size
    var dupHeard by mutableStateOf(false); private set

    fun changeDupEverywhere(on: Boolean) { dupEverywhere = on; findDups() }

    /** By name and contents first, which is quick, then by listening to the songs those turn up. [all] listens to every song. */
    fun findDups(all: Boolean = false) {
        dupJob?.cancel()
        dupListen = 0
        if (!all) { dupTicks.clear(); dups = null; dupProgress = 0f; dupHeard = false }
        dupJob = viewModelScope.launch {
            val list = if (dupEverywhere) everything else songs
            val same = withContext(Dispatchers.IO) { Library.identical(list) { i, n -> dupProgress = if (n > 0) i.toFloat() / n else 0f } }
            var prints = withContext(Dispatchers.IO) { db.prints(list) }
            suspend fun show() {
                val g = withContext(Dispatchers.Default) { findDuplicates(list, same, playCount, prints.filterValues { it.isNotEmpty() }) }
                // Only byte-for-byte copies are ticked in advance. The rest are for the person to judge.
                g.filter { it.exact }.forEach { x -> x.songs.drop(1).forEach { if (it.path !in dupTicks) dupTicks[it.path] = true } }
                dups = g
            }
            show()
            dupProgress = null
            val copies = same.flatMap { it.drop(1) }.map { it.path }.toSet()
            val todo = (if (all) list.filter { it.path !in copies && it.durationMs >= 35_000 } else withContext(Dispatchers.Default) { namesakes(list.filter { it.path !in copies }, loose = true).flatMap { listOf(it.first, it.second) }.distinctBy { it.path } }).filter { it.path !in prints }
            dupListen = todo.size
            val found = java.util.concurrent.ConcurrentHashMap<String, IntArray>()
            // Three at a time keeps the phone usable. What is learned is kept, so stopping loses nothing.
            val next = java.util.concurrent.atomic.AtomicInteger()
            kotlinx.coroutines.coroutineScope {
                repeat(3) {
                    launch(Dispatchers.Default) {
                        while (true) {
                            val s = todo.getOrNull(next.getAndIncrement()) ?: break
                            yield()
                            val p = runCatching { Listen.print(s.path) }.getOrNull()
                            found[s.path] = p ?: IntArray(0)
                            db.setPrint(s.path, s.modifiedSec, p)
                            withContext(Dispatchers.Main) { dupListen-- }
                        }
                    }
                }
            }
            dupListen = 0
            if (found.isNotEmpty() || all) { prints = prints + found; show() }
            dupHeard = all || list.all { it.path in prints || it.path in copies || it.durationMs < 35_000 }
        }
    }

    /** Keeps what has been found so far. */
    fun stopDupListen() { dupJob?.cancel(); dupListen = 0; dupProgress = null }

    fun tickDup(g: DupGroup, s: Song) {
        val on = dupTicks[s.path] != true
        if (on && g.songs.count { dupTicks[it.path] != true } <= 1) { message = "One copy always stays. Untick another copy first."; return }
        dupTicks[s.path] = on
    }

    /** Files that only share a name may be different songs, so those are never ticked for you. */
    fun tickExtras() { dups?.filter { it.why != Same.Name }?.forEach { g -> g.songs.forEachIndexed { i, s -> dupTicks[s.path] = i > 0 } } }

    fun deleteDups() {
        val moves = HashMap<String, String>()
        val gone = ArrayList<Song>()
        // Groups that keep a copy come first. A group where all are ticked is only cleared if one of its songs
        // is also in a group that keeps something, so at least one copy of every song always stays.
        dups?.sortedBy { g -> g.songs.all { dupTicks[it.path] == true } }?.forEach { g ->
            val keep = g.songs.firstOrNull { dupTicks[it.path] != true } ?: g.songs.firstOrNull { it.path in moves } ?: return@forEach
            g.songs.filter { dupTicks[it.path] == true }.forEach { gone += it; if (it.path != keep.path) moves[it.path] = keep.path }
        }
        // A kept copy in one group can be deleted in another, so follow the trail to a file that stays.
        fun end(p: String): String { var x = p; var n = 0; while (x in moves && n++ < 20) x = moves.getValue(x); return x }
        if (gone.isNotEmpty()) delete(gone.distinctBy { it.path }, moves.mapValues { end(it.value) })
    }

    // ---------- categories ----------

    /** Kept inside Dhun; the song files are not changed. */
    fun setCategory(list: List<Song>, name: String?) {
        val paths = list.map { it.path }
        chosen = if (name == null) chosen - paths.toSet() else chosen + paths.associateWith { name }
        refreshCategories()
        rebuildMixes()
        viewModelScope.launch(disk) { db.setCategory(paths, name) }
    }

    fun acceptGuesses() {
        val g = guesses
        g.entries.groupBy({ it.value }, { it.key }).forEach { (name, paths) -> setCategory(paths.mapNotNull { byPath[it] }, name) }
        message = "Sorted ${count(g.size, "song")}"
    }

    // moods, judged by listening to the files
    var sounds by mutableStateOf<Map<String, Sound>>(emptyMap())
    var moods by mutableStateOf<Map<String, String>>(emptyMap())
    var listenLeft by mutableIntStateOf(0)
    var listening by mutableStateOf(false)
    private var listenJob: Job? = null

    fun stopListening() { listenJob?.cancel() }

    fun listenToSongs() {
        if (listening) return
        listenJob = viewModelScope.launch {
            listening = true
            try {
                val todo = songs.filter { it.path !in sounds }
                listenLeft = todo.size
                var got = sounds
                for ((i, s) in todo.withIndex()) {
                    val r = withContext(Dispatchers.Default) {
                        val x = Listen.sample(s.path)?.let { (a, rate) -> analyse(a, rate) } ?: Sound(-1f, 0)
                        db.setSound(s.path, s.modifiedSec, x)
                        x
                    }
                    got = got + (s.path to r)
                    listenLeft--
                    // Shown in steps, since every new song can shift the others a little.
                    if (i % 20 == 19 || listenLeft == 0) { sounds = got; refreshCategories() }
                }
                message = "Sorted ${count(todo.size, "song")} by mood"
            } finally {
                listening = false
                sounds = withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { db.sounds() }
                refreshCategories()
                rebuildMixes()
            }
        }
    }

    fun renameCategory(from: String, to: String) {
        val list = songs.filter { categories[it.path] == from }
        setCategory(list, to)
        if (stack.last() == Screen.Collection(Kind.Category, from)) { stack.removeAt(stack.lastIndex); stack += Screen.Collection(Kind.Category, to) }
        message = "Renamed to $to"
    }

    var sortLeft by mutableIntStateOf(0)
    var sortRunning by mutableStateOf(false)
    private var sortJob: Job? = null
    private val sortTried = HashSet<String>()

    fun stopSorting() { sortJob?.cancel() }

    /** Sure matches are sorted straight away; less certain ones wait as suggestions. */
    fun sortOnline() {
        if (sortRunning) return
        sortJob = viewModelScope.launch {
            sortRunning = true
            var done = 0
            try {
                val todo = songs.filter { it.path !in categories && it.path !in guesses && it.path !in sortTried }
                sortLeft = todo.size
                for (s in todo) {
                    if (s.path !in categories) {
                        val m = Online.find(s).firstOrNull { it.score >= 0.6 && styleFrom(it.genre, it.title, it.album) != null }
                        val style = m?.let { styleFrom(it.genre, it.title, it.album) }
                        if (style != null && m.strong) { setCategory(listOf(s), style); done++ }
                        else if (style != null) { onlineGuesses = onlineGuesses + (s.path to style); refreshCategories() }
                    }
                    sortTried += s.path
                    sortLeft--
                }
                message = if (todo.isEmpty()) "Dhun has already looked these up" else "Sorted ${count(done, "song")} online"
            } catch (e: java.io.IOException) {
                message = "Couldn't reach the music catalogue. Check your internet connection."
            } finally {
                sortRunning = false
            }
        }
    }

    fun toggleFav(path: String) {
        val on = path !in favs
        favs = if (on) listOf(path) + favs else favs - path
        viewModelScope.launch(disk) { db.setFav(path, on) }
    }

    fun createPlaylist(name: String, paths: List<String> = emptyList()) = viewModelScope.launch {
        playlists = withContext(Dispatchers.IO) {
            val id = db.createPlaylist(name.trim())
            if (paths.isNotEmpty()) db.setPlaylist(id, paths)
            db.playlists()
        }
        message = "Created $name"
    }

    fun addToPlaylist(p: Playlist, paths: List<String>) {
        val fresh = paths.filter { it !in p.paths }
        if (fresh.isNotEmpty()) savePlaylist(p, p.paths + fresh)
        message = if (fresh.isEmpty()) "Already in ${p.name}" else "Added to ${p.name}"
    }

    fun savePlaylist(p: Playlist, paths: List<String>) {
        playlists = playlists.map { if (it.id == p.id) it.copy(paths = paths) else it }
        viewModelScope.launch(disk) { db.setPlaylist(p.id, paths) }
    }

    fun renamePlaylist(p: Playlist, name: String) = viewModelScope.launch {
        playlists = withContext(Dispatchers.IO) { db.renamePlaylist(p.id, name.trim()); db.playlists() }
    }

    fun deletePlaylist(p: Playlist) = viewModelScope.launch {
        playlists = withContext(Dispatchers.IO) { db.deletePlaylist(p.id); db.playlists() }
        message = "Deleted ${p.name}"
    }

    fun clearHistory() = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.clearPlays() }
        loadPlays()
        message = "Listening history cleared"
    }

    // ---------- playback ----------

    private suspend fun connect() {
        val app = getApplication<Application>()
        val c = try {
            MediaController.Builder(app, SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = "The player couldn't start. Close Dhun and open it again."
            return
        }
        controller = c
        c.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                sync(events.contains(Player.EVENT_TIMELINE_CHANGED))
            }
        })
        sync(true)
        restoreQueue()
    }

    private fun uid(m: MediaItem) = m.mediaMetadata.extras?.getLong("uid") ?: 0L

    private fun sync(timeline: Boolean) {
        val c = controller ?: return
        playing = c.playWhenReady && c.playbackState != Player.STATE_ENDED && c.playbackState != Player.STATE_IDLE
        repeat = c.repeatMode
        index = c.currentMediaItemIndex
        if (timeline) queue = (0 until c.mediaItemCount).map { i -> c.getMediaItemAt(i).let { QItem(uid(it), it.mediaId) } }
        now = c.currentMediaItem?.let { QItem(uid(it), it.mediaId) }
    }

    private suspend fun restoreQueue() {
        val c = controller ?: return
        if (c.mediaItemCount > 0 || byPath.isEmpty()) return
        val (paths, i, pos) = withContext(Dispatchers.IO) { SavedQueue.load(getApplication()) }
        if (paths.isEmpty() || c.mediaItemCount > 0) return
        val current = paths.getOrNull(i)
        val list = paths.mapNotNull { songAt(it) }
        if (list.isEmpty()) return
        val before = withContext(Dispatchers.IO) { SavedQueue.original(getApplication()) }
        if (c.mediaItemCount > 0) return
        val at = list.indexOfFirst { it.path == current }
        // Turning shuffle off after a restart still brings back the order from before it
        original = if (shuffle && before.isNotEmpty()) before else list.map { it.path }
        c.setMediaItems(list.map { it.toMediaItem() }, at.coerceAtLeast(0), if (at < 0) 0 else pos)
        c.prepare()
    }

    val position: Long get() = controller?.currentPosition ?: 0
    /** The same in seconds, or -1 when no player is at hand. */
    val place: Float get() = controller?.takeIf { it.isConnected }?.let { it.currentPosition / 1000f } ?: -1f
    val duration: Long get() = controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0 } ?: now?.let { songAt(it.path)?.durationMs } ?: 0

    fun play(list: List<Song>, start: Int = 0, shuffled: Boolean? = null) {
        val c = controller ?: return
        if (list.isEmpty()) return
        stopPreview()
        if (shuffled != null) rememberShuffle(shuffled)
        original = list.map { it.path }
        val order = when {
            !shuffle -> list
            shuffled == true -> list.shuffled()
            else -> listOf(list[start]) + (list.filterIndexed { i, _ -> i != start }).shuffled()
        }
        c.setMediaItems(order.map { it.toMediaItem() }, if (shuffle) 0 else start, 0)
        c.prepare()
        c.play()
    }

    /** Mixes are already in a considered order, so they play as arranged. */
    fun playInOrder(list: List<Song>, start: Int = 0) { rememberShuffle(false); play(list, start) }

    private fun rememberShuffle(on: Boolean) = Shared.changeShuffle(on)

    fun toggleShuffle() { controller?.let { Shared.toggleShuffle(it) } }
    fun cycleRepeat() { controller?.let { Shared.cycleRepeat(it) } }

    /** Pauses the music for the game. True if something was playing. */
    fun hush(): Boolean { stopPreview(); val was = controller?.isPlaying == true; controller?.pause(); return was }
    fun resume() { controller?.play() }

    fun toggle() {
        val c = controller ?: return
        if (playing) c.pause() else {
            stopPreview()
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition(0)
            c.play()
        }
    }

    fun next() { controller?.seekToNextMediaItem() }
    fun prev() { controller?.seekToPrevious() }
    fun seek(ms: Long) { controller?.seekTo(ms) }
    fun jump(i: Int) { controller?.run { seekTo(i, 0); prepare(); play() } }

    fun playNext(list: List<Song>) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return play(list)
        c.addMediaItems(c.currentMediaItemIndex + 1, list.map { it.toMediaItem() })
        message = if (list.size == 1) "Playing next: ${list[0].title}" else "${list.size} songs will play next"
    }

    fun enqueue(list: List<Song>) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return play(list)
        c.addMediaItems(list.map { it.toMediaItem() })
        message = if (list.size == 1) "Added to the queue" else "Added ${list.size} songs to the queue"
    }

    fun moveQueue(from: Int, to: Int) {
        if (from !in queue.indices || to !in queue.indices) return
        queue = queue.toMutableList().apply { add(to, removeAt(from)) }
        controller?.moveMediaItem(from, to)
    }

    fun removeQueue(i: Int) { if (i in queue.indices) controller?.removeMediaItem(i) }

    fun playSimilar(s: Song) = viewModelScope.launch {
        val t = taste ?: run { message = "Dhun is still getting to know your music. Try again in a moment."; return@launch }
        val list = withContext(Dispatchers.Default) { t.similar(categories[s.path]?.let { s.copy(genre = it) } ?: s) }.mapNotNull { byPath[it.path] }
        playInOrder(listOf(s) + list)
        message = if (list.isEmpty()) "Nothing similar found yet. Fill in the artist and genre to help." else "Playing songs like ${s.title}"
    }

    // ---------- editing details ----------

    /** Returns the paths that failed, with the reason. Once started it carries on to the last song, even if the edit screen is closed. */
    suspend fun saveTags(paths: List<String>, edit: TagEdit): Map<String, String> {
        var watched = true
        val work = viewModelScope.async {
            val failed = LinkedHashMap<String, String>()
            for (p in paths) write(p, edit)?.let { failed[p] = it }
            afterSaves(paths)
            fixes.removeAll { it.song.path in paths && it.song.path !in failed && it.state != FixState.Saving }
            if (!watched) message = if (failed.isEmpty()) "Saved ${count(paths.size, "song")}" else "${failed.size} of ${count(paths.size, "song")} couldn't be saved"
            failed
        }
        return try { work.await() } catch (e: CancellationException) { watched = false; throw e }
    }

    /** Changes one file. If it is the song being played, playback pauses only while that file is written. */
    private suspend fun write(path: String, edit: TagEdit): String? {
        if (edit == TagEdit()) return null
        val c = controller
        val busy = c != null && c.currentMediaItem?.mediaId == path && c.playbackState != Player.STATE_IDLE
        if (!busy) return Tags.save(getApplication(), path, edit)
        val pos = c!!.currentPosition
        val wasPlaying = c.playWhenReady
        c.stop()
        val problem = Tags.save(getApplication(), path, edit)
        if (c.currentMediaItem?.mediaId == path) {
            c.seekTo(pos)
            c.prepare()
            if (wasPlaying) c.play()
        }
        return problem
    }

    /** Shows the new details everywhere. Done once for a group of songs, since it re-reads the library. */
    private suspend fun afterSaves(paths: Collection<String>) {
        if (paths.isEmpty()) return
        refreshSongs()
        controller?.let { c ->
            for (i in 0 until c.mediaItemCount) {
                val m = c.getMediaItemAt(i)
                if (m.mediaId in paths) songAt(m.mediaId)?.let { c.replaceMediaItem(i, it.toMediaItem(uid(m))) }
            }
        }
        rebuildMixes()
        indexArt()
    }

    fun needsDetails(s: Song): Boolean = !s.hasArtist || s.path in noArt

    // ---------- fix missing details ----------

    val fixes = mutableStateListOf<FixEntry>()
    var fixBusy by mutableStateOf(false)
    private var fixJob: Job? = null

    /** While set, matches at least this good are saved as soon as they are found. */
    var fixAuto by mutableStateOf<Double?>(null)
    var fixSaved by mutableIntStateOf(0)
    private val fixLock = kotlinx.coroutines.sync.Mutex()

    fun openFix(only: List<Song>? = null) {
        if (fixAuto != null && fixJob?.isActive == true) { go(Screen.Fix); return }
        fixAuto = null
        val list = only ?: songs.filter { needsDetails(it) }.sortedByDescending { playCount[it.path] ?: 0 }
        fixes.clear()
        fixes += list.map { FixEntry(it, it.path in noArt) }
        go(Screen.Fix)
        startFix()
    }

    fun startFix() {
        fixJob?.cancel()
        fixJob = viewModelScope.launch {
            var failures = 0
            val unseen = ArrayList<String>()
            try {
                while (true) {
                    val e = fixes.firstOrNull { it.state == FixState.Waiting && it.urgent } ?: fixes.firstOrNull { it.state == FixState.Waiting } ?: break
                    // Look a little ahead of the person rather than searching for the whole library at once.
                    if (!e.urgent && fixAuto == null && fixes.count { it.state == FixState.Ready } >= 30) { delay(500); continue }
                    e.state = FixState.Looking
                    try {
                        val r = Online.find(e.song).filter { it.score >= 0.5 }
                        e.options = r
                        e.state = if (r.isEmpty()) FixState.NotFound else FixState.Ready
                        failures = 0
                    } catch (x: CancellationException) {
                        if (e.state == FixState.Looking) e.state = FixState.Waiting
                        throw x
                    } catch (x: Exception) {
                        e.state = FixState.Error
                        e.message = "Couldn't reach the music catalogue. Check your internet connection."
                        if (++failures >= 3) break
                    }
                    val auto = fixAuto
                    val m = e.match
                    if (auto != null && e.state == FixState.Ready && m != null && m.score >= auto && saveEntry(e)) {
                        fixSaved++
                        unseen += e.song.path
                        if (unseen.size >= 10) { afterSaves(unseen.toList()); unseen.clear() }
                    }
                }
                if (fixAuto != null) message = if (failures >= 3) "Stopped: no internet connection. Saved ${count(fixSaved, "song")} so far." else "Finished. Saved ${count(fixSaved, "song")}."
            } finally {
                fixAuto = null
                if (unseen.isNotEmpty()) viewModelScope.launch { afterSaves(unseen) }
            }
        }
    }

    fun resumeFix() { if (fixJob?.isActive != true && fixes.any { it.state == FixState.Waiting }) startFix() }
    fun lookNow(e: FixEntry) { e.urgent = true; e.message = ""; e.state = FixState.Waiting; resumeFix() }
    fun retryFix() { fixes.filter { it.state == FixState.Error }.forEach { it.state = FixState.Waiting }; startFix() }
    fun skipFix(list: Collection<FixEntry>) { fixes.removeAll(list.toSet()) }
    /** Leaving the screen stops the search, unless it was asked to save everything. */
    fun leaveFix() { if (fixAuto == null) fixJob?.cancel() }
    fun stopFixAuto() { fixAuto = null }

    /** Saves every match found so far that is good enough, and optionally keeps going through the rest. */
    fun saveAllFixes(least: Double, keepGoing: Boolean) {
        val now = fixes.filter { it.state == FixState.Ready && (it.match?.score ?: 0.0) >= least }
        if (keepGoing) { fixSaved = 0; fixAuto = least; resumeFix() }
        if (now.isNotEmpty()) acceptFixes(now, quiet = keepGoing)
    }

    fun acceptFixes(list: List<FixEntry>, quiet: Boolean = false) {
        if (fixBusy || list.isEmpty()) return
        fixBusy = true
        viewModelScope.launch {
            val done = ArrayList<String>()
            try {
                for (e in list) if (e.state == FixState.Ready && saveEntry(e)) { done += e.song.path; if (quiet) fixSaved++ }
            } finally {
                fixBusy = false
            }
            afterSaves(done)
            if (!quiet) message = if (done.size == list.size) (if (done.size == 1) "Saved" else "Saved details for ${done.size} songs") else "Saved ${done.size} of ${list.size}. The rest show what went wrong."
        }
    }

    private suspend fun saveEntry(e: FixEntry): Boolean = fixLock.withLock {
        val m = e.match ?: return@withLock false
        if (e.state != FixState.Ready) return@withLock false
        e.state = FixState.Saving
        e.message = ""
        try {
            val cover = if (e.needsArt && m.coverUrl.isNotBlank()) downloadCover(m.coverUrl) else null
            val problem = if (cover == null && e.needsArt && m.coverUrl.isNotBlank()) "The cover couldn't be downloaded. Try again."
            else write(e.song.path, mergeMatch(e.song, m).copy(cover = cover))
            if (problem == null) fixes.remove(e) else e.message = problem
            problem == null
        } finally {
            e.state = FixState.Ready
        }
    }

    suspend fun downloadCover(url: String): ByteArray? = try {
        val raw = Online.bytes(url)
        withContext(Dispatchers.Default) { Covers.prepare(raw) }
    } catch (e: java.io.IOException) {
        null
    }

    suspend fun readPicture(uri: android.net.Uri): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { Covers.prepare(it) } }.getOrNull()
    }

    suspend fun fileTags(path: String): Map<String, String> = withContext(Dispatchers.IO) { Tags.read(path) }

    // ---------- new music ----------

    private val findsFile = File(app.filesDir, "finds.json")
    var finds by mutableStateOf<List<Find>>(emptyList())
    var findsLoading by mutableStateOf(false)
    var findsError by mutableStateOf<String?>(null)
    var previewing by mutableStateOf<String?>(null)
    private var previewPlayer: ExoPlayer? = null
    private var previewJob: Job? = null

    fun loadFinds(force: Boolean = false) {
        if (findsLoading || songs.isEmpty()) return
        viewModelScope.launch {
            findsLoading = true
            findsError = null
            try {
                val fresh = System.currentTimeMillis() - prefs.getLong("finds_ts", 0) < 24 * 3_600_000L
                if (!force && fresh) {
                    if (finds.isEmpty()) finds = withContext(Dispatchers.IO) { if (findsFile.exists()) Online.fromJson(findsFile.readText()) else emptyList() }
                    if (finds.isNotEmpty()) return@launch
                }
                val s = songs; val p = plays
                val hidden = prefs.getStringSet("hidden", emptySet())!!.toSet()
                val r = withContext(Dispatchers.Default) {
                    val top = Taste(s, p, System.currentTimeMillis()).topArtists(6)
                    val owned = s.flatMap { x -> (x.artists + x.artist).map { norm(it) + "|" + norm(x.title) } }.toSet()
                    Online.discover(top, owned, s.map { norm(it.title) }.toSet(), hidden)
                }
                finds = r
                withContext(Dispatchers.IO) { findsFile.writeText(Online.toJson(r)) }
                prefs.edit().putLong("finds_ts", System.currentTimeMillis()).apply()
            } catch (e: java.io.IOException) {
                findsError = "Couldn't load new music. Check your internet connection and try again."
            } finally {
                findsLoading = false
            }
        }
    }

    fun hideFind(f: Find) {
        if (previewing == f.key) stopPreview()
        finds = finds - f
        prefs.edit().putStringSet("hidden", prefs.getStringSet("hidden", emptySet())!! + f.key).apply()
        viewModelScope.launch(Dispatchers.IO) { runCatching { findsFile.writeText(Online.toJson(finds)) } }
    }

    fun preview(f: Find) {
        if (previewing == f.key) return stopPreview()
        stopPreview()
        controller?.pause()
        previewing = f.key
        previewJob = viewModelScope.launch {
            val url = Online.previewUrl(f)
            if (url == null) {
                previewing = null
                message = "No preview for this song. Open it in YouTube Music instead."
                return@launch
            }
            val p = previewPlayer ?: ExoPlayer.Builder(getApplication<Application>()).build().also { x ->
                previewPlayer = x
                x.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(s: Int) { if (s == Player.STATE_ENDED) previewing = null }
                    override fun onPlayerError(error: PlaybackException) { previewing = null; message = "The preview couldn't play" }
                })
            }
            p.setMediaItem(MediaItem.fromUri(url))
            p.prepare()
            p.play()
        }
    }

    fun stopPreview() { previewJob?.cancel(); previewPlayer?.stop(); previewing = null }

    init { start(app) }

    override fun onCleared() {
        previewPlayer?.release()
        controller?.release()
    }
}
