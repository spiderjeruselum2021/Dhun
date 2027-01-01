package com.sharad.dhun

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        testHook(intent)
        setContent {
            val dark = when (vm.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
            DisposableEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
                onDispose {}
            }
            DhunTheme(dark) { Surface(Modifier.fillMaxSize().backdrop(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) { Root(vm, dark) } }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.checkAccess()
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); testHook(intent) }

    /** Lets the automatic tests jump straight to a look or visual. Does nothing in the released app. */
    private fun testHook(i: Intent?) {
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE == 0 || i == null) return
        i.getStringExtra("look")?.let { n -> Look.ready.firstOrNull { it.first == n }?.let { Shared.changeLook(it.second) } ?: Shared.changeLook(rollLook(Shared.look, kotlin.random.Random(n.hashCode()))) }
        i.getStringExtra("shape")?.let { Shared.changeSurprise(false); Shared.changeShape(FloatShape.valueOf(it), i.getIntExtra("seed", 8)) }
        if (i.hasExtra("nomelt")) Shared.noMelt = i.getBooleanExtra("nomelt", false)
        if (i.hasExtra("sharp")) Shared.alwaysSharp = i.getBooleanExtra("sharp", false)
        i.getStringExtra("clip")?.let { Shared.changeClips(it.split("|")) }
        if (i.hasExtra("whole")) Shared.changeClipWhole(i.getBooleanExtra("whole", false))
        i.getStringExtra("theme")?.let { vm.setThemeMode(it) }
        i.getStringExtra("screen")?.let { n -> vm.quizOpen = false; vm.tab(when (n) { "library" -> Screen.Library; "stats" -> Screen.Stats; "look" -> Screen.Look; "settings" -> Screen.Settings; "discover" -> Screen.Discover; "fix" -> Screen.Fix; else -> Screen.Home }) }
        i.getStringExtra("viz")?.let { n ->
            Shared.changeViz(Shared.viz.copy(style = VizStyle.valueOf(n), colours = VizColours.valueOf(i.getStringExtra("colours") ?: "Neon"), on = true, auto = VizAuto.valueOf(i.getStringExtra("auto") ?: "Off")))
            Shared.openFull = i.getBooleanExtra("full", true)
            vm.playerOpen = true
        }
        if (i.getBooleanExtra("quiz", false)) { vm.playerOpen = false; vm.quizOpen = true }
        if (i.getBooleanExtra("player", false)) vm.playerOpen = true
        if (i.getBooleanExtra("float", false)) { vm.quizOpen = false; window.decorView.postDelayed({ if (Floating.show()) moveTaskToBack(true) }, 1500) }
    }

    override fun onStart() {
        super.onStart()
        Floating.hide()
    }

    override fun onStop() {
        super.onStop()
        if (Shared.floating && vm.playing && !isChangingConfigurations) Floating.show()
    }
}

private class Tab(val screen: Screen, val label: String, val icon: ImageVector)

