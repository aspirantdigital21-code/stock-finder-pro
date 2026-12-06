package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Only the caller knows whether work is active. Null progress means unknown, never zero or complete. */
@Composable
internal fun PremiumProgressPanel(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    fraction: Float? = null,
    detail: String? = null,
    cancel: PremiumAction? = null,
    progressDescription: String = label
) {
    PremiumSurface(modifier) {
        PremiumStatusRow(label = label, detail = detail)
        if (active) {
            val barModifier = Modifier.fillMaxWidth().semantics { contentDescription = progressDescription }
            if (fraction == null) {
                LinearProgressIndicator(modifier = barModifier)
            } else if (fraction.isFinite() && fraction in 0f..1f) {
                LinearProgressIndicator(progress = { fraction }, modifier = barModifier)
            }
            // Invalid fractions are not rendered as a misleading progress value.
        }
        if (cancel != null) PremiumActionRow(primary = null, secondary = listOf(cancel))
    }
}
