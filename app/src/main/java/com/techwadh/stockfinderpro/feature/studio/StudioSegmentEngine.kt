package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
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
    // Media3 clipping/encoder timestamps can differ slightly from the requested range.
    // Keep a strict ceiling; never treat a substantially truncated segment as complete.
    fun durationTolerance(requested:Long):Long =
        if(requested>=3000L)200L else 150L
    fun validDuration(actual:Long,requested:Long)=actual>0&&requested>0&&
        kotlin.math.abs(actual-requested)<=durationTolerance(requested)
    fun acceptsRange(range:String?,status:Int)=status!=200||range==null||range.startsWith("bytes=0-")
    const val MAX_PREFIX_MS=60_000L
    fun recoverPrefix(start:Long,end:Long,message:String)=start>0&&end>start&&end<=MAX_PREFIX_MS&&message.contains("IllegalClippingException")
    fun choices(clip:Footage):List<Rendition>{
        val options=TransferPolicy.options(clip).filter{PreviewPolicy.compatibleMime(it.mime)&&it.width>0&&it.height>0}
        val first=PreviewPolicy.initial(options)?:return emptyList()
        return (listOf(first)+options.filter{it.url!=first.url&&minOf(it.width,it.height)<=minOf(first.width,first.height)}.sortedByDescending{it.width.toLong()*it.height}).distinctBy{it.url}.take(3)
    }
    fun failureType(error:Throwable):String=generateSequence(error){it.cause?.takeUnless{cause->cause===it}}.take(5).map{it.javaClass.simpleName.ifBlank{"Exception"}}.distinct().joinToString(" / ")

}

internal class SegmentFailure(message:String):Exception(message)

internal data class PreparedScene(val segment:RenderInputs.Segment,val bytesRead:Long)

