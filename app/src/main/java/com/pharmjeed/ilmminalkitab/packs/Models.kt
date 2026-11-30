package com.pharmjeed.ilmminalkitab.packs

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.descriptors.buildClassSerialDescriptor

// Kotlin mirror of the pack contract (platform `lib/app-packs/types.ts`, PACK_SCHEMA = 1), identical to the iOS
// `App/Packs/*Models.swift`. Only the fields the app reads are declared; unknown keys are ignored.

val PackJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

const val SUPPORTED_SCHEMA = 1

// MARK: - manifest (AppManifest / SectionManifest / PackFileRef)

@Serializable
data class AppManifest(val schema: Int = 1, val sections: ManifestSections = ManifestSections()) {
    fun section(s: PackSection): SectionManifest? = when (s) {
        PackSection.Names -> sections.names
        PackSection.Sunan -> sections.sunan
        PackSection.Qawl -> sections.qawl
    }
}

@Serializable
data class ManifestSections(
    val names: SectionManifest? = null,
    val sunan: SectionManifest? = null,
    val qawl: SectionManifest? = null,
)

@Serializable
data class SectionManifest(
    val version: String,
    val publishedAt: String? = null,
    /** The oldest app PACK_SCHEMA able to read it. */
    val schema: Int = 1,
    /** Every file of the section, "index.json" first. */
    val files: List<PackFileRef> = emptyList(),
) {
    val totalBytes: Long get() = files.sumOf { it.bytes }
}

@Serializable
data class PackFileRef(val file: String, val bytes: Long, val sha256: String)

// MARK: - NAMES: index (names/index.json)

@Serializable
data class NamesIndex(
    val version: String,
    val generatedAt: String? = null,
    val stats: NamesStats,
    val nameOfDay: NameOfDaySetting,
    /** All names in Excel order (= id order). «اسم اليوم» indexes THIS list. */
    val names: List<NameCard>,
    /** «ماذا تشعر الآن؟» doors in order (16). */
    val doors: List<Door>,
    val situations: List<Situation>,
    /** «ما بأنفسهم»: inner types in order. */
    val inner: List<InnerType> = emptyList(),
    val pages: NamesPages? = null,
    val chunks: List<NamesChunkRef> = emptyList(),
)

@Serializable
data class NamesPages(val about: String? = null, val methodology: String? = null)

@Serializable
data class NamesStats(val names: Int = 0, val positions: Int = 0, val hadiths: Int = 0, val doors: Int = 0, val situations: Int = 0)

@Serializable
data class NameOfDaySetting(val mode: String = "sequential_by_date", val fixedId: Int? = null)

@Serializable
data class NameCard(
    val id: Int,
    val name: String,
    val compound: Boolean = false,
    val excerpt: String = "",
    val positions: Int = 0,
    val surahs: Int = 0,
    val hadiths: Int = 0,
    val category: String? = null,
    val categoryOrder: Int? = null,
    val form: String? = null,
)

@Serializable
data class Door(
    val id: Int,
    val slug: String,
    val label: String,
    val description: String = "",
    val lead: String? = null,
    val covers: List<String>? = null,
    val situationIds: List<Int> = emptyList(),
)

@Serializable
data class Situation(
    val id: Int,
    val doorId: Int,
    val slug: String,
    val label: String,
    val situation: String = "",
    val innerLevel: String? = null,
    val innerType: String? = null,
    val names: List<SituationName> = emptyList(),
)

@Serializable
data class SituationName(val id: Int, val verses: Int = 0, val hadiths: Int = 0)

@Serializable
data class InnerType(
    val slug: String,
    val label: String,
    val description: String = "",
    val situations: List<InnerSituationRef> = emptyList(),
)

@Serializable
data class InnerSituationRef(val id: Int, val level: String = "")

@Serializable
data class NamesChunkRef(val file: String, val ids: List<Int> = emptyList())

// MARK: - NAMES: detail chunks (names/chunk-NN.json)

@Serializable
data class NamesChunk(val names: List<NameDetail>)

@Serializable
data class NameDetail(
    val id: Int,
    val name: String,
    val compound: Boolean = false,
    val meaning: String = "",
    val teaches: String = "",
    val whenRecall: String = "",
    val whenPray: String = "",
    val summary: String = "",
    /** Visible Quran positions, renumbered 1..n in display order. */
    val verses: List<Verse> = emptyList(),
    val hadiths: List<Hadith> = emptyList(),
    /** «بطاقة الاسم في السنة» — present ⇒ the «في السنة» tab is shown. */
    val sunnah: SunnahNameCard? = null,
    val situations: List<NameInSituation> = emptyList(),
)

