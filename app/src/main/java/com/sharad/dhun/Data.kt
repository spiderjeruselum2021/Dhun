package com.sharad.dhun

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.Buffer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max

class App : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        Shared.load(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(SongArtKeyer())
            add(SongArtFetcher.Factory())
        }
        .crossfade(true)
        .build()
}

// ---------- cover art ----------

data class SongArt(val path: String, val version: Long)

val Song.art: SongArt get() = SongArt(path, modifiedSec)

class SongArtKeyer : Keyer<SongArt> {
    override fun key(data: SongArt, options: Options): String = "art:${data.path}:${data.version}"
}

class SongArtFetcher(private val data: SongArt, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val bytes = Covers.read(data.path) ?: return null
        return SourceResult(ImageSource(Buffer().apply { write(bytes) }, options.context), null, DataSource.DISK)
    }

    class Factory : Fetcher.Factory<SongArt> {
        override fun create(data: SongArt, options: Options, imageLoader: ImageLoader): Fetcher = SongArtFetcher(data, options)
    }
}

object Covers {
    fun embedded(path: String): ByteArray? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            r.embeddedPicture
        } catch (e: Exception) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    fun read(path: String): ByteArray? = embedded(path) ?: runCatching {
        listOf("cover.jpg", "folder.jpg", "cover.png", "Cover.jpg", "Folder.jpg")
            .map { File(File(path).parentFile, it) }.firstOrNull { it.canRead() }?.readBytes()
    }.getOrNull()

    /** Shrinks very large pictures so they do not bloat the song file. */
    fun prepare(raw: ByteArray): ByteArray? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (max(o.outWidth, o.outHeight) / (sample * 2) >= 1000) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val k = 1000f / max(bmp.width, bmp.height)
        val fit = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true) else bmp
        return ByteArrayOutputStream().also { fit.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }
}

// ---------- reading the library ----------

object Library {
    fun scan(ctx: Context): List<Song> {
        val c = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val cols = arrayOf(
            MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ARTIST, MediaStore.Audio.Media.GENRE,
            MediaStore.Audio.Media.YEAR, MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.DATE_MODIFIED,
        )
        val out = ArrayList<Song>()
        ctx.contentResolver.query(c, cols, null, null, null)?.use { q ->
            while (q.moveToNext()) {
                val path = q.getString(0) ?: continue
                val dur = q.getLong(8)
                if (dur <= 0) continue
                val artist = q.getString(2)?.trim().orEmpty()
                out += Song(
                    path = path,
                    title = q.getString(1)?.trim()?.ifBlank { null } ?: path.substringAfterLast('/').substringBeforeLast('.'),
                    artist = if (artist.isBlank() || artist == MediaStore.UNKNOWN_STRING) UNKNOWN else artist,
                    album = q.getString(3)?.trim().orEmpty().let { if (it == MediaStore.UNKNOWN_STRING) "" else it },
                    albumArtist = q.getString(4)?.trim().orEmpty(),
                    genre = q.getString(5)?.trim().orEmpty().let { if (it == MediaStore.UNKNOWN_STRING) "" else it },
                    year = q.getInt(6),
                    track = q.getInt(7) % 1000,
                    durationMs = dur,
                    addedSec = q.getLong(9),
                    modifiedSec = q.getLong(10),
                )
            }
        }
        return out.distinctBy { it.path }
    }

    private val notMusic = listOf("/ringtones", "/notifications", "/alarms", "/recordings", "whatsapp", "/call", "/voice", "telegram audio", "/audiobooks", "/podcasts")

    fun looksLikeMusic(folder: String): Boolean = (folder.lowercase() + "/").let { f -> notMusic.none { it in f } }
}

// ---------- writing tags ----------

object Tags {
    private val lock = Mutex()

