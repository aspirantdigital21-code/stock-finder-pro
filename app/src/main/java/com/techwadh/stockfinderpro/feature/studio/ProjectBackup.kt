package com.techwadh.stockfinderpro.feature.studio

import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.Provider
import org.json.JSONArray
import org.json.JSONObject

/** Portable project metadata only. Strict, bounded import before any local write. */
internal object ProjectBackup {
    const val MAX_PROJECTS=50
    const val MAX_BYTES=16*1024*1024
    fun encode(projects:List<StudioProject>):String {
        require(projects.size in 1..MAX_PROJECTS)
        return JSONObject().put("format","stockfinder-project-backup").put("version",1)
            .put("projects",JSONArray(projects.map{JSONObject(StudioCodec.encode(it))})).toString()
            .also{require(it.toByteArray(Charsets.UTF_8).size<=MAX_BYTES)}
    }
    fun decode(raw:String):List<StudioProject> {
        require(raw.toByteArray(Charsets.UTF_8).size<=MAX_BYTES)
        val o=JSONObject(raw)
        require(o.getString("format")=="stockfinder-project-backup"&&o.getInt("version")==1)
        val items=o.getJSONArray("projects")
        require(items.length() in 1..MAX_PROJECTS)
        return (0 until items.length()).map{i->
            val p=items.getJSONObject(i)
            require(p.getString("title").length<=100&&p.getString("script").length<=ScenePlanner.MAX_SCRIPT)
            val version=p.getInt("version");require(version in 1..2)
            val scenes=p.getJSONArray("scenes")
            require(scenes.length()<=ScenePlanner.MAX_SCENES)
            for(j in 0 until scenes.length()){
                val s=scenes.getJSONObject(j)
                require(s.getString("text").length<=ScenePlanner.MAX_SCRIPT&&s.getString("keyword").length<=100)
                require(s.getInt("seconds") in 1..300&&s.optLong("sourceStartMs",0) in 0..StudioTimeline.MAX_START_MS)
                if(s.has("image")){
                    require(version==2&&s.isNull("clip")&&s.getInt("seconds") in 1..StudioImagePolicy.MAX_SECONDS&&s.optLong("sourceStartMs",0)==0L)
                    StudioImagePolicy.decode(s.getJSONObject("image"))
                }
                val c=s.optJSONObject("clip") ?: continue
                val key=c.getString("key")
                val provider=Provider.entries.firstOrNull{key.startsWith(it.name+":")}
                require(provider!=null&&key.substringAfter(":").toLongOrNull()?.let{it>0}==true)
                require(c.getString("provider")==provider.label)
                require(SearchPolicy.sourceUrl(c.getString("source"),provider)!=null)
                val thumb=c.optString("thumbnail")
                require(thumb.isBlank()||SearchPolicy.thumbnailUrl(thumb,provider)!=null)
                require(listOf("title","creator","license","credit","restrictions").all{c.optString(it).length<=5000})
                require(c.optLong("durationMs",0) in 0..StudioTimeline.MAX_START_MS)
            }
            StudioCodec.decode(p.toString()).also{require(it.title.isNotBlank()||it.script.isNotBlank()||it.scenes.isNotEmpty())}
        }
    }
}
