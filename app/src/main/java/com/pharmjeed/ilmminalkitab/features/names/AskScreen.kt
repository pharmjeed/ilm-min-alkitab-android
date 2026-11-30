package com.pharmjeed.ilmminalkitab.features.names

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.net.Site
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.PackJson
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.util.Arabic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val SUGGESTED = listOf("أخاف من الفقر", "متضايق وما أدري وش أسوي", "كل مرة أتوب وأرجع للذنب", "أمي مريضة وخايف عليها")

/** One match of «اسأل عن موقفك»: a situation of the owner's, as the platform describes it. */
@Serializable
internal class InstantMatch(
    val general: String = "",
    val label: String = "",
    val situation: String? = null,
    val href: String = "",
    val count: Int = 0,
    @SerialName("general_slug") val generalSlug: String? = null,
    @SerialName("sub_slug") val subSlug: String? = null,
) {
    /** The app's own situation for the answer (slugs, else the href /feel/<door>/<sub>). */
    fun situationId(): Int? {
        val repo = Content.namesRepo
        if (generalSlug != null && subSlug != null) repo.situation(generalSlug, subSlug)?.let { return it.id }
        val parts = href.split('/').filter { it.isNotEmpty() }.map { Uri.decode(it) }
        if (parts.size >= 3 && parts[0] == "feel") return repo.situation(parts[1], parts[2])?.id
        return null
    }
}

@Serializable
private class InstantResponse(val matches: List<InstantMatch>? = null, val error: String? = null)

