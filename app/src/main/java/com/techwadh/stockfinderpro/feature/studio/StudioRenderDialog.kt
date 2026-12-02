package com.techwadh.stockfinderpro.feature.studio

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File

@Composable
fun StudioRenderDialog(project:StudioProject,onClose:()->Unit){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var plan by remember{mutableStateOf<RenderInputs.Plan?>(null)}
    var checking by remember{mutableStateOf(true)}
    var job by remember{mutableStateOf<Job?>(null)}
    var running by remember{mutableStateOf(false)}
    var saving by remember{mutableStateOf(false)}
    var progress by remember{mutableStateOf<Int?>(null)}
    var result by remember{mutableStateOf<File?>(null)}
    var message by remember{mutableStateOf("")}
    var ratio by remember{mutableStateOf("16:9")}
    var edge by remember{mutableIntStateOf(720)}
    var fill by remember{mutableStateOf(false)}
    var mute by remember{mutableStateOf(true)}
    var approved by remember{mutableStateOf(false)}
    val folder=remember{File(context.cacheDir,"render_"+java.util.UUID.randomUUID()).apply{mkdirs()}}
    DisposableEffect(folder){onDispose{folder.deleteRecursively()}}
    suspend fun checkInputs(){
        checking=true
        try{plan=withContext(Dispatchers.IO){RenderInputs.plan(context,project)}}
        catch(e:CancellationException){throw e}catch(_:Exception){message="Could not inspect local files"}
        finally{checking=false}
    }
    LaunchedEffect(project){checkInputs()}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")){uri->
        val file=result
        if(uri!=null&&file!=null){
            saving=true
            scope.launch{
                try{
                    withContext(Dispatchers.IO){
                        val copied=(context.contentResolver.openOutputStream(uri,"w")?:error("No output stream")).use{out->file.inputStream().use{it.copyTo(out)}}
                        check(copied==file.length())
                    }
                    message="MP4 exported. Save the credits separately."
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Export failed; retry with a new destination."}
                finally{saving=false}
            }
        }
    }
    val credits=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null){
            saving=true
            scope.launch{
                try{
                    val report=buildString{
                        appendLine(StudioCodec.report(project))
                        appendLine("Rendered sources:")
                        plan?.segments?.forEachIndexed{i,s->
                            appendLine("Scene ${i+1}: ${s.record.title}")
                            appendLine("Source: ${s.record.source}")
                            appendLine("Creator: ${s.record.creator}")
                            appendLine("License: ${s.record.license} ${s.record.licenseUrl}")
                            appendLine("Credit: ${s.record.credit}")
                            appendLine("Restrictions: ${s.record.restrictions}")
                        }
                    }
                    withContext(Dispatchers.IO){(context.contentResolver.openOutputStream(uri,"w")?:error("No stream")).use{it.write(report.toByteArray(Charsets.UTF_8))}}
                    message="Credits exported"
                }catch(e:CancellationException){throw e}catch(_:Exception){message="Credits export failed"}
                finally{saving=false}
            }
        }
    }
    val busy=running||checking||saving
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Render storyboard")},text={
        Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Local MP4 · H.264 · selected timeline ranges",style=MaterialTheme.typography.bodySmall)
            if(checking)LinearProgressIndicator(Modifier.fillMaxWidth())
            plan?.let{p->
                Text("${p.segments.size}/${project.scenes.size} local scenes ready",style=MaterialTheme.typography.titleSmall)
                p.issues.forEach{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
                if(p.issues.isNotEmpty())TextButton(enabled=!busy,onClick={scope.launch{checkInputs()}}){Text("Recheck downloads")}
            }
            Text("Aspect ratio",style=MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf("16:9","9:16","1:1").forEach{v->FilterChip(selected=ratio==v,onClick={ratio=v},label={Text(v)},enabled=!busy&&result==null)}
            }
            Text("Resolution",style=MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf(480,720,1080).forEach{v->FilterChip(selected=edge==v,onClick={edge=v},label={Text(v.toString()+"p")},enabled=!busy&&result==null)}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                FilterChip(selected=!fill,onClick={fill=false},label={Text("Fit")},enabled=!busy&&result==null)
                FilterChip(selected=fill,onClick={fill=true},label={Text("Fill / crop")},enabled=!busy&&result==null)
                FilterChip(selected=mute,onClick={mute=!mute},label={Text("Mute")},enabled=!busy&&result==null)
            }
            val mixed=plan?.segments?.let{it.any{v->v.probe.audio}&&it.any{v->!v.probe.audio}}==true
            if(mixed&&!mute)Text("Mixed audio tracks require Mute in this build.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall)
            Row{
                Checkbox(checked=approved,onCheckedChange={approved=it},enabled=!busy&&result==null)
                Text("I reviewed the footage and licenses and will export only permitted edits.",style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=12.dp))
            }
            if(running){val p=progress;if(p==null)LinearProgressIndicator(Modifier.fillMaxWidth())else LinearProgressIndicator(progress={p/100f},modifier=Modifier.fillMaxWidth());Text(p?.let{"Rendering $it%"}?:"Preparing encoder…")}
            if(saving)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
            if(result!=null){
                Text("Validated MP4 · ${result?.length()?.div(1024)} KiB",style=MaterialTheme.typography.titleSmall)
                Button(enabled=!busy,onClick={saving=true;try{export.launch("StockFinder_storyboard.mp4")}finally{saving=false}},modifier=Modifier.fillMaxWidth()){Text("Save MP4")}
                OutlinedButton(enabled=!busy,onClick={credits.launch("StockFinder_credits.txt")},modifier=Modifier.fillMaxWidth()){Text("Save credits")}
            }else Button(enabled=!busy&&approved&&plan?.issues?.isEmpty()==true&&(!mixed||mute),onClick={
                running=true;progress=null;message=""
                val output=File(folder,"storyboard.mp4")
                val (w,h)=RenderGeometry.size(edge,ratio)
                job=scope.launch{
                    try{
                        val ready=withContext(Dispatchers.IO){RenderInputs.plan(context,project)}
                        check(ready.issues.isEmpty()){ready.issues.joinToString("; ")}
                        plan=ready
                        check(folder.isDirectory&&folder.usableSpace>64L*1024*1024){"Insufficient free storage"}
                        output.delete()
                        renderMovie(context,ready.segments,output,w,h,fill,mute){progress=it}
                        result=output;message="Render complete. Save the MP4 before closing."
                    }catch(e:TimeoutCancellationException){message="Render timed out; partial output removed."}
                    catch(e:CancellationException){message="Render cancelled";throw e}
                    catch(e:Exception){message=e.message?.take(180)?:"Render failed"}
                    finally{if(result==null)output.delete();running=false;job=null}
                }
            },modifier=Modifier.fillMaxWidth()){Text("Render MP4")}
            Text("Keep Studio open during rendering. Originals are unchanged. Output is temporary until saved. No narration audio, subtitles burned in, or transitions in this build.",style=MaterialTheme.typography.labelSmall)
        }
    },confirmButton={
        if(running)TextButton(onClick={job?.cancel()}){Text("Cancel render")}
        else TextButton(enabled=!busy,onClick=onClose){Text(if(result!=null)"Close (discard temporary)" else "Back")}
    })
}
