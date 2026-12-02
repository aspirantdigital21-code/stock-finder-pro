package com.techwadh.stockfinderpro.feature.settings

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
import com.techwadh.stockfinderpro.providers.*
import kotlinx.coroutines.*

@Composable
fun ApiSettings() {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { CredentialStore(context) }
    val diagnostics = remember { ProviderDiagnostics() }
    Text("API connections", style = MaterialTheme.typography.titleMedium)
    Text("Keys are encrypted on this device. Test each connection before using search. Never share your API keys.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    Provider.entries.forEach { provider ->
        key(provider) { ProviderCard(provider, store, diagnostics) }
    }
}

@Composable
private fun ProviderCard(provider: Provider, store: CredentialStore, diagnostics: ProviderDiagnostics) {
    var input by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(store.has(provider.name)) }
    var result by remember { mutableStateOf<Diagnostic?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun perform(isTest: Boolean, operation: suspend () -> Diagnostic) {
        if (busy) return
        busy = true
        testing = isTest
        result = null
        job = scope.launch {
            try { result = operation() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { result = Diagnostic(false, "Operation failed. Check connection or remove and re-enter the key.") }
            finally { busy = false; testing = false; job = null; saved = store.has(provider.name) }
        }
    }
    WorkspaceCard {
        Text(provider.label, style = MaterialTheme.typography.titleMedium)
        Text(when (provider) {
            Provider.WIKIMEDIA -> "No API key required"
            Provider.PIXABAY -> "Video API · " + if (saved) "Encrypted key saved" else "No key saved"
            Provider.PEXELS -> "Creative scenes only · " + if (saved) "Encrypted key saved" else "No key saved"
        }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (provider.needsKey) {
            TextButton(enabled = !busy, onClick = { expanded = !expanded; if (!expanded) input = "" }) {
                Text(if (expanded) "Hide key settings" else if (saved) "Manage key" else "Add API key")
            }
            if (expanded) {
                OutlinedTextField(value = input, onValueChange = { if (it.length <= 512) input = it },
                    modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                    label = { Text(if (saved) "Replace API key" else "API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy && input.isNotBlank(), onClick = {
                        val candidate = input.trim()
                        perform(false) {
                            withContext(Dispatchers.IO) { store.save(provider.name, candidate) }
                            input = ""; saved = true; expanded = false
                            Diagnostic(true, "Key encrypted and saved. Test connection next.")
                        }
                    }) { Text("Save") }
                    if (saved) TextButton(enabled = !busy, onClick = {
                        perform(false) {
                            withContext(Dispatchers.IO) { store.remove(provider.name) }
                            input = ""; saved = false
                            Diagnostic(true, "Saved key removed")
                        }
                    }) { Text("Remove") }
                }
            }
        }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if (testing) TextButton(onClick = { job?.cancel() }) { Text("Cancel test") }
        } else {
            Button(enabled = !provider.needsKey || saved || input.isNotBlank(), onClick = {
                val candidate = input.trim()
                perform(true) {
                    val credential = if (!provider.needsKey) null else candidate.ifBlank {
                        withContext(Dispatchers.IO) { store.read(provider.name).orEmpty() }
                    }
                    withTimeout(75_000L) { diagnostics.test(provider, credential) }
                }
            }) { Text("Test connection") }
        }
        result?.let {
            Text(it.message, color = if (it.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium)
            it.quota?.let { quota -> Text(quota, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
