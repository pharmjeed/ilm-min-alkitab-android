package com.pharmjeed.ilmminalkitab.features.listen

import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.features.sunan.SunanText
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.NameDetail
import com.pharmjeed.ilmminalkitab.packs.NameDetails
import com.pharmjeed.ilmminalkitab.packs.SunanSeg
import com.pharmjeed.ilmminalkitab.packs.SunanState
import com.pharmjeed.ilmminalkitab.packs.SunanStore
import com.pharmjeed.ilmminalkitab.packs.SunnahItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * «الاستماع»: a track is one position of a name (or one of its hadiths, or one of its sections), or one sunnah; its parts
 * are what the phone's voice says and the ayat Mishary Alafasy recites — the Quran is never read by the phone's voice.
 */
data class ListenTrack(
    /** On the lock screen: the name, or the sunnah. */
    val title: String,
    /** Under it: the position, the hadith, or the sunnah's group. */
    val subtitle: String,
    val parts: List<ListenPart>,
) {
    val ayat: List<Pair<Int, Int>>
        get() = parts.flatMap { p ->
            if (p is ListenPart.Ayat) (p.from..maxOf(p.from, p.to)).map { p.surah to it } else emptyList()
        }
}

sealed class ListenPart {
    data class Say(val text: String) : ListenPart()
    data class Ayat(val surah: Int, val from: Int, val to: Int) : ListenPart()
}

enum class ListenKind(val raw: String, val label: String) {
    Names("names", "الأسماء الحسنى"),
    Sunan("sunan", "السنن");

