package com.pharmjeed.ilmminalkitab.features.names

import androidx.compose.foundation.ExperimentalFoundationApi
import com.pharmjeed.ilmminalkitab.account.HiddenNotice
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.SavedKey
import com.pharmjeed.ilmminalkitab.account.FavoritePill
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.NameDetail
import com.pharmjeed.ilmminalkitab.packs.Situation
import com.pharmjeed.ilmminalkitab.packs.Verse
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.BrandMark
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.ui.isWide
import com.pharmjeed.ilmminalkitab.util.Arabic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Names with more positions than this are browsed per surah (e.g. «الله»). */
private const val BIG_THRESHOLD = 80

/** Inside a big name, a surah with more positions than this is split into parts. */
private const val PART_SIZE = 60

private class SurahGroup(val no: Int, val name: String, var count: Int, val first: Int)

private class TabItem(val key: NameTab, val label: String, val count: Int? = null)

/** What a big name shows: one surah (a part of it when long). */
private class BigView(val shownSurah: Int, val inSurah: List<Verse>, val nParts: Int, val part: Int, val shown: List<Verse>)

private fun bigView(verses: List<Verse>, groups: List<SurahGroup>, surah: Int, part: Int): BigView {
    // the surah shown may have lost its last position: fall back to the first surah
    val shownSurah = if (groups.any { it.no == surah }) surah else (groups.firstOrNull()?.no ?: 0)
    val inSurah = verses.filter { it.s == shownSurah }
    val nParts = maxOf(1, Math.ceil(inSurah.size.toDouble() / PART_SIZE).toInt())
    val p = part.coerceIn(1, nParts)
    val from = minOf((p - 1) * PART_SIZE, inSurah.size)
    val to = minOf(p * PART_SIZE, inSurah.size)
    return BigView(shownSurah, inSurah, nParts, p, inSurah.subList(from, to))
}

