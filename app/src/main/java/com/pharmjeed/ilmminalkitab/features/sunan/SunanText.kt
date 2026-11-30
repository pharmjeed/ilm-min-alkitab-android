package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.pharmjeed.ilmminalkitab.packs.SunanSeg
import com.pharmjeed.ilmminalkitab.packs.SunnahItem
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.util.Arabic
import java.util.TreeSet

/** Canonical surah names (114), identical to the platform's SURAH_NAMES. */
object Surahs {
    val names: List<String> = listOf(
        "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس",
        "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم", "طه",
        "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
        "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر",
        "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق",
        "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة",
        "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج",
        "نوح", "الجن", "المزمل", "المدثر", "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
        "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد",
        "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق", "القدر", "البينة", "الزلزلة", "العاديات",
        "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر",
        "المسد", "الإخلاص", "الفلق", "الناس",
    )

    fun name(s: Int): String = if (s >= 1 && s <= names.size) names[s - 1] else ""
}

/** One run of text: k = 0 plain, 1 cause (gold), 2 result (green). */
class Run(val t: String, val k: Int)

/** One ayah of a canonical Quran text with its coloured runs. */
class Ayah(val a: Int, val runs: List<Run>)

/** Wording and pure helpers of the website's sunan pages (lib/sunan/view.ts, components/sunan/*). */
object SunanText {
    const val title = "السنن والأسباب"
    const val kicker = "سر علم السنن والأسباب"
    const val leadShort = "إذا فعلتَ كذا، كان لك كذا."

    /** الكهف 84, verbatim from the platform's data (never shortened). */
    const val sababVerse = "﴿إِنَّا مَكَّنَّا لَهُ فِي الْأَرْضِ وَآتَيْنَاهُ مِنْ كُلِّ شَيْءٍ سَبَبًا * فَأَتْبَعَ سَبَبًا﴾"
    const val dayTitle = "برنامج اليوم والليلة"
    const val dayLead = "سنن يومك وليلتك من استيقاظك إلى نومك، ثم مواقف يومك، ثم أسبوعك وشهرك وسنتك: ماذا تفعل، وما ثمرته."
    const val deedsTitle = "ماذا يجلب هذا العمل؟"
    const val deedsLead = "اختر عملًا صالحًا تعرف ما يجلبه لك من الثمرات، أو ذنبًا تعرف عواقبه فتحذره."
    const val searchPrompt = "ابحث عن حالك: البركة، الدَّين، الهمّ، الذرية…"

    // lib/arabic/count.ts
    val sunan = Arabic.CountForms("سنّة واحدة", "سنّتان", "سنن", "سنّة")
    val states = Arabic.CountForms("حال واحدة", "حالان", "أحوال", "حالًا")
    val needs = Arabic.CountForms("حاجة واحدة", "حاجتان", "حاجات", "حاجة")
    val fruits = Arabic.CountForms("ثمرة واحدة", "ثمرتان", "ثمرات", "ثمرة")
    val consequences = Arabic.CountForms("عاقبة واحدة", "عاقبتان", "عواقب", "عاقبة")
    val deeds = Arabic.CountForms("عمل واحد", "عملان", "أعمال", "عملًا")
    val narrations = Arabic.CountForms("رواية واحدة", "روايتان", "روايات", "رواية")
    val categories = Arabic.CountForms("تصنيف واحد", "تصنيفان", "تصنيفات", "تصنيفًا")

    fun count(n: Int, f: Arabic.CountForms): String = Arabic.count(n, f)

    /** «أولاً: اليوم والليلة» → («أولاً», «اليوم والليلة»); a title without «:» stays whole. */
    fun periodParts(title: String): Pair<String?, String> {
        val i = title.indexOfFirst { it == ':' || it == '：' }
        if (i < 0) return null to title
        val o = title.substring(0, i).trim()
        val n = title.substring(i + 1).trim()
        if (o.isEmpty() || n.isEmpty()) return null to title
        return o to n
    }

