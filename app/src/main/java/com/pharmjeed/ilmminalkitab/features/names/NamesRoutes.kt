package com.pharmjeed.ilmminalkitab.features.names

import android.net.Uri

/**
 * Routes of the names section (the iOS `NamesRoute`). Every route starts with `names`, so the deep link
 * `ilm://names/...` maps to the same string (IlmRoot.linkToRoutes). Text arguments are percent-encoded.
 */
internal object NR {
    const val Home = "names"
    const val Feel = "names/feel"
    const val Anfus = "names/anfus"

    const val DoorPattern = "names/door/{id}"
    const val SituationPattern = "names/situation/{id}"
    const val NameInSituationPattern = "names/nis/{name}/{situation}"
    const val NamePattern = "names/name/{id}?tab={tab}&focus={focus}"
    /** Name page opened on a tab, optionally at a position (0 = none): names/nameat/<id>/<tab>/<focus>. */
    const val NameAtPattern = "names/nameat/{id}/{tab}/{focus}"
    const val PositionPattern = "names/position/{name}/{surah}/{ayah}"
    const val AllNamesPattern = "names/all?q={q}"
    const val CategoryPattern = "names/category/{title}"
    const val GroupPattern = "names/group/{category}/{group}"
    const val AnfusGroupPattern = "names/anfusgroup/{slug}"
    const val AskPattern = "names/ask?q={q}"

    private fun enc(s: String): String = Uri.encode(s)

    fun door(id: Int) = "names/door/$id"
    fun situation(id: Int) = "names/situation/$id"
    fun nameInSituation(name: Int, situation: Int) = "names/nis/$name/$situation"

    fun name(id: Int, tab: NameTab? = null, focus: Int? = null): String {
        val args = ArrayList<String>()
        if (tab != null) args.add("tab=${tab.key}")
        if (focus != null) args.add("focus=$focus")
        return "names/name/$id" + if (args.isEmpty()) "" else "?" + args.joinToString("&")
    }

    fun position(name: Int, surah: Int, ayah: Int) = "names/position/$name/$surah/$ayah"
    fun allNames(query: String = "") = if (query.isBlank()) "names/all" else "names/all?q=${enc(query)}"
    fun category(title: String) = "names/category/${enc(title)}"
    fun group(category: String, group: String) = "names/group/${enc(category)}/${enc(group)}"
    fun anfusGroup(slug: String) = "names/anfusgroup/${enc(slug)}"
    fun ask(question: String = "") = if (question.isBlank()) "names/ask" else "names/ask?q=${enc(question)}"
}

/** Tabs of the name page, in the website's order. */
internal enum class NameTab(val key: String) {
    Verses("verses"), Sunnah("sunnah"), Teaches("teaches"), Recall("recall"), Pray("pray"), Summary("summary");

    companion object {
        fun from(key: String?): NameTab? = entries.firstOrNull { it.key == key }
    }
}
