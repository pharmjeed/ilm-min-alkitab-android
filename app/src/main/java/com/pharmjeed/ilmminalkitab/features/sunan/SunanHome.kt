@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import com.pharmjeed.ilmminalkitab.account.HiddenSectionEntry
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.features.more.hiddenListRoute
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.SunanDomain
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.BrandMark
import com.pharmjeed.ilmminalkitab.ui.GoldButton
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.ui.isWide
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private class Way(val route: String, val title: String, val lead: String, val count: String)

private class MoreLink(val route: String, val title: String, val lead: String)

private val moreLinks = listOf(
    MoreLink(SunanRoutes.Macro, "السنن الكبرى", "القوانين الجامعة: سببٌ ونتيجته كما تقرّرت في القرآن والسنة."),
    MoreLink(SunanRoutes.Pairs, "السنن المتقابلة", "كل سنّةٍ وما يقابلها في المآل: سببٌ يوصل إلى الخير، وضدّه يوصل إلى ضدّه."),
    // owner 2026-11-25: «المنهج والحدود» hidden from the section home (its page stays, reachable from elsewhere)
)

/** /sunan — header with the search → «ماذا تحتاج الآن؟» → the two ways → «وفي الأصول». */
@Composable
fun SunanHomeScreen() {
    val c = ilm
    val sn = rememberSunanNav()
    val ix = Content.sunanRepo.index
    var query by rememberSaveable { mutableStateOf("") }
    SunanScreen(SunanText.kicker) {
        if (ix == null) {
            SunanUnavailable()
            return@SunanScreen
        }
        val st = ix.stats
        val ways = ArrayList<Way>()
        if (ix.extras?.day != null) {
            ways.add(Way(SunanRoutes.Day, SunanText.dayTitle, SunanText.dayLead, SunanText.count(st.dayItems ?: 0, SunanText.sunan)))
        }
        if (ix.extras?.deeds != null) {
            ways.add(
                Way(
                    SunanRoutes.Deeds, SunanText.deedsTitle, SunanText.deedsLead,
                    "${SunanText.count(st.deeds ?: 0, SunanText.deeds)}، ${SunanText.count(st.deedItems ?: 0, SunanText.fruits)} وعاقبة",
                ),
            )
        }

        // the super admin only: «المخفيات» of the sunan
        HiddenSectionEntry(HiddenSection.Sunan, onOpen = { sn.go(hiddenListRoute(HiddenSection.Sunan)) })
        if (HiddenStore.isSuperAdmin) Gap(16)
        HomeHeader(query, { query = it }, onBrowse = { sn.go(SunanRoutes.All) }, onAsk = {
            SunanHandoff.put(query.trim())
            sn.go(SunanRoutes.Ask)
        })

        Gap(32)
        DomainsEntry(ix.domains)

        if (ways.isNotEmpty()) {
            Gap(32)
            SunanGrid(ways, gridColumns(420).coerceAtMost(2), gap = 12.dp) { w, m ->
                WayCard(w, m) { sn.go(w.route) }
            }
        }

        Gap(40)
        SunanHeading("وفي الأصول", 24)
        Gap(16)
        SunanGrid(moreLinks, gridColumns(420).coerceAtMost(2), gap = 12.dp) { m, mod ->
            SunanBox(mod, h = 20.dp, v = 16.dp, spacing = 4.dp, onClick = { sn.go(m.route) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.title, style = AppFont.serif(20, color = c.gold), modifier = Modifier.weight(1f))
                    Text("←", style = AppFont.sans(12, color = c.gold))
                }
                Text(m.lead, style = AppFont.sans(14, color = c.muted))
            }
        }
    }
}

/** The hero: the mark, the verse in gold, the line in large type, the search, the two gold buttons, the faint mark behind. */
@Composable
private fun HomeHeader(query: String, onQuery: (String) -> Unit, onBrowse: () -> Unit, onAsk: () -> Unit) {
    val c = ilm
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape),
    ) {
        BrandMark(
            c.gold,
            Modifier.size(420.dp).align(Alignment.TopEnd).absoluteOffset(x = 120.dp, y = (-120).dp).alpha(0.06f),
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = c.gold, modifier = Modifier.size(40.dp))
            Gap(20)
            Text(SunanText.sababVerse, style = AppFont.amiri(26, color = c.gold), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Gap(16)
            Text(SunanText.leadShort, style = AppFont.serif(26, color = c.cream), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Gap(28)
            SunanSearchField(
                query, onQuery, SunanText.searchPrompt,
                glass = true, minHeight = 52.dp, onSubmit = onAsk,
                modifier = Modifier.fillMaxWidth(),
            )
            Gap(24)
            // two gold buttons side by side, as in the names section
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GoldButton("تصفّح السنن", Modifier.weight(1f), onBrowse)
                GoldButton("اسأل عن موقفك", Modifier.weight(1f), onAsk)
            }
        }
    }
}

