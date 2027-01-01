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
    ClipView(listOf("android.resource://${ctx.packageName}/${R.raw.neon_rain}"), playing, false, dance, beat = beat)
}

/** The videos on screen, newest last. Phones have few video decoders, so only the newest one plays, such as the full screen over the player. */
private val onScreen = mutableStateListOf<Any>()

/** Plays videos one after another, round and round, silently, at their own quality. [lead] lets the music set their pace and call for the next one. [whole] shows all of it, otherwise it fills the space. [dance] keeps the clip in time with the music and lights the dancer's bat. [beat] is how strongly the music is hitting, from 0 to 1. */
@Composable
fun ClipView(uris: List<String>, playing: Boolean, whole: Boolean, dance: Dance? = null, lead: ClipLead? = null, beat: () -> Float) {
    val ctx = LocalContext.current
    var shape by remember(uris) { mutableFloatStateOf(0f) }
    var broken by remember(uris) { mutableStateOf(false) }
    var failed by remember(uris) { mutableIntStateOf(0) }
    var again by remember(uris) { mutableIntStateOf(0) }
    val player = remember(uris) {
        ExoPlayer.Builder(ctx).build().apply {
            // Without its sound track the video can't interrupt the music.
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
            repeatMode = if (uris.size > 1) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onVideoSizeChanged(v: VideoSize) { if (v.height > 0) shape = v.width * v.pixelWidthHeightRatio / v.height }
                override fun onPlayerError(error: PlaybackException) {
                    android.util.Log.w("dhun", "clip: ${error.errorCodeName}", error)
                    // Another app may need the decoder for a moment. That says nothing about the video, so it is tried again.
                    val busy = error.errorCode == PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED || error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                    if (busy && again < 5) again++
                    // One that has been moved or deleted is passed over, as long as there are others
                    else if (++failed < uris.size) { seekToNextMediaItem(); prepare() } else broken = true
                }
                override fun onRenderedFirstFrame() { android.util.Log.i("dhun", "clip: first picture of ${currentMediaItemIndex + 1}"); again = 0; failed = 0 }
            })
            // The bat's light has to know exactly which picture is on screen
            if (dance != null) setVideoFrameMetadataListener { us, _, _, _ -> dance.shown = us }
            setMediaItems(uris.map { MediaItem.fromUri(Uri.parse(it)) })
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
    if (dance == null) LaunchedEffect(player, playing, mine, lead) {
        if (lead == null) { player.setPlaybackSpeed(1f); return@LaunchedEffect }
        var sent = 0f; var cut = lead.cuts
        while (playing && mine) withFrameNanos {
            if (lead.pace != sent) { sent = lead.pace; player.setPlaybackSpeed(sent) }
            if (lead.cuts != cut) { cut = lead.cuts; if (uris.size > 1) player.seekToNextMediaItem() }
        }
    }
    // While the music rests, the first picture is asked for again once the view has its final size
    LaunchedEffect(player, shape) { if (shape > 0f && !player.playWhenReady) { kotlinx.coroutines.delay(200); if (!player.playWhenReady) player.seekTo(player.currentPosition) } }
    if (broken) return Note(if (uris.size > 1) "Dhun can't open these videos. They may have been moved or deleted. Add others in Visuals." else "Dhun can't open this video. It may have been moved or deleted. Add another one in Visuals.")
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

/** The choices for "Your videos" in the Visuals sheet. */
@Composable
fun ClipOptions() {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        if (picked.isNotEmpty()) {
            // Lets Dhun open the same videos again after a restart
            for (u in picked) runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            Shared.changeClips(Shared.clips + picked.map { it.toString() })
        }
    }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
        Text("Plays videos from this device while your music plays. They keep their full quality, stay silent and never leave the device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button({ runCatching { pick.launch(arrayOf("video/*")) } }, Modifier.padding(top = 8.dp)) { Text(if (Shared.clips.isEmpty()) "Add videos" else "Add more videos") }
    }
    for (uri in Shared.clips) key(uri) {
        val name by produceState("Video", uri) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { nameOf(ctx, uri) } }
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            TextButton({
                runCatching { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                Shared.changeClips(Shared.clips - uri)
            }) { Text("Remove") }
        }
    }
    @Composable fun row(text: String, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Switch(on, set)
    }
    row("Move and change with the music", Shared.clipMove) { Shared.changeClipMove(it) }
    row("Rain and light over the videos", Shared.clipRain) { Shared.changeClipRain(it) }
    row("Show the whole picture", Shared.clipWhole) { Shared.changeClipWhole(it) }
}

private fun nameOf(ctx: android.content.Context, uri: String): String = runCatching {
    ctx.contentResolver.query(Uri.parse(uri), arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull()?.substringBeforeLast('.')?.replace('_', ' ')?.trim() ?: "Video that can't be found"
