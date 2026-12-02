package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.network.SecureHttp
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

enum class Provider(val label: String, val host: String, val needsKey: Boolean) {
    WIKIMEDIA("Wikimedia Commons", "commons.wikimedia.org", false),
    PIXABAY("Pixabay", "pixabay.com", true),
    PEXELS("Pexels", "api.pexels.com", true)
}

data class Diagnostic(val success: Boolean, val message: String, val quota: String? = null)

object ProviderRequests {
    fun build(provider: Provider, key: String?): Request {
        if (provider.needsKey) require(!key.isNullOrBlank() && key.all { it.code in 33..126 })
        val url = when (provider) {
            Provider.WIKIMEDIA -> "https://commons.wikimedia.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "query").addQueryParameter("meta", "siteinfo")
                .addQueryParameter("siprop", "general").addQueryParameter("format", "json")
                .addQueryParameter("formatversion", "2").addQueryParameter("maxlag", "5")
            Provider.PIXABAY -> "https://pixabay.com/api/videos/".toHttpUrl().newBuilder()
                .addQueryParameter("key", key).addQueryParameter("q", "ocean")
                .addQueryParameter("per_page", "3").addQueryParameter("safesearch", "true")
            Provider.PEXELS -> "https://api.pexels.com/v1/videos/search".toHttpUrl().newBuilder()
                .addQueryParameter("query", "ocean").addQueryParameter("per_page", "1")
        }.build()
        return Request.Builder().url(url).header("Accept", "application/json")
            .header("User-Agent", "StockFinderPro/0.3.0 (Android; contact: Aspirantdigital21@gmail.com)")
            .apply { if (provider == Provider.PEXELS) header("Authorization", requireNotNull(key)) }
            .build()
    }
}

class ProviderDiagnostics(private val http: SecureHttp = SecureHttp()) {
    suspend fun test(provider: Provider, key: String?): Diagnostic {
        val response = http.get(ProviderRequests.build(provider, key), provider.host)
        val code = response.status
        if (code !in 200..299) return Diagnostic(false, when (code) {
            400 -> "HTTP 400 · Request rejected (check API key)"
            401, 403 -> "HTTP $code · Authentication or access rejected"
            429 -> "HTTP 429 · Rate limit reached; try later"
            503 -> "HTTP 503 · Service temporarily unavailable"
            in 300..399 -> "HTTP $code · Redirect blocked for credential safety"
            else -> "HTTP $code · Provider request failed"
        })
        val body = response.body ?: return Diagnostic(false, "Empty response")
        if (body.has("error")) return Diagnostic(false, if (body.optJSONObject("error")?.optString("code") == "maxlag")
            "Wikimedia temporarily overloaded" else "Provider returned an API error")
        val valid = when (provider) {
            Provider.WIKIMEDIA -> body.optJSONObject("query")?.optJSONObject("general") != null
            Provider.PIXABAY -> body.optJSONArray("hits") != null && body.has("totalHits")
            Provider.PEXELS -> body.optJSONArray("videos") != null
        }
        if (!valid) return Diagnostic(false, "HTTP $code · Unexpected response format")
        val quota = listOf("Limit" to "X-RateLimit-Limit", "Remaining" to "X-RateLimit-Remaining")
            .mapNotNull { (label, header) -> response.headers[header]?.toLongOrNull()?.let { "$label: $it" } }
            .plus(response.headers["X-RateLimit-Reset"]?.toLongOrNull()?.let { reset ->
                if (provider == Provider.PEXELS && reset in 1..253402300799L) "Resets: " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(reset*1000))
                else if (provider == Provider.PIXABAY && reset >= 0) "Resets in: ${reset}s" else null
            }?.let { listOf(it) } ?: emptyList())
            .joinToString("\n").ifBlank { null }
        return Diagnostic(true, "HTTP $code · Live connection successful", quota)
    }
}
