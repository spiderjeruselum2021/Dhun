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
import androidx.compose.foundation.verticalScroll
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

private fun mb(bytes: Long) = if (bytes >= 1_000_000_000) "%.1f GB".format(bytes / 1e9) else "%.1f MB".format(bytes / 1e6)

@Composable
fun DuplicatesScreen(vm: Vm) {
    val c = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { if (vm.dups == null && vm.dupProgress == null) vm.findDups() }
    val groups = vm.dups
    val ticked = groups.orEmpty().flatMap { it.songs }.distinctBy { it.path }.filter { vm.dupTicks[it.path] == true }
    Column(Modifier.fillMaxSize()) {
        TopLine("Duplicates", vm, true) { IconBtn(Ic.Refresh, "Search again", enabled = vm.dupProgress == null) { vm.findDups() } }
        if (groups == null) {
            Column(Modifier.padding(20.dp)) {
                Text("Comparing your songs", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress = { vm.dupProgress ?: 0f }, Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            return@Column
        }
        val listen: @Composable () -> Unit = {
            if (vm.dupListen > 0) Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Listening to compare, ${count(vm.dupListen, "song")} to go", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton({ vm.stopDupListen() }) { Text("Stop") }
                }
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (!vm.dupHeard) Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(soft(12.dp)).background(c.secondaryContainer).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Compare every song by sound", style = MaterialTheme.typography.titleSmall, color = c.onSecondaryContainer)
                    Text("Finds copies with different names. Takes a few minutes the first time, with Dhun open.", style = MaterialTheme.typography.bodySmall, color = c.onSecondaryContainer)
                }
                Button({ vm.findDups(all = true) }) { Text("Listen") }
            }
            if (vm.dupHidden > 0) Row(Modifier.fillMaxWidth().clickable { vm.changeDupEverywhere(!vm.dupEverywhere) }.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Also check ${count(vm.dupHidden, "file")} in switched-off folders or hidden as short clips", Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Switch(vm.dupEverywhere, { vm.changeDupEverywhere(it) })
            }
        }
        if (groups.isEmpty()) return@Column Column(Modifier.verticalScroll(rememberScrollState())) { listen(); Empty("No duplicates found", if (vm.dupHeard) "Every song in your library sounds different." else "No two files share a name or details.", "Back to music") { vm.back() } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({ vm.deleteDups() }, enabled = ticked.isNotEmpty()) { Text(if (ticked.isEmpty()) "Nothing ticked" else "Delete ${ticked.size} (${mb(ticked.sumOf { it.size })})") }
            TextButton({ vm.tickExtras() }) { Text("Tick all extras") }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text("${count(groups.size, "song")} with extra copies. Exact copies are ticked for you. For the others, tap a song to hear it before you decide. One copy always stays.",
                    Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                listen()
            }
            groups.forEach { g ->
                item(key = "h" + g.best.path + g.why) {
                    Text(g.why.label + (if (g.note.isEmpty()) "" else ". " + g.note), Modifier.padding(start = 20.dp, top = 16.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                }
                items(g.songs, key = { "s" + g.why + g.best.path + it.path }) { s ->
                    val on = vm.dupTicks[s.path] == true
                    Row(Modifier.fillMaxWidth().background(if (on) c.secondaryContainer else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(on, { vm.tickDup(g, s) }, Modifier.padding(start = 8.dp).semantics { contentDescription = "Delete ${s.fileName}" })
                        Column(Modifier.weight(1f).clickable(onClickLabel = "Play") { vm.play(listOf(s)) }.padding(vertical = 8.dp)) {
                            Text(s.title, style = MaterialTheme.typography.titleMedium, color = if (vm.now?.path == s.path) c.tertiary else c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.artist, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.path.removePrefix("/storage/emulated/0/"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Column(Modifier.padding(start = 10.dp, end = 20.dp), horizontalAlignment = Alignment.End) {
                            if (s == g.best) Text("Best copy", style = MaterialTheme.typography.labelMedium, color = c.primary)
                            Text("${s.fileName.substringAfterLast('.').uppercase()} ${s.kbps} kbps", style = MaterialTheme.typography.bodySmall)
                            Text("${time(s.durationMs)}, ${mb(s.size)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BinScreen(vm: Vm) {
    LaunchedEffect(Unit) { vm.loadBin() }
    Column(Modifier.fillMaxSize()) {
        TopLine("Recently deleted", vm, true) { if (vm.bin.size > 1) TextButton({ vm.restore(vm.bin) }) { Text("Restore all") } }
        if (vm.bin.isEmpty()) return@Column Empty(
            "Nothing to restore",
            if (vm.canEdit) "Songs you delete stay here for 30 days." else "Android only lets Dhun list deleted songs if you allow all files access in Settings. The bin in the Files app shows them too.",
        )
        Text("Android removes these for good when the time runs out.", Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.fillMaxSize()) {
            items(vm.bin, key = { it.uri.toString() }) { b ->
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${b.artist}, ${mb(b.size)}, ${count(b.daysLeft, "day")} left", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton({ vm.restore(listOf(b)) }) { Text("Restore") }
                }
            }
        }
    }
}
