@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.nav.LocalNav
import com.pharmjeed.ilmminalkitab.packs.SunanSeg
import com.pharmjeed.ilmminalkitab.packs.SunnahApply
import com.pharmjeed.ilmminalkitab.packs.SunnahItem
import com.pharmjeed.ilmminalkitab.packs.SunnahQuran
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.GoldButton
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.CancellationException

/** The site's --error (#b4443c): the «ما تتجنّبه» edge and «عاقبته». */
val SunanError = Color(0xFFB4443C)

// MARK: - routes and navigation

/** Routes of the sunan section; every one starts with `sunan` (the section home is `sunan`). */
object SunanRoutes {
    const val Home = "sunan"
    const val All = "sunan/all"
    const val Ask = "sunan/ask"
    const val Search = "sunan/search"
    const val Macro = "sunan/macro"
    const val MacroDomainP = "sunan/macro/{group}"
    const val Pairs = "sunan/pairs"
    const val Method = "sunan/method"
    const val Day = "sunan/day"
    const val DayPeriodP = "sunan/day/period/{id}"
    const val DayTimeP = "sunan/day/time/{id}"
    const val Deeds = "sunan/deeds"
    const val DeedKindP = "sunan/deeds/kind/{kind}"
    const val DeedCategoryP = "sunan/deeds/cat/{kind}/{idx}"
    const val DeedP = "sunan/deeds/deed/{id}"
    const val DomainP = "sunan/domain/{id}"
    const val NeedP = "sunan/need/{id}"
    const val StateP = "sunan/state/{id}"
    const val ItemP = "sunan/item/{fp}/{stateId}"

    fun macroDomain(group: Int) = "sunan/macro/$group"
    fun dayPeriod(id: Int) = "sunan/day/period/$id"
    fun dayTime(id: Int) = "sunan/day/time/$id"
    fun deedKind(kind: String) = "sunan/deeds/kind/$kind"
    fun deedCategory(kind: String, idx: Int) = "sunan/deeds/cat/$kind/$idx"
    fun deed(id: Int) = "sunan/deeds/deed/$id"
    fun domain(id: Int) = "sunan/domain/$id"
    fun need(id: Int) = "sunan/need/$id"
    fun state(id: Int) = "sunan/state/$id"

    /** [stateId] is a lookup hint (every list knows it); 0 means unknown. */
    fun item(fp: String, stateId: Int) = "sunan/item/$fp/$stateId"
}

/** Words typed on one page and carried to the next (the search box → «اسأل عن موقفك» or the search page). */
object SunanHandoff {
    @Volatile private var pending: String = ""
    fun put(text: String) { pending = text }
    fun take(): String { val t = pending; pending = ""; return t }
}

class SunanNav(private val nav: NavController) {
    fun go(route: String) { nav.navigate(route) }

    /** Replaces the current page (previous / next siblings), as the iOS `replaceLast`. */
    fun replace(route: String) {
        val cur = nav.currentDestination?.route
        nav.navigate(route) { if (cur != null) popUpTo(cur) { inclusive = true } }
    }

    /** The section home («السنن والأسباب»). */
    fun home() { nav.navigate(SunanRoutes.Home) { popUpTo(SunanRoutes.Home); launchSingleTop = true } }

    fun back() { nav.popBackStack() }
}

@Composable
fun rememberSunanNav(): SunanNav {
    val nav = LocalNav.current
    return remember(nav) { SunanNav(nav) }
}

/** A breadcrumb: its label and the route it opens (null = the section home). */
class Crumb(val label: String, val route: String?)

val SunanHomeCrumb = Crumb(SunanText.title, null)

// MARK: - screen chrome, loader, grid

/** A sunan page: the app's chrome (back arrow + inline title) over a scrolling column that fills the width. */
@Composable
fun SunanScreen(title: String, content: @Composable ColumnScope.() -> Unit) {
    val sn = rememberSunanNav()
    IlmPage(
        title = title,
        onBack = { sn.back() },
        padding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

private sealed class LoadState<out T> {
    object Loading : LoadState<Nothing>()
    object Failed : LoadState<Nothing>()
    class Ready<T>(val value: T) : LoadState<T>()
}

/** Loads a value off the main thread, then shows the content («جارٍ التحميل…» meanwhile). */
@Composable
fun <T> SunanLoader(key: Any, load: suspend () -> T, content: @Composable (T) -> Unit) {
    var state by remember(key) { mutableStateOf<LoadState<T>>(LoadState.Loading) }
    LaunchedEffect(key) {
        state = try {
            LoadState.Ready(load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadState.Failed
        }
    }
    val c = ilm
    when (val s = state) {
        is LoadState.Ready -> content(s.value)
        LoadState.Failed -> Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
            Text("تعذّر تحميل هذه الصفحة.", style = AppFont.sans(16, color = c.muted))
        }
        LoadState.Loading -> Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = c.gold, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                Text("جارٍ التحميل…", style = AppFont.sans(15, color = c.muted))
            }
        }
    }
}

