package com.pharmjeed.ilmminalkitab.account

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.BrandMark
import com.pharmjeed.ilmminalkitab.ui.GoldButton
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.launch

/** A small rounded action button (the iOS `ActionPill`): outlined, filled gold-tint when [on]. */
@Composable
fun ActionPill(on: Boolean, label: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = ilm
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (on) c.gold.copy(alpha = 0.16f) else Color.Transparent)
            .border(BorderStroke(1.dp, if (on) c.gold else c.line), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (on) c.gold else c.cream, modifier = Modifier.size(18.dp))
        Text(label, style = AppFont.sans(14, FontWeight.Medium, color = if (on) c.gold else c.cream))
    }
}

/** ♡ «احفظ»: saves and opens «أضِف إلى مجموعة» when signed in; asks to sign in first when not. */
@Composable
fun FavoritePill(key: SavedKey, item: String, modifier: Modifier = Modifier) {
    var sheet by remember { mutableStateOf(0) } // 0 none, 1 sign in, 2 collections
    val scope = rememberCoroutineScope()
    val on = Account.isSignedIn && SavedStore.contains(key)
    ActionPill(on, if (on) "في محفوظاتي" else "احفظ", if (on) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, modifier) {
        if (Account.isSignedIn) {
            if (!on) scope.launch { SavedStore.set(key, true) }
            sheet = 2
        } else {
            sheet = 1
        }
    }
    if (sheet == 1) {
        SaveSignInSheet(item = item, onDismiss = { sheet = 0 }) {
            SavedStore.set(key, true)
            sheet = 2
        }
    }
    if (sheet == 2) CollectionsSheet(key, item) { sheet = 0 }
}

/** «سجّل الدخول لتحفظ» — the account is optional and only asked for when saving (or from «محفوظاتي» / «المزيد»). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveSignInSheet(item: String?, onDismiss: () -> Unit, onSignedIn: (suspend () -> Unit)? = null) {
    val c = ilm
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // the browser sign-in returns through ilm://auth-callback: the account is signed in by then
    val signedIn = Account.isSignedIn
    LaunchedEffect(signedIn) {
        if (signedIn) {
            onSignedIn?.invoke()
            onDismiss()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = c.surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BrandMark(c.gold, Modifier.size(40.dp))
            Text(if (item == null) "سجّل الدخول" else "سجّل الدخول لتحفظ", style = AppFont.serif(26, color = c.cream))
            Text(
                if (item != null) "يُحفظ «$item» في حسابك، فتجده في «محفوظاتي» على أي جهازٍ تدخل منه."
                else "ما تحفظه يُحفظ في حسابك، فتجده في «محفوظاتي» على أي جهازٍ تدخل منه.",
                style = AppFont.sans(16, color = c.cream.copy(alpha = 0.85f)), textAlign = TextAlign.Center,
            )
            SignInButtons()
            TextButton(onClick = onDismiss) { Text("ليس الآن", style = AppFont.sans(16, color = c.gold)) }
            Text("الحساب اختياري، والتطبيق كله متاحٌ دونه.", style = AppFont.sans(13, color = c.muted), textAlign = TextAlign.Center)
        }
    }
}

/** Google (the platform's web sign-in; Sign in with Apple exists on iOS only). */
@Composable
fun SignInButtons() {
    val c = ilm
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)
                .border(BorderStroke(1.dp, Color(0xFF747775)), RoundedCornerShape(12.dp))
                .clickable(enabled = !Account.busy) {
                    val url = Account.googleUrl()
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text("الاستمرار باستخدام «قوقل»", style = AppFont.sans(16, FontWeight.Medium, color = Color(0xFF1F1F1F)))
        }
        if (Account.busy) CircularProgressIndicator(color = c.gold, modifier = Modifier.size(24.dp))
        Account.errorText?.let { Text(it, style = AppFont.sans(14, color = c.neg), textAlign = TextAlign.Center) }
    }
}

