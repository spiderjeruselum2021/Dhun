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

/** Everything on offer, in groups that are quick to scan. */
private val shelves = listOf(
    "Indian" to listOf("Assamese", "Bollywood", "Devotional", "Indian pop", "Regional Indian", "Indian classical", "Ghazal"),
    "Screen and games" to listOf("Movie soundtracks", "Game soundtracks", "Anime", "TV and series", "Musicals"),
    "International" to listOf("Pop", "Rock and alternative", "Hip-hop", "Dance and electronic", "R&B and soul", "Metal", "Jazz and blues", "Folk and country", "Western classical", "K-pop", "Latin and reggae", "World"),
    "Occasions" to listOf("Romantic", "Party", "Workout", "Road trip", "Focus", "Sad songs", "Wedding", "Children", "Calm and instrumental"),
)
private val offered = shelves.flatMap { it.second }

private fun choices(vm: Vm): List<String> =
    (vm.categories.values.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(4) +
        listOf("Assamese", "Bollywood", "Movie soundtracks", "Game soundtracks", "Devotional", "Pop", "Rock and alternative", "Romantic", "Party", "Regional Indian")).distinct()

fun categoryIcon(name: String?): androidx.compose.ui.graphics.vector.ImageVector = when (name) {
    "Movie soundtracks" -> Ic.Movie; "Game soundtracks" -> Ic.Game; "Anime" -> Ic.Anime; "TV and series" -> Ic.Tv; "Musicals" -> Ic.Theatre
    "Devotional" -> Ic.Pray; "Assamese" -> Ic.Leaf; "Bollywood" -> Ic.Clapper; "Folk and country" -> Ic.Acoustic; "Rock and alternative" -> Ic.Electric
    "Western classical" -> Ic.Violin; "Indian classical" -> Ic.Piano; "Jazz and blues" -> Ic.Sax; "Hip-hop", "Ghazal", "R&B and soul" -> Ic.Mic; "Metal" -> Ic.Skull
    "Dance and electronic" -> Ic.Bolt; "Calm and instrumental", "Calm" -> Ic.Moon; "Children" -> Ic.Bear; "Party" -> Ic.Party; "Workout" -> Ic.Gym; "Road trip" -> Ic.Car
    "Sad songs" -> Ic.Rain; "Wedding" -> Ic.Wedding; "Romantic" -> Ic.Heart; "Focus" -> Ic.Focus; "Upbeat" -> Ic.Smile; "High energy" -> Ic.Flame; "Easy-going" -> Ic.Cup
    "World", "Latin and reggae" -> Ic.World; null -> Ic.Category; else -> Ic.Note
}

private val tileColours = listOf(0xFF2A3A94, 0xFFB3204F, 0xFF0B6665, 0xFF6A3FA0, 0xFFA83F18, 0xFF2F6B2E, 0xFF1F5FA8, 0xFF855700).map { Color(it) }

private fun tileColour(name: String): Color = tileColours[(MOODS.indexOf(name).takeIf { it >= 0 }?.let { listOf(2, 6, 7, 1)[it] } ?: offered.indexOf(name).takeIf { it >= 0 } ?: (name.hashCode() and 0xffff)) % tileColours.size]

/** Each category has its usual colour, moved on when a tile beside or above it already has the same one. */
private fun tileRow(names: List<String>, across: Int): List<Color> {
    val out = ArrayList<Color>()
    names.forEach { name ->
        var c = tileColour(name)
        while (c in out.takeLast(across)) c = tileColours[(tileColours.indexOf(c) + 3) % tileColours.size]
        out += c
    }
    return out
}

@Composable
private fun Tile(name: String, songs: List<Song>, colour: Color, play: () -> Unit, open: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(112.dp).clip(soft(14.dp)).background(colour).clickable(onClick = open)) {
        Icon(categoryIcon(name), null, Modifier.align(Alignment.BottomEnd).offset(12.dp, 14.dp).size(92.dp), tint = Color.White.copy(alpha = 0.2f))
        Column(Modifier.padding(start = 14.dp, top = 12.dp, end = 10.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(count(songs.size, "song"), style = MaterialTheme.typography.bodySmall, color = Color.White)
        }
        IconBtn(Ic.Play, "Play $name", Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 2.dp), Color.White, onClick = play)
    }
}

@Composable
fun CategoryTab(vm: Vm) {
    var by by rememberSaveable { mutableIntStateOf(0) }
    val groups = remember(vm.songs, vm.categories, vm.moods, by) {
        when (by) {
            0 -> vm.songs.filter { it.path in vm.categories }.groupBy { vm.categories.getValue(it.path) }.toList().sortedByDescending { it.second.size }
            1 -> vm.songs.filter { it.path in vm.moods }.groupBy { vm.moods.getValue(it.path) }.toList().sortedBy { MOODS.indexOf(it.first) }
            2 -> vm.songs.groupBy { decadeOf(it) }.toList().sortedBy { it.first }.let { l -> l.filter { it.first[0].isDigit() }.reversed() + l.filter { !it.first[0].isDigit() } }
            else -> vm.songs.filter { it.genre.isNotBlank() }.groupBy { it.genre.lowercase() }.values.map { it[0].genre to it }.sortedBy { it.first.lowercase() }
        }
    }
    val unsorted = vm.songs.size - vm.categories.size
    val unheard = vm.songs.count { it.path !in vm.sounds }
    val kind = listOf(Kind.Category, Kind.Mood, Kind.Decade, Kind.Genre)[by]
    val head: @Composable () -> Unit = {
        Column {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Style", "Mood", "Decade", "Genre in file").forEachIndexed { i, t -> FilterChip(by == i, { by = i }, { Text(t) }) }
            }
            if (by == 0 && unsorted > 0) SheetItem(Ic.Category, "Sort ${count(unsorted, "more song")}") { vm.go(Screen.Sort) }
            if (by == 0 && groups.isEmpty()) Empty("No categories yet", "Your song files don't say what kind of music they are. Dhun can look it up, or you can choose.", "Sort songs") { vm.go(Screen.Sort) }
            if (by == 1) Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                if (vm.listening) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Listening, ${count(vm.listenLeft, "song")} to go. Keep Dhun open.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton({ vm.stopListening() }) { Text("Stop") }
                    }
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (unheard > 0) {
                    Text("Dhun can listen to part of each song on your device, silently, and sort it from calm to high energy. It works without internet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button({ vm.listenToSongs() }, Modifier.padding(top = 10.dp)) { Text("Sort ${count(unheard, "song")} by mood") }
                } else Text("Compared with the rest of your library, judged by tempo, loudness and rhythm.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (by > 1) return GroupList(groups, header = head) { vm.go(Screen.Collection(kind, it)) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = (maxWidth / 185.dp).toInt().coerceIn(2, 6)
        // 20 dp at the edges of the screen, and a gap between tiles that keeps every tile the same width.
        val gap = if (across > 3) 20.dp else 12.dp
        val spare = (40.dp + gap * (across - 1)) / across
        val colours = remember(groups, across) { tileRow(groups.map { it.first }, across) }
        LazyVerticalGrid(GridCells.Fixed(across), Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { head() }
            items(groups.size, key = { groups[it].first }) { i ->
                val (name, songs) = groups[i]
                val before = 20.dp - (spare - gap) * (i % across)
                Box(Modifier.padding(start = before, end = spare - before)) {
                    Tile(name, songs, colours[i], { vm.play(songs, shuffled = true) }) { vm.go(Screen.Collection(kind, name)) }
                }
            }
        }
    }
}

/** The step for songs whose files give no clue: look them up, accept suggestions, or tap a category. */
@Composable
fun SortScreen(vm: Vm) {
    val c = MaterialTheme.colorScheme
    val left = remember(vm.songs, vm.categories) { vm.songs.filter { it.path !in vm.categories } }
    val list = remember(left, vm.guesses) { left.sortedWith(compareBy({ it.path !in vm.guesses }, { !it.hasArtist }, { it.artist.lowercase() }, { it.title.lowercase() })) }
    val all = remember(vm.categories) { choices(vm) }
    Column(Modifier.fillMaxSize()) {
        TopLine("Sort into categories", vm, true)
        if (left.isEmpty()) return@Column Empty("Everything is sorted", "Find your categories in the Library.", "Open Library") { vm.tab(Screen.Library) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text("${count(left.size, "song")} left. Tap a category for each one, or look them up online first. This only changes how Dhun groups songs, not the song files.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Row(Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (vm.sortRunning) FilledTonalButton({ vm.stopSorting() }) { Text("Stop (${vm.sortLeft} to look up)") }
                        else Button({ vm.sortOnline() }) { Icon(Ic.FindOnline, null, Modifier.size(20.dp)); Text("  Look up online") }
                        if (vm.guesses.isNotEmpty()) FilledTonalButton({ vm.acceptGuesses() }) { Text("Accept ${count(vm.guesses.size, "suggestion")}") }
                    }
                    if (vm.sortRunning) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))
                }
            }
            items(list, key = { it.path }) { s ->
                val guess = vm.guesses[s.path]
                Column(Modifier.padding(vertical = 4.dp)) {
                    SongRow(s, vm.now?.path == s.path, trailing = { IconBtn(Ic.More, "Options for ${s.title}") { vm.menuFor = s } }) { vm.play(listOf(s)) }
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 84.dp, end = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (guess != null) FilterChip(true, { vm.setCategory(listOf(s), guess) }, { Text("$guess?") })
                        FilterChip(false, { vm.categorise = listOf(s) }, { Text("Choose") }, trailingIcon = { Icon(Ic.Down, null, Modifier.size(18.dp)) })
                        all.filter { it != guess }.take(10).forEach { n -> FilterChip(false, { vm.setCategory(listOf(s), n) }, { Text(n) }) }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryPicker(vm: Vm, songs: List<Song>) {
    var naming by remember { mutableStateOf(false) }
    val close = { vm.categorise = null }
    fun set(n: String?) {
        vm.setCategory(songs, n)
        vm.message = if (n == null) "Back to automatic sorting" else "Moved ${count(songs.size, "song")} to $n"
        close()
    }
    if (naming) return NameDialog("New category", action = "Create category", onDone = { set(it.trim()) }, close = close)
    val now = songs.map { vm.categories[it.path] }.distinct().singleOrNull()
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(if (songs.size == 1) "Category for ${songs[0].title}" else "Category for ${songs.size} songs", Modifier.padding(horizontal = 24.dp, vertical = 6.dp), style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        LazyColumn {
            item { SheetItem(Ic.Add, "New category") { naming = true } }
            val own = vm.categories.values.distinct().filter { it !in offered }.sorted()
            (listOf("Your own" to own) + shelves).filter { it.second.isNotEmpty() }.forEach { (shelf, names) ->
                item(key = shelf) { Text(shelf, Modifier.padding(start = 24.dp, top = 14.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(names, key = { "$shelf $it" }) { n -> SheetItem(if (n == now) Ic.Checked else categoryIcon(n), n) { set(n) } }
            }
            item { SheetItem(Ic.Refresh, "Sort automatically") { set(null) } }
        }
    }
}
