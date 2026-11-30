package com.pharmjeed.ilmminalkitab.packs

import com.pharmjeed.ilmminalkitab.IlmApplication
import com.pharmjeed.ilmminalkitab.Prefs
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import java.io.File
import java.io.InputStream

/** The content sections of the platform's pack contract. */
enum class PackSection(val raw: String) {
    Names("names"), Sunan("sunan"), Qawl("qawl");

    companion object {
        /** Sections bundled in the app and updated by [PackSync] (qawl is downloaded on demand). */
        val bundled = listOf(Names, Sunan)
    }
}

class PackMissingException(file: String) : Exception("missing pack file $file")

/**
 * Reads content packs (contract: platform `lib/app-packs/types.ts`).
 * Bundled snapshot: `assets/packs/<section>/<file>.pack`.
 * Downloaded versions ([PackSync]): filesDir/packs/<section>/<version>/<file>.json — the active one is used for the
 * WHOLE section (never mixed file by file with the bundle).
 */
object PackStore {
    private val ctx get() = IlmApplication.context

    val downloadsRoot: File get() = File(ctx.filesDir, "packs")

    fun versionDirectory(s: PackSection, version: String): File = File(downloadsRoot, "${s.raw}/$version")

    private fun key(kind: String, s: PackSection) = "packs.$kind.${s.raw}"

    /** The downloaded version in use (`packs.active.<section>`). */
    fun activeVersion(s: PackSection): String? = Prefs.string(key("active", s))

    /** A downloaded, verified version waiting to replace the active one (its pages were open when it arrived). */
    fun readyVersion(s: PackSection): String? = Prefs.string(key("ready", s))

    fun setActive(s: PackSection, version: String?) {
        Prefs.putString(key("active", s), version)
        if (version != null && readyVersion(s) == version) Prefs.putString(key("ready", s), null)
    }

    fun setReady(s: PackSection, version: String?) = Prefs.putString(key("ready", s), version)

    fun hasIndex(s: PackSection, version: String): Boolean = File(versionDirectory(s, version), "index.json").exists()

    /** The active downloaded version's folder, when it is complete. */
    fun activeDirectory(s: PackSection): File? {
        val v = activeVersion(s) ?: return null
        return if (hasIndex(s, v)) versionDirectory(s, v) else null
    }

    fun isDownloaded(s: PackSection): Boolean = activeDirectory(s) != null

    /** The version the app shows now: the active download, else the bundled snapshot. */
    fun currentVersion(s: PackSection): String? = if (isDownloaded(s)) activeVersion(s) else bundledVersion(s)

    private val bundled: Map<PackSection, String> by lazy {
        buildMap { for (s in PackSection.bundled) readBundledVersion(s)?.let { put(s, it) } }
    }

    fun bundledVersion(s: PackSection): String? = bundled[s]

    /** `"version"` is near the head of every index (`{"schema":1,"kind":…,"version":…`). */
    private fun readBundledVersion(s: PackSection): String? = runCatching {
        ctx.assets.open("packs/${s.raw}/index.pack").use { ins ->
            val buf = ByteArray(4096)
            val n = ins.read(buf)
            val head = String(buf, 0, maxOf(n, 0), Charsets.UTF_8)
            val marker = "\"version\":\""
            val at = head.indexOf(marker)
            if (at >= 0) {
                val rest = head.substring(at + marker.length)
                val end = rest.indexOf('"')
                if (end > 0) return@use rest.substring(0, end)
            }
            null
        }
    }.getOrNull() ?: runCatching {
        @Suppress("OPT_IN_USAGE")
        ctx.assets.open("packs/${s.raw}/index.pack").use { PackJson.decodeFromStream<VersionOnly>(it).version }
    }.getOrNull()

    @kotlinx.serialization.Serializable
    private class VersionOnly(val version: String)

    /** Opens a pack file: the active downloaded version when it is complete, else the bundled snapshot. */
    fun open(s: PackSection, file: String): InputStream {
        val dir = activeDirectory(s)
        if (dir != null) {
            val f = File(dir, file)
            if (f.exists()) return f.inputStream().buffered()
            throw PackMissingException(file)
        }
        val base = file.substringBeforeLast('.')
        return try {
            ctx.assets.open("packs/${s.raw}/$base.pack")
        } catch (e: java.io.IOException) {
            throw PackMissingException(file)
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun <T> load(strategy: DeserializationStrategy<T>, s: PackSection, file: String): T =
        open(s, file).use { PackJson.decodeFromStream(strategy, it) }

    /** Removes downloaded versions of a section except [keeping]. */
    fun deleteDownloads(s: PackSection, keeping: Set<String>) {
        File(downloadsRoot, s.raw).listFiles()?.forEach { if (it.name !in keeping) it.deleteRecursively() }
    }

    /**
     * Runs once at launch, before any pack is read: a version that finished downloading while its pages were open
     * becomes active now; a new app build (new bundled snapshot) drops older downloads; incomplete folders and
     * leftovers of an interrupted download are removed.
     */
    fun prepareAtLaunch() {
        for (s in PackSection.bundled) {
            val bundleKey = key("bundle", s)
            val b = bundledVersion(s)
            if (b != null && Prefs.string(bundleKey) != b) {
                setActive(s, null)
                setReady(s, null)
                Prefs.putString(bundleKey, b)
            }
            readyVersion(s)?.let { r ->
                if (hasIndex(s, r)) setActive(s, r)
                setReady(s, null)
            }
            activeVersion(s)?.let { a -> if (!hasIndex(s, a)) setActive(s, null) }
            deleteDownloads(s, setOfNotNull(activeVersion(s)))
        }
        ctx.cacheDir.listFiles()?.forEach { if (it.name.startsWith("packsync-")) it.deleteRecursively() }
    }
}
