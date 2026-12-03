package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONObject

/** Discovery-only source reference: cannot enter Footage, transfers or Studio. */
internal enum class ScienceSource(val label:String,val apiHost:String){
    NASA("NASA Image & Video Library","images-api.nasa.gov"),
    NASA_SVS("NASA Scientific Visualization Studio","svs.gsfc.nasa.gov")
}
internal data class ScienceItem(val identity:AssetIdentity,val title:String,val description:String,
    val credit:String,val sourceUrl:String,val typeLabel:String,val date:String)
internal data class SciencePage(val items:List<ScienceItem>,val next:Map<String,String>?,val total:Int?)
internal object ScienceCatalogParser {
    const val PAGE_SIZE=12
    const val MAX_PAGE=100
    fun validNasaId(id:String)=id.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,199}"))&&id!="."&&id!=".."
    fun validSvsId(id:String)=id.toLongOrNull()?.let{it>0&&it.toString()==id}==true
    private fun nasaSource(id:String)= "https://images.nasa.gov/details/".toHttpUrl().newBuilder().addPathSegment(id).build().toString()
    private fun svsSource(id:String)="https://svs.gsfc.nasa.gov/".toHttpUrl().newBuilder().addPathSegment(id).addPathSegment("").build().toString()
    fun sourceAllowed(item:ScienceItem):Boolean=when(item.identity.providerId){
        "NASA"->validNasaId(item.identity.externalId)&&item.sourceUrl==nasaSource(item.identity.externalId)
        "NASA_SVS"->validSvsId(item.identity.externalId)&&item.sourceUrl==svsSource(item.identity.externalId)
        else->false
    }
    fun queryUrl(source:ScienceSource,query:String,page:Int):HttpUrl{
        require(page in 1..MAX_PAGE)
        val q=SearchPolicy.clean(query);require(q.isNotBlank())
        return when(source){
            ScienceSource.NASA->"https://images-api.nasa.gov/search".toHttpUrl().newBuilder()
                .addQueryParameter("q",q).addQueryParameter("media_type","video")
                .addQueryParameter("page_size",PAGE_SIZE.toString()).addQueryParameter("page",page.toString())
            ScienceSource.NASA_SVS->"https://svs.gsfc.nasa.gov/api/search/".toHttpUrl().newBuilder()
                .addQueryParameter("search",q).addQueryParameter("limit",PAGE_SIZE.toString())
                .addQueryParameter("offset",((page-1)*PAGE_SIZE).toString())
        }.build()
    }
    private fun field(o:JSONObject,k:String,max:Int=500)=o.optString(k).trim().take(max)
    private fun nasaItem(o:JSONObject):ScienceItem?{
        val d=o.optJSONArray("data")?.optJSONObject(0)?:return null
        if(d.optString("media_type")!="video")return null
        val id=d.optString("nasa_id").takeIf(::validNasaId)?:return null
        val title=field(d,"title").takeIf{it.isNotBlank()}?:return null
        val credit=listOf(field(d,"photographer"),field(d,"secondary_creator"),field(d,"center")).filter{it.isNotBlank()}.distinct().joinToString(" · ")
        return ScienceItem(AssetIdentity("NASA",id),title,field(d,"description",4000),
            credit.ifBlank{"Creator not supplied; verify on source page"},nasaSource(id),"Video",field(d,"date_created",40))
    }
    private fun svsItem(o:JSONObject,detail:Boolean=false):ScienceItem?{
        val id=o.optLong("id").toString().takeIf(::validSvsId)?:return null
        val type=field(o,if(detail)"page_type" else "result_type")
        if(!detail&&type !in setOf("Visualization","Produced Video"))return null
        if(detail&&type!="Visualization")return null
        val title=field(o,"title").takeIf{it.isNotBlank()}?:return null
        return ScienceItem(AssetIdentity("NASA_SVS",id),title,field(o,"description",4000),
            "NASA SVS catalog · check named creators and media-specific credits on source page",
            svsSource(id),if(detail)"Visualization page" else type,field(o,"release_date",40))
    }
    private fun nextPage(page:Int,rawCount:Int,total:Int?,hasNext:Boolean):Map<String,String>? =
        if(page<MAX_PAGE&&rawCount>0&&(hasNext||(total!=null&&page*PAGE_SIZE<total)))mapOf("page" to (page+1).toString()) else null
    fun parse(source:ScienceSource,body:JSONObject,page:Int):SciencePage{
        require(page in 1..MAX_PAGE)
        return when(source){
            ScienceSource.NASA->{
                val collection=body.optJSONObject("collection")?:throw ProviderFailure("Unexpected NASA response")
                val items=collection.optJSONArray("items")?:throw ProviderFailure("Missing NASA results")
                val total=collection.optJSONObject("metadata")?.optInt("total_hits",-1)?.takeIf{it>=0}
                val links=collection.optJSONArray("links")
                val hasNext=links!=null&&(0 until minOf(links.length(),20)).any{links.optJSONObject(it)?.optString("rel")=="next"}
                SciencePage((0 until minOf(items.length(),PAGE_SIZE)).mapNotNull{items.optJSONObject(it)?.let(::nasaItem)}.distinctBy{it.identity.key},
                    nextPage(page,items.length(),total,hasNext),total)
            }
            ScienceSource.NASA_SVS->{
                val items=body.optJSONArray("results")?:throw ProviderFailure("Unexpected SVS response")
                val total=body.optInt("count",-1).takeIf{it>=0}
                val hasNext=!body.isNull("next")&&body.optString("next").isNotBlank()
                SciencePage((0 until minOf(items.length(),PAGE_SIZE)).mapNotNull{items.optJSONObject(it)?.let{v->svsItem(v)}}.distinctBy{it.identity.key},
                    nextPage(page,items.length(),total,hasNext),total)
            }
        }
    }
    fun resolveUrl(source:ScienceSource,id:String):HttpUrl=when(source){
        ScienceSource.NASA->{
            require(validNasaId(id))
            "https://images-api.nasa.gov/search".toHttpUrl().newBuilder().addQueryParameter("nasa_id",id)
                .addQueryParameter("media_type","video").addQueryParameter("page_size","1").build()
        }
        ScienceSource.NASA_SVS->{
            require(validSvsId(id))
            "https://svs.gsfc.nasa.gov/api/".toHttpUrl().newBuilder().addPathSegment(id).addPathSegment("").build()
        }
    }
    fun resolved(source:ScienceSource,id:String,body:JSONObject):ScienceItem? =
        (if(source==ScienceSource.NASA)parse(source,body,1).items.firstOrNull() else svsItem(body,true))
            ?.takeIf{it.identity.externalId==id&&sourceAllowed(it)}
}
internal class ScienceCatalogAdapter(private val source:ScienceSource,private val http:SecureHttp):
    MediaProviderAdapter<ScienceItem,Unit,SciencePage>{
    override val providerId=source.name
    override val kinds=setOf(MediaKind.VIDEO)
    override val needsKey=false
    private suspend fun fetch(url:HttpUrl):JSONObject{
        val request=Request.Builder().url(url).header("Accept","application/json")
            .header("User-Agent","StockFinderPro/0.49.0 (Android; contact: Aspirantdigital21@gmail.com)").build()
        val r=http.get(request,source.apiHost)
        if(r.status !in 200..299)throw ProviderFailure("HTTP "+r.status)
        return r.body?:throw ProviderFailure("Empty catalog response")
    }
    override suspend fun search(request:ProviderQuery<Unit>,key:String?):SciencePage{
        require(request.kind in kinds&&key==null)
        val page=request.cursor["page"]?.toIntOrNull()?:1
        return ScienceCatalogParser.parse(source,fetch(ScienceCatalogParser.queryUrl(source,request.query,page)),page)
    }
    override suspend fun resolve(externalId:String,kind:MediaKind,key:String?):ScienceItem?{
        require(kind in kinds&&key==null)
        return ScienceCatalogParser.resolved(source,externalId,fetch(ScienceCatalogParser.resolveUrl(source,externalId)))
    }
}
