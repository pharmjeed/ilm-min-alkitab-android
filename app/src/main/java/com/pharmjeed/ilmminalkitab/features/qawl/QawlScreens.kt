package com.pharmjeed.ilmminalkitab.features.qawl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.account.HiddenBanner
import com.pharmjeed.ilmminalkitab.account.HiddenMark
import com.pharmjeed.ilmminalkitab.account.HiddenNotice
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import com.pharmjeed.ilmminalkitab.account.HiddenSectionEntry
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.HidePill
import com.pharmjeed.ilmminalkitab.features.more.hiddenListRoute
import com.pharmjeed.ilmminalkitab.nav.Routes
import com.pharmjeed.ilmminalkitab.packs.QawlCat
import com.pharmjeed.ilmminalkitab.packs.QawlIndexData
import com.pharmjeed.ilmminalkitab.packs.QawlItem
import com.pharmjeed.ilmminalkitab.packs.QawlSayingData
import com.pharmjeed.ilmminalkitab.packs.QawlState
import com.pharmjeed.ilmminalkitab.packs.QawlStateData
import com.pharmjeed.ilmminalkitab.packs.QawlStore
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.Hairline
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.util.Arabic

// Screens of «ماذا أقول؟» — ports of the iOS QawlViews. No read-aloud here: the phone's speech must never read the Quran.

const val QawlCatRoute = "qawl/cat/{id}"
const val QawlStateRoute = "qawl/state/{id}"
const val QawlSayRoute = "qawl/say/{stateId}/{fp}"
const val QawlMethodRoute = "qawl/method"
const val QawlSearchRoute = "qawl/search"

private suspend fun qawlIndex(): QawlIndexData = QawlStore.index()

/** The index again for the breadcrumbs of a page (null until it is ready, or when it cannot be read). */
@Composable
private fun rememberIndexOrNull(): QawlIndexData? {
    var ix by remember { mutableStateOf<QawlIndexData?>(null) }
    LaunchedEffect(Unit) { ix = runCatching { QawlStore.index() }.getOrNull() }
    return ix
}

private fun NavController.openHome() {
    navigate(Routes.Qawl) {
        popUpTo(Routes.Qawl) { inclusive = false }
        launchSingleTop = true
    }
}

private fun NavController.openCat(id: Int) = navigate("qawl/cat/$id") { launchSingleTop = true }
private fun NavController.openState(id: Int) = navigate("qawl/state/$id") { launchSingleTop = true }
private fun NavController.openSaying(fp: String, stateId: Int) = navigate("qawl/say/$stateId/$fp") { launchSingleTop = true }

// MARK: - /qawl

@Composable
fun QawlHomeScreen(nav: NavController) {
    QawlLoader(key = "index", title = QawlWords.title, onBack = { nav.popBackStack() }, load = ::qawlIndex) { ix ->
        QawlHomeContent(nav, ix)
    }
}

@Composable
private fun QawlHomeContent(nav: NavController, ix: QawlIndexData) {
    val c = ilm
    val st = ix.index.stats
    IlmPage(title = QawlWords.title, onBack = { nav.popBackStack() }) {
        HiddenSectionEntry(HiddenSection.Qawl, onOpen = { nav.navigate(hiddenListRoute(HiddenSection.Qawl)) })   // the super admin only
        // the screen title already says «ماذا أقول؟»: one lead line and the count (no repeats)
        Column(
            Modifier.fillMaxWidth().qPanel(padH = 22.dp, padV = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(QawlWords.lead, style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f), lineHeight = 1.75f), textAlign = TextAlign.Center)
            Text(
                "${QawlWords.count(st.cards, QawlWords.sayings)} في ${QawlWords.count(st.cats, QawlWords.categories)}",
                style = AppFont.sans(14, color = c.muted),
                textAlign = TextAlign.Center,
            )
            Text(
                "كيف جُمعت هذه الأقوال وحدودها ←",
                style = AppFont.sans(14, color = c.gold),
                modifier = Modifier.padding(top = 6.dp).clickable { nav.navigate(QawlMethodRoute) },
            )
        }

        // search field: opens the search page
        Row(
            Modifier.fillMaxWidth().qPanel(radius = 12.dp, padH = 16.dp, padV = 14.dp, onClick = { nav.navigate(QawlSearchRoute) }),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("ابحث في الأحوال: مثلًا «الخوف» أو «الدَّين»", style = AppFont.sans(15, color = c.muted), modifier = Modifier.weight(1f))
            Text("ابحث", style = AppFont.sans(14, FontWeight.Bold, color = c.gold))
        }

        Text("بماذا تشعر؟ وما حالك؟", style = AppFont.serif(24, color = c.cream), modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        QawlGrid(ix.cats, gridColumns(360)) { cat, m -> CatBox(nav, ix, cat, m) }
        Spacer(Modifier.height(24.dp))
    }
}

