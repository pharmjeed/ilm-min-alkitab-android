package com.pharmjeed.ilmminalkitab.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** What can be saved (and put into collections): a name, a names situation, a sunan state, a Quran position of a name, a sunnah (fp). */
sealed class SavedKey {
    abstract val kind: String
    abstract val ref: String

    data class Name(val id: Int) : SavedKey() { override val kind = "name"; override val ref = id.toString() }
    data class Situation(val id: Int) : SavedKey() { override val kind = "situation"; override val ref = id.toString() }
    data class State(val id: Int) : SavedKey() { override val kind = "state"; override val ref = id.toString() }
    data class Position(val name: Int, val surah: Int, val ayah: Int) : SavedKey() {
        override val kind = "position"; override val ref = "$name:$surah:$ayah"
    }
    data class Sunnah(val fp: String) : SavedKey() { override val kind = "sunnah"; override val ref = fp }

    companion object {
        fun from(kind: String, ref: String): SavedKey? = when (kind) {
            "name" -> ref.toIntOrNull()?.let { Name(it) }
            "situation" -> ref.toIntOrNull()?.let { Situation(it) }
            "state" -> ref.toIntOrNull()?.let { State(it) }
            "sunnah" -> Sunnah(ref)
            "position" -> ref.split(":").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }?.let { Position(it[0], it[1], it[2]) }
            else -> null
        }
    }
}

data class SavedCollection(val id: String, val title: String, /** Newest first. */ val items: List<SavedKey>)

enum class SavedPhase { Idle, Loading, Ready, Failed }

@Serializable
private class SavedItemDto(val kind: String, val ref: String)

@Serializable
private class SavedColDto(val id: String, val title: String, val items: List<SavedItemDto> = emptyList())

@Serializable
private class SavedBody(
    val positions: List<String> = emptyList(),
    val sunan: List<String> = emptyList(),
    val names: List<String>? = null,
    val situations: List<String>? = null,
    val states: List<String>? = null,
    val collections: List<SavedColDto>? = null,
)

@Serializable
private class CreatedCol(val id: String, val title: String)

@Serializable
private class CreatedResp(val collection: CreatedCol)

/**
 * «محفوظاتي»: the account's saved items and collections (nothing is saved on the device alone).
 * Platform API: /api/app/v1/me/saved and /api/app/v1/me/collections with the account's access token.
 */
object SavedStore {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    var names by mutableStateOf<List<SavedKey>>(emptyList()); private set
    var situations by mutableStateOf<List<SavedKey>>(emptyList()); private set
    var states by mutableStateOf<List<SavedKey>>(emptyList()); private set
    var positions by mutableStateOf<List<SavedKey>>(emptyList()); private set
    var sunan by mutableStateOf<List<SavedKey>>(emptyList()); private set
    var collections by mutableStateOf<List<SavedCollection>>(emptyList()); private set
    var phase by mutableStateOf(SavedPhase.Idle); private set
    var lastError by mutableStateOf<String?>(null)

    val isEmpty: Boolean get() = names.isEmpty() && situations.isEmpty() && states.isEmpty() && positions.isEmpty() && sunan.isEmpty()

    fun contains(k: SavedKey): Boolean = list(k).contains(k)

    fun collectionIds(k: SavedKey): Set<String> = collections.filter { k in it.items }.map { it.id }.toSet()

    suspend fun reload() {
        if (Account.accessToken() == null) { clear(); return }
        phase = SavedPhase.Loading
        val r = Api.call("GET", "/api/app/v1/me/saved")
        if (r == null || r.first != 200) { phase = SavedPhase.Failed; return }
        try {
            val b = json.decodeFromString(SavedBody.serializer(), r.second)
            positions = b.positions.mapNotNull { SavedKey.from("position", it) }
            sunan = b.sunan.map { SavedKey.Sunnah(it) }
            names = (b.names ?: emptyList()).mapNotNull { SavedKey.from("name", it) }
            situations = (b.situations ?: emptyList()).mapNotNull { SavedKey.from("situation", it) }
            states = (b.states ?: emptyList()).mapNotNull { SavedKey.from("state", it) }
            collections = (b.collections ?: emptyList()).map { c ->
                SavedCollection(c.id, c.title, c.items.mapNotNull { SavedKey.from(it.kind, it.ref) })
            }
            phase = SavedPhase.Ready
        } catch (e: Exception) {
            phase = SavedPhase.Failed
        }
    }

    suspend fun toggle(k: SavedKey): Boolean = set(k, !contains(k))

