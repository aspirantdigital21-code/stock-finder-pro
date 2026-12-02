package com.techwadh.stockfinderpro.providers

import android.text.Html
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.core.search.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

data class SearchPage(val items:List<Footage>,val next:Map<String,String>?,val cached:Boolean=false,val accessible:Int?=null,val reported:Int?=null)
class ProviderFailure(val safeMessage:String):Exception(safeMessage)

class FootageProviders(private val http:SecureHttp,private val cache:PixabayCache) {
    private fun request(url:okhttp3.HttpUrl)=Request.Builder().url(url)
        .header("Accept","application/json")
        .header("User-Agent","StockFinderPro/0.6.0 (Android; contact: Aspirantdigital21@gmail.com)").build()

    private suspend fun fetch(provider:Provider,request:Request):JSONObject {
        val r=http.get(request,provider.host)
        if(r.status !in 200..299) throw ProviderFailure("HTTP ${r.status}")
        val body=r.body ?: throw ProviderFailure("Empty response")
        if(body.has("error")) throw ProviderFailure("Provider API error")
        return body
    }

    suspend fun wikimedia(query:String,cursor:Map<String,String>):SearchPage {
        val builder=wikimediaBuilder().addQueryParameter("generator","search")
            .addQueryParameter("gsrnamespace","6").addQueryParameter("gsrsearch","$query filetype:video")
            .addQueryParameter("gsrlimit","12")
        cursor.filterKeys { it in setOf("continue","gsroffset","vicontinue") }.forEach { (k,v)->builder.addQueryParameter(k,v) }
        return parseWikimedia(fetch(Provider.WIKIMEDIA,request(builder.build())))
    }

    suspend fun wikimediaById(id:String):Footage? {
        require(id.toLongOrNull()?.let { it>0 }==true)
        val body=fetch(Provider.WIKIMEDIA,request(wikimediaBuilder().addQueryParameter("pageids",id).build()))
        return parseWikimedia(body).items.firstOrNull { it.id==id }
    }

    private fun wikimediaBuilder()="https://commons.wikimedia.org/w/api.php".toHttpUrl().newBuilder()
            .addQueryParameter("action","query").addQueryParameter("prop","videoinfo")
            .addQueryParameter("viprop","url|size|mime|sha1|extmetadata|derivatives|thumbmime")
            .addQueryParameter("viurlwidth","330").addQueryParameter("viextmetadatalanguage","en")
            .addQueryParameter("viextmetadatafilter","Artist|Credit|LicenseShortName|LicenseUrl|Attribution|AttributionRequired|Restrictions")
            .addQueryParameter("format","json").addQueryParameter("formatversion","2").addQueryParameter("maxlag","5")
    private fun parseWikimedia(body:JSONObject):SearchPage {
        val pages=body.optJSONObject("query")?.optJSONArray("pages")
        val results=buildList {
            if(pages!=null) for(i in 0 until pages.length()) {
                val p=pages.optJSONObject(i) ?: continue
                val v=p.optJSONArray("videoinfo")?.optJSONObject(0) ?: continue
                val mime=v.optString("mime")
                if(!mime.startsWith("video/") && mime!="application/ogg") continue
                val id=p.optLong("pageid",0L).toString()
                if(id=="0") continue
                val source=SearchPolicy.sourceUrl(v.optString("descriptionurl"),Provider.WIKIMEDIA) ?: continue
                val url=SearchPolicy.mediaUrl(v.optString("url"),Provider.WIKIMEDIA) ?: continue
                val hash=v.optString("sha1").takeIf { it.isNotBlank() }
                val variants=mutableListOf(Rendition(url,v.optInt("width"),v.optInt("height"),v.optLong("size"),mime,hash))
                val deriv=v.optJSONArray("derivatives")
                if(deriv!=null) for(j in 0 until deriv.length()) {
                    val x=deriv.optJSONObject(j) ?: continue
                    val media=SearchPolicy.mediaUrl(x.optString("src"),Provider.WIKIMEDIA) ?: continue
                    val type=x.optString("type").substringBefore(';')
                    if(!type.startsWith("video/")) continue
                    val width=x.optInt("width"); val height=x.optInt("height")
                    if(width>0 && height>0) variants.add(Rendition(media,width,height,x.optLong("size"),type))
                }
                val meta=v.optJSONObject("extmetadata")
                fun field(key:String)=plain(meta?.optJSONObject(key)?.optString("value").orEmpty())
                add(Footage(Provider.WIKIMEDIA,id,plain(p.optString("title").removePrefix("File:").replace('_',' ')),
                    field("Artist").ifBlank { "Unknown creator" },source,SearchPolicy.thumbnailUrl(v.optString("thumburl"),Provider.WIKIMEDIA),
                    v.optDouble("duration",0.0).takeIf { it.isFinite() && it>0 } ?: 0.0,
                    field("LicenseShortName").ifBlank { "Unknown — review source" },
                    field("LicenseUrl").ifBlank { null },field("Attribution").ifBlank { field("Credit") },
                    field("Restrictions"),variants.distinctBy { it.url },hash))
            }
        }
        val next=body.optJSONObject("continue")?.let { o ->
            o.keys().asSequence().filter { it in setOf("continue","gsroffset","vicontinue") }.associateWith { o.optString(it) }.takeIf { it.isNotEmpty() }
        }
        return SearchPage(results,next)
    }

