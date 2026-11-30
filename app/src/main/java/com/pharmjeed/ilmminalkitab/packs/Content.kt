package com.pharmjeed.ilmminalkitab.packs

import com.pharmjeed.ilmminalkitab.util.Arabic
import com.pharmjeed.ilmminalkitab.util.Today
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The current repositories (replaced, never mutated, when a downloaded version becomes active). */
object Content {
    @Volatile private var names: NamesRepo? = null
    @Volatile private var sunan: SunanRepo? = null

    val namesRepo: NamesRepo
        get() = names ?: synchronized(this) { names ?: NamesRepo().also { names = it } }

    val sunanRepo: SunanRepo
        get() = sunan ?: synchronized(this) { sunan ?: SunanRepo().also { sunan = it } }

    fun reloadNames() { synchronized(this) { names = NamesRepo() } }
    fun reloadSunan() { synchronized(this) { sunan = SunanRepo() } }

    /** Decodes both indexes off the main thread so the first screen does not wait. */
    fun warm() {
        Thread { runCatching { namesRepo; sunanRepo } }.start()
    }
}

// MARK: - names

/** Read-side of the names pack: the index with lookups (small) and the detail chunks ([NameDetails]). */
class NamesRepo {
    val index: NamesIndex? = runCatching { PackStore.load(NamesIndex.serializer(), PackSection.Names, "index.json") }.getOrNull()
    private val cardsById = (index?.names ?: emptyList()).associateBy { it.id }
    private val doorsById = (index?.doors ?: emptyList()).associateBy { it.id }
    private val situationsById = (index?.situations ?: emptyList()).associateBy { it.id }
    private val situationsBySlug: Map<String, Situation> = run {
        val doorSlug = (index?.doors ?: emptyList()).associate { it.id to it.slug }
        (index?.situations ?: emptyList()).associateBy { "${doorSlug[it.doorId] ?: ""}|${it.slug}" }
    }

    val names: List<NameCard> get() = index?.names ?: emptyList()
    val doors: List<Door> get() = index?.doors ?: emptyList()
    val inner: List<InnerType> get() = index?.inner ?: emptyList()

    fun card(id: Int): NameCard? = cardsById[id]
    fun door(id: Int): Door? = doorsById[id]
    fun situation(id: Int): Situation? = situationsById[id]
    fun situations(of: Door): List<Situation> = of.situationIds.mapNotNull { situationsById[it] }

    /** «اسأل عن موقفك» answers carry the platform slugs (general_slug / sub_slug). */
    fun situation(doorSlug: String, subSlug: String): Situation? = situationsBySlug["$doorSlug|$subSlug"]

    /** The inner type a situation belongs to on «ما بأنفسهم» (for the mark's link). */
    fun innerType(label: String?): InnerType? = if (label == null) null else inner.firstOrNull { it.label == label }

    /** «اسم اليوم» — same rule as the website (lib/content/daily.ts pickNameOfDay). */
    fun nameOfDay(epochMs: Long = System.currentTimeMillis()): NameCard? {
        val ix = index ?: return null
        val all = ix.names
        if (all.isEmpty()) return null
        if (ix.nameOfDay.mode == "fixed" && ix.nameOfDay.fixedId != null) {
            return all.firstOrNull { it.id == ix.nameOfDay.fixedId } ?: all[0]
        }
        return all[Today.nameIndex(ix.nameOfDay.mode, null, all.size, epochMs).coerceIn(0, all.size - 1)]
    }
}

class NamesPackException(val id: Int) : Exception("unknown name $id")

/** Name details live in chunk files (chunk-01 is «الله» alone, 2.7 MB): decoded once per chunk, off the main thread. */
object NameDetails {
    private val mutex = Mutex()
    private val chunks = HashMap<String, Map<Int, NameDetail>>()

    /** A new version became active: chunk files keep their names across versions, so forget what was decoded. */
    fun reset() { synchronized(chunks) { chunks.clear() } }

    suspend fun detail(id: Int): NameDetail {
        val ref = Content.namesRepo.index?.chunks?.firstOrNull { id in it.ids } ?: throw NamesPackException(id)
        val map = mutex.withLock {
            synchronized(chunks) { chunks[ref.file] } ?: withContext(Dispatchers.Default) {
                PackStore.load(NamesChunk.serializer(), PackSection.Names, ref.file).names.associateBy { it.id }
            }.also { synchronized(chunks) { chunks[ref.file] = it } }
        }
        return map[id] ?: throw NamesPackException(id)
    }
}

