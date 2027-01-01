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
        assertEquals(listOf(b, c, a), g[0].songs)
        assertEquals(Same.Details, g[0].why)
        // The longer one is offered for checking. The remix and the other singer's version are not.
        assertEquals(2, g.size); assertEquals(Same.Name, g[1].why); assertEquals(setOf(b, longer), g[1].songs.toSet()); assertEquals("Lengths differ by 0:37", g[1].note)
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
        repeat(2500) { val x = rollViz(v, r); assertTrue(x.style != v.style); assertEquals(0.3f, x.delay); assertTrue(x.on && x.auto == VizAuto.Song && x.bars in 8..64); assertEquals(x, Viz.load(x.save())); seen += x.style; v = x }
        assertEquals(VizStyle.entries.toSet() - VizStyle.Video, seen)
        // settings saved by the previous version still load
        assertEquals(Viz(true, VizStyle.Ring), Viz.load("true|Ring|Classic|200.0|330.0|28|1.0|1.6|true|0.0"))
    }

    @Test fun favouriteVisualsComeBackWhole() {
        val now = Viz(on = true, style = VizStyle.Bars, delay = 0.2f, auto = VizAuto.Song); val a = Viz(style = VizStyle.Tesla, colours = VizColours.Cyber, gain = 1.4f, fall = 2f); val b = Viz(style = VizStyle.Koch, colours = VizColours.Ocean); val c = a.copy(colours = VizColours.Polar)
        assertTrue(a.sameLook(a.copy(gain = 0.7f))); assertTrue(!a.sameLook(c)); assertTrue(!Viz(colours = VizColours.Mine, hueLow = 1f).sameLook(Viz(colours = VizColours.Mine, hueLow = 2f)))
        val worn = now.wearing(Viz.load(a.save())); assertEquals(a.copy(on = true, delay = 0.2f, auto = VizAuto.Song), worn)
        val all = listOf(a, b, c); assertTrue(stepFavourite(now, all, 1).sameLook(a)); assertTrue(stepFavourite(worn, all, 1).sameLook(b)); assertTrue(stepFavourite(worn, all, -1).sameLook(c)); assertEquals(now, stepFavourite(now, emptyList(), 1))
        val r = kotlin.random.Random(1); repeat(50) { assertTrue(!rollFavourite(worn, all, r).sameLook(worn)) }; assertEquals(worn, rollFavourite(worn, listOf(a), r))
    }

    /** Every pattern draws something at every shape of screen, loud or silent, and never a broken number. */
    @Test fun everyPatternSaysWhatItIs() {
        VizStyle.entries.forEach { assertEquals(it.name, it != VizStyle.Video, it in IDEAS) }
        // Settings saved by an earlier version, before the last field was added
        val old = Viz.load("true|Newton|Cyber|200.0|330.0|28|1.0|1.6|true|0.1")
        assertEquals(VizStyle.Newton, old.style); assertEquals(0.1f, old.delay); assertEquals(VizAuto.Off, old.auto)
        val l = Levels(28).also { x -> for (i in 0 until 28) x.bar[i] = i / 28f }
        assertEquals(13.5f / 28, l.loud, 1e-4f); assertEquals(1.5f / 28, l.bass, 1e-4f)
    }

    @Test fun patternsStaySound() {
        class Check(override val w: Float, override val h: Float, val chip: Boolean = false) : Easel {
            override fun effect(x: Effect): Boolean { for (v in x.numbers.values) for (f in v) assertTrue(x.name, f.isFinite()); assertTrue(x.name, x.name in EFFECTS); if (chip) drawn++; return chip }
            override var add = false; var drawn = 0
            private fun ok(xy: FloatArray, n: Int) { drawn++; assertTrue(n in 2..xy.size); for (i in 0 until n) if (!(xy[i].isFinite() && kotlin.math.abs(xy[i]) < 40_000)) throw AssertionError("${w}x$h at $i of $n: ${xy[i]}") }
            override fun dots(xy: FloatArray, n: Int, wide: Float, colour: Int) = ok(xy, n)
            override fun mesh(xy: FloatArray, n: Int, colours: IntArray) { ok(xy, n); assertEquals(0, n % 6) }
            override fun picture(px: IntArray, w: Int, h: Int) { drawn++; assertEquals(w * h, px.size) }
        }
        assertEquals(VizStyle.entries.toSet() - VizStyle.Video, IDEAS.keys)
        for (s in VizStyle.entries.filter { it.chip }) assertTrue(s.name, s.name.lowercase() in EFFECTS)
        for (s in VizStyle.entries.filter { it.maths && !it.chip || it in METERS }) for ((w, h) in listOf(1080f to 2400f, 2960f to 1848f, 300f to 300f, 640f to 90f, 60f to 400f)) {
            val p = Patterns(kotlin.random.Random(2)); val p2 = Physics(kotlin.random.Random(2)); val p3 = Scenes(kotlin.random.Random(2)); val p4 = ClassicStage(); val m = Mood(); val c = Check(w, h, s >= VizStyle.Dna && w > h); m.dt = 0.03f
            for (i in 0 until 60) { val l = if (i % 3 == 0) 0f else 1f; m.bars.fill(l); m.loud = l; m.bass = l; m.kick = l; m.beats = i / 2; m.soon = if (i % 9 == 4) 0.25f else -1f; m.snap = l; m.hat = l; m.home = i / 7 % 12; for (k in 0 until 12) m.notes[k] = if ((i + k) % 3 == 0) l else 0f; m.t += if (i % 20 == 0) 60f else 0.05f; val was = c.drawn; val inks = if (i % 2 == 0) intArrayOf(-1, -256, -65536) else intArrayOf(-1, -256, -65536, (i / 60f).toRawBits()); if (s in METERS) { if (i == 9) m.bars = FloatArray(64) { it / 64f }; if (i == 20) m.bars = FloatArray(8); m.tops = if (i % 4 == 0) null else FloatArray(m.bars.size) { 0.5f }; for (k in 0..128) m.wave[k] = l * kotlin.math.sin(k * 0.3f); p4.draw(s, c, m, inks) } else if (s.ordinal < VizStyle.Poincare.ordinal) p.draw(s, c, m, inks) else if (s >= VizStyle.Dna) p3.draw(s, c, m, inks) else p2.draw(s, c, m, inks); assertTrue("$s $w x $h", c.drawn > was) }
        }
    }

    @Test fun theGeneIsReallyInsulin() {
        val order = "TCAG"; val table = "FFLLSSSSYY**CC*WLLLLPPPPHHQQRRRRIIIMTTTTNNKKSSRRVVVVAAAADDEEGGGG"
        val protein = INSULIN.chunked(3).joinToString("") { c -> table[order.indexOf(c[0]) * 16 + order.indexOf(c[1]) * 4 + order.indexOf(c[2])].toString() }
        assertEquals("MALWMRLLPLLALLALWGPDPAAAFVNQHLCGSHLVEALYLVCGERGFFYTPKTRREAEDLQVGQVELGGGPGAGSLQPLALEGSLQKRGIVEQCCTSICSLYQLENYCN*", protein)
    }

    @Test fun theZetaCurveHasItsZeros() {
        for (t in listOf(14.134725, 21.022040, 25.010858, 30.424876, 32.935062, 37.586178, 40.918719, 43.327073)) assertTrue("$t: ${zetaOnLine(t)}", zetaOnLine(t) < 1e-3)
        assertEquals(1.4603545, zetaOnLine(0.0), 1e-5)
    }

    /** Whatever is planned for a beat has to happen on it. */
    @Test fun plansMeetTheBeat() {
        for (gap in listOf(0.43f, 0.5f, 0.66f)) { val p = Tempo(3f); val dt = 1 / 60f; var t = 0f; var next = 1; val off = ArrayList<Float>(); var early = 0
            while (t < 20f) { t += dt; var soon = -1f; if (t + 0.25f >= next * gap) { soon = next * gap - t; next++ }; p.step(dt, soon) { c -> if (t > 4) { off += kotlin.math.abs(t / gap - Math.round(t / gap)) * gap; if (c.age > 1.5f) early++ } } }
            assertTrue("$gap: ${off.size}", off.size >= (16 / gap).toInt() - 1); assertTrue("$gap: ${off.max()}", off.max() < 0.03f); assertTrue("$gap planned ahead: $early of ${off.size}", early > off.size * 0.9f) }
    }

    /** The beats foretold have to be the beats that are then heard. */
    @Test fun beatsAreForetoldInTime() {
        for (bpm in listOf(90, 120, 140)) {
            val rate = 48000; val beat = rate * 60 / bpm; val r = kotlin.random.Random(4)
            val sound = FloatArray(rate * 14) { i -> val t = (i % beat) / rate.toFloat(); (0.75 * Math.exp(-t * 9.0) * Math.sin(2 * Math.PI * (52 * t + 3 * (1 - Math.exp(-t * 30.0)))) + 0.05 * (r.nextFloat() - 0.5)).toFloat() }
            for ((name, song) in listOf("plain" to sound, "very soft" to FloatArray(sound.size) { sound[it] * 0.04f }, "loud and dense" to FloatArray(sound.size) { kotlin.math.tanh((sound[it] + 0.5f * kotlin.math.sin(it * 0.0072f) + 0.12f * kotlin.math.sin(it * 0.029f)) * 3) })) for (fps in listOf(60, 20)) {
            val ring = SoundRing(20); ring.rate = rate; for (x in song) ring.add(x); val ears = Ears(); val off = ArrayList<Float>(); var time = 1f
            while (time < 12f) { ears.hear(ring, ((time + Ears.LEAD) * rate).toLong(), 1f) { if (it.kind == 0 && it.at > 3 * rate) { val at = it.at / rate.toFloat() * bpm / 60; off += (at - Math.round(at)) * 60f / bpm } }; time += 1f / fps }
            println("$name at $bpm, $fps fps: ${off.size} found, off by ${off.map { Math.round(it * 1000) }.distinct()} ms")
            assertTrue("$name $bpm: ${off.size}", off.size in 9 * bpm / 60 - 2..9 * bpm / 60 + 3); assertTrue("$name $bpm: $off", off.all { kotlin.math.abs(it) < 0.02f }) }
        }
    }

    @Test fun softAndLoudSongsMoveThePictureAlike() {
        fun run(level: Float): FloatArray { val t = Tuner(); val out = FloatArray(28); var high = 0f; var low = 1f; for (f in 0 until 1200) { val hit = if (f % 30 < 6) 1f else 0.75f; for (i in out.indices) out[i] = level * hit; t.step(out, 1 / 60f, 1f, 0.6f, 1f, 1f, 1f); if (f > 900) { high = maxOf(high, out[4]); low = minOf(low, out[4]) } }; return floatArrayOf(low, high) }
        val soft = run(0.35f); val loud = run(1f); assertTrue("${soft.toList()} ${loud.toList()}", kotlin.math.abs(soft[1] - loud[1]) < 0.06f && loud[1] > 0.75f); assertTrue("stands out: ${loud.toList()}", loud[1] - loud[0] > 0.30f)
        val t = Tuner(); val b = FloatArray(28) { 0.3f }; t.step(b, 0.016f, 1f, 0f, 0f, 1f, 2f); assertEquals(0f, b[0], 1e-6f); assertTrue(b[27] > b[13])
        val quiet = Tuner(); repeat(2000) { b.fill(0.01f); quiet.step(b, 0.016f, 1f, 0.6f, 1f, 1f, 1f) }; assertTrue(b[3] < 0.1f)
    }

    @Test fun hearsNotesAndChords() {
        fun play(vararg hz: Double, level: Double = 0.2) = FloatArray(4096) { i -> hz.sumOf { f -> (1..4).sumOf { k -> level / k * kotlin.math.sin(2 * Math.PI * f * k * i / 44100) } }.toFloat() }
        fun hear(x: FloatArray): Pitch { val p = Pitch(); repeat(60) { p.hear(x, 44100, 1 / 60f) }; return p }
        val a = hear(play(220.0, 277.18, 329.63)); assertEquals("A major ${a.notes.toList()}", 9, chordOf(a.notes))
        assertEquals("D minor", 12 + 2, chordOf(hear(play(293.66, 349.23, 440.0)).notes)); assertEquals("soft C major", 0, chordOf(hear(play(261.63, 329.63, 392.0, level = 0.01)).notes))
        assertEquals("rests on G", 7, hear(play(196.0)).home); assertEquals(-1, chordOf(FloatArray(12)))
    }

    /** A made-up song: a quiet start, a full part from 10 seconds, a break with a rising hiss from 40, and everything back at 56. */
    @Test fun theStoryFindsTheDrop() {
        val rate = 22050; val r = kotlin.random.Random(1); val ring = SoundRing(16); ring.rate = rate; val sp = Spectrum(); val st = Story(); val bars = FloatArray(28); val buf = FloatArray(2048); var w = 0L
        fun sound(t: Float): Float {
            var v = 0.06f * kotlin.math.sin(2073f * t) + 0.05f * kotlin.math.sin(1646f * t)
            if (t in 10f..40f || t in 56f..86f) { val b = t * 2f % 1f / 2f; v += 0.55f * kotlin.math.exp(-b * 14f) * kotlin.math.sin(314f * b) + 0.22f * kotlin.math.sin(345f * t) * (if (b > 0.15f) 1f else 0.3f) }
            if (t in 46f..56f) v += 0.16f * ((t - 46) / 10f) * (r.nextFloat() * 2 - 1)
            return v
        }
        val drops = ArrayList<Float>(); var before = 0f; var end = 1f; val dt = 1 / 30f
        for (f in 0 until 3000) {
            val t = f * dt; val to = ((t + 0.3f) * rate).toLong(); while (w < to) { ring.add(sound(w / rate.toFloat())); w++ }
            ring.read(buf, to); sp.bars(buf, rate, 1f, bars); val was = st.drop; st.step(dt, bars, 0.3f, t * 2 % 1f < 2 * dt, t, 100f)
            if (st.drop > was) drops += t; if (f == 1640) before = st.build; if (f == 2985) end = st.closing
        }
        assertEquals("$drops", 2, drops.size); assertEquals(10f, drops[0], 0.2f); assertEquals(56f, drops[1], 0.2f); assertTrue("$before", before > 0.4f); assertTrue(end < 0.1f)
    }

    @Test fun everyVisualStandsOnOneShelf() {
        assertEquals(Family.entries.toSet(), SHELVES.keys); val all = SHELVES.values.flatten()
        assertEquals(all.groupBy { it }.filter { it.value.size > 1 }.keys, emptySet<VizStyle>()); assertEquals(VizStyle.entries.toSet(), all.toSet()); assertTrue(SHELVES.values.all { it.size >= 4 })
        // Visuals that were taken out lead to the one that replaced them, and unknown names to none
        for (n in listOf("Spotlights", "Stars", "Plasma", "Fountain", "Plates", "Panda", "Ride")) { assertTrue(n, styleNamed(n) != null); assertTrue(VizStyle.entries.none { it.name == n }) }
        assertEquals(null, styleNamed("Nothing")); assertEquals(VizStyle.Chladni, Viz.load("true|Plates|Cyber|200.0|330.0|28|1.0|1.6|true|0.1").style)
    }

    @Test fun suggestionsFitTheSong() {
        val able = VizStyle.entries.filter { it != VizStyle.Video }
        for (c in listOf("Bollywood", "Assamese", "Devotional", "Romantic", "Pop", "Party", "Hip-hop", "Metal", "Movie soundtracks", "Anime", "Focus", "Jazz and blues", "Children", "World", null, "Something else")) for (m in MOODS + listOf(null)) for (b in listOf(0, 70, 128)) { val l = suggestions(Trait(c, m, b), able, 9); assertEquals(9, l.size); assertEquals(9, l.toSet().size) }
        val film = suggestions(Trait("Bollywood", MOODS[3], 128), able, 9); assertTrue("$film", VizStyle.Holi in film && VizStyle.Dancefloor in film)
        val calm = suggestions(Trait("Calm and instrumental", MOODS[0], 60), able, 9); assertTrue("$calm", VizStyle.Aurora in calm && VizStyle.Fibonacci in calm && VizStyle.Lasers !in calm)
        assertTrue(calm.toSet() != film.toSet()); assertTrue(calm.take(4).map { vim(it) }.average() < film.take(4).map { vim(it) }.average())
        assertTrue(VizStyle.Holi !in suggestions(Trait("Bollywood", MOODS[3], 128), able, 9, never = setOf(VizStyle.Holi)))
        // No beat, no dance floor
        assertTrue(suits(VizStyle.Dancefloor, Trait("Party", MOODS[3], 0), 0.9f) < suits(VizStyle.Dancefloor, Trait("Party", MOODS[3], 126), 0.9f))
        val r = kotlin.random.Random(3); val past = ArrayList<VizStyle>(); val song = Trait("Bollywood", MOODS[2], 110)
        repeat(300) { val n = pickFor(song, 0.7f, past, able, emptySet(), setOf(VizStyle.Fire), r); assertTrue(n !in past.takeLast(12)); assertTrue(n != VizStyle.Fire); past += n }
        assertTrue("${past.toSet().size}", past.toSet().size > 30)
        assertEquals(VizStyle.Koch, pickFor(song, 0.5f, listOf(VizStyle.Koch), listOf(VizStyle.Koch), emptySet(), setOf(VizStyle.Koch), r))
    }

    @Test fun theStairsAlwaysJoin() {
        // Two landings side by side never differ by more than one flight, and every landing has ways up or down and on the level
        for (i in -9..9) for (k in -9..9) { val round = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).map { landing(i + it.first, k + it.second) - landing(i, k) }; assertTrue(round.all { it in -1..1 }); assertTrue(round.any { it != 0 }); assertTrue(round.any { it == 0 }) }
        assertEquals(landing(3, 5), landing(3 - 64, 5 + 64))
    }

    @Test fun journeysNeverStandStill() {
        val r = kotlin.random.Random(5)
        for (t in Trip.entries) { assertTrue(t == Trip.Everywhere || t == Trip.Song || (t.calm + t.wild).distinct().size >= 6); val past = arrayListOf(VizStyle.Bars); repeat(60) { val n = nextStop(t, it % 3 == 0, past, visuals(), r); assertTrue(past.last() != n); if (t != Trip.Everywhere && t != Trip.Song) assertTrue(n in t.calm + t.wild); past += n } }
        assertEquals(VizStyle.Fibonacci, Viz.load(Viz(gentle = true).save().replace("|Bars|", "|Klein|")).style); assertTrue(Viz.load(Viz(gentle = true).save().replace("|Bars|", "|Klein|")).gentle)
        val v = Viz(story = false, trip = Trip.Dream, auto = VizAuto.Journey); assertEquals(v, Viz.load(v.save()))
    }

    @Test fun tappingAlongFindsTheDelay() {
        val r = kotlin.random.Random(2)
        for (late in listOf(0f, 0.12f, 0.24f)) { val beats = List(24) { it * 0.52f + 0.02f * r.nextFloat() }; val taps = List(12) { beats[it + 8] + late + (r.nextFloat() - 0.5f) * 0.06f }; assertEquals(late, tapDelay(taps, beats)!!, 0.03f) }
        assertEquals(null, tapDelay(List(12) { it * 0.37f + r.nextFloat() * 0.3f }, List(24) { it * 0.52f }))
        assertEquals(null, tapDelay(listOf(1f, 2f), listOf(1f, 2f, 3f, 4f)))
    }

    @Test fun olderSettingsStillLoad() {
        val old = Viz.load("true|Ride|Cyber|200.0|330.0|28|1.2|1.6|true|0.2|Song"); assertEquals(VizStyle.Stairs, old.style); assertEquals(0.2f, old.delay, 0f); assertEquals(Viz().life, old.life, 0f)
        val new = Viz(colours = VizColours.Rainbow, low = 1.5f, sense = 0.7f, gentle = true, delay = -0.05f); assertEquals(new, Viz.load(new.save()))
        // Red, green and violet, all clear colours
        assertTrue((rainbow(0f, 0f) shr 16 and 255) > 240); assertTrue((rainbow(0.4f, 0f) shr 8 and 255) > 240); assertEquals(rainbow(0f, 0f), rainbow(0f, 1f))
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

    @Test fun cassetteTapeMovesAcross() {
        val (a0, b0) = reels(0f, 15f, 46f); val (a1, b1) = reels(1f, 15f, 46f)
        assertEquals(46f, a0, 0.01f); assertEquals(15f, b0, 0.01f); assertEquals(15f, a1, 0.01f); assertEquals(46f, b1, 0.01f)
        for (i in 0..10) { val (a, b) = reels(i / 10f, 15f, 46f); assertEquals(46f * 46 + 15f * 15, a * a + b * b, 0.5f) }
        assertEquals(0f, meter(0f)); assertEquals(1f, meter(1f)); assertTrue(meter(0.1f) in 0.3f..0.6f)
        assertEquals(12, FloatShape.entries.count { it.skin })
    }

    @Test fun dotLetters() {
        assertEquals("Cafe - \"Naive\" it's", plainLetters("Caf\u00e9 \u2013 \u201cNa\u00efve\u201d it\u2019s"))
        assertEquals(null, dotColumns("\u09ae\u09be\u09af\u09bc\u09be\u09ac\u09bf\u09a8\u09c0"))
        assertEquals(null, dotColumns("Tum Hi Ho \u0924\u0941\u092e"))
        assertEquals(listOf(0x01, 0x01, 0x7f, 0x01, 0x01), dotColumns("T")!!.toList())
        // One empty column between letters, and narrow letters stay narrow
        assertEquals(5 + 1 + 3, dotColumns("Ti")!!.size)
        for (c in ' '..'~') assertTrue("$c", dotColumns("$c")!!.isNotEmpty() && dotColumns("$c")!!.all { it in 0..127 })
    }

    @Test fun sameFileNamesAreNeverMissed() {
        fun one(x: Song, y: Song) = findDuplicates(listOf(x, y), emptyList())
        // Same file name in two folders, with different lengths, tags and singers
        assertEquals(Same.Name, one(f("a/Kesariya.mp3", "Kesariya", "Arijit Singh", 268), f("b/Kesariya.m4a", "kesariya song", "T-Series", 301)).single().why)
        for ((x, y) in listOf("Pal Pal (1).mp3" to "Pal Pal.mp3", "Pal Pal - Copy.mp3" to "Pal Pal.mp3", "Pal Pal copy 2.mp3" to "Pal Pal.opus", "Pal_Pal_[320kbps].mp3" to "Pal Pal.mp3",
            "Kishore - Pal Pal.mp3" to "Pal Pal - Kishore.mp3", "মায়াবিনী (1).mp3" to "মায়াবিনী.m4a", "Pal Pal (Official Video).mp3" to "Pal Pal.mp3"))
            assertEquals("$x / $y", 1, one(f("q/$x", x.substringBeforeLast('.'), UNKNOWN, 200), f("r/$y", y.substringBeforeLast('.'), UNKNOWN, 230)).size)
        // Singers written differently: not listed on the name alone, but worth listening to
        val x = f("a/p.mp3", "Tum Hi Ho", "Arijit Singh", 262); val y = f("b/q.mp3", "Tum Hi Ho", "T-Series", 264)
        assertTrue(one(x, y).isEmpty()); assertEquals(1, namesakes(listOf(x, y), loose = true).size)
        // Not copies
        assertTrue(one(f("a/Track 01.mp3", "Track 01", UNKNOWN, 200), f("b/Track 01.mp3", "Track 01", UNKNOWN, 260)).isEmpty())
        assertTrue(one(f("a/Halo.mp3", "Halo", "Beyonce", 260), f("b/Halo (Remix).mp3", "Halo (Remix)", "Beyonce", 260)).isEmpty())
        assertTrue(one(f("a/x.mp3", "Hero", "Enrique Iglesias", 260), f("b/y.mp3", "Hero", "Mariah Carey", 260)).isEmpty())
    }

    /** A made-up song: random chords, melody and drums. */
    private fun tune(seed: Int, rate: Int, sec: Int, late: Float = 0f, loud: Float = 1f, noise: Float = 0f, dull: Boolean = false): FloatArray {
        val r = kotlin.random.Random(seed); val beat = 0.42f + r.nextFloat() * 0.25f
        val chord = List(16) { val root = r.nextInt(12); listOf(root, root + (if (r.nextBoolean()) 4 else 3), root + 7) }
        val lead = List(400) { if (r.nextFloat() < 0.2f) -1 else r.nextInt(24) }
        fun hz(n: Int, base: Double) = base * Math.pow(2.0, n / 12.0)
        val z = kotlin.random.Random(seed * 7 + 1); val out = FloatArray(rate * sec); var lp = 0f
        for (i in out.indices) {
            val t = i / rate.toDouble() - late
            var v = 0.0
            if (t >= 0) {
                val b = (t / beat).toInt(); val w = 2 * Math.PI * t
                for (n in chord[(b / 4) % 16]) v += 0.12 * Math.sin(w * hz(n, 130.81)) + 0.05 * Math.sin(2 * w * hz(n, 130.81))
                val m = lead[(t / beat * 2).toInt() % 400]; if (m >= 0) v += 0.2 * Math.sin(w * hz(m, 261.63)) + 0.08 * Math.sin(3 * w * hz(m, 261.63))
                val p = t / beat - b; v += 0.3 * Math.sin(2 * Math.PI * 60 * p * beat) * Math.exp(-9 * p)
            }
            var x = (v * loud).toFloat() + noise * (z.nextFloat() - 0.5f)
            if (dull) { lp += 0.25f * (x - lp); x = lp }
            out[i] = x
        }
        return out
    }

    @Test fun recordingsAreKnownBySound() {
        val a = soundPrint(tune(1, 44100, 80), 44100)!!
        val copies = listOf("quiet, noisy" to soundPrint(tune(1, 44100, 80, loud = 0.4f, noise = 0.12f), 44100)!!, "48 kHz, muffled" to soundPrint(tune(1, 48000, 80, dull = true), 48000)!!,
            "9.3 s intro" to soundPrint(tune(1, 44100, 80, late = 9.33f, noise = 0.05f), 44100)!!, "22 kHz" to soundPrint(tune(1, 22050, 80, late = 0.08f), 22050)!!)
        for ((n, b) in copies) { val g = printGap(a, b); println("copy $n $g"); assertTrue("$n $g", g < SAME_SOUND - 0.05f) }
        val others = (2..14).map { soundPrint(tune(it, 44100, 80), 44100)!! }
        val least = (others + a).let { l -> l.indices.flatMap { i -> (i + 1 until l.size).map { printGap(l[i], l[it]) } }.min() }
        println("closest different songs $least"); assertTrue("$least", least > SAME_SOUND + 0.05f)
        assertEquals(null, soundPrint(FloatArray(44100 * 80), 44100)); assertEquals(null, soundPrint(FloatArray(44100 * 80) { Math.sin(it * 0.06).toFloat() }, 44100))
        // Finds the copies among the others without comparing everything, whatever they are called
        val all = (others + copies.map { it.second } + listOf(a)).mapIndexed { i, p -> "/m/n$i.mp3" to p }.toMap()
        val songs = all.keys.mapIndexed { i, p -> Song(p, "Name${"abcdefghijklmnopqrstuvwxyz"[i]}", UNKNOWN, "", durationMs = 180_000L + i * 9_000, size = 4_000_000) }
        val g = findDuplicates(songs, emptyList(), prints = all).single()
        assertEquals(Same.Sound, g.why); assertEquals(5, g.songs.size)
        // Matched by sound with one and by details with another: one group, not two
        val m = listOf(f("a.mp3", "River", "P", 200), f("zz.mp3", "Qwerty", UNKNOWN, 200), f("c.mp3", "River", "P", 201))
        assertEquals(3, findDuplicates(m, emptyList(), prints = mapOf(m[0].path to a, m[1].path to copies[0].second)).single().songs.size)
        // Namesakes that sound different say so
        val p = listOf(f("a/River.mp3", "River", UNKNOWN, 200), f("b/River.mp3", "River", UNKNOWN, 201))
        val h = findDuplicates(p, emptyList(), prints = mapOf(p[0].path to others[0], p[1].path to others[1])).single()
        assertEquals(Same.Name, h.why); assertEquals("They sound different", h.note)
    }

    @Test fun duplicateSearchCopesWithALargeLibrary() {
        val r = kotlin.random.Random(4); val w = List(900) { "w" + it.toString(36) + "xy" }
        val songs = (0 until 4000).map { Song("/m/$it.mp3", w.random(r) + " " + w.random(r), "Singer ${r.nextInt(300)}", "", durationMs = 120_000L + r.nextInt(240_000), size = 4_000_000) }
        val prints = songs.associate { it.path to IntArray(460) { r.nextInt(1 shl 24) } }
        val t = System.nanoTime(); findDuplicates(songs, emptyList(), prints = prints); val ms = (System.nanoTime() - t) / 1_000_000
        println("4000 songs in $ms ms"); assertTrue("$ms", ms < 15_000)
    }

    /** Plays a made-up song to the dancer and gives how far, in thousandths of a second, her movements were from each beat after the first seconds. */
    private fun danceTo(bpm: Float, wobble: Float = 0f, then: Float = bpm): List<Float> {
        val d = Dance(); val r = kotlin.random.Random(3); val late = ArrayList<Float>(); var at = 0.13f; var t = 0f; var told = false; var next = 0.4f; var last = 0f; var sent = 1f; var changes = 0; val dt = 1 / 60f
        while (t < 60f) {
            var soon = -1f; if (!told && next - t < 0.25f) { told = true; soon = next - t + wobble * (r.nextFloat() - 0.5f) }
            d.shown = (at % 20f * 1e6f).toLong(); d.place(at % 20f); d.step(dt, true, maxOf(-1f, soon), false, 0f, 0f, 0f)
            assertTrue("${d.rate}", d.rate in 0.6f..1.7f); if (d.rate != sent) { changes++; assertTrue("${d.rate} after $sent", kotlin.math.abs(d.rate - sent) < 0.62f); sent = d.rate }
            if (next < t + dt) { val b = (at + (next - t) * d.rate) / DANCE_BEAT; if (t > 10f && (t < 30f || t > 40f)) late += (b - kotlin.math.round(b)) * DANCE_BEAT / d.rate * 1000; next += 60f / (if (t < 30f) bpm else then); told = false }
            at += d.rate * dt; assertTrue(at > last); last = at; t += dt
        }
        assertTrue("$changes", changes <= 180); return late
    }

    @Test fun theDancerKeepsTime() {
        for (bpm in listOf(63f, 75f, 90f, 105f, 120f, 128f, 140f, 160f, 174f)) for (w in listOf(0f, 0.03f)) {
            val l = danceTo(bpm, w).map { kotlin.math.abs(it) }.sorted(); println("dancer at $bpm, wobble $w: mean ${l.average().toInt()} ms, 95 of 100 within ${l[l.size * 95 / 100].toInt()} ms, worst ${l.last().toInt()} ms")
            assertTrue("$bpm $w ${l.last()}", l[l.size * 95 / 100] < 45f)
        }
        val l = danceTo(90f, 0f, 140f).map { kotlin.math.abs(it) }; assertTrue("${l.max()}", l.max() < 45f)
        // No music, no change of pace; and without a beat she keeps moving calmly
        val d = Dance(); repeat(300) { d.step(1 / 60f, false, -1f, false, 0f, 0f, 0f) }; assertEquals(1f, d.rate); repeat(600) { d.step(1 / 60f, true, -1f, false, 0f, 0f, 0f) }; assertEquals(0.9f, d.rate, 0.02f)
    }

    @Test fun theMusicChangesTheVideos() {
        val l = ClipLead(); fun run(seconds: Float, loud: Float, falling: Float = 0f) { repeat((seconds * 60).toInt()) { l.step(1 / 60f, true, loud, it % 30 == 0, falling) } }
        run(4f, 0.2f); assertEquals(0, l.cuts); run(13f, 0.2f); assertEquals(1, l.cuts); assertTrue("${l.pace}", l.pace in 0.85f..1f)
        run(1f, 0.9f, 1f); assertEquals("too soon after the last one", 1, l.cuts); run(5f, 0.9f); run(1f, 1f, 1f); assertEquals(2, l.cuts); run(2f, 1f); assertTrue("${l.pace}", l.pace in 1.15f..1.3f)
        val rest = l.cuts; repeat(6000) { l.step(1 / 60f, false, 1f, true, 1f) }; assertEquals(rest, l.cuts)
    }

    @Test fun theBatIsFound() {
        val b = java.nio.ByteBuffer.allocate(8 + 4 * 12); b.putInt(4); b.putInt(400_000)
        for (i in 0..3) { b.putInt(i * 100_000); for (v in listOf(600 + i * 20, 100, 600, 220)) b.putShort((v * 8).toShort()) }
        val t = BatTrack(b.array()); assertEquals(0.4f, t.length); assertEquals(listOf(0, 0, 1, 3, 3), listOf(0L, 99_999L, 100_000L, 300_000L, 9_000_000L).map { t.picture(it) }); assertEquals(640f, t.at(2, 0))
        // The light stays with the bat and is brighter on the beat
        val d = Dance(); d.track = t; d.shown = 200_000L
        fun light(): Pair<Float, Float> { var sum = 0f; var x = 0f; batLight(object : Pen {
            override fun line(p: FloatArray, n: Int, width: Float, argb: Int) {}
            override fun glow(x0: Float, y: Float, rx: Float, ry: Float, argb: Int) { if (y < 640) { val a = (argb ushr 24).toFloat(); sum += a; x += a * x0 } }
        }, 2f, d); return sum to x / maxOf(1f, sum) }
        d.step(1 / 60f, true, -1f, true, 0f, 0.3f, 0f); val calm = light().first; d.step(1 / 60f, true, -1f, true, 1f, 0.3f, 0f); val hit = light()
        assertTrue("$calm ${hit.first}", hit.first > calm * 5); assertEquals(1255f, hit.second, 40f); assertTrue(d.sparks.any { it[4] < it[5] })
    }
}