    fun deedKind(kind: String): String = if (kind == "sin") "ذنب" else "عمل صالح"

    fun deedKindTitle(kind: String): String = if (kind == "sin") "الذنوب" else "الأعمال الصالحة"

    fun deedKindQuestion(kind: String): String = if (kind == "sin") "ماذا تجرّ عليك من العواقب؟" else "ماذا تجلب لك من الثمرات؟"

    /** «164 ثمرة في 26 حاجة» / «135 عاقبة في 14 حاجة». */
    fun deedCountLine(d: com.pharmjeed.ilmminalkitab.packs.SunanDeed): String =
        "${count(d.fruitsCount, if (d.sin) consequences else fruits)} في ${count(d.needsCount, needs)}"

    /** APPLY_LABEL (null for a kind this app does not know: show the text without a label). */
    fun applyLabel(k: String): String? = when (k) {
        "say" -> "قل"
        "time" -> "الوقت"
        "count" -> "العدد"
        "read" -> "اقرأ"
        else -> null
    }

    /** «القرآن الكريم · سورة نوح: 10–12» / «متفق عليه · صحيح مسلم 918 · صحيح» (repeats dropped). */
    fun sourceLine(it: SunnahItem): String {
        val seen = HashSet<String>()
        val parts = ArrayList<String>()
        for (p in listOf(it.srcLabel, it.ref, it.grade)) {
            if (p == null || p.isBlank() || p in seen) continue
            seen.add(p)
            parts.add(p)
        }
        return parts.joinToString(" · ")
    }

    /** «الدرجة · المصدر» of the day / deeds rows («قرآن · القرآن الكريم» → «القرآن الكريم»). */
    fun sourceOf(grade: String?, srcLabel: String?): String {
        if (grade == "قرآن") return srcLabel ?: "القرآن الكريم"
        return listOfNotNull(srcLabel, grade).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    /** Keeps a short reference on one line (the site's whitespace-nowrap): spaces become no-break spaces. */
    fun nowrap(s: String): String = s.replace(' ', ' ').replace("–", "⁠–⁠")

    /** The arrow forced to its text glyph. */
    const val outArrow = "↗︎"

    /** «ابدأ بهذه» first (sheet order kept), then the rest. */
    fun starFirst(items: List<SunnahItem>): List<SunnahItem> = items.filter { it.isStar } + items.filter { !it.isStar }

    // MARK: text runs

    /** «السبب ← النتيجة» → halves at the first «←» (result null without an arrow). */
    fun easyParts(easy: String): Pair<String, String?> {
        val i = easy.indexOf('←')
        if (i < 0) return easy.trim() to null
        return easy.substring(0, i).trim() to easy.substring(i + 1).trim()
    }

    fun segRuns(segs: List<SunanSeg>): List<Run> {
        val out = ArrayList<Run>()
        for (s in segs) {
            val r = when (s) {
                is SunanSeg.Plain -> Run(s.text, 0)
                is SunanSeg.Run -> Run(s.text, s.kind)
            }
            if (r.t.isEmpty()) continue
            val last = out.lastOrNull()
            if (last != null && last.k == r.k) out[out.size - 1] = Run(last.t + r.t, r.k) else out.add(r)
        }
        return out
    }

    fun plain(segs: List<SunanSeg>): String = segs.joinToString("") {
        when (it) {
            is SunanSeg.Plain -> it.text
            is SunanSeg.Run -> it.text
        }
    }

    /** Runs of text[start, end) coloured by the highlight ranges (UTF-16 offsets, end exclusive). */
    fun rangeRuns(text: String, hl: List<List<Int>>, start: Int, endIn: Int): List<Run> {
        val end = minOf(endIn, text.length)
        if (start >= end) return emptyList()
        val cuts = TreeSet<Int>()
        cuts.add(start); cuts.add(end)
        for (h in hl) {
            if (h.size < 2) continue
            if (h[0] > start && h[0] < end) cuts.add(h[0])
            if (h[1] > start && h[1] < end) cuts.add(h[1])
        }
        val points = cuts.toList()
        val out = ArrayList<Run>()
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val h = hl.firstOrNull { it.size >= 3 && it[0] <= a && b <= it[1] }
            val k = h?.get(2) ?: 0
            val t = text.substring(a, b)
            val last = out.lastOrNull()
            if (last != null && last.k == k) out[out.size - 1] = Run(last.t + t, k) else if (t.isNotEmpty()) out.add(Run(t, k))
        }
        return out
    }