@Serializable
data class Verse(
    val i: Int,
    val of: Int = 0,
    val s: Int,
    val surah: String = "",
    val a: Int,
    val last: Int? = null,
    val text: String,
    val prev: NeighbourAyah? = null,
    val next: NeighbourAyah? = null,
    val context: String? = null,
    val reason: String? = null,
    val adds: String? = null,
    val draft: Boolean? = null,
    val dorar: List<DorarRef>? = null,
)

@Serializable
data class NeighbourAyah(val a: Int, val text: String)

@Serializable
data class DorarRef(val id: String, val label: String)

@Serializable
data class Hadith(
    val i: Int,
    val of: Int = 0,
    val text: String,
    val narrator: String? = null,
    val source: String? = null,
    val ref: String? = null,
    val grade: String? = null,
    val judgment: String? = null,
    val url: String? = null,
    val nameForm: String? = null,
    val scene: String? = null,
    val reason: String? = null,
    val adds: String? = null,
    val draft: Boolean? = null,
)

@Serializable
data class SunnahNameCard(
    val card: String? = null,
    val teaches: String? = null,
    val whenRecall: String? = null,
    val whenPray: String? = null,
    val duaItems: String? = null,
    val summary: String? = null,
)

@Serializable
data class NameInSituation(
    val situationId: Int,
    val verses: List<ScopedEvidence> = emptyList(),
    val hadiths: List<ScopedEvidence> = emptyList(),
)

@Serializable
data class ScopedEvidence(
    val i: Int,
    /** direct | support */
    val strength: String = "direct",
    val headline: String? = null,
    val bridge: String? = null,
)

// MARK: - SUNAN: index (sunan/index.json)

@Serializable
data class SunanIndex(
    val version: String,
    val generatedAt: String? = null,
    val stats: SunanStats,
    val domains: List<SunanDomain>,
    val needs: List<SunanNeed>,
    val states: List<SunanState>,
    /** «ابدأ بهذه» representatives in sheet order. */
    val stars: List<SunanStar> = emptyList(),
    val macro: List<MacroSunnah> = emptyList(),
    val pairs: List<OpposingPair> = emptyList(),
    val pairNotes: List<String> = emptyList(),
    val methodology: List<MethodBlock> = emptyList(),
    val chunks: List<SunanChunkRef> = emptyList(),
    val extras: SunanExtras? = null,
)

@Serializable
data class SunanStats(
    val domains: Int = 0, val needs: Int = 0, val states: Int = 0, val items: Int = 0,
    val dayItems: Int? = null, val deeds: Int? = null, val deedItems: Int? = null,
)

@Serializable
data class SunanDomain(val id: Int, val title: String, val description: String? = null, val needIds: List<Int> = emptyList())

@Serializable
data class SunanNeed(
    val id: Int,
    val domainId: Int,
    val title: String,
    val short: String? = null,
    /** "do" «ما تعمله» | "avoid" «ما تتجنّبه» */
    val kind: String = "do",
    val counterpartNeedId: Int? = null,
    val stateIds: List<Int> = emptyList(),
    val counts: SunanNeedCounts = SunanNeedCounts(),
) {
    val avoid: Boolean get() = kind == "avoid"
}

@Serializable
data class SunanNeedCounts(val items: Int = 0)

@Serializable
data class SunanState(
    val id: Int,
    val needId: Int,
    val title: String,
    val summary: String? = null,
    val keywords: List<String> = emptyList(),
    val remedy: SunanRemedy? = null,
    /** Representatives in sheet order (the reader guide). */
    val itemIds: List<String> = emptyList(),
    val counts: SunanStateCounts = SunanStateCounts(),
    /** File of the chunk holding this state's items, e.g. "need-12-2.json". */
    val chunk: String = "",
) {
    /** The sunan a reader finds listed in the state: its cards («بمعناها» members are read inside their card). */
    val cards: Int get() = itemIds.size
}

@Serializable
data class SunanRemedy(val needId: Int, val stateId: Int? = null)

@Serializable
data class SunanStateCounts(val items: Int = 0)

@Serializable
data class SunanStar(val id: String, val fp: String, val stateId: Int, val easy: String = "")

@Serializable
data class MacroSunnah(
    val id: Int,
    val title: String,
    val cause: String? = null,
    val result: String? = null,
    val domain: String = "",
    val needIds: List<Int> = emptyList(),
    val verses: List<MacroVerse> = emptyList(),
    val hadithRefs: List<String> = emptyList(),
    val hadithText: String? = null,
    val note: String? = null,
)

/** `[surah, ayah, text]`. */
@Serializable(with = MacroVerseSerializer::class)
data class MacroVerse(val s: Int, val a: Int, val text: String)

