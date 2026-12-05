package com.techwadh/stockfinderpro.feature.urlsearch

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import java.io.File

internal data class BrowserTransferItem(
    val id: String,
    val title: String,
    val sourceKey: String,
    val sourceLabel: String,
    val clipLabel: String,
    val file: File,
    val bytes: Long
)

internal object BrowserTransferBridge {
    val items = mutableStateListOf<BrowserTransferItem>()

    private fun slugPart(raw: String, maxLen: Int): String = raw
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(maxLen)

    fun videoFolder(context: Context, id: String, title: String): File {
        val titleSlug = slugPart(title, 28).ifBlank { "browser_video" }
        val idSlug = slugPart(id, 10).ifBlank { "item" }
        val folderKey = "${titleSlug}_${idSlug}"
        return File(context.filesDir, "browser_downloads/$folderKey").apply { mkdirs() }
    }

    fun sourceFolder(context: Context, sourceUrlOrTitle: String): File {
        val safeKey = slugPart(sourceUrlOrTitle, 36).ifBlank { "default_source" }
        return File(context.filesDir, "browser_downloads/$safeKey").apply { mkdirs() }
    }

    fun recordCompleted(
        context: Context,
        id: String,
        title: String,
        sourceUrl: String,
        clipLabel: String,
        localFile: File
    ) {
        val groupDir = videoFolder(context, id, title)
        val targetFile = if (localFile.parentFile?.absolutePath == groupDir.absolutePath) {
            localFile
        } else {
            val dest = File(groupDir, localFile.name)
            runCatching {
                localFile.copyTo(dest, overwrite = true)
                if (dest.exists() && dest.length() > 0L) {
                    localFile.delete()
                    dest
                } else {
                    localFile
                }
            }.getOrDefault(localFile)
        }
        val label = sourceUrl.ifBlank { title }.take(48)
        items.removeAll { it.id == id }
        items.add(
            0,
            BrowserTransferItem(
                id = id,
                title = title,
                sourceKey = groupDir.name,
                sourceLabel = label,
                clipLabel = clipLabel,
                file = targetFile,
                bytes = targetFile.length().coerceAtLeast(0L)
            )
        )
    }
}
