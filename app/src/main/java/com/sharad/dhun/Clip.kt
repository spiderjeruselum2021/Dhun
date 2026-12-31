package com.sharad.dhun

import android.content.Intent
import android.net.Uri
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer

/** The dancer in the rain comes with Dhun. Her clip always runs forwards and its end leads into its start. [dance] sets its pace, so that she moves with the music. */
@Composable
fun NeonView(playing: Boolean, dance: Dance, beat: () -> Float) = Box(Modifier.fillMaxSize()) {
    val ctx = LocalContext.current
    remember(dance) { BatTrack(ctx.resources.openRawResource(R.raw.neon_bat).use { it.readBytes() }).also { dance.track = it } }
    // Her first pose stands behind the video, so she is there at once, and also when nothing is playing
    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.neon_rain_still), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    ClipView("android.resource://${ctx.packageName}/${R.raw.neon_rain}", playing, false, dance, beat)
}

/** The videos on screen, newest last. Phones have few video decoders, so only the newest one plays, such as the full screen over the player. */
private val onScreen = mutableStateListOf<Any>()

/** Plays a video round and round, silently, at its own quality. [whole] shows all of it, otherwise it fills the space. [dance] keeps the clip in time with the music and lights the dancer's bat. [beat] is how strongly the music is hitting, from 0 to 1. */
@Composable
fun ClipView(uri: String, playing: Boolean, whole: Boolean, dance: Dance? = null, beat: () -> Float) {
    val ctx = LocalContext.current
    var shape by remember(uri) { mutableFloatStateOf(0f) }
    var broken by remember(uri) { mutableStateOf(false) }
    var again by remember(uri) { mutableIntStateOf(0) }
    val player = remember(uri) {
        ExoPlayer.Builder(ctx).build().apply {
            // Without its sound track the video can't interrupt the music.
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onVideoSizeChanged(v: VideoSize) { if (v.height > 0) shape = v.width * v.pixelWidthHeightRatio / v.height }
                override fun onPlayerError(error: PlaybackException) {
                    android.util.Log.w("dhun", "clip: ${error.errorCodeName}", error)
                    // Another app may need the decoder for a moment. That says nothing about the video, so it is tried again.
                    val busy = error.errorCode == PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED || error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                    if (busy && again < 5) again++ else broken = true
                }
                override fun onRenderedFirstFrame() { android.util.Log.i("dhun", "clip: first picture"); again = 0 }
            })
            // The bat's light has to know exactly which picture is on screen
            if (dance != null) setVideoFrameMetadataListener { us, _, _, _ -> dance.shown = us }
            setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    // Rests while Dhun is out of sight or a newer copy covers this one, and gives its decoder back.
    val seen by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val awake = seen.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
    val me = remember { Any() }
    DisposableEffect(awake) { if (awake) onScreen.add(me); onDispose { onScreen.remove(me) } }
    val mine = awake && onScreen.lastOrNull() === me
    LaunchedEffect(player, mine, again) {
        if (again > 0) kotlinx.coroutines.delay(700)
        if (mine) player.prepare() else player.stop()
    }
    LaunchedEffect(player, playing, mine) { player.playWhenReady = playing && mine }
    if (dance != null) LaunchedEffect(player, playing, mine) {
        var sent = 0f
        while (playing && mine) withFrameNanos {
            dance.place(player.currentPosition / 1000f)
            if (dance.rate != sent) { sent = dance.rate; player.setPlaybackSpeed(sent) }
        }
    }
    // While the music rests, the first picture is asked for again once the view has its final size
    LaunchedEffect(player, shape) { if (shape > 0f && !player.playWhenReady) { kotlinx.coroutines.delay(200); if (!player.playWhenReady) player.seekTo(player.currentPosition) } }
    if (broken) return Note("Dhun can't open this video. It may have been moved or deleted. Choose another one in Visuals.")
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val room = maxWidth / maxHeight
        // Until its size is known the video stays all but invisible, so it is never seen stretched. Fully hidden, Android would never get it ready.
        val wide = if (shape <= 0f) maxWidth else if ((shape > room) == whole) maxWidth else maxHeight * shape
        val high = if (shape <= 0f) maxHeight else wide / shape
        // A new surface for each video, or the next one would have nowhere to appear
        key(player) { AndroidView({ TextureView(it).also { t -> t.isOpaque = false; player.setVideoTextureView(t) } }, Modifier.requiredSize(wide, high).graphicsLayer {
            val s = 1f + 0.025f * beat()
            scaleX = s; scaleY = s; alpha = if (shape <= 0f) 0.01f else 1f
        }) }
        if (dance != null) {
            val pen = remember { CanvasPen().apply { add = true } }
            // As large as the video and grown with it, so the light stays on the bat however the picture is cropped
            Canvas(Modifier.requiredSize(wide, if (shape <= 0f) wide * 9 / 16 else high).graphicsLayer { val s = 1f + 0.025f * beat(); scaleX = s; scaleY = s }) {
                if (shape > 0f && beat() >= 0f) { pen.on = drawContext.canvas.nativeCanvas; batLight(pen, size.width / 1280f, dance) }
            }
        }
    }
}

@Composable
fun Note(text: String) = Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
}

/** The choices for "Your video" in the Visuals sheet. */
@Composable
fun ClipOptions() {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            // Lets Dhun open the same video again after a restart, and gives up the last one.
            Shared.clip?.let { old -> if (old != u.toString()) runCatching { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            Shared.changeClip(u.toString())
        }
    }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
        Text("Plays any video from this device while your music plays. It keeps its full quality, stays silent and never leaves the device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button({ runCatching { pick.launch(arrayOf("video/*")) } }, Modifier.padding(top = 8.dp)) { Text(if (Shared.clip == null) "Choose a video" else "Choose another video") }
    }
    @Composable fun row(text: String, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Switch(on, set)
    }
    row("Rain and light that follow the music", Shared.clipRain) { Shared.changeClipRain(it) }
    row("Show the whole picture", Shared.clipWhole) { Shared.changeClipWhole(it) }
}
