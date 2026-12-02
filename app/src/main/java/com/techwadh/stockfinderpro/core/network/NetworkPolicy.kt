package com.techwadh.stockfinderpro.core.network

import okhttp3.HttpUrl
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object NetworkPolicy {
    fun allowed(url: HttpUrl, host: String): Boolean =
        url.isHttps && url.host == host && url.port == 443 &&
            url.username.isEmpty() && url.password.isEmpty()

    fun retryDelay(header: String?, attempt: Int, nowMs: Long = System.currentTimeMillis()): Long? {
        if (attempt !in 0..1) return null
        val seconds = header?.trim()?.toLongOrNull()
        val delay = when {
            seconds != null -> if (seconds > 10 || seconds < 0) return null else seconds * 1000
            !header.isNullOrBlank() -> {
                val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("GMT")
                    isLenient = false
                }
                val date = runCatching { format.parse(header) }.getOrNull() ?: return null
                (date.time - nowMs).coerceAtLeast(0)
            }
            else -> 1000L shl attempt
        }
        return delay.takeIf { it in 0..10000 }
    }
}
