package com.pharmjeed.ilmminalkitab.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

/** The platform (https://asma-platform-nine.vercel.app). */
object Site {
    const val BASE = "https://asma-platform-nine.vercel.app"
    fun url(path: String): String = BASE + path
}

/** The platform's Supabase Auth (the same accounts as the website). The anon key is public by design. */
object AuthConfig {
    const val SUPABASE_URL = "https://yphppiyqmpigibrmbglh.supabase.co"
    const val ANON_KEY =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InlwaHBwaXlxbXBpZ2licm1iZ2xoIiwicm9sZSI6ImFub24iLCJpYXQiOjE3ODc0NDM2NjMsImV4cCI6MjEwMzAxOTY2M30.rRUP8DVOCIPom7ANGdjcUhiKERuP_N5LkQGYk0zhHWk"
}

/** Blocking HTTP helpers; call them from Dispatchers.IO. */
object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(900, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    /** GET; [block] receives the status code and a reader for the body text. */
    fun <T> get(url: String, headers: Map<String, String> = emptyMap(), block: (code: Int, text: () -> String) -> T): T {
        val req = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            return block(resp.code) { resp.body?.string().orEmpty() }
        }
    }

    /** POST/PATCH/DELETE/PUT with an optional JSON body. */
    fun <T> send(
        method: String,
        url: String,
        jsonBody: String? = null,
        headers: Map<String, String> = emptyMap(),
        block: (code: Int, text: () -> String) -> T,
    ): T {
        val body = jsonBody?.toRequestBody(JSON) ?: if (method in listOf("POST", "PUT", "PATCH")) "".toRequestBody(JSON) else null
        val req = Request.Builder().url(url).method(method, body).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            return block(resp.code) { resp.body?.string().orEmpty() }
        }
    }

    /** Streams a GET to [dest] (after [onCode] accepted the status code). */
    fun download(url: String, dest: File, onCode: (Int) -> Unit) {
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            onCode(resp.code)
            val body = resp.body ?: throw java.io.IOException("empty body")
            dest.parentFile?.mkdirs()
            body.byteStream().use { ins -> dest.outputStream().use { out -> ins.copyTo(out, 1 shl 16) } }
        }
    }
}
