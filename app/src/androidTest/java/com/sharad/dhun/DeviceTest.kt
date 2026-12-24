package com.sharad.dhun

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class DeviceTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File("/sdcard/Music/TagTest")

    private fun length(f: File) = MediaMetadataRetriever().run { setDataSource(f.path); extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong().also { release() } }

    @Test fun savesDetailsAndCoverInEveryFormat() = runBlocking {
        val files = dir.listFiles()!!.filter { it.nameWithoutExtension == "tone" }
        assertTrue("files: $files", files.size >= 5)
        val pic = ByteArrayOutputStream().also { Bitmap.createBitmap(1500, 1500, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFCC2266.toInt()) }.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val cover = Covers.prepare(pic)!!
        for (f in files) {
            val before = length(f)
            assertNull(f.name, Tags.save(ctx, f.path, TagEdit(title = "মায়াবিনী", artist = "Zubeen, Test", album = "Alb", genre = "Folk", year = "2001", track = "3", cover = cover)))
            val t = Tags.read(f.path)
            assertEquals(f.name, "মায়াবিনী", t["TITLE"])
            assertEquals(f.name, "Zubeen, Test", t["ARTIST"])
            assertEquals(f.name, "2001", t["DATE"])
            assertTrue(f.name, kotlin.math.abs(before - length(f)) < 500)
            assertNotNull("cover in ${f.name}", Covers.embedded(f.path))
            // Clearing one field leaves the rest alone.
            assertNull(Tags.save(ctx, f.path, TagEdit(genre = "")))
            assertNull(f.name, Tags.read(f.path)["GENRE"])
            assertEquals("Alb", Tags.read(f.path)["ALBUM"])
            val s = Library.scan(ctx).first { it.path.endsWith("TagTest/" + f.name) }
            assertEquals("library shows new title for ${f.name}", "মায়াবিনী", s.title)
        }
    }

    @Test fun badFileIsLeftAlone() = runBlocking {
        val f = File(dir, "broken.mp3")
        val before = f.readBytes()
        assertNotNull(Tags.save(ctx, f.path, TagEdit(title = "x")))
        assertTrue(before.contentEquals(f.readBytes()))
    }

    @Test fun unfinishedSaveIsCompletedAtNextStart() {
        val f = File(dir, "interrupted.mp3")
        val good = f.readBytes()
        val p = File(ctx.filesDir, "pending").apply { mkdirs() }
        File(p, "ready.bin").writeBytes(good)
        File(p, "path.txt").writeText(f.path)
        f.writeBytes(good.copyOf(100))
        Tags.recover(ctx)
        assertTrue(good.contentEquals(f.readBytes()))
        assertTrue(p.listFiles()!!.isEmpty())
    }

    @Test fun onlineLookupsWork() = runBlocking {
        val song = Song("/m/01 - Arijit Singh - Tum Hi Ho (320 kbps).mp3", "01 - Arijit Singh - Tum Hi Ho (320 kbps)", UNKNOWN, "m", durationMs = 262_000)
        val m = Online.find(song)
        m.take(3).forEach { println("MATCH ${"%.2f".format(it.score)} ${it.title} | ${it.artist} | ${it.album} | ${it.durationMs} | ${it.source}") }
        assertTrue(m.first().strong)
        assertNotNull(Covers.prepare(Online.bytes(m.first().coverUrl)))
        val f = Online.discover(listOf("Arijit Singh", "Coldplay", "Zubeen Garg"), emptySet(), setOf(norm("Yellow")), emptySet())
        f.take(16).forEach { println("FIND ${it.title} | ${it.artist} | ${it.because} | ${it.source}") }
        assertTrue(f.none { it.title == "Yellow" })
        assertTrue(f.any { it.because.startsWith("Because you play") })
    }

    @Test fun recognisesALowQualityFile() {
        for ((name, range) in listOf("low64.mp3" to 9500..13000, "yt128.m4a" to 14000..18000)) {
            val (x, rate) = Listen.sample("/sdcard/Music/TagTest/" + name, 30)!!
            val q = measure(x, rate)!!
            println("MATCH quality $name $q")
            assertTrue("$name $q", q.cutoff in range)
        }
    }

    /** Gives the screenshots something to show. */
    @Test fun seedHistory() {
        val db = Db.get(ctx)
        db.clearPlays()
        val songs = Library.scan(ctx).filter { "/Demo/" in it.path }
        assertTrue(songs.size >= 8)
        val now = System.currentTimeMillis()
        for (d in 0..20) songs.forEachIndexed { i, s ->
            if ((d + i) % (i / 3 + 2) == 0) db.addPlay(Play(s.path, s.title, s.artist, s.genre, now - d * 86_400_000L - (i % 5) * 3_600_000L - 60_000, if (i == 9) 5000 else s.durationMs, s.durationMs, i == 9))
        }
        db.setPlaylist(db.createPlaylist("Evening drive"), songs.take(5).map { it.path })
    }
}
