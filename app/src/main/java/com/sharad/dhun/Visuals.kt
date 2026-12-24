package com.sharad.dhun

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.C
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Listens in on Dhun's own player. No microphone is involved, and nothing is recorded or stored. */
object SoundTap : TeeAudioProcessor.AudioBufferSink {
    val ring = SoundRing()
    /** Length of the player's sound buffer: what is written now is heard this much later. */
    const val BUFFER_SEC = 0.4f
    @Volatile var watchers = 0
    private var channels = 2
    private var usable = false

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        ring.rate = sampleRateHz
        channels = channelCount
        usable = encoding == C.ENCODING_PCM_16BIT
        ring.cut()
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (watchers <= 0 || !usable || channels <= 0) return
        val b = buffer.duplicate().order(ByteOrder.nativeOrder())
        while (b.remaining() >= channels * 2) {
            var sum = 0
            repeat(channels) { sum += b.short }
            ring.add(sum / (32768f * channels))
        }
    }
}

private fun hue(h: Float, l: Float = 0.6f) = Color.hsl(h.coerceIn(0f, 360f), 0.95f, l)

fun paletteOf(v: Viz, cover: Color?): List<Color> = when (v.colours) {
    VizColours.Cover -> (cover ?: Color(0xFFF2A900)).let { listOf(lerp(it, Color.White, 0.12f), lerp(it, Color.White, 0.45f), lerp(it, Color.White, 0.85f)) }
    VizColours.Mine -> listOf(hue(v.hueLow), lerp(hue(v.hueLow), hue(v.hueHigh), 0.5f), hue(v.hueHigh, 0.7f))
    else -> v.colours.stops!!.map { Color(it) }
}

private fun mix(p: List<Color>, t: Float): Color = if (t < 0.5f) lerp(p[0], p[1], t.coerceAtLeast(0f) * 2) else lerp(p[1], p[2], min(1f, t * 2 - 1))

/** Holds everything that changes from frame to frame. */
private class Engine {
    private val spectrum = Spectrum()
    private val head = PlayHead()
    val samples = FloatArray(4096)
    var levels = Levels(28)
    var time = 0f
    private var front: Bitmap? = null
    private var back: Bitmap? = null
    private var fire = FloatArray(0)
    private var firePx = IntArray(0)
    private var fireBmp: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val matrix = Matrix()

    fun step(dt: Float, playing: Boolean, v: Viz, colours: List<Color>, shape: Float) {
        time += dt
        if (levels.size != v.bars) levels = Levels(v.bars)
        val ring = SoundTap.ring
        if (playing) {
            ring.read(samples, head.advance(dt, ring.written, ring.rate, SoundTap.BUFFER_SEC + v.delay))
            spectrum.bars(samples, ring.rate, v.gain, levels.target)
        } else {
            for (i in samples.indices) samples[i] *= 0.86f
            levels.target.fill(0f)
        }
        levels.step(dt, v.fall)
        if (v.style == VizStyle.Swirl) swirl(dt, v, colours, shape)
        if (v.style == VizStyle.Fire) burn(colours)
    }

