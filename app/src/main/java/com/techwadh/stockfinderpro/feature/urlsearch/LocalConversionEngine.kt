package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

internal data class ConversionInput(val file:File,val container:ConversionContainer,val bytes:Long,val sha256:String,
    val probe:RenderInputs.Probe,val videoMime:String,val audioMime:String?)
internal data class ConvertedLocalVideo(override val file:File,val source:ConversionInput,
    override val localBytes:Long,override val sha256:String,override val probe:RenderInputs.Probe):PreparedLocalMedia{
    override val sourceHost get()="Local "+source.container.label+" file"
    override fun credits()="Local source container: "+source.container.label+
        "\nSource SHA-256: "+source.sha256+"\nSource bytes: "+source.bytes+
        "\nConverted MP4 SHA-256: "+sha256+"\nOutput bytes: "+localBytes+
        "\nUser confirmed authorization; source rights not independently verified."
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object LocalConversionEngine{
    private data class Tracks(val video:List<String>,val audio:List<String>)
    private fun tracks(file:File):Tracks{
        val ex=MediaExtractor()
        try{
            ex.setDataSource(file.absolutePath)
            check(ex.drmInitData==null)
            val video=mutableListOf<String>();val audio=mutableListOf<String>()
            for(i in 0 until ex.trackCount){
                val mime=ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?:error("Missing track MIME")
                if(mime.startsWith("video/"))video+=mime
                else if(mime.startsWith("audio/"))audio+=mime
            }
            return Tracks(video,audio)
        }finally{ex.release()}
    }
    suspend fun prepareInput(context:Context,uri:Uri,folder:File,onBytes:(Long)->Unit):ConversionInput=withContext(Dispatchers.IO){
        require(uri.scheme=="content")
        check(folder.isDirectory||folder.mkdirs())
        check(folder.usableSpace>=UrlVideoPolicy.RESERVE)
        val raw=File(folder,UUID.randomUUID().toString()+".input")
        var target:File?=null
        var success=false
        try{
            val operation=currentCoroutineContext()
            var count=0L
            withTimeout(180_000L){
                (context.contentResolver.openInputStream(uri)?:error("Source unavailable")).use{input->
                    FileOutputStream(raw).use{out->
                        val buffer=ByteArray(64*1024)
                        var last=0L
                        while(true){
                            ensureActive()
                            val n=input.read(buffer)
                            if(n<0)break
                            if(n==0)continue
                            count+=n
                            check(count<=LocalConversionPolicy.MAX_INPUT&&folder.usableSpace>=UrlVideoPolicy.RESERVE+n)
                            out.write(buffer,0,n)
                            if(count-last>=1024*1024){last=count;withContext(Dispatchers.Main.immediate){onBytes(count)}}
                        }
                        out.fd.sync()
                    }
                }
            }
            check(count>0&&raw.length()==count)
            val header=raw.inputStream().use{input->
                val b=ByteArray(minOf(count,LocalConversionPolicy.HEADER_BYTES.toLong()).toInt())
                var p=0
                while(p<b.size){val n=input.read(b,p,b.size-p);check(n>0);p+=n}
                b
            }
            val container=requireNotNull(LocalConversionPolicy.container(header))
            val file=File(folder,UUID.randomUUID().toString()+"."+container.extension)
            target=file
            check(raw.renameTo(file))
            val probe=RenderInputs.probe(file)
            val tracks=tracks(file)
            check(LocalConversionPolicy.eligible(count,probe.durationMs,probe.width,probe.height))
            check(LocalConversionPolicy.sourceTracks(tracks.video,tracks.audio)&&probe.audio==tracks.audio.isNotEmpty())
            val hash=requireNotNull(hashLocalMedia(file,count){operation.ensureActive()})
            ensureActive();success=true
            ConversionInput(file,container,count,hash,probe,tracks.video.single(),tracks.audio.singleOrNull())
        }finally{raw.delete();if(!success)target?.delete()}
    }
    suspend fun convert(context:Context,input:ConversionInput,folder:File,progress:(Int?)->Unit):ConvertedLocalVideo{
        val output=File(folder,"converted.mp4")
        var success=false
        try{
            withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                check(hashLocalMedia(input.file,input.bytes){operation.ensureActive()}==input.sha256)
                check(folder.usableSpace>=UrlVideoPolicy.RESERVE+LocalConversionPolicy.MAX_OUTPUT)
                check(!output.exists())
            }
            withContext(Dispatchers.Main.immediate){
                val done=CompletableDeferred<Unit>()
                val transformer=Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult){done.complete(Unit)}
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            done.completeExceptionally(IllegalStateException("Conversion failed"))
                        }
                    }).build()
                var completed=false
                try{
                    transformer.start(EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(input.file))).build(),output.absolutePath)
                    val holder=ProgressHolder()
                    withTimeout(LocalConversionPolicy.MAX_TIME_MS){
                        while(!done.isCompleted){
                            check(output.length()<=LocalConversionPolicy.MAX_OUTPUT&&folder.usableSpace>=UrlVideoPolicy.RESERVE)
                            progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null)
                            delay(250)
                        }
                        done.await()
                    }
                    completed=true
                }finally{if(!completed)runCatching{transformer.cancel()}}
            }
            val result=withContext(Dispatchers.IO){
                val operation=currentCoroutineContext()
                val probe=RenderInputs.probe(output)
                val tracks=tracks(output)
                val size=output.length()
                check(LocalConversionPolicy.outputValid(input.probe.durationMs,probe.durationMs,size))
                check(probe.width==input.probe.width&&probe.height==input.probe.height&&probe.audio==input.probe.audio)
                check(LocalConversionPolicy.outputTracks(tracks.video,tracks.audio,input.probe.audio))
                val hash=requireNotNull(hashLocalMedia(output,size){operation.ensureActive()})
                ConvertedLocalVideo(output,input,size,hash,probe)
            }
            currentCoroutineContext().ensureActive();success=true
            return result
        }finally{if(!success)withContext(NonCancellable+Dispatchers.IO){output.delete()}}
    }
}
