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

internal enum class HeritageSource(val label:String,val host:String,val needsKey:Boolean){
    LOC("Library of Congress","www.loc.gov",false), EUROPEANA("Europeana","api.europeana.eu",true)
}
internal data class HeritageFilter(val kind:MediaKind=MediaKind.IMAGE,val openOnly:Boolean=true)
internal data class HeritageItem(val identity:AssetIdentity,val kind:MediaKind,val title:String,
    val creator:String,val institution:String,val date:String,val rights:List<String>,
    val sourceUrl:String,val description:String)
internal data class HeritagePage(val items:List<HeritageItem>,val next:Map<String,String>?,val total:Int)
internal object HeritageParser{
    const val PAGE_SIZE=12
    const val MAX_PAGE=100
    const val EUROPEANA_KEY="EUROPEANA"
    const val KEY_GUIDE="https://www.europeana.eu/en/how-to-register-for-and-manage-an-api-key"
    fun validKey(key:String)=key.length in 8..512&&key.all{it.code in 33..126}
    private fun type(kind:MediaKind)=when(kind){MediaKind.IMAGE->"IMAGE";MediaKind.VIDEO->"VIDEO";MediaKind.AUDIO->"SOUND"}
    private fun locPath(kind:MediaKind)=when(kind){MediaKind.IMAGE->"photos";MediaKind.VIDEO->"film-and-videos";MediaKind.AUDIO->"audio"}
    private fun safeSegment(s:String)=s.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,149}"))
    fun validEuropeanaId(id:String):Boolean{
        val parts=id.split('/')
        return id.length<=200&&parts.size==3&&parts[0].isEmpty()&&parts.drop(1).all(::safeSegment)
    }
    fun europeanaUrl(id:String):String{
        require(validEuropeanaId(id))
        return "https://www.europeana.eu/en/item"+id
    }
    fun locId(raw:String):String?{
        val u=raw.toHttpUrlOrNull()?:return null
        if(u.host !in setOf("loc.gov","www.loc.gov")||u.username.isNotEmpty()||u.password.isNotEmpty()||
            u.query!=null||u.fragment!=null||(u.isHttps&&u.port!=443)||(!u.isHttps&&u.port!=80))return null
        val p=u.pathSegments
        return p.getOrNull(1)?.takeIf{p[0]=="item"&&(p.size==2||(p.size==3&&p[2].isEmpty()))&&safeSegment(it)}
    }
    fun locUrl(id:String):String{
        require(safeSegment(id))
        return "https://www.loc.gov/item/"+id+"/"
    }
    fun allowedSource(item:HeritageItem):Boolean=when(item.identity.providerId){
        "EUROPEANA"->validEuropeanaId(item.identity.externalId)&&item.sourceUrl==europeanaUrl(item.identity.externalId)
        "LOC"->safeSegment(item.identity.externalId)&&item.sourceUrl==locUrl(item.identity.externalId)
        else->false
    }
    fun queryUrl(source:HeritageSource,query:String,page:Int,filter:HeritageFilter):HttpUrl{
        require(page in 1..MAX_PAGE)
        val q=SearchPolicy.clean(query).map{if(it.isLetterOrDigit()||it.isWhitespace()||it=='-'||it=='_')it else ' '}.joinToString("").trim()
        require(q.isNotBlank()){"Enter a search keyword"}
        return when(source){
            HeritageSource.LOC->("https://www.loc.gov/"+locPath(filter.kind)+"/").toHttpUrl().newBuilder()
                .addQueryParameter("q",q).addQueryParameter("fo","json").addQueryParameter("c",PAGE_SIZE.toString())
                .addQueryParameter("sp",page.toString()).addQueryParameter("at","results,pagination")
            HeritageSource.EUROPEANA->"https://api.europeana.eu/record/v2/search.json".toHttpUrl().newBuilder()
                .addQueryParameter("query","\""+q+"\"").addQueryParameter("qf","TYPE:"+type(filter.kind))
                .addQueryParameter("media","true").addQueryParameter("profile","standard")
                .addQueryParameter("rows",PAGE_SIZE.toString()).addQueryParameter("start",((page-1)*PAGE_SIZE+1).toString())
                .apply{if(filter.openOnly)addQueryParameter("reusability","open")}
        }.build()
    }
    fun request(source:HeritageSource,url:HttpUrl,key:String?):Request{
        require(url.isHttps&&url.host==source.host&&url.port==443&&url.username.isEmpty()&&url.password.isEmpty())
        val builder=Request.Builder().url(url).header("Accept","application/json")
            .header("User-Agent","StockFinderPro/0.54.0 (Android; contact: Aspirantdigital21@gmail.com)")
        if(source.needsKey){
            require(key!=null&&validKey(key)){"Add your Europeana API key in Settings"}
            builder.header("X-Api-Key",key)
        }else require(key==null)
        return builder.build()
    }
    private fun values(o:JSONObject,k:String,max:Int=800):List<String>{
        val v=o.opt(k)
        return when(v){
            is String->listOf(v)
            is JSONArray->(0 until minOf(v.length(),20)).mapNotNull{v.opt(it) as? String}
            else->emptyList()
        }.map{it.trim().take(max)}.filter{it.isNotBlank()}.distinct()
    }
    private fun text(o:JSONObject,k:String,max:Int=800)=values(o,k,max).joinToString(" · ").take(max)
    private fun ccUrl(raw:String):String?{
        val u=raw.toHttpUrlOrNull()?:return null
        if(u.host!="creativecommons.org"||u.username.isNotEmpty()||u.password.isNotEmpty()||u.query!=null||u.fragment!=null||
            (u.isHttps&&u.port!=443)||(!u.isHttps&&u.port!=80))return null
        return u.newBuilder().scheme("https").port(443).build().toString()
    }
    private fun openClaim(raw:String):Boolean{
        val u=ccUrl(raw)?:return false
        return u in setOf("https://creativecommons.org/publicdomain/zero/1.0/","https://creativecommons.org/publicdomain/mark/1.0/")||
            Regex("https://creativecommons\\.org/licenses/(by|by-sa)/(1\\.0|2\\.0|2\\.5|3\\.0|4\\.0)/").matches(u)
    }
    fun rightsLabel(item:HeritageItem):String{
        if(item.rights.any{r->LicensePolicy.assess(item.identity.providerId,RightsEvidence("",ccUrl(r),item.creator,item.sourceUrl,"","")).eligibility==EditEligibility.BLOCKED})
            return "NC / ND restriction · not eligible for commercial edits"
        if(item.rights.isEmpty())return "Rights not supplied · review required"
        if(item.rights.all(::openClaim))return "Open-license claim · verify original"
        return "Rights statement · review required"
    }
    private fun europeana(o:JSONObject,filter:HeritageFilter):HeritageItem?{
        val id=text(o,"id").takeIf(::validEuropeanaId)?:return null
        if(text(o,"type")!=type(filter.kind))return null
        val rights=(values(o,"rights",1000)+values(o,"edmRights",1000)).distinct()
        if(filter.openOnly&&(rights.isEmpty()||!rights.all(::openClaim)))return null
        val title=text(o,"title").takeIf{it.isNotBlank()}?:return null
        return HeritageItem(AssetIdentity("EUROPEANA",id),filter.kind,title,text(o,"dcCreator"),
            text(o,"dataProvider").ifBlank{text(o,"provider")},text(o,"year",80),rights,europeanaUrl(id),text(o,"dcDescription",2000))
    }
    private fun loc(o:JSONObject,kind:MediaKind):HeritageItem?{
        val id=locId(text(o,"id"))?:return null
        if(o.optBoolean("access_restricted",false))return null
        val title=text(o,"title").takeIf{it.isNotBlank()}?:return null
        val online=values(o,"online_format").map{it.lowercase(java.util.Locale.ROOT)}
        val expected=when(kind){MediaKind.IMAGE->"image";MediaKind.VIDEO->"video";MediaKind.AUDIO->"audio"}
        if(expected !in online)return null
        return HeritageItem(AssetIdentity("LOC",id),kind,title,text(o,"contributor").ifBlank{text(o,"contributor_names")},
            "Library of Congress",text(o,"date",80),(values(o,"rights_advisory",1500)+values(o,"rights",1500)+values(o,"rights_information",1500)).distinct(),
            locUrl(id),text(o,"description",2000).ifBlank{text(o,"summary",2000)})
    }
    fun parse(source:HeritageSource,body:JSONObject,page:Int,filter:HeritageFilter):HeritagePage{
        require(page in 1..MAX_PAGE)
        val rows:JSONArray;val total:Int;val more:Boolean
        when(source){
            HeritageSource.EUROPEANA->{
                if(body.opt("success")!=true)throw ProviderFailure("Europeana request unsuccessful")
                rows=body.optJSONArray("items")?:JSONArray()
                total=body.optInt("totalResults",-1)
                more=page*PAGE_SIZE<total
            }
            HeritageSource.LOC->{
                rows=body.optJSONArray("results")?:throw ProviderFailure("Unexpected Library of Congress response")
                val p=body.optJSONObject("pagination")?:throw ProviderFailure("Missing pagination")
                total=p.optInt("of",-1)
                more=page<p.optInt("total",0)
            }
        }
        if(total<0)throw ProviderFailure("Missing catalog result count")
        val items=(0 until minOf(rows.length(),PAGE_SIZE)).mapNotNull{rows.optJSONObject(it)?.let{v->
            if(source==HeritageSource.EUROPEANA)europeana(v,filter) else loc(v,filter.kind)
        }}.distinctBy{it.identity.key}
        val next=if(page<MAX_PAGE&&rows.length()>0&&more)mapOf("page" to (page+1).toString())else null
        return HeritagePage(items,next,total)
    }
    fun locDetailUrl(id:String)=locUrl(id).toHttpUrl().newBuilder().addQueryParameter("fo","json").addQueryParameter("at","item").build()
    fun resolvedLoc(id:String,body:JSONObject,kind:MediaKind):HeritageItem?=
        body.optJSONObject("item")?.let{loc(it,kind)}?.takeIf{it.identity.externalId==id&&allowedSource(it)}
}
internal class HeritageCatalogAdapter(private val source:HeritageSource,private val http:SecureHttp):
    MediaProviderAdapter<HeritageItem,HeritageFilter,HeritagePage>{
    override val providerId=source.name
    override val kinds=setOf(MediaKind.IMAGE,MediaKind.VIDEO,MediaKind.AUDIO)
    override val needsKey=source.needsKey
    private suspend fun fetch(url:HttpUrl,key:String?):JSONObject{
        val r=http.get(HeritageParser.request(source,url,key),source.host)
        if(r.status==429)throw ProviderFailure("Catalog rate limit reached. Retry later.")
        if(r.status in listOf(401,403)&&source.needsKey)throw ProviderFailure("Check your Europeana key and access")
        if(r.status !in 200..299)throw ProviderFailure("HTTP "+r.status)
        return r.body?:throw ProviderFailure("Empty catalog response")
    }
    override suspend fun search(request:ProviderQuery<HeritageFilter>,key:String?):HeritagePage{
        require(request.kind==request.filters.kind&&request.kind in kinds)
        val page=request.cursor["page"]?.toIntOrNull()?:1
        return HeritageParser.parse(source,fetch(HeritageParser.queryUrl(source,request.query,page,request.filters),key),page,request.filters)
    }
    override suspend fun resolve(externalId:String,kind:MediaKind,key:String?):HeritageItem?{
        // Europeana full records have a separate nested EDM schema; use official page for review.
        if(source!=HeritageSource.LOC)return null
        return HeritageParser.resolvedLoc(externalId,fetch(HeritageParser.locDetailUrl(externalId),key),kind)
    }
}
