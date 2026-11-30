@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import com.pharmjeed.ilmminalkitab.account.HiddenMark
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.SunanDayFile
import com.pharmjeed.ilmminalkitab.packs.SunanDayItem
import com.pharmjeed.ilmminalkitab.packs.SunanDayPeriod
import com.pharmjeed.ilmminalkitab.packs.SunanDeed
import com.pharmjeed.ilmminalkitab.packs.SunanDeedItem
import com.pharmjeed.ilmminalkitab.packs.SunanDeedsFile
import com.pharmjeed.ilmminalkitab.packs.SunanStore
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

// «برنامج اليوم والليلة» (day → main category → time) and «ماذا يجلب هذا العمل؟» (deeds → kind → category → deed).

private val SunanDayPeriod.itemsCount: Int get() = times.sumOf { it.items.size }

/** «15 تصنيفًا · 452 سنّة». */
private val SunanDayPeriod.countLine: String
    get() = "${SunanText.count(times.size, SunanText.categories)} · ${SunanText.count(itemsCount, SunanText.sunan)}"

/** «بالذهبي: ماذا تفعل · بالأخضر: ثمرته». */
@Composable
private fun DayLegend(prefix: String = "", size: Int) {
    val c = ilm
    val s = buildAnnotatedString {
        append(prefix)
        withStyle(SpanStyle(color = c.gold)) { append("بالذهبي: ماذا تفعل") }
        append(" · ")
        withStyle(SpanStyle(color = c.result)) { append("بالأخضر: ثمرته") }
    }
    Text(s, style = AppFont.sans(size, color = c.muted), modifier = Modifier.fillMaxWidth())
}

/** /sunan/day — the three main categories only; their sub-categories and sunan open on the next pages. */
@Composable
fun SunanDayScreen() {
    SunanScreen(SunanText.dayTitle) {
        SunanLoader("day", { SunanStore.day() }) { day -> DayContent(day) }
    }
}

@Composable
private fun DayContent(day: SunanDayFile) {
    val c = ilm
    val sn = rememberSunanNav()
    val total = day.periods.sumOf { it.itemsCount }
    CrumbsView(listOf(SunanHomeCrumb), SunanText.dayTitle, bottom = 0)
    SunanHeaderBox(gold = true) {
        Text(SunanText.dayTitle, style = AppFont.serif(30, color = c.cream))
        Text(SunanText.dayLead, style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 12.dp))
        Column(Modifier.padding(top = 8.dp)) { DayLegend("${SunanText.count(total, SunanText.sunan)} — ", 14) }
    }
    Gap(32)
    SunanHeading("اختر ما يناسبك", 24)
    Gap(16)
    SunanGrid(day.periods, gridColumns(420), gap = 12.dp) { p, m -> DayPeriodCard(p, m) { sn.go(SunanRoutes.dayPeriod(p.id)) } }
}