/** The pack could not be read at all. */
@Composable
fun SunanUnavailable() {
    Box(Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
        Text("تعذّر تحميل هذه الصفحة.", style = AppFont.sans(16, color = ilm.muted))
    }
}

/** Cards in [cols] equal columns (rows keep their cards the same height). */
@Composable
fun <T> SunanGrid(list: List<T>, cols: Int, gap: Dp = 8.dp, item: @Composable (T, Modifier) -> Unit) {
    if (cols <= 1) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            list.forEach { item(it, Modifier) }
        }
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        list.chunked(cols).forEach { rowItems ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                rowItems.forEach { item(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// MARK: - boxes

/** `rounded-xl border border-line bg-surface` list row; [avoid] adds the site's red edge at the start side. */
@Composable
fun SunanBox(
    modifier: Modifier = Modifier,
    border: Color? = null,
    avoid: Boolean = false,
    fill: Color? = null,
    h: Dp = 16.dp,
    v: Dp = 12.dp,
    radius: Dp = 12.dp,
    spacing: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ilm
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill ?: c.surface)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .drawWithContent {
                drawContent()
                if (avoid) {
                    val w = 2.dp.toPx()
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
                    drawRect(SunanError.copy(alpha = 0.6f), topLeft = Offset(x, 0f), size = Size(w, size.height))
                }
            }
            .border(1.dp, border ?: c.line, shape)
            .padding(horizontal = h, vertical = v),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** `rounded-2xl border bg-surface` header; [avoid] adds the red edge. */
@Composable
fun SunanHeaderBox(gold: Boolean = false, avoid: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val c = ilm
    SunanBox(border = if (gold) c.gold.copy(alpha = 0.4f) else c.line, avoid = avoid, h = 20.dp, v = 20.dp, radius = 16.dp, spacing = 4.dp, content = content)
}

/** Thin separator line. */
@Composable
fun SunanLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(ilm.line))
}

/** «افتح ←» footer of a card, with an optional count on the other side. */
@Composable
fun OpenFooter(count: String? = null, size: Int = 14) {
    val c = ilm
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (count != null) Text(count, style = AppFont.sans(size, color = c.gold), modifier = Modifier.weight(1f))
        else Spacer(Modifier.weight(1f))
        Text("افتح ←", style = AppFont.sans(size, color = c.gold))
    }
}

// MARK: - text blocks

/** Bold section title (`font-display text-step-1/2`). */
@Composable
fun SunanHeading(text: String, size: Int = 22, color: Color? = null, modifier: Modifier = Modifier) {
    Text(text, style = AppFont.serif(size, color = color ?: ilm.cream), modifier = modifier.fillMaxWidth())
}

/** The small gold line above a page title. */
@Composable
fun Kicker(text: String) {
    Text(text, style = AppFont.sans(14, color = ilm.gold))
}

@Composable
fun PageTitle(text: String) {
    Text(text, style = AppFont.serif(30, color = ilm.cream))
}

@Composable
fun Gap(h: Int) {
    Spacer(Modifier.height(h.dp))
}

