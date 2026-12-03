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
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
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
        Column(modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Coverr access",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                TextButton(onClick={coverr=false}){Text("Back")}
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                item{CoverrApprovalCard()}
            }
        }
        return
    }
    Column(modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("MEDIA SOURCES",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                Text("Source directory",style=MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick=onClose){Text("Back")}
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            (listOf("ALL")+MediaKind.entries.map{it.name}).forEach{value->
                FilterChip(selected=kindName==value,onClick={kindName=value},label={Text(when(value){"ALL"->"All";"VIDEO"->"Video";"IMAGE"->"Images";else->"Audio"})})
            }
        }
        Button(onClick={combined=true},modifier=Modifier.fillMaxWidth()){Text("Combined catalog search")}
        Text(entries.size.toString()+" catalog entries · capabilities vary by source",style=MaterialTheme.typography.labelMedium)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=8.dp)){
            items(entries,key={it.id}){entry->
                WorkspaceCard(compact=true){
                    Text(entry.name,style=MaterialTheme.typography.titleMedium)
                    Text(entry.kinds.joinToString(" / "){it.name.lowercase(java.util.Locale.ROOT)}+" · "+(if(entry.needsKey)"API key" else "No API key"),
                        style=MaterialTheme.typography.labelSmall)
                    Text(entry.access.label,style=MaterialTheme.typography.bodySmall,
                        color=if(entry.access==SourceAccess.APPROVAL_REQUIRED)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick={if(entry.route==SourceRoute.COVERR)coverr=true else onRoute(entry.route)},modifier=Modifier.fillMaxWidth()){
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
    WorkspaceCard(compact=true){
        Text("Coverr · Approval required",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.error)
        Text("Not enabled. StockFinder Pro combines stock discovery and editing; Coverr must confirm the intended use is permitted.",style=MaterialTheme.typography.bodySmall)
        Text("Demo: "+CoverrApproval.DEMO_REQUESTS_PER_HOUR+" requests/hour · Production: "+CoverrApproval.PRODUCTION_REQUESTS_PER_HOUR+" requests/hour (eligible paid plan)",style=MaterialTheme.typography.labelMedium)
        Text("License reviewed "+CoverrApproval.REVIEW_DATE,style=MaterialTheme.typography.labelSmall)
        CoverrApproval.requirements.forEach{requirement->Text("• "+requirement,style=MaterialTheme.typography.bodySmall)}
        TextButton(onClick={open(CoverrApproval.LICENSE)}){Text("Read official license")}
        TextButton(onClick={open(CoverrApproval.DEVELOPERS)}){Text("Developer documentation")}
        OutlinedButton(onClick={open(CoverrApproval.CONTACT)},modifier=Modifier.fillMaxWidth()){Text("Contact Coverr for approval")}
        Text("No Coverr credentials, search, downloads or Studio use in this build.",style=MaterialTheme.typography.labelSmall)
        if(notice.isNotBlank())Text(notice,style=MaterialTheme.typography.bodySmall)
    }
}
