package com.pharmjeed.ilmminalkitab.features.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pharmjeed.ilmminalkitab.IlmApplication
import com.pharmjeed.ilmminalkitab.MainActivity
import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.R
import com.pharmjeed.ilmminalkitab.features.widget.TodayWidget
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.PackSection
import com.pharmjeed.ilmminalkitab.packs.PackStore
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** The two reminders. The ids mirror the iOS ones («morning-YYYY-MM-DD», «evening-YYYY-MM-DD»). */
enum class ReminderKind(
    val raw: String,
    val channelId: String,
    val enabledKey: String,
    val hourKey: String,
    val minuteKey: String,
    val defaultHour: Int,
    val requestCode: Int,
) {
    Morning("morning", "reminder_morning", "reminder.enabled", "reminder.hour", "reminder.minute", 7, 5001),
    Evening("evening", "reminder_evening", "evening.enabled", "evening.hour", "evening.minute", 21, 5002);

    val enabled: Boolean get() = Prefs.bool(enabledKey, true)
    val hour: Int get() = Prefs.int(hourKey, defaultHour).coerceIn(0, 23)
    val minute: Int get() = Prefs.int(minuteKey, 0).coerceIn(0, 59)

    companion object {
        fun of(raw: String?): ReminderKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** What a reminder says when it fires. */
data class ReminderMessage(val tag: String, val title: String, val body: String, val link: String)

/** Reads the content shown now (the active download, else the bundled snapshot) and builds the day's message. */
object ReminderContent {
    @Volatile private var dayCache: Pair<String?, DayFileLite?>? = null

    /** «برنامج اليوم والليلة» decoded with only what «اليوم» needs (cached per sunan version). */
    fun dayFile(): DayFileLite? {
        val version = PackStore.currentVersion(PackSection.Sunan)
        dayCache?.let { if (it.first == version && it.second != null) return it.second }
        val file = Content.sunanRepo.index?.extras?.day?.file ?: return null
        val v = try {
            PackStore.load(DayFileLite.serializer(), PackSection.Sunan, file)
        } catch (e: Exception) {
            null
        }
        dayCache = version to v
        return v
    }

    fun sunnahOfDay(epochMs: Long, zone: TimeZone = TimeZone.getDefault()): DaySunnah? = TodayRules.sunnahOfDay(dayFile(), epochMs, zone)

    private fun dateTag(epochMs: Long, zone: TimeZone): String {
        val c = Calendar.getInstance(zone).apply { timeInMillis = epochMs }
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Morning: «اسم اليوم: …» with the excerpt cut by [NotificationText.body], opening `ilm://name/<id>`. */
    fun morning(epochMs: Long, zone: TimeZone = TimeZone.getDefault()): ReminderMessage? {
        val card = Content.namesRepo.nameOfDay(epochMs) ?: return null
        val body = NotificationText.body(card.excerpt).ifBlank { NotificationText.FALLBACK }
        return ReminderMessage("morning-" + dateTag(epochMs, zone), "اسم اليوم: ${card.name}", body, "ilm://name/${card.id}")
    }

    /** Evening: «سنّة اليوم · <time>», the todo ← its fruit, opening `ilm://sunnah/<state>/<fp>`. */
    fun evening(epochMs: Long, zone: TimeZone = TimeZone.getDefault()): ReminderMessage? {
        val s = sunnahOfDay(epochMs, zone) ?: return null
        return ReminderMessage("evening-" + dateTag(epochMs, zone), s.title, s.body, s.link)
    }

    fun message(kind: ReminderKind, epochMs: Long): ReminderMessage? =
        if (kind == ReminderKind.Morning) morning(epochMs) else evening(epochMs)
}

/**
 * Entry point: [reschedule] at launch, when the app returns to the foreground, after a settings change and after a names
 * content update. One inexact alarm per reminder (the next occurrence); when it fires the notification is built from the
 * content of that moment and the following alarm is set. Boot / update / clock changes: [ReminderBootReceiver].
 */
object ReminderScheduler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun nextKey(k: ReminderKind) = "reminder.next.${k.raw}"
    private fun nextHmKey(k: ReminderKind) = "reminder.nextHm.${k.raw}"
    private fun lastKey(k: ReminderKind) = "reminder.last.${k.raw}"

    /** The device allows this app to post notifications (permission on 13+, and the system switch). */
    fun canNotify(ctx: Context = IlmApplication.context): Boolean = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** (Re)sets both alarms from the saved settings and refreshes the home-screen widget. [force] ignores the alarm set earlier. */
    fun reschedule(ctx: Context = IlmApplication.context, force: Boolean = false) {
        com.pharmjeed.ilmminalkitab.packs.PackSync.onNamesActivated = { reschedule() }
        ensureChannels(ctx)
        for (k in ReminderKind.entries) {
            if (k.enabled && canNotify(ctx)) set(ctx, k, force) else cancel(ctx, k)
        }
        scope.launch { runCatching { TodayWidget().updateAll(ctx) } }
    }

    private fun alarmIntent(ctx: Context, k: ReminderKind): Intent =
        Intent(ctx, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION).putExtra(ReminderReceiver.EXTRA_KIND, k.raw)

    private fun pending(ctx: Context, k: ReminderKind, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(ctx, k.requestCode, alarmIntent(ctx, k), flags or PendingIntent.FLAG_IMMUTABLE)

    private fun set(ctx: Context, k: ReminderKind, force: Boolean, afterFire: Boolean = false) {
        val now = System.currentTimeMillis()
        val zone = TimeZone.getDefault()
        val at = if (afterFire) {
            ReminderTime.nextFire(now, k.hour, k.minute, zone)
        } else {
            ReminderTime.pick(
                now, k.hour, k.minute, zone,
                pendingAt = if (force) 0L else Prefs.long(nextKey(k), 0L),
                pendingHm = Prefs.int(nextHmKey(k), -1),
            )
        }
        Prefs.putLong(nextKey(k), at)
        Prefs.putInt(nextHmKey(k), k.hour * 60 + k.minute)
        val pi = pending(ctx, k, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        // inexact on purpose: no exact-alarm permission; may be a few minutes late, even in Doze
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cancel(ctx: Context, k: ReminderKind) {
        pending(ctx, k, PendingIntent.FLAG_NO_CREATE)?.let { p ->
            ctx.getSystemService(AlarmManager::class.java)?.cancel(p)
            p.cancel()
        }
        Prefs.putLong(nextKey(k), 0L)
    }

    /** Called by the alarm: posts today's notification (once per day) and sets the next alarm. */
    internal fun fire(ctx: Context, k: ReminderKind) {
        val now = System.currentTimeMillis()
        try {
            if (k.enabled && canNotify(ctx)) {
                val m = ReminderContent.message(k, now)
                if (m != null && Prefs.string(lastKey(k)) != m.tag) {
                    Prefs.putString(lastKey(k), m.tag)
                    post(ctx, k, m)
                }
            }
        } finally {
            if (k.enabled && canNotify(ctx)) set(ctx, k, force = true, afterFire = true) else cancel(ctx, k)
            scope.launch { runCatching { TodayWidget().updateAll(ctx) } }
        }
    }

    private fun post(ctx: Context, k: ReminderKind, m: ReminderMessage) {
        ensureChannels(ctx)
        // a tap opens the app at the page: MainActivity with the ilm:// link (singleTask → onNewIntent when it is already open)
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(m.link), ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(ctx, k.requestCode, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, k.channelId)
            .setSmallIcon(R.drawable.ic_stat_ilm)
            .setColor(0xFFD4A449.toInt())
            .setContentTitle(m.title)
            .setContentText(m.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(m.body))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(m.tag, k.requestCode, n)
        } catch (e: SecurityException) {
            // permission revoked between the check and now
        }
    }

    /** Two channels with Arabic names (the user can mute either from the system settings). */
    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(ReminderKind.Morning.channelId, ctx.getString(R.string.channel_morning), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = ctx.getString(R.string.channel_morning_desc) },
        )
        nm.createNotificationChannel(
            NotificationChannel(ReminderKind.Evening.channelId, ctx.getString(R.string.channel_evening), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = ctx.getString(R.string.channel_evening_desc) },
        )
    }
}

/** The alarm's receiver: builds and posts the notification off the main thread (the content files are read there). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = ReminderKind.of(intent.getStringExtra(EXTRA_KIND)) ?: return
        val pending = goAsync()
        Thread {
            try {
                ReminderScheduler.fire(context.applicationContext, kind)
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION = "com.pharmjeed.ilmminalkitab.REMINDER"
        const val EXTRA_KIND = "kind"
    }
}

/** Boot, app update, clock or time-zone change: alarms do not survive them, so they are set again. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val clockChanged = intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED
        ReminderScheduler.reschedule(context.applicationContext, force = clockChanged)
    }
}
