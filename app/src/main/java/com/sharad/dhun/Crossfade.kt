package com.sharad.dhun

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.FlagSet
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The person's crossfade settings. */
object Cross {
    const val LONGEST = 12
    private lateinit var prefs: SharedPreferences
    /** 0 means songs simply follow each other. */
    var seconds by mutableStateOf(5); private set
    /** Albums that run on from song to song keep their own joins. */
    var keepAlbums by mutableStateOf(false); private set

    fun load(p: SharedPreferences) {
        prefs = p
        seconds = p.getInt("cross", 5).coerceIn(0, LONGEST)
        keepAlbums = p.getBoolean("cross_albums", false)
    }

    fun changeSeconds(s: Int) { seconds = s.coerceIn(0, LONGEST); prefs.edit().putInt("cross", seconds).apply() }
    fun changeKeepAlbums(on: Boolean) { keepAlbums = on; prefs.edit().putBoolean("cross_albums", on).apply() }
}

/** How long two songs overlap. Short songs overlap less, so that each is still mostly heard alone. 0 means not at all. */
fun fadeLength(seconds: Int, thisMs: Long, nextMs: Long): Long {
    if (seconds <= 0 || thisMs <= 0) return 0
    val f = minOf(seconds * 1000L, thisMs / 3, if (nextMs > 0) nextMs / 3 else Long.MAX_VALUE)
    return if (f < 1000) 0 else f
}

/** Loudness of the song that is ending and of the one that is starting. Together they always carry the same power, so there is no dip. */
fun fadeLevels(progress: Float): Pair<Float, Float> {
    val a = progress.coerceIn(0f, 1f) * (PI / 2)
    return cos(a).toFloat().coerceIn(0f, 1f) to sin(a).toFloat().coerceIn(0f, 1f)
}

private val MUSIC: AudioAttributes = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()

/** One player with its own sound chain. */
private class Deck(ctx: Context) {
    /** Only the deck in charge feeds the visuals. */
    @Volatile var live = false
    @Volatile var level = 1f
    /** Enhance settings of its own while it isn't in charge, so each song keeps its own correction during the overlap. */
    @Volatile var enh: Pair<Enh, Quality?>? = null

    private val tap = object : TeeAudioProcessor.AudioBufferSink {
        private var format = Triple(44100, 2, C.ENCODING_PCM_16BIT)
        private var told = false
        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) { format = Triple(sampleRateHz, channelCount, encoding); told = false }
        override fun handleBuffer(buffer: ByteBuffer) {
            if (!live) { told = false; return }
            if (!told) { SoundTap.flush(format.first, format.second, format.third); told = true }
            SoundTap.handleBuffer(buffer)
        }
    }

    /** Multiplies the volume by [level]. Checked about a hundred times a second while playing, which makes the fade smooth. */
    private inner class LevelSink(sink: AudioSink) : ForwardingAudioSink(sink) {
        private var asked = 1f
        private var applied = -1f
        private fun apply() { val v = asked * level; if (v != applied) { applied = v; super.setVolume(v) } }
        override fun setVolume(volume: Float) { asked = volume; apply() }
        override fun play() { apply(); super.play() }
        override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
            apply()
            return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        }
        override fun getCurrentPositionUs(sourceEnded: Boolean): Long { apply(); return super.getCurrentPositionUs(sourceEnded) }
    }

    val player: ExoPlayer = ExoPlayer.Builder(ctx, object : DefaultRenderersFactory(ctx) {
        // The equaliser comes first, so the visuals show what is heard. A copy of the sound goes to the visuals.
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
            val us = (SoundTap.BUFFER_SEC * 1_000_000).toInt()
            return LevelSink(
                DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(EqProcessor(), EnhanceProcessor { enh ?: Shared.liveEnh }, TeeAudioProcessor(tap)))
                    .setAudioTrackBufferSizeProvider(DefaultAudioTrackBufferSizeProvider.Builder().setMinPcmBufferDurationUs(us).setMaxPcmBufferDurationUs(us).build())
                    .build()
            )
        }
    }).setAudioAttributes(MUSIC, false).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build()
}

/**
 * Overlaps the end of one song with the start of the next. While a song ends on one deck, the next one starts on the
 * other, which then takes charge. [player] always stands for the deck in charge, so the rest of the app needs only that.
 */
class Crossfader(private val ctx: Context, private val qualityOf: (String) -> Quality?) {
    /** Called with the deck that has just taken charge. */
    var onSwap: (Player) -> Unit = {}
    private val main = Handler(Looper.getMainLooper())
    private val listeners = LinkedHashSet<Player.Listener>()
    private var deck = Deck(ctx).apply { live = true; player.setAudioAttributes(MUSIC, true) }
    private var other: Deck? = null
    private var ready = false
    private var fading = 0L
    private val tick = Runnable { step() }

    /** The real player, needed by the media session. */
    val current: Player get() = deck.player

    val player: Player = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { me, method, args ->
        when {
            method.name == "equals" && args?.size == 1 -> me === args[0]
            method.name == "hashCode" && args == null -> System.identityHashCode(me)
            method.name == "addListener" -> { val l = args!![0] as Player.Listener; if (listeners.add(l)) deck.player.addListener(l); null }
            method.name == "removeListener" -> { val l = args!![0] as Player.Listener; listeners.remove(l); deck.player.removeListener(l); null }
            else -> try { method.invoke(deck.player, *(args ?: emptyArray())) } catch (e: InvocationTargetException) { throw e.targetException }
        }
    } as Player

