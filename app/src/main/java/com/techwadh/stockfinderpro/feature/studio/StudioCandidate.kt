package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
internal fun StudioCandidate(candidate:MatchCandidate,loader:ImageLoader,context:Context,selected:Boolean,reusedIn:List<Int>,preview:()->Unit,select:()->Unit) {
    val clip=candidate.footage
    Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainer,
        border=BorderStroke(if(selected)2.dp else 1.dp,if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f/9f).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surface),contentAlignment=Alignment.Center) {
                Text("Preview",style=MaterialTheme.typography.labelSmall)
                if(clip.thumbnail!=null)AsyncImage(model=remember(context,clip.thumbnail){ImageRequest.Builder(context).data(clip.thumbnail).crossfade(false).build()},contentDescription="Footage thumbnail",imageLoader=loader,contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize())
            }
            Text(clip.title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(clip.provider.label+" · "+clip.duration.toInt()+"s",style=MaterialTheme.typography.labelSmall)
            Surface(shape=MaterialTheme.shapes.small,color=if(candidate.strong)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh){
                Text(candidate.label,Modifier.padding(horizontal=6.dp,vertical=4.dp),style=MaterialTheme.typography.labelSmall,color=if(candidate.strong)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Evidence "+candidate.matched+"/"+candidate.total,style=MaterialTheme.typography.labelMedium)
            if(candidate.total>0)LinearProgressIndicator(progress={candidate.matched.toFloat()/candidate.total},modifier=Modifier.fillMaxWidth())
            if(candidate.matchedEvidence.isNotEmpty())Text("Found: "+candidate.matchedEvidence.joinToString(", "),style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(candidate.contextEvidence.isNotEmpty())Text("Context: "+candidate.contextEvidence.joinToString(", "),style=MaterialTheme.typography.labelSmall,maxLines=2)
            if(reusedIn.isNotEmpty())Text("Used in scene "+reusedIn.joinToString(", "),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
            if(candidate.missingEvidence.isNotEmpty()) Text("Missing: "+candidate.missingEvidence.joinToString(", "),style=MaterialTheme.typography.labelSmall,maxLines=2)
            if(candidate.tooShort) Text("Choose a longer clip or shorten scene",style=MaterialTheme.typography.labelSmall)
            Text(clip.license,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                OutlinedButton(onClick=preview,modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(2.dp)){Text("Preview",style=MaterialTheme.typography.labelSmall,maxLines=1)}
                Button(onClick=select,modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(2.dp)){Text(if(selected)"Selected" else if(reusedIn.isNotEmpty())"Reuse" else "Select",style=MaterialTheme.typography.labelSmall,maxLines=1)}
            }
        }
    }
}