@Serializable
data class OpposingPair(
    val id: Int,
    val positive: String,
    val positiveRef: String? = null,
    val negative: String,
    val negativeRef: String? = null,
)

@Serializable
data class MethodBlock(val t: String, val h: Boolean? = null)

@Serializable
data class SunanChunkRef(val file: String, val needId: Int = 0, val stateIds: List<Int> = emptyList())

@Serializable
data class SunanExtras(val day: SunanFileRef? = null, val deeds: SunanFileRef? = null)

@Serializable
data class SunanFileRef(val file: String)

// MARK: - SUNAN: item chunks (sunan/need-NN[-p].json)

@Serializable
data class SunanChunk(val needId: Int = 0, val items: List<SunnahItem> = emptyList())

@Serializable
data class SunnahItem(
    val id: String,
    /** Stable fingerprint across versions (the website's /sunan/item/<fp>). */
    val fp: String,
    val stateId: Int,
    /** «السبب ← النتيجة». */
    val easy: String = "",
    val ijtihad: Boolean? = null,
    val ijtihadWhy: List<String>? = null,
    val star: Boolean? = null,
    val apply: SunnahApply? = null,
    /** Members of a «بمعناها» group: the representative's id. */
    val repOf: String? = null,
    /** Representatives: member ids in sheet order. */
    val similar: List<String>? = null,
    val otherNeedIds: List<Int>? = null,
    val ref: String = "",
    val srcLabel: String? = null,
    val quran: SunnahQuran? = null,
    /** «النص كاملاً» with cause / result runs. */
    val text: List<SunanSeg>? = null,
    val grade: String? = null,
    val narrator: String? = null,
    val muhaddith: String? = null,
    val takhrij: String? = null,
    val bab: String? = null,
    val dorar: String? = null,
    val merged: Int? = null,
    val otherRefs: List<String>? = null,
) {
    val isStar: Boolean get() = star == true
    val isIjtihad: Boolean get() = ijtihad == true
}

/** «طريقة التطبيق»: k = say «قل» | time «الوقت» | count «العدد» | read «اقرأ». */
@Serializable
data class SunnahApply(val k: String, val t: String)

@Serializable
data class SunnahQuran(
    val s: Int,
    val from: Int,
    val to: Int,
    /** "ayah (n) ayah (n)…" verbatim. */
    val text: String,
    /** [start, end, 1 | 2] in UTF-16 code units of `text`, end exclusive. */
    val hl: List<List<Int>> = emptyList(),
)

/** `string | [text, 1 = cause | 2 = result]`. */
@Serializable(with = SunanSegSerializer::class)
sealed class SunanSeg {
    data class Plain(val text: String) : SunanSeg()
    data class Run(val text: String, val kind: Int) : SunanSeg()
}

// MARK: - SUNAN: «برنامج اليوم والليلة» (sunan/day.json)

@Serializable
data class SunanDayFile(val periods: List<SunanDayPeriod> = emptyList())

@Serializable
data class SunanDayPeriod(val id: Int, val title: String, val times: List<SunanDayTime> = emptyList())

@Serializable
data class SunanDayTime(val id: Int, val slug: String = "", val title: String, val items: List<SunanDayItem> = emptyList())

@Serializable
data class SunanDayItem(
    val itemId: String,
    val fp: String,
    val stateId: Int,
    val star: Boolean? = null,
    val todo: String = "",
    val fruit: String? = null,
    val apply: SunnahApply? = null,
    val grade: String? = null,
    val srcLabel: String? = null,
    val needIds: List<Int>? = null,
)

// MARK: - SUNAN: «ماذا يجلب هذا العمل؟» (sunan/deeds.json)

@Serializable
data class SunanDeedsFile(val deeds: List<SunanDeed> = emptyList())

@Serializable
data class SunanDeed(
    val id: Int,
    val slug: String = "",
    val title: String,
    /** "good" «عمل صالح» | "sin" «ذنب» */
    val kind: String = "good",
    val fruitsCount: Int = 0,
    val needsCount: Int = 0,
    val highlights: String? = null,
    val category: String? = null,
    val items: List<SunanDeedItem> = emptyList(),
) {
    val sin: Boolean get() = kind == "sin"
}

@Serializable
data class SunanDeedItem(
    val itemId: String,
    val fp: String,
    val stateId: Int,
    val needId: Int = 0,
    val fruit: String = "",
    val easy: String = "",
    val ijtihad: Boolean? = null,
    val grade: String? = null,
    val srcLabel: String? = null,
)

// MARK: - QAWL: index (qawl/index.json) and chunks (qawl/part-NN.json)

