package com.pharmjeed.ilmminalkitab.features.listen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.pharmjeed.ilmminalkitab.account.ActionPill
import com.pharmjeed.ilmminalkitab.features.more.SectionFooter
import com.pharmjeed.ilmminalkitab.features.more.SectionHeader
import com.pharmjeed.ilmminalkitab.nav.LocalNav
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmCard
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The listen page, reached from «المزيد» (and from the mini bar and the media notification). */
const val ListenRoute = "more/listen"

fun NavGraphBuilder.listenGraph(nav: NavController) {
    composable(ListenRoute) { ListenScreen(nav) }
}

// MARK: - «المزيد» row, the buttons on the pages, the mini bar

/** The «الاستماع» block of «المزيد» (placed inside a card): a button opening the player. */
@Composable
fun ListenSection() {
    val nav = LocalNav.current
    SectionHeader("الاستماع")
    ActionPill(false, "استمع إلى المنصة", Icons.Filled.Headphones) { nav.navigate(ListenRoute) { launchSingleTop = true } }
    SectionFooter("يقرأ كل موضع وكل سنّة كاملًا، الآيات بصوت الشيخ مشاري العفاسي، ويبقى يعمل والجوال مقفل.")
}

/** «استمع» on a name's or a sunnah's page: [start] begins the player there (e.g. `ListenPlayer.startName(id)`). */
@Composable
fun ListenPill(modifier: Modifier = Modifier, start: () -> Unit) {
    val starter = rememberListenStarter()
    ActionPill(false, "استمع", Icons.Filled.Headphones, modifier) { starter(start) }
}

/**
 * Asks once for the notification permission (Android 13 and later) before a listening session begins, so the media
 * notification can show; the listening starts whatever the answer is.
 */
@Composable
fun rememberListenStarter(): (() -> Unit) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.invoke()
        pending = null
    }
    return { block ->
        val needs = Build.VERSION.SDK_INT >= 33 && !ListenPlayer.notificationAsked &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needs) {
            ListenPlayer.notificationAsked = true
            pending = block
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            block()
        }
    }
}

private val BarCream = Color(0xFFF7ECD6)
private val BarGold = Color(0xFFD4A449)

