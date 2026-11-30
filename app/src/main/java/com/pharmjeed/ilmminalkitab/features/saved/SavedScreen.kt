package com.pharmjeed.ilmminalkitab.features.saved

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.account.Account
import com.pharmjeed.ilmminalkitab.account.HiddenBadge
import com.pharmjeed.ilmminalkitab.account.HiddenMark
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.SavedCollection
import com.pharmjeed.ilmminalkitab.account.SavedKey
import com.pharmjeed.ilmminalkitab.account.SavedPhase
import com.pharmjeed.ilmminalkitab.account.SavedStore
import com.pharmjeed.ilmminalkitab.account.SaveSignInSheet
import com.pharmjeed.ilmminalkitab.features.sunan.Surahs
import com.pharmjeed.ilmminalkitab.nav.LocalNav
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.PackSync
import com.pharmjeed.ilmminalkitab.packs.SunanStore
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmCard
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.util.Arabic
import kotlinx.coroutines.launch

const val CollectionRoute = "saved/collection/{id}"
fun collectionRoute(id: String) = "saved/collection/$id"

private val itemsForms = Arabic.CountForms("عنصر واحد", "عنصران", "عناصر", "عنصرًا")

/**
 * «محفوظاتي». Saving needs the (optional) account — nothing is saved on the device alone.
 * Signed out: how saving works and a sign-in button. Signed in: the collections («مجموعاتي»), then everything saved by
 * kind: names, situations, sunan states, verses, sunan.
 */
@Composable
fun SavedScreen() {
    val c = ilm
    val nav = LocalNav.current
    var signingIn by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Account.isSignedIn) {
        if (Account.isSignedIn && SavedStore.phase == SavedPhase.Idle) SavedStore.reload()
    }
    IlmPage(title = "محفوظاتي") {
        if (!Account.isSignedIn) {
            SignedOut { signingIn = true }
        } else {
            val phase = SavedStore.phase
            if (SavedStore.isEmpty && SavedStore.collections.isEmpty() && phase != SavedPhase.Ready) {
                if (phase == SavedPhase.Failed) {
                    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("تعذّر تحميل محفوظاتك.", style = AppFont.sans(16, color = c.muted))
                        TextButton(onClick = { scope.launch { SavedStore.reload() } }) { Text("حاول مرة أخرى", style = AppFont.sans(16, FontWeight.Medium, color = c.gold)) }
                    }
                } else {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.gold) }
                }
            } else {
                CollectionsBlock(onNew = { naming = true }, onOpen = { nav.navigate(collectionRoute(it)) })
                if (SavedStore.isEmpty) {
                    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Favorite, null, tint = c.gold, modifier = Modifier.size(32.dp))
                        Text("لم تحفظ شيئًا بعد", style = AppFont.serif(22, color = c.cream))
                        Text("اضغط «احفظ» على أي اسم أو حالة أو آية أو سنّة، فتجدها هنا.", style = AppFont.sans(15, color = c.muted), textAlign = TextAlign.Center)
                    }
                }
                KindSection("الأسماء", SavedStore.names)
                KindSection("الحالات", SavedStore.situations)
                KindSection("أحوال السنن", SavedStore.states)
                KindSection("من القرآن", SavedStore.positions)
                KindSection("من السنن", SavedStore.sunan)
            }
        }
    }
    if (signingIn) SaveSignInSheet(item = null, onDismiss = { signingIn = false })
    if (naming) {
        TextPromptDialog("مجموعة جديدة", "مثل: أدعية الصباح، أسماء الرحمة، سنن الرزق.", "", "أنشئ", onDismiss = { naming = false }) { title ->
            scope.launch { SavedStore.createCollection(title) }
        }
    }
}

