package com.sharad.dhun

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.atan2
import kotlin.random.Random

private enum class Stage { Menu, Loading, Ask, Reveal, Over }

/** One game from start to finish. Has its own sound player, so guesses never count as plays. */
private class Game(private val vm: Vm, private val scope: CoroutineScope, val player: ExoPlayer) {
    var stage by mutableStateOf(Stage.Menu)
    var list by mutableStateOf<List<Question>>(emptyList())
    var at by mutableIntStateOf(0)
    var left by mutableFloatStateOf(1f)
    var sel by mutableIntStateOf(0)
    var answer by mutableStateOf<Song?>(null)
    var score by mutableIntStateOf(0)
    var gained by mutableIntStateOf(0)
    var paused by mutableStateOf(false)
    var from by mutableIntStateOf(0)
    var record by mutableStateOf(false)
    var problem by mutableStateOf<String?>(null)
    val right = ArrayList<Song>()
    val missed = ArrayList<Song>()
    private var fading: List<Song> = emptyList() // wrong answers, in the order they drop away
    private var startMs = 0L
    private val clips = HashMap<String, Deferred<Long>>()
    private var job: Job? = null

    val q: Question? get() = list.getOrNull(at)
    val gone: Set<Song> get() = q?.let { fading.take(dropped(left, it.options.size)).toSet() } ?: emptySet()

    /** Everything, the songs you actually play, or one category. */
    val sources: List<Pair<String, List<Song>>> = buildList {
        add("All songs" to vm.songs)
        add("Songs I know" to vm.songs.filter { it.path in vm.favs || (vm.playCount[it.path] ?: 0) > 0 })
        vm.songs.groupBy { vm.categories[it.path] }.forEach { (k, v) -> if (k != null) add(k to v) }
    }.filterIndexed { i, (_, l) -> i == 0 || quizSongs(l).size >= 5 }

    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { if (stage == Stage.Ask) { list = list.filterIndexed { i, _ -> i != at }; ask() } }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED && stage == Stage.Ask) { player.seekTo(startMs); player.play() } }
        })
    }

    private fun clip(s: Song) = clips.getOrPut(s.path) { scope.async(Dispatchers.IO) { Listen.clip(s.path) } }

    fun begin() {
        list = questions(sources[from].second, vm.songs, Random, { vm.categories[it.path] })
        if (list.isEmpty()) { problem = "There aren't enough songs with proper titles to play."; return }
        score = 0; at = 0; record = false; right.clear(); missed.clear(); problem = null
        ask()
    }

    fun ask() {
        job?.cancel()
        val now = q ?: return finish()
        stage = Stage.Loading; answer = null; left = 1f; sel = 0; paused = false
        fading = now.options.filter { it != now.song }.shuffled()
        player.stop()
        job = scope.launch {
            startMs = clip(now.song).await()
            list.getOrNull(at + 1)?.let { clip(it.song) } // gets the next one ready while this one plays
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(now.song.path))), startMs)
            player.prepare(); player.volume = 1f; player.play()
            stage = Stage.Ask
        }
    }

    fun tick(seconds: Float) {
        if (stage != Stage.Ask || paused || !player.isPlaying) return
        left = (left - seconds / QUIZ_SECONDS).coerceAtLeast(0f)
        val now = q ?: return
        if (now.options[sel.coerceIn(now.options.indices)] in gone) move(1)
        if (left <= 0f) choose(null)
    }

    fun choose(s: Song?) {
        val now = q ?: return
        if (stage != Stage.Ask || paused || (s != null && s in gone)) return
        answer = s
        gained = if (s == now.song) quizPoints(left) else 0
        score += gained
        (if (s == now.song) right else missed) += now.song
        stage = Stage.Reveal
        job = scope.launch { delay(3200); next() }
    }

    fun next() { if (stage != Stage.Reveal) return; at++; ask() }

    private fun finish() {
        job?.cancel(); player.stop(); sel = 0
        if (score > Shared.quizBest) { record = true; Shared.quizBest = score }
        stage = Stage.Over
    }

    fun move(by: Int) {
        val now = q
        if (stage == Stage.Ask && now != null) {
            var i = sel
            repeat(now.options.size) { i = (i + by).mod(now.options.size); if (now.options[i] !in gone) { sel = i; return } }
        } else if (stage == Stage.Menu || stage == Stage.Over) sel = (sel + by).coerceIn(0, 2)
    }

    fun pause(on: Boolean = !paused) { if (stage == Stage.Ask) { paused = on; if (on) player.pause() else player.play() } }
    fun replay() { if (stage == Stage.Ask && !paused || stage == Stage.Reveal) player.seekTo(startMs) }
    fun skip() { if (stage == Stage.Ask) choose(null) else next() }
    /** Dhun has gone out of sight. The game waits where it is, and an answer stays up until it is tapped. */
    fun rest() { if (stage == Stage.Ask) pause(true) else { job?.cancel(); player.pause() } }
    fun menu() { job?.cancel(); player.stop(); sel = 0; stage = Stage.Menu }
}

