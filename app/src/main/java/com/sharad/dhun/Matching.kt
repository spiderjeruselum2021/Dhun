package com.sharad.dhun

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* The part of the Visuals sheet where the picture is matched to the music. */

/** What the visuals are hearing at this moment. Written by whichever visual is on screen, read by the settings. */
object Live {
    private val beats = ArrayDeque<Long>()
    private var at = 0L
    private var stamp = 0L
    private var rate = 44100
    private var delay = 0f
    /** When the last beat was shown, on the system's clock. */
    @Volatile var beat = 0L
    /** The story of the song as the visual on screen follows it. */
    @Volatile var story: Story? = null
    /** Asks the player where the song is, in seconds, and is set by whichever player there is. */
    @Volatile var place: () -> Float = { -1f }
    /** Bass, middle and treble. */
    val parts = FloatArray(3)

    fun heard(place: Long) { beats.addLast(place); while (beats.size > 80) beats.removeFirst() }
    fun show(place: Long, speed: Int, late: Float, bars: FloatArray) {
        at = place; stamp = System.nanoTime(); rate = speed; delay = late; val n = bars.size
        for (k in 0..2) { val a = n * (k * 7) / 20; val b = min(n, max(a + 1, n * (k * 7 + 6) / 20)); var s = 0f; for (i in a until b) s += bars[i]; parts[k] = s / (b - a) }
    }
    /** Where the sound would be right now if nothing delayed it, in seconds. */
    fun now(): Float = (((at % WRAP) + delay.toDouble() * rate) / rate + (System.nanoTime() - stamp) / 1e9).toFloat()
    /** The latest beats on the same scale as [now]. */
    fun beatTimes(): List<Float> { val turn = at - at % WRAP; return beats.map { ((it - turn).toDouble() / rate).toFloat() } }
    // Keeps the numbers small enough to be exact
    private const val WRAP = 44100L * 600
}

@Composable
fun Matching(vm: Vm) {
    val v = vm.viz
    var tapping by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 12.dp)) {
        Text("Match to the music", Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.titleMedium)
        Meters(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().height(56.dp))
        Slide("Timing", v.delay, -0.15f..0.6f, "Picture earlier", "Picture later", if (kotlin.math.abs(v.delay) < 0.005f) "Exact" else "%+d ms".format((v.delay * 1000).roundToInt())) { vm.changeViz(vm.viz.copy(delay = (it * 100).roundToInt() / 100f)) }
        if (tapping) TapAlong(vm) { tapping = false }
        else Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ tapping = true }, enabled = vm.playing) { Text("Tap along to set it") }
            Text(if (vm.playing) "Useful with Bluetooth" else "Play a song first", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slide("Beat sensitivity", v.sense, 0.5f..2f, "Only strong beats", "Every beat") { vm.changeViz(vm.viz.copy(sense = it)) }
        Slide("Beat punch", v.punch, 0f..2f, "None", "Hard") { vm.changeViz(vm.viz.copy(punch = it)) }
        Slide("Bass", v.low, 0f..2f, "Off", "Double") { vm.changeViz(vm.viz.copy(low = it)) }
        Slide("Middle", v.mid, 0f..2f, "Off", "Double") { vm.changeViz(vm.viz.copy(mid = it)) }
        Slide("Treble", v.high, 0f..2f, "Off", "Double") { vm.changeViz(vm.viz.copy(high = it)) }
        Slide("Liveliness", v.life, 0f..1.5f, "Steady", "Jumpy") { vm.changeViz(vm.viz.copy(life = it)) }
        Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(story = !v.story)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Song story", style = MaterialTheme.typography.bodyLarge)
                Text("Builds up, bursts at the drop and settles at the end", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(v.story, { vm.changeViz(v.copy(story = it)) })
        }
        Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(gentle = !v.gentle)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Softer flashes", style = MaterialTheme.typography.bodyLarge)
                Text("For eyes that are sensitive to flashing light", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(v.gentle, { vm.changeViz(v.copy(gentle = it)) })
        }
    }
}

@Composable
private fun Slide(label: String, value: Float, range: ClosedFloatingPointRange<Float>, low: String, high: String, shown: String = "${(value * 100).roundToInt()}%", set: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Row { Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(shown, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Slider(value, set, Modifier.semantics { contentDescription = label }, valueRange = range)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(low, high).forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Shows what the visuals hear: a lamp for the beat and three meters. */
@Composable
private fun Meters(modifier: Modifier) {
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { tick = it } }
    val on = MaterialTheme.colorScheme.tertiary; val bar = MaterialTheme.colorScheme.primary; val back = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(modifier.semantics { contentDescription = "Beat lamp, and meters for bass, middle and treble" }, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(56.dp)) {
            if (tick < 0) return@Canvas
            val q = (1 - (System.nanoTime() - Live.beat) / 0.28e9f).coerceIn(0f, 1f); val r = size.minDimension / 2
            drawCircle(back, r); drawCircle(on, r * (0.35f + 0.6f * q), alpha = 0.25f + 0.75f * q)
        }
        Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Bass", "Middle", "Treble").forEachIndexed { k, name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.width(56.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Canvas(Modifier.weight(1f).height(8.dp)) { if (tick < 0) return@Canvas; val c = CornerRadius(size.height / 2); drawRoundRect(back, cornerRadius = c); drawRoundRect(bar, Offset.Zero, Size(size.width * Live.parts[k].coerceIn(0.02f, 1f), size.height), c) }
                }
            }
        }
    }
}

/** The person taps with the beat they hear, and the timing follows from how far the taps lie behind it. */
@Composable
private fun TapAlong(vm: Vm, close: () -> Unit) {
    val taps = remember { mutableStateListOf<Float>() }
    var word by remember { mutableStateOf("Tap here with the beat you hear") }
    fun tap() {
        if (taps.isNotEmpty() && Live.now() < taps.last()) taps.clear() // another song, or a jump
        taps += Live.now(); while (taps.size > 16) taps.removeAt(0)
        if (taps.size < 12) { word = "${12 - taps.size} more"; return }
        val found = tapDelay(taps.toList(), Live.beatTimes())
        if (found == null) { taps.clear(); word = "The taps didn't line up. Try a song with a clear beat." }
        else { vm.changeViz(vm.viz.copy(delay = found)); close() }
    }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Box(Modifier.fillMaxWidth().height(96.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primaryContainer)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); tap() } }.semantics { onClick("Tap with the beat") { tap(); true } }, contentAlignment = Alignment.Center) {
            Text(word, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, textAlign = TextAlign.Center)
        }
        TextButton(close) { Text("Cancel") }
    }
}
