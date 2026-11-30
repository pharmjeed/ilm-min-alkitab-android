package com.pharmjeed.ilmminalkitab.account

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.ilmminalkitab.Prefs
import com.pharmjeed.ilmminalkitab.net.AuthConfig
import com.pharmjeed.ilmminalkitab.net.Http
import com.pharmjeed.ilmminalkitab.net.Site
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

/** App-wide scope for fire-and-forget work that must outlive a screen (saving, hiding...). */
val AppScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

@Serializable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    /** epoch ms */
    val expiresAt: Long,
    val userId: String,
    val email: String? = null,
    val provider: String? = null,
)

private class AuthRejected(val code: Int) : Exception("auth rejected $code")

private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * The optional account (asked for only when saving). Google sign-in goes through the web with the platform's
 * Supabase (PKCE, back to ilm://auth-callback) exactly as in the iOS app, so no client id lives in the app.
 * Sign in with Apple does not exist on Android.
 */
object Account {
    private const val KEY_SESSION = "account.session"
    private const val KEY_VERIFIER = "account.verifier"
    const val CALLBACK = "ilm://auth-callback"

    var session by mutableStateOf<AuthSession?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var errorText by mutableStateOf<String?>(null)

    val isSignedIn: Boolean get() = session != null
    val providerName: String get() = if (session?.provider == "google") "قوقل" else ""

    private val refreshLock = Mutex()

    fun load() {
        session = Prefs.string(KEY_SESSION)?.let { runCatching { lenientJson.decodeFromString(AuthSession.serializer(), it) }.getOrNull() }
    }

    // MARK: Google

    /** The web sign-in address; the PKCE verifier is kept for [completeGoogle]. */
    fun googleUrl(): String {
        errorText = null
        val verifier = randomString(64)
        Prefs.putString(KEY_VERIFIER, verifier)
        val challenge = base64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        return Uri.parse("${AuthConfig.SUPABASE_URL}/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", "google")
            .appendQueryParameter("redirect_to", CALLBACK)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build().toString()
    }

    /** The app came back through ilm://auth-callback?code=… */
    suspend fun completeGoogle(callback: Uri): Boolean {
        val failure = "تعذّر الدخول بحساب قوقل. حاول مرة أخرى."
        val code = callback.getQueryParameter("code")
        val verifier = Prefs.string(KEY_VERIFIER)
        if (code == null || verifier == null) { errorText = failure; return false }
        busy = true
        return try {
            storeSession(tokenRequest("pkce", buildJsonObject { put("auth_code", code); put("code_verifier", verifier) }))
            Prefs.putString(KEY_VERIFIER, null)
            SavedStore.reload()
            HiddenStore.refreshRole()
            true
        } catch (e: Exception) {
            errorText = failure
            false
        } finally {
            busy = false
        }
    }

    // MARK: session

    /** A valid access token (refreshed when it is about to expire), or null when signed out. */
    suspend fun accessToken(): String? {
        val s = session ?: return null
        if (s.expiresAt - System.currentTimeMillis() > 60_000) return s.accessToken
        refreshLock.withLock {
            val cur = session ?: return null
            if (cur.expiresAt - System.currentTimeMillis() > 60_000) return cur.accessToken
            try {
                storeSession(tokenRequest("refresh_token", buildJsonObject { put("refresh_token", cur.refreshToken) }))
            } catch (e: AuthRejected) {
                if (e.code == 400 || e.code == 401) clearLocal() // signed out elsewhere or deleted
            } catch (e: Exception) {
                // offline: keep the session and try again later
            }
        }
        return session?.accessToken
    }

    suspend fun signOut() {
        session?.accessToken?.let { token ->
            withContext(Dispatchers.IO) {
                runCatching {
                    Http.send("POST", "${AuthConfig.SUPABASE_URL}/auth/v1/logout", null,
                        mapOf("apikey" to AuthConfig.ANON_KEY, "Authorization" to "Bearer $token")) { _, _ -> }
                }
            }
        }
        clearLocal()
    }

    /** Deletes the account and everything it saved. */
    suspend fun deleteAccount(): Boolean {
        errorText = null
        val token = accessToken() ?: return false
        busy = true
        try {
            val code = withContext(Dispatchers.IO) {
                runCatching {
                    Http.send("DELETE", Site.url("/api/app/v1/me"), null, mapOf("Authorization" to "Bearer $token")) { c, _ -> c }
                }.getOrDefault(0)
            }
            if (code != 200) { errorText = "تعذّر حذف الحساب. حاول مرة أخرى."; return false }
            clearLocal()
            return true
        } finally {
            busy = false
        }
    }

    private fun storeSession(s: AuthSession) {
        session = s
        Prefs.putString(KEY_SESSION, lenientJson.encodeToString(AuthSession.serializer(), s))
    }

    private fun clearLocal() {
        session = null
        Prefs.putString(KEY_SESSION, null)
        SavedStore.clear()
        HiddenStore.signedOut()
    }

    private suspend fun tokenRequest(grant: String, body: JsonObject): AuthSession = withContext(Dispatchers.IO) {
        val url = "${AuthConfig.SUPABASE_URL}/auth/v1/token?grant_type=$grant"
        val (code, text) = Http.send("POST", url, body.toString(), mapOf("apikey" to AuthConfig.ANON_KEY)) { c, t -> c to t() }
        if (code != 200) throw AuthRejected(code)
        val o = lenientJson.parseToJsonElement(text).jsonObject
        val user = o["user"]!!.jsonObject
        val exp = o["expires_at"]?.jsonPrimitive?.doubleOrNull?.let { (it * 1000).toLong() }
            ?: (System.currentTimeMillis() + ((o["expires_in"]?.jsonPrimitive?.doubleOrNull ?: 3600.0) * 1000).toLong())
        AuthSession(
            accessToken = o["access_token"]!!.jsonPrimitive.content,
            refreshToken = o["refresh_token"]!!.jsonPrimitive.content,
            expiresAt = exp,
            userId = user["id"]!!.jsonPrimitive.content,
            email = user["email"]?.jsonPrimitive?.contentOrNull,
            provider = user["app_metadata"]?.jsonObject?.get("provider")?.jsonPrimitive?.contentOrNull,
        )
    }

    private fun randomString(length: Int): String {
        val chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-._"
        val r = SecureRandom()
        return (1..length).map { chars[r.nextInt(chars.length)] }.joinToString("")
    }

    private fun base64url(d: ByteArray): String = Base64.encodeToString(d, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}

/** Authorized calls to the platform (`/api/app/v1/…`) with the account's access token. */
object Api {
    /** Returns (status code, body) or null when offline / signed out. */
    suspend fun call(method: String, path: String, jsonBody: String? = null): Pair<Int, String>? {
        val token = Account.accessToken() ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                Http.send(method, Site.url(path), jsonBody, mapOf("Authorization" to "Bearer $token")) { c, t -> c to t() }
            }.getOrNull()
        }
    }
}
