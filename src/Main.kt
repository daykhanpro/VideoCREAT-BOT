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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.io.File
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.activity.compose.BackHandler

data class Msg(val id: Long, val text: String = "", val mine: Boolean = false, val file: File? = null, val thumb: Bitmap? = null, val progress: Float? = null, val source: String = "", val style: Style = Style(), val saved: Boolean = false)

private val suggestions = listOf("Doglan günüň gutly bolsun!", "Seni söýýärin", "Täze ýylyňyz gutly!")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = isSystemInDarkTheme()
            LaunchedEffect(dark) { enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(0), androidx.activity.SystemBarStyle.dark(0)) }
            AppTheme { Surface(color = MaterialTheme.colorScheme.background) { Chat() } }
        }
    }
}

@Composable
fun BotFace(size: Int, busy: Boolean) {
    val t by rememberInfiniteTransition(label = "bot").animateFloat(0f, 1f,
        infiniteRepeatable(tween(if (busy) 900 else 3200, easing = LinearEasing)), label = "t")
    Draw(Modifier.size(size.dp)) {
        val w = this.size.width
        val ink = Color.Black
        // yana daralan owadan sac
        val hair = Path().apply {
            moveTo(w * .14f, w * .44f)
            cubicTo(w * .08f, w * .14f, w * .38f, w * .02f, w * .62f, w * .08f)
            cubicTo(w * .72f, w * .11f, w * .84f, w * .09f, w * .94f, w * .01f)
            cubicTo(w * .93f, w * .14f, w * .87f, w * .20f, w * .80f, w * .22f)
            cubicTo(w * .90f, w * .27f, w * .92f, w * .36f, w * .88f, w * .46f)
            close()
        }
        drawPath(hair, Accent)
        drawRoundRect(Accent, Offset(w * .08f, w * .24f), Size(w * .84f, w * .72f), CornerRadius(w * .3f))
        val eye = if (t > .93f) .03f else .19f
        listOf(.34f, .66f).forEach {
            drawOval(ink, Offset(w * (it - .075f), w * (.53f - eye / 2)), Size(w * .15f, w * eye))
        }
        if (busy) {
            val open = .05f + .12f * (1f - kotlin.math.abs(2f * t - 1f))
            drawOval(ink, Offset(w * .41f, w * (.77f - open / 2)), Size(w * .18f, w * open))
        } else {
            drawArc(ink, 20f, 140f, false, Offset(w * .34f, w * .60f), Size(w * .32f, w * .22f),
                style = Stroke(w * .06f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Chat() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val msgs = remember { mutableStateListOf<Msg>() }
    var next by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var input by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(Style()) }
    var menu by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf<Msg?>(null) }
    val list = rememberLazyListState()
    var loaded by remember { mutableStateOf(false) }
    var chatId by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var chats by remember { mutableStateOf(emptyList<ChatInfo>()) }
    var more by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Msg?>(null) }
    var draft by remember { mutableStateOf(Style()) }
    val saving = remember { mutableStateListOf<Long>() }
    fun current() = if (editing != null) draft else style
    fun change(s: Style) { if (editing != null) draft = s else style = s }
    fun failed() = Toast.makeText(context, "Faýly okap bolmady", Toast.LENGTH_SHORT).show()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val copy = withContext(Dispatchers.IO) { keep(context, uri) }
            if (copy == null) failed() else change(current().copy(photo = copy))
        }
    }
    val pickMusic = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val name = fileName(context, uri)
            val copy = withContext(Dispatchers.IO) { keep(context, uri) }
            if (copy == null) failed() else change(current().copy(music = copy, musicName = name, musicStart = 0))
        }
    }
    fun show(id: Long, data: Saved?) {
        chatId = id
        msgs.clear(); msgs.addAll(data?.msgs.orEmpty())
        style = data?.style ?: Style()
        last = data?.last ?: ""
        input = ""
    }
    LaunchedEffect(Unit) {
        val (all, data) = withContext(Dispatchers.IO) {
            migrate(context)
            val all = listChats(context)
            all to all.firstOrNull()?.let { restore(context, it.id) }
        }
        chats = all
        all.firstOrNull()?.let { show(it.id, data) }
        loaded = true
    }
    val snapshot = msgs.toList()
    LaunchedEffect(loaded, busy, chatId, snapshot, style, last) {
        if (loaded && !busy) chats = withContext(Dispatchers.IO) {
            runCatching { store(context, chatId, Saved(snapshot, style, last)) }
            listChats(context)
        }
    }
    val tail = msgs.lastOrNull()
    LaunchedEffect(msgs.size, tail?.file, tail?.text) {
        if (msgs.isNotEmpty()) list.scrollToItem(msgs.lastIndex, 100_000)
    }

    fun say(text: String) { msgs.add(Msg(next++, text)) }

    suspend fun make(text: String, base: Style, auto: Boolean = true) {
        val (chosen, note) = if (auto) mood(text, base) else base to ""
        say(if (note.isEmpty()) answer(chosen) else "$note ${answer(chosen)}")
        val id = next++
        msgs.add(Msg(id, progress = 0f, style = chosen))
        val slot = msgs.lastIndex
        val file = File(videoDir(context), "wideo_$id.mp4")
        val silent = File(context.cacheDir, "silent_$id.mp4")
        try {
            msgs[slot] = withContext(Dispatchers.Default) {
                val active = coroutineContext
                val scene = Scene(text, chosen, chosen.photo?.let { loadPhoto(context, it) })
                val update = { p: Float ->
                    active.ensureActive()
                    msgs[slot] = Msg(id, progress = p, style = chosen)
                }
                val music = chosen.music
                if (music == null) encode(scene, file, update)
                else {
                    encode(scene, silent) { update(it * .9f) }
                    update(.92f)
                    addMusic(context, silent, music, chosen.musicStart, scene.seconds, file) { active.ensureActive() }
                }
                val thumb = Bitmap.createBitmap(scene.width, scene.height, Bitmap.Config.ARGB_8888)
                scene.draw(Canvas(thumb), scene.seconds - .1f)
                saveThumb(file, thumb)
                Msg(id, file = file, thumb = thumb, source = text, style = chosen)
            }
        } catch (e: CancellationException) {
            file.delete()
            msgs[slot] = Msg(id, "Wideo ýatyryldy.")
            throw e
        } catch (e: Exception) {
            msgs[slot] = Msg(id, "Wideo döredip bolmady: ${e.message}. Gaýtadan synanyşyň.")
        } finally {
            silent.delete()
        }
    }

    fun run(block: suspend () -> Unit) {
        if (busy || !loaded) return
        busy = true
        job = scope.launch { try { block() } finally { busy = false } }
    }

    var sheet by remember { mutableStateOf(false) }
    var form by remember { mutableStateOf<Prompt?>(null) }
    val drawer = rememberDrawerState(DrawerValue.Closed)

    fun send(text: String) {
        if (text.isBlank() || busy || !loaded) return
        input = ""
        msgs.add(Msg(next++, text.trim(), true))
        val found = parse(text.trim())
        if (found == null) say("Aşakdaky teklipleriň birini saýlaň ýa-da + basyp prompt açyň.")
        else {
            val (p, body) = found
            last = body
            run { make(body, p.style.copy(format = style.format, music = style.music, musicName = style.musicName, musicStart = style.musicStart), false) }
        }
        if (found == null) form = suggest(text).firstOrNull()
    }

    fun redo(m: Msg, s: Style) = run { style = s; last = m.source; make(m.source, s, false) }

    fun download(m: Msg) {
        val file = m.file ?: return
        if (m.saved || m.id in saving) return
        saving.add(m.id)
        scope.launch {
            val ok = withContext(Dispatchers.IO) { save(context, file) }
            val i = msgs.indexOfFirst { it.id == m.id }
            if (ok && i >= 0) msgs[i] = msgs[i].copy(saved = true)
            saving.remove(m.id)
            Toast.makeText(context, if (ok) "Galereýa ýüklendi" else "Ýüklenmedi. Ýadyňyzda boş ýer barmy, barlaň.", Toast.LENGTH_SHORT).show()
        }
    }

    // id == null bolsa täze söhbet açylýar, köne söhbet saklanýar
    fun open(id: Long?) {
        scope.launch { drawer.close() }
        if (id == chatId || (id == null && msgs.isEmpty())) return
        if (busy) {
            Toast.makeText(context, "Wideo taýýarlanýar, biraz garaşyň", Toast.LENGTH_SHORT).show()
            return
        }
        if (!loaded) return
        loaded = false
        val old = Saved(msgs.toList(), style, last)
        val oldId = chatId
        scope.launch {
            val data = withContext(Dispatchers.IO) {
                runCatching { store(context, oldId, old) }
                id?.let { restore(context, it) }
            }
            show(id ?: System.currentTimeMillis(), data)
            loaded = true
        }
    }

    fun remove() {
        confirm = false
        if (busy || !loaded) return
        loaded = false
        val oldId = chatId
        show(System.currentTimeMillis(), null)
        scope.launch {
            chats = withContext(Dispatchers.IO) { deleteChat(context, oldId); listChats(context) }
            loaded = true
        }
    }

    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }

    ModalNavigationDrawer(drawerState = drawer, drawerContent = {
        ModalDrawerSheet(Modifier.fillMaxWidth(.7f), drawerContainerColor = MaterialTheme.colorScheme.background) {
            Text("Wideo Bot", Modifier.padding(24.dp), style = MaterialTheme.typography.headlineMedium)
            NavigationDrawerItem({ Text("Promptlar") }, false, { sheet = true; scope.launch { drawer.close() } },
                Modifier.padding(horizontal = 8.dp), icon = { Icon(Icons.Rounded.AutoAwesome, null) })
            Text("Söhbetler", Modifier.padding(24.dp, 16.dp, 24.dp, 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            LazyColumn(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                items(chats, key = { it.id }) { c ->
                    NavigationDrawerItem({ Text(c.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }, c.id == chatId, { open(c.id) })
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.SpaceBetween) {
                FilledTonalIconButton({ menu = true; scope.launch { drawer.close() } }, Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.Settings, "Sazlamalar")
                }
                FilledIconButton({ open(null) }, Modifier.size(56.dp), colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground, contentColor = MaterialTheme.colorScheme.background)) {
                    Icon(Icons.Rounded.EditNote, "Täze söhbet")
                }
            }
        }
    }) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ scope.launch { drawer.open() } }, Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Menu, "Menýu")
                }
                Text(msgs.firstOrNull { it.mine }?.text ?: "Täze söhbet", Modifier.weight(1f).padding(horizontal = 12.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                FilledTonalIconButton({ open(null) }, Modifier.size(52.dp, 48.dp), shape = RoundedCornerShape(24.dp, 8.dp, 8.dp, 24.dp)) {
                    Icon(Icons.Rounded.EditNote, "Täze söhbet")
                }
                Spacer(Modifier.width(2.dp))
                Box {
                    FilledTonalIconButton({ more = true }, Modifier.size(52.dp, 48.dp), shape = RoundedCornerShape(8.dp, 24.dp, 24.dp, 8.dp)) {
                        Icon(Icons.Rounded.MoreVert, "Ýene")
                    }
                    DropdownMenu(more, { more = false }) {
                        DropdownMenuItem({ Text("Sazlamalar") }, { more = false; menu = true },
                            leadingIcon = { Icon(Icons.Rounded.Settings, null) })
                        DropdownMenuItem({ Text("Söhbeti pozmak") }, { more = false; confirm = true },
                            enabled = !busy && msgs.isNotEmpty(), leadingIcon = { Icon(Icons.Rounded.Delete, null) })
                    }
                }
            }
            Surface(Modifier.weight(1f).fillMaxWidth(), RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), MaterialTheme.colorScheme.surface) {
                if (msgs.isEmpty()) Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    Arrangement.Center, Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(96.dp))
                    BotFace(72, false)
                    Spacer(Modifier.height(24.dp))
                    Text("Salam! Nähili wideo edeli?", textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                } else LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(msgs, key = { it.id }) { m ->
                        Box(Modifier.fillMaxWidth(), if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                            when {
                                m.mine -> Surface(Modifier.widthIn(max = 300.dp), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(m.text, Modifier.padding(16.dp))
                                }
                                m.progress != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    BotFace(32, true)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Wideo taýýarlanýar ${(m.progress * 100).toInt()}%")
                                }
                                m.file != null && m.thumb != null -> VideoCard(m, m.id in saving, !busy, { playing = m }, { download(m) }) { draft = m.style; editing = m; menu = true }
                                else -> Text(m.text)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggest(input).forEach { p -> SuggestionChip({ form = p }, { Text(p.title) }) }
            }
            Box(Modifier.background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                Surface(Modifier.fillMaxWidth(), RoundedCornerShape(32.dp), MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton({ sheet = true }) { Icon(Icons.Rounded.Add, "Promptlar") }
                        TextField(input, { input = it.take(600) }, Modifier.weight(1f), maxLines = 5,
                            placeholder = { Text("Ýazyň…") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                        IconButton({ menu = true }) { Icon(Icons.Rounded.Tune, "Sazlamalar") }
                        FilledIconButton({ if (busy) job?.cancel() else send(input) }, enabled = busy || input.isNotBlank()) {
                            Icon(if (busy) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward, if (busy) "Ýatyrmak" else "Ibermek")
                        }
                    }
                }
            }
        }
    }

    if (sheet) PromptList({ form = it; sheet = false }) { sheet = false }
    form?.let { p -> PromptForm(p, { form = null; input = ""; send(it) }) { form = null } }

    if (menu) ModalBottomSheet(onDismissRequest = { menu = false; editing = null }, containerColor = MaterialTheme.colorScheme.surface) {
        Preview(current(), editing?.source ?: input.ifBlank { "Salam, dünýä!" })
        Settings(current(), ::change, tab, { tab = it },
            { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            { pickMusic.launch("audio/*") })
        editing?.let { m ->
            Button({ val s = draft; menu = false; editing = null; redo(m, s) }, Modifier.fillMaxWidth().padding(16.dp),
                enabled = !busy) { Text("Täzeden döretmek") }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Söhbeti pozmalymy?") },
        text = { Text("Bu söhbet we onuň wideolary pozular. Galereýa ýüklenenler galar.") },
        confirmButton = { TextButton({ remove() }) { Text("Pozmak") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Goýbolsun") } })

    playing?.let { m ->
        Dialog(onDismissRequest = { playing = null }) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton({ playing = null }, Modifier.align(Alignment.End)) { Icon(Icons.Rounded.Close, "Ýapmak") }
                    val ratio = m.thumb?.let { it.width.toFloat() / it.height } ?: 1f
                    AndroidView({ ctx ->
                        VideoView(ctx).apply {
                            setVideoPath(m.file!!.path)
                            setMediaController(MediaController(ctx))
                            setOnPreparedListener { it.isLooping = true; start() }
                        }
                    }, Modifier.heightIn(max = 520.dp).aspectRatio(ratio))
                }
            }
        }
    }
}

@Composable
fun VideoCard(m: Msg, saving: Boolean, canEdit: Boolean, play: () -> Unit, download: () -> Unit, edit: () -> Unit) {
    val thumb = m.thumb ?: return
    Column {
        Box(Modifier.heightIn(max = 320.dp).widthIn(max = 300.dp).aspectRatio(thumb.width.toFloat() / thumb.height)
            .clip(MaterialTheme.shapes.medium).clickable(onClick = play), Alignment.Center) {
            Image(thumb.asImageBitmap(), "Wideo", Modifier.fillMaxSize())
            Box(Modifier.size(56.dp).background(Color(0x99000000), CircleShape), Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, "Görmek", Modifier.size(32.dp), Color.White)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(download, enabled = !saving && !m.saved) {
                IconText(if (m.saved) Icons.Rounded.Check else Icons.Rounded.Download,
                    if (saving) "Ýüklenýär…" else if (m.saved) "Ýüklendi" else "Ýüklemek")
            }
            OutlinedButton(edit, enabled = canEdit) { IconText(Icons.Rounded.Edit, "Üýtgetmek") }
        }
    }
}

@Composable
fun Preview(s: Style, text: String) {
    val context = LocalContext.current
    val image by produceState<Bitmap?>(null, s, text) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val scene = Scene(text, s, s.photo?.let { loadPhoto(context, it) })
                val bitmap = Bitmap.createBitmap(scene.width, scene.height, Bitmap.Config.ARGB_8888)
                scene.draw(Canvas(bitmap), scene.seconds - .1f)
                bitmap
            }.getOrNull()
        }
    }
    Box(Modifier.fillMaxWidth().height(160.dp).padding(8.dp), Alignment.Center) {
        image?.let { Image(it.asImageBitmap(), "Deslapky görnüş", Modifier.fillMaxHeight().clip(MaterialTheme.shapes.medium)) }
    }
}