/** One main category: its ordinal, name, the first sub-categories, and the counts. */
@Composable
private fun DayPeriodCard(period: SunanDayPeriod, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    val parts = SunanText.periodParts(period.title)
    val names = period.times.take(4).joinToString(" · ") { it.title } + if (period.times.size > 4) " …" else ""
    SunanBox(modifier, border = c.gold.copy(alpha = 0.45f), h = 20.dp, v = 20.dp, radius = 16.dp, spacing = 8.dp, onClick = onClick) {
        parts.first?.let { Text(it, style = AppFont.sans(14, color = c.gold)) }
        Text(parts.second, style = AppFont.serif(26, color = c.cream))
        Text(names, style = AppFont.sans(14, color = c.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        SunanLine(Modifier.padding(top = 4.dp))
        OpenFooter(period.countLine)
    }
}

/** A main category of the programme: its sub-categories (times / situations) with their counts — no sunan here. */
@Composable
fun SunanDayPeriodScreen(periodId: Int) {
    SunanScreen(SunanText.dayTitle) {
        SunanLoader("day", { SunanStore.day() }) { day -> DayPeriodContent(day, periodId) }
    }
}

@Composable
private fun DayPeriodContent(day: SunanDayFile, periodId: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val k = day.periods.indexOfFirst { it.id == periodId }
    if (k < 0) {
        SunanUnavailable()
        return
    }
    val period = day.periods[k]
    val parts = SunanText.periodParts(period.title)
    val prev = day.periods.getOrNull(k - 1)
    val next = day.periods.getOrNull(k + 1)
    CrumbsView(listOf(SunanHomeCrumb, Crumb(SunanText.dayTitle, SunanRoutes.Day)), parts.second)
    SunanHeaderBox(gold = true) {
        parts.first?.let { Text(it, style = AppFont.sans(14, color = c.gold)) }
        Text(parts.second, style = AppFont.serif(30, color = c.cream))
        Text(
            "${period.countLine} — اختر ما يناسب وقتك أو موقفك:",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
        )
    }
    Gap(16)
    SunanGrid(period.times, gridColumns(360)) { tm, m ->
        SunanBox(m, onClick = { sn.go(SunanRoutes.dayTime(tm.id)) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tm.title, style = AppFont.serif(18, color = c.cream), modifier = Modifier.weight(1f))
                Text("${SunanText.count(tm.items.size, SunanText.sunan)} ←", style = AppFont.sans(12, color = c.gold), softWrap = false)
            }
        }
    }
    Gap(32)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (prev != null) SunanBackLink("→ ${SunanText.periodParts(prev.title).second}") { sn.replace(SunanRoutes.dayPeriod(prev.id)) }
        SunanBackLink(SunanText.dayTitle) { sn.go(SunanRoutes.Day) }
        if (next != null) SunanBackLink("${SunanText.periodParts(next.title).second} ←") { sn.replace(SunanRoutes.dayPeriod(next.id)) }
    }
}

/** /sunan/day/<time> — every item of a time, then previous · its category · next (siblings within the same main category). */
@Composable
fun SunanDayTimeScreen(timeId: Int) {
    SunanScreen(SunanText.dayTitle) {
        SunanLoader("day", { SunanStore.day() }) { day -> DayTimeContent(day, timeId) }
    }
}

@Composable
private fun DayTimeContent(day: SunanDayFile, timeId: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val period = day.periods.firstOrNull { p -> p.times.any { it.id == timeId } }
    val k = period?.times?.indexOfFirst { it.id == timeId } ?: -1
    if (period == null || k < 0) {
        SunanUnavailable()
        return
    }
    val times = period.times
    val time = times[k]
    val prev = times.getOrNull(k - 1)
    val next = times.getOrNull(k + 1)
    val periodName = SunanText.periodParts(period.title).second
    CrumbsView(
        listOf(SunanHomeCrumb, Crumb(SunanText.dayTitle, SunanRoutes.Day), Crumb(periodName, SunanRoutes.dayPeriod(period.id))),
        time.title,
    )
    SunanHeaderBox(gold = true) {
        Text(period.title, style = AppFont.sans(14, color = c.gold))
        Text(time.title, style = AppFont.serif(30, color = c.cream))
        Text(
            "${SunanText.count(time.items.size, SunanText.sunan)}، «ابدأ بهذه» أولًا كما رتّبها البرنامج:",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
        )
        Column(Modifier.padding(top = 4.dp)) { DayLegend(size = 12) }
    }
    Gap(16)
    // sunan the super admin hid from everyone are dropped for everyone else
    SunanGrid(time.items.filter { !HiddenStore.concealsSunnah(it.fp) }.withIndex().toList(), gridColumns(420), gap = 12.dp) { iv, m ->
        HiddenMark(HiddenStore.isHiddenSunnah(iv.value.fp), m) { DayCard(iv.value, iv.index + 1, Modifier) }
    }
    Gap(32)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (prev != null) SunanBackLink("→ ${prev.title}") { sn.replace(SunanRoutes.dayTime(prev.id)) }
        SunanBackLink(periodName) { sn.go(SunanRoutes.dayPeriod(period.id)) }
        if (next != null) SunanBackLink("${next.title} ←") { sn.replace(SunanRoutes.dayTime(next.id)) }
    }
}

