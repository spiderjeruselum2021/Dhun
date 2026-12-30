package com.sharad.dhun

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Listens in on Dhun's own player. No microphone is involved, and nothing is recorded or stored. */
object SoundTap : TeeAudioProcessor.AudioBufferSink {
    val ring = SoundRing()
    /** Half the difference between left and right, for meters that show each side. */
    val side = SoundRing()
    /** Length of the player's sound buffer: what is written now is heard this much later. */
    const val BUFFER_SEC = 0.4f
    @Volatile var watchers = 0
    private var channels = 2
    private var usable = false

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        ring.rate = sampleRateHz
        channels = channelCount
        usable = encoding == C.ENCODING_PCM_16BIT
        ring.cut(); side.cut()
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (watchers <= 0 || !usable || channels <= 0) return
        val b = buffer.duplicate().order(ByteOrder.nativeOrder())
        while (b.remaining() >= channels * 2) {
            var sum = 0
            var first = 0
            var second = 0
            repeat(channels) { k -> val x = b.short.toInt(); if (k == 0) first = x else if (k == 1) second = x; sum += x }
            side.add(if (channels == 2) (first - second) / 65536f else 0f)
            ring.add(sum / (32768f * channels))
        }
    }
}

private fun hue(h: Float, l: Float = 0.6f) = Color.hsl(h.coerceIn(0f, 360f), 0.95f, l)

fun paletteOf(v: Viz, cover: Color?): List<Color> = when (v.colours) {
    VizColours.Cover -> (cover ?: Color(0xFFF2A900)).let { listOf(lerp(it, Color.White, 0.12f), lerp(it, Color.White, 0.45f), lerp(it, Color.White, 0.85f)) }
    VizColours.Rainbow -> Rainbow(0f)
    VizColours.Mine -> listOf(hue(v.hueLow), lerp(hue(v.hueLow), hue(v.hueHigh), 0.5f), hue(v.hueHigh, 0.7f))
    else -> v.colours.stops!!.map { Color(it) }
}

/** The rainbow as three colours, for everything that uses just those; [mix] and the effects use all of it. */
class Rainbow(val phase: Float) : AbstractList<Color>() {
    private val three = List(3) { Color(rainbow(0.02f + it * 0.42f, phase)) }
    override val size get() = 3
    override fun get(index: Int) = three[index]
}

/** The colours of a visual from bottom to top, for the little round samples. */
fun sampleOf(v: Viz, cover: Color?): List<Color> = if (v.colours == VizColours.Rainbow) List(9) { Color(rainbow(it / 8f, 0f)) } else paletteOf(v, cover).reversed()

private fun mix(p: List<Color>, t: Float): Color = if (p is Rainbow) Color(rainbow(t, p.phase)) else if (t < 0.5f) lerp(p[0], p[1], t.coerceAtLeast(0f) * 2) else lerp(p[1], p[2], min(1f, t * 2 - 1))

/** The same "random" number every time for the same input, so patterns hold still. */
private fun dot(i: Int, j: Int = 0): Float { val x = sin(i * 127.1f + j * 311.7f) * 43758.547f; return x - kotlin.math.floor(x) }

private val SHARP = setOf(VizStyle.Plasma, VizStyle.Pools, VizStyle.Chrome, VizStyle.Fire, VizStyle.Mandelbrot, VizStyle.Turing)
    .plus(VizStyle.entries.filter { it.chip }).plus(VizStyle.Tesla).plus(VizStyle.Panda).plus(VizStyle.Ride).plus(listOf(VizStyle.Ocean, VizStyle.Indraloka, VizStyle.Samurai))
/** How sharp a visual is drawn at best. Nothing in a cloud has an edge, so the nebula needs only half, which is four times less work. */
private fun finest(s: VizStyle) = when (s) { VizStyle.Nebula -> 0.62f; VizStyle.Threads, VizStyle.Street, VizStyle.Web -> 0.62f; VizStyle.Symphony, VizStyle.Creation, VizStyle.Squares, VizStyle.Lake, VizStyle.Silk, VizStyle.Plume -> 0.8f; else -> 1f }
private val NIGHT = Color(0xFF080A1C)

/** Holds everything that changes from frame to frame. */
private class Engine {
    private val spectrum = Spectrum()
    private val scout by lazy { Spectrum() }
    private val head = PlayHead()
    val samples = FloatArray(4096)
    var levels = Levels(28)
    var time = 0f
    private var fire = FloatArray(0)
    private var firePx = IntArray(0)
    private var fireBmp: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    var kick = 0f
    private var hit = 0f
    private var snap = 0f
    private var hat = 0f
    private val ears = Ears()
    private val tuner = Tuner()
    private val pitch by lazy { Pitch() }
    private val hits = ArrayDeque<Hit>()
    private var told = -1L
    private var spin = 0f
    /** How much larger the whole picture is right now. Every visual answers the beat at least in this way. */
    var swell = 1f
    private val history = ArrayDeque<FloatArray>()
    private var sinceRow = 0f
    private var travel = 0f
    private val stars = Array(240) { floatArrayOf(Random.nextFloat() * 2 - 1, Random.nextFloat() * 2 - 1, Random.nextFloat() * 0.95f + 0.05f, Random.nextFloat()) }
    private val drops = ArrayList<FloatArray>() // x, y, speed x, speed y, age, colour
    private val rings = ArrayList<FloatArray>() // x, y, age, strength
    private var plasma: Bitmap? = null
    private var plasmaPx = IntArray(0)
    private var soft: Bitmap? = null
    private var softPx = IntArray(0)
    private var field = FloatArray(0)
    private val shifts = FloatArray(24)
    private var sinceGlitch = 0f
    private val blobs = Array(7) { FloatArray(3) }
    private val pen = CanvasPen()
    private var tint = IntArray(3)
    private val tint4 = IntArray(4)
    private val patterns by lazy { Patterns() }
    private val physics by lazy { Physics() }
    private val scenes by lazy { Scenes() }
    private val coming = FloatArray(4096)
    private val easel by lazy { CanvasEasel() }
    private val mood = Mood()
    private val story = Story()
    private val telling = Telling()
    private val tale by lazy { StoryLight() }
    private val early = FloatArray(28)
    private var sinceEarly = 1f
    private var where = -1f
    private var length = -1f
    fun newSong(seconds: Float) { story.reset(); length = seconds }

    private var pace = 0.02f
    private var slowFor = 0f
    private var paced: VizStyle? = null
    private var stuck = 0
    private var since = 0f
    private var smooth = 0f
    private var tries = 0

    private var heardAt = 0L
    private var arch = Rainbow(0f)
    private val paints = HashMap<VizStyle, List<Color>>()
    /** The rainbow moves; all other colours stay as they are given. */
    private fun inks(v: Viz, given: List<Color>) = if (v.style.painted && !v.dye) paints.getOrPut(v.style) { PAINTS.getValue(v.style).map { Color(it) } } else if (v.colours == VizColours.Rainbow) arch else given

    fun step(dt: Float, playing: Boolean, v: Viz, given: List<Color>, shape: Float) {
        val colours = inks(v, given)
        time += dt
        // Smooth movement matters more than sharpness, so a device that cannot do both works out fewer points
        if (v.style != paced) { paced = v.style; pace = 0.02f; slowFor = 0f; stuck = 0; since = 0f; smooth = 0f; tries = 0; easel.share = finest(v.style) }
        since += dt
        // The first moments don't count: the little program is still being prepared then. Nor does a pause, when fewer pictures are drawn anyway.
        if (playing && since > 0.7f && easel.sharp && !Shared.alwaysSharp && v.style in SHARP) {
            pace += (dt - pace) * 0.1f; slowFor = if (pace > 0.030f) slowFor + dt else 0f
            // Two very slow frames in a row are reason enough
            stuck = if (dt > 0.095f) stuck + 1 else 0
            if (stuck >= 2) { stuck = 0; slowFor = 2f }
            // After a good while of smooth running it may try a step up again, but not over and over
            smooth = if (pace < 0.019f) smooth + dt else 0f
            if (easel.share < finest(v.style) - 0.01f && smooth > 20f && tries < 2) { tries++; smooth = 0f; easel.share = min(finest(v.style), easel.share / 0.72f) }
            if (slowFor > 1.2f && easel.share > 0.3f) { smooth = 0f; slowFor = 0f; pace = 0.02f; easel.share *= 0.72f; android.util.Log.i("dhun", "visual: ${v.style} at ${(easel.share * 100).toInt()}%") }
        }
        if (levels.size != v.bars) levels = Levels(v.bars)
        val ring = SoundTap.ring
        if (playing) {
            val heard = head.advance(dt, ring.written, ring.rate, SoundTap.BUFFER_SEC + v.delay); heardAt = heard
            ring.read(samples, heard)
            // Beats are found a moment before they are heard. Visuals that plan ahead are told at once, and the beat itself lands on its very moment.
            ears.hear(ring, heard + (Ears.LEAD * ring.rate).toLong(), v.sense) { hits.addLast(it); if (it.kind == 0) Live.heard(it.at) }
            mood.soon = -1f
            for (b in hits) if (b.kind == 0 && b.at > told) { told = b.at; mood.soon = max(0f, (b.at - heard) / ring.rate.toFloat()); break }
            if (hits.isNotEmpty() && hits.first().at - heard > ring.rate) { hits.clear(); told = -1L }
            // The measuring stretch reaches a little into the future, or the bars would trail behind the sound by half its length
            ring.read(coming, heard + (0.040f * ring.rate).toLong()); spectrum.bars(coming, ring.rate, 1f, levels.target); tuner.step(levels.target, dt, v.gain, v.life, v.low, v.mid, v.high)
            Live.show(heard, ring.rate, v.delay, levels.target)
            // The story listens as far ahead as the beats do, with a measuring of its own a few dozen times a second
            sinceEarly += dt; if (v.story || v.style == VizStyle.Symphony || v.auto == VizAuto.Journey) if (sinceEarly > 0.045f) { sinceEarly = 0f; ring.read(coming, heard + (Ears.LEAD * ring.rate).toLong()); scout.bars(coming, ring.rate, 1f, early); val p = Live.place(); if (where >= 0 && p >= 0 && (p < where - 1.5f || p > where + 3f)) story.reset(); where = p }
            if (v.style.family == Family.Music) pitch.hear(coming, ring.rate, dt)
        } else {
            mood.soon = -1f; hits.clear()
            for (i in samples.indices) samples[i] *= 0.86f
            levels.target.fill(0f)
        }
        levels.step(dt, v.fall)
        if (v.style == VizStyle.Swirl) swirl(dt, v, colours)
        if (v.style == VizStyle.Fire) burn(colours)

        val bass = levels.bass
        hit = max(0f, hit - dt * 3); snap = max(0f, snap - dt * 5); hat = max(0f, hat - dt * 8); var beat = false
        while (playing && hits.isNotEmpty() && hits.first().at <= heardAt + 0.008f * ring.rate) {
            val b = hits.removeFirst(); if (heardAt - b.at > 0.15f * ring.rate) continue
            when (b.kind) { 0 -> { beat = true; hit = max(hit, b.power) }; 1 -> snap = max(snap, b.power); else -> hat = max(hat, b.power) }
        }
        if (beat) Live.beat = System.nanoTime()
        if (playing) { story.step(dt, early, Ears.LEAD, beat, where, length); Live.story = story }
        telling.step(dt, story, v.story && playing, v.gentle)
        // Gentle: the picture swells into a beat and out of it again instead of flashing
        kick = if (v.gentle) kick + (0.45f * hit - kick) * min(1f, dt * 7) else min(1f, hit * (0.35f + 0.65f * v.punch))
        swell = 1f + (0.022f * kick * kick + (if (v.gentle) 0f else 0.007f * snap)) * v.punch
        swell *= telling.zoom
        spin = (spin + dt * 0.045f + (if (beat) 0.02f else 0f)) % 1f; if (v.colours == VizColours.Rainbow) arch = Rainbow(spin)
        travel += dt * (0.12f + 1.1f * bass * v.gain) * telling.pace
        if (beat) mood.beats++
        mood.apply {
            this.dt = dt; time += dt; bars = levels.bar; gain = 1f; kick = this@Engine.kick; snap = this@Engine.snap; hat = this@Engine.hat; energy = story.energy; build = story.build; drop = story.drop; opening = story.opening; closing = story.closing; if (v.style.family == Family.Music) { notes = pitch.notes; home = pitch.home; if (!playing) pitch.rest(dt) }
            this.bass = min(1f, bass); mid = level(0.45f); high = level(0.8f); loud = min(1f, levels.loud)
            length = this@Engine.length; beatIn()
            t += dt * (v.fall / 1.6f).coerceIn(0.4f, 2.2f) * (if (playing) (0.35f + 1.5f * loud) * telling.pace else 0.12f)
        }
        when (v.style) {
            VizStyle.Ridges -> {
                sinceRow += dt
                if (sinceRow > 0.055f / (0.5f + v.fall / 2.5f)) { sinceRow = 0f; history.addFirst(levels.bar.copyOf()); while (history.size > 22) history.removeLast() }
            }
            VizStyle.Stars -> for (s in stars) {
                s[2] -= dt * (0.05f + 0.55f * bass * v.gain + 0.85f * kick) * (0.5f + v.fall / 3)
                if (s[2] <= 0.03f) { s[0] = Random.nextFloat() * 2 - 1; s[1] = Random.nextFloat() * 2 - 1; s[2] = 1f; s[3] = Random.nextFloat() }
            }
            VizStyle.Fountain -> {
                for (i in 0 until levels.size) {
                    val l = levels.bar[i]
                    if (l > 0.12f && drops.size < 700 && Random.nextFloat() < l * dt * 60 * 9 / levels.size)
                        drops += floatArrayOf((i + Random.nextFloat()) / levels.size, 1f, (Random.nextFloat() - 0.5f) * 0.12f, -(0.45f + 1.05f * l) * (0.9f + 0.2f * Random.nextFloat()), 0f, l)
                }
                for (d in drops) { d[0] += d[2] * dt; d[1] += d[3] * dt; d[3] += dt * (0.7f + 0.35f * v.fall); d[4] += dt }
                drops.removeAll { it[1] > 1.02f || it[4] > 5 }
            }
            VizStyle.Ripples -> {
                if (beat && rings.size < 16) rings += floatArrayOf(0.5f + (Random.nextFloat() - 0.5f) * 0.6f, 0.5f + (Random.nextFloat() - 0.5f) * 0.6f, 0f, 0.5f + bass)
                for (q in rings) q[2] += dt * (0.25f + 0.2f * v.fall)
                rings.removeAll { it[2] > 1f }
            }
            VizStyle.Plasma -> flow(v, colours)
            VizStyle.Pools -> pool(v, colours, shape)
            VizStyle.Chrome -> chrome(v, colours, shape)
            VizStyle.Falling -> fall(v, colours, shape)
            VizStyle.Glitch -> {
                sinceGlitch += dt
                for (i in shifts.indices) shifts[i] *= max(0f, 1 - dt * 7)
                if (beat || (playing && sinceGlitch > 1.4f)) {
                    sinceGlitch = 0f
                    repeat(if (beat) 7 else 2) { shifts[Random.nextInt(shifts.size)] = (Random.nextFloat() - 0.5f) * 0.45f * (0.5f + bass) }
                }
            }
            else -> {}
        }
    }

