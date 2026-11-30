package com.pharmjeed.ilmminalkitab.packs

import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.net.Site
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File

enum class QawlError(val message: String, val canRetry: Boolean) {
    Network("تعذّر تنزيل الأقوال. تحقّق من اتصالك بالإنترنت ثم حاول مرة أخرى.", true),
    NotPublished("لم تُنشر الأقوال بعد.", false),
    TooNew("في المنصة نسخة أحدث من الأقوال تحتاج إصدارًا أحدث من التطبيق.", false),
    Invalid("وصل ملفٌ غير مطابق، فلم يُعتمد. حاول مرة أخرى.", true),
    UnknownState("لم نجد هذه الصفحة في النسخة الحالية من الأقوال.", false),
    UnknownItem("لم نجد هذه الصفحة في النسخة الحالية من الأقوال.", false),
}

class QawlException(val kind: QawlError) : Exception(kind.message)

/** The decoded index with its lookups. */
class QawlIndexData(val index: QawlIndex) {
    private val catsById = index.cats.associateBy { it.id }
    private val statesById = index.states.associateBy { it.id }
    private val refsByFile = index.chunks.associateBy { it.file }

    val cats: List<QawlCat> get() = index.cats
    fun cat(id: Int): QawlCat? = catsById[id]
    fun state(id: Int): QawlState? = statesById[id]
    fun states(of: QawlCat): List<QawlState> = of.stateIds.mapNotNull { statesById[it] }
    fun chunkRef(file: String): QawlChunkRef? = refsByFile[file]
}

/** A state's sayings: the visible cards in sheet order and every row of the state (members included). */
class QawlStateData(
    val state: QawlState,
    val cards: List<QawlItem>,
    val byId: Map<String, QawlItem>,
    val byFp: Map<String, QawlItem>,
)

/** The website's saying page data (lib/qawl/site.ts getQawlItem). */
class QawlSayingData(
    val item: QawlItem,
    val state: QawlState,
    /** For a member: its representative. */
    val rep: QawlItem?,
    /** For a representative: its members in sheet order. */
    val members: List<QawlItem>,
)

/**
 * «ماذا أقول؟» content, downloaded on demand (the section is ~19 MB, so it is not bundled and not part of [PackSync]):
 * - the index (~90 KB) when the section is first opened in a launch: the manifest is asked once per launch; a newer
 *   version replaces the saved one (and its downloaded parts), a failure falls back to the saved index if there is one;
 * - each part file (≤ ~0.8 MB) the first time a state that lives in it is opened.
 * Files are kept in filesDir/packs/qawl/<version>/ and every file is checked against its size and sha256.
 */
object QawlStore {
    private const val SECTION = "qawl"
    private const val SAVED_KEY = "qawl.version"

    private val root: File get() = File(PackStore.downloadsRoot, SECTION)
    private fun dir(version: String) = File(root, version)

    private val mutex = Mutex()
    private var indexData: QawlIndexData? = null
    private val partMutex = Mutex()
    private val parts = HashMap<String, List<QawlItem>>()

    @Serializable
    private class ManifestQ(val schema: Int = 1, val sections: SectionsQ = SectionsQ())

    @Serializable
    private class SectionsQ(val qawl: SectionManifest? = null)

    /** «حاول مرة أخرى» asks again. */
    fun forget() { synchronized(this) { indexData = null } }

    suspend fun index(): QawlIndexData {
        synchronized(this) { indexData }?.let { return it }
        return mutex.withLock {
            synchronized(this) { indexData }?.let { return@withLock it }
            val loaded = withContext(Dispatchers.IO) { loadIndex() }
            synchronized(this) { indexData = loaded }
            loaded
        }
    }

    /** The saved index (when it decodes and matches its folder), else null. */
    private fun savedIndex(): QawlIndex? {
        val v = Prefs.string(SAVED_KEY) ?: return null
        if (!PackDownloader.isSafeName(v)) return null
        val ix = runCatching { PackJson.decodeFromString(QawlIndex.serializer(), File(dir(v), "index.json").readText()) }.getOrNull()
        return ix?.takeIf { it.version == v }
    }

