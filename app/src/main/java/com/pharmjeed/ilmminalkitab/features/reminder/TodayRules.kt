package com.pharmjeed.ilmminalkitab.features.reminder

import com.pharmjeed.ilmminalkitab.util.Today
import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.TimeZone

// Pure rules shared by the notifications and the widget (iOS `Shared/Today.swift`): no Android classes here, so they are unit-tested.

/** A shortened text for a notification or a widget: the excerpt verbatim, at most `max` characters (code points). */
object NotificationText {
    const val FALLBACK = "افتح لتقرأ معنى الاسم، ومتى تدعو به."
    private val TRAILING = setOf(':'.code, '،'.code, '؛'.code, '—'.code, '–'.code, '-'.code, ','.code, '.'.code)
    private const val OPEN = 0xFD3F  // ﴿ (the ornate bracket the excerpts use)
    private const val CLOSE = 0xFD3E // ﴾

    private fun isSpace(cp: Int) = Character.isWhitespace(cp) || Character.isSpaceChar(cp) || cp == 0x85

    /**
     * A cut never falls inside an ayah: the excerpt is cut before its «﴿» or keeps the whole ayah; it ends at a word
     * boundary, never on a trailing punctuation mark, and carries «…» when it was cut.
     */
    fun body(excerpt: String, max: Int = 140): String {
        val s = excerpt.trim().codePoints().toArray()
        val n = s.size
        // ayah spans: consecutive ornate brackets (open, close); an unclosed one runs to the end
        val brackets = s.indices.filter { s[it] == OPEN || s[it] == CLOSE }
        val spans = ArrayList<Pair<Int, Int>>()
        var k = 0
        while (k < brackets.size) {
            spans.add(brackets[k] to (if (k + 1 < brackets.size) brackets[k + 1] else n))
            k += 2
        }
        val complete = spans.all { it.second < n }
        if (n <= max && complete) return String(s, 0, n)
        val starts = spans.map { it.first }.toSet()
        val ends = spans.map { it.second }.toSet()
        fun splits(c: Int) = spans.any { it.first < c && c <= it.second }
        fun boundary(c: Int) = c >= n || isSpace(s[c]) || isSpace(s[c - 1]) || c in starts || (c - 1) in ends
        var cut = minOf(n, max - 1)
        while (cut > 0 && (splits(cut) || !boundary(cut))) cut--
        var end = cut
        while (end > 0 && (isSpace(s[end - 1]) || s[end - 1] in TRAILING)) end--
        if (end == 0) return FALLBACK
        return String(s, 0, end) + "…"
    }
}

/** One row of `sunan/day.json`, with the only fields «اليوم» needs (the shared model has no `groupFp`). */
@Serializable
data class DayItemLite(
    val fp: String,
    /** The «بمعناها» representative's fp when this row opens a folded member. */
    val groupFp: String? = null,
    val stateId: Int,
    val star: Boolean? = null,
    val todo: String = "",
    val fruit: String? = null,
    val grade: String? = null,
    val srcLabel: String? = null,
)

@Serializable
data class DayTimeLite(val title: String = "", val items: List<DayItemLite> = emptyList())

@Serializable
data class DayPeriodLite(val times: List<DayTimeLite> = emptyList())

@Serializable
data class DayFileLite(val periods: List<DayPeriodLite> = emptyList())

/** «سنّة اليوم»: a starred sunnah of «برنامج اليوم والليلة». */
data class DaySunnah(
    val fp: String,
    val stateId: Int,
    /** The time of the programme it belongs to («عند النوم»…). */
    val time: String,
    val todo: String,
    val fruit: String?,
    val grade: String?,
    val source: String?,
) {
    val link: String get() = "ilm://sunnah/$stateId/$fp"
    val title: String get() = "سنّة اليوم · $time"
    val body: String get() = fruit?.let { "$todo ← $it" } ?: todo
}

object TodayRules {
    /** The home widget alternates: the name one day, the sunnah the next (iOS `Today.sunnahDay`). */
    fun sunnahDay(epochMs: Long): Boolean = Today.dayNumber(epochMs) % 2 != 0

