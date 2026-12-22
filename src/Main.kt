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

data class Msg(val id: Long, val text: String = "", val mine: Boolean = false, val file: File? = null, val thumb: Bitmap? = null, val progress: Float? = null)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme(darkColorScheme(primary = Accent, background = Bg, surface = Card)) { Chat() } }
    }
}

@Composable
fun Chat() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val msgs = remember { mutableStateListOf(Msg(0, "Tekst ýazyň, men ony wideo edeýin. Sazlamalar + düwmesinde.")) }
    var input by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(Style()) }
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<File?>(null) }
    val list = rememberLazyListState()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) style = style.copy(photo = uri)
    }
    val pickMusic = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) style = style.copy(music = uri, musicName = fileName(context, uri), musicStart = 0)
    }
    LaunchedEffect(msgs.size) { list.animateScrollToItem(msgs.lastIndex) }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        input = ""; busy = true
        val id = System.currentTimeMillis()
        msgs.add(Msg(id, text, true)); msgs.add(Msg(id + 1, progress = 0f))
        val slot = msgs.lastIndex
        val chosen = style
        scope.launch {
            msgs[slot] = try {
                withContext(Dispatchers.Default) {
                    val scene = Scene(text, chosen, chosen.photo?.let { loadPhoto(context, it) })
                    val file = File(context.cacheDir, "wideo_$id.mp4")
                    val music = chosen.music
                    if (music == null) encode(scene, file) { msgs[slot] = Msg(id + 1, progress = it) }
                    else {
                        val silent = File(context.cacheDir, "silent_$id.mp4")
                        try {
                            encode(scene, silent) { msgs[slot] = Msg(id + 1, progress = it * .9f) }
                            addMusic(context, silent, music, chosen.musicStart, scene.seconds, file)
                        } finally {
                            silent.delete()
                        }
                    }
                    val thumb = Bitmap.createBitmap(scene.width, scene.height, Bitmap.Config.ARGB_8888)
                    scene.draw(Canvas(thumb), scene.seconds - .1f)
                    Msg(id + 1, file = file, thumb = thumb)
                }
            } catch (e: Exception) {
                Msg(id + 1, "Wideo döredip bolmady: ${e.message}")
            }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).systemBarsPadding().imePadding()) {
        Text("▶ Tekst Wideo", Modifier.padding(16.dp, 10.dp), color = Accent, fontSize = 18.sp)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(msgs, key = { it.id }) { m ->
                Box(Modifier.fillMaxWidth(), if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Surface(color = if (m.mine) Color(0xFF44474E) else Card, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 280.dp)) {
                        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (m.progress != null) {
                                CircularProgressIndicator(progress = { m.progress })
                                Text("Döredýär… ${(m.progress * 100).toInt()}%", color = Color.White)
                            } else if (m.file != null && m.thumb != null) {
                                Image(m.thumb.asImageBitmap(), "Wideo", Modifier.heightIn(max = 260.dp))
                                Row {
                                    TextButton({ playing = m.file }) { Text("▶ Görmek") }
                                    TextButton({ save(context, m.file) }) { Text("↓ Ýüklemek") }
                                }
                            } else Text(m.text, color = Color.White)
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton({ menu = true }, Modifier.size(48.dp), shape = CircleShape) { Text("+", fontSize = 24.sp) }
            Spacer(Modifier.width(6.dp))
            TextField(input, { input = it.take(600) }, Modifier.weight(1f), placeholder = { Text("Tekst ýazyň…") }, maxLines = 4,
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
