package com.pharmjeed.ilmminalkitab.features.names

import androidx.compose.foundation.background
import com.pharmjeed.ilmminalkitab.account.SavedKey
import com.pharmjeed.ilmminalkitab.account.FavoritePill
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.InnerType
import com.pharmjeed.ilmminalkitab.packs.NameCard
import com.pharmjeed.ilmminalkitab.packs.NameDetail
import com.pharmjeed.ilmminalkitab.packs.Situation
import com.pharmjeed.ilmminalkitab.packs.SituationName
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.util.Arabic

/** /feel — app/feel/page.tsx */
@Composable
internal fun FeelScreen(nav: NavController) {
    NamesPage("ماذا تشعر الآن؟", { nav.popBackStack() }) {
        padded { FeelEntry(nav, heading = true) }
        padded(top = 24.dp) {
            Sans(
                "﴿وَلِلَّهِ الْأَسْمَاءُ الْحُسْنَىٰ فَادْعُوهُ بِهَا﴾ — لكل حالٍ من أحوالك أسماءٌ تدعو الله بها؛ اختر ما أنت فيه.",
                14, color = ilm.muted, lh = 1.75f, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
        }
    }
}

/** components/feel/SituationItem.tsx — one situation in a list. */
@Composable
internal fun SituationRow(situation: Situation, modifier: Modifier = Modifier, mark: String? = null, doorLabel: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ilm.surface)
            .border(1.dp, ilm.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mark != null) InnerMark(mark, Modifier.padding(top = 4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Sans(situation.situation.ifEmpty { situation.label }, 16, lh = 1.5f)
                if (situation.situation.isNotEmpty()) Sans(situation.label, 13, color = ilm.muted, lh = 1.4f)
                if (doorLabel != null) Sans(doorLabel, 12, color = ilm.muted.copy(alpha = 0.55f), lh = 1.4f)
            }
        }
        Sans("${Arabic.namesCount(situation.names.size)} ←", 13, color = ilm.gold)
    }
}

