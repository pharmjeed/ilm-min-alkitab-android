package com.pharmjeed.ilmminalkitab.packs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.ilmminalkitab.IlmApplication
import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.net.Site
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class PackSyncError { Network, NotPublished, Mismatch, Invalid }

class PackSyncException(val kind: PackSyncError) : Exception(kind.name)

sealed interface SyncPhase {
    data object Idle : SyncPhase
    data object Checking : SyncPhase
    data class Downloading(val percent: Int) : SyncPhase
    data class Done(val message: String) : SyncPhase
    data class Failed(val message: String) : SyncPhase

    val busy: Boolean get() = this is Checking || this is Downloading
}

/** Wording of «المزيد» → «المحتوى». */
object SyncText {
    fun title(s: PackSection) = when (s) {
        PackSection.Names -> "كنز الأسماء الحسنى"
        PackSection.Sunan -> "سر علم السنن والأسباب"
        PackSection.Qawl -> "ماذا أقول؟"
    }
    const val upToDate = "لديك أحدث نسخة من المحتوى."
    const val tooNew = "في المنصة نسخة أحدث تحتاج إصدارًا أحدث من التطبيق."
    fun updated(s: List<PackSection>) = "تم التحديث: " + s.joinToString(" و") { "«${title(it)}»" }
    fun failure(e: PackSyncError) = when (e) {
        PackSyncError.Network -> "تعذّر الاتصال بالمنصة. تحقّق من الإنترنت ثم حاول مرة أخرى؛ وبقي المحتوى الحالي كما هو."
        PackSyncError.NotPublished -> "لا توجد تحديثات منشورة بعد."
        PackSyncError.Mismatch -> "وصل ملفٌ غير مطابق، فلم يُعتمد التحديث وبقي المحتوى الحالي كما هو."
        PackSyncError.Invalid -> "تعذّر قراءة التحديث، فبقي المحتوى الحالي كما هو."
    }
}

/**
 * A section is downloaded completely into a temporary folder, every file checked (size + sha256), the index decoded,
 * and only then moved into filesDir/packs/<section>/<version>/ in one step. Any failure leaves nothing behind.
 */
object PackDownloader {
    private val allowed: Set<Char> = (('a'..'z') + ('A'..'Z') + ('0'..'9') + listOf('.', '-', '_')).toSet()

    fun isSafeName(s: String): Boolean = s.isNotEmpty() && s.length <= 80 && !s.startsWith(".") && s.all { it in allowed }

    /** GET /api/app/v1/manifest — the exact URL (the server redirects any query string). */
    suspend fun fetchManifest(): AppManifest = withContext(Dispatchers.IO) {
        val body = try {
            Http.get(Site.url("/api/app/v1/manifest")) { code, text ->
                if (code == 404) throw PackSyncException(PackSyncError.NotPublished)
                if (code != 200) throw PackSyncException(PackSyncError.Network)
                text()
            }
        } catch (e: PackSyncException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PackSyncException(PackSyncError.Network)
        }
        try {
            PackJson.decodeFromString(AppManifest.serializer(), body)
        } catch (e: Exception) {
            throw PackSyncException(PackSyncError.Invalid)
        }
    }

