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
import androidx.compose.foundation.lazy.itemsIndexed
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
private fun NeedAccess() {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).clip(soft(12.dp)).background(c.secondaryContainer).padding(16.dp)) {
        Text("Dhun needs permission to change song files", style = MaterialTheme.typography.titleMedium, color = c.onSecondaryContainer)
        Text("Turn on \"Allow access to manage all files\" for Dhun, then come back here.", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSecondaryContainer)
        EditAccessButton()
    }
}

private val fields = listOf("Title" to "TITLE", "Artist" to "ARTIST", "Album" to "ALBUM", "Album artist" to "ALBUMARTIST", "Genre" to "GENRE", "Year" to "DATE", "Track number" to "TRACKNUMBER")

@Composable
fun EditScreen(vm: Vm, paths: List<String>) {
    val scope = rememberCoroutineScope()
    val songs = remember(paths) { paths.mapNotNull { vm.songAt(it) } }
    val one = songs.singleOrNull()
    if (songs.isEmpty()) return Empty("This song is no longer here", "It may have been moved or deleted.", "Go back") { vm.back() }

    val old = remember { mutableStateMapOf<String, String>() }
    val new = remember { mutableStateMapOf<String, String>() }
    var loaded by remember { mutableStateOf(false) }
    var cover by remember { mutableStateOf<ByteArray?>(null) }
    var removeCover by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var finding by remember { mutableStateOf(false) }

    LaunchedEffect(paths) {
        if (one != null) {
            val t = vm.fileTags(one.path)
            fields.forEach { (_, k) -> t[k]?.let { old[k] = if (k == "DATE") it.take(4) else it } }
            if (old["TITLE"].isNullOrBlank()) old["TITLE"] = one.title
        } else {
            fun same(k: String, f: (Song) -> String) { songs.map(f).distinct().singleOrNull()?.let { old[k] = it } }
            same("ARTIST") { if (it.hasArtist) it.artist else "" }
            same("ALBUM") { if (it.hasAlbum) it.album else "" }
            same("ALBUMARTIST") { it.albumArtist }
            same("GENRE") { it.genre }
            same("DATE") { if (it.year > 0) "${it.year}" else "" }
        }
        new.putAll(old)
        loaded = true
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.readPicture(uri)?.let { cover = it; removeCover = false } ?: run { error = "That picture couldn't be opened. Try another one." } }
    }
    fun change(k: String): String? = new[k]?.trim()?.takeIf { it != old[k].orEmpty().trim() }
    val changed = cover != null || removeCover || fields.any { change(it.second) != null }

    fun save() {
        val e = TagEdit(change("TITLE"), change("ARTIST"), change("ALBUM"), change("ALBUMARTIST"), change("GENRE"), change("DATE"), change("TRACKNUMBER"), cover, removeCover && cover == null)
        busy = if (songs.size == 1) "Saving" else "Saving ${songs.size} songs"
        error = null
        scope.launch {
            val failed = vm.saveTags(songs.map { it.path }, e)
            busy = null
            if (failed.isEmpty()) { vm.message = if (songs.size == 1) "Saved" else "Saved ${songs.size} songs"; vm.back() }
            else error = if (songs.size == 1) failed.values.first() else "${failed.size} of ${songs.size} songs couldn't be saved. ${failed.values.first()}"
        }
    }

    if (finding && one != null) FindSheet(vm, one, { finding = false }) { m, withCover ->
        finding = false
        fun fill(k: String, v: String) { if (v.isNotBlank()) new[k] = v }
        fill("TITLE", m.title); fill("ARTIST", m.artist); fill("ALBUM", m.album); fill("GENRE", m.genre); fill("DATE", m.year); fill("TRACKNUMBER", m.track)
        if (withCover) scope.launch {
            busy = "Getting the cover"
            vm.downloadCover(m.coverUrl)?.let { cover = it; removeCover = false } ?: run { error = "The cover couldn't be downloaded. Try again." }
            busy = null
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopLine(if (one != null) "Edit details" else "Edit ${songs.size} songs", vm, true) {
            Button({ save() }, enabled = loaded && changed && busy == null && vm.canEdit) { Text("Save") }
        }
        if (busy != null) { Text(busy!!, Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall); LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            if (!vm.canEdit) item { NeedAccess() }
            error?.let { e -> item { Text(e, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) } }
            item {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(132.dp).clip(soft(12.dp))) {
                        val pic = cover
                        when {
                            pic != null -> coil.compose.AsyncImage(java.nio.ByteBuffer.wrap(pic), "New cover", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            removeCover -> Sleeve(songs[0].title, Modifier.fillMaxSize())
                            else -> Collage(songs, Modifier.fillMaxSize(), 12.dp)
                        }
                    }
                    Column {
                        TextButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Icon(Ic.Image, null, Modifier.size(20.dp)); Text("  Choose picture") }
                        if (one != null) TextButton({ finding = true }) { Icon(Ic.FindOnline, null, Modifier.size(20.dp)); Text("  Find online") }
                        TextButton({ cover = null; removeCover = true }) { Icon(Ic.Delete, null, Modifier.size(20.dp)); Text("  Remove cover") }
                    }
                }
            }
            if (one == null) item { Text("Only the fields you change are saved, and they apply to every selected song.", Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(fields.filter { one != null || it.second !in listOf("TITLE", "TRACKNUMBER") }) { (label, k) ->
                OutlinedTextField(
                    new[k].orEmpty(), { new[k] = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp), label = { Text(label) }, singleLine = true, enabled = loaded,
                    placeholder = if (one == null && k !in old) ({ Text("Different in each song") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = if (k == "DATE") KeyboardType.Number else KeyboardType.Text, imeAction = ImeAction.Next),
                )
            }
            if (one != null) item { Text(one.fileName, Modifier.padding(20.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun FindSheet(vm: Vm, song: Song, close: () -> Unit, use: (Match, Boolean) -> Unit) {
    var q by remember { mutableStateOf(searchText(song)) }
    var run by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<Match>?>(null) }
    var error by remember { mutableStateOf(false) }
    var withCover by remember { mutableStateOf(true) }
    LaunchedEffect(run) {
        results = null; error = false
        try { results = Online.find(song, q) } catch (e: java.io.IOException) { error = true }
    }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(min = 420.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Search for") }, singleLine = true,
                        trailingIcon = { IconBtn(Ic.Search, "Search") { run++ } }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { run++ }))
                    Row(Modifier.clickable { withCover = !withCover }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(withCover, { withCover = it }); Text("Use the cover too") }
                }
            }
            val r = results
            when {
                error -> item { Empty("No connection", "Check your internet connection and try again.", "Try again") { run++ } }
                r == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp)) }
                r.isEmpty() -> item { Empty("No matches", "Try only the song name, or the song name and the film or artist.") }
                else -> items(r) { m -> MatchRow(m, song) { use(m, withCover) } }
            }
        }
    }
}

