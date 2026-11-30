package com.pharmjeed.ilmminalkitab

import com.pharmjeed.ilmminalkitab.packs.PackDownloader
import com.pharmjeed.ilmminalkitab.util.Arabic
import com.pharmjeed.ilmminalkitab.util.Mulberry32
import com.pharmjeed.ilmminalkitab.util.Today
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreTest {
    @Test
    fun normalizeFoldsLettersAndDropsMarks() {
        assertEquals("الرحمن الرحيم", Arabic.normalize("  الرَّحْمَٰنِ   الرَّحِيمِ "))
        assertEquals("اسماء", Arabic.normalize("أسماء"))
        assertEquals("رحمه", Arabic.normalize("رحمة"))
    }

    @Test
    fun countForms() {
        assertEquals("موضع واحد", Arabic.count(1, Arabic.positions))
        assertEquals("موضعان", Arabic.count(2, Arabic.positions))
        assertEquals("5 مواضع", Arabic.count(5, Arabic.positions))
        assertEquals("32 موضعًا", Arabic.count(32, Arabic.positions))
    }

    @Test
    fun nameTitleSkipsPrefixedNames() {
        assertEquals("اسم الله الرحمن", Arabic.nameTitle("الرحمن"))
        assertEquals("رب العالمين", Arabic.nameTitle("رب العالمين"))
    }

    @Test
    fun highlightKeepsOriginalText() {
        val text = "الرَّحْمَٰنُ الرَّحِيمُ"
        val r = Arabic.highlightRanges(text, listOf("الرحيم"))
        assertEquals(1, r.size)
        assertTrue(text.substring(r[0].first, r[0].last + 1).startsWith("الرَّحِيمُ"))
    }

    @Test
    fun nameOfDayIsSequentialByUtcDay() {
        // day 0 → first name; day 5 with 3 names → index 2
        assertEquals(0, Today.nameIndex("sequential_by_date", null, 196, 0L))
        assertEquals(2, Today.nameIndex("sequential_by_date", null, 3, 5L * 86_400_000L + 1000))
        assertEquals(7, Today.nameIndex("fixed", 7, 196, 0L))
    }

    @Test
    fun mulberryIsInUnitRange() {
        val r = Mulberry32(12345)
        repeat(50) { val v = r.next(); assertTrue(v >= 0.0 && v < 1.0) }
    }

    @Test
    fun safeNames() {
        assertTrue(PackDownloader.isSafeName("chunk-01.json"))
        assertFalse(PackDownloader.isSafeName("../x.json"))
        assertFalse(PackDownloader.isSafeName(".hidden"))
    }

    @Test
    fun sha256OfKnownText() {
        val f = File.createTempFile("sha", ".txt")
        f.writeText("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", PackDownloader.sha256Hex(f))
        f.delete()
    }
}
