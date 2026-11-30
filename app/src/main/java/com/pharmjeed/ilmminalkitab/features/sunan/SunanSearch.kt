@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.SunanDomain
import com.pharmjeed.ilmminalkitab.packs.SunanRepo
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

/** A state in the search results: its title, its need and domain, how many sunan. */
@Composable
private fun HitRow(hit: SunanRepo.StateHit, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    SunanBox(modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(hit.state.title, style = AppFont.sans(16, color = c.cream))
                Text(
                    "${hit.need.title} — ${Content.sunanRepo.domain(hit.need.domainId)?.title ?: ""}",
                    style = AppFont.sans(12, color = c.muted),
                )
            }
            Text("${SunanText.count(hit.state.cards, SunanText.sunan)} ←", style = AppFont.sans(12, color = c.gold), softWrap = false)
        }
    }
}

/** /sunan/search — states matching the query (title, need, keywords, summary). */
@Composable
fun SunanSearchScreen() {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    val initial = rememberSaveable { SunanHandoff.take().trim().take(120) }
    var text by rememberSaveable { mutableStateOf(initial) }
    var q by rememberSaveable { mutableStateOf(initial) }
    val hits = remember(q) { repo.search(q) }
    val countSize = AppFont.sans(16).fontSize
    val tooShort = q.isNotEmpty() && SunanRepo.searchWords(q).isEmpty()
    SunanScreen("البحث") {
        fun submit() { q = text.trim().take(120) }
        SunanHeaderBox {
            Text(SunanText.title, style = AppFont.sans(14, color = c.gold))
            Text("ابحث عن حالك", style = AppFont.serif(30, color = c.cream))
            Gap(12)
            SunanSearchField(text, { text = it }, SunanText.searchPrompt, onSubmit = { submit() })
            Gap(4)
            GoldPrimary("ابحث", Modifier.fillMaxWidth()) { submit() }
            Text(
                "يبحث في عناوين الأحوال والحاجات وخلاصاتها وكلماتها — بلا تشكيل وبأي رسم للهمزة.",
                style = AppFont.sans(14, color = c.muted), modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (tooShort) {
            Gap(24)
            Text("اكتب حرفين على الأقل.", style = AppFont.sans(16, color = c.muted))
        }
        if (q.isNotEmpty() && !tooShort && hits.isEmpty()) {
            Gap(24)
            SunanEmptyCard {
                Text("لا أحوال تطابق «$q».", style = AppFont.sans(16, color = c.cream), textAlign = TextAlign.Center)
                Text(
                    "جرّب كلمة أقصر أو أعمّ، أو اسأل عن موقفك بكلامك، أو ابدأ من الحاجات.",
                    style = AppFont.sans(14, color = c.muted), textAlign = TextAlign.Center,
                )
                FlowRow(
                    Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // words that match nothing go to the AI, which finds the closest state
                    GoldPrimary("اسأل عن موقفك") { SunanHandoff.put(q); sn.go(SunanRoutes.Ask) }
                    SecondaryPill("ماذا تحتاج الآن؟") { sn.home() }
                }
            }
        }
        if (hits.isNotEmpty()) {
            Gap(24)
            Text(
                buildAnnotatedString {
                    append("أحوال تطابق «$q» ")
                    withStyle(SpanStyle(color = c.gold, fontSize = countSize)) { append("${hits.size}") }
                },
                style = AppFont.serif(21, color = c.cream),
            )
            Gap(12)
            SunanGrid(hits, gridColumns(360)) { h, m -> HitRow(h, m) { sn.go(SunanRoutes.state(h.state.id)) } }
        }
    }
}

/** A gold pill button that wraps its text (the app's GoldButton has a fixed 40dp height and no width control). */
@Composable
fun GoldPrimary(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    com.pharmjeed.ilmminalkitab.ui.GoldButton(text, modifier, onClick)
}

/** The number in a thin gold ring (domain and category cards). */
@Composable
fun NumberCircle(n: Int, size: Dp = 36.dp, ring: Color? = null) {
    val c = ilm
    Box(Modifier.size(size).border(1.dp, ring ?: c.gold.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
        Text("$n", style = AppFont.sans(14, color = c.gold))
    }
}

/** One category card: number, title, a muted line of its first parts, «افتح ←». */
@Composable
fun CategoryCard(number: Int, title: String, line: String, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    SunanBox(modifier, border = c.gold.copy(alpha = 0.35f), h = 20.dp, v = 20.dp, radius = 16.dp, spacing = 10.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberCircle(number)
            Text(title, style = AppFont.serif(22, color = c.cream), modifier = Modifier.weight(1f))
        }
        Text(line, style = AppFont.sans(14, color = c.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        SunanLine()
        OpenFooter()
    }
}

/** «كل السنن»: the domains as category cards; a search inside the list shows the matching states instead. */
@Composable
fun SunanAllScreen() {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    var q by rememberSaveable { mutableStateOf("") }
    val searching = SunanRepo.searchWords(q).isNotEmpty()
    val hits = remember(q) { if (searching) repo.search(q) else emptyList() }
    SunanScreen("كل السنن") {
        Text("كل السنن", style = AppFont.serif(30, color = c.cream))
        Gap(20)
        SunanSearchField(q, { q = it }, "بحث داخل السنن (حال أو حاجة أو كلمة)…", glass = true, surface = true, minHeight = 44.dp, textSize = 15)
        Gap(16)
        if (searching) {
            if (hits.isEmpty()) {
                SunanEmptyCard {
                    Text("لا أحوال تطابق «$q».", style = AppFont.sans(16, color = c.cream), textAlign = TextAlign.Center)
                    Text("جرّب كلمة أقصر أو أعمّ، أو اسأل عن موقفك بكلامك.", style = AppFont.sans(14, color = c.muted), textAlign = TextAlign.Center)
                    GoldPrimary("اسأل عن موقفك", Modifier.padding(top = 8.dp)) { SunanHandoff.put(q); sn.go(SunanRoutes.Ask) }
                }
            } else {
                SunanGrid(hits, gridColumns(360)) { h, m -> HitRow(h, m) { sn.go(SunanRoutes.state(h.state.id)) } }
            }
        } else {
            SunanGrid(repo.domains, gridColumns(360), gap = 12.dp) { d, m -> DomainCategory(d, m) { sn.go(SunanRoutes.domain(d.id)) } }
        }
    }
}

/** One domain on «كل السنن» — like a category card of «كل الأسماء»: number, title, its first needs, «افتح ←». */
@Composable
private fun DomainCategory(domain: SunanDomain, modifier: Modifier, onClick: () -> Unit) {
    val needs = Content.sunanRepo.needs(domain)
    val labels = needs.map { it.short ?: it.title }
    val first = labels.take(4).joinToString(" · ") + if (labels.size > 4) " …" else ""
    CategoryCard(domain.id, domain.title, first, modifier, onClick)
}