/** SunanDayCard — «ماذا تفعل» in gold → «ثمرته» in green, «طريقة التطبيق», the source, and «تنفعك في» chips. */
@Composable
private fun DayCard(item: SunanDayItem, n: Int, modifier: Modifier) {
    val c = ilm
    val sn = rememberSunanNav()
    val star = item.star == true
    val needs = (item.needIds ?: emptyList()).mapNotNull { Content.sunanRepo.need(it) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, if (star) c.gold.copy(alpha = 0.45f) else c.line, shape),
    ) {
        Column(
            Modifier.fillMaxWidth().clickable { sn.go(SunanRoutes.item(item.fp, item.stateId)) }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$n", style = AppFont.sans(12, color = c.muted))
                if (star) StarBadge()
            }
            Text(SunanText.todo(item.todo, item.fruit, c), style = AppFont.sans(18))
            item.apply?.let { ApplyBox(it) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Text(SunanText.sourceOf(item.grade, item.srcLabel), style = AppFont.sans(12, color = c.muted), modifier = Modifier.weight(1f))
                Text("التفاصيل والنص ←", style = AppFont.sans(12, color = c.gold), softWrap = false)
            }
        }
        if (needs.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("تنفعك في:", style = AppFont.sans(12, color = c.muted), modifier = Modifier.padding(vertical = 7.dp))
                needs.forEach { nd -> SunanChip(nd.title) { sn.go(SunanRoutes.need(nd.id)) } }
            }
        }
    }
}

// MARK: - deeds

/** A sub-category of a kind («الأخلاق», «ذنوب اللسان»…) with its deeds. */
private class DeedCategory(val name: String, val deeds: List<SunanDeed>)

/** The sub-categories of a kind, in sheet order, each with its deeds. */
private fun deedCategories(file: SunanDeedsFile, kind: String): List<DeedCategory> {
    val order = ArrayList<String>()
    val map = HashMap<String, ArrayList<SunanDeed>>()
    for (d in file.deeds) {
        if (d.kind != kind) continue
        val cat = d.category ?: continue
        if (cat !in map) { order.add(cat); map[cat] = ArrayList() }
        map[cat]!!.add(d)
    }
    return order.map { DeedCategory(it, map[it]!!) }
}

private val SunanDeedsFile.categorised: Boolean get() = deeds.isNotEmpty() && deeds.all { it.category != null }

/** Crumbs of a deed page: through its kind and sub-category when the pack has them. */
private fun deedTrail(file: SunanDeedsFile, deed: SunanDeed): List<Crumb> {
    val cat = deed.category ?: return listOf(SunanHomeCrumb, Crumb(SunanText.deedsTitle, SunanRoutes.Deeds))
    val idx = deedCategories(file, deed.kind).indexOfFirst { it.name == cat }.coerceAtLeast(0)
    return listOf(
        SunanHomeCrumb,
        Crumb(SunanText.deedsTitle, SunanRoutes.Deeds),
        Crumb(SunanText.deedKindTitle(deed.kind), SunanRoutes.deedKind(deed.kind)),
        Crumb(cat, SunanRoutes.deedCategory(deed.kind, idx)),
    )
}

/** /sunan/deeds — «فهرس الأعمال»: the two main categories only (good deeds · sins), or the single list when the pack has no categories. */
@Composable
fun SunanDeedsScreen() {
    SunanScreen(SunanText.deedsTitle) {
        SunanLoader("deeds", { SunanStore.deeds() }) { file -> DeedsContent(file) }
    }
}

