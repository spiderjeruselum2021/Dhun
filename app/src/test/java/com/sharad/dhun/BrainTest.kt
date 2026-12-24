package com.sharad.dhun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class BrainTest {
    private val tz = TimeZone.getTimeZone("Asia/Kolkata")
    private val day = 86_400_000L
    private val now = 1_798_117_800_000L // 24 Dec 2026, 18:40 IST

    private fun song(i: Int, artist: String = "A$i", genre: String = "", title: String = "Song $i") =
        Song("/m/$i.mp3", title, artist, "Album", genre = genre, durationMs = 200_000)

    private fun play(s: Song, ts: Long, ms: Long = 200_000, skip: Boolean = false) =
        Play(s.path, s.title, s.artist, s.genre, ts, ms, s.durationMs, skip)

    @Test fun cleansMessyNames() {
        assertEquals("Kesariya", cleanName("01 - Kesariya (320 kbps) - PagalWorld.com.mp3"))
        assertEquals("Arijit Singh - Tum Hi Ho", cleanName("Arijit_Singh_-_Tum_Hi_Ho_[Official Video].mp3"))
        assertEquals("7 Rings", cleanName("7 Rings.mp3"))
        assertEquals("99 Luftballons", cleanName("99 Luftballons.mp3"))
        assertEquals("Mayabini", cleanName("03. Mayabini www.assamsongs.in.mp3"))
        assertEquals("1979", cleanName("1979.mp3"))
    }

    @Test fun keepsAssameseText() {
        assertEquals(setOf("মায়াবিনী").map { norm(it) }.toSet(), tokens("মায়াবিনী"))
        assertTrue(tokens("মায়াবিনী ৰাতিৰ").size == 2)
    }

    @Test fun splitsArtists() {
        assertEquals(listOf("Arijit Singh", "Pritam"), splitArtists("Arijit Singh, Pritam"))
        assertEquals(listOf("AC/DC"), splitArtists("AC/DC"))
        assertEquals(listOf("A", "B"), splitArtists("A feat. B"))
        assertTrue(splitArtists(UNKNOWN).isEmpty())
    }

    private fun match(t: String, a: String, d: Long) = Match(t, a, "Alb", "Pop", "2013", "1", d, "", "x")

    @Test fun scoresMatches() {
        val s = Song("/m/Arijit Singh - Tum Hi Ho.mp3", "Arijit Singh - Tum Hi Ho", UNKNOWN, "m", durationMs = 262_000)
        val right = scoreMatch(s, match("Tum Hi Ho", "Arijit Singh", 262_100))
        assertTrue("$right", right >= 0.95)
        val coverVersion = scoreMatch(s, match("Tum Hi Ho", "Someone Else", 190_000))
        assertTrue("$coverVersion", coverVersion < 0.8)
        val sameLengthWrongSong = scoreMatch(s, match("Chahun Main Ya Naa", "Arijit Singh", 262_000))
        assertTrue("$sameLengthWrongSong", sameLengthWrongSong < 0.4)
    }

    @Test fun mergeKeepsGoodDetails() {
        val good = Song("/m/x.mp3", "My Title", "My Artist", "Real Album", genre = "Folk", year = 1999)
        val e = mergeMatch(good, match("Other", "Other", 1))
        assertEquals(TagEdit(), e)
        val bad = Song("/m/x.mp3", "x", UNKNOWN, "m")
        assertEquals("Other", mergeMatch(bad, match("Other", "Z", 1)).title)
    }

    @Test fun mixesReflectTaste() {
        val liked = (1..12).map { song(it, "Liked", "Folk") }
        val skipped = (20..32).map { song(it, "Skipped", "Metal") }
        val neutral = (40..80).map { song(it) }
        val all = liked + skipped + neutral
        val plays = ArrayList<Play>()
        for (d in 1..6) {
            liked.take(6).forEachIndexed { i, s -> plays += play(s, now - d * day + i * 200_000L) }
            skipped.take(6).forEachIndexed { i, s -> plays += play(s, now - d * day + i * 9_000L, 8_000, true) }
        }
        val t = Taste(all, plays, now, tz)
        assertEquals("Liked", t.topArtists(1).single())
        assertTrue(t.affinity(liked[8]) > t.affinity(neutral[0]))
        assertTrue(t.affinity(neutral[0]) > t.affinity(skipped[8]))
        val m = t.mixes().associateBy { it.key }
        assertTrue(m.keys.toString(), "now" in m && "repeat" in m && "unheard" in m)
        assertEquals("Your evening mix", m.getValue("now").title)
        assertTrue(m.getValue("unheard").songs.all { it.artist == "Liked" })
        assertFalse(m.getValue("repeat").songs.any { it.artist == "Skipped" })
        assertTrue(t.similar(liked[0]).none { it.path == liked[0].path })
        // same day gives the same mix, so it does not reshuffle on every visit
        assertEquals(m.getValue("now").songs, Taste(all, plays, now, tz).mixes().first { it.key == "now" }.songs)
    }

    @Test fun groupsGenres() {
        mapOf("Bollywood" to "Bollywood", "Hip-Hop/Rap" to "Hip-hop", "Devotional & Spiritual" to "Devotional", "Regional Indian" to "Regional Indian",
            "Indian Pop" to "Indian pop", "R&B/Soul" to "R&B and soul", "Alternative" to "Rock and alternative", "Heavy Metal" to "Metal", "K-Pop" to "K-pop",
            "Indian Classical" to "Indian classical", "Classical" to "Western classical", "Trap" to "Hip-hop", "Assamese Folk" to "Assamese", "Lo-Fi" to "Calm and instrumental",
            "Gamelan" to "Gamelan").forEach { (g, want) -> assertEquals(g, want, styleOf(g)) }
        listOf("", "Other", "Unknown", "www.PagalWorld.com", "255").forEach { assertEquals(it, null, styleOf(it)) }
    }

    @Test fun categoryPriorityAndGuesses() {
        val a = song(1, "Z", "Bollywood"); val b = song(2, "Z", "Bollywood"); val c = song(3, "Z"); val d = song(4, "Q"); val e = song(5, "Q", title = "মোৰ গান")
        assertEquals("Mine", categoryOf(a, mapOf(a.path to "Mine")))
        assertEquals("Assamese", categoryOf(e, emptyMap()))
        val known = listOf(a, b, c, d, e).mapNotNull { s -> categoryOf(s, emptyMap())?.let { s.path to it } }.toMap()
        assertEquals(mapOf(c.path to "Bollywood"), guessCategories(listOf(a, b, c, d, e), known))
        assertEquals("1990s", decadeOf(a.copy(year = 1997)))
    }

    @Test fun forgottenFavourites() {
        val s = (1..5).map { song(it) }
        val plays = s.flatMap { x -> (0..3).map { play(x, now - (60 + it) * day) } }
        val m = Taste(s, plays, now, tz).mixes().first { it.key == "forgotten" }
        assertEquals(5, m.songs.size)
        assertTrue(Taste(s, plays + s.map { play(it, now - day) }, now, tz).mixes().none { it.key == "forgotten" })
    }

    @Test fun worksWithNoHistoryOrSongs() {
        assertTrue(Taste(emptyList(), emptyList(), now, tz).mixes().isEmpty())
        assertEquals("start", Taste(listOf(song(1)), emptyList(), now, tz).mixes().first().key)
    }

    @Test fun reportAddsUp() {
        val a = song(1, "X, Y", "Folk"); val b = song(2, "X")
        val plays = listOf(play(a, now - 2 * day), play(a, now - day), play(b, now, 5_000, true), play(b, now - 90 * day))
        val r = report(plays, listOf(a, b).associateBy { it.path }, now - 30 * day, now + 1, tz)
        assertEquals(2, r.plays); assertEquals(1, r.skips); assertEquals(1, r.differentSongs)
        assertEquals(1, r.firstTimes); assertEquals(2, r.bestDayStreak)
        assertEquals(6, r.minutes)
        assertEquals(6, r.minutesByHour[18])
        assertEquals(setOf("X", "Y"), r.artists.map { it.name }.toSet())
    }
}