/** /names/<id> — the name page. */
@Composable
internal fun NamePageScreen(nav: NavController, nameId: Int, tab: String?, focus: Int) {
    val repo = Content.namesRepo
    NameDetailLoader(nameId, repo.card(nameId)?.name ?: "", { nav.popBackStack() }) { d ->
        NamePageContent(nav, d, NameTab.from(tab), focus)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun NamePageContent(nav: NavController, detail: NameDetail, initialTab: NameTab?, focus: Int) {
    val repo = Content.namesRepo
    val card = repo.card(detail.id)
    val terms = remember(detail) { Arabic.nameTerms(detail.name) }
    val needs = remember(detail) { directNeedsByVerse(detail) }
    val groups = remember(detail) {
        val gs = ArrayList<SurahGroup>()
        for (v in detail.verses) {
            val last = gs.lastOrNull()
            if (last != null && last.no == v.s) last.count++ else gs.add(SurahGroup(v.s, v.surah, 1, v.i))
        }
        gs
    }
    val sits = remember(detail) {
        val seen = HashSet<Int>()
        detail.situations.mapNotNull { s -> if (seen.add(s.situationId)) repo.situation(s.situationId) else null }
    }
    val big = (card?.positions ?: detail.verses.size) > BIG_THRESHOLD
    val startTab = if (initialTab == NameTab.Sunnah && detail.sunnah == null) NameTab.Verses else (initialTab ?: NameTab.Verses)
    var tab by remember { mutableStateOf(startTab) }

    // a focused verse of a big name opens its surah and part
    val focusVerse = if (focus >= 0 && startTab == NameTab.Verses) detail.verses.firstOrNull { it.i == focus } else null
    var surah by remember { mutableIntStateOf(focusVerse?.s ?: (groups.firstOrNull()?.no ?: 0)) }
    var part by remember {
        mutableIntStateOf(
            if (focusVerse == null) 1 else (detail.verses.filter { it.s == focusVerse.s }.indexOfFirst { it.i == focus }.coerceAtLeast(0) / PART_SIZE + 1),
        )
    }

    val cols = gridColumns(520)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val belowTabs = with(density) { -96.dp.roundToPx() }
    val headerCount = 1 + (if (sits.isNotEmpty()) 1 else 0) + 1

    val tabs = buildList {
        add(TabItem(NameTab.Verses, "الآيات", card?.positions ?: detail.verses.size))
        if (detail.sunnah != null) add(TabItem(NameTab.Sunnah, "في السنة", detail.hadiths.size))
        add(TabItem(NameTab.Teaches, "ماذا يعلّمني"))
        add(TabItem(NameTab.Recall, "متى أستحضره"))
        add(TabItem(NameTab.Pray, "متى أدعو به"))
        add(TabItem(NameTab.Summary, "الزبدة"))
    }

    val sunnahCard = detail.sunnah?.card.orEmpty()
    // a verse's row inside the verses list (the cards are laid out [cols] to a row)
    fun rowOfVerse(i: Int): Int = (detail.verses.indexOfFirst { it.i == i }.coerceAtLeast(0)) / cols

    LaunchedEffect(Unit) {
        if (focus >= 0) {
            delay(350)
            val target = when {
                tab == NameTab.Sunnah -> {
                    val pos = detail.hadiths.indexOfFirst { it.i == focus }.coerceAtLeast(0)
                    headerCount + (if (sunnahCard.isNotEmpty()) 1 else 0) + 1 + pos / cols
                }
                tab == NameTab.Verses && !big -> headerCount + rowOfVerse(focus)
                tab == NameTab.Verses && big -> {
                    val bv = bigView(detail.verses, groups, surah, part)
                    headerCount + 2 + bv.shown.indexOfFirst { it.i == focus }.coerceAtLeast(0) / cols
                }
                else -> -1
            }
            if (target >= 0) listState.animateScrollToItem(target, belowTabs)
        }
    }

    NamesPage(card?.name ?: detail.name, { nav.popBackStack() }, listState) {
        padded(top = 8.dp) {
            Box(Modifier.padding(bottom = if (sits.isEmpty()) 24.dp else 0.dp)) { NameHero(nav, detail) }
        }
        if (sits.isNotEmpty()) padded(top = 24.dp) { Box(Modifier.padding(bottom = 24.dp)) { SituationChips(nav, sits) } }

        stickyHeader(key = "tabs") { TabBar(tabs, tab) { tab = it } }

        when (tab) {
            NameTab.Verses -> if (big) {
                val bv = bigView(detail.verses, groups, surah, part)
                val current = groups.firstOrNull { it.no == bv.shownSurah }
                val idx = groups.indexOfFirst { it.no == bv.shownSurah }.coerceAtLeast(0)
                padded(top = 24.dp) { BigNotice(detail, card?.positions, card?.surahs, groups.size, current, bv) }
                padded(top = 16.dp) { SurahMenu(groups, current) { surah = it; part = 1 } }
                cardGrid(bv.shown, cols, top = 16.dp, gap = 16.dp, equal = false) { v, m ->
                    VerseCard(nav, v, detail.id, detail.name, terms, m, needs = needs[v.i] ?: emptyList())
                }
                if (bv.nParts > 1) {
                    padded(top = 16.dp) {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (k in 1..bv.nParts) {
                                val on = k == bv.part
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(if (on) ilm.gold else Color.Transparent)
                                        .border(1.dp, if (on) ilm.gold else ilm.line, CircleShape)
                                        .clickable { part = k }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) { Sans("$k", 14, color = if (on) ilm.bg else ilm.muted, lh = 1.3f) }
                            }
                        }
                    }
                }
                padded(top = 16.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        if (idx > 0) {
                            val g = groups[idx - 1]
                            SecondaryPill("→ ${g.name} (${g.count})", compact = true) { surah = g.no; part = 1 }
                        } else Box {}
                        if (idx < groups.size - 1) {
                            val g = groups[idx + 1]
                            SecondaryPill("${g.name} (${g.count}) ←", compact = true) { surah = g.no; part = 1 }
                        }
                    }
                }
            } else {
                cardGrid(detail.verses, cols, top = 24.dp, gap = 16.dp, equal = false) { v, m ->
                    VerseCard(nav, v, detail.id, detail.name, terms, m, needs = needs[v.i] ?: emptyList())
                }
                if (groups.isNotEmpty()) {
                    padded(top = 24.dp) {
                        SurahIndex(groups) { g -> scope.launch { listState.animateScrollToItem(headerCount + rowOfVerse(g.first), belowTabs) } }
                    }
                }
            }

            NameTab.Sunnah -> {
                if (sunnahCard.isNotEmpty()) {
                    padded(top = 24.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Sans("بطاقة الاسم في السنة", 13, color = ilm.gold)
                            TextBlock(sunnahCard)
                        }
                    }
                }
                padded(top = 32.dp) { Serif("الشواهد — ${Arabic.count(detail.hadiths.size, Arabic.witnesses)}", 22) }
                cardGrid(detail.hadiths, cols, top = 12.dp, gap = 16.dp, equal = false) { h, m ->
                    WitnessCard(nav, h, detail.id, detail.name, m)
                }
                val e = detail.sunnah
                val sections = listOf(
                    "ماذا يعلّمني هذا الاسم عن الله (من السنة)؟" to e?.teaches,
                    "متى أستحضر الاسم؟" to e?.whenRecall,
                    "متى أدعو به؟" to e?.whenPray,
                    "بنود الدعاء بالمأثور" to e?.duaItems,
                    "الزبدة" to e?.summary,
                )
                sections.forEach { (title, text) ->
                    if (!text.isNullOrBlank()) {
                        padded(top = 32.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Serif(title, 22)
                                TextBlock(text)
                            }
                        }
                    }
                }
            }

            NameTab.Teaches -> padded(top = 24.dp) { TextBlock(detail.teaches) }
            NameTab.Recall -> padded(top = 24.dp) { TextBlock(detail.whenRecall) }
            NameTab.Pray -> padded(top = 24.dp) { TextBlock(detail.whenPray) }
            NameTab.Summary -> padded(top = 24.dp) { TextBlock(detail.summary) }
        }

        padded(top = 40.dp) { PrevNext(nav, detail.id) }
    }
}