    private val trail by lazy { Trail() }

    /** The sound wave as a ring that grows, turns and fades like smoke. */
    private fun swirl(dt: Float, v: Viz, colours: List<Color>) {
        val k = dt * 60
        trail.step(dt, 1f + (0.012f + 0.03f * levels.bass) * k, sin(time * 0.23f) * 1.6f * k * PI.toFloat() / 180, sin(time * 0.6f) * 0.12f, cos(time * 0.47f) * 0.1f,
            Math.pow((1 - 0.035 * (0.5 + v.fall / 3)), k.toDouble()).toFloat(), mix(colours, 0.5f + 0.5f * sin(time * 0.7f)).toArgb(), 0.17f + 0.13f * levels.bass, { i ->
                // The two ends of the wave are blended so that the ring closes.
                val t = i / 120f; 1.3f * v.gain * (samples[1600 + i * 12] * (1 - t) + samples[1600 + (i - 120) * 12] * t)
            }, time * 0.4f)
    }

    private fun burn(colours: List<Color>) {
        val w = 144
        val h = 180
        if (fire.size != w * h) { fire = FloatArray(w * h); firePx = IntArray(w * h); fireBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        val n = levels.size
        repeat(2) {
            for (x in 0 until w) fire[(h - 1) * w + x] = fire[(h - 1) * w + x] * 0.8f + 0.2f * (levels.bar[x * n / w] * 1.25f * (0.6f + 0.4f * Random.nextFloat())).coerceAtMost(1f)
            for (y in 0 until h - 1) for (x in 0 until w) {
                val from = (y + 1) * w + (x + Random.nextInt(-1, 2)).coerceIn(0, w - 1)
                val also = min(h - 1, y + 2) * w + x
                fire[y * w + x] = max(0f, (fire[from] * 0.6f + fire[also] * 0.4f) - Random.nextFloat() * 0.016f)
            }
        }
        if (sharp("fire") { it.grid(fire, w, h, 1f) }) return
        val table = IntArray(65) { i -> val t = i / 64f; mix(colours, t).copy(alpha = min(1f, t * 3.2f)).toArgb() }
        for (i in fire.indices) firePx[i] = table[(fire[i] * 64).toInt().coerceIn(0, 64)]
        fireBmp!!.setPixels(firePx, 0, w, 0, 0, w, h)
    }

    // Plasma, pools, chrome and fire are drawn by the graphics chip where the device can do it. The numbers are set here, the drawing follows in paintOn.
    private val effects = HashMap<String, Effect>()
    private var ready: Effect? = null
    private inline fun sharp(name: String, fill: (Effect) -> Unit): Boolean {
        if (!easel.can(name)) { ready = null; return false }
        val x = effects.getOrPut(name) { Effect(name) }; fill(x); ready = x
        return true
    }
    private fun DrawScope.effect(colours: List<Color>): Boolean {
        val x = ready ?: return false
        easel.on = drawContext.canvas.nativeCanvas; easel.w = size.width; easel.h = size.height
        for (i in 0..2) x.colour("c$i", colours[i].toArgb())
        x.put("arc", if (colours is Rainbow) colours.phase else -1f)
        return easel.effect(x)
    }

    /** Slow waves of colour whose pattern bends with the bass and sharpens with the loudness. */
    private fun flow(v: Viz, colours: List<Color>) {
        val p = travel * 2.2f
        val bend = 1f + 0.8f * levels.bass
        val lift = 0.40f + 0.65f * min(1f, levels.loud * 1.8f * v.gain) + 0.28f * kick
        if (sharp("plasma") { it.put("p", p); it.put("bend", bend); it.put("lift", lift) }) return
        val w = 56
        val h = 72
        if (plasma == null) { plasma = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); plasmaPx = IntArray(w * h) }
        val table = IntArray(64) { i -> val t = i / 63f; lerp(Color(0xFF080A1C), mix(colours, t), min(1f, 0.15f + t * 1.7f)).toArgb() }
        for (y in 0 until h) for (x in 0 until w) {
            val a = x / w.toFloat() * 6f
            val b = y / h.toFloat() * 7.5f
            val q = sin(a * bend + p) + sin(b * 0.9f - p * 0.7f) + sin((a + b) * 0.6f + p * 0.5f) + sin(kotlin.math.hypot(a - 3 + sin(p * 0.3f) * 2, b - 3.7f + cos(p * 0.4f) * 2) * 1.6f * bend - p)
            plasmaPx[y * w + x] = table[((q / 8 + 0.5f) * lift * 63).toInt().coerceIn(0, 63)]
        }
        plasma!!.setPixels(plasmaPx, 0, w, 0, 0, w, h)
    }

