package com.pharmjeed.ilmminalkitab.features.more

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.account.Account
import com.pharmjeed.ilmminalkitab.account.ActionPill
import com.pharmjeed.ilmminalkitab.account.HiddenEntry
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.net.Site
import com.pharmjeed.ilmminalkitab.nav.LocalNav
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmCard
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.OffsetDateTime
import java.util.Date
import java.util.Locale

const val AdminRoute = "more/admin"
const val HiddenListRoute = "hidden/{section}"
fun hiddenListRoute(s: HiddenSection) = "hidden/${s.raw}"

/** The page an item opens on; null when it cannot be found from its key alone. */
fun hiddenDestination(section: HiddenSection, key: String, hint: Int?): String? = when (section) {
    HiddenSection.Names -> {
        val parts = key.split(":").mapNotNull { it.toIntOrNull() }
        if (parts.size == 3) "names/position/${parts[0]}/${parts[1]}/${parts[2]}"
        else parts.firstOrNull()?.let { "names/name/$it?tab=verses" + if (hint != null) "&focus=$hint" else "" }
    }
    HiddenSection.Sunan -> "sunan/item/$key/${hint ?: 0}"
    HiddenSection.Qawl -> hint?.let { "qawl/say/$it/$key" }
}

/**
 * «لوحة المدير العام»: what is hidden, with «إظهار» per row; and a way to the website's admin panel.
 * With [only], one section's list (opened from the top of that section).
 */
@Composable
fun AdminHiddenScreen(only: HiddenSection?) {
    val c = ilm
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<HiddenEntry>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var showing by remember { mutableStateOf(setOf<String>()) }
    var showFailed by remember { mutableStateOf(false) }

    suspend fun load() {
        if (Account.isSignedIn) HiddenStore.refreshRole()
        if (!HiddenStore.isSuperAdmin) return
        val list = HiddenStore.adminList()
        if (list != null) {
            items = if (only != null) list.filter { it.section == only } else list
            failed = false
        } else if (items == null) failed = true
    }
    LaunchedEffect(Unit) { load() }

    IlmPage(title = only?.listTitle ?: "لوحة المدير العام", onBack = { nav.popBackStack() }) {
        if (!HiddenStore.isSuperAdmin) {
            IlmCard(Modifier.fillMaxWidth()) { Text("هذه الصفحة للمدير العام فقط.", style = AppFont.sans(15, color = c.muted)) }
            return@IlmPage
        }
        if (only == null) {
            IlmCard(Modifier.fillMaxWidth()) {
                Text(
                    "ما تخفيه يختفي عن الجميع في الموقع والتطبيق، ولا تتغيّر الملفات نفسها. وتُظهره من هنا متى شئت.",
                    style = AppFont.sans(15, color = c.cream, lineHeight = 1.6f),
                )
                ActionPill(false, "افتح لوحة المدير في المتصفح", Icons.Filled.OpenInBrowser) {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Site.url("/admin"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        }
        val list = items
        Text(list?.let { "المخفيات (${it.size})" } ?: "المخفيات", style = AppFont.sans(14, FontWeight.Medium, color = c.gold))
        when {
            list != null -> {
                if (list.isEmpty()) Text("لا شيء مخفي الآن.", style = AppFont.sans(15, color = c.muted))
                list.forEach { e ->
                    val path = hiddenDestination(e.section, e.key, HiddenStore.hint(e.section, e.key))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(BorderStroke(1.dp, c.line), RoundedCornerShape(12.dp)).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f).clickable(enabled = path != null) { path?.let { nav.navigate(it) } }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(e.label?.takeIf { it.isNotEmpty() } ?: e.key, style = AppFont.sans(16, color = c.cream), maxLines = 3)
                            val sub = listOfNotNull(
                                if (only == null) e.section.label else null,
                                dateText(e.createdAt),
                                if (path != null) "افتحه ←" else null,
                            ).joinToString(" · ")
                            Text(sub, style = AppFont.sans(13, color = c.gold))
                        }
                        ActionPill(true, if (e.id in showing) "…" else "إظهار", Icons.Filled.Visibility, enabled = e.id !in showing) {
                            scope.launch {
                                showing = showing + e.id
                                val ok = HiddenStore.set(e.section, e.key, false, e.label)
                                showing = showing - e.id
                                if (ok) items = items?.filter { it.id != e.id } else showFailed = true
                            }
                        }
                    }
                }
            }
            failed -> Text("تعذّر تحميل القائمة. أعد فتح الصفحة لتحاول مرة أخرى.", style = AppFont.sans(15, color = c.muted))
            else -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.gold) }
        }
    }
    if (showFailed) {
        AlertDialog(
            onDismissRequest = { showFailed = false },
            text = { Text("تعذّر الإظهار. تحقّق من الاتصال وحاول مرة أخرى.", style = AppFont.sans(15)) },
            confirmButton = { TextButton(onClick = { showFailed = false }) { Text("حسنًا", style = AppFont.sans(16)) } },
            containerColor = c.surface,
        )
    }
}



private fun dateText(iso: String?): String? {
    if (iso == null) return null
    return runCatching {
        val d = Date.from(OffsetDateTime.parse(iso).toInstant())
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("ar-u-nu-latn")).format(d)
    }.getOrNull()
}