    /** Fields as stored in the file, for the edit screen. */
    fun read(path: String): Map<String, String> = runCatching {
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            TagLib.getMetadata(fd.dup().detachFd(), false)?.propertyMap?.mapValues { it.value.joinToString("; ") }
        }
    }.getOrNull().orEmpty()

    /**
     * Edits a private copy, checks that the copy still reads correctly, and only then copies it over the
     * original. If the phone dies during that last step, [recover] finishes it at the next start.
     * Returns null on success, otherwise a message for the user.
     */
    suspend fun save(ctx: Context, path: String, e: TagEdit): String? = lock.withLock {
        withContext(Dispatchers.IO) {
            val dir = File(ctx.filesDir, "pending").apply { mkdirs() }
            try {
                recoverIn(dir)
                val src = File(path)
                if (!src.canWrite()) return@withContext "Dhun can't change this file. Allow \"All files access\" in Settings."
                val work = File(dir, "work." + src.extension)
                src.inputStream().use { i -> work.outputStream().use { o -> i.copyTo(o) } }

                val problem = ParcelFileDescriptor.open(work, ParcelFileDescriptor.MODE_READ_WRITE).use { fd -> edit(fd, e) }
                if (problem != null) {
                    work.delete()
                    return@withContext problem
                }
                val ready = File(dir, "ready.bin")
                File(dir, "path.txt").writeText(path)
                if (!work.renameTo(ready)) return@withContext "Couldn't prepare the new file. Nothing was changed."
                recoverIn(dir)
                rescan(ctx, path)
                null
            } catch (x: Exception) {
                if (File(dir, "ready.bin").exists()) "Saving was interrupted (${x.message}). Dhun will finish it at the next start."
                else "Couldn't save: ${x.message ?: "unknown problem"}. The song file was not changed."
            }
        }
    }

    private fun edit(fd: ParcelFileDescriptor, e: TagEdit): String? {
        val lengthBefore = TagLib.getAudioProperties(fd.dup().detachFd())?.length ?: 0
        if (lengthBefore <= 0) return "This doesn't look like a playable audio file, so it was not changed."
        val map = TagLib.getMetadata(fd.dup().detachFd(), false)?.propertyMap ?: return "This file type doesn't support saved details."
        fun put(key: String, v: String?, vararg also: String) {
            if (v == null) return
            also.forEach { map.remove(it) }
            if (v.isBlank()) map.remove(key) else map[key] = arrayOf(v.trim())
        }
        put("TITLE", e.title)
        put("ARTIST", e.artist, "ARTISTS")
        put("ALBUM", e.album)
        put("ALBUMARTIST", e.albumArtist)
        put("GENRE", e.genre)
        put("DATE", e.year, "YEAR")
        put("TRACKNUMBER", e.track)
        if (!TagLib.savePropertyMap(fd.dup().detachFd(), map)) return "The details couldn't be written to this file."
        if (e.cover != null || e.removeCover) {
            val pics = e.cover?.let { arrayOf(Picture(it, "Front Cover", "Front Cover", "image/jpeg")) } ?: emptyArray()
            if (!TagLib.savePictures(fd.dup().detachFd(), pics)) return "This file type can't hold a cover picture."
        }
        val lengthAfter = TagLib.getAudioProperties(fd.dup().detachFd())?.length ?: -1
        val back = TagLib.getMetadata(fd.dup().detachFd(), false)?.propertyMap
        val titleOk = e.title.isNullOrBlank() || back?.get("TITLE")?.firstOrNull()?.trim() == e.title.trim()
        if (abs(lengthAfter - lengthBefore) > 1000 || !titleOk) return "The edited copy failed a safety check, so the song file was not changed."
        return null
    }

    fun recover(ctx: Context) {
        runCatching { recoverIn(File(ctx.filesDir, "pending")) }
    }

    private fun recoverIn(dir: File) {
        val ready = File(dir, "ready.bin")
        val target = File(dir, "path.txt")
        if (ready.exists() && target.exists()) {
            val dest = File(target.readText())
            // Written in place, so the file keeps its identity and its "date added".
            if (dest.exists()) {
                ready.inputStream().use { i ->
                    FileOutputStream(dest).use { o ->
                        i.copyTo(o)
                        o.fd.sync()
                    }
                }
            }
            ready.delete()
        }
        target.delete()
    }

    private suspend fun rescan(ctx: Context, path: String) {
        kotlinx.coroutines.withTimeoutOrNull(8000) {
            suspendCancellableCoroutine<Unit> { k ->
                MediaScannerConnection.scanFile(ctx, arrayOf(path), null) { _: String?, _: Uri? -> if (k.isActive) k.resume(Unit) }
            }
        }
    }
}

// ---------- database ----------

/** Genre and year read from the file itself; Android's own index often misses or keeps old values. */
data class FileInfo(val modified: Long, val genre: String?, val year: Int)

data class Playlist(val id: Long, val name: String, val paths: List<String>)