@Composable
private fun DeedsContent(file: SunanDeedsFile) {
    val c = ilm
    val sn = rememberSunanNav()
    val good = file.deeds.filter { !it.sin }
    val sins = file.deeds.filter { it.sin }
    CrumbsView(listOf(SunanHomeCrumb), SunanText.deedsTitle, bottom = 0)
    SunanHeaderBox(gold = true) {
        Text(SunanText.deedsTitle, style = AppFont.serif(30, color = c.cream))
        Text(SunanText.deedsLead, style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 12.dp))
        Text(
            "${SunanText.deedKind("good")}: ${SunanText.count(good.size, SunanText.deeds)} · ${SunanText.deedKind("sin")}: ${SunanText.count(sins.size, SunanText.deeds)}",
            style = AppFont.sans(14, color = c.muted), modifier = Modifier.padding(top = 8.dp),
        )
    }
    if (file.categorised) {
        Gap(32)
        SunanHeading("اختر ما يناسبك", 24)
        Gap(16)
        val kinds = listOf("good", "sin").filter { deedCategories(file, it).isNotEmpty() }
        SunanGrid(kinds, gridColumns(420), gap = 12.dp) { kind, m ->
            val cats = deedCategories(file, kind)
            DeedKindCard(kind, cats.sumOf { it.deeds.size }, cats.map { it.name }, m) { sn.go(SunanRoutes.deedKind(kind)) }
        }
    } else {
        if (good.isNotEmpty()) {
            Gap(32)
            SunanHeading("${SunanText.deedKind("good")}: ماذا يجلب لك؟", 24)
            Gap(16)
            SunanGrid(good, gridColumns(420), gap = 12.dp) { d, m -> DeedCard(d, m) { sn.go(SunanRoutes.deed(d.id)) } }
        }
        if (sins.isNotEmpty()) {
            Gap(40)
            SunanHeading("${SunanText.deedKind("sin")}: ماذا يجرّ عليك؟", 24)
            Gap(16)
            SunanGrid(sins, gridColumns(420), gap = 12.dp) { d, m -> DeedCard(d, m) { sn.go(SunanRoutes.deed(d.id)) } }
        }
    }
}

/** A main category of «ماذا يجلب هذا العمل؟»: good deeds or sins, with the names of its sub-categories. */
@Composable
private fun DeedKindCard(kind: String, deeds: Int, categories: List<String>, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    val sin = kind == "sin"
    SunanBox(
        modifier, border = if (sin) c.line else c.gold.copy(alpha = 0.45f), avoid = sin,
        h = 20.dp, v = 20.dp, radius = 16.dp, spacing = 8.dp, onClick = onClick,
    ) {
        Text(SunanText.deedKindTitle(kind), style = AppFont.serif(26, color = if (sin) c.cream else c.gold))
        Text(SunanText.deedKindQuestion(kind), style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)))
        Text(categories.joinToString(" · "), style = AppFont.sans(14, color = c.muted), maxLines = 3, overflow = TextOverflow.Ellipsis)
        SunanLine(Modifier.padding(top = 4.dp))
        OpenFooter("${SunanText.count(categories.size, SunanText.categories)} · ${SunanText.count(deeds, SunanText.deeds)}")
    }
}

/** Good deeds or sins: their sub-categories, each with its deeds' names — no fruits here. */
@Composable
fun SunanDeedKindScreen(kind: String) {
    SunanScreen(SunanText.deedsTitle) {
        SunanLoader("deeds", { SunanStore.deeds() }) { file -> DeedKindContent(file, kind) }
    }
}

