package com.techwadh.stockfinderpro.core.designsystem.premium.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.core.designsystem.premium.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import com.techwadh.stockfinderpro.core.designsystem.DestinationGlyph
import com.techwadh.stockfinderpro.core.designsystem.StockFinderTheme
import com.techwadh.stockfinderpro.core.designsystem.ThemeMode
import com.techwadh.stockfinderpro.feature.workspace.Destination

/** Debug-only, explicitly inert review fixtures. Never route the app to this package. */
internal fun fixtureAction(label: String) = PremiumAction(label, false) {}

@Composable
internal fun FixtureActions(primary: String, vararg secondary: String) {
    PremiumActionRow(primary = fixtureAction(primary), secondary = secondary.map(::fixtureAction))
}

@Composable
internal fun FixtureField(label: String, value: String = "") {
    OutlinedTextField(value = value, onValueChange = {}, enabled = false, readOnly = true,
        label = { Text(label) }, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun FixtureConsent(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = false, onCheckedChange = null, enabled = false)
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(8.dp))
    }
}

@Composable
internal fun FixtureViewport(label: String, modifier: Modifier = Modifier, ratio: Float = 16f / 9f) {
    Surface(modifier = modifier.fillMaxWidth().aspectRatio(ratio),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
            Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun FixtureChoices(labels: List<String>, selected: Int = 0) {
    PremiumEditorSectionStrip(labels, selected, false, {})
}

@Composable
internal fun FixtureAsset(title: String, modifier: Modifier = Modifier) {
    PremiumMediaCard(title = title, modifier = modifier, metadata = "Fixture · 1920 × 1080 · 12 s",
        attribution = "Example creator (fixture)", rights = "Rights not assessed",
        thumbnail = { FixtureViewport("Thumbnail placeholder") },
        actions = { FixtureActions("Preview", "Details") })
}

@Composable
internal fun FixtureMediaGrid() {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 340.dp && LocalDensity.current.fontScale <= 1.3f) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FixtureAsset("Example clip A", Modifier.weight(1f))
                FixtureAsset("Example clip B", Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FixtureAsset("Example clip A")
                FixtureAsset("Example clip B")
            }
        }
    }
}

@Composable
private fun FixtureNavItem(destination: Destination, current: Destination, modifier: Modifier = Modifier) {
    val active = destination == current
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.semantics { selected = active }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = MaterialTheme.shapes.large,
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
            Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                DestinationGlyph(destination, tint, Modifier.size(24.dp))
            }
        }
        Text(destination.label, textAlign = TextAlign.Center, color = tint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun PremiumPreviewFrame(
    destination: Destination,
    widthDp: Int,
    heightDp: Int,
    theme: ThemeMode,
    fontScale: Float,
    overlay: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val systemDark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
        StockFinderTheme(theme, theme.isDark(systemDark)) {
            Surface(Modifier.width(widthDp.dp).height(heightDp.dp),
                color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                Column {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text("DESIGN PREVIEW · FIXTURE DATA · ACTIONS DISABLED",
                            Modifier.fillMaxWidth().padding(8.dp), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    PremiumSectionHeader(if (overlay) destination.label + " / editor" else "StockFinder Pro",
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        description = if (overlay) "Isolated overlay layout" else destination.subtitle, pageTitle = true)
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        val rail = !overlay && widthDp >= 720 && heightDp >= 400
                        if (rail) {
                            Column(Modifier.width(96.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Destination.entries.forEach { FixtureNavItem(it, destination, Modifier.fillMaxWidth()) }
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                PremiumResponsiveLayout(widthDp, heightDp) {
                                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                                }
                            }
                        }
                    }
                    if (!overlay && !(widthDp >= 720 && heightDp >= 400)) {
                        Surface(color = MaterialTheme.colorScheme.surface) {
                            if (fontScale > 1.3f || widthDp < 360) {
                                // Review-only fallback: two rows expose all labels at large font sizes.
                                Column(Modifier.fillMaxWidth()) {
                                    Destination.entries.chunked(3).forEach { group ->
                                        Row(Modifier.fillMaxWidth()) {
                                            group.forEach { FixtureNavItem(it, destination, Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            } else {
                                Row(Modifier.fillMaxWidth()) {
                                    Destination.entries.forEach { FixtureNavItem(it, destination, Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
