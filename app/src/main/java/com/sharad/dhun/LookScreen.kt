package com.sharad.dhun

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

/** The pattern behind every screen. Kept faint, so text on top stays easy to read. */
@Composable
fun Modifier.backdrop(): Modifier {
    val k = Shared.look
    val c = MaterialTheme.colorScheme
    return background(c.background).drawBehind {
        val w = size.width
        val h = size.height
        when (k.back) {
            LookBack.Plain -> {}
            LookBack.Glow -> {
                drawRect(Brush.radialGradient(listOf(c.primary.copy(alpha = 0.16f), Color.Transparent), Offset(w * 0.95f, 0f), w * 0.95f))
                drawRect(Brush.radialGradient(listOf(c.tertiary.copy(alpha = 0.12f), Color.Transparent), Offset(0f, h * 0.7f), w))
            }
            LookBack.Grid -> {
                val g = 34.dp.toPx()
                val ink = c.primary.copy(alpha = 0.09f)
                var x = g / 2
                while (x < w) { drawRect(ink, Offset(x, 0f), Size(1.dp.toPx(), h)); x += g }
                var y = g / 2
                while (y < h) { drawRect(ink, Offset(0f, y), Size(w, 1.dp.toPx())); y += g }
            }
            LookBack.Dots -> {
                val g = 30.dp.toPx()
                val ink = c.tertiary.copy(alpha = 0.13f)
                var row = 0
                var y = g / 2
                while (y < h) { var x = if (row % 2 == 0) g / 2 else g; while (x < w) { drawCircle(ink, 2.6.dp.toPx(), Offset(x, y)); x += g }; y += g * 0.8f; row++ }
            }
            LookBack.Waves -> for (i in 0..3) {
                val top = h * (0.55f + i * 0.13f)
                val p = Path().apply {
                    moveTo(0f, h)
                    for (q in 0..40) lineTo(w * q / 40, top + sin(q * 0.22f + i * 1.4f) * h * 0.028f)
                    lineTo(w, h); close()
                }
                drawPath(p, (if (i % 2 == 0) c.primary else c.tertiary).copy(alpha = 0.055f))
            }
        }
    }
}

@Composable
private fun <T> Choice(title: String, all: List<T>, now: T, name: (T) -> String, set: (T) -> Unit) {
    Text(title, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium)
    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { all.forEach { x -> FilterChip(x == now, { set(x) }, { Text(name(x)) }) } }
}

@Composable
private fun Slide(title: String, low: String, high: String, value: Float, range: ClosedFloatingPointRange<Float>, track: List<Color>? = null, set: (Float) -> Unit) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Box(contentAlignment = Alignment.Center) {
            if (track != null) Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Brush.horizontalGradient(track)))
            Slider(value.coerceIn(range), set, Modifier.semantics { contentDescription = title }, valueRange = range,
                colors = if (track != null) SliderDefaults.colors(activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent, thumbColor = MaterialTheme.colorScheme.onSurface) else SliderDefaults.colors())
        }
        if (low.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { listOf(low, high).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

@Composable
private fun Swatch(name: String, k: Look, dark: Boolean, remove: (() -> Unit)? = null) {
    val now = Shared.look == k
    val t = tonesOf(k, dark)
    val colours = if (k.original) (if (dark) listOf(Color(0xFF10143A), Color(0xFFFFC23D), Color(0xFFFF86AE)) else listOf(Color(0xFFF1F4FA), Color(0xFF2A3A94), Color(0xFFC9285F))) else listOf(Color(t.back), Color(t.primary), Color(t.accent))
    val c = MaterialTheme.colorScheme
    Column(Modifier.width(96.dp).clickable { Shared.changeLook(k) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(56.dp).clip(soft(12.dp)).border(if (now) 3.dp else 1.dp, if (now) c.primary else c.outlineVariant, soft(12.dp)).background(colours[0]), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(colours[1])); Spacer(Modifier.width(6.dp)); Box(Modifier.size(24.dp).clip(CircleShape).background(colours[2]))
        }
        Text(name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        if (remove != null) TextButton(remove, contentPadding = PaddingValues(0.dp)) { Text("Remove") }
    }
}

@Composable
fun LookScreen(vm: Vm, dark: Boolean) {
    val k = Shared.look
    fun own(f: Look.() -> Look) = Shared.changeLook(k.f(), keepUndo = false)
    val rainbow = (0..12).map { Color(hsl(it * 30f, 0.85f, 0.58f)) }
    Column(Modifier.fillMaxSize()) {
        TopLine("Look", vm, true)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({ Shared.changeLook(rollLook(k, Random)) }, Modifier.weight(1f).height(52.dp)) { Icon(Ic.Dice, null, Modifier.size(24.dp)); Text("  Surprise me") }
            FilledTonalButton({ Shared.undoLook() }, Modifier.height(52.dp), enabled = Shared.lookBefore.isNotEmpty()) { Text("Undo") }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Text("Ready-made", Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
                FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Look.ready.forEach { (n, l) -> Swatch(n, l, dark) } }
            }
            item {
                Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Your saved looks", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton({ Shared.keepLook() }, enabled = k !in Shared.savedLooks && Look.ready.none { it.second == k }) { Text("Save this look") }
                }
                if (Shared.savedLooks.isNotEmpty()) FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Shared.savedLooks.forEachIndexed { i, l -> Swatch("Look ${i + 1}", l, dark) { Shared.dropLook(l) } }
                } else Text("Save a look you like so you can come back to it.", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { Choice("Light or dark", listOf("system", "light", "dark"), vm.theme, { mapOf("system" to "Same as device", "light" to "Light", "dark" to "Dark").getValue(it) }) { vm.setThemeMode(it) } }
            item {
                Row(Modifier.fillMaxWidth().clickable { own { copy(original = false, black = !black) } }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pure black", style = MaterialTheme.typography.titleMedium)
                        Text("For dark mode. Saves battery on OLED screens", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(k.black, { own { copy(original = false, black = it) } })
                }
            }
            item { Slide("Main colour", "", "", k.main, 0f..359f, rainbow) { v -> own { copy(original = false, main = v) } } }
            item { Slide("Accent colour", "", "", k.accent, 0f..359f, rainbow) { v -> own { copy(original = false, accent = v) } } }
            item { Slide("Colour strength", "Muted", "Vivid", k.punch, 0f..1f) { v -> own { copy(original = false, punch = v) } } }
            item { Choice("Background", LookBack.entries, k.back, { it.label }) { own { copy(back = it) } } }
            item { Choice("Font", LookFont.entries, k.font, { it.label }) { own { copy(font = it) } } }
            item { Slide("Text size", "Smaller", "Larger", k.size, 0.85f..1.25f) { v -> own { copy(size = v) } } }
            item { Slide("Corners", "Sharp", "Very round", k.corner, 0f..2f) { v -> own { copy(corner = v) } } }
            item { Choice("Covers", LookCover.entries, k.cover, { it.label }) { own { copy(cover = it) } } }
            item { Slide("Space between songs", "Compact", "Roomy", k.space, 0.6f..1.5f) { v -> own { copy(space = v) } } }
        }
    }
}
