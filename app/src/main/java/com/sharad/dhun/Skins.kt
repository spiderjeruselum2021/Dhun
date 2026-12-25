package com.sharad.dhun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* The twelve skins of the floating player. Each draws itself; the buttons that don't fit are in a tray under it.
   Android measures floating windows at 320 dp wide, so nothing here may be wider. The ticker asks for the whole width. */

/** The sound as the skins need it: bars, a wave, and how loud each side is. */
class Beat {
    private val spectrum = Spectrum()
    private val head = PlayHead()
    val wave = FloatArray(4096)
    private val side = FloatArray(4096)
    val levels = Levels(24)
    var time = 0f; private set
    /** Seconds of music played, for anything that turns. */
    var spin = 0f; private set
    var left = 0f; private set
    var right = 0f; private set
    /** 1 when the needle is on the record. */
    var arm = 0f; private set
    var hop = 0f; private set
    private var calm = 0f
    var frame by mutableLongStateOf(0L); private set

    fun step(dt: Float, playing: Boolean) {
        time += dt
        var l = 0f; var r = 0f
        if (playing) {
            spin += dt
            val ring = SoundTap.ring
            val end = head.advance(dt, ring.written, ring.rate, SoundTap.BUFFER_SEC + Shared.viz.delay)
            ring.read(wave, end); SoundTap.side.read(side, end)
            spectrum.bars(wave, ring.rate, 1f, levels.target)
            for (i in 2048 until 4096) { val a = wave[i] + side[i]; val b = wave[i] - side[i]; l += a * a; r += b * b }
            l = meter(sqrt(l / 2048)); r = meter(sqrt(r / 2048))
        } else { for (i in wave.indices) wave[i] *= 0.8f; levels.target.fill(0f) }
        levels.step(dt, 1.7f)
        // Meter needles are heavy: they swing over in about a third of a second.
        left += (l - left) * min(1f, dt * 8); right += (r - right) * min(1f, dt * 8)
        arm += ((if (playing) 1f else 0f) - arm) * min(1f, dt * 5)
        val b = levels.bass
        if (b > calm * 1.12f + 0.03f && hop < 0.15f) hop = 1f
        calm += (b - calm) * min(1f, dt * 3); hop = max(0f, hop - dt * 3.2f)
        frame++
    }

    /** A still picture for Settings. */
    fun pose() { for (i in 0 until levels.size) { levels.bar[i] = 0.25f + 0.55f * abs(sin(i * 0.9f + 0.4f)); levels.cap[i] = levels.bar[i] }; for (i in wave.indices) wave[i] = 0.5f * sin(i * 0.09f) * sin(i * 0.013f + 1); left = 0.62f; right = 0.54f; arm = 1f; spin = 0.4f }
}

class Facts(val khz: String, val kbps: Int, val volume: Int, val stereo: Boolean, val hiRes: Boolean, val kind: String)

private fun factsOf(ctx: Context, p: Player?, song: Song): Facts {
    val f = (p as? ExoPlayer)?.audioFormat
    val rate = f?.sampleRate?.takeIf { it > 0 } ?: 44100
    val dur = p?.duration?.takeIf { it > 0 } ?: 0
    val am = ctx.getSystemService(AudioManager::class.java)
    val vol = am?.let { it.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) } ?: 0
    return Facts((rate / 100 / 10f).toString().removeSuffix(".0"), if (dur > 0) (File(song.path).length() * 8 / dur).toInt() else 0, vol, (f?.channelCount ?: 2) > 1, rate > 48000, song.path.substringAfterLast('.', "").uppercase())
}

class Skin(
    val song: Song, val playing: Boolean, val at: Float, val pos: Long, val dur: Long, val beat: Beat, val facts: Facts, val grip: Modifier, val more: Boolean,
    val play: () -> Unit, val prev: () -> Unit, val next: () -> Unit, val tray: () -> Unit, val open: () -> Unit, val still: Boolean = false,
)

/** Colours of the tray under each skin: back, text, lit. */
fun trayOf(k: FloatShape): Triple<Color, Color, Color> = when (k) {
    FloatShape.Metal -> Triple(Color(0xFF23262B), Color(0xFFD5DAE0), Color(0xFF5CFF6A))
    FloatShape.Cassette -> Triple(Color(0xF02B2D34), Color(0xFFF2EAD8), Color(0xFFFF9A3D))
    FloatShape.Terminal -> Triple(Color.Black, Color(0xFF00D938), Color(0xFF00FF41))
    FloatShape.HiFi -> Triple(Color(0xFF3A2415), Color(0xFFF3E4CC), Color(0xFFFFB347))
    FloatShape.Vinyl -> Triple(Color(0xF0181818), Color(0xFFEDEDED), Color(0xFFE8C27A))
    FloatShape.Hud -> Triple(Color(0xF0060A14), Color(0xFFBFF9FF), Color(0xFF00F0FF))
    FloatShape.Handheld -> Triple(Color(0xFFC9C6BC), Color(0xFF26301A), Color(0xFF7A2348))
    FloatShape.Paper -> Triple(Color(0xFFF4EFE3), Color(0xFF1A1916), Color(0xFF1A1916))
    else -> Triple(Color(0xF0191B22), Color(0xFFF1F3F8), Color(0xFFFFFFFF))
}

@Composable
fun rememberBeat(playing: Boolean, still: Boolean): Beat {
    val b = remember { Beat().also { if (still) it.pose() } }
    if (still) return b
    DisposableEffect(Unit) { SoundTap.watchers++; onDispose { SoundTap.watchers-- } }
    LaunchedEffect(playing) {
        var last = 0L
        var rest = 0f
        // Once the music has stopped and everything has settled there is nothing left to draw.
        while (playing || rest < 3f) withFrameNanos { t ->
            if (last == 0L) last = t
            else if (t - last > 14_000_000) { val dt = min(0.1f, (t - last) / 1e9f); last = t; if (!playing) rest += dt; b.step(dt, playing) }
        }
    }
    return b
}

@Composable
fun rememberFacts(p: Player?, song: Song, tick: Any): Facts {
    val ctx = LocalContext.current
    var f by remember { mutableStateOf(factsOf(ctx, p, song)) }
    LaunchedEffect(song.path, tick) { while (true) { f = factsOf(ctx, p, song); delay(1500) } }
    return f
}

