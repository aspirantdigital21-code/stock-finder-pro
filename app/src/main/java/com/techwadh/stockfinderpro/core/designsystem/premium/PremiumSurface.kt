package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Non-interactive container. No hidden click or focus interception. */
@Composable
internal fun PremiumSurface(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = PremiumPresentationTokens.cardShape,
        color = if (emphasized) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(PremiumPresentationTokens.borderWidth, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(PremiumPresentationTokens.gutter),
            verticalArrangement = Arrangement.spacedBy(PremiumPresentationTokens.sectionGap),
            content = content
        )
    }
}
