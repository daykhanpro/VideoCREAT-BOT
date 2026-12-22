package tm.oraz.tekstwideo

private val triggers = setOf("bolsun", "et", "edi", "çalyş", "goý", "aýyr")

// Gysga buýruk bolsa sazlamany üýtgedýär, ýogsa null (ýagny wideo teksti)
fun command(text: String, old: Style): Style? {
    val t = text.lowercase()
    val words = t.split(Regex("[\\s,.!?]+")).filter { it.isNotEmpty() }
    if (words.size > 7 || words.none { it in triggers }) return null
    var s = old
    fun has(vararg k: String) = k.any { key -> words.any { it.startsWith(key) } }
    formats.forEachIndexed { i, f -> if (f.first in words) s = s.copy(format = i) }
    backs.forEachIndexed { i, b -> if (b.first.lowercase() in t) s = s.copy(back = i, photo = null) }
    inks.forEachIndexed { i, c -> if (c.first.lowercase() in words) s = s.copy(ink = i) }
    listOf("maşynka" to 1, "ulal" to 2, "aşak" to 3, "bök" to 4).forEach { if (has(it.first)) s = s.copy(anim = it.second) }
    listOf("köpürjik" to 1, "ýüre" to 2, "ýyldyz" to 3).forEach { if (has(it.first)) s = s.copy(decor = it.second) }
    if ("gar" in words) s = s.copy(decor = 4)
    if (has("uly")) s = s.copy(size = 2)
    if (has("kiçi")) s = s.copy(size = 0)
    if (has("çalt")) s = s.copy(speed = 2)
    if (has("haýal")) s = s.copy(speed = 0)
    if ("aýyr" in words) {
        if (has("saz")) s = s.copy(music = null, musicName = "")
        if (has("surat")) s = s.copy(photo = null)
        if (has("bezeg")) s = s.copy(decor = 0)
    }
    return if (s == old) null else s
}

// Tekstiň manysyna görä stil (diňe ulanyjy üýtgetmedik bolsa)
fun mood(text: String, s: Style): Pair<Style, String> {
    val t = text.lowercase()
    fun has(vararg k: String) = k.any { it in t }
    val found = when {
        has("täze ýyl", "gyş") -> Triple(0, 4, "Gyş duýgusyny goşýaryn ❄")
        has("doglan", "gutla", "baýram", "toý") -> Triple(5, 3, "Baýramçylyk stilini saýladym 🎉")
        has("söý", "ýürek") -> Triple(7, 2, "Ýürejikli stil saýladym ❤")
        else -> null
    }
    if (found == null || s.back != Style().back || s.decor != Style().decor) return s to ""
    return s.copy(back = found.first, decor = found.second) to found.third
}

fun answer(s: Style): String {
    val start = listOf("Bolýar!", "Düşündim!", "Ajaýyp!", "Häzir edýän!").random()
    val back = if (s.photo != null) "öz suratyňyz" else "“${backs[s.back].first}” fony"
    val music = if (s.music != null) ", sazly" else ""
    return "$start ${formats[s.format].first}, $back$music wideo taýýarlaýaryn."
}