@Composable
private fun MatchRow(m: Match, song: Song, picked: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(if (picked) c.secondaryContainer else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        UrlCover(m.coverUrl, m.album, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) {
            Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.artist, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(m.album, m.year).filter { it.isNotBlank() }.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(if (m.strong) "Strong match" else if (m.score >= 0.55) "Possible" else "Unsure", style = MaterialTheme.typography.labelMedium, color = if (m.strong) c.primary else c.onSurfaceVariant)
            Text("${time(m.durationMs)} vs ${time(song.durationMs)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

// ---------- review found details one by one, or save them together ----------

@Composable
private fun SaveAllDialog(vm: Vm, waiting: Int, close: () -> Unit) {
    var level by remember { mutableIntStateOf(0) }
    var going by remember { mutableStateOf(waiting > 0) }
    val least = listOf(0.80, 0.55, 0.0)
    fun ready(i: Int) = vm.fixes.count { it.state == FixState.Ready && (it.match?.score ?: 0.0) >= least[i] }
    AlertDialog(close, title = { Text("Save all") }, text = {
        Column {
            listOf("Strong matches" to "Safest choice", "Strong and possible" to "A few may be wrong", "Everything found" to "Includes unsure matches, so more may be wrong").forEachIndexed { i, (name, note) ->
                Row(Modifier.fillMaxWidth().clickable { level = i }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(level == i, { level = i })
                    Column {
                        Text("$name (${ready(i)} ready)", style = MaterialTheme.typography.titleSmall)
                        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (waiting > 0) Row(Modifier.fillMaxWidth().clickable { going = !going }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(going, { going = it })
                Text("Also look up the other ${count(waiting, "song")} and save them the same way", style = MaterialTheme.typography.bodyMedium)
            }
            Text("This changes your song files and can't be undone.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }, confirmButton = {
        TextButton({ vm.saveAllFixes(least[level], going && waiting > 0); close() }, enabled = ready(level) > 0 || (going && waiting > 0)) { Text("Save all") }
    }, dismissButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
fun FixScreen(vm: Vm) {
    val c = MaterialTheme.colorScheme
    DisposableEffect(Unit) { onDispose { vm.leaveFix() } }
    LaunchedEffect(Unit) { vm.resumeFix() }
    var query by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var asking by remember { mutableStateOf(false) }
    BackHandler(vm.fixes.any { it.song.path in picked }) { picked = emptySet() }

    val words = norm(query).split(' ').filter { it.isNotEmpty() }
    val list = vm.fixes.filter { e -> words.isEmpty() || norm("${e.song.title} ${e.song.artist} ${e.song.album} ${e.song.fileName}").let { t -> words.all { it in t } } }
        .sortedBy { it.state == FixState.Waiting }
    val waiting = vm.fixes.count { it.state == FixState.Waiting }
    val chosen = vm.fixes.filter { it.song.path in picked }
    val auto = vm.fixAuto != null
    if (asking) SaveAllDialog(vm, waiting) { asking = false }

    Column(Modifier.fillMaxSize()) {
        TopLine("Fix missing details", vm, true)
        if (!vm.canEdit) NeedAccess()
        if (vm.fixes.isEmpty()) return@Column Empty("All done", "There are no more songs to check here.", "Back to music") { vm.back() }
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), placeholder = { Text("Search these songs") }, singleLine = true,
            leadingIcon = { Icon(Ic.Search, null) }, trailingIcon = { if (query.isNotEmpty()) IconBtn(Ic.Close, "Clear search") { query = "" } },
        )
        if (auto) Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Saving as matches are found. ${vm.fixSaved} saved, $waiting to look up.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton({ vm.stopFixAuto() }) { Text("Stop") }
            }
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (waiting > 0) "${count(vm.fixes.size, "song")}, $waiting still to look up" else if (vm.fixes.any { it.state == FixState.Looking }) "${count(vm.fixes.size, "song")}, looking up the last one" else "${count(vm.fixes.size, "song")}, all looked up", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Button({ asking = true }, enabled = vm.canEdit && !vm.fixBusy) { Text("Save all") }
        }
        val every = list.isNotEmpty() && list.all { it.song.path in picked }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).background(if (chosen.isEmpty()) Color.Transparent else c.secondaryContainer).padding(start = 8.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(every, { on -> picked = if (on) picked + list.map { it.song.path } else picked - list.map { it.song.path }.toSet() }, Modifier.semantics { contentDescription = "Select all" })
            Text(if (chosen.isEmpty()) "Select all" else "${chosen.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (chosen.isNotEmpty()) CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 42.dp) {
                val s = Modifier.size(42.dp)
                val songs = chosen.map { it.song }
                val ready = chosen.filter { it.state == FixState.Ready }
                IconBtn(Ic.Check, "Save selected", s, enabled = ready.isNotEmpty() && vm.canEdit && !vm.fixBusy) { vm.acceptFixes(ready); picked = emptySet() }
                IconBtn(Ic.PlaylistAdd, "Add selected to playlist", s) { vm.addTo = songs; picked = emptySet() }
                IconBtn(Ic.Edit, "Edit selected", s) { vm.go(Screen.Edit(songs.map { it.path })) }
                IconBtn(Ic.Delete, "Delete selected from device", s) { vm.delete(songs) }
                IconBtn(Ic.Close, "Skip selected", s) { vm.skipFix(chosen); picked = emptySet() }
            }
        }
        if (list.isEmpty()) return@Column Empty("No matches", "None of the songs with missing details match \"$query\".")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
            if (vm.fixes.any { it.state == FixState.Error }) item { Empty("No connection", "Check your internet connection, then try again.", "Try again") { vm.retryFix() } }
            items(list, key = { it.song.path }) { e -> FixRow(vm, e, e.song.path in picked) { on -> picked = if (on) picked + e.song.path else picked - e.song.path } }
        }
    }
}

@Composable
private fun FixRow(vm: Vm, e: FixEntry, ticked: Boolean, tick: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    var others by remember { mutableStateOf(false) }
    val current = vm.now?.path == e.song.path
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(ticked, tick, Modifier.semantics { contentDescription = "Select ${e.song.fileName}" })
            Text(e.song.fileName, Modifier.weight(1f).clickable { tick(!ticked) }.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = if (current) c.tertiary else c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            IconBtn(if (current && vm.playing) Ic.Pause else Ic.Play, if (current && vm.playing) "Pause" else "Listen to ${e.song.fileName}") { if (current) vm.toggle() else vm.play(listOf(vm.songAt(e.song.path) ?: e.song)) }
        }
        when (e.state) {
            FixState.Looking, FixState.Saving -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp))
            FixState.Waiting -> TextButton({ vm.lookNow(e) }, Modifier.padding(start = 44.dp)) { Text(if (e.urgent) "Looking up next" else "Look up now") }
            FixState.NotFound -> Row(Modifier.padding(start = 44.dp)) {
                TextButton({ vm.go(Screen.Edit(listOf(e.song.path))) }) { Text("No match. Edit it yourself") }
                TextButton({ vm.skipFix(listOf(e)) }) { Text("Skip") }
            }
            FixState.Ready -> {
                val m = e.match ?: return@Column
                MatchRow(m, e.song) { others = !others }
                val edit = mergeMatch(e.song, m)
                val will = buildList {
                    if (edit.title != null && edit.title != e.song.title) add("title"); if (edit.artist != null) add("artist"); if (edit.album != null) add("album")
                    if (edit.genre != null) add("genre"); if (edit.year != null) add("year"); if (e.needsArt && m.coverUrl.isNotBlank()) add("cover")
                }
                Text(if (will.isEmpty()) "Nothing new to add" else "Will save: " + will.joinToString(", "), Modifier.padding(horizontal = 20.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                if (e.message.isNotEmpty()) Text(e.message, Modifier.padding(horizontal = 20.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall, color = c.error)
                Row(Modifier.padding(horizontal = 12.dp).horizontalScroll(rememberScrollState())) {
                    Button({ vm.acceptFixes(listOf(e)) }, Modifier.padding(horizontal = 8.dp), enabled = vm.canEdit && !vm.fixBusy && will.isNotEmpty()) { Text("Save") }
                    TextButton({ vm.skipFix(listOf(e)) }) { Text("Skip") }
                    if (e.options.size > 1) TextButton({ others = !others }) { Text(if (others) "Hide others" else "Other matches (${e.options.size - 1})") }
                    TextButton({ vm.go(Screen.Edit(listOf(e.song.path))) }) { Text("Edit") }
                }
                if (others) e.options.forEachIndexed { i, o -> if (i != e.pick) MatchRow(o, e.song) { e.pick = i; others = false } }
            }
            else -> {}
        }
        HorizontalDivider(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp), color = c.outlineVariant)
    }
}
