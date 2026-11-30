package com.pharmjeed.ilmminalkitab

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.ilmminalkitab.ui.Appearance
import com.pharmjeed.ilmminalkitab.ui.TextScaleLevel

/** Small key-value storage (SharedPreferences) + the observable settings of «المزيد». */
object Prefs {
    lateinit var sp: SharedPreferences
        private set

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences("ilm", Context.MODE_PRIVATE)
    }

    fun string(key: String): String? = sp.getString(key, null)
    fun putString(key: String, value: String?) = sp.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    fun bool(key: String, def: Boolean = false): Boolean = sp.getBoolean(key, def)
    fun putBool(key: String, v: Boolean) = sp.edit().putBoolean(key, v).apply()
    fun int(key: String, def: Int = 0): Int = sp.getInt(key, def)
    fun putInt(key: String, v: Int) = sp.edit().putInt(key, v).apply()
    fun long(key: String, def: Long = 0L): Long = sp.getLong(key, def)
    fun putLong(key: String, v: Long) = sp.edit().putLong(key, v).apply()
}

object Settings {
    var appearance by mutableStateOf(Appearance.Dark)
        private set
    var textScale by mutableStateOf(TextScaleLevel.Normal)
        private set
    var onboarded by mutableStateOf(false)
        private set

    fun load() {
        appearance = Appearance.from(Prefs.string("appearance"))
        textScale = TextScaleLevel.from(Prefs.int("textScale", 0))
        onboarded = Prefs.bool("onboarded")
    }

    fun updateAppearance(a: Appearance) { appearance = a; Prefs.putString("appearance", a.raw) }
    fun updateTextScale(l: TextScaleLevel) { textScale = l; Prefs.putInt("textScale", l.ordinal) }
    fun updateOnboarded(v: Boolean) { onboarded = v; Prefs.putBool("onboarded", v) }
}
