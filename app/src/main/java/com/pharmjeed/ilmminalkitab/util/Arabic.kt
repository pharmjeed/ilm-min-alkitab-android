package com.pharmjeed.ilmminalkitab.util

/**
 * Ports of the website's Arabic helpers (lib/arabic/*), identical to the iOS `Arabic.swift`.
 * Arabic letters and marks are single BMP chars, so UTF-16 indexing is safe here.
 */
object Arabic {
    /** التشكيل + التطويل: U+0610–061A, U+064B–065F, U+0670, U+06D6–06ED, U+0640. */
    fun isTashkeel(c: Char): Boolean = when (c.code) {
        in 0x610..0x61A, in 0x64B..0x65F, 0x670, in 0x6D6..0x6ED, 0x640 -> true
        else -> false
    }

    /** Python `\s`. */
    fun isSpace(c: Char): Boolean = when (c.code) {
        in 0x09..0x0D, in 0x1C..0x20, 0x85, 0xA0, 0x1680, in 0x2000..0x200A, 0x2028, 0x2029, 0x202F, 0x205F, 0x3000 -> true
        else -> false
    }

    fun fold(c: Char): Char = when (c.code) {
        0x625, 0x623, 0x622, 0x671 -> 'ا' // إ أ آ ٱ → ا
        0x649 -> 'ي' // ى → ي
        0x629 -> 'ه' // ة → ه
        0x624 -> 'و' // ؤ → و
        0x626 -> 'ي' // ئ → ي
        else -> c
    }

    /** تطبيع عربي للمطابقة والبحث (identical to the website's normalize()). */
    fun normalize(input: String): String {
        val out = StringBuilder(input.length)
        var started = false
        var pendingSpace = false
        for (c in input) {
            if (isTashkeel(c)) continue
            if (isSpace(c)) {
                if (started) pendingSpace = true
                continue
            }
            if (pendingSpace) { out.append(' '); pendingSpace = false }
            started = true
            out.append(fold(c))
        }
        return out.toString()
    }

    private val stop = setOf("الله", "هو", "ذو", "ذي", "ذا", "رب", "لا", "الا", "في", "من", "عن", "ما", "ان", "و")

    /** Candidate search terms derived from a name: the whole name, then meaningful words (with and without «ال»). */
    fun nameTerms(name: String): List<String> {
        val nn = normalize(name)
        val terms = ArrayList<String>()
        fun add(t: String) { if (t !in terms) terms.add(t) }
        if (nn.length >= 3) add(nn)
        for (w in nn.split(' ').filter { it.isNotEmpty() }) {
            if (w in stop) continue
            if (w.length >= 3) add(w)
            val bare = w.trimStart('ا', 'ل')
            if (bare.length >= 3 && bare != w) add(bare)
        }
        return terms.withIndex().sortedWith(compareByDescending<IndexedValue<String>> { it.value.length }.thenBy { it.index }).map { it.value }
    }

    /** Ranges (char offsets in the ORIGINAL text) where any of [terms] occurs; non-overlapping, sorted, merged. */
    fun highlightRanges(original: String, terms: List<String>): List<IntRange> {
        if (original.isEmpty() || terms.isEmpty()) return emptyList()
        val norm = StringBuilder()
        val map = ArrayList<Int>()
        var prevSpace = true
        for ((i, ch) in original.withIndex()) {
            if (isTashkeel(ch)) continue
            if (ch.isWhitespace()) {
                if (prevSpace) continue
                norm.append(' '); map.add(i); prevSpace = true
                continue
            }
            prevSpace = false
            norm.append(fold(ch)); map.add(i)
        }
        if (norm.isNotEmpty() && norm.last() == ' ') { norm.setLength(norm.length - 1); map.removeAt(map.size - 1) }
        val hay = norm.toString()
        val taken = BooleanArray(hay.length)
        val ranges = ArrayList<IntRange>()
        for (t in terms) {
            val tn = normalize(t)
            if (tn.isEmpty()) continue
            var from = 0
            while (true) {
                val at = hay.indexOf(tn, from)
                if (at < 0) break
                val end = at + tn.length
                if ((at until end).none { taken[it] }) {
                    for (k in at until end) taken[k] = true
                    val startO = map[at]
                    var endO = map[end - 1] + 1
                    while (endO < original.length && isTashkeel(original[endO])) endO++
                    ranges.add(startO until endO)
                }
                from = at + 1
            }
        }
        ranges.sortBy { it.first }
        val merged = ArrayList<IntRange>()
        for (r in ranges) {
            val last = merged.lastOrNull()
            if (last != null && r.first <= last.last + 1) merged[merged.size - 1] = last.first..maxOf(last.last, r.last)
            else merged.add(r)
        }
        return merged
    }

    // MARK: lib/arabic/count.ts

    class CountForms(val one: String, val two: String, val few: String, val many: String)

    val positions = CountForms("موضع واحد", "موضعان", "مواضع", "موضعًا")
    val verses = CountForms("آية واحدة", "آيتان", "آيات", "آية")
    val situations = CountForms("حالة واحدة", "حالتان", "حالات", "حالة")
    val hadiths = CountForms("حديث واحد", "حديثان", "أحاديث", "حديثًا")
    val names = CountForms("اسم واحد", "اسمان", "أسماء", "اسمًا")
    val witnesses = CountForms("شاهد واحد", "شاهدان", "شواهد", "شاهدًا")

    /** «موضع واحد» · «موضعان» · «5 مواضع» · «32 موضعًا». */
    fun count(n: Int, f: CountForms): String {
        if (n == 1) return f.one
        if (n == 2) return f.two
        return "$n ${if (n <= 10) f.few else f.many}"
    }

    /** «N آيات · M أحاديث» hiding the zero part; empty when both are zero. */
    fun supportLabel(v: Int, h: Int): String {
        val parts = ArrayList<String>()
        if (v > 0) parts.add(count(v, verses))
        if (h > 0) parts.add(count(h, hadiths))
        return parts.joinToString(" · ")
    }

    /** «1 اسم» · «2 اسمان» · «5 أسماء» · «17 اسمًا». */
    fun namesCount(n: Int): String = "$n ${if (n == 1) "اسم" else if (n == 2) "اسمان" else if (n <= 10) "أسماء" else "اسمًا"}"

    fun positionsBadge(n: Int): String = "$n ${if (n == 1) "موضع" else if (n == 2) "موضعان" else if (n <= 10) "مواضع" else "موضعًا"}"
    fun surahsBadge(n: Int): String = "$n ${if (n == 1) "سورة" else if (n == 2) "سورتان" else if (n <= 10) "سور" else "سورة"}"

    // MARK: lib/content/titles.ts

    /** «اسم الله X», except when X itself starts with «الله» / «هو» / «الذي» / «ذو» / «ذي» / «رب». */
    fun nameTitle(name: String): String {
        val n = name.trim()
        val first = n.split(' ').firstOrNull() ?: n
        return if (first in listOf("الله", "هو", "الذي", "ذو", "ذي", "رب")) n else "اسم الله $n"
    }

    /** First n non-empty trimmed lines. */
    fun firstLines(text: String, n: Int): String =
        text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.take(n).joinToString("\n")
}
