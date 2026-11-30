package com.pharmjeed.ilmminalkitab.features.names

import android.content.Intent
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.net.Site
import com.pharmjeed.ilmminalkitab.packs.NameDetail
import com.pharmjeed.ilmminalkitab.packs.NameDetails
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.util.Arabic
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

// Shared pieces of the names section: the site's cards, pills, chips and text blocks (iOS `NamesUI.swift`).

internal val PagePad = 16.dp

// MARK: - text shorthands (the font styles come from the shared AppFont)

@Composable
internal fun Sans(
    text: String,
    size: Int = 16,
    color: Color = ilm.cream,
    weight: FontWeight = FontWeight.Normal,
    lh: Float = 1.6f,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    underline: Boolean = false,
) {
    val base = AppFont.sans(size, weight, color, lh)
    Text(
        text,
        modifier,
        style = if (underline) base.copy(textDecoration = TextDecoration.Underline) else base,
        textAlign = align,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

@Composable
internal fun SansA(
    text: AnnotatedString,
    size: Int = 16,
    color: Color = ilm.cream,
    weight: FontWeight = FontWeight.Normal,
    lh: Float = 1.6f,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
) {
    Text(text, modifier, style = AppFont.sans(size, weight, color, lh), textAlign = align)
}

@Composable
internal fun Serif(
    text: String,
    size: Int = 24,
    color: Color = ilm.cream,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
) {
    Text(text, modifier, style = AppFont.serif(size, color = color), textAlign = align)
}

/** Text with a part in another colour (e.g. the number in gold): the parts alternate plain / marked. */
internal fun marked(vararg parts: Pair<String, Color?>): AnnotatedString = buildAnnotatedString {
    for ((s, c) in parts) {
        if (c == null) append(s) else withStyle(SpanStyle(color = c)) { append(s) }
    }
}

/** `white-space: pre-line` text with the light markdown the content uses (`**bold**`). */
internal fun richText(text: String): AnnotatedString {
    val parts = text.replace("\r\n", "\n").split("**")
    val balanced = parts.size % 2 == 1
    return buildAnnotatedString {
        parts.forEachIndexed { k, p ->
            val s = if (balanced || k == 0) p else "**$p"
            if (balanced && k % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s) } else append(s)
        }
    }
}

/** Appends [text] exactly as stored, colouring the [ranges] (from `Arabic.highlightRanges`). */
internal fun AnnotatedString.Builder.appendHighlighted(text: String, ranges: List<IntRange>, color: Color) {
    var pos = 0
    for (r in ranges) {
        val end = minOf(r.last + 1, text.length)
        if (r.first < pos || r.first >= end) continue
        if (r.first > pos) append(text.substring(pos, r.first))
        withStyle(SpanStyle(color = color)) { append(text.substring(r.first, end)) }
        pos = end
    }
    if (pos < text.length) append(text.substring(pos))
}

// MARK: - cards, pills, chips

/** `rounded border bg-surface` card. */
@Composable
internal fun SiteCard(
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    border: Color = ilm.line,
    fill: Color = ilm.surface,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}

@Composable
internal fun PrimaryPill(text: String, modifier: Modifier = Modifier, compact: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .heightIn(min = if (compact) 40.dp else 46.dp)
            .clip(CircleShape)
            .background(ilm.gold)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Sans(text, if (compact) 15 else 16, color = ilm.bg, weight = FontWeight.Medium, align = TextAlign.Center)
    }
}

@Composable
internal fun SecondaryPill(text: String, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = if (compact) 40.dp else 46.dp)
            .clip(CircleShape)
            .border(1.dp, ilm.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Sans(text, if (compact) 15 else 16, weight = FontWeight.Medium, align = TextAlign.Center)
    }
}

/** Gold-outlined pill link («→ السابق»، «كل الأسماء»…). */
@Composable
internal fun OutlineLink(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .border(1.dp, ilm.gold.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Sans(text, 14, color = ilm.gold, align = TextAlign.Center)
    }
}

/** Small bordered pill used by the card footers (نسخ · مشاركة · داخل صفحة الاسم). */
@Composable
internal fun ActionPill(text: String, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .border(1.dp, ilm.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = ilm.muted, modifier = Modifier.size(16.dp))
        Sans(text, 14, color = ilm.muted)
    }
}