@Composable
fun SkinBody(kind: FloatShape, s: Skin) = when (kind) {
    FloatShape.Metal -> Metal(s)
    FloatShape.Cassette -> Cassette(s)
    FloatShape.Terminal -> Terminal(s)
    FloatShape.HiFi -> HiFi(s)
    FloatShape.Glass -> Glass(s)
    FloatShape.Ticker -> Ticker(s)
    FloatShape.Vinyl -> Vinyl(s)
    FloatShape.Accent -> Accent(s)
    FloatShape.Hud -> Hud(s)
    FloatShape.Handheld -> Handheld(s)
    FloatShape.Paper -> Paper(s)
    else -> Invisible(s)
}

// ---------- shared parts ----------

@Composable
private fun Hit(label: String, modifier: Modifier, click: () -> Unit, content: @Composable BoxScope.(Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    Box(modifier.clickable(touch, null, onClickLabel = label, onClick = click).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { content(down) }
}

@Composable
private fun Key(icon: ImageVector, label: String, tint: Color, size: Dp = 40.dp, picture: Dp = 24.dp, lit: Color = tint, click: () -> Unit) =
    Hit(label, Modifier.size(size), click) { down -> Icon(icon, null, Modifier.size(picture), tint = if (down) lit else tint) }

@Composable
private fun ThreeKeys(s: Skin, tint: Color, size: Dp = 40.dp, picture: Dp = 26.dp, lit: Color = tint) {
    Key(Ic.Prev, "Previous song", tint, size, picture, lit, s.prev)
    Key(if (s.playing) Ic.Pause else Ic.Play, if (s.playing) "Pause" else "Play", tint, size, picture * 1.15f, lit, s.play)
    Key(Ic.Next, "Next song", tint, size, picture, lit, s.next)
}

@Composable
private fun More(s: Skin, tint: Color, size: Dp = 36.dp) = Key(Ic.More, if (s.more) "Fewer controls" else "More controls", tint, size, 21.dp, click = s.tray)

private fun words(family: FontFamily, size: Int, colour: Color, weight: FontWeight = FontWeight.Normal, shadow: Shadow? = null) = TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = (size * 1.25f).sp, color = colour, fontWeight = weight, shadow = shadow)

@Composable
private fun Title(s: Skin, style: TextStyle, modifier: Modifier = Modifier) = Text(s.song.title, if (s.still) modifier else modifier.basicMarquee(iterations = Int.MAX_VALUE), style = style, maxLines = 1)

@Composable
private fun Artist(s: Skin, style: TextStyle, modifier: Modifier = Modifier) = Text(s.song.artist, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)

private fun grain(i: Int, j: Int = 0): Float { val x = sin(i * 127.1f + j * 311.7f) * 43758.547f; return x - kotlin.math.floor(x) }

/** Fine horizontal scratches over a sheet of metal. */
private fun DrawScope.brushed(top: Color, bottom: Color, strength: Float) {
    drawRect(Brush.verticalGradient(listOf(top, bottom, top)))
    val step = 1.dp.toPx()
    var y = 0f; var i = 0
    while (y < size.height) {
        val x = grain(i) * size.width * 0.6f; val w = size.width * (0.3f + 0.7f * grain(i, 1))
        drawLine(if (i % 2 == 0) Color.White.copy(alpha = strength * grain(i, 2)) else Color.Black.copy(alpha = strength * grain(i, 3)), Offset(x, y), Offset(x + w, y), step)
        y += step; i++
    }
}

/** Any text as lit dots, so it works for every script. [rows] is how many dots high it is. */
private class DotText(text: String, val rows: Int) {
    val width: Int
    private val xs: IntArray
    private val ys: IntArray
    private var pts = FloatArray(0)

    init {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = rows * 0.86f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        width = paint.measureText(text).roundToInt().coerceIn(1, 1600)
        val b = Bitmap.createBitmap(width, rows, Bitmap.Config.ARGB_8888)
        val m = paint.fontMetrics
        val room = rows / (m.descent - m.ascent)
        if (room < 1) paint.textSize *= room.coerceAtLeast(0.75f)
        android.graphics.Canvas(b).drawText(text, 0f, rows * 0.79f, paint.apply { color = android.graphics.Color.WHITE })
        val px = IntArray(width * rows); b.getPixels(px, 0, width, 0, 0, width, rows); b.recycle()
        val on = px.indices.filter { (px[it] ushr 24) > 105 }
        xs = IntArray(on.size) { on[it] % width }; ys = IntArray(on.size) { on[it] / width }
    }

    /** Scrolls only when the text is wider than the display. */
    fun draw(scope: DrawScope, at: Offset, columns: Int, step: Float, colour: Color, time: Float) {
        val loop = width + 14
        val move = if (width <= columns) 0 else (time * 14).toInt() % loop
        if (pts.size < xs.size * 4) pts = FloatArray(xs.size * 4)
        var n = 0
        for (i in xs.indices) for (turn in 0..1) {
            val x = xs[i] - move + turn * loop
            if (x < 0 || x >= columns || (turn == 1 && width <= columns)) continue
            pts[n++] = at.x + (x + 0.5f) * step; pts[n++] = at.y + (ys[i] + 0.5f) * step
        }
        val p = Paint().apply { color = colour.toArgb(); strokeWidth = step * 0.82f }
        scope.drawContext.canvas.nativeCanvas.drawPoints(pts, 0, n, p)
    }
}

// ---------- the skins ----------

@Composable
private fun Metal(s: Skin) {
    val dots = remember(s.song.title, s.song.artist) { DotText(s.song.title + "   " + s.song.artist, 17) }
    val green = Color(0xFF5CFF6A)
    val edge = RoundedCornerShape(7.dp)
    Column(Modifier.width(318.dp).clip(edge).drawWithCache { onDrawBehind { brushed(Color(0xFF4A4F57), Color(0xFF2A2D33), 0.10f) } }
        .drawWithContent {
            drawContent()
            val w = 2.dp.toPx()
            drawLine(Color(0x99FFFFFF), Offset(0f, w / 2), Offset(size.width, w / 2), w); drawLine(Color(0x55FFFFFF), Offset(w / 2, 0f), Offset(w / 2, size.height), w)
            drawLine(Color(0xAA000000), Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w); drawLine(Color(0x88000000), Offset(size.width - w / 2, 0f), Offset(size.width - w / 2, size.height), w)
        }.padding(9.dp)) {
        Canvas(Modifier.fillMaxWidth().height(74.dp).then(s.grip).clip(RoundedCornerShape(3.dp)).background(Color(0xFF050805)).border(1.dp, Color(0xFF0A0B0C), RoundedCornerShape(3.dp))) {
            s.beat.frame
            val step = 2.1.dp.toPx()
            dots.draw(this, Offset(8.dp.toPx(), 6.dp.toPx()), ((size.width - 16.dp.toPx()) / step).toInt(), step, green, s.beat.time)
            val n = s.beat.levels.size
            val w = (size.width - 16.dp.toPx()) / n
            val h = 20.dp.toPx()
            val cell = h / 7
            for (i in 0 until n) for (k in 0 until 7) {
                val on = s.beat.levels.bar[i] * 7 > k + 0.4f
                drawRect(if (!on) Color(0xFF0F2411) else if (k > 5) Color(0xFFFF5A36) else if (k > 3) Color(0xFFFFC23D) else green, Offset(8.dp.toPx() + i * w, size.height - 6.dp.toPx() - (k + 1) * cell), Size(w * 0.78f, cell * 0.7f))
            }
        }
        // The groove shows how far the song has got.
        Canvas(Modifier.fillMaxWidth().padding(vertical = 7.dp).height(8.dp)) {
            val y = size.height / 2
            drawLine(Color(0xFF111315), Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round)
            drawLine(green, Offset(0f, y), Offset(size.width * s.at, y), 2.dp.toPx(), StrokeCap.Round)
            val k = 14.dp.toPx()
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE6EAEE), Color(0xFF7C838C))), Offset((size.width - k) * s.at, 0f), Size(k, size.height), CornerRadius(2.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            @Composable fun RowScope.block(icon: ImageVector, label: String, part: Float, click: () -> Unit) = Hit(label, Modifier.weight(part).height(38.dp).clip(RoundedCornerShape(4.dp)), click) { down ->
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Brush.verticalGradient(if (down) listOf(Color(0xFF6D747C), Color(0xFF98A0A8)) else listOf(Color(0xFFCDD3D9), Color(0xFF7E868F))))
                    if (!down) { drawRect(Color(0xCCFFFFFF), Offset.Zero, Size(size.width, 1.5.dp.toPx())); drawRect(Color(0x88000000), Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }
                }
                Icon(icon, null, Modifier.size(24.dp), tint = Color(0xFF15181C))
            }
            block(Ic.Prev, "Previous song", 1f, s.prev); block(if (s.playing) Ic.Pause else Ic.Play, if (s.playing) "Pause" else "Play", 1.5f, s.play); block(Ic.Next, "Next song", 1f, s.next)
            Text(time(s.pos), Modifier.width(48.dp), style = words(FontFamily.Monospace, 13, green), textAlign = TextAlign.Center)
            More(s, Color(0xFFD5DAE0), 34.dp)
        }
    }
}

