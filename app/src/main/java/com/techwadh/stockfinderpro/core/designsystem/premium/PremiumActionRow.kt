package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Labels, enablement and callbacks are supplied by the existing screen owner. */
internal class PremiumAction(
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit
)

/** Vertical arrangement intentionally supports narrow screens and large text without truncation. */
@Composable
internal fun PremiumActionRow(
    primary: PremiumAction?,
    modifier: Modifier = Modifier,
    secondary: List<PremiumAction> = emptyList()
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PremiumPresentationTokens.smallGap)) {
        primary?.let { action ->
            Button(onClick = action.onClick, enabled = action.enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = PremiumPresentationTokens.touchTarget)) {
                Text(action.label)
            }
        }
        secondary.forEach { action ->
            OutlinedButton(onClick = action.onClick, enabled = action.enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = PremiumPresentationTokens.touchTarget)) {
                Text(action.label)
            }
        }
    }
}
