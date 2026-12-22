@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
package tm.oraz.tekstwideo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.os.Bundle
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Canvas as Draw
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.*
import java.io.File

private val Bg = Color(0xFF232427)
private val Card = Color(0xFF2E3034)
private val Accent = Color(0xFFFF8A3D)

data class Msg(val id: Long, val text: String = "", val mine: Boolean = false, val file: File? = null, val thumb: Bitmap? = null, val progress: Float? = null, val source: String = "", val style: Style = Style())

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme(darkColorScheme(primary = Accent, background = Bg, surface = Card)) { Chat() } }
    }
}

@Composable
fun BotFace(size: Int, busy: Boolean) {
    val t by rememberInfiniteTransition(label = "bot").animateFloat(0f, 1f,
        infiniteRepeatable(tween(if (busy) 900 else 3200, easing = LinearEasing)), label = "t")
    Draw(Modifier.size(size.dp)) {
        val w = this.size.width
        drawCircle(Color(0xFF5FD3C4), w * (if (busy) .06f + .05f * t else .07f), Offset(w / 2, w * .1f))
        drawRoundRect(Accent, Offset(w * .08f, w * .18f), Size(w * .84f, w * .74f), CornerRadius(w * .3f))
        val eye = if (t > .93f) .03f else .2f
        val look = if (busy) (if (t < .5f) t - .25f else .75f - t) * .2f else 0f
        listOf(.34f, .66f).forEach {
            drawOval(Color(0xFF232427), Offset(w * (it - .08f + look), w * (.53f - eye / 2)), Size(w * .16f, w * eye))
        }
    }
}

@Composable
fun Dots() {
    val t by rememberInfiniteTransition(label = "dots").animateFloat(0f, 3f,
        infiniteRepeatable(tween(900, easing = LinearEasing)), label = "d")
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { Box(Modifier.offset(y = if (t.toInt() == it) (-4).dp else 0.dp).size(8.dp).background(Accent, CircleShape)) }
    }
}

@Composable
fun Typed(text: String, done: Boolean, finish: () -> Unit) {
    var n by remember(text) { mutableIntStateOf(if (done) text.length else 0) }
    LaunchedEffect(text) {
        while (n < text.length) { delay(18); n++ }
        finish()
    }
    Text(text.take(n), color = Color.White, fontSize = 15.sp)
}