@Composable
private fun Cassette(s: Skin) {
    val cream = Color(0xFFF2EAD8)
    val shell = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    Column(Modifier.width(300.dp)) {
        Box(Modifier.fillMaxWidth().height(182.dp).then(s.grip).clip(shell).background(Brush.linearGradient(listOf(Color(0xD94A4E58), Color(0xD9282A31), Color(0xD93A3D46)))).border(1.5.dp, Color(0x66FFFFFF), shell)) {
            Canvas(Modifier.fillMaxSize()) {
                val u = 1.dp.toPx()
                // Screws and the thick part at the bottom
                for (x in listOf(11f, 289f)) for (y in listOf(11f, 171f)) { drawCircle(Color(0xFF14151A), 4 * u, Offset(x * u, y * u)); drawLine(Color(0xFF7A7F8A), Offset((x - 2.5f) * u, y * u), Offset((x + 2.5f) * u, y * u), u) }
                drawPath(Path().apply { moveTo(66 * u, 182 * u); lineTo(74 * u, 152 * u); lineTo(226 * u, 152 * u); lineTo(234 * u, 182 * u); close() }, Color(0x55000000))
                for (x in listOf(98f, 202f)) drawCircle(Color(0xFF101116), 5 * u, Offset(x * u, 169 * u))
                drawRect(Color(0xFF101116), Offset(142 * u, 163 * u), Size(16 * u, 11 * u))
                // The paper label, with two stripes
                drawRoundRect(cream, Offset(20 * u, 14 * u), Size(260 * u, 132 * u), CornerRadius(6 * u))
                drawRect(Color(0xFFE4572E), Offset(20 * u, 50 * u), Size(260 * u, 7 * u)); drawRect(Color(0xFFF3A712), Offset(20 * u, 59 * u), Size(260 * u, 7 * u))
                // The window
                drawRoundRect(Color(0xFF17181D), Offset(62 * u, 74 * u), Size(176 * u, 60 * u), CornerRadius(30 * u))
            }
            Canvas(Modifier.padding(start = 64.dp, top = 76.dp).size(172.dp, 56.dp).clip(RoundedCornerShape(28.dp))) {
                s.beat.frame
                val u = 1.dp.toPx()
                val hub = 13f; val full = 46f
                val (a, b) = reels(s.at, hub + 2, full)
                val y = size.height / 2
                fun reel(x: Float, r: Float, turn: Float) {
                    drawCircle(Color(0xFF3B2A20), r * u, Offset(x, y)); drawCircle(Color(0x33FFFFFF), r * u, Offset(x, y), style = Stroke(u)); drawCircle(Color(0x22FFFFFF), (r * 0.8f) * u, Offset(x, y), style = Stroke(u * 0.7f))
                    drawCircle(cream, hub * u, Offset(x, y)); drawCircle(Color(0xFF17181D), 8 * u, Offset(x, y))
                    rotate(turn, Offset(x, y)) { for (k in 0 until 6) rotate(k * 60f, Offset(x, y)) { drawRect(cream, Offset(x - 1.3f * u, y - 9 * u), Size(2.6f * u, 4.5f * u)) } }
                }
                // The fuller a reel is, the slower it turns.
                reel(28 * u, a, -s.beat.spin * 3600 / a); reel(size.width - 28 * u, b, -s.beat.spin * 3600 / b)
                drawRect(Brush.linearGradient(listOf(Color(0x44FFFFFF), Color.Transparent, Color(0x18FFFFFF))))
            }
            Column(Modifier.padding(start = 30.dp, end = 30.dp, top = 15.dp)) { Title(s, words(SlabType, 16, Color(0xFF22201C), FontWeight.SemiBold)); Artist(s, words(SlabType, 11, Color(0xFF5B544A))) }
        }
        Row(Modifier.padding(top = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            @Composable fun RowScope.piano(icon: ImageVector, label: String, held: Boolean, click: () -> Unit) = Hit(label, Modifier.weight(1f).height(40.dp).padding(top = if (held) 4.dp else 0.dp).clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)).background(Brush.verticalGradient(listOf(Color(0xFF17181D), Color(0xFF474B55)))), click) { down -> Icon(icon, null, Modifier.size(22.dp), tint = if (held || down) Color(0xFFFF9A3D) else cream) }
            piano(Ic.Prev, "Previous song", false, s.prev); piano(if (s.playing) Ic.Pause else Ic.Play, if (s.playing) "Pause" else "Play", s.playing, s.play); piano(Ic.Next, "Next song", false, s.next); piano(Ic.More, if (s.more) "Fewer controls" else "More controls", s.more, s.tray)
        }
    }
}

