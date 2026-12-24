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
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.ComposeView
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

    fun open() {
        saved.performRestore(Bundle())
        registry.currentState = Lifecycle.State.CREATED
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setContent { DhunTheme(true) { FloatPlayer(player, ::drag, ::openApp) { Floating.hide() } } }
        wm.addView(view, params)
        view.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob -> if (r - l != or - ol || b - t != ob - ot) view.post { place(params.x, params.y) } }
        registry.currentState = Lifecycle.State.RESUMED
        service.registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) })
    }

    fun close() {
        Shared.floatX = params.x
        Shared.floatY = params.y
        runCatching { service.unregisterReceiver(screen) }
        registry.currentState = Lifecycle.State.DESTROYED
        runCatching { wm.removeView(view) }
    }

    private fun drag(dx: Int, dy: Int) = place(params.x + dx, params.y + dy)

    private fun place(x: Int, y: Int) {
        if (!view.isAttachedToWindow) return
        val area = wm.currentWindowMetrics.bounds
        params.x = x.coerceIn(0, (area.width() - view.width).coerceAtLeast(0))
        params.y = y.coerceIn(0, (area.height() - view.height).coerceAtLeast(0))
        wm.updateViewLayout(view, params)
    }

    private fun openApp() {
        service.startActivity(Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}

/** Dragging moves the window; a plain tap opens Dhun. Screen coordinates are used because the window itself moves. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.handle(drag: (Int, Int) -> Unit, tap: () -> Unit): Modifier {
    var x = 0f; var y = 0f; var moved = 0f
    return pointerInteropFilter { e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x = e.rawX; y = e.rawY; moved = 0f }
            MotionEvent.ACTION_MOVE -> {
                val dx = (e.rawX - x).roundToInt(); val dy = (e.rawY - y).roundToInt()
                moved += abs(dx) + abs(dy)
                x += dx; y += dy
                if (moved > 12) drag(dx, dy)
            }
            MotionEvent.ACTION_UP -> if (moved <= 12) tap()
        }
        true
    }
}

@Composable
private fun FloatPlayer(p: Player, drag: (Int, Int) -> Unit, open: () -> Unit, close: () -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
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
    LaunchedEffect(p, playing, tick) { while (true) { pos = p.currentPosition; delay(400) } }
    var eqOpen by remember { mutableStateOf(false) }
    val grip = remember(p) { Modifier.handle(drag, open) }
    val c = MaterialTheme.colorScheme
    val small = Shared.floatSmall

    fun playPause() {
        if (playing) p.pause() else {
            if (p.playbackState == Player.STATE_IDLE) p.prepare()
            if (p.playbackState == Player.STATE_ENDED) p.seekToDefaultPosition(0)
            p.play()
        }
    }

    Surface(Modifier.width(if (small) 316.dp else 320.dp), shape = RoundedCornerShape(12.dp), color = c.surfaceContainer, contentColor = c.onSurface, shadowElevation = 6.dp) {
        Column(Modifier.border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp)).padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Visual(song, null, Shared.viz, playing, Modifier.size(if (small) 40.dp else 76.dp, 40.dp).clip(RoundedCornerShape(5.dp)))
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
                val dur = p.duration.takeIf { it > 0 } ?: 1L
                var held by remember { mutableStateOf<Float?>(null) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(time(((held ?: (pos.toFloat() / dur)) * dur).toLong()), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    Slider(held ?: (pos.toFloat() / dur).coerceIn(0f, 1f), { held = it }, Modifier.weight(1f).height(34.dp).padding(horizontal = 8.dp), onValueChangeFinished = { held?.let { p.seekTo((it * dur).toLong()); pos = (it * dur).toLong() }; held = null })
                    Text(time(dur), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Small(Ic.Shuffle, if (Shared.shuffle) "Turn shuffle off" else "Turn shuffle on", if (Shared.shuffle) c.primary else c.onSurfaceVariant) { Shared.toggleShuffle(p) }
                    Small(Ic.Prev, "Previous song", big = true) { p.seekToPrevious() }
                    Small(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", c.primary, true) { playPause() }
                    Small(Ic.Next, "Next song", big = true) { p.seekToNextMediaItem() }
                    Small(if (repeat == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat, when (repeat) { Player.REPEAT_MODE_OFF -> "Repeat is off"; Player.REPEAT_MODE_ALL -> "Repeating the queue"; else -> "Repeating this song" }, if (repeat == Player.REPEAT_MODE_OFF) c.onSurfaceVariant else c.primary) { Shared.cycleRepeat(p) }
                    Small(Ic.Visuals, "Change visual style") { Shared.changeViz(nextStyle(Shared.viz, 1)) }
                    Small(Ic.Tune, if (eqOpen) "Hide equaliser" else "Show equaliser", if (Shared.eq.on) c.primary else c.onSurfaceVariant) { eqOpen = !eqOpen }
                }
                if (eqOpen) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = c.outlineVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(Shared.enh.on, { Shared.changeEnh(Shared.enh.copy(on = !Shared.enh.on)) }, { Text("Enhance") })
                        FilterChip(!Shared.eq.on, { Shared.changeEq(Shared.eq.copy(on = !Shared.eq.on)) }, { Text("Equaliser off") })
                        Eq.presets.drop(1).forEach { e -> FilterChip(Shared.eq.on && Shared.eq.name == e.name, { Shared.changeEq(e) }, { Text(e.name) }) }
                    }
                    EqFaders(104.dp, Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun Small(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.onSurface, big: Boolean = false, onClick: () -> Unit) =
    IconBtn(icon, label, Modifier.size(if (big) 44.dp else 38.dp), tint, size = if (big) 32.dp else 21.dp, onClick = onClick)