@Composable
fun Chat() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val msgs = remember { mutableStateListOf(Msg(0, "Salam! Men wideo kömekçiňiz. Tekst ýazyň, wideo edeýin. “1:1 bolsun” ýa-da “ýazgyny sary et” diýip hem bilersiňiz.")) }
    val typed = remember { mutableSetOf<Long>() }
    var next by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var input by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(Style()) }
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf<File?>(null) }
    val list = rememberLazyListState()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) style = style.copy(photo = uri)
    }
    val pickMusic = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) style = style.copy(music = uri, musicName = fileName(context, uri), musicStart = 0)
    }
    LaunchedEffect(msgs.size) { list.animateScrollToItem(msgs.lastIndex) }

    suspend fun say(text: String) {
        val id = next++
        msgs.add(Msg(id))
        delay(700)
        msgs[msgs.lastIndex] = Msg(id, text)
        delay(text.length * 18L + 250)
    }

    suspend fun make(text: String, base: Style) {
        val (chosen, note) = mood(text, base)
        say(if (note.isEmpty()) answer(chosen) else "$note ${answer(chosen)}")
        val id = next++
        msgs.add(Msg(id, progress = 0f, style = chosen))
        val slot = msgs.lastIndex
        msgs[slot] = try {
            withContext(Dispatchers.Default) {
                val scene = Scene(text, chosen, chosen.photo?.let { loadPhoto(context, it) })
                val file = File(context.cacheDir, "wideo_$id.mp4")
                val update = { p: Float -> msgs[slot] = Msg(id, progress = p, style = chosen) }
                val music = chosen.music
                if (music == null) encode(scene, file, update)
                else {
                    val silent = File(context.cacheDir, "silent_$id.mp4")
                    try {
                        encode(scene, silent) { update(it * .9f) }
                        update(.92f)
                        addMusic(context, silent, music, chosen.musicStart, scene.seconds, file)
                    } finally {
                        silent.delete()
                    }
                }
                val thumb = Bitmap.createBitmap(scene.width, scene.height, Bitmap.Config.ARGB_8888)
                scene.draw(Canvas(thumb), scene.seconds - .1f)
                Msg(id, file = file, thumb = thumb, source = text, style = chosen)
            }
        } catch (e: Exception) {
            Msg(id, "Gynansam-da, wideo döredip bolmady: ${e.message}")
        }
    }

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { try { block() } finally { busy = false } }
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        input = ""
        msgs.add(Msg(next++, text, true))
        val changed = command(text, style)
        run {
            if (changed != null) {
                style = changed
                if (last.isEmpty()) say("Sazlamany üýtgetdim. Indi wideo tekstini ýazyň.") else make(last, changed)
            } else {
                last = text
                make(text, style)
            }
        }
    }

    fun redo(m: Msg, s: Style) = run { style = s; last = m.source; make(m.source, s) }

    Column(Modifier.fillMaxSize().background(Bg).systemBarsPadding().imePadding()) {
        Surface(color = Card, shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                BotFace(40, busy)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Wideo Bot", color = Color.White, fontSize = 17.sp)
                    Text(if (busy) "işleýär…" else "taýýar • internetsiz", color = Color(0xFF5FD3C4), fontSize = 12.sp)
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(msgs, key = { it.id }) { m ->
                Box(Modifier.fillMaxWidth(), if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    val shape = if (m.mine) RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
                    Surface(color = if (m.mine) Color(0xFF4A3A30) else Card, shape = shape, modifier = Modifier.widthIn(max = 290.dp)) {
                        Column(Modifier.padding(14.dp, 11.dp)) {
                            if (m.progress != null) {
                                val step = when {
                                    m.progress < .05f -> "Tekst okalýar"
                                    m.progress >= .9f && m.style.music != null -> "Saz goşulýar"
                                    else -> "Kadrlar çyzylýar"
                                }
                                Text("$step… ${(m.progress * 100).toInt()}%", color = Color.White, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(progress = { m.progress }, modifier = Modifier.width(200.dp))
                            } else if (m.file != null && m.thumb != null) {
                                Image(m.thumb.asImageBitmap(), "Wideo", Modifier.heightIn(max = 260.dp))
                                Row {
                                    TextButton({ playing = m.file }) { Text("▶ Görmek") }
                                    TextButton({ save(context, m.file) }) { Text("↓ Ýüklemek") }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val s = m.style
                                    AssistChip({ redo(m, s.copy(back = (s.back + 1) % backs.size, photo = null)) }, { Text("Fony çalyş") })
                                    AssistChip({ redo(m, s.copy(anim = (s.anim + 1) % anims.size)) }, { Text("Başga animasiýa") })
                                    AssistChip({ redo(m, s.copy(speed = 2)) }, { Text("Has çalt") })
                                }
                            } else if (m.mine) Text(m.text, color = Color.White, fontSize = 15.sp)
                            else if (m.text.isEmpty()) Dots()
                            else Typed(m.text, m.id in typed) { typed.add(m.id) }
                        }
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Doglan günüň gutly bolsun!", "Seni söýýärin", "Täze ýylyňyz gutly!").forEach {
                SuggestionChip({ input = it }, { Text(it, fontSize = 12.sp) })
            }
        }
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton({ menu = true }, Modifier.size(48.dp), shape = CircleShape) { Text("+", fontSize = 24.sp) }
            Spacer(Modifier.width(6.dp))
            TextField(input, { input = it.take(600) }, Modifier.weight(1f), placeholder = { Text("Tekst ýa-da buýruk…") }, maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(focusedContainerColor = Card, unfocusedContainerColor = Card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            Spacer(Modifier.width(6.dp))
            FilledIconButton(::send, Modifier.size(48.dp), enabled = !busy) { Text("➤", fontSize = 18.sp) }
        }
    }

    if (menu) ModalBottomSheet(onDismissRequest = { menu = false }, containerColor = Card) {
        Settings(style, { style = it },
            { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            { pickMusic.launch("audio/*") })
    }

    playing?.let { file ->
        Dialog(onDismissRequest = { playing = null }) {
            AndroidView({ ctx ->
                VideoView(ctx).apply {
                    setVideoPath(file.path)
                    setMediaController(MediaController(ctx))
                    setOnPreparedListener { it.isLooping = true; start() }
                }
            }, Modifier.fillMaxWidth().heightIn(max = 560.dp))
        }
    }
}

@Composable
fun Settings(s: Style, change: (Style) -> Unit, photo: () -> Unit, music: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    TabRow(tab, containerColor = Card) {
        listOf("Format", "Animasiýa", "Fon", "Ýazgy", "Saz").forEachIndexed { i, name ->
            Tab(tab == i, { tab = i }, text = { Text(name, fontSize = 12.sp, maxLines = 1) })
        }
    }
    Column(Modifier.fillMaxWidth().height(300.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
        when (tab) {
            0 -> Chips("Ölçeg", formats.map { it.first }, s.format) { change(s.copy(format = it)) }
            1 -> {
                Chips("Tekst animasiýasy", anims, s.anim) { change(s.copy(anim = it)) }
                Chips("Tizlik", speeds.map { it.first }, s.speed) { change(s.copy(speed = it)) }
            }
            2 -> {
                Row {
                    Button(photo) { Text(if (s.photo == null) "Galereýadan surat" else "Suraty çalyş") }
                    if (s.photo != null) TextButton({ change(s.copy(photo = null)) }) { Text("Aýyr") }
                }
                Chips("Arka fon", backs.map { it.first }, s.back) { change(s.copy(back = it)) }
                Chips("Bezeg", decors, s.decor) { change(s.copy(decor = it)) }
            }
            4 -> {
                Button(music) { Text(if (s.music == null) "MP3 saýla" else "Sazy çalyş") }
                if (s.music != null) {
                    Text(s.musicName, color = Color.White, maxLines = 2)
                    val starts = listOf(0, 15, 30, 60)
                    Chips("Sazyň başlaýan ýeri", starts.map { "$it sek" }, starts.indexOf(s.musicStart)) { change(s.copy(musicStart = starts[it])) }
                    TextButton({ change(s.copy(music = null, musicName = "")) }) { Text("Sazy aýyr") }
                }
            }
            else -> {
                Chips("Reňk", inks.map { it.first }, s.ink) { change(s.copy(ink = it)) }
                Chips("Ululyk", sizes.map { it.first }, s.size) { change(s.copy(size = it)) }
            }
        }
    }
}

@Composable
fun Chips(title: String, names: List<String>, selected: Int, pick: (Int) -> Unit) {
    Text(title, color = Accent, fontSize = 13.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, n -> FilterChip(selected == i, { pick(i) }, { Text(n) }) }
    }
}

private fun fileName(context: Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: "Saz"

private fun loadPhoto(context: Context, uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val side = maxOf(info.size.width, info.size.height)
        if (side > 1600) decoder.setTargetSize(info.size.width * 1600 / side, info.size.height * 1600 / side)
    }

fun save(context: Context, file: File) {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TekstWideo")
    }
    val ok = runCatching {
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
    }.isSuccess
    Toast.makeText(context, if (ok) "Galereýa ýüklendi" else "Ýüklenmedi", Toast.LENGTH_SHORT).show()
}
