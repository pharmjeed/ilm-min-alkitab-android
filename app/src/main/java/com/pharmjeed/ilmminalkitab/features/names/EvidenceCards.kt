package com.pharmjeed.ilmminalkitab.features.names

import androidx.compose.foundation.background
import com.pharmjeed.ilmminalkitab.account.SavedKey
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import com.pharmjeed.ilmminalkitab.account.HidePill
import com.pharmjeed.ilmminalkitab.account.FavoritePill
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.HiddenMark
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.net.Site
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.Hadith
import com.pharmjeed.ilmminalkitab.packs.NameDetail
import com.pharmjeed.ilmminalkitab.packs.NeighbourAyah
import com.pharmjeed.ilmminalkitab.packs.Verse
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.util.Arabic
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text

/** A situation a verse serves (the website's «directNeeds» of a position), derived from the name's scoped evidence. */
internal data class VerseNeed(val situationId: Int, val headline: String?, val bridge: String?)

/** verse index → the situations where it is DIRECT evidence, in the name's situation order. */
internal fun directNeedsByVerse(d: NameDetail): Map<Int, List<VerseNeed>> {
    val out = LinkedHashMap<Int, MutableList<VerseNeed>>()
    for (s in d.situations) {
        for (e in s.verses) {
            if (e.strength != "direct") continue
            val list = out.getOrPut(e.i) { ArrayList() }
            if (list.any { it.situationId == s.situationId }) continue
            list.add(VerseNeed(s.situationId, e.headline, e.bridge))
        }
    }
    return out
}

/** A verse paired with the evidence that scopes it to a situation. */
internal class ScopedVerse(val evidence: com.pharmjeed.ilmminalkitab.packs.ScopedEvidence, val verse: Verse)
internal class ScopedHadith(val evidence: com.pharmjeed.ilmminalkitab.packs.ScopedEvidence, val hadith: Hadith)

@Composable
private fun CardSection(title: String, text: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Sans(title, 16, color = ilm.gold, weight = FontWeight.Bold)
        SelectionContainer {
            Text(richText(text), Modifier.fillMaxWidth(), style = AppFont.sans(16, color = ilm.cream.copy(alpha = 0.9f), lineHeight = 1.8f))
        }
    }
}

/** «جملة الربط» box: the precise state (bold gold) and the bridge sentence, with a gold edge at the start. */
@Composable
private fun BridgeBox(situation: String?, note: String?, extra: @Composable () -> Unit = {}) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ilm.gold.copy(alpha = 0.05f))
            .height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(ilm.gold.copy(alpha = 0.6f)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!situation.isNullOrEmpty()) Sans(situation, 16, color = ilm.gold, weight = FontWeight.Bold, lh = 1.5f)
            if (!note.isNullOrEmpty()) Sans(note, 16, color = ilm.cream.copy(alpha = 0.95f), lh = 1.75f)
            extra()
        }
    }
}

/** The «شرحٌ قيد المراجعة» badge (text_status = مسودة). */
@Composable
private fun DraftBadge() {
    Box(Modifier.clip(CircleShape).border(1.dp, ilm.line, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Sans("شرحٌ قيد المراجعة", 11, color = ilm.muted, lh = 1.3f)
    }
}

/** A neighbouring verse behind a «إظهار/إخفاء» pill (the previous one starts open, the next one closed). */
@Composable
private fun NeighbourAyahView(ayah: NeighbourAyah, surah: String, isPrev: Boolean) {
    var open by remember { mutableStateOf(isPrev) }
    val which = if (isPrev) "السابقة" else "التالية"
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .border(1.dp, ilm.gold.copy(alpha = 0.45f), CircleShape)
                .clickable { open = !open }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Sans(if (open) "إخفاء الآية $which ▴" else "إظهار الآية $which ▾", 14, color = ilm.gold)
        }
        if (open) {
            AyahText(ayah.text, size = 19, color = ilm.muted, reference = "[$surah: ${ayah.a}]", refSize = 13, refColor = ilm.muted)
        }
    }
}

/** components/verses/VerseCard.tsx — one position of a name in the Quran. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VerseCard(
    nav: NavController,
    verse: Verse,
    nameId: Int,
    nameLabel: String,
    terms: List<String>,
    modifier: Modifier = Modifier,
    /** Bridge sentence and precise state (the name inside a situation). */
    note: String? = null,
    situation: String? = null,
    /** «متى تستحضر الاسم هنا؟» (the full name page). */
    needs: List<VerseNeed> = emptyList(),
    /** «داخل صفحة الاسم» (the name inside a situation). */
    inside: String? = null,
) {
    val v = verse
    val ayahs = v.last?.let { "${v.a}–$it" } ?: "${v.a}"
    val ref = "[${v.surah}: $ayahs]"
    val link = Site.url("/names/$nameId#p${v.i}")
    val copyText = "﴿${v.text}﴾ $ref\nاسم الله «$nameLabel» — الموضع ${v.i} من ${v.of}\n$link"

    // the super admin sees a hidden position in place, marked; everyone else never gets it
    HiddenMark(HiddenStore.isHiddenPosition(nameId, v.s, v.a), modifier) {
    SiteCard(Modifier, radius = 12.dp, border = ilm.gold.copy(alpha = 0.35f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SansA(marked("الموضع " to null, "${v.i}" to ilm.gold, " من ${v.of}" to null), 14, color = ilm.muted, modifier = Modifier.weight(1f))
            if (v.draft == true) DraftBadge()
            Sans("${v.surah}: $ayahs", 14, color = ilm.gold)
        }

        if (!note.isNullOrEmpty() || !situation.isNullOrEmpty()) {
            Box(Modifier.padding(top = 12.dp)) { BridgeBox(situation, note) }
        }

        v.prev?.let { Box(Modifier.padding(top = 12.dp)) { NeighbourAyahView(it, v.surah, isPrev = true) } }

        Box(Modifier.padding(top = 16.dp)) {
            if (v.text.isEmpty()) {
                Sans("— نص الآية غير متوفر —", 16, color = ilm.neg)
            } else {
                AyahText(v.text, terms = terms, size = 24, reference = ref)
            }
        }

        if (!v.context.isNullOrEmpty()) Box(Modifier.padding(top = 20.dp)) { CardSection("القصة", v.context!!) }
        v.next?.let { Box(Modifier.padding(top = 12.dp)) { NeighbourAyahView(it, v.surah, isPrev = false) } }
        if (!v.reason.isNullOrEmpty()) Box(Modifier.padding(top = 16.dp)) { CardSection("سبب ذكر الاسم", v.reason!!) }
        if (!v.adds.isNullOrEmpty()) Box(Modifier.padding(top = 16.dp)) { CardSection("ماذا يضيف هذا الموضع؟", v.adds!!) }

        val dorar = v.dorar
        if (!dorar.isNullOrEmpty()) {
            val uri = LocalUriHandler.current
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Sans("أحاديث تشرح الآية", 16, color = ilm.gold, weight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dorar.forEach { h ->
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .border(1.dp, ilm.line, CircleShape)
                                .clickable { runCatching { uri.openUri("https://dorar.net/h/${h.id}") } }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) { Sans(h.label, 14, color = ilm.muted, lh = 1.4f) }
                    }
                }
            }
        }

        if (needs.isNotEmpty()) Box(Modifier.padding(top = 16.dp)) { NeedsSection(nav, needs) }

        Rule(Modifier.padding(top = 20.dp))
        FlowRow(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FavoritePill(SavedKey.Position(nameId, v.s, v.a), "$nameLabel — ${v.surah} ${v.a}")
            CopyPill("نسخ الآية", copyText)
            SharePill("$nameLabel — ${v.surah} ${v.a}", "﴿${v.text}﴾ $ref", link)
            if (inside != null) ActionPill("داخل صفحة الاسم") { nav.navigate(inside) }
            // super admin only: hide this position from everyone
            HidePill(HiddenSection.Names, HiddenSection.positionKey(nameId, v.s, v.a), "$nameLabel — ${v.surah} ${v.s}:$ayahs", hint = v.i)
        }
    }
    }
}

