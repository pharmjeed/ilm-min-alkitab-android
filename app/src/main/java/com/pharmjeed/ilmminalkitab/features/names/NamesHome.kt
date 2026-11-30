package com.pharmjeed.ilmminalkitab.features.names

import androidx.compose.foundation.background
import com.pharmjeed.ilmminalkitab.features.more.hiddenListRoute
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import com.pharmjeed.ilmminalkitab.account.HiddenSectionEntry
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.Door
import com.pharmjeed.ilmminalkitab.packs.NameCard
import com.pharmjeed.ilmminalkitab.packs.NameDetail
import com.pharmjeed.ilmminalkitab.packs.NameDetails
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.BrandMark
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.ui.isWide
import com.pharmjeed.ilmminalkitab.util.Arabic
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val HERO_AYAH = "﴿وَلِلَّهِ الْأَسْمَاءُ الْحُسْنَىٰ فَادْعُوهُ بِهَا﴾"

/** The names home («كنز الأسماء الحسنى»): hero → «ماذا تشعر الآن؟» → «اسم اليوم». */
@Composable
internal fun NamesHomeScreen(nav: NavController) {
    val repo = Content.namesRepo
    val nod = remember { repo.nameOfDay() }
    NamesPage("كنز الأسماء الحسنى", { nav.popBackStack() }) {
        // the super admin only: «المخفيات»
        padded { HiddenSectionEntry(HiddenSection.Names, { nav.navigate(hiddenListRoute(HiddenSection.Names)) }, Modifier.padding(bottom = 16.dp)) }
        padded { HeroSection(nav) }
        padded(top = 24.dp) { FeelEntry(nav, heading = false) }
        if (nod != null) padded(top = 48.dp) { NameOfDaySection(nav, nod) }
    }
}

/** components/home/HomeSections.tsx HeroSection. */
@Composable
private fun HeroSection(nav: NavController) {
    var query by remember { mutableStateOf("") }
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ilm.surface)
            .border(1.dp, ilm.line, shape),
    ) {
        BrandMark(
            ilm.gold.copy(alpha = 0.06f),
            Modifier.align(Alignment.TopEnd).offset(x = (-120).dp, y = (-120).dp).size(420.dp),
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandMark(ilm.gold, Modifier.size(56.dp))
            HeroAyah(HERO_AYAH)
            Serif("أسماء الله الحسنى كما وردت في القرآن", 36, align = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
            SearchField(
                query, { query = it }, "ابحث عن اسم، أو كلمة من آية، أو مرجع مثل: البقرة 255",
                modifier = Modifier.padding(top = 28.dp).widthIn(max = 560.dp),
                fill = ilm.bg.copy(alpha = 0.4f), minHeight = 52.dp, fontSize = 16,
                onSearch = { nav.navigate(NR.allNames(query)) },
            )
            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryPill("تصفّح الأسماء") { nav.navigate(NR.allNames()) }
                PrimaryPill("اسأل عن موقفك") { nav.navigate(NR.ask()) }
            }
        }
    }
}

/** The Quran line of the hero: gold, Amiri (scripture), centred. */
@Composable
private fun HeroAyah(text: String) {
    androidx.compose.material3.Text(
        text,
        Modifier.fillMaxWidth().padding(top = 20.dp),
        style = AppFont.amiri(26, color = ilm.gold, lineHeight = 1.8f),
        textAlign = TextAlign.Center,
    )
}

