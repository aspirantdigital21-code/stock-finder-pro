package com.techwadh.stockfinderpro.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.WorkspaceCard
import com.techwadh.stockfinderpro.core.security.CredentialStore
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.assets.MediaKind
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*

@Composable
internal fun EuropeanaConnection(store:CredentialStore){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var input by remember{mutableStateOf("")}
    var saved by remember{mutableStateOf(store.has(HeritageParser.EUROPEANA_KEY))}
    var manage by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var message by remember{mutableStateOf("")}
    fun operation(block:suspend ()->String){
        if(busy)return
        busy=true;message=""
        job=scope.launch{
            try{message=block()}
            catch(e:CancellationException){throw e}
            catch(e:ProviderFailure){message=e.safeMessage}
            catch(_:Exception){message="Operation failed. Check key or connection."}
            finally{saved=store.has(HeritageParser.EUROPEANA_KEY);busy=false;job=null}
        }
    }
    WorkspaceCard(compact=true){
        Text("Europeana",style=MaterialTheme.typography.titleMedium)
        Text(if(saved)"Encrypted key saved" else "Personal API key required",style=MaterialTheme.typography.bodySmall)
        Text("Personal key for development and individual exploration; project key approval for service use.",style=MaterialTheme.typography.labelSmall)
        TextButton(enabled=!busy,onClick={
            runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(HeritageParser.KEY_GUIDE)))}
                .onFailure{message="No browser available"}
        }){Text("Get a Europeana key")}
        if(manage){
            OutlinedTextField(input,{input=it.take(512)},modifier=Modifier.fillMaxWidth(),enabled=!busy,singleLine=true,
                label={Text("API key")},visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(enabled=!busy&&HeritageParser.validKey(input.trim()),onClick={
                    val candidate=input.trim()
                    operation{withContext(Dispatchers.IO){store.save(HeritageParser.EUROPEANA_KEY,candidate)}
                        input="";manage=false;"Encrypted key saved. Test connection next."}
                }){Text("Save")}
                if(saved)TextButton(enabled=!busy,onClick={operation{withContext(Dispatchers.IO){store.remove(HeritageParser.EUROPEANA_KEY)};input="";"Key removed"}}){Text("Remove")}
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedButton(enabled=!busy,onClick={manage=!manage;input=""},modifier=Modifier.weight(1f)){Text(if(manage)"Close" else if(saved)"Manage key" else "Add key")}
            Button(enabled=!busy&&saved,onClick={operation{
                val count=withContext(Dispatchers.IO){
                    val key=store.read(HeritageParser.EUROPEANA_KEY)?:error("Missing key")
                    HeritageCatalogAdapter(HeritageSource.EUROPEANA,SecureHttp()).search(
                        ProviderQuery(MediaKind.IMAGE,"landscape",emptyMap(),HeritageFilter()),key).total
                }
                "Connection responded · "+count+" catalog matches"
            }},modifier=Modifier.weight(1f)){Text("Test connection")}
        }
        if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel()}){Text("Cancel")}}
        if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
    }
}
