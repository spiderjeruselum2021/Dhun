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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
    private var calm = 0f
    var kick = 0f
    private var sinceBeat = 1f
    private val history = ArrayDeque<FloatArray>()
    private var sinceRow = 0f
    private var travel = 0f
    private val stars = Array(240) { floatArrayOf(Random.nextFloat() * 2 - 1, Random.nextFloat() * 2 - 1, Random.nextFloat() * 0.95f + 0.05f, Random.nextFloat()) }
    private val drops = ArrayList<FloatArray>() // x, y, speed x, speed y, age, colour
    private val rings = ArrayList<FloatArray>() // x, y, age, strength
    private var plasma: Bitmap? = null
    private var plasmaPx = IntArray(0)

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

        // A beat is the bass rising clearly above its recent average.
        val bass = levels.bass
        sinceBeat += dt
        kick = max(0f, kick - dt * 3)
        val beat = playing && bass > calm + 0.09f && sinceBeat > 0.22f
        if (beat) { kick = 1f; sinceBeat = 0f }
        calm += (bass - calm) * min(1f, dt * 3)
        travel += dt * (0.12f + 1.1f * bass * v.gain)
        when (v.style) {
            VizStyle.Ridges -> {
                sinceRow += dt
                if (sinceRow > 0.055f / (0.5f + v.fall / 2.5f)) { sinceRow = 0f; history.addFirst(levels.bar.copyOf()); while (history.size > 22) history.removeLast() }
            }
            VizStyle.Stars -> for (s in stars) {
                s[2] -= dt * (0.05f + 0.75f * bass * v.gain) * (0.5f + v.fall / 3)
                if (s[2] <= 0.03f) { s[0] = Random.nextFloat() * 2 - 1; s[1] = Random.nextFloat() * 2 - 1; s[2] = 1f; s[3] = Random.nextFloat() }
            }
            VizStyle.Fountain -> {
                for (i in 0 until levels.size) {
                    val l = levels.bar[i]
                    if (l > 0.12f && drops.size < 700 && Random.nextFloat() < l * dt * 60 * 9 / levels.size)
                        drops += floatArrayOf((i + Random.nextFloat()) / levels.size, 1f, (Random.nextFloat() - 0.5f) * 0.12f, -(0.45f + 1.05f * l) * (0.9f + 0.2f * Random.nextFloat()), 0f, l)
                }
                for (d in drops) { d[0] += d[2] * dt; d[1] += d[3] * dt; d[3] += dt * (0.7f + 0.35f * v.fall); d[4] += dt }
                drops.removeAll { it[1] > 1.02f || it[4] > 5 }
            }
            VizStyle.Ripples -> {
                if (beat && rings.size < 16) rings += floatArrayOf(0.5f + (Random.nextFloat() - 0.5f) * 0.6f, 0.5f + (Random.nextFloat() - 0.5f) * 0.6f, 0f, 0.5f + bass)
                for (q in rings) q[2] += dt * (0.25f + 0.2f * v.fall)
                rings.removeAll { it[2] > 1f }
            }
            VizStyle.Plasma -> flow(v, colours)
            else -> {}
        }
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
        for (x in 0 until w) fire[(h - 1) * w + x] = fire[(h - 1) * w + x] * 0.8f + 0.2f * (levels.bar[x * n / w] * 1.25f * (0.6f + 0.4f * Random.nextFloat())).coerceAtMost(1f)
        for (y in 0 until h - 1) for (x in 0 until w) {
            val from = (y + 1) * w + (x + Random.nextInt(-1, 2)).coerceIn(0, w - 1)
            val also = min(h - 1, y + 2) * w + x
            fire[y * w + x] = max(0f, (fire[from] * 0.6f + fire[also] * 0.4f) - Random.nextFloat() * 0.032f)
        }
        val table = IntArray(65) { i -> val t = i / 64f; mix(colours, t).copy(alpha = min(1f, t * 3.2f)).toArgb() }
        for (i in fire.indices) firePx[i] = table[(fire[i] * 64).toInt().coerceIn(0, 64)]
        fireBmp!!.setPixels(firePx, 0, w, 0, 0, w, h)
    }

    /** Slow waves of colour whose pattern bends with the bass and sharpens with the loudness. */
    private fun flow(v: Viz, colours: List<Color>) {
        val w = 56
        val h = 72
        if (plasma == null) { plasma = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); plasmaPx = IntArray(w * h) }
        val table = IntArray(64) { i -> val t = i / 63f; lerp(Color(0xFF080A1C), mix(colours, t), min(1f, 0.15f + t * 1.7f)).toArgb() }
        val p = travel * 2.2f
        val bend = 1f + 0.8f * levels.bass
        val lift = 0.45f + 0.75f * min(1f, levels.loud * 1.8f * v.gain)
        for (y in 0 until h) for (x in 0 until w) {
            val a = x / w.toFloat() * 6f
            val b = y / h.toFloat() * 7.5f
            val q = sin(a * bend + p) + sin(b * 0.9f - p * 0.7f) + sin((a + b) * 0.6f + p * 0.5f) + sin(kotlin.math.hypot(a - 3 + sin(p * 0.3f) * 2, b - 3.7f + cos(p * 0.4f) * 2) * 1.6f * bend - p)
            plasmaPx[y * w + x] = table[((q / 8 + 0.5f) * lift * 63).toInt().coerceIn(0, 63)]
        }
        plasma!!.setPixels(plasmaPx, 0, w, 0, 0, w, h)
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
            VizStyle.Plasma -> plasma?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Low) }
            VizStyle.Blocks -> {
                val cw = w / n
                val rows = (h / cw * 1.35f).toInt().coerceIn(8, 48)
                val ch = h / rows
                for (i in 0 until n) {
                    val lit = (levels.bar[i] * rows * 0.95f).roundToInt()
                    val top = (levels.cap[i] * rows * 0.95f).roundToInt()
                    for (k in 0 until rows) {
                        val c = mix(colours, k / (rows - 1f))
                        val on = k < lit || (v.caps && k == top && top > 0)
                        drawRect(if (on) c else c.copy(alpha = 0.07f), Offset(i * cw + cw * 0.1f, h - (k + 1) * ch + ch * 0.12f), Size(cw * 0.8f, ch * 0.76f))
                    }
                }
            }
            VizStyle.Ridges -> {
                val rows = history.size
                for (k in rows - 1 downTo 0) {
                    val near = 1 - k / 22f
                    val y = h * (0.3f + 0.66f * near * near)
                    val half = w * (0.3f + 0.32f * near)
                    val tall = h * (0.1f + 0.24f * near) * 1.1f
                    val row = history[k]
                    val line = Path()
                    val m = row.size * 2
                    for (i in 0 until m) {
                        // Bass in the middle of the range, treble on the slopes.
                        val b = if (i < row.size) row.size - 1 - i else i - row.size
                        val edge = sin(PI.toFloat() * i / (m - 1))
                        val x = w / 2 - half + 2 * half * i / (m - 1)
                        val yy = y - row[b] * tall * edge
                        if (i == 0) line.moveTo(x, yy) else line.lineTo(x, yy)
                    }
                    val body = Path().apply { addPath(line); lineTo(w / 2 + half, h * 1.1f); lineTo(w / 2 - half, h * 1.1f); close() }
                    drawPath(body, Color(0xFF080A1C))
                    drawPath(line, mix(colours, 1 - near), 0.25f + 0.75f * near, Stroke(max(1.5f, w * 0.005f * near), join = StrokeJoin.Round))
                }
            }
            VizStyle.Stars -> {
                val c = Offset(w / 2, h / 2)
                val spread = max(w, h) * 0.5f
                val streak = 0.02f + 0.07f * levels.bass
                for (s in stars) {
                    val z = s[2]
                    val far = z + streak
                    val a = c + Offset(s[0], s[1]) * (spread * 0.35f / z)
                    val b = c + Offset(s[0], s[1]) * (spread * 0.35f / far)
                    drawLine(mix(colours, 0.35f + 0.65f * s[3]), b, a, (1 - z) * w * 0.009f + 1f, StrokeCap.Round, alpha = (1.15f - z).coerceIn(0.1f, 1f))
                }
            }
            VizStyle.Tunnel -> {
                val count = 16
                for (k in 0 until count) {
                    val d = ((k / count.toFloat() + travel * 0.35f * (0.5f + v.fall / 3)) % 1f)
                    val r = max(w, h) * 0.62f * d * d * (1 + 0.1f * kick)
                    if (r < 3) continue
                    val c = Offset(w / 2 + sin(time * 0.5f) * w * 0.16f * (1 - d), h / 2 + cos(time * 0.4f) * h * 0.13f * (1 - d))
                    val path = Path()
                    val pts = 72
                    for (i in 0..pts) {
                        val a = 2 * PI.toFloat() * i / pts + time * 0.25f + k * 0.12f
                        val b = kotlin.math.abs(i % pts - pts / 2) * (n - 1) / (pts / 2)
                        val rr = r * (0.82f + 0.42f * levels.bar[b])
                        val x = c.x + rr * cos(a); val y = c.y + rr * sin(a)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, mix(colours, d), d.coerceIn(0.08f, 1f), Stroke(1.5f + w * 0.012f * d, join = StrokeJoin.Round))
                }
            }
            VizStyle.Fountain -> for (d in drops) drawCircle(mix(colours, d[5]), w * (0.006f + 0.008f * d[5]), Offset(d[0] * w, d[1] * h), alpha = (1.2f - d[4] * 0.45f).coerceIn(0f, 1f))
            VizStyle.Kaleido -> {
                val c = Offset(w / 2, h / 2)
                val reach = min(w, h) * 0.5f
                val wedges = 10
                for (k in 0 until wedges) for (side in listOf(1f, -1f)) {
                    val base = 2 * PI.toFloat() * k / wedges + time * 0.12f
                    for (j in 0 until 9) {
                        val b = j * (n - 1) / 8
                        val l = levels.bar[b]
                        val r = reach * (0.12f + 0.1f * j) * (0.9f + 0.18f * sin(time * 0.6f + j))
                        val off = side * (0.02f + 0.27f * (0.5f + 0.5f * sin(time * 0.35f * (0.5f + v.fall / 3) + j * 1.3f)))
                        val p = c + Offset(cos(base + off), sin(base + off)) * r
                        val s = reach * (0.012f + 0.1f * l)
                        val turn = base + off + time * 0.5f
                        val shape = Path()
                        val corners = 3 + j % 3
                        for (q in 0 until corners) {
                            val a = turn + 2 * PI.toFloat() * q / corners
                            if (q == 0) shape.moveTo(p.x + s * cos(a), p.y + s * sin(a)) else shape.lineTo(p.x + s * cos(a), p.y + s * sin(a))
                        }
                        shape.close()
                        drawPath(shape, mix(colours, (j / 8f + time * 0.05f) % 1f), 0.3f + 0.6f * l)
                    }
                }
            }
            VizStyle.Ripples -> {
                val big = max(w, h) * 0.55f
                for (q in rings) for (e in 0..2) {
                    val t = q[2] - e * 0.07f
                    if (t > 0) drawCircle(mix(colours, t), big * t, Offset(q[0] * w, q[1] * h), (1 - t) * (0.95f - e * 0.28f), Stroke(1.5f + w * 0.014f * (1 - t) * q[3]))
                }
                val r = min(w, h) * (0.05f + 0.12f * levels.bass * v.gain)
                drawCircle(Brush.radialGradient(listOf(colours[2], colours[1].copy(alpha = 0.5f), Color.Transparent), Offset(w / 2, h / 2), r * 1.8f), r * 1.8f, Offset(w / 2, h / 2))
            }
        }
    }
}

