package com.sharad.dhun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* The twelve skins of the floating player. Each draws itself; the buttons that don't fit are in a tray under it.
   Android measures floating windows at 320 dp wide, so nothing here may be wider. The ticker asks for the whole width.

   What never changes (metal, wood, glass, grooves) is painted once into a picture with [painted]. What moves sits in a layer of its own
   with [live], so a frame redraws only that part. Nothing should create brushes or paths for every frame. */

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

    /** [hear] is false for skins that only need something to turn, which saves working out the spectrum. */
    fun step(dt: Float, playing: Boolean, hear: Boolean) {
        time += dt
        if (playing) spin += dt
        arm += ((if (playing) 1f else 0f) - arm) * min(1f, dt * 5)
        if (hear) listen(dt, playing)
        frame++
    }

    private fun listen(dt: Float, playing: Boolean) {
        var l = 0f; var r = 0f
        if (playing) {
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
        val b = levels.bass
        if (b > calm * 1.12f + 0.03f && hop < 0.15f) hop = 1f
        calm += (b - calm) * min(1f, dt * 3); hop = max(0f, hop - dt * 3.2f)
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
    return Facts((rate / 100 / 10f).toString().removeSuffix(".0"), f?.averageBitrate?.takeIf { it > 0 }?.let { it / 1000 } ?: if (dur > 0) (File(song.path).length() * 8 / dur).toInt() else 0, vol, (f?.channelCount ?: 2) > 1, rate > 48000, song.path.substringAfterLast('.', "").uppercase())
}

class Skin(
    val song: Song, val playing: Boolean, val at: Float, val pos: Long, val dur: Long, val beat: Beat, val facts: Facts, val grip: Modifier, val more: Boolean,
    val play: () -> Unit, val prev: () -> Unit, val next: () -> Unit, val tray: () -> Unit, val open: () -> Unit, val seek: (Float) -> Unit = {}, val still: Boolean = false,
)

/** How the tray under each skin looks: back, text, lit, corners, edge and width. */
class TrayStyle(val back: Color, val ink: Color, val lit: Color, val shape: Shape, val edge: Color, val width: Dp = 318.dp)

fun trayOf(k: FloatShape, amber: Boolean): TrayStyle = when (k) {
    FloatShape.Metal -> TrayStyle(Color(0xFF26292E), Color(0xFFD5DAE0), if (amber) Amber else Green, RoundedCornerShape(4.dp), Color(0xFF565C65))
    FloatShape.Cassette -> TrayStyle(Color(0xF224262C), Color(0xFFF2EAD8), Color(0xFFFF9A3D), RoundedCornerShape(8.dp), Color(0x4DFFFFFF), 300.dp)
    FloatShape.Terminal -> TrayStyle(Color.Black, Color(0xFF00D938), Color(0xFF00FF41), RoundedCornerShape(3.dp), Color(0xFF0B5C1E), 312.dp)
    FloatShape.HiFi -> TrayStyle(Color(0xFF3A2415), Color(0xFFF3E4CC), Color(0xFFFFB347), RoundedCornerShape(5.dp), Color(0xFF6E4526))
    FloatShape.Vinyl -> TrayStyle(Color(0xF0181818), Color(0xFFEDEDED), Color(0xFFE8C27A), RoundedCornerShape(16.dp), Color(0x33FFFFFF), 300.dp)
    FloatShape.Hud -> TrayStyle(Color(0xF5060A14), Color(0xFFBFF9FF), Color(0xFF00F0FF), CutCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 4.dp, bottomStart = 14.dp), Color(0x9900F0FF))
    FloatShape.Handheld -> TrayStyle(Color(0xFFCFCCC1), Color(0xFF2B2D22), Color(0xFF7A2348), RoundedCornerShape(12.dp), Color(0xFFA8A498), 300.dp)
    FloatShape.Paper -> TrayStyle(Color(0xFFF4EFE3), Color(0xFF1A1916), Color(0xFF1A1916), RectangleShape, Color(0xFFCFC7B4), 306.dp)
    FloatShape.Ticker -> TrayStyle(Color(0xFA101216), Color(0xFFF1F3F8), Marigold, RoundedCornerShape(8.dp), Color(0x33FFFFFF))
    else -> TrayStyle(Color(0xF0191B22), Color(0xFFF1F3F8), Color(0xFFFFFFFF), RoundedCornerShape(16.dp), Color(0x40FFFFFF), if (k == FloatShape.Accent || k == FloatShape.Invisible) 300.dp else 318.dp)
}

private val Green = Color(0xFF5CFF6A)
private val Amber = Color(0xFFFFB02E)
private val Marigold = Color(0xFFFFC23D)

/** Skins that move with the sound, and skins that only turn. The rest stand still, so nothing runs for them. */
private val hearing = setOf(FloatShape.Metal, FloatShape.Terminal, FloatShape.HiFi, FloatShape.Accent, FloatShape.Hud, FloatShape.Handheld)
private val turning = setOf(FloatShape.Cassette, FloatShape.Vinyl)

@Composable
fun rememberBeat(playing: Boolean, kind: FloatShape): Beat {
    val b = remember { Beat() }
    val hear = kind in hearing
    if (hear) androidx.lifecycle.compose.LifecycleStartEffect(Unit) { SoundTap.watchers++; onStopOrDispose { SoundTap.watchers-- } }
    if (hear || kind in turning) LaunchedEffect(playing, hear) {
        var last = 0L
        var rest = 0f
        // Once the music has stopped and everything has settled there is nothing left to draw.
        while (playing || rest < 3f) withFrameNanos { t ->
            if (last == 0L) last = t
            else if (t - last > 14_000_000) { val dt = min(0.1f, (t - last) / 1e9f); last = t; if (!playing) rest += dt; b.step(dt, playing, hear) }
        }
    }
    return b
}

@Composable
fun rememberFacts(p: Player?, song: Song, tick: Any, kind: FloatShape): Facts {
    val ctx = LocalContext.current
    var f by remember { mutableStateOf(factsOf(ctx, p, song)) }
    // Only one skin shows the volume, so only that one keeps looking.
    LaunchedEffect(song.path, tick, kind) { do { f = factsOf(ctx, p, song); delay(1500) } while (kind == FloatShape.Hud) }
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

/** Draws something once into a picture and shows the picture from then on. It is drawn again only when its size or the [keys] change. */
@Composable
private fun Modifier.painted(vararg keys: Any?, paint: DrawScope.() -> Unit): Modifier = this.then(remember(*keys) {
    Modifier.drawWithCache {
        val picture = ImageBitmap(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
        CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(picture), size, paint)
        onDrawBehind { drawImage(picture) }
    }
})

/** For the parts that move. They get a layer of their own, so the rest isn't drawn again with every frame. */
private fun Modifier.live(build: CacheDrawScope.() -> DrawResult) = graphicsLayer { }.drawWithCache(build)

@Composable
private fun Hit(label: String, modifier: Modifier, click: () -> Unit, content: @Composable BoxScope.(Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    Box(modifier.clickable(touch, null, role = Role.Button, onClick = click).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { content(down) }
}

@Composable
private fun Key(icon: ImageVector, label: String, tint: Color, width: Dp = 40.dp, picture: Dp = 24.dp, lit: Color = tint, height: Dp = width, click: () -> Unit) =
    Hit(label, Modifier.size(width, height), click) { down -> Icon(icon, null, Modifier.size(picture), tint = if (down) lit else tint) }

private val Skin.playIcon get() = if (playing) Ic.Pause else Ic.Play
private val Skin.playLabel get() = if (playing) "Pause" else "Play"
private val Skin.moreLabel get() = if (more) "Fewer controls" else "More controls"

@Composable
private fun ThreeKeys(s: Skin, tint: Color, width: Dp = 40.dp, picture: Dp = 26.dp, lit: Color = tint, height: Dp = width) {
    Key(Ic.Prev, "Previous song", tint, width, picture, lit, height, s.prev)
    Key(s.playIcon, s.playLabel, tint, width, picture * 1.15f, lit, height, s.play)
    Key(Ic.Next, "Next song", tint, width, picture, lit, height, s.next)
}

@Composable
private fun More(s: Skin, tint: Color, width: Dp = 36.dp, lit: Color = tint, height: Dp = width) = Key(Ic.More, s.moreLabel, tint, width, 21.dp, lit, height, s.tray)

private fun words(family: FontFamily, size: Int, colour: Color, weight: FontWeight = FontWeight.Normal, shadow: Shadow? = null) = TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = (size * 1.3f).sp, color = colour, fontWeight = weight, shadow = shadow)

/** Long titles scroll while music plays. When it is paused they stand still, so that nothing has to be drawn. */
@Composable
private fun Title(s: Skin, style: TextStyle, modifier: Modifier = Modifier) = Slide(s, androidx.compose.ui.text.AnnotatedString(s.song.title), style, modifier)

@Composable
private fun Slide(s: Skin, text: androidx.compose.ui.text.AnnotatedString, style: TextStyle, modifier: Modifier = Modifier) =
    Text(text, if (s.playing && !s.still) modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000) else modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
private fun Artist(s: Skin, style: TextStyle, modifier: Modifier = Modifier) = Text(s.song.artist, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** A line that shows how far the song has got, and can be touched or dragged to move through it. [draw] is told the position. */
@Composable
fun SkinSeek(at: Float, dur: Long, seek: (Float) -> Unit, modifier: Modifier, draw: DrawScope.(Float) -> Unit) {
    var held by remember { mutableStateOf<Float?>(null) }
    val go by rememberUpdatedState(seek)
    val shown = held ?: at
    Canvas(modifier.semantics {
        contentDescription = "Position, ${time((at * dur).toLong())} of ${time(dur)}"
        progressBarRangeInfo = ProgressBarRangeInfo(at, 0f..1f)
        setProgress { go(it.coerceIn(0f, 1f)); true }
    }.pointerInput(Unit) { detectTapGestures { go((it.x / size.width).coerceIn(0f, 1f)) } }.pointerInput(Unit) {
        detectHorizontalDragGestures(onDragStart = { held = (it.x / size.width).coerceIn(0f, 1f) }, onDragEnd = { held?.let { go(it) }; held = null }, onDragCancel = { held = null }) { c, _ -> held = (c.position.x / size.width).coerceIn(0f, 1f) }
    }) { draw(shown) }
}

private fun grain(i: Int, j: Int = 0): Float { val x = sin(i * 127.1f + j * 311.7f) * 43758.547f; return x - kotlin.math.floor(x) }

/** The fine, even lines that brushing leaves on metal. */
private fun DrawScope.brushing(strength: Float) {
    var y = 0
    while (y < size.height) {
        val v = grain(y, 2) - 0.5f
        drawRect(if (v > 0) Color.White else Color.Black, Offset(0f, y.toFloat()), Size(size.width, 1f), alpha = abs(v) * 2 * strength)
        // A few longer strokes that fade at both ends
        if (y % 3 == 0) {
            val x = (grain(y, 3) * 1.4f - 0.2f) * size.width; val w = size.width * (0.25f + 0.4f * grain(y, 4))
            val c = if (grain(y, 5) > 0.5f) Color.White else Color.Black
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, c.copy(alpha = strength * 0.9f), Color.Transparent), x, x + w), Offset(x, y.toFloat()), Size(w, 1f))
        }
        y++
    }
}

