package com.techwadh.stockfinderpro.feature.urlsearch

import java.security.MessageDigest

internal object BrowserTransferPolicy {
    // Use the entire detected source identity, not the page or truncated host/path.
    // Never retain the raw URL, query, cookie or request headers in the durable index.
    fun sourceKey(identity:String):String = MessageDigest.getInstance("SHA-256")
        .digest(identity.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
    fun safeTitle(raw:String):String = raw.trim().replace(Regex("[^\\p{L}\\p{N} ._-]+"), "_").take(100).trim('.',' ').ifBlank { "Browser clip" }
    fun fileName(title:String, extension:String):String = safeTitle(title) + if(extension=="webm") ".webm" else ".mp4"
}
