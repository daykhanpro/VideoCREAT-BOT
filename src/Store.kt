package tm.oraz.tekstwideo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// Söhbet taryhy: filesDir/chat.json, wideolar filesDir/videos
class Saved(val msgs: List<Msg>, val style: Style, val last: String)

private val lock = Any()

fun videoDir(context: Context) = File(context.filesDir, "videos").apply { mkdirs() }

private fun thumbFile(video: File) = File(video.path + ".jpg")

fun saveThumb(video: File, thumb: Bitmap) {
    thumbFile(video).outputStream().use { thumb.compress(Bitmap.CompressFormat.JPEG, 85, it) }
}

// Saýlanan surat/sazyň nusgasy: programma täzeden açylanda hem okalýar
fun keep(context: Context, uri: Uri): Uri? = runCatching {
    val dir = File(context.filesDir, "media").apply { mkdirs() }
    val file = File(dir, "m_${System.currentTimeMillis()}")
    context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
    Uri.fromFile(file)
}.getOrNull()

private fun Style.json() = JSONObject()
    .put("format", format).put("anim", anim).put("back", back).put("decor", decor)
    .put("ink", ink).put("size", size).put("speed", speed)
    .put("photo", photo?.toString() ?: "").put("music", music?.toString() ?: "")
    .put("fx", fx).put("musicName", musicName).put("musicStart", musicStart)

private fun style(o: JSONObject) = Style(
    o.getInt("format"), o.getInt("anim"), o.getInt("back"), o.getInt("decor"),
    o.getInt("ink"), o.getInt("size"), o.getInt("speed"),
    o.getString("photo").takeIf { it.isNotEmpty() }?.let(Uri::parse),
    o.getString("music").takeIf { it.isNotEmpty() }?.let(Uri::parse),
    o.getString("musicName"), o.getInt("musicStart"), o.optInt("fx"))

fun store(context: Context, data: Saved) = synchronized(lock) {
    val list = JSONArray()
    data.msgs.filter { it.progress == null }.forEach {
        list.put(JSONObject().put("id", it.id).put("text", it.text).put("mine", it.mine)
            .put("file", it.file?.name ?: "").put("source", it.source).put("saved", it.saved)
            .put("style", it.style.json()))
    }
    val temp = File(context.filesDir, "chat.tmp")
    temp.writeText(JSONObject().put("msgs", list).put("style", data.style.json()).put("last", data.last).toString())
    temp.renameTo(File(context.filesDir, "chat.json"))
}

fun restore(context: Context): Saved? = runCatching {
    val root = JSONObject(File(context.filesDir, "chat.json").readText())
    val list = root.getJSONArray("msgs")
    val msgs = (0 until list.length()).mapNotNull { i ->
        val o = list.getJSONObject(i)
        val name = o.getString("file")
        val file = if (name.isEmpty()) null else File(videoDir(context), name)
        val thumb = file?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(thumbFile(it).path) }
        if (file != null && thumb == null) null
        else Msg(o.getLong("id"), o.getString("text"), o.getBoolean("mine"), file, thumb,
            source = o.getString("source"), style = style(o.getJSONObject("style")), saved = o.getBoolean("saved"))
    }
    Saved(msgs, style(root.getJSONObject("style")), root.getString("last"))
}.getOrNull()

fun clearStore(context: Context) = synchronized(lock) {
    File(context.filesDir, "chat.json").delete()
    File(context.filesDir, "videos").deleteRecursively()
    File(context.filesDir, "media").deleteRecursively()
}