@Composable
fun QuizScreen(vm: Vm) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val c = MaterialTheme.colorScheme
    val g = remember {
        Game(vm, scope, ExoPlayer.Builder(ctx).build().apply {
            setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            setHandleAudioBecomingNoisy(true)
        })
    }
    var goOn by remember { mutableStateOf(false) } // music was playing before the game
    var handedOver by remember { mutableStateOf(false) }
    val life = LocalLifecycleOwner.current
    DisposableEffect(Unit) {
        goOn = vm.hush()
        view.keepScreenOn = true
        val watch = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) g.rest() else if (e == Lifecycle.Event.ON_START && g.stage == Stage.Loading) g.ask() }
        life.lifecycle.addObserver(watch)
        onDispose { life.lifecycle.removeObserver(watch); view.keepScreenOn = false; g.player.release(); if (goOn && !handedOver) vm.resume() }
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { t -> if (last != 0L) g.tick((t - last) / 1e9f); last = t }
    }
    fun leave() { g.player.pause(); vm.quizOpen = false }
    fun playThese(l: List<Song>) { handedOver = true; vm.quizOpen = false; vm.playInOrder(l.toList()) }
    fun up() { if (g.stage == Stage.Menu) leave() else g.menu() }
    BackHandler { up() }

    val rows: List<Pair<String, () -> Unit>> = when (g.stage) {
        Stage.Menu -> listOf("Start" to { g.begin() }, "Songs: ${g.sources[g.from].first}" to { g.from = (g.from + 1) % g.sources.size }, "Leave the game" to { leave() })
        Stage.Over -> listOf(
            "Play again" to { g.begin() },
            if (g.missed.isEmpty()) "Listen to these songs" to { playThese(g.right) } else "Listen to the ones you missed" to { playThese(g.missed) },
            "Leave the game" to { leave() },
        )
        else -> emptyList()
    }
    fun press() {
        when (g.stage) {
            Stage.Menu, Stage.Over -> rows[g.sel.coerceIn(rows.indices)].second()
            Stage.Ask -> if (g.paused) g.pause(false) else g.q?.let { g.choose(it.options[g.sel]) }
            Stage.Reveal -> g.next()
            Stage.Loading -> {}
        }
    }

    // The case takes its colour from the app's look. Touches must not reach the screen underneath.
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(c.primaryContainer, Color.White, 0.14f), c.primaryContainer, lerp(c.primaryContainer, Color.Black, 0.16f)))).pointerInput(Unit) { detectDragGestures { _, _ -> } }) {
        val screen: @Composable (Modifier) -> Unit = { m ->
            Column(m.clip(RoundedCornerShape(14.dp)).background(c.surface).border(3.dp, lerp(c.primaryContainer, Color.Black, 0.45f), RoundedCornerShape(14.dp)).padding(3.dp)) {
                when (g.stage) {
                    Stage.Menu -> MenuPage(g, rows)
                    Stage.Over -> OverPage(g, rows)
                    else -> AskPage(g)
                }
            }
        }
        val wheel: @Composable (Dp) -> Unit = { d -> Wheel(d, g.paused, { g.move(it) }, ::press, ::up, { g.replay() }, { g.skip() }) { if (g.stage == Stage.Menu) g.begin() else g.pause() } }
        // Everything is drawn larger on a tablet, where the game is seen from further away.
        val big = androidx.compose.ui.platform.LocalConfiguration.current.let { minOf(it.screenWidthDp, it.screenHeightDp) >= 600 }
        val near = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides if (big) androidx.compose.ui.unit.Density(near.density * 1.45f, near.fontScale) else near) { BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(if (isShort()) 12.dp else 20.dp), contentAlignment = Alignment.Center) {
            val high = maxHeight
            val across = maxWidth
            // Held sideways, the wheel goes to the right of the screen, under the thumb.
            if (across > high) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                screen(Modifier.weight(1f).fillMaxHeight())
                wheel(min(min(across * 0.38f, high * 0.92f), 460.dp))
            } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                screen(Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth())
                Spacer(Modifier.height(24.dp))
                wheel(min(min(across * 0.78f, high * 0.40f), 460.dp))
                Spacer(Modifier.height(10.dp))
            }
        } }
    }
}

