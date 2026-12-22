@file:OptIn(ExperimentalMaterial3Api::class)
package tm.oraz.tekstwideo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class Prompt(val cmd: String, val title: String, val keys: List<String>, val about: String,
    val fields: List<String>, val style: Style) {
    fun line(v: List<String>) = "/$cmd " + v.joinToString(" | ")
}

val prompts = listOf(
    Prompt("doglanguni", "Doglan gün", listOf("dogl", "yas"), "Gije asmanda feýerwerk atylýar, ýazgy bökup çykýar",
        listOf("Ady", "Gutlag"), Style(back = 0, anim = 4, ink = 1, decor = 0, fx = 1)),
    Prompt("soygi", "Söýgi", listOf("soy", "söý", "yurek", "ýürek"), "Uly ýürek urup durýar, kiçi ýürekler dargaýar",
        listOf("Tekst", "Ady"), Style(back = 7, anim = 0, decor = 0, fx = 2)),
    Prompt("tazeyyl", "Täze ýyl", listOf("yyl", "ýyl", "gys", "gyş", "arca", "arça"), "Gar ýagýar, arçanyň çyralary ýanyp-sönýär",
        listOf("Ýyl", "Gutlag"), Style(back = 0, anim = 2, decor = 4, fx = 3)),
    Prompt("deniz", "Deňiz", listOf("deniz", "deňiz", "dync", "dynç", "tomus"), "Gün batýar, tolkunlar ýaýkanýar",
        listOf("Tekst"), Style(back = 1, anim = 3, decor = 0, fx = 4)),
    Prompt("kosmos", "Kosmos", listOf("kosmos", "asman", "arzuw", "ustun", "üstün"), "Ýyldyzlar merkezden üstüňe uçup gelýär",
        listOf("Tekst"), Style(back = 6, anim = 1, ink = 2, decor = 0, fx = 5)),
    Prompt("neon", "Neon", listOf("neon", "toy", "bayram", "baýram", "oyun", "oýun"), "Neon tory öňe süýşýär, retro gün parlaýar",
        listOf("Sözbaşy", "Tekst"), Style(back = 4, anim = 2, ink = 2, decor = 0, fx = 6)))

fun suggest(text: String): List<Prompt> {
    val t = text.lowercase().trim()
    if (t.isEmpty()) return emptyList()
    return prompts.filter { p -> p.keys.any { it in t } || (t.startsWith("/") && p.cmd.startsWith(t.drop(1).substringBefore(' '))) }
}

// "/buyruk tekst | tekst" -> prompt we setirler
fun parse(text: String): Pair<Prompt, String>? {
    if (!text.startsWith("/")) return null
    val p = prompts.find { it.cmd == text.drop(1).substringBefore(' ').lowercase() } ?: return null
    val body = text.substringAfter(' ', "").split('|').map { it.trim() }.filter { it.isNotEmpty() }
    return if (body.isEmpty()) null else p to body.joinToString("\n")
}

private fun copyText(c: Context, s: String) {
    c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("prompt", s))
    Toast.makeText(c, "Nusgalandy", Toast.LENGTH_SHORT).show()
}

private fun saved(c: Context, p: Prompt): List<String> {
    val prefs = c.getSharedPreferences("texts", Context.MODE_PRIVATE)
    return p.fields.indices.map { prefs.getString("${p.cmd}_$it", "")!! }
}

@Composable
fun PromptList(pick: (Prompt) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = close) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(prompts) { p ->
                Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${p.title}  /${p.cmd}", style = MaterialTheme.typography.titleMedium)
                        Text(p.about, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({ pick(p) }) { Text("Ulanmak") }
                            TextButton({
                                val v = saved(context, p)
                                copyText(context, p.line(p.fields.mapIndexed { i, f -> v[i].ifBlank { f } }))
                            }) { Text("Nusgalamak") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PromptForm(p: Prompt, make: (String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val values = remember(p) { mutableStateListOf<String>().apply { addAll(saved(context, p)) } }
    AlertDialog(onDismissRequest = close,
        title = { Text(p.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.about)
                p.fields.forEachIndexed { i, f ->
                    OutlinedTextField(values[i], { values[i] = it.replace("|", "").take(120) }, label = { Text(f) })
                }
                TextButton({
                    val e = context.getSharedPreferences("texts", Context.MODE_PRIVATE).edit()
                    values.forEachIndexed { i, v -> e.putString("${p.cmd}_$i", v) }
                    e.apply()
                    Toast.makeText(context, "Ýatda saklandy", Toast.LENGTH_SHORT).show()
                }) { Text("Tekstleri saklamak") }
            }
        },
        confirmButton = { Button({ make(p.line(values)) }, enabled = values.any { it.isNotBlank() }) { Text("Wideo etmek") } },
        dismissButton = { TextButton(close) { Text("Ýapmak") } })
}
