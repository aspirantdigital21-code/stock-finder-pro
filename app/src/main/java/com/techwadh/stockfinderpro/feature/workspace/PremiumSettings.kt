package com.techwadh.stockfinderpro.feature.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.techwadh.stockfinderpro.BuildConfig
import com.techwadh.stockfinderpro.core.designsystem.*
import com.techwadh.stockfinderpro.core.transfer.MediaCatalog
import com.techwadh.stockfinderpro.feature.settings.ApiSettings
import com.techwadh.stockfinderpro.feature.studio.StudioWorkspace

private val sectionNames=listOf("Appearance","Providers","Storage","About")
private val sectionShort=listOf("Theme","APIs","Storage","About")

@Composable
internal fun PremiumSettings(mode:ThemeMode,onThemeChange:(ThemeMode)->Unit,studio:StudioWorkspace,catalog:MediaCatalog,modifier:Modifier=Modifier){
    var section by rememberSaveable{mutableIntStateOf(0)}
    BoxWithConstraints(modifier){
        val wide=maxWidth>=680.dp
        if(wide){
            Row(Modifier.fillMaxSize().padding(16.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Column(Modifier.width(180.dp).selectableGroup().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    SettingsIdentity()
                    sectionNames.forEachIndexed{i,name->
                        Surface(shape=RoundedCornerShape(14.dp),color=if(section==i)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface){
                            Text(name,Modifier.fillMaxWidth().selectable(section==i,role=Role.Tab,onClick={section=i}).padding(14.dp),
                                style=MaterialTheme.typography.labelLarge,color=if(section==i)MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                key(section){Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    SettingsContent(section,mode,onThemeChange,studio,catalog)
                }}
            }
        }else{
            Column(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                SettingsIdentity(compact=true)
                Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    sectionShort.forEachIndexed{i,name->
                        FilterChip(selected=section==i,onClick={section=i},label={Text(name,maxLines=1,style=MaterialTheme.typography.labelSmall)},
                            modifier=Modifier.weight(1f),colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,selectedLabelColor=MaterialTheme.colorScheme.onPrimaryContainer))
                    }
                }
                key(section){Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    SettingsContent(section,mode,onThemeChange,studio,catalog)
                }}
            }
        }
    }
}
@Composable
private fun SettingsIdentity(compact:Boolean=false){
    Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer){
        Row(Modifier.fillMaxWidth().padding(if(compact)10.dp else 12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primary){
                Box(Modifier.size(36.dp),contentAlignment=Alignment.Center){DestinationGlyph(Destination.SETTINGS,MaterialTheme.colorScheme.onPrimary)}
            }
            Column(Modifier.weight(1f)){
                Text("Your workspace",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
                Text("v"+BuildConfig.VERSION_NAME+" · Local",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}
@Composable
private fun SettingsContent(section:Int,mode:ThemeMode,onThemeChange:(ThemeMode)->Unit,studio:StudioWorkspace,catalog:MediaCatalog){
    when(section){
        0 -> {
            Text("Appearance",style=MaterialTheme.typography.titleLarge)
            Text("Choose your workspace theme.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            ThemeMode.entries.chunked(2).forEach{modes->
                Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    modes.forEach{option->ThemeTile(option,mode==option,{onThemeChange(option)},Modifier.weight(1f))}
                }
            }
            Text("Changes apply immediately and are saved on this device.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        1 -> ApiSettings()
        2 -> StorageTools(studio,catalog)
        else -> {
            Text("About",style=MaterialTheme.typography.titleLarge)
            WorkspaceCard(compact=true){
                Text("StockFinder Pro",style=MaterialTheme.typography.titleLarge)
                Text("Native creative media workspace",style=MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                PlannedRow("Version","v"+BuildConfig.VERSION_NAME+" · Build "+BuildConfig.VERSION_CODE)
                PlannedRow("Release channel",if(BuildConfig.DEBUG)"Internal release candidate · debug APK" else "Release build · approval required")
                PlannedRow("Privacy","Local project and credential storage. No external AI processing.")
            }
            WorkspaceCard(compact=true){
                Text("Release readiness",style=MaterialTheme.typography.titleMedium)
                Text("Phase 4 internal validation candidate. Live provider, device and security testing plus distribution approval remain required.",style=MaterialTheme.typography.bodySmall)
                PlannedRow("Build evidence","CI artifacts include unit-test counts, mandatory regression-suite evidence, pinned signature, checksum, permission checks, dependency inventory and expanded device acceptance checklist.")
                PlannedRow("Distribution","Not approved for public release. Use the existing signed update path; do not uninstall to upgrade.")
                HorizontalDivider()
                PlannedRow("Creative tools","Narration, mixer, timeline, effects, text and export")
                PlannedRow("Temporary files","Abandoned editor sessions older than 24h are checked at app startup. Saved media and projects are excluded.")
                PlannedRow("Known limits","Cross-dissolve experimental (muted source audio, up to 1080p); FPS caps do not interpolate frames; project audio is local-only and not in JSON backups. Creative settings and saved-project audio persist.")
            }
            WorkspaceCard(compact=true){
                Text("Media & attribution",style=MaterialTheme.typography.titleMedium)
                Text("Review source licenses and preserve creator credits before exporting. Provider terms still apply.",style=MaterialTheme.typography.bodySmall)
                PlannedRow("Rights assessment","Explore asset details distinguish open-rights candidates, review-required and restricted commercial edits.")
                PlannedRow("Strict open rights","Optional Explore license filter uses matching CC0/CC BY evidence. Not a copyright clearance or export guarantee.")
                PlannedRow("Saved references","Library stores catalog metadata separately from downloaded footage. Combined search uses one page per eligible discovery source; review rights at source.")
                PlannedRow("Media providers","Video editing: Wikimedia, Pixabay, Pexels. NASA Library, NASA SVS, Internet Archive and Prelinger: discovery and official source review only. Openverse image discovery and attribution available; local image-to-video available in Library; Openverse audio discovery and Citizen DJ collection links available; Europeana and Library of Congress cultural discovery available; direct remote image/audio import pending. Coverr inactive pending applicable approval; see API connections and Explore source directory.")
            }
        }
    }
}
@Composable
private fun ThemeTile(mode:ThemeMode,selected:Boolean,onClick:()->Unit,modifier:Modifier=Modifier){
    val dark=mode==ThemeMode.DARK||mode==ThemeMode.AMOLED
    val bg=when(mode){ThemeMode.AMOLED->Color.Black;ThemeMode.DARK->Color(0xFF111A26);else->Color(0xFFF6F8FC)}
    val bar=if(dark)Color(0xFF70E2B2) else Color(0xFF006B4C)
    val panel=if(dark)Color(0xFF223041) else Color(0xFFE2E9F1)
    OutlinedCard(modifier.selectable(selected,role=Role.RadioButton,onClick=onClick),
        border=androidx.compose.foundation.BorderStroke(if(selected)2.dp else 1.dp,if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        shape=RoundedCornerShape(16.dp)){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Surface(color=bg,shape=RoundedCornerShape(8.dp)){
                Column(Modifier.fillMaxWidth().height(64.dp).padding(8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Surface(color=bar,shape=RoundedCornerShape(3.dp)){Box(Modifier.fillMaxWidth(.55f).height(7.dp))}
                    Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        Surface(Modifier.weight(1f).fillMaxHeight(),color=panel,shape=RoundedCornerShape(4.dp)){}
                        Surface(Modifier.weight(1f).fillMaxHeight(),color=panel,shape=RoundedCornerShape(4.dp)){}
                    }
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(mode.label,Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                RadioButton(selected=selected,onClick=null)
            }
        }
    }
}