/** «ابدأ بهذه». */
@Composable
fun StarBadge() {
    val c = ilm
    Text(
        "ابدأ بهذه",
        style = AppFont.sans(12, FontWeight.Medium, color = c.gold),
        softWrap = false,
        modifier = Modifier
            .clip(CircleShape)
            .background(c.gold.copy(alpha = 0.1f))
            .border(1.dp, c.gold.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

/** «اجتهاد». */
@Composable
fun IjtihadBadge() {
    val c = ilm
    Text(
        "اجتهاد",
        style = AppFont.sans(11, color = c.muted),
        softWrap = false,
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, c.line, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** RunsLegend — the two colours, explained once per page. */
@Composable
fun RunsLegend(cause: String = "السبب", result: String = "النتيجة", size: Int = 12, prefix: String = "") {
    val c = ilm
    val s = buildAnnotatedString {
        append(prefix)
        withStyle(SpanStyle(color = c.gold)) { append("بالذهبي: $cause") }
        append(" · ")
        withStyle(SpanStyle(color = c.result)) { append("بالأخضر: $result") }
    }
    Text(s, style = AppFont.sans(size, color = c.muted), modifier = Modifier.fillMaxWidth())
}

/** «طريقة التطبيق» box (`border-r-2 border-gold/60 bg-gold/5`). */
@Composable
fun ApplyBox(apply: SunnahApply, titled: Boolean = false) {
    val c = ilm
    val shape = RoundedCornerShape(8.dp)
    val label = SunanText.applyLabel(apply.k)
    val line = buildAnnotatedString {
        if (label != null) {
            withStyle(SpanStyle(color = c.gold, fontWeight = FontWeight.Bold)) { append("$label: ") }
        }
        append(apply.t)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.gold.copy(alpha = 0.05f))
            .drawWithContent {
                drawContent()
                val w = 2.dp.toPx()
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
                drawRect(c.gold.copy(alpha = 0.6f), topLeft = Offset(x, 0f), size = Size(w, size.height))
            }
            .padding(horizontal = 12.dp, vertical = if (titled) 8.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (titled) Text("طريقة التطبيق", style = AppFont.sans(16, FontWeight.Bold, color = c.gold))
        Text(line, style = AppFont.sans(if (titled) 16 else 14, color = c.cream.copy(alpha = 0.95f)))
    }
}

/** SunanItemCard — one sunnah in a list: the easy line, its source, and how many say the same. */
@Composable
fun SunanItemCard(item: SunnahItem, n: Int? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = ilm
    val similar = item.similar?.size ?: 0
    SunanBox(
        modifier, border = if (item.isStar) c.gold.copy(alpha = 0.45f) else c.line,
        h = 16.dp, v = 16.dp, spacing = 8.dp, onClick = onClick,
    ) {
        if (item.isStar || item.isIjtihad || n != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (n != null) Text("$n", style = AppFont.sans(12, color = c.muted))
                if (item.isStar) StarBadge()
                if (item.isIjtihad) IjtihadBadge()
            }
        }
        Text(SunanText.easy(item.easy, c), style = AppFont.sans(18))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Text(SunanText.sourceLine(item), style = AppFont.sans(12, color = c.muted), modifier = Modifier.weight(1f))
            if (similar > 0) Text("+$similar بمعناها", style = AppFont.sans(12, color = c.gold), softWrap = false)
        }
        // HIDE_HOOK: the super admin's hidden mark on this card (later phase)
    }
}

/** QuranItemText — each ayah verbatim in ﴿ ﴾ with its highlighted runs, then the reference. */
@Composable
fun QuranItemText(quran: SunnahQuran, size: Int = 24) {
    val c = ilm
    val ayat = SunanText.quranAyat(quran.text, quran.hl)
    val surah = Surahs.name(quran.s)
    val base = AppFont.amiri(size, color = c.cream)
    val numStyle = AppFont.sans(12, color = c.muted).toSpanStyle()
    val refStyle = AppFont.sans(14, color = c.gold).toSpanStyle()
    val range = if (quran.from == quran.to) "${quran.from}" else "${quran.from}–${quran.to}"
    val text = buildAnnotatedString {
        for (a in ayat) {
            append("﴿")
            append(SunanText.attr(a.runs, c))
            append("﴾")
            if (a.a > 0 && ayat.size > 1) withStyle(numStyle) { append(" (${a.a})") }
            append(" ")
        }
        withStyle(refStyle) { append(" " + SunanText.nowrap("[${if (surah.isEmpty()) "" else "$surah: "}$range]")) }
    }
    SelectionContainer { Text(text, style = base, modifier = Modifier.fillMaxWidth()) }
}

/** HadithRuns — the full text «…» in Amiri, cause / result runs coloured (no second «» when the text has its own). */
@Composable
fun HadithRuns(segs: List<SunanSeg>) {
    val c = ilm
    val quoted = SunanText.plain(segs).trim().startsWith("«")
    val inner = SunanText.attr(SunanText.segRuns(segs), c)
    val all = if (quoted) inner else buildAnnotatedString { append("«"); append(inner); append("»") }
    SelectionContainer { Text(all, style = AppFont.amiri(20, color = c.cream), modifier = Modifier.fillMaxWidth()) }
}

/** The item page's `<details>` folds (التخريج، باب الحديث، روايات أخرى، لماذا هي اجتهاد؟). */
@Composable
fun SunanFold(title: String, open: Boolean = false, content: @Composable () -> Unit) {
    val c = ilm
    var isOpen by remember { mutableStateOf(open) }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(if (isOpen) c.gold.copy(alpha = 0.1f) else Color.Transparent)
                .border(1.dp, c.gold.copy(alpha = 0.45f), CircleShape)
                .clickable { isOpen = !isOpen }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = AppFont.sans(14, color = c.gold))
            Text(if (isOpen) "▴" else "▾", style = AppFont.sans(14, color = c.gold))
        }
        if (isOpen) content()
    }
}