@Composable
private fun Root(vm: Vm, dark: Boolean) {
    if (!vm.hasAccess) return Welcome(vm)
    val tabs = remember { listOf(Tab(Screen.Home, "Home", Ic.Home), Tab(Screen.Library, "Library", Ic.Library), Tab(Screen.Discover, "Discover", Ic.Discover), Tab(Screen.Stats, "Stats", Ic.Stats)) }
    val pages = rememberSaveableStateHolder()
    val asker = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { vm.confirmed(it.resultCode == android.app.Activity.RESULT_OK) }
    LaunchedEffect(vm.confirm) { vm.confirm?.let { vm.confirm = null; asker.launch(androidx.activity.result.IntentSenderRequest.Builder(it).build()) } }
    val snack = remember { SnackbarHostState() }
    // Not keyed on the message: clearing it would then stop the effect, and the message would vanish at once
    LaunchedEffect(snack) { snapshotFlow { vm.message }.collect { m -> if (m != null) { vm.message = null; snack.currentSnackbarData?.dismiss(); launch { snack.showSnackbar(m) } } } }

    BackHandler(vm.stack.size > 1 || vm.stack.first() != Screen.Home) { if (vm.stack.size > 1) vm.back() else vm.tab(Screen.Home) }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val rail = maxWidth >= 600.dp
            val panel = maxWidth >= 1000.dp && maxHeight >= 600.dp && maxWidth > maxHeight
            val song = vm.now?.let { q -> vm.songAt(q.path) }
            Row(Modifier.fillMaxSize()) {
                if (rail) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer, windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)) {
                    Spacer(Modifier.weight(1f))
                    tabs.forEach { t -> NavigationRailItem(selected = vm.stack.first() == t.screen, onClick = { vm.tab(t.screen) }, icon = { Icon(t.icon, null) }, label = { Text(t.label) }) }
                    Spacer(Modifier.weight(1f))
                }
                // The colours behind the tabs reach the very edge of the screen. Only the contents keep clear of a camera cut-out.
                val clear = WindowInsets.safeDrawing.only(if (panel && song != null) WindowInsetsSides.Top else if (rail) WindowInsetsSides.End else WindowInsetsSides.Horizontal)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    val top = vm.stack.last()
                    // Lists use the whole width. Forms and settings are easier to read when they don't.
                    val form = top is Screen.Edit || top in listOf(Screen.Settings, Screen.Fix, Screen.Look, Screen.Sort, Screen.Duplicates, Screen.Bin)
                    Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(clear).statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
                        Box(if (form) Modifier.widthIn(max = 760.dp).fillMaxSize() else Modifier.fillMaxSize()) {
                            // Keeps the open tab and scroll position of each screen for when you come back to it.
                            pages.SaveableStateProvider("${vm.stack.size} $top") { when (val s = top) {
                                Screen.Home -> HomeScreen(vm)
                                Screen.Library -> LibraryScreen(vm)
                                Screen.Discover -> DiscoverScreen(vm)
                                Screen.Stats -> StatsScreen(vm)
                                Screen.Settings -> SettingsScreen(vm)
                                Screen.Fix -> FixScreen(vm)
                                Screen.Look -> LookScreen(vm, dark)
                                Screen.Sort -> SortScreen(vm)
                                Screen.Duplicates -> DuplicatesScreen(vm)
                                Screen.Bin -> BinScreen(vm)
                                is Screen.Collection -> CollectionScreen(vm, s)
                                is Screen.Edit -> EditScreen(vm, s.paths)
                            } }
                        }
                    }
                    Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
                        if (song != null && !panel) Box(Modifier.windowInsetsPadding(clear)) { MiniPlayer(vm, song) }
                        if (rail) Spacer(Modifier.navigationBarsPadding())
                        else NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            tabs.forEach { t -> NavigationBarItem(selected = vm.stack.first() == t.screen, onClick = { vm.tab(t.screen) }, icon = { Icon(t.icon, null) }, label = { Text(t.label) }) }
                        }
                    }
                }
                if (panel && song != null) PlayerPanel(vm, song)
            }
        }
        AnimatedVisibility(vm.playerOpen && vm.now != null, enter = slideInVertically { it }, exit = slideOutVertically { it }) { NowPlaying(vm) }
        AnimatedVisibility(vm.quizOpen, enter = slideInVertically { it }, exit = slideOutVertically { it }) { QuizScreen(vm) }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 150.dp))
    }
    vm.menuFor?.let { SongMenu(vm, it) }
    vm.addTo?.let { AddToPlaylist(vm, it) }
    vm.categorise?.let { CategoryPicker(vm, it) }
}

