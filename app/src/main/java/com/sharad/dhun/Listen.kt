package com.sharad.dhun

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder

/** Decodes part of a song, silently and as fast as the phone can. */
object Listen {
    class Pcm(val mid: FloatArray, val side: FloatArray?, val rate: Int)

    fun sample(path: String, seconds: Int = 24): Pair<FloatArray, Int>? = decode(path, seconds, false)?.let { it.mid to it.rate }

    /** Where to start a clip for "Guess the song", in milliseconds. */
    fun clip(path: String): Long = decode(path, 50, true)?.let { (clipStart(it.mid, it.side, it.rate) * 1000).toLong() } ?: 0L

    /** What the start of a song sounds like, for finding copies. */
    fun print(path: String): IntArray? = decode(path, PRINT_SECONDS, true)?.let { soundPrint(it.mid, it.rate) }

    private fun decode(path: String, seconds: Int, opening: Boolean): Pcm? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(path)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(track)
            val format = ex.getTrackFormat(track)
            val length = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            if (!opening && length > (seconds + 10) * 1_000_000L) ex.seekTo((length * 0.4).toLong().coerceAtMost(length - (seconds + 2) * 1_000_000L), MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var float = false
            val c = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = c
            c.configure(format, null, null, 0)
            c.start()
            var out = FloatArray(rate * seconds)
            var side = if (opening && channels == 2) FloatArray(out.size) else null
            var n = 0
            var fed = false
            val info = MediaCodec.BufferInfo()
            val giveUp = System.currentTimeMillis() + 15_000
            while (n < out.size && System.currentTimeMillis() < giveUp) {
                if (!fed) {
                    val i = c.dequeueInputBuffer(5000)
                    if (i >= 0) {
                        val size = ex.readSampleData(c.getInputBuffer(i)!!, 0)
                        if (size < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true }
                        else { c.queueInputBuffer(i, 0, size, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val i = c.dequeueOutputBuffer(info, 5000)
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = c.outputFormat
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    val r = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    if (r != rate && n == 0) { rate = r; out = FloatArray(rate * seconds) }
                    if (n == 0) side = if (opening && channels == 2) FloatArray(out.size) else null
                } else if (i >= 0) {
                    val b = c.getOutputBuffer(i)!!.order(ByteOrder.nativeOrder())
                    b.position(info.offset)
                    b.limit(info.offset + info.size)
                    val frame = channels * (if (float) 4 else 2)
                    while (b.remaining() >= frame && n < out.size) {
                        var s = 0f
                        var first = 0f
                        repeat(channels) { k -> val v = if (float) b.float else b.short / 32768f; if (k == 0) first = v; s += v }
                        side?.set(n, first - s / channels)
                        out[n++] = s / channels
                    }
                    c.releaseOutputBuffer(i, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            return if (n < rate * 4) null else Pcm(out.copyOf(n), side?.copyOf(n), rate)
        } catch (e: Exception) {
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            ex.release()
        }
    }
}
