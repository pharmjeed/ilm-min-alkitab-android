package com.pharmjeed.ilmminalkitab.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.net.Site
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The three kinds of item the super admin can hide from everyone (platform `lib/hidden/items.ts`). */
enum class HiddenSection(val raw: String, val label: String, val listTitle: String) {
    Names("names", "موضع اسم", "المخفيات من مواضع الأسماء"),
    Sunan("sunan", "سنّة", "المخفيات من السنن"),
    Qawl("qawl", "قول", "المخفيات من «ماذا أقول؟»");

    companion object {
        fun from(raw: String?): HiddenSection? = entries.firstOrNull { it.raw == raw }
        /** A Quran position of a name: "<nameId>:<surah>:<ayah>". */
        fun positionKey(name: Int, surah: Int, ayah: Int) = "$name:$surah:$ayah"
    }
}

data class HiddenEntry(val section: HiddenSection, val key: String, val label: String?, val createdAt: String?) {
    val id: String get() = "${section.raw}|$key"
}

@Serializable
private class HiddenLists(val names: List<String> = emptyList(), val sunan: List<String> = emptyList(), val qawl: List<String> = emptyList())

@Serializable
private class RoleDto(val superAdmin: Boolean = false)

@Serializable
private class AdminRow(val section: String, val key: String, val label: String? = null, val created_at: String? = null)

@Serializable
private class AdminBody(val items: List<AdminRow> = emptyList())

/**
 * Items the owner (super admin) hid from everyone, from the platform's public list `/api/app/v1/hidden`.
 * Read at launch and whenever the app comes to the front; the last list is kept on the device so hidden items stay
 * hidden offline. Hidden items are filtered for everyone except the super admin, who keeps seeing them in place with a
 * «مخفي عن الجميع» mark and shows them again from the item itself or from «لوحة المدير العام».
 */
object HiddenStore {
    private const val CACHE_KEY = "hidden.cache.v1"
    private const val HINTS_KEY = "hidden.hints.v1"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    var names by mutableStateOf<Set<String>>(emptySet()); private set
    var sunan by mutableStateOf<Set<String>>(emptySet()); private set
    var qawl by mutableStateOf<Set<String>>(emptySet()); private set
    private var namesWithHidden: Set<Int> = emptySet()

    /** From `/api/app/v1/me/role`; false when signed out. Admin controls show only when true. */
    var isSuperAdmin by mutableStateOf(false); private set

    /** Where to open an item hidden from this device: "<section>|<key>" → hint (verse number, state id). */
    private var hints: Map<String, Int> = emptyMap()
    private var loading = false

    fun load() {
        Prefs.string(CACHE_KEY)?.let { s -> runCatching { json.decodeFromString(HiddenLists.serializer(), s) }.getOrNull()?.let { apply(it) } }
        hints = Prefs.string(HINTS_KEY)?.let { s ->
            runCatching { json.decodeFromString<Map<String, Int>>(s) }.getOrNull()
        } ?: emptyMap()
    }

    // lookups

    fun isHidden(section: HiddenSection, key: String): Boolean = when (section) {
        HiddenSection.Names -> key in names
        HiddenSection.Sunan -> key in sunan
        HiddenSection.Qawl -> key in qawl
    }

    fun isHiddenPosition(name: Int, surah: Int, ayah: Int): Boolean =
        name in namesWithHidden && HiddenSection.positionKey(name, surah, ayah) in names

    fun count(section: HiddenSection): Int = when (section) {
        HiddenSection.Names -> names.size
        HiddenSection.Sunan -> sunan.size
        HiddenSection.Qawl -> qawl.size
    }

    fun hint(section: HiddenSection, key: String): Int? = hints["${section.raw}|$key"]

    fun isHiddenSunnah(fp: String) = fp in sunan
    fun isHiddenSaying(fp: String) = fp in qawl

    fun isHidden(k: SavedKey): Boolean = when (k) {
        is SavedKey.Position -> isHiddenPosition(k.name, k.surah, k.ayah)
        is SavedKey.Sunnah -> isHiddenSunnah(k.fp)
        else -> false
    }

    // filtering: hidden from everyone but the super admin (he sees them in place, marked)