/** «برنامج اليوم والليلة» / «ماذا يجلب هذا العمل؟» cards (`border-gold/60 bg-gold/5`). */
@Composable
private fun WayCard(w: Way, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    SunanBox(
        modifier, border = c.gold.copy(alpha = 0.6f), fill = c.gold.copy(alpha = 0.05f),
        h = 20.dp, v = 20.dp, radius = 16.dp, spacing = 8.dp, onClick = onClick,
    ) {
        Text(w.title, style = AppFont.serif(26, color = c.gold))
        Text(w.lead, style = AppFont.sans(14, color = c.cream.copy(alpha = 0.9f)))
        SunanLine(Modifier.padding(top = 4.dp))
        OpenFooter(w.count)
    }
}

/** «ماذا تحتاج الآن؟»: the question in a card, then the domains as a rail to swipe sideways, with dots under it. */
@Composable
private fun DomainsEntry(domains: List<SunanDomain>) {
    val c = ilm
    val sn = rememberSunanNav()
    val shape = RoundedCornerShape(16.dp)
    val wide = isWide()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ماذا تحتاج الآن؟", style = AppFont.serif(32, color = c.cream), textAlign = TextAlign.Center)
        Gap(8)
        Text("اختر حاجتك، ونصل بك إلى أسبابها من الكتاب والسنة", style = AppFont.sans(14, color = c.muted), textAlign = TextAlign.Center)
        Gap(24)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val avail = maxWidth
            val cardW = if (wide) max(300f, (avail.value - 24f) / 3f).dp else min(320f, avail.value * 0.78f).dp
            val gap = 12.dp
            val stepPx = with(LocalDensity.current) { (cardW + gap).toPx() }
            val active = if (stepPx > 0f) (scroll.value / stepPx).roundToInt().coerceIn(0, max(0, domains.size - 1)) else 0
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(scroll).height(IntrinsicSize.Min).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    domains.forEach { d ->
                        DomainCard(d, Modifier.width(cardW).fillMaxHeight()) { sn.go(SunanRoutes.domain(d.id)) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    domains.forEachIndexed { i, _ ->
                        val on = i == active
                        Box(
                            Modifier
                                .padding(horizontal = 3.dp)
                                .width(if (on) 20.dp else 6.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (on) c.gold else c.line)
                                .clickable { scope.launch { scroll.animateScrollTo((stepPx * i).roundToInt()) } },
                        )
                    }
                }
            }
        }
    }
}

/** One domain of «ماذا تحتاج الآن؟» — number, title, «وصف المجال», its needs as chips, «افتح ←», the gold edge at its end. */
@Composable
private fun DomainCard(domain: SunanDomain, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    val shape = RoundedCornerShape(16.dp)
    val chips = Content.sunanRepo.needs(domain).mapNotNull { it.short }
    Column(
        modifier
            .clip(shape)
            .background(c.surface)
            .clickable(onClick = onClick)
            .drawWithContent {
                drawContent()
                val w = 3.dp.toPx()
                val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - w
                drawRect(
                    Brush.verticalGradient(listOf(c.gold, c.gold.copy(alpha = 0f))),
                    topLeft = Offset(x, 0f), size = Size(w, size.height),
                )
            }
            .border(1.dp, c.gold.copy(alpha = 0.35f), shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).border(1.dp, c.line, CircleShape), contentAlignment = Alignment.Center) {
            Text("${domain.id}", style = AppFont.sans(16, color = c.gold))
        }
        Text(domain.title, style = AppFont.serif(26, color = c.cream))
        val d = domain.description
        if (!d.isNullOrEmpty()) Text(d, style = AppFont.sans(16, color = c.muted))
        // the needs as chips, like the covers of «ماذا تشعر الآن؟» («اسم مختصر» of each need)
        if (chips.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chips.forEach { ch ->
                    Text(
                        ch,
                        style = AppFont.sans(13, color = c.gold.copy(alpha = 0.9f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.gold.copy(alpha = 0.05f))
                            .border(1.dp, c.gold.copy(alpha = 0.3f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f, fill = true))
        SunanLine()
        OpenFooter()
    }
}
