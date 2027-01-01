package com.sharad.dhun

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/** Settings used by both the app and the floating player, which can outlive the app's screen. */
object Shared {
    /** Only for the automatic tests, whose pretend phone has no graphics chip. */
    /** For tests: visuals change at once instead of melting into each other. */
    var noMelt = false
    var alwaysSharp = false

    private lateinit var prefs: SharedPreferences
    var viz by mutableStateOf(Viz()); private set
    var eq by mutableStateOf(Eq()); private set
    var shuffle by mutableStateOf(false); private set
    var floating by mutableStateOf(false); private set
    var floatSmall by mutableStateOf(false); private set
    var shape by mutableStateOf(FloatShape.Blob); private set
    var shapeSeed by mutableStateOf(1); private set
    /** A new random shape every time the floating player opens. */
    var shapeSurprise by mutableStateOf(true); private set
    /** Keeps the full-screen visual exactly as it is until unlocked. */
    /** The videos chosen for the "Your videos" visual. They are played from where they are, never copied or sent anywhere. */
    var clips by mutableStateOf<List<String>>(emptyList()); private set
    /** Whether the music sets the pace of the videos and changes them. */
    var clipMove by mutableStateOf(true); private set
    /** Rain and light drawn over the video. */
    var clipRain by mutableStateOf(false); private set
    /** Shows all of the video, with bars beside it if need be, instead of filling the space. */
    var clipWhole by mutableStateOf(false); private set
    fun changeClips(uris: List<String>) { clips = uris.distinct(); prefs.edit().putString("clips", clips.joinToString("\n")).remove("clip").apply() }
    fun changeClipMove(on: Boolean) { clipMove = on; prefs.edit().putBoolean("clip_move", on).apply() }
    fun changeClipRain(on: Boolean) { clipRain = on; prefs.edit().putBoolean("clip_rain", on).apply() }
    fun changeClipWhole(on: Boolean) { clipWhole = on; prefs.edit().putBoolean("clip_whole", on).apply() }
    var vizLocked by mutableStateOf(false)
    var original: List<String> = emptyList()
    /** Read by the sound thread. */
    @Volatile var liveEq = Eq(); private set

    var enh by mutableStateOf(Enh()); private set
    /** What was found out about the song being played. */
    var quality by mutableStateOf<Quality?>(null); private set
    var qualityPath by mutableStateOf(""); private set
    /** Everything the sound thread needs, swapped as one piece. */
    @Volatile var liveEnh: Pair<Enh, Quality?> = Enh() to null; private set
    private var comparing = false
    var onEnhanceOn: (() -> Unit)? = null

    fun changeEnh(e: Enh) {
        val started = e.on && !enh.on
        enh = e
        prefs.edit().putString("enhance", e.save()).apply()
        publish()
        if (started) onEnhanceOn?.invoke()
    }

    fun foundQuality(path: String, q: Quality?) { qualityPath = path; quality = q; publish() }
    fun compare(on: Boolean) { comparing = on; publish() }
    private fun publish() { liveEnh = enh.copy(on = enh.on && !comparing) to quality }

    var look by mutableStateOf(Look()); private set
    var lookBefore by mutableStateOf<List<Look>>(emptyList()); private set
    var savedLooks by mutableStateOf<List<Look>>(emptyList()); private set
    /** Opens the full-screen visual as soon as the player shows. Used by the automatic tests. */
    var openFull by mutableStateOf(false)

    fun changeLook(k: Look, keepUndo: Boolean = true) {
        if (k == look) return
        if (keepUndo) lookBefore = (lookBefore + look).takeLast(20)
        look = k
        prefs.edit().putString("look", k.save()).apply()
    }

    fun undoLook() { val k = lookBefore.lastOrNull() ?: return; lookBefore = lookBefore.dropLast(1); changeLook(k, keepUndo = false) }
    fun keepLook() = storeLooks(savedLooks + look)
    fun dropLook(k: Look) = storeLooks(savedLooks - k)
    private fun storeLooks(l: List<Look>) { savedLooks = l; prefs.edit().putString("looks", l.joinToString("\n") { it.save() }).apply() }

