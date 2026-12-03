package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.common.Effect
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.transfer.TransferStore
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import kotlinx.coroutines.*
import java.io.File
import kotlin.math.abs

/** Only locally verified downloads are eligible. Provider metadata is not proof of duration. */
internal object RenderInputs {
    data class Probe(val durationMs:Long,val audio:Boolean,val width:Int,val height:Int)
    data class Segment(val file:File,val record:TransferRecord,val startMs:Long,val endMs:Long,val probe:Probe,val prepared:Boolean=false)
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
        val all=store.records().filter{store.verified(it)&&PreviewPolicy.compatibleMime(it.mime)}
        val segments=mutableMapOf<Int,Segment>()
        val issues=mutableListOf<String>()
        val probes=mutableMapOf<String,Probe?>()
        if(p.scenes.isEmpty())issues+="No scenes"
        if(p.scenes.sumOf{it.seconds}>600)issues+="Render limit is 10 minutes per project"
        p.scenes.forEachIndexed{i,scene->
            val ref=scene.clip
            val prefix="Scene ${i+1}: "
            if(ref==null){issues+=prefix+"select footage";return@forEachIndexed}
            val end=scene.sourceStartMs+scene.seconds*1000L
            val candidates=all.filter{it.provider.name+":"+it.clipId==ref.key}.sortedByDescending{it.width.toLong()*it.height}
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
internal object RenderGeometry {
    fun size(edge:Int,ratio:String):Pair<Int,Int> {
        require(edge in listOf(480,720,1080,2160))
        val long=if(edge==480)854 else edge*16/9
        return when(ratio){"9:16"->edge to long;"1:1"->edge to edge;"16:9"->long to edge;else->error("Invalid ratio")}
    }
    fun durationValid(actual:Long,expected:Long,count:Int)=actual>0&&abs(actual-expected)<=maxOf(750L,count*100L)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun editEffects(width:Int,height:Int,fill:Boolean,rotation:Int,mirror:Boolean,presentation:Boolean=true):List<Effect> = buildList {
    if(mirror) add(ScaleAndRotateTransformation.Builder().setScale(-1f,1f).build())
    if(rotation!=0) add(ScaleAndRotateTransformation.Builder().setRotationDegrees(rotation.toFloat()).build())
    if(presentation) add(Presentation.createForWidthAndHeight(width,height,
        if(fill)Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT))
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal suspend fun renderMovie(context:Context,segments:List<RenderInputs.Segment>,output:File,
    width:Int,height:Int,fill:Boolean,mute:Boolean,videoBitrate:Int?=null,rotation:Int=0,mirror:Boolean=false,backgroundAudio:Uri?=null,narration:NarrationAsset?=null,mix:StudioAudioMix?=null,visual:VisualEffectSettings=VisualEffectSettings(),captions:CaptionRender?=null,exportSettings:ExportSettings?=null,onExportStats:(ExportStats)->Unit={},timelineLengths:List<Long>?=null,progress:(Int?)->Unit) = withContext(Dispatchers.Main.immediate) {
    require(segments.isNotEmpty())
    require(rotation in listOf(0,90,180,270))
    require(mix!=null||(backgroundAudio==null&&narration==null)||mute){"Mute source audio to use replacement audio"}
    require(backgroundAudio==null||(narration==null&&mix==null)){"Choose one audio workflow"}
    val expected=segments.sumOf{it.endMs-it.startMs}
    val effectLengths=timelineLengths?:segments.map{it.endMs-it.startMs}
    require(effectLengths.all{it>0}&&effectLengths.sum()==expected)
    val profile=exportSettings
    if(profile!=null){
        val capability=withContext(Dispatchers.IO){EncoderCapabilities.check(width,height,profile)}
        check(capability.supported||!ExportPolicy.strict(minOf(width,height),profile)){capability.error?:"Unsupported export profile"}
    }
    require(mix!=null||mute||segments.all{it.probe.audio}||segments.none{it.probe.audio}){"Mixed audio sources: use Mute"}
    val levels=mix?.levels
    val headroom=if(levels==null)1f else AudioMixPolicy.headroom(if(!mute&&segments.any{it.probe.audio})levels.source.percent else 0,if(narration!=null)levels.voice.percent else 0,if(mix?.music!=null)levels.music.percent else 0)
    fun processors(level:TrackLevel?,duration:Long):List<androidx.media3.common.audio.AudioProcessor> = if(level==null)emptyList() else listOf(TrackGainProcessor(level,headroom,duration))
    check(segments.all{it.file.isFile})
    val items=segments.map{s->
        val media=MediaItem.Builder().setUri(Uri.fromFile(s.file)).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(s.startMs).setEndPositionMs(s.endMs).build()).build()
        val effects=editEffects(width,height,fill,rotation,mirror,
            !s.prepared||s.probe.width!=width||s.probe.height!=height||mirror||rotation!=0)
        EditedMediaItem.Builder(media).setRemoveAudio(mute).setEffects(Effects(if(mute||!s.probe.audio)emptyList() else processors(levels?.source,s.endMs-s.startMs),effects)).build()
    }
    val videoSequence=EditedMediaItemSequence.Builder(items).build()
    val sequences=buildList {
        add(videoSequence)
        if(narration!=null){
            val end=NarrationPolicy.endMs(narration.durationMs,expected)
            val media=MediaItem.Builder().setUri(Uri.fromFile(narration.file)).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setEndPositionMs(end).build()).build()
            val audio=EditedMediaItem.Builder(media).setRemoveVideo(true).setEffects(Effects(processors(levels?.voice,end),emptyList())).build()
            add(EditedMediaItemSequence.Builder(listOf(audio)).setIsLooping(false).build())
        }
        mix?.music?.let{music->
            val end=NarrationPolicy.endMs(music.durationMs,expected)
            val media=MediaItem.Builder().setUri(Uri.fromFile(music.file)).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setEndPositionMs(end).build()).build()
            val audio=EditedMediaItem.Builder(media).setRemoveVideo(true).setEffects(Effects(processors(mix.levels.music,end),emptyList())).build()
            add(EditedMediaItemSequence.Builder(listOf(audio)).setIsLooping(mix.levels.loopMusic).build())
        }
        if(backgroundAudio!=null) {
            val audio=EditedMediaItem.Builder(MediaItem.fromUri(backgroundAudio)).setRemoveVideo(true).build()
            add(EditedMediaItemSequence.Builder(listOf(audio)).setIsLooping(true).build())
        }
    }
    val expectAudio=backgroundAudio!=null||narration!=null||mix?.music!=null||(!mute&&segments.any{it.probe.audio})
    val composition=Composition.Builder(sequences).experimentalSetForceAudioTrack(mix!=null&&expectAudio)
        .setEffects(Effects(emptyList(),StudioVideoEffects.build(visual,effectLengths)+
            StudioCaptionEffects.build(captions,effectLengths,width,height)+
            (profile?.fps?.takeIf{it>0}?.let{listOf(androidx.media3.effect.FrameDropEffect.createDefaultFrameDropEffect(it.toFloat()))}?:emptyList()))).build()
    val complete=CompletableDeferred<ExportResult>()
    val builder=Transformer.Builder(context).setVideoMimeType(profile?.codec?.mime?:MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
    val targetBitrate=profile?.bitrate?:videoBitrate
    if(profile!=null||targetBitrate!=null){
        val factory=DefaultEncoderFactory.Builder(context)
        if(profile!=null)factory.setEnableFallback(!ExportPolicy.strict(minOf(width,height),profile))
        if(targetBitrate!=null){
            require(targetBitrate in 250_000..(if(profile!=null)60_000_000 else 20_000_000))
            factory.setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(targetBitrate).build())
        }
        builder.setEncoderFactory(factory.build())
    }
    val transformer=builder.addListener(object:Transformer.Listener{
            override fun onCompleted(composition:Composition,exportResult:ExportResult){complete.complete(exportResult)}
            override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){complete.completeExceptionally(IllegalStateException("Encoder or decoder failed (${exportException.errorCode})"))}
        }).build()
    var success=false
    try {
        transformer.start(composition,output.absolutePath)
        val holder=ProgressHolder()
        val exportResult=withTimeout(20*60*1000L){
            while(!complete.isCompleted){
                progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null)
                delay(250)
            }
            complete.await()
        }
        val actual=withContext(Dispatchers.IO){RenderInputs.probe(output)}
        check(RenderGeometry.durationValid(actual.durationMs,expected,segments.size)){"Output duration validation failed"}
        check(actual.width==width&&actual.height==height){"Output dimensions differ from request"}
        check(if(mix!=null)actual.audio==expectAudio else if(backgroundAudio!=null||narration!=null)actual.audio else !mute||!actual.audio){"Output audio validation failed"}
        if(profile!=null){
            val mime=withContext(Dispatchers.IO){EncoderCapabilities.videoMime(output)}
            check(mime==profile.codec.mime){"Output codec differs from selected profile"}
            val fps=ExportPolicy.averageFps(exportResult.videoFrameCount,actual.durationMs)
            if(profile.fps>0&&fps!=null&&actual.durationMs>=2000L)check(fps<=profile.fps+maxOf(2.0,profile.fps*.1)){"Output FPS exceeds selected cap"}
            onExportStats(ExportStats(mime,exportResult.videoFrameCount,fps,exportResult.averageVideoBitrate.takeIf{it>0},exportResult.videoEncoderName))
        }
        success=true
    }finally{
        if(!success){runCatching{transformer.cancel()};output.delete()}
    }
}
