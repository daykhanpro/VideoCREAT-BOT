package com.akdepe.ai

import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.io.File

// Wideony başga programmalara diňe okamak üçin berýär
class Files : ContentProvider() {
    private fun file(uri: Uri) = File(videoDir(context!!), uri.lastPathSegment!!.substringAfterLast('/'))
    override fun onCreate() = true
    override fun getType(uri: Uri) = "video/mp4"
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor {
        val f = file(uri)
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns).apply {
            addRow(columns.map {
                when (it) {
                    OpenableColumns.DISPLAY_NAME -> f.name
                    OpenableColumns.SIZE -> f.length()
                    else -> null
                }
            }.toTypedArray())
        }
    }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}

fun share(context: Context, file: File) {
    val uri = Uri.parse("content://${context.packageName}.files/${file.name}")
    val send = Intent(Intent.ACTION_SEND).setType("video/mp4")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, uri)
    context.startActivity(Intent.createChooser(send, "Paýlaşmak"))
}

// Ýumşak gara-çal tegelek düwme
@Composable
fun RoundIcon(icon: ImageVector, label: String, enabled: Boolean = true, size: Int = 40, onClick: () -> Unit) {
    FilledIconButton(onClick, Modifier.size(size.dp), enabled = enabled, shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = Color(0xFF2E2E2E), contentColor = Color(0xFFECECEC),
            disabledContainerColor = Color(0xFF222222), disabledContentColor = Color(0xFF707070))) {
        Icon(icon, label, Modifier.size(if (size < 30) 15.dp else (size / 2).dp))
    }
}

private fun clock(ms: Int) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun Player(file: File, saved: Boolean, saving: Boolean, download: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    var view by remember { mutableStateOf<VideoView?>(null) }
    var media by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var length by remember { mutableIntStateOf(0) }
    fun toggle() { view?.let { if (it.isPlaying) it.pause() else it.start() } }

    LaunchedEffect(view) {
        while (true) {
            view?.let {
                playing = it.isPlaying
                if (length > 0) position = it.currentPosition
            }
            delay(100)
        }
    }

    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0B)).padding(16.dp)) {
            RoundIcon(Icons.Rounded.Close, "Ýapmak", onClick = close)
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), Alignment.Center) {
                AndroidView({ ctx ->
                    VideoView(ctx).apply {
                        setVideoPath(file.path)
                        setOnPreparedListener {
                            media = it
                            length = it.duration
                            it.isLooping = true
                            val volume = if (muted) 0f else 1f
                            it.setVolume(volume, volume)
                            if (position > 0) seekTo(position)
                            start()
                        }
                        view = this
                    }
                }, onRelease = { it.stopPlayback(); media = null })
                Box(Modifier.matchParentSize().clickable { toggle() })
            }
            Slider(position.toFloat(), { position = it.toInt(); view?.seekTo(it.toInt()) },
                valueRange = 0f..length.coerceAtLeast(1).toFloat())
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(clock(position), color = Color(0xFF9E9E9E))
                Text(clock(length), color = Color(0xFF9E9E9E))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceEvenly) {
                RoundIcon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, "Ses") {
                    muted = !muted
                    val volume = if (muted) 0f else 1f
                    media?.setVolume(volume, volume)
                }
                RoundIcon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Oýnatmak") { toggle() }
                RoundIcon(if (saved) Icons.Rounded.Check else Icons.Rounded.Download, "Ýüklemek", !saved && !saving, onClick = download)
                RoundIcon(Icons.Rounded.Share, "Paýlaşmak") { share(context, file) }
            }
        }
    }
}