    fun load(ctx: Context) {
        prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
        chipVisuals = android.os.Build.VERSION.SDK_INT >= 33
        viz = Viz.load(prefs.getString("viz", null))
        vizNever = prefs.getString("viz_never", "").orEmpty().split('|').mapNotNull { styleNamed(it) }.toSet()
        vizFavs = prefs.getString("viz_favs", "").orEmpty().split('\n').filter { it.isNotBlank() && styleNamed(it.split('|').getOrNull(1).orEmpty()) != null }.map { Viz.load(it) }; vizFavsOnly = prefs.getBoolean("viz_favs_only", false)
        eq = Eq.load(prefs.getString("eq", null))
        liveEq = eq
        enh = Enh.load(prefs.getString("enhance", null))
        publish()
        look = Look.load(prefs.getString("look", null))
        savedLooks = prefs.getString("looks", "").orEmpty().split('\n').filter { it.isNotBlank() }.map { Look.load(it) }
        shuffle = prefs.getBoolean("shuffle", false)
        floating = prefs.getBoolean("floating", false)
        floatSmall = prefs.getBoolean("float_small", false)
        shape = FloatShape.entries.firstOrNull { it.name == prefs.getString("shape", null) } ?: FloatShape.Blob
        shapeSeed = prefs.getInt("shape_seed", 1)
        dockBottom = prefs.getBoolean("dock_bottom", false)
        shapeSurprise = prefs.getBoolean("shape_surprise", true)
        clips = (prefs.getString("clips", null) ?: prefs.getString("clip", null)).orEmpty().split("\n").filter { it.isNotBlank() }; clipMove = prefs.getBoolean("clip_move", true); clipRain = prefs.getBoolean("clip_rain", false); clipWhole = prefs.getBoolean("clip_whole", false)
        amber = prefs.getBoolean("amber", false)
    }

    /** Visuals the owner has saved, newest first, each with its colours and settings. */
    var vizFavs by mutableStateOf<List<Viz>>(emptyList()); private set
    /** Swiping and Random then stay among the favourites. */
    var vizFavsOnly by mutableStateOf(false); private set
    private fun usable(v: Viz) = if (v.style == VizStyle.Video) clips.isNotEmpty() else chipVisuals || !v.style.chip
    /** Visuals that are not to be suggested, and the last ones shown. */
    var vizNever by mutableStateOf<Set<VizStyle>>(emptySet()); private set
    val vizPast = ArrayList<VizStyle>()
    fun toggleVizNever(s: VizStyle) { vizNever = if (s in vizNever) vizNever - s else vizNever + s; prefs.edit().putString("viz_never", vizNever.joinToString("|") { it.name }).apply() }

    /** The favourites to choose from while [vizFavsOnly] is on; empty when it is off. */
    fun favRound(): List<Viz> = if (vizFavsOnly) vizFavs.filter { usable(it) } else emptyList()
    fun toggleVizFav(v: Viz) = keepFavs(if (vizFavs.any { it.sameLook(v) }) vizFavs.filterNot { it.sameLook(v) } else listOf(v) + vizFavs)
    private fun keepFavs(l: List<Viz>) { vizFavs = l; if (l.size < 2) changeVizFavsOnly(false); prefs.edit().putString("viz_favs", l.joinToString("\n") { it.save() }).apply() }
    fun changeVizFavsOnly(on: Boolean) { vizFavsOnly = on; prefs.edit().putBoolean("viz_favs_only", on).apply() }