// MARK: - hero, chips, tab bar

/** components/names/NameHero.tsx */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameHero(nav: NavController, detail: NameDetail) {
    val card = Content.namesRepo.card(detail.id)
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ilm.surface)
            .border(1.dp, ilm.line, shape),
    ) {
        BrandMark(ilm.gold.copy(alpha = 0.05f), Modifier.align(Alignment.TopEnd).offset(x = (-140).dp, y = (-140).dp).size(400.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 32.dp)) {
            Sans("الاسم رقم ${detail.id}", 14, color = ilm.gold)
            Serif(detail.name, 40, modifier = Modifier.padding(top = 8.dp))
            if (detail.meaning.isNotEmpty()) {
                SelectionContainer {
                    androidx.compose.material3.Text(
                        richText(detail.meaning),
                        Modifier.fillMaxWidth().padding(top = 16.dp),
                        style = AppFont.sans(19, color = ilm.cream.copy(alpha = 0.9f), lineHeight = 1.8f),
                    )
                }
            }
            FlowRow(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("${card?.positions ?: detail.verses.size}", "موضعًا")
                Stat("${card?.surahs ?: 0}", "سورة")
                Stat(if (detail.compound) "مركّب" else "مفرد", if (detail.compound) "صيغة مركّبة" else "اسم مفرد")
            }
            FlowRow(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FavoritePill(SavedKey.Name(detail.id), detail.name)
                // LISTEN_HOOK: ListenPill — «مشغّل الصوت» (later)
                SharePill(Arabic.nameTitle(detail.name), "${detail.name} — مواضعه في القرآن ومتى يُدعى به", nameUrl(detail.id))
                PrimaryPill("اسأل عن هذا الاسم", compact = true) { nav.navigate(NR.ask("ما الذي يعلّمني اسم ${detail.name} ومتى أدعو به؟")) }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .clip(shape)
            .background(ilm.bg.copy(alpha = 0.4f))
            .border(1.dp, ilm.line, shape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Sans(value, 20, color = ilm.gold, lh = 1.3f)
        Sans(label, 12, color = ilm.muted, lh = 1.3f)
    }
}

/** components/feel/NameCategoryChips.tsx — «ادعُ به حين:» the situations this name belongs to. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SituationChips(nav: NavController, sits: List<Situation>) {
    SiteCard(radius = 12.dp) {
        Sans("ادعُ به حين:", 13, color = ilm.gold)
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sits.forEach { s -> GoldChip(s.label) { nav.navigate(NR.situation(s.id)) } }
        }
    }
}

/** components/names/NameTabs.tsx — the sticky tab bar; the selected tab scrolls into the middle. */
@Composable
private fun TabBar(tabs: List<TabItem>, selected: NameTab, onSelect: (NameTab) -> Unit) {
    val scroll = rememberScrollState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var viewport by remember { mutableIntStateOf(0) }
    val centers = remember { mutableStateMapOf<NameTab, Float>() }
    val center = centers[selected]
    LaunchedEffect(selected, viewport, center, scroll.maxValue) {
        if (center == null || viewport == 0) return@LaunchedEffect
        val v = viewport.toFloat()
        val target = if (rtl) scroll.maxValue + v / 2f - center else center - v / 2f
        scroll.animateScrollTo(target.roundToInt().coerceIn(0, scroll.maxValue))
    }
    Box(Modifier.fillMaxWidth().background(ilm.bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { viewport = it.width }
                .horizontalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEach { item ->
                val on = item.key == selected
                Row(
                    Modifier
                        .onGloballyPositioned { centers[item.key] = it.positionInParent().x + it.size.width / 2f }
                        .clip(CircleShape)
                        .background(if (on) ilm.gold else Color.Transparent)
                        .clickable { onSelect(item.key) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Sans(item.label, 14, color = if (on) ilm.bg else ilm.muted, weight = if (on) FontWeight.Medium else FontWeight.Normal, lh = 1.3f)
                    if (item.count != null) Sans("${item.count}", 12, color = (if (on) ilm.bg else ilm.muted).copy(alpha = 0.8f), lh = 1.3f)
                }
            }
        }
        Rule(Modifier.align(Alignment.BottomCenter))
    }
}

// MARK: - «الآيات»

/** The note above a big name's verses: how many positions, and which surah is shown. */
@Composable
private fun BigNotice(detail: NameDetail, positions: Int?, surahs: Int?, groupCount: Int, current: SurahGroup?, bv: BigView) {
    val gold = ilm.gold
    val text = buildAnnotatedString {
        append("لهذا الاسم ")
        withStyle(SpanStyle(color = gold)) { append("${positions ?: detail.verses.size}") }
        append(" موضعًا في ")
        withStyle(SpanStyle(color = gold)) { append("${surahs ?: groupCount}") }
        append(" سورة؛ تُعرض مواضعه سورةً سورة. المعروض الآن: ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(current?.name ?: "") }
        append(" (${bv.inSurah.size} موضعًا")
        if (bv.nParts > 1) append(" — الجزء ${bv.part} من ${bv.nParts}، المواضع ${bv.shown.firstOrNull()?.i ?: 0}–${bv.shown.lastOrNull()?.i ?: 0}")
        append("). اختر سورة أخرى من الفهرس.")
    }
    SiteCard(radius = 12.dp, border = ilm.gold.copy(alpha = 0.4f), fill = ilm.gold.copy(alpha = 0.1f)) {
        SansA(text, 14, lh = 1.75f)
    }
}

/** «السور الواردة» as a menu: the surah shown, the others to pick. */
@Composable
private fun SurahMenu(groups: List<SurahGroup>, current: SurahGroup?, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        SiteCard(radius = 12.dp, padding = 12.dp, onClick = { open = true }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sans("السور الواردة", 13, color = ilm.gold, modifier = Modifier.weight(1f))
                Sans("${current?.no ?: 0}. ${current?.name ?: ""}", 15)
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = ilm.muted, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            groups.forEach { g ->
                DropdownMenuItem(
                    text = { Text("${g.no}. ${g.name} (${g.count})", style = AppFont.sans(15, color = ilm.cream)) },
                    onClick = { open = false; onPick(g.no) },
                )
            }
        }
    }
}

/** components/names/SurahIndex.tsx — «السور الواردة»: tap a surah to jump to its first position. */
@Composable
private fun SurahIndex(groups: List<SurahGroup>, onSelect: (SurahGroup) -> Unit) {
    SiteCard(radius = 12.dp, padding = 12.dp) {
        Sans("السور الواردة", 13, color = ilm.gold, modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp))
        groups.forEach { g ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(g) }.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SansA(
                    marked("${g.no}. " to ilm.muted, g.name to ilm.cream), 15, modifier = Modifier.weight(1f),
                )
                Sans("${g.count}", 13, color = ilm.muted)
            }
        }
    }
}