@Composable
private fun Terminal(s: Skin) {
    val g = Color(0xFF00FF41)
    val t = words(FontFamily.Monospace, 13, g)
    val cells = 22
    val done = (s.at * cells).roundToInt()
    Column(Modifier.width(312.dp).clip(RoundedCornerShape(3.dp)).background(Color.Black).border(1.dp, Color(0xFF0B5C1E), RoundedCornerShape(3.dp))
        .drawWithContent { drawContent(); val h = 3.dp.toPx(); var y = 0f; while (y < size.height) { drawRect(Color(0x4D000000), Offset(0f, y), Size(size.width, h / 2)); y += h } }.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxWidth().then(s.grip)) {
            Row { Text("> ", style = t); Title(s, t.copy(fontWeight = FontWeight.Bold)) }
            Artist(s, t.copy(color = g.copy(alpha = 0.72f)), Modifier.padding(start = 16.dp))
            Canvas(Modifier.padding(vertical = 7.dp).fillMaxWidth().height(34.dp)) {
                s.beat.frame
                val n = s.beat.levels.size; val w = size.width / n; val rows = 6; val h = size.height / rows
                for (i in 0 until n) for (k in 0 until rows) if (s.beat.levels.bar[i] * rows > k + 0.35f || k == 0) drawRect(g.copy(alpha = if (k == 0 && s.beat.levels.bar[i] < 0.06f) 0.3f else 1f), Offset(i * w, size.height - (k + 1) * h), Size(w - 2.dp.toPx(), h - 1.5.dp.toPx()))
            }
            Text("[" + "|".repeat(done) + "-".repeat(cells - done) + "] " + time(s.pos), style = t, maxLines = 1, softWrap = false)
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun word(w: String, label: String, click: () -> Unit) = Hit(label, Modifier.height(38.dp), click) { down -> Text(w, Modifier.background(if (down) g else Color.Transparent), style = t.copy(color = if (down) Color.Black else g)) }
            word("[prev]", "Previous song", s.prev); word(if (s.playing) "[pause]" else "[play]", if (s.playing) "Pause" else "Play", s.play); word("[next]", "Next song", s.next); word(if (s.more) "[less]" else "[more]", if (s.more) "Fewer controls" else "More controls", s.tray)
        }
    }
}

