package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.network.SecureHttp
import com.techwadh.stockfinderpro.feature.library.ImageVideoPolicy
import okhttp3.Request
import org.json.JSONObject
import java.math.BigInteger

internal data class CommonsImageCandidate(val origin:CommonsImageOrigin,val mime:String,val bytes:Long,val width:Int,val height:Int)

internal object CommonsImageResolver{
    fun eligible(item:OpenverseImage)=item.licenseCode in setOf("cc0","by")&&
        CommonsImagePolicy.fileName(item.evidence.sourceUrl)!=null
    private fun value(o:JSONObject,key:String)=o.optJSONObject(key)?.optString("value").orEmpty().trim()
    fun parse(item:OpenverseImage,body:JSONObject,now:Long):CommonsImageCandidate?=runCatching{
        require(eligible(item))
        val name=requireNotNull(CommonsImagePolicy.fileName(item.evidence.sourceUrl))
        require(!body.has("error"))
        val pages=body.getJSONObject("query").getJSONArray("pages")
        require(pages.length()==1)
        val page=pages.getJSONObject(0)
        require(!page.has("missing")&&page.getInt("ns")==6&&page.getString("title").replace(' ','_')=="File:"+name)
        val infos=page.getJSONArray("imageinfo");require(infos.length()==1)
        val info=infos.getJSONObject(0)
        require(info.getString("url")==CommonsImagePolicy.originalUrl(name))
        val mime=info.getString("mime");val bytes=info.getLong("size")
        val width=info.getInt("width");val height=info.getInt("height")
        require(ImageVideoPolicy.validInput(width,height,mime)&&bytes in 1..StoredMediaCodec.MAX_ITEM_BYTES)
        val ext=info.getJSONObject("extmetadata")
        require(value(ext,"Restrictions").isBlank()&&value(ext,"Permission").isBlank())
        val label=value(ext,"LicenseShortName")
        val licenseUrl=value(ext,"LicenseUrl")
        require(licenseUrl==item.evidence.licenseUrl)
        val creator=value(ext,"Artist")
        val credit=value(ext,"Credit")
        val raw=info.getString("sha1")
        val hash=when{
            raw.matches(Regex("[0-9a-f]{40}"))->raw
            raw.matches(Regex("[0-9a-z]{1,31}"))->BigInteger(raw,36).toString(16).padStart(40,'0')
            else->error("Unsupported source digest")
        }
        val origin=CommonsImageOrigin(item.identity.externalId,name,creator,label,licenseUrl,credit,hash,now)
        require(CommonsImagePolicy.valid(origin))
        CommonsImageCandidate(origin,mime,bytes,width,height)
    }.getOrNull()
    suspend fun resolve(item:OpenverseImage,http:SecureHttp=SecureHttp()):CommonsImageCandidate{
        require(eligible(item)){"Original source not supported"}
        // Re-resolve the exact Openverse item and require the original landing and indexed license to agree.
        val fresh=OpenverseImageAdapter(http).resolve(item.identity.externalId,MediaKind.IMAGE,null)
            ?:throw ProviderFailure("Openverse item unavailable")
        require(eligible(fresh)&&fresh.evidence.sourceUrl==item.evidence.sourceUrl&&
            fresh.evidence.licenseUrl==item.evidence.licenseUrl){"Indexed source changed"}
        val name=requireNotNull(CommonsImagePolicy.fileName(fresh.evidence.sourceUrl))
        val req=Request.Builder().url(CommonsImagePolicy.requestUrl(name)).header("Accept","application/json")
            .header("User-Agent","StockFinderPro/0.60.0 (Android; contact: Aspirantdigital21@gmail.com)").build()
        val response=http.get(req,"commons.wikimedia.org")
        if(response.status !in 200..299)throw ProviderFailure("HTTP "+response.status)
        return parse(fresh,response.body?:throw ProviderFailure("Missing source response"),System.currentTimeMillis())
            ?:throw ProviderFailure("Original source evidence or format not supported")
    }
}
