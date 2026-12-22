package tm.oraz.tekstwideo

import android.graphics.*
import android.media.*
import android.net.Uri
import java.io.File
import kotlin.math.*
import kotlin.random.Random

val formats = listOf("9:16" to (720 to 1280), "1:1" to (720 to 720), "16:9" to (1280 to 720))
val anims = listOf("Ýuwaş peýda", "Ýazuw maşynkasy", "Ulalyp çykýar", "Aşakdan", "Böküp")
val backs = listOf(
    "Gije" to (0xFF141E30 to 0xFF243B55), "Gün batar" to (0xFFFF512F to 0xFFDD2476), "Deňiz" to (0xFF2193B0 to 0xFF6DD5ED),
    "Tokaý" to (0xFF134E5E to 0xFF71B280), "Benewşe" to (0xFF41295A to 0xFF8E54E9), "Mämişi" to (0xFFF7971E to 0xFFFF6A00),
    "Kömür" to (0xFF232526 to 0xFF414345), "Gülgüne" to (0xFFEC6F66 to 0xFFF3A183))
val decors = listOf("Ýok", "Köpürjik", "Ýürejik", "Ýyldyz", "Gar")
val inks = listOf("Ak" to 0xFFFFFFFF, "Sary" to 0xFFFFE066, "Gök" to 0xFF9BE8FF, "Gara" to 0xFF151515)
val sizes = listOf("Kiçi" to 56f, "Orta" to 76f, "Uly" to 100f)
val speeds = listOf("Haýal" to 1.5f, "Adaty" to 1f, "Çalt" to .65f)

data class Style(val format: Int = 0, val anim: Int = 0, val back: Int = 0, val decor: Int = 1, val ink: Int = 0, val size: Int = 1, val speed: Int = 1,
    val photo: Uri? = null, val music: Uri? = null, val musicName: String = "", val musicStart: Int = 0)

private class Word(val text: String, val x: Float, val y: Float, val w: Float)
private class Page(val words: List<Word>, val size: Float, val seconds: Float)

class Scene(text: String, private val s: Style, private val photo: Bitmap? = null) {
    val width = formats[s.format].second.first
    val height = formats[s.format].second.second
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val font = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val pages = split(text).map { layout(it) }
    val seconds = pages.sumOf { it.seconds.toDouble() }.toFloat()

    // Uzyn tekst sahypalara bölünýär, setir geçişleri saklanýar
    private fun split(text: String): List<List<List<String>>> {
        val pages = mutableListOf<MutableList<List<String>>>(mutableListOf())
        var count = 0
        text.lines().filter { it.isNotBlank() }.forEach { line ->
            line.trim().split(Regex("\\s+")).chunked(16).forEach {
                if (count > 0 && count + it.size > 16) { pages.add(mutableListOf()); count = 0 }
                pages.last().add(it); count += it.size
            }
        }
        return pages
    }

    private fun layout(lines: List<List<String>>): Page {
        var size = sizes[s.size].second
        val maxW = width * .84f
        while (true) {
            paint.typeface = font; paint.textSize = size
            val space = paint.measureText(" ")
            val rows = mutableListOf<MutableList<String>>()
            lines.forEach { line ->
                var w = 0f
                rows.add(mutableListOf())
                line.forEach {
                    val m = paint.measureText(it)
                    if (rows.last().isNotEmpty() && w + space + m > maxW) { rows.add(mutableListOf()); w = 0f }
                    w += (if (rows.last().isEmpty()) 0f else space) + m
                    rows.last().add(it)
                }
            }
            val lineH = size * 1.35f
            val fits = rows.size * lineH <= height * .75f && rows.all { r -> r.all { paint.measureText(it) <= maxW } }
            if (fits || size <= 20f) {
                var y = (height - rows.size * lineH) / 2 + size
                val words = mutableListOf<Word>()
                rows.forEach { r ->
                    var x = (width - r.sumOf { paint.measureText(it).toDouble() }.toFloat() - space * (r.size - 1)) / 2
                    r.forEach { val m = paint.measureText(it); words.add(Word(it, x, y, m)); x += m + space }
                    y += lineH
                }
                return Page(words, size, (words.size * .25f + 2.2f) * speeds[s.speed].second)
            }
            size -= 4f
        }
    }

