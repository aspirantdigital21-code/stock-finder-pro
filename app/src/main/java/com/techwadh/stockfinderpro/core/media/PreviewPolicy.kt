package com.techwadh.stockfinderpro.core.media

import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider

object PreviewPolicy {
    fun options(clip: Footage): List<Rendition> = clip.renditions
        .filter { SearchPolicy.mediaUrl(it.url,clip.provider)!=null &&
            it.mime.substringBefore(';').lowercase() in setOf("video/mp4","video/webm") }
        .distinctBy { it.url }
        .sortedBy { it.width.toLong()*it.height }

    // Prefer a useful low-bandwidth rendition; do not default to an enormous original.
    fun initial(options:List<Rendition>):Rendition? =
        options.filter { minOf(it.width,it.height) in 1..720 }.lastOrNull()
            ?: options.firstOrNull()
}
