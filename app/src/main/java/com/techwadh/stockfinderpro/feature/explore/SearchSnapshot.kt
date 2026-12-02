package com.techwadh.stockfinderpro.feature.explore

import android.content.Context
import android.util.AtomicFile
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal data class Lane(val provider:Provider,val query:String,var cursor:Map<String,String> = emptyMap(),var finished:Boolean=false,
    var accessible:Int?=null,var reported:Int?=null)
internal data class SearchSnapshot(val query:String,val filters:Filters,val active:Filters,val results:List<Footage>,
    val lanes:List<Lane>,val rounds:Int,val started:Boolean,val timestamp:Long,val interrupted:Boolean)

internal object SnapshotCodec {
    const val TTL=24L*60*60*1000
    private fun Filters.encode()=JSONObject().put("source",source.name).put("orientation",orientation.name)
        .put("quality",quality.name).put("duration",duration.name).put("license",license.name).put("sort",sort.name)
    private fun filters(o:JSONObject)=Filters(Source.valueOf(o.getString("source")),Orientation.valueOf(o.getString("orientation")),
        Quality.valueOf(o.getString("quality")),DurationFilter.valueOf(o.getString("duration")),
        LicenseFilter.valueOf(o.getString("license")),Sort.valueOf(o.getString("sort")))
    private fun Rendition.encode()=JSONObject().put("url",url).put("width",width).put("height",height)
        .put("bytes",bytes).put("mime",mime).put("hash",expectedSha1.orEmpty())
    private fun Footage.encode()=JSONObject().put("provider",provider.name).put("id",id).put("title",title)
        .put("creator",creator).put("source",sourceUrl).put("thumb",thumbnail.orEmpty()).put("duration",duration)
        .put("license",license).put("licenseUrl",licenseUrl.orEmpty()).put("credit",credit).put("restrictions",restrictions)
        .put("sha1",sha1.orEmpty()).put("renditions",JSONArray(renditions.map { it.encode() }))
    private fun footage(o:JSONObject):Footage? {
        val provider=Provider.valueOf(o.getString("provider"))
        if(provider==Provider.PEXELS) return null
        val source=SearchPolicy.sourceUrl(o.getString("source"),provider) ?: return null
        val variants=o.getJSONArray("renditions").let { a -> (0 until a.length()).mapNotNull { i ->
            val x=a.getJSONObject(i)
            val url=SearchPolicy.mediaUrl(x.getString("url"),provider) ?: return@mapNotNull null
            Rendition(url,x.getInt("width"),x.getInt("height"),x.getLong("bytes"),x.getString("mime"),x.optString("hash").ifBlank{null})
        }}
        if(variants.isEmpty()) return null
        return Footage(provider,o.getString("id"),o.getString("title"),o.getString("creator"),source,
            SearchPolicy.thumbnailUrl(o.optString("thumb"),provider),o.getDouble("duration"),
            o.getString("license"),o.optString("licenseUrl").ifBlank{null},o.optString("credit"),o.optString("restrictions"),
            variants,o.optString("sha1").ifBlank{null})
    }
    fun encode(s:SearchSnapshot):String=JSONObject().put("version",1).put("query",s.query)
        .put("filters",s.filters.encode()).put("active",s.active.encode()).put("rounds",s.rounds)
        .put("started",s.started).put("timestamp",s.timestamp).put("interrupted",s.interrupted)
        .put("results",JSONArray(s.results.map{it.encode()}))
        .put("lanes",JSONArray(s.lanes.map { JSONObject().put("provider",it.provider.name).put("query",it.query)
            .put("finished",it.finished).put("accessible",it.accessible ?: -1).put("reported",it.reported ?: -1).put("cursor",JSONObject(it.cursor)) })).toString()
    fun decode(raw:String,now:Long=System.currentTimeMillis()):SearchSnapshot {
        val o=JSONObject(raw)
        check(o.getInt("version")==1)
        val stamp=o.getLong("timestamp")
        val fresh=stamp>0 && now>=stamp && now-stamp<TTL
        val a=o.getJSONArray("results")
        val results=if(fresh) (0 until minOf(a.length(),SearchPolicy.MAX_SNAPSHOT_RESULTS)).mapNotNull { footage(a.getJSONObject(it)) } else emptyList()
        val l=o.getJSONArray("lanes")
        val lanes=if(fresh) (0 until minOf(l.length(),3)).mapNotNull { i ->
            val x=l.getJSONObject(i);val provider=Provider.valueOf(x.getString("provider"))
            if(provider==Provider.PEXELS) return@mapNotNull null
            val cursor=x.getJSONObject("cursor")
            Lane(provider,x.getString("query"),cursor.keys().asSequence()
                .filter{it in setOf("continue","gsroffset","vicontinue","page")}
                .associateWith{cursor.getString(it)},x.getBoolean("finished"),
                x.optInt("accessible",-1).takeIf{it>=0},x.optInt("reported",-1).takeIf{it>=0})
        } else emptyList()
        return SearchSnapshot(o.getString("query").take(100),filters(o.getJSONObject("filters")),filters(o.getJSONObject("active")),
            results,lanes,if(fresh)o.getInt("rounds").coerceAtLeast(0) else 0,
            fresh&&o.getBoolean("started"),if(fresh)stamp else 0,fresh&&o.getBoolean("interrupted"))
    }
}

internal class SnapshotStore(context:Context) {
    private val file=AtomicFile(File(context.applicationContext.filesDir,"last_search_v1.json"))
    fun read():SearchSnapshot?=runCatching {
        if(!file.baseFile.exists()) return@runCatching null
        check(file.baseFile.length()<=MAX_BYTES)
        SnapshotCodec.decode(file.readFully().toString(Charsets.UTF_8))
    }.getOrNull()
    fun write(s:SearchSnapshot) {
        val data=SnapshotCodec.encode(s).toByteArray(Charsets.UTF_8)
        check(data.size<=MAX_BYTES)
        val stream=file.startWrite()
        try {stream.write(data);file.finishWrite(stream)} catch(e:Exception){file.failWrite(stream);throw e}
    }
    private companion object {const val MAX_BYTES=16L*1024*1024}
}
