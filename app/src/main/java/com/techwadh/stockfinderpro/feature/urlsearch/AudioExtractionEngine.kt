package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

internal data class ExtractedAudio(val file:File,val format:AudioExportFormat,val bytes:Long,val sha256:String,val durationMs:Long,val startMs:Long,val endMs:Long){
    fun credits(media:PreparedLocalMedia)=media.credits()+"\nAudio extraction: "+format.label+"; source interval (ms): "+startMs+"–"+endMs+
        "\nAudio output SHA-256: "+sha256+"\nOutput duration (ms): "+durationMs
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object AudioExtractionEngine{
    fun sourceAudioMime(file:File):String?{
        val extractor=MediaExtractor()
        try{
            extractor.setDataSource(file.absolutePath)
            val audio=(0 until extractor.trackCount).map{extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)}
                .filter{it?.startsWith("audio/")==true}
            // Require an unambiguous track; no implicit selection among multiple languages.
            return audio.singleOrNull()
        }finally{extractor.release()}
    }
    suspend fun prepare(context:Context,media:PreparedLocalMedia,format:AudioExportFormat,start:Long,end:Long,folder:File,
        progress:(Int?)->Unit):ExtractedAudio{
        val target=File(folder,"extracted."+format.extension)
        var success=false
        try{
            val actual=withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(media.verified{operation.ensureActive()})
                val info=RenderInputs.probe(media.file)
                check(info.audio&&AudioExtractionPolicy.valid(format,start,end,info.durationMs,sourceAudioMime(media.file)))
                check(folder.isDirectory||folder.mkdirs())
                check(folder.usableSpace>=AudioExtractionPolicy.MAX_BYTES+UrlVideoPolicy.RESERVE)
                check(!target.exists())
                info
            }
            if(format==AudioExportFormat.M4A)renderAac(context,media.file,start,end,target,progress)
            else withContext(Dispatchers.IO){copyMp3(media.file,target,actual.durationMs){p->withContext(Dispatchers.Main.immediate){progress(p)}}}
            val result=withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                val extractor=MediaExtractor()
                val mime=try{
                    extractor.setDataSource(target.absolutePath)
                    check(extractor.trackCount==1)
                    requireNotNull(extractor.getTrackFormat(0).getString(MediaFormat.KEY_MIME))
                }finally{extractor.release()}
                val retriever=MediaMetadataRetriever()
                val duration=try{
                    retriever.setDataSource(target.absolutePath)
                    check(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)=="yes")
                    check(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)!="yes")
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0L
                }finally{retriever.release()}
                val size=target.length()
                check(AudioExtractionPolicy.outputValid(end-start,duration,size,mime,format))
                ExtractedAudio(target,format,size,requireNotNull(hashLocalMedia(target,size){operation.ensureActive()}),duration,start,end)
            }
            currentCoroutineContext().ensureActive()
            success=true
            return result
        }finally{if(!success)withContext(NonCancellable+Dispatchers.IO){target.delete()}}
    }
    private suspend fun renderAac(context:Context,source:File,start:Long,end:Long,target:File,progress:(Int?)->Unit)=withContext(Dispatchers.Main.immediate){
        val media=MediaItem.Builder().setUri(Uri.fromFile(source)).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(start).setEndPositionMs(end).build()).build()
        val complete=CompletableDeferred<Unit>()
        val transformer=Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object:Transformer.Listener{
                override fun onCompleted(composition:Composition,exportResult:ExportResult){complete.complete(Unit)}
                override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                    complete.completeExceptionally(IllegalStateException("Audio export failed"))
                }
            }).build()
        var done=false
        try{
            transformer.start(EditedMediaItem.Builder(media).setRemoveVideo(true).build(),target.absolutePath)
            val holder=ProgressHolder()
            withTimeout(AudioExtractionPolicy.MAX_TIME){
                while(!complete.isCompleted){
                    check(target.length()<=AudioExtractionPolicy.MAX_BYTES&&target.parentFile!!.usableSpace>=UrlVideoPolicy.RESERVE)
                    progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null)
                    delay(250)
                }
                complete.await()
            }
            done=true
        }finally{if(!done)runCatching{transformer.cancel()}}
    }
    /** Copy original MP3 access units only. No fake extension or AAC-to-MP3 encoding. */
    private suspend fun copyMp3(source:File,target:File,duration:Long,progress:suspend(Int)->Unit){
        withTimeout(AudioExtractionPolicy.MAX_TIME){
            val ex=MediaExtractor()
            try{
                ex.setDataSource(source.absolutePath)
                val index=(0 until ex.trackCount).single{ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)=="audio/mpeg"}
                ex.selectTrack(index)
                val buffer=ByteBuffer.allocate(1024*1024)
                val data=ByteArray(buffer.capacity())
                var total=0L
                var last=-1
                FileOutputStream(target).use{out->
                    while(true){
                        ensureActive()
                        val sampleTime=ex.sampleTime
                        if(sampleTime<0)break
                        check(ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED==0)
                        buffer.clear()
                        val n=ex.readSampleData(buffer,0)
                        if(n<0)break
                        check(n in 1..data.size)
                        total+=n
                        check(total<=AudioExtractionPolicy.MAX_BYTES&&target.parentFile!!.usableSpace>=UrlVideoPolicy.RESERVE)
                        buffer.position(0);buffer.get(data,0,n);out.write(data,0,n)
                        val p=(sampleTime/1000L*100/duration).toInt().coerceIn(0,99)
                        if(p!=last){last=p;progress(p)}
                        if(!ex.advance())break
                    }
                    check(total>0);out.fd.sync()
                }
            }finally{ex.release()}
        }
    }
}