@Composable
fun Visual(song: Song?, cover: Color?, viz: Viz, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val v by rememberUpdatedState(viz)
    val colours by rememberUpdatedState(paletteOf(viz, cover))
    val playing by rememberUpdatedState(isPlaying)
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
    Box(modifier.background(Color(0xFF080A1C)).semantics { contentDescription = "${viz.style.label} moving with the music" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (size.width > 0) shape = size.height / size.width
            if (frame >= 0) with(engine) { paintOn(v, colours) }
        }
        if (viz.style == VizStyle.Ring) BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(minOf(maxWidth, maxHeight) * 0.5f).clip(CircleShape)) { Cover(song, Modifier.fillMaxSize(), 0.dp) }
        }
    }
}

fun nextStyle(v: Viz, by: Int): Viz = v.copy(style = VizStyle.entries[(v.style.ordinal + by).mod(VizStyle.entries.size)])

/** Sideways swipe changes the style. */
fun Modifier.swipeStyles(vm: Vm): Modifier = pointerInput("swipe") {
    var total = 0f
    detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
        // Checked here rather than by removing the gesture, so that touches always keep working.
        if (Shared.vizLocked) Unit else if (total < -90) vm.changeViz(nextStyle(vm.viz, 1)) else if (total > 90) vm.changeViz(nextStyle(vm.viz, -1))
    }) { _, d -> total += d }
}

