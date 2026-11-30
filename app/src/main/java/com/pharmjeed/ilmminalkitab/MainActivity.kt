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
            IlmRoot(link = pendingLink, onLinkConsumed = { pendingLink = null })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLink = intent.data
    }
}