/** Four mitred edges, light from the top left. Swap the colours to make something look pressed in. */
private fun DrawScope.bevel(at: Offset, s: Size, w: Float, light: Color, dark: Color) {
    val (l, t) = at; val r = l + s.width; val b = t + s.height
    fun side(c: Color, vararg p: Float) = drawPath(Path().apply { moveTo(p[0], p[1]); lineTo(p[2], p[3]); lineTo(p[4], p[5]); lineTo(p[6], p[7]); close() }, c)
    side(light, l, t, r, t, r - w, t + w, l + w, t + w)
    side(light.copy(alpha = light.alpha * 0.55f), l, t, l + w, t + w, l + w, b - w, l, b)
    side(dark, l, b, l + w, b - w, r - w, b - w, r, b)
    side(dark.copy(alpha = dark.alpha * 0.75f), r, t, r, b, r - w, b - w, r - w, t + w)
}

/** Something soft: a shadow or a glow. Only for pictures made with [painted]. */
private fun DrawScope.soften(colour: Color, blur: Float, draw: android.graphics.Canvas.(Paint) -> Unit) =
    drawContext.canvas.nativeCanvas.draw(Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour.toArgb(); maskFilter = BlurMaskFilter(blur.coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL) })

/** Text as lit dots. Plain letters use a real dot-matrix alphabet. Any other script is drawn with finer dots. */
private class DotText(text: String) {
    val plain: Boolean
    val rows: Int
    val width: Int
    private val xs: IntArray
    private val ys: IntArray
    private var pts = FloatArray(0)
    private var born = -1f
    private val lit = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    init {
        val columns = dotColumns(text)
        plain = columns != null
        rows = if (columns != null) DOT_ROWS else 22
        if (columns != null) {
            width = columns.size
            val on = ArrayList<Int>()
            columns.forEachIndexed { x, c -> for (y in 0 until DOT_ROWS) if (c shr y and 1 == 1) on += x * DOT_ROWS + y }
            xs = IntArray(on.size) { on[it] / DOT_ROWS }; ys = IntArray(on.size) { on[it] % DOT_ROWS }
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = rows * 0.86f; typeface = Typeface.create(Typeface.SANS_SERIF, 500, false); color = android.graphics.Color.WHITE }
            val box = android.graphics.Rect(); paint.getTextBounds(text, 0, text.length, box)
            if (box.height() > rows) { paint.textSize *= rows / box.height().toFloat(); paint.getTextBounds(text, 0, text.length, box) }
            width = ceil(paint.measureText(text)).toInt().coerceIn(1, 2000)
            val b = Bitmap.createBitmap(width, rows, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(b).drawText(text, 0f, (rows - box.height()) / 2f - box.top, paint)
            val px = IntArray(width * rows); b.getPixels(px, 0, width, 0, 0, width, rows); b.recycle()
            val on = px.indices.filter { (px[it] ushr 24) > 110 }
            xs = IntArray(on.size) { on[it] % width }; ys = IntArray(on.size) { on[it] / width }
        }
    }

    /** Text wider than [room] rests a moment, then scrolls round. When it isn't [moving] it shows its beginning. */
    fun draw(scope: DrawScope, at: Offset, room: Float, step: Float, colour: Color, time: Float, glow: Float = 0f, round: Boolean = true, moving: Boolean = true) {
        if (born < 0 || !moving) born = time
        val columns = (room / step).toInt()
        val loop = width + (if (plain) 12 else 36)
        val pace = with(scope) { 34.dp.toPx() } / step
        val move = if (width <= columns) 0 else (max(0f, (time - born) % (loop / pace + 1.6f) - 1.6f) * pace).toInt()
        if (pts.size < xs.size * 4) pts = FloatArray(xs.size * 4)
        var n = 0
        for (turn in 0..(if (width <= columns) 0 else 1)) for (i in xs.indices) {
            val x = xs[i] - move + turn * loop
            if (x < 0 || x >= columns) continue
            pts[n++] = at.x + (x + 0.5f) * step; pts[n++] = at.y + (ys[i] + 0.5f) * step
        }
        val canvas = scope.drawContext.canvas.nativeCanvas
        lit.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.SQUARE
        if (glow > 0) { lit.color = colour.copy(alpha = glow).toArgb(); lit.strokeWidth = step * (if (plain) 2.1f else 3f); canvas.drawPoints(pts, 0, n, lit) }
        lit.color = colour.toArgb(); lit.strokeWidth = step * (if (round) 0.86f else if (plain) 0.88f else 1f)
        canvas.drawPoints(pts, 0, n, lit)
    }
}

/** The dark dots of a display, seen between the lit ones. */
private fun DrawScope.unlit(at: Offset, room: Float, rows: Int, step: Float, colour: Color) {
    for (x in 0 until (room / step).toInt()) for (y in 0 until rows) drawCircle(colour, step * 0.4f, Offset(at.x + (x + 0.5f) * step, at.y + (y + 0.5f) * step))
}

/** A small copy of the cover, and nothing if the song has none. */
@Composable
private fun rememberCoverArt(song: Song, size: Int): State<Bitmap?> {
    val ctx = LocalContext.current
    val art = remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(song.path) { art.value = (ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(song.art).size(size).allowHardware(false).build()) as? SuccessResult)?.drawable?.toBitmap() }
    return art
}

/** The colour that stands out most on a song's cover. Null until it is known, and for songs without a cover. */
@Composable
fun coverTint(song: Song?): Color? {
    val ctx = LocalContext.current
    var tint by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(song?.art) {
        val r = song?.let { ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(it.art).size(120).allowHardware(false).build()) }
        tint = (r as? SuccessResult)?.let { ok ->
            withContext(Dispatchers.Default) {
                val p = coverPalette(ok.drawable.toBitmap())
                (p.vibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch)?.let { Color(it.rgb) }
            }
        }
    }
    return tint
}

/** The main colours of a cover. The usual rules throw away skin tones, which would leave nothing of an all-orange cover, so those are asked again without them. */
fun coverPalette(b: Bitmap): Palette = Palette.from(b).generate().let { if (it.swatches.isNotEmpty()) it else Palette.from(b).clearFilters().generate() }

/** Two colours from the cover: one deep enough for white text, and one bright enough to glow. */
@Composable
private fun rememberCoverColours(song: Song): Pair<Color, Color> {
    val art by rememberCoverArt(song, 120)
    // Songs without a cover get a colour of their own, always the same one.
    val own = remember(song.path, song.title) { Color(hsl((song.title.hashCode() and 0xffff) % 360f, 0.55f, 0.28f)).let { it to lerp(it, Color.White, 0.72f) } }
    var c by remember { mutableStateOf(own) }
    LaunchedEffect(art, own) {
        val b = art
        c = if (b == null) own else withContext(Dispatchers.Default) {
            val p = coverPalette(b)
            val main = Color((p.dominantSwatch ?: p.vibrantSwatch)?.rgb ?: 0xFF3A3F9E.toInt())
            val glow = Color((p.lightVibrantSwatch ?: p.vibrantSwatch ?: p.lightMutedSwatch ?: p.dominantSwatch)?.rgb ?: 0xFFFFC23D.toInt())
            fun dark(x: Color): Color { var y = x; while (contrast(y.toArgb(), -1) < 5.0) y = lerp(y, Color.Black, 0.12f); return y }
            fun light(x: Color): Color { var y = x; while (contrast(y.toArgb(), 0xFF101010.toInt()) < 8.0) y = lerp(y, Color.White, 0.12f); return y }
            dark(main) to light(glow)
        }
    }
    return c
}