// MARK: - previous / next

/** components/names/NamePageContent.tsx PrevNext. */
@Composable
private fun PrevNext(nav: NavController, id: Int) {
    val all = Content.namesRepo.names
    val i = all.indexOfFirst { it.id == id }
    if (i < 0) return
    val prev = all.getOrNull(i - 1)
    val next = all.getOrNull(i + 1)
    val wide = isWide()
    val prevCell: @Composable (Modifier) -> Unit = { m ->
        if (prev != null) {
            SiteCard(m, radius = 12.dp, onClick = { nav.navigate(NR.name(prev.id)) }) {
                Sans("→ السابق · ${prev.id}", 13, color = ilm.muted)
                Serif(prev.name, 21, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    val nextCell: @Composable (Modifier) -> Unit = { m ->
        if (next != null) {
            SiteCard(m, radius = 12.dp, onClick = { nav.navigate(NR.name(next.id)) }) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Sans("${next.id} · التالي ←", 13, color = ilm.muted)
                    Serif(next.name, 21, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    if (wide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { prevCell(Modifier.fillMaxWidth()) }
            Box(Modifier.weight(1f)) { nextCell(Modifier.fillMaxWidth()) }
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            prevCell(Modifier.fillMaxWidth())
            nextCell(Modifier.fillMaxWidth())
        }
    }
}

/**
 * One Quran position of a name (key "<nameId>:<surah>:<ayah>"), alone: the same card as the name page and a
 * link to all the name's positions (opened from the hidden lists later).
 */
@Composable
internal fun NamePositionScreen(nav: NavController, nameId: Int, surah: Int, ayah: Int) {
    val repo = Content.namesRepo
    NameDetailLoader(nameId, repo.card(nameId)?.name ?: "", { nav.popBackStack() }) { d ->
        val verse = d.verses.firstOrNull { it.s == surah && it.a == ayah }
        if (verse == null && HiddenStore.isHiddenPosition(nameId, surah, ayah)) {
            // hidden from everyone by the owner (opened from a link or «محفوظاتي»)
            NamesPage(repo.card(nameId)?.name ?: d.name, { nav.popBackStack() }) { padded(top = 16.dp) { HiddenNotice() } }
            return@NameDetailLoader
        }
        NamesPage(repo.card(nameId)?.name ?: d.name, { nav.popBackStack() }) {
            padded {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Serif(d.name, 30, color = ilm.gold)
                    if (verse != null) Sans("موضع واحد من مواضعه: ${verse.surah} ${verse.a}", 15, color = ilm.muted)
                    Sans(
                        "كل مواضع الاسم ←", 15, color = ilm.gold, weight = FontWeight.Medium,
                        modifier = Modifier.clickable { nav.navigate(NR.name(d.id, focus = verse?.i)) }.padding(vertical = 8.dp),
                    )
                }
            }
            padded(top = 16.dp) {
                if (verse != null) {
                    VerseCard(nav, verse, d.id, d.name, Arabic.nameTerms(d.name), needs = directNeedsByVerse(d)[verse.i] ?: emptyList())
                } else {
                    SiteCard(padding = 20.dp) { Sans("لم يُعثر على هذا الموضع في مواضع الاسم.", 16, color = ilm.muted) }
                }
            }
        }
    }
}
