package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import android.media.MediaMetadataRetriever
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.transfer.TransferStore
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import java.io.File
import com.techwadh.stockfinderpro.core.assets.StoredMedia
import com.techwadh.stockfinderpro.core.assets.StoredMediaStore

/** Only locally verified downloads are eligible. Provider metadata is not proof of duration. */
internal object RenderInputs {
    data class Probe(val durationMs:Long,val audio:Boolean,val width:Int,val height:Int)
    data class LocalVideo(val sha256:String){init{require(sha256.matches(Regex("[0-9a-f]{64}")))}}
    data class Segment(val file:File,val record:TransferRecord?,val startMs:Long,val endMs:Long,val probe:Probe,val prepared:Boolean=false,val still:StoredMedia?=null,val localVideo:LocalVideo?=null)
    data class Plan(val segments:List<Segment>,val issues:List<String>,val byScene:Map<Int,Segment>)
    fun probe(file:File):Probe {
        require(file.isFile&&file.length()>0)
        val r=MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            fun read(k:Int)=r.extractMetadata(k)
            check(read(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)=="yes"){"No readable video track"}
            val duration=read(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            check(duration>0){"Unknown local duration"}
            val w=read(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h=read(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            check(w>0&&h>0){"Unknown video size"}
            val rotate=read(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            return Probe(duration,read(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)=="yes",if(rotate%180==0)w else h,if(rotate%180==0)h else w)
        }finally{r.release()}
    }
    fun plan(context:Context,p:StudioProject):Plan {
        val store=TransferStore(context)
        val vault=StoredMediaStore(File(context.filesDir,"creative_media_v1"))
        val keys=p.scenes.mapNotNull{it.clip?.key}.toSet()
        val all=store.records().asSequence()
            .filter{it.provider.name+":"+it.clipId in keys&&PreviewPolicy.compatibleMime(it.mime)}
            .filter{store.verified(it)}.groupBy{it.provider.name+":"+it.clipId}
            .mapValues{(_,records)->records.sortedByDescending{it.width.toLong()*it.height}}
        val segments=mutableMapOf<Int,Segment>()
        val issues=mutableListOf<String>()
        val probes=mutableMapOf<String,Probe?>()
        if(p.scenes.isEmpty())issues+="No scenes"
        if(p.scenes.sumOf{it.seconds}>600)issues+="Render limit is 10 minutes per project"
        p.scenes.forEachIndexed{i,scene->
            val ref=scene.clip
            val prefix="Scene ${i+1}: "
            val image=scene.image
            if(image!=null){
                val resolved=if(StudioImagePolicy.valid(scene))runCatching{vault.verifiedImage(image.id,image.sha256)}.getOrNull() else null
                if(resolved==null)issues+=prefix+"vault image missing, changed or invalid; reselect it"
                else{val (meta,file)=resolved;val duration=scene.seconds*1000L
                    segments[i]=Segment(file,null,0L,duration,Probe(duration,false,meta.width,meta.height),still=meta)}
                return@forEachIndexed
            }
            if(ref==null){issues+=prefix+"select media";return@forEachIndexed}
            val end=scene.sourceStartMs+scene.seconds*1000L
            val candidates=all[ref.key].orEmpty()
            val match=candidates.firstNotNullOfOrNull{record->
                val file=store.video(record)
                val info=if(probes.containsKey(record.id))probes[record.id] else runCatching{probe(file)}.getOrNull().also{probes[record.id]=it}
                info?.takeIf{scene.sourceStartMs>=0&&end<=it.durationMs&&end>scene.sourceStartMs}?.let{Segment(file,record,scene.sourceStartMs,end,it)}
            }
            if(match==null)issues+=prefix+if(candidates.isEmpty())"download a compatible MP4/WebM copy" else "local file unreadable or source range too long"
            else segments[i]=match
        }
        return Plan(segments.toSortedMap().values.toList(),issues,segments.toMap())
    }
}