/** A tiny, thoroughly blurred cover. Stretched over a skin it looks like frosted glass, and costs nothing to draw. */
private fun frost(b: Bitmap): ImageBitmap {
    val n = 28
    val small = Bitmap.createScaledBitmap(b, n, n, true)
    var px = IntArray(n * n); small.getPixels(px, 0, n, 0, 0, n, n)
    repeat(3) {
        for (down in listOf(false, true)) {
            val out = IntArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                var r = 0; var g = 0; var c = 0
                for (k in -3..3) { val p = px[if (down) (y + k).coerceIn(0, n - 1) * n + x else y * n + (x + k).coerceIn(0, n - 1)]; r += p shr 16 and 255; g += p shr 8 and 255; c += p and 255 }
                out[y * n + x] = (255 shl 24) or (r / 7 shl 16) or (g / 7 shl 8) or (c / 7)
            }
            px = out
        }
    }
    return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
}

// ---------- the skins ----------

@Composable
private fun Metal(s: Skin) {
    val dots = remember(s.song.title, s.song.artist) { DotText(s.song.title + (if (s.song.artist.isBlank()) "" else " - " + s.song.artist)) }
    val clock = time(s.pos)
    val digits = remember(clock) { DotText(clock) }
    val light = if (Shared.amber) Amber else Green
    val dim = lerp(light, Color.Black, 0.86f)
    Box(Modifier.size(318.dp, 166.dp).clip(RoundedCornerShape(4.dp)).painted(light, dots.plain) {
        val u = 1.dp.toPx()
        drawRect(Brush.verticalGradient(0f to Color(0xFF545A63), 0.12f to Color(0xFF3B4047), 0.6f to Color(0xFF2B2E34), 1f to Color(0xFF35393F)))
        brushing(0.11f)
        bevel(Offset.Zero, size, 3 * u, Color(0xB3E4EAF2), Color(0xCC08090B))
        // The display sits deep in the metal
        val at = Offset(11 * u, 11 * u); val dim2 = Size(296 * u, 80 * u)
        bevel(at - Offset(2 * u, 2 * u), Size(dim2.width + 4 * u, dim2.height + 4 * u), 2 * u, Color(0xE6050608), Color(0x80C9D1DB))
        drawRect(Brush.verticalGradient(listOf(Color(0xFF020302), Color(0xFF0A0F0A)), at.y, at.y + dim2.height), at, dim2)
        if (dots.plain) unlit(at + Offset(10 * u, 11 * u), 276 * u, DOT_ROWS, 3 * u, dim)
        // The groove for the slider
        bevel(Offset(10 * u, 101 * u), Size(298 * u, 7 * u), 1.5f * u, Color(0xE6050608), Color(0x73C9D1DB))
        drawRect(Color(0xFF0B0C0E), Offset(11.5f * u, 102.5f * u), Size(295 * u, 4 * u))
    }) {
        Box(Modifier.offset(11.dp, 11.dp).size(296.dp, 80.dp).semantics { contentDescription = s.song.title + ", " + s.song.artist }.then(s.grip).live {
            val u = 1.dp.toPx()
            val bars = 24; val w = 190 * u / bars; val cell = 26 * u / 8
            val step = minOf(2.6f * u, 76 * u / digits.width)
            val on = Size(w * 0.78f, cell * 0.72f)
            onDrawBehind {
                s.beat.frame
                if (dots.plain) dots.draw(this, Offset(10 * u, 11 * u), 276 * u, 3 * u, light, s.beat.time, 0.16f, moving = s.playing) else dots.draw(this, Offset(10 * u, 7 * u), 276 * u, 1.3f * u, light, s.beat.time, 0.12f, moving = s.playing)
                for (i in 0 until bars) for (k in 0 until 8) drawRect(if (s.beat.levels.bar[i] * 8 <= k + 0.4f) dim else if (k > 6) Color(0xFFFF5A36) else if (k > 4) Color(0xFFFFD23D) else light, Offset(10 * u + i * w, size.height - 9 * u - (k + 1) * cell), on)
                digits.draw(this, Offset(size.width - 10 * u - digits.width * step, size.height - 10 * u - 7 * step), 90 * u, step, light, 0f, 0.16f)
            }
        })
        SkinSeek(s.at, s.dur, s.seek, Modifier.offset(10.dp, 94.dp).size(298.dp, 21.dp)) { at ->
            val u = 1.dp.toPx(); val k = 18 * u; val x = (size.width - k) * at; val y = 4 * u; val h = 13 * u
            drawRect(light, Offset(2 * u, 9.5f * u), Size(x, 2 * u))
            drawRect(Color(0xFF9FA6AF), Offset(x, y), Size(k, h)); drawRect(Color(0xFFC3C9D0), Offset(x, y), Size(k, h / 2))
            bevel(Offset(x, y), Size(k, h), 1.5f * u, Color(0xFFF6F9FC), Color(0xFF3F444B))
            for (n in -1..1) drawRect(Color(0xFF5B616A), Offset(x + k / 2 + n * 3 * u - u / 2, y + 3.5f * u), Size(u, 6 * u))
        }
        Row(Modifier.offset(10.dp, 119.dp).size(298.dp, 38.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            @Composable fun RowScope.block(icon: ImageVector, label: String, part: Float, click: () -> Unit) = Hit(label, Modifier.weight(part).fillMaxHeight(), click) { down ->
                Box(Modifier.fillMaxSize().painted(down) {
                    val u = 1.dp.toPx()
                    drawRect(Color(0xFF08090B))
                    drawRect(Brush.verticalGradient(if (down) listOf(Color(0xFF7B828B), Color(0xFF979EA6)) else listOf(Color(0xFFC9CFD6), Color(0xFF8C939C))), Offset(u, u), Size(size.width - 2 * u, size.height - 2 * u))
                    brushing(0.05f)
                    if (down) bevel(Offset(u, u), Size(size.width - 2 * u, size.height - 2 * u), 2.5f * u, Color(0x99202327), Color(0x66FFFFFF)) else bevel(Offset(u, u), Size(size.width - 2 * u, size.height - 2 * u), 2.5f * u, Color(0xFFF4F7FA), Color(0xFF4A5058))
                })
                Icon(icon, null, Modifier.offset(y = if (down) 1.dp else 0.dp).size(24.dp), tint = Color(0xFF14171B))
            }
            block(Ic.Prev, "Previous song", 1f, s.prev); block(s.playIcon, s.playLabel, 1.5f, s.play); block(Ic.Next, "Next song", 1f, s.next); block(Ic.More, s.moreLabel, 0.7f, s.tray)
        }
    }
}

@Composable
private fun Cassette(s: Skin) {
    val cream = Color(0xFFF2EAD8)
    val brown = Color(0xFF3B2A20)
    val shell = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 7.dp, bottomEnd = 7.dp)
    val left = Offset(94f, 113f); val right = Offset(206f, 113f)
    Column(Modifier.width(300.dp)) {
        Box(Modifier.fillMaxWidth().height(186.dp).clip(shell).then(s.grip).painted {
            val u = 1.dp.toPx()
            // Smoky plastic. What is behind it shows through a little.
            drawRect(Brush.linearGradient(listOf(Color(0xBF5F6470), Color(0xCC2B2E36), Color(0xD13A3D47))))
            soften(Color(0x66000000), 2.5f * u) { drawRoundRect(12 * u, 62 * u, 288 * u, 160 * u, 10 * u, 10 * u, it) }
            // The tape runs down past the rollers and along the bottom
            val run = Path().apply { moveTo(17 * u, 169 * u); lineTo(20 * u, 174 * u); lineTo(280 * u, 174 * u); lineTo(283 * u, 169 * u) }
            drawPath(run, Color(0xFF24170F), style = Stroke(2 * u))
            for (x in listOf(23f, 277f)) { drawCircle(Color(0xFFB9B2A2), 7 * u, Offset(x * u, 167 * u)); drawCircle(Color(0xFF6E685C), 7 * u, Offset(x * u, 167 * u), style = Stroke(u)); drawCircle(Color(0xFF26282E), 2.5f * u, Offset(x * u, 167 * u)) }
            // The thick part at the bottom, with its holes
            val foot = Path().apply { moveTo(62 * u, 186 * u); lineTo(70 * u, 161 * u); lineTo(230 * u, 161 * u); lineTo(238 * u, 186 * u) }
            drawPath(foot, Color(0xB31C1E24)); drawPath(foot, Color(0x40FFFFFF), style = Stroke(u))
            for (x in listOf(92f, 208f)) { drawCircle(Color(0xFF0C0D10), 5 * u, Offset(x * u, 174 * u)); drawCircle(Color(0x40FFFFFF), 5 * u, Offset(x * u, 174 * u), style = Stroke(0.8f * u)) }
            for (x in listOf(122f, 178f)) drawRoundRect(Color(0xFF0C0D10), Offset((x - 4) * u, 170 * u), Size(8 * u, 8 * u), CornerRadius(u))
        }) {
            Box(Modifier.fillMaxSize().live {
                val u = 1.dp.toPx()
                val tape = Brush.radialGradient(0f to Color(0xFF5B4232), 0.55f to brown, 1f to Color(0xFF2A1D15), center = Offset.Zero, radius = 44 * u)
                val ring = Stroke(0.8f * u)
                onDrawBehind {
                    s.beat.frame
                    val (a, b) = reels(s.at, 19f, 44f)
                    fun reel(at: Offset, r: Float) = translate(at.x * u, at.y * u) {
                        drawCircle(tape, r * u, Offset.Zero)
                        drawCircle(Color(0x47FFFFFF), r * u, Offset.Zero, style = ring)
                        for (k in 1..3) drawCircle(Color(0x14FFFFFF), (19 + (r - 19) * k / 4) * u, Offset.Zero, style = ring)
                        drawCircle(cream, 17 * u, Offset.Zero); drawCircle(Color(0x33000000), 17 * u, Offset.Zero, style = ring)
                        drawCircle(Color(0xFF14151A), 11 * u, Offset.Zero)
                        // The fuller a reel is, the slower it turns.
                        rotate(-s.beat.spin * 3600 / r, Offset.Zero) {
                            for (k in 0 until 6) rotate(k * 60f, Offset.Zero) { drawRect(cream, Offset(-1.6f * u, -11.5f * u), Size(3.2f * u, 5 * u)) }
                            drawCircle(Color(0xFFB3492B), 1.7f * u, Offset(0f, -14 * u))
                        }
                    }
                    // The tape leaves each reel at its edge and runs down to the roller
                    drawLine(Color(0xFF24170F), Offset((left.x - a * 0.97f) * u, (left.y + a * 0.24f) * u), Offset(16.5f * u, 165 * u), 1.6f * u); drawLine(Color(0xFF24170F), Offset((right.x + b * 0.97f) * u, (right.y + b * 0.24f) * u), Offset(283.5f * u, 165 * u), 1.6f * u)
                    reel(left, a); reel(right, b)
                }
            })
            // The paper label, the marks between the reels, the screws and the shine lie on top
            Box(Modifier.fillMaxSize().painted {
                val u = 1.dp.toPx()
                drawRoundRect(Color(0x33FFFFFF), Offset(135 * u, 92 * u), Size(30 * u, 42 * u), CornerRadius(3 * u), style = Stroke(u))
                for (k in 0..6) drawRect(Color(0x80FFFFFF), Offset(140 * u, (97 + k * 5.2f) * u), Size((if (k % 3 == 0) 12 else 7) * u, 0.9f * u))
                soften(Color(0x80000000), 3 * u) { drawRoundRect(16 * u, 13 * u, 284 * u, 65 * u, 5 * u, 5 * u, it) }
                drawRoundRect(cream, Offset(16 * u, 11 * u), Size(268 * u, 52 * u), CornerRadius(5 * u))
                drawRect(Color(0xFFE4572E), Offset(16 * u, 49 * u), Size(268 * u, 4 * u)); drawRect(Color(0xFFF3A712), Offset(16 * u, 54.5f * u), Size(268 * u, 3 * u))
                for (x in listOf(8.5f, 291.5f)) for (y in listOf(9f, 177f)) { val o = Offset(x * u, y * u); drawCircle(Color(0xFF9BA0AB), 3.6f * u, o); drawCircle(Color(0xFF3A3D45), 3.6f * u, o, style = Stroke(0.8f * u)); drawLine(Color(0xFF3A3D45), o + Offset(-2 * u, -1.4f * u), o + Offset(2 * u, 1.4f * u), u) }
                drawPath(Path().apply { moveTo(40 * u, 66 * u); lineTo(96 * u, 66 * u); lineTo(48 * u, 160 * u); lineTo(12 * u, 160 * u); lineTo(12 * u, 120 * u); close() }, Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x08FFFFFF)), Offset(40 * u, 66 * u), Offset(60 * u, 160 * u)))
                drawRoundRect(Color(0x73FFFFFF), Offset(u / 2, u / 2), Size(size.width - u, size.height - u), CornerRadius(10 * u), style = Stroke(1.2f * u))
            })
            Column(Modifier.padding(start = 26.dp, end = 26.dp, top = 11.dp)) { Title(s, words(SlabType, 16, Color(0xFF22201C), FontWeight.SemiBold)); Artist(s, words(SlabType, 11, Color(0xFF5B544A))) }
        }
        Row(Modifier.padding(top = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            val foot = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
            @Composable fun RowScope.piano(icon: ImageVector, label: String, held: Boolean, click: () -> Unit) = Hit(label, Modifier.weight(1f).height(42.dp), click) { down ->
                val low = held || down
                // A key that is held down sits lower and catches less light, like the ones on a tape deck.
                Box(Modifier.fillMaxSize().padding(top = if (low) 5.dp else 0.dp).clip(foot).background(Brush.verticalGradient(if (low) listOf(Color(0xFF15161A), Color(0xFF2C2F36)) else listOf(Color(0xFF3A3D46), Color(0xFF24262C), Color(0xFF4A4E59)))).border(0.8.dp, Color(if (low) 0x26FFFFFF else 0x59FFFFFF), foot), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(23.dp), tint = if (low) Color(0xFFFF9A3D) else cream) }
            }
            piano(Ic.Prev, "Previous song", false, s.prev); piano(s.playIcon, s.playLabel, s.playing, s.play); piano(Ic.Next, "Next song", false, s.next); piano(Ic.More, s.moreLabel, s.more, s.tray)
        }
    }
}