@Composable
private fun HiFi(s: Skin) {
    val ink = Color(0xFF2B2A28)
    @Composable fun wood() = Canvas(Modifier.width(13.dp).fillMaxHeight()) {
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF6E3F1E), Color(0xFF8E5429), Color(0xFF5A3216))))
        for (i in 0 until 9) { val p = Path(); val x = size.width * (i + grain(i)) / 9; p.moveTo(x, 0f); for (k in 1..8) p.lineTo(x + sin(k * 1.1f + i) * 1.6.dp.toPx(), size.height * k / 8); drawPath(p, Color(0xFF3B1F0C).copy(alpha = 0.25f + 0.4f * grain(i, 4)), style = Stroke(0.8.dp.toPx())) }
    }
    Row(Modifier.width(318.dp).height(IntrinsicSize.Min).clip(RoundedCornerShape(5.dp))) {
        wood()
        Column(Modifier.weight(1f).drawWithCache { onDrawBehind { brushed(Color(0xFFE2DED6), Color(0xFFBDB8AE), 0.16f) } }.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(Modifier.fillMaxWidth().then(s.grip), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                for (side in 0..1) Canvas(Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(4.dp)).border(2.dp, Color(0xFF55524C), RoundedCornerShape(4.dp))) {
                    s.beat.frame
                    val lit = if (s.playing || s.still) 1f else 0.55f
                    drawRect(Brush.radialGradient(listOf(lerp(Color(0xFF4A2A08), Color(0xFFFFD98C), lit), lerp(Color(0xFF2A1804), Color(0xFFE08A1E), lit)), Offset(size.width / 2, size.height), size.width * 0.8f))
                    val u = 1.dp.toPx()
                    val o = Offset(size.width / 2, size.height + 22 * u)
                    val r = size.height + 4 * u
                    fun spot(v: Float, q: Float): Offset { val a = (-128 + 76 * v) * PI.toFloat() / 180; return Offset(o.x + cos(a) * q, o.y + sin(a) * q) }
                    for (k in 0..10) drawLine(if (k >= 8) Color(0xFFB3150A) else ink, spot(k / 10f, r), spot(k / 10f, r - (if (k % 2 == 0) 8 else 5) * u), (if (k >= 8) 2.2f else 1.2f) * u)
                    drawArc(Color(0xFFB3150A), -128 + 76 * 0.76f, 76 * 0.24f, false, Offset(o.x - r, o.y - r), Size(r * 2, r * 2), style = Stroke(2 * u))
                    drawLine(Color(0xFF14110C), o, spot(if (side == 0) s.beat.left else s.beat.right, r - 3 * u), 1.6f * u, StrokeCap.Round)
                    drawRect(Color(0xFF55524C), Offset(size.width / 2 - 14 * u, size.height - 5 * u), Size(28 * u, 5 * u))
                    drawContext.canvas.nativeCanvas.drawText(if (side == 0) "L" else "R", 8 * u, size.height - 9 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11 * u; color = ink.toArgb(); typeface = Typeface.DEFAULT_BOLD })
                }
            }
            Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).then(s.grip)) { Title(s, words(SlabType, 15, ink, FontWeight.SemiBold)); Artist(s, words(SlabType, 11, Color(0xFF5C584F))) }
                val on = s.facts.stereo || s.facts.hiRes
                Canvas(Modifier.padding(start = 8.dp, end = 4.dp).size(9.dp)) { if (on) drawCircle(Color(0x55FF2A1A), size.minDimension * 0.9f); drawCircle(if (on) Color(0xFFFF2A1A) else Color(0xFF5A1C16), size.minDimension * 0.4f) }
                Text(if (s.facts.hiRes) "Hi-Res" else "Stereo", style = words(SlabType, 11, ink))
            }
            Canvas(Modifier.fillMaxWidth().padding(top = 7.dp).height(4.dp)) { drawRoundRect(Color(0xFF8D887D), size = size, cornerRadius = CornerRadius(size.height)); drawRoundRect(Color(0xFFB3150A), size = Size(size.width * s.at, size.height), cornerRadius = CornerRadius(size.height)) }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                @Composable fun knob(icon: ImageVector, label: String, click: () -> Unit) = Hit(label, Modifier.size(42.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFF7F5F0), Color(0xFF8E897F)))).border(1.dp, Color(0xFF6C685F), CircleShape), click) { down -> Icon(icon, null, Modifier.size(23.dp), tint = if (down) Color(0xFFB3150A) else ink) }
                knob(Ic.Prev, "Previous song", s.prev); knob(if (s.playing) Ic.Pause else Ic.Play, if (s.playing) "Pause" else "Play", s.play); knob(Ic.Next, "Next song", s.next); knob(Ic.More, if (s.more) "Fewer controls" else "More controls", s.tray)
            }
        }
        wood()
    }
}

@Composable
private fun Glass(s: Skin) {
    val pill = RoundedCornerShape(30.dp)
    val rest = Color(0xA6FFFFFF)
    Box(Modifier.width(318.dp).height(60.dp).clip(pill)) {
        // Android doesn't let floating windows blur the app behind them, so the frost is made from the cover.
        Box(Modifier.matchParentSize().graphicsLayer { alpha = 0.5f; scaleX = 1.3f; scaleY = 1.3f }.blur(28.dp)) { Cover(s.song, Modifier.requiredSize(336.dp).align(Alignment.Center), 0.dp) }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x8C5A6270), Color(0xA6262A33)))).border(0.8.dp, Brush.verticalGradient(listOf(Color(0xB3FFFFFF), Color(0x26FFFFFF))), pill))
        Row(Modifier.fillMaxSize().padding(start = 9.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).fillMaxHeight().then(s.grip), verticalAlignment = Alignment.CenterVertically) {
                Cover(s.song, Modifier.size(42.dp).clip(RoundedCornerShape(21.dp)), 0.dp)
                Column(Modifier.padding(start = 10.dp, end = 4.dp)) { Title(s, words(FontFamily.SansSerif, 14, Color.White, FontWeight.Medium)); Artist(s, words(FontFamily.SansSerif, 12, Color(0xCCFFFFFF))) }
            }
            ThreeKeys(s, rest, 36.dp, 22.dp, Color.White); More(s, rest, 30.dp)
        }
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 26.dp).fillMaxWidth(s.at).height(1.5.dp).background(Color(0xE6FFFFFF)))
    }
}

@Composable
private fun Ticker(s: Skin) {
    Box((if (s.still) Modifier.width(332.dp) else Modifier.fillMaxWidth()).height(28.dp).background(Color(0xF2101216))) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight().then(s.grip).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                Text(s.song.title + "   " + s.song.artist, if (s.still) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE, spacing = androidx.compose.foundation.MarqueeSpacing(60.dp)), style = words(FontFamily.SansSerif, 13, Color(0xFFF1F3F8)), maxLines = 1)
            }
            @Composable fun slim(i: ImageVector, l: String, click: () -> Unit) = Hit(l, Modifier.width(40.dp).fillMaxHeight(), click) { down -> Icon(i, null, Modifier.size(18.dp), tint = if (down) Color.White else Color(0xCCFFFFFF)) }
            slim(Ic.Prev, "Previous song", s.prev); slim(if (s.playing) Ic.Pause else Ic.Play, if (s.playing) "Pause" else "Play", s.play); slim(Ic.Next, "Next song", s.next); slim(Ic.More, if (s.more) "Fewer controls" else "More controls", s.tray)
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(s.at).height(2.dp).background(Color(0xFFFFC23D)))
    }
}

