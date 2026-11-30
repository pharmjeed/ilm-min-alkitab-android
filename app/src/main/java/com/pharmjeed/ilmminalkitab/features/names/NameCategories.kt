package com.pharmjeed.ilmminalkitab.features.names

import com.pharmjeed.ilmminalkitab.packs.NameCard
import com.pharmjeed.ilmminalkitab.util.Arabic

/**
 * «كل الأسماء» by «الفئة» — the classification of alhosna.net: eight main categories in the site's order;
 * «أسماء الكفاية» and «توابع الأسماء الحسنى» hold sub-categories; each category's names follow «ترتيب الفئة».
 * Mirror of the iOS `NameCategories`.
 */
internal object NameCategories {
    const val kifaya = "أسماء الكفاية"
    const val tawabi = "توابع الأسماء الحسنى"

    /** «صيغ أخرى» — the names whose form makes no group of its own; always the last sub-group. */
    const val otherForms = "صيغ أخرى"

    val forms = Arabic.names
    val subs = Arabic.CountForms("فئة واحدة", "فئتين", "فئات", "فئة")

    /** The main category of a «الفئة» label. */
    fun main(label: String): String = when {
        label.startsWith(kifaya) -> kifaya
        label.startsWith("فئة ") -> tawabi
        else -> label
    }

    /** The sub-category heading inside its main category (null when the main category has none). */
    fun sub(label: String): String? {
        if (label.startsWith(kifaya)) {
            val i = label.indexOf("— ")
            return if (i >= 0) label.substring(i + 2) else null
        }
        if (label.startsWith("فئة ")) return label
        return null
    }

    class Sub(val title: String?, val names: MutableList<NameCard>)

    class Group(val title: String, val subs: MutableList<Sub>) {
        val count: Int get() = subs.sumOf { it.names.size }
        val allNames: List<NameCard> get() = subs.flatMap { it.names }
    }

    /** One sub-group a category page opens on. */
    class Part(val title: String, val names: MutableList<NameCard>)

    /**
     * A list's names by «form», in the order each first appears; empty when the list is not split
     * (its names carry no form, or all share one).
     */
    fun formParts(names: List<NameCard>): List<Part> {
        if (names.isEmpty() || names.any { it.form == null }) return emptyList()
        val out = ArrayList<Part>()
        for (n in names) {
            val f = n.form ?: continue
            val p = out.firstOrNull { it.title == f }
            if (p != null) p.names.add(n) else out.add(Part(f, mutableListOf(n)))
        }
        val i = out.indexOfFirst { it.title == otherForms }
        if (i >= 0) out.add(out.removeAt(i))
        return if (out.size > 1) out else emptyList()
    }

    /** What a category page opens on: its sub-categories (الكفاية، التوابع), else the sub-groups of its names by form. */
    fun parts(g: Group): List<Part> {
        if (g.subs.size > 1) return g.subs.map { Part(it.title ?: g.title, it.names) }
        return formParts(g.allNames)
    }

    /** Whether the pack carries the classification (every name has a category). */
    fun available(names: List<NameCard>): Boolean = names.isNotEmpty() && names.all { it.category != null }

    /** Groups in the classification's order; inside each, its sub-categories and names in «ترتيب الفئة». */
    fun groups(names: List<NameCard>): List<Group> {
        val ordered = names.sortedWith(compareBy<NameCard> { it.categoryOrder ?: Int.MAX_VALUE }.thenBy { it.id })
        val out = ArrayList<Group>()
        for (n in ordered) {
            val label = n.category ?: continue
            val m = main(label)
            val s = sub(label)
            var g = out.firstOrNull { it.title == m }
            if (g == null) { g = Group(m, ArrayList()); out.add(g) }
            val si = g.subs.firstOrNull { it.title == s }
            if (si != null) si.names.add(n) else g.subs.add(Sub(s, mutableListOf(n)))
        }
        return out
    }
}