@Composable
private fun Welcome(vm: Vm) {
    val ctx = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> refused = !ok; vm.checkAccess() }
    Column(Modifier.widthIn(max = 620.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp), verticalArrangement = Arrangement.Bottom) {
        if (!isShort()) { Collage(emptyList(), Modifier.size(132.dp), 14.dp); Spacer(Modifier.height(28.dp)) }
        Text("Play the music on your device", style = MaterialTheme.typography.displaySmall)
        Text("Dhun, by Claude ft. Sharad", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(12.dp))
        Text(
            if (refused) "Dhun can't find your songs without this access. Open Settings, then Permissions, and allow Music and audio."
            else "Dhun needs access to your music files to list and play them.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button({
            if (refused) ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
            else ask.launch(vm.permissionName)
        }, Modifier.fillMaxWidth().height(54.dp)) { Text(if (refused) "Open Settings" else "Allow music access") }
    }
}

@Composable
private fun rememberPosition(vm: Vm): Long {
    var pos by remember { mutableLongStateOf(vm.position) }
    LaunchedEffect(vm.now, vm.playing) { while (true) { pos = vm.position; delay(300) } }
    return pos
}

@Composable
private fun MiniPlayer(vm: Vm, song: Song) {
    val pos = rememberPosition(vm)
    Column(Modifier.clickable(onClickLabel = "Open player") { vm.playerOpen = true }) {
        LinearProgressIndicator(
            progress = { if (vm.duration > 0) (pos.toFloat() / vm.duration).coerceIn(0f, 1f) else 0f }, Modifier.fillMaxWidth().height(2.dp),
            trackColor = Color.Transparent, drawStopIndicator = {},
        )
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(song, Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconBtn(if (vm.playing) Ic.Pause else Ic.Play, if (vm.playing) "Pause" else "Play", size = 28.dp) { vm.toggle() }
            IconBtn(Ic.Next, "Next song", size = 28.dp) { vm.next() }
        }
    }
}

@Composable
private fun NowPlaying(vm: Vm) {
    val song = vm.now?.let { vm.songAt(it.path) } ?: return
    val c = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var showQueue by remember { mutableStateOf(false) }
    var showVisuals by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    var showEnh by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var askFloat by remember { mutableStateOf(false) }
    val tint = coverTint(song)
    val top by animateColorAsState(lerp(c.background, tint ?: c.primaryContainer, 0.42f), label = "tint")
    BackHandler { vm.playerOpen = false }

    val bar: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            IconBtn(Ic.Down, "Close player", size = 30.dp) { vm.playerOpen = false }
            Row {
                IconBtn(Ic.Float, "Float over other apps") {
                    if (!Floating.allowed(ctx)) askFloat = true
                    else if (Floating.show()) (ctx as? android.app.Activity)?.moveTaskToBack(true)
                    else vm.message = "The floating player couldn't open. Play a song and try again."
                }
                IconBtn(Ic.More, "Song options") { vm.menuFor = song }
            }
        }
    }
    val art: @Composable (Modifier) -> Unit = { m ->
        // Only one visual at a time: this one rests while a bigger or a sample one is in front of it
        if (vm.viz.on && (full || showVisuals)) Box(m.aspectRatio(1f).clip(soft(14.dp)).background(Color(0xFF080A1C)))
        else if (vm.viz.on) Visual(song, tint, vm.viz, vm.playing, m.aspectRatio(1f).clip(soft(14.dp)).swipeStyles(vm).clickable(onClickLabel = "Full screen visuals") { full = true })
        else Cover(song, m, 14.dp)
    }
    val tools: @Composable (Boolean) -> Unit = { queueShown ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Tool(Ic.Radio, "Similar", Modifier.weight(1f)) { vm.playSimilar(song) }
            Tool(Ic.Tune, "Equaliser", Modifier.weight(1f), Shared.eq.on) { showEq = true }
            Tool(Ic.Fix, "Enhance", Modifier.weight(1f), Shared.enh.on) { showEnh = true }
            Tool(Ic.Visuals, "Visuals", Modifier.weight(1f), vm.viz.on) { showVisuals = true }
            if (!queueShown) Tool(Ic.Queue, "Queue", Modifier.weight(1f)) { showQueue = true }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.background).background(Brush.verticalGradient(0f to top, 0.75f to c.background))
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total > 160) vm.playerOpen = false else if (total < -160) showQueue = true }) { _, d -> total += d }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
    ) {
        val high = maxHeight
        val across = maxWidth
        if (across > high) {
            // Held sideways: cover on the left, controls beside it, and the queue as well when there is room.
            val queueToo = across >= 1000.dp && high >= 500.dp
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (high < 480.dp) 24.dp else 40.dp)) {
                art(Modifier.size(minOf(high - 24.dp, across * if (queueToo) 0.36f else 0.42f)))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    bar()
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                        Titles(vm, song)
                        SeekBar(vm)
                        Controls(vm)
                    }
                    tools(queueToo)
                }
                if (queueToo) Column(Modifier.width(across * 0.29f).fillMaxHeight().padding(vertical = 12.dp).clip(soft(14.dp)).background(c.surfaceContainerLow).padding(top = 14.dp)) { QueueList(vm) }
            }
        } else Column(Modifier.widthIn(max = 720.dp).fillMaxHeight().align(Alignment.TopCenter)) {
            bar()
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { art(Modifier.widthIn(max = if (across >= 600.dp) 720.dp else 420.dp).fillMaxWidth()) }
            Spacer(Modifier.height(22.dp))
            Titles(vm, song)
            SeekBar(vm)
            Controls(vm)
            tools(false)
        }
    }
    if (showEnh) EnhanceSheet(song) { showEnh = false }
    if (showEq) EqSheet { showEq = false }
    if (askFloat) FloatPermission { askFloat = false }
    if (showQueue) QueueSheet(vm) { showQueue = false }
    if (showVisuals) VisualSheet(vm, song, tint, full = { full = true }) { showVisuals = false }
    LaunchedEffect(Shared.openFull) { if (Shared.openFull) { Shared.openFull = false; full = true } }
    VisualChanger(vm, song)
    if (full) FullVisual(vm, song, tint) { full = false }
}