@Composable
private fun Bar(left: String, right: String) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp)).background(c.surfaceContainerHighest).padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(left, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
        Text(right, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
    }
}

@Composable
private fun Line(text: String, on: Boolean, modifier: Modifier = Modifier, mark: androidx.compose.ui.graphics.vector.ImageVector? = null, fill: Color? = null, ink: Color? = null, click: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val back = fill ?: if (on) c.primary else Color.Transparent
    val front = ink ?: if (on) c.onPrimary else c.onSurface
    Row(modifier.fillMaxWidth().background(back).clickable(onClick = click).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = front, maxLines = if (isShort()) 1 else 2, overflow = TextOverflow.Ellipsis)
        if (mark != null) Icon(mark, null, Modifier.size(22.dp), tint = front)
    }
}

@Composable
private fun ColumnScope.MenuPage(g: Game, rows: List<Pair<String, () -> Unit>>) {
    val c = MaterialTheme.colorScheme
    Bar("Guess the song", if (Shared.quizBest > 0) "Best ${Shared.quizBest}" else "")
    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (isShort()) 4.dp else 16.dp), verticalArrangement = Arrangement.Center) {
        Text("$QUIZ_LENGTH clips. Name each one.", style = MaterialTheme.typography.headlineSmall, color = c.onSurface)
        Text(g.problem ?: "Quicker answers score more. Wrong titles drop away as time runs out. Turn the wheel to move, press the middle to choose, or just tap a title.",
            Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    }
    rows.forEachIndexed { i, (t, f) -> Line(t, g.sel == i, Modifier.height(if (isShort()) 42.dp else 50.dp)) { g.sel = i; f() } }
}

