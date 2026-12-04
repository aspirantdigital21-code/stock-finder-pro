package com.techwadh.stockfinderpro.feature.studio

import org.json.JSONObject
import java.util.UUID

/** Portable identity of an immutable vault copy, never a path or legacy video ID. */
data class StudioImageRef(val id:String,val sha256:String,val title:String){
    init{
        require(runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false))
        require(sha256.matches(Regex("[0-9a-f]{64}")))
        require(title.isNotBlank()&&title.length<=100&&title.none{it.isISOControl()})
    }
}
internal object StudioImagePolicy{
    const val MAX_SECONDS=30
    fun valid(scene:StudioScene)=scene.image==null||
        (scene.clip==null&&scene.sourceStartMs==0L&&scene.seconds in 1..MAX_SECONDS)
    fun hasImages(project:StudioProject)=project.scenes.any{it.image!=null}
    fun selected(scene:StudioScene)=scene.clip!=null||scene.image!=null
    fun encode(ref:StudioImageRef)=JSONObject().put("id",ref.id).put("sha256",ref.sha256).put("title",ref.title)
    fun decode(o:JSONObject)=StudioImageRef(o.getString("id"),o.getString("sha256"),o.getString("title"))
    fun blocker(project:StudioProject,visual:VisualEffectSettings,mute:Boolean):String?=when{
        !hasImages(project)->null
        project.scenes.any{!valid(it)}->"Invalid image scene timing"
        !mute->"Mute original footage audio for image timelines; voice and music remain available."
        visual.transition==SceneTransition.DISSOLVE->"Cross-dissolve is not supported for image timelines yet. Choose Cut or Fade through black."
        else->null
    }
    fun references(projects:List<StudioProject>,id:String)=projects.any{p->p.scenes.any{it.image?.id==id}}
}
