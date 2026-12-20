package app.nimbus.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    isLenient = true
}

fun buildHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .addInterceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                // api.weather.gov requires an identifying User-Agent.
                .header("User-Agent", "Nimbus-Weather-Android/1.0")
                .build(),
        )
    }
    .build()

class HttpException(val code: Int, message: String) : IOException(message)

suspend fun OkHttpClient.getString(url: HttpUrl, headers: Map<String, String> = emptyMap()): String =
    withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpException(response.code, "HTTP ${response.code} for ${url.host}")
            response.body?.string() ?: throw IOException("Empty body from ${url.host}")
        }
    }