    private fun canvas(w: Int, shape: Float): Int {
        val h = (w * shape).roundToInt().coerceIn(w / 3, w * 3)
        if (soft?.width != w || soft?.height != h) { soft = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); softPx = IntArray(w * h); field = FloatArray(w * h) }
        return h
    }

    /** Places the wandering blobs. Each one listens to its own part of the music. */
    private fun wander(w: Int, h: Int, v: Viz) {
        val t = time * 0.16f * (0.6f + v.fall / 3) + travel * 0.55f
        for (i in blobs.indices) {
            val l = levels.bar[i * (levels.size - 1) / (blobs.size - 1)]
            blobs[i][0] = w * (0.5f + 0.44f * sin(t * (0.7f + 0.13f * i) + i * 2.1f))
            blobs[i][1] = h * (0.5f + 0.46f * cos(t * (0.55f + 0.11f * i) + i * 1.3f))
            blobs[i][2] = 0.50f + 1.4f * l * v.gain + 0.45f * kick
        }
    }

    /** Pools of colour that swell with the music and melt into each other where they meet. */
    private fun pool(v: Viz, colours: List<Color>, shape: Float) {
        val w = 66
        val h = canvas(w, shape)
        wander(w, h, v)
        val tones = blobs.indices.map { i -> mix(colours, i / (blobs.size - 1f)).let { if (i % 3 == 1) lerp(it, NIGHT, 0.45f) else it } }
        val reach = w * h * 0.03f
        if (sharp("pools") { x ->
                x.put("time", time); x.put("bass", levels.bass); val spots = x.numbers.getOrPut("blob") { FloatArray(21) }; val inks = x.numbers.getOrPut("ink") { FloatArray(21) }
                for (i in 0 until 7) { blobs[i].copyInto(spots, i * 3); inks[i * 3] = tones[i].red; inks[i * 3 + 1] = tones[i].green; inks[i * 3 + 2] = tones[i].blue }
            }) return
        for (y in 0 until h) for (x in 0 until w) {
            var sum = 0f; var r = 0f; var g = 0f; var b = 0f; var first = 0f; var second = 0f
            for (i in blobs.indices) {
                val p = blobs[i]
                val dx = x - p[0] + 2.2f * sin(y * 0.16f + time * 0.9f + i)
                val dy = y - p[1] + 2.2f * sin(x * 0.19f - time * 0.7f + i * 2)
                var f = p[2] * reach / (dx * dx + dy * dy + reach * 0.35f)
                f *= f
                f *= f
                sum += f; r += f * tones[i].red; g += f * tones[i].green; b += f * tones[i].blue
                if (f > first) { second = first; first = f } else if (f > second) second = f
            }
            // A soft light runs along the line where two pools touch.
            val seam = (second / (first + 1e-9f)).let { it * it * it } * (0.10f + 0.28f * levels.bass)
            val near = kotlin.math.sqrt(kotlin.math.sqrt(first))
            val shade = 0.62f + 0.475f * near / (near + 0.45f)
            val k = shade / (sum + 1e-9f)
            softPx[y * w + x] = Color((r * k + seam).coerceIn(0f, 1f), (g * k + seam).coerceIn(0f, 1f), (b * k + seam).coerceIn(0f, 1f)).toArgb()
        }
        soft!!.setPixels(softPx, 0, w, 0, 0, w, h)
    }

    /** Molten metal: slow folds in a surface, whose slope decides which part of an imaginary studio it reflects. */
    private fun chrome(v: Viz, colours: List<Color>, shape: Float) {
        val w = 88
        val h = canvas(w, shape)
        val bass = levels.bass * v.gain
        val mid = levels.bar[levels.size / 3]
        val high = levels.bar[levels.size * 3 / 4]
        val q = time * 0.22f * (0.6f + v.fall / 3) + travel * 0.35f
        val z = 3.2f / w
        if (sharp("chrome") { it.put("q", q % 1000f); it.put("mid", mid); it.put("high", high); it.put("steep", 0.42f + 0.34f * min(1f, bass) + 0.22f * kick) }) return
        for (y in 0 until h) for (x in 0 until w) {
            val a = x * z
            val b = y * z
            val p = a + 0.55f * sin(b * 1.3f + q * 1.1f) + 0.30f * sin(b * 2.7f - q * 0.8f + a)
            val r = b + 0.55f * sin(a * 1.5f - q * 0.9f) + 0.30f * sin(a * 2.3f + q * 1.2f + b)
            field[y * w + x] = sin(p * 1.7f + q) + 0.8f * sin(r * 1.9f - q * 0.7f) + (0.25f + 0.5f * mid) * sin((p + r) * 2.3f + q * 1.7f) + 0.22f * high * sin(p * 5 + r * 3 - q * 3)
        }
        fun bump(t: Float, at: Float, sharp: Float) = kotlin.math.exp(-((t - at) * sharp).let { it * it })
        val table = IntArray(256) { i ->
            val t = i / 255f
            // Dark floor, a thin bright horizon, then a sky that brightens: what makes metal look like metal.
            val base = if (t > 0.5f) 0.10f + 0.95f * Math.pow(((t - 0.5) / 0.38).coerceIn(0.0, 1.0), 0.8).toFloat() else 0.05f + 0.45f * Math.pow(((t - 0.05) / 0.42).coerceIn(0.0, 1.0), 1.6).toFloat()
            val shine = (base + 0.85f * bump(t, 0.475f, 22f) + 0.25f * bump(t, 0.2f, 22f)).coerceIn(0f, 1f)
            val metal = lerp(mix(colours, t), Color(0xFF8E99B3), 0.38f)
            (if (shine < 0.65f) lerp(Color(0xFF05060F), metal, shine / 0.65f) else lerp(metal, Color.White, (shine - 0.65f) / 0.35f)).toArgb()
        }
        val k = (0.115f + 0.10f * min(1f, bass)) * 4 * w / 3.2f / 2
        for (y in 0 until h) for (x in 0 until w) {
            val nx = (field[y * w + min(w - 1, x + 1)] - field[y * w + max(0, x - 1)]) * k
            val ny = (field[min(h - 1, y + 1) * w + x] - field[max(0, y - 1) * w + x]) * k
            val u = 0.5f + 0.5f * (ny * 0.85f + nx * 0.5f) / kotlin.math.sqrt(1 + nx * nx + ny * ny)
            softPx[y * w + x] = table[(u * 255).toInt().coerceIn(0, 255)]
        }
        soft!!.setPixels(softPx, 0, w, 0, 0, w, h)
    }

    // Distance and direction of every pixel from the big galaxy, worked out once per size.
    private var polarFor = 0
    private var far = FloatArray(0)
    private var turn = FloatArray(0)
    private var wind = FloatArray(0)
    private val order = floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f)

    /** Pixel art: someone tumbling through space towards spinning galaxies. */
    private fun fall(v: Viz, colours: List<Color>, shape: Float) {
        val w = 60 + (v.bars * 1.2f).toInt()
        val h = canvas(w, shape)
        val t = time * (0.6f + v.fall / 4)
        val go = travel * 0.8f
        val bass = min(1f, levels.bass * v.gain)
        val mid = min(1f, levels.bar[levels.size / 3] * v.gain)
        val cx = w * 0.5f
        val cy = h * 0.66f
        val scale = min(w.toFloat(), h * 0.6f)
        if (polarFor != w * 10_000 + h) {
            polarFor = w * 10_000 + h
            far = FloatArray(w * h); turn = FloatArray(w * h); wind = FloatArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                val dx = (x - cx) / scale; val dy = (y - cy) / scale / 0.72f; val i = y * w + x
                far[i] = kotlin.math.hypot(dx, dy) + 1e-3f; turn[i] = kotlin.math.atan2(dy, dx); wind[i] = kotlin.math.ln(far[i])
            }
        }
        // Fourteen shades, from deep space to white. Dots of two neighbouring shades stand in for those in between.
        val night = Color(0xFF040612)
        val stops = listOf(0f to night, 0.30f to lerp(night, colours[0], 0.45f), 0.55f to lerp(colours[0], colours[1], 0.45f), 0.78f to colours[1], 0.93f to colours[2], 1f to Color.White)
        val shades = Array(14) { i -> val q = i / 13f; val k = stops.indexOfLast { it.first <= q }.coerceAtMost(stops.size - 2); lerp(stops[k].second, stops[k + 1].second, (q - stops[k].first) / (stops[k + 1].first - stops[k].first)) }
        val ink = IntArray(14) { shades[it].toArgb() }

        val spin = t * 0.45f + go * 0.9f
        val z = 1 + 0.10f * bass
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val r = far[i]
            val arm = 0.5f + 0.5f * cos(2 * (turn[i] - spin) + wind[i] * 5.2f)
            val fine = 0.5f + 0.5f * cos(5 * (turn[i] - spin * 1.15f) + wind[i] * 9)
            val core = r / (0.085f * z)
            field[i] = kotlin.math.exp(-r / (0.30f * z)) * (0.22f + 0.95f * arm * arm + 0.22f * fine * arm) + (if (core < 3) (0.75f + 0.5f * bass) * kotlin.math.exp(-core * core) else 0f) +
                0.10f * kotlin.math.exp(-r * 1.3f) + 0.05f * sin(x * 0.07f + t * 0.1f) * sin(y * 0.05f - t * 0.07f) + 0.02f
        }
        // Small galaxies drift past on the way down. They stay out of the space around the person.
        for (g in 0 until 4) {
            val c = (dot(g, 1) + t * 0.018f + go * 0.05f) % 1f
            val a = if (g % 2 == 0) -0.12f + 0.5f * dot(g, 2) else PI.toFloat() + 0.12f - 0.5f * dot(g, 2)
            val d = (0.34f + 0.7f * c) * scale
            val gx = cx + cos(a) * d; val gy = cy + sin(a) * d * 1.25f - (if (g > 1) h * 0.5f * c else 0f)
            val size = scale * (0.035f + 0.10f * c)
            val show = min(1f, c * 5) * min(1f, (1 - c) * 5)
            val reach = (size * 4).toInt() + 1
            for (y in max(0, (gy - reach).toInt())..min(h - 1, (gy + reach).toInt())) for (x in max(0, (gx - reach).toInt())..min(w - 1, (gx + reach).toInt())) {
                val u = (x - gx) / size
                val s = ((y - gy) + 0.45f * (x - gx) * (if (g % 2 == 0) -1 else 1)) / size / 0.55f
                val q = kotlin.math.hypot(u, s) + 1e-3f
                if (q > 4.5f) continue
                val arm = 0.5f + 0.5f * cos(2 * (kotlin.math.atan2(s, u) - t * (0.6f + 0.2f * g)) + kotlin.math.ln(q) * 4)
                val glow = show * (kotlin.math.exp(-q * 1.1f) * (0.25f + 0.8f * arm * arm) + 0.8f * kotlin.math.exp(-(q * 2.4f) * (q * 2.4f)))
                val i = y * w + x
                field[i] = max(field[i], field[i] * 0.5f + glow)
            }
        }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            softPx[i] = ink[(field[i].coerceIn(0f, 1f) * 13 + (order[(y and 3) * 4 + (x and 3)] + 0.5f) / 16).toInt().coerceIn(0, 13)]
        }
        fun put(x: Int, y: Int, c: Color, a: Float) { if (x in 0 until w && y in 0 until h) { val i = y * w + x; softPx[i] = lerp(Color(softPx[i]), c, a.coerceIn(0f, 1f)).toArgb() } }

        for (i in 0 until 110) {
            val s = (dot(i, 3) + t * 0.05f * (0.5f + dot(i, 4)) + go * 0.25f) % 1f
            val a = dot(i, 5) * 2 * PI.toFloat()
            val d = (0.12f + s * s * 1.6f) * scale
            val x = cx + cos(a) * d; val y = cy + sin(a) * d * 1.2f
            put(x.toInt(), y.toInt(), if (i % 4 == 0) shades[10] else Color.White, min(1f, s * 2) * (0.45f + 0.55f * kotlin.math.abs(sin(t * 2 + i))))
            if (s > 0.72f && i % 3 == 0) put((x - cos(a) * 1.6f).toInt(), (y - sin(a) * 1.6f).toInt(), shades[9], 0.5f)
        }

        // The person: a little skeleton, turned slowly, with limbs that flail more when the music does.
        val fx = w * 0.5f + sin(t * 0.7f) * w * 0.07f
        val fy = h * 0.33f + sin(t * 0.9f + 1) * h * 0.018f
        val l = scale * 0.37f * (1 + 0.03f * bass)
        val angle = 2.45f + sin(t * 0.45f) * 0.55f + sin(t * 0.23f) * 0.3f
        val ca = cos(angle); val sa = sin(angle)
        val flap = 0.12f + 0.38f * mid
        val w1 = sin(t * 2.6f) * flap; val w2 = sin(t * 2.6f + 1.7f) * flap
        val k1 = sin(t * 2.1f + 0.6f) * 0.22f; val k2 = sin(t * 2.1f + 2.6f) * 0.22f
        val half = PI.toFloat() / 2
        fun from(o: Offset, a: Float, len: Float) = Offset(o.x + cos(a) * len, o.y + sin(a) * len)
        val sh1 = Offset(-0.13f, -0.24f); val sh2 = Offset(0.13f, -0.24f); val h1 = Offset(-0.07f, 0.12f); val h2 = Offset(0.07f, 0.12f)
        val e1 = from(sh1, 2 * half + 0.45f + w1, 0.25f); val a1 = from(e1, 2 * half + 0.95f + w1 * 1.6f, 0.24f)
        val e2 = from(sh2, -0.55f - w2, 0.25f); val a2 = from(e2, -0.95f - w2 * 1.6f, 0.24f)
        val n1 = from(h1, half + 0.42f + k1, 0.29f); val f1 = from(n1, half - 0.25f + k1 * 1.5f, 0.28f)
        val n2 = from(h2, half - 0.30f - k2, 0.29f); val f2 = from(n2, half + 0.55f - k2 * 1.5f, 0.28f)
        val skin = Color(0xFFDB9E78); val shirt = Color(0xFFD3D9E4); val jeans = Color(0xFF3B4A78); val shoe = Color(0xFF171A2B); val hair = Color(0xFF241A1E)
        val toLight = Offset(cx - fx, cy - fy).let { it / it.getDistance().coerceAtLeast(1f) }
        fun limb(p: Offset, q: Offset, ra: Float, rb: Float, c: Color) {
            fun at(o: Offset) = Offset(fx + (o.x * ca - o.y * sa) * l, fy + (o.x * sa + o.y * ca) * l)
            val a = at(p); val b = at(q); val dx = b.x - a.x; val dy = b.y - a.y
            val len = max(1e-4f, dx * dx + dy * dy)
            val m = max(ra, rb) * l + 1
            for (y in max(0, (min(a.y, b.y) - m).toInt())..min(h - 1, (max(a.y, b.y) + m).toInt())) for (x in max(0, (min(a.x, b.x) - m).toInt())..min(w - 1, (max(a.x, b.x) + m).toInt())) {
                val s = (((x - a.x) * dx + (y - a.y) * dy) / len).coerceIn(0f, 1f)
                val ox = x - a.x - dx * s; val oy = y - a.y - dy * s
                val r = max(0.72f, (ra + (rb - ra) * s) * l)
                if (ox * ox + oy * oy > r * r) continue
                // The side facing the galaxy catches its light.
                val n = (ox * toLight.x + oy * toLight.y) / r
                softPx[y * w + x] = (if (n > 0.5f) lerp(c, shades[11], 0.68f) else lerp(Color.Black, c, if (n < -0.25f) 0.64f else if (n < 0.3f) 0.86f else 1f)).toArgb()
            }
        }
        limb(h1, n1, 0.062f, 0.052f, jeans); limb(n1, f1, 0.052f, 0.036f, jeans); limb(f1, from(f1, half + 0.5f, 0.07f), 0.042f, 0.03f, shoe)
        limb(h2, n2, 0.062f, 0.052f, jeans); limb(n2, f2, 0.052f, 0.036f, jeans); limb(f2, from(f2, half + 0.2f, 0.07f), 0.042f, 0.03f, shoe)
        limb(sh1, e1, 0.05f, 0.042f, shirt); limb(e1, a1, 0.04f, 0.03f, shirt); limb(a1, from(a1, 2 * half + 0.95f + w1 * 1.6f, 0.05f), 0.034f, 0.026f, skin)
        limb(sh2, e2, 0.05f, 0.042f, shirt); limb(e2, a2, 0.04f, 0.03f, shirt); limb(a2, from(a2, -0.95f - w2 * 1.6f, 0.05f), 0.034f, 0.026f, skin)
        limb(Offset(0f, -0.20f), Offset(0f, 0.10f), 0.15f, 0.105f, shirt); limb(Offset(0f, -0.30f), Offset(0f, -0.36f), 0.045f, 0.045f, skin); limb(Offset(0f, -0.44f), Offset(0f, -0.47f), 0.088f, 0.084f, hair)
        // Sparks trail upwards behind the fall.
        for (i in 0 until 18) {
            val s = (dot(i, 7) + t * (0.35f + 0.2f * dot(i, 8))) % 1f
            if (dot(i, (t * 8).toInt()) > 0.25f) put((fx + (dot(i, 9) - 0.5f) * l * 0.9f * (1 + s) + sin(t + i) * 2).toInt(), (fy - l * 0.35f - s * l * 1.5f).toInt(), shades[10], 1 - s)
        }
        soft!!.setPixels(softPx, 0, w, 0, 0, w, h)
    }

    /** Rain and coloured light over a video, both following the music. */
    private fun DrawScope.shower(v: Viz, colours: List<Color>) {
        val w = size.width; val h = size.height
        if (w < 8 || h < 8) return
        for (i in 0..2) tint[i] = colours[i].toArgb()
        pen.on = drawContext.canvas.nativeCanvas
        val hit = (levels.bass * v.gain).coerceIn(0f, 1f)
        for (i in 0..5) {
            val l = (levels.bar[i * (levels.size - 1) / 5] * v.gain).coerceIn(0f, 1f)
            val a = (150 * (0.10f + 0.75f * l)).toInt() shl 24
            pen.glow(if (i % 2 == 0) 0f else w, h * (0.12f + 0.38f * (i / 2)), w * (0.16f + 0.16f * l), h * 0.26f, (tint[i % 3] and 0xFFFFFF) or a)
        }
        pen.glow(w / 2, h, w * 0.7f, h * (0.05f + 0.10f * hit), (tint[1] and 0xFFFFFF) or ((120 * hit).toInt() shl 24))
        rain(pen, w, h, tint, time, levels.loud, near = false)
        rain(pen, w, h, tint, time, levels.loud, near = true)
    }

    /** Night drawing in from the edges, and the sparks and rings of the story, over any visual. */
    fun DrawScope.paintStory(v: Viz, given: List<Color>) {
        val q = telling.shade
        if (q > 0.01f) { val r = kotlin.math.hypot(size.width, size.height) / 2; drawRect(Brush.radialGradient(0.15f to Color(0xFF05060F).copy(alpha = 0.30f * q), 1f to Color(0xFF05060F).copy(alpha = min(1f, 1.25f * q)), center = Offset(size.width / 2, size.height / 2), radius = r)) }
        if (!v.story) return
        val colours = inks(v, given); val ink = if (colours is Rainbow) tint4.also { it[3] = colours.phase.toRawBits() } else tint; for (i in 0..2) ink[i] = colours[i].toArgb()
        easel.on = drawContext.canvas.nativeCanvas; easel.w = size.width; easel.h = size.height; tale.draw(easel, mood, ink, story, v.gentle)
    }

    // Every picture goes through a node, a kind of recording. When another visual takes over, the last recording becomes a still picture, which melts away over the new one.
    private var node: android.graphics.RenderNode? = null
    private var shown: VizStyle? = null
    private var still: Bitmap? = null
    private var stillShader: android.graphics.BitmapShader? = null
    private var ghostFor = 1f
    private var meltAt = 0f
    private val melt: Any? by lazy { if (android.os.Build.VERSION.SDK_INT >= 33) runCatching { android.graphics.RuntimeShader(MELT) }.getOrNull() else null }
    private val brush = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
    private val whole = android.graphics.RectF()
    private val ghostPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** The recording as something Android can turn into a picture. */
    private class Still(val node: android.graphics.RenderNode, val k: Float) : android.graphics.Picture() {
        override fun getWidth() = max(1, (node.width * k).toInt())
        override fun getHeight() = max(1, (node.height * k).toInt())
        override fun requiresHardwareAcceleration() = true
        override fun draw(canvas: android.graphics.Canvas) { canvas.save(); canvas.scale(k, k); canvas.drawRenderNode(node); canvas.restore() }
    }
    private fun forget() { still = null; stillShader = null; ghostPaint.shader = null }
    fun close() { forget(); node?.discardDisplayList(); node = null; shown = null }

    fun DrawScope.show(v: Viz, given: List<Color>) {
        val out = drawContext.canvas.nativeCanvas
        fun DrawScope.whole() { scale(swell) { paintOn(v, given) }; paintStory(v, given) }
        if (!out.isHardwareAccelerated || size.width < 2 || size.height < 2) { whole(); return }
        val rec1 = node ?: android.graphics.RenderNode("dhun").also { node = it }
        if (shown != v.style) {
            forget()
            // Over a video there is nothing to melt into, and a video itself is not in the recording
            val film = setOf(VizStyle.Video, VizStyle.Neon)
            if (!Shared.noMelt && shown != null && shown !in film && rec1.hasDisplayList() && rec1.width == size.width.toInt() && rec1.height == size.height.toInt()) {
                still = runCatching { Bitmap.createBitmap(Still(rec1, min(1f, 1600f / max(rec1.width, rec1.height)))) }.onFailure { android.util.Log.w("dhun", "melt: ${it.message}") }.getOrNull()
                ghostFor = if (v.auto == VizAuto.Journey) 2.2f else 0.7f; meltAt = time
            }
            shown = v.style
        }
        rec1.setPosition(0, 0, size.width.toInt(), size.height.toInt())
        val rec = rec1.beginRecording(); try { brush.draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(rec), size) { whole() } } finally { rec1.endRecording() }
        out.drawRenderNode(rec1)
        val old = still ?: return; val q = (time - meltAt) / ghostFor; if (q >= 1f) { forget(); return }
        whole.set(0f, 0f, size.width, size.height); val m = melt
        if (android.os.Build.VERSION.SDK_INT >= 33 && m is android.graphics.RuntimeShader) {
            val b = stillShader ?: android.graphics.BitmapShader(old, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP).also { it.setLocalMatrix(android.graphics.Matrix().apply { setScale(size.width / old.width, size.height / old.height) }); stillShader = it }
            m.setFloatUniform("q", q.coerceAtLeast(0f)); m.setFloatUniform("size", size.width, size.height); m.setInputShader("old", b); ghostPaint.shader = m; out.drawRect(whole, ghostPaint)
        } else { ghostPaint.alpha = ((1 - q) * 255).toInt().coerceIn(0, 255); out.drawBitmap(old, null, whole, ghostPaint) }
    }

    fun DrawScope.paintOn(v: Viz, given: List<Color>) {
        val colours = inks(v, given)
        val w = size.width
        val h = size.height
        val n = levels.size
        if (v.style.maths) {
            val tint = if (colours is Rainbow) tint4.also { it[3] = colours.phase.toRawBits() } else tint
            for (i in 0..2) tint[i] = colours[i].toArgb()
            easel.on = drawContext.canvas.nativeCanvas; easel.w = w; easel.h = h
            if (v.style.ordinal >= VizStyle.Dna.ordinal) scenes.draw(v.style, easel, mood, tint) else if (v.style.ordinal >= VizStyle.Poincare.ordinal) physics.draw(v.style, easel, mood, tint) else patterns.draw(v.style, easel, mood, tint)
        } else when (v.style) {
            VizStyle.Bars -> {
                // Bars of coloured glass that stand on a dark, polished floor
                val gap = w * 0.22f / n; val bw = (w - gap * (n + 1)) / n; val floor = h * 0.84f; val full = floor * 0.94f; val round = CornerRadius(min(bw * 0.42f, w * 0.012f))
                drawRect(Brush.verticalGradient(0f to colours[1].copy(alpha = 0f), 1f to colours[1].copy(alpha = 0.10f + 0.16f * kick), startY = h * 0.25f, endY = floor), size = Size(w, floor)); drawRect(Brush.verticalGradient(listOf(colours[0].copy(alpha = 0.16f + 0.14f * kick), Color.Transparent), startY = floor, endY = h), Offset(0f, floor), Size(w, h - floor))
                val brush = Brush.verticalGradient(0f to colours[2], 0.45f to colours[1], 1f to colours[0], startY = floor - full, endY = floor); val below = Brush.verticalGradient(0f to colours[0].copy(alpha = 0.42f), 1f to Color.Transparent, startY = floor, endY = h); val side = Color.White.copy(alpha = 0.26f); val dark = Color.Black.copy(alpha = 0.22f)
                val spring = 1f + 0.05f * mood.hop
                for (i in 0 until n) {
                    val x = gap + i * (bw + gap); val l = levels.bar[i]; val bh = max(bw * 0.5f, l * full * spring); val own = if (colours is Rainbow) mix(colours, i / (n - 1f)) else null
                    if (own != null) drawRoundRect(own, Offset(x, floor - bh), Size(bw, bh), round) else drawRoundRect(brush, Offset(x, floor - bh), Size(bw, bh), round)
                    drawRoundRect(side, Offset(x + bw * 0.12f, floor - bh + bw * 0.20f), Size(bw * 0.18f, max(0f, bh - bw * 0.4f)), round); drawRect(dark, Offset(x + bw * 0.80f, floor - bh + bw * 0.3f), Size(bw * 0.20f, max(0f, bh - bw * 0.3f))); drawRoundRect(Color.White.copy(alpha = 0.25f + 0.6f * l), Offset(x, floor - bh), Size(bw, max(1.5f, h * 0.005f)), round)
                    val rh = min(h - floor, bh * 0.45f); if (own != null) drawRect(own.copy(alpha = 0.20f), Offset(x, floor + 2f), Size(bw, rh)) else drawRect(below, Offset(x, floor + 2f), Size(bw, rh))
                    if (v.caps) { val y = floor - max(bh, levels.cap[i] * full) - h * 0.018f; drawRoundRect(colours[2], Offset(x, y), Size(bw, h * 0.009f), round); drawRect(colours[2].copy(alpha = 0.18f), Offset(x - gap * 0.5f, y - h * 0.006f), Size(bw + gap, h * 0.021f)) }
                }
                drawRect(Color.White.copy(alpha = 0.16f + 0.25f * kick), Offset(0f, floor), Size(w, max(1f, h * 0.0016f)))
            }
            VizStyle.Mirror -> {
                val gap = w * 0.3f / n
                val bw = (w - gap * (n + 1)) / n
                for (i in 0 until n) {
                    // Low notes in the middle, high notes towards both edges.
                    val k = (kotlin.math.abs(i - (n - 1) / 2f) * 2).toInt().coerceIn(0, n - 1)
                    val bh = max(bw, levels.bar[k] * h * 0.86f)
                    val x = gap + i * (bw + gap)
val c1 = mix(colours, levels.bar[k]); val yTop = (h - bh) / 2; drawRoundRect(c1.copy(alpha = 0.16f + 0.10f * kick), Offset(x - gap * 0.45f, yTop - gap * 0.6f), Size(bw + gap * 0.9f, bh + gap * 1.2f), CornerRadius(bw)); drawRoundRect(Brush.verticalGradient(0f to mix(colours, 1f), 0.5f to mix(listOf(c1, Color.White), 0.18f + 0.35f * levels.bar[k]), 1f to mix(colours, 1f), startY = yTop, endY = yTop + bh), Offset(x, yTop), Size(bw, bh), CornerRadius(bw / 2)); drawRoundRect(Color.White.copy(alpha = 0.30f), Offset(x + bw * 0.18f, yTop + bw * 0.45f), Size(bw * 0.17f, max(0f, bh - bw * 0.9f)), CornerRadius(bw * 0.1f))
                    if (v.caps) {
                        val c = max(bh, levels.cap[k] * h * 0.86f) / 2 + bw * 0.8f
                        drawCircle(colours[2], bw * 0.28f, Offset(x + bw / 2, h / 2 - c))
                        drawCircle(colours[2], bw * 0.28f, Offset(x + bw / 2, h / 2 + c))
                    }
                }
            }
            VizStyle.Wave -> {
                val start = waveStart(samples, 1500)
                val pts = 256
                val brush = Brush.horizontalGradient(if (colours is Rainbow) List(9) { mix(colours, it / 8f) } else colours)
                val path = Path()
                for (i in 0 until pts) {
                    val t = i / (pts - 1f)
                    val y = h / 2 - samples[start + i * 8] * h * 0.62f * v.gain
                    if (i == 0) path.moveTo(0f, y) else path.lineTo(t * w, y.coerceIn(h * 0.03f, h * 0.97f))
                }
                drawPath(path, brush, 0.25f, Stroke(w * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, brush, 1f, Stroke(w * 0.010f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            VizStyle.Ring -> {
                val c = Offset(w / 2, h / 2)
                val r = min(w, h) * 0.27f
                val room = min(w, h) * 0.2f
                val total = n * 2
                for (i in 0 until total) {
                    val k = if (i < n) i else total - 1 - i
                    val a = (PI / 2 + 2 * PI * (i + 0.5) / total).toFloat()
                    val d = Offset(cos(a), sin(a))
                    val len = room * levels.bar[k] + r * 0.03f
                    drawLine(mix(colours, levels.bar[k]), c + d * (r * 1.06f), c + d * (r * 1.06f + len), (2 * PI * r / total * 0.62).toFloat(), StrokeCap.Round)
                    if (v.caps) drawCircle(colours[2], r * 0.014f, c + d * (r * 1.12f + max(len, room * levels.cap[k])))
                }
            }
            VizStyle.Swirl -> {
                easel.on = drawContext.canvas.nativeCanvas; easel.w = w; easel.h = h; trail.draw(easel)
                patterns.crown(trail, easel, min(w, h) * (0.004f + 0.006f * levels.bass), mix(colours, 0.5f + 0.5f * sin(time * 0.7f)).toArgb())
            }
            VizStyle.Fire -> if (!effect(colours)) fireBmp?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Low) }
            VizStyle.Plasma -> if (!effect(colours)) plasma?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Low) }
            VizStyle.Pools, VizStyle.Chrome -> if (!effect(colours)) soft?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Medium) }
            VizStyle.Falling -> soft?.let { drawImage(it.asImageBitmap(), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.None) }
            VizStyle.Neon -> shower(v, colours)
            VizStyle.Video -> if (Shared.clipRain || Shared.clip == null) shower(v, colours)
            VizStyle.Edges -> {
                val deep = min(w, h) * 0.34f
                // A glow on all four sides that breathes with the bass.
                val glow = min(w, h) * (0.10f + 0.20f * levels.bass)
                val a = 0.25f + 0.5f * levels.bass
                val hot = mix(colours, 0.25f + 0.5f * levels.bass)
                drawRect(Brush.verticalGradient(listOf(hot.copy(alpha = a), Color.Transparent), 0f, glow), Offset.Zero, Size(w, glow))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, hot.copy(alpha = a)), h - glow, h), Offset(0f, h - glow), Size(w, glow))
                drawRect(Brush.horizontalGradient(listOf(hot.copy(alpha = a), Color.Transparent), 0f, glow), Offset.Zero, Size(glow, h))
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, hot.copy(alpha = a)), w - glow, w), Offset(w - glow, 0f), Size(glow, h))
                val round = 2 * (w + h)
                val m = (n * 4).coerceIn(64, 168)
                val gap = round / m
                for (i in 0 until m) {
                    val s = (i + 0.5f) * gap
                    // Low notes sit in the middle of the top and bottom, high notes in the middle of the sides.
                    val turn = (s - w / 2 + round) % round / round * 4
                    val f = turn % 2
                    val k = ((if (f < 1) f else 2 - f) * (n - 1)).roundToInt().coerceIn(0, n - 1)
                    val l = levels.bar[k]
                    val shake = sin(time * 46 + i * 1.9f) * (0.02f + 0.10f * kick) * l
                    val len = deep * (0.05f + l * (0.75f + 0.35f * dot(i)) + shake).coerceAtLeast(0.02f)
                    val p: Offset; val d: Offset
                    when {
                        s < w -> { p = Offset(s, 0f); d = Offset(0f, 1f) }
                        s < w + h -> { p = Offset(w, s - w); d = Offset(-1f, 0f) }
                        s < 2 * w + h -> { p = Offset(2 * w + h - s, h); d = Offset(0f, -1f) }
                        else -> { p = Offset(0f, round - s); d = Offset(1f, 0f) }
                    }
                    val c = mix(colours, (l * 0.8f + 0.2f * dot(i, 3)).coerceIn(0f, 1f))
                    drawLine(Brush.linearGradient(listOf(c, c.copy(alpha = 0.05f)), p, p + d * len), p, p + d * len, gap * 0.72f, StrokeCap.Round)
                    if (v.caps) drawCircle(colours[2], gap * 0.16f, p + d * (max(len, deep * levels.cap[k]) + gap * 0.9f), alpha = 0.3f + 0.7f * levels.cap[k])
                }
            }
            VizStyle.City -> {
                val ground = h * 0.70f
                drawRect(Brush.verticalGradient(0f to NIGHT, 0.75f to lerp(NIGHT, colours[1], 0.28f), 1f to lerp(NIGHT, colours[1], 0.5f), startY = 0f, endY = ground), Offset.Zero, Size(w, ground))
                // The big sign glowing behind the towers.
                val r = min(w, h) * 0.27f * (1 + 0.07f * kick)
                val sun = Offset(w * 0.5f, ground - h * 0.30f)
                drawCircle(Brush.radialGradient(listOf(colours[1].copy(alpha = 0.45f), Color.Transparent), sun, r * 1.8f), r * 1.8f, sun)
                drawCircle(Brush.verticalGradient(listOf(colours[2], colours[1]), sun.y - r, sun.y + r), r, sun)
                for (k in 0 until 7) drawRect(lerp(NIGHT, colours[1], 0.3f), Offset(sun.x - r, sun.y + r * (0.05f + k * 0.14f)), Size(2 * r, r * (0.02f + 0.012f * k)))
                val far = 15
                for (i in 0 until far) {
                    val bw = w / far
                    val bh = h * (0.12f + 0.24f * dot(i, 9))
                    drawRect(lerp(NIGHT, colours[0], 0.16f), Offset(i * bw, ground - bh), Size(bw * 1.04f, bh))
                }
                val count = min(n, 22)
                val bw = w / count
                for (i in 0 until count) {
                    val k = (kotlin.math.abs(i - (count - 1) / 2f) * 2).toInt() * (n - 1) / max(1, count - 1)
                    val l = levels.bar[k.coerceIn(0, n - 1)]
                    val bh = h * (0.05f + 0.10f * dot(i, 1) + 0.40f * l)
                    val x = i * bw
                    val neon = mix(colours, dot(i, 2))
                    drawRect(Color(0xFF0A0C22), Offset(x + bw * 0.05f, ground - bh), Size(bw * 0.9f, bh))
                    drawRect(neon, Offset(x + bw * 0.05f, ground - bh), Size(bw * 0.9f, max(2f, h * 0.004f)))
                    drawRect(neon.copy(alpha = 0.55f), Offset(x + bw * 0.05f, ground - bh), Size(max(1.5f, bw * 0.05f), bh))
                    val across = if (bw > w / 14) 3 else 2
                    val rowH = h * 0.019f
                    for (q in 1 until min(24, (bh / rowH).toInt())) for (c in 0 until across) {
                        val on = dot(i * 31 + q, c)
                        if (on > 0.42f) drawRect(mix(colours, on).copy(alpha = 0.25f + 0.7f * l), Offset(x + bw * (0.18f + c * 0.68f / across), ground - bh + q * rowH), Size(bw * 0.4f / across, rowH * 0.42f))
                    }
                    // Wet street below: the neon runs down it.
                    val sway = sin(time * 2 + i) * bw * 0.12f
                    drawRect(Brush.verticalGradient(listOf(neon.copy(alpha = 0.15f + 0.5f * l), Color.Transparent), ground, ground + bh * 0.75f + 1), Offset(x + bw * 0.2f + sway, ground), Size(bw * 0.6f, bh * 0.75f))
                }
                drawLine(colours[2], Offset(0f, ground), Offset(w, ground), max(2f, h * 0.003f), alpha = 0.8f)
                for (i in 0 until 60) {
                    val t = (dot(i, 5) + time * (0.9f + 0.6f * dot(i, 6)) * (0.5f + v.fall / 3)) % 1f
                    val x = dot(i, 7) * w * 1.1f - t * w * 0.06f
                    drawLine(Color.White, Offset(x, t * h), Offset(x - w * 0.006f, t * h + h * 0.035f), 1.5f, alpha = 0.10f + 0.16f * dot(i, 8))
                }
            }
            VizStyle.Glitch -> {
                val rows = n
                val rh = h / rows
                val split = w * (0.008f + 0.035f * kick)
                for (i in 0 until rows) {
                    val k = (kotlin.math.abs(i - (rows - 1) / 2f) * 2).toInt().coerceIn(0, n - 1)
                    val l = levels.bar[k]
                    val shove = shifts[i * shifts.size / rows] * w
                    val half = w * (0.02f + 0.44f * l)
                    val y = i * rh + rh * 0.14f
                    val bh = rh * 0.72f
                    val left = w / 2 - half + shove
                    drawRect(colours[0], Offset(left - split, y), Size(half * 2, bh), 0.75f, blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
                    drawRect(colours[1], Offset(left + split, y), Size(half * 2, bh), 0.75f, blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
                    drawRect(lerp(NIGHT, colours[2], 0.25f + 0.75f * l), Offset(left + split, y), Size(max(0f, half * 2 - split * 2), bh), 0.9f)
                    // Bits of signal that broke off.
                    val bit = (time * 7).toInt()
                    if (dot(i, bit) > 0.72f && l > 0.1f) drawRect(mix(colours, dot(i, bit + 1)), Offset(dot(i, bit + 2) * w, y), Size(w * 0.09f * dot(i, bit + 3), bh * 0.5f), 0.8f)
                }
                val gap = max(4f, h / 150)
                var y = (time * h * 0.02f) % gap
                while (y < h) { drawRect(Color.Black, Offset(0f, y), Size(w, gap * 0.38f), 0.30f); y += gap }
                val band = (time * 0.13f % 1.2f - 0.1f) * h
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, colours[2].copy(alpha = 0.10f), Color.Transparent), band, band + h * 0.12f), Offset(0f, band), Size(w, h * 0.12f))
            }
            VizStyle.Rain -> {
                val cols = 21
                val cell = w / cols
                val rows = (h / cell).toInt() + 1
                val tail = 15
                for (c in 0 until cols) {
                    val l = levels.bar[c * (n - 1) / (cols - 1)]
                    val fall = (time * (3.5f + 6 * dot(c, 1)) + travel * 7) * (0.5f + v.fall / 3)
                    for (stream in 0..1) {
                        val head = ((fall + dot(c, 4 + stream) * 97) % (rows + tail + 6f)).toInt()
                        if (stream == 1 && dot(c, 8) < 0.45f) continue
                        for (k in 0 until tail) {
                            val row = head - k
                            if (row !in 0 until rows) continue
                            val fade = (1 - k / tail.toFloat())
                            val ink = if (k == 0) Color.White else mix(colours, 0.15f + 0.85f * fade * (0.6f + l * 0.6f))
                            val alpha = fade * (0.40f + 0.65f * l + 0.40f * kick).coerceAtMost(1f)
                            // Little made-up characters, built from strokes.
                            val seed = c * 57 + row * 13 + if (k < 3) (time * 9).toInt() else 0
                            val x = c * cell + cell * 0.18f; val y = row * cell + cell * 0.14f; val u = cell * 0.16f
                            for (q in 0 until 4) {
                                val a = dot(seed, q)
                                if (q % 2 == 0) drawRect(ink, Offset(x, y + u * (a * 4).toInt()), Size(u * (2 + (a * 17 % 2)), u * 0.8f), alpha)
                                else drawRect(ink, Offset(x + u * (a * 3.4f).toInt(), y + u * (a * 7 % 2)), Size(u * 0.8f, u * (1.6f + a * 13 % 2)), alpha)
                            }
                        }
                    }
                }
            }
            VizStyle.Aurora -> {
                for (i in 0 until 70) drawCircle(Color.White, w * (0.0015f + 0.002f * dot(i, 2)), Offset(dot(i, 3) * w, dot(i, 4) * h * 0.9f), alpha = 0.25f + 0.35f * dot(i, 5) * (0.6f + 0.4f * sin(time * 2 + i)))
                val strips = 44
                val sw = w / strips
                for (veil in 0 until 3) for (i in 0..strips) {
                    val t = i / strips.toFloat()
                    val l = levels.bar[((kotlin.math.abs(((t + veil * 0.31f) % 1f) * 2 - 1)) * (n - 1)).toInt().coerceIn(0, n - 1)]
                    val wave = sin(t * (5 + veil * 1.7f) + time * (0.5f + 0.17f * veil) * (0.6f + v.fall / 4) + veil * 2) * 0.09f + sin(t * 13 - time * 0.8f + veil) * 0.03f
                    val foot = h * (0.50f + veil * 0.15f + wave)
                    val tall = h * (0.16f + 0.42f * l * v.gain)
                    val low = mix(colours, (veil * 0.28f + 0.12f * t).coerceIn(0f, 1f))
                    val high = mix(colours, (0.55f + veil * 0.2f).coerceAtMost(1f))
val at = androidx.compose.ui.unit.IntOffset((i * sw - sw * 0.5f).roundToInt(), (foot - tall).roundToInt())
                    val span = androidx.compose.ui.unit.IntSize((sw * 1.5f).roundToInt().coerceAtLeast(1), tall.roundToInt().coerceAtLeast(1))
                    drawImage(veilTop, dstOffset = at, dstSize = span, alpha = (0.08f + 0.26f * l + 0.20f * kick).coerceIn(0f, 1f), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(high))
                    drawImage(veilFoot, dstOffset = at, dstSize = span, alpha = (0.22f + 0.55f * l + 0.35f * kick).coerceIn(0f, 1f), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(low))
                }
            }
            VizStyle.Lasers -> {
                val far = kotlin.math.hypot(w, h)
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, mix(colours, 0.3f).copy(alpha = 0.10f + 0.30f * levels.bass)), h * 0.45f, h))
                val spots = listOf(0.08f, 0.5f, 0.92f)
                val beams = 9
                for ((q, sx) in spots.withIndex()) for (b in 0 until beams) {
                    val l = levels.bar[(b * 3 + q) * (n - 1) / (beams * 3)]
                    if (l < 0.04f) continue
                    val open = 0.55f + 0.5f * sin(time * 0.45f * (0.5f + v.fall / 3) + q * 1.7f)
                    val aim = -PI.toFloat() / 2 + (0.5f - sx) * 0.7f + sin(time * 0.33f + q * 2) * 0.35f + ((b - (beams - 1) / 2f) / beams) * 2.1f * open
                    val from = Offset(w * sx, h * 1.01f)
                    val to = from + Offset(cos(aim), sin(aim)) * far
                    val c = mix(colours, ((b + q * 2) % beams) / (beams - 1f))
                    val beam = Brush.linearGradient(listOf(c, c.copy(alpha = 0.12f)), from, to)
                    drawLine(beam, from, to, w * 0.030f * (0.4f + l + 0.9f * kick), StrokeCap.Butt, alpha = 0.12f + 0.18f * l + 0.16f * kick)
                    drawLine(beam, from, to, w * 0.0065f, StrokeCap.Butt, alpha = (0.2f + 0.9f * l).coerceAtMost(1f))
                    drawLine(Color.White, from, from + (to - from) * 0.5f, w * 0.0018f, alpha = 0.7f * l)
                }
                for (sx in spots) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f + 0.6f * levels.bass), Color.Transparent), Offset(w * sx, h), w * (0.05f + 0.10f * levels.bass)), w * (0.05f + 0.10f * levels.bass), Offset(w * sx, h))
            }
            VizStyle.Blocks -> {
                val cw = w / n
                val rows = (h / cw * 1.35f).toInt().coerceIn(8, 48)
                val ch = h / rows
                for (i in 0 until n) {
                    val lit = (levels.bar[i] * rows * 0.95f).roundToInt()
                    val top = (levels.cap[i] * rows * 0.95f).roundToInt()
                    for (k in 0 until rows) {
                        val c = mix(colours, k / (rows - 1f))
                        val on = k < lit || (v.caps && k == top && top > 0)
                        val at = Offset(i * cw + cw * 0.1f, h - (k + 1) * ch + ch * 0.12f); val size1 = Size(cw * 0.8f, ch * 0.76f); val soft = CornerRadius(min(cw, ch) * 0.14f)
                        if (on) { if (k == lit - 1) drawRoundRect(c.copy(alpha = 0.28f), Offset(at.x - cw * 0.1f, at.y - ch * 0.12f), Size(cw, ch), soft); drawRoundRect(c, at, size1, soft); drawRoundRect(Color.White.copy(alpha = 0.34f), at, Size(size1.width, size1.height * 0.22f), soft); drawRect(Color.Black.copy(alpha = 0.16f), Offset(at.x, at.y + size1.height * 0.72f), Size(size1.width, size1.height * 0.28f)) } else drawRoundRect(c.copy(alpha = 0.06f), at, size1, soft)
                    }
                }
            }
            VizStyle.Ridges -> {
                val rows = history.size; val glide = (sinceRow / (0.055f / (0.5f + v.fall / 2.5f))).coerceIn(0f, 1f); val top1 = mix(colours, 0.9f)
                drawCircle(Brush.radialGradient(0f to top1.copy(alpha = 0.55f + 0.2f * kick), 0.32f to top1.copy(alpha = 0.30f), 1f to Color.Transparent, center = Offset(w / 2, h * 0.30f), radius = w * 0.55f), w * 0.55f, Offset(w / 2, h * 0.30f))
                for (k in rows - 1 downTo 0) {
                    // The rows glide: between two steps each one is on its way to the next place
                    val near = 1 - min(1f, (k + glide) / 22f)
                    val y = h * (0.3f + 0.66f * near * near)
                    val half = w * (0.3f + 0.32f * near)
                    val tall = h * (0.1f + 0.24f * near) * 1.1f
                    val row = history[k]
                    val line = Path()
                    val m = row.size * 2
                    for (i in 0 until m) {
                        // Bass in the middle of the range, treble on the slopes.
                        val b = if (i < row.size) row.size - 1 - i else i - row.size
                        val edge = sin(PI.toFloat() * i / (m - 1))
                        val x = w / 2 - half + 2 * half * i / (m - 1)
                        val yy = y - row[b] * tall * edge
                        if (i == 0) line.moveTo(x, yy) else line.lineTo(x, yy)
                    }
                    val body = Path().apply { addPath(line); lineTo(w / 2 + half, h * 1.1f); lineTo(w / 2 - half, h * 1.1f); close() }
                    drawPath(body, Brush.verticalGradient(listOf(mix(listOf(Color(0xFF080A1C), mix(colours, 1 - near)), 0.30f), Color(0xFF080A1C)), startY = y - tall * 0.7f, endY = y + tall * 0.25f))
                    drawPath(line, mix(colours, 1 - near), (0.25f + 0.75f * near) * min(1f, (22f - k - glide) / 4f), Stroke(max(1.5f, w * 0.005f * near), join = StrokeJoin.Round))
                }
            }
            VizStyle.Stars -> {
                val c = Offset(w / 2, h / 2)
                val spread = max(w, h) * 0.5f
                val streak = 0.02f + 0.05f * levels.bass + 0.12f * kick
                for (s in stars) {
                    val z = s[2]
                    val far = z + streak
                    val a = c + Offset(s[0], s[1]) * (spread * 0.35f / z)
                    val b = c + Offset(s[0], s[1]) * (spread * 0.35f / far)
                    drawLine(mix(colours, 0.35f + 0.65f * s[3]), b, a, (1 - z) * w * 0.009f + 1f, StrokeCap.Round, alpha = (1.15f - z).coerceIn(0.1f, 1f))
                }
            }
            VizStyle.Tunnel -> {
                val count = 16
                for (k in 0 until count) {
                    val d = ((k / count.toFloat() + travel * 0.35f * (0.5f + v.fall / 3)) % 1f)
                    val r = max(w, h) * 0.62f * d * d * (1 + 0.1f * kick)
                    if (r < 3) continue
                    val c = Offset(w / 2 + sin(time * 0.5f) * w * 0.16f * (1 - d), h / 2 + cos(time * 0.4f) * h * 0.13f * (1 - d))
                    val path = Path()
                    val pts = 72
                    for (i in 0..pts) {
                        val a = 2 * PI.toFloat() * i / pts + time * 0.25f + k * 0.12f
                        val b = kotlin.math.abs(i % pts - pts / 2) * (n - 1) / (pts / 2)
                        val rr = r * (0.82f + 0.42f * levels.bar[b])
                        val x = c.x + rr * cos(a); val y = c.y + rr * sin(a)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, mix(colours, d), d.coerceIn(0.08f, 1f), Stroke(1.5f + w * 0.012f * d, join = StrokeJoin.Round))
                }
            }
            VizStyle.Fountain -> for (d in drops) drawCircle(mix(colours, d[5]), w * (0.006f + 0.008f * d[5]), Offset(d[0] * w, d[1] * h), alpha = (1.2f - d[4] * 0.45f).coerceIn(0f, 1f))
            VizStyle.Kaleido -> {
                val c = Offset(w / 2, h / 2)
                val reach = min(w, h) * 0.5f
                val wedges = 10
                for (k in 0 until wedges) for (side in listOf(1f, -1f)) {
                    val base = 2 * PI.toFloat() * k / wedges + time * 0.12f
                    for (j in 0 until 9) {
                        val b = j * (n - 1) / 8
                        val l = levels.bar[b]
                        val r = reach * (0.12f + 0.1f * j) * (0.9f + 0.18f * sin(time * 0.6f + j))
                        val off = side * (0.02f + 0.27f * (0.5f + 0.5f * sin(time * 0.35f * (0.5f + v.fall / 3) + j * 1.3f)))
                        val p = c + Offset(cos(base + off), sin(base + off)) * r
                        val s = reach * (0.012f + 0.1f * l)
                        val turn = base + off + time * 0.5f
                        val shape = Path()
                        val corners = 3 + j % 3
                        for (q in 0 until corners) {
                            val a = turn + 2 * PI.toFloat() * q / corners
                            if (q == 0) shape.moveTo(p.x + s * cos(a), p.y + s * sin(a)) else shape.lineTo(p.x + s * cos(a), p.y + s * sin(a))
                        }
                        shape.close()
                        drawPath(shape, mix(colours, (j / 8f + time * 0.05f) % 1f), 0.3f + 0.6f * l)
                    }
                }
            }
            VizStyle.Ripples -> {
                val big = max(w, h) * 0.55f
                for (q in rings) for (e in 0..2) {
                    val t = q[2] - e * 0.07f
                    if (t > 0) drawCircle(mix(colours, t), big * t, Offset(q[0] * w, q[1] * h), (1 - t) * (0.95f - e * 0.28f), Stroke(1.5f + w * 0.014f * (1 - t) * q[3]))
                }
                val r = min(w, h) * (0.05f + 0.12f * levels.bass * v.gain)
                drawCircle(Brush.radialGradient(listOf(colours[2], colours[1].copy(alpha = 0.5f), Color.Transparent), Offset(w / 2, h / 2), r * 1.8f), r * 1.8f, Offset(w / 2, h / 2))
            }
            else -> {}
        }
    }
}

