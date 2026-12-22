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
    val photo: Uri? = null, val music: Uri? = null, val musicName: String = "", val musicStart: Int = 0, val fx: Int = 0)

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
                // yazuw masynkasynda harp sanyna gora wagt
                val typing = if (s.anim == 1) words.sumOf { it.text.length + 1 } / 20f else 0f
                return Page(words, size, (max(words.size * .25f, typing) + 2.2f) * speeds[s.speed].second)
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
        effect(c, time)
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

    private fun effect(c: Canvas, time: Float) {
        if (s.fx == 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val r = Random(9)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun color(v: Long) { p.color = v.toInt() }
        fun heart(x: Float, y: Float, k: Float) = c.drawPath(Path().apply {
            moveTo(x, y + k)
            cubicTo(x - k * 2, y - k * .2f, x - k * .8f, y - k * 1.4f, x, y - k * .4f)
            cubicTo(x + k * .8f, y - k * 1.4f, x + k * 2, y - k * .2f, x, y + k)
        }, p)
        when (s.fx) {
            1 -> repeat(6) { n -> // feyerwerk
                val a = ((time + n * .45f) % 1.8f) / 1.8f
                val x = w * (.15f + r.nextFloat() * .7f)
                val y = h * if (n % 2 == 0) .2f else .8f
                color(longArrayOf(0xFFFFD54F, 0xFFFF5C8A, 0xFF5CE1FF)[n % 3])
                p.alpha = (255 * (1 - a)).toInt()
                repeat(24) { k ->
                    val g = k * PI.toFloat() / 12
                    c.drawCircle(x + cos(g) * a * w * .3f, y + sin(g) * a * w * .3f + a * a * 80, 6f, p)
                }
            }
            2 -> { // urup duryan yurek
                color(0xAAFF2D55)
                heart(w / 2, h * .18f, h * .07f * (1f + .15f * max(0f, sin(time * 6))))
                repeat(20) {
                    val a = (time * .35f + r.nextFloat()) % 1f
                    heart(r.nextFloat() * w, h * (1.05f - a * 1.1f), 10f + r.nextFloat() * 18)
                }
            }
            3 -> { // arca
                color(0xFF1B7A43)
                repeat(3) { n ->
                    val top = h * (.62f + n * .08f)
                    c.drawPath(Path().apply {
                        moveTo(w / 2, top); lineTo(w * (.72f + n * .06f), top + h * .14f); lineTo(w * (.28f - n * .06f), top + h * .14f); close()
                    }, p)
                }
                repeat(18) { k ->
                    color(if ((k + (time * 3).toInt()) % 2 == 0) 0xFFFFD54F else 0xFFFF4D4D)
                    val y = r.nextFloat()
                    c.drawCircle(w / 2 + (r.nextFloat() - .5f) * w * .5f * y, h * (.67f + .26f * y), 8f, p)
                }
            }
            4 -> { // gun we tolkun
                color(0xFFFFC15E); c.drawCircle(w / 2, h * (.62f + .14f * time / seconds), w * .17f, p)
                repeat(3) { n ->
                    color(longArrayOf(0xFF1E6F8F, 0xFF155A78, 0xFF0D4260)[n])
                    val base = h * (.76f + n * .07f)
                    c.drawPath(Path().apply {
                        moveTo(0f, h)
                        var x = 0f
                        while (x <= w + 20) { lineTo(x, base + sin(x / 90 + time * (2 + n)) * 18); x += 20 }
                        lineTo(w, h); close()
                    }, p)
                }
            }
            5 -> repeat(160) { // yyldyzlar
                val g = r.nextFloat() * 2 * PI.toFloat()
                val a = (r.nextFloat() + time * .35f) % 1f
                val d = a * a * max(w, h)
                color(0xFFFFFFFF); p.strokeWidth = 1 + a * 5
                c.drawLine(w / 2 + cos(g) * d, h / 2 + sin(g) * d, w / 2 + cos(g) * d * 1.08f, h / 2 + sin(g) * d * 1.08f, p)
            }
            6 -> { // neon tor
                color(0xFFFF3DA5); c.drawCircle(w / 2, h * .2f, w * .14f, p)
                color(0xFF00F0FF); p.strokeWidth = 3f
                val top = h * .7f
                repeat(9) { n -> val a = ((n + time) % 9) / 9; val y = top + (h - top) * a * a; c.drawLine(0f, y, w, y, p) }
                for (n in -6..6) c.drawLine(w / 2 + n * w * .04f, top, w / 2 + n * w * .25f, h, p)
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
