package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import androidx.compose.foundation.background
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
    Surface(shape=RoundedCornerShape(10.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(6.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f/9f).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surface),contentAlignment=Alignment.Center) {
                Text("Preview",style=MaterialTheme.typography.labelSmall)
                if(clip.thumbnail!=null)AsyncImage(model=remember(context,clip.thumbnail){ImageRequest.Builder(context).data(clip.thumbnail).crossfade(false).build()},contentDescription="Footage thumbnail",imageLoader=loader,contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize())
            }
            Text(clip.title,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(clip.provider.label+" · "+clip.duration.toInt()+"s",style=MaterialTheme.typography.labelSmall)
            Text(candidate.label,style=MaterialTheme.typography.labelSmall,color=if(candidate.strong)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Evidence "+candidate.matched+"/"+candidate.total,style=MaterialTheme.typography.labelMedium)
            if(candidate.total>0)LinearProgressIndicator(progress={candidate.matched.toFloat()/candidate.total},modifier=Modifier.fillMaxWidth())
            if(candidate.matchedEvidence.isNotEmpty())Text("Found: "+candidate.matchedEvidence.joinToString(", "),style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(candidate.contextEvidence.isNotEmpty())Text("Context: "+candidate.contextEvidence.joinToString(", "),style=MaterialTheme.typography.labelSmall,maxLines=2)
            if(reusedIn.isNotEmpty())Text("Used in scene "+reusedIn.joinToString(", "),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
            if(candidate.missingEvidence.isNotEmpty()) Text("Missing: "+candidate.missingEvidence.joinToString(", "),style=MaterialTheme.typography.labelSmall,maxLines=2)
            if(candidate.tooShort) Text("Choose a longer clip or shorten scene",style=MaterialTheme.typography.labelSmall)
            Text(clip.license,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                TextButton(onClick=preview,modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text("Preview",style=MaterialTheme.typography.labelSmall,maxLines=1)}
                OutlinedButton(onClick=select,modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text(if(selected)"Selected" else if(reusedIn.isNotEmpty())"Reuse" else "Select",style=MaterialTheme.typography.labelSmall,maxLines=1)}
            }
        }
    }
}