    fun concealsSunnah(fp: String) = !isSuperAdmin && isHiddenSunnah(fp)
    fun concealsSaying(fp: String) = !isSuperAdmin && isHiddenSaying(fp)
    fun concealsPosition(name: Int, surah: Int, ayah: Int) = !isSuperAdmin && isHiddenPosition(name, surah, ayah)
    fun conceals(k: SavedKey) = !isSuperAdmin && isHidden(k)

    // loading

    /** Reads the public list. [fresh] bypasses the CDN's short cache (after the admin's own change). */
    suspend fun refresh(fresh: Boolean = false) {
        if (loading && !fresh) return
        loading = true
        try {
            val path = "/api/app/v1/hidden" + if (fresh) "?t=${System.currentTimeMillis() / 1000}" else ""
            val text = withContext(Dispatchers.IO) {
                runCatching { Http.get(Site.url(path)) { c, t -> if (c == 200) t() else null } }.getOrNull()
            } ?: return // offline: keep the last list
            val l = runCatching { json.decodeFromString(HiddenLists.serializer(), text) }.getOrNull() ?: return
            apply(l)
            Prefs.putString(CACHE_KEY, json.encodeToString(HiddenLists.serializer(), l))
        } finally {
            loading = false
        }
    }

    /** Asks the platform whether the signed-in account is the super admin. */
    suspend fun refreshRole() {
        val r = Api.call("GET", "/api/app/v1/me/role")
        if (Account.accessToken() == null) { isSuperAdmin = false; return }
        if (r == null) return // offline: keep it
        if (r.first == 200) {
            runCatching { json.decodeFromString(RoleDto.serializer(), r.second) }.getOrNull()?.let { isSuperAdmin = it.superAdmin }
        } else if (r.first == 401 || r.first == 403 || r.first == 404) {
            isSuperAdmin = false
        }
    }

    fun signedOut() { isSuperAdmin = false }

    // admin

    /** Hides an item from everyone (or shows it again). The change shows at once on this device. */
    suspend fun set(section: HiddenSection, key: String, hidden: Boolean, label: String?, hint: Int? = null): Boolean {
        if (!isSuperAdmin) return false
        val body = buildJsonObject {
            put("section", section.raw)
            put("key", key)
            put("hidden", hidden)
            if (!label.isNullOrEmpty()) put("label", label.take(300))
        }.toString()
        val r = Api.call("POST", "/api/app/v1/admin/hidden", body)
        if (r == null || r.first != 200) return false
        fun edit(a: Set<String>) = a.filter { it != key }.toSet().let { if (hidden) it + key else it }
        val l = HiddenLists(
            names = if (section == HiddenSection.Names) edit(names).toList() else names.toList(),
            sunan = if (section == HiddenSection.Sunan) edit(sunan).toList() else sunan.toList(),
            qawl = if (section == HiddenSection.Qawl) edit(qawl).toList() else qawl.toList(),
        )
        apply(l)
        Prefs.putString(CACHE_KEY, json.encodeToString(HiddenLists.serializer(), l))
        val hk = "${section.raw}|$key"
        hints = if (hidden && hint != null) hints + (hk to hint) else if (!hidden) hints - hk else hints
        Prefs.putString(HINTS_KEY, json.encodeToString(hints))
        refresh(fresh = true)
        return true
    }

    /** The admin page's list, newest first as the platform gives it; null when it could not be read. */
    suspend fun adminList(): List<HiddenEntry>? {
        val r = Api.call("GET", "/api/app/v1/admin/hidden") ?: return null
        if (r.first != 200) return null
        val b = runCatching { json.decodeFromString(AdminBody.serializer(), r.second) }.getOrNull() ?: return null
        return b.items.mapNotNull { row -> HiddenSection.from(row.section)?.let { HiddenEntry(it, row.key, row.label, row.created_at) } }
    }

    private fun apply(l: HiddenLists) {
        names = l.names.toSet()
        sunan = l.sunan.toSet()
        qawl = l.qawl.toSet()
        namesWithHidden = l.names.mapNotNull { it.split(":").firstOrNull()?.toIntOrNull() }.toSet()
    }
}