@Composable
fun IconText(icon: ImageVector, text: String) {
    Icon(icon, null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(text)
}

@Composable
fun Settings(s: Style, change: (Style) -> Unit, tab: Int, pickTab: (Int) -> Unit, photo: () -> Unit, music: () -> Unit) {
    TabRow(tab, containerColor = MaterialTheme.colorScheme.surface) {
        listOf("Format", "Görnüş", "Saz").forEachIndexed { i, name ->
            Tab(tab == i, { pickTab(i) }, text = { Text(name) })
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (tab) {
            0 -> {
                Chips("Ölçeg", formats.map { it.first }, s.format) { change(s.copy(format = it)) }
                Chips("Tizlik", speeds.map { it.first }, s.speed) { change(s.copy(speed = it)) }
            }
            1 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(photo) { IconText(Icons.Rounded.AddPhotoAlternate, if (s.photo == null) "Surat saýlamak" else "Suraty çalyşmak") }
                    if (s.photo != null) TextButton({ change(s.copy(photo = null)) }) { Text("Aýyrmak") }
                }
                Swatches("Arka fon: ${backs[s.back].first}", backs.map { it.first }, backs.map { listOf(Color(it.second.first), Color(it.second.second)) },
                    if (s.photo == null) s.back else -1) { change(s.copy(back = it, photo = null)) }
                Swatches("Ýazgy reňki: ${inks[s.ink].first}", inks.map { it.first }, inks.map { listOf(Color(it.second), Color(it.second)) }, s.ink) { change(s.copy(ink = it)) }
                Chips("Ýazgy ululygy", sizes.map { it.first }, s.size) { change(s.copy(size = it)) }
                Chips("Animasiýa", anims, s.anim) { change(s.copy(anim = it)) }
                Chips("Bezeg", decors, s.decor) { change(s.copy(decor = it)) }
            }
            else -> {
                OutlinedButton(music) { IconText(Icons.Rounded.MusicNote, if (s.music == null) "MP3 saýlamak" else "Sazy çalyşmak") }
                if (s.music != null) {
                    Text(s.musicName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val starts = listOf(0, 15, 30, 60)
                    Chips("Sazyň başlaýan ýeri", starts.map { "$it sek" }, starts.indexOf(s.musicStart)) { change(s.copy(musicStart = starts[it])) }
                    TextButton({ change(s.copy(music = null, musicName = "")) }) { Text("Sazy aýyrmak") }
                }
            }
        }
    }
}

@Composable
fun Chips(title: String, names: List<String>, selected: Int, pick: (Int) -> Unit) {
    Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, n -> FilterChip(selected == i, { pick(i) }, { Text(n) }) }
    }
}

@Composable
fun Swatches(title: String, names: List<String>, colors: List<List<Color>>, selected: Int, pick: (Int) -> Unit) {
    Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        colors.forEachIndexed { i, c ->
            val ring = if (selected == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(Modifier.size(48.dp).border(if (selected == i) 3.dp else 1.dp, ring, CircleShape)
                .padding(4.dp).clip(CircleShape).background(Brush.linearGradient(c))
                .selectable(selected == i, role = Role.RadioButton) { pick(i) }.semantics { contentDescription = names[i] })
        }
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

fun save(context: Context, file: File): Boolean {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TekstWideo")
    }
    var uri: Uri? = null
    return runCatching {
        uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri!!)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
    }.onFailure { uri?.let { context.contentResolver.delete(it, null, null) } }.isSuccess
}
