package com.techwadh.stockfinderpro.feature.urlsearch

import okhttp3.HttpUrl
import org.json.JSONObject

/**
 * Explicit publisher handoff for dynamic pages, not a browser request sniffer.
 * A page opts in with a response header; its same-origin manifest declares
 * direct playback, download and editing permission for each listed video.
 */
internal object PublisherMediaManifest {
    const val HEADER="X-StockFinder-Media-Manifest"
    const val MAX_BYTES=64L*1024
    fun endpoint(page:HttpUrl,headers:List<String>):HttpUrl? {
        if(headers.size!=1)return null
        val path=headers.single()
        if(!path.startsWith("/")||path.startsWith("//")||!path.endsWith(".json")||
            path.length>1024||path.any{it.code !in 33..126||it in "%\\?#"})return null
        return page.resolve(path)?.let{UrlVideoPolicy.url(it.toString())}
            ?.takeIf{UrlVideoPolicy.sameOrigin(page,it)&&it!=page}
    }
    fun parse(page:HttpUrl,raw:String):List<HttpUrl> {
        require(raw.toByteArray(Charsets.UTF_8).size<=MAX_BYTES)
        val o=JSONObject(raw)
        require(o.opt("version")==1&&o.opt("page")==page.toString())
        val videos=o.getJSONArray("videos")
        require(videos.length() in 1..UrlVideoPolicy.MAX_RESULTS)
        val results=linkedSetOf<HttpUrl>()
        for(i in 0 until videos.length()){
            val item=videos.getJSONObject(i)
            require(item.opt("play")==true&&item.opt("download")==true&&item.opt("edit")==true)
            val src=item.opt("url") as? String?:error("Missing media URL")
            require(src.length in 1..2048&&src.none{it.code !in 33..126||it in "%\\?#&"}&&!src.startsWith("//"))
            val candidate=page.resolve(src)?.let{UrlVideoPolicy.url(it.toString())}?:error("Invalid media URL")
            require(UrlVideoPolicy.sameOrigin(page,candidate)&&UrlVideoPolicy.mime(candidate)!=null)
            require(item.opt("mime")==UrlVideoPolicy.mime(candidate))
            require(results.add(candidate))
        }
        return results.toList()
    }
}