/** /feel/<door> — app/feel/[general]/page.tsx */
@Composable
internal fun DoorScreen(nav: NavController, doorId: Int) {
    val repo = Content.namesRepo
    val door = repo.door(doorId)
    val cols = gridColumns(380)
    NamesPage(door?.label ?: "", { nav.popBackStack() }) {
        if (door != null) {
            padded {
                SiteCard(padding = 20.dp) {
                    Sans(door.label, 14, color = ilm.gold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Serif("أيُّ حالٍ أقرب إلى ما تعيشه؟", 30, modifier = Modifier.padding(top = 4.dp))
                    val lead = door.lead ?: door.description
                    if (lead.isNotEmpty()) Sans(lead, 16, color = ilm.muted, lh = 1.9f, modifier = Modifier.padding(top = 8.dp))
                }
            }
            cardGrid(repo.situations(door), cols, top = 16.dp, gap = 8.dp) { s, m ->
                SituationRow(s, m) { nav.navigate(NR.situation(s.id)) }
            }
        }
    }
}

/** /feel/<door>/<situation> — app/feel/[general]/[sub]/page.tsx */
@Composable
internal fun SituationScreen(nav: NavController, situationId: Int) {
    val repo = Content.namesRepo
    val sit = repo.situation(situationId)
    val door = sit?.let { repo.door(it.doorId) }
    val cols = gridColumns(420)
    NamesPage(sit?.label ?: "", { nav.popBackStack() }) {
        if (sit != null && door != null) {
            padded {
                Crumbs(listOf("ماذا تشعر الآن؟" to { nav.navigate(NR.Feel) }, door.label to { nav.navigate(NR.door(door.id)) }), sit.label)
            }
            padded(top = 8.dp) {
                SiteCard(border = ilm.gold.copy(alpha = 0.4f), padding = 20.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Sans(door.label, 14, color = ilm.gold)
                        if (sit.innerLevel != null && sit.innerType != null) {
                            val route = repo.innerType(sit.innerType)?.let { NR.anfusGroup(it.slug) } ?: NR.Anfus
                            InnerMark(sit.innerLevel, Modifier.clickable { nav.navigate(route) })
                        }
                    }
                    Serif(sit.situation.ifEmpty { sit.label }, 30, modifier = Modifier.padding(top = 4.dp))
                    if (sit.situation.isNotEmpty()) Sans(sit.label, 14, color = ilm.muted)
                    SansA(
                        marked("ادعُ الله بهذه الأسماء — " to null, "${sit.names.size}" to ilm.gold, " اسمًا:" to null),
                        16, color = ilm.cream.copy(alpha = 0.9f), modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            padded(top = 12.dp) { FavoritePill(SavedKey.Situation(sit.id), sit.situation.ifEmpty { sit.label }) }
            val rows = sit.names.mapIndexedNotNull { i, n -> repo.card(n.id)?.let { Triple(i + 1, it, n) } }
            cardGrid(rows, cols, top = 16.dp) { (index, card, entry), m ->
                SituationNameRow(index, card, entry, m) {
                    val scoped = entry.verses + entry.hadiths > 0
                    nav.navigate(if (scoped) NR.nameInSituation(entry.id, sit.id) else NR.name(entry.id))
                }
            }
            padded(top = 16.dp) {
                Sans(
                    "العدّادات تُحصي آياتِ هذا الموقف وأحاديثَه لكل اسم؛ ومن الأسماء ما دخل الموقف بشاهدٍ من السنة وحده.",
                    13, color = ilm.muted, lh = 1.65f,
                )
            }
        }
    }
}

@Composable
private fun SituationNameRow(index: Int, card: NameCard, entry: SituationName, modifier: Modifier, onClick: () -> Unit) {
    val scoped = entry.verses + entry.hadiths > 0
    val label = if (scoped) "${Arabic.supportLabel(entry.verses, entry.hadiths)} هنا"
    else if (card.positions > 0) Arabic.count(card.positions, Arabic.positions) else ""
    SiteCard(modifier, radius = 12.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Sans("$index  ", 13, color = ilm.muted)
                Serif(card.name, 21, color = ilm.gold)
            }
            Sans(label, 13, color = ilm.muted)
        }
        if (card.excerpt.isNotEmpty()) {
            Sans(card.excerpt, 16, color = ilm.cream.copy(alpha = 0.9f), lh = 1.75f, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** /feel/<door>/<situation>/<id> — app/feel/[general]/[sub]/[id]/page.tsx: this situation's verses, then its hadiths. */
@Composable
internal fun NameInSituationScreen(nav: NavController, nameId: Int, situationId: Int) {
    val repo = Content.namesRepo
    NameDetailLoader(nameId, repo.card(nameId)?.name ?: "", { nav.popBackStack() }) { d ->
        NameInSituationContent(nav, d, situationId)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameInSituationContent(nav: NavController, d: NameDetail, situationId: Int) {
    val repo = Content.namesRepo
    val sit = repo.situation(situationId)
    val door = sit?.let { repo.door(it.doorId) }
    val scoped = d.situations.firstOrNull { it.situationId == situationId }
    val versesByI = remember(d) { d.verses.associateBy { it.i } }
    val hadithsByI = remember(d) { d.hadiths.associateBy { it.i } }
    val verses = (scoped?.verses ?: emptyList()).mapNotNull { e -> versesByI[e.i]?.let { ScopedVerse(e, it) } }
    val direct = verses.filter { it.evidence.strength == "direct" }
    val support = verses.filter { it.evidence.strength != "direct" }
    val witnesses = (scoped?.hadiths ?: emptyList()).mapNotNull { e -> hadithsByI[e.i]?.let { ScopedHadith(e, it) } }
    val total = repo.card(d.id)?.positions ?: d.verses.size
    val summary = Arabic.supportLabel(verses.size, witnesses.size)
    val terms = remember(d) { Arabic.nameTerms(d.name) }
    val cols = gridColumns(520)

    NamesPage(d.name, { nav.popBackStack() }) {
        if (sit != null && door != null) {
            padded {
                Crumbs(
                    listOf(
                        "ماذا تشعر الآن؟" to { nav.navigate(NR.Feel) },
                        door.label to { nav.navigate(NR.door(door.id)) },
                        sit.label to { nav.navigate(NR.situation(sit.id)) },
                    ),
                    d.name,
                )
            }
            padded(top = 8.dp) {
                SiteCard(border = ilm.gold.copy(alpha = 0.4f), padding = 20.dp) {
                    Sans(sit.label, 14, color = ilm.gold)
                    Serif(d.name, 32, color = ilm.gold, modifier = Modifier.padding(top = 4.dp))
                    if (sit.situation.isNotEmpty()) Sans(sit.situation, 16, color = ilm.cream.copy(alpha = 0.9f), lh = 1.8f, modifier = Modifier.padding(top = 8.dp))
                    val line = if (summary.isEmpty()) {
                        "لم تُخصَّص آيات أو أحاديث لهذا الاسم في هذا الموقف بعد."
                    } else {
                        "لهذا الموقف من «${d.name}»: $summary" +
                            (if (total > verses.size) " — ومواضعه في القرآن كلها ${Arabic.count(total, Arabic.positions)}" else "") + "."
                    }
                    Sans(line, 16, color = ilm.muted, lh = 1.8f, modifier = Modifier.padding(top = 12.dp))
                    Sans(
                        "كل مواضع «${d.name}» ←", 14, color = ilm.gold,
                        modifier = Modifier.padding(top = 4.dp).clickable { nav.navigate(NR.name(d.id)) }.padding(vertical = 8.dp),
                    )
                }
            }

            if (verses.isNotEmpty()) {
                padded(top = 24.dp) { Serif("من القرآن", 22) }
                cardGrid(direct, cols, top = 12.dp, gap = 16.dp, equal = false) { x, m ->
                    VerseCard(nav, x.verse, d.id, d.name, terms, m, note = x.evidence.bridge, situation = x.evidence.headline, inside = NR.name(d.id, focus = x.verse.i))
                }
                if (support.isNotEmpty()) {
                    padded(top = 32.dp) { Serif("وتؤيّده", 22) }
                    cardGrid(support, cols, top = 12.dp, gap = 16.dp, equal = false) { x, m ->
                        VerseCard(nav, x.verse, d.id, d.name, terms, m, note = x.evidence.bridge, situation = x.evidence.headline, inside = NR.name(d.id, focus = x.verse.i))
                    }
                }
            }

            if (witnesses.isNotEmpty()) {
                padded(top = 32.dp) { Serif("من السنة", 22) }
                cardGrid(witnesses, cols, top = 12.dp, gap = 16.dp, equal = false) { x, m ->
                    WitnessCard(
                        nav, x.hadith, d.id, d.name, m, note = x.evidence.bridge, situation = x.evidence.headline,
                        inside = NR.name(d.id, tab = NameTab.Sunnah, focus = x.hadith.i),
                    )
                }
            }

            if (verses.isEmpty() && witnesses.isEmpty()) {
                padded(top = 24.dp) {
                    SiteCard(padding = 20.dp) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                            Sans("افتح ", 16, color = ilm.cream.copy(alpha = 0.9f))
                            Sans("صفحة «${d.name}»", 16, color = ilm.gold, modifier = Modifier.clickable { nav.navigate(NR.name(d.id)) })
                            Sans(" لتقرأ مواضعه ومتى تدعو به.", 16, color = ilm.cream.copy(alpha = 0.9f))
                        }
                    }
                }
            }

            padded(top = 32.dp) {
                val shape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .clip(shape)
                        .background(ilm.surface)
                        .border(1.dp, ilm.line, shape)
                        .clickable { nav.navigate(NR.situation(sit.id)) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) { Sans("→ بقية الأسماء عند ${sit.label}", 14) }
            }
        }
    }
}

// MARK: - «ما بأنفسهم»

/** الأنفال 53, verbatim from the platform's data/quran.json (the page is named after it). */
private const val ANFUS_AYAH =
    "ذَلِكَ بِأَنَّ اللَّهَ لَمْ يَكُ مُغَيِّرًا نِعْمَةً أَنْعَمَهَا عَلَى قَوْمٍ حَتَّى يُغَيِّرُوا مَا بِأَنْفُسِهِمْ وَأَنَّ اللَّهَ سَمِيعٌ عَلِيمٌ"

/** /feel/anfus — the inner types are sub-categories: a card per type, each opening its own page. */
@Composable
internal fun AnfusScreen(nav: NavController) {
    val repo = Content.namesRepo
    val cols = gridColumns(420)
    NamesPage("ما بأنفسهم", { nav.popBackStack() }) {
        padded {
            SiteCard(border = ilm.gold.copy(alpha = 0.4f), padding = 20.dp) {
                Serif("ما بأنفسهم", 30)
                Box(Modifier.padding(top = 12.dp)) { AyahText(ANFUS_AYAH, size = 22, color = ilm.gold) }
                Sans("[الأنفال: 53]", 13, color = ilm.muted, modifier = Modifier.padding(top = 4.dp))
                Sans("حين يكون العلاج في قلبك لا في ظرفك", 16, color = ilm.cream.copy(alpha = 0.9f), modifier = Modifier.padding(top = 16.dp))
                Box(Modifier.padding(top = 12.dp)) { InnerLegend() }
            }
        }
        padded(top = 28.dp) { Serif("اختر ما في قلبك", 24) }
        cardGrid(repo.inner, cols, top = 12.dp, gap = 10.dp) { g, m ->
            AnfusGroupCard(g, m) { nav.navigate(NR.anfusGroup(g.slug)) }
        }
    }
}

/** «صريح»: the state itself is in the heart · «مشترك»: an outside circumstance, its effect on the heart is part of it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InnerLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InnerMark("صريح"); Sans("الحال نفسها في قلبك.", 14, color = ilm.muted)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InnerMark("مشترك"); Sans("ظرفٌ خارجي، وأثره في قلبك جزءٌ منه.", 14, color = ilm.muted)
        }
    }
}

/** One sub-category of «ما بأنفسهم»: its name, its line and how many situations it holds. */
@Composable
private fun AnfusGroupCard(group: InnerType, modifier: Modifier, onClick: () -> Unit) {
    SiteCard(modifier, padding = 18.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Serif(group.label, 24, color = ilm.gold)
                if (group.description.isNotEmpty()) Sans(group.description, 15, color = ilm.cream.copy(alpha = 0.85f), lh = 1.65f)
                Sans(Arabic.count(group.situations.size, Arabic.situations), 13, color = ilm.muted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = ilm.gold)
        }
    }
}

/** One sub-category of «ما بأنفسهم» and its situations (صريح before مشترك, as in the pack). */
@Composable
internal fun AnfusGroupScreen(nav: NavController, slug: String) {
    val repo = Content.namesRepo
    val group = repo.inner.firstOrNull { it.slug == slug } ?: slug.toIntOrNull()?.let { repo.inner.getOrNull(it - 1) }
    val cols = gridColumns(420)
    NamesPage(group?.label ?: "ما بأنفسهم", { nav.popBackStack() }) {
        if (group != null) {
            padded {
                SiteCard(border = ilm.gold.copy(alpha = 0.4f), padding = 20.dp) {
                    Sans("ما بأنفسهم", 14, color = ilm.gold)
                    Serif(group.label, 30)
                    if (group.description.isNotEmpty()) Sans(group.description, 16, color = ilm.muted, lh = 1.7f, modifier = Modifier.padding(top = 4.dp))
                    Box(Modifier.padding(top = 12.dp)) { InnerLegend() }
                }
            }
            val rows = group.situations.mapNotNull { ref -> repo.situation(ref.id)?.let { it to ref.level } }
            cardGrid(rows, cols, top = 16.dp, gap = 8.dp) { (s, level), m ->
                SituationRow(s, m, mark = level, doorLabel = repo.door(s.doorId)?.label) { nav.navigate(NR.situation(s.id)) }
            }
        }
    }
}
