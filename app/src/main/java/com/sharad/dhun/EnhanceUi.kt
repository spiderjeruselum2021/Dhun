package com.sharad.dhun

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
private fun Amount(label: String, note: String, value: Float, on: Boolean, set: (Float) -> Unit) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value, set, Modifier.semantics { contentDescription = label }, enabled = on)
    }
}

@Composable
fun EnhanceSheet(song: Song, close: () -> Unit) {
    val e = Shared.enh
    val q = Shared.quality?.takeIf { Shared.qualityPath == song.path }
    val c = MaterialTheme.colorScheme
    DisposableEffect(Unit) { onDispose { Shared.compare(false) } }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth().clickable { Shared.changeEnh(e.copy(on = !e.on)) }, verticalAlignment = Alignment.CenterVertically) {
                Text("Enhance", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Switch(e.on, { Shared.changeEnh(e.copy(on = it)) })
            }
            Text("Makes compressed songs sound fuller as they play. Your files are never changed.", Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(soft(12.dp)).background(c.secondaryContainer).padding(14.dp)) {
                Text(if (q == null) (if (e.on) "Checking this song" else "Turn on to check this song") else q.label, style = MaterialTheme.typography.titleMedium, color = c.onSecondaryContainer)
                Text(
                    when {
                        q == null -> "Dhun listens to part of the song to see what is missing."
                        q.cutoff == 0 || q.cutoff > 18500 -> "No high notes seem to be missing, so none are rebuilt."
                        else -> "High notes stop at about ${q.cutoff / 1000} kHz." + (if (e.on && e.highs > 0) " Dhun is filling in above that." else "")
                    },
                    style = MaterialTheme.typography.bodyMedium, color = c.onSecondaryContainer,
                )
            }
            if (e.on) {
                var held by remember { mutableStateOf(false) }
                DisposableEffect(Unit) { onDispose { if (held) Shared.compare(false) } }
                Box(
                    Modifier.padding(top = 12.dp).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(if (held) c.tertiary else c.primary)
                        .pointerInput("compare") { detectTapGestures(onPress = { held = true; Shared.compare(true); tryAwaitRelease(); held = false; Shared.compare(false) }) }
                        .semantics { contentDescription = "Hold to hear the original"; onClick("Switch between the original and the enhanced sound") { held = !held; Shared.compare(held); true } },
                    contentAlignment = Alignment.Center,
                ) { Text(if (held) "Playing the original" else "Hold to hear the original", style = MaterialTheme.typography.labelLarge, color = if (held) c.onTertiary else c.onPrimary) }
            }
            Amount("Clearer highs", "Rebuilds missing high notes and adds a little sparkle", e.highs, e.on) { Shared.changeEnh(Shared.enh.copy(highs = it)) }
            Amount("Fuller bass", "Adds warmth, also on small speakers", e.bass, e.on) { Shared.changeEnh(Shared.enh.copy(bass = it)) }
            Amount("Wider stereo", "Spreads the sound out. Has no effect on mono songs", e.width, e.on) { Shared.changeEnh(Shared.enh.copy(width = it)) }
            Row(Modifier.fillMaxWidth().clickable(enabled = e.on) { Shared.changeEnh(e.copy(level = !e.level)) }.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Even volume", style = MaterialTheme.typography.titleSmall)
                    Text("Brings loud and quiet songs to a similar level", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                Switch(e.level, { Shared.changeEnh(e.copy(level = it)) }, enabled = e.on)
            }
            TextButton({ Shared.changeEnh(Enh(on = e.on)) }, Modifier.padding(top = 6.dp)) { Text("Reset to standard settings") }
        }
    }
}
