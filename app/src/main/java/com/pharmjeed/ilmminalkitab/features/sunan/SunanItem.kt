@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import com.pharmjeed.ilmminalkitab.account.FavoritePill
import com.pharmjeed.ilmminalkitab.account.HiddenMark
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.SavedKey
import com.pharmjeed.ilmminalkitab.account.HiddenBanner
import com.pharmjeed.ilmminalkitab.account.HiddenNotice
import com.pharmjeed.ilmminalkitab.account.HidePill
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.net.Site
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.SunanItemView
import com.pharmjeed.ilmminalkitab.packs.SunanStore
import com.pharmjeed.ilmminalkitab.packs.SunnahItem
import com.pharmjeed.ilmminalkitab.packs.SunanState
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

/** /sunan/item/<fp> — one sunnah: the easy line, how to apply it, the full text, the folds, «بمعناها». */
@Composable
fun SunanItemScreen(fp: String, stateId: Int) {
    SunanScreen(SunanText.title) {
        if (HiddenStore.concealsSunnah(fp)) {
            HiddenNotice() // hidden from everyone by the owner
        } else {
            SunanLoader(fp, { SunanStore.item(fp, stateId.takeIf { it > 0 }) }) { view ->
                SunanItemContent(view)
            }
        }
    }
}

@Composable
private fun SunanItemContent(view: SunanItemView) {
    val c = ilm
    val sn = rememberSunanNav()
    val repo = Content.sunanRepo
    val item = view.item
    val state = view.state
    val need = repo.need(state.needId)
    val domain = need?.let { repo.domain(it.domainId) }
    val members = view.members.filter { !HiddenStore.concealsSunnah(it.fp) }

    if (need != null && domain != null) {
        CrumbsView(
            listOf(
                SunanHomeCrumb,
                Crumb(domain.title, SunanRoutes.domain(domain.id)),
                Crumb(need.title, SunanRoutes.need(need.id)),
                Crumb(state.title, SunanRoutes.state(state.id)),
            ),
            item.ref,
        )
    }

    HiddenBanner(HiddenStore.isHiddenSunnah(item.fp))
    ItemHeader(view, item, state)

    Gap(24)
    TextSection(item)

    if (members.isNotEmpty()) {
        Gap(32)
        SunanHeading("بمعناها", 21)
        Gap(12)
        SunanGrid(members, gridColumns(360)) { m, mod ->
            HiddenMark(HiddenStore.isHiddenSunnah(m.fp), mod) {
                SunanBox(Modifier, spacing = 4.dp, onClick = { sn.go(SunanRoutes.item(m.fp, m.stateId)) }) {
                    Text(SunanText.easy(m.easy, c), style = AppFont.sans(16))
                    Text(SunanText.sourceLine(m), style = AppFont.sans(12, color = c.muted))
                }
            }
        }
    }

    val others = (item.otherNeedIds ?: emptyList()).mapNotNull { repo.need(it) }.filter { it.id != need?.id }
    if (others.isNotEmpty()) {
        Gap(32)
        SunanHeading("مداخل أخرى", 21)
        Gap(12)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            others.forEach { n -> SunanChip(n.title, 14) { sn.go(SunanRoutes.need(n.id)) } }
        }
    }

    Gap(32)
    SunanBackLink("→ بقية السنن في «${state.title}»") { sn.go(SunanRoutes.state(state.id)) }
}

@Composable
private fun ItemHeader(view: SunanItemView, item: SunnahItem, state: SunanState) {
    val c = ilm
    val sn = rememberSunanNav()
    val url = Site.url("/sunan/item/${item.fp}")
    SunanHeaderBox(gold = true) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(state.title, style = AppFont.sans(14, color = c.gold))
            if (item.isStar) StarBadge()
            if (item.isIjtihad) IjtihadBadge()
        }
        Text(SunanText.easy(item.easy, c), style = AppFont.serif(24), modifier = Modifier.padding(top = 8.dp))
        Text(SunanText.sourceLine(item), style = AppFont.sans(12, color = c.muted), modifier = Modifier.padding(top = 8.dp))

        item.apply?.let { ap -> Column(Modifier.padding(top = 16.dp)) { ApplyBox(ap, titled = true) } }

        val rep = view.rep?.takeIf { !HiddenStore.concealsSunnah(it.fp) }
        if (rep != null) {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("هذه السنّة بمعنى سنّةٍ مختارة:", style = AppFont.sans(14, color = c.muted))
                Text(
                    rep.easy,
                    style = AppFont.sans(14, color = c.gold).copy(textDecoration = TextDecoration.Underline),
                    modifier = Modifier.clickable { sn.go(SunanRoutes.item(rep.fp, rep.stateId)) },
                )
            }
        }

        FlowRow(
            Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FavoritePill(SavedKey.Sunnah(item.fp), item.easy)
            CopyPill("${item.easy} (${item.ref})\n$url")
            // SHARE_HOOK: «مشاركة» with the designed card (later phase)
            // super admin only: hide this sunnah from everyone, or show it again
            HidePill(HiddenSection.Sunan, item.fp, SunanText.easyParts(item.easy).first, state.id)
        }
    }
}

