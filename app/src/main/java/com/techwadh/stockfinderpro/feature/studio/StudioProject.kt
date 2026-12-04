package com.techwadh.stockfinderpro.feature.studio

import com.techwadh.stockfinderpro.core.search.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

data class StudioClip(val key:String,val title:String,val provider:String,val creator:String,val source:String,val license:String,val credit:String,val restrictions:String,val thumbnail:String?=null,val durationMs:Long?=null)
data class StudioScene(val text:String,val keyword:String,val seconds:Int,val clip:StudioClip?=null,val sourceStartMs:Long=0,val image:StudioImageRef?=null)
data class StudioProject(val title:String="",val script:String="",val scenes:List<StudioScene> = emptyList(),val source:Source=Source.ALL,val orientation:Orientation=Orientation.ANY,val quality:Quality=Quality.ANY,val creative:CreativeSettings=CreativeSettings())

object ScenePlanner {
    const val MAX_SCRIPT=6000
    const val MAX_SCENES=12
    fun keyword(text:String):String=VisualMatcher.intent(text).primary
    fun split(script:String):List<StudioScene> {
        val parts=script.take(MAX_SCRIPT).split(Regex("(?<=[.!?।！？])\\s*|[\\r\\n]+")).map{it.trim()}.filter{it.isNotEmpty()}
        val limited=if(parts.size<=MAX_SCENES)parts else parts.take(MAX_SCENES-1)+parts.drop(MAX_SCENES-1).joinToString(" ")
        return limited.map{StudioScene(it,keyword(it),ceil(it.split(Regex("\\s+")).size/2.3).toInt().coerceIn(3,300))}
    }
}

object StudioCodec {
    fun encode(p:StudioProject):String=JSONObject().also{require(p.scenes.all(StudioImagePolicy::valid))}.put("version",if(StudioImagePolicy.hasImages(p))2 else 1).put("title",p.title).put("script",p.script)
        .put("source",p.source.name).put("orientation",p.orientation.name).put("quality",p.quality.name)
        .put("creative",CreativeSettingsCodec.encode(p.creative))
        .put("scenes",JSONArray(p.scenes.map{s->JSONObject().put("text",s.text).put("keyword",s.keyword).put("seconds",s.seconds).put("sourceStartMs",s.sourceStartMs)
            .apply{s.image?.let{put("image",StudioImagePolicy.encode(it))}}
            .put("clip",s.clip?.let{JSONObject().put("key",it.key).put("title",it.title).put("provider",it.provider)
                .put("creator",it.creator).put("source",it.source).put("license",it.license).put("credit",it.credit).put("restrictions",it.restrictions).put("thumbnail",it.thumbnail.orEmpty()).put("durationMs",it.durationMs ?: JSONObject.NULL)} ?: JSONObject.NULL)})).toString()
    fun decode(raw:String):StudioProject {
        require(raw.length<=300000)
        val o=JSONObject(raw);val version=o.getInt("version");require(version in 1..2)
        val a=o.getJSONArray("scenes")
        return StudioProject(o.optString("title").take(100),o.optString("script").take(ScenePlanner.MAX_SCRIPT),
            (0 until minOf(a.length(),ScenePlanner.MAX_SCENES)).map{i->
                val s=a.getJSONObject(i);val c=s.optJSONObject("clip")
                val image=s.optJSONObject("image")?.let{require(version==2);StudioImagePolicy.decode(it)}
                if(s.has("image"))require(image!=null)
                if(image!=null)require(s.getInt("seconds") in 1..StudioImagePolicy.MAX_SECONDS&&s.optLong("sourceStartMs",0)==0L&&s.isNull("clip"))
                StudioScene(s.getString("text").take(ScenePlanner.MAX_SCRIPT),s.getString("keyword").take(100),s.getInt("seconds").coerceIn(1,300),
                    c?.let{StudioClip(it.getString("key"),it.getString("title"),it.getString("provider"),it.getString("creator"),
                        it.getString("source"),it.getString("license"),it.optString("credit"),it.optString("restrictions"),it.optString("thumbnail").ifBlank{null},it.optLong("durationMs",0).takeIf{d->d>0})},s.optLong("sourceStartMs",0).coerceIn(0,StudioTimeline.MAX_START_MS),image).also{require(StudioImagePolicy.valid(it))}
            },Source.entries.firstOrNull{it.name==o.optString("source")} ?: Source.ALL,
            Orientation.entries.firstOrNull{it.name==o.optString("orientation")} ?: Orientation.ANY,
            Quality.entries.firstOrNull{it.name==o.optString("quality")} ?: Quality.ANY,
            CreativeSettingsCodec.decode(o.optJSONObject("creative")))
    }
    fun report(p:StudioProject):String=buildString {
        appendLine(p.title.ifBlank{"Storyboard"});appendLine("Estimated timeline; review source licenses before use.");appendLine()
        var time=0
        p.scenes.forEachIndexed{i,s->
            appendLine("Scene ${i+1} | ${time}s–${time+s.seconds}s");time+=s.seconds
            appendLine(s.text);appendLine("Search: "+s.keyword)
            if(s.clip!=null){appendLine("Source in/out: ${StudioTimeline.seconds(s.sourceStartMs)}–${StudioTimeline.seconds(s.sourceStartMs+s.seconds*1000L)}s");appendLine("Timing: "+StudioTimeline.status(s).label)}
            s.image?.let{appendLine("Image: "+it.title+" · "+s.seconds+"s");appendLine("Vault identity: "+it.id+" · SHA-256 "+it.sha256)}
            s.clip?.let{appendLine("Footage: "+it.title);appendLine("Provider: "+it.provider);appendLine("Creator: "+it.creator);appendLine("Source: "+it.source);appendLine("License: "+it.license);appendLine("Credit: "+it.credit);appendLine("Restrictions: "+it.restrictions)} ?: if(s.image==null)appendLine("No footage selected") else Unit
            appendLine()
        }
    }
}
