package tm.oraz.tekstwideo

import android.content.Context
import android.media.*
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private class Pcm(val data: ShortArray, val rate: Int, val channels: Int)

// MP3 (ýa-da başga saz) -> PCM, diňe gerekli bölegi
private fun decode(context: Context, uri: Uri, startSec: Int, seconds: Float, check: () -> Unit): Pcm {
    val ex = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        ex.setDataSource(context, uri, null)
        val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
        val format = ex.getTrackFormat(track)
        ex.selectTrack(track)
        ex.seekTo(startSec * 1_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        val dec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec = dec
        dec.configure(format, null, null, 0)
        dec.start()
        var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var src = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var float = false
        var out = ShortArray(0)
        var n = 0
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        while (true) {
            check()
            if (!inputDone) {
                val i = dec.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val size = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (size < 0) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true }
                    else { dec.queueInputBuffer(i, 0, size, ex.sampleTime, 0); ex.advance() }
                }
            }
            val o = dec.dequeueOutputBuffer(info, 10_000)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val f = dec.outputFormat
                rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                src = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            } else if (o >= 0) {
                val buf = dec.getOutputBuffer(o)!!
                buf.position(info.offset); buf.limit(info.offset + info.size)
                val b = buf.order(ByteOrder.nativeOrder())
                val ch = minOf(src, 2)
                val need = (seconds * rate).toInt() * ch
                if (out.size < need) out = out.copyOf(need)
                val floats = if (float) b.asFloatBuffer() else null
                val shorts = if (float) null else b.asShortBuffer()
                val frames = (floats?.remaining() ?: shorts!!.remaining()) / src
                var f = 0
                while (f < frames && n < need) {
                    for (c in 0 until ch) {
                        val k = f * src + c
                        out[n++] = if (floats != null) (floats.get(k).coerceIn(-1f, 1f) * 32767).toInt().toShort() else shorts!!.get(k)
                    }
                    f++
                }
                dec.releaseOutputBuffer(o, false)
                if (n >= need || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
        return Pcm(out.copyOf(n), rate, minOf(src, 2))
    } finally {
        codec?.release()
        ex.release()
    }
}

fun addMusic(context: Context, video: File, uri: Uri, startSec: Int, seconds: Float, result: File, check: () -> Unit) {
    var pcm = decode(context, uri, startSec, seconds, check)
    if (pcm.data.isEmpty()) pcm = decode(context, uri, 0, seconds, check)
    require(pcm.data.isNotEmpty()) { "Sazy okap bolmady" }

    val total = (seconds * pcm.rate).toInt()
    val fade = pcm.rate * 2
    val format = MediaFormat.createAudioFormat("audio/mp4a-latm", pcm.rate, pcm.channels).apply {
        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
    }
    val enc = MediaCodec.createEncoderByType("audio/mp4a-latm")
    val samples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
    var audioFormat: MediaFormat? = null
    try {
        enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        enc.start()
        var frame = 0
        var inputDone = false
        val sourceFrames = pcm.data.size / pcm.channels
        while (true) {
            check()
            if (!inputDone) {
                val i = enc.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val buf = enc.getInputBuffer(i)!!.order(ByteOrder.nativeOrder())
                    buf.clear()
                    val time = frame * 1_000_000L / pcm.rate
                    val count = minOf(1024, total - frame)
                    for (f in frame until frame + count) {
                        val gain = minOf(1f, (total - f).toFloat() / fade)
                        for (c in 0 until pcm.channels)
                            buf.putShort((pcm.data[(f % sourceFrames) * pcm.channels + c] * gain).toInt().toShort())
                    }
                    frame += count
                    inputDone = frame >= total
                    enc.queueInputBuffer(i, 0, count * pcm.channels * 2, time, if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                }
            }
            val info = MediaCodec.BufferInfo()
            val o = enc.dequeueOutputBuffer(info, 10_000)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) audioFormat = enc.outputFormat
            else if (o >= 0) {
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    val bytes = ByteArray(info.size)
                    val buf = enc.getOutputBuffer(o)!!
                    buf.position(info.offset); buf.get(bytes)
                    samples.add(bytes to info)
                }
                enc.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
    } finally {
        enc.release()
    }

    val ex = MediaExtractor()
    val muxer = MediaMuxer(result.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try {
        ex.setDataSource(video.path)
        ex.selectTrack(0)
        val v = muxer.addTrack(ex.getTrackFormat(0))
        val a = muxer.addTrack(audioFormat!!)
        muxer.start()
        val buffer = ByteBuffer.allocate(2_000_000)
        val info = MediaCodec.BufferInfo()
        while (true) {
            check()
            val size = ex.readSampleData(buffer, 0)
            if (size < 0) break
            val key = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            info.set(0, size, ex.sampleTime, key)
            muxer.writeSampleData(v, buffer, info)
            ex.advance()
        }
        samples.forEach { (bytes, i) ->
            i.offset = 0
            muxer.writeSampleData(a, ByteBuffer.wrap(bytes), i)
        }
        muxer.stop()
    } finally {
        muxer.release()
        ex.release()
    }
}
