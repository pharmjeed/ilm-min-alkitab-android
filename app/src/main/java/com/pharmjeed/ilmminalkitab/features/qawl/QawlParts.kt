package com.pharmjeed.ilmminalkitab.features.qawl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.account.HiddenMark
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.packs.QawlError
import com.pharmjeed.ilmminalkitab.packs.QawlException
import com.pharmjeed.ilmminalkitab.packs.QawlItem
import com.pharmjeed.ilmminalkitab.packs.QawlSeg
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.GoldButton
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.CancellationException

// Screens' building blocks of «ماذا أقول؟» — ports of the iOS QawlViews parts (itself components/qawl/QawlParts.tsx).

private class Loaded<T>(val value: T)

/**
 * Loads a value (downloading what is missing), then shows the content; a calm wait meanwhile and,
 * on failure, the reason in Arabic with «حاول مرة أخرى». The wait and the error sit inside a page with the back arrow.
 */
@Composable
fun <T> QawlLoader(
    key: String,
    title: String,
    onBack: () -> Unit,
    load: suspend () -> T,
    content: @Composable (T) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var loaded by remember(key) { mutableStateOf<Loaded<T>?>(null) }
    var error by remember(key) { mutableStateOf<QawlError?>(null) }
    LaunchedEffect(key, attempt) {
        if (loaded != null) return@LaunchedEffect
        try {
            loaded = Loaded(load())
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: QawlException) {
            error = e.kind
        } catch (e: Exception) {
            error = QawlError.Network
        }
    }
    val done = loaded
    val err = error
    if (done != null) {
        content(done.value)
    } else {
        IlmPage(title = title, onBack = onBack, scroll = false) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                if (err != null) {
                    Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(err.message, style = AppFont.sans(16, color = ilm.cream.copy(alpha = 0.9f), lineHeight = 1.7f), textAlign = TextAlign.Center)
                        if (err.canRetry) {
                            GoldButton("حاول مرة أخرى") {
                                error = null
                                attempt += 1
                            }
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = ilm.gold, modifier = Modifier.size(32.dp))
                        Text("جارٍ تحميل الأقوال…", style = AppFont.sans(15, color = ilm.muted))
                    }
                }
            }
        }
    }
}

/** A rounded surface box: `rounded-2xl border bg-surface` (header) or `rounded-xl` (list row). */
@Composable
fun Modifier.qPanel(
    radius: Dp = 16.dp,
    border: Color = ilm.line,
    padH: Dp = 16.dp,
    padV: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(ilm.surface)
        .border(BorderStroke(1.dp, border), shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(horizontal = padH, vertical = padV)
}

/** Bold section title (`font-display text-step-1/2`). */
@Composable
fun QawlHeading(text: String, size: Int = 22, color: Color = ilm.cream, modifier: Modifier = Modifier) {
    Text(text, style = AppFont.serif(size, color = color), modifier = modifier.fillMaxWidth())
}

/** The bottom «→ بقية …» link. */
@Composable
fun QawlBackLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = AppFont.sans(14, color = ilm.cream),
        modifier = Modifier.qPanel(radius = 12.dp, padH = 16.dp, padV = 12.dp, onClick = onClick),
    )
}

/** One step of the path shown above a page. */
class QawlCrumb(val label: String, val onClick: () -> Unit)

/** The path when it is deeper than one step: gold links, then the current page. */
@Composable
fun QawlCrumbs(trail: List<QawlCrumb>, current: String) {
    if (trail.size <= 1) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        trail.forEach { c ->
            Text(
                c.label,
                style = AppFont.sans(14, color = ilm.gold.copy(alpha = 0.9f)).copy(textDecoration = TextDecoration.Underline),
                modifier = Modifier.clickable(onClick = c.onClick),
                maxLines = 1,
            )
            Text("›", style = AppFont.sans(14, color = ilm.muted))
        }
        Text(current, style = AppFont.sans(14, color = ilm.cream.copy(alpha = 0.8f)), maxLines = 1)
    }
}