@Composable
private fun ColumnScope.AskPage(g: Game) {
    val c = MaterialTheme.colorScheme
    val q = g.q ?: return
    val open = g.stage == Stage.Reveal
    val dark = c.surface.luminance() < 0.5f
    Bar("${g.at + 1} of ${g.list.size}", "${g.score}")
    // Time left
    Box(Modifier.fillMaxWidth().height(6.dp).background(c.surfaceContainerHigh)) { Box(Modifier.fillMaxWidth(g.left).fillMaxHeight().background(if (g.left < 0.3f) c.error else c.tertiary)) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (isShort()) 4.dp else 12.dp).height(if (isShort()) 52.dp else 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (open) {
            Cover(q.song, Modifier.fillMaxHeight().aspectRatio(1f))
            Column(Modifier.weight(1f)) {
                Text(when { g.answer == q.song -> "Right! +${g.gained}"; g.answer == null -> "It was this one"; else -> "Not that one" }, style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                if (q.song.hasArtist) Text(q.song.artist, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Pulse(g.stage == Stage.Ask && !g.paused, Modifier.fillMaxHeight().aspectRatio(1f))
            Text(if (g.stage == Stage.Loading) "Finding a clip" else if (g.paused) "Paused" else "Which song is this?", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
        }
    }
    if (g.stage == Stage.Loading || g.paused) return
    Column(Modifier.weight(1f)) {
        q.options.forEachIndexed { i, s ->
            val out = !open && s in g.gone
            val show by animateFloatAsState(if (out || (open && s != q.song && s != g.answer)) 0.28f else 1f, label = "drop")
            val correct = open && s == q.song
            val wrong = open && s == g.answer && s != q.song
            Line(
                quizTitle(s), !open && g.sel == i && !out, Modifier.weight(1f).alpha(show),
                mark = if (correct) Ic.Check else if (wrong) Ic.Close else null,
                // Green and red whatever the look, so right and wrong are never two shades of the same colour.
                fill = if (correct) (if (dark) Color(0xFF1F6B3A) else Color(0xFFBFEBC9)) else if (wrong) (if (dark) Color(0xFF7D2B2B) else Color(0xFFFFD5CF)) else null,
                ink = if (correct) (if (dark) Color.White else Color(0xFF0B3D1C)) else if (wrong) (if (dark) Color.White else Color(0xFF5C1410)) else null,
            ) { if (open) g.next() else { g.sel = i; g.choose(s) } }
        }
    }
}

@Composable
private fun ColumnScope.OverPage(g: Game, rows: List<Pair<String, () -> Unit>>) {
    val c = MaterialTheme.colorScheme
    Bar("Game over", if (Shared.quizBest > 0) "Best ${Shared.quizBest}" else "")
    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = if (isShort()) 4.dp else 16.dp), verticalArrangement = Arrangement.Center) {
        Text("${g.score} points", style = MaterialTheme.typography.displaySmall, color = c.onSurface)
        Text("${g.right.size} of ${g.list.size} right" + if (g.record) ". That's your best score yet." else ".", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
    }
    rows.forEachIndexed { i, (t, f) -> Line(t, g.sel == i, Modifier.height(if (isShort()) 42.dp else 50.dp)) { g.sel = i; f() } }
}

/** Rings spreading from a dot while the clip plays. It doesn't follow the sound, so it gives nothing away. */
@Composable
private fun Pulse(on: Boolean, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) { var last = 0L; while (on) withFrameNanos { n -> if (last != 0L) t += (n - last) / 1e9f; last = n } }
    Canvas(modifier) {
        val r = size.minDimension / 2
        for (k in 0 until 3) { val p = ((t * 0.7f + k / 3f) % 1f); drawCircle(c.tertiary, r * (0.25f + 0.75f * p), alpha = (1 - p) * 0.8f, style = Stroke(3.dp.toPx())) }
        drawCircle(c.primary, r * 0.24f)
    }
}

/** Turning a finger round the ring moves the selection. The middle chooses. The ring has record grooves, since this is a music player. */
@Composable
private fun Wheel(size: Dp, paused: Boolean, turn: (Int) -> Unit, press: () -> Unit, menu: () -> Unit, replay: () -> Unit, skip: () -> Unit, pause: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val feel = LocalHapticFeedback.current
    val move by rememberUpdatedState(turn)
    Box(
        Modifier.size(size).clip(CircleShape).background(c.surfaceContainerHighest).semantics { contentDescription = "Wheel" }.pointerInput(Unit) {
            var sum = 0f
            detectDragGestures(onDragStart = { sum = 0f }) { ch, by ->
                val m = Offset(this.size.width / 2f, this.size.height / 2f)
                val b = ch.position - m
                val a = b - by
                var d = Math.toDegrees((atan2(b.y, b.x) - atan2(a.y, a.x)).toDouble()).toFloat()
                if (d > 180) d -= 360 else if (d < -180) d += 360
                sum += d
                while (sum > 28) { sum -= 28; move(1); feel.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                while (sum < -28) { sum += 28; move(-1); feel.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                ch.consume()
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { val r = this.size.minDimension / 2; for (k in 0..11) drawCircle(c.onSurface, r * (0.44f + 0.047f * k), alpha = 0.07f, style = Stroke(1.dp.toPx())) }
        val touch = 56.dp
        Box(Modifier.align(Alignment.TopCenter).padding(top = 4.dp).height(touch).clip(CircleShape).clickable(onClick = menu).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { Text("Menu", style = MaterialTheme.typography.titleMedium, color = c.onSurface) }
        IconBtn(Ic.Prev, "Hear it from the start", Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(touch), size = 28.dp, onClick = replay)
        IconBtn(Ic.Next, "Skip this one", Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(touch), size = 28.dp, onClick = skip)
        IconBtn(if (paused) Ic.Play else Ic.Pause, if (paused) "Carry on" else "Pause the game", Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(touch), size = 28.dp, onClick = pause)
        Box(
            Modifier.size(size * 0.40f).clip(CircleShape).background(Brush.verticalGradient(listOf(lerp(c.primary, Color.White, 0.18f), c.primary, lerp(c.primary, Color.Black, 0.15f)))).clickable(onClick = press).semantics { contentDescription = "Choose" },
        )
    }
}
