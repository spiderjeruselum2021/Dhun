package com.sharad.dhun

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/* How Dhun looks. The colour maths has no Android code, so readability can be unit tested. */

enum class LookFont(val label: String) { Anek("Anek"), Cyber("Cyber"), Round("Round"), Slab("Slab"), Phone("Device") }
enum class LookCover(val label: String) { Soft("Rounded"), Circle("Circles"), Square("Square") }
enum class LookBack(val label: String) { Plain("Plain"), Glow("Glow"), Grid("Grid"), Dots("Dots"), Waves("Waves") }

data class Look(
    /** The original Dhun colours are hand-picked; every other look is worked out from two hues. */
    val original: Boolean = true,
    val main: Float = 232f,
    val accent: Float = 43f,
    /** 0 is grey, 1 is vivid. */
    val punch: Float = 0.7f,
    val black: Boolean = false,
    val font: LookFont = LookFont.Anek,
    val size: Float = 1f,
    val corner: Float = 1f,
    val cover: LookCover = LookCover.Soft,
    val back: LookBack = LookBack.Plain,
    val space: Float = 1f,
) {
    fun save() = listOf(original, main, accent, punch, black, font.name, size, corner, cover.name, back.name, space).joinToString("|")

    companion object {
        fun load(s: String?): Look = runCatching {
            val p = s!!.split('|')
            Look(p[0].toBoolean(), p[1].toFloat().mod(360f), p[2].toFloat().mod(360f), p[3].toFloat().coerceIn(0f, 1f), p[4].toBoolean(), LookFont.valueOf(p[5]),
                p[6].toFloat().coerceIn(0.85f, 1.25f), p[7].toFloat().coerceIn(0f, 2f), LookCover.valueOf(p[8]), LookBack.valueOf(p[9]), p[10].toFloat().coerceIn(0.6f, 1.5f))
        }.getOrDefault(Look())

        val ready: List<Pair<String, Look>> = listOf(
            "Dhun" to Look(),
            "Night city" to Look(false, 186f, 338f, 1f, true, LookFont.Cyber, 1f, 0.15f, LookCover.Square, LookBack.Grid, 0.9f),
            "Candy" to Look(false, 330f, 190f, 0.9f, false, LookFont.Round, 1f, 1.9f, LookCover.Soft, LookBack.Dots),
            "Forest" to Look(false, 145f, 42f, 0.55f, false, LookFont.Anek, 1f, 1.2f, LookCover.Soft, LookBack.Waves),
            "Newsprint" to Look(false, 30f, 8f, 0.12f, false, LookFont.Slab, 1f, 0f, LookCover.Square, LookBack.Plain),
            "Vinyl" to Look(false, 14f, 48f, 0.6f, false, LookFont.Slab, 1f, 1f, LookCover.Circle, LookBack.Glow),
            "Deep sea" to Look(false, 205f, 165f, 0.85f, false, LookFont.Round, 1f, 1.5f, LookCover.Circle, LookBack.Waves),
            "Synthwave" to Look(false, 285f, 325f, 1f, false, LookFont.Cyber, 1f, 0.6f, LookCover.Soft, LookBack.Glow),
        )
    }
}

/** Rolls everything except text size, which is about eyesight rather than taste. */
fun rollLook(now: Look, r: Random): Look {
    val main = r.nextFloat() * 360
    // Accents that sit well with the main colour: opposite, a third away, or a near neighbour.
    val accent = (main + listOf(180f, 150f, 210f, 120f, 240f, 40f, 320f).random(r) + r.nextFloat() * 16 - 8).mod(360f)
    return Look(
        original = false, main = main, accent = accent, punch = 0.35f + r.nextFloat() * 0.65f, black = r.nextFloat() < 0.25f,
        font = LookFont.entries.filter { it != now.font }.random(r), size = now.size, corner = listOf(0f, 0.4f, 1f, 1.5f, 2f).random(r),
        cover = LookCover.entries.random(r), back = LookBack.entries.random(r), space = listOf(0.8f, 1f, 1.2f).random(r),
    )
}

