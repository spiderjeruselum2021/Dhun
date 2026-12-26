package com.sharad.dhun

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.util.Calendar

@Composable
fun TopLine(title: String, vm: Vm, back: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = if (back) 6.dp else 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back) IconBtn(Ic.Back, "Back") { vm.back() }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

// ---------- home ----------

@Composable
fun HomeScreen(vm: Vm) {
    val c = MaterialTheme.colorScheme
    if (vm.loading) return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    val added = remember(vm.songs) { vm.songs.sortedByDescending { it.addedSec }.take(15) }
    val canQuiz = remember(vm.songs) { quizSongs(vm.songs).size >= 4 }
    val needs = remember(vm.songs, vm.noArt) { vm.songs.count { vm.needsDetails(it) } }
    Wide(PaddingValues(bottom = 24.dp)) {
        full { TopLine("Dhun", vm) { IconBtn(Ic.Palette, "Change the look") { vm.go(Screen.Look) }; IconBtn(Ic.Settings, "Settings") { vm.go(Screen.Settings) } } }
        if (vm.songs.isEmpty()) {
            full { Empty("No songs found", "Copy music to your device, or check which folders are switched on in Settings.", "Open Settings") { vm.go(Screen.Settings) } }
            return@Wide
        }
        vm.mixes.firstOrNull()?.let { m ->
            full {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(soft(20.dp)).background(c.primaryContainer)
                        .clickable { vm.go(Screen.Collection(Kind.Mix, m.key)) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 14.dp)) {
                        Text(m.title, style = MaterialTheme.typography.headlineMedium, color = c.onPrimaryContainer)
                        Text(m.reason, Modifier.padding(top = 6.dp, bottom = 14.dp), style = MaterialTheme.typography.bodyMedium, color = c.onPrimaryContainer)
                        Button({ vm.playInOrder(m.songs) }) { Icon(Ic.Play, null, Modifier.size(20.dp)); Text("  Play") }
                    }
                    Collage(m.songs, Modifier.size(132.dp), 12.dp)
                }
            }
        }
        if (vm.mixes.size > 1) {
            full { Heading("Picked for you") }
            full {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(vm.mixes.drop(1), key = { it.key }) { m ->
                        Column(Modifier.width(156.dp).clickable { vm.go(Screen.Collection(Kind.Mix, m.key)) }) {
                            Collage(m.songs, Modifier.fillMaxWidth(), 10.dp)
                            Text(m.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(m.reason, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (canQuiz) item {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(soft(12.dp)).background(c.tertiaryContainer).clickable { vm.quizOpen = true }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Ic.Game, null, tint = c.onTertiaryContainer)
                Column {
                    Text("Guess the song", style = MaterialTheme.typography.titleMedium, color = c.onTertiaryContainer)
                    Text("Hear a clip and pick the right title", style = MaterialTheme.typography.bodySmall, color = c.onTertiaryContainer)
                }
            }
        }
        if (needs > 0) item {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(soft(12.dp)).background(c.secondaryContainer).clickable { vm.openFix() }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Ic.Fix, null, tint = c.onSecondaryContainer)
                Column {
                    Text("Fix missing details", style = MaterialTheme.typography.titleMedium, color = c.onSecondaryContainer)
                    Text("${count(needs, "song has", "songs have")} no artist or cover", style = MaterialTheme.typography.bodySmall, color = c.onSecondaryContainer)
                }
            }
        }
        val unsorted = vm.songs.size - vm.categories.size
        if (unsorted > 0) item {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth().clip(soft(12.dp)).background(c.secondaryContainer).clickable { vm.go(Screen.Sort) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Ic.Category, null, tint = c.onSecondaryContainer)
                Column {
                    Text("Sort into categories", style = MaterialTheme.typography.titleMedium, color = c.onSecondaryContainer)
                    Text("${count(unsorted, "song isn't", "songs aren't")} sorted yet", style = MaterialTheme.typography.bodySmall, color = c.onSecondaryContainer)
                }
            }
        }
        full { Heading("Recently added") }
        itemsIndexed(added, key = { _, s -> s.path }) { i, s ->
            SongRow(s, vm.now?.path == s.path, trailing = { IconBtn(Ic.More, "Options for ${s.title}") { vm.menuFor = s } }, onLong = { vm.menuFor = s }) { vm.play(added, i) }
        }
    }
}

