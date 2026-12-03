package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

internal data class NarrationAsset(val file:File,val name:String,val durationMs:Long,val recorded:Boolean)

/** All UI state and player/recorder calls are main-confined. File copies and probes use IO. */
internal class NarrationSession(private val context:Context,private val folder:File,private val scope:CoroutineScope,private val trackName:String="Narration",
    private val store:ProjectAudioStore?=null,private val projectId:String?=null,private val track:ProjectAudioTrack=ProjectAudioTrack.VOICE) {
    var asset by mutableStateOf<NarrationAsset?>(null); private set
    var recording by mutableStateOf(false); private set
    var working by mutableStateOf(false); private set
    var playing by mutableStateOf(false); private set
    var elapsed by mutableLongStateOf(0L); private set
    var message by mutableStateOf(""); private set
    private var recorder:MediaRecorder?=null
    private var pending:File?=null
    private var player:ExoPlayer?=null
    private var task:Job?=null
    private var ticker:Job?=null
    private var started=0L
    private var closed=false
    val persistent get()=store!=null&&projectId!=null
    var missingSaved by mutableStateOf(false); private set
    val busy get()=recording||working
    fun restore(){
        if(!persistent||closed||busy)return
        working=true;message="Checking saved audio…"
        task=scope.launch{
            try{
                val next=withContext(Dispatchers.IO){store!!.load(projectId!!,track)?.let{probe(it.file,it.name,it.recorded)}}
                if(!closed){asset=next;missingSaved=false;message=if(next==null)"" else trackName+" restored from project"}
            }catch(e:CancellationException){throw e}
            catch(_:Exception){missingSaved=true;message="Saved audio unavailable. Replace or remove the attachment."}
            finally{working=false;task=null}
        }
    }
    private suspend fun persist(next:NarrationAsset):NarrationAsset=withContext(Dispatchers.IO){
        if(persistent)store!!.attach(projectId!!,track,next){ensureActive()} else next
    }
    fun notify(text:String){message=text}
    private fun newFile(ext:String)=File(folder,"narration_"+UUID.randomUUID()+"."+ext)
    private fun ensureRoom(){
        check(folder.isDirectory||folder.mkdirs()){"Cannot create narration workspace"}
        check(folder.usableSpace>NarrationPolicy.FREE_RESERVE){"Not enough temporary storage"}
    }
    private fun probe(file:File,name:String,recorded:Boolean):NarrationAsset {
        require(file.isFile&&file.length() in 1..NarrationPolicy.MAX_BYTES){"Invalid audio file size"}
        val r=MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            check(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)=="yes"&&
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)!="yes"){"Choose an audio-only file"}
            val ms=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0
            check(NarrationPolicy.validDuration(ms)){"Audio must be 0.25 seconds to 10 minutes"}
            return NarrationAsset(file,name.take(100),ms,recorded)
        }finally{r.release()}
    }
    private fun replace(next:NarrationAsset){
        stopPlayback()
        val old=asset
        asset=next;missingSaved=false;message=trackName+if(persistent)" saved to project" else " ready (temporary draft)"
        if(!persistent)old?.file?.delete()
    }
    fun importAudio(uri:Uri){
        if(closed||busy)return
        stopPlayback();working=true;message="Importing audio…"
        val file=newFile("audio")
        task=scope.launch{
            try {
                val next=withContext(Dispatchers.IO){
                    ensureRoom()
                    val name=context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)
                        ?.use{if(it.moveToFirst())it.getString(0)else null}?.takeIf{it.isNotBlank()}?:"Imported "+trackName.lowercase()
                    val input=context.contentResolver.openInputStream(uri)?:error("Cannot open audio")
                    input.use{stream->file.outputStream().use{out->
                        val buffer=ByteArray(64*1024);var total=0L
                        while(true){
                            ensureActive()
                            val n=stream.read(buffer);if(n<0)break
                            total+=n
                            check(NarrationPolicy.validCopy(total,folder.usableSpace-n)){"Audio exceeds storage or 128 MiB limit"}
                            out.write(buffer,0,n)
                        }
                    }}
                    probe(file,name,false)
                }
                val saved=persist(next)
                if(!closed)replace(saved)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){message=e.message?.take(160)?:"Audio import failed"}
            finally{if(asset?.file!=file)file.delete();working=false;task=null}
        }
    }
    @Suppress("DEPRECATION")
    fun startRecording(){
        if(closed||busy)return
        if(context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            message="Microphone permission required";return
        }
        stopPlayback()
        val file=newFile("m4a")
        var r:MediaRecorder?=null
        try {
            ensureRoom()
            val instance=if(Build.VERSION.SDK_INT>=31)MediaRecorder(context)else MediaRecorder()
            r=instance
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioSamplingRate(44100)
            instance.setAudioChannels(1)
            instance.setAudioEncodingBitRate(128000)
            // Safety limits exceed the UI stop by a small margin; discard unexpected limit/error.
            instance.setMaxDuration(605000)
            instance.setMaxFileSize(NarrationPolicy.MAX_BYTES)
            instance.setOutputFile(file.absolutePath)
            instance.setOnErrorListener{_,_,_->abortRecording("Recording interrupted. Previous narration retained.")}
            instance.setOnInfoListener{_,what,_->if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)abortRecording("Recording limit reached; please record again.")}
            instance.prepare();instance.start()
            recorder=instance;pending=file;recording=true;started=SystemClock.elapsedRealtime();elapsed=0L
            message="Recording microphone…"
            ticker=scope.launch{
                while(recording){
                    delay(100)
                    elapsed=SystemClock.elapsedRealtime()-started
                    if(elapsed>=NarrationPolicy.MAX_MS-500L){stopRecording();break}
                }
            }
        }catch(e:Exception){
            runCatching{r?.release()};file.delete();message="Could not start microphone. Check permission or another active recorder."
        }
    }
    private fun releaseRecorder(stop:Boolean):Boolean{
        val r=recorder;recorder=null
        ticker?.cancel();ticker=null;recording=false
        if(r==null)return false
        val ok=if(stop)runCatching{r.stop()}.isSuccess else false
        runCatching{r.release()}
        return ok
    }
    fun abortRecording(reason:String){
        if(!recording)return
        releaseRecorder(true);pending?.delete();pending=null;message=reason
    }
    fun stopRecording(){
        if(!recording)return
        val file=pending;pending=null
        if(!releaseRecorder(true)||file==null){file?.delete();message="Recording too short or interrupted. Try again.";return}
        working=true;message="Checking recording…"
        task=scope.launch{
            try{
                val next=withContext(Dispatchers.IO){probe(file,"Microphone recording",true)}
                val saved=persist(next)
                if(!closed)replace(saved)
            }catch(e:CancellationException){throw e}
            catch(_:Exception){message="Recording invalid or too short. Previous narration retained."}
            finally{if(asset?.file!=file)file.delete();working=false;task=null}
        }
    }
    fun play(volume:Float=1f){
        val current=asset?:return
        if(closed||busy)return
        if(playing){stopPlayback();return}
        stopPlayback()
        try{
            val p=ExoPlayer.Builder(context).build()
            player=p
            p.volume=volume.coerceIn(0f,1f)
            p.addListener(object:Player.Listener{
                override fun onPlaybackStateChanged(state:Int){
                    if(state==Player.STATE_ENDED&&player===p)stopPlayback()
                }
                override fun onPlayerError(error:PlaybackException){
                    if(player===p){stopPlayback();message="Narration playback unavailable"}
                }
            })
            p.setMediaItem(MediaItem.fromUri(Uri.fromFile(current.file)))
            playing=true;p.prepare();p.play()
        }catch(_:Exception){stopPlayback();message="Narration playback unavailable"}
    }
    fun stopPlayback(){
        val p=player;player=null;playing=false
        runCatching{p?.release()}
    }
    fun remove(){
        if(busy)return
        stopPlayback()
        if(!persistent){asset?.file?.delete();asset=null;missingSaved=false;message=trackName+" removed";return}
        working=true
        task=scope.launch{
            try{
                withContext(Dispatchers.IO){store!!.remove(projectId!!,track)}
                asset=null;missingSaved=false;message=trackName+" removed from project"
            }catch(e:CancellationException){throw e}
            catch(_:Exception){message="Could not remove saved audio. Attachment retained."}
            finally{working=false;task=null}
        }
    }
    fun onBackground(){stopPlayback();abortRecording("Recording stopped when leaving Studio. Previous narration retained.")}
    fun close(){
        closed=true;onBackground();task?.cancel()
        val running=task
        if(running!=null&&!running.isCompleted)running.invokeOnCompletion{folder.deleteRecursively()}
        else folder.deleteRecursively()
    }
}