/** components/feel/FeelEntry.tsx — the question, the swipeable rail of doors, and «ما بأنفسهم». */
@Composable
internal fun FeelEntry(nav: NavController, heading: Boolean) {
    val repo = Content.namesRepo
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ilm.surface)
            .border(1.dp, ilm.line, shape)
            .padding(vertical = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Serif("ماذا تشعر الآن؟", if (heading) 34 else 32, align = TextAlign.Center)
            Sans("اختر حالك، ونصل بك إلى الأسماء التي تدعو بها", 14, color = ilm.muted, align = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
        FeelRail(nav, repo.doors, Modifier.padding(top = 24.dp))
        if (repo.inner.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Rule(Modifier.weight(1f))
                    Sans("أو ابدأ من قلبك", 13, color = ilm.muted)
                    Rule(Modifier.weight(1f))
                }
                val box = RoundedCornerShape(12.dp)
                Column(
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .clip(box)
                        .background(ilm.gold.copy(alpha = 0.05f))
                        .border(1.dp, ilm.gold.copy(alpha = 0.45f), box)
                        .clickable { nav.navigate(NR.Anfus) }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Serif("ما بأنفسهم", 22, color = ilm.gold, modifier = Modifier.weight(1f))
                        Sans("افتح ←", 13, color = ilm.gold)
                    }
                    Sans("حين يكون ما تحتاج تغييره في نفسك لا في ظرفك: همٌّ في الصدر، أو نفسٌ تغالبها، أو علّةٌ في القلب.", 16, color = ilm.cream.copy(alpha = 0.9f), lh = 1.7f)
                    Sans(repo.inner.joinToString(" · ") { it.label }, 13, color = ilm.muted, lh = 1.7f, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** components/feel/FeelRail.tsx — swipe sideways, settles on a card, dots show the position. */
@Composable
private fun FeelRail(nav: NavController, doors: List<Door>, modifier: Modifier = Modifier) {
    if (doors.isEmpty()) return
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val gap = 12.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val total = maxWidth
        val cols = if (total >= 1000.dp) 3 else if (total >= 600.dp) 2 else 1
        val cardW: Dp = if (cols == 1) total - 64.dp else (total - 40.dp - gap * (cols - 1)) / cols
        val stepPx = with(LocalDensity.current) { (cardW + gap).toPx() }

        // settle on the nearest card when a swipe ends
        LaunchedEffect(scroll.isScrollInProgress, stepPx) {
            if (!scroll.isScrollInProgress && stepPx > 0f) {
                val target = ((scroll.value / stepPx).roundToInt() * stepPx).coerceAtMost(scroll.maxValue.toFloat())
                if (abs(target - scroll.value) > 2f) scroll.animateScrollTo(target.roundToInt())
            }
        }
        val active = when {
            scroll.maxValue > 0 && scroll.value >= scroll.maxValue - 1 -> doors.size - 1
            else -> (scroll.value / stepPx).roundToInt().coerceIn(0, doors.size - 1)
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                doors.forEach { d ->
                    FeelCard(d, Modifier.width(cardW).fillMaxHeight()) { nav.navigate(NR.door(d.id)) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                doors.forEachIndexed { i, _ ->
                    val on = i == active
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(if (on) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (on) ilm.gold else ilm.line)
                            .clickable { scope.launch { scroll.animateScrollTo((i * stepPx).roundToInt().coerceAtMost(scroll.maxValue)) } },
                    )
                }
            }
        }
    }
}

/** One door: number, label, the website's lead line, its covers as chips, «N حالة · افتح ←». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeelCard(door: Door, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .clip(shape)
            .background(ilm.surface)
            .border(1.dp, ilm.gold.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).border(1.dp, ilm.line, CircleShape), contentAlignment = Alignment.Center) {
                Sans("${door.id}", 16, color = ilm.gold, lh = 1.2f)
            }
            Serif(door.label, 26)
            val lead = door.lead ?: door.description
            if (lead.isNotEmpty()) Sans(lead, 16, color = ilm.muted, lh = 1.65f)
            val covers = door.covers
            if (!covers.isNullOrEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    covers.forEach { c ->
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(ilm.gold.copy(alpha = 0.05f))
                                .border(1.dp, ilm.gold.copy(alpha = 0.3f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) { Sans(c, 13, color = ilm.gold.copy(alpha = 0.9f), lh = 1.3f) }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Rule()
                Row(Modifier.fillMaxWidth()) {
                    Sans(Arabic.count(door.situationIds.size, Arabic.situations), 14, color = ilm.gold, modifier = Modifier.weight(1f))
                    Sans("افتح ←", 14, color = ilm.gold)
                }
            }
        }
        // the gold edge at the card's end (before:end-0 before:w-[3px])
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(3.dp)
                .background(Brush.verticalGradient(listOf(ilm.gold, ilm.gold.copy(alpha = 0f)))),
        )
    }
}

/** components/home/HomeSections.tsx NameOfDay. */
@Composable
private fun NameOfDaySection(nav: NavController, card: NameCard) {
    var detail by remember(card.id) { mutableStateOf<NameDetail?>(null) }
    LaunchedEffect(card.id) { detail = tryLoad { NameDetails.detail(card.id) } }
    val wide = isWide()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Serif("اسم اليوم", 26, modifier = Modifier.weight(1f))
            Sans("افتح الاسم ←", 14, color = ilm.gold, modifier = Modifier.clickable { nav.navigate(NR.name(card.id)) }.padding(vertical = 8.dp))
        }
        SiteCard(border = ilm.gold.copy(alpha = 0.4f), padding = 20.dp) {
            val left: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    Sans("الاسم رقم ${card.id}", 13, color = ilm.gold)
                    Serif(card.name, 32, modifier = Modifier.padding(top = 4.dp).clickable { nav.navigate(NR.name(card.id)) })
                    detail?.let {
                        Sans(Arabic.firstLines(it.meaning, 3), 14, color = ilm.muted, lh = 1.75f, modifier = Modifier.padding(top = 12.dp))
                    }
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sans("${card.positions} موضعًا · ${card.surahs} سورة", 13, color = ilm.muted)
                        if (card.hadiths > 0) {
                            Sans(" · ", 13, color = ilm.muted)
                            Sans(
                                "${Arabic.count(card.hadiths, Arabic.witnesses)} من السنة", 13, color = ilm.gold,
                                modifier = Modifier.clickable { nav.navigate(NR.name(card.id, tab = NameTab.Sunnah)) }.padding(vertical = 6.dp),
                            )
                        }
                    }
                }
            }
            val right: @Composable (Modifier) -> Unit = { m ->
                SiteCard(m, radius = 12.dp, fill = ilm.bg.copy(alpha = 0.4f)) {
                    Sans("متى أدعو به؟", 13, color = ilm.gold)
                    val pray = detail?.let { Arabic.firstLines(it.whenPray, 3) } ?: ""
                    Sans(if (pray.isEmpty()) "—" else pray, 14, color = ilm.cream.copy(alpha = 0.9f), lh = 1.9f, modifier = Modifier.padding(top = 8.dp))
                    Sans(
                        "اقرأ «متى أدعو به» كاملًا ←", 14, color = ilm.gold,
                        modifier = Modifier.padding(top = 4.dp).clickable { nav.navigate(NR.name(card.id, tab = NameTab.Pray)) }.padding(vertical = 8.dp),
                    )
                }
            }
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    left(Modifier.weight(1f))
                    right(Modifier.weight(1f))
                }
            } else {
                left(Modifier.fillMaxWidth())
                right(Modifier.fillMaxWidth().padding(top = 16.dp))
            }
        }
    }
}