@Composable
fun Visual(song: Song?, cover: Color?, viz: Viz, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val v by rememberUpdatedState(viz)
    // Where nobody has worked out the cover's colour yet, such as the floating player, it is done here
    val own = if (cover == null && viz.colours == VizColours.Cover) coverTint(song) else null
    val colours by rememberUpdatedState(paletteOf(viz, cover ?: own))
    val playing by rememberUpdatedState(isPlaying)
    val engine = remember { Engine() }
    var frame by remember { mutableLongStateOf(0L) }
    var shape by remember { mutableFloatStateOf(1f) }
    androidx.lifecycle.compose.LifecycleStartEffect(Unit) { SoundTap.watchers++; onStopOrDispose { SoundTap.watchers-- } }
    DisposableEffect(engine) { onDispose { engine.close() } }
    LaunchedEffect(song?.path) { engine.newSong((song?.durationMs ?: 0L) / 1000f) }
    LaunchedEffect(Unit) {
        var last = 0L
        var rest = 0f
        while (true) withFrameNanos { t ->
            // About 60 pictures a second is plenty, even on a 120 Hz screen, and half of that once the music has stopped and settled.
            if (last == 0L) last = t
            else if (t - last > (if (rest > 2f) 30_000_000 else 10_000_000)) {
                rest = if (playing) 0f else rest + (t - last) / 1e9f
                engine.step(min(0.1f, (t - last) / 1e9f), playing, v, colours, shape)
                last = t
                frame = t
            }
        }
    }
    Box(modifier.clipToBounds().background(Color(0xFF080A1C)).semantics { contentDescription = "${viz.style.label} moving with the music" }, contentAlignment = Alignment.Center) {
        if (viz.style == VizStyle.Neon) NeonView(isPlaying) { if (frame >= 0) engine.kick else 0f }
        if (viz.style == VizStyle.Video) Shared.clip?.let { ClipView(it, isPlaying, Shared.clipWhole) { if (frame >= 0 && Shared.clipRain) engine.kick else 0f } }
        Canvas(Modifier.fillMaxSize()) {
            if (size.width > 0) shape = size.height / size.width
            if (frame >= 0) with(engine) { show(v, colours) }
        }
        if (viz.style == VizStyle.Video && Shared.clip == null) Note("Choose a video in Visuals")
        if (viz.style == VizStyle.Edges) BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(minOf(maxWidth, maxHeight) * 0.36f).clip(RoundedCornerShape(12))) { Cover(song, Modifier.fillMaxSize(), 0.dp) }
        }
        if (viz.style == VizStyle.Ring) BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(minOf(maxWidth, maxHeight) * 0.5f).clip(CircleShape)) { Cover(song, Modifier.fillMaxSize(), 0.dp) }
        }
    }
}

