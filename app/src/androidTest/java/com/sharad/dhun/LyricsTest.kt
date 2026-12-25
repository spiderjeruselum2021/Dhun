package com.sharad.dhun

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun insideAFile() = runBlocking {
        val s = Library.scan(ctx).first { it.title == "Words Inside" }
        Lyrics.forget(ctx, s.path)
        val l = Lyrics.here(ctx, s)!!
        assertEquals("from the song file", l.source)
        assertEquals(14, parseLyrics(l.text).lines.size)
        Lyrics.keep(ctx, s.path, l.copy(shift = 500)); assertEquals(500L, Lyrics.here(ctx, s)!!.shift)
        Lyrics.forget(ctx, s.path); assertEquals(0L, Lyrics.here(ctx, s)!!.shift)
        assertNull(Lyrics.here(ctx, Library.scan(ctx).first { it.title == "River Morning" }))
    }
    /** Prints only what was found, never the words. */
    @Test fun online() = runBlocking {
        for ((t, a, d) in listOf(Triple("Yellow", "Coldplay", 266), Triple("Tum Hi Ho", "Arijit Singh", 262), Triple("Channa Mereya", "Arijit Singh", 289), Triple("Mayabini", "Zubeen Garg", 300), Triple("Ya Ali", "Zubeen Garg", 285),
            Triple("01 - Arijit Singh - Tum Hi Ho (320 kbps)", UNKNOWN, 262), Triple("Zzqx Vvk Nonsense", "Qqrrt", 200))) {
            val s = Song("/m/$t.mp3", t, a, "", durationMs = d * 1000L)
            val l = Lyrics.search(s)
            println("LYRIC $t / $a: ${l.size} found; " + l.take(3).joinToString { "%s-%s %.2f strong=%b timed=%b diff=%ds".format(it.match.title, it.match.artist, it.match.score, it.strong, it.synced.isNotBlank(), (it.match.durationMs - s.durationMs) / 1000) })
            if (t == "Yellow") assertTrue(l.first().strong && parseLyrics(LyricPick.use(s, l.first(), false).text).lines.size > 10)
            if (a == "Qqrrt") assertTrue(l.none { it.strong })
        }
    }
}