/** «نسخ»: copies the line, its source and the page's address. */
@Composable
private fun CopyPill(text: String) {
    val c = ilm
    val clip = LocalClipboardManager.current
    var done by remember { mutableStateOf(false) }
    Text(
        if (done) "تم النسخ" else "نسخ",
        style = AppFont.sans(14, color = c.gold),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .border(1.dp, c.gold.copy(alpha = 0.45f), CircleShape)
            .clickable { clip.setText(AnnotatedString(text)); done = true }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

@Composable
private fun TextSection(item: SunnahItem) {
    val c = ilm
    val isQuran = item.quran != null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SunanHeading(if (isQuran) "من القرآن" else "النص كاملًا", 21)
        SunanBox(border = if (isQuran) c.gold.copy(alpha = 0.35f) else IlmColors.Emerald.copy(alpha = 0.5f), h = 16.dp, v = 16.dp) {
            val q = item.quran
            val segs = item.text
            if (q != null) {
                QuranItemText(q)
            } else if (!segs.isNullOrEmpty()) {
                HadithRuns(segs)
            }
            if (!isQuran) {
                val meta = metaLine(c, item)
                if (meta != null) Text(meta, style = AppFont.sans(12, color = c.muted), modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            Column(Modifier.padding(top = 12.dp)) { RunsLegend() }

            item.takhrij?.takeIf { it.isNotEmpty() }?.let { t ->
                SunanFold("التخريج") { FoldText(t) }
            }
            item.bab?.takeIf { it.isNotEmpty() }?.let { t ->
                SunanFold("باب الحديث") { FoldText(t) }
            }
            item.otherRefs?.takeIf { it.isNotEmpty() }?.let { refs ->
                SunanFold("روايات أخرى") { BulletList(refs) }
            }
            val why = item.ijtihadWhy
            if (item.isIjtihad && !why.isNullOrEmpty()) {
                SunanFold("لماذا هي اجتهاد؟") { BulletList(why) }
            }
        }
    }
}

@Composable
private fun FoldText(text: String) {
    Text(text, style = AppFont.sans(16, color = ilm.cream.copy(alpha = 0.9f)), modifier = Modifier.fillMaxWidth())
}

/** «عن الراوي · المرجع · الدرجة · حكم المحدّث: …» · «دُمجت فيها N روايات» — «الحديث في الدرر السنية ↗». */
private fun metaLine(c: IlmColors, item: SunnahItem): AnnotatedString? {
    val parts = ArrayList<String>()
    item.narrator?.takeIf { it.isNotEmpty() }?.let { parts.add("عن $it") }
    if (item.ref.isNotEmpty()) parts.add(item.ref)
    item.grade?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
    val m = item.muhaddith
    if (!m.isNullOrEmpty() && m != item.grade && m != "[${item.grade ?: ""}]") parts.add("حكم المحدّث: $m")
    if (parts.isEmpty()) return null
    var s = parts.joinToString(" · ")
    val merged = item.merged
    if (merged != null && merged > 1) s += " · دُمجت فيها ${SunanText.count(merged, SunanText.narrations)}"
    val code = item.dorar
    return buildAnnotatedString {
        append(s)
        if (!code.isNullOrEmpty()) {
            append(" — ")
            withLink(LinkAnnotation.Url("https://dorar.net/h/$code", TextLinkStyles(SpanStyle(color = c.gold)))) {
                append("الحديث في الدرر السنية ${SunanText.outArrow}")
            }
        }
    }
}