@Composable
fun FullVisual(vm: Vm, song: Song, cover: Color?, close: () -> Unit) {
    val view = LocalView.current
    // Back is ignored while locked, so a stray swipe from the edge does not close it.
    BackHandler { if (!Shared.vizLocked) close() else vm.message = "Tap the screen, then the lock, to unlock" }
    DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { Shared.vizLocked = false; view.keepScreenOn = false; bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    val locked = Shared.vizLocked
    var shown by remember { mutableIntStateOf(1) } // goes up on every touch, 0 means hidden
    LaunchedEffect(shown, locked, vm.viz.style, song.path) { if (shown > 0) { kotlinx.coroutines.delay(3500); shown = 0 } }
    Box(Modifier.fillMaxSize().background(Color(0xFF080A1C)).swipeStyles(vm).pointerInput("tap") { detectTapGestures { shown = if (shown > 0) 0 else 1 } }) {
        Visual(song, cover, vm.viz, vm.playing, Modifier.fillMaxSize())
        if (shown > 0) {
            Row(Modifier.align(Alignment.TopEnd).padding(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!locked) {
                    Round(Ic.Dice, "Random visual") { vm.changeViz(rollViz(vm.viz, Random)); shown++ }
                    Round(Ic.Unlock, "Lock this visual") { Shared.vizLocked = true; shown++ }
                    Round(Ic.Close, "Close full screen", close)
                } else Round(Ic.Lock, "Unlock") { Shared.vizLocked = false; shown++ }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(28.dp)) {
                Text(song.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 2)
                Text(if (locked) "${vm.viz.style.label} is locked. Tap the lock to change it or close." else "${vm.viz.style.label}. Swipe sideways to change.", style = MaterialTheme.typography.bodyMedium, color = Color(0xCCFFFFFF))
            }
        }
    }
}

@Composable
private fun Round(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) =
    IconBtn(icon, label, Modifier.clip(CircleShape).background(Color(0x99141838)), Color.White, onClick = onClick)

/** Rolls a new look by itself when asked to, unless the current one is locked. */
@Composable
fun VisualChanger(vm: Vm, song: Song) {
    val auto = vm.viz.auto
    val locked = Shared.vizLocked
    var last by remember { mutableStateOf(song.path) }
    LaunchedEffect(song.path) {
        if (song.path != last && auto == VizAuto.Song && !locked) vm.changeViz(rollViz(vm.viz, Random))
        last = song.path
    }
    LaunchedEffect(auto, locked) {
        while (auto == VizAuto.Half && !locked) { kotlinx.coroutines.delay(30_000); if (vm.playing) vm.changeViz(rollViz(vm.viz, Random)) }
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
                TextButton({ vm.changeViz(rollViz(vm.viz, Random)) }) { Icon(Ic.Dice, null, Modifier.size(20.dp)); Text("  Random") }
                TextButton({ close(); full() }) { Text("Full screen") }
            }
            Visual(song, cover, vm.viz, vm.playing, Modifier.padding(vertical = 8.dp).fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).swipeStyles(vm))
            if (!vm.playing) Text("Play a song to see it move.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VizStyle.entries.forEach { s -> FilterChip(v.style == s, { vm.changeViz(v.copy(style = s, on = true)) }, { Text(s.label) }) }
                }
                Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(on = !v.on)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show in the player instead of the cover", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(v.on, { vm.changeViz(v.copy(on = it)) })
                }
            }
            item {
                Text("Colours", Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (v.style !in listOf(VizStyle.Wave, VizStyle.Swirl, VizStyle.Stars, VizStyle.Kaleido, VizStyle.Ripples, VizStyle.Plasma)) item { Knob("Number of bars", v.bars.toFloat(), 8f..64f, "Few, wide", "Many, thin") { vm.changeViz(vm.viz.copy(bars = it.roundToInt())) } }
            item { Knob("Strength", v.gain, 0.5f..1.8f, "Gentle", "Strong") { vm.changeViz(vm.viz.copy(gain = it)) } }
            if (v.style != VizStyle.Wave && v.style != VizStyle.Plasma) item { Knob("Speed", v.fall, 0.5f..4f, "Slow, floating", "Quick, snappy") { vm.changeViz(vm.viz.copy(fall = it)) } }
            if (v.style in listOf(VizStyle.Bars, VizStyle.Mirror, VizStyle.Ring, VizStyle.Blocks)) item {
                Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(caps = !v.caps)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Falling caps above the bars", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(v.caps, { vm.changeViz(v.copy(caps = it)) })
                }
            }
            item {
                Text("Pick a new random look", Modifier.padding(start = 24.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VizAuto.entries.forEach { a -> FilterChip(v.auto == a, { vm.changeViz(v.copy(auto = a)) }, { Text(a.label) }) }
                }
            }
            item { Knob("Delay for Bluetooth", v.delay, 0f..0.6f, "None", "0.6 seconds") { vm.changeViz(vm.viz.copy(delay = it)) } }
            item { TextButton({ vm.changeViz(Viz(on = v.on, style = v.style, auto = v.auto)) }, Modifier.padding(horizontal = 12.dp)) { Text("Reset to standard settings") } }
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
