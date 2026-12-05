package com.techwadh.stockfinderpro

import android.os.Bundle
import android.content.Intent
import com.techwadh.stockfinderpro.feature.urlsearch.BrowserHandoff
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import com.techwadh.stockfinderpro.feature.explore.SearchViewModel
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import com.techwadh.stockfinderpro.core.designsystem.*
import com.techwadh.stockfinderpro.feature.workspace.StockFinderWorkspace

class MainActivity : ComponentActivity() {
    private val searchModel: SearchViewModel by viewModels()
    private val studioModel: com.techwadh.stockfinderpro.feature.studio.StudioViewModel by viewModels()
    private var pendingLink by mutableStateOf<String?>(null)
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        acceptShare(intent)
    }
    private fun acceptShare(incoming:Intent?){
        if(incoming?.action==Intent.ACTION_SEND){
            pendingLink=BrowserHandoff.receive(incoming)
            // Do not retain a shared payload in the Activity intent or restore it after rotation.
            setIntent(Intent(this,MainActivity::class.java))
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(savedInstanceState==null)acceptShare(intent)
        com.techwadh.stockfinderpro.core.media.StaleSessionCleanup.start(applicationContext.cacheDir)
        val prefs = getSharedPreferences("workspace_preferences", MODE_PRIVATE)
        setContent {
            var mode by remember { mutableStateOf(ThemeMode.fromStorage(prefs.getString("theme", null))) }
            val dark = mode.isDark(isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val scrim = if (dark) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                val style = if (dark) SystemBarStyle.dark(transparent)
                    else SystemBarStyle.light(transparent, scrim)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            StockFinderTheme(mode = mode, dark = dark) {
                StockFinderWorkspace(search = searchModel.session, studio = studioModel.workspace, mode = mode, onThemeChange = {
                    mode = it
                    prefs.edit().putString("theme", it.name).apply()
                }, sharedLink=pendingLink,onSharedLinkHandled={pendingLink=null})
            }
        }
    }
}
