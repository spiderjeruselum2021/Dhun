package com.sharad.dhun

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/* The rules of "Guess the song". Pure logic, so it can be unit tested. */

const val QUIZ_LENGTH = 10
const val QUIZ_CHOICES = 5
const val QUIZ_SECONDS = 12

class Question(val song: Song, val options: List<Song>)

private val nameless = Regex("^(track|audio|aud|rec|recording|voice|unknown|untitled|new recording|whatsapp|ptt|sound|song|music|file)?[\\s_\\-0-9.]*(wa[0-9]+)?$", RegexOption.IGNORE_CASE)

/** The title without track numbers and download-site clutter. */
fun quizTitle(s: Song): String = cleanName(s.title)

/** Songs whose titles can be guessed: long enough, properly named, and only one of each title. */
fun quizSongs(songs: List<Song>): List<Song> =
    songs.filter { it.durationMs >= 30_000 && norm(quizTitle(it)).isNotBlank() && !nameless.matches(quizTitle(it)) }.distinctBy { norm(quizTitle(it)) }

/** Titles so alike that telling them apart would be unfair, such as a song and its remix. */
fun tooAlike(a: Song, b: Song): Boolean { val x = norm(quizTitle(a)); val y = norm(quizTitle(b)); return x == y || x in y || y in x }

/**
 * [pool] is what gets asked, [all] is where the wrong answers come from.
 * Up to two wrong answers share the song's category or singer, so they are believable.
 */
fun questions(pool: List<Song>, all: List<Song>, r: Random, kind: (Song) -> String? = { null }, n: Int = QUIZ_LENGTH): List<Question> {
    val others = quizSongs(all)
    return quizSongs(pool).shuffled(r).asSequence().mapNotNull { s ->
        val wrong = ArrayList<Song>()
        fun take(from: List<Song>, upTo: Int) { for (o in from) { if (wrong.size >= upTo) return; if (!tooAlike(o, s) && wrong.none { tooAlike(it, o) }) wrong += o } }
        val mixed = others.shuffled(r)
        take(mixed.filter { o -> (kind(s) != null && kind(o) == kind(s)) || (s.hasArtist && o.artist == s.artist) }, 2)
        take(mixed, QUIZ_CHOICES - 1)
        if (wrong.size < 2) null else Question(s, (wrong + s).shuffled(r))
    }.take(n).toList()
}

/** Quicker answers are worth more: 100 at once, 50 at the last moment. [left] runs from 1 to 0. */
fun quizPoints(left: Float): Int = (50 + 50 * left.coerceIn(0f, 1f)).roundToInt()

/** How many wrong answers have dropped away by now. At least one always stays. */
fun dropped(left: Float, options: Int): Int = (if (left < 0.18f) 3 else if (left < 0.40f) 2 else if (left < 0.65f) 1 else 0).coerceAtMost(options - 2).coerceAtLeast(0)

/**
 * Finds the stretch of a song's opening with the least singing, so the clip doesn't give away the title. In seconds.
 * Voices sit in the middle of a stereo recording between about 300 and 3000 Hz, so that is what is measured.
 */
fun clipStart(mid: FloatArray, side: FloatArray?, rate: Int, want: Int = QUIZ_SECONDS): Float {
    val step = rate / 2
    if (step <= 0) return 0f
    val n = mid.size / step
    if (n <= want * 2) return 0f
    val loud = FloatArray(n)
    val voice = FloatArray(n)
    val lo = 1 - exp(-2 * PI * 300 / rate).toFloat()
    val hi = 1 - exp(-2 * PI * 3000 / rate).toFloat()
    fun bands(x: FloatArray, out: FloatArray, whole: FloatArray?) {
        var a = 0f; var b = 0f
        for (f in 0 until n) {
            var e = 0.0; var w = 0.0
            for (i in f * step until (f + 1) * step) {
                a += hi * (x[i] - a); b += lo * (a - b)
                val v = a - b
                e += v * v; w += x[i] * x[i]
            }
            out[f] = sqrt(e / step).toFloat(); whole?.set(f, sqrt(w / step).toFloat())
        }
    }
    bands(mid, voice, loud)
    if (side != null) { val s = FloatArray(n); bands(side, s, null); for (i in 0 until n) voice[i] = max(0f, voice[i] - s[i]) }
    val top = loud.max()
    if (top < 1e-4f) return 0f
    val begin = loud.indexOfFirst { it > top * 0.08f }.coerceAtLeast(0)
    val normal = loud.sorted()[n / 2]
    val most = voice.max() + 1e-6f
    val w = want * 2
    var best = Float.MAX_VALUE
    var at = begin
    for (s in begin..n - w) {
        var v = 0f; var l = 0f; var silent = 0; var peak = 0f
        for (i in s until s + w) { v += voice[i]; peak = max(peak, voice[i]); l += loud[i]; if (loud[i] < top * 0.03f) silent++ }
        // Singing anywhere in the clip counts, and so does a clip too quiet to recognise. Ties go to the opening.
        val score = 0.6f * v / w / most + 0.4f * peak / most + (if (l / w < normal * 0.3f) 0.5f else 0f) + 0.1f * silent + 0.2f * (s - begin) / n
        if (score < best - 1e-4f) { best = score; at = s }
    }
    return at.coerceAtMost(max(0, n - w)) / 2f
}
