package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Caller supplies its real thumbnail and existing actions; no image loader or media ownership here. */
@Composable
internal fun PremiumMediaCard(
    title: String,
    modifier: Modifier = Modifier,
    metadata: String? = null,
    attribution: String? = null,
    rights: String? = null,
    thumbnailAspectRatio: Float = 16f / 9f,
    thumbnail: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null
) {
    PremiumSurface(modifier = modifier) {
        if (thumbnail != null) {
            val ratio = thumbnailAspectRatio.takeIf { it.isFinite() && it > 0f } ?: (16f / 9f)
            Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(10.dp))) {
                thumbnail()
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall)
        metadata?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        attribution?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        rights?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        actions?.invoke()
    }
}
