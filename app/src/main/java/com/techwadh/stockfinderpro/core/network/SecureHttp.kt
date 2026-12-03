package com.techwadh.stockfinderpro.core.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ApiResponse(val status: Int, val body: JSONObject?, val headers: Headers)

class SecureHttp {


    suspend fun get(request: Request, host: String): ApiResponse {
        require(NetworkPolicy.allowed(request.url, host))
        for (attempt in 0..2) {
            val response = execute(request)
            if(host in setOf("api.pexels.com","api.openverse.org","api.europeana.eu","www.loc.gov")&&response.status==429)return response
            val maxlag = response.body?.optJSONObject("error")?.optString("code") == "maxlag"
            if (response.status != 429 && response.status != 503 && !maxlag) return response
            val wait = NetworkPolicy.retryDelay(response.headers["Retry-After"], attempt) ?: return response
            delay(wait)
        }
        error("Unreachable")
    }

    private suspend fun execute(request: Request): ApiResponse = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(IOException("Network request failed"))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use {
                        val body = if (it.isSuccessful) it.body?.source()?.let { source ->
                            val buffer = okio.Buffer()
                            while (buffer.size <= MAX_BYTES) {
                                val n = source.read(buffer, minOf(8192L, MAX_BYTES + 1 - buffer.size))
                                if (n == -1L) break
                            }
                            if (buffer.size > MAX_BYTES) throw IOException("Response too large")
                            JSONObject(buffer.readUtf8())
                        } else null
                        ApiResponse(it.code, body, it.headers)
                    }
                    if (continuation.isActive) continuation.resume(result)
                } catch (_: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(IOException("Invalid or unreadable API response"))
                }
            }
        })
    }

    private companion object {
        const val MAX_BYTES = 1024L * 1024
        val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .build()
    }
}