@Composable
private fun Terminal(s: Skin) {
    val g = Color(0xFF00FF41)
    val t = words(FontFamily.Monospace, 13, g, shadow = Shadow(g.copy(alpha = 0.55f), blurRadius = 9f))
    val clock = "${time(s.pos)}/${time(s.dur)}"
    val cells = (32 - clock.length).coerceIn(8, 24)
    val case = RoundedCornerShape(3.dp)
    Box(Modifier.width(312.dp).clip(case).background(Color.Black).border(1.dp, Color(0xFF0B5C1E), case)) {
        Column(Modifier.padding(start = 13.dp, end = 13.dp, top = 10.dp, bottom = 5.dp)) {
            Column(Modifier.fillMaxWidth().then(s.grip)) {
                Row { Text("> ", style = t); Title(s, t.copy(fontWeight = FontWeight.Bold)) }
                Artist(s, t.copy(color = g.copy(alpha = 0.72f), shadow = null), Modifier.padding(start = 16.dp))
                Box(Modifier.padding(top = 9.dp, bottom = 8.dp).fillMaxWidth().height(36.dp).live {
                    val n = s.beat.levels.size; val w = size.width / n; val rows = 6; val h = size.height / rows
                    val block = Size(w - 2.dp.toPx(), h - 1.5.dp.toPx())
                    onDrawBehind { s.beat.frame; for (i in 0 until n) for (k in 0 until rows) if (k == 0 || s.beat.levels.bar[i] * rows > k + 0.35f) drawRect(g, Offset(i * w, size.height - (k + 1) * h), block, alpha = if (k == 0 && s.beat.levels.bar[i] < 0.06f) 0.3f else 1f) }
                })
            }
            SkinSeek(s.at, s.dur, s.seek, Modifier.fillMaxWidth().height(20.dp)) { }
            Row(Modifier.fillMaxWidth().padding(top = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                @Composable fun word(w: String, label: String, click: () -> Unit) = Hit(label, Modifier.height(40.dp).widthIn(min = 48.dp), click) { down -> Text(w, Modifier.background(if (down) g else Color.Transparent), style = if (down) t.copy(color = Color.Black, shadow = null) else t) }
                word("[prev]", "Previous song", s.prev); word(if (s.playing) "[pause]" else "[play]", s.playLabel, s.play); word("[next]", "Next song", s.next); word(if (s.more) "[less]" else "[more]", s.moreLabel, s.tray)
            }
        }
        // The bar is text, so it is laid over the strip that takes the touches.
        val done = (s.at * cells).roundToInt()
        Text("[" + "|".repeat(done) + "-".repeat(cells - done) + "] " + clock, Modifier.align(Alignment.BottomStart).padding(start = 13.dp, bottom = 47.dp), style = t, maxLines = 1, softWrap = false)
        Box(Modifier.matchParentSize().painted { val h = 1.5.dp.toPx(); var y = 0f; while (y < size.height) { drawRect(Color(0x33000000), Offset(0f, y), Size(size.width, h)); y += h * 2 } })
    }
}

@Composable
private fun HiFi(s: Skin) {
    val ink = Color(0xFF2B2A28)
    val red = Color(0xFFB3150A)
    Column(Modifier.width(318.dp).clip(RoundedCornerShape(5.dp)).painted {
        val u = 1.dp.toPx(); val side = 14 * u
        drawRect(Brush.verticalGradient(0f to Color(0xFFF1ECE2), 0.1f to Color(0xFFDDD7CC), 0.55f to Color(0xFFC9C3B7), 1f to Color(0xFFDAD4C9)))
        brushing(0.075f)
        // Wooden ends: a warm base, then grain that wanders a little from top to bottom
        for (x0 in listOf(0f, size.width - side)) clipRect(x0, 0f, x0 + side, size.height) {
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF5A3217), Color(0xFF8A5129), Color(0xFF7A4522), Color(0xFF4E2A12)), x0, x0 + side), Offset(x0, 0f), Size(side, size.height))
            for (i in 0 until 26) {
                val at = x0 + side * grain(i, 7); val p = Path().apply { moveTo(at, 0f); for (k in 1..24) lineTo(at + sin(k * 0.33f + i * 0.4f) * (0.8f + grain(i, 8)) * u, size.height * k / 24) }
                drawPath(p, (if (i % 4 == 0) Color(0xFFC08850) else Color(0xFF2E1607)).copy(alpha = 0.12f + 0.3f * grain(i, 9)), style = Stroke((0.4f + 0.7f * grain(i, 10)) * u))
            }
        }
        for (x in listOf(side, size.width - side)) drawRect(Color(0x99150A03), Offset(x - u / 2, 0f), Size(u, size.height))
        drawRect(Color(0x80FFFFFF), Offset(side + u, 0f), Size(size.width - 2 * side - 2 * u, u)); drawRect(Color(0x59000000), Offset(0f, size.height - 1.5f * u), Size(size.width, 1.5f * u))
    }.padding(start = 26.dp, end = 26.dp, top = 12.dp, bottom = 9.dp)) {
        Row(Modifier.fillMaxWidth().then(s.grip), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val lamp = if (s.playing || s.still) 1f else 0.5f
            for (part in 0..1) Box(Modifier.weight(1f).height(80.dp).painted(lamp) { dial(if (part == 0) "LEFT" else "RIGHT", lamp) }.live {
                val u = 1.dp.toPx()
                onDrawBehind {
                    s.beat.frame
                    clipRect(3 * u, 3 * u, size.width - 3 * u, size.height - 3 * u) {
                        val o = Offset(size.width / 2, size.height + 20 * u); val r = size.height + 2 * u
                        val a = needle(if (part == 0) s.beat.left else s.beat.right); val tip = Offset(o.x + cos(a) * r, o.y + sin(a) * r)
                        drawLine(Color(0x33000000), o + Offset(2.5f * u, 2 * u), tip + Offset(2.5f * u, 2 * u), 1.6f * u, StrokeCap.Round)
                        drawLine(Color(0xFF14110C), o, tip, 1.5f * u, StrokeCap.Round)
                        drawRoundRect(Color(0xFF2A2622), Offset(size.width / 2 - 17 * u, size.height - 10 * u), Size(34 * u, 14 * u), CornerRadius(3 * u))
                        drawRect(Color(0x40FFFFFF), Offset(size.width / 2 - 15 * u, size.height - 9.5f * u), Size(30 * u, 0.8f * u))
                    }
                }
            })
        }
        Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).then(s.grip)) { Title(s, words(SlabType, 16, ink, FontWeight.SemiBold)); Artist(s, words(SlabType, 12, Color(0xFF544F46))) }
            val on = (s.facts.stereo || s.facts.hiRes) && (s.playing || s.still)
            Box(Modifier.padding(start = 6.dp).size(20.dp).painted(on) {
                val u = 1.dp.toPx()
                if (on) soften(Color(0xB3FF2A1A), 5 * u) { drawCircle(center.x, center.y, 5 * u, it) }
                drawCircle(Color(0xFF6B665C), 4.8f * u); drawCircle(if (on) Color(0xFFFF2A1A) else Color(0xFF5A1C16), 3.8f * u); drawCircle(Color.White, 1.1f * u, center - Offset(1.2f * u, 1.3f * u), alpha = if (on) 0.85f else 0.3f)
            })
            Text(if (s.facts.hiRes) "HI-RES" else if (s.facts.stereo) "STEREO" else "MONO", style = words(SlabType, 10, ink, FontWeight.SemiBold).copy(letterSpacing = 0.8.sp))
        }
        SkinSeek(s.at, s.dur, s.seek, Modifier.fillMaxWidth().height(20.dp)) { at ->
            val u = 1.dp.toPx(); val y = size.height / 2
            // A tuning scale with a red pointer
            for (k in 0..40) drawRect(Color(0xFF6C675C), Offset(size.width * k / 40 - u / 2 * (k / 20), y + 2 * u), Size(0.8f * u, (if (k % 5 == 0) 5 else 3) * u))
            drawRect(Color(0xFF8D887D), Offset(0f, y - u), Size(size.width, 2 * u)); drawRect(red, Offset(0f, y - u), Size(size.width * at, 2 * u))
            drawRect(red, Offset((size.width - 2.4f * u) * at, y - 6 * u), Size(2.4f * u, 13 * u))
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun knob(icon: ImageVector, label: String, click: () -> Unit) = Hit(label, Modifier.size(48.dp), click) { down ->
                Box(Modifier.fillMaxSize().painted(down) {
                    val u = 1.dp.toPx(); val r = 20.5f * u
                    soften(Color(0x8C1A140C), 2.5f * u) { drawCircle(center.x, center.y + (if (down) 0.5f else 2f) * u, r, it) }
                    drawCircle(Color(0xFF5E5A51), r)
                    val a = Color(if (down) 0xFFC2BDB2 else 0xFFF6F3EC); val b = Color(if (down) 0xFF8E897E else 0xFFA9A498)
                    // Turned metal catches the light in opposite wedges
                    drawCircle(Brush.sweepGradient(listOf(b, a, b, a, b, a, b, a, b)), r - u)
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFFE9E5DC), Color(0xFFC3BEB2)), center.y - r, center.y + r), r - 4.5f * u); drawCircle(Color(0x40000000), r - 4.5f * u, style = Stroke(0.7f * u))
                })
                Icon(icon, null, Modifier.size(22.dp), tint = if (down) red else ink)
            }
            knob(Ic.Prev, "Previous song", s.prev); knob(s.playIcon, s.playLabel, s.play); knob(Ic.Next, "Next song", s.next); knob(Ic.More, s.moreLabel, s.tray)
        }
    }
}

