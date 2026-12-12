package at.b05.dayla.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class HttpException(val code: Int, message: String) : IOException(message)

object Http {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** Für WebDAV: Weiterleitungen selbst behandeln, damit PROPFIND/REPORT nicht zu GET werden. */
    val davClient: OkHttpClient by lazy {
        client.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    const val USER_AGENT = "DAYLA-Dashboard"

    fun basic(user: String, password: String): String? =
        if (user.isBlank()) null else Credentials.basic(user, password, Charsets.UTF_8)
}

/** Lädt den Text einer Anfrage (auf einem IO-Thread). */
suspend fun Request.fetch(): String = withContext(Dispatchers.IO) {
    val req = if (header("User-Agent") == null) newBuilder().header("User-Agent", Http.USER_AGENT).build() else this@fetch
    Http.client.newCall(req).execute().use { r ->
        if (!r.isSuccessful) throw HttpException(r.code, "HTTP ${r.code}")
        r.body?.string() ?: ""
    }
}