/** `list-disc` bullets. */
@Composable
fun BulletList(lines: List<String>) {
    val c = ilm
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { l ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•", style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)))
                Text(l, style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)), modifier = Modifier.weight(1f))
            }
        }
    }
}

/** `rounded-full border border-gold/30 bg-gold/5 text-gold/90` chip. */
@Composable
fun SunanChip(text: String, size: Int = 12, onClick: (() -> Unit)? = null) {
    val c = ilm
    Text(
        text,
        style = AppFont.sans(size, color = c.gold.copy(alpha = 0.9f)),
        modifier = Modifier
            .clip(CircleShape)
            .background(c.gold.copy(alpha = 0.05f))
            .border(1.dp, c.gold.copy(alpha = 0.3f), CircleShape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = if (size >= 14) 9.dp else 7.dp),
    )
}

/** An outlined pill link (muted text), e.g. the needs under a macro rule. */
@Composable
fun OutlinePill(text: String, size: Int = 12, onClick: () -> Unit) {
    val c = ilm
    Text(
        text,
        style = AppFont.sans(size, color = c.muted),
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, c.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** The bottom «→ بقية …» link (`rounded-xl border border-line bg-surface px-4 py-3 text-sm`). */
@Composable
fun SunanBackLink(text: String, onClick: () -> Unit) {
    val c = ilm
    val shape = RoundedCornerShape(12.dp)
    Text(
        text,
        style = AppFont.sans(14, color = c.cream),
        modifier = Modifier
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** Breadcrumbs: links to the pages above, then the current page's name. */
@Composable
fun CrumbsView(trail: List<Crumb>, current: String, bottom: Int = 16) {
    val c = ilm
    val sn = rememberSunanNav()
    if (trail.size > 1 || trail.any { it.route != null }) {
        FlowRow(
            Modifier.fillMaxWidth().padding(bottom = bottom.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            trail.forEach { cr ->
                Text(
                    cr.label,
                    style = AppFont.sans(14, color = c.gold.copy(alpha = 0.9f)).copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                    modifier = Modifier.clickable { if (cr.route == null) sn.home() else sn.go(cr.route) },
                )
                Text("›", style = AppFont.sans(14, color = c.muted))
            }
            Text(current, style = AppFont.sans(14, color = c.cream.copy(alpha = 0.8f)))
        }
    }
}

// MARK: - inputs

/** A rounded text field with an optional search glass and a clear button (the sunan search boxes). */
@Composable
fun SunanSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    surface: Boolean = false,
    minHeight: Dp = 46.dp,
    textSize: Int = 16,
    onSubmit: () -> Unit = {},
) {
    val c = ilm
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(CircleShape)
            .background(if (surface) c.surface else c.bg.copy(alpha = 0.4f))
            .border(1.dp, c.line, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (glass) Icon(Icons.Filled.Search, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(if (it.length > 120) it.take(120) else it) },
            singleLine = true,
            textStyle = AppFont.sans(textSize, color = c.cream),
            cursorBrush = SolidColor(c.gold),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, style = AppFont.sans(textSize, color = c.muted), maxLines = 1)
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Icon(
                Icons.Filled.Close, contentDescription = "مسح", tint = c.muted,
                modifier = Modifier.size(22.dp).clickable { onValueChange("") },
            )
        }
    }
}

/** A secondary pill: outlined, cream text. */
@Composable
fun SecondaryPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = ilm
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .border(1.dp, c.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppFont.sans(15, FontWeight.Medium, color = c.cream), textAlign = TextAlign.Center)
    }
}

/** A centred message card (no results). */
@Composable
fun SunanEmptyCard(content: @Composable ColumnScope.() -> Unit) {
    SunanBox(h = 24.dp, v = 24.dp, spacing = 8.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A text made of several annotated pieces, kept for pages that colour part of a line. */
fun annotated(vararg parts: Pair<String, Color?>): AnnotatedString = buildAnnotatedString {
    for ((t, col) in parts) if (col != null) withStyle(SpanStyle(color = col)) { append(t) } else append(t)
}
