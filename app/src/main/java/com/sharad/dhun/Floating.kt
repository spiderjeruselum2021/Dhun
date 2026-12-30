package com.sharad.dhun

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.media3.common.Player
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** The small player that stays over other apps. It lives in the playback service, so it works without the app's screen. */
object Floating {
    private var window: FloatWindow? = null
    var service: Context? = null
    var player: Player? = null

    fun allowed(ctx: Context) = Settings.canDrawOverlays(ctx)

    fun askPermission(ctx: Context) {
        val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName))
        runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) } }
    }

    fun show(): Boolean {
        val ctx = service ?: return false
        val p = player ?: return false
        if (window != null) return true
        if (p.mediaItemCount == 0 || !allowed(ctx)) return false
        if (Shared.shapeSurprise) Shared.rollShape()
        return runCatching { window = FloatWindow(ctx, p).also { it.open() } }.onFailure { window = null }.isSuccess
    }

    fun hide() { window?.close(); window = null }
}

private class FloatWindow(private val service: Context, private val player: Player) : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val ctx = service.createDisplayContext(service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START; x = Shared.floatX; y = Shared.floatY; title = "Dhun floating player" }
    private val view = ComposeView(ctx)
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            // Nothing needs to move while the screen is off.
            registry.currentState = if (i?.action == Intent.ACTION_SCREEN_OFF) Lifecycle.State.CREATED else Lifecycle.State.RESUMED
        }
    }

    private val turned = object : android.content.ComponentCallbacks {
        override fun onConfigurationChanged(c: android.content.res.Configuration) { view.postDelayed({ place() }, 300) }
        @Deprecated("Deprecated in Java") override fun onLowMemory() {}
    }

    fun open() {
        ctx.registerComponentCallbacks(turned)
        saved.performRestore(Bundle())
        registry.currentState = Lifecycle.State.CREATED
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setContent { DhunTheme(true) { LaunchedEffect(Shared.shape) { place() }; FloatPlayer(player, ::drag, ::drop, ::openApp) { Floating.hide() } } }
        wm.addView(view, params)
        view.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob -> if (r - l != or - ol || b - t != ob - ot) view.post { place() } }
        registry.currentState = Lifecycle.State.RESUMED
        service.registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) })
    }

    fun close() {
        Shared.floatX = homeX
        Shared.floatY = homeY
        runCatching { service.unregisterReceiver(screen) }
        runCatching { ctx.unregisterComponentCallbacks(turned) }
        registry.currentState = Lifecycle.State.DESTROYED
        runCatching { wm.removeView(view) }
    }

    private var held = false

    /** Where it was last put by hand. Opening the tray or turning the screen may push it aside, and afterwards it comes back here. */
    private var homeX = params.x
    private var homeY = params.y

    private fun drag(dx: Int, dy: Int) {
        held = true
        val x = homeX; val y = homeY
        homeX = params.x + dx; homeY = params.y + dy
        place()
        // The ticker only ever sits at an edge, so moving it doesn't change where the other skins go.
        if (Shared.shape == FloatShape.Ticker) { homeX = x; homeY = y } else { homeX = params.x; homeY = params.y }
    }

    /** The finger has let go. The ticker snaps to whichever edge is nearer. */
    private fun drop() {
        if (!held) return
        held = false
        if (Shared.shape == FloatShape.Ticker) { Shared.changeDock(params.y + view.height / 2 > room().height() / 2); place() }
    }

    /** The part of the screen between the status bar and the navigation bar. */
    private fun room(): android.graphics.Rect {
        val m = wm.currentWindowMetrics
        val i = m.windowInsets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars())
        return android.graphics.Rect(0, 0, m.bounds.width() - i.left - i.right, m.bounds.height() - i.top - i.bottom)
    }

    private fun place() {
        if (!view.isAttachedToWindow) return
        val area = room()
        val low = (area.height() - view.height).coerceAtLeast(0)
        val docked = Shared.shape == FloatShape.Ticker && !held
        params.width = if (Shared.shape == FloatShape.Ticker) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT
        params.x = if (docked) 0 else homeX.coerceIn(0, (area.width() - view.width).coerceAtLeast(0))
        params.y = if (docked) (if (Shared.dockBottom) low else 0) else homeY.coerceIn(0, low)
        wm.updateViewLayout(view, params)
    }

    private fun openApp() {
        service.startActivity(Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}

/** Dragging moves the window; a plain tap opens Dhun. Screen coordinates are used because the window itself moves. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.handle(drag: (Int, Int) -> Unit, drop: () -> Unit, tap: () -> Unit): Modifier {
    var x = 0f; var y = 0f; var moved = 0f
    return semantics { onClick("Open Dhun") { tap(); true } }.pointerInteropFilter { e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x = e.rawX; y = e.rawY; moved = 0f }
            MotionEvent.ACTION_MOVE -> {
                val dx = (e.rawX - x).roundToInt(); val dy = (e.rawY - y).roundToInt()
                moved += abs(dx) + abs(dy)
                x += dx; y += dy
                if (moved > 12) drag(dx, dy)
            }
            MotionEvent.ACTION_UP -> { drop(); if (moved <= 12) tap() }
            MotionEvent.ACTION_CANCEL -> drop()
        }
        true
    }
}

@Composable
private fun FloatPlayer(p: Player, drag: (Int, Int) -> Unit, drop: () -> Unit, open: () -> Unit, close: () -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { Live.place = { p.currentPosition / 1000f } }
    DisposableEffect(p) {
        val l = object : Player.Listener { override fun onEvents(player: Player, events: Player.Events) { tick++ } }
        p.addListener(l)
        onDispose { p.removeListener(l) }
    }
    val song = remember(tick) { p.currentMediaItem?.let { m -> Song(m.mediaId, m.mediaMetadata.title?.toString().orEmpty(), m.mediaMetadata.artist?.toString().orEmpty(), m.mediaMetadata.albumTitle?.toString().orEmpty()) } }
    if (song == null) { LaunchedEffect(Unit) { close() }; return }
    val playing = remember(tick) { p.playWhenReady && p.playbackState != Player.STATE_ENDED && p.playbackState != Player.STATE_IDLE }
    val repeat = remember(tick) { p.repeatMode }
    var pos by remember { mutableLongStateOf(p.currentPosition) }
    LaunchedEffect(p, playing, tick) { do { pos = p.currentPosition; delay(400) } while (playing) }
    var eqOpen by remember { mutableStateOf(false) }
    // The invisible skin first shows its buttons, which include one that opens Dhun.
    val grip = remember(p) { Modifier.handle(drag, drop) { if (Shared.shape == FloatShape.Invisible) Shared.floatTaps++ else open() } }
    val c = MaterialTheme.colorScheme
    val small = Shared.floatSmall

    fun playPause() {
        if (playing) p.pause() else {
            if (p.playbackState == Player.STATE_IDLE) p.prepare()
            if (p.playbackState == Player.STATE_ENDED) p.seekToDefaultPosition(0)
            p.play()
        }
    }

    if (Shared.shape.skin) return SkinPlayer(p, song, playing, repeat, pos, { pos = it }, grip, ::playPause, open, close)
    if (Shared.shape != FloatShape.Classic) return Column(horizontalAlignment = Alignment.Start) {
        ShapedPlayer(p, song, playing, repeat, pos, eqOpen, grip, ::playPause, { eqOpen = !eqOpen }, close)
        if (eqOpen && !small) Surface(Modifier.padding(top = 6.dp).width(320.dp), shape = soft(12.dp), color = c.surfaceContainer, contentColor = c.onSurface) {
            Column(Modifier.border(1.dp, c.outlineVariant, soft(12.dp)).padding(8.dp)) {
                SeekRow(p, pos) { pos = it }
                EqPanel()
            }
        }
    }

    Surface(Modifier.width(if (small) 316.dp else 320.dp), shape = soft(12.dp), color = c.surfaceContainer, contentColor = c.onSurface, shadowElevation = 6.dp) {
        Column(Modifier.border(1.dp, c.outlineVariant, soft(12.dp)).padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Visual(song, null, Shared.viz, playing, Modifier.size(if (small) 40.dp else 76.dp, 40.dp).clip(soft(5.dp)))
                Column(Modifier.weight(1f).then(grip).padding(horizontal = 10.dp, vertical = 2.dp)) {
                    Text(song.title, Modifier.basicMarquee(), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (small) {
                    Small(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play") { playPause() }
                    Small(Ic.Next, "Next song") { p.seekToNextMediaItem() }
                }
                Small(if (small) Ic.Down else Ic.Up, if (small) "Larger" else "Smaller") { Shared.changeSmall(!small) }
                Small(Ic.Close, "Close floating player") { close() }
            }
            if (!small) {
                SeekRow(p, pos) { pos = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Small(Ic.Shuffle, if (Shared.shuffle) "Turn shuffle off" else "Turn shuffle on", if (Shared.shuffle) c.primary else c.onSurfaceVariant) { Shared.toggleShuffle(p) }
                    Small(Ic.Prev, "Previous song", big = true) { p.seekToPrevious() }
                    Small(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", c.primary, true) { playPause() }
                    Small(Ic.Next, "Next song", big = true) { p.seekToNextMediaItem() }
                    Small(if (repeat == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat, when (repeat) { Player.REPEAT_MODE_OFF -> "Repeat is off"; Player.REPEAT_MODE_ALL -> "Repeating the queue"; else -> "Repeating this song" }, if (repeat == Player.REPEAT_MODE_OFF) c.onSurfaceVariant else c.primary) { Shared.cycleRepeat(p) }
                    Small(Ic.Visuals, "Change visual style") { Shared.changeViz(nextStyle(Shared.viz, 1)) }
                    Small(Ic.Dice, "Random skin") { Shared.rollShape() }
                    Small(Ic.Tune, if (eqOpen) "Hide equaliser" else "Show equaliser", if (Shared.eq.on) c.primary else c.onSurfaceVariant) { eqOpen = !eqOpen }
                }
                if (eqOpen) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = c.outlineVariant)
                    EqPanel()
                }
            }
        }
    }
}

@Composable
private fun SeekRow(p: Player, pos: Long, moved: (Long) -> Unit) {
    val c = MaterialTheme.colorScheme
    val dur = p.duration.takeIf { it > 0 } ?: 1L
    var held by remember { mutableStateOf<Float?>(null) }
    val at = held ?: (pos.toFloat() / dur).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(time((at * dur).toLong()), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        Slider(at, { held = it }, Modifier.semantics { contentDescription = "Position in the song" }.weight(1f).height(34.dp).padding(horizontal = 8.dp), onValueChangeFinished = { held?.let { p.seekTo((it * dur).toLong()); moved((it * dur).toLong()) }; held = null })
        Text(time(dur), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
    }
}

@Composable
private fun EqPanel() {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(Shared.enh.on, { Shared.changeEnh(Shared.enh.copy(on = !Shared.enh.on)) }, { Text("Enhance") })
        FilterChip(!Shared.eq.on, { Shared.changeEq(Shared.eq.copy(on = !Shared.eq.on)) }, { Text("Equaliser off") })
        Eq.presets.drop(1).forEach { e -> FilterChip(Shared.eq.on && Shared.eq.name == e.name, { Shared.changeEq(e) }, { Text(e.name) }) }
    }
    EqFaders(104.dp, Modifier.padding(top = 4.dp))
}

/** The outline as a path. [r] is the size of the inner circle and [centre] is where it sits. */
private fun pathOf(points: FloatArray, r: Float, centre: Offset) = Path().apply {
    points.forEachIndexed { i, v ->
        val a = (i * 2 * Math.PI / points.size).toFloat()
        val x = centre.x + r * v * kotlin.math.sin(a)
        val y = centre.y - r * v * kotlin.math.cos(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** How far an outline reaches left, up, right and down from its centre. */
private fun reach(points: FloatArray): FloatArray {
    val e = FloatArray(4)
    points.forEachIndexed { i, v ->
        val a = (i * 2 * Math.PI / points.size).toFloat()
        val x = v * kotlin.math.sin(a); val y = -v * kotlin.math.cos(a)
        e[0] = maxOf(e[0], -x); e[1] = maxOf(e[1], -y); e[2] = maxOf(e[2], x); e[3] = maxOf(e[3], y)
    }
    return e
}

@Composable
private fun SkinPlayer(p: Player, song: Song, playing: Boolean, repeat: Int, pos: Long, moved: (Long) -> Unit, grip: Modifier, playPause: () -> Unit, open: () -> Unit, close: () -> Unit) {
    val kind = Shared.shape
    var more by remember { mutableStateOf(false) }
    var eq by remember { mutableStateOf(false) }
    val dur = p.duration.takeIf { it > 0 } ?: 1L
    val beat = rememberBeat(playing, kind)
    val facts = rememberFacts(p, song, playing, kind)
    val at = (pos.toFloat() / dur).coerceIn(0f, 1f)
    val seek = { v: Float -> val ms = (v * dur).toLong(); p.seekTo(ms); moved(ms) }
    val here = LocalDensity.current
    val slim = kind == FloatShape.Ticker
    val look = trayOf(kind, Shared.amber)
    val back = look.back; val ink = look.ink; val lit = look.lit
    val tray: @Composable () -> Unit = {
        if (more) MaterialTheme(MaterialTheme.colorScheme.copy(primary = lit, onPrimary = back, onSurface = ink, onSurfaceVariant = ink.copy(alpha = 0.85f), outline = ink.copy(alpha = 0.6f), outlineVariant = ink.copy(alpha = 0.3f), secondaryContainer = ink.copy(alpha = 0.25f), onSecondaryContainer = ink, surfaceContainerHighest = ink.copy(alpha = 0.3f)), typography = MaterialTheme.typography) {
            Column(Modifier.padding(vertical = 5.dp).width(look.width).clip(look.shape).background(back).border(1.dp, look.edge, look.shape).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(time(pos), style = MaterialTheme.typography.labelSmall, color = ink)
                    SkinSeek(at, dur, seek, Modifier.weight(1f).height(36.dp).padding(horizontal = 10.dp)) { v ->
                        val u = 1.dp.toPx(); val y = size.height / 2; val x = 6 * u + (size.width - 12 * u) * v
                        drawLine(ink, Offset(0f, y), Offset(size.width, y), 3 * u, StrokeCap.Round, alpha = 0.28f)
                        drawLine(lit, Offset(0f, y), Offset(x, y), 3 * u, StrokeCap.Round); drawCircle(lit, 6.5f * u, Offset(x, y))
                    }
                    Text(time(dur), style = MaterialTheme.typography.labelSmall, color = ink)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Small(Ic.Shuffle, if (Shared.shuffle) "Turn shuffle off" else "Turn shuffle on", if (Shared.shuffle) lit else ink.copy(alpha = 0.75f)) { Shared.toggleShuffle(p) }
                    Small(if (repeat == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat, when (repeat) { Player.REPEAT_MODE_OFF -> "Repeat is off"; Player.REPEAT_MODE_ALL -> "Repeating the queue"; else -> "Repeating this song" }, if (repeat == Player.REPEAT_MODE_OFF) ink.copy(alpha = 0.75f) else lit) { Shared.cycleRepeat(p) }
                    Small(Ic.Tune, if (eq) "Hide equaliser" else "Show equaliser", if (eq || Shared.eq.on) lit else ink) { eq = !eq }
                    if (kind == FloatShape.Metal) Small(Ic.Palette, if (Shared.amber) "Green display" else "Amber display", lit) { Shared.changeAmber(!Shared.amber) }
                    Small(Ic.Dice, "Random skin", ink) { Shared.rollShape() }
                    if (!slim) Small(if (Shared.floatSmall) Ic.Up else Ic.Down, if (Shared.floatSmall) "Larger" else "Smaller", ink) { Shared.changeSmall(!Shared.floatSmall) }
                    Small(Ic.Close, "Close floating player", ink, onClick = close)
                }
                if (eq) EqPanel()
            }
        }
    }
    Column(horizontalAlignment = if (slim) Alignment.CenterHorizontally else Alignment.Start) {
        // At the bottom edge the tray opens upwards.
        if (slim && Shared.dockBottom) tray()
        // Very large text settings would push the parts of a skin out of place, so they are limited here.
        CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(here.density * (if (Shared.floatSmall && !slim) 0.76f else 1f), here.fontScale.coerceAtMost(1.1f))) {
            SkinBody(kind, Skin(song, playing, at, pos, dur, beat, facts, grip, more, playPause, { p.seekToPrevious() }, { p.seekToNextMediaItem() }, { more = !more }, open, seek))
        }
        if (!(slim && Shared.dockBottom)) tray()
    }
}

/** The player in an unusual shape. The visual fills it, and the song's progress runs around the edge. */
@Composable
private fun ShapedPlayer(p: Player, song: Song, playing: Boolean, repeat: Int, pos: Long, eqOpen: Boolean, grip: Modifier, playPause: () -> Unit, tune: () -> Unit, close: () -> Unit) {
    val small = Shared.floatSmall
    val r = if (small) 48.dp else 104.dp
    val rim = 4.dp
    val points = remember(Shared.shape, Shared.shapeSeed) { outline(Shared.shape, Shared.shapeSeed) }
    val e = remember(points) { reach(points) }
    val d = LocalDensity.current.density
    val clip = remember(points, r, d) { GenericShape { _, _ -> addPath(pathOf(points, r.value * d, Offset((r.value * e[0] + rim.value) * d, (r.value * e[1] + rim.value) * d))) } }
    val colours = paletteOf(Shared.viz, if (Shared.viz.colours == VizColours.Cover) coverTint(song) else null)
    val white = Color.White
    val dim = Color(0xD9FFFFFF)
    val lit = colours[2]
    val dur = p.duration.takeIf { it > 0 } ?: 1L
    Box(Modifier.size(r * (e[0] + e[2]) + rim * 2, r * (e[1] + e[3]) + rim * 2)) {
        Visual(song, null, Shared.viz, playing, Modifier.fillMaxSize().clip(clip))
        // Darkens the middle so the buttons stay readable over any visual. Dragging and tapping happen here.
        Box(Modifier.fillMaxSize().clip(clip).background(Color(0x73060818)).then(grip))
        Canvas(Modifier.fillMaxSize()) {
            val k = r.toPx()
            val path = pathOf(points, k, Offset(k * e[0] + rim.toPx(), k * e[1] + rim.toPx()))
            drawPath(path, Color(0xFF1A1E45), style = Stroke(rim.toPx() * 1.5f, join = StrokeJoin.Round))
            val m = PathMeasure().apply { setPath(path, false) }
            val done = Path()
            m.getSegment(0f, m.length * (pos.toFloat() / dur).coerceIn(0f, 1f), done, true)
            drawPath(done, Brush.linearGradient(listOf(colours[1], lit)), style = Stroke(rim.toPx() * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Box(Modifier.offset(r * (e[0] - 1) + rim, r * (e[1] - 1) + rim).size(r * 2)) {
            if (small) {
                Small(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", white, true, Modifier.align(Alignment.Center), playPause)
                IconBtn(Ic.Up, "Larger", Modifier.align(Alignment.BottomCenter).size(28.dp), dim, size = 20.dp) { Shared.changeSmall(false) }
            } else Column(Modifier.fillMaxSize().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                IconBtn(Ic.Close, "Close floating player", Modifier.size(30.dp), dim, size = 18.dp, onClick = close)
                Column(Modifier.width(158.dp).then(grip), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(song.title, Modifier.basicMarquee(), style = MaterialTheme.typography.titleSmall, color = white, maxLines = 1)
                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Small(Ic.Prev, "Previous song", white, true) { p.seekToPrevious() }
                    Box(Modifier.size(54.dp).clip(CircleShape).background(lit).clickable(onClickLabel = if (playing) "Pause" else "Play", onClick = playPause), contentAlignment = Alignment.Center) {
                        Icon(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", Modifier.size(34.dp), tint = Color(0xFF0B0E26))
                    }
                    Small(Ic.Next, "Next song", white, true) { p.seekToNextMediaItem() }
                }
                Row {
                    val s = Modifier.size(34.dp)
                    IconBtn(Ic.Shuffle, if (Shared.shuffle) "Turn shuffle off" else "Turn shuffle on", s, if (Shared.shuffle) lit else dim, size = 19.dp) { Shared.toggleShuffle(p) }
                    IconBtn(if (repeat == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat, when (repeat) { Player.REPEAT_MODE_OFF -> "Repeat is off"; Player.REPEAT_MODE_ALL -> "Repeating the queue"; else -> "Repeating this song" }, s, if (repeat == Player.REPEAT_MODE_OFF) dim else lit, size = 19.dp) { Shared.cycleRepeat(p) }
                    IconBtn(Ic.Visuals, "Change visual style", s, dim, size = 19.dp) { Shared.changeViz(nextStyle(Shared.viz, 1)) }
                    IconBtn(Ic.Tune, if (eqOpen) "Hide equaliser" else "Show equaliser", s, if (eqOpen || Shared.eq.on) lit else dim, size = 19.dp, onClick = tune)
                }
                Row {
                    IconBtn(Ic.Dice, "Random skin", Modifier.size(32.dp), lit, size = 20.dp) { Shared.rollShape() }
                    IconBtn(Ic.Down, "Smaller", Modifier.size(32.dp), dim, size = 20.dp) { Shared.changeSmall(true) }
                }
            }
        }
    }
}

/** Little pictures of every shape, for choosing one in Settings. */
@Composable
fun ShapeChooser(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FloatShape.entries.filter { !it.skin }.forEach { k ->
            val on = Shared.shape == k && !Shared.shapeSurprise
            Column(Modifier.width(66.dp).clip(soft(10.dp)).background(if (on) c.secondaryContainer else Color.Transparent).selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton) { Shared.changeSurprise(false); Shared.changeShape(k, kotlin.random.Random.nextInt(1, 10_000)) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val seed = if (Shared.shape == k) Shared.shapeSeed else 8
                Spacer(Modifier.size(44.dp).drawWithCache {
                    val path = if (k == FloatShape.Classic) null else pathOf(outline(k, seed), size.width * 0.34f, Offset(size.width / 2, size.height / 2))
                    onDrawBehind {
                        if (path != null) drawPath(path, c.primary)
                        else drawRoundRect(c.primary, Offset(0f, size.height * 0.28f), Size(size.width, size.height * 0.44f), CornerRadius(size.height * 0.08f))
                    }
                })
                Text(k.label, style = MaterialTheme.typography.labelMedium, color = if (on) c.onSecondaryContainer else c.onSurface)
            }
        }
    }
}

@Composable
private fun Small(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.onSurface, big: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) =
    IconBtn(icon, label, modifier.size(if (big) 44.dp else 38.dp), tint, size = if (big) 32.dp else 21.dp, onClick = onClick)