// MARK: - sunan

/**
 * Read-side of the sunan pack: the index with lookups and the state search, mirroring the website's
 * `lib/sunan/view.ts`. Item chunks, «برنامج اليوم والليلة» and «ماذا يجلب هذا العمل؟» are decoded by [SunanStore].
 */
class SunanRepo {
    val index: SunanIndex? = runCatching { PackStore.load(SunanIndex.serializer(), PackSection.Sunan, "index.json") }.getOrNull()
    private val domainsById = (index?.domains ?: emptyList()).associateBy { it.id }
    private val needsById = (index?.needs ?: emptyList()).associateBy { it.id }
    private val statesById = (index?.states ?: emptyList()).associateBy { it.id }
    private val starStateByFp = (index?.stars ?: emptyList()).associate { it.fp to it.stateId }

    val domains: List<SunanDomain> get() = index?.domains ?: emptyList()

    fun domain(id: Int): SunanDomain? = domainsById[id]
    fun need(id: Int): SunanNeed? = needsById[id]
    fun state(id: Int): SunanState? = statesById[id]
    fun needs(of: SunanDomain): List<SunanNeed> = of.needIds.mapNotNull { needsById[it] }
    fun states(of: SunanNeed): List<SunanState> = of.stateIds.mapNotNull { statesById[it] }

    /** The cards of a need's states (lib/sunan/view.ts needCards). */
    fun cards(of: SunanNeed): Int = of.stateIds.sumOf { statesById[it]?.cards ?: 0 }

    /** The state of a «ابدأ بهذه» item, known from the index alone. */
    fun starState(fp: String): Int? = starStateByFp[fp]

    // search (lib/sunan/view.ts searchStates)

    private class Hay(val title: String, val need: String, val keywords: String, val summary: String)

    private val hay: Map<Int, Hay> by lazy {
        (index?.states ?: emptyList()).associate { s ->
            s.id to Hay(
                Arabic.normalize(s.title),
                Arabic.normalize(needsById[s.needId]?.title ?: ""),
                Arabic.normalize(s.keywords.joinToString(" ")),
                Arabic.normalize(s.summary ?: ""),
            )
        }
    }

    class StateHit(val state: SunanState, val need: SunanNeed, val score: Int)

    /**
     * States whose title, need title, «كلمات البحث» or «الخلاصة» contain every word of the query;
     * ranked title > keywords > need title > summary (+5 for the whole phrase in the title), then sheet order.
     */
    fun search(q: String, limit: Int = 60): List<StateHit> {
        val words = searchWords(q)
        if (words.isEmpty()) return emptyList()
        val phrase = words.joinToString(" ")
        val hits = ArrayList<StateHit>()
        for (state in index?.states ?: emptyList()) {
            val h = hay[state.id] ?: continue
            var score = 0
            var all = true
            for (w in words) {
                val s = if (w in h.title) 4 else if (w in h.keywords) 3 else if (w in h.need) 2 else if (w in h.summary) 1 else 0
                if (s == 0) { all = false; break }
                score += s
            }
            if (!all) continue
            if (words.size > 1 && phrase in h.title) score += 5
            needsById[state.needId]?.let { hits.add(StateHit(state, it, score)) }
        }
        hits.sortWith(compareByDescending<StateHit> { it.score }.thenBy { it.state.id })
        return hits.take(limit)
    }

    companion object {
        /** Query → normalized words (anything not a letter, digit or space becomes a space; words under two letters dropped). */
        fun searchWords(q: String): List<String> {
            val cleaned = StringBuilder()
            for (c in q) {
                if (c.isLetterOrDigit()) cleaned.append(c) else cleaned.append(if (Arabic.isSpace(c)) c else ' ')
            }
            return Arabic.normalize(cleaned.toString()).split(' ').filter { it.length >= 2 }
        }
    }
}

/** One decoded chunk with its lookups. */
class SunanChunkData(val items: List<SunnahItem>) {
    val byId: Map<String, SunnahItem> = items.associateBy { it.id }
    val byFp: Map<String, SunnahItem> = items.associateBy { it.fp }
}

