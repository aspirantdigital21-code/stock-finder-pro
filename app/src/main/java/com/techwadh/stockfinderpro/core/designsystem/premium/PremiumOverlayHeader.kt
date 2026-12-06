package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Does not own a Dialog, BackHandler, dismissal policy, player or overlay lifecycle. */
@Composable
internal fun PremiumOverlayHeader(
    title: String,
    closeLabel: String,
    closeEnabled: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PremiumPresentationTokens.smallGap)) {
        TextButton(onClick = onClose, enabled = closeEnabled,
            modifier = Modifier.heightIn(min = PremiumPresentationTokens.touchTarget)) {
            Text(closeLabel)
        }
        PremiumSectionHeader(title = title, description = description, pageTitle = true)
    }
}
