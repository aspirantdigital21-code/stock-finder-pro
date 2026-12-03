package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.RightsEvidence
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

internal enum class OpenverseLicenseFilter(val label:String,val codes:Set<String>){
    OPEN("CC0 + CC BY",setOf("cc0","by")),
    CC0("CC0 only",setOf("cc0")),
    BY("CC BY only",setOf("by")),
    REVIEW("Include SA / public domain",setOf("cc0","by","by-sa","pdm"))
}
internal object OpenverseMetadata{
    private val versions=setOf("1.0","2.0","2.5","3.0","4.0")
    fun text(o:JSONObject,key:String,max:Int=500)= (o.opt(key) as? String).orEmpty().trim().take(max)
    fun licenseUrl(code:String,version:String):String?=when{
        code=="cc0"&&version=="1.0"->"https://creativecommons.org/publicdomain/zero/1.0/"
        code=="pdm"&&version=="1.0"->"https://creativecommons.org/publicdomain/mark/1.0/"
        code in setOf("by","by-sa")&&version in versions->"https://creativecommons.org/licenses/"+code+"/"+version+"/"
        else->null
    }
    fun landing(raw:String):String?{
        val u=raw.toHttpUrlOrNull()?:return null
        return u.takeIf{it.isHttps&&it.port==443&&it.username.isEmpty()&&it.password.isEmpty()&&it.host.contains('.')&&
            it.host.length<=253&&it.host.any{c->c.isLetter()}&& !it.host.endsWith(".local") && !it.host.endsWith(".localhost") }?.toString()
    }
    data class Parsed(val title:String,val code:String,val evidence:RightsEvidence)
    fun parse(o:JSONObject,filter:OpenverseLicenseFilter,fallbackTitle:String):Parsed?{
        if(o.opt("mature")!=false)return null
        val code=text(o,"license");if(code !in filter.codes)return null
        val version=text(o,"license_version")
        val canonical=licenseUrl(code,version)?:return null
        val supplied=text(o,"license_url",1000).toHttpUrlOrNull()?:return null
        if(supplied.toString()!=canonical)return null
        val creator=text(o,"creator")
        if(code in setOf("by","by-sa")&&(creator.isBlank()||creator.equals("Unknown creator",true)))return null
        val source=landing(text(o,"foreign_landing_url",2000))?:return null
        val title=text(o,"title").ifBlank{fallbackTitle}
        val label=when(code){"cc0"->"CC0 1.0";"pdm"->"Public Domain Mark 1.0";else->"CC "+code.uppercase(java.util.Locale.ROOT)+" "+version}
        val credit=text(o,"attribution",2000).ifBlank{title+" — "+creator.ifBlank{"Creator not supplied"}+" · "+label+" · "+source+" · "+canonical}
        return Parsed(title,code,RightsEvidence(label,canonical,creator,source,credit,
            "Indexed license; verify original source and any third-party rights before reuse."))
    }
}
