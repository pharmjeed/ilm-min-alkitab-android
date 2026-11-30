package com.pharmjeed.ilmminalkitab

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.ilmminalkitab.features.onboarding.OnboardingGate
import com.pharmjeed.ilmminalkitab.features.reminder.ReminderScheduler
import com.pharmjeed.ilmminalkitab.nav.IlmRoot
import java.util.Locale

class MainActivity : ComponentActivity() {
    /** A link (ilm://…) waiting to be opened by the navigation host. */
    private var pendingLink by mutableStateOf<Uri?>(null)

    override fun attachBaseContext(newBase: Context) {
        // Arabic with Western digits, always (the app is Arabic-only).
        val locale = Locale.forLanguageTag("ar-u-nu-latn")
        Locale.setDefault(locale)
        val cfg = Configuration(newBase.resources.configuration)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(cfg))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingLink = intent?.data
        setContent {
            // opening shot + first-launch notifications page (CI links with ?ci=1 skip both), then the app
            OnboardingGate(link = pendingLink) {
                IlmRoot(link = pendingLink, onLinkConsumed = { pendingLink = null })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // reminders and the widget follow the saved settings (never in CI screenshots)
        if (intent?.data?.getQueryParameter("ci") == null) ReminderScheduler.reschedule()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLink = intent.data
    }
}