/** "Your video" is passed over until a video has been chosen. */
fun nextStyle(v: Viz, by: Int): Viz {
    Shared.favRound().let { if (it.isNotEmpty()) return stepFavourite(v, it, by) }
    val all = VizStyle.entries.filter { if (it == VizStyle.Video) Shared.clip != null else chipVisuals || !it.chip }
    return v.copy(style = all[(all.indexOf(v.style).coerceAtLeast(0) + by).mod(all.size)])
}

/** Any new look, or another favourite when only those are wanted. */
fun randomViz(v: Viz): Viz = Shared.favRound().let { if (it.isNotEmpty()) rollFavourite(v, it, Random) else rollViz(v, Random) }

/** Draws rain and soft light on an Android canvas. */
private class CanvasPen : Pen {
    lateinit var on: android.graphics.Canvas
    private val path = android.graphics.Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val spot = android.graphics.RectF()

    private fun trace(p: FloatArray, n: Int) { path.rewind(); path.moveTo(p[0], p[1]); for (i in 1 until n) path.lineTo(p[i * 2], p[i * 2 + 1]) }
    override fun line(p: FloatArray, n: Int, width: Float, argb: Int) {
        paint.style = Paint.Style.STROKE; paint.strokeWidth = width; paint.color = argb
        // Raindrops are too thin for their ends to show, and square ends are much quicker to draw
        if (n == 2) { paint.strokeCap = if (width < 6) Paint.Cap.BUTT else Paint.Cap.ROUND; on.drawLine(p[0], p[1], p[2], p[3], paint); paint.strokeCap = Paint.Cap.ROUND } else { trace(p, n); on.drawPath(path, paint) }
    }
    override fun glow(x: Float, y: Float, rx: Float, ry: Float, argb: Int) { paint.style = Paint.Style.FILL; paint.color = argb; spot.set(x - rx, y - ry, x + rx, y + ry); on.drawBitmap(blur, null, spot, paint) }

