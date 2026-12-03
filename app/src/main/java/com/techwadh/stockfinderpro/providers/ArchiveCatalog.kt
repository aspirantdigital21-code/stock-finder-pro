package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.SearchPolicy
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** Archive identifiers are global, not separate IDs for collection membership. */
internal enum class ArchiveCollection(val label:String){ ALL("Internet Archive"), PRELINGER("Prelinger") }
internal data class ArchiveItem(val identity:AssetIdentity,val title:String,val creator:String,
    val sourceUrl:String,val date:String,val collection:List<String>,val licenseUrls:List<String>,
    val rights:String,val copyrightStatus:String,val runtime:String,val description:String){
    val prelinger get()="prelinger" in collection
}
internal data class ArchivePage(val items:List<ArchiveItem>,val next:Map<String,String>?,val total:Int)
internal object ArchiveCatalogParser {
    const val PAGE_SIZE=12
    const val MAX_PAGE=100
    fun validId(id:String)=id.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,99}"))
    fun source(id:String):String{
        require(validId(id))
        return "https://archive.org/details/".toHttpUrl().newBuilder().addPathSegment(id).build().toString()
    }
    fun sourceAllowed(item:ArchiveItem)=item.identity.providerId=="INTERNET_ARCHIVE"&&validId(item.identity.externalId)&&item.sourceUrl==source(item.identity.externalId)
    fun queryUrl(query:String,collection:ArchiveCollection,page:Int):HttpUrl{
        require(page in 1..MAX_PAGE)
        // Literal phrase; restrict query language so a keyword cannot override collection/type filters.
        val words=SearchPolicy.clean(query).map{if(it.isLetterOrDigit()||it.isWhitespace()||it=='-'||it=='_')it else ' '}.joinToString("")
            .replace(Regex("\\s+")," ").trim()
        require(words.isNotBlank()){"Enter a search keyword"}
        val q="mediatype:movies AND "+(if(collection==ArchiveCollection.PRELINGER)"collection:prelinger AND " else "")+"(\""+words+"\")"
        return "https://archive.org/advancedsearch.php".toHttpUrl().newBuilder()
            .addQueryParameter("q",q).apply{
                listOf("identifier","title","creator","date","collection","mediatype","licenseurl","rights","possible-copyright-status","runtime").forEach{addQueryParameter("fl[]",it)}
            }.addQueryParameter("rows",PAGE_SIZE.toString()).addQueryParameter("page",page.toString())
            .addQueryParameter("output","json").build()
    }
    fun metadataUrl(id:String):HttpUrl{
        require(validId(id))
        return "https://archive.org/metadata/".toHttpUrl().newBuilder().addPathSegment(id).addPathSegment("metadata").build()
    }
    private fun strings(o:JSONObject,key:String,max:Int=500):List<String>{
        val value=o.opt(key)
        return when(value){
            is String->listOf(value)
            is JSONArray->(0 until minOf(value.length(),20)).mapNotNull{value.opt(it) as? String}
            else->emptyList()
        }.map{it.trim().take(max)}.filter{it.isNotBlank()}.distinct()
    }
    private fun text(o:JSONObject,key:String,max:Int=500)=strings(o,key,max).joinToString(" · ").take(max)
    private fun item(o:JSONObject):ArchiveItem?{
        val id=(o.opt("identifier") as? String)?.takeIf(::validId)?:return null
        if(strings(o,"mediatype")!=listOf("movies"))return null
        val title=text(o,"title").takeIf{it.isNotBlank()}?:return null
        return ArchiveItem(AssetIdentity("INTERNET_ARCHIVE",id),title,text(o,"creator"),source(id),
            text(o,"date",80),strings(o,"collection",100),strings(o,"licenseurl",1000),
            text(o,"rights",2000),text(o,"possible-copyright-status",2000),text(o,"runtime",80),text(o,"description",2000))
    }
    fun parse(body:JSONObject,collection:ArchiveCollection,page:Int):ArchivePage{
        require(page in 1..MAX_PAGE)
        val response=body.optJSONObject("response")?:throw ProviderFailure("Unexpected Archive response")
        val docs=response.optJSONArray("docs")?:throw ProviderFailure("Missing Archive results")
        val total=response.optInt("numFound",-1)
        if(total<0)throw ProviderFailure("Missing Archive result count")
        val items=(0 until minOf(docs.length(),PAGE_SIZE)).mapNotNull{docs.optJSONObject(it)?.let(::item)}
            .filter{collection!=ArchiveCollection.PRELINGER||it.prelinger}.distinctBy{it.identity.key}
        val next=if(page<MAX_PAGE&&docs.length()>0&&page*PAGE_SIZE<total)mapOf("page" to (page+1).toString())else null
        return ArchivePage(items,next,total)
    }
    fun resolved(id:String,body:JSONObject,collection:ArchiveCollection):ArchiveItem?=
        body.optJSONObject("result")?.let(::item)?.takeIf{it.identity.externalId==id&&sourceAllowed(it)&&(collection!=ArchiveCollection.PRELINGER||it.prelinger)}

    /** Display metadata only; neither an uploader license nor collection membership clears an item. */
    fun rightsAssessment(item:ArchiveItem):LicenseAssessment{
        val raw=item.licenseUrls.singleOrNull()
        // Historic IA metadata often uses HTTP CC links. Upgrade only the exact canonical CC host/port.
        val u=raw?.toHttpUrlOrNull()
        val canonical=u?.takeIf{it.host=="creativecommons.org"&&it.username.isEmpty()&&it.password.isEmpty()&&
            (it.isHttps&&it.port==443||!it.isHttps&&it.port==80)}?.newBuilder()?.scheme("https")?.port(443)?.build()?.toString()
        if(item.licenseUrls.size>1)return LicenseAssessment(RightsClass.UNKNOWN,EditEligibility.REVIEW,"Multiple license statements; review all on the source.")
        val assessment=LicensePolicy.assess(item.identity.providerId,RightsEvidence("",canonical,item.creator,item.sourceUrl,"",item.rights+" "+item.copyrightStatus))
        // No new provider is recognized as an open-rights candidate in B050.
        return if(assessment.eligibility==EditEligibility.BLOCKED||assessment.rights==RightsClass.CC_BY_SA||assessment.rights==RightsClass.PUBLIC_DOMAIN_CLAIM)
            assessment else LicenseAssessment(RightsClass.UNKNOWN,EditEligibility.REVIEW,"Uploader-supplied rights metadata requires item and file-level review.")
    }
}
internal class ArchiveCatalogAdapter(private val http:SecureHttp,private val collection:ArchiveCollection):
    MediaProviderAdapter<ArchiveItem,Unit,ArchivePage>{
    override val providerId="INTERNET_ARCHIVE"
    override val kinds=setOf(MediaKind.VIDEO)
    override val needsKey=false
    private suspend fun fetch(url:HttpUrl):JSONObject{
        val r=http.get(Request.Builder().url(url).header("Accept","application/json")
            .header("User-Agent","StockFinderPro/0.50.0 (Android; contact: Aspirantdigital21@gmail.com)").build(),"archive.org")
        if(r.status !in 200..299)throw ProviderFailure("HTTP "+r.status)
        val body=r.body?:throw ProviderFailure("Empty Archive response")
        if(body.has("error"))throw ProviderFailure("Archive metadata unavailable")
        return body
    }
    override suspend fun search(request:ProviderQuery<Unit>,key:String?):ArchivePage{
        require(request.kind in kinds&&key==null)
        val page=request.cursor["page"]?.toIntOrNull()?:1
        return ArchiveCatalogParser.parse(fetch(ArchiveCatalogParser.queryUrl(request.query,collection,page)),collection,page)
    }
    override suspend fun resolve(externalId:String,kind:MediaKind,key:String?):ArchiveItem?{
        require(kind in kinds&&key==null)
        return ArchiveCatalogParser.resolved(externalId,fetch(ArchiveCatalogParser.metadataUrl(externalId)),collection)
    }
}