/** A main category only: its states open on the category screen. */
@Composable
private fun CatBox(nav: NavController, ix: QawlIndexData, cat: QawlCat, modifier: Modifier) {
    val c = ilm
    val cards = ix.states(cat).sumOf { it.counts.cards }
    Column(
        modifier.qPanel(radius = 16.dp, border = c.gold.copy(alpha = 0.35f), padH = 20.dp, padV = 18.dp, onClick = { nav.openCat(cat.id) }),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(cat.title, style = AppFont.serif(24, color = c.cream), modifier = Modifier.fillMaxWidth())
        Hairline()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${QawlWords.count(cat.stateIds.size, Arabic.situations)} · ${QawlWords.count(cards, QawlWords.sayings)}",
                style = AppFont.sans(14, color = c.gold),
                modifier = Modifier.weight(1f),
            )
            Text("افتح ←", style = AppFont.sans(14, color = c.gold))
        }
    }
}

// MARK: - /qawl/cat/<id>

@Composable
fun QawlCatScreen(nav: NavController, catId: Int) {
    QawlLoader(key = "index", title = QawlWords.title, onBack = { nav.popBackStack() }, load = ::qawlIndex) { ix ->
        val cat = ix.cat(catId)
        if (cat == null) {
            IlmPage(title = QawlWords.title, onBack = { nav.popBackStack() }) {
                Text("لم نجد هذه الصفحة في النسخة الحالية من الأقوال.", style = AppFont.sans(16, color = ilm.muted))
            }
        } else {
            QawlCatContent(nav, ix, cat)
        }
    }
}