@Composable
private fun Titles(vm: Vm, song: Song) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(song.title, style = if (isShort()) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium, maxLines = if (isShort()) 1 else 2, overflow = TextOverflow.Ellipsis)
            Text(
                song.artist, Modifier.clickable(enabled = song.hasArtist) { vm.go(Screen.Collection(Kind.Artist, song.artists.first())) }.padding(vertical = 4.dp),
                style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        val fav = song.path in vm.favs
        IconBtn(if (fav) Ic.Heart else Ic.HeartOff, if (fav) "Remove from favourites" else "Add to favourites", tint = if (fav) c.tertiary else c.onSurface, size = 28.dp) { vm.toggleFav(song.path) }
    }
}

@Composable
private fun Controls(vm: Vm) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = if (isShort()) 2.dp else 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Ic.Shuffle, if (vm.shuffle) "Turn shuffle off" else "Turn shuffle on", tint = if (vm.shuffle) c.tertiary else c.onSurfaceVariant) { vm.toggleShuffle() }
        IconBtn(Ic.Prev, "Previous song", Modifier.size(58.dp), size = 40.dp) { vm.prev() }
        Box(Modifier.size(if (isShort()) 62.dp else 76.dp).clip(CircleShape).background(c.primary).clickable(onClickLabel = if (vm.playing) "Pause" else "Play") { vm.toggle() }, contentAlignment = Alignment.Center) {
            Icon(if (vm.playing) Ic.Pause else Ic.Play, if (vm.playing) "Pause" else "Play", Modifier.size(42.dp), tint = c.onPrimary)
        }
        IconBtn(Ic.Next, "Next song", Modifier.size(58.dp), size = 40.dp) { vm.next() }
        val rep = vm.repeat
        IconBtn(
            if (rep == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat,
            when (rep) { Player.REPEAT_MODE_OFF -> "Repeat is off"; Player.REPEAT_MODE_ALL -> "Repeating the queue"; else -> "Repeating this song" },
            tint = if (rep == Player.REPEAT_MODE_OFF) c.onSurfaceVariant else c.tertiary,
        ) { vm.cycleRepeat() }
    }
}

