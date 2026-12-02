package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.search.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject

internal object PexelsParser {
    const val PAGE_SIZE=20
    // Pexels documents the repeated /videos/videos/ segment for single-video lookup.
    fun videoLookupUrl(id:String):okhttp3.HttpUrl {
        require(id.toLongOrNull()?.let{it>0&&it.toString()==id}==true)
        return "https://api.pexels.com/v1/videos/videos/".toHttpUrl().newBuilder().addPathSegment(id).build()
    }
    const val RESTRICTIONS="Creative use only. Do not redistribute standalone footage; simple crop, resize or filters alone do not qualify as meaningful creative work."
    fun video(v:JSONObject):Footage? {
        val id=v.optLong("id").takeIf{it>0}?.toString()?:return null
        val source=SearchPolicy.sourceUrl(v.optString("url"),Provider.PEXELS)?:return null
        val files=v.optJSONArray("video_files")?:return null
        val variants=buildList{
            for(i in 0 until minOf(files.length(),80)){
                val x=files.optJSONObject(i)?:continue
                if(x.optString("file_type")!="video/mp4")continue
                val url=SearchPolicy.mediaUrl(x.optString("link"),Provider.PEXELS)?:continue
                val w=x.optInt("width");val h=x.optInt("height")
                if(w<=0||h<=0)continue
                add(Rendition(url,w,h,x.optLong("file_size",0).coerceAtLeast(0),"video/mp4"))
            }
        }.distinctBy{it.url}
        if(variants.isEmpty())return null
        val slug=source.toHttpUrlOrNull()?.pathSegments?.filter{it.isNotBlank()}?.lastOrNull().orEmpty().removeSuffix("-"+id).replace('-',' ').trim()
        val title=slug.takeIf{it.isNotBlank()&&it!=id}?.take(500)?:"Video "+id
        val creator=v.optJSONObject("user")?.optString("name").orEmpty().trim().take(300).ifBlank{"Unknown creator"}
        val duration=v.optDouble("duration",0.0).takeIf{it.isFinite()&&it>0}?:0.0
        return Footage(Provider.PEXELS,id,title,creator,source,SearchPolicy.thumbnailUrl(v.optString("image"),Provider.PEXELS),duration,
            "Pexels License","https://www.pexels.com/license/","Video by "+creator+" on Pexels — "+source,RESTRICTIONS,variants)
    }
    fun page(body:JSONObject,page:Int,cached:Boolean):SearchPage{
        val a=body.optJSONArray("videos")?:throw ProviderFailure("Unexpected Pexels response")
        val items=(0 until minOf(a.length(),PAGE_SIZE)).mapNotNull{a.optJSONObject(it)?.let(::video)}
        val next=body.optString("next_page").toHttpUrlOrNull()?.takeIf{it.isHttps&&it.host=="api.pexels.com"&&it.port==443&&it.username.isEmpty()&&it.password.isEmpty()}
            ?.queryParameter("page")?.toIntOrNull()?.takeIf{it==page+1&&page in 1 until 1000&&a.length()>0}
        return SearchPage(items,next?.let{mapOf("page" to it.toString())},cached,reported=body.optInt("total_results",0))
    }
}
