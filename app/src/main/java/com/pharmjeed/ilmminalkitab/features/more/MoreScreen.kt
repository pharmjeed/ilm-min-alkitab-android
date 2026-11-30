package com.pharmjeed.ilmminalkitab.features.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.VisibilityOff
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.BuildConfig
import com.pharmjeed.ilmminalkitab.Settings
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.ui.Appearance
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmCard
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.TextScaleLevel
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

/** «المزيد»: appearance, text size, reminders, account, version line. */
@Composable
fun MoreScreen() {
    val c = ilm
    IlmPage(title = "المزيد") {
        val cols = gridColumns(480)
        val sections: List<@Composable ColumnScope.() -> Unit> = buildList {
            add { AppearanceSection() }
            add { TextSizeSection() }
            add { com.pharmjeed.ilmminalkitab.features.reminder.RemindersSection() }
            add { com.pharmjeed.ilmminalkitab.features.listen.ListenSection() }
            if (HiddenStore.isSuperAdmin) add { AdminSection() }
            add { AccountSection() }
        }
        sections.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { s -> IlmCard(Modifier.weight(1f)) { s() } }
                repeat(cols - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        Text(
            "علم من الكتاب · الإصدار ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = AppFont.sans(13, color = c.muted),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        )
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(text, style = AppFont.sans(14, FontWeight.Medium, color = ilm.gold))
}

@Composable
fun SectionFooter(text: String) {
    Text(text, style = AppFont.sans(13, color = ilm.muted, lineHeight = 1.6f))
}

/** A segmented choice (the iOS picker with the segmented style). */
@Composable
fun <T> Segmented(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    val c = ilm
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (label, value) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) c.gold else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = AppFont.sans(15, if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) IlmColors.Night else c.cream))
            }
        }
    }
}

@Composable
private fun AppearanceSection() {
    SectionHeader("المظهر")
    Segmented(Appearance.entries.map { it.label to it }, Settings.appearance) { Settings.updateAppearance(it) }
    SectionFooter("«تلقائي» يتبع إعداد الجهاز.")
}

@Composable
private fun TextSizeSection() {
    val c = ilm
    SectionHeader("حجم النص")
    Segmented(TextScaleLevel.entries.map { it.label to it }, Settings.textScale) { Settings.updateTextScale(it) }
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("﴿وَلِلَّهِ الْأَسْمَاءُ الْحُسْنَىٰ فَادْعُوهُ بِهَا﴾", style = AppFont.amiri(22, color = c.gold))
        Text("هكذا يظهر النص في صفحات التطبيق.", style = AppFont.sans(16, color = c.cream.copy(alpha = 0.9f)))
    }
    SectionFooter("ويتبع أيضًا حجم الخط الذي تختاره في إعدادات الجهاز.")
}


@Composable
private fun AdminSection() {
    val nav = com.pharmjeed.ilmminalkitab.nav.LocalNav.current
    SectionHeader("المدير العام")
    com.pharmjeed.ilmminalkitab.account.ActionPill(
        false, "لوحة المدير العام",
        androidx.compose.material.icons.Icons.Filled.VisibilityOff,
    ) { nav.navigate(AdminRoute) }
    SectionFooter("المخفيات وإظهارها، ورابط لوحة المدير في الموقع.")
}

@Composable
private fun AccountSection() {
    val c = ilm
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var signingIn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var confirmDelete by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val account = com.pharmjeed.ilmminalkitab.account.Account
    SectionHeader("الحساب")
    val s = account.session
    if (s != null) {
        Text("مسجّل بحساب «${account.providerName}»", style = AppFont.sans(17, color = c.cream))
        if (!s.email.isNullOrEmpty()) Text(s.email, style = AppFont.sans(14, color = c.muted))
        com.pharmjeed.ilmminalkitab.account.ActionPill(false, "تسجيل الخروج", androidx.compose.material.icons.Icons.Filled.Logout) {
            scope.launch { account.signOut() }
        }
        com.pharmjeed.ilmminalkitab.account.ActionPill(false, "حذف الحساب", androidx.compose.material.icons.Icons.Filled.Delete, enabled = !account.busy) {
            confirmDelete = true
        }
        account.errorText?.let { Text(it, style = AppFont.sans(14, color = c.neg)) }
    } else {
        com.pharmjeed.ilmminalkitab.account.ActionPill(false, "سجّل الدخول بحساب «قوقل»", androidx.compose.material.icons.Icons.Filled.AccountCircle) { signingIn = true }
    }
    SectionFooter(if (account.isSignedIn) "ما تحفظه في «محفوظاتي» محفوظٌ في حسابك، وتجده على أي جهازٍ تدخل منه." else "الحساب اختياري، ويُطلب عند الحفظ فقط.")
    if (signingIn) com.pharmjeed.ilmminalkitab.account.SaveSignInSheet(item = null, onDismiss = { signingIn = false })
    if (confirmDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف الحساب", style = AppFont.sans(18, FontWeight.Bold)) },
            text = { Text("يُحذف حسابك وكل ما حفظته فيه، ولا يمكن استرجاعه.", style = AppFont.sans(15)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDelete = false; scope.launch { account.deleteAccount() } }) {
                    Text("احذف حسابي نهائيًا", style = AppFont.sans(16, FontWeight.Bold, color = c.neg))
                }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text("إلغاء", style = AppFont.sans(16)) } },
            containerColor = c.surface,
        )
    }
}