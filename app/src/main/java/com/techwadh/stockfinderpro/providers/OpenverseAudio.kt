package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

internal enum class AudioCategory(val label:String,val code:String?){
    ALL("All audio",null), MUSIC("Music","music"), EFFECTS("Sound effects","sound_effect")
}
internal data class AudioDiscoveryFilter(val license:OpenverseLicenseFilter=OpenverseLicenseFilter.OPEN,
    val category:AudioCategory=AudioCategory.ALL)
internal data class OpenverseAudio(val identity:AssetIdentity,val title:String,val evidence:RightsEvidence,
    val source:String,val category:String,val durationMs:Long?,val filetype:String,val indexedOn:String,val catalogPage:String)
internal data class OpenverseAudioPage(val items:List<OpenverseAudio>,val next:Map<String,String>?,val total:Int)

internal object OpenverseAudioParser{
    const val HOST="api.openverse.org"
    const val PAGE_SIZE=12
    const val MAX_PAGE=100
    fun detailUrl(id:String):HttpUrl{
        require(OpenverseImageParser.validId(id))
        return "https://api.openverse.org/v1/audio/".toHttpUrl().newBuilder().addPathSegment(id).addPathSegment("").build()
    }
    fun catalogUrl(id:String):String{
        require(OpenverseImageParser.validId(id))
        return "https://openverse.org/audio/".toHttpUrl().newBuilder().addPathSegment(id).build().toString()
    }
    fun queryUrl(query:String,page:Int,filter:AudioDiscoveryFilter):HttpUrl{
        val q=SearchPolicy.clean(query);require(q.isNotBlank()&&page in 1..MAX_PAGE)
        return "https://api.openverse.org/v1/audio/".toHttpUrl().newBuilder().addQueryParameter("q",q)
            .addQueryParameter("license",filter.license.codes.joinToString(","))
            .addQueryParameter("page_size",PAGE_SIZE.toString()).addQueryParameter("page",page.toString())
            .addQueryParameter("mature","false").apply{filter.category.code?.let{addQueryParameter("category",it)}}.build()
    }
    fun parseItem(o:JSONObject,filter:AudioDiscoveryFilter):OpenverseAudio?{
        val id=OpenverseMetadata.text(o,"id").takeIf(OpenverseImageParser::validId)?:return null
        val m=OpenverseMetadata.parse(o,filter.license,"Untitled audio")?:return null
        val category=OpenverseMetadata.text(o,"category",60)
        if(filter.category.code!=null&&category!=filter.category.code)return null
        // API duration is milliseconds, not seconds. Missing/invalid stays unknown.
        val duration=o.optLong("duration",-1).takeIf{it in 1L..604800000L}
        return OpenverseAudio(AssetIdentity("OPENVERSE_AUDIO",id),m.title,m.evidence,
            OpenverseMetadata.text(o,"source",100).ifBlank{"Indexed source"},category,duration,
            OpenverseMetadata.text(o,"filetype",20),OpenverseMetadata.text(o,"indexed_on",50),catalogUrl(id))
    }
    fun parse(body:JSONObject,page:Int,filter:AudioDiscoveryFilter):OpenverseAudioPage{
        require(page in 1..MAX_PAGE)
        val rows=body.optJSONArray("results")?:throw ProviderFailure("Unexpected Openverse audio response")
        val total=body.optInt("result_count",-1);val count=body.optInt("page_count",-1)
        if(total<0||count<0)throw ProviderFailure("Missing Openverse pagination metadata")
        val next=if(page<minOf(count,MAX_PAGE)&&rows.length()>0)mapOf("page" to (page+1).toString())else null
        return OpenverseAudioPage((0 until minOf(rows.length(),PAGE_SIZE)).mapNotNull{rows.optJSONObject(it)?.let{v->parseItem(v,filter)}}
            .distinctBy{it.identity.key},next,total)
    }
}
internal class OpenverseAudioAdapter(private val http:SecureHttp):
    MediaProviderAdapter<OpenverseAudio,AudioDiscoveryFilter,OpenverseAudioPage>{
    override val providerId="OPENVERSE_AUDIO"
    override val kinds=setOf(MediaKind.AUDIO)
    override val needsKey=false
    private suspend fun fetch(url:HttpUrl):JSONObject{
        val response=http.get(Request.Builder().url(url).header("Accept","application/json")
            .header("User-Agent","StockFinderPro/0.53.0 (Android; contact: Aspirantdigital21@gmail.com)").build(),OpenverseAudioParser.HOST)
        if(response.status==429)throw ProviderFailure("Openverse rate limit reached. Retry later.")
        if(response.status !in 200..299)throw ProviderFailure("HTTP "+response.status)
        return response.body?:throw ProviderFailure("Empty Openverse response")
    }
    override suspend fun search(request:ProviderQuery<AudioDiscoveryFilter>,key:String?):OpenverseAudioPage{
        require(request.kind in kinds&&key==null)
        val page=request.cursor["page"]?.toIntOrNull()?:1
        return OpenverseAudioParser.parse(fetch(OpenverseAudioParser.queryUrl(request.query,page,request.filters)),page,request.filters)
    }
    override suspend fun resolve(externalId:String,kind:MediaKind,key:String?):OpenverseAudio?{
        require(kind in kinds&&key==null)
        return OpenverseAudioParser.parseItem(fetch(OpenverseAudioParser.detailUrl(externalId)),
            AudioDiscoveryFilter(OpenverseLicenseFilter.REVIEW))?.takeIf{it.identity.externalId==externalId}
    }
}
