package com.techwadh.stockfinderpro.feature.explore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumPresentationTokens
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.providers.rightsEvidence

@Composable
internal fun AssetRightsPanel(clip:Footage){
    val result=remember(clip){LicensePolicy.assess(clip.provider.name,clip.rightsEvidence())}
    Surface(shape=PremiumPresentationTokens.cardShape,color=MaterialTheme.colorScheme.surfaceContainer,
        border=BorderStroke(PremiumPresentationTokens.borderWidth,MaterialTheme.colorScheme.outlineVariant)){
        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap)){
            Text("RIGHTS ASSESSMENT",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text(result.eligibility.label,style=MaterialTheme.typography.titleMedium,
                color=when(result.eligibility){
                    EditEligibility.CANDIDATE->MaterialTheme.colorScheme.primary
                    EditEligibility.REVIEW->MaterialTheme.colorScheme.onSurface
                    EditEligibility.BLOCKED->MaterialTheme.colorScheme.error
                })
            Text(result.rights.label+" · "+result.explanation,style=MaterialTheme.typography.bodyMedium)
            if(result.attributionRequired)Text("Attribution required",style=MaterialTheme.typography.labelMedium)
            if(result.shareAlike)Text("Share-alike review required",style=MaterialTheme.typography.labelMedium)
            Text("Metadata assessment only, not copyright clearance.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