@Composable
private fun SignedOut(onSignIn: () -> Unit) {
    val c = ilm
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Filled.Bookmark, null, tint = c.gold, modifier = Modifier.padding(top = 16.dp).size(40.dp))
        Text("محفوظاتك في حسابك", style = AppFont.serif(26, color = c.cream))
        Text(
            "الحفظ يحتاج إلى تسجيل الدخول: ما تحفظه يُحفظ في حسابك، فتجده هنا على أي جهازٍ تدخل منه.",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.85f)), textAlign = TextAlign.Center,
        )
        IlmCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("1. اضغط «احفظ» على أي اسم أو حالة أو آية أو سنّة.", style = AppFont.sans(15, color = c.cream))
            Text("2. سجّل الدخول بحساب «قوقل».", style = AppFont.sans(15, color = c.cream))
            Text("3. رتّب ما حفظته في مجموعاتك، وتجده هنا.", style = AppFont.sans(15, color = c.cream))
        }
        Box(
            Modifier.fillMaxWidth().padding(top = 6.dp).height(50.dp).clip(RoundedCornerShape(14.dp)).background(c.gold).clickable(onClick = onSignIn),
            contentAlignment = Alignment.Center,
        ) { Text("سجّل الدخول", style = AppFont.sans(17, FontWeight.Bold, color = IlmColors.Night)) }
        Text("الحساب اختياري، والتطبيق كله متاحٌ دونه.", style = AppFont.sans(13, color = c.muted), textAlign = TextAlign.Center)
    }
}

@Composable
private fun CollectionsBlock(onNew: () -> Unit, onOpen: (String) -> Unit) {
    val c = ilm
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("مجموعاتي", style = AppFont.serif(24, color = c.cream), modifier = Modifier.weight(1f))
            Row(Modifier.clickable(onClick = onNew).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Add, null, tint = c.gold, modifier = Modifier.size(18.dp))
                Text("مجموعة جديدة", style = AppFont.sans(15, FontWeight.Medium, color = c.gold))
            }
        }
        if (SavedStore.collections.isEmpty()) {
            Text("أنشئ مجموعة لتجمع فيها ما تحفظه كما تحب، ثم اختر المجموعة عند الحفظ.", style = AppFont.sans(14, color = c.muted))
        } else {
            val cols = maxOf(2, gridColumns(260))
            SavedStore.collections.chunked(cols).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { col ->
                        Column(
                            Modifier.weight(1f).heightIn(min = 92.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(BorderStroke(1.dp, c.gold.copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
                                .clickable { onOpen(col.id) }.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Folder, null, tint = c.gold)
                            Text(col.title, style = AppFont.sans(16, FontWeight.Bold, color = c.cream), maxLines = 2)
                            Text(if (col.items.isEmpty()) "فارغة" else Arabic.count(col.items.size, itemsForms), style = AppFont.sans(13, color = c.muted))
                        }
                    }
                    repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun KindSection(title: String, all: List<SavedKey>) {
    val c = ilm
    val keys = all.filter { !HiddenStore.conceals(it) } // hidden from everyone by the owner
    if (keys.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AppFont.serif(22, color = c.cream), modifier = Modifier.weight(1f))
        Text(keys.size.toString(), style = AppFont.sans(14, color = c.muted))
    }
    val cols = gridColumns(420)
    keys.chunked(cols).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { k -> SavedItemRow(k, null, Modifier.weight(1f)) }
            repeat(cols - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}

/** One collection: its items, newest first; rename or delete it from the menu. */
@Composable
fun CollectionScreen(id: String) {
    val c = ilm
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val col: SavedCollection? = SavedStore.collections.firstOrNull { it.id == id }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    IlmPage(title = col?.title ?: "", onBack = { nav.popBackStack() }) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "المزيد", tint = c.gold) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("إعادة التسمية", style = AppFont.sans(16)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, null) },
                    onClick = { menu = false; renaming = true },
                )
                DropdownMenuItem(
                    text = { Text("حذف المجموعة", style = AppFont.sans(16, color = c.neg)) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = c.neg) },
                    onClick = { menu = false; deleting = true },
                )
            }
        }
        if (col != null) {
            val items = col.items.filter { !HiddenStore.conceals(it) }
            if (items.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Folder, null, tint = c.gold, modifier = Modifier.size(32.dp))
                    Text("المجموعة فارغة", style = AppFont.serif(22, color = c.cream))
                    Text("اضغط «احفظ» على أي اسم أو حالة أو آية أو سنّة، ثم اختر هذه المجموعة.", style = AppFont.sans(15, color = c.muted), textAlign = TextAlign.Center)
                }
            } else {
                val cols = gridColumns(420)
                items.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k -> SavedItemRow(k, col.id, Modifier.weight(1f)) }
                        repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    if (renaming) {
        TextPromptDialog("إعادة التسمية", null, col?.title ?: "", "حفظ", onDismiss = { renaming = false }) { t ->
            scope.launch { SavedStore.renameCollection(id, t) }
        }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("حذف المجموعة", style = AppFont.sans(18, FontWeight.Bold)) },
            text = { Text("تُحذف المجموعة وحدها، وما فيها يبقى في «محفوظاتي».", style = AppFont.sans(15)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch { if (SavedStore.deleteCollection(id)) nav.popBackStack() }
                }) { Text("احذف المجموعة", style = AppFont.sans(16, FontWeight.Bold, color = c.neg)) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("إلغاء", style = AppFont.sans(16)) } },
            containerColor = c.surface,
        )
    }
}

