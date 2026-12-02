package com.techwadh.stockfinderpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent { FoundationApp() }
    }
}

private val FoundationColors = darkColorScheme(
    primary = Color(0xFF70E2B2),
    onPrimary = Color(0xFF0B1018),
    background = Color(0xFF0B1018),
    surface = Color(0xFF151F2C),
    onBackground = Color(0xFFE7EEF7),
    onSurface = Color(0xFFE7EEF7),
    onSurfaceVariant = Color(0xFFACBED1)
)

@Composable
fun FoundationApp() {
    MaterialTheme(colorScheme = FoundationColors) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding()
                    .verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.height(16.dp))
                Text("TECHWADH MEDIA TOOLS", color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge)
                Text("StockFinder Pro", style = MaterialTheme.typography.headlineLarge)
                Text("Creative Footage Studio", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Native foundation", style = MaterialTheme.typography.titleLarge)
                        Text("Version ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
                            color = MaterialTheme.colorScheme.primary)
                        Text("Android runtime started. Search, playback and transfers are not implemented in this build.")
                    }
                }
                Text("Planned workspace", style = MaterialTheme.typography.titleMedium)
                FoundationPlan.destinations.forEach { destination ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(destination)
                        Text("Planned", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("Development preview · No API credentials required",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