/** Direction of a meter needle. */
private fun needle(v: Float) = (-128 + 76 * v) * PI.toFloat() / 180

/** The face of a meter: a lit amber card with a scale. The marks are where [meter] puts those levels. */
private fun DrawScope.dial(name: String, lamp: Float) {
    val u = 1.dp.toPx(); val ink = Color(0xFF2B2118); val red = Color(0xFFB3150A)
    drawRoundRect(Color(0xFF3A3630), cornerRadius = CornerRadius(5 * u)); drawRoundRect(Color(0x99FFFFFF), Offset(0f, u), Size(size.width, size.height - u), CornerRadius(5 * u), style = Stroke(0.8f * u))
    val at = Offset(3 * u, 3 * u); val s = Size(size.width - 6 * u, size.height - 6 * u)
    drawRoundRect(Brush.radialGradient(listOf(lerp(Color(0xFF6B4A20), Color(0xFFFFE7AE), lamp), lerp(Color(0xFF4E3110), Color(0xFFFFBE55), lamp), lerp(Color(0xFF2E1A06), Color(0xFFD67F1B), lamp)), Offset(size.width / 2, size.height * 0.95f), size.width * 0.72f), at, s, CornerRadius(3 * u))
    val o = Offset(size.width / 2, size.height + 20 * u); val r = size.height - 1 * u
    fun spot(v: Float, q: Float): Offset { val a = needle(v); return Offset(o.x + cos(a) * q, o.y + sin(a) * q) }
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8.5f * u; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    val c = drawContext.canvas.nativeCanvas
    drawArc(ink, -128f, 76 * 0.75f, false, Offset(o.x - r, o.y - r), Size(r * 2, r * 2), style = Stroke(u)); drawArc(red, -128 + 76 * 0.75f, 76 * 0.25f, false, Offset(o.x - r + 1.2f * u, o.y - r + 1.2f * u), Size(r * 2 - 2.4f * u, r * 2 - 2.4f * u), style = Stroke(3.2f * u))
    for (vu in listOf(-20, -10, -7, -5, -3, -1, 0, 1, 2, 3, 5)) {
        val v = (vu + 24) / 32f; val tone = if (vu >= 0) red else ink; val named = vu in listOf(-20, -10, -5, 0, 3)
        drawLine(tone, spot(v, r), spot(v, r + (if (named) 6 else 4) * u), (if (named) 1.4f else 0.9f) * u)
        if (named) { val p = spot(v, r + 13 * u); pen.color = tone.toArgb(); c.drawText(abs(vu).toString(), p.x.coerceIn(11 * u, size.width - 11 * u), p.y + 3.5f * u, pen) }
    }
    pen.color = ink.toArgb(); pen.textSize = 11 * u; c.drawText("VU", size.width / 2, size.height * 0.68f, pen)
    pen.textSize = 6.5f * u; pen.letterSpacing = 0.08f; pen.textAlign = Paint.Align.LEFT; c.drawText(name, 9 * u, size.height - 9 * u, pen)
    // Shade under the frame, and light across the glass
    clipRect(at.x, at.y, at.x + s.width, at.y + s.height) {
        drawRect(Brush.verticalGradient(listOf(Color(0x59000000), Color.Transparent), at.y, at.y + 9 * u), at, Size(s.width, 9 * u))
        drawPath(Path().apply { moveTo(at.x, at.y); lineTo(at.x + s.width * 0.62f, at.y); lineTo(at.x + s.width * 0.3f, at.y + s.height); lineTo(at.x, at.y + s.height); close() }, Color(0x1FFFFFFF))
    }
}

@Composable
private fun Glass(s: Skin) {
    val pill = RoundedCornerShape(30.dp)
    val rest = Color(0xBFFFFFFF)
    // Android doesn't let floating windows blur the app behind them, so the frost is made from the cover.
    val art by rememberCoverArt(s.song, 64)
    val (deep, glow) = rememberCoverColours(s.song)
    val soft = remember(art) { art?.let { frost(it) } }
    Box(Modifier.width(318.dp).height(60.dp).clip(pill).painted(soft, deep, glow) {
        val u = 1.dp.toPx()
        if (soft != null) drawImage(soft, IntOffset(0, 10), IntSize(28, 8), IntOffset.Zero, IntSize(size.width.toInt() + 1, size.height.toInt() + 1), alpha = 0.72f, filterQuality = FilterQuality.High)
        else drawRect(Brush.horizontalGradient(listOf(lerp(deep, glow, 0.45f), deep)), alpha = 0.72f)
        drawRect(Color(0xFF1C2028), alpha = 0.5f)
        drawRect(Brush.verticalGradient(0f to Color(0x47FFFFFF), 0.5f to Color(0x14FFFFFF), 1f to Color(0x0AFFFFFF)))
        // The faint grain of frosted glass
        for (i in 0 until 2600) drawRect(if (i % 2 == 0) Color.White else Color.Black, Offset(grain(i, 1) * size.width, grain(i, 2) * size.height), Size(1f, 1f), alpha = 0.10f)
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x33FFFFFF))), Offset(0.4f * u, 0.4f * u), Size(size.width - 0.8f * u, size.height - 0.8f * u), CornerRadius(30 * u), style = Stroke(0.8f * u))
    }) {
        Row(Modifier.fillMaxSize().padding(start = 9.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).fillMaxHeight().then(s.grip), verticalAlignment = Alignment.CenterVertically) {
                Cover(s.song, Modifier.size(42.dp).clip(CircleShape), 0.dp)
                Column(Modifier.padding(start = 10.dp, end = 2.dp)) { Title(s, words(FontFamily.SansSerif, 14, Color.White, FontWeight.Medium)); Artist(s, words(FontFamily.SansSerif, 12, Color(0xD9FFFFFF))) }
            }
            ThreeKeys(s, rest, 38.dp, 22.dp, Color.White, 60.dp); More(s, rest, 30.dp, Color.White, 60.dp)
        }
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 30.dp).fillMaxWidth().height(2.dp).background(Color(0x33FFFFFF))) { Box(Modifier.fillMaxWidth(s.at).fillMaxHeight().background(Color.White)) }
    }
}