    /** Each frame is the last one, turned, enlarged and faded, with the new sound wave drawn on top. */
    private fun swirl(dt: Float, v: Viz, colours: List<Color>, shape: Float) {
        val w = 300
        val h = (w * shape).roundToInt().coerceIn(120, 720)
        if (front?.width != w || front?.height != h) {
            front = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            back = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        }
        val src = front!!
        val dst = back!!
        val g = android.graphics.Canvas(dst)
        g.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val k = dt * 60
        val zoom = 1f + (0.012f + 0.03f * levels.bass) * k
        matrix.setRotate((sin(time * 0.23f) * 1.6f) * k, w / 2f, h / 2f)
        matrix.postScale(zoom, zoom, w / 2f + sin(time * 0.6f) * w * 0.12f, h / 2f + cos(time * 0.47f) * h * 0.1f)
        paint.alpha = (255 * (1 - 0.035f * k * (0.5f + v.fall / 3))).toInt().coerceIn(150, 253)
        g.drawBitmap(src, matrix, paint)
        paint.alpha = 255
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 2.2f + 3 * levels.bass
        paint.color = mix(colours, 0.5f + 0.5f * sin(time * 0.7f)).toArgb()
        val r = min(w, h) * (0.17f + 0.13f * levels.bass)
        val path = android.graphics.Path()
        val pts = 180
        for (i in 0..pts) {
            val a = 2 * PI.toFloat() * i / pts + time * 0.4f
            // The two ends of the wave are blended so that the ring closes.
            val t = i / pts.toFloat()
            val s = samples[1600 + i * 8] * (1 - t) + samples[1600 + (i - pts) * 8] * t
            val rr = r * (1 + 1.3f * v.gain * s)
            val x = w / 2f + rr * cos(a)
            val y = h / 2f + rr * sin(a)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        g.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        front = dst
        back = src
    }

    private fun burn(colours: List<Color>) {
        val w = 72
        val h = 90
        if (fire.size != w * h) { fire = FloatArray(w * h); firePx = IntArray(w * h); fireBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        val n = levels.size
        for (x in 0 until w) fire[(h - 1) * w + x] = (levels.bar[x * n / w] * 1.25f * (0.75f + 0.25f * Random.nextFloat())).coerceAtMost(1f)
        for (y in 0 until h - 1) for (x in 0 until w) {
            val from = (y + 1) * w + (x + Random.nextInt(-1, 2)).coerceIn(0, w - 1)
            val also = min(h - 1, y + 2) * w + x
            fire[y * w + x] = max(0f, (fire[from] * 0.6f + fire[also] * 0.4f) - Random.nextFloat() * 0.032f)
        }
        val table = IntArray(65) { i -> val t = i / 64f; mix(colours, t).copy(alpha = min(1f, t * 3.2f)).toArgb() }
        for (i in fire.indices) firePx[i] = table[(fire[i] * 64).toInt().coerceIn(0, 64)]
        fireBmp!!.setPixels(firePx, 0, w, 0, 0, w, h)
    }

    fun DrawScope.paintOn(v: Viz, colours: List<Color>) {
        val w = size.width
        val h = size.height
        val n = levels.size
        when (v.style) {
            VizStyle.Bars -> {
                val gap = w * 0.22f / n
                val bw = (w - gap * (n + 1)) / n
                val full = h * 0.9f
                val brush = Brush.verticalGradient(0f to colours[2], 0.45f to colours[1], 1f to colours[0], startY = h - full, endY = h)
                for (i in 0 until n) {
                    val x = gap + i * (bw + gap)
                    val bh = max(2f, levels.bar[i] * full)
                    drawRect(brush, Offset(x, h - bh), Size(bw, bh))
                    if (v.caps) drawRect(colours[2], Offset(x, h - max(bh, levels.cap[i] * full) - h * 0.018f), Size(bw, h * 0.01f))
                }
            }
            VizStyle.Mirror -> {
                val gap = w * 0.3f / n
                val bw = (w - gap * (n + 1)) / n
                for (i in 0 until n) {
                    // Low notes in the middle, high notes towards both edges.
                    val k = (kotlin.math.abs(i - (n - 1) / 2f) * 2).toInt().coerceIn(0, n - 1)
                    val bh = max(bw, levels.bar[k] * h * 0.86f)
                    val x = gap + i * (bw + gap)
                    drawRoundRect(mix(colours, levels.bar[k]), Offset(x, (h - bh) / 2), Size(bw, bh), CornerRadius(bw / 2))
                    if (v.caps) {
                        val c = max(bh, levels.cap[k] * h * 0.86f) / 2 + bw * 0.8f
                        drawCircle(colours[2], bw * 0.28f, Offset(x + bw / 2, h / 2 - c))
                        drawCircle(colours[2], bw * 0.28f, Offset(x + bw / 2, h / 2 + c))
                    }
                }
            }
            VizStyle.Wave -> {
                val start = waveStart(samples, 1500)
                val pts = 256
                val brush = Brush.horizontalGradient(colours)
                val path = Path()
                for (i in 0 until pts) {
                    val t = i / (pts - 1f)
                    val y = h / 2 - samples[start + i * 8] * h * 0.62f * v.gain
                    if (i == 0) path.moveTo(0f, y) else path.lineTo(t * w, y.coerceIn(h * 0.03f, h * 0.97f))
                }
                drawPath(path, brush, 0.25f, Stroke(w * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, brush, 1f, Stroke(w * 0.010f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            VizStyle.Ring -> {
                val c = Offset(w / 2, h / 2)
                val r = min(w, h) * 0.27f
                val room = min(w, h) * 0.2f
                val total = n * 2
                for (i in 0 until total) {
                    val k = if (i < n) i else total - 1 - i
                    val a = (PI / 2 + 2 * PI * (i + 0.5) / total).toFloat()
                    val d = Offset(cos(a), sin(a))
                    val len = room * levels.bar[k] + r * 0.03f
                    drawLine(mix(colours, levels.bar[k]), c + d * (r * 1.06f), c + d * (r * 1.06f + len), (2 * PI * r / total * 0.62).toFloat(), StrokeCap.Round)
                    if (v.caps) drawCircle(colours[2], r * 0.014f, c + d * (r * 1.12f + max(len, room * levels.cap[k])))
                }
            }
            VizStyle.Swirl -> front?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Low) }
            VizStyle.Fire -> fireBmp?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Low) }
        }
    }
}

@Composable
fun Visual(vm: Vm, song: Song?, cover: Color?, modifier: Modifier = Modifier) {
    val v by rememberUpdatedState(vm.viz)
    val colours by rememberUpdatedState(paletteOf(vm.viz, cover))
    val playing by rememberUpdatedState(vm.playing)
    val engine = remember { Engine() }
    var frame by remember { mutableLongStateOf(0L) }
    var shape by remember { mutableFloatStateOf(1f) }
    DisposableEffect(Unit) { SoundTap.watchers++; onDispose { SoundTap.watchers-- } }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { t ->
            // About 60 pictures a second is plenty, even on a 120 Hz screen.
            if (last == 0L) last = t
            else if (t - last > 12_000_000) {
                engine.step(min(0.1f, (t - last) / 1e9f), playing, v, colours, shape)
                last = t
                frame = t
            }
        }
    }
    Box(modifier.background(Color(0xFF080A1C)).semantics { contentDescription = "${vm.viz.style.label} moving with the music" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (size.width > 0) shape = size.height / size.width
            if (frame >= 0) with(engine) { paintOn(v, colours) }
        }
        if (vm.viz.style == VizStyle.Ring) BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(minOf(maxWidth, maxHeight) * 0.5f).clip(CircleShape)) { Cover(song, Modifier.fillMaxSize(), 0.dp) }
        }
    }
}

