package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/** Text wraps naturally with system font scaling. */
@Composable
internal fun PremiumSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    eyebrow: String? = null,
    pageTitle: Boolean = false
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PremiumPresentationTokens.smallGap)) {
        eyebrow?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Text(title, modifier = Modifier.semantics { heading() },
            style = if (pageTitle) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
        description?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
