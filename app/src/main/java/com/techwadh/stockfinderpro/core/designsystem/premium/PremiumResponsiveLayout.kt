package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.techwadh.stockfinderpro.core.designsystem.PremiumLayoutPolicy

internal data class PremiumLayoutInfo(
    val narrow: Boolean,
    val compactHeight: Boolean,
    val railEligible: Boolean
)

/** Reports existing layout policy for presentation only. Single content slot; no routing or new state holder. */
@Composable
internal fun PremiumResponsiveLayout(
    screenWidthDp: Int,
    screenHeightDp: Int,
    modifier: Modifier = Modifier,
    content: @Composable (PremiumLayoutInfo) -> Unit
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = PremiumPresentationTokens.contentMaxWidth).fillMaxWidth()) {
            val info = PremiumLayoutInfo(
                narrow = maxWidth < PremiumPresentationTokens.narrowWidth,
                compactHeight = screenWidthDp > screenHeightDp || PremiumLayoutPolicy.compactHeight(screenHeightDp),
                railEligible = PremiumLayoutPolicy.useRail(screenWidthDp, screenHeightDp)
            )
            content(info)
        }
    }
}
