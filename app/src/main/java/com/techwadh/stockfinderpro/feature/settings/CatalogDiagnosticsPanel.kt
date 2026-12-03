package com.techwadh.stockfinderpro.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*

@Composable
internal fun CatalogDiagnosticsPanel(store:CredentialStore){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val diagnostics=remember{CatalogDiagnostics()}
    var expanded by remember{mutableStateOf(false)}
    var active by remember{mutableStateOf<CatalogProbe?>(null)}
    var results by remember{mutableStateOf(emptyMap<CatalogProbe,CatalogCheckResult>())}
    var job by remember{mutableStateOf<Job?>(null)}
    var copied by remember{mutableStateOf(false)}
    fun check(source:CatalogProbe){
        if(active!=null)return
        active=source;copied=false
        results=results-source
        job=scope.launch{
            try{
                val result=withContext(Dispatchers.IO){
                    diagnostics.test(source){store.read(HeritageParser.EUROPEANA_KEY)}
                }
                results=results+(source to result)
            }catch(e:CancellationException){
                results=results+(source to CatalogCheckResult(CatalogCheckStatus.CANCELLED))
                throw e
            }finally{active=null;job=null}
        }
    }
    WorkspaceCard(compact=true){
        Text("CATALOG HEALTH",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
        Text("Discovery diagnostics",style=MaterialTheme.typography.titleMedium)
        Text("Test one catalog at a time using a fixed sample search. No download, media playback or rights clearance. Results are session-only.",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
            Text(if(expanded)"Hide catalog checks" else "Open catalog checks")
        }
        if(expanded){
            CatalogProbe.entries.forEach{source->
                HorizontalDivider()
                Text(source.label,style=MaterialTheme.typography.titleSmall)
                val result=results[source]
                Text(if(active==source)"Checking sample page…" else result?.summary()?:"Not tested",
                    style=MaterialTheme.typography.bodySmall,color=when(result?.status){
                        CatalogCheckStatus.READY->MaterialTheme.colorScheme.primary
                        null,CatalogCheckStatus.EMPTY,CatalogCheckStatus.KEY_REQUIRED,CatalogCheckStatus.CANCELLED->MaterialTheme.colorScheme.onSurfaceVariant
                        else->MaterialTheme.colorScheme.error
                    })
                if(active==source){
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    OutlinedButton(onClick={job?.cancel()},modifier=Modifier.fillMaxWidth()){Text("Cancel check")}
                }else OutlinedButton(enabled=active==null,onClick={check(source)},modifier=Modifier.fillMaxWidth()){Text("Test "+source.label)}
            }
            if(results.isNotEmpty()){
                HorizontalDivider()
                OutlinedButton(enabled=active==null,onClick={
                    val report=buildString{
                        appendLine("StockFinder Pro "+BuildConfig.VERSION_NAME+" · catalog sample checks")
                        CatalogProbe.entries.forEach{source->appendLine(source.label+": "+(results[source]?.summary()?:"Not tested"))}
                        appendLine("Session sample only; no device acceptance or rights clearance.")
                    }
                    val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Catalog diagnostics",report))
                    copied=true
                },modifier=Modifier.fillMaxWidth()){Text(if(copied)"Diagnostic summary copied" else "Copy diagnostic summary")}
            }
        }else if(active!=null){
            Text("Checking "+active?.label,style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={job?.cancel()}){Text("Cancel check")}
        }
    }
}
