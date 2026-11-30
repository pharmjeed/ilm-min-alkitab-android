package com.pharmjeed.ilmminalkitab.features.reminder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.ilm
import java.util.Locale

/** What the device allows now, and how to ask for it. */
class NotifPermission(
    /** Notifications of this app are allowed (permission on 13+, and the system switch). */
    val allowed: Boolean,
    /** The permission was asked for before (a refusal is then final until the settings are opened). */
    val asked: Boolean,
    val request: () -> Unit,
)

/** The permission state, refreshed when the screen is resumed (the user may have come back from the system settings). */
@Composable
fun rememberNotifPermission(onResult: (Boolean) -> Unit = {}): NotifPermission {
    val ctx = LocalContext.current
    var allowed by remember { mutableStateOf(ReminderScheduler.canNotify(ctx)) }
    var asked by remember { mutableStateOf(Prefs.bool("notif.asked")) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = ReminderScheduler.canNotify(ctx) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        Prefs.putBool("notif.asked", true)
        asked = true
        allowed = ReminderScheduler.canNotify(ctx)
        ReminderScheduler.reschedule()
        onResult(allowed)
    }
    return NotifPermission(allowed, asked) {
        if (Build.VERSION.SDK_INT >= 33) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // before Android 13 there is no dialog: only the system switch
            allowed = ReminderScheduler.canNotify(ctx)
            onResult(allowed)
        }
    }
}

private fun openNotificationSettings(ctx: Context) {
    val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(i) }
}

/** «تذكير الصباح» and «تذكير المساء» of «المزيد», one under the other (place it inside a card's column). */
@Composable
fun RemindersSection() {
    val perm = rememberNotifPermission()
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        MorningReminderSection(perm)
        EveningReminderSection(perm)
    }
}

/** Only «تذكير الصباح» (for a layout that puts each section in its own card). */
@Composable
fun MorningReminderSection(perm: NotifPermission = rememberNotifPermission()) {
    ReminderBlock(
        ReminderKind.Morning, "تذكير الصباح", perm,
        onText = "يصلك كل صباح «اسم اليوم» ومعناه، ويفتح صفحته حين تضغط عليه.",
        offText = "التذكير موقوف، فلن تصلك إشعارات الصباح.",
    )
}

/** Only «تذكير المساء». */
@Composable
fun EveningReminderSection(perm: NotifPermission = rememberNotifPermission()) {
    ReminderBlock(
        ReminderKind.Evening, "تذكير المساء", perm,
        onText = "يصلك كل مساء «سنّة اليوم» من «برنامج اليوم والليلة» وثمرتها، ويفتحها حين تضغط عليه.",
        offText = "تذكير المساء موقوف.",
    )
}

@Composable
private fun ReminderBlock(kind: ReminderKind, title: String, perm: NotifPermission, onText: String, offText: String) {
    val c = ilm
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(kind.enabled) }
    var hour by remember { mutableIntStateOf(kind.hour) }
    var minute by remember { mutableIntStateOf(kind.minute) }
    var picking by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AppFont.sans(17, FontWeight.Medium, color = c.cream), modifier = Modifier.weight(1f))
            Switch(
                checked = on,
                onCheckedChange = { v ->
                    on = v
                    Prefs.putBool(kind.enabledKey, v)
                    // turning it on asks for the permission when it was never asked (as «المزيد» on iOS)
                    if (v && !perm.allowed && !perm.asked) perm.request()
                    ReminderScheduler.reschedule()
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = IlmColors.Night,
                    checkedTrackColor = c.gold,
                    checkedBorderColor = c.gold,
                    uncheckedThumbColor = c.muted,
                    uncheckedTrackColor = c.surface2,
                    uncheckedBorderColor = c.line,
                ),
            )
        }
        if (on) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("وقت التذكير", style = AppFont.sans(17, color = c.cream), modifier = Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(c.surface2).clickable { picking = true }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(clock(hour, minute), style = AppFont.sans(17, FontWeight.Bold, color = c.gold))
                }
            }
        }
        if (on && !perm.allowed && (perm.asked || Build.VERSION.SDK_INT < 33)) {
            Text(
                "الإشعارات موقوفة لهذا التطبيق في إعدادات الجهاز، فلن يصلك التذكير حتى تسمح بها.",
                style = AppFont.sans(14, color = c.neg),
            )
            Text(
                "افتح إعدادات الإشعارات",
                style = AppFont.sans(15, FontWeight.Medium, color = c.gold),
                modifier = Modifier.clickable { openNotificationSettings(ctx) }.padding(vertical = 4.dp),
            )
        }
        Text(if (on) onText else offText, style = AppFont.sans(13, color = c.muted, lineHeight = 1.6f))
    }

    if (picking) {
        TimeDialog(
            hour, minute,
            onDismiss = { picking = false },
            onPick = { h, m ->
                picking = false
                hour = h
                minute = m
                Prefs.putInt(kind.hourKey, h)
                Prefs.putInt(kind.minuteKey, m)
                ReminderScheduler.reschedule(force = true)
            },
        )
    }
}

/** «07:00» — Western digits, 24 hours. */
fun clock(hour: Int, minute: Int): String = String.format(Locale.ROOT, "%02d:%02d", hour, minute)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onPick: (Int, Int) -> Unit) {
    val c = ilm
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).clip(RoundedCornerShape(24.dp)).background(c.surface).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("وقت التذكير", style = AppFont.serif(20, color = c.cream))
            if (landscape) TimeInput(state = state) else TimePicker(state = state)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable(onClick = onDismiss).padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("إلغاء", style = AppFont.sans(16, FontWeight.Medium, color = c.cream)) }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.gold)
                        .clickable { onPick(state.hour, state.minute) }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("تم", style = AppFont.sans(16, FontWeight.Bold, color = IlmColors.Night)) }
            }
        }
    }
}