/** Gold-outlined chip that links somewhere (`rounded-full border border-gold/45`). */
@Composable
internal fun GoldChip(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier
            .clip(CircleShape)
            .border(1.dp, ilm.gold.copy(alpha = 0.45f), CircleShape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Sans(text, 14, lh = 1.4f)
    }
}

@Composable
internal fun CountBadge(text: String, emerald: Boolean = false) {
    val shape = CircleShape
    Box(
        Modifier
            .clip(shape)
            .background(if (emerald) ilm.emerald.copy(alpha = 0.2f) else Color.Transparent)
            .border(1.dp, if (emerald) ilm.emerald.copy(alpha = 0.6f) else ilm.line, shape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Sans(text, 12, color = if (emerald) ilm.cream else ilm.muted, lh = 1.4f)
    }
}

/** components/feel/InnerMark.tsx: «صريح» filled gold, «مشترك» gold outline. */
@Composable
internal fun InnerMark(level: String?, modifier: Modifier = Modifier) {
    if (level != "صريح" && level != "مشترك") return
    val explicit = level == "صريح"
    Box(
        modifier
            .clip(CircleShape)
            .background(if (explicit) ilm.gold.copy(alpha = 0.15f) else Color.Transparent)
            .border(1.dp, ilm.gold.copy(alpha = if (explicit) 0.25f else 0.6f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 1.dp),
    ) {
        Sans(level.orEmpty(), 12, color = ilm.gold, weight = FontWeight.Medium, lh = 1.4f)
    }
}

/** A numbered circle (`1`, `2`…) as on the name cards. */
@Composable
internal fun NumberCircle(text: String, size: Dp = 40.dp, fontSize: Int = 14) {
    Box(Modifier.size(size).border(1.dp, ilm.gold.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
        Sans(text, fontSize, color = ilm.gold, lh = 1.2f)
    }
}

/** A thin rule. */
@Composable
internal fun Rule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(ilm.line))
}

/** components/feel/FeelCrumbs.tsx — the path when it is deeper than one step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Crumbs(trail: List<Pair<String, () -> Unit>>, current: String) {
    if (trail.size <= 1) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        trail.forEach { (label, go) ->
            Sans(label, 14, color = ilm.gold.copy(alpha = 0.9f), underline = true, modifier = Modifier.clickable(onClick = go).padding(vertical = 6.dp))
            Sans("›", 14, color = ilm.muted, modifier = Modifier.padding(vertical = 6.dp))
        }
        Sans(current, 14, color = ilm.cream.copy(alpha = 0.8f), modifier = Modifier.padding(vertical = 6.dp))
    }
}

// MARK: - text blocks

/** components/names/NamePageContent.tsx TextBlock: pre-line text, or «لا يوجد نص لهذا القسم.». */
@Composable
internal fun TextBlock(text: String?, size: Int = 17, empty: String = "لا يوجد نص لهذا القسم.") {
    val s = (text ?: "").trim()
    if (s.isEmpty()) {
        Sans(empty, size, color = ilm.muted, modifier = Modifier.fillMaxWidth())
    } else {
        SelectionContainer {
            Text(
                richText(text ?: ""),
                Modifier.fillMaxWidth(),
                style = AppFont.sans(size, color = ilm.cream.copy(alpha = 0.95f), lineHeight = 1.8f),
            )
        }
    }
}

/** components/verses/AyahText.tsx: the verse exactly as stored, in ﴿ ﴾, Amiri, the name in gold; optional reference. */
@Composable
internal fun AyahText(
    text: String,
    terms: List<String> = emptyList(),
    size: Int = 24,
    color: Color = ilm.cream,
    reference: String? = null,
    refSize: Int = 14,
    refColor: Color = ilm.gold,
    modifier: Modifier = Modifier,
) {
    val gold = ilm.gold
    val ranges = remember(text, terms) { Arabic.highlightRanges(text, terms) }
    val refStyle = AppFont.sans(refSize, color = refColor).toSpanStyle()
    val annotated = buildAnnotatedString {
        append("﴿")
        appendHighlighted(text, ranges, gold)
        append("﴾")
        if (reference != null) withStyle(refStyle) { append("  "); append(reference) }
    }
    SelectionContainer {
        Text(annotated, modifier.fillMaxWidth(), style = AppFont.amiri(size, color = color, lineHeight = 1.95f))
    }
}

// MARK: - loading helpers

/** A suspend load that returns null on failure (never swallows cancellation). */
internal suspend fun <T> tryLoad(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

/** Loads a name's chunk off the main thread, then shows the content («جارٍ التحميل…» meanwhile). */
@Composable
internal fun NameDetailLoader(id: Int, title: String, onBack: () -> Unit, content: @Composable (NameDetail) -> Unit) {
    var detail by remember(id) { mutableStateOf<NameDetail?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        val d = tryLoad { NameDetails.detail(id) }
        if (d == null) failed = true else detail = d
    }
    val d = detail
    if (d != null) {
        // positions the owner hid from everyone are dropped (numbering stays as published); the super admin keeps them
        val shown = if (HiddenStore.isSuperAdmin || d.verses.none { HiddenStore.isHiddenPosition(d.id, it.s, it.a) }) d
        else d.copy(verses = d.verses.filter { !HiddenStore.concealsPosition(d.id, it.s, it.a) })
        content(shown)
    } else {
        IlmPage(title = title, onBack = onBack, scroll = false) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (failed) {
                    Sans("تعذّر تحميل هذا الاسم.", 16, color = ilm.muted)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = ilm.gold, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                        Sans("جارٍ التحميل…", 15, color = ilm.muted)
                    }
                }
            }
        }
    }
}