/** While something plays: a bar above the tabs with what plays, pause / play, the next track, and close. */
@Composable
fun ListenMiniBar(modifier: Modifier = Modifier) {
    val tr = ListenPlayer.track
    if (!ListenPlayer.active || tr == null) return
    val nav = LocalNav.current
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    if (route == ListenRoute) return
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(shape)
            .background(IlmColors.Night)
            .border(BorderStroke(1.dp, BarGold.copy(alpha = 0.35f)), shape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Column(
            Modifier.weight(1f).clickable { nav.navigate(ListenRoute) { launchSingleTop = true } }.padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(tr.title, style = AppFont.sans(15, FontWeight.Bold, color = BarCream), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tr.subtitle, style = AppFont.sans(12, color = BarGold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BarButton(if (ListenPlayer.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (ListenPlayer.playing) "إيقاف مؤقت" else "تشغيل") { ListenPlayer.toggle() }
        BarButton(Icons.Filled.SkipNext, "التالي") { ListenPlayer.next() }
        BarButton(Icons.Filled.Close, "أوقف الاستماع") { ListenPlayer.stop() }
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = BarGold, modifier = Modifier.size(24.dp))
    }
}

// MARK: - the page

/** «الاستماع»: what plays, its controls, where to start, and the recitations kept on the phone. */
@Composable
fun ListenScreen(nav: NavController) {
    val c = ilm
    val starter = rememberListenStarter()
    IlmPage(title = "الاستماع", onBack = { nav.popBackStack() }) {
        NowCard()
        if (ListenPlayer.active) Controls()
        Starts(starter)
        Downloads()
        Text(
            "الآيات بصوت الشيخ مشاري العفاسي، وبقية الكلام بصوت الجوال. ولصوتٍ أوضح: «الإعدادات»، ثم «اللغة والإدخال»، ثم «إخراج النص إلى كلام»، ونزّل صوتًا عربيًا.",
            style = AppFont.sans(13, color = c.muted, lineHeight = 1.7f),
        )
    }
}

@Composable
private fun NowCard() {
    val c = ilm
    val tr = ListenPlayer.track
    val cur = ListenPlayer.cursor
    IlmCard(Modifier.fillMaxWidth(), contentPadding = 16.dp) {
        if (tr != null && cur != null) {
            Text(cur.kind.label, style = AppFont.sans(13, FontWeight.Medium, color = c.gold))
            Text(tr.title, style = AppFont.serif(26, color = c.cream))
            Text(tr.subtitle, style = AppFont.sans(15, color = c.muted))
            Text("${cur.track + 1} من ${ListenPlayer.trackCount}", style = AppFont.sans(13, color = c.muted))
            if (ListenPlayer.waiting) Text("يُحمَّل صوت الآية…", style = AppFont.sans(13, color = c.gold))
        } else if (ListenPlayer.loading) {
            Text("جارٍ التحضير…", style = AppFont.sans(15, color = c.gold))
        } else {
            Text(
                "يقرأ لك المشغّل كل موضع من مواضع الأسماء كاملًا، وكل سنّة كاملة، ثم ينتقل إلى ما بعدها حتى يمر على المنصة كلها. ويبقى يعمل والجوال مقفل، وتتحكم فيه من الإشعار وشاشة القفل.",
                style = AppFont.sans(15, color = c.cream, lineHeight = 1.7f),
            )
        }
        ListenPlayer.notice?.let { Text(it, style = AppFont.sans(13, color = c.muted)) }
    }
}

@Composable
private fun Controls() {
    val c = ilm
    val names = ListenPlayer.cursor?.kind == ListenKind.Names
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // previous on the left and next on the right, as on every player
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(34.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Filled.SkipPrevious, "السابق", 52, false) { ListenPlayer.previous() }
                RoundButton(if (ListenPlayer.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (ListenPlayer.playing) "إيقاف مؤقت" else "تشغيل", 72, true) { ListenPlayer.toggle() }
                RoundButton(Icons.Filled.SkipNext, "التالي", 52, false) { ListenPlayer.next() }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinePill(if (names) "الاسم السابق" else "القسم السابق", Modifier.weight(1f)) { ListenPlayer.previousUnit() }
            OutlinePill(if (names) "الاسم التالي" else "القسم التالي", Modifier.weight(1f)) { ListenPlayer.nextUnit() }
        }
        Text(
            "أوقف الاستماع",
            style = AppFont.sans(14, color = c.muted),
            modifier = Modifier.clickable { ListenPlayer.stop() }.padding(8.dp),
        )
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, sizeDp: Int, big: Boolean, onClick: () -> Unit) {
    val c = ilm
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(if (big) c.gold else c.gold.copy(alpha = 0.12f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (big) c.bg else c.gold, modifier = Modifier.size(if (big) 38.dp else 28.dp))
    }
}

@Composable
private fun OutlinePill(text: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    val c = ilm
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(46.dp)
            .clip(shape)
            .background(if (filled) c.gold else Color.Transparent)
            .border(BorderStroke(1.dp, if (filled) c.gold else c.line), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppFont.sans(15, FontWeight.Bold, color = if (filled) IlmColors.Night else c.cream), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Starts(starter: (() -> Unit) -> Unit) {
    val c = ilm
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val saved = ListenPlayer.saved
        if (!ListenPlayer.active && saved != null) {
            OutlinePill("تابع من حيث توقفت: ${ListenPlan.unitTitle(saved.kind, saved.unit)}", Modifier.fillMaxWidth(), filled = true) {
                starter { ListenPlayer.start(saved) }
            }
        }
        OutlinePill("ابدأ الأسماء الحسنى من أولها", Modifier.fillMaxWidth()) {
            starter { ListenPlayer.start(ListenCursor(ListenKind.Names, 0, 0)) }
        }
        OutlinePill("ابدأ السنن من أولها", Modifier.fillMaxWidth()) {
            starter { ListenPlayer.start(ListenCursor(ListenKind.Sunan, 0, 0)) }
        }
        Text("وتستمع لاسم أو سنّة بعينها بزر «استمع» في صفحتها.", style = AppFont.sans(13, color = c.muted))
    }
}

@Composable
private fun Downloads() {
    val c = ilm
    var stored by remember { mutableStateOf(0 to 0) }
    LaunchedEffect(RecitationDownload.running) { stored = withContext(Dispatchers.IO) { Recitations.storedTotals() } }
    IlmCard(Modifier.fillMaxWidth(), contentPadding = 16.dp) {
        Text("التلاوات على جوالك", style = AppFont.sans(16, FontWeight.Bold, color = c.gold))
        Text(
            "محفوظ الآن: ${stored.first} آية (${stored.second} ميغابايت). ما تستمع إليه يُحفظ تلقائيًا ويعمل بعدها بلا إنترنت.",
            style = AppFont.sans(14, color = c.cream, lineHeight = 1.65f),
        )
        if (RecitationDownload.running) {
            LinearProgressIndicator(
                progress = { RecitationDownload.done.toFloat() / maxOf(RecitationDownload.total, 1) },
                color = c.gold,
                trackColor = c.gold.copy(alpha = 0.18f),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("يُنزَّل ${RecitationDownload.done} من ${RecitationDownload.total}", style = AppFont.sans(13, color = c.muted))
                Text("إيقاف", style = AppFont.sans(14, color = c.gold), modifier = Modifier.clickable { RecitationDownload.cancel() }.padding(8.dp))
            }
        } else {
            ActionPill(false, "نزّل كل التلاوات الآن", Icons.Filled.Download) { RecitationDownload.start() }
            Text(
                if (RecitationDownload.failed > 0) "لم تُنزَّل ${RecitationDownload.failed} آية لانقطاع الإنترنت؛ اضغط مرة أخرى لإكمالها."
                else "قرابة 4200 آية، نحو 195 ميغابايت. يُفضَّل على شبكة «واي فاي»، ويُكمل من حيث توقف.",
                style = AppFont.sans(13, color = c.muted, lineHeight = 1.6f),
            )
        }
    }
}
