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

private val starters = listOf("Assamese", "Bollywood", "Devotional", "Indian pop", "Regional Indian", "Folk and country", "Pop", "Rock and alternative", "Hip-hop", "Dance and electronic", "Calm and instrumental")

private fun choices(vm: Vm): List<String> =
    (vm.categories.values.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } + starters).distinct()

@Composable
fun CategoryTab(vm: Vm) {
    var by by rememberSaveable { mutableIntStateOf(0) }
    val groups = remember(vm.songs, vm.categories, by) {
        when (by) {
            0 -> vm.songs.filter { it.path in vm.categories }.groupBy { vm.categories.getValue(it.path) }.toList().sortedByDescending { it.second.size }
            1 -> vm.songs.groupBy { decadeOf(it) }.toList().sortedWith(compareBy({ !it.first[0].isDigit() }, { it.first })).let { l -> l.filter { it.first[0].isDigit() }.reversed() + l.filter { !it.first[0].isDigit() } }
            else -> vm.songs.filter { it.genre.isNotBlank() }.groupBy { it.genre.lowercase() }.values.map { it[0].genre to it }.sortedBy { it.first.lowercase() }
        }
    }
    val unsorted = vm.songs.size - vm.categories.size
    val kind = listOf(Kind.Category, Kind.Decade, Kind.Genre)[by]
    GroupList(groups, header = {
        Column {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Style", "Decade", "Genre in file").forEachIndexed { i, t -> FilterChip(by == i, { by = i }, { Text(t) }) }
            }
            if (by == 0 && unsorted > 0) SheetItem(Ic.Category, "Sort ${count(unsorted, "more song")}") { vm.go(Screen.Sort) }
            if (groups.isEmpty()) Empty("No categories yet", "Your song files don't say what kind of music they are. Dhun can look it up, or you can choose.", "Sort songs") { vm.go(Screen.Sort) }
        }
    }) { vm.go(Screen.Collection(kind, it)) }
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
            items(choices(vm)) { n -> SheetItem(if (n == now) Ic.Checked else Ic.Category, n) { set(n) } }
            item { SheetItem(Ic.Refresh, "Sort automatically") { set(null) } }
        }
    }
}