// MARK: - share / copy

@Composable
internal fun CopyPill(label: String, text: String) {
    val clip = LocalClipboardManager.current
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(done) {
        if (done) { delay(1800); done = false }
    }
    ActionPill(if (done) "تم النسخ" else label, Icons.Outlined.ContentCopy) {
        clip.setText(AnnotatedString(text))
        done = true
    }
}

@Composable
internal fun SharePill(title: String, text: String, url: String) {
    val ctx = LocalContext.current
    ActionPill("مشاركة", Icons.Outlined.Share) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$text\n$url")
        }
        runCatching { ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

internal fun nameUrl(id: Int): String = Site.url("/names/$id")

// MARK: - search field

/** A capsule text field with a search icon, a placeholder and an optional clear button. */
@Composable
internal fun SearchField(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fill: Color = ilm.surface,
    minHeight: Dp = 44.dp,
    fontSize: Int = 15,
    onSearch: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, ilm.line, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Search, null, tint = ilm.muted, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = AppFont.sans(fontSize, color = ilm.cream),
            cursorBrush = SolidColor(ilm.gold),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Sans(placeholder, fontSize, color = ilm.muted, maxLines = 1)
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Icon(Icons.Filled.Close, "مسح", tint = ilm.muted, modifier = Modifier.size(20.dp).clickable { onValue("") })
        }
    }
}

// MARK: - page + grids

/** A names page: back arrow + title, then a lazily composed column that fills the full width. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NamesPage(
    title: String?,
    onBack: () -> Unit,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    IlmPage(title = title, onBack = onBack, padding = PaddingValues(0.dp), scroll = false) {
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            state = state,
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            content = content,
        )
    }
}

/** An item with the page's side padding and an optional top gap. */
internal fun LazyListScope.padded(top: Dp = 0.dp, key: Any? = null, content: @Composable () -> Unit) {
    item(key = key) {
        Box(Modifier.fillMaxWidth().padding(start = PagePad, end = PagePad, top = top)) { content() }
    }
}

/**
 * A grid of cards as rows of [cols] equal cells (the cards fill the full width; several columns on wide screens).
 * With [equal] each row's cards share one height (only for cards without wrapping flows).
 */
internal fun <T> LazyListScope.cardGrid(
    list: List<T>,
    cols: Int,
    top: Dp = 0.dp,
    gap: Dp = 12.dp,
    equal: Boolean = true,
    cell: @Composable (T, Modifier) -> Unit,
) {
    val rows = list.chunked(cols.coerceAtLeast(1))
    itemsIndexed(rows) { ri, row ->
        val rowMod = Modifier
            .fillMaxWidth()
            .padding(start = PagePad, end = PagePad, top = if (ri == 0) top else gap)
            .let { if (equal) it.height(IntrinsicSize.Max) else it }
        Row(rowMod, horizontalArrangement = Arrangement.spacedBy(gap)) {
            row.forEach { x ->
                val m = Modifier.weight(1f).let { if (equal) it.fillMaxHeight() else it }
                Box(m) { cell(x, if (equal) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) }
            }
            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