@Composable
private fun Ticker(s: Skin) {
    Box((if (s.still) Modifier.width(318.dp) else Modifier.fillMaxWidth()).height(28.dp).background(Color(0xF2101216))) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight().then(s.grip).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                val text = remember(s.song.title, s.song.artist) { androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Medium)); append(s.song.title); pop()
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFFA9AFBC))); append("   " + s.song.artist)
                } }
                Slide(s, text, words(FontFamily.SansSerif, 13, Color(0xFFF7F8FB)))
            }
            @Composable fun slim(i: ImageVector, l: String, click: () -> Unit) = Hit(l, Modifier.width(42.dp).fillMaxHeight(), click) { down -> Icon(i, null, Modifier.size(18.dp), tint = if (down) Marigold else Color(0xE6FFFFFF)) }
            slim(Ic.Prev, "Previous song", s.prev); slim(s.playIcon, s.playLabel, s.play); slim(Ic.Next, "Next song", s.next); slim(Ic.More, s.moreLabel, s.tray)
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color(0x26FFFFFF))) { Box(Modifier.fillMaxWidth(s.at).fillMaxHeight().background(Marigold)) }
    }
}

@Composable
private fun Vinyl(s: Skin) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(214.dp, 198.dp)) {
            Box(Modifier.size(198.dp).clip(CircleShape).then(s.grip).painted {
                val r = size.minDimension / 2; val u = 1.dp.toPx()
                drawCircle(Color(0xFF0E0E10), r)
                // Grooves, with a smooth gap between one song and the next
                val gaps = listOf(0.52f, 0.63f, 0.71f, 0.82f)
                var q = 0.43f; var k = 0
                while (q < 0.95f) { if (gaps.none { abs(it - q) < 0.006f }) drawCircle(Color.White, r * q, alpha = 0.035f + 0.075f * grain(k, 3), style = Stroke(0.6f * u)); q += 1.35f * u / r; k++ }
                for (g in gaps) drawCircle(Color.Black, r * g, alpha = 0.6f, style = Stroke(1.6f * u))
                drawCircle(Color(0x59FFFFFF), r - 0.7f * u, style = Stroke(0.9f * u)); drawCircle(Color(0xFF050506), r - 2.4f * u, style = Stroke(2 * u))
            }) {
                // The shine turns a little with the record, because no record is perfectly flat.
                Box(Modifier.fillMaxSize().graphicsLayer { s.beat.frame; rotationZ = 5 * sin(s.beat.spin * 3.49f) }.painted {
                    val clear = Color.Transparent; val shine = Color(0x4DFFFFFF); val faint = Color(0x21FFFFFF)
                    drawCircle(Brush.sweepGradient(0f to clear, 0.06f to clear, 0.125f to shine, 0.19f to clear, 0.30f to clear, 0.36f to faint, 0.42f to clear, 0.56f to clear, 0.625f to shine, 0.69f to clear, 0.80f to clear, 0.86f to faint, 0.92f to clear, 1f to clear))
                })
            }
            // Beside the handle and not inside it, because the handle keeps every touch it gets.
            Hit(s.playLabel, Modifier.padding(59.dp).size(80.dp).clip(CircleShape).background(Color(0xFF1B1B1D)), s.play) {
                Box(Modifier.size(76.dp).graphicsLayer { s.beat.frame; rotationZ = (s.beat.spin * 200f) % 360f }.clip(CircleShape)) { Cover(s.song, Modifier.fillMaxSize(), 0.dp) }
                if (!s.playing) { Box(Modifier.matchParentSize().background(Color(0x80000000))); Icon(Ic.Play, null, Modifier.size(38.dp), tint = Color.White) }
                else Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFDADDE2)).padding(2.5.dp).clip(CircleShape).background(Color(0xFF2A2B2E)))
            }
            Box(Modifier.fillMaxSize().live {
                val u = 1.dp.toPx()
                val pivot = Offset(197 * u, 20 * u)
                val tube = Brush.horizontalGradient(listOf(Color(0xFFF4F6F9), Color(0xFF9FA5AE)), pivot.x - 2 * u, pivot.x + 2 * u)
                val base = Brush.radialGradient(listOf(Color(0xFF5A5D64), Color(0xFF24262A)), pivot - Offset(3 * u, 3 * u), 13 * u)
                onDrawBehind {
                    s.beat.frame
                    // Parked at the side when paused. While playing it creeps inwards from the edge to the label.
                    val turn = -7f + s.beat.arm * (17.5f + 20f * s.at)
                    val lift = (5 - 3.4f * s.beat.arm) * u
                    fun arm(shadow: Boolean) = rotate(turn, pivot) {
                        val end = pivot + Offset(0f, 112 * u); val dark = Color(0x47000000)
                        if (shadow) drawLine(dark, pivot, end, 4 * u, StrokeCap.Round) else drawLine(tube, pivot, end, 3.6f * u, StrokeCap.Round)
                        if (shadow) drawLine(dark, pivot, pivot - Offset(0f, 15 * u), 9 * u) else { drawLine(tube, pivot, pivot - Offset(0f, 8 * u), 3.6f * u); drawRoundRect(Color(0xFF8D939C), Offset(pivot.x - 5 * u, pivot.y - 18 * u), Size(10 * u, 10 * u), CornerRadius(2 * u)); drawRect(Color(0x66FFFFFF), Offset(pivot.x - 4 * u, pivot.y - 17 * u), Size(2 * u, 8 * u)) }
                        rotate(20f, end) {
                            drawRoundRect(if (shadow) dark else Color(0xFF2B2D31), Offset(end.x - 4 * u, end.y - 2 * u), Size(8 * u, 21 * u), CornerRadius(2 * u))
                            if (!shadow) { drawRoundRect(Color(0xFFE8C27A), Offset(end.x - 4 * u, end.y + 11 * u), Size(8 * u, 8 * u), CornerRadius(1.5f * u)); drawLine(Color(0xFFD9DCE1), end + Offset(4 * u, 4 * u), end + Offset(8 * u, 7 * u), 1.4f * u, StrokeCap.Round) }
                        }
                    }
                    translate(lift, lift) { arm(true) }
                    drawCircle(base, 13 * u, pivot); drawCircle(Color(0x66FFFFFF), 12.6f * u, pivot, style = Stroke(0.7f * u))
                    arm(false)
                    drawCircle(Color(0xFFC9CED6), 5.5f * u, pivot); drawCircle(Color(0xFF6D727B), 2 * u, pivot)
                }
            })
        }
        Row(Modifier.padding(top = 5.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xD9161618)).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Key(Ic.Prev, "Previous song", Color.White, 40.dp, 22.dp, click = s.prev)
            Title(s, words(FontFamily.SansSerif, 12, Color.White).copy(textAlign = TextAlign.Center), Modifier.width(88.dp).then(s.grip))
            Key(Ic.Next, "Next song", Color.White, 40.dp, 22.dp, click = s.next); More(s, Color.White, 34.dp, height = 40.dp)
        }
    }
}

@Composable
private fun Accent(s: Skin) {
    val (deep, glow) = rememberCoverColours(s.song)
    val a by androidx.compose.animation.animateColorAsState(deep, label = "deep")
    val b by androidx.compose.animation.animateColorAsState(glow, label = "glow")
    val card = RoundedCornerShape(20.dp)
    Column(Modifier.width(216.dp).clip(card).background(Brush.linearGradient(listOf(lerp(a, b, 0.24f), a, lerp(a, Color.Black, 0.5f)))).border(0.8.dp, Color(0x33FFFFFF), card).padding(start = 13.dp, end = 13.dp, top = 13.dp, bottom = 9.dp)) {
        Box(Modifier.fillMaxWidth().then(s.grip)) { Box(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(RoundedCornerShape(11.dp))) { Cover(s.song, Modifier.fillMaxWidth().wrapContentHeight(Alignment.CenterVertically, unbounded = true), 0.dp) } }
        Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).then(s.grip)) { Title(s, words(AnekType, 17, Color.White, FontWeight.SemiBold)); Artist(s, words(AnekType, 13, Color(0xD9FFFFFF))) }
            More(s, Color.White, 34.dp, b, 42.dp)
        }
        SkinSeek(s.at, s.dur, s.seek, Modifier.fillMaxWidth().height(20.dp)) { at ->
            val u = 1.dp.toPx(); val y = size.height / 2
            drawLine(Color(0x40FFFFFF), Offset(1.5f * u, y), Offset(size.width - 1.5f * u, y), 3 * u, StrokeCap.Round); if (at > 0) drawLine(b, Offset(1.5f * u, y), Offset(1.5f * u + (size.width - 3 * u) * at, y), 3 * u, StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Key(Ic.Prev, "Previous song", Color.White, 46.dp, 28.dp, b, click = s.prev)
            Hit(s.playLabel, Modifier.size(66.dp), s.play) {
                Box(Modifier.fillMaxSize().live {
                    val r = size.minDimension / 2
                    val halo = Brush.radialGradient(0f to b, 0.68f to b.copy(alpha = 0.75f), 1f to Color.Transparent, radius = r)
                    onDrawBehind { s.beat.frame; drawCircle(halo, r, alpha = 0.22f + 0.78f * s.beat.levels.bass.coerceIn(0f, 1f)); drawCircle(b, r * 0.72f) }
                })
                Icon(s.playIcon, null, Modifier.size(28.dp), tint = Color(0xFF101010))
            }
            Key(Ic.Next, "Next song", Color.White, 46.dp, 28.dp, b, click = s.next)
        }
    }
}