@Composable
private fun Vinyl(s: Skin) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(212.dp, 196.dp)) {
            Box(Modifier.size(196.dp).then(s.grip).clip(CircleShape)) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    drawCircle(Color(0xFF101011), r)
                    for (k in 0 until 26) drawCircle(Color.White, r * (0.44f + 0.021f * k), alpha = if (k % 6 == 0) 0.13f else 0.05f, style = Stroke(0.8.dp.toPx()))
                }
                // The shine turns a little with the record, because no record is perfectly flat.
                Canvas(Modifier.fillMaxSize().graphicsLayer { s.beat.frame; rotationZ = 6 * sin(s.beat.spin * 3.49f) }) {
                    for (k in 0 until 9) for (from in listOf(-52f, 128f)) drawArc(Color.White, from + k * 1.9f, 34f - k * 3.8f, true, alpha = 0.022f)
                }
                Hit(if (s.playing) "Pause" else "Play", Modifier.align(Alignment.Center).size(78.dp).graphicsLayer { s.beat.frame; rotationZ = (s.beat.spin * 200f) % 360f }.clip(CircleShape), s.play) { Cover(s.song, Modifier.fillMaxSize(), 0.dp) }
                Box(Modifier.align(Alignment.Center).size(8.dp).clip(CircleShape).background(Color(0xFFD8D8D8)))
            }
            Canvas(Modifier.fillMaxSize()) {
                s.beat.frame
                val u = 1.dp.toPx()
                val pivot = Offset(196 * u, 20 * u)
                // Parked at the side when paused. While playing it creeps inwards with the song.
                rotate(-5f + s.beat.arm * (21f + 17f * s.at), pivot) {
                    val end = Offset(pivot.x, pivot.y + 128 * u)
                    drawLine(Color(0x55000000), pivot + Offset(3 * u, 3 * u), end + Offset(3 * u, 3 * u), 4 * u, StrokeCap.Round)
                    drawLine(Color(0xFFD9DCE1), pivot, end, 3.4f * u, StrokeCap.Round)
                    drawRoundRect(Color(0xFFE8C27A), Offset(end.x - 5 * u, end.y - 4 * u), Size(10 * u, 20 * u), CornerRadius(2 * u))
                    drawLine(Color(0xFFB9BDC4), pivot, pivot + Offset(0f, -14 * u), 8 * u)
                }
                drawCircle(Color(0xFF3A3C40), 11 * u, pivot); drawCircle(Color(0xFFD9DCE1), 6 * u, pivot)
            }
        }
        Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(20.dp)).background(Color(0x99141414)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Key(Ic.Prev, "Previous song", Color.White, 38.dp, 21.dp, click = s.prev)
            Title(s, words(FontFamily.SansSerif, 12, Color.White), Modifier.width(92.dp).then(s.grip))
            Key(Ic.Next, "Next song", Color.White, 38.dp, 21.dp, click = s.next); More(s, Color.White, 34.dp)
        }
    }
}

/** Two colours from the cover: one deep enough for white text, and one bright enough to glow. */
@Composable
private fun rememberCoverColours(song: Song): Pair<Color, Color> {
    val ctx = LocalContext.current
    var c by remember { mutableStateOf(Color(0xFF3A3F9E) to Color(0xFFFFC23D)) }
    LaunchedEffect(song.path) {
        val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(song.art).size(120).allowHardware(false).build())
        c = (r as? SuccessResult)?.let { ok ->
            withContext(Dispatchers.Default) {
                val p = Palette.from(ok.drawable.toBitmap()).generate()
                val main = Color((p.dominantSwatch ?: p.vibrantSwatch)?.rgb ?: 0xFF3A3F9E.toInt())
                val glow = Color((p.lightVibrantSwatch ?: p.vibrantSwatch ?: p.lightMutedSwatch ?: p.dominantSwatch)?.rgb ?: 0xFFFFC23D.toInt())
                fun dark(x: Color): Color { var y = x; while (contrast(y.toArgb(), -1) < 5.0) y = lerp(y, Color.Black, 0.12f); return y }
                fun light(x: Color): Color { var y = x; while (contrast(y.toArgb(), 0xFF101010.toInt()) < 8.0) y = lerp(y, Color.White, 0.12f); return y }
                dark(main) to light(glow)
            }
        } ?: hsl((song.title.hashCode() and 0xffff) % 360f, 0.55f, 0.28f).let { Color(it) to lerp(Color(it), Color.White, 0.72f) }
    }
    return c
}

@Composable
private fun Accent(s: Skin) {
    val (deep, glow) = rememberCoverColours(s.song)
    val a by androidx.compose.animation.animateColorAsState(deep, label = "deep")
    val b by androidx.compose.animation.animateColorAsState(glow, label = "glow")
    Column(Modifier.width(212.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(lerp(a, b, 0.22f), a, lerp(a, Color.Black, 0.45f)))).padding(14.dp)) {
        Box(Modifier.fillMaxWidth().then(s.grip)) { Box(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(RoundedCornerShape(10.dp))) { Cover(s.song, Modifier.fillMaxWidth().wrapContentHeight(Alignment.CenterVertically, unbounded = true), 0.dp) } }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).then(s.grip)) { Title(s, words(AnekType, 17, Color.White, FontWeight.SemiBold)); Artist(s, words(AnekType, 13, Color(0xD9FFFFFF))) }
            More(s, Color.White, 32.dp)
        }
        Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(Color(0x40FFFFFF))) { Box(Modifier.fillMaxWidth(s.at).fillMaxHeight().background(b)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Key(Ic.Prev, "Previous song", Color.White, 44.dp, 28.dp, b, s.prev)
            Hit(if (s.playing) "Pause" else "Play", Modifier.size(58.dp), s.play) {
                Canvas(Modifier.fillMaxSize()) { s.beat.frame; val r = size.minDimension / 2; drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.35f + 0.6f * s.beat.levels.bass.coerceIn(0f, 1f)), Color.Transparent), radius = r * 1.35f), r * 1.35f); drawCircle(b, r * 0.8f) }
                Icon(if (s.playing) Ic.Pause else Ic.Play, null, Modifier.size(28.dp), tint = Color(0xFF101010))
            }
            Key(Ic.Next, "Next song", Color.White, 44.dp, 28.dp, b, s.next)
        }
    }
}