/** What's playing and what's next, always in view beside the library on a tablet held sideways. */
@Composable
private fun PlayerPanel(vm: Vm, song: Song) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.width(360.dp).fillMaxHeight().background(c.surfaceContainerLow).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End)).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.padding(horizontal = 24.dp).padding(top = 16.dp)) {
            val m = Modifier.fillMaxWidth()
            // The visual rests here while the full player is open, so only one is being drawn.
            if (vm.viz.on && !vm.playerOpen && !vm.quizOpen) {
                Visual(song, null, vm.viz, vm.playing, m.aspectRatio(1.35f).clip(soft(14.dp)).swipeStyles(vm).clickable(onClickLabel = "Open player") { vm.playerOpen = true })
                VisualChanger(vm, song)
            }
            else Box(m.aspectRatio(1.35f), contentAlignment = Alignment.Center) { Cover(song, Modifier.fillMaxHeight().aspectRatio(1f).clickable(onClickLabel = "Open player") { vm.playerOpen = true }, 14.dp) }
            Spacer(Modifier.height(14.dp))
            Titles(vm, song)
            SeekBar(vm)
            Controls(vm)
        }
        HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 12.dp), color = c.outlineVariant)
        QueueList(vm)
    }
}

@Composable
private fun Tool(icon: ImageVector, label: String, modifier: Modifier, on: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.clip(soft(10.dp)).clickable(onClick = onClick).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (on) c.tertiary else c.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (on) c.tertiary else c.primary)
    }
}

@Composable
fun FloatPermission(close: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(close, title = { Text("Let Dhun float over other apps") },
        text = { Text(modifier = Modifier.verticalScroll(rememberScrollState()), text = "Turn on \"Allow display over other apps\" for Dhun, then come back here.\n\nIf Android says the setting is restricted, open Dhun's App info, tap the three dots at the top, choose \"Allow restricted settings\" and try again.") },
        confirmButton = { TextButton({ close(); Floating.askPermission(ctx) }) { Text("Open settings") } },
        dismissButton = {
            Row {
                TextButton({ close(); ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) }) { Text("App info") }
                TextButton(close) { Text("Cancel") }
            }
        })
}

@Composable
private fun SeekBar(vm: Vm) {
    val pos = rememberPosition(vm)
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = vm.duration.coerceAtLeast(1)
    val shown = drag ?: (pos.toFloat() / dur).coerceIn(0f, 1f)
    val c = MaterialTheme.colorScheme
    Slider(
        shown, { drag = it }, Modifier.semantics { contentDescription = "Position in the song"; stateDescription = "${time((shown * dur).toLong())} of ${time(dur)}" }.fillMaxWidth().padding(top = 8.dp),
        onValueChangeFinished = { drag?.let { vm.seek((it * dur).toLong()) }; drag = null },
        colors = SliderDefaults.colors(thumbColor = c.primary, activeTrackColor = c.primary, inactiveTrackColor = c.outlineVariant),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(time((shown * dur).toLong()), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        Text(time(dur), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

@Composable
private fun QueueSheet(vm: Vm, close: () -> Unit) {
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) { QueueList(vm) }
}

@Composable
private fun ColumnScope.QueueList(vm: Vm) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = vm.index.coerceAtLeast(0))
    val drag = rememberReorderableLazyListState(list) { from, to -> vm.moveQueue(from.index, to.index) }
    // Brings the current song into view when it changes, unless the list is being used.
    LaunchedEffect(vm.now?.uid) {
        val i = vm.index
        if (!list.isScrollInProgress && i in vm.queue.indices && list.layoutInfo.visibleItemsInfo.let { v -> v.isNotEmpty() && v.none { it.index == i } }) list.animateScrollToItem(i)
    }
    Text("Queue", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineSmall)
    Text("${count(vm.queue.size, "song")}. Drag the handle to rearrange.", Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), state = list) {
        itemsIndexed(vm.queue, key = { _, q -> q.uid }) { i, q ->
            ReorderableItem(drag, key = q.uid) { lifted ->
                val song = vm.songAt(q.path) ?: return@ReorderableItem
                Row(Modifier.background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow)) {
                    SongRow(song, q.uid == vm.now?.uid, trailing = {
                        Row {
                            IconBtn(Ic.Close, "Remove from queue", size = 20.dp) { vm.removeQueue(i) }
                            IconBtn(Ic.Drag, "Move", Modifier.draggableHandle()) {}
                        }
                    }) { vm.jump(i) }
                }
            }
        }
    }
}