@Composable
private fun DeedKindContent(file: SunanDeedsFile, kind: String) {
    val c = ilm
    val sn = rememberSunanNav()
    val sin = kind == "sin"
    val cats = deedCategories(file, kind)
    val other = if (sin) "good" else "sin"
    CrumbsView(listOf(SunanHomeCrumb, Crumb(SunanText.deedsTitle, SunanRoutes.Deeds)), SunanText.deedKindTitle(kind))
    SunanHeaderBox(gold = !sin, avoid = sin) {
        Text(SunanText.deedsTitle, style = AppFont.sans(14, color = c.gold))
        Text(SunanText.deedKindTitle(kind), style = AppFont.serif(30, color = c.cream))
        Text(
            "${SunanText.count(cats.size, SunanText.categories)} · ${SunanText.count(cats.sumOf { it.deeds.size }, SunanText.deeds)} — ${SunanText.deedKindQuestion(kind)} اختر:",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
        )
    }
    Gap(16)
    SunanGrid(cats.withIndex().toList(), gridColumns(420)) { iv, m ->
        val cat = iv.value
        SunanBox(m, border = if (sin) c.line else c.gold.copy(alpha = 0.35f), avoid = sin, spacing = 6.dp, onClick = { sn.go(SunanRoutes.deedCategory(kind, iv.index)) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(cat.name, style = AppFont.serif(20, color = c.cream), modifier = Modifier.weight(1f))
                Text("${SunanText.count(cat.deeds.size, SunanText.deeds)} ←", style = AppFont.sans(12, color = c.gold), softWrap = false)
            }
            Text(cat.deeds.joinToString(" · ") { it.title }, style = AppFont.sans(13, color = c.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    Gap(32)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SunanBackLink(SunanText.deedsTitle) { sn.go(SunanRoutes.Deeds) }
        if (deedCategories(file, other).isNotEmpty()) SunanBackLink("${SunanText.deedKindTitle(other)} ←") { sn.replace(SunanRoutes.deedKind(other)) }
    }
}

/** One sub-category («الأخلاق», «ذنوب اللسان»…): its deeds as cards; a deed opens its fruits. */
@Composable
fun SunanDeedCategoryScreen(kind: String, idx: Int) {
    SunanScreen(SunanText.deedsTitle) {
        SunanLoader("deeds", { SunanStore.deeds() }) { file -> DeedCategoryContent(file, kind, idx) }
    }
}

@Composable
private fun DeedCategoryContent(file: SunanDeedsFile, kind: String, idx: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val cats = deedCategories(file, kind)
    val cat = cats.getOrNull(idx)
    if (cat == null) {
        SunanUnavailable()
        return
    }
    val sin = kind == "sin"
    val prev = cats.getOrNull(idx - 1)
    val next = cats.getOrNull(idx + 1)
    CrumbsView(
        listOf(SunanHomeCrumb, Crumb(SunanText.deedsTitle, SunanRoutes.Deeds), Crumb(SunanText.deedKindTitle(kind), SunanRoutes.deedKind(kind))),
        cat.name,
    )
    SunanHeaderBox(gold = !sin, avoid = sin) {
        Text(SunanText.deedKindTitle(kind), style = AppFont.sans(14, color = if (sin) c.muted else c.gold))
        Text(cat.name, style = AppFont.serif(30, color = c.cream))
        Text(
            "${SunanText.count(cat.deeds.size, SunanText.deeds)} — اختر عملًا تعرف ${if (sin) "عواقبه" else "ثمراته"}:",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
        )
    }
    Gap(16)
    SunanGrid(cat.deeds, gridColumns(420), gap = 12.dp) { d, m -> DeedCard(d, m) { sn.go(SunanRoutes.deed(d.id)) } }
    Gap(32)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (prev != null) SunanBackLink("→ ${prev.name}") { sn.replace(SunanRoutes.deedCategory(kind, idx - 1)) }
        SunanBackLink(SunanText.deedKindTitle(kind)) { sn.go(SunanRoutes.deedKind(kind)) }
        if (next != null) SunanBackLink("${next.name} ←") { sn.replace(SunanRoutes.deedCategory(kind, idx + 1)) }
    }
}

@Composable
private fun DeedCard(deed: SunanDeed, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    SunanBox(
        modifier, border = if (deed.sin) c.line else c.gold.copy(alpha = 0.35f), avoid = deed.sin,
        h = 20.dp, v = 16.dp, radius = 16.dp, spacing = 8.dp, onClick = onClick,
    ) {
        Text(deed.title, style = AppFont.serif(21, color = c.cream))
        val h = deed.highlights
        if (!h.isNullOrEmpty()) Text(h, style = AppFont.sans(14, color = c.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        SunanLine(Modifier.padding(top = 2.dp))
        OpenFooter(SunanText.deedCountLine(deed), 12)
    }
}

/** /sunan/deeds/<deed> — every fruit (or consequence) of a deed. */
@Composable
fun SunanDeedScreen(deedId: Int) {
    SunanScreen(SunanText.deedsTitle) {
        SunanLoader("deeds", { SunanStore.deeds() }) { file -> DeedContent(file, file.deeds.firstOrNull { it.id == deedId }) }
    }
}

@Composable
private fun DeedContent(file: SunanDeedsFile, deed: SunanDeed?) {
    val c = ilm
    val sn = rememberSunanNav()
    if (deed == null) {
        SunanUnavailable()
        return
    }
    CrumbsView(deedTrail(file, deed), deed.title)
    SunanHeaderBox(gold = !deed.sin, avoid = deed.sin) {
        Text(deed.category ?: SunanText.deedKind(deed.kind), style = AppFont.sans(14, color = c.gold))
        Text(deed.title, style = AppFont.serif(30, color = c.cream))
        Text(
            "${SunanText.deedCountLine(deed)}، ${if (deed.sin) "كل عاقبةٍ" else "كل ثمرةٍ"} بسنّتها ومصدرها:",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
        )
        Gap(4)
        RunsLegend()
    }
    Gap(16)
    // sunan the super admin hid from everyone are dropped for everyone else
    SunanGrid(deed.items.filter { !HiddenStore.concealsSunnah(it.fp) }.withIndex().toList(), gridColumns(420), gap = 12.dp) { iv, m ->
        HiddenMark(HiddenStore.isHiddenSunnah(iv.value.fp), m) { DeedItemCard(iv.value, deed.sin, iv.index + 1, Modifier) }
    }
    Gap(32)
    val cat = deed.category
    if (cat != null) {
        val idx = deedCategories(file, deed.kind).indexOfFirst { it.name == cat }.coerceAtLeast(0)
        SunanBackLink("→ بقية «$cat»") { sn.go(SunanRoutes.deedCategory(deed.kind, idx)) }
    } else {
        SunanBackLink("→ بقية الأعمال") { sn.go(SunanRoutes.Deeds) }
    }
}

/** SunanDeedCard — the fruit, the sunnah's easy line, the source, and where it lives (need › state). */
@Composable
private fun DeedItemCard(item: SunanDeedItem, sin: Boolean, n: Int, modifier: Modifier) {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    val need = repo.need(item.needId)
    val state = repo.state(item.stateId)
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape),
    ) {
        Column(
            Modifier.fillMaxWidth().clickable { sn.go(SunanRoutes.item(item.fp, item.stateId)) }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$n", style = AppFont.sans(12, color = c.muted))
                Text(if (sin) "عاقبته" else "ثمرته", style = AppFont.sans(12, color = if (sin) SunanError else c.result))
                if (item.ijtihad == true) IjtihadBadge()
            }
            Text(item.fruit, style = AppFont.serif(20, color = if (sin) c.cream else c.result))
            Text(SunanText.easy(item.easy, c), style = AppFont.sans(16), modifier = Modifier.padding(top = 2.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Text(SunanText.sourceOf(item.grade, item.srcLabel), style = AppFont.sans(12, color = c.muted), modifier = Modifier.weight(1f))
                Text("التفاصيل والنص ←", style = AppFont.sans(12, color = c.gold), softWrap = false)
            }
        }
        if (need != null && state != null) {
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val link = AppFont.sans(12, color = c.gold.copy(alpha = 0.9f)).copy(textDecoration = TextDecoration.Underline)
                Text(need.title, style = link, modifier = Modifier.clickable { sn.go(SunanRoutes.need(need.id)) })
                Text("›", style = AppFont.sans(12, color = c.muted))
                Text(state.title, style = link, modifier = Modifier.clickable { sn.go(SunanRoutes.state(state.id)) })
            }
        }
    }
}
