package com.sharad.dhun

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong

private val uidSource = AtomicLong(System.currentTimeMillis())

/** [uid] tells apart two copies of the same song in the queue. */
fun Song.toMediaItem(uid: Long = uidSource.incrementAndGet()): MediaItem {
    val uri = Uri.fromFile(File(path))
    return MediaItem.Builder()
        .setMediaId(path)
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title).setArtist(artist).setAlbumTitle(album).setGenre(genre)
                .setExtras(Bundle().apply { putLong("uid", uid); putLong("dur", durationMs) })
                .build()
        )
        .build()
}

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var tracker: Tracker

    override fun onCreate() {
        super.onCreate()
        val renderers = object : DefaultRenderersFactory(this) {
            // The equaliser comes first, so the visuals show what is heard. A copy of the sound goes to the visuals.
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
                val us = (SoundTap.BUFFER_SEC * 1_000_000).toInt()
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(EqProcessor(), EnhanceProcessor(), TeeAudioProcessor(SoundTap)))
                    .setAudioTrackBufferSizeProvider(DefaultAudioTrackBufferSizeProvider.Builder().setMinPcmBufferDurationUs(us).setMaxPcmBufferDurationUs(us).build())
                    .build()
            }
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        tracker = Tracker(this, player)
        player.addListener(tracker)
        player.addListener(Skipper(player))
        val checker = QualityChecker(this, player)
        player.addListener(checker)
        Shared.onEnhanceOn = { checker.check() }
        Floating.service = this
        Floating.player = player
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE
        )
        session = MediaSession.Builder(this, player).setSessionActivity(open).setCallback(object : MediaSession.Callback {
            override fun onAddMediaItems(
                mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
            ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                mediaItems.map { m -> m.buildUpon().setUri(m.requestMetadata.mediaUri ?: Uri.fromFile(File(m.mediaId))).build() }.toMutableList()
            )
        }).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        Shared.onEnhanceOn = null
        Floating.hide()
        Floating.player = null
        Floating.service = null
        tracker.finish()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

/** Remembers the queue so it can be restored after the app is closed. */
object SavedQueue {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("queue", Context.MODE_PRIVATE)
    /** [original] is the order before shuffling. */
    fun savePaths(ctx: Context, paths: List<String>, original: List<String>) = prefs(ctx).edit().putString("paths", paths.joinToString("\n")).putString("original", original.joinToString("\n")).apply()
    fun original(ctx: Context): List<String> = prefs(ctx).getString("original", "").orEmpty().split('\n').filter { it.isNotEmpty() }
    fun savePlace(ctx: Context, index: Int, pos: Long) = prefs(ctx).edit().putInt("index", index).putLong("pos", pos).apply()
    fun load(ctx: Context): Triple<List<String>, Int, Long> = prefs(ctx).let { p ->
        Triple(p.getString("paths", "").orEmpty().split('\n').filter { it.isNotEmpty() }, p.getInt("index", 0), p.getLong("pos", 0))
    }
}

/** Records what was really heard: time spent playing, and whether the song was skipped. */
private class Tracker(private val ctx: Context, private val player: Player) : Player.Listener {
    private val io = CoroutineScope(Dispatchers.IO.limitedParallelism(1))
    private var cur: MediaItem? = null
    private var heard = 0L
    private var since = 0L

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (since > 0) heard += now - since
        since = if (player.isPlaying) now else 0
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        tick()
        if (!isPlaying) savePlace()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        tick()
        // Editing the queue around the current song is not a change of song.
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED && mediaItem != null && mediaItem.mediaId == cur?.mediaId) {
            cur = mediaItem
            return
        }
        record(skipped = reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        cur = mediaItem
        savePlace()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            tick()
            record(skipped = false)
        }
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED || player.mediaItemCount == 0) return
        val paths = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        val original = Shared.original
        io.launch { SavedQueue.savePaths(ctx, paths, original) }
        savePlace()
    }

    private fun savePlace() {
        if (player.mediaItemCount > 0) SavedQueue.savePlace(ctx, player.currentMediaItemIndex, player.currentPosition)
    }

    private fun record(skipped: Boolean) {
        val m = cur
        val ms = heard
        heard = 0
        if (m == null || ms < 3000) return
        val meta = m.mediaMetadata
        val dur = meta.extras?.getLong("dur") ?: 0L
        val p = Play(
            m.mediaId, meta.title?.toString().orEmpty(), meta.artist?.toString().orEmpty(), meta.genre?.toString().orEmpty(),
            System.currentTimeMillis() - ms, ms, dur, skipped = skipped && ms < dur / 2,
        )
        io.launch { Db.get(ctx).addPlay(p); Events.played.tryEmit(Unit) }
    }

    fun finish() {
        tick()
        since = 0
        record(skipped = false)
        savePlace()
    }
}

/** Finds out what the current song is missing, and prepares the next one early so that Enhance is ready from its first note. */
private class QualityChecker(private val ctx: Context, private val player: Player) : Player.Listener {
    private val main = CoroutineScope(Dispatchers.Main.immediate)
    private val known = HashMap<String, Quality?>()
    private var job: kotlinx.coroutines.Job? = null

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = check()
    override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) check() }

    fun check() {
        val path = player.currentMediaItem?.mediaId ?: return
        if (path in known) Shared.foundQuality(path, known[path]) else if (Shared.qualityPath != path) Shared.foundQuality(path, null)
        if (!Shared.enh.on) return
        val next = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET }?.let { player.getMediaItemAt(it).mediaId }
        val todo = listOfNotNull(path, next).filter { it !in known }
        if (todo.isEmpty()) return
        job?.cancel()
        job = main.launch {
            for (p in todo) {
                val q = kotlinx.coroutines.withContext(Dispatchers.Default) {
                    val t = File(p).lastModified()
                    Db.get(ctx).quality(p, t) ?: Listen.sample(p, 30)?.let { (x, rate) -> measure(x, rate) }?.also { Db.get(ctx).setQuality(p, t, it) }
                }
                known[p] = q
                if (player.currentMediaItem?.mediaId == p) Shared.foundQuality(p, q ?: Quality(Enhancer.TARGET, 0))
            }
        }
    }
}

/** Moves on when a file can't be played, also while the app's screen is closed. Music that was paused stays paused. */
private class Skipper(private val player: Player) : Player.Listener {
    private var failed = 0
    override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_READY) failed = 0 }
    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
        Events.unplayable.tryEmit(player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty())
        // Gives up once every song has failed, or a repeating queue of missing files would go round for ever
        if (player.hasNextMediaItem() && ++failed < player.mediaItemCount) { player.seekToNextMediaItem(); player.prepare() }
    }
}

object Events {
    val played = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    /** Titles of songs that wouldn't play. */
    val unplayable = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 8, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
}
