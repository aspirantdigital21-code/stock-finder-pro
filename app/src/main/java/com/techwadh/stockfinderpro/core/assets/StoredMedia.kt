package com.techwadh.stockfinderpro.core.assets

import org.json.JSONObject
import java.util.UUID

/** Durable local asset identity; never coerced into a legacy numeric provider ID. */
internal data class StoredMedia(val id:String,val title:String,val kind:MediaKind,val mime:String,
    val bytes:Long,val sha256:String,val width:Int,val height:Int,val createdAt:Long,val credit:String,val origin:CommonsImageOrigin?=null){
    val identity get()=AssetIdentity("LOCAL",id)
    val provenance get()=if(origin==null)"User-selected local image" else "Openverse · Wikimedia Commons original"
    val rights get()=origin?.let{it.license+" · source reviewed; third-party rights not verified"}?:"User-supplied material; rights not verified"
}
internal object StoredMediaCodec{
    const val MAX_ITEMS=100
    const val MAX_ITEM_BYTES=24L*1024*1024
    const val MAX_TOTAL_BYTES=512L*1024*1024
    const val RESERVE=64L*1024*1024
    const val MAX_METADATA=16_384L
    fun uuid(id:String)=runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false)
    fun cleanText(s:String,max:Int)=s.filterNot{it.isISOControl()}.trim().take(max)
    fun valid(m:StoredMedia)=uuid(m.id)&&m.title.isNotBlank()&&m.title==cleanText(m.title,100)&&
        m.kind==MediaKind.IMAGE&&m.mime=="image/jpeg"&&m.bytes in 1..MAX_ITEM_BYTES&&
        m.sha256.matches(Regex("[0-9a-f]{64}"))&&m.width in 1..2048&&m.height in 1..2048&&
        m.createdAt>0&&m.credit==cleanText(m.credit,500)&&(m.origin==null||CommonsImagePolicy.valid(m.origin))
    fun encode(m:StoredMedia):String{
        require(valid(m))
        return JSONObject().put("version",if(m.origin==null)1 else 2).put("id",m.id).put("title",m.title).put("kind",m.kind.name)
            .put("mime",m.mime).put("bytes",m.bytes).put("sha256",m.sha256).put("width",m.width)
            .put("height",m.height).put("createdAt",m.createdAt).put("credit",m.credit)
            .put("provider","LOCAL").apply{m.origin?.let{put("origin",CommonsImagePolicy.encode(it))}}.toString()
    }
    fun decode(raw:String):StoredMedia{
        require(raw.toByteArray(Charsets.UTF_8).size<=MAX_METADATA)
        val o=JSONObject(raw)
        val version=o.getInt("version");require(version in 1..2&&o.getString("provider")=="LOCAL")
        require((version==2)==o.has("origin"))
        return StoredMedia(o.getString("id"),o.getString("title"),MediaKind.valueOf(o.getString("kind")),
            o.getString("mime"),o.getLong("bytes"),o.getString("sha256"),o.getInt("width"),o.getInt("height"),
            o.getLong("createdAt"),o.getString("credit"),if(version==2)CommonsImagePolicy.decode(o.getJSONObject("origin"))else null).also{require(valid(it))}
    }
}
