package com.pharmjeed.ilmminalkitab.util

/** «اسم اليوم» — same rule as the website (lib/content/daily.ts) and the iOS `Today`. */
object Today {
    /** Days since 1970-01-01 UTC — the website's day. */
    fun dayNumber(epochMs: Long = System.currentTimeMillis()): Int = Math.floorDiv(epochMs, 86_400_000L).toInt()

    /** The start (epoch ms) of the next website day after [epochMs] (when «اسم اليوم» changes). */
    fun nextDay(epochMs: Long): Long = (dayNumber(epochMs) + 1) * 86_400_000L

    /** Index of «اسم اليوم» among [count] names — the website's pickNameOfDay. */
    fun nameIndex(mode: String, fixedIndex: Int?, count: Int, epochMs: Long): Int {
        if (count <= 0) return 0
        if (mode == "fixed" && fixedIndex != null) return fixedIndex
        val d = dayNumber(epochMs)
        if (mode == "random_daily") {
            val r = Mulberry32((d.toLong() * 7919L).toInt())
            return Math.floor(r.next() * count).toInt()
        }
        return ((d % count) + count) % count
    }
}

/** mulberry32, bit-identical to the website's rng() (JS Math.imul / >>> 0 ⇒ wrapping 32-bit arithmetic). */
class Mulberry32(seed: Int) {
    private var a: Int = seed

    fun next(): Double {
        a += 0x6D2B79F5
        var t = a
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        val u = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
        return u.toDouble() / 4294967296.0
    }
}