    fun sha256Hex(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** GET /api/app/v1/packs/<section>/<version>/<file> (exact URL), then size + sha256 before it is kept. */
    suspend fun fetchFile(section: String, version: String, f: PackFileRef, into: File): Long = withContext(Dispatchers.IO) {
        val dest = File(into, f.file)
        try {
            Http.download(Site.url("/api/app/v1/packs/$section/$version/${f.file}"), dest) { code ->
                if (code == 404) throw PackSyncException(PackSyncError.NotPublished)
                if (code != 200) throw PackSyncException(PackSyncError.Network)
            }
        } catch (e: PackSyncException) {
            dest.delete(); throw e
        } catch (e: CancellationException) {
            dest.delete(); throw e
        } catch (e: Exception) {
            dest.delete(); throw PackSyncException(PackSyncError.Network)
        }
        if (dest.length() != f.bytes || sha256Hex(dest) != f.sha256.lowercase()) {
            dest.delete()
            throw PackSyncException(PackSyncError.Mismatch)
        }
        f.bytes
    }

    /** Downloads, verifies and installs one bundled section version. [progress] gets the bytes done so far. */
    suspend fun download(s: PackSection, m: SectionManifest, progress: (Long) -> Unit) {
        val names = m.files.map { it.file }
        if (!isSafeName(m.version) || !m.version.startsWith(s.raw + "-") || names.firstOrNull() != "index.json" ||
            names.toSet().size != names.size || !names.all { isSafeName(it) && it.endsWith(".json") }
        ) throw PackSyncException(PackSyncError.Invalid)
        val tmp = File(IlmApplication.context.cacheDir, "packsync-${UUID.randomUUID()}")
        tmp.mkdirs()
        try {
            val done = AtomicLong(0)
            val gate = Semaphore(4)
            coroutineScope {
                m.files.map { f ->
                    async { gate.withPermit { val n = fetchFile(s.raw, m.version, f, tmp); progress(done.addAndGet(n)) } }
                }.awaitAll()
            }
            verifyIndex(s, m.version, names.toSet(), tmp)
            val dest = PackStore.versionDirectory(s, m.version)
            dest.parentFile?.mkdirs()
            if (dest.exists()) dest.deleteRecursively()
            if (!tmp.renameTo(dest)) {
                tmp.copyRecursively(dest, overwrite = true)
            }
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** The new index must decode with this app's models, carry the manifest's version, and list only downloaded files. */
    private fun verifyIndex(s: PackSection, version: String, files: Set<String>, dir: File) {
        val ok = try {
            val text = File(dir, "index.json").readText()
            when (s) {
                PackSection.Names -> {
                    val ix = PackJson.decodeFromString(NamesIndex.serializer(), text)
                    ix.version == version && ix.names.isNotEmpty() && ix.chunks.all { it.file in files }
                }
                PackSection.Sunan -> {
                    val ix = PackJson.decodeFromString(SunanIndex.serializer(), text)
                    val needed = ix.chunks.map { it.file } + listOfNotNull(ix.extras?.day?.file, ix.extras?.deeds?.file)
                    ix.version == version && ix.domains.isNotEmpty() && needed.all { it in files }
                }
                PackSection.Qawl -> false
            }
        } catch (e: Exception) {
            throw PackSyncException(PackSyncError.Invalid)
        }
        if (!ok) throw PackSyncException(PackSyncError.Invalid)
    }
}

/**
 * Content updates from the platform: silently after the first frame of a launch (and when the app returns after half
 * a day), or from «المزيد» → «تحقّق من التحديث» with progress and an Arabic result.
 * A downloaded version replaces the current one right away when none of its section's pages is open ([sectionOpen]);
 * otherwise it waits until they close (or the next launch). From «المزيد» it is applied at once ([leaveSection] goes out first).
 */
object PackSync {
    var phase by mutableStateOf<SyncPhase>(SyncPhase.Idle)
        private set

    /** Bumped each time a downloaded version becomes active — screens showing counts or versions observe it. */
    var contentVersion by mutableIntStateOf(0)
        private set

    var lastCheck by mutableStateOf(Prefs.long("packs.lastCheck", 0L))
        private set

    /** Set by the navigation host: is a page of the section open right now? */
    var sectionOpen: (PackSection) -> Boolean = { false }

    /** Set by the navigation host: go back out of the section's pages. */
    var leaveSection: (PackSection) -> Unit = {}

    /** Called after names content changed (reminders are rescheduled). */
    var onNamesActivated: () -> Unit = {}

    private var running = false
    private var checkedThisLaunch = false
    private val syncLock = Any()

    /** Launch (after the first frame) and returning to the app: silent; at most every 12 hours after the launch check. */
    suspend fun autoCheck() {
        if (checkedThisLaunch && lastCheck > 0 && System.currentTimeMillis() - lastCheck < 12 * 3600_000L) return
        checkedThisLaunch = true
        check(userInitiated = false)
    }

    suspend fun check(userInitiated: Boolean) {
        synchronized(syncLock) { if (running) return; running = true }
        try {
            if (userInitiated) phase = SyncPhase.Checking
            try {
                val manifest = PackDownloader.fetchManifest()
                lastCheck = System.currentTimeMillis()
                Prefs.putLong("packs.lastCheck", lastCheck)
                val todo = ArrayList<Pair<PackSection, SectionManifest>>()
                var tooNew = false
                for (s in PackSection.bundled) {
                    val m = manifest.section(s) ?: continue
                    if (m.schema > SUPPORTED_SCHEMA) { tooNew = true; continue }
                    if (m.version == (PackStore.readyVersion(s) ?: PackStore.currentVersion(s))) continue
                    todo.add(s to m)
                }
                val total = maxOf(1L, todo.sumOf { it.second.totalBytes })
                var base = 0L
                if (userInitiated && todo.isNotEmpty()) phase = SyncPhase.Downloading(0)
                for ((s, m) in todo) {
                    val start = base
                    PackDownloader.download(s, m) { done ->
                        val p = minOf(99, ((start + done) * 100 / total).toInt())
                        if (phase is SyncPhase.Downloading) phase = SyncPhase.Downloading(p)
                    }
                    base += m.totalBytes
                    PackStore.setReady(s, m.version)
                }
                val applied = activateReady(force = userInitiated)
                phase = if (userInitiated) {
                    if (applied.isNotEmpty()) SyncPhase.Done(SyncText.updated(applied))
                    else SyncPhase.Done(if (tooNew) SyncText.tooNew else SyncText.upToDate)
                } else SyncPhase.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                activateReady(force = userInitiated) // a section finished before the failure is still good
                phase = if (userInitiated) SyncPhase.Failed(SyncText.failure((e as? PackSyncException)?.kind ?: PackSyncError.Network)) else SyncPhase.Idle
            }
        } finally {
            synchronized(syncLock) { running = false }
        }
    }

    /** Makes waiting versions active. Without [force], a section whose pages are open keeps waiting. */
    fun activateReady(force: Boolean): List<PackSection> {
        val applied = ArrayList<PackSection>()
        for (s in PackSection.bundled) {
            val v = PackStore.readyVersion(s) ?: continue
            if (sectionOpen(s)) {
                if (!force) continue
                leaveSection(s)
            }
            PackStore.setActive(s, v)
            applied.add(s)
        }
        if (applied.isEmpty()) return emptyList()
        for (s in applied) when (s) {
            PackSection.Names -> { Content.reloadNames(); NameDetails.reset() }
            PackSection.Sunan -> { Content.reloadSunan(); SunanStore.reset() }
            PackSection.Qawl -> {}
        }
        for (s in applied) PackStore.deleteDownloads(s, setOfNotNull(PackStore.activeVersion(s)))
        contentVersion++
        if (PackSection.Names in applied) onNamesActivated()
        return applied
    }

    /** Applies a waiting version once the pages that kept it waiting are closed. */
    fun activateWaiting() { activateReady(force = false) }
}