/** A grid of `cols` equal columns; every cell of a row has the height of the tallest. */
@Composable
fun <T> QawlGrid(items: List<T>, cols: Int, gap: Dp = 12.dp, cell: @Composable (T, Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(cols.coerceAtLeast(1)).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { item -> cell(item, Modifier.weight(1f).fillMaxHeight()) }
                repeat(cols.coerceAtLeast(1) - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * «النص كاملاً» verbatim; the saying itself (red in the workbook) in gold. Quran text between ﴿ ﴾,
 * hadith between « » (as elsewhere in the app). Scripture: Amiri only.
 */
@Composable
fun QawlSayingText(item: QawlItem, size: Int = 20, modifier: Modifier = Modifier) {
    val c = ilm
    val segs = item.text?.let { QawlWords.wordAlignedSegs(it) } ?: listOf<QawlSeg>(QawlSeg.Saying(item.say))
    val text = buildAnnotatedString {
        append(if (item.isQuran) "﴿" else "«")
        segs.forEach { s ->
            if (s is QawlSeg.Saying) withStyle(SpanStyle(color = c.gold)) { append(s.text) } else append(s.text)
        }
        append(if (item.isQuran) "﴾" else "»")
    }
    Text(text, style = AppFont.amiri(size, color = c.cream, lineHeight = 1.9f), modifier = modifier.fillMaxWidth())
}

@Composable
fun QawlLegend() {
    val c = ilm
    val text = buildAnnotatedString {
        append("في النص الكامل: ")
        withStyle(SpanStyle(color = c.gold)) { append("القول بالذهبي") }
    }
    Text(text, style = AppFont.sans(12, color = c.muted), modifier = Modifier.fillMaxWidth())
}

/** Labelled small facts of a saying: why, when, its fruit (or its consequence when forbidden). */
@Composable
fun QawlFacts(item: QawlItem, size: Int = 14) {
    val c = ilm
    val whenText = item.`when`?.takeIf { it.isNotEmpty() }
    val fruit = item.fruit?.takeIf { it.isNotEmpty() }
    val why = item.why?.takeIf { it.isNotEmpty() }
    if (whenText == null && fruit == null && why == null) return
    val forbidden = QawlWords.isForbidden(item)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (why != null) FactRow("لماذا يُقال:", why, c.cream.copy(alpha = 0.9f), size)
        if (whenText != null) FactRow("متى يُقال:", whenText, c.cream.copy(alpha = 0.9f), size)
        if (fruit != null) FactRow(if (forbidden) "عاقبته:" else "ثمرته:", fruit, if (forbidden) c.neg else c.result, size)
    }
}

@Composable
private fun FactRow(k: String, v: String, color: Color, size: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(k, style = AppFont.sans(size, color = ilm.muted, lineHeight = 1.7f))
        Text(v, style = AppFont.sans(size, color = color, lineHeight = 1.7f), modifier = Modifier.weight(1f))
    }
}

/** One saying in a state's list: the words to say, when, its fruit, its source. */
@Composable
fun QawlCardView(item: QawlItem, n: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = ilm
    val similar = item.similar?.size ?: 0
    HiddenMark(HiddenStore.isHiddenSaying(item.fp), modifier) {
    Column(Modifier.fillMaxWidth().qPanel(padH = 16.dp, padV = 16.dp, onClick = onClick)) {
        Text("$n", style = AppFont.sans(12, color = c.muted))
        Spacer(Modifier.height(4.dp))
        Text(QawlWords.shown(item), style = AppFont.amiri(21, color = c.gold, lineHeight = 1.9f), modifier = Modifier.fillMaxWidth())
        QawlFacts(item)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(QawlWords.sourceLine(item), style = AppFont.sans(12, color = c.muted), modifier = Modifier.weight(1f))
            if (similar > 0) Text("+$similar بمعناه", style = AppFont.sans(12, color = c.gold))
        }
    }
    }   // HiddenMark
}

/** Where the text comes from, and how it was read. */
@Composable
fun QawlSourceBlock(item: QawlItem) {
    val c = ilm
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        QawlWords.sourceRows(item).forEach { (k, v) ->
            Column(Modifier.fillMaxWidth()) {
                Text(k, style = AppFont.sans(14, color = c.muted, lineHeight = 1.6f))
                Text(v, style = AppFont.sans(14, color = c.cream.copy(alpha = 0.9f), lineHeight = 1.6f), modifier = Modifier.fillMaxWidth())
            }
        }
        val link = item.link
        if (!link.isNullOrEmpty()) {
            Column(Modifier.fillMaxWidth()) {
                Text("في الدرر السنية", style = AppFont.sans(14, color = c.muted, lineHeight = 1.6f))
                Text(
                    "افتح الحديث ↗",
                    style = AppFont.sans(14, FontWeight.Normal, color = c.gold, lineHeight = 1.6f).copy(textDecoration = TextDecoration.Underline),
                    modifier = Modifier.clickable { runCatching { uri.openUri(link) } },
                )
            }
        }
    }
}