@Composable
private fun Hud(s: Skin) {
    val cyan = Color(0xFF00F0FF); val pink = Color(0xFFFF2BA6)
    val cut: Shape = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp, topEnd = 4.dp, bottomStart = 4.dp)
    Column(Modifier.width(318.dp).clip(cut).painted {
        val u = 1.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color(0xF20A1020), Color(0xF2050810))))
        val g = 16 * u; var x = g; while (x < size.width) { drawRect(cyan.copy(alpha = 0.055f), Offset(x, 0f), Size(1f, size.height)); x += g }
        var y = g; while (y < size.height) { drawRect(cyan.copy(alpha = 0.055f), Offset(0f, y), Size(size.width, 1f)); y += g }
        fun strip(c: Color, l: Float, r: Float, y: Float) { soften(c.copy(alpha = 0.7f), 4 * u) { drawRect(l, y - 1.5f * u, r, y + 1.5f * u, it) }; drawLine(c, Offset(l, y), Offset(r, y), 2.6f * u) }
        strip(pink, size.width - 74 * u, size.width - 14 * u, 3.5f * u); strip(cyan, 14 * u, 50 * u, size.height - 3.5f * u)
    }.border(1.2.dp, Brush.linearGradient(listOf(cyan, pink)), cut).padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 11.dp)) {
        Column(Modifier.fillMaxWidth().then(s.grip)) {
            Title(s, words(CyberType, 17, Color.White, FontWeight.SemiBold, Shadow(cyan.copy(alpha = 0.8f), blurRadius = 12f))); Artist(s, words(CyberType, 12, cyan))
            Text("${s.facts.khz}kHz // ${if (s.facts.kbps > 0) "${s.facts.kbps}kbps // " else ""}VOL ${s.facts.volume}%${if (s.facts.kind.isEmpty() || s.facts.kind.length > 5) "" else " // ${s.facts.kind}"}", Modifier.padding(top = 2.dp), style = words(FontFamily.Monospace, 10, lerp(pink, Color.White, 0.15f)), maxLines = 1, softWrap = false)
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(42.dp).live {
                val p = Path(); val thin = Stroke(1.2.dp.toPx()); val wide = Stroke(4.5.dp.toPx()); val line = Stroke(1.5.dp.toPx()); val shift = 1.8.dp.toPx()
                onDrawBehind {
                    s.beat.frame
                    val n = 74
                    val from = waveStart(s.beat.wave, 1200)
                    p.rewind()
                    for (i in 0..n) { val v = s.beat.wave[(from + i * 22).coerceAtMost(4095)].coerceIn(-1f, 1f); val y = (size.height / 2 - v * size.height * 0.62f).coerceIn(0f, size.height); if (i == 0) p.moveTo(0f, y) else p.lineTo(size.width * i / n, y) }
                    drawRect(cyan, Offset(0f, size.height / 2), Size(size.width, 1f), alpha = 0.25f)
                    translate(shift, 0f) { drawPath(p, pink, 0.75f, thin) }
                    drawPath(p, cyan, 0.14f, wide); drawPath(p, cyan, style = line)
                }
            })
        }
        SkinSeek(s.at, s.dur, s.seek, Modifier.fillMaxWidth().height(20.dp)) { at -> val n = 40; val w = size.width / n; val h = 5.dp.toPx(); for (i in 0 until n) drawRect(cyan, Offset(i * w, (size.height - h) / 2), Size(w * 0.7f, h), alpha = if (i < at * n) 1f else 0.18f) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val c = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
            @Composable fun RowScope.cell(icon: ImageVector, label: String, tone: Color, click: () -> Unit) = Hit(label, Modifier.weight(1f).height(40.dp).clip(c).border(1.dp, tone, c), click) { down -> Box(Modifier.fillMaxSize().background(tone.copy(alpha = if (down) 0.5f else 0.09f)), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(21.dp), tint = if (down) Color.White else tone) } }
            cell(Ic.Prev, "Previous song", cyan, s.prev); cell(s.playIcon, s.playLabel, pink, s.play); cell(Ic.Next, "Next song", cyan, s.next); cell(Ic.More, s.moreLabel, cyan, s.tray)
        }
    }
}

// A little creature of Dhun's own: a walking speaker. Standing, and with its arms up.
private val critter = listOf(
    listOf("..######..", ".########.", ".##.##.##.", ".########.", "####..####", "###.##.###", ".##.##.##.", ".###..###.", ".########.", "..##..##..", ".###..###."),
    listOf("#.######.#", "##########", ".##.##.##.", ".########.", ".###..###.", ".##.##.##.", ".##.##.##.", ".###..###.", ".########.", ".##....##.", "###....###"),
)
private val pixPrev = listOf("#......#", "#....###", "#..#####", "#.######", "#..#####", "#....###", "#......#")
private val pixPlay = listOf("##......", "####....", "######..", "########", "######..", "####....", "##......")
private val pixPause = listOf("###..###", "###..###", "###..###", "###..###", "###..###", "###..###", "###..###")
private val pixMore = listOf("........", "........", "........", "##.##.##", "##.##.##", "........", "........")

private fun DrawScope.pixels(rows: List<String>, at: Offset, step: Float, colour: Color, flip: Boolean = false) {
    // Whole runs are drawn at once, so no hairlines show between the pixels.
    rows.forEachIndexed { y, line -> val row = if (flip) line.reversed() else line; var x = 0; while (x < row.length) { if (row[x] != '#') { x++; continue }; var e = x; while (e < row.length && row[e] == '#') e++; drawRect(colour, Offset(at.x + x * step, at.y + y * step), Size((e - x) * step, step + 0.6f)); x = e } }
}

@Composable
private fun Handheld(s: Skin) {
    val dark = Color(0xFF26301A); val soft = Color(0xFF6F7F3A)
    val dots = remember(s.song.title, s.song.artist) { DotText(s.song.title + (if (s.song.artist.isBlank()) "" else " - " + s.song.artist)) }
    val case = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 36.dp)
    Column(Modifier.width(240.dp).clip(case).painted {
        val u = 1.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color(0xFFDDDAD0), Color(0xFFBDB9AD))))
        // Moulded edges, and a row of slots for the sound
        drawRect(Color(0x99FFFFFF), Offset.Zero, Size(size.width, 1.5f * u)); drawRect(Color(0x40000000), Offset(0f, size.height - 3 * u), Size(size.width, 3 * u))
        for (k in 0 until 9) { val x = 82 * u + k * 9 * u; drawRoundRect(Color(0xFF8E8A7E), Offset(x, size.height - 14 * u), Size(6 * u, 3 * u), CornerRadius(1.5f * u)); drawRect(Color(0x80FFFFFF), Offset(x + u, size.height - 10.8f * u), Size(4 * u, 0.8f * u)) }
    }.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 21.dp)) {
        Box(Modifier.size(216.dp, 134.dp).then(s.grip).semantics { contentDescription = s.song.title + ", " + s.song.artist }.clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 22.dp)).painted(s.playing) {
            val u = 1.dp.toPx()
            drawRect(Color(0xFF55525E)); drawRect(Color(0x66000000), Offset.Zero, Size(size.width, 2 * u))
            drawRect(Color(0xFF7A2348), Offset(12 * u, 6 * u), Size(166 * u, 1.5f * u)); drawRect(Color(0xFF3B437A), Offset(12 * u, 9 * u), Size(166 * u, 1.5f * u))
            val lamp = Offset(194 * u, 8.2f * u)
            if (s.playing) soften(Color(0xCCFF3B30), 3 * u) { drawCircle(lamp.x, lamp.y, 4 * u, it) }
            drawCircle(if (s.playing) Color(0xFFFF3B30) else Color(0xFF3A1416), 2.6f * u, lamp)
            drawRect(Brush.linearGradient(listOf(Color(0xFFAFBE62), Color(0xFF9BAB52))), Offset(12 * u, 16 * u), Size(192 * u, 108 * u))
            drawRect(Color(0x40141A08), Offset(12 * u, 16 * u), Size(192 * u, 2 * u)); drawRect(Color(0x33141A08), Offset(12 * u, 16 * u), Size(2 * u, 108 * u))
        }) {
            Box(Modifier.offset(12.dp, 16.dp).size(192.dp, 108.dp).live {
                val step = 2.dp.toPx()
                onDrawBehind {
                    s.beat.frame
                    val cols = 96
                    if (dots.plain) dots.draw(this, Offset(4 * step, 4 * step), 88 * step, step * 1.25f, dark, s.beat.time, round = false, moving = s.playing) else dots.draw(this, Offset(4 * step, 1.5f * step), 88 * step, step * 0.62f, dark, s.beat.time, round = false, moving = s.playing)
                    val floor = size.height - 7 * step
                    // The creature hops to the beat on the left. The equaliser is on the right.
                    val lift = (4 * s.beat.hop * (2 - s.beat.hop) * 2).roundToInt()
                    val up = s.playing && (lift > 1 || (s.beat.time * 2).toInt() % 2 == 0)
                    drawRect(soft, Offset(7 * step, floor), Size(16 * step, step), alpha = 0.5f)
                    pixels(critter[if (up) 1 else 0], Offset(5 * step, floor - (11 * 2 + lift) * step), step * 2, dark)
                    for (i in 0 until 10) { val l = (s.beat.levels.bar[i * 24 / 10] * 9).roundToInt(); for (k in 0 until 9) drawRect(if (k < l || k == 0) dark else soft, Offset((33 + i * 6) * step, floor - (k * 3 + 2) * step), Size(5 * step, 2 * step), alpha = if (k < l || k == 0) 1f else 0.22f) }
                    drawRect(soft, Offset(4 * step, size.height - 5 * step), Size(88 * step, 2 * step), alpha = 0.4f); drawRect(dark, Offset(4 * step, size.height - 5 * step), Size((s.at * 88).roundToInt() * step, 2 * step))
                }
            })
        }
        Row(Modifier.fillMaxWidth().padding(top = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun pad(rows: List<String>, label: String, colour: Color, flip: Boolean = false, click: () -> Unit) = Hit(label, Modifier.size(48.dp, 45.dp), click) { down ->
                Box(Modifier.fillMaxSize().painted(rows, down, colour) {
                    val u = 3.dp.toPx(); val y = if (down) 2 * u else 0f; val w = size.width / u
                    // A square with its corners stepped off, a lit top edge, and a darker side below
                    val under = lerp(colour, Color.Black, 0.5f)
                    if (!down) { drawRect(under, Offset(u, 2 * u), Size((w - 2) * u, 13 * u)); drawRect(under, Offset(0f, 3 * u), Size(w * u, 11 * u)) }
                    drawRect(colour, Offset(u, y), Size((w - 2) * u, 13 * u)); drawRect(colour, Offset(0f, y + u), Size(w * u, 11 * u))
                    drawRect(lerp(colour, Color.White, 0.16f), Offset(u, y), Size((w - 2) * u, u))
                    pixels(rows, Offset(4 * u, y + 3 * u), u, Color(0xFFF1EDE1), flip)
                })
            }
            val plum = Color(0xFF7A2348); val slate = Color(0xFF3E4152)
            pad(pixPrev, "Previous song", slate, click = s.prev); pad(if (s.playing) pixPause else pixPlay, s.playLabel, plum, click = s.play); pad(pixPrev, "Next song", slate, true, s.next); pad(pixMore, s.moreLabel, slate, click = s.tray)
        }
    }
}

