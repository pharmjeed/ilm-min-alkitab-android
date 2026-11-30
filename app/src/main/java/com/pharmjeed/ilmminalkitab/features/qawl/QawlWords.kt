package com.pharmjeed.ilmminalkitab.features.qawl

import com.pharmjeed.ilmminalkitab.packs.QawlItem
import com.pharmjeed.ilmminalkitab.packs.QawlSeg
import com.pharmjeed.ilmminalkitab.util.Arabic

/**
 * Wording and pure helpers of «ماذا أقول؟» — port of the iOS `QawlText` (itself a port of the website's lib/qawl/view.ts).
 * Arabic letters and marks are single BMP chars, so UTF-16 indexing is safe.
 */
object QawlWords {
    const val title = "ماذا أقول؟"
    const val lead = "الأقوال التي أرشدنا الله ورسوله ﷺ إلى قولها، مرتّبة من شعورك وحالك إلى ما تقول."

    val sayings = Arabic.CountForms("قول واحد", "قولان", "أقوال", "قولًا")
    val categories = Arabic.CountForms("تصنيف واحد", "تصنيفان", "تصنيفات", "تصنيفًا")

    fun count(n: Int, f: Arabic.CountForms): String = Arabic.count(n, f)

    /** JavaScript `\s` (what the website's regexes and `trim()` treat as space). */
    fun isSpace(c: Char): Boolean = when (c.code) {
        in 0x09..0x0D, 0x20, 0xA0, 0x1680, in 0x2000..0x200A, 0x2028, 0x2029, 0x202F, 0x205F, 0x3000, 0xFEFF -> true
        else -> false
    }

    /** JavaScript `String.prototype.trim()`. */
    fun trim(s: String): String {
        var lo = 0
        var hi = s.length
        while (lo < hi && isSpace(s[lo])) lo++
        while (hi > lo && isSpace(s[hi - 1])) hi--
        return s.substring(lo, hi)
    }

    /** «القرآن الكريم · البقرة 249» / «صحيح مسلم (2705) · مسلم — صحيح», without repeats. */
    fun sourceLine(it: QawlItem): String {
        val parts = listOfNotNull(if (it.isQuran) "القرآن الكريم" else null, it.ref, it.grade).filter { p -> trim(p).isNotEmpty() }
        return parts.distinct().joinToString(" · ")
    }

    private class Seg(var t: String, val saying: Boolean)

    /**
     * The marked saying widened to whole words (lib/qawl/view.ts wordAlignedSegs): the workbook sometimes ends (or
     * starts) the red run inside a word. Characters of the cut word are moved from the neighbouring plain segments
     * into the marked one, so nothing is added or removed — only the marking moves.
     */
    fun wordAlignedSegs(segs: List<QawlSeg>): List<QawlSeg> {
        val out = segs.map { Seg(it.text, it is QawlSeg.Saying) }
        for (i in out.indices) {
            if (!out[i].saying) continue
            if (i > 0 && !out[i - 1].saying) {
                val prev = out[i - 1].t
                val cur = out[i].t
                if (prev.isNotEmpty() && !isSpace(prev.last()) && cur.isNotEmpty() && !isSpace(cur.first())) {
                    var k = prev.length
                    while (k > 0 && !isSpace(prev[k - 1])) k--
                    out[i].t = prev.substring(k) + cur
                    out[i - 1].t = prev.substring(0, k)
                }
            }
            if (i + 1 < out.size && !out[i + 1].saying) {
                val next = out[i + 1].t
                val cur = out[i].t
                if (next.isNotEmpty() && !isSpace(next.first()) && cur.isNotEmpty() && !isSpace(cur.last())) {
                    var k = 0
                    while (k < next.length && !isSpace(next[k])) k++
                    // an ayah number «(250)» glued to the text is not part of the word
                    val word = stripAyahNumber(next.substring(0, k))
                    out[i + 1].t = next.substring(word.length)
                    out[i].t = cur + word
                }
            }
        }
        return out.filter { it.t.isNotEmpty() }.map { if (it.saying) QawlSeg.Saying(it.t) else QawlSeg.Plain(it.t) }
    }

    private val ayahNumber = Regex("\\([0-9]+\\)$")

    /** `word.replace(/\(\d+\)$/, "")` (ASCII digits, as JavaScript's `\d`). */
    private fun stripAyahNumber(w: String): String = w.replace(ayahNumber, "")

    /** The words shown on a card: Quran rows show the marked part of the ayah (word-aligned), else «القول». */
    fun cardSaying(it: QawlItem): String {
        val text = it.text
        if (!it.isQuran || text == null) return it.say
        val marked = wordAlignedSegs(text).filterIsInstance<QawlSeg.Saying>()
        return if (marked.isEmpty()) it.say else marked.joinToString(" … ") { s -> trim(s.text) }
    }

    /** The saying as a card or the page title shows it: Quran between ﴿ ﴾. */
    fun shown(it: QawlItem): String = if (it.isQuran) "﴿${cardSaying(it)}﴾" else "«${it.say}»"

    /** A guide line is a heading when it is short and is not a bullet / numbered line (app/qawl/method/page.tsx). */
    fun isHeading(t: String): Boolean {
        if (t.length > 40) return false
        val f = t.firstOrNull() ?: return true
        return !(f == '•' || f.code in 0x30..0x39 || f.code in 0x661..0x669)
    }

    /** The source rows of a saying, empty ones left out. */
    fun sourceRows(it: QawlItem): List<Pair<String, String>> {
        val ref = if (it.isQuran) it.ref?.takeIf { r -> r.isNotEmpty() }?.let { r -> "سورة $r" } else it.ref
        val rows = listOf(
            "المرجع" to ref,
            "القائل / الراوي" to it.by,
            "المحدّث والحكم" to it.grade,
            "نوع الإرشاد" to it.kind,
            "دلالة النص" to it.dalala,
            "المراجعة" to it.review,
        )
        return rows.mapNotNull { (k, v) -> if (v.isNullOrEmpty()) null else k to v }
    }

    /** A forbidden saying («نهي عن قول») has a consequence, not a fruit. */
    fun isForbidden(it: QawlItem): Boolean = it.kind?.startsWith("نهي") ?: false
}
