package com.pharmjeed.ilmminalkitab.features.onboarding

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.Settings
import com.pharmjeed.ilmminalkitab.features.reminder.OnboardingRule
import com.pharmjeed.ilmminalkitab.features.reminder.ReminderScheduler
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.BrandMark
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.IlmTheme
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.delay

// MARK: - the launch rule

private fun modeOf(uri: Uri?): OnboardingRule.Mode =
    OnboardingRule.mode(uri?.getQueryParameter("ci"), uri?.getQueryParameter("onboarding"))

/** CI screenshots (`?ci=1`) never see the opening shot or the notifications page. */
fun shouldSkipOnboarding(uri: Uri?): Boolean = modeOf(uri).let { it == OnboardingRule.Mode.Skip || it == OnboardingRule.Mode.ForceSplash }

/** The notifications page is shown: forced by `?ci=onboarding` (or `?ci=1&onboarding=1`), else on the first launch only. */
fun shouldShowOnboarding(uri: Uri?): Boolean =
    modeOf(uri) == OnboardingRule.Mode.ForceOnboarding || (!Settings.onboarded && !shouldSkipOnboarding(uri))

private enum class Phase { Splash, Onboarding, App }

/**
 * The gate of the app (use it OUTSIDE `IlmRoot`; it brings its own theme for its two pages):
 * `setContent { OnboardingGate(link = pendingLink) { IlmRoot(...) } }`.
 *
 * Every cold launch plays the opening shot (about two seconds, a tap skips it) — except when the app is opened by a link
 * (a notification, the widget) after the first launch. On the very first launch the shot ends on the notifications page;
 * its one button ends the onboarding (`Settings.updateOnboarded(true)`) whatever the system dialog answers.
 */
@Composable
fun OnboardingGate(link: Uri?, content: @Composable () -> Unit) {
    val mode = remember { modeOf(link) }
    var phase by remember {
        mutableStateOf(
            when {
                mode == OnboardingRule.Mode.ForceOnboarding -> Phase.Onboarding
                mode == OnboardingRule.Mode.ForceSplash -> Phase.Splash
                mode == OnboardingRule.Mode.Skip -> Phase.App
                link != null && Settings.onboarded -> Phase.App
                else -> Phase.Splash
            },
        )
    }
    when (phase) {
        Phase.App -> content()
        Phase.Splash -> GatePage {
            SplashScreen(hold = mode == OnboardingRule.Mode.ForceSplash) {
                phase = if (Settings.onboarded) Phase.App else Phase.Onboarding
            }
        }
        Phase.Onboarding -> GatePage {
            OnboardingScreen {
                if (mode != OnboardingRule.Mode.ForceOnboarding) Settings.updateOnboarded(true)
                phase = Phase.App
            }
        }
    }
}

/** The theme and right-to-left direction the two pages need when they stand outside `IlmRoot`. */
@Composable
private fun GatePage(content: @Composable () -> Unit) {
    IlmTheme(appearance = Settings.appearance, textScale = Settings.textScale.factor) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
    }
}

// MARK: - the notifications page

/**
 * First launch only (iOS `NotificationsOnboardingView`): a quiet page with the brand mark and «علم من الكتاب», and over it
 * a pop-up asking to enable notifications. One button, no skip — the system dialog (Android 13+) lets the person decline;
 * either answer continues to «الرئيسية». Needs the app theme above it ([OnboardingGate] brings it).
 */
@Composable
fun OnboardingScreen(ready: Boolean = true, onDone: () -> Unit) {
    val c = ilm
    var showPopup by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (finished) return
        finished = true
        Prefs.putBool("notif.asked", true)
        ReminderScheduler.reschedule()
        onDone()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> finish() }
    LaunchedEffect(ready) {
        if (ready && !showPopup) {
            delay(450)
            showPopup = true
        }
    }
    val t by animateFloatAsState(if (showPopup) 1f else 0f, tween(450, easing = FastOutSlowInEasing), label = "popup")

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            Modifier.align(Alignment.Center).offset(y = (-20).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            BrandMark(c.gold, Modifier.size(120.dp))
            Text("علم من الكتاب", style = AppFont.serif(46, color = c.cream))
        }
        if (t > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f * t)))
            Box(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Popup(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().alpha(t).scale(0.92f + 0.08f * t),
                    onEnable = {
                        if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else finish()
                    },
                )
            }
        }
    }
}

/** The pop-up card: title, one line, how the morning notification looks, and the button. */
@Composable
private fun Popup(modifier: Modifier, onEnable: () -> Unit) {
    val c = ilm
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier.clip(shape).background(c.surface).border(BorderStroke(1.dp, c.line), shape)
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("فعّل الإشعارات", style = AppFont.serif(28, color = c.cream), textAlign = TextAlign.Center)
        Text(
            "يصلك كل صباح اسمٌ من أسماء الله، ومعناه، ومتى تدعوه به.",
            style = AppFont.sans(16, color = c.cream.copy(alpha = 0.82f)),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        NotificationPreview(
            title = "اسم اليوم: الحليم الغفور",
            message = "السماءُ فوق رأسك لم تسقط بعد — ذلك حلمُه؛ وبابُ التوبة لم يُغلق بعد — تلك مغفرتُه.",
            modifier = Modifier.padding(top = 18.dp),
        )
        Box(
            Modifier.padding(top = 20.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(c.gold)
                .clickable(onClick = onEnable),
            contentAlignment = Alignment.Center,
        ) {
            Text("فعّل الإشعارات", style = AppFont.sans(18, FontWeight.Bold, color = IlmColors.Night))
        }
        Text(
            "إشعارٌ في الصباح، وآخر في المساء بسنّة اليوم. تغيّر ذلك كله من «المزيد».",
            style = AppFont.sans(13, color = c.muted),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** How the morning notification looks on the lock screen. */
@Composable
fun NotificationPreview(title: String, message: String, modifier: Modifier = Modifier) {
    val c = ilm
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("هكذا يصلك", style = AppFont.sans(13, color = c.muted), modifier = Modifier.padding(horizontal = 16.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.cream.copy(alpha = 0.10f)).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(IlmColors.Night)
                    .border(BorderStroke(1.dp, c.gold.copy(alpha = 0.35f)), RoundedCornerShape(9.dp)).padding(6.dp),
            ) {
                BrandMark(Color(0xFFD4A449), Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text("علم من الكتاب", style = AppFont.sans(13, color = c.muted), modifier = Modifier.weight(1f))
                    Text("الآن", style = AppFont.sans(13, color = c.muted))
                }
                Text(title, style = AppFont.sans(15, FontWeight.Bold, color = c.cream))
                Text(message, style = AppFont.sans(15, color = c.cream.copy(alpha = 0.9f)))
            }
        }
    }
}