@Composable
private fun Paper(s: Skin) {
    val ink = Color(0xFF1A1916); val quiet = Color(0xFF5A564C)
    // Indian scripts have no italics of their own, and slanting them looks wrong.
    val latin = remember(s.song.artist) { plainLetters(s.song.artist) != null }
    Column(Modifier.width(306.dp).painted {
        val u = 1.dp.toPx()
        drawRect(Color(0xFFF4EFE3))
        // Specks and short fibres, as in uncoated paper
        for (i in 0 until 900) drawCircle(if (i % 3 == 0) Color.White else Color(0xFF8A7F68), u * (0.25f + 0.4f * grain(i, 1)), Offset(grain(i, 2) * size.width, grain(i, 3) * size.height), alpha = 0.14f)
        for (i in 0 until 70) { val a = grain(i, 6) * 6.28f; val o = Offset(grain(i, 4) * size.width, grain(i, 5) * size.height); drawLine(Color(0xFF9C9078), o, o + Offset(cos(a), sin(a)) * (5 * u), 0.5f * u, alpha = 0.22f) }
        drawRect(Color(0xFFCFC7B4), style = Stroke(u)); drawRect(ink, Offset(20 * u, 11 * u), Size(size.width - 40 * u, 1.4f * u))
    }.padding(start = 20.dp, end = 20.dp, top = 19.dp, bottom = 6.dp)) {
        Column(Modifier.fillMaxWidth().then(s.grip)) { Title(s, words(FontFamily.Serif, 21, ink)); Artist(s, words(FontFamily.Serif, 14, quiet).copy(fontStyle = if (latin) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal), Modifier.padding(top = 1.dp)) }
        SkinSeek(s.at, s.dur, s.seek, Modifier.padding(top = 3.dp).fillMaxWidth().height(20.dp)) { at -> val u = 1.dp.toPx(); val y = size.height / 2; drawRect(Color(0xFFB8AF9B), Offset(0f, y - u / 2), Size(size.width, u)); drawRect(ink, Offset(0f, y - u), Size(size.width * at, 2 * u)) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(time(s.pos) + " of " + time(s.dur), Modifier.weight(1f), style = words(FontFamily.Serif, 13, quiet), maxLines = 1)
            Row(Modifier.offset(x = 9.dp)) { ThreeKeys(s, ink, 42.dp, 23.dp); More(s, ink, 34.dp, height = 42.dp) }
        }
    }
}

@Composable
private fun Invisible(s: Skin) {
    var shown by remember { mutableIntStateOf(if (s.still) 0 else 1) }
    LaunchedEffect(shown, s.more, s.playing) { if (shown > 0 && !s.more) { delay(4000); shown = 0 } }
    val on = shown > 0 || s.more
    val case = RoundedCornerShape(16.dp)
    val shade = Shadow(Color.Black, Offset(0f, 1.5f), 9f)
    // Drawn three times over, the soft shadow becomes a dark edge that holds up on a white screen too.
    val halo = Modifier.drawWithContent { repeat(3) { this@drawWithContent.drawContent() } }.padding(horizontal = 6.dp, vertical = 1.dp)
    // Words too long to fit fade out. Cutting them off would cut their shadow into a hard box.
    val fade = Modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithCache {
        val edge = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - 22.dp.toPx(), size.width)
        onDrawWithContent { drawContent(); drawRect(edge, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn) }
    }
    @Composable fun line(text: String, style: TextStyle) = Text(text, (if (s.playing && !s.still) Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 2000) else Modifier.fillMaxWidth()).then(halo), style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
    Box(Modifier.width(300.dp)) {
        androidx.compose.animation.AnimatedVisibility(on, Modifier.matchParentSize(), fadeIn(), fadeOut()) { Box(Modifier.fillMaxSize().clip(case).background(Color(0xCC141720)).border(0.8.dp, Color(0x40FFFFFF), case)) }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            // Touching the words brings the buttons in; touching them again opens Dhun.
            Column(Modifier.fillMaxWidth().then(s.grip).then(fade)) { line(s.song.title, words(AnekType, 22, Color.White, FontWeight.SemiBold, shade)); line(s.song.artist, words(AnekType, 15, Color.White, shadow = shade)) }
            androidx.compose.animation.AnimatedVisibility(on, enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { ThreeKeys(s, Color.White, 46.dp, 26.dp); Key(Ic.Open, "Open Dhun", Color.White, 46.dp, 22.dp, click = s.open); More(s, Color.White, 46.dp) }
            }
        }
    }
    // A tap on the words is reported here by the floating window.
    LaunchedEffect(Shared.floatTaps) { if (Shared.floatTaps > 0) shown++ }
}

// ---------- choosing one ----------

private val pictures = mapOf(
    FloatShape.Metal to R.drawable.skin_metal, FloatShape.Cassette to R.drawable.skin_cassette, FloatShape.Terminal to R.drawable.skin_terminal, FloatShape.HiFi to R.drawable.skin_hifi,
    FloatShape.Glass to R.drawable.skin_glass, FloatShape.Ticker to R.drawable.skin_ticker, FloatShape.Vinyl to R.drawable.skin_vinyl, FloatShape.Accent to R.drawable.skin_accent,
    FloatShape.Hud to R.drawable.skin_hud, FloatShape.Handheld to R.drawable.skin_handheld, FloatShape.Paper to R.drawable.skin_paper, FloatShape.Invisible to R.drawable.skin_invisible,
)

/**
 * Pictures of the skins, for choosing one in Settings. They are ready-made (see SkinPictures.kt in the debug sources), because twelve live
 * skins on one screen were enough to bring down a graphics driver.
 */
@Composable
fun SkinChooser(modifier: Modifier = Modifier) {
    val c = androidx.compose.material3.MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val across = (maxWidth / 178.dp).toInt().coerceIn(2, 4)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FloatShape.entries.filter { it.skin }.chunked(across).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { k ->
                        val on = Shared.shape == k && !Shared.shapeSurprise
                        Column(Modifier.weight(1f).clip(soft(12.dp)).background(if (on) c.secondaryContainer else Color.Transparent).selectable(on, role = Role.RadioButton) { Shared.changeSurprise(false); Shared.changeShape(k) }.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            AsyncImage(pictures.getValue(k), null, Modifier.fillMaxWidth().aspectRatio(16f / 9).clip(soft(9.dp)).background(c.surfaceContainerHigh).then(if (on) Modifier.border(2.dp, c.primary, soft(9.dp)) else Modifier))
                            Text(k.label, Modifier.padding(vertical = 4.dp), style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = if (on) c.onSecondaryContainer else c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Lays something out at its full size, then scales it to fit. */
fun Modifier.shrink(w: Dp, h: Dp, most: Float = 1f) = layout { m, _ ->
    val p = m.measure(Constraints())
    val k = minOf(w.toPx() / p.width, h.toPx() / p.height, most)
    layout((p.width * k).roundToInt(), (p.height * k).roundToInt()) { p.placeWithLayer(0, 0) { scaleX = k; scaleY = k; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) } }
}
