package com.pharmjeed.ilmminalkitab.features.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.TextUtils
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.pharmjeed.ilmminalkitab.MainActivity
import com.pharmjeed.ilmminalkitab.features.reminder.NotificationText
import com.pharmjeed.ilmminalkitab.features.reminder.ReminderContent
import com.pharmjeed.ilmminalkitab.features.reminder.TodayRules
import com.pharmjeed.ilmminalkitab.packs.Content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** What the home-screen widget shows now: the day's name or the day's sunnah (iOS `TodayEntry`, «تلقائي»). */
data class WidgetFace(
    val header: String,
    /** The time of the programme for a sunnah («عند النوم»). */
    val line: String?,
    val title: String,
    val body: String?,
    /** The result of a sunnah, shown in green after «←». */
    val fruit: String?,
    val footer: String?,
    /** `ilm://name/<id>` or `ilm://sunnah/<state>/<fp>`; null when there is no content yet. */
    val link: String?,
)

object TodayFace {
    /** The name one day, the sunnah the next ([TodayRules.sunnahDay]); whichever exists when only one does. */
    fun load(nowMs: Long): WidgetFace {
        val card = runCatching { Content.namesRepo.nameOfDay(nowMs) }.getOrNull()
        val sunnah = runCatching { ReminderContent.sunnahOfDay(nowMs) }.getOrNull()
        if (TodayRules.widgetShowsSunnah(nowMs, card != null, sunnah != null) && sunnah != null) {
            val meta = listOfNotNull(sunnah.grade, sunnah.source).filter { it.isNotBlank() }.joinToString(" · ")
            return WidgetFace("سنّة اليوم", sunnah.time.ifBlank { null }, sunnah.todo, null, sunnah.fruit, meta.ifBlank { null }, sunnah.link)
        }
        if (card != null) {
            return WidgetFace(
                "اسم اليوم", null, card.name, NotificationText.body(card.excerpt, 120).ifBlank { NotificationText.FALLBACK },
                null, "اقرأ معناه، ومتى تدعو به ←", "ilm://name/${card.id}",
            )
        }
        return WidgetFace("اسم اليوم", null, "افتح «علم من الكتاب» مرة ليظهر هنا اسم اليوم.", null, null, null, null)
    }
}

private val Night = Color(0xFF0D1F1F)
private val Gold = Color(0xFFD4A449)
private val Cream = Color(0xFFF7ECD6)
private val Green = Color(0xFF8BE0A8)

/** «اسم اليوم / سنّة اليوم»: a tap opens the app on the shown name or sunnah. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val face = withContext(Dispatchers.IO) { TodayFace.load(System.currentTimeMillis()) }
        provideContent { WidgetBody(context, face) }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

@Composable
private fun WidgetBody(context: Context, f: WidgetFace) {
    // Arabic reads right to left: start-aligned on an Arabic phone, end-aligned on a left-to-right one
    val rtl = TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == View.LAYOUT_DIRECTION_RTL
    val align = if (rtl) TextAlign.Start else TextAlign.End
    val side = if (rtl) Alignment.Start else Alignment.End
    val open = Intent(Intent.ACTION_VIEW, Uri.parse(f.link ?: "ilm://home"), context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    fun style(color: Color, size: Int, bold: Boolean = false) =
        TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align)
    Column(
        modifier = GlanceModifier.fillMaxSize().background(Night).cornerRadius(20.dp).padding(14.dp).clickable(actionStartActivity(open)),
        verticalAlignment = Alignment.Top,
        horizontalAlignment = side,
    ) {
        Text(f.header, modifier = GlanceModifier.fillMaxWidth(), style = style(Gold, 12, bold = true), maxLines = 1)
        f.line?.let { Text(it, modifier = GlanceModifier.fillMaxWidth(), style = style(Cream.copy(alpha = 0.75f), 12), maxLines = 1) }
        Spacer(GlanceModifier.height(6.dp))
        Text(f.title, modifier = GlanceModifier.fillMaxWidth(), style = style(Cream, if (f.body != null) 24 else 15, bold = true), maxLines = 3)
        f.body?.let {
            Spacer(GlanceModifier.height(4.dp))
            Text(it, modifier = GlanceModifier.fillMaxWidth(), style = style(Cream.copy(alpha = 0.9f), 13), maxLines = 4)
        }
        f.fruit?.let {
            Spacer(GlanceModifier.height(4.dp))
            Text("← $it", modifier = GlanceModifier.fillMaxWidth(), style = style(Green, 13), maxLines = 3)
        }
        f.footer?.let {
            Spacer(GlanceModifier.height(6.dp))
            Text(it, modifier = GlanceModifier.fillMaxWidth(), style = style(Gold, 11), maxLines = 1)
        }
    }
}
