package com.techwadh.stockfinderpro.core.designsystem.premium

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.PremiumTokens

/** Presentation-only additions. Existing Material theme remains the authority. */
internal object PremiumPresentationTokens {
    val gutter = PremiumTokens.pageGutter
    val sectionGap = PremiumTokens.sectionGap
    val cardShape = RoundedCornerShape(PremiumTokens.cardRadius)
    val smallGap = 8.dp
    val largeGap = 24.dp
    val touchTarget = 48.dp
    val iconSize = 24.dp
    val borderWidth = 1.dp
    val narrowWidth = 360.dp
    val contentMaxWidth = 1000.dp
}