// ---------- library ----------

private val libTabs = listOf("Songs", "Categories", "Playlists", "Albums", "Artists", "Folders")

@Composable
fun LibraryScreen(vm: Vm) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    BackHandler(searching) { searching = false; query = "" }
    Column(Modifier.fillMaxSize()) {
        if (searching) Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ic.Back, "Close search") { searching = false; query = "" }
            OutlinedTextField(query, { query = it }, Modifier.weight(1f), placeholder = { Text("Song, artist, album or file name") }, singleLine = true,
                trailingIcon = { if (query.isNotEmpty()) IconBtn(Ic.Close, "Clear") { query = "" } })
        } else TopLine("Library", vm) {
            IconBtn(Ic.Search, "Search") { searching = true }
            IconBtn(Ic.Duplicate, "Find duplicates") { vm.go(Screen.Duplicates) }
            IconBtn(Ic.Refresh, "Look for new songs") { vm.reload(); vm.message = "Looking for new songs" }
        }
        if (searching) {
            val q = norm(query)
            // Prepared once, so that typing stays quick in a large library
            val names = remember(vm.songs) { vm.songs.map { norm("${it.title} ${it.artist} ${it.album} ${it.fileName}") } }
            val hits = remember(q, vm.songs) { if (q.isEmpty()) emptyList() else vm.songs.filterIndexed { i, _ -> q in names[i] } }
            if (q.isNotEmpty() && hits.isEmpty()) Empty("No matches", "Nothing in your library matches \"$query\".") else SongList(vm, hits)
            return@Column
        }
        ScrollableTabRow(tab, edgePadding = 12.dp, containerColor = Color.Transparent, divider = {}) {
            libTabs.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        when (tab) {
            0 -> Column {
                val list = remember(vm.songs, vm.sort, vm.playCount) { vm.sorted(vm.songs) }
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(count(list.size, "song"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SortMenu(vm)
                    IconBtn(Ic.Shuffle, "Shuffle all") { vm.play(list, shuffled = true) }
                }
                SongList(vm, list)
            }
            1 -> CategoryTab(vm)
            2 -> PlaylistTab(vm)
            3 -> {
                val albums = remember(vm.songs) { vm.songs.filter { it.album.isNotBlank() }.groupBy { vm.albumKey(it) }.toList().sortedBy { it.second[0].album.lowercase() } }
                LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(albums.size, key = { albums[it].first }) { i ->
                        val (key, songs) = albums[i]
                        Column(Modifier.clickable { vm.go(Screen.Collection(Kind.Album, key)) }) {
                            Cover(songs[0], Modifier.fillMaxWidth(), 10.dp)
                            Text(songs[0].album, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(songs[0].albumArtist.ifBlank { songs[0].artist }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            4 -> {
                val artists = remember(vm.songs) {
                    vm.songs.flatMap { s -> s.artists.ifEmpty { listOf(UNKNOWN) }.map { it to s } }.groupBy({ it.first.lowercase() }, { it }).values
                        .map { g -> g[0].first to g.map { it.second } }.sortedWith(compareBy({ it.first == UNKNOWN }, { it.first.lowercase() }))
                }
                GroupList(artists) { vm.go(Screen.Collection(Kind.Artist, it)) }
            }
            else -> {
                val f = remember(vm.songs) { vm.songs.groupBy { it.folder }.toList().sortedBy { it.first.substringAfterLast('/').lowercase() } }
                GroupList(f, label = { it.substringAfterLast('/') }, sub = { it.removePrefix("/storage/emulated/0/") }) { vm.go(Screen.Collection(Kind.Folder, it)) }
            }
        }
    }
}

@Composable
private fun SortMenu(vm: Vm) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton({ open = true }) { Icon(Ic.Sort, "Sort by", Modifier.size(20.dp)); Text("  " + vm.sort.label) }
        DropdownMenu(open, { open = false }) {
            SortBy.entries.forEach { s -> DropdownMenuItem({ Text(s.label) }, { vm.setSortBy(s); open = false }, trailingIcon = { if (vm.sort == s) Icon(Ic.Check, "Selected") }) }
        }
    }
}

@Composable
fun GroupList(groups: List<Pair<String, List<Song>>>, label: (String) -> String = { it }, sub: (String) -> String? = { null }, header: @Composable () -> Unit = {}, open: (String) -> Unit) {
    Wide(PaddingValues(vertical = 8.dp)) {
        full { header() }
        items(groups, key = { it.first }) { (name, songs) ->
            Row(Modifier.fillMaxWidth().clickable { open(name) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Collage(songs, Modifier.size(54.dp), 8.dp)
                Column(Modifier.weight(1f)) {
                    Text(label(name), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    sub(name)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                Text(count(songs.size, "song"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A list of songs. Long-press selects several at once. */
@Composable
fun SongList(vm: Vm, songs: List<Song>, note: (Song) -> String? = { null }, header: @Composable () -> Unit = {}) {
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(picked.isNotEmpty()) { picked = emptySet() }
    val chosen = { songs.filter { it.path in picked } }
    Column(Modifier.fillMaxSize()) {
        if (picked.isNotEmpty()) CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 42.dp) { Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ic.Close, "Clear selection") { picked = emptySet() }
            Text("${picked.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconBtn(Ic.SelectAll, "Select all", Modifier.size(42.dp)) { picked = songs.map { it.path }.toSet() }
            IconBtn(Ic.Queue, "Play next", Modifier.size(42.dp)) { vm.playNext(chosen()); picked = emptySet() }
            IconBtn(Ic.PlaylistAdd, "Add to playlist", Modifier.size(42.dp)) { vm.addTo = chosen(); picked = emptySet() }
            IconBtn(Ic.Category, "Set category", Modifier.size(42.dp)) { vm.categorise = chosen(); picked = emptySet() }
            IconBtn(Ic.Edit, "Edit details", Modifier.size(42.dp)) { vm.go(Screen.Edit(chosen().map { it.path })) }
            IconBtn(Ic.FindOnline, "Find details online", Modifier.size(42.dp)) { vm.openFix(chosen()) }
            IconBtn(Ic.Delete, "Delete from device", Modifier.size(42.dp)) { vm.delete(chosen()); picked = emptySet() }
        } }
        Wide(PaddingValues(bottom = 16.dp)) {
            full { header() }
            itemsIndexed(songs, key = { _, s -> s.path }) { i, s ->
                val toggle = { picked = if (s.path in picked) picked - s.path else picked + s.path }
                SongRow(
                    s, vm.now?.path == s.path, selected = if (picked.isEmpty()) null else s.path in picked, note = note(s),
                    trailing = { IconBtn(Ic.More, "Options for ${s.title}") { vm.menuFor = s } }, onLong = toggle,
                ) { if (picked.isEmpty()) vm.play(songs, i) else toggle() }
            }
        }
    }
}

@Composable
private fun PlaylistTab(vm: Vm) {
    var naming by remember { mutableStateOf(false) }
    if (naming) NameDialog("New playlist", action = "Create playlist", onDone = { vm.createPlaylist(it) }) { naming = false }
    Wide(PaddingValues(vertical = 8.dp)) {
        full { SheetItem(Ic.Add, "New playlist") { naming = true } }
        full { SheetItem(Ic.Heart, "Favourites (${vm.favs.count { it in vm.byPath }})") { vm.go(Screen.Collection(Kind.Favourites, "")) } }
        items(vm.playlists, key = { it.id }) { p ->
            val songs = p.paths.mapNotNull { vm.byPath[it] }
            Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Collection(Kind.Playlist, "${p.id}")) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Collage(songs, Modifier.size(54.dp), 8.dp)
                Column { Text(p.name, style = MaterialTheme.typography.titleMedium); Text(count(songs.size, "song"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

// ---------- one album, artist, playlist, folder or mix ----------

@Composable
fun CollectionScreen(vm: Vm, s: Screen.Collection) {
    val list = remember(s, vm.songs, vm.playlists, vm.favs, vm.mixes) { vm.songsOf(s) }
    val playlist = if (s.kind == Kind.Playlist) vm.playlists.firstOrNull { "${it.id}" == s.key } else null
    var arranging by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    BackHandler(arranging) { arranging = false }
    if (renaming && playlist != null) NameDialog("Rename playlist", playlist.name, "Rename", { vm.renamePlaylist(playlist, it) }) { renaming = false }
    if (renaming && s.kind == Kind.Category) NameDialog("Rename category", s.key, "Rename", { vm.renameCategory(s.key, it.trim()) }) { renaming = false }
    if (deleting && playlist != null) AlertDialog({ deleting = false }, title = { Text("Delete ${playlist.name}?") }, text = { Text("Only the playlist is deleted. Your songs stay on the device.") },
        confirmButton = { TextButton({ deleting = false; vm.back(); vm.deletePlaylist(playlist) }) { Text("Delete playlist") } }, dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } })

    Column(Modifier.fillMaxSize()) {
        TopLine(if (arranging) "Arrange" else "", vm, true) {
            if (playlist != null) {
                if (arranging) TextButton({ arranging = false }) { Text("Done") }
                else {
                    if (list.size > 1) TextButton({ arranging = true }) { Text("Arrange") }
                    IconBtn(Ic.Edit, "Rename playlist") { renaming = true }
                    IconBtn(Ic.Delete, "Delete playlist") { deleting = true }
                }
            } else if (s.kind == Kind.Category) IconBtn(Ic.Edit, "Rename category") { renaming = true }
            else if (s.kind == Kind.Mix && list.isNotEmpty()) TextButton({ vm.createPlaylist(vm.titleOf(s), list.map { it.path }) }) { Text("Save as playlist") }
        }
        if (arranging && playlist != null) return@Column Arrange(vm, playlist, list)
        SongList(vm, list, note = { if (s.kind == Kind.Artist && it.album.isNotBlank()) it.album else null }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (s.kind == Kind.Album) Cover(list.firstOrNull(), Modifier.size(124.dp), 12.dp) else Collage(list, Modifier.size(124.dp), 12.dp)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(vm.titleOf(s), style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        val sub = when (s.kind) {
                            Kind.Album -> list.firstOrNull()?.let { it.albumArtist.ifBlank { it.artist } }.orEmpty()
                            Kind.Mix -> vm.mixes.firstOrNull { it.key == s.key }?.reason.orEmpty()
                            else -> ""
                        }
                        if (sub.isNotEmpty()) Text(sub, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${count(list.size, "song")}, ${span((list.sumOf { it.durationMs } / 60_000).toInt())}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (list.isEmpty()) Empty("Nothing here yet", if (s.kind == Kind.Favourites) "Tap the heart on a song to keep it here." else "Long-press songs in your library, then choose Add to playlist.")
                else Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ vm.playInOrder(list) }, Modifier.weight(1f)) { Icon(Ic.Play, null, Modifier.size(20.dp)); Text("  Play") }
                    FilledTonalButton({ vm.play(list, shuffled = true) }, Modifier.weight(1f)) { Icon(Ic.Shuffle, null, Modifier.size(20.dp)); Text("  Shuffle") }
                }
            }
        }
    }
}

@Composable
private fun Arrange(vm: Vm, p: Playlist, start: List<Song>) {
    var order by remember { mutableStateOf(start) }
    val state = rememberLazyListState()
    val drag = rememberReorderableLazyListState(state) { from, to -> order = order.toMutableList().apply { add(to.index, removeAt(from.index)) } }
    // Songs that are temporarily unavailable are kept at the end rather than dropped.
    fun save() = vm.savePlaylist(p, order.map { it.path } + p.paths.filter { it !in vm.byPath })
    LazyColumn(Modifier.fillMaxSize(), state = state) {
        items(order, key = { it.path }) { s ->
            ReorderableItem(drag, key = s.path) { lifted ->
                Row(Modifier.background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)) {
                    SongRow(s, false, trailing = {
                        Row {
                            IconBtn(Ic.Close, "Remove ${s.title}", size = 20.dp) { order = order - s; save() }
                            IconBtn(Ic.Drag, "Move ${s.title}", Modifier.draggableHandle(onDragStopped = { save() })) {}
                        }
                    }) {}
                }
            }
        }
    }
}

// ---------- discover ----------

@Composable
fun DiscoverScreen(vm: Vm) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    LaunchedEffect(vm.songs.isEmpty()) { vm.loadFinds() }
    DisposableEffect(Unit) { onDispose { vm.stopPreview() } }
    Wide(PaddingValues(bottom = 24.dp)) {
        full { TopLine("Discover", vm) { IconBtn(Ic.Refresh, "Find different songs", enabled = !vm.findsLoading) { vm.loadFinds(true) } } }
        full {
            Text("Songs you don't have yet, chosen from the artists you play most. Tap a song for a 30-second preview.",
                Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
        if (vm.findsLoading) full { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) }
        vm.findsError?.let { e -> full { Empty("No connection", e, "Try again") { vm.loadFinds(true) } } }
        if (!vm.findsLoading && vm.findsError == null && vm.finds.isEmpty()) full {
            Empty("Nothing to suggest yet", "Suggestions need artist names. Fix missing details, then try again.", "Fix missing details") { vm.openFix() }
        }
        items(vm.finds, key = { it.key }) { f ->
            Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Preview") { vm.preview(f) }.padding(start = 20.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    UrlCover(f.cover, f.album, Modifier.size(64.dp), 8.dp)
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                        Icon(if (vm.previewing == f.key) Ic.Pause else Ic.Play, if (vm.previewing == f.key) "Stop preview" else "Preview", Modifier.size(20.dp), tint = Color.White)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(f.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (vm.previewing == f.key) c.tertiary else c.onSurface)
                    Text(f.artist, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.because, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconBtn(Ic.Open, "Open in YouTube Music", tint = c.onSurfaceVariant) {
                    val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=" + Uri.encode("${f.artist} ${f.title}")))
                    runCatching { ctx.startActivity(i) }.onFailure { vm.message = "No app can open this link" }
                }
                IconBtn(Ic.NotForMe, "Not for me", tint = c.onSurfaceVariant) { vm.hideFind(f) }
            }
        }
    }
}

// ---------- stats ----------

@Composable
fun StatsScreen(vm: Vm) {
    val c = MaterialTheme.colorScheme
    var range by rememberSaveable { mutableIntStateOf(1) }
    var back by rememberSaveable { mutableIntStateOf(0) } // months before this one
    val now = remember(vm.plays) { System.currentTimeMillis() }
    val month = remember(back, now) { Calendar.getInstance().apply { timeInMillis = now; set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); add(Calendar.MONTH, -back) } }
    val (from, to) = when (range) {
        0 -> now - 7 * 86_400_000L to now + 1
        1 -> month.timeInMillis to (month.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis
        else -> 0L to now + 1
    }
    val r = remember(vm.plays, vm.byPath, vm.categories, from, to) { report(vm.plays, vm.byPath.mapValues { (p, s) -> s.copy(genre = vm.categories[p].orEmpty()) }, from, to) }
    Wide(PaddingValues(bottom = 28.dp)) {
        full { TopLine("Stats", vm) }
        full {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                listOf("7 days", "Month", "All time").forEachIndexed { i, t -> SegmentedButton(range == i, { range = i }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(t) } }
            }
        }
        if (range == 1) full {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ back++ }) { Text("Earlier") }
                Text("%tB %<tY".format(month), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                TextButton({ back-- }, enabled = back > 0) { Text("Later") }
            }
        }
        if (r.plays == 0 && r.minutes == 0) {
            full { Empty("Nothing played in this period", "Play some songs and your listening will show up here.") }
            return@Wide
        }
        full {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                val star = r.artists.firstOrNull()
                Text(if (star != null) "${span(r.minutes)} of music, most of all ${star.name}" else "${span(r.minutes)} of music", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "You finished ${count(r.plays, "play")} of ${count(r.differentSongs, "different song")}" +
                        (if (r.firstTimes > 0) ", ${r.firstTimes} for the first time" else "") + ". You skipped ${count(r.skips, "time")}" +
                        (if (r.bestDayStreak > 1) " and listened ${r.bestDayStreak} days in a row." else "."),
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant,
                )
            }
        }
        full { Column { Heading("When you listen"); HourChart(r.minutesByHour) } }
        if (r.songs.isNotEmpty()) {
            val list = r.songs.take(10)
            full {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("Top songs", Modifier.weight(1f))
                    val s = r.songs.mapNotNull { vm.byPath[it.path] }.take(50)
                    TextButton({ vm.playInOrder(s) }, Modifier.padding(end = 12.dp, top = 12.dp), enabled = s.isNotEmpty()) { Text("Play these") }
                }
            }
            items(list) { x ->
                val s = x.path?.let { vm.songAt(it) }
                if (s != null) SongRow(s, vm.now?.path == s.path, note = "${s.artist}, ${count(x.plays, "play")}", trailing = { IconBtn(Ic.More, "Options for ${s.title}") { vm.menuFor = s } }) { vm.play(listOf(s)) }
                else Text("${x.name}, ${count(x.plays, "play")} (no longer on this device)", Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
        if (r.artists.isNotEmpty()) item { Column { Heading("Top artists"); Bars(r.artists.take(8)) } }
        if (r.genres.isNotEmpty()) item { Column { Heading("Top categories"); Bars(r.genres.take(6)) } }
    }
}

/** Horizontal bars, one hue, each labelled with its own value. */
@Composable
private fun Bars(list: List<Ranked>) {
    val c = MaterialTheme.colorScheme
    val max = list.maxOf { it.plays }.coerceAtLeast(1)
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        list.forEach { x ->
            Column {
                Row { Text(x.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(count(x.plays, "play"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                Box(Modifier.padding(top = 4.dp).fillMaxWidth((x.plays.toFloat() / max).coerceAtLeast(0.02f)).height(8.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(c.primary))
            }
        }
    }
}

@Composable
private fun HourChart(hours: List<Int>) {
    val c = MaterialTheme.colorScheme
    val max = hours.max().coerceAtLeast(1)
    var sel by remember(hours) { mutableIntStateOf(hours.indexOf(hours.max())) }
    fun hour(h: Int) = when { h % 24 == 0 -> "12 am"; h % 24 < 12 -> "${h % 24} am"; h % 24 == 12 -> "12 pm"; else -> "${h % 24 - 12} pm" }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text("${hour(sel)} to ${hour(sel + 1)}: ${span(hours[sel])}", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            hours.forEachIndexed { h, m ->
                Box(Modifier.weight(1f).fillMaxHeight().clickable { sel = h }.semantics { contentDescription = "${hour(h)}: $m minutes" }, contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(if (m == 0) 0.012f else (m.toFloat() / max).coerceAtLeast(0.03f)).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (m == 0) c.outlineVariant else if (h == sel) c.primary else c.primary.copy(alpha = 0.55f)))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            listOf(0, 6, 12, 18).forEach { Text(hour(it), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant) }
        }
    }
}

// ---------- settings ----------

@Composable
fun SettingsScreen(vm: Vm) {
    val c = MaterialTheme.colorScheme
    var clearing by remember { mutableStateOf(false) }
    if (clearing) AlertDialog({ clearing = false }, title = { Text("Clear listening history?") }, text = { Text("Stats and suggestions will start again from nothing. This can't be undone.") },
        confirmButton = { TextButton({ clearing = false; vm.clearHistory() }) { Text("Clear history") } }, dismissButton = { TextButton({ clearing = false }) { Text("Cancel") } })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item { TopLine("Settings", vm, true) }
        item {
            Heading("Look")
            SheetItem(Ic.Palette, "Colours, fonts, shapes and backgrounds") { vm.go(Screen.Look) }
        }
        item {
            Heading("Hide short clips")
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Show all", 30 to "Under 30 s", 60 to "Under 1 min", 120 to "Under 2 min").forEach { (k, t) -> FilterChip(vm.minSeconds == k, { vm.setMin(k) }, { Text(t) }) }
            }
        }
        item {
            var ask by remember { mutableStateOf(false) }
            val ctx = LocalContext.current
            if (ask) FloatPermission { ask = false }
            val flip = { if (Shared.floating) Shared.changeFloating(false) else { Shared.changeFloating(true); if (!Floating.allowed(ctx)) ask = true } }
            Heading("Floating player")
            Row(Modifier.fillMaxWidth().clickable { flip() }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Show a small player over other apps when you leave Dhun while music is playing", Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Switch(Shared.floating, { flip() })
            }
            Row(Modifier.fillMaxWidth().clickable { Shared.changeSurprise(!Shared.shapeSurprise) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("A new random shape or skin every time it opens", Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Switch(Shared.shapeSurprise, { Shared.changeSurprise(it) })
            }
            Text("Or always use a skin", Modifier.padding(start = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            SkinChooser(Modifier.padding(horizontal = 16.dp))
            Text("Or a shape filled with your visual", Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
            ShapeChooser(Modifier.padding(horizontal = 16.dp))
        }
        item {
            Heading("Clean up")
            SheetItem(Ic.Duplicate, "Find duplicates") { vm.go(Screen.Duplicates) }
            SheetItem(Ic.Restore, "Recently deleted") { vm.go(Screen.Bin) }
        }
        item {
            Heading("Changing song files")
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(if (vm.canEdit) "Allowed. Dhun can save details and covers into your songs." else "Not allowed yet. Dhun can play your songs but can't save details into them.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                if (!vm.canEdit) EditAccessButton()
            }
        }
        item {
            Heading("Music folders")
            Text("Ringtones, recordings and WhatsApp audio start switched off.", Modifier.padding(horizontal = 20.dp).padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
        items(vm.folders, key = { it.first }) { (f, n) ->
            val on = vm.folderOn(f)
            Row(Modifier.fillMaxWidth().clickable { vm.setFolder(f, !on) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.substringAfterLast('/'), style = MaterialTheme.typography.titleMedium)
                    Text("${f.removePrefix("/storage/emulated/0/")}, ${count(n, "file")}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                key(vm.songs) { Switch(on, { vm.setFolder(f, it) }) }
            }
        }
        item {
            Heading("Privacy")
            Text("Your listening history stays on this device. When Dhun looks up details or new music, it sends only song and artist names to Apple Music and Deezer.", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            TextButton({ clearing = true }, Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) { Text("Clear listening history") }
        }
        item {
            Heading("About")
            val ctx = LocalContext.current
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("By Claude ft. Sharad", style = MaterialTheme.typography.titleLarge)
                Text("Dhun $version", Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EditAccessButton() {
    val ctx = LocalContext.current
    Button({
        val i = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName))
        runCatching { ctx.startActivity(i) }.onFailure { ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
    }, Modifier.padding(top = 10.dp)) { Text("Allow all files access") }
}