    private companion object {
        /** One soft spot, coloured and stretched as needed, so no new gradients are made while it moves. */
        val blur: Bitmap by lazy {
            val n = 128; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ALPHA_8); val px = ByteArray(n * n)
            for (y in 0 until n) for (x in 0 until n) { val r = kotlin.math.hypot(x - 63.5f, y - 63.5f) / 63.5f; px[y * n + x] = (255 * (1 - r).coerceAtLeast(0f).let { it * it * (1.6f - 0.6f * it) }).toInt().toByte() }
            b.copyPixelsFromBuffer(ByteBuffer.wrap(px)); b
        }
    }
}

/** Draws [Patterns] on an Android canvas. */
private class CanvasEasel : Easel {
    lateinit var on: android.graphics.Canvas
    override var w = 0f
    override var h = 0f
    override var add = false
        set(v) { field = v; val mode = if (v) android.graphics.BlendMode.PLUS else android.graphics.BlendMode.SRC_OVER; paint.blendMode = mode; plain.blendMode = mode }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE }
    private val plain = Paint(Paint.FILTER_BITMAP_FLAG).apply { color = -1 }
    private var small: Bitmap? = null
    private val all = android.graphics.RectF()

    override fun dots(xy: FloatArray, n: Int, wide: Float, colour: Int) { paint.strokeWidth = wide; paint.color = colour; on.drawPoints(xy, 0, n, paint) }
    override fun mesh(xy: FloatArray, n: Int, colours: IntArray) = on.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, n, xy, 0, null, 0, colours, 0, null, 0, 0, plain)
    private val pen by lazy { Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textAlign = Paint.Align.CENTER } }
    private val upright by lazy { android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL) }
    private val leaning by lazy { android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.ITALIC) }
    override fun words(t: String, x: Float, y: Float, tall: Float, colour: Int, lean: Boolean) { pen.typeface = if (lean) leaning else upright; pen.textSize = tall; pen.color = colour; on.drawText(t, x, y + tall * 0.34f, pen) }
    /** How much of the screen's own sharpness the little programs use, from a third to all of it. */
    var share = 1f
    private val node by lazy { android.graphics.RenderNode("visual") }
    /** These little programs need Android 13. */
    val sharp = android.os.Build.VERSION.SDK_INT >= 33
    // One that fails is given up on its own. The others carry on.
    private val failed = HashSet<String>()
    fun can(name: String) = sharp && name !in failed
    private val programs = HashMap<String, Any>()
    private val grids = arrayOfNulls<Bitmap>(3)
    private var turn = 0
    override fun effect(x: Effect): Boolean {
        if (!can(x.name) || android.os.Build.VERSION.SDK_INT < 33) return false
        try {
            val s = programs.getOrPut(x.name) { android.graphics.RuntimeShader(EFFECTS.getValue(x.name)) } as android.graphics.RuntimeShader
            val less = share < 0.99f && on.isHardwareAccelerated; val sw = if (less) kotlin.math.ceil(w * share) else w; val sh = if (less) kotlin.math.ceil(h * share) else h
            s.setFloatUniform("size", sw, sh)
            for ((k, v) in x.numbers) s.setFloatUniform(k, v)
            x.grid?.let { g ->
                // Three pictures take turns, so none is changed while it is still being shown
                turn = (turn + 1) % 3
                val b = grids[turn]?.takeIf { it.width == x.gridW && it.height == x.gridH } ?: Bitmap.createBitmap(x.gridW, x.gridH, Bitmap.Config.ARGB_8888).also { grids[turn] = it }
                b.setPixels(g, 0, x.gridW, 0, 0, x.gridW, x.gridH)
                s.setInputBuffer("field", android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP))
                s.setFloatUniform("grid", x.gridW.toFloat(), x.gridH.toFloat())
            }
            plain.shader = s
            if (less) {
                // Drawn small on a layer of its own, then stretched
                node.setPosition(0, 0, sw.toInt(), sh.toInt()); node.setUseCompositingLayer(true, null)
                val c = node.beginRecording(); c.drawRect(0f, 0f, sw, sh, plain); node.endRecording()
                on.save(); on.scale(w / sw, h / sh); on.drawRenderNode(node); on.restore()
            } else on.drawRect(0f, 0f, w, h, plain)
            plain.shader = null
            return true
        } catch (e: RuntimeException) {
            android.util.Log.w("dhun", "visual: ${x.name} ${e.message}"); plain.shader = null; failed += x.name
            return false
        }
    }
    override fun picture(px: IntArray, w: Int, h: Int) {
        val b = small?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { small = it }
        b.setPixels(px, 0, w, 0, 0, w, h); all.set(0f, 0f, this.w, this.h); on.drawBitmap(b, null, all, plain)
    }
}