    fun changeViz(v: Viz) { viz = v; prefs.edit().putString("viz", v.save()).apply() }
    fun changeEq(e: Eq) { eq = e; liveEq = e; prefs.edit().putString("eq", e.save()).apply() }
    fun changeShuffle(on: Boolean) { shuffle = on; prefs.edit().putBoolean("shuffle", on).apply() }
    fun changeFloating(on: Boolean) { floating = on; prefs.edit().putBoolean("floating", on).apply() }
    fun changeShape(k: FloatShape, seed: Int = shapeSeed) { shape = k; shapeSeed = seed; prefs.edit().putString("shape", k.name).putInt("shape_seed", seed).apply() }
    fun rollShape() { val (k, seed) = rollShape(shape, kotlin.random.Random); changeShape(k, seed) }
    fun changeSurprise(on: Boolean) { shapeSurprise = on; prefs.edit().putBoolean("shape_surprise", on).apply() }
    fun changeSmall(on: Boolean) { floatSmall = on; prefs.edit().putBoolean("float_small", on).apply() }
    /** Which edge the ticker sits on. */
    var dockBottom by mutableStateOf(false); private set
    fun changeDock(bottom: Boolean) { dockBottom = bottom; prefs.edit().putBoolean("dock_bottom", bottom).apply() }
    /** The brushed metal skin's display is green or amber. */
    var amber by mutableStateOf(false); private set
    fun changeAmber(on: Boolean) { amber = on; prefs.edit().putBoolean("amber", on).apply() }
    /** Counts taps on the floating player's text, for the skin that hides its buttons. */
    var floatTaps by mutableStateOf(0)
    var quizBest: Int get() = prefs.getInt("quiz_best", 0); set(v) = prefs.edit().putInt("quiz_best", v).apply()
    var floatX: Int get() = prefs.getInt("float_x", 40); set(v) = prefs.edit().putInt("float_x", v).apply()
    var floatY: Int get() = prefs.getInt("float_y", 260); set(v) = prefs.edit().putInt("float_y", v).apply()

    /** The current song keeps playing; everything else is rearranged around it. */
    fun toggleShuffle(p: Player) {
        changeShuffle(!shuffle)
        val n = p.mediaItemCount
        val i = p.currentMediaItemIndex
        if (n < 2) return
        val items = (0 until n).map { p.getMediaItemAt(it) }
        val rest = items.filterIndexed { k, _ -> k != i }
        if (i + 1 < n) p.removeMediaItems(i + 1, n)
        if (i > 0) p.removeMediaItems(0, i)
        if (shuffle) {
            original = items.map { it.mediaId }
            p.addMediaItems(rest.shuffled())
        } else {
            val rank = HashMap<String, Int>()
            original.forEachIndexed { k, path -> rank.putIfAbsent(path, k) }
            val here = rank[items[i].mediaId] ?: 0
            val (before, after) = rest.sortedBy { rank[it.mediaId] ?: Int.MAX_VALUE }.partition { (rank[it.mediaId] ?: Int.MAX_VALUE) < here }
            p.addMediaItems(after)
            p.addMediaItems(0, before)
        }
    }

    fun cycleRepeat(p: Player) {
        p.repeatMode = when (p.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
}

/** Applies the equaliser. When it is off, the sound passes through untouched. */
class EqProcessor : BaseAudioProcessor() {
    private val filter = EqFilter()
    private var used: Eq? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET

    override fun onFlush() { used = null }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val eq = Shared.liveEq
        if (!eq.on) {
            used = null
            out.put(inputBuffer)
        } else {
            val ch = inputAudioFormat.channelCount
            if (eq !== used) {
                val starting = used == null
                filter.setup(inputAudioFormat.sampleRate, ch, eq)
                if (starting) filter.clear()
                used = eq
            }
            var k = 0
            while (inputBuffer.remaining() >= 2) {
                val y = filter.run(inputBuffer.short / 32768.0, k)
                out.putShort((y * 32767).roundToInt().coerceIn(-32768, 32767).toShort())
                k = (k + 1) % ch
            }
        }
        out.flip()
    }
}

/** Applies Enhance. When it is off, the sound passes through untouched. */
class EnhanceProcessor : BaseAudioProcessor() {
    private val enhancer = Enhancer()
    private val v = DoubleArray(2)
    private var used: Pair<Enh, Quality?>? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount <= 2) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET

    override fun onFlush() { used = null }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val live = Shared.liveEnh
        if (!live.first.on) {
            used = null
            out.put(inputBuffer)
        } else {
            val ch = inputAudioFormat.channelCount
            if (live !== used) { enhancer.setup(inputAudioFormat.sampleRate, live.first, live.second, fresh = used == null); used = live }
            while (inputBuffer.remaining() >= ch * 2) {
                for (c in 0 until ch) v[c] = inputBuffer.short / 32768.0
                enhancer.run(v, ch)
                for (c in 0 until ch) out.putShort((v[c] * 32767).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }
        out.flip()
    }
}