    /** The starred sunan («ابدأ بهذه») of the given times, in the programme's order; a «بمعناها» group is listed once. */
    fun stars(day: DayFileLite, keep: (periodIndex: Int, time: DayTimeLite) -> Boolean): List<DaySunnah> {
        val out = ArrayList<DaySunnah>()
        val seen = HashSet<String>()
        day.periods.forEachIndexed { pi, p ->
            for (t in p.times) {
                if (!keep(pi, t)) continue
                for (row in t.items) {
                    if (row.star != true) continue
                    if (!seen.add(row.groupFp ?: row.fp)) continue
                    out.add(DaySunnah(row.fp, row.stateId, t.title, row.todo, row.fruit, row.grade, row.srcLabel))
                }
            }
        }
        return out
    }

    /**
     * «سنّة اليوم»: one starred sunnah a day from «اليوم والليلة» and «في مواقف يومك» (the first two periods: never a
     * season's — the Hajj, Ramadan… are not every day); on Fridays one of «يوم الجمعة».
     */
    fun sunnahOfDay(day: DayFileLite?, epochMs: Long, zone: TimeZone = TimeZone.getDefault()): DaySunnah? {
        if (day == null) return null
        val d = Today.dayNumber(epochMs)
        fun pick(s: List<DaySunnah>): DaySunnah? = if (s.isEmpty()) null else s[((d % s.size) + s.size) % s.size]
        val cal = Calendar.getInstance(zone).apply { timeInMillis = epochMs }
        if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) {
            pick(stars(day) { _, t -> t.title == "يوم الجمعة" })?.let { return it }
        }
        return pick(stars(day) { p, _ -> p < 2 })
    }

    /** Which of the two the widget shows today: the sunnah on its day, or when the name is missing (and the reverse). */
    fun widgetShowsSunnah(epochMs: Long, hasName: Boolean, hasSunnah: Boolean): Boolean =
        if (!hasSunnah) false else if (!hasName) true else sunnahDay(epochMs)
}

/** When a reminder fires. Inexact: the alarm manager may deliver it a few minutes late, so the content is computed at delivery. */
object ReminderTime {
    /** A missed alarm younger than this still fires (once) when the app comes back or the phone boots. */
    const val GRACE_MS = 30 * 60 * 1000L
    private const val DAY_MS = 24 * 3600_000L

    /** The next [hour]:[minute] strictly after [nowMs] in [zone]. */
    fun nextFire(nowMs: Long, hour: Int, minute: Int, zone: TimeZone): Long {
        val c = Calendar.getInstance(zone)
        c.timeInMillis = nowMs
        c.set(Calendar.HOUR_OF_DAY, hour)
        c.set(Calendar.MINUTE, minute)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= nowMs) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    /**
     * The time to set the alarm for. [pendingAt] / [pendingHm] (hour * 60 + minute) describe the alarm set earlier (0 = none):
     * kept while it is still ahead, fired at once when it was missed a moment ago, else the next occurrence.
     */
    fun pick(nowMs: Long, hour: Int, minute: Int, zone: TimeZone, pendingAt: Long, pendingHm: Int): Long {
        val hm = hour * 60 + minute
        if (pendingAt > 0 && pendingHm == hm) {
            if (pendingAt > nowMs && pendingAt - nowMs <= DAY_MS + 3600_000L) return pendingAt
            if (pendingAt <= nowMs && nowMs - pendingAt < GRACE_MS) return nowMs + 3000
        }
        return nextFire(nowMs, hour, minute, zone)
    }
}

/** The first-launch rule: how a launch link treats the splash and the notifications page. */
object OnboardingRule {
    enum class Mode { Normal, Skip, ForceOnboarding, ForceSplash }

    /**
     * `?ci=1` (CI screenshots) skips both; `?ci=onboarding` (or `?ci=1&onboarding=1`) forces the notifications page,
     * `?ci=splash` holds the finished splash. («&» is awkward through `adb shell`, hence the `ci` values.)
     */
    fun mode(ci: String?, onboarding: String?): Mode = when {
        ci == null -> Mode.Normal
        onboarding == "1" || ci == "onboarding" -> Mode.ForceOnboarding
        ci == "splash" -> Mode.ForceSplash
        else -> Mode.Skip
    }
}