/** The website's ItemView (lib/sunan/site.ts getItemByFp). */
class SunanItemView(
    val item: SunnahItem,
    val state: SunanState,
    /** For a «بمعناها» member: its representative. */
    val rep: SunnahItem?,
    /** For a representative: its members in sheet order. */
    val members: List<SunnahItem>,
)

class SunanPackException(msg: String) : Exception(msg)

/** Chunks (≤ ~0.9 MB each), day.json and deeds.json: decoded once, off the main thread, cached. */
object SunanStore {
    private val mutex = Mutex()
    private val chunks = HashMap<String, SunanChunkData>()
    private var fpMap: Map<String, String>? = null
    private var day: SunanDayFile? = null
    private var deeds: SunanDeedsFile? = null

    /** A new version became active: chunk files keep their names across versions, so forget what was decoded. */
    fun reset() {
        synchronized(this) { chunks.clear(); fpMap = null; day = null; deeds = null }
    }

    suspend fun chunk(file: String): SunanChunkData = mutex.withLock {
        synchronized(this) { chunks[file] } ?: withContext(Dispatchers.Default) {
            SunanChunkData(PackStore.load(SunanChunk.serializer(), PackSection.Sunan, file).items)
        }.also { synchronized(this) { chunks[file] = it } }
    }

    /** The state's representatives in sheet order (lib/sunan/site.ts getStateItems). */
    suspend fun stateItems(stateId: Int): List<SunnahItem> {
        val state = Content.sunanRepo.state(stateId) ?: throw SunanPackException("unknown state $stateId")
        val data = chunk(state.chunk)
        return state.itemIds.mapNotNull { id -> data.byId[id]?.takeIf { it.stateId == stateId } }
    }

    @kotlinx.serialization.Serializable
    private class FpRow(val fp: String)

    @kotlinx.serialization.Serializable
    private class FpOnly(val items: List<FpRow> = emptyList())

    /** fp → chunk file over every chunk (built lazily, once, from a minimal decode). */
    private suspend fun chunkFile(fp: String): String? {
        val ready = synchronized(this) { fpMap }
        if (ready != null) return ready[fp]
        val built = withContext(Dispatchers.Default) {
            val map = HashMap<String, String>()
            for (f in Content.sunanRepo.index?.chunks?.map { it.file } ?: emptyList()) {
                for (r in PackStore.load(FpOnly.serializer(), PackSection.Sunan, f).items) map[r.fp] = f
            }
            map
        }
        synchronized(this) { fpMap = built }
        return built[fp]
    }

    /** An item by its stable fp. [stateHint] (known from every list in the app) avoids building the fp map. */
    suspend fun item(fp: String, stateHint: Int? = null): SunanItemView {
        val repo = Content.sunanRepo
        var found: SunanChunkData? = null
        val sid = stateHint ?: repo.starState(fp)
        val st = sid?.let { repo.state(it) }
        if (st != null) {
            val d = chunk(st.chunk)
            if (d.byFp[fp] != null) found = d
        }
        if (found == null) {
            chunkFile(fp)?.let { found = chunk(it) }
        }
        val data = found ?: throw SunanPackException("unknown item $fp")
        val item = data.byFp[fp] ?: throw SunanPackException("unknown item $fp")
        val state = repo.state(item.stateId) ?: throw SunanPackException("unknown item $fp")
        val rep = item.repOf?.let { data.byId[it] }
        val members = (item.similar ?: emptyList()).mapNotNull { data.byId[it] }
        return SunanItemView(item, state, rep, members)
    }

    suspend fun day(): SunanDayFile {
        synchronized(this) { day }?.let { return it }
        val file = Content.sunanRepo.index?.extras?.day?.file ?: throw SunanPackException("no day file")
        val v = withContext(Dispatchers.Default) { PackStore.load(SunanDayFile.serializer(), PackSection.Sunan, file) }
        synchronized(this) { day = v }
        return v
    }

    suspend fun deeds(): SunanDeedsFile {
        synchronized(this) { deeds }?.let { return it }
        val file = Content.sunanRepo.index?.extras?.deeds?.file ?: throw SunanPackException("no deeds file")
        val v = withContext(Dispatchers.Default) { PackStore.load(SunanDeedsFile.serializer(), PackSection.Sunan, file) }
        synchronized(this) { deeds = v }
        return v
    }
}
