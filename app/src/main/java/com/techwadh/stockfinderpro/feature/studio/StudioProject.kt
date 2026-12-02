package com.techwadh.stockfinderpro.feature.studio

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil

data class StudioClip(val key:String,val title:String,val provider:String,val creator:String,val source:String,val license:String,val credit:String,val restrictions:String)
data class StudioScene(val text:String,val keyword:String,val seconds:Int,val clip:StudioClip?=null)
data class StudioProject(val title:String="",val script:String="",val scenes:List<StudioScene> = emptyList())

object ScenePlanner {
    const val MAX_SCRIPT=6000
    const val MAX_SCENES=12
    private val dictionary=linkedMapOf(
        "समुद्र" to "ocean","सागर" to "ocean","लहर" to "waves","बारिश" to "rain","पहाड़" to "mountains",
        "जंगल" to "forest","पेड़" to "trees","शहर" to "city","गाँव" to "village","गांव" to "village",
        "घोड़" to "horse","धुआ" to "smoke","आग" to "fire","सूरज" to "sun","रात" to "night",
        "नदी" to "river","बच्च" to "child","फूल" to "flowers","सड़क" to "road","मंदिर" to "temple",
        "baarish" to "rain","barish" to "rain","samundar" to "ocean","pahad" to "mountains",
        "jangal" to "forest","ped" to "trees","ghoda" to "horse","dhuan" to "smoke","shehar" to "city",
        "suraj" to "sun","nadi" to "river","gaon" to "village")
    private val stop=setOf("the","and","with","this","that","from","into","there","have","will","then","they","when","were","about","some","your","their","very","hai","hain","mein","aur","kya","liye","kar","raha","wala")
    fun keyword(text:String):String {
        val lower=text.lowercase(Locale.ROOT)
        val mapped=dictionary.filter{(word,_)->if(word.first().code<128) Regex("(?<![a-z])"+Regex.escape(word)+"(?![a-z])").containsMatchIn(lower) else lower.contains(word)}.values.distinct()
        if(mapped.isNotEmpty())return mapped.take(3).joinToString(" ")
        return Regex("[\\p{L}\\p{M}\\p{N}]+").findAll(lower).map{it.value}.filter{it.length>=3&&it !in stop}.distinct().take(3).joinToString(" ").take(100)
    }
    fun split(script:String):List<StudioScene> {
        val parts=script.take(MAX_SCRIPT).split(Regex("(?<=[.!?।！？])\\s*|[\\r\\n]+")).map{it.trim()}.filter{it.isNotEmpty()}
        val limited=if(parts.size<=MAX_SCENES)parts else parts.take(MAX_SCENES-1)+parts.drop(MAX_SCENES-1).joinToString(" ")
        return limited.map{StudioScene(it,keyword(it),ceil(it.split(Regex("\\s+")).size/2.3).toInt().coerceIn(3,300))}
    }
}

object StudioCodec {
    fun encode(p:StudioProject):String=JSONObject().put("version",1).put("title",p.title).put("script",p.script)
        .put("scenes",JSONArray(p.scenes.map{s->JSONObject().put("text",s.text).put("keyword",s.keyword).put("seconds",s.seconds)
            .put("clip",s.clip?.let{JSONObject().put("key",it.key).put("title",it.title).put("provider",it.provider)
                .put("creator",it.creator).put("source",it.source).put("license",it.license).put("credit",it.credit).put("restrictions",it.restrictions)} ?: JSONObject.NULL)})).toString()
    fun decode(raw:String):StudioProject {
        require(raw.length<=300000)
        val o=JSONObject(raw);require(o.getInt("version")==1)
        val a=o.getJSONArray("scenes")
        return StudioProject(o.optString("title").take(100),o.optString("script").take(ScenePlanner.MAX_SCRIPT),
            (0 until minOf(a.length(),ScenePlanner.MAX_SCENES)).map{i->
                val s=a.getJSONObject(i);val c=s.optJSONObject("clip")
                StudioScene(s.getString("text").take(ScenePlanner.MAX_SCRIPT),s.getString("keyword").take(100),s.getInt("seconds").coerceIn(1,300),
                    c?.let{StudioClip(it.getString("key"),it.getString("title"),it.getString("provider"),it.getString("creator"),
                        it.getString("source"),it.getString("license"),it.optString("credit"),it.optString("restrictions"))})
            })
    }
    fun report(p:StudioProject):String=buildString {
        appendLine(p.title.ifBlank{"Storyboard"});appendLine("Estimated timeline; review source licenses before use.");appendLine()
        var time=0
        p.scenes.forEachIndexed{i,s->
            appendLine("Scene ${i+1} | ${time}s–${time+s.seconds}s");time+=s.seconds
            appendLine(s.text);appendLine("Search: "+s.keyword)
            s.clip?.let{appendLine("Footage: "+it.title);appendLine("Provider: "+it.provider);appendLine("Creator: "+it.creator);appendLine("Source: "+it.source);appendLine("License: "+it.license);appendLine("Credit: "+it.credit);appendLine("Restrictions: "+it.restrictions)} ?: appendLine("No footage selected")
            appendLine()
        }
    }
}
