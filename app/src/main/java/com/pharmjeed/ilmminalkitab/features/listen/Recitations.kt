package com.pharmjeed.ilmminalkitab.features.listen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.ilmminalkitab.IlmApplication
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.NameDetails
import com.pharmjeed.ilmminalkitab.packs.SunanStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * The ayat in Mishary Alafasy's voice, one file per ayah, kept on the phone once fetched — so what was heard plays again
 * without the internet, and «نزّل التلاوات» keeps them all ahead of time. The SAME sources as the iOS app: the app's own
 * compressed copy (HE-AAC 16 kbps mono) in the public repository pharmjeed/ilm-recitations served by GitHub Pages, and
 * everyayah.com's own file when it is missing.
 */
object Recitations {
    private const val BASE = "https://pharmjeed.github.io/ilm-recitations/a16/"
    private const val FALLBACK = "https://everyayah.com/data/Alafasy_64kbps/"

    val dir: File
        get() = File(IlmApplication.context.filesDir, "recitations").also { if (!it.exists()) it.mkdirs() }

    fun id(s: Int, a: Int): String = String.format(Locale.US, "%03d%03d", s, a)

    /** The compressed copy (.m4a), or the original (.mp3) fetched when the copy was missing. */
    private fun local(s: Int, a: Int, ext: String): File = File(dir, "${id(s, a)}.$ext")

    /** What is on the phone for the ayah. */
    fun stored(s: Int, a: Int): File? {
        for (ext in listOf("m4a", "mp3")) {
            val f = local(s, a, ext)
            if (f.exists() && f.length() > 0) return f
        }
        return null
    }

    fun has(s: Int, a: Int): Boolean = stored(s, a) != null

    /** The file of the ayah, fetched first when it is not on the phone yet; null without the internet. */
    suspend fun file(s: Int, a: Int): File? = withContext(Dispatchers.IO) {
        stored(s, a)
            ?: fetch("$BASE${id(s, a)}.m4a", local(s, a, "m4a"))
            ?: fetch("$FALLBACK${id(s, a)}.mp3", local(s, a, "mp3"))
    }

    private fun fetch(url: String, to: File): File? {
        val tmp = File(to.parentFile, "${to.name}.part${System.nanoTime()}")
        return try {
            Http.download(url, tmp) { code -> if (code != 200) throw IOException("HTTP $code") }
            if (tmp.length() <= 0) throw IOException("empty file")
            if (to.exists()) to.delete()
            if (tmp.renameTo(to)) to else null
        } catch (e: Exception) {
            null
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /** How many ayat are on the phone, and their size in megabytes. */
    fun storedTotals(): Pair<Int, Int> {
        val files = dir.listFiles { f -> f.name.endsWith(".m4a") || f.name.endsWith(".mp3") } ?: return 0 to 0
        return files.size to (files.sumOf { it.length() } / 1_000_000L).toInt()
    }

    /** Forgets a file that could not be played (damaged), so it is fetched again next time. */
    fun forget(f: File) { runCatching { f.delete() } }

    fun removeAll() {
        dir.listFiles()?.forEach { runCatching { it.delete() } }
    }
}

/**
 * «نزّل التلاوات»: every ayah the player recites — the names' positions (with the ayah before and after) and the sunan's
 * ayat — fetched four at a time, the ones already on the phone skipped.
 */
object RecitationDownload {
    var running by mutableStateOf(false); private set
    var done by mutableIntStateOf(0); private set
    var total by mutableIntStateOf(0); private set
    var failed by mutableIntStateOf(0); private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun start() {
        if (running) return
        running = true
        done = 0
        failed = 0
        total = 0
        job = scope.launch {
            try {
                val missing = allAyat().filter { !Recitations.has(it.first, it.second) }
                total = missing.size
                var i = 0
                while (i < missing.size && isActive) {
                    val batch = missing.subList(i, minOf(i + 4, missing.size))
                    val results = coroutineScope { batch.map { (s, a) -> async { Recitations.file(s, a) != null } }.awaitAll() }
                    for (ok in results) if (ok) done += 1 else failed += 1
                    i += 4
                }
            } finally {
                running = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
        running = false
    }

    /** Every (surah, ayah) of the player's tracks, in the order they are heard. */
    private suspend fun allAyat(): List<Pair<Int, Int>> {
        val seen = HashSet<Int>()
        val out = ArrayList<Pair<Int, Int>>()
        fun add(s: Int, a: Int) { if (seen.add(s * 1000 + a)) out.add(s to a) }
        for (card in Content.namesRepo.names) {
            val d = runCatching { NameDetails.detail(card.id) }.getOrNull() ?: continue
            for (v in d.verses) {
                v.prev?.let { add(v.s, it.a) }
                for (a in v.a..maxOf(v.a, v.last ?: v.a)) add(v.s, a)
                v.next?.let { add(v.s, it.a) }
            }
        }
        for (st in ListenPlan.sunanStates()) {
            val items = runCatching { SunanStore.stateItems(st.id) }.getOrNull() ?: continue
            for (it in items) {
                val q = it.quran ?: continue
                for (a in q.from..maxOf(q.from, q.to)) add(q.s, a)
            }
        }
        return out
    }
}