@Composable
private fun Hud(s: Skin) {
    val cyan = Color(0xFF00F0FF); val pink = Color(0xFFFF2BA6)
    val cut: Shape = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp, topEnd = 4.dp, bottomStart = 4.dp)
    Column(Modifier.width(318.dp).clip(cut).background(Color(0xE6060A14)).border(1.2.dp, Brush.linearGradient(listOf(cyan, pink)), cut).drawBehind {
        val g = 16.dp.toPx(); var x = g; while (x < size.width) { drawLine(cyan.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f); x += g }
        var y = g; while (y < size.height) { drawLine(cyan.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f); y += g }
        val u = 1.dp.toPx(); drawLine(pink, Offset(size.width - 70 * u, 3 * u), Offset(size.width - 14 * u, 3 * u), 3 * u); drawLine(cyan, Offset(14 * u, size.height - 3 * u), Offset(48 * u, size.height - 3 * u), 3 * u)
    }.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxWidth().then(s.grip)) {
            Title(s, words(CyberType, 17, Color.White, FontWeight.SemiBold)); Artist(s, words(CyberType, 12, cyan))
            Text("${s.facts.khz}kHz // ${if (s.facts.kbps > 0) "${s.facts.kbps}kbps // " else ""}VOL ${s.facts.volume}%${if (s.facts.kind.isEmpty()) "" else " // ${s.facts.kind}"}", Modifier.padding(top = 3.dp), style = words(FontFamily.Monospace, 10, pink), maxLines = 1, softWrap = false)
            Canvas(Modifier.padding(vertical = 5.dp).fillMaxWidth().height(40.dp)) {
                s.beat.frame
                val n = 74
                val from = waveStart(s.beat.wave, 1200)
                val p = Path()
                for (i in 0..n) { val v = s.beat.wave[(from + i * 22).coerceAtMost(4095)].coerceIn(-1f, 1f); val y = size.height / 2 - v * size.height * 0.62f; if (i == 0) p.moveTo(0f, y) else p.lineTo(size.width * i / n, y.coerceIn(0f, size.height)) }
                drawLine(cyan.copy(alpha = 0.25f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1f)
                translate(1.8.dp.toPx(), 0f) { drawPath(p, pink.copy(alpha = 0.75f), style = Stroke(1.2.dp.toPx())) }
                drawPath(p, cyan, style = Stroke(1.6.dp.toPx()))
            }
            Canvas(Modifier.fillMaxWidth().height(5.dp)) { val n = 40; val w = size.width / n; for (i in 0 until n) drawRect(if (i < s.at * n) cyan else cyan.copy(alpha = 0.18f), Offset(i * w, 0f), Size(w * 0.7f, size.height)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val c = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
            @Composable fun RowScope.cell(icon: ImageVector, label: String, tone: Color, click: () -> Unit) = Hit(label, Modifier.weight(1f).height(36.dp).clip(c).border(1.dp, tone, c), click) { down -> Box(Modifier.fillMaxSize().background(if (down) tone.copy(alpha = 0.5f) else tone.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(21.dp), tint = tone) } }
            cell(Ic.Prev, "Previous song", cyan, s.prev); cell(if (s.playing) Ic.Pause else Ic.Play, if (s.playing) "Pause" else "Play", pink, s.play); cell(Ic.Next, "Next song", cyan, s.next); cell(Ic.More, if (s.more) "Fewer controls" else "More controls", cyan, s.tray)
        }
    }
}

// A little creature of Dhun's own: a walking speaker. Standing, and with its arms up.
private val critter = listOf(
    listOf("..######..", ".########.", ".##.##.##.", ".########.", "####..####", "###.##.###", ".##.##.##.", ".###..###.", ".########.", "..##..##..", ".###..###."),
    listOf("#.######.#", "##########", ".##.##.##.", ".########.", ".###..###.", ".##.##.##.", ".##.##.##.", ".###..###.", ".########.", ".##....##.", "###....###"),
)
private val pixPrev = listOf("#....#", "#..###", "######", "######", "#..###", "#....#")
private val pixPlay = listOf("##....", "####..", "######", "######", "####..", "##....")
private val pixPause = listOf("##..##", "##..##", "##..##", "##..##", "##..##", "##..##")
private val pixMore = listOf("......", "......", "##..##", "##..##", "......", "......")

private fun DrawScope.pixels(rows: List<String>, at: Offset, step: Float, colour: Color, flip: Boolean = false) {
    rows.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c == '#') drawRect(colour, Offset(at.x + (if (flip) row.length - 1 - x else x) * step, at.y + y * step), Size(step + 0.5f, step + 0.5f)) } }
}

