package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID

internal enum class OpenverseImageFilter(val label:String,val codes:Set<String>){
    OPEN("CC0 + CC BY",setOf("cc0","by")),
    CC0("CC0 only",setOf("cc0")),
    BY("CC BY only",setOf("by")),
    REVIEW("Include SA / public domain",setOf("cc0","by","by-sa","pdm"))
}
internal data class OpenverseImage(val identity:AssetIdentity,val title:String,val evidence:RightsEvidence,
    val source:String,val width:Int,val height:Int,val thumbnail:String,val indexedOn:String,val licenseCode:String,
    val catalogPage:String)
internal data class OpenversePage(val items:List<OpenverseImage>,val next:Map<String,String>?,val total:Int)
internal object OpenverseImageParser{
    const val HOST="api.openverse.org"
    const val PAGE_SIZE=12
    const val MAX_PAGE=100
    private val versions=setOf("1.0","2.0","2.5","3.0","4.0")
    fun validId(id:String)=runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false)
    fun detailUrl(id:String):HttpUrl{
        require(validId(id))
        return "https://api.openverse.org/v1/images/".toHttpUrl().newBuilder().addPathSegment(id).addPathSegment("").build()
    }
    fun thumbUrl(id:String)=detailUrl(id).newBuilder().addPathSegment("thumb").addPathSegment("").build().toString()
    fun catalogUrl(id:String):String{
        require(validId(id))
        return "https://openverse.org/image/".toHttpUrl().newBuilder().addPathSegment(id).build().toString()
    }
    fun allowedThumbnail(url:HttpUrl):Boolean{
        val parts=url.pathSegments
        return url.isHttps&&url.host==HOST&&url.port==443&&url.username.isEmpty()&&url.password.isEmpty()&&
            url.query==null&&url.fragment==null&&parts.size==5&&parts[0]=="v1"&&parts[1]=="images"&&validId(parts[2])&&parts[3]=="thumb"&&parts[4]==""
    }
    fun queryUrl(query:String,page:Int,filter:OpenverseImageFilter):HttpUrl{
        val q=SearchPolicy.clean(query);require(q.isNotBlank()&&page in 1..MAX_PAGE)
        return "https://api.openverse.org/v1/images/".toHttpUrl().newBuilder().addQueryParameter("q",q)
            .addQueryParameter("license",filter.codes.joinToString(",")).addQueryParameter("page_size",PAGE_SIZE.toString())
            .addQueryParameter("page",page.toString()).addQueryParameter("mature","false").build()
    }
    private fun text(o:JSONObject,key:String,max:Int=500)= (o.opt(key) as? String).orEmpty().trim().take(max)
    private fun licenseUrl(code:String,version:String):String?=when{
        code=="cc0"&&version=="1.0"->"https://creativecommons.org/publicdomain/zero/1.0/"
        code=="pdm"&&version=="1.0"->"https://creativecommons.org/publicdomain/mark/1.0/"
        code in setOf("by","by-sa")&&version in versions->"https://creativecommons.org/licenses/"+code+"/"+version+"/"
        else->null
    }
    private fun landing(raw:String):String?{
        val u=raw.toHttpUrlOrNull()?:return null
        return u.takeIf{it.isHttps&&it.port==443&&it.username.isEmpty()&&it.password.isEmpty()&&it.host.contains('.')&&
            it.host.length<=253&&it.host.any{c->c.isLetter()}&& !it.host.endsWith(".local") && !it.host.endsWith(".localhost") }?.toString()
    }
    fun parseItem(o:JSONObject,filter:OpenverseImageFilter):OpenverseImage?{
        val id=text(o,"id").takeIf(::validId)?:return null
        // Missing/non-boolean maturity metadata is excluded too.
        if(o.opt("mature")!=false)return null
        val code=text(o,"license");if(code !in filter.codes)return null
        val version=text(o,"license_version")
        val canonical=licenseUrl(code,version)?:return null
        val supplied=text(o,"license_url",1000).toHttpUrlOrNull()?:return null
        if(supplied.toString()!=canonical)return null
        val creator=text(o,"creator")
        if(code in setOf("by","by-sa")&&(creator.isBlank()||creator.equals("Unknown creator",true)))return null
        val source=landing(text(o,"foreign_landing_url",2000))?:return null
        val title=text(o,"title").ifBlank{"Untitled image"}
        val label=when(code){"cc0"->"CC0 1.0";"pdm"->"Public Domain Mark 1.0";else->"CC "+code.uppercase(java.util.Locale.ROOT)+" "+version}
        val credit=text(o,"attribution",2000).ifBlank{title+" — "+creator.ifBlank{"Creator not supplied"}+" · "+label+" · "+source+" · "+canonical}
        return OpenverseImage(AssetIdentity("OPENVERSE",id),title,RightsEvidence(label,canonical,creator,source,credit,
            "Indexed license; verify original source and any third-party rights before reuse."),
            text(o,"source",100).ifBlank{"Indexed source"},o.optInt("width").coerceAtLeast(0),o.optInt("height").coerceAtLeast(0),
            thumbUrl(id),text(o,"indexed_on",50),code,catalogUrl(id))
    }
    fun parse(body:JSONObject,page:Int,filter:OpenverseImageFilter):OpenversePage{
        require(page in 1..MAX_PAGE)
        val rows=body.optJSONArray("results")?:throw ProviderFailure("Unexpected Openverse response")
        val total=body.optInt("result_count",-1);val count=body.optInt("page_count",-1)
        if(total<0||count<0)throw ProviderFailure("Missing Openverse pagination metadata")
        val next=if(page<minOf(count,MAX_PAGE)&&rows.length()>0)mapOf("page" to (page+1).toString())else null
        return OpenversePage((0 until minOf(rows.length(),PAGE_SIZE)).mapNotNull{rows.optJSONObject(it)?.let{v->parseItem(v,filter)}}.distinctBy{it.identity.key},next,total)
    }
}
internal class OpenverseImageAdapter(private val http:SecureHttp):
    MediaProviderAdapter<OpenverseImage,OpenverseImageFilter,OpenversePage>{
    override val providerId="OPENVERSE"
    override val kinds=setOf(MediaKind.IMAGE)
    override val needsKey=false
    private suspend fun fetch(url:HttpUrl):JSONObject{
        val response=http.get(Request.Builder().url(url).header("Accept","application/json")
            .header("User-Agent","StockFinderPro/0.51.0 (Android; contact: Aspirantdigital21@gmail.com)").build(),OpenverseImageParser.HOST)
        if(response.status==429)throw ProviderFailure("Openverse rate limit reached. Retry later.")
        if(response.status !in 200..299)throw ProviderFailure("HTTP "+response.status)
        return response.body?:throw ProviderFailure("Empty Openverse response")
    }
    override suspend fun search(request:ProviderQuery<OpenverseImageFilter>,key:String?):OpenversePage{
        require(request.kind in kinds&&key==null)
        val page=request.cursor["page"]?.toIntOrNull()?:1
        return OpenverseImageParser.parse(fetch(OpenverseImageParser.queryUrl(request.query,page,request.filters)),page,request.filters)
    }
    override suspend fun resolve(externalId:String,kind:MediaKind,key:String?):OpenverseImage?{
        require(kind in kinds&&key==null)
        return OpenverseImageParser.parseItem(fetch(OpenverseImageParser.detailUrl(externalId)),OpenverseImageFilter.REVIEW)
            ?.takeIf{it.identity.externalId==externalId}
    }
}