    fun draw(c: Canvas, time: Float) {
        var t = time
        var i = 0
        while (i < pages.lastIndex && t >= pages[i].seconds) { t -= pages[i].seconds; i++ }
        val page = pages[i]
        val (a, b) = backs[s.back].second
        paint.alpha = 255
        paint.shader = LinearGradient(0f, 0f, width * (.5f + .5f * sin(time * .5f)), height.toFloat(), a.toInt(), b.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        photo?.let { p ->
            val zoom = max(width.toFloat() / p.width, height.toFloat() / p.height) * (1f + .12f * (time / seconds).coerceIn(0f, 1f))
            val w = p.width * zoom
            val h = p.height * zoom
            paint.alpha = 255
            paint.isFilterBitmap = true
            c.drawBitmap(p, null, RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), paint)
            c.drawColor(0x66000000)
        }
        decorate(c, time)
        paint.typeface = font; paint.textSize = page.size; paint.textAlign = Paint.Align.LEFT
        val step = .25f * speeds[s.speed].second
        var typed = (t / (step / 5)).toInt()
        page.words.forEachIndexed { n, w ->
            val p = ((t - n * step) / .4f).coerceIn(0f, 1f)
            val ease = 1 - (1 - p).pow(3)
            paint.color = inks[s.ink].second.toInt()
            if (s.anim == 1) {
                val len = typed.coerceIn(0, w.text.length)
                typed -= w.text.length + 1
                c.drawText(w.text.substring(0, len), w.x, w.y, paint)
            } else if (p > 0f) {
                paint.alpha = (255 * ease).toInt()
                c.save()
                when (s.anim) {
                    2 -> c.scale(.3f + .7f * ease, .3f + .7f * ease, w.x + w.w / 2, w.y - page.size / 3)
                    3 -> c.translate(0f, (1 - ease) * 120)
                    4 -> c.translate(0f, -abs(cos(p * 3 * PI.toFloat())) * (1 - p) * 140)
                }
                c.drawText(w.text, w.x, w.y, paint)
                c.restore()
            }
        }
    }

    private fun decorate(c: Canvas, time: Float) {
        if (s.decor == 0) return
        val r = Random(5)
        paint.color = if (s.decor == 3) 0xFFFFE066.toInt() else Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        repeat(28) {
            val x = r.nextFloat() * width + sin(time + it) * 20
            val speed = 30 + r.nextFloat() * 70
            val dir = if (s.decor == 4) 1 else -1
            val y = (r.nextFloat() * height + dir * time * speed).mod(height.toFloat())
            val size = 10 + r.nextFloat() * 22
            paint.alpha = 40 + r.nextInt(70)
            paint.textSize = size * 2
            when (s.decor) {
                2 -> c.drawText("♥", x, y, paint)
                3 -> c.drawText("★", x, y, paint)
                4 -> c.drawCircle(x, y, size / 3, paint)
                else -> c.drawCircle(x, y, size, paint)
            }
        }
    }
}

fun encode(scene: Scene, file: File, progress: (Float) -> Unit) {
    val fps = 30
    val format = MediaFormat.createVideoFormat("video/avc", scene.width, scene.height).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
        setInteger(MediaFormat.KEY_FRAME_RATE, fps)
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }
    val codec = MediaCodec.createEncoderByType("video/avc")
    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    val surface = codec.createInputSurface()
    codec.start()
    val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    val info = MediaCodec.BufferInfo()
    var track = -1
    var written = 0L
    fun drain(end: Boolean) {
        while (true) {
            val i = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
            if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = muxer.addTrack(codec.outputFormat); muxer.start() }
            else if (i >= 0) {
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    info.presentationTimeUs = written++ * 1_000_000 / fps
                    muxer.writeSampleData(track, codec.getOutputBuffer(i)!!, info)
                }
                codec.releaseOutputBuffer(i, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            } else if (!end) return
        }
    }
    try {
        val total = (scene.seconds * fps).toInt()
        for (f in 0 until total) {
            val c = surface.lockHardwareCanvas()
            scene.draw(c, f.toFloat() / fps)
            surface.unlockCanvasAndPost(c)
            drain(false)
            if (f % 10 == 0) progress(f.toFloat() / total)
        }
        codec.signalEndOfInputStream()
        drain(true)
        muxer.stop()
    } finally {
        codec.release(); surface.release(); muxer.release()
    }
}