/** Sideways swipe changes the style. */
fun Modifier.swipeStyles(vm: Vm, changed: () -> Unit = {}): Modifier = pointerInput("swipe") {
    var total = 0f
    detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
        // Checked here rather than by removing the gesture, so that touches always keep working.
        if (!Shared.vizLocked && kotlin.math.abs(total) > 90) { vm.changeViz(nextStyle(vm.viz, if (total < 0) 1 else -1)); changed() }
    }) { _, d -> total += d }
}

@Composable
fun FullVisual(vm: Vm, song: Song, cover: Color?, close: () -> Unit) {
    val view = LocalView.current
    // Back is ignored while locked, so a stray swipe from the edge does not close it.
    BackHandler { if (!Shared.vizLocked) close() else vm.message = "Tap the screen, then the lock, to unlock" }
    DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { Shared.vizLocked = false; view.keepScreenOn = false; bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    val locked = Shared.vizLocked
    var shown by remember { mutableIntStateOf(1) } // goes up on every touch, 0 means hidden
    LaunchedEffect(shown, locked, vm.viz.style, song.path) { if (shown > 0) { kotlinx.coroutines.delay(5000); shown = 0 } }
    Box(Modifier.fillMaxSize().background(Color(0xFF080A1C)).swipeStyles(vm) { shown++ }.pointerInput("tap") { detectTapGestures { shown = if (shown > 0) 0 else 1 } }
        .semantics { onClick("Show or hide the controls") { shown = if (shown > 0) 0 else 1; true } }) {
        Visual(song, cover, vm.viz, vm.playing, Modifier.fillMaxSize())
        AnimatedVisibility(shown > 0, Modifier.fillMaxSize(), fadeIn(), fadeOut()) { Box(Modifier.fillMaxSize()) {
            Row(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!locked) {
                    val kept = Shared.vizFavs.any { it.sameLook(vm.viz) }
                    Round(if (kept) Ic.Heart else Ic.HeartOff, if (kept) "Remove this visual from favourites" else "Save this visual to favourites") { Shared.toggleVizFav(vm.viz); shown++ }
                    Round(Ic.Dice, "Random visual") { vm.changeViz(randomViz(vm.viz)); shown++ }
                    Round(Ic.Unlock, "Lock this visual") { Shared.vizLocked = true; shown++ }
                    Round(Ic.Close, "Close full screen", close)
                } else Round(Ic.Lock, "Unlock") { Shared.vizLocked = false; shown++ }
            }
            // The words sit on a shade of their own, or a bright visual would swallow them
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(0f to Color(0x0005060F), 0.4f to Color(0xA605060F), 1f to Color(0xE605060F))).windowInsetsPadding(WindowInsets.displayCutout).padding(start = 28.dp, end = 28.dp, top = 64.dp, bottom = 28.dp)) {
                Text(song.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (locked) "${vm.viz.style.label} is locked. Tap the lock to change it or close." else "${vm.viz.style.label}. Swipe sideways to change.", Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = Color(0xE6FFFFFF))
                IDEAS[vm.viz.style]?.let { Text(it, Modifier.padding(top = 6.dp).widthIn(max = 480.dp), style = MaterialTheme.typography.bodyMedium, color = Color(0xE6FFFFFF)) }
            }
        } }
    }
}

