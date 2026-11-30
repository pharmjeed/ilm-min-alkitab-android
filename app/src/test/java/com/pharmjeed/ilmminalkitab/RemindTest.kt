package com.pharmjeed.ilmminalkitab

import com.pharmjeed.ilmminalkitab.features.reminder.DayFileLite
import com.pharmjeed.ilmminalkitab.features.reminder.DayItemLite
import com.pharmjeed.ilmminalkitab.features.reminder.DayPeriodLite
import com.pharmjeed.ilmminalkitab.features.reminder.DayTimeLite
import com.pharmjeed.ilmminalkitab.features.reminder.NotificationText
import com.pharmjeed.ilmminalkitab.features.reminder.OnboardingRule
import com.pharmjeed.ilmminalkitab.features.reminder.ReminderTime
import com.pharmjeed.ilmminalkitab.features.reminder.TodayRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

class RemindTest {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0, zone: TimeZone = utc): Long =
        GregorianCalendar(zone).apply { clear(); set(y, m, d, h, min, 0) }.timeInMillis

    // MARK: notification text

    @Test
    fun shortExcerptIsKeptAsIs() {
        assertEquals("معنى الاسم.", NotificationText.body("  معنى الاسم.  "))
    }

    @Test
    fun longExcerptCutsAtAWordWithAnEllipsis() {
        val words = (1..60).joinToString(" ") { "كلمة$it" }
        val out = NotificationText.body(words, 40)
        assertTrue(out.endsWith("…"))
        assertTrue(out.codePointCount(0, out.length) <= 40)
        // the cut falls between words: what precedes the ellipsis is a prefix made of whole words
        val head = out.removeSuffix("…")
        assertTrue(words.startsWith(head))
        assertTrue(words[head.length] == ' ')
    }

    @Test
    fun cutNeverEndsOnPunctuation() {
        val s = "الرحمن الرحيم، الذي وسعت رحمته كل شيء وهو على كل شيء قدير"
        // the limit puts the cut right after «،»: the comma is dropped
        assertEquals("الرحمن الرحيم…", NotificationText.body(s, 15))
    }

    @Test
    fun cutNeverFallsInsideAnAyah() {
        val ayah = "﴿وَهُوَ الْعَلِيمُ الْحَكِيمُ﴾"
        val s = "قال الله تعالى: $ayah وبعدها كلام كثير لا ينتهي أبدًا"
        // a limit that would fall in the middle of the ayah: the cut moves before «﴿»
        val inside = s.indexOf('﴿') + 8
        val out = NotificationText.body(s, inside)
        assertFalse(out.contains('﴿'))
        assertEquals("قال الله تعالى…", out)
        // a limit past the ayah's end keeps the whole ayah
        val after = s.indexOf('﴾') + 4
        val kept = NotificationText.body(s, after)
        assertTrue(kept.contains('﴿') && kept.contains('﴾'))
    }

    @Test
    fun unclosedAyahIsCutBeforeItsBracket() {
        val s = "قال تعالى ﴿وهو العليم الحكيم"
        assertEquals("قال تعالى…", NotificationText.body(s, 140))
    }

    @Test
    fun nothingLeftGivesTheFallback() {
        val s = "﴿" + "ا".repeat(30) + "﴾"
        assertEquals(NotificationText.FALLBACK, NotificationText.body(s, 10))
    }

    // MARK: sunnah of the day

    private fun item(fp: String, star: Boolean, group: String? = null, todo: String = "عمل $fp") =
        DayItemLite(fp = fp, groupFp = group, stateId = fp.hashCode() and 0xff, star = star, todo = todo, fruit = "ثمرة $fp")

    private val day = DayFileLite(
        periods = listOf(
            DayPeriodLite(listOf(DayTimeLite("عند الاستيقاظ", listOf(item("a", true), item("x", false), item("b", true))))),
            DayPeriodLite(listOf(DayTimeLite("في الطريق", listOf(item("c", true), item("c2", true, group = "c"))))),
            DayPeriodLite(listOf(DayTimeLite("في رمضان", listOf(item("season", true))))),
            DayPeriodLite(listOf(DayTimeLite("يوم الجمعة", listOf(item("f1", true), item("f2", true))))),
        ),
    )

    @Test
    fun starsKeepProgrammeOrderAndFoldGroups() {
        val s = TodayRules.stars(day) { p, _ -> p < 2 }
        assertEquals(listOf("a", "b", "c"), s.map { it.fp })
    }

    @Test
    fun sunnahOfDayRotatesDailyAndSkipsSeasons() {
        // Tuesday 2026-12-01: day number d, three weekday stars → index d % 3
        val t = at(2026, Calendar.DECEMBER, 1, 12)
        val d = Math.floorDiv(t, 86_400_000L).toInt()
        val expected = listOf("a", "b", "c")[d % 3]
        assertEquals(expected, TodayRules.sunnahOfDay(day, t, utc)?.fp)
        // the next day moves to the next one
        val next = TodayRules.sunnahOfDay(day, t + 86_400_000L, utc)?.fp
        assertEquals(listOf("a", "b", "c")[(d + 1) % 3], next)
        assertFalse(listOf(expected, next).contains("season"))
    }

    @Test
    fun fridayUsesTheFridaySunan() {
        val friday = at(2026, Calendar.DECEMBER, 4, 12)
        val d = Math.floorDiv(friday, 86_400_000L).toInt()
        assertEquals(listOf("f1", "f2")[d % 2], TodayRules.sunnahOfDay(day, friday, utc)?.fp)
        // a Friday with no Friday sunan falls back to the weekday ones
        val noFriday = DayFileLite(day.periods.take(3))
        assertEquals(true, listOf("a", "b", "c").contains(TodayRules.sunnahOfDay(noFriday, friday, utc)?.fp))
    }

    @Test
    fun noSunnahWithoutStars() {
        assertNull(TodayRules.sunnahOfDay(null, 0L, utc))
        assertNull(TodayRules.sunnahOfDay(DayFileLite(), 0L, utc))
        val none = DayFileLite(listOf(DayPeriodLite(listOf(DayTimeLite("t", listOf(item("n", false)))))))
        assertNull(TodayRules.sunnahOfDay(none, 0L, utc))
    }

    @Test
    fun sunnahTextAndLink() {
        val s = TodayRules.sunnahOfDay(day, at(2026, Calendar.DECEMBER, 1, 12), utc)
        assertNotNull(s)
        assertEquals("ilm://sunnah/${s!!.stateId}/${s.fp}", s.link)
        assertEquals("${s.todo} ← ${s.fruit}", s.body)
        assertEquals("سنّة اليوم · ${s.time}", s.title)
    }

    @Test
    fun widgetAlternatesNameAndSunnah() {
        val d0 = 20_000L * 86_400_000L // even day
        assertFalse(TodayRules.sunnahDay(d0))
        assertTrue(TodayRules.sunnahDay(d0 + 86_400_000L))
        assertFalse(TodayRules.widgetShowsSunnah(d0, hasName = true, hasSunnah = true))
        assertTrue(TodayRules.widgetShowsSunnah(d0 + 86_400_000L, hasName = true, hasSunnah = true))
        // only one of them exists: that one, every day
        assertTrue(TodayRules.widgetShowsSunnah(d0, hasName = false, hasSunnah = true))
        assertFalse(TodayRules.widgetShowsSunnah(d0 + 86_400_000L, hasName = true, hasSunnah = false))
    }

    // MARK: reminder time

    @Test
    fun nextFireIsToday_orTomorrowWhenPassed() {
        val morning = at(2026, Calendar.DECEMBER, 1, 6, 30)
        assertEquals(at(2026, Calendar.DECEMBER, 1, 7), ReminderTime.nextFire(morning, 7, 0, utc))
        val later = at(2026, Calendar.DECEMBER, 1, 7, 0)
        assertEquals(at(2026, Calendar.DECEMBER, 2, 7), ReminderTime.nextFire(later, 7, 0, utc))
    }

    @Test
    fun nextFireFollowsTheLocalZone() {
        val riyadh = TimeZone.getTimeZone("Asia/Riyadh") // UTC+3
        val now = at(2026, Calendar.DECEMBER, 1, 5, 0) // 08:00 in Riyadh
        assertEquals(at(2026, Calendar.DECEMBER, 1, 18, 0), ReminderTime.nextFire(now, 21, 0, riyadh))
    }

    @Test
    fun pickKeepsAFuturePendingAlarm() {
        val now = at(2026, Calendar.DECEMBER, 1, 6, 0)
        val pending = at(2026, Calendar.DECEMBER, 1, 7, 0)
        assertEquals(pending, ReminderTime.pick(now, 7, 0, utc, pending, 7 * 60))
    }

    @Test
    fun pickFiresAMissedAlarmOnceWithinTheGrace() {
        val pending = at(2026, Calendar.DECEMBER, 1, 7, 0)
        val now = pending + 10 * 60_000L
        val fireAt = ReminderTime.pick(now, 7, 0, utc, pending, 7 * 60)
        assertTrue(fireAt > now && fireAt - now <= 5_000L)
        // too old: tomorrow
        val late = pending + ReminderTime.GRACE_MS + 1
        assertEquals(at(2026, Calendar.DECEMBER, 2, 7), ReminderTime.pick(late, 7, 0, utc, pending, 7 * 60))
    }

    @Test
    fun pickRecomputesWhenTheTimeChanged() {
        val now = at(2026, Calendar.DECEMBER, 1, 6, 0)
        val pending = at(2026, Calendar.DECEMBER, 1, 7, 0)
        assertEquals(at(2026, Calendar.DECEMBER, 1, 8, 15), ReminderTime.pick(now, 8, 15, utc, pending, 7 * 60))
        assertEquals(at(2026, Calendar.DECEMBER, 1, 7, 0), ReminderTime.pick(now, 7, 0, utc, 0L, -1))
    }

    // MARK: first launch

    @Test
    fun onboardingRule() {
        assertEquals(OnboardingRule.Mode.Normal, OnboardingRule.mode(null, null))
        assertEquals(OnboardingRule.Mode.Skip, OnboardingRule.mode("1", null))
        assertEquals(OnboardingRule.Mode.ForceOnboarding, OnboardingRule.mode("1", "1"))
        assertEquals(OnboardingRule.Mode.ForceOnboarding, OnboardingRule.mode("onboarding", null))
        assertEquals(OnboardingRule.Mode.ForceSplash, OnboardingRule.mode("splash", null))
    }
}
