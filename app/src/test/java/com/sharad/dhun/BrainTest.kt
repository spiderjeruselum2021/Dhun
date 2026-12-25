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

    @Test fun spectrumFindsTheNote() {
        val sp = Spectrum(); val out = FloatArray(32)
        fun top(hz: Double): Int { sp.bars(FloatArray(4096) { (0.5 * Math.sin(2 * Math.PI * hz * it / 44100)).toFloat() }, 44100, 1f, out); return out.indices.maxBy { out[it] } }
        fun want(hz: Double) = (32 * Math.log(hz / 45) / Math.log(15000.0 / 45)).toInt()
        for (hz in listOf(200.0, 1000.0, 5000.0)) assertTrue("$hz: ${top(hz)} vs ${want(hz)}", Math.abs(top(hz) - want(hz)) <= 1)
        sp.bars(FloatArray(4096), 44100, 1f, out)
        assertTrue(out.all { it == 0f })
    }

    @Test fun ringHoldsOnlyCurrentSound() {
        val r = SoundRing(6); repeat(100) { r.add(it.toFloat()) }
        val o = FloatArray(4); r.read(o, r.written); assertEquals(listOf(96f, 97f, 98f, 99f), o.toList())
        r.read(o, r.written + 2); assertEquals(listOf(98f, 99f, 0f, 0f), o.toList())
        r.cut(); r.add(5f); r.read(o, r.written); assertEquals(listOf(0f, 0f, 0f, 5f), o.toList())
    }

    @Test fun barsFallAndCapsHang() {
        val l = Levels(1); l.target[0] = 1f; repeat(30) { l.step(0.016f, 1.6f) }
        assertTrue(l.bar[0] > 0.95f); l.target[0] = 0f; repeat(15) { l.step(0.016f, 1.6f) }
        assertTrue(l.cap[0] > l.bar[0] + 0.2f); repeat(200) { l.step(0.016f, 1.6f) }
        assertEquals(0f, l.bar[0]); assertEquals(0f, l.cap[0])
    }

    @Test fun visualSettingsSurviveSaving() {
        val v = Viz(true, VizStyle.Fire, VizColours.Mine, 12f, 99f, 40, 1.3f, 2f, false, 0.2f)
        assertEquals(v, Viz.load(v.save())); assertEquals(Viz(), Viz.load("junk")); assertEquals(Viz(), Viz.load(null))
    }

    private fun eqGain(e: Eq, hz: Double, amp: Double = 0.1): Double {
        val f = EqFilter(); f.setup(44100, 1, e); var a = 0.0; var b = 0.0
        for (i in 0 until 44100) { val x = amp * Math.sin(2 * Math.PI * hz * i / 44100); val y = f.run(x, 0); if (i > 22050) { a += x * x; b += y * y } }
        return 10 * Math.log10(b / a)
    }

    @Test fun equaliserChangesTheRightNotes() {
        val e = Eq(true, "c", 0f, List(10) { if (it == 5) 9f else 0f })
        assertEquals(9.0, eqGain(e, 1000.0), 0.3); assertEquals(0.0, eqGain(e, 62.0), 0.3); assertEquals(0.0, eqGain(e, 15000.0), 0.5)
        assertEquals(0.0, eqGain(Eq(true), 440.0), 0.01); assertEquals(-6.0, eqGain(Eq(true, "p", -6f), 440.0), 0.05)
        val f = EqFilter(); f.setup(44100, 2, Eq(true, "m", 12f, List(10) { 12f }))
        repeat(44100) { val y = f.run(Math.sin(it * 0.05), it % 2); assertTrue(!y.isNaN() && Math.abs(y) <= 1.0) }
    }

    @Test fun equaliserSettingsSurviveSaving() {
        val e = Eq.presets[2]; assertEquals(e, Eq.load(e.save())); assertEquals(Eq(), Eq.load("x|y")); assertTrue(Eq.presets.all { it.gains.size == 10 })
    }

    private fun f(name: String, title: String, artist: String, sec: Int, size: Long = 4_000_000) = Song("/m/$name", title, artist, "", durationMs = sec * 1000L, size = size)

    @Test fun findsRealDuplicatesOnly() {
        val a = f("a.mp3", "Tum Hi Ho", "Arijit Singh", 262, 4_000_000)
        val b = f("b.flac", "Tum Hi Ho (From \"Aashiqui 2\")", "Arijit Singh, Mithoon", 263, 30_000_000)
        val c = f("01 - Arijit Singh - Tum Hi Ho (320 kbps).mp3", "01 - Arijit Singh - Tum Hi Ho (320 kbps)", UNKNOWN, 262, 10_000_000)
        val remix = f("r.mp3", "Tum Hi Ho (Remix)", "Arijit Singh", 262)
        val otherArtist = f("o.mp3", "Tum Hi Ho", "Palak Muchhal", 262)
        val longer = f("l.mp3", "Tum Hi Ho", "Arijit Singh", 300)
        val t1 = f("t1.mp3", "Track 01", UNKNOWN, 262); val t2 = f("t2.mp3", "Track 01", UNKNOWN, 262)
        val g = findDuplicates(listOf(a, b, c, remix, otherArtist, longer, t1, t2), emptyList())
        assertEquals(1, g.size)
        assertEquals(listOf(b, c, a), g[0].songs)
        assertFalse(g[0].exact)
    }

    @Test fun exactCopiesComeFirst() {
        val a = f("x.mp3", "River", "P", 200); val b = f("copy/x.mp3", "River", "P", 200); val c = f("y.mp3", "River", "P", 201, 9_000_000)
        val g = findDuplicates(listOf(a, b, c), listOf(listOf(a, b)))
        assertEquals(2, g.size); assertTrue(g[0].exact); assertEquals(a, g[0].best); assertEquals(listOf(c, a), g[1].songs)
        val m1 = f("m1.mp3", "মায়াবিনী", "Z", 200); val m2 = f("m2.mp3", "মায়াবিনী", "Z", 200); val m3 = f("m3.mp3", "মায়া", "Z", 200)
        assertEquals(setOf(m1, m2), findDuplicates(listOf(m1, m2, m3), emptyList()).single().songs.toSet())
    }

    @Test fun rollingAlwaysChangesStyleAndKeepsDelay() {
        val r = kotlin.random.Random(1); var v = Viz(on = true, delay = 0.3f, auto = VizAuto.Song); val seen = HashSet<VizStyle>()
        repeat(300) { val x = rollViz(v, r); assertTrue(x.style != v.style); assertEquals(0.3f, x.delay); assertTrue(x.on && x.auto == VizAuto.Song && x.bars in 8..64); assertEquals(x, Viz.load(x.save())); seen += x.style; v = x }
        assertEquals(VizStyle.entries.size, seen.size)
        // settings saved by the previous version still load
        assertEquals(Viz(true, VizStyle.Ring), Viz.load("true|Ring|Classic|200.0|330.0|28|1.0|1.6|true|0.0"))
    }

    @Test fun soundtracksAreToldApart() {
        fun c(genre: String, title: String, album: String) = styleFrom(genre, title, album)
        assertEquals("Movie soundtracks", c("Soundtrack", "Cornfield Chase", "Interstellar (Original Motion Picture Soundtrack)"))
        assertEquals("Movie soundtracks", c("", "Time", "Inception OST"))
        assertEquals("Movie soundtracks", c("Rock", "Hooked on a Feeling", "Awesome Mix (Original Motion Picture Soundtrack)"))
        assertEquals("Game soundtracks", c("Soundtrack", "Dragonborn", "Skyrim (Original Game Soundtrack)"))
        assertEquals("Game soundtracks", c("Electronic", "Megalovania", "UNDERTALE Soundtrack"))
        assertEquals("Game soundtracks", c("Video Game", "x", "y"))
        assertEquals("TV and series", c("", "Main Title", "Dark: Season 1 (Original Soundtrack)"))
        assertEquals("Anime", c("Anime", "Blue Bird", "Naruto OST"))
        assertEquals("Musicals", c("", "x", "Hamilton (Original Broadway Cast Recording)"))
        assertEquals("Bollywood", c("Bollywood", "Tum Hi Ho", "Aashiqui 2 (Original Motion Picture Soundtrack)"))
        assertEquals("Pop", c("Pop", "Halo", "I Am... Sasha Fierce"))
        assertEquals("Metal", c("Metal", "Doom", "Persona"))
        assertEquals(null, c("", "Lost in the Game", ""))
        assertEquals("Assamese", categoryOf(song(1, title = "মোৰ গান"), emptyMap()))
    }

    private fun tune(bpm: Int, noise: Float, tone: Float): FloatArray {
        val r = kotlin.random.Random(3); val rate = 22050; val beat = rate * 60 / bpm
        return FloatArray(rate * 20) { i -> val t = i % beat; (noise * (r.nextFloat() - 0.5f) * Math.exp(-t / 900.0) + tone * Math.sin(i * 0.06)).toFloat() }
    }

    @Test fun moodFollowsTheSound() {
        val fast = analyse(tune(128, 1.4f, 0.1f), 22050)!!
        val slow = analyse(tune(75, 0.05f, 0.12f), 22050)!!
        assertTrue("${fast.bpm}", Math.abs(fast.bpm - 128) <= 3)
        assertTrue("$fast $slow", fast.energy > slow.energy + 0.15f)
        assertEquals(null, analyse(FloatArray(22050 * 10), 22050)); assertEquals(null, analyse(FloatArray(100), 22050))
        val m = moodsOf((1..100).associate { "$it" to Sound(it / 100f, 100) })
        assertEquals("Calm", m["1"]); assertEquals("Easy-going", m["40"]); assertEquals("Upbeat", m["70"]); assertEquals("High energy", m["100"])
        assertEquals(4, m.values.toSet().size)
    }

    @Test fun moodAndCategoryMixes() {
        val s = (1..20).map { song(it, "A$it", if (it <= 10) "Game soundtracks" else "Pop") }
        val m = Taste(s, emptyList(), now, tz, s.associate { it.path to if (it.path.length % 2 == 0) "Calm" else "High energy" }).mixes().map { it.key }
        assertTrue(m.toString(), "cat:game soundtracks" in m && "cat:pop" in m && m.any { it.startsWith("mood:") })
        assertEquals("start", m.first())
    }

    /** Pink-ish noise with a beat, cut off sharply at [cut] like a compressed file. */
    private fun music(cut: Double, amp: Double, sec: Int = 6): FloatArray {
        val r = kotlin.random.Random(5); val tilt = Biquad.low(3000.0, 44100, 0.5)
        val raw = DoubleArray(44100 * sec) { i -> val n = r.nextDouble() - 0.5; (tilt.run(n, 0) * 0.8 + n * 0.2) * (0.5 + 0.5 * Math.abs(Math.sin(i / 9000.0))) * amp }
        if (cut > 20000) return FloatArray(raw.size) { raw[it].toFloat() }
        val h = 150; val w = cut / 22050
        val k = DoubleArray(2 * h + 1) { val t = it - h; (if (t == 0) w else Math.sin(Math.PI * w * t) / (Math.PI * t)) * (0.42 + 0.5 * Math.cos(Math.PI * t / h) + 0.08 * Math.cos(2 * Math.PI * t / h)) }
        return FloatArray(raw.size) { i -> var y = 0.0; for (j in k.indices) { val p = i + j - h; if (p in raw.indices) y += raw[p] * k[j] }; y.toFloat() }
    }

    private fun bandDb(x: FloatArray, lo: Int, hi: Int): Double {
        val sp = Spectrum(2048); val m = FloatArray(1024); var s = 0.0; var i = 8192
        while (i + 2048 < x.size) { sp.magnitudes(x, i, m); for (k in lo * 2048 / 44100 until hi * 2048 / 44100) s += m[k].toDouble() * m[k]; i += 2048 }
        return 10 * Math.log10(s + 1e-12)
    }

    private fun enhance(x: FloatArray, e: Enh, q: Quality?): FloatArray {
        val h = Enhancer(); h.setup(44100, e, q, true); val v = DoubleArray(2)
        return FloatArray(x.size) { v[0] = x[it].toDouble(); v[1] = v[0]; h.run(v, 2); assertEquals(v[0], v[1], 1e-9); v[0].toFloat() }
    }

    @Test fun findsWhereTheSoundWasCut() {
        for (c in listOf(11000, 16000)) { val q = measure(music(c.toDouble(), 0.5), 44100)!!; assertTrue("$c -> ${q.cutoff}", Math.abs(q.cutoff - c) < 900) }
        assertEquals(0, measure(music(21000.0, 0.5), 44100)!!.cutoff)
        assertEquals(6.0f, measure(music(16000.0, 0.4), 44100)!!.loud - measure(music(16000.0, 0.2), 44100)!!.loud, 0.2f)
        assertEquals("Low quality", Quality(0f, 11000).label); assertEquals("Full sound", Quality(0f, 0).label)
    }

    @Test fun enhanceRebuildsOnlyWhatIsMissing() {
        val x = music(11000.0, 0.3); val q = measure(x, 44100)!!
        val y = enhance(x, Enh(true, 1f, 0f, 0f, false), q)
        assertTrue("gap ${bandDb(x, 12500, 18000)} -> ${bandDb(y, 12500, 18000)}", bandDb(y, 12500, 18000) > bandDb(x, 12500, 18000) + 20)
        assertTrue("stays below the octave it came from", bandDb(y, 12500, 18000) < bandDb(y, 5500, 10500) - 5)
        assertEquals(bandDb(x, 200, 3000), bandDb(y, 200, 3000), 0.7)
        val full = music(21000.0, 0.3); val z = enhance(full, Enh(true, 1f, 0f, 0f, false), measure(full, 44100))
        assertTrue(bandDb(z, 12500, 18000) - bandDb(full, 12500, 18000) in 1.0..3.0)
        val flat = enhance(x, Enh(true, 0f, 0f, 0f, false), q)
        assertEquals(bandDb(x, 100, 10000), bandDb(flat, 100, 10000), 0.1)
    }

    @Test fun enhanceEvensVolumeAndNeverClips() {
        val a = music(16000.0, 0.9); val b = music(16000.0, 1.8); val e = Enh(true, 0.6f, 0.35f, 0.3f, true)
        val la = measure(enhance(a, e, measure(a, 44100)), 44100)!!.loud; val lb = measure(enhance(b, e, measure(b, 44100)), 44100)!!.loud
        assertTrue("$la $lb", Math.abs(la - lb) < 1.5)
        val loud = music(16000.0, 3.0).map { it.coerceIn(-1f, 1f) }.toFloatArray()
        val y = enhance(loud, Enh(true, 1f, 1f, 1f, true), Quality(-30f, 16000))
        assertTrue(y.all { !it.isNaN() && Math.abs(it) <= 1f })
        assertTrue(enhance(FloatArray(44100), Enh(true, 1f, 1f, 1f, true), Quality(-14f, 11000)).all { Math.abs(it) < 1e-6 })
        val s = Enh(true, 0.2f, 0.9f, 0f, false); assertEquals(s, Enh.load(s.save())); assertEquals(Enh(), Enh.load("nope"))
    }

    @Test fun everyLookIsReadable() {
        val r = kotlin.random.Random(4); var k = Look()
        val looks = Look.ready.map { it.second }.filter { !it.original } + (1..1500).map { k = rollLook(k, r); k } + (0..35).flatMap { h -> listOf(0f, 1f).map { Look(false, h * 10f, h * 10f + 180, it) } }
        for (l in looks) for (dark in listOf(true, false)) {
            val t = tonesOf(l, dark)
            fun ok(least: Double, vararg p: Pair<Int, Int>) = p.forEachIndexed { i, (a, b) -> assertTrue("$l dark=$dark pair=$i ${contrast(a, b)}", contrast(a, b) >= least) }
            ok(4.5, t.ink to t.back, t.ink to t.highest, t.soft to t.back, t.soft to t.mid, t.soft to t.highest, t.primary to t.back, t.primary to t.mid, t.accent to t.back, t.accent to t.highest,
                t.onPrimary to t.primary, t.onHero to t.hero, t.onQuiet to t.quiet, t.onAccent to t.accent, t.onSecondary to t.secondary)
        }
        assertEquals(21.0, contrast(-1, 0xFF shl 24), 0.01); assertEquals(0xFFFF0000.toInt(), hsl(0f, 1f, 0.5f))
        for (l in looks.take(50) + Look()) assertEquals(l, Look.load(l.save()))
        assertEquals(1.1f, rollLook(Look(size = 1.1f), r).size); assertEquals(Look(), Look.load("junk"))
    }

    @Test fun shapesAlwaysHoldTheButtons() {
        for (k in FloatShape.entries) for (seed in 1..400) { val o = outline(k, seed); assertEquals(OUTLINE, o.size); assertTrue("$k $seed", o.all { it in 1.04f..1.5f }) }
        val r = kotlin.random.Random(2); var k = FloatShape.Classic; val seen = HashSet<FloatShape>()
        repeat(400) { val (n, _) = rollShape(k, r); assertTrue(n != k && n != FloatShape.Classic); seen += n; k = n }
        assertEquals(FloatShape.entries.size - 1, seen.size)
        assertFalse(outline(FloatShape.Blob, 1).contentEquals(outline(FloatShape.Blob, 2)))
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

    private fun named(t: String, a: String = "Someone", len: Long = 200_000) = Song("/m/$t-$a.mp3", t, a, "", durationMs = len)

    @Test fun quizQuestionsAreFair() {
        val all = (1..40).map { named("Tune ${"abcdefghijklmnopqrstuvwxyz"[it % 26]}${it * 7}x", "Singer ${it % 6}") } +
            named("Yellow") + named("Yellow (Live)") + named("Track 01") + named("AUD-20230101-WA0004") + named("Tiny", len = 9_000) + named("01")
        assertTrue(quizSongs(all).none { it.title in listOf("Track 01", "AUD-20230101-WA0004", "Tiny", "01") })
        repeat(60) { seed ->
            val qs = questions(all, all, kotlin.random.Random(seed), { it.artist })
            assertEquals(QUIZ_LENGTH, qs.size); assertEquals(QUIZ_LENGTH, qs.map { it.song }.toSet().size)
            for (q in qs) {
                assertEquals(QUIZ_CHOICES, q.options.toSet().size); assertTrue(q.song in q.options)
                for (a in q.options) for (b in q.options) assertTrue(a == b || !tooAlike(a, b))
            }
        }
        assertTrue(questions(all.take(2), all.take(2), kotlin.random.Random(1)).isEmpty())
        assertEquals(3, questions(all.take(4), all.take(4), kotlin.random.Random(1)).first().options.size.coerceAtMost(3))
    }

    @Test fun quizScoring() {
        assertEquals("Arijit Singh - Tum Hi Ho", quizTitle(named("01 - Arijit Singh - Tum Hi Ho (320 kbps)")))
        assertTrue(tooAlike(named("Fix You [320kbps]"), named("Fix You")))
        assertEquals(100, quizPoints(1f)); assertEquals(50, quizPoints(0f))
        assertEquals(0, dropped(0.9f, 5)); assertEquals(3, dropped(0.05f, 5)); assertEquals(1, dropped(0.05f, 3))
    }

    @Test fun quizClipAvoidsSinging() {
        val rate = 16000; val r = kotlin.random.Random(3)
        // Two seconds of silence, a band playing throughout, and a voice in the middle of the stereo picture at the given times.
        fun make(sings: (Float) -> Boolean): Pair<FloatArray, FloatArray> {
            val n = rate * 50; val m = FloatArray(n); val s = FloatArray(n)
            for (i in 2 * rate until n) {
                val t = i / rate.toFloat()
                m[i] = 0.2f * kotlin.math.sin(2 * Math.PI * 80 * t).toFloat() + 0.05f * (r.nextFloat() - 0.5f)
                s[i] = 0.1f * kotlin.math.sin(2 * Math.PI * 900 * t).toFloat(); m[i] += s[i]
                if (sings(t)) m[i] += 0.25f * kotlin.math.sin(2 * Math.PI * 500 * t).toFloat()
            }
            return m to s
        }
        val (a, sa) = make { it > 20 }
        assertTrue("intro ${clipStart(a, sa, rate)}", clipStart(a, sa, rate) in 1.5f..8f)
        val (b, sb) = make { it < 25 || it > 40 }
        assertTrue("break ${clipStart(b, sb, rate)}", clipStart(b, sb, rate) in 24.5f..28.5f)
        assertTrue("mono ${clipStart(b, null, rate)}", clipStart(b, null, rate) in 24.5f..28.5f)
        assertEquals(0f, clipStart(FloatArray(rate * 50), null, rate)); assertEquals(0f, clipStart(FloatArray(100), null, rate))
    }

    @Test fun readsLyrics() {
        val w = parseLyrics("\uFEFF[ti:Test]\r\n[offset:+500]\r\n[00:10.50]One <00:11.00>two\r\n[00:05][01:05.250]Again\r\n[00:20.1]\r\n")
        assertTrue(w.times)
        assertEquals(listOf(4500L to "Again", 10000L to "One two", 19600L to "", 64750L to "Again"), w.lines.map { it.ms to it.text })
        assertEquals(-1, lineAt(w.lines, 0)); assertEquals(0, lineAt(w.lines, 4500)); assertEquals(1, lineAt(w.lines, 19599)); assertEquals(3, lineAt(w.lines, 999999))
        val p = parseLyrics("\n[ar:X]\nFirst\n\n[Chorus]\nSecond\n\n")
        assertFalse(p.times)
        assertEquals(listOf("First", "", "[Chorus]", "Second"), p.lines.map { it.text })
        assertTrue(parseLyrics("").lines.isEmpty())
    }

    @Test fun choosesLyricsOfTheRightLength() {
        val s = named("Slow Train").copy(artist = "Test Artist", durationMs = 200_000)
        fun f(ms: Long, synced: String) = Match("Slow Train", "Test Artist", "", "", "", "", ms, "", "").let { LyricFind(it.copy(score = scoreMatch(s, it)), synced, "words", false) }
        val live = f(206_000, "[00:01.00]a\n[00:02.00]b"); val right = f(201_000, "[00:01.00]a\n[00:02.00]b"); val plain = f(200_000, "")
        assertEquals(right, LyricPick.order(s, listOf(live, plain, right)).first())
        assertTrue(parseLyrics(LyricPick.use(s, right, false).text).times)
        assertFalse(parseLyrics(LyricPick.use(s, live, false).text).times)
        assertTrue(parseLyrics(LyricPick.use(s, live, true).text).times)
    }

    @Test fun crossfadeMaths() {
        assertEquals(5000L, fadeLength(5, 200_000, 200_000)); assertEquals(4000L, fadeLength(12, 200_000, 12_000))
        assertEquals(0L, fadeLength(0, 200_000, 200_000)); assertEquals(0L, fadeLength(5, 2000, 200_000)); assertEquals(5000L, fadeLength(5, 200_000, 0))
        for (i in 0..10) { val (a, b) = fadeLevels(i / 10f); assertEquals(1f, a * a + b * b, 0.001f) }
        assertEquals(1f, fadeLevels(0f).first); assertEquals(1f, fadeLevels(2f).second)
    }
}