    private suspend fun loadIndex(): QawlIndexData {
        val saved = savedIndex()
        try {
            val m = fetchManifest()
            if (m.schema > SUPPORTED_SCHEMA) {
                if (saved != null) return QawlIndexData(saved)
                throw QawlException(QawlError.TooNew)
            }
            if (saved != null && saved.version == m.version) return QawlIndexData(saved)
            val fresh = downloadIndex(m)
            Prefs.putString(SAVED_KEY, fresh.version)
            deleteVersions(fresh.version)
            return QawlIndexData(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (saved != null) return QawlIndexData(saved) // offline: the saved version as it is
            throw (e as? QawlException) ?: QawlException(QawlError.Network)
        }
    }

    private fun fetchManifest(): SectionManifest {
        val text = try {
            Http.get(Site.url("/api/app/v1/manifest")) { code, body ->
                if (code == 404) throw QawlException(QawlError.NotPublished)
                if (code != 200) throw QawlException(QawlError.Network)
                body()
            }
        } catch (e: QawlException) {
            throw e
        } catch (e: Exception) {
            throw QawlException(QawlError.Network)
        }
        val m = try {
            PackJson.decodeFromString(ManifestQ.serializer(), text)
        } catch (e: Exception) {
            throw QawlException(QawlError.Invalid)
        }
        return m.sections.qawl ?: throw QawlException(QawlError.NotPublished)
    }

    private fun downloadIndex(m: SectionManifest): QawlIndex {
        val names = m.files.map { it.file }
        val ref = m.files.firstOrNull { it.file == "index.json" }
        if (!PackDownloader.isSafeName(m.version) || !m.version.startsWith("$SECTION-") ||
            !names.all { PackDownloader.isSafeName(it) && it.endsWith(".json") } || ref == null
        ) throw QawlException(QawlError.Invalid)
        val dest = dir(m.version)
        dest.mkdirs()
        val file = fetch(m.version, ref.file, ref.bytes, ref.sha256, dest)
        val ix = try {
            PackJson.decodeFromString(QawlIndex.serializer(), file.readText())
        } catch (e: Exception) {
            file.delete(); throw QawlException(QawlError.Invalid)
        }
        val listed = names.toSet()
        if (ix.version != m.version || ix.cats.isEmpty() || !ix.chunks.all { it.file in listed && PackDownloader.isSafeName(it.file) }) {
            file.delete(); throw QawlException(QawlError.Invalid)
        }
        return ix
    }

    /** GET /api/app/v1/packs/qawl/<version>/<file> (exact URL), size + sha256 checked, then kept in [into]. */
    private fun fetch(version: String, file: String, bytes: Long, sha256: String, into: File): File {
        into.mkdirs()
        val tmp = File(into, "$file.part")
        try {
            Http.download(Site.url("/api/app/v1/packs/$SECTION/$version/$file"), tmp) { code ->
                if (code == 404) throw QawlException(QawlError.NotPublished)
                if (code != 200) throw QawlException(QawlError.Network)
            }
        } catch (e: QawlException) {
            tmp.delete(); throw e
        } catch (e: Exception) {
            tmp.delete(); throw QawlException(QawlError.Network)
        }
        if (tmp.length() != bytes || PackDownloader.sha256Hex(tmp) != sha256.lowercase()) {
            tmp.delete(); throw QawlException(QawlError.Invalid)
        }
        val dest = File(into, file)
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) { tmp.delete(); throw QawlException(QawlError.Invalid) }
        return dest
    }

    private fun deleteVersions(keeping: String) {
        root.listFiles()?.forEach { if (it.name != keeping) it.deleteRecursively() }
    }

    // parts

    private suspend fun part(file: String, ix: QawlIndexData): List<QawlItem> {
        synchronized(parts) { parts[file] }?.let { return it }
        val ref = ix.chunkRef(file) ?: throw QawlException(QawlError.Invalid)
        val version = ix.index.version
        return partMutex.withLock {
            synchronized(parts) { parts[file] }?.let { return@withLock it }
            val items = withContext(Dispatchers.IO) {
                val local = File(dir(version), file)
                val cached = runCatching { PackJson.decodeFromString(QawlChunk.serializer(), local.readText()) }.getOrNull()
                if (cached != null && cached.version == version) return@withContext cached.items
                val f = fetch(version, file, ref.bytes, ref.sha256, dir(version))
                val chunk = try {
                    PackJson.decodeFromString(QawlChunk.serializer(), f.readText())
                } catch (e: Exception) {
                    f.delete(); throw QawlException(QawlError.Invalid)
                }
                if (chunk.version != version) { f.delete(); throw QawlException(QawlError.Invalid) }
                chunk.items
            }
            synchronized(parts) { parts[file] = items }
            items
        }
    }

    /** Every row of a state, from its part file(s), downloaded when missing. */
    suspend fun stateData(stateId: Int): QawlStateData {
        val ix = index()
        val state = ix.state(stateId) ?: throw QawlException(QawlError.UnknownState)
        val rows = ArrayList<QawlItem>()
        try {
            for (f in state.chunks) rows += part(f, ix).filter { it.stateId == stateId }
        } catch (e: QawlException) {
            if (e.kind == QawlError.NotPublished) { forget(); throw QawlException(QawlError.Network) }
            throw e
        }
        val byId = rows.associateBy { it.id }
        val byFp = rows.associateBy { it.fp }
        return QawlStateData(state, state.itemIds.mapNotNull { byId[it] }, byId, byFp)
    }

    suspend fun saying(fp: String, stateId: Int): QawlSayingData {
        val d = stateData(stateId)
        val item = d.byFp[fp] ?: throw QawlException(QawlError.UnknownItem)
        val rep = item.repOf?.let { d.byId[it] }
        val members = (item.similar ?: emptyList()).mapNotNull { d.byId[it] }
        return QawlSayingData(item, d.state, rep, members)
    }
}
