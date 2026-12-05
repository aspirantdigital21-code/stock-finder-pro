package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.HttpUrl
import org.json.JSONObject
import org.json.JSONTokener

/** Publisher-declared runtime handoff, not arbitrary media request capture. */
internal data class BrowserMediaDeclaration(val page:HttpUrl,val manifestPath:String)
internal object BrowserMediaPolicy{
    fun navigation(origin:HttpUrl,raw:String?):HttpUrl?=raw?.let{UrlVideoPolicy.url(it)}
        ?.takeIf{UrlVideoPolicy.sameOrigin(origin,it)}
    fun declaration(origin:HttpUrl,current:String?,result:String?):BrowserMediaDeclaration?{
        if(result==null||result.length>4096)return null
        val page=navigation(origin,current)?:return null
        return runCatching{
            val encoded=JSONTokener(result).nextValue() as? String?:return null
            val obj=JSONObject(encoded)
            if(obj.opt("page")!=page.toString())return null
            val path=obj.opt("manifest") as? String?:return null
            if(PublisherMediaManifest.endpoint(page,listOf(path))==null)return null
            BrowserMediaDeclaration(page,path)
        }.getOrNull()
    }
}