@Composable
private fun Round(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) =
    IconBtn(icon, label, Modifier.clip(CircleShape).background(Color(0x99141838)), Color.White, onClick = onClick)

/** Rolls a new look by itself when asked to, unless the current one is locked. */
@Composable
fun VisualChanger(vm: Vm, song: Song) {
    LaunchedEffect(vm) { Live.place = { vm.place } }
    val auto = vm.viz.auto
    val locked = Shared.vizLocked
    var last by remember { mutableStateOf(song.path) }
    LaunchedEffect(song.path) {
        if (song.path != last && auto == VizAuto.Song && !locked) vm.changeViz(randomViz(vm.viz))
        last = song.path
    }
    LaunchedEffect(auto, locked) {
        while (auto == VizAuto.Half && !locked) { kotlinx.coroutines.delay(30_000); if (vm.playing) vm.changeViz(randomViz(vm.viz)) }
    }
    // A journey moves on when the song does: at a drop, when it falls quiet, or after a while on a beat
    LaunchedEffect(auto, locked, vm.viz.trip) {
        if (auto != VizAuto.Journey || locked) return@LaunchedEffect
        val past = ArrayList<VizStyle>().apply { add(vm.viz.style) }; var stayed = 0f; var part = Live.story?.parts ?: 0; var from = Live.story; var path = vm.now?.path
        fun go(lively: Boolean) {
            val favs = Shared.favRound(); if (past.last() != vm.viz.style) past += vm.viz.style
            vm.changeViz(if (favs.isNotEmpty()) rollFavourite(vm.viz, favs, Random) else vm.viz.copy(style = nextStop(vm.viz.trip, lively, past, visuals(), Random))); past += vm.viz.style; while (past.size > 20) past.removeAt(0); stayed = 0f
        }
        if (Shared.favRound().isEmpty() && vm.viz.trip != Trip.Everywhere && vm.viz.style !in vm.viz.trip.calm + vm.viz.trip.wild) go((Live.story?.energy ?: 0.5f) > 0.5f)
        while (true) {
            kotlinx.coroutines.delay(60); if (!vm.playing) continue; stayed += 0.06f; val s = Live.story ?: continue
            if (s !== from) { from = s; part = s.parts }
            val now = vm.now?.path; if (now != path) { path = now; part = s.parts; if (stayed > 5f) go(false); continue }
            if (s.parts != part) { part = s.parts; if (stayed > 10f) { go(s.loudPart); continue } }
            if (stayed > 42f && (System.nanoTime() - Live.beat < 90_000_000L || stayed > 46f)) go(s.energy > 0.5f)
        }
    }
}

@Composable
private fun Knob(label: String, value: Float, range: ClosedFloatingPointRange<Float>, low: String, high: String, steps: Int = 0, set: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Slider(value, set, Modifier.semantics { contentDescription = label }, valueRange = range, steps = steps)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(low, high).forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun VisualSheet(vm: Vm, song: Song, cover: Color?, full: () -> Unit, close: () -> Unit) {
    val v = vm.viz
    // One family at a time, starting with that of the visual now showing. Null is the shelf of favourites.
    var shelf by remember { mutableStateOf<Family?>(v.style.family) }
    LaunchedEffect(v.style.family) { if (shelf != null) shelf = v.style.family }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Visuals", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton({ vm.changeViz(randomViz(vm.viz)) }) { Icon(Ic.Dice, null, Modifier.size(20.dp)); Text("  Random") }
                TextButton({ close(); full() }) { Text("Full screen") }
            }
            Visual(song, cover, vm.viz, vm.playing, Modifier.padding(vertical = 8.dp).fillMaxWidth().height(if (isShort()) 84.dp else 190.dp).clip(soft(14.dp)).swipeStyles(vm))
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(v.style.label, style = MaterialTheme.typography.titleSmall)
                    IDEAS[v.style]?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                val kept = Shared.vizFavs.any { it.sameLook(v) }
                IconBtn(if (kept) Ic.Heart else Ic.HeartOff, if (kept) "Remove this visual from favourites" else "Save this visual to favourites", tint = MaterialTheme.colorScheme.tertiary) { Shared.toggleVizFav(v) }
            }
            if (!vm.playing) Text("Play a song to see it move.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                val shelves = listOf(null) + Family.entries
                PrimaryScrollableTabRow(shelves.indexOf(shelf), containerColor = Color.Transparent, edgePadding = 12.dp) {
                    for (f in shelves) Tab(shelf == f, { shelf = f }, text = { Text(f?.label ?: "Favourites") })
                }
                Spacer(Modifier.height(8.dp))
                if (shelf == null) Favourites(vm, cover)
                else FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VizStyle.entries.filter { it.family == shelf && (chipVisuals || !it.chip) }.forEach { s -> FilterChip(v.style == s, { vm.changeViz(v.copy(style = s, on = true)) }, { Text(s.label) }) }
                }
                Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(on = !v.on)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show in the player instead of the cover", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(v.on, { vm.changeViz(v.copy(on = it)) })
                }
            }
            if (v.style == VizStyle.Video) item { ClipOptions() }
            item {
                Text("Colours", Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (v.style.painted) FilterChip(!v.dye, { vm.changeViz(v.copy(dye = false)) }, { Text("Its own") }, leadingIcon = {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(PAINTS.getValue(v.style).map { Color(it) }.reversed())))
                    })
                    VizColours.entries.forEach { k ->
                        FilterChip(v.colours == k && (v.dye || !v.style.painted), { vm.changeViz(v.copy(colours = k, dye = v.dye || v.style.painted)) }, { Text(k.label) }, leadingIcon = {
                            Box(Modifier.size(18.dp).clip(CircleShape).background(if (k == VizColours.Rainbow) Brush.sweepGradient(sampleOf(v.copy(colours = k), cover)) else Brush.verticalGradient(sampleOf(v.copy(colours = k), cover))))
                        })
                    }
                }
            }
            if (v.colours == VizColours.Mine && (v.dye || !v.style.painted)) item {
                HueBar("Quiet colour", v.hueLow) { vm.changeViz(vm.viz.copy(hueLow = it)) }
                HueBar("Loud colour", v.hueHigh) { vm.changeViz(vm.viz.copy(hueHigh = it)) }
            }
            if (v.style == VizStyle.Falling) item { Knob("Pixels", v.bars.toFloat(), 8f..64f, "Large, chunky", "Small, fine") { vm.changeViz(vm.viz.copy(bars = it.roundToInt())) } }
            if (!v.style.maths && v.style !in listOf(VizStyle.Neon, VizStyle.Video, VizStyle.Falling, VizStyle.Wave, VizStyle.Swirl, VizStyle.Stars, VizStyle.Kaleido, VizStyle.Ripples, VizStyle.Plasma, VizStyle.Pools, VizStyle.Chrome, VizStyle.Rain, VizStyle.Aurora, VizStyle.Lasers)) item { Knob("Number of bars", v.bars.toFloat(), 8f..64f, "Few, wide", "Many, thin") { vm.changeViz(vm.viz.copy(bars = it.roundToInt())) } }
            item { Knob("Strength", v.gain, 0.5f..1.8f, "Gentle", "Strong") { vm.changeViz(vm.viz.copy(gain = it)) } }
            if (v.style != VizStyle.Wave && v.style != VizStyle.Plasma && v.style != VizStyle.Video && v.style != VizStyle.Neon) item { Knob("Speed", v.fall, 0.5f..4f, "Slow, floating", "Quick, snappy") { vm.changeViz(vm.viz.copy(fall = it)) } }
            if (v.style in listOf(VizStyle.Bars, VizStyle.Mirror, VizStyle.Ring, VizStyle.Blocks, VizStyle.Edges)) item {
                Row(Modifier.fillMaxWidth().clickable { vm.changeViz(v.copy(caps = !v.caps)) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Falling caps above the bars", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(v.caps, { vm.changeViz(v.copy(caps = it)) })
                }
            }
            item {
                Text("Pick a new random look", Modifier.padding(start = 24.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VizAuto.entries.forEach { a -> FilterChip(v.auto == a, { vm.changeViz(v.copy(auto = a)) }, { Text(a.label) }) }
                }
                if (v.auto == VizAuto.Journey) {
                    Text("Visuals melt into each other as the song changes.", Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Trip.entries.forEach { t -> FilterChip(v.trip == t, { vm.changeViz(vm.viz.copy(trip = t)) }, { Text(t.label) }) } }
                }
            }
            item { Matching(vm) }
            item { TextButton({ vm.changeViz(Viz(on = v.on, style = v.style, auto = v.auto, delay = v.delay, gentle = v.gentle, story = v.story, trip = v.trip)) }, Modifier.padding(horizontal = 12.dp)) { Text("Reset to standard settings") } }
        }
    }
}

/** The saved visuals. Tapping one brings back its colours and settings as well. */
@Composable
private fun Favourites(vm: Vm, cover: Color?) {
    val v = vm.viz
    val all = Shared.vizFavs
    if (all.isEmpty()) return Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text("No favourites yet", style = MaterialTheme.typography.titleMedium)
        Text("Tap the heart to save the visual you see, with its colours and settings.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Column(Modifier.padding(vertical = 4.dp)) {
        for (f in all) {
            val now = f.sameLook(v)
            Row(Modifier.fillMaxWidth().background(if (now) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent).clickable(onClickLabel = "Show this visual") { vm.changeViz(v.wearing(f).copy(on = true)) }.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(if (f.colours == VizColours.Rainbow) Brush.sweepGradient(sampleOf(f, cover)) else Brush.verticalGradient(sampleOf(f, cover))))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(f.style.label, style = MaterialTheme.typography.bodyLarge)
                    Text(f.colours.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconBtn(Ic.Close, "Remove ${f.style.label}, ${f.colours.label}, from favourites", size = 20.dp) { Shared.toggleVizFav(f) }
            }
        }
        if (all.size > 1) Row(Modifier.fillMaxWidth().clickable { Shared.changeVizFavsOnly(!Shared.vizFavsOnly) }.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Swipe and Random use only favourites", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(Shared.vizFavsOnly, { Shared.changeVizFavsOnly(it) })
        }
    }
}

@Composable
private fun HueBar(label: String, value: Float, set: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Brush.horizontalGradient((0..12).map { hue(it * 30f) })))
            Slider(value, set, Modifier.semantics { contentDescription = label }, valueRange = 0f..360f, colors = SliderDefaults.colors(activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent))
        }
    }
}

/** One white strip that fades in and out, tinted for each strip of the aurora. Making new gradients for every strip of every frame fills up graphics memory. */
private fun veil(level: (Float) -> Float): androidx.compose.ui.graphics.ImageBitmap {
    val b = android.graphics.Bitmap.createBitmap(2, 128, android.graphics.Bitmap.Config.ARGB_8888)
    for (y in 0 until 128) { val c = (255 * level(y / 127f).coerceIn(0f, 1f)).toInt() shl 24 or 0xFFFFFF; b.setPixel(0, y, c); b.setPixel(1, y, c) }
    return b.asImageBitmap()
}
private val veilTop by lazy { veil { if (it < 0.45f) it / 0.45f else (0.93f - it) / 0.48f } }
private val veilFoot by lazy { veil { if (it < 0.93f) (it - 0.45f) / 0.48f else (1 - it) / 0.07f } }