@Serializable
data class QawlIndex(
    val version: String,
    val generatedAt: String? = null,
    val stats: QawlStats = QawlStats(),
    val cats: List<QawlCat> = emptyList(),
    val states: List<QawlState> = emptyList(),
    /** Chunk files: whole states in sheet order (a large state may span several files). */
    val chunks: List<QawlChunkRef> = emptyList(),
    /** «دليل القارئ» lines as written (the first two are the workbook's title and subtitle). */
    val guide: List<String> = emptyList(),
)

@Serializable
data class QawlStats(
    val cats: Int = 0, val states: Int = 0, val items: Int = 0, val cards: Int = 0,
    val quranCards: Int = 0, val sunnahCards: Int = 0,
)

@Serializable
data class QawlCat(val id: Int, val title: String, val stateIds: List<Int> = emptyList())

@Serializable
data class QawlState(
    val id: Int,
    val catId: Int,
    val title: String,
    val counts: QawlStateCounts = QawlStateCounts(),
    /** Visible cards (representatives) in sheet order, Quran first. */
    val itemIds: List<String> = emptyList(),
    /** Chunk file(s) holding the state's items. */
    val chunks: List<String> = emptyList(),
)

@Serializable
data class QawlStateCounts(val items: Int = 0, val cards: Int = 0, val quran: Int = 0, val sunnah: Int = 0)

@Serializable
data class QawlChunkRef(val file: String, val bytes: Long, val sha256: String, val stateIds: List<Int> = emptyList())

@Serializable
data class QawlChunk(val version: String = "", val stateIds: List<Int> = emptyList(), val items: List<QawlItem> = emptyList())

/** «النص كاملاً»: plain text, or `[text, 1]` for the saying itself (red in the workbook). */
@Serializable(with = QawlSegSerializer::class)
sealed class QawlSeg {
    abstract val text: String
    data class Plain(override val text: String) : QawlSeg()
    data class Saying(override val text: String) : QawlSeg()
}

@Serializable
data class QawlItem(
    /** "<stateId>-<م>" (unique inside a version) */
    val id: String,
    /** Stable across versions. */
    val fp: String,
    val stateId: Int,
    val m: Int = 0,
    /** "quran" | "sunnah" */
    val src: String = "sunnah",
    /** «نوع الإرشاد» */
    val kind: String? = null,
    /** «القول» */
    val say: String = "",
    /** «متى يُقال» */
    val `when`: String? = null,
    /** «الثمرة (إن ذُكرت)» */
    val fruit: String? = null,
    /** «لماذا يُقال» */
    val why: String? = null,
    val text: List<QawlSeg>? = null,
    val ref: String? = null,
    val by: String? = null,
    val grade: String? = null,
    val dalala: String? = null,
    val review: String? = null,
    val link: String? = null,
    /** Member of a «بمعناه» group: the representative's id. */
    val repOf: String? = null,
    /** Representative: member ids in sheet order. */
    val similar: List<String>? = null,
) {
    val isQuran: Boolean get() = src == "quran"
}

// MARK: - serializers for the array-shaped values

private fun Decoder.element(): JsonElement =
    (this as? JsonDecoder)?.decodeJsonElement() ?: throw SerializationException("JSON only")

object MacroVerseSerializer : KSerializer<MacroVerse> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("MacroVerse")
    override fun deserialize(decoder: Decoder): MacroVerse {
        val a = decoder.element() as JsonArray
        return MacroVerse(a[0].jsonPrimitive.int, a[1].jsonPrimitive.int, a[2].jsonPrimitive.content)
    }
    override fun serialize(encoder: Encoder, value: MacroVerse) = throw SerializationException("decode only")
}

object SunanSegSerializer : KSerializer<SunanSeg> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("SunanSeg")
    override fun deserialize(decoder: Decoder): SunanSeg = when (val e = decoder.element()) {
        is JsonPrimitive -> SunanSeg.Plain(e.content)
        is JsonArray -> SunanSeg.Run(e[0].jsonPrimitive.content, e[1].jsonPrimitive.int)
        else -> throw SerializationException("bad segment")
    }
    override fun serialize(encoder: Encoder, value: SunanSeg) = throw SerializationException("decode only")
}

object QawlSegSerializer : KSerializer<QawlSeg> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("QawlSeg")
    override fun deserialize(decoder: Decoder): QawlSeg = when (val e = decoder.element()) {
        is JsonPrimitive -> QawlSeg.Plain(e.content)
        is JsonArray -> QawlSeg.Saying(e[0].jsonPrimitive.content)
        else -> throw SerializationException("bad segment")
    }
    override fun serialize(encoder: Encoder, value: QawlSeg) = throw SerializationException("decode only")
}