// ---------- colour ----------

fun hsl(h: Float, s: Float, l: Float): Int {
    val a = s * min(l, 1 - l)
    fun f(n: Float): Int { val k = (n + h / 30).mod(12f); return ((l - a * max(-1f, min(min(k - 3, 9 - k), 1f))) * 255 + 0.5f).toInt().coerceIn(0, 255) }
    return (0xFF shl 24) or (f(0f) shl 16) or (f(8f) shl 8) or f(4f)
}

fun brightness(c: Int): Double {
    fun f(v: Int): Double { val x = v / 255.0; return if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * f(c shr 16 and 255) + 0.7152 * f(c shr 8 and 255) + 0.0722 * f(c and 255)
}

fun contrast(a: Int, b: Int): Double { val x = brightness(a); val y = brightness(b); return (max(x, y) + 0.05) / (min(x, y) + 0.05) }

/** The shade of this hue closest to [l] that can be read on every one of [on]. */
fun readable(h: Float, s: Float, l: Float, least: Double, vararg on: Int): Int {
    for (i in 0..100) for (x in listOf(l + i / 100f, l - i / 100f)) if (x in 0f..1f) { val c = hsl(h, s, x); if (on.all { contrast(c, it) >= least }) return c }
    return if (contrast(-1, on[0]) > contrast(0xFF shl 24, on[0])) -1 else (0xFF shl 24)
}

data class Tones(
    val back: Int, val lowest: Int, val low: Int, val mid: Int, val high: Int, val highest: Int, val ink: Int, val soft: Int, val line: Int, val faint: Int,
    val primary: Int, val onPrimary: Int, val hero: Int, val onHero: Int, val secondary: Int, val onSecondary: Int, val quiet: Int, val onQuiet: Int, val accent: Int, val onAccent: Int,
)

fun tonesOf(k: Look, dark: Boolean): Tones {
    val h = k.main
    val a = k.accent
    val p = k.punch
    val tint = 0.12f + 0.5f * p
    val l = if (dark) (if (k.black) listOf(0f, 0f, 0.05f, 0.075f, 0.11f, 0.15f) else listOf(0.105f, 0.075f, 0.135f, 0.16f, 0.20f, 0.245f)) else listOf(0.965f, 1f, 0.985f, 0.925f, 0.895f, 0.865f)
    val s = l.map { hsl(h, if (dark) tint * 0.8f else tint, it) }
    val ink = readable(h, tint, if (dark) 0.95f else 0.16f, 9.0, s[0], s[5])
    val primary = readable(h, 0.25f + 0.7f * p, if (dark) 0.68f else 0.40f, 4.6, s[0], s[3], s[5])
    val accent = readable(a, 0.3f + 0.65f * p, if (dark) 0.70f else 0.42f, 4.6, s[0], s[3], s[5])
    val hero = hsl(a, 0.2f + 0.7f * p, if (dark) 0.26f else 0.80f)
    val quiet = hsl(h, 0.15f + 0.5f * p, if (dark) 0.25f else 0.87f)
    val second = readable(h, tint * 0.6f, if (dark) 0.78f else 0.42f, 4.6, s[0])
    fun on(c: Int, hue: Float) = readable(hue, 0.5f * p, if (contrast(-1, c) > contrast(0xFF shl 24, c)) 0.98f else 0.10f, 5.0, c)
    return Tones(
        s[0], s[1], s[2], s[3], s[4], s[5], ink, readable(h, tint * 0.6f, if (dark) 0.74f else 0.38f, 4.6, s[0], s[3], s[5]), readable(h, tint * 0.5f, if (dark) 0.55f else 0.55f, 3.0, s[0], s[3]),
        hsl(h, tint * 0.7f, if (dark) 0.30f else 0.80f), primary, on(primary, h), hero, on(hero, h), second, on(second, h), quiet, on(quiet, h), accent, on(accent, a),
    )
}
