@file:OptIn(ExperimentalLayoutApi::class)

package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.net.Site
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.GoldButton
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One state the AI pointed at (platform `app/api/sunan/ask/route.ts`). */
@Serializable
class SunanAskMatch(
    val stateId: Int,
    val needId: Int = 0,
    val title: String = "",
    val need: String = "",
    val domain: String = "",
    val href: String = "",
    val items: Int = 0,
)

@Serializable
private class AskResponse(val matches: List<SunanAskMatch>? = null, val error: String? = null)

/** POST {site}/api/sunan/ask { question } → { matches } or { error } (429 = the visitor's limit). */
object SunanAsk {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    class Result(val matches: List<SunanAskMatch>, val error: String?)

    suspend fun ask(question: String): Result = withContext(Dispatchers.IO) {
        try {
            val body = buildJsonObject { put("question", question) }.toString()
            Http.send("POST", Site.url("/api/sunan/ask"), body) { code, text ->
                val parsed = runCatching { json.decodeFromString(AskResponse.serializer(), text()) }.getOrNull()
                if (code >= 400) {
                    Result(emptyList(), parsed?.error)
                } else {
                    // the app's own pack must know the state (a newer server pack may have states this build lacks)
                    val repo = Content.sunanRepo
                    Result((parsed?.matches ?: emptyList()).filter { repo.state(it.stateId) != null }, null)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or unreachable: no technical error — the section is one tap away.
            Result(emptyList(), null)
        }
    }
}

private data class Exchange(
    val id: Int,
    val q: String,
    val loading: Boolean = true,
    val matches: List<SunanAskMatch> = emptyList(),
    /** Shown as-is (e.g. the hourly limit). Absent on a plain failure. */
    val error: String? = null,
)

private val suggested = listOf("أواجه مشكلة كبيرة", "عليّ ديون وما أقدر أسددها", "ليش دعائي ما يُستجاب؟", "أبي ربي يرزقني ولد")

/** «اسأل عن موقفك»: the visitor describes their state, the AI points at the closest of the owner's states. */
@Composable
fun SunanAskScreen() {
    val c = ilm
    val sn = rememberSunanNav()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    val initial = rememberSaveable { SunanHandoff.take().trim().take(600) }
    var q by rememberSaveable { mutableStateOf("") }
    var items by remember { mutableStateOf(listOf<Exchange>()) }
    var busy by remember { mutableStateOf(false) }
    var counter by remember { mutableStateOf(0) }

    fun ask(question: String) {
        val text = question.trim()
        if (text.length < 3 || busy) return
        busy = true
        focus.clearFocus()
        val id = ++counter
        items = items + Exchange(id, text)
        scope.launch {
            val r = SunanAsk.ask(text)
            items = items.map { if (it.id == id) it.copy(loading = false, matches = r.matches, error = r.error) else it }
            busy = false
            q = ""
        }
    }

    // the words typed in the section's search box come with «اسأل عن موقفك»
    LaunchedEffect(Unit) { if (items.isEmpty() && initial.length >= 3) ask(initial) }
    LaunchedEffect(items) { if (items.isNotEmpty()) scroll.animateScrollTo(scroll.maxValue) }

    IlmPage(title = "اسأل عن موقفك", onBack = { sn.back() }, scroll = false, padding = PaddingValues(0.dp)) {
        Column(Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(WindowInsets.ime)) {
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            ) {
                Kicker(SunanText.title)
                PageTitle("اسأل عن موقفك")
                Text(
                    "اكتب ما تمرّ به أو ما تحتاجه بلغتك، ونوصلك إلى أقرب حال، وفيها أسبابها من الكتاب والسنة.",
                    style = AppFont.sans(16, color = c.muted), modifier = Modifier.padding(top = 4.dp),
                )
                if (items.isEmpty()) {
                    Text("أمثلة:", style = AppFont.sans(14, color = c.muted), modifier = Modifier.padding(top = 24.dp))
                    Gap(8)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggested.forEach { s ->
                            Text(
                                s,
                                style = AppFont.sans(14, color = c.cream),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(1.dp, c.line, CircleShape)
                                    .clickable { ask(s) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    items.forEach { ex -> ExchangeView(ex) }
                }
            }
            InputBar(q, { q = it.take(600) }, busy, items.isEmpty()) { ask(q) }
        }
    }
}

@Composable
private fun InputBar(q: String, onQ: (String) -> Unit, busy: Boolean, first: Boolean, onSend: () -> Unit) {
    val c = ilm
    val ready = !busy && q.trim().length >= 3
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicTextField(
            value = q,
            onValueChange = onQ,
            enabled = !busy,
            minLines = 2,
            maxLines = 5,
            textStyle = AppFont.sans(16, color = c.cream),
            cursorBrush = SolidColor(c.gold),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            decorationBox = { inner ->
                Column(Modifier.fillMaxWidth()) {
                    if (q.isEmpty()) {
                        Text(
                            if (first) "اكتب ما تمرّ به بلغتك: مثلًا «عليّ ديون»" else "صِف حالًا أخرى…",
                            style = AppFont.sans(16, color = c.muted),
                        )
                    }
                    inner()
                }
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            GoldButton(if (busy) "جارٍ البحث…" else "اسأل", Modifier.alpha(if (ready) 1f else 0.5f)) { if (ready) onSend() }
        }
    }
}

/** One question and where it leads. */
@Composable
private fun ExchangeView(ex: Exchange) {
    val c = ilm
    val sn = rememberSunanNav()
    // the question: its sharp corner is at the start edge
    val askShape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    // the answer: its sharp corner is at the end edge
    val answerShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 32.dp), horizontalArrangement = Arrangement.End) {
            Text(
                ex.q,
                style = AppFont.sans(16, color = c.cream),
                modifier = Modifier
                    .clip(askShape)
                    .background(c.surface2)
                    .border(1.dp, c.line, askShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(answerShape)
                .background(c.surface)
                .border(1.dp, c.gold.copy(alpha = 0.35f), answerShape)
                .padding(16.dp),
        ) {
            if (ex.loading) {
                Text("جارٍ البحث عن أقرب حال…", style = AppFont.sans(16, color = c.muted))
            } else if (ex.matches.isNotEmpty()) {
                AskCard(ex.matches)
            } else {
                Text(ex.error ?: "لم أجد بين الأحوال ما يطابق كلامك.", style = AppFont.sans(16, color = c.cream))
                if (ex.error == null) {
                    Text("صِف حالك بكلمات أخرى، أو:", style = AppFont.sans(14, color = c.muted), modifier = Modifier.padding(top = 4.dp))
                }
                FlowRow(
                    Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SecondaryPill("ماذا تحتاج الآن؟") { sn.home() }
                    SecondaryPill("ابحث بالكلمات") { SunanHandoff.put(ex.q.take(120)); sn.go(SunanRoutes.Search) }
                }
            }
        }
    }
}

@Composable
private fun AskCard(matches: List<SunanAskMatch>) {
    val c = ilm
    val sn = rememberSunanNav()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (matches.size > 1) "لعلّ حالك إحدى هاتين — اختر الأقرب:" else "أقرب حالٍ لما وصفت:",
            style = AppFont.sans(16, color = c.cream),
        )
        matches.forEach { m ->
            SunanBox(
                border = c.gold.copy(alpha = 0.4f), fill = c.bg.copy(alpha = 0.4f), h = 16.dp, v = 16.dp, radius = 16.dp,
                onClick = { sn.go(SunanRoutes.state(m.stateId)) },
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(m.need, style = AppFont.sans(13, color = c.gold))
                        Text(m.title, style = AppFont.sans(18, color = c.cream))
                        if (m.domain.isNotEmpty()) Text(m.domain, style = AppFont.sans(14, color = c.muted))
                    }
                    Text("${SunanText.count(m.items, SunanText.sunan)} ←", style = AppFont.sans(14, color = c.gold), softWrap = false)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ليست حالك؟ صِفها بكلمات أخرى، أو", style = AppFont.sans(14, color = c.muted))
            Text("تصفّح الحاجات", style = AppFont.sans(14, color = c.gold), modifier = Modifier.clickable { sn.home() })
        }
    }
}
