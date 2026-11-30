package com.pharmjeed.ilmminalkitab.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.pharmjeed.ilmminalkitab.R

/** The site's tokens (platform app/globals.css), identical to the iOS `Palette`. */
@Immutable
data class IlmColors(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val cream: Color,
    val muted: Color,
    val gold: Color,
    val line: Color,
    val result: Color,
    val neg: Color,
) {
    val emerald: Color get() = Emerald
    val night: Color get() = Night

    companion object {
        val Emerald = Color(0xFF2F6B5E)
        val Night = Color(0xFF0D1F1F)
    }
}

val DarkIlm = IlmColors(
    dark = true,
    bg = Color(0xFF0D1F1F),
    surface = Color(0xFF122828),
    surface2 = Color(0xFF183333),
    cream = Color(0xFFF7ECD6),
    muted = Color(0xFFF7ECD6).copy(alpha = 0.66f),
    gold = Color(0xFFD4A449),
    line = Color(0xFFD4A449).copy(alpha = 0.22f),
    result = Color(0xFF8BE0A8),
    neg = Color(0xFFC9826B),
)

val LightIlm = IlmColors(
    dark = false,
    bg = Color(0xFFF5E9D0),
    surface = Color(0xFFFBF3E3),
    surface2 = Color(0xFFF1E3C6),
    cream = Color(0xFF0D1F1F),
    muted = Color(0xFF0D1F1F).copy(alpha = 0.64f),
    gold = Color(0xFF846008),
    line = Color(0xFFB8860B).copy(alpha = 0.28f),
    result = Color(0xFF1F7A4D),
    neg = Color(0xFFA2482B),
)

val LocalIlm = staticCompositionLocalOf { DarkIlm }
val LocalTextScale = staticCompositionLocalOf { 1f }

/** Quick access: `ilm.gold`, `ilm.cream`... */
val ilm: IlmColors
    @Composable @ReadOnlyComposable get() = LocalIlm.current

private val SansFamily = FontFamily(
    Font(R.font.thmanyahsans_regular, FontWeight.Normal),
    Font(R.font.thmanyahsans_medium, FontWeight.Medium),
    Font(R.font.thmanyahsans_bold, FontWeight.Bold),
    Font(R.font.thmanyahsans_bold, FontWeight.SemiBold),
)
private val SerifFamily = FontFamily(
    Font(R.font.thmanyahserif_medium, FontWeight.Medium),
    Font(R.font.thmanyahserif_bold, FontWeight.Bold),
    Font(R.font.thmanyahserif_bold, FontWeight.Normal),
)
private val AmiriFamily = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold),
)

/**
 * Fonts: Thmanyah Sans (body), Thmanyah Serif Display (headings), Amiri (Quran and hadith ONLY).
 * Sizes are multiplied by the in-app text size («حجم النص»).
 */
object AppFont {
    @Composable
    fun sans(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = Color.Unspecified, lineHeight: Float = 1.55f): TextStyle {
        val k = LocalTextScale.current
        val s: TextUnit = (size * k).sp
        return TextStyle(fontFamily = SansFamily, fontWeight = weight, fontSize = s, color = color, lineHeight = (size * k * lineHeight).sp)
    }

    @Composable
    fun serif(size: Int, weight: FontWeight = FontWeight.Bold, color: Color = Color.Unspecified): TextStyle {
        val k = LocalTextScale.current
        return TextStyle(fontFamily = SerifFamily, fontWeight = weight, fontSize = (size * k).sp, color = color, lineHeight = (size * k * 1.4f).sp)
    }

    /** Scripture only. */
    @Composable
    fun amiri(size: Int, bold: Boolean = false, color: Color = Color.Unspecified, lineHeight: Float = 1.9f): TextStyle {
        val k = LocalTextScale.current
        return TextStyle(
            fontFamily = AmiriFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = (size * k).sp,
            color = color,
            lineHeight = (size * k * lineHeight).sp,
        )
    }
}

@Composable
fun IlmTheme(appearance: Appearance, textScale: Float, content: @Composable () -> Unit) {
    val dark = when (appearance) {
        Appearance.System -> isSystemInDarkTheme()
        Appearance.Dark -> true
        Appearance.Light -> false
    }
    val c = if (dark) DarkIlm else LightIlm
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.gold, onPrimary = IlmColors.Night, background = c.bg, onBackground = c.cream,
            surface = c.surface, onSurface = c.cream, surfaceVariant = c.surface2, onSurfaceVariant = c.muted,
            outline = c.line, secondary = IlmColors.Emerald,
        )
    } else {
        lightColorScheme(
            primary = c.gold, onPrimary = Color.White, background = c.bg, onBackground = c.cream,
            surface = c.surface, onSurface = c.cream, surfaceVariant = c.surface2, onSurfaceVariant = c.muted,
            outline = c.line, secondary = IlmColors.Emerald,
        )
    }
    CompositionLocalProvider(LocalIlm provides c, LocalTextScale provides textScale) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** «المظهر»: تلقائي · داكن (default) · فاتح. */
enum class Appearance(val raw: String, val label: String) {
    System("system", "تلقائي"), Dark("dark", "داكن"), Light("light", "فاتح");

    companion object {
        fun from(raw: String?): Appearance = entries.firstOrNull { it.raw == raw } ?: Dark
    }
}

/** «حجم النص»: عادي · كبير · أكبر. */
enum class TextScaleLevel(val label: String, val factor: Float) {
    Normal("عادي", 1f), Large("كبير", 1.15f), Larger("أكبر", 1.3f);

    companion object {
        fun from(i: Int): TextScaleLevel = entries.getOrElse(i) { Normal }
    }
}

/** Western digits everywhere (as on the site). */
object Num {
    fun fmt(n: Int): String = n.toString()
}