/** A small dialog with one text field (new collection, rename). */
@Composable
fun TextPromptDialog(title: String, message: String?, initial: String, confirm: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val c = ilm
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = AppFont.sans(18, FontWeight.Bold)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (message != null) Text(message, style = AppFont.sans(14, color = c.muted))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface2).padding(12.dp)) {
                    if (text.isEmpty()) Text("اسم المجموعة", style = AppFont.sans(16, color = c.muted))
                    BasicTextField(value = text, onValueChange = { text = it }, singleLine = true, textStyle = AppFont.sans(16, color = c.cream), cursorBrush = SolidColor(c.gold), modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); if (text.isNotBlank()) onDone(text) }) { Text(confirm, style = AppFont.sans(16, FontWeight.Bold, color = c.gold)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", style = AppFont.sans(16)) } },
        containerColor = c.surface,
    )
}

private class Described(val title: String, val sub: String, val serif: Boolean)

/**
 * One saved item: its title and where it comes from; tapping opens it. In a collection, the trailing button takes it
 * out of the collection; elsewhere it removes it from «محفوظاتي».
 */
@Composable
fun SavedItemRow(key: SavedKey, inCollection: String?, modifier: Modifier = Modifier) {
    val c = ilm
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    var loaded by remember(key) { mutableStateOf<Triple<String, String, Int>?>(null) }
    LaunchedEffect(key) {
        if (key is SavedKey.Sunnah && loaded == null) {
            runCatching { SunanStore.item(key.fp) }.getOrNull()?.let { loaded = Triple(it.item.easy, it.item.ref, it.item.stateId) }
        }
    }
    val contentVersion = PackSync.contentVersion; if (contentVersion < 0) return
    val names = Content.namesRepo
    val info = when (key) {
        is SavedKey.Name -> Described(names.card(key.id)?.name ?: "", "من الأسماء الحسنى", true)
        is SavedKey.Situation -> names.situation(key.id)?.let { s ->
            Described(s.situation.ifEmpty { s.label }, names.door(s.doorId)?.label ?: "", false)
        } ?: Described("", "", false)
        is SavedKey.State -> Content.sunanRepo.state(key.id)?.let { s ->
            Described(s.title, Content.sunanRepo.need(s.needId)?.title ?: "", false)
        } ?: Described("", "", false)
        is SavedKey.Position -> Described(names.card(key.name)?.name ?: "", "${Surahs.name(key.surah)} · الآية ${key.ayah}", true)
        is SavedKey.Sunnah -> Described(loaded?.first ?: "…", loaded?.second ?: "", false)
    }
    HiddenMark(HiddenStore.isHidden(key), modifier) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(BorderStroke(1.dp, c.line), RoundedCornerShape(12.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).clickable {
                    val route = when (key) {
                        is SavedKey.Name -> "names/name/${key.id}"
                        is SavedKey.Situation -> "names/situation/${key.id}"
                        is SavedKey.State -> "sunan/state/${key.id}"
                        is SavedKey.Position -> "names/name/${key.name}?tab=verses"
                        is SavedKey.Sunnah -> "sunan/item/${key.fp}/${loaded?.third ?: 0}"
                    }
                    nav.navigate(route)
                },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(info.title, style = if (info.serif) AppFont.serif(21, color = c.gold) else AppFont.sans(16, FontWeight.Medium, color = c.cream))
                if (info.sub.isNotEmpty()) Text(info.sub, style = AppFont.sans(13, color = c.muted))
            }
            IconButton(onClick = {
                scope.launch {
                    if (inCollection != null) SavedStore.collect(key, inCollection, false) else SavedStore.set(key, false)
                }
            }) {
                Icon(if (inCollection == null) Icons.Filled.Favorite else Icons.Filled.RemoveCircleOutline,
                    if (inCollection == null) "إزالة من محفوظاتي" else "إخراج من المجموعة", tint = c.gold)
            }
        }
    }
}