    suspend fun pixabay(query:String,key:String,page:Int,filters:Filters):SearchPage {
        val builder="https://pixabay.com/api/videos/".toHttpUrl().newBuilder()
            .addQueryParameter("key",key).addQueryParameter("q",query)
            .addQueryParameter("safesearch","true").addQueryParameter("per_page",PaginationPolicy.PIXABAY_PAGE_SIZE.toString())
            .addQueryParameter("page",page.toString()).addQueryParameter("order","popular")
        if(filters.quality.edge>0) {
            builder.addQueryParameter("min_width",filters.quality.edge.toString())
            builder.addQueryParameter("min_height",filters.quality.edge.toString())
        }
        return pixabayPage(builder.build(),page)
    }

    suspend fun pixabayById(id:String,key:String):Footage? {
        require(id.toLongOrNull()?.let{it>0}==true)
        val url="https://pixabay.com/api/videos/".toHttpUrl().newBuilder()
            .addQueryParameter("key",key).addQueryParameter("id",id)
            .addQueryParameter("safesearch","true").build()
        return pixabayPage(url,1).items.firstOrNull{it.id==id}
    }

    private suspend fun pixabayPage(url:okhttp3.HttpUrl,page:Int):SearchPage {
        val (body,cached)=try { cache.getOrFetch(url.toString()) {
            fetch(Provider.PIXABAY,request(url)).also {
                if(it.optJSONArray("hits")==null || !it.has("totalHits")) throw ProviderFailure("Unexpected response format")
            }
        }
        } catch(_:PixabayCacheFullException) { throw ProviderFailure("Not enough free device storage for a new cached response. Free at least 17 MiB and retry. Existing cached searches still work.") }
        val hits=body.optJSONArray("hits") ?: throw ProviderFailure("Unexpected response format")
        val results=buildList {
            for(i in 0 until hits.length()) {
                val h=hits.optJSONObject(i) ?: continue
                val id=h.optLong("id",0).toString(); if(id=="0") continue
                val source=SearchPolicy.sourceUrl(h.optString("pageURL"),Provider.PIXABAY) ?: continue
                val videos=h.optJSONObject("videos") ?: continue
                var thumbnail:String?=null
                val variants=buildList {
                    for(name in listOf("tiny","small","medium","large")) {
                        val v=videos.optJSONObject(name) ?: continue
                        val media=SearchPolicy.mediaUrl(v.optString("url"),Provider.PIXABAY) ?: continue
                        val width=v.optInt("width");val height=v.optInt("height")
                        if(width<=0||height<=0) continue
                        if(thumbnail==null) thumbnail=SearchPolicy.thumbnailUrl(v.optString("thumbnail"),Provider.PIXABAY)
                        add(Rendition(media,width,height,v.optLong("size"),"video/mp4"))
                    }
                }
                if(variants.isEmpty()) continue
                add(Footage(Provider.PIXABAY,id,plain(h.optString("tags")).ifBlank { "Video $id" },
                    plain(h.optString("user")).ifBlank { "Unknown creator" },source,thumbnail,
                    h.optDouble("duration",0.0).takeIf { it.isFinite() && it>0 } ?: 0.0,
                    "Pixabay Content License","https://pixabay.com/service/license-summary/","","",variants))
            }
        }
        val accessible=body.optInt("totalHits",-1)
        if(accessible<0) throw ProviderFailure("Missing accessible result count")
        val reported=body.optInt("total",accessible).coerceAtLeast(accessible)
        val next=PaginationPolicy.nextPixabayPage(page,accessible,hits.length())?.let{mapOf("page" to it.toString())}
        return SearchPage(results,next,cached,accessible,reported)
    }
    private suspend fun pexelsResponse(url:okhttp3.HttpUrl,key:String,validate:(JSONObject)->Boolean):Pair<JSONObject,Boolean> {
        require(key.isNotBlank()&&key.all{it.code in 33..126})
        return try { cache.getOrFetch("pexels:"+key+":"+url.toString()) {
            val r=http.get(request(url).newBuilder().header("Authorization",key).build(),Provider.PEXELS.host)
            if(r.status==429)throw ProviderFailure("Rate limit reached. Retry later.")
            if(r.status !in 200..299)throw ProviderFailure("HTTP "+r.status)
            val body=r.body?:throw ProviderFailure("Empty response")
            if(!validate(body))throw ProviderFailure("Unexpected Pexels response")
            body
        }}catch(_:PixabayCacheFullException){throw ProviderFailure("Not enough storage for cached response")}
    }
    suspend fun pexels(query:String,key:String,page:Int,filters:Filters):SearchPage {
        require(page in 1..1000)
        val b="https://api.pexels.com/v1/videos/search".toHttpUrl().newBuilder()
            .addQueryParameter("query",SearchPolicy.clean(query).lowercase(java.util.Locale.ROOT))
            .addQueryParameter("page",page.toString()).addQueryParameter("per_page",PexelsParser.PAGE_SIZE.toString())
        if(filters.orientation!=Orientation.ANY)b.addQueryParameter("orientation",filters.orientation.name.lowercase(java.util.Locale.ROOT))
        val (body,cached)=pexelsResponse(b.build(),key){it.optJSONArray("videos")!=null}
        return PexelsParser.page(body,page,cached)
    }
    suspend fun pexelsById(id:String,key:String):Footage? {
        require(id.toLongOrNull()?.let{it>0}==true)
        val (body,_)=pexelsResponse(("https://api.pexels.com/v1/videos/"+id).toHttpUrl(),key){it.optLong("id")>0}
        return PexelsParser.video(body)?.takeIf{it.id==id}
    }
    private fun plain(value:String)=Html.fromHtml(value,Html.FROM_HTML_MODE_LEGACY).toString().trim().take(500)
}
