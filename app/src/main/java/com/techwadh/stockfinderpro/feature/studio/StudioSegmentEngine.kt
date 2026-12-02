package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import com.techwadh.stockfinderpro.core.media.MediaClient
import com.techwadh.stockfinderpro.core.media.PreviewPolicy
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.core.transfer.TransferPolicy
import com.techwadh.stockfinderpro.core.transfer.TransferRecord
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

internal object SegmentPolicy {
    const val MAX_READ_BYTES=128L*1024*1024
    const val MAX_PROJECT_READ_BYTES=512L*1024*1024
    fun validDuration(actual:Long,requested:Long)=actual>0&&requested>0&&
        kotlin.math.abs(actual-requested)<=150L
    fun acceptsRange(range:String?,status:Int)=status!=200||range==null||range.startsWith("bytes=0-")
    fun choose(clip:Footage):Rendition?=PreviewPolicy.initial(TransferPolicy.options(clip).filter{
        PreviewPolicy.compatibleMime(it.mime)&&it.width>0&&it.height>0
    })
}

internal data class PreparedScene(val segment:RenderInputs.Segment,val bytesRead:Long)

/** User-initiated clipped remote reads, never a bulk source download. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class StudioSegmentEngine(private val context:Context){
    private val providers=FootageProviders(SecureHttp(),PixabayCache(context))
    private val credentials=CredentialStore(context)
    private val totalRead=AtomicLong(0)

    private suspend fun resolve(ref:StudioClip):Footage {
        val id=ref.key.substringAfter(':',"")
        val found=when(ref.key.substringBefore(':')){
            Provider.WIKIMEDIA.name->providers.wikimediaById(id)
            Provider.PIXABAY.name->{
                val key=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                    ?: error("Pixabay key missing")
                providers.pixabayById(id,key)
            }
            else->null
        }?:error("Selected footage unavailable")
        check(found.key==ref.key&&SearchPolicy.sourceUrl(found.sourceUrl,found.provider)!=null){"Source identity changed"}
        check(found.license==ref.license&&found.restrictions==ref.restrictions){"License information changed; review and reselect footage"}
        return found
    }

    suspend fun prepare(scene:StudioScene,output:File,width:Int,height:Int,fill:Boolean,mute:Boolean,
        progress:(Int?,Long)->Unit):PreparedScene {
        val ref=scene.clip?:error("Select footage first")
        val length=scene.seconds*1000L
        val end=scene.sourceStartMs+length
        require(scene.seconds in 1..300&&scene.sourceStartMs in 0..StudioTimeline.MAX_START_MS)
        val clip=withTimeout(30000L){resolve(ref)}
        val duration=StudioTimeline.durationMs(clip.duration)
        check(duration==null||end<=duration){"Selected source range exceeds duration"}
        val variant=SegmentPolicy.choose(clip)?:error("No compatible MP4/WebM rendition")
        val bytes=AtomicLong(0)
        val client=MediaClient.create().newBuilder().callTimeout(90,TimeUnit.SECONDS)
            .addNetworkInterceptor{chain->
                val response=chain.proceed(chain.request())
                if(!SegmentPolicy.acceptsRange(chain.request().header("Range"),response.code)){
                    response.close()
                    throw IOException("Server did not honor seek range")
                }
                val body=response.body
                if(body==null||!response.isSuccessful)response else response.newBuilder().body(object:ResponseBody(){
                    private val counted=object:ForwardingSource(body.source()){
                        override fun read(sink:Buffer,byteCount:Long):Long {
                            val n=super.read(sink,byteCount)
                            if(n>0){
                                val sceneBytes=bytes.addAndGet(n)
                                val allBytes=totalRead.addAndGet(n)
                                if(sceneBytes>SegmentPolicy.MAX_READ_BYTES||allBytes>SegmentPolicy.MAX_PROJECT_READ_BYTES)
                                    throw IOException("Segment network budget reached")
                            }
                            return n
                        }
                    }.buffer()
                    override fun contentType()=body.contentType()
                    override fun contentLength()=body.contentLength()
                    override fun source():BufferedSource=counted
                }).build()
            }.build()
        try {
            check((output.parentFile?.usableSpace?:0L)>64L*1024*1024){"Insufficient temporary storage"}
            output.delete()
            withContext(Dispatchers.Main.immediate){
                val source=DefaultMediaSourceFactory(OkHttpDataSource.Factory(client))
                val assetLoader=ExoPlayerAssetLoader.Factory(context,DefaultDecoderFactory.Builder(context).build(),Clock.DEFAULT,source)
                val media=MediaItem.Builder().setUri(variant.url).setMimeType(variant.mime)
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(scene.sourceStartMs).setEndPositionMs(end).build()).build()
                val layout=if(fill)Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT
                val edited=EditedMediaItem.Builder(media).setRemoveAudio(mute).setEffects(Effects(emptyList(),
                    listOf(Presentation.createForWidthAndHeight(width,height,layout)))).build()
                val complete=CompletableDeferred<Unit>()
                val transformer=Transformer.Builder(context).setAssetLoaderFactory(assetLoader)
                    .setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult){complete.complete(Unit)}
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            complete.completeExceptionally(IllegalStateException("Remote clipping failed ("+exportException.errorCode+")"))
                        }
                    }).build()
                var success=false
                try{
                    transformer.start(edited,output.absolutePath)
                    val holder=ProgressHolder()
                    withTimeout(5*60*1000L){
                        while(!complete.isCompleted){
                            progress(if(transformer.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)holder.progress else null,bytes.get())
                            delay(250)
                        }
                        complete.await()
                    }
                    success=true
                }finally{if(!success)runCatching{transformer.cancel()}}
            }
            val probe=withContext(Dispatchers.IO){RenderInputs.probe(output)}
            check(SegmentPolicy.validDuration(probe.durationMs,length)){"Prepared duration differs from selected range"}
            check(probe.width==width&&probe.height==height){"Prepared dimensions differ"}
            check(!mute||!probe.audio){"Prepared audio differs"}
            // This record is only attribution metadata for the temporary output, never persisted in Transfers.
            val record=TransferRecord(TransferPolicy.id(clip.provider,clip.id,variant.url),UUID.randomUUID(),
                clip.provider,clip.id,clip.title,clip.creator,clip.sourceUrl,clip.license,clip.licenseUrl.orEmpty(),
                clip.credit,clip.restrictions,variant.url,variant.mime,variant.width,variant.height,
                variant.bytes,variant.expectedSha1,System.currentTimeMillis())
            return PreparedScene(RenderInputs.Segment(output,record,0L,minOf(length,probe.durationMs),probe,true),bytes.get())
        }catch(e:Throwable){output.delete();throw e}
        finally{client.dispatcher.cancelAll();client.connectionPool.evictAll()}
    }
}
