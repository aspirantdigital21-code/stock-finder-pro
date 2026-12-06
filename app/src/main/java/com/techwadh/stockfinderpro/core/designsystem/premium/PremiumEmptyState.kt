package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Use only when the caller's real state is empty or unavailable. No implicit retry. */
@Composable
internal fun PremiumEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: PremiumAction? = null
) {
    PremiumSurface(modifier) {
        PremiumSectionHeader(title = title, description = description)
        if (action != null) PremiumActionRow(primary = action)
    }
}