/** «أضِفه إلى مجموعة»: the item is in «محفوظاتي»; tick the collections it belongs to, or make a new one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsSheet(key: SavedKey, item: String, onDismiss: () -> Unit) {
    val c = ilm
    val scope = rememberCoroutineScope()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newTitle by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    val saved = SavedStore.contains(key)
    val inside = SavedStore.collectionIds(key)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (saved) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (saved) c.gold else c.muted)
                Column(Modifier.weight(1f)) {
                    Text(if (saved) "في «محفوظاتي»" else "ليس في «محفوظاتي»", style = AppFont.sans(16, FontWeight.Medium, color = c.cream))
                    Text(item, style = AppFont.sans(14, color = c.muted), maxLines = 2)
                }
                TextButton(onClick = onDismiss) { Text("تم", style = AppFont.sans(16, FontWeight.Bold, color = c.gold)) }
            }
            Text("أضِفه إلى مجموعة", style = AppFont.sans(14, FontWeight.Medium, color = c.gold))
            SavedStore.collections.forEach { col ->
                val on = col.id in inside
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { SavedStore.collect(key, col.id, !on) } }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null, tint = if (on) c.gold else c.muted)
                    Text(col.title, style = AppFont.sans(17, color = c.cream), modifier = Modifier.weight(1f))
                    Text(col.items.size.toString(), style = AppFont.sans(14, color = c.muted))
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (newTitle.isEmpty()) Text("مجموعة جديدة…", style = AppFont.sans(17, color = c.muted))
                    BasicTextField(
                        value = newTitle, onValueChange = { newTitle = it }, singleLine = true,
                        textStyle = AppFont.sans(17, color = c.cream), cursorBrush = SolidColor(c.gold),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (newTitle.isNotBlank()) {
                    TextButton(enabled = !creating, onClick = {
                        scope.launch {
                            creating = true
                            val col = SavedStore.createCollection(newTitle.trim())
                            if (col != null) { newTitle = ""; SavedStore.collect(key, col.id, true) }
                            creating = false
                        }
                    }) { Text("أنشئ", style = AppFont.sans(16, FontWeight.Medium, color = c.gold)) }
                }
            }
            SavedStore.lastError?.let { Text(it, style = AppFont.sans(14, color = c.neg)) }
            Text("المجموعات تجمع ما تحفظه كما تحب: أدعية الصباح، أسماء الرحمة، سنن الرزق…", style = AppFont.sans(13, color = c.muted))
            if (saved) {
                TextButton(onClick = { scope.launch { SavedStore.set(key, false); onDismiss() } }) {
                    Text("إزالة من «محفوظاتي»", style = AppFont.sans(16, color = c.neg))
                }
            }
        }
    }
}

// MARK: - the super admin's controls

/** «إخفاء» with a confirmation, or «إظهار» on an item already hidden — shown only to the super admin. */
@Composable
fun HidePill(section: HiddenSection, key: String, label: String, hint: Int? = null, modifier: Modifier = Modifier) {
    if (!HiddenStore.isSuperAdmin) return
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    val hidden = HiddenStore.isHidden(section, key)

    fun change(hide: Boolean) {
        scope.launch {
            busy = true
            val ok = HiddenStore.set(section, key, hide, label, hint)
            busy = false
            if (!ok) failed = if (hide) "تعذّر الإخفاء. تحقّق من الاتصال وحاول مرة أخرى." else "تعذّر الإظهار. تحقّق من الاتصال وحاول مرة أخرى."
        }
    }

    ActionPill(hidden, if (busy) "…" else if (hidden) "إظهار" else "إخفاء", if (hidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, modifier, enabled = !busy) {
        if (hidden) change(false) else confirm = true
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("إخفاء هذا عن الجميع؟", style = AppFont.sans(18, FontWeight.Bold)) },
            text = { Text("يختفي من الموقع والتطبيق عند الجميع، ويبقى عندك في مكانه وعليه علامة، وتُظهره متى شئت.", style = AppFont.sans(15)) },
            confirmButton = { TextButton(onClick = { confirm = false; change(true) }) { Text("إخفاء", style = AppFont.sans(16, FontWeight.Bold, color = ilm.neg)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("إلغاء", style = AppFont.sans(16)) } },
            containerColor = ilm.surface,
        )
    }
    failed?.let { msg ->
        AlertDialog(
            onDismissRequest = { failed = null },
            text = { Text(msg, style = AppFont.sans(15)) },
            confirmButton = { TextButton(onClick = { failed = null }) { Text("حسنًا", style = AppFont.sans(16)) } },
            containerColor = ilm.surface,
        )
    }
}

/** «مخفي عن الجميع» in the error colour, subtle. */
@Composable
fun HiddenBadge(modifier: Modifier = Modifier) {
    val c = ilm
    Row(
        modifier.clip(CircleShape).background(c.neg.copy(alpha = 0.1f)).border(BorderStroke(1.dp, c.neg.copy(alpha = 0.45f)), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.VisibilityOff, null, tint = c.neg, modifier = Modifier.size(14.dp))
        Text("مخفي عن الجميع", style = AppFont.sans(12, FontWeight.Medium, color = c.neg))
    }
}

/**
 * The super admin's mark on a hidden item that stays in its place: a small «مخفي عن الجميع» strip above it and the
 * item itself faded. Nothing changes for anyone else (they never get the item).
 */
@Composable
fun HiddenMark(hidden: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (hidden && HiddenStore.isSuperAdmin) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HiddenBadge()
            Box(Modifier.alpha(0.55f)) { content() }
        }
    } else {
        Box(modifier) { content() }
    }
}

/** On a hidden item's own page, for the super admin: the mark and a line that nobody else sees it. */
@Composable
fun HiddenBanner(hidden: Boolean, modifier: Modifier = Modifier) {
    if (hidden && HiddenStore.isSuperAdmin) {
        Row(modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HiddenBadge()
            Text("لا يراه غيرك، وتُظهره بزر «إظهار».", style = AppFont.sans(13, color = ilm.muted), modifier = Modifier.weight(1f))
        }
    }
}

/** The top of a section's first screen, for the super admin only: «المخفيات (N)» → that section's hidden items. */
@Composable
fun HiddenSectionEntry(section: HiddenSection, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (!HiddenStore.isSuperAdmin) return
    val c = ilm
    val n = HiddenStore.count(section)
    Row(
        modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(c.surface)
            .border(BorderStroke(1.dp, if (n > 0) c.neg.copy(alpha = 0.45f) else c.line), RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.VisibilityOff, null, tint = if (n > 0) c.neg else c.muted, modifier = Modifier.size(18.dp))
        Text(if (n > 0) "المخفيات ($n)" else "المخفيات: لا شيء مخفي", style = AppFont.sans(15, FontWeight.Medium, color = c.cream), modifier = Modifier.weight(1f))
        Text("للمدير العام", style = AppFont.sans(12, color = c.muted))
    }
}

/** Shown instead of an item that was hidden (opened from a link, a notification or «محفوظاتي»). */
@Composable
fun HiddenNotice() {
    val c = ilm
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Filled.VisibilityOff, null, tint = c.gold, modifier = Modifier.size(28.dp))
        Text("هذا العنصر مخفي", style = AppFont.serif(22, color = c.cream))
    }
}