/** POST {site}/api/ask/instant { question } → { matches } or { error } (429 = the visitor's limit). */
private suspend fun instantAsk(question: String): Pair<List<InstantMatch>, String?> = withContext(Dispatchers.IO) {
    try {
        val body = buildJsonObject { put("question", question) }.toString()
        Http.send("POST", Site.url("/api/ask/instant"), body) { code, text ->
            val parsed = runCatching { PackJson.decodeFromString(InstantResponse.serializer(), text()) }.getOrNull()
            if (code >= 400) Pair(emptyList<InstantMatch>(), parsed?.error)
            else Pair(parsed?.matches ?: emptyList<InstantMatch>(), null as String?)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Offline or unreachable: like the website, no technical error — the content is one tap away.
        Pair(emptyList<InstantMatch>(), null as String?)
    }
}

/** One question and where it leads. */
private class Exchange(val q: String) {
    var loading by mutableStateOf(true)
    var matches by mutableStateOf<List<InstantMatch>>(emptyList())

    /** Shown as-is (e.g. the hourly limit). Absent on a plain failure. */
    var error by mutableStateOf<String?>(null)
}

/** /ask — the visitor describes their state and is shown the owner's situation for it. Needs the internet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AskScreen(nav: NavController, initialQuestion: String) {
    var q by remember(initialQuestion) { mutableStateOf(initialQuestion.take(600)) }
    val items = remember { mutableStateListOf<Exchange>() }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()

    LaunchedEffect(items.size) {
        // item 0 is the header; the exchanges follow
        if (items.isNotEmpty()) listState.animateScrollToItem(items.size)
    }

    fun ask(question: String) {
        val text = question.trim()
        if (text.length < 3 || busy) return
        busy = true
        focus.clearFocus()
        val ex = Exchange(text)
        items.add(ex)
        scope.launch {
            val (matches, error) = instantAsk(text)
            ex.matches = matches
            ex.error = error
            ex.loading = false
            busy = false
            q = ""
        }
    }

    IlmPage(title = "اسأل عن موقفك", onBack = { nav.popBackStack() }, padding = PaddingValues(0.dp), scroll = false) {
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            state = listState,
            contentPadding = PaddingValues(start = PagePad, end = PagePad, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(key = "head") {
                Column(Modifier.fillMaxWidth()) {
                    Serif("اسأل عن موقفك", 30)
                    Sans(
                        "اكتب ما تمرّ به بلغتك، ونوصلك إلى أقرب حال، وفيها الأسماء التي يُدعى بها بآياتها وأحاديثها.",
                        16, color = ilm.muted, lh = 1.75f, modifier = Modifier.padding(top = 4.dp),
                    )
                    if (items.isEmpty()) {
                        Sans("أمثلة:", 14, color = ilm.muted, modifier = Modifier.padding(top = 24.dp))
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SUGGESTED.forEach { s ->
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .border(1.dp, ilm.line, CircleShape)
                                        .clickable { ask(s) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) { Sans(s, 14, lh = 1.4f) }
                            }
                        }
                    }
                }
            }
            itemsIndexed(items) { _, ex -> ExchangeView(nav, ex) }
        }
        InputBar(q, { q = if (it.length > 600) it.take(600) else it }, busy, items.isEmpty()) { ask(q) }
    }
}

@Composable
private fun InputBar(q: String, onValue: (String) -> Unit, busy: Boolean, first: Boolean, onAsk: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val ready = !busy && q.trim().length >= 3
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .imePadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(ilm.surface)
            .border(1.dp, if (focused) ilm.gold.copy(alpha = 0.6f) else ilm.line, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicTextField(
            value = q,
            onValueChange = onValue,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).onFocusChanged { focused = it.isFocused },
            minLines = 2,
            maxLines = 5,
            textStyle = AppFont.sans(16, color = ilm.cream),
            cursorBrush = SolidColor(ilm.gold),
            decorationBox = { inner ->
                Box {
                    if (q.isEmpty()) {
                        Sans(if (first) "اكتب ما تمرّ به بلغتك: مثلًا «أخاف من الفقر»" else "صِف حالًا أخرى…", 16, color = ilm.muted)
                    }
                    inner()
                }
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryPill(if (busy) "جارٍ البحث…" else "اسأل", compact = true, enabled = ready, onClick = onAsk)
        }
    }
}

/** One question and where it leads (AskPanel exchange + components/ask/InstantCard.tsx). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExchangeView(nav: NavController, item: Exchange) {
    val askShape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    val answerShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // the question: a bubble at the end of the line
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .padding(start = 32.dp)
                    .clip(askShape)
                    .background(ilm.surface2)
                    .border(1.dp, ilm.line, askShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) { Sans(item.q, 16) }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(answerShape)
                .background(ilm.surface)
                .border(1.dp, ilm.gold.copy(alpha = 0.35f), answerShape)
                .padding(16.dp),
        ) {
            if (item.loading) {
                Sans("جارٍ البحث عن أقرب حال…", 16, color = ilm.muted)
            } else if (item.matches.isNotEmpty()) {
                InstantCard(nav, item.matches)
            } else {
                Sans(item.error ?: "لم أجد بين الأحوال المكتوبة ما يطابق كلامك.", 16)
                if (item.error == null) Sans("صِف حالك بكلمات أخرى، أو:", 14, color = ilm.muted, modifier = Modifier.padding(top = 4.dp))
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryPill("تصفّح كل الأحوال", compact = true) { nav.navigate(NR.Feel) }
                    SecondaryPill("ابحث عنه في المنصة", compact = true) { nav.navigate(NR.allNames(item.q.take(120))) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstantCard(nav: NavController, matches: List<InstantMatch>) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Sans(if (matches.size > 1) "لعلّ حالك إحدى هاتين — اختر الأقرب:" else "أقرب حالٍ لما وصفت:", 16)
        matches.forEach { m ->
            val sit = m.situation.orEmpty()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(ilm.bg.copy(alpha = 0.4f))
                    .border(1.dp, ilm.gold.copy(alpha = 0.4f), shape)
                    .clickable { nav.navigate(m.situationId()?.let { NR.situation(it) } ?: NR.Feel) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Sans(m.general, 13, color = ilm.gold)
                    Sans(sit.ifEmpty { m.label }, 18, lh = 1.7f)
                    if (sit.isNotEmpty()) Sans(m.label, 14, color = ilm.muted)
                }
                Sans("${Arabic.count(m.count, Arabic.names)} ←", 14, color = ilm.gold)
            }
        }
        FlowRow(verticalArrangement = Arrangement.Center) {
            Sans("ليست حالك؟ صِفها بكلمات أخرى، أو ", 14, color = ilm.muted)
            Sans("تصفّح كل الأحوال", 14, color = ilm.gold, modifier = Modifier.clickable { nav.navigate(NR.Feel) })
            Sans(".", 14, color = ilm.muted)
        }
    }
}