@Composable
private fun QawlCatContent(nav: NavController, ix: QawlIndexData, cat: QawlCat) {
    val c = ilm
    val states = ix.states(cat)
    val total = states.sumOf { it.counts.cards }
    IlmPage(title = QawlWords.title, onBack = { nav.popBackStack() }) {
        Column(Modifier.fillMaxWidth().qPanel(border = c.gold.copy(alpha = 0.4f), padH = 20.dp, padV = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(QawlWords.title, style = AppFont.sans(14, color = c.gold))
            Text(cat.title, style = AppFont.serif(30, color = c.cream), modifier = Modifier.fillMaxWidth())
            Text(
                "${QawlWords.count(total, QawlWords.sayings)} في ${QawlWords.count(states.size, Arabic.situations)}. اختر حالك:",
                style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f), lineHeight = 1.7f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        QawlGrid(states, gridColumns(360), gap = 8.dp) { s, m -> StateRow(nav, s, m) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StateRow(nav: NavController, s: QawlState, modifier: Modifier) {
    val c = ilm
    Row(
        modifier.qPanel(radius = 12.dp, padH = 16.dp, padV = 16.dp, onClick = { nav.openState(s.id) }),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(s.title, style = AppFont.serif(20, FontWeight.Medium, color = c.cream), modifier = Modifier.weight(1f))
        Text("${QawlWords.count(s.counts.cards, QawlWords.sayings)} ←", style = AppFont.sans(14, color = c.gold))
    }
}

// MARK: - /qawl/state/<id>

@Composable
fun QawlStateScreen(nav: NavController, stateId: Int) {
    QawlLoader(
        key = "state-$stateId", title = QawlWords.title, onBack = { nav.popBackStack() },
        load = { QawlStore.stateData(stateId) },
    ) { d -> QawlStateContent(nav, d) }
}

@Composable
private fun QawlStateContent(nav: NavController, data: QawlStateData) {
    val c = ilm
    val ix = rememberIndexOrNull()
    val state = data.state
    val cat = ix?.cat(state.catId)
    val cards = data.cards.filter { !HiddenStore.concealsSaying(it.fp) }   // hidden by the owner
    val quran = cards.filter { it.isQuran }
    val sunnah = cards.filter { !it.isQuran }
    val parts = listOfNotNull(
        if (quran.isEmpty()) null else "${quran.size} من القرآن",
        if (sunnah.isEmpty()) null else "${sunnah.size} من السنة",
    )
    val cols = gridColumns(380)
    IlmPage(title = QawlWords.title, onBack = { nav.popBackStack() }) {
        if (cat != null) {
            QawlCrumbs(
                listOf(QawlCrumb(QawlWords.title) { nav.openHome() }, QawlCrumb(cat.title) { nav.openCat(cat.id) }),
                state.title,
            )
        }
        Column(Modifier.fillMaxWidth().qPanel(border = c.gold.copy(alpha = 0.4f), padH = 20.dp, padV = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (cat != null) Text(cat.title, style = AppFont.sans(14, color = c.gold))
            Text(state.title, style = AppFont.serif(30, color = c.cream), modifier = Modifier.fillMaxWidth())
            val tail = if (parts.size > 1) " (${parts.joinToString(" و")})" else ""
            Text(
                "${QawlWords.count(state.counts.cards, QawlWords.sayings)}$tail. القول المكرر بروايات متقاربة جُمع في بطاقة واحدة، ورواياته داخلها.",
                style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f), lineHeight = 1.7f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (quran.isNotEmpty()) CardsGroup(nav, "من القرآن", quran, 1, cols)
        if (sunnah.isNotEmpty()) CardsGroup(nav, "من السنة", sunnah, quran.size + 1, cols)
        if (cat != null) {
            Box(Modifier.padding(top = 18.dp)) {
                QawlBackLink("→ بقية الأحوال في «${cat.title}»") { nav.openCat(cat.id) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CardsGroup(nav: NavController, title: String, list: List<QawlItem>, first: Int, cols: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        QawlHeading(title, 24)
        val numbered = list.mapIndexed { i, it -> first + i to it }
        QawlGrid(numbered, cols) { (n, item), m -> QawlCardView(item, n, m) { nav.openSaying(item.fp, item.stateId) } }
    }
}

// MARK: - /qawl/say/<stateId>/<fp>

@Composable
fun QawlSayingScreen(nav: NavController, stateId: Int, fp: String) {
    if (HiddenStore.concealsSaying(fp)) {
        IlmPage(title = QawlWords.title, onBack = { nav.popBackStack() }) { HiddenNotice() }   // hidden from everyone by the owner
        return
    }
    QawlLoader(
        key = "say-$fp", title = QawlWords.title, onBack = { nav.popBackStack() },
        load = { QawlStore.saying(fp, stateId) },
    ) { v -> QawlSayingContent(nav, v) }
}

@Composable
private fun QawlSayingContent(nav: NavController, view: QawlSayingData) {
    val c = ilm
    val ix = rememberIndexOrNull()
    val item = view.item
    val state = view.state
    val cat = ix?.cat(state.catId)
    val members = view.members.filter { !HiddenStore.concealsSaying(it.fp) }
    IlmPage(title = QawlWords.title, onBack = { nav.popBackStack() }) {
        if (cat != null) {
            QawlCrumbs(
                listOf(
                    QawlCrumb(QawlWords.title) { nav.openHome() },
                    QawlCrumb(cat.title) { nav.openCat(cat.id) },
                    QawlCrumb(state.title) { nav.openState(state.id) },
                ),
                "القول",
            )
        }
        HiddenBanner(HiddenStore.isHiddenSaying(item.fp))
        val rep = view.rep
        if (rep != null && !HiddenStore.concealsSaying(rep.fp)) {
            Column(Modifier.fillMaxWidth().qPanel(radius = 12.dp, padV = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("هذه رواية من روايات قولٍ واحد جُمعت في بطاقة:", style = AppFont.sans(14, color = c.cream.copy(alpha = 0.9f), lineHeight = 1.7f))
                Text(
                    "افتح البطاقة الجامعة ←",
                    style = AppFont.sans(14, color = c.gold, lineHeight = 1.7f),
                    modifier = Modifier.clickable { nav.openSaying(rep.fp, rep.stateId) },
                )
            }
        }

        Column(Modifier.fillMaxWidth().qPanel(border = c.gold.copy(alpha = 0.4f), padH = 20.dp, padV = 20.dp)) {
            Text(state.title, style = AppFont.sans(14, color = c.gold))
            Text(
                QawlWords.shown(item),
                style = AppFont.amiri(26, color = c.gold, lineHeight = 1.9f),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            QawlFacts(item, 15)
            QawlHeading(if (item.isQuran) "الآية" else "نص الحديث", 21, modifier = Modifier.padding(top = 24.dp))
            QawlSayingText(item, 20, Modifier.padding(top = 8.dp))
            Box(Modifier.padding(top = 6.dp)) { QawlLegend() }
            QawlSourceBlock(item)
            // SAVE_HOOK: save / share / listen pills of this saying
            // super admin only: hide this saying from everyone, or show it again
            HidePill(HiddenSection.Qawl, item.fp, QawlWords.shown(item), state.id, Modifier.padding(top = 12.dp))
        }

        if (members.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                QawlHeading("رواياته الأخرى بمعناه (${members.size})", 22)
                Text(
                    "القول نفسه في نصوص أخرى، وقد تذكر ثمرة أو مناسبة غير المذكورة أعلاه.",
                    style = AppFont.sans(14, color = c.muted, lineHeight = 1.7f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            QawlGrid(members, gridColumns(420)) { m, mod -> QawlMemberRow(m, mod) }
        }

        Box(Modifier.padding(top = 18.dp)) {
            QawlBackLink("→ بقية أقوال «${state.title}»") { nav.openState(state.id) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** One «بمعناه» member: the saying and its facts; the full text and its source when opened. */
@Composable
private fun QawlMemberRow(item: QawlItem, modifier: Modifier) {
    val c = ilm
    var open by remember { mutableStateOf(false) }
    HiddenMark(HiddenStore.isHiddenSaying(item.fp), modifier) {
    Column(Modifier.fillMaxWidth().qPanel(radius = 12.dp, border = if (open) c.gold.copy(alpha = 0.5f) else c.line, padH = 16.dp, padV = 16.dp)) {
        Column(Modifier.fillMaxWidth().clickable { open = !open }) {
            Text(QawlWords.shown(item), style = AppFont.amiri(20, color = c.gold, lineHeight = 1.9f), modifier = Modifier.fillMaxWidth())
            QawlFacts(item)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    listOfNotNull(item.ref, item.grade).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = AppFont.sans(12, color = c.muted),
                    modifier = Modifier.weight(1f),
                )
                if (!open) Text("النص كاملًا ▾", style = AppFont.sans(12, color = c.gold))
            }
        }
        if (open) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Hairline(Modifier.padding(bottom = 12.dp))
                QawlSayingText(item)
                QawlSourceBlock(item)
            }
        }
    }
    }   // HiddenMark
}

// MARK: - /qawl/method

@Composable
fun QawlMethodScreen(nav: NavController) {
    QawlLoader(key = "index", title = "المنهج والحدود", onBack = { nav.popBackStack() }, load = ::qawlIndex) { ix ->
        // the first two lines: the workbook's title and subtitle
        QawlMethodContent(nav, ix.index.guide.drop(2))
    }
}

@Composable
private fun QawlMethodContent(nav: NavController, lines: List<String>) {
    val c = ilm
    IlmPage(title = "المنهج والحدود", onBack = { nav.popBackStack() }) {
        Column(Modifier.fillMaxWidth().qPanel(padH = 20.dp, padV = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("المنهج والحدود", style = AppFont.sans(14, color = c.gold))
            Text("كيف جُمعت هذه الأقوال", style = AppFont.serif(30, color = c.cream), modifier = Modifier.fillMaxWidth())
        }
        Column(Modifier.fillMaxWidth().qPanel(padH = 20.dp, padV = 20.dp)) {
            lines.forEachIndexed { i, line ->
                if (QawlWords.isHeading(line)) {
                    QawlHeading(line, 22, c.gold, Modifier.padding(top = if (i == 0) 0.dp else 24.dp))
                } else {
                    Text(
                        line,
                        style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f), lineHeight = 1.9f),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// MARK: - /qawl/search (over the titles of the categories and states: the index only, no big download)

@Composable
fun QawlSearchScreen(nav: NavController) {
    QawlLoader(key = "index", title = "البحث", onBack = { nav.popBackStack() }, load = ::qawlIndex) { ix ->
        QawlSearchContent(nav, ix)
    }
}

@Composable
private fun QawlSearchContent(nav: NavController, ix: QawlIndexData) {
    val c = ilm
    var q by remember { mutableStateOf("") }
    val terms = Arabic.normalize(q).split(' ').filter { it.isNotEmpty() }
    val catsOf = remember(ix) { ix.cats.associateBy { it.id } }
    val states = if (terms.isEmpty()) emptyList() else ix.index.states.filter { s ->
        val hay = Arabic.normalize("${catsOf[s.catId]?.title.orEmpty()} ${s.title}")
        terms.all { hay.contains(it) }
    }
    val cats = if (terms.isEmpty()) emptyList() else ix.cats.filter { cat ->
        val hay = Arabic.normalize(cat.title)
        terms.all { hay.contains(it) }
    }
    IlmPage(title = "البحث", onBack = { nav.popBackStack() }) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.fillMaxWidth().clip(shape).background(c.surface).border(BorderStroke(1.dp, c.gold.copy(alpha = 0.4f)), shape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (q.isEmpty()) Text("اكتب حالك: مثلًا «الخوف» أو «الدَّين»", style = AppFont.sans(16, color = c.muted))
            BasicTextField(
                value = q,
                onValueChange = { q = it },
                singleLine = true,
                textStyle = AppFont.sans(16, color = c.cream),
                cursorBrush = SolidColor(c.gold),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (terms.isNotEmpty()) {
            Text(
                if (states.isEmpty() && cats.isEmpty()) "لا نتائج. جرّب كلمة أخرى." else "${QawlWords.count(states.size, Arabic.situations)}",
                style = AppFont.sans(14, color = c.muted),
            )
            if (cats.isNotEmpty()) QawlGrid(cats, gridColumns(360)) { cat, m -> CatBox(nav, ix, cat, m) }
            QawlGrid(states, gridColumns(360), gap = 8.dp) { s, m -> SearchStateRow(nav, s, catsOf[s.catId]?.title, m) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SearchStateRow(nav: NavController, s: QawlState, catTitle: String?, modifier: Modifier) {
    val c = ilm
    Column(modifier.qPanel(radius = 12.dp, padH = 16.dp, padV = 14.dp, onClick = { nav.openState(s.id) }), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (catTitle != null) Text(catTitle, style = AppFont.sans(12, color = c.muted))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.title, style = AppFont.serif(18, FontWeight.Medium, color = c.cream), modifier = Modifier.weight(1f))
            Text("${QawlWords.count(s.counts.cards, QawlWords.sayings)} ←", style = AppFont.sans(14, color = c.gold))
        }
    }
}
