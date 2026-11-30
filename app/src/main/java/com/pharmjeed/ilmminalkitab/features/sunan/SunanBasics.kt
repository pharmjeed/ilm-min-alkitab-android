@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.MacroSunnah
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

/** «السنن الكبرى» by category: the domains of the sheet (order of first appearance), each with its rules. */
class MacroGroup(val id: Int, val domain: String, val list: List<MacroSunnah>)

object MacroGroups {
    fun all(): List<MacroGroup> {
        val order = ArrayList<String>()
        val map = HashMap<String, ArrayList<MacroSunnah>>()
        for (m in Content.sunanRepo.index?.macro ?: emptyList()) {
            if (m.domain !in map) { order.add(m.domain); map[m.domain] = ArrayList() }
            map[m.domain]!!.add(m)
        }
        return order.mapIndexed { i, d -> MacroGroup(i + 1, d, map[d]!!) }
    }
}

/** /sunan/macro — the categories of «السنن الكبرى». */
@Composable
fun SunanMacroScreen() {
    val c = ilm
    val sn = rememberSunanNav()
    val groups = MacroGroups.all()
    SunanScreen("السنن الكبرى") {
        CrumbsView(listOf(SunanHomeCrumb), "السنن الكبرى", bottom = 0)
        SunanHeaderBox {
            Kicker(SunanText.title)
            PageTitle("السنن الكبرى")
            Text(
                "${SunanText.count(Content.sunanRepo.index?.macro?.size ?: 0, SunanText.sunan)} جامعة: سببٌ ونتيجته، بآياته من القرآن وشواهده من السنة.",
                style = AppFont.sans(16, color = c.muted), modifier = Modifier.padding(top = 4.dp),
            )
        }
        Gap(16)
        SunanGrid(groups, gridColumns(360), gap = 12.dp) { g, m ->
            val first = g.list.take(3).joinToString(" · ") { it.cause ?: it.title } + if (g.list.size > 3) " …" else ""
            CategoryCard(g.id, g.domain, first, m) { sn.go(SunanRoutes.macroDomain(g.id)) }
        }
    }
}

/** One category of «السنن الكبرى»: its rules, then the previous / next category. */
@Composable
fun SunanMacroDomainScreen(groupId: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val groups = MacroGroups.all()
    val k = groups.indexOfFirst { it.id == groupId }
    SunanScreen("السنن الكبرى") {
        if (k < 0) {
            SunanUnavailable()
            return@SunanScreen
        }
        val g = groups[k]
        val prev = groups.getOrNull(k - 1)
        val next = groups.getOrNull(k + 1)
        CrumbsView(listOf(SunanHomeCrumb, Crumb("السنن الكبرى", SunanRoutes.Macro)), g.domain, bottom = 0)
        SunanHeaderBox {
            Kicker("السنن الكبرى")
            Text(g.domain, style = AppFont.serif(30, color = c.cream))
        }
        Gap(16)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val cols = gridColumns(420)
            SunanGrid(g.list, cols, gap = 12.dp) { m, mod -> MacroCard(m, mod) }
        }
        Gap(32)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (prev != null) SunanBackLink("→ ${prev.domain}") { sn.replace(SunanRoutes.macroDomain(prev.id)) }
            SunanBackLink("كل السنن الكبرى") { sn.go(SunanRoutes.Macro) }
            if (next != null) SunanBackLink("${next.domain} ←") { sn.replace(SunanRoutes.macroDomain(next.id)) }
        }
    }
}

/** A quranic verse alone in ﴿ ﴾ (Amiri) followed by its reference. */
@Composable
private fun AyahText(text: String, size: Int, reference: String) {
    val c = ilm
    val ref = AppFont.sans(14, color = c.gold).toSpanStyle()
    val s = buildAnnotatedString {
        append("﴿$text﴾")
        withStyle(ref) { append("  $reference") }
    }
    SelectionContainer { Text(s, style = AppFont.amiri(size, color = c.cream), modifier = Modifier.fillMaxWidth()) }
}