@Composable
fun SheetItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SongMenu(vm: Vm, song: Song) {
    val close = { vm.menuFor = null }
    fun act(f: () -> Unit): () -> Unit = { close(); f() }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        LazyColumn {
            item {
                Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Cover(song, Modifier.size(56.dp))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SheetItem(Ic.Queue, "Play next", act { vm.playNext(listOf(song)) })
                SheetItem(Ic.Playlist, "Add to queue", act { vm.enqueue(listOf(song)) })
                SheetItem(Ic.Radio, "Play similar", act { vm.playSimilar(song) })
                SheetItem(Ic.PlaylistAdd, "Add to playlist", act { vm.addTo = listOf(song) })
                val fav = song.path in vm.favs
                SheetItem(if (fav) Ic.Heart else Ic.HeartOff, if (fav) "Remove from favourites" else "Add to favourites", act { vm.toggleFav(song.path) })
                SheetItem(categoryIcon(vm.categories[song.path]), "Category: ${vm.categories[song.path] ?: "not sorted"}", act { vm.categorise = listOf(song) })
                SheetItem(Ic.Edit, "Edit details and cover", act { vm.go(Screen.Edit(listOf(song.path))) })
                if (song.hasArtist) SheetItem(Ic.Artist, "Go to artist", act { vm.go(Screen.Collection(Kind.Artist, song.artists.first())) })
                if (song.album.isNotBlank()) SheetItem(Ic.Album, "Go to album", act { vm.go(Screen.Collection(Kind.Album, vm.albumKey(song))) })
                SheetItem(Ic.Delete, "Delete from device", act { vm.delete(listOf(song)) })
                val sound = vm.sounds[song.path]
                vm.moods[song.path]?.let { m -> Text("Sounds ${m.lowercase()}" + (if (sound != null && sound.bpm > 0) ", about ${sound.bpm} beats a minute" else ""), Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp), style = MaterialTheme.typography.bodyMedium) }
                Text(song.path.removePrefix("/storage/emulated/0/"), Modifier.padding(24.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String = "", action: String, onDone: (String) -> Unit, close: () -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(close, title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true) },
        confirmButton = { TextButton({ onDone(name); close() }, enabled = name.isNotBlank()) { Text(action) } },
        dismissButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
private fun AddToPlaylist(vm: Vm, songs: List<Song>) {
    var naming by remember { mutableStateOf(false) }
    val close = { vm.addTo = null }
    if (naming) return NameDialog("New playlist", action = "Create playlist", onDone = { vm.createPlaylist(it, songs.map { s -> s.path }) }, close = close)
    ModalBottomSheet(close, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text("Add ${count(songs.size, "song")} to", Modifier.padding(horizontal = 24.dp, vertical = 6.dp), style = MaterialTheme.typography.headlineSmall)
        LazyColumn {
            item { SheetItem(Ic.Add, "New playlist") { naming = true } }
            items(vm.playlists) { p -> SheetItem(Ic.Playlist, "${p.name} (${p.paths.size})") { vm.addToPlaylist(p, songs.map { it.path }); close() } }
        }
    }
}