class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "dhun.db", null, 1) {
    companion object {
        @Volatile private var inst: Db? = null
        fun get(ctx: Context): Db = inst ?: synchronized(this) { inst ?: Db(ctx.applicationContext).also { inst = it } }
    }

    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE plays(id INTEGER PRIMARY KEY, path TEXT, title TEXT, artist TEXT, genre TEXT, ts INTEGER, listened INTEGER, duration INTEGER, skipped INTEGER)")
        d.execSQL("CREATE INDEX plays_ts ON plays(ts)")
        d.execSQL("CREATE TABLE favs(path TEXT PRIMARY KEY, ts INTEGER)")
        d.execSQL("CREATE TABLE playlists(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT)")
        d.execSQL("CREATE TABLE playlist_songs(pid INTEGER, pos INTEGER, path TEXT)")
        d.execSQL("CREATE TABLE art(path TEXT PRIMARY KEY, modified INTEGER, has INTEGER)")
    }

    override fun onUpgrade(d: SQLiteDatabase, a: Int, b: Int) {}

    /** Added after the first release, so it is created here for people who are updating. */
    override fun onOpen(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE IF NOT EXISTS categories(path TEXT PRIMARY KEY, name TEXT)")
        d.execSQL("CREATE TABLE IF NOT EXISTS info(path TEXT PRIMARY KEY, modified INTEGER, genre TEXT, year INTEGER)")
    }

    fun infos(): Map<String, FileInfo> = readableDatabase.rawQuery("SELECT path,modified,genre,year FROM info", null).use { q ->
        buildMap { while (q.moveToNext()) put(q.getString(0), FileInfo(q.getLong(1), if (q.isNull(2)) null else q.getString(2), q.getInt(3))) }
    }

    fun setInfo(path: String, i: FileInfo) {
        writableDatabase.insertWithOnConflict("info", null, ContentValues().apply {
            put("path", path); put("modified", i.modified); put("genre", i.genre); put("year", i.year)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun categories(): Map<String, String> = readableDatabase.rawQuery("SELECT path,name FROM categories", null).use { q ->
        buildMap { while (q.moveToNext()) put(q.getString(0), q.getString(1)) }
    }

    /** null puts the songs back to automatic sorting. */
    fun setCategory(paths: List<String>, name: String?) = tx {
        paths.forEach { p ->
            if (name == null) delete("categories", "path=?", arrayOf(p))
            else insertWithOnConflict("categories", null, ContentValues().apply { put("path", p); put("name", name) }, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun addPlay(p: Play) {
        writableDatabase.insert("plays", null, ContentValues().apply {
            put("path", p.path); put("title", p.title); put("artist", p.artist); put("genre", p.genre)
            put("ts", p.ts); put("listened", p.listenedMs); put("duration", p.durationMs); put("skipped", if (p.skipped) 1 else 0)
        })
    }

    fun plays(): List<Play> = readableDatabase.rawQuery("SELECT path,title,artist,genre,ts,listened,duration,skipped FROM plays ORDER BY ts", null).use { q ->
        val out = ArrayList<Play>(q.count)
        while (q.moveToNext()) out += Play(q.getString(0), q.getString(1), q.getString(2), q.getString(3), q.getLong(4), q.getLong(5), q.getLong(6), q.getInt(7) == 1)
        out
    }

    fun clearPlays() { writableDatabase.delete("plays", null, null) }

    fun favs(): List<String> = readableDatabase.rawQuery("SELECT path FROM favs ORDER BY ts DESC", null).use { q ->
        buildList { while (q.moveToNext()) add(q.getString(0)) }
    }

    fun setFav(path: String, on: Boolean) {
        if (on) writableDatabase.insertWithOnConflict("favs", null, ContentValues().apply { put("path", path); put("ts", System.currentTimeMillis()) }, SQLiteDatabase.CONFLICT_REPLACE)
        else writableDatabase.delete("favs", "path=?", arrayOf(path))
    }

    fun playlists(): List<Playlist> {
        val songs = HashMap<Long, MutableList<String>>()
        readableDatabase.rawQuery("SELECT pid,path FROM playlist_songs ORDER BY pid,pos", null).use { q ->
            while (q.moveToNext()) songs.getOrPut(q.getLong(0)) { ArrayList() } += q.getString(1)
        }
        return readableDatabase.rawQuery("SELECT id,name FROM playlists ORDER BY name COLLATE NOCASE", null).use { q ->
            buildList { while (q.moveToNext()) add(Playlist(q.getLong(0), q.getString(1), songs[q.getLong(0)].orEmpty())) }
        }
    }

    fun createPlaylist(name: String): Long = writableDatabase.insert("playlists", null, ContentValues().apply { put("name", name) })

    fun renamePlaylist(id: Long, name: String) {
        writableDatabase.update("playlists", ContentValues().apply { put("name", name) }, "id=?", arrayOf("$id"))
    }

    fun deletePlaylist(id: Long) = tx {
        delete("playlists", "id=?", arrayOf("$id"))
        delete("playlist_songs", "pid=?", arrayOf("$id"))
    }

    fun setPlaylist(id: Long, paths: List<String>) = tx {
        delete("playlist_songs", "pid=?", arrayOf("$id"))
        paths.forEachIndexed { i, p ->
            insert("playlist_songs", null, ContentValues().apply { put("pid", id); put("pos", i); put("path", p) })
        }
    }

    fun artIndex(): Map<String, Pair<Long, Boolean>> = readableDatabase.rawQuery("SELECT path,modified,has FROM art", null).use { q ->
        buildMap { while (q.moveToNext()) put(q.getString(0), q.getLong(1) to (q.getInt(2) == 1)) }
    }

    fun setArt(path: String, modified: Long, has: Boolean) {
        writableDatabase.insertWithOnConflict("art", null, ContentValues().apply {
            put("path", path); put("modified", modified); put("has", if (has) 1 else 0)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun tx(f: SQLiteDatabase.() -> Unit) {
        val d = writableDatabase
        d.beginTransaction()
        try { d.f(); d.setTransactionSuccessful() } finally { d.endTransaction() }
    }
}
