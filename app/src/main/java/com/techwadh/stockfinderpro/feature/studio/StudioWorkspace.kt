package com.techwadh.stockfinderpro.feature.studio

import android.app.Application
import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import java.util.UUID

data class SavedStudio(val id:String,val project:StudioProject)
class StudioWorkspace(context:Context) {
    private val prefs=context.applicationContext.getSharedPreferences("studio_project_v1",Context.MODE_PRIVATE)
    internal val audioStore=ProjectAudioStore(java.io.File(context.applicationContext.filesDir,"project_audio_v1"))
    var project by mutableStateOf(StudioProject()); private set
    var activeId by mutableStateOf<String?>(null); private set
    var saved by mutableStateOf(emptyList<SavedStudio>()); private set
    var message by mutableStateOf(""); private set
    init {
        // Preserve the B010/B011 draft, but never open it implicitly.
        val legacy=prefs.getString("project",null)
        if(legacy!=null) {
            val decoded=runCatching{StudioCodec.decode(legacy)}.getOrNull()
            if(decoded!=null) {
                val id=UUID.randomUUID().toString()
                val editor=prefs.edit().remove("project")
                if(hasContent(decoded))editor.putString("saved_"+id,legacy).putLong("time_"+id,System.currentTimeMillis())
                if(!editor.commit())message="Could not migrate the old project; original retained."
            } else message="Legacy project unreadable; original retained."
        }
        reload()
    }
    private fun hasContent(p:StudioProject)=p.title.isNotBlank()||p.script.isNotBlank()||p.scenes.isNotEmpty()
    private fun reload() {
        saved=prefs.all.keys.filter{it.startsWith("saved_")}.mapNotNull{key->
            val id=key.removePrefix("saved_")
            runCatching{SavedStudio(id,StudioCodec.decode(prefs.getString(key,"").orEmpty()))}.getOrNull()
        }.sortedByDescending{prefs.getLong("time_"+it.id,0)}
    }
    fun save(next:StudioProject):Unit = synchronized(VaultProjectOwnership.lock) {
        require(next.scenes.all(StudioImagePolicy::valid))
        if(StudioImagePolicy.hasImages(next)&&activeId==null&&saved.size>=50){message="Save a project slot before linking vault images.";return@synchronized}
        project=next
        if(activeId==null&&!hasContent(next))return@synchronized
        val id=activeId ?: UUID.randomUUID().toString()
        if(activeId==null&&saved.size>=50){message="50-project limit reached. Delete a saved project or export this draft.";return@synchronized}
        activeId=id
        prefs.edit().putString("saved_"+id,StudioCodec.encode(next)).putLong("time_"+id,System.currentTimeMillis()).apply()
        saved=listOf(SavedStudio(id,next))+saved.filterNot{it.id==id}
        message=""
    }
    internal fun unsavedDraft():StudioProject? = project.takeIf{activeId==null&&hasContent(it)}
    internal fun backupProjects():List<StudioProject> = saved.map{it.project}.let{items->
        val draft=unsavedDraft()
        if(draft!=null&&items.size<ProjectBackup.MAX_PROJECTS)items+draft else items
    }
    internal fun importCopies(projects:List<StudioProject>):Int = synchronized(VaultProjectOwnership.lock) {
        require(projects.isNotEmpty()&&saved.size+projects.size<=ProjectBackup.MAX_PROJECTS){"Not enough project slots (50 maximum). Export or remove projects first."}
        val editor=prefs.edit()
        val now=System.currentTimeMillis()
        val copies=projects.mapIndexed{i,p->
            val id=UUID.randomUUID().toString()
            editor.putString("saved_"+id,StudioCodec.encode(p)).putLong("time_"+id,now+i)
            SavedStudio(id,p)
        }
        check(editor.commit()){"Could not save imported projects"}
        saved=copies.reversed()+saved
        copies.size
    }
    fun fresh() { project=StudioProject();activeId=null;message="" }
    fun open(id:String) { saved.firstOrNull{it.id==id}?.let{project=it.project;activeId=id;message=""} }
    fun duplicate():Unit = synchronized(VaultProjectOwnership.lock) {
        if(!hasContent(project))return@synchronized
        if(saved.size>=50){message="50-project limit reached.";return@synchronized}
        val copy=project.copy(title=(project.title.ifBlank{"Untitled"}+" copy").take(100))
        val from=activeId?:return@synchronized
        val id=UUID.randomUUID().toString()
        try{audioStore.duplicate(from,id)}catch(_:Exception){message="Could not duplicate audio attachments; original retained.";return@synchronized}
        if(!prefs.edit().putString("saved_"+id,StudioCodec.encode(copy)).putLong("time_"+id,System.currentTimeMillis()).commit()){
            runCatching{audioStore.deleteProject(id)};message="Could not save project copy.";return@synchronized
        }
        activeId=id;project=copy;reload();message=""
    }
    fun delete(id:String):Unit = synchronized(VaultProjectOwnership.lock) {
        if(!prefs.edit().remove("saved_"+id).remove("time_"+id).commit()){message="Could not delete project.";return@synchronized}
        if(activeId==id)fresh()
        reload()
        if(runCatching{audioStore.deleteProject(id)}.isFailure)message="Project deleted; audio cleanup could not finish. Other projects retained."
    }
}
class StudioViewModel(application:Application):AndroidViewModel(application) {
    val workspace=StudioWorkspace(application)
}