/** User-initiated clipped remote reads, never a bulk source download. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class StudioSegmentEngine(private val context:Context){
    private val providers=FootageProviders(SecureHttp(),PixabayCache(context))
    private val credentials=CredentialStore(context)
    private val totalRead=AtomicLong(0)
    fun startBatch(){totalRead.set(0)}

    private suspend fun resolve(ref:StudioClip):Footage {
        val id=ref.key.substringAfter(':',"")
        val found=when(ref.key.substringBefore(':')){
            Provider.WIKIMEDIA.name->providers.wikimediaById(id)
            Provider.PIXABAY.name->{
                val key=withContext(Dispatchers.IO){credentials.read(Provider.PIXABAY.name)}
                    ?: error("Pixabay key missing")
                providers.pixabayById(id,key)
            }
            Provider.PEXELS.name->{val key=withContext(Dispatchers.IO){credentials.read(Provider.PEXELS.name)}?:error("Pexels key missing");providers.pexelsById(id,key)}
            else->null
        }?:error("Selected footage unavailable")
        check(found.key==ref.key&&SearchPolicy.sourceUrl(found.sourceUrl,found.provider)!=null){"Source identity changed"}
        check(found.license==ref.license&&found.restrictions==ref.restrictions){"License information changed; review and reselect footage"}
        return found
    }

    suspend fun prepare(scene:StudioScene,output:File,mute:Boolean,
        progress:(Int?,Long)->Unit):PreparedScene {
        val ref=scene.clip?:error("Select footage first")
        val length=scene.seconds*1000L
        val end=scene.sourceStartMs+length
        require(scene.seconds in 1..300&&scene.sourceStartMs in 0..StudioTimeline.MAX_START_MS)
        val clip=try{withTimeout(30000L){withContext(Dispatchers.IO){resolve(ref)}}}catch(e:TimeoutCancellationException){throw SegmentFailure("Source lookup timed out")}
        catch(e:CancellationException){throw e}catch(e:Exception){throw SegmentFailure("Source lookup: "+(if(e is ProviderFailure)e.safeMessage else if(e is IllegalStateException&&e.message in setOf("Pixabay key missing","Selected footage unavailable","Source identity changed","License information changed; review and reselect footage"))e.message else SegmentPolicy.failureType(e)))}
        val duration=StudioTimeline.durationMs(clip.duration)
        check(duration==null||end<=duration){"Selected source range exceeds duration"}
        val variants=SegmentPolicy.choices(clip)
        if(variants.isEmpty())throw SegmentFailure("No compatible MP4/WebM rendition")
        val bytes=AtomicLong(0)
        var last:SegmentFailure?=null
        for((index,variant) in variants.withIndex()){
            if(bytes.get()>=SegmentPolicy.MAX_READ_BYTES||totalRead.get()>=SegmentPolicy.MAX_PROJECT_READ_BYTES)break
            progress(null,bytes.get())
            try{return prepareVariant(scene,clip,variant,output,mute,bytes,progress)}
            catch(e:CancellationException){throw e}
            catch(e:SegmentFailure){
                last=e
                if(SegmentPolicy.recoverPrefix(scene.sourceStartMs,end,e.message.orEmpty())&&bytes.get()<SegmentPolicy.MAX_READ_BYTES&&totalRead.get()<SegmentPolicy.MAX_PROJECT_READ_BYTES){
                    progress(null,bytes.get())
                    try{return prepareVariant(scene,clip,variant,output,mute,bytes,progress,true)}
                    catch(cancel:CancellationException){throw cancel}
                    catch(recovery:SegmentFailure){last=recovery}
                }
                if(index==variants.lastIndex||last?.message.orEmpty().contains("budget",true)||last?.message.orEmpty().contains("storage",true))break
            }
        }
        throw last?:SegmentFailure("Segment network budget reached")
    }

    private suspend fun prepareVariant(scene:StudioScene,clip:Footage,variant:Rendition,output:File,mute:Boolean,
        bytes:AtomicLong,progress:(Int?,Long)->Unit,prefixRecovery:Boolean=false):PreparedScene {
        val length=scene.seconds*1000L
        val end=scene.sourceStartMs+length
        val remoteFile=if(prefixRecovery)File(output.parentFile,output.name+".prefix.mp4") else output
        val remoteStart=if(prefixRecovery)0L else scene.sourceStartMs
        var stage=if(prefixRecovery)"Prefix recovery" else "Network / setup"
        val networkNote=java.util.concurrent.atomic.AtomicReference("")
        val client=MediaClient.create().newBuilder().callTimeout(90,TimeUnit.SECONDS)
            .addNetworkInterceptor{chain->
                val response=chain.proceed(chain.request())
                if(!response.isSuccessful)networkNote.set("HTTP "+response.code)
                if(!SegmentPolicy.acceptsRange(chain.request().header("Range"),response.code)){
                    networkNote.set("Server did not honor seek range")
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
                                if(sceneBytes>SegmentPolicy.MAX_READ_BYTES||allBytes>SegmentPolicy.MAX_PROJECT_READ_BYTES){
                                    networkNote.set("Segment network budget reached")
                                    throw IOException("Segment network budget reached")
                                }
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
            if((output.parentFile?.usableSpace?:0L)<=64L*1024*1024)throw SegmentFailure("Insufficient temporary storage")
            stage=if(prefixRecovery)"Prefix recovery export" else "Remote clip export"
            remoteFile.delete();output.delete()
            withContext(Dispatchers.Main.immediate){
                val source=DefaultMediaSourceFactory(OkHttpDataSource.Factory(client))
                val assetLoader=ExoPlayerAssetLoader.Factory(context,DefaultDecoderFactory.Builder(context).build(),Clock.DEFAULT,source)
                val media=MediaItem.Builder().setUri(variant.url).setMimeType(variant.mime)
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(remoteStart).setEndPositionMs(end).build()).build()
                // Prepare the source range at native geometry. Final composition owns scaling/crop.
                val edited=EditedMediaItem.Builder(media).setRemoveAudio(mute).build()
                val complete=CompletableDeferred<Unit>()
                val transformer=Transformer.Builder(context).setAssetLoaderFactory(assetLoader)
                    .setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult){complete.complete(Unit)}
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            complete.completeExceptionally(SegmentFailure("Remote export code "+exportException.errorCode+" · "+SegmentPolicy.failureType(exportException)+networkNote.get().takeIf{it.isNotBlank()}?.let{" · "+it}.orEmpty()))
                        }
                    }).build()
                var success=false
                try{
                    transformer.start(edited,remoteFile.absolutePath)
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
            stage="Output validation"
            val remoteProbe=withContext(Dispatchers.IO){RenderInputs.probe(remoteFile)}
            val expectedRemote=end-remoteStart
            if(!SegmentPolicy.validDuration(remoteProbe.durationMs,expectedRemote))throw SegmentFailure("Output duration "+remoteProbe.durationMs+" ms; expected "+expectedRemote+" ms (±"+SegmentPolicy.durationTolerance(expectedRemote)+" ms allowed)")
            if(mute&&remoteProbe.audio)throw SegmentFailure("Prepared audio differs")
            // This record is only attribution metadata for the temporary output, never persisted in Transfers.
            val record=TransferRecord(TransferPolicy.id(clip.provider,clip.id,variant.url),UUID.randomUUID(),
                clip.provider,clip.id,clip.title,clip.creator,clip.sourceUrl,clip.license,clip.licenseUrl.orEmpty(),
                clip.credit,clip.restrictions,variant.url,variant.mime,variant.width,variant.height,
                variant.bytes,variant.expectedSha1,System.currentTimeMillis())
            val probe=if(prefixRecovery){
                stage="Local recovery trim"
                val input=RenderInputs.Segment(remoteFile,record,scene.sourceStartMs,minOf(end,remoteProbe.durationMs),remoteProbe,true)
                renderMovie(context,listOf(input),output,remoteProbe.width,remoteProbe.height,false,mute){p->progress(p,bytes.get())}
                withContext(Dispatchers.IO){RenderInputs.probe(output)}
            }else remoteProbe
            if(!SegmentPolicy.validDuration(probe.durationMs,length))throw SegmentFailure("Recovered duration "+probe.durationMs+" ms; expected "+length+" ms (±"+SegmentPolicy.durationTolerance(length)+" ms allowed)")
            if(mute&&probe.audio)throw SegmentFailure("Prepared audio differs")
            return PreparedScene(RenderInputs.Segment(output,record,0L,minOf(length,probe.durationMs),probe,true),bytes.get())
        }catch(e:TimeoutCancellationException){output.delete();throw SegmentFailure(stage+" timed out")}
        catch(e:CancellationException){output.delete();throw e}
        catch(e:SegmentFailure){output.delete();throw e}
        catch(e:Exception){output.delete();throw SegmentFailure(stage+" · "+SegmentPolicy.failureType(e)+networkNote.get().takeIf{it.isNotBlank()}?.let{" · "+it}.orEmpty())}
        finally{
            if(prefixRecovery)remoteFile.delete()
            // Socket cancellation/HTTPS shutdown can perform network I/O.
            // Never let cleanup override the actual export result or failure.
            withContext(NonCancellable + Dispatchers.IO){
                try{client.dispatcher.cancelAll()}
                catch(e:Exception){android.util.Log.w("StudioSegment","Call cleanup: "+SegmentPolicy.failureType(e))}
                try{client.connectionPool.evictAll()}
                catch(e:Exception){android.util.Log.w("StudioSegment","Pool cleanup: "+SegmentPolicy.failureType(e))}
            }
        }
    }
}
