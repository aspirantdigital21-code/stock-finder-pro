package com.techwadh.stockfinderpro.feature.explore

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumPresentationTokens
import com.techwadh.stockfinderpro.core.designsystem.premium.PremiumSurface
import com.techwadh.stockfinderpro.feature.library.AssetReferencePanel

@Composable
internal fun SourceDirectoryPanel(onClose:()->Unit,onRoute:(SourceRoute)->Unit,modifier:Modifier=Modifier){
    var kindName by rememberSaveable{mutableStateOf("ALL")}
    val kind=MediaKind.entries.firstOrNull{it.name==kindName}
    val entries=remember(kind){SourceDirectory.entriesFor(kind)}
    var combined by rememberSaveable{mutableStateOf(false)}
    if(combined){AssetReferencePanel(true,"",onClose={combined=false},modifier=modifier);return}
    var coverr by rememberSaveable{mutableStateOf(false)}
    BackHandler{if(coverr)coverr=false else onClose()}
    if(coverr){
        Column(modifier.fillMaxSize().padding(horizontal=PremiumPresentationTokens.gutter,vertical=PremiumPresentationTokens.smallGap),verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.sectionGap)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap)){
                Text("Coverr access",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onBackground)
                TextButton(onClick={coverr=false},modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget)){Text("Back")}
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.sectionGap),contentPadding=PaddingValues(bottom=PremiumPresentationTokens.sectionGap)){
                item{CoverrApprovalCard()}
            }
        }
        return
    }
    Column(modifier.fillMaxSize().padding(horizontal=PremiumPresentationTokens.gutter,vertical=PremiumPresentationTokens.smallGap),verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.sectionGap)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap)){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text("MEDIA SOURCES",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Source directory",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onBackground)
            }
            TextButton(onClick=onClose,modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget)){Text("Back")}
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.smallGap)){
            (listOf("ALL")+MediaKind.entries.map{it.name}).forEach{value->
                FilterChip(selected=kindName==value,onClick={kindName=value},label={Text(when(value){"ALL"->"All";"VIDEO"->"Video";"IMAGE"->"Images";else->"Audio"})},
                     shape=MaterialTheme.shapes.medium,modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget),
                     colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,
                         selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
            }
        }
        Button(onClick={combined=true},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Combined catalog search")}
        Text(entries.size.toString()+" catalog entries · capabilities vary by source",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(PremiumPresentationTokens.sectionGap),contentPadding=PaddingValues(bottom=PremiumPresentationTokens.sectionGap)){
            items(entries,key={it.id}){entry->
                PremiumSurface(modifier=Modifier.fillMaxWidth()){
                    Text(entry.name,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface)
                    Text(entry.kinds.joinToString(" / "){it.name.lowercase(java.util.Locale.ROOT)}+" · "+(if(entry.needsKey)"API key" else "No API key"),
                        style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(entry.access.label,style=MaterialTheme.typography.bodyMedium,
                        color=if(entry.access==SourceAccess.APPROVAL_REQUIRED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick={if(entry.route==SourceRoute.COVERR)coverr=true else onRoute(entry.route)},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){
                        Text(when(entry.access){SourceAccess.APPROVAL_REQUIRED->"View approval requirements";SourceAccess.CREATIVE->"Open video search";else->"Open collection browser"})
                    }
                }
            }
        }
    }
}
@Composable
internal fun CoverrApprovalCard(){
    val context=LocalContext.current
    var notice by remember{mutableStateOf("")}
    fun open(url:String){
        if(!CoverrApproval.officialLink(url))return
        runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
            .onFailure{notice="No browser available."}
    }
    PremiumSurface(modifier=Modifier.fillMaxWidth(),emphasized=true){
        Text("Coverr · Approval required",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.error)
        Text("Not enabled. StockFinder Pro combines stock discovery and editing; Coverr must confirm the intended use is permitted.",style=MaterialTheme.typography.bodyMedium)
        Text("Demo: "+CoverrApproval.DEMO_REQUESTS_PER_HOUR+" requests/hour · Production: "+CoverrApproval.PRODUCTION_REQUESTS_PER_HOUR+" requests/hour (eligible paid plan)",style=MaterialTheme.typography.labelMedium)
        Text("License reviewed "+CoverrApproval.REVIEW_DATE,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        CoverrApproval.requirements.forEach{requirement->Text("• "+requirement,style=MaterialTheme.typography.bodyMedium)}
        TextButton(onClick={open(CoverrApproval.LICENSE)},modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget)){Text("Read official license")}
        TextButton(onClick={open(CoverrApproval.DEVELOPERS)},modifier=Modifier.heightIn(min=PremiumPresentationTokens.touchTarget)){Text("Developer documentation")}
        OutlinedButton(onClick={open(CoverrApproval.CONTACT)},modifier=Modifier.fillMaxWidth().heightIn(min=PremiumPresentationTokens.touchTarget),shape=MaterialTheme.shapes.medium){Text("Contact Coverr for approval")}
        Text("No Coverr credentials, search, downloads or Studio use in this build.",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(notice.isNotBlank())Text(notice,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
    }
}
