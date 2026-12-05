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

    fun sourceFolder(context: Context, sourceUrlOrTitle: String): File {
        val safeKey = sourceUrlOrTitle
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "default_source" }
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
        val groupDir = sourceFolder(context, sourceUrl.ifBlank { title })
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
