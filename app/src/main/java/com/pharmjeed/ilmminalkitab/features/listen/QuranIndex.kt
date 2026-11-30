package com.pharmjeed.ilmminalkitab.features.listen

import com.pharmjeed.ilmminalkitab.IlmApplication
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Which ayah a quote between ﴿ ﴾ inside an explanation is, so the player recites it instead of the phone's voice
 * reading the Quran. `assets/quran/quran-plain.json`: every ayah without diacritics, alef / ya / ta marbuta unified —
 * only used to find a quote, never shown. Identical to the iOS `QuranIndex`.
 */
object QuranIndex {
    @Serializable
    private class QuranFile(val surahs: List<List<String>> = emptyList())

    class Hit(val surah: Int, val from: Int, val to: Int)

    private val lock = Any()
    private var loaded: List<List<String>>? = null

    private fun surahs(): List<List<String>> = synchronized(lock) {
        loaded?.let { return it }
        val list = runCatching {
            val text = IlmApplication.context.assets.open("quran/quran-plain.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString(QuranFile.serializer(), text).surahs
        }.getOrDefault(emptyList())
        loaded = list
        list
    }

    /** The ayah (or the few ayat) a quote comes from; null when it cannot be told — then the quote is not read. */
    fun find(quote: String): Hit? {
        val words = normalize(quote).split(' ').filter { it.isNotEmpty() }
        if (words.size < 2) return null
        val whole = words.joinToString(" ")
        val head = words.take(4).joinToString(" ")
        val tail = words.takeLast(4).joinToString(" ")
        val all = surahs()
        for ((si, ayat) in all.withIndex()) {
            for ((ai, text) in ayat.withIndex()) {
                if (!text.contains(head)) continue
                if (text.contains(whole)) return Hit(si + 1, ai + 1, ai + 1)
                // a quote over several ayat: its end within the next few
                for (bi in (ai + 1) until minOf(ayat.size, ai + 10)) {
                    if (ayat[bi].contains(tail)) return Hit(si + 1, ai + 1, bi + 1)
                }
            }
        }
        return null
    }

    /** The same rule as the file's (made from the platform's data/quran.json). */
    fun normalize(s: String): String {
        val out = StringBuilder(s.length)
        for (ch in s) {
            val v = ch.code
            if (v in 0x0610..0x061A || v in 0x064B..0x065F || v == 0x0670 || v in 0x06D6..0x06ED || v == 0x0640) continue
            when (v) {
                0x0623, 0x0625, 0x0622, 0x0671 -> out.append('ا') // alef forms -> alef
                0x0649 -> out.append('ي') // alef maqsura -> ya
                0x0629 -> out.append('ه') // ta marbuta -> ha
                0x0624 -> out.append('و') // waw with hamza -> waw
                0x0626 -> out.append('ي') // ya with hamza -> ya
                in 0x0621..0x064A -> out.append(ch)
                else -> out.append(' ')
            }
        }
        return out.toString().split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    }
}