/** «متى تستحضر الاسم هنا؟» / «هذا الموضع تدعو به حين:» on the full name page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NeedsSection(nav: NavController, needs: List<VerseNeed>) {
    val repo = Content.namesRepo
    val withHeadline = needs.filter { !it.headline.isNullOrEmpty() }
    val plain = needs.filter { it.headline.isNullOrEmpty() }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Sans(if (withHeadline.isEmpty()) "هذا الموضع تدعو به حين:" else "متى تستحضر الاسم هنا؟", 16, color = ilm.gold, weight = FontWeight.Bold)
        withHeadline.forEach { n ->
            val sit = repo.situation(n.situationId) ?: return@forEach
            BridgeBox(n.headline, n.bridge) {
                Box(Modifier.padding(top = 4.dp)) {
                    GoldChip("${repo.door(sit.doorId)?.label ?: ""} › ${sit.label}") { nav.navigate(NR.situation(sit.id)) }
                }
            }
        }
        if (plain.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plain.forEach { n ->
                    val sit = repo.situation(n.situationId) ?: return@forEach
                    GoldChip(sit.label) { nav.navigate(NR.situation(sit.id)) }
                }
            }
        }
    }
}

/** components/sunnah/WitnessCard.tsx — one hadith witness of a name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WitnessCard(
    nav: NavController,
    hadith: Hadith,
    nameId: Int,
    nameLabel: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    situation: String? = null,
    inside: String? = null,
) {
    val w = hadith
    var open by remember { mutableStateOf(false) }
    val source = w.source ?: ""
    val doc = "$source${w.ref?.let { " ($it)" } ?: ""} — عن ${w.narrator ?: ""} — الدرجة: ${w.grade ?: ""}"
    val judgment = w.judgment?.let { if (it != w.grade) " — حكم المحدث: $it" else "" } ?: ""
    val link = Site.url("/names/$nameId?tab=sunnah#w${w.i}")
    val copyText = "«${w.text}»\n$doc\nاسم الله «$nameLabel» — الشاهد ${w.i} من ${w.of}\n$link"
    val form = w.nameForm ?: ""
    val formTerms = remember(form) { Arabic.nameTerms(form) }
    val terms = if (formTerms.isEmpty()) (if (form.isEmpty()) emptyList() else listOf(form)) else formTerms
    val ranges = remember(w.text, terms) { Arabic.highlightRanges(w.text, terms) }
    val gold = ilm.gold
    val long = w.text.length > 260
    val uri = LocalUriHandler.current

    SiteCard(modifier, radius = 12.dp, border = ilm.emerald.copy(alpha = 0.5f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SansA(marked("الشاهد " to null, "${w.i}" to ilm.gold, " من ${w.of}" to null), 14, color = ilm.muted, modifier = Modifier.weight(1f))
            if (w.draft == true) DraftBadge()
            Sans(w.grade ?: "", 14, color = ilm.gold)
        }

        if (!note.isNullOrEmpty() || !situation.isNullOrEmpty()) {
            Box(Modifier.padding(top = 12.dp)) { BridgeBox(situation, note) }
        }

        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val text = androidx.compose.ui.text.buildAnnotatedString {
                append("«")
                appendHighlighted(w.text, ranges, gold)
                append("»")
            }
            SelectionContainer {
                Text(
                    text,
                    Modifier.fillMaxWidth(),
                    style = AppFont.amiri(20, color = ilm.cream, lineHeight = 1.95f),
                    maxLines = if (open || !long) Int.MAX_VALUE else 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (long) {
                Box(Modifier.heightIn(min = 40.dp).clickable { open = !open }, contentAlignment = Alignment.CenterStart) {
                    Sans(if (open) "إظهار أقل ▴" else "إظهار المزيد ▾", 14, color = ilm.gold)
                }
            }
        }

        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Sans(doc + judgment, 13, color = ilm.muted, lh = 1.7f)
            val url = w.url
            if (!url.isNullOrEmpty()) {
                Sans(
                    "الحديث في الدرر السنية ↗", 13, color = ilm.gold,
                    modifier = Modifier.clickable { runCatching { uri.openUri(url) } }.padding(vertical = 4.dp),
                )
            }
        }

        if (!w.scene.isNullOrEmpty()) Box(Modifier.padding(top = 20.dp)) { CardSection("المشهد (القصة)", w.scene!!) }
        if (!w.reason.isNullOrEmpty()) Box(Modifier.padding(top = 16.dp)) { CardSection("لماذا جاء الاسم هنا؟", w.reason!!) }
        if (!w.adds.isNullOrEmpty()) Box(Modifier.padding(top = 16.dp)) { CardSection("ماذا يضيف هذا الشاهد؟", w.adds!!) }

        Rule(Modifier.padding(top = 20.dp))
        FlowRow(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CopyPill("نسخ الحديث", copyText)
            SharePill("$nameLabel — $source", "«${w.text.take(280)}» $doc", link)
            if (inside != null) ActionPill("داخل صفحة الاسم") { nav.navigate(inside) }
        }
    }
}