    companion object {
        fun from(raw: String?): ListenKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** Where the player is: the section, the unit (a name in the order of the owner's file, or a state of the sunan), and the track inside it. */
data class ListenCursor(val kind: ListenKind, val unit: Int, val track: Int) {
    fun encode(): String = "${kind.raw},$unit,$track"

    companion object {
        fun decode(s: String?): ListenCursor? {
            val p = s?.split(',') ?: return null
            if (p.size != 3) return null
            val k = ListenKind.from(p[0]) ?: return null
            return ListenCursor(k, p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: return null)
        }
    }
}

/** What to play, exactly as the iOS `ListenPlan`. */
object ListenPlan {
    // MARK: units

    /** The states with sunan, in the pack's order. */
    fun sunanStates(): List<SunanState> = (Content.sunanRepo.index?.states ?: emptyList()).filter { it.counts.items > 0 }

    fun unitCount(kind: ListenKind): Int = when (kind) {
        ListenKind.Names -> Content.namesRepo.names.size
        ListenKind.Sunan -> sunanStates().size
    }

    fun unitTitle(kind: ListenKind, unit: Int): String = when (kind) {
        ListenKind.Names -> Content.namesRepo.names.getOrNull(unit)?.name ?: ""
        ListenKind.Sunan -> sunanStates().getOrNull(unit)?.title ?: ""
    }

    fun nameUnit(id: Int): Int? = Content.namesRepo.names.indexOfFirst { it.id == id }.takeIf { it >= 0 }
    fun stateUnit(id: Int): Int? = sunanStates().indexOfFirst { it.id == id }.takeIf { it >= 0 }

    suspend fun tracks(kind: ListenKind, unit: Int): List<ListenTrack> = withContext(Dispatchers.Default) {
        when (kind) {
            ListenKind.Names -> {
                val card = Content.namesRepo.names.getOrNull(unit) ?: return@withContext emptyList()
                val d = runCatching { NameDetails.detail(card.id) }.getOrNull() ?: return@withContext emptyList()
                // skip what the owner hid
                val visible = d.copy(verses = d.verses.filter { !HiddenStore.concealsPosition(d.id, it.s, it.a) })
                nameTracks(visible)
            }
            ListenKind.Sunan -> {
                val st = sunanStates().getOrNull(unit) ?: return@withContext emptyList()
                val reps = runCatching { SunanStore.stateItems(st.id) }.getOrNull() ?: return@withContext emptyList()
                val hidden = HiddenStore.sunan // skip what the owner hid
                val out = ArrayList<ListenTrack>()
                for (rep in reps) {
                    if (rep.fp in hidden) continue
                    out.add(sunnahTrack(rep, st))
                    // «بمعناها»: the sunan of the same meaning, after their representative
                    val view = runCatching { SunanStore.item(rep.fp, st.id) }.getOrNull()
                    view?.members?.forEach { m -> if (m.fp !in hidden) out.add(sunnahTrack(m, st)) }
                }
                out
            }
        }
    }

    // MARK: a name

    /**
     * The name and its meaning, then every position (the ayah before, the ayah, the ayah after, the context, why the name
     * is mentioned, what it adds), every hadith, then «ماذا يعلّمني» … «الزبدة» — the name page's content.
     */
    fun nameTracks(d: NameDetail): List<ListenTrack> {
        val out = ArrayList<ListenTrack>()
        out.add(ListenTrack(d.name, "معنى الاسم", listOf<ListenPart>(ListenPart.Say("اسم الله: ${d.name}.")) + section("معنى الاسم", d.meaning)))
        for (v in d.verses) {
            val p = ArrayList<ListenPart>()
            p.add(ListenPart.Say("الموضع ${v.i} من ${v.of}: سورة ${v.surah}، ${ayahWords(v.a, v.last)}."))
            v.prev?.let {
                p.add(ListenPart.Say("الآية السابقة."))
                p.add(ListenPart.Ayat(v.s, it.a, it.a))
            }
            p.add(ListenPart.Say("الآية."))
            p.add(ListenPart.Ayat(v.s, v.a, v.last ?: v.a))
            v.next?.let {
                p.add(ListenPart.Say("الآية اللاحقة."))
                p.add(ListenPart.Ayat(v.s, it.a, it.a))
            }
            p += section("السياق", v.context)
            p += section("سبب ذكر الاسم", v.reason)
            p += section("ما يضيفه هذا الموضع", v.adds)
            out.add(ListenTrack(d.name, "${v.surah} ${v.a} · الموضع ${v.i} من ${v.of}", p))
        }
        for (h in d.hadiths) {
            val p = ArrayList<ListenPart>()
            p.add(ListenPart.Say("الحديث ${h.i} من ${h.of}."))
            p += speech(h.text)
            val src = listOf(
                h.narrator?.takeIf { it.isNotBlank() }?.let { "الراوي: $it" },
                h.source?.takeIf { it.isNotBlank() }?.let { "المصدر: $it" },
                h.grade?.takeIf { it.isNotBlank() }?.let { "الدرجة: $it" },
            ).filterNotNull()
            if (src.isNotEmpty()) p.add(ListenPart.Say(src.joinToString("، ") + "."))
            p += section("المشهد", h.scene)
            p += section("سبب ذكر الاسم", h.reason)
            p += section("ما يضيفه هذا الحديث", h.adds)
            out.add(ListenTrack(d.name, "الحديث ${h.i} من ${h.of}", p))
        }
        for ((title, text) in listOf("ماذا يعلّمني" to d.teaches, "متى أستحضره" to d.whenRecall, "متى أدعو به" to d.whenPray, "الزبدة" to d.summary)) {
            val p = section(title, text)
            if (p.isNotEmpty()) out.add(ListenTrack(d.name, title, listOf<ListenPart>(ListenPart.Say("اسم الله: ${d.name}.")) + p))
        }
        return out
    }

    private fun ayahWords(a: Int, last: Int?): String =
        if (last == null || last == a) "الآية $a" else "الآيات من $a إلى $last"

    // MARK: a sunnah

    /** Its group, «السبب ← النتيجة», the text (an ayah recited; a hadith read), its source, and how to apply it. */
    fun sunnahTrack(item: SunnahItem, st: SunanState): ListenTrack {
        val (cause, result) = SunanText.easyParts(item.easy)
        val p = ArrayList<ListenPart>()
        p.add(ListenPart.Say("${st.title}."))
        p.add(ListenPart.Say(if (result != null) "$cause، وثمرتها: $result." else "$cause."))
        val q = item.quran
        val segs = item.text
        if (q != null) {
            p.add(ListenPart.Say("قال الله تعالى."))
            p.add(ListenPart.Ayat(q.s, q.from, q.to))
        } else if (segs != null) {
            val text = segs.joinToString("") { s ->
                when (s) {
                    is SunanSeg.Plain -> s.text
                    is SunanSeg.Run -> s.text
                }
            }
            p += speech(text)
        }
        val src = SunanText.sourceLine(item).replace(" · ", "، ")
        if (src.isNotEmpty()) p.add(ListenPart.Say("$src."))
        val a = item.apply
        if (a != null && a.t.isNotEmpty()) p += section("طريقة التطبيق", a.t)
        return ListenTrack(cause, st.title, p)
    }

    // MARK: text -> parts

    /** A titled section: «العنوان.» then its text — nothing when the text is empty. */
    fun section(title: String, text: String?): List<ListenPart> {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return emptyList()
        return listOf<ListenPart>(ListenPart.Say("$title.")) + speech(t)
    }

    /**
     * The text for the voice; a quote between ﴿ ﴾ becomes the recitation of its ayah (QuranIndex), or is left out when its
     * ayah cannot be told — the phone's voice never reads the Quran.
     */
    fun speech(text: String): List<ListenPart> {
        val out = ArrayList<ListenPart>()
        var rest = text
        while (true) {
            val open = rest.indexOf('﴿')
            if (open < 0) break
            val before = clean(rest.substring(0, open))
            if (before.isNotEmpty()) out.add(ListenPart.Say(before))
            val afterOpen = open + 1
            val close = rest.indexOf('﴾', afterOpen)
            if (close < 0) { rest = rest.substring(afterOpen); break }
            QuranIndex.find(rest.substring(afterOpen, close))?.let { out.add(ListenPart.Ayat(it.surah, it.from, it.to)) }
            rest = rest.substring(close + 1)
        }
        val tail = clean(rest)
        if (tail.isNotEmpty()) out.add(ListenPart.Say(tail))
        return out
    }

    /** Without the page's marks: bold stars, headings, table bars, bullets, brackets of references, arrows. */
    fun clean(s: String): String {
        var t = s
        for ((a, b) in listOf("**" to "", "__" to "", "#" to "", "|" to "، ", "←" to "، ", "→" to "، ", "•" to "",
            "[" to "", "]" to "", "«" to "", "»" to "")) {
            t = t.replace(a, b)
        }
        val lines = t.lines().map { line ->
            var l = line.trim()
            while (l.startsWith("-") || l.startsWith("*")) l = l.substring(1).trim()
            l
        }.filter { it.isNotEmpty() }
        return lines.joinToString(". ").trim()
    }
}