    init {
        player.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: Timeline, reason: Int) { if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) forget() }
            override fun onRepeatModeChanged(repeatMode: Int) = forget()
            override fun onIsPlayingChanged(isPlaying: Boolean) = again(0)
            // Choosing another song or place ends the overlap at once.
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_REMOVE) finishFade()
                if (old.mediaItemIndex != new.mediaItemIndex) forget()
            }
        })
    }

    private fun again(ms: Long) { main.removeCallbacks(tick); main.postDelayed(tick, ms) }

    /** The other deck was prepared for a queue that has changed. It must not be touched while it still plays an ending. */
    private fun forget() {
        if (fading > 0 || !ready) return
        ready = false
        other?.player?.run { stop(); clearMediaItems() }
    }

    private fun finishFade() {
        if (fading == 0L) return
        Log.i("DhunCross", "end of overlap")
        fading = 0
        deck.level = 1f
        other?.run { level = 0f; player.stop(); player.clearMediaItems() }
    }

    private fun step() {
        val p = deck.player
        if (fading > 0) {
            val tail = other!!
            // Pausing, a phone call or unplugged earphones must silence both songs.
            val on = p.playWhenReady && p.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
            if (tail.player.playWhenReady != on) tail.player.playWhenReady = on
            val at = p.currentPosition.toFloat() / fading
            if (at >= 1f || tail.player.playbackState == Player.STATE_ENDED || tail.player.playbackState == Player.STATE_IDLE) finishFade()
            else { val (a, b) = fadeLevels(at); tail.level = a; deck.level = b; Log.i("DhunCross", "fade %.2f tail %d ms %.2f playing=%b head %d ms %.2f playing=%b".format(at, tail.player.currentPosition, a, tail.player.isPlaying, p.currentPosition, b, p.isPlaying)) }
            return again(if (on) 30 else 200)
        }
        if (!p.isPlaying) return
        val left = p.duration - p.currentPosition
        val f = wanted(p)
        Log.i("DhunCross", "wait dur=${p.duration} left=$left f=$f ready=$ready state=${other?.player?.playbackState}")
        when {
            f == 0L || left > f + 20_000 -> forget()
            left <= f + 8_000 && !ready -> prepare(p)
            ready && left <= f && left > 700 && other!!.player.playbackState == Player.STATE_READY -> swap(left)
        }
        again(if (f > 0 && left < f + 1000) 50 else 400)
    }

    private fun wanted(p: Player): Long {
        val next = p.nextMediaItemIndex
        if (p.duration == C.TIME_UNSET || next == C.INDEX_UNSET || next == p.currentMediaItemIndex || p.repeatMode == Player.REPEAT_MODE_ONE) return 0
        val a = p.currentMediaItem ?: return 0
        val b = p.getMediaItemAt(next)
        if (Cross.keepAlbums && albumOf(a).isNotEmpty() && albumOf(a) == albumOf(b)) return 0
        return fadeLength(Cross.seconds, p.duration, b.mediaMetadata.extras?.getLong("dur") ?: 0)
    }

    private fun albumOf(m: MediaItem) = m.mediaMetadata.extras?.getString("album").orEmpty()

    private fun prepare(p: Player) {
        val d = other ?: Deck(ctx).also { other = it }
        val next = p.nextMediaItemIndex
        d.live = false
        d.level = 0f
        d.enh = Shared.liveEnh.first to qualityOf(p.getMediaItemAt(next).mediaId)
        d.player.run {
            playWhenReady = false
            repeatMode = p.repeatMode
            setMediaItems((0 until p.mediaItemCount).map { p.getMediaItemAt(it) }, next, 0)
            prepare()
        }
        ready = true
    }

    private fun swap(left: Long) {
        val old = deck
        val new = other!!
        ready = false
        old.enh = Shared.liveEnh
        old.live = false
        listeners.forEach { old.player.removeListener(it) }
        // Android gives "the sound" to one player at a time. It has to move to the new deck, or the two would pause each other.
        old.player.setAudioAttributes(MUSIC, false)
        new.player.setAudioAttributes(MUSIC, true)
        deck = new
        other = old
        fading = left
        new.live = true
        listeners.forEach { new.player.addListener(it) }
        new.player.playWhenReady = true
        onSwap(new.player)
        val events = Player.Events(FlagSet.Builder().addAll(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED, Player.EVENT_IS_PLAYING_CHANGED).build())
        for (l in listeners.toList()) {
            l.onMediaItemTransition(new.player.currentMediaItem, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            l.onEvents(new.player, events)
        }
        new.enh = null
        Log.i("DhunCross", "blend ${old.player.currentMediaItem?.mediaMetadata?.title} into ${new.player.currentMediaItem?.mediaMetadata?.title} over $left ms")
        again(0)
    }

    fun release() {
        main.removeCallbacks(tick)
        deck.player.release()
        other?.player?.release()
    }
}

@Composable
fun CrossfadeSettings() {
    val c = MaterialTheme.colorScheme
    val s = Cross.seconds
    Column {
        Heading("Crossfade")
        Text(
            if (s == 0) "Off. Each song plays to its end before the next one starts." else "The last ${if (s == 1) "second" else "$s seconds"} of a song blend into the next one.",
            Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
        )
        Slider(
            s.toFloat(), { Cross.changeSeconds(it.roundToInt()) }, Modifier.padding(horizontal = 20.dp).semantics { contentDescription = "Crossfade length in seconds" },
            valueRange = 0f..Cross.LONGEST.toFloat(), steps = Cross.LONGEST - 1,
        )
        Row(
            Modifier.fillMaxWidth().clickable(enabled = s > 0) { Cross.changeKeepAlbums(!Cross.keepAlbums) }.padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Don't blend songs from the same album", Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Switch(Cross.keepAlbums, { Cross.changeKeepAlbums(it) }, enabled = s > 0)
        }
    }
}