    private val ayahMarker = Regex("[\\s\\u00A0]*\\((\\d+)\\)")

    /** Canonical Quran text («ayah (n) ayah (n)…») → one entry per ayah with its runs; the ayah text is never altered. */
    fun quranAyat(text: String, hl: List<List<Int>>): List<Ayah> {
        val out = ArrayList<Ayah>()
        var from = 0
        for (m in ayahMarker.findAll(text)) {
            var s = from
            while (s < m.range.first && text[s].isWhitespace()) s++
            if (m.range.first > s) {
                out.add(Ayah(m.groupValues[1].toIntOrNull() ?: 0, rangeRuns(text, hl, s, m.range.first)))
            }
            from = m.range.last + 1
        }
        if (from < text.length && text.substring(from).isNotBlank()) {
            var s = from
            while (s < text.length && text[s].isWhitespace()) s++
            var e = text.length
            while (e > s && text[e - 1].isWhitespace()) e--
            out.add(Ayah(0, rangeRuns(text, hl, s, e)))
        }
        return out
    }

    private val quote = Regex("﴿[^﴾]*﴾")

    /** Prose split on «﴿…﴾» so Quran quotations can be set in Amiri (text unchanged): (text, isQuran). */
    fun quranQuotes(text: String): List<Pair<String, Boolean>> {
        val out = ArrayList<Pair<String, Boolean>>()
        var from = 0
        for (m in quote.findAll(text)) {
            if (m.range.first > from) out.add(text.substring(from, m.range.first) to false)
            out.add(m.value to true)
            from = m.range.last + 1
        }
        if (from < text.length) out.add(text.substring(from) to false)
        return out
    }

    // MARK: attributed text

    fun color(k: Int, c: IlmColors): Color? = if (k == 1) c.gold else if (k == 2) c.result else null

    fun attr(runs: List<Run>, c: IlmColors): AnnotatedString = buildAnnotatedString {
        for (r in runs) {
            val col = color(r.k, c)
            if (col != null) withStyle(SpanStyle(color = col)) { append(r.t) } else append(r.t)
        }
    }

    /** EasyLine: the cause in gold, the arrow muted, the result in green. */
    fun easy(easy: String, c: IlmColors): AnnotatedString = buildAnnotatedString {
        val p = easyParts(easy)
        withStyle(SpanStyle(color = c.gold)) { append(p.first) }
        val r = p.second
        if (r != null) {
            withStyle(SpanStyle(color = c.muted)) { append(" ← ") }
            withStyle(SpanStyle(color = c.result)) { append(r) }
        }
    }

    /** «ماذا تفعل» in gold, then «ثمرته» in green (the day programme rows). */
    fun todo(todo: String, fruit: String?, c: IlmColors): AnnotatedString = buildAnnotatedString {
        withStyle(SpanStyle(color = c.gold)) { append(todo) }
        if (!fruit.isNullOrEmpty()) {
            withStyle(SpanStyle(color = c.muted)) { append(" ← ") }
            withStyle(SpanStyle(color = c.result)) { append(fruit) }
        }
    }

    /** WithQuran: the «﴿…﴾» parts in Amiri, nothing else changes. */
    @Composable
    fun withQuran(text: String, size: Int): AnnotatedString {
        val amiri = AppFont.amiri((size * 1.1f).toInt()).toSpanStyle().copy(color = Color.Unspecified)
        return buildAnnotatedString {
            for ((t, q) in quranQuotes(text)) {
                if (q) withStyle(amiri) { append(t) } else append(t)
            }
        }
    }
}