@Composable
private fun MacroCard(m: MacroSunnah, modifier: Modifier) {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    // some titles are already «السبب ← النتيجة»: colour them instead of repeating the line
    val titled = m.title.contains("←")
    val needs = m.needIds.mapNotNull { repo.need(it) }
    SunanBox(modifier, border = c.gold.copy(alpha = 0.35f), h = 16.dp, v = 16.dp) {
        if (titled) Text(SunanText.easy(m.title, c), style = AppFont.serif(21))
        else Text(m.title, style = AppFont.serif(21, color = c.cream))

        val cause = m.cause
        val result = m.result
        if (!titled && cause != null && result != null) {
            Text(SunanText.easy("$cause ← $result", c), style = AppFont.sans(16), modifier = Modifier.padding(top = 8.dp))
        }
        if (m.verses.isNotEmpty()) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                m.verses.forEach { v -> AyahText(v.text, 21, SunanText.nowrap("[${Surahs.name(v.s)}: ${v.a}]")) }
            }
        }
        val h = m.hadithText
        if (!h.isNullOrEmpty()) {
            SelectionContainer {
                Text(h, style = AppFont.amiri(19, color = c.cream), modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
        if (m.hadithRefs.isNotEmpty() && h.isNullOrEmpty()) {
            Text("من السنة: ${m.hadithRefs.joinToString(" · ")}", style = AppFont.sans(12, color = c.muted), modifier = Modifier.padding(top = 12.dp))
        }
        val note = m.note
        if (!note.isNullOrEmpty()) Text(note, style = AppFont.sans(14, color = c.muted), modifier = Modifier.padding(top = 12.dp))
        if (needs.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                needs.forEach { n -> OutlinePill("${n.title} ←") { sn.go(SunanRoutes.need(n.id)) } }
            }
        }
    }
}

/** A coloured block with an edge at the start side (`border-r-2` in the site). */
@Composable
private fun EdgeBlock(edge: Color, fill: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(fill)
            .drawWithContent {
                drawContent()
                val w = 2.dp.toPx()
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
                drawRect(edge, topLeft = Offset(x, 0f), size = Size(w, size.height))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/** /sunan/pairs — «السنن المتقابلة». */
@Composable
fun SunanPairsScreen() {
    val c = ilm
    val repo = Content.sunanRepo
    SunanScreen("السنن المتقابلة") {
        CrumbsView(listOf(SunanHomeCrumb), "السنن المتقابلة", bottom = 0)
        SunanHeaderBox {
            Kicker(SunanText.title)
            PageTitle("السنن المتقابلة")
            Text(
                "كل سنّةٍ وما يقابلها: سببٌ يوصل إلى الخير، وضدّه يوصل إلى ضدّه.",
                style = AppFont.sans(16, color = c.muted), modifier = Modifier.padding(top = 4.dp),
            )
        }
        Gap(16)
        SunanGrid(repo.index?.pairs ?: emptyList(), gridColumns(420), gap = 12.dp) { p, m ->
            SunanBox(m, h = 16.dp, v = 16.dp, spacing = 8.dp) {
                EdgeBlock(c.result.copy(alpha = 0.7f), c.result.copy(alpha = 0.05f)) {
                    Text(p.positive, style = AppFont.sans(16, color = c.cream))
                    val r = p.positiveRef
                    if (!r.isNullOrEmpty()) Text(r, style = AppFont.sans(12, color = c.muted))
                }
                EdgeBlock(SunanError.copy(alpha = 0.6f), SunanError.copy(alpha = 0.05f)) {
                    Text(p.negative, style = AppFont.sans(16, color = c.cream))
                    val r = p.negativeRef
                    if (!r.isNullOrEmpty()) Text(r, style = AppFont.sans(12, color = c.muted))
                }
            }
        }
        val notes = repo.index?.pairNotes ?: emptyList()
        if (notes.isNotEmpty()) {
            Gap(24)
            SunanBox(h = 20.dp, v = 16.dp, spacing = 8.dp) {
                notes.forEach { n ->
                    Text(SunanText.withQuran(n, 14), style = AppFont.sans(14, color = c.muted), modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** /sunan/method — «المنهج والحدود». */
@Composable
fun SunanMethodScreen() {
    val c = ilm
    val all = Content.sunanRepo.index?.methodology ?: emptyList()
    val first = all.firstOrNull()
    val title = if (first?.h == true) first.t else "المنهج والحدود"
    val blocks = if (first?.h == true) all.drop(1) else all
    SunanScreen("المنهج والحدود") {
        CrumbsView(listOf(SunanHomeCrumb), "المنهج والحدود", bottom = 0)
        SunanHeaderBox {
            Kicker("المنهج والحدود")
            Text(title, style = AppFont.serif(30, color = c.cream))
        }
        Gap(16)
        SunanHeaderBox {
            blocks.forEachIndexed { i, b ->
                if (b.h == true) {
                    SunanHeading(b.t, 24, c.gold, Modifier.padding(top = if (i == 0) 0.dp else 24.dp))
                } else {
                    Text(
                        SunanText.withQuran(b.t, 16),
                        style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            }
        }
    }
}
