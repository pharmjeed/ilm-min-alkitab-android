@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import com.pharmjeed.ilmminalkitab.account.FavoritePill
import com.pharmjeed.ilmminalkitab.account.HiddenMark
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.SavedKey
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.SunanNeed
import com.pharmjeed.ilmminalkitab.packs.SunanState
import com.pharmjeed.ilmminalkitab.packs.SunanStore
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

/** /sunan/<domain> — «ما تعمله» then «ما تتجنّبه». */
@Composable
fun SunanDomainScreen(domainId: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    val domain = repo.domain(domainId)
    SunanScreen(domain?.title ?: SunanText.title) {
        if (domain == null) {
            SunanUnavailable()
            return@SunanScreen
        }
        val needs = repo.needs(domain)
        val doNeeds = needs.filter { !it.avoid }
        val avoidNeeds = needs.filter { it.avoid }
        val cols = gridColumns(360)
        SunanHeaderBox {
            Text(SunanText.title, style = AppFont.sans(14, color = c.gold), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(domain.title, style = AppFont.serif(30, color = c.cream))
            val d = domain.description
            if (!d.isNullOrEmpty()) Text(d, style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 4.dp))
            Text(
                "اختر الحاجة الأقرب إلى ما تريد، أو ما تخشى أن يكون سببًا لما أصابك.",
                style = AppFont.sans(16, color = c.muted), modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (doNeeds.isNotEmpty()) {
            Gap(24)
            SunanHeading("ما تعمله", 21)
            Gap(12)
            SunanGrid(doNeeds, cols) { n, m -> NeedRow(n, false, m) { sn.go(SunanRoutes.need(n.id)) } }
        }
        if (avoidNeeds.isNotEmpty()) {
            Gap(32)
            SunanHeading("ما تتجنّبه", 21)
            Gap(4)
            Text("أسبابٌ تجلب ضدّ ما تريد — لتعرف لماذا يحصل لك ما يحصل، وتجد علاجه.", style = AppFont.sans(14, color = c.muted))
            Gap(12)
            SunanGrid(avoidNeeds, cols) { n, m -> NeedRow(n, true, m) { sn.go(SunanRoutes.need(n.id)) } }
        }
    }
}

@Composable
private fun NeedRow(need: SunanNeed, avoid: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    val repo = Content.sunanRepo
    SunanBox(modifier, avoid = avoid, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(need.title, style = AppFont.sans(16, color = c.cream), modifier = Modifier.weight(1f))
            Text(
                "${SunanText.count(need.stateIds.size, SunanText.states)} · ${SunanText.count(repo.cards(need), SunanText.sunan)} ←",
                style = AppFont.sans(12, color = c.gold), softWrap = false,
            )
        }
    }
}

/** /sunan/<domain>/<need> — the states of a need. */
@Composable
fun SunanNeedScreen(needId: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    val need = repo.need(needId)
    val domain = need?.let { repo.domain(it.domainId) }
    SunanScreen(need?.title ?: SunanText.title) {
        if (need == null || domain == null) {
            SunanUnavailable()
            return@SunanScreen
        }
        val states = repo.states(need)
        val counterpart = if (need.avoid) need.counterpartNeedId?.let { repo.need(it) } else null
        CrumbsView(listOf(SunanHomeCrumb, Crumb(domain.title, SunanRoutes.domain(domain.id))), need.title)
        SunanHeaderBox(gold = !need.avoid, avoid = need.avoid) {
            Text("${domain.title} · ${if (need.avoid) "ما تتجنّبه" else "ما تعمله"}", style = AppFont.sans(14, color = c.gold))
            Text(need.title, style = AppFont.serif(30, color = c.cream))
            Text(
                "${SunanText.count(repo.cards(need), SunanText.sunan)} في ${SunanText.count(states.size, SunanText.states)} — أيُّ حالٍ أقرب إلى ما تعيشه؟",
                style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
            )
            if (counterpart != null) {
                Text(
                    "علاجه في: «${counterpart.title}» ←",
                    style = AppFont.sans(14, color = c.gold),
                    modifier = Modifier.padding(top = 8.dp).clickable { sn.go(SunanRoutes.need(counterpart.id)) },
                )
            }
        }
        Gap(16)
        SunanGrid(states, gridColumns(360)) { s, m -> StateRow(s, m) { sn.go(SunanRoutes.state(s.id)) } }
    }
}

@Composable
private fun StateRow(state: SunanState, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    SunanBox(modifier, spacing = 4.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(state.title, style = AppFont.sans(16, color = c.cream), modifier = Modifier.weight(1f))
            Text("${SunanText.count(state.cards, SunanText.sunan)} ←", style = AppFont.sans(12, color = c.gold), softWrap = false)
        }
        val s = state.summary
        if (!s.isNullOrEmpty()) Text(s, style = AppFont.sans(14, color = c.muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** /sunan/<domain>/<need>/<state> — the representatives, «ابدأ بهذه» first. */
@Composable
fun SunanStateScreen(stateId: Int) {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    val state = repo.state(stateId)
    val need = state?.let { repo.need(it.needId) }
    val domain = need?.let { repo.domain(it.domainId) }
    SunanScreen(state?.title ?: SunanText.title) {
        if (state == null || need == null || domain == null) {
            SunanUnavailable()
            return@SunanScreen
        }
        val remedyNeed = state.remedy?.let { repo.need(it.needId) }
        val remedyState = state.remedy?.stateId?.let { repo.state(it) }
        CrumbsView(
            listOf(SunanHomeCrumb, Crumb(domain.title, SunanRoutes.domain(domain.id)), Crumb(need.title, SunanRoutes.need(need.id))),
            state.title,
        )
        SunanHeaderBox(gold = !need.avoid, avoid = need.avoid) {
            Text(need.title, style = AppFont.sans(14, color = c.gold))
            Text(state.title, style = AppFont.serif(30, color = c.cream))
            Text(
                "${SunanText.count(state.cards, SunanText.sunan)}، المختار منها أولًا:",
                style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.padding(top = 8.dp),
            )
            if (remedyNeed != null) {
                val tail = if (remedyState != null) " ← «${remedyState.title}»" else ""
                Text(
                    "علاجه في: «${remedyNeed.title}»$tail ←",
                    style = AppFont.sans(14, color = c.gold),
                    modifier = Modifier.padding(top = 8.dp).clickable {
                        if (remedyState != null) sn.go(SunanRoutes.state(remedyState.id)) else sn.go(SunanRoutes.need(remedyNeed.id))
                    },
                )
            }
            Gap(4)
            RunsLegend()
        }
        Gap(12)
        FavoritePill(SavedKey.State(state.id), state.title)
        Gap(16)
        SunanLoader("state-${state.id}", { SunanStore.stateItems(state.id) }) { items ->
            // sunan the super admin hid from everyone are dropped for everyone else
            SunanGrid(SunanText.starFirst(items).filter { !HiddenStore.concealsSunnah(it.fp) }.withIndex().toList(), gridColumns(360), gap = 12.dp) { iv, m ->
                HiddenMark(HiddenStore.isHiddenSunnah(iv.value.fp), m) {
                    SunanItemCard(iv.value, iv.index + 1) { sn.go(SunanRoutes.item(iv.value.fp, iv.value.stateId)) }
                }
            }
        }
        Gap(32)
        SunanBackLink("→ بقية الأحوال في «${need.title}»") { sn.go(SunanRoutes.need(need.id)) }
    }
}