private fun next(v: Viz, by: Int): Viz = v.copy(style = VizStyle.entries[(v.style.ordinal + by).mod(VizStyle.entries.size)])

/** Sideways swipe changes the style. */
fun Modifier.swipeStyles(vm: Vm): Modifier = pointerInput(Unit) {
    var total = 0f
    detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
        if (total < -90) vm.changeViz(next(vm.viz, 1)) else if (total > 90) vm.changeViz(next(vm.viz, -1))
    }) { _, d -> total += d }
}

@Composable
fun FullVisual(vm: Vm, song: Song, cover: Color?, close: () -> Unit) {
    val view = LocalView.current
    BackHandler(onBack = close)
    DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { view.keepScreenOn = false; bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    var label by remember { mutableStateOf(true) }
    LaunchedEffect(vm.viz.style, song.path) { label = true; kotlinx.coroutines.delay(2500); label = false }
    Box(Modifier.fillMaxSize().background(Color(0xFF080A1C)).swipeStyles(vm).pointerInput(Unit) { detectTapGestures { close() } }) {
        Visual(vm, song, cover, Modifier.fillMaxSize())
        if (label) Column(Modifier.align(Alignment.BottomStart).padding(28.dp)) {
            Text(song.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 2)
            Text("${vm.viz.style.label}. Swipe to change, tap to close.", style = MaterialTheme.typography.bodyMedium, color = Color(0xCCFFFFFF))
        }
    }
}

@Composable
private fun Knob(label: String, value: Float, range: ClosedFloatingPointRange<Float>, low: String, high: String, steps: Int = 0, set: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Slider(value, set, Modifier.semantics { contentDescription = label }, valueRange = range, steps = steps)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(low, high).forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun VisualSheet(vm: Vm, song: Song, cover: Color?, full: () -> Unit, close: () -> Unit) {
    val v = vm.viz
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Visuals", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton({ close(); full() }) { Text("Full screen") }
            }
            Visual(vm, song, cover, Modifier.padding(vertical = 8.dp).fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).swipeStyles(vm))
            if (!vm.playing) Text("Play a song to see it move.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VizStyle.entries.forEach { s -> FilterChip(v.style == s, { vm.changeViz(v.copy(style = s, on = true)) }, { Text(s.label) }) }
                }
                Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(on = !v.on)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show in the player instead of the cover", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(v.on, { vm.changeViz(v.copy(on = it)) })
                }
            }
            item {
                Text("Colours", Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VizColours.entries.forEach { k ->
                        FilterChip(v.colours == k, { vm.changeViz(v.copy(colours = k)) }, { Text(k.label) }, leadingIcon = {
                            Box(Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(paletteOf(v.copy(colours = k), cover).reversed())))
                        })
                    }
                }
            }
            if (v.colours == VizColours.Mine) item {
                HueBar("Quiet colour", v.hueLow) { vm.changeViz(vm.viz.copy(hueLow = it)) }
                HueBar("Loud colour", v.hueHigh) { vm.changeViz(vm.viz.copy(hueHigh = it)) }
            }
            if (v.style != VizStyle.Wave && v.style != VizStyle.Swirl) item { Knob("Number of bars", v.bars.toFloat(), 8f..64f, "Few, wide", "Many, thin") { vm.changeViz(vm.viz.copy(bars = it.roundToInt())) } }
            item { Knob("Strength", v.gain, 0.5f..1.8f, "Gentle", "Strong") { vm.changeViz(vm.viz.copy(gain = it)) } }
            if (v.style != VizStyle.Wave) item { Knob("Speed", v.fall, 0.5f..4f, "Slow, floating", "Quick, snappy") { vm.changeViz(vm.viz.copy(fall = it)) } }
            if (v.style in listOf(VizStyle.Bars, VizStyle.Mirror, VizStyle.Ring)) item {
                Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(caps = !v.caps)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Falling caps above the bars", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(v.caps, { vm.changeViz(v.copy(caps = it)) })
                }
            }
            item { Knob("Delay for Bluetooth", v.delay, 0f..0.6f, "None", "0.6 seconds") { vm.changeViz(vm.viz.copy(delay = it)) } }
            item { TextButton({ vm.changeViz(Viz(on = v.on, style = v.style)) }, Modifier.padding(horizontal = 12.dp)) { Text("Reset to standard settings") } }
        }
    }
}

@Composable
private fun HueBar(label: String, value: Float, set: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Brush.horizontalGradient((0..12).map { hue(it * 30f) })))
            Slider(value, set, Modifier.semantics { contentDescription = label }, valueRange = 0f..360f, colors = SliderDefaults.colors(activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent))
        }
    }
}