    /** Saves or removes one item; the change shows at once and is undone if the server refuses it. */
    suspend fun set(k: SavedKey, on: Boolean): Boolean {
        if (contains(k) == on) return true
        val before = collections
        apply(k, on)
        if (!on) collections = collections.map { c -> c.copy(items = c.items.filter { it != k }) }
        val ok = post(buildJsonObject { put(if (on) "add" else "remove", body(k)) }.toString())
        if (!ok) { apply(k, !on); collections = before }
        return ok
    }

    /** Puts an item into a collection or takes it out (putting it in also saves it). */
    suspend fun collect(k: SavedKey, collectionId: String, on: Boolean): Boolean {
        val i = collections.indexOfFirst { it.id == collectionId }
        if (i < 0) return false
        val wasSaved = contains(k)
        val before = collections
        val items = collections[i].items.filter { it != k }.let { if (on) listOf(k) + it else it }
        collections = collections.toMutableList().also { it[i] = it[i].copy(items = items) }
        if (on && !wasSaved) apply(k, true)
        val ok = post(
            buildJsonObject {
                put("collect", body(k))
                put("collection", collectionId)
                put("on", on)
            }.toString(),
        )
        if (!ok) {
            collections = before
            if (on && !wasSaved) apply(k, false)
        }
        return ok
    }

    /** Creates a collection; returns it, or null (with the reason in [lastError]). */
    suspend fun createCollection(title: String): SavedCollection? {
        lastError = null
        val clean = title.trim().split(Regex("\\s+")).joinToString(" ")
        if (clean.isEmpty()) return null
        val r = Api.call("POST", "/api/app/v1/me/collections", buildJsonObject { put("create", clean.take(60)) }.toString())
        if (r == null) { lastError = "تعذّر إنشاء المجموعة. تحقّق من الاتصال."; return null }
        val parsed = if (r.first == 200) runCatching { json.decodeFromString(CreatedResp.serializer(), r.second) }.getOrNull() else null
        if (parsed == null) {
            lastError = if (r.first == 409) "بلغتَ الحد الأعلى للمجموعات (50)." else "تعذّر إنشاء المجموعة."
            return null
        }
        val c = SavedCollection(parsed.collection.id, parsed.collection.title, emptyList())
        collections = collections + c
        return c
    }

    suspend fun renameCollection(id: String, title: String): Boolean {
        val clean = title.trim().split(Regex("\\s+")).joinToString(" ").take(60)
        val i = collections.indexOfFirst { it.id == id }
        if (clean.isEmpty() || i < 0) return false
        val old = collections[i].title
        collections = collections.toMutableList().also { it[i] = it[i].copy(title = clean) }
        val ok = post(buildJsonObject { put("rename", id); put("title", clean) }.toString(), collectionsPath = true)
        if (!ok) collections = collections.map { if (it.id == id) it.copy(title = old) else it }
        return ok
    }

    /** Deletes a collection; its items stay in «محفوظاتي». */
    suspend fun deleteCollection(id: String): Boolean {
        val before = collections
        collections = collections.filter { it.id != id }
        val ok = post(buildJsonObject { put("delete", id) }.toString(), collectionsPath = true)
        if (!ok) collections = before
        return ok
    }

    fun clear() {
        names = emptyList(); situations = emptyList(); states = emptyList(); positions = emptyList(); sunan = emptyList()
        collections = emptyList()
        phase = SavedPhase.Idle
    }

    // plumbing

    private fun list(k: SavedKey): List<SavedKey> = when (k) {
        is SavedKey.Name -> names
        is SavedKey.Situation -> situations
        is SavedKey.State -> states
        is SavedKey.Position -> positions
        is SavedKey.Sunnah -> sunan
    }

    private fun apply(k: SavedKey, on: Boolean) {
        fun edit(a: List<SavedKey>): List<SavedKey> = a.filter { it != k }.let { if (on) listOf(k) + it else it }
        when (k) {
            is SavedKey.Name -> names = edit(names)
            is SavedKey.Situation -> situations = edit(situations)
            is SavedKey.State -> states = edit(states)
            is SavedKey.Position -> positions = edit(positions)
            is SavedKey.Sunnah -> sunan = edit(sunan)
        }
    }

    private fun body(k: SavedKey) = buildJsonObject { put("kind", k.kind); put("ref", k.ref) }

    private suspend fun post(body: String, collectionsPath: Boolean = false): Boolean {
        val path = if (collectionsPath) "/api/app/v1/me/collections" else "/api/app/v1/me/saved"
        return Api.call("POST", path, body)?.first == 200
    }
}
