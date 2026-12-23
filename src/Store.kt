package com.akdepe.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// Her söhbet: filesDir/chats/<id>.json, wideolar filesDir/videos
class Saved(val msgs: List<Msg>, val style: Style, val last: String)

private val lock = Any()

class ChatInfo(val id: Long, val title: String, val time: Long)

private fun chatDir(context: Context) = File(context.filesDir, "chats").apply { mkdirs() }

private fun chatFile(context: Context, id: Long) = File(chatDir(context), "$id.json")

private fun chatFiles(context: Context) = chatDir(context).listFiles { f -> f.name.endsWith(".json") }.orEmpty()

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

fun store(context: Context, id: Long, data: Saved) = synchronized(lock) {
    if (data.msgs.isEmpty()) return@synchronized
    val list = JSONArray()
    data.msgs.filter { it.progress == null }.forEach {
        list.put(JSONObject().put("id", it.id).put("text", it.text).put("mine", it.mine)
            .put("file", it.file?.name ?: "").put("source", it.source).put("saved", it.saved).put("help", it.help)
            .put("style", it.style.json()))
    }
    val temp = File(chatDir(context), "$id.tmp")
    temp.writeText(JSONObject().put("msgs", list).put("style", data.style.json()).put("last", data.last).toString())
    temp.renameTo(chatFile(context, id))
}

fun restore(context: Context, id: Long): Saved? = runCatching {
    val root = JSONObject(chatFile(context, id).readText())
    val list = root.getJSONArray("msgs")
    val msgs = (0 until list.length()).mapNotNull { i ->
        val o = list.getJSONObject(i)
        val name = o.getString("file")
        val file = if (name.isEmpty()) null else File(videoDir(context), name)
        val thumb = file?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(thumbFile(it).path) }
        if (file != null && thumb == null) null
        else Msg(o.getLong("id"), o.getString("text"), o.getBoolean("mine"), file, thumb,
            source = o.getString("source"), style = style(o.getJSONObject("style")), saved = o.getBoolean("saved"), help = o.optBoolean("help"))
    }
    Saved(msgs, style(root.getJSONObject("style")), root.getString("last"))
}.getOrNull()

// Köne wersiýadaky ýeke söhbeti täze sanawa geçirýär
fun migrate(context: Context) = synchronized(lock) {
    val old = File(context.filesDir, "chat.json")
    if (old.exists()) old.renameTo(chatFile(context, System.currentTimeMillis()))
    Unit
}

fun listChats(context: Context): List<ChatInfo> = synchronized(lock) {
    chatFiles(context).mapNotNull { file ->
        runCatching {
            val list = JSONObject(file.readText()).getJSONArray("msgs")
            val all = (0 until list.length()).map { list.getJSONObject(it) }
            val first = all.firstOrNull { it.getBoolean("mine") }?.getString("text") ?: "Täze söhbet"
            ChatInfo(file.nameWithoutExtension.toLong(), first.replace('\n', ' '), all.maxOfOrNull { it.getLong("id") } ?: 0L)
        }.getOrNull()
    }.sortedByDescending { it.time }
}

// Diňe şu söhbedi we başga hiç ýerde ulanylmaýan faýllaryny pozýar
fun deleteChat(context: Context, id: Long) = synchronized(lock) {
    chatFile(context, id).delete()
    val used = chatFiles(context).joinToString { it.readText().replace("\\/", "/") }
    listOf("videos", "media").forEach { dir ->
        File(context.filesDir, dir).listFiles().orEmpty()
            .filter { it.name.removeSuffix(".jpg") !in used }
            .forEach { it.delete() }
    }
}