@Composable
private fun Handheld(s: Skin) {
    val dark = Color(0xFF26301A); val soft = Color(0xFF6F7F3A); val lcd = Color(0xFFA3B35A)
    val dots = remember(s.song.title, s.song.artist) { DotText(s.song.title + "   " + s.song.artist, 16) }
    Column(Modifier.width(236.dp).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 34.dp)).background(Brush.verticalGradient(listOf(Color(0xFFD9D6CC), Color(0xFFB9B5A9)))).padding(13.dp)) {
        Box(Modifier.fillMaxWidth().then(s.grip).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 20.dp)).background(Color(0xFF55525E)).padding(9.dp)) {
            Canvas(Modifier.fillMaxWidth().height(112.dp).background(lcd)) {
                s.beat.frame
                val step = 2.dp.toPx()
                val cols = (size.width / step).toInt()
                dots.draw(this, Offset(3 * step, 2 * step), cols - 6, step, dark, s.beat.time)
                val floor = size.height - 5 * step
                // Pixel equaliser on the right, the creature hopping to the beat on the left
                val lift = (4 * s.beat.hop * (2 - s.beat.hop) * 2).roundToInt()
                val up = s.playing && (lift > 1 || (s.beat.time * 2).toInt() % 2 == 0)
                pixels(critter[if (up) 1 else 0], Offset(5 * step, floor - (11 * 2 + lift) * step), step * 2, dark)
                val x0 = 33 * step
                for (i in 0 until 9) { val l = (s.beat.levels.bar[(i * 24 / 9)] * 9).roundToInt(); for (k in 0 until 9) drawRect(if (k < l || k == 0) dark else soft.copy(alpha = 0.25f), Offset(x0 + i * 6 * step, floor - (k + 1) * 3 * step), Size(5 * step, 2 * step)) }
                val len = cols - 6
                for (i in 0 until len) drawRect(if (i < s.at * len) dark else soft.copy(alpha = 0.45f), Offset((3 + i) * step, size.height - 3 * step), Size(step * 0.9f, step * 1.4f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun pad(rows: List<String>, label: String, colour: Color, flip: Boolean = false, click: () -> Unit) = Hit(label, Modifier.size(46.dp, 42.dp), click) { down ->
                Canvas(Modifier.fillMaxSize()) {
                    val u = size.height / 14; val y = if (down) u else 0f
                    val w = size.width / u
                    // A square with its corners stepped off, and a darker edge below
                    if (!down) { drawRect(lerp(colour, Color.Black, 0.45f), Offset(u, 2 * u), Size((w - 2) * u, 12 * u)); drawRect(lerp(colour, Color.Black, 0.45f), Offset(0f, 3 * u), Size(w * u, 10 * u)) }
                    drawRect(colour, Offset(u, y), Size((w - 2) * u, 12 * u)); drawRect(colour, Offset(0f, y + u), Size(w * u, 10 * u))
                    pixels(rows, Offset(size.width / 2 - 3 * u, y + 3 * u), u, Color(0xFFF1EDE1), flip)
                }
            }
            val plum = Color(0xFF7A2348); val slate = Color(0xFF3E4152)
            pad(pixPrev, "Previous song", slate, click = s.prev); pad(if (s.playing) pixPause else pixPlay, if (s.playing) "Pause" else "Play", plum, click = s.play); pad(pixPrev, "Next song", slate, true, s.next); pad(pixMore, if (s.more) "Fewer controls" else "More controls", slate, click = s.tray)
        }
    }
}

@Composable
private fun Paper(s: Skin) {
    val ink = Color(0xFF1A1916)
    Column(Modifier.width(306.dp).drawWithCache {
        onDrawBehind {
            drawRect(Color(0xFFF4EFE3))
            val u = 1.dp.toPx()
            for (i in 0 until 420) drawCircle(if (i % 3 == 0) Color(0xFFFFFFFF) else Color(0xFF8A7F68), u * (0.3f + 0.5f * grain(i, 1)), Offset(grain(i, 2) * size.width, grain(i, 3) * size.height), alpha = 0.16f)
            drawRect(Color(0xFFCFC7B4), style = Stroke(u))
        }
    }.padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 8.dp)) {
        Column(Modifier.fillMaxWidth().padding(end = 8.dp).then(s.grip)) {
            Title(s, words(FontFamily.Serif, 20, ink)); Artist(s, words(FontFamily.Serif, 14, Color(0xFF5A564C)), Modifier.padding(top = 1.dp))
            Canvas(Modifier.padding(top = 12.dp).fillMaxWidth().height(5.dp)) { val y = size.height / 2; drawLine(Color(0xFFB8AF9B), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); drawLine(ink, Offset(0f, y), Offset(size.width * s.at, y), 2.dp.toPx()) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(time(s.pos) + " of " + time(s.dur), Modifier.weight(1f), style = words(FontFamily.Serif, 13, Color(0xFF5A564C)))
            ThreeKeys(s, ink, 40.dp, 23.dp); More(s, ink, 34.dp)
        }
    }
}

@Composable
private fun Invisible(s: Skin) {
    var shown by remember { mutableIntStateOf(if (s.still) 0 else 1) }
    LaunchedEffect(shown, s.more, s.playing) { if (shown > 0 && !s.more) { delay(4000); shown = 0 } }
    val on = shown > 0 || s.more
    val shade = Shadow(Color.Black, Offset(0f, 2f), 14f)
    Box(Modifier.width(290.dp)) {
        androidx.compose.animation.AnimatedVisibility(on, Modifier.matchParentSize(), fadeIn(), fadeOut()) { Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Color(0xB3141720)).border(0.8.dp, Color(0x40FFFFFF), RoundedCornerShape(16.dp))) }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            // Touching the words brings the buttons in; touching them again opens Dhun.
            Column(Modifier.fillMaxWidth().then(s.grip)) { Title(s, words(AnekType, 22, Color.White, FontWeight.SemiBold, shade)); Artist(s, words(AnekType, 15, Color(0xF2FFFFFF), shadow = shade)) }
            androidx.compose.animation.AnimatedVisibility(on, enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { ThreeKeys(s, Color.White, 44.dp, 26.dp); Key(Ic.Open, "Open Dhun", Color.White, 44.dp, 22.dp, click = s.open); More(s, Color.White, 44.dp) }
            }
        }
    }
    // A tap on the words is reported here by the floating window.
    LaunchedEffect(Shared.floatTaps) { if (Shared.floatTaps > 0) shown++ }
}

/** Real skins, shrunk, for choosing one in Settings. */
@Composable
fun SkinChooser(modifier: Modifier = Modifier) {
    val c = androidx.compose.material3.MaterialTheme.colorScheme
    val beat = rememberBeat(playing = false, still = true)
    val song = remember { Song("", "Song title", "Artist", "") }
    val facts = remember { Facts("44.1", 320, 75, true, false, "MP3") }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FloatShape.entries.filter { it.skin && Shared.onlySkin.let { o -> o == null || it.name in o } }.forEach { k ->
            val on = Shared.shape == k && !Shared.shapeSurprise
            val pick = { Shared.changeSurprise(false); Shared.changeShape(k) }
            Column(Modifier.width(175.dp).clip(soft(12.dp)).background(if (on) c.secondaryContainer else Color.Transparent).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(96.dp).clip(soft(9.dp)).background(Brush.linearGradient(listOf(Color(0xFF4C6A92), Color(0xFF8A5A83)))), contentAlignment = Alignment.Center) {
                    val none = {}
                    val s = Skin(song, true, 0.4f, 96_000, 240_000, beat, facts, Modifier, false, none, none, none, none, none, still = true)
                    Box(Modifier.shrink(155.dp, 86.dp)) { SkinBody(k, s) }
                    // Covers the picture, so its buttons can't be pressed by mistake.
                    Box(Modifier.matchParentSize().clickable(onClickLabel = "Use ${k.label}", onClick = pick))
                }
                Text(k.label, Modifier.clickable(onClick = pick).padding(vertical = 4.dp), style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = if (on) c.onSecondaryContainer else c.onSurface, maxLines = 1)
            }
        }
    }
}

/** Lays something out at its full size, then scales it down to fit. */
private fun Modifier.shrink(w: Dp, h: Dp) = layout { m, _ ->
    val p = m.measure(Constraints())
    val k = minOf(w.toPx() / p.width, h.toPx() / p.height, 1f)
    val a = (p.width * k).roundToInt(); val b = (p.height * k).roundToInt()
    layout(a, b) { p.placeWithLayer(0, 0) { scaleX = k; scaleY = k; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) } }
}
