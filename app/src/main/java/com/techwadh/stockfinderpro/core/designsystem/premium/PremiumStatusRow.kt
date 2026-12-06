package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Tone is presentation only, never a domain status or verification result. */
internal enum class PremiumStatusTone { NEUTRAL, EMPHASIS, ERROR }

@Composable
internal fun PremiumStatusRow(
    label: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    tone: PremiumStatusTone = PremiumStatusTone.NEUTRAL
) {
    val colors = MaterialTheme.colorScheme
    val labelColor = when (tone) {
        PremiumStatusTone.NEUTRAL -> colors.onSurface
        PremiumStatusTone.EMPHASIS -> colors.primary
        PremiumStatusTone.ERROR -> colors.error
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PremiumPresentationTokens.smallGap)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = labelColor)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
    }
}
