package com.techwadh.stockfinderpro.core.assets

import com.techwadh.stockfinderpro.providers.*
import org.json.JSONArray
import org.json.JSONObject

/** A catalog bookmark, never a downloaded media record or evidence of copyright clearance. */
internal data class AssetReference(val identity:AssetIdentity,val kind:MediaKind,val title:String,
    val creator:String,val rights:String,val credit:String,val description:String,val sourceUrl:String,val savedAt:Long=0){
    val key get()=identity.key+":"+kind.name
    val provider get()=SourceDirectory.entries.firstOrNull{it.id==identity.providerId}?.name?:identity.providerId
    fun referenceText()=listOf(title,creator,provider,sourceUrl,rights,credit,"Catalog metadata only. Verify rights at original source.").filter{it.isNotBlank()}.joinToString("\n")
}
internal object AssetReferencePolicy{
    const val MAX_REFERENCES=200
    const val MAX_JSON_CHARS=2_000_000
    fun source(id:AssetIdentity,kind:MediaKind):String?=runCatching{
        val v=id.externalId
        when(id.providerId){
            "NASA"->if(kind==MediaKind.VIDEO&&ScienceCatalogParser.validNasaId(v))"https://images.nasa.gov/details/"+v else null
            "NASA_SVS"->if(kind==MediaKind.VIDEO&&ScienceCatalogParser.validSvsId(v))"https://svs.gsfc.nasa.gov/"+v+"/" else null
            "INTERNET_ARCHIVE"->if(kind==MediaKind.VIDEO&&ArchiveCatalogParser.validId(v))ArchiveCatalogParser.source(v)else null
            "OPENVERSE"->if(kind==MediaKind.IMAGE)OpenverseImageParser.catalogUrl(v)else null
            "OPENVERSE_AUDIO"->if(kind==MediaKind.AUDIO)OpenverseAudioParser.catalogUrl(v)else null
            "EUROPEANA"->HeritageParser.europeanaUrl(v)
            "LOC"->HeritageParser.locUrl(v)
            else->null
        }
    }.getOrNull()
    fun valid(r:AssetReference)=r.title.isNotBlank()&&r.title.length<=500&&r.creator.length<=800&&
        r.rights.length<=2500&&r.credit.length<=2500&&r.description.length<=2000&&r.savedAt>=0&&
        r.sourceUrl==source(r.identity,r.kind)
    fun make(id:AssetIdentity,kind:MediaKind,title:String,creator:String,rights:String,credit:String,description:String,url:String)=
        AssetReference(id,kind,title.take(500),creator.take(800),rights.take(2500),credit.take(2500),description.take(2000),url)
            .also{require(valid(it)){"Invalid catalog reference"}}
    fun encode(items:List<AssetReference>):String{
        require(items.size<=MAX_REFERENCES&&items.all(::valid)&&items.map{it.key}.distinct().size==items.size)
        val rows=JSONArray()
        items.forEach{r->rows.put(JSONObject().put("provider",r.identity.providerId).put("id",r.identity.externalId)
            .put("kind",r.kind.name).put("title",r.title).put("creator",r.creator).put("rights",r.rights)
            .put("credit",r.credit).put("description",r.description).put("source",r.sourceUrl).put("savedAt",r.savedAt))}
        return JSONObject().put("version",1).put("items",rows).toString().also{require(it.length<=MAX_JSON_CHARS)}
    }
    fun decode(raw:String):List<AssetReference>{
        require(raw.length<=MAX_JSON_CHARS)
        val root=JSONObject(raw);require(root.getInt("version")==1)
        val rows=root.getJSONArray("items");require(rows.length()<=MAX_REFERENCES)
        val result=(0 until rows.length()).map{i->
            val o=rows.getJSONObject(i)
            AssetReference(AssetIdentity(o.getString("provider"),o.getString("id")),MediaKind.valueOf(o.getString("kind")),
                o.getString("title"),o.getString("creator"),o.getString("rights"),o.getString("credit"),
                o.getString("description"),o.getString("source"),o.getLong("savedAt")).also{require(valid(it))}
        }
        require(result.map{it.key}.distinct().size==result.size)
        return result
    }
    fun upsert(items:List<AssetReference>,item:AssetReference,now:Long):List<AssetReference>{
        require(valid(item)&&now>0)
        check(items.any{it.key==item.key}||items.size<MAX_REFERENCES){"Reference library full (200). Remove one first."}
        return listOf(item.copy(savedAt=now))+items.filterNot{it.key==item.key}
    }
}
internal fun ScienceItem.asReference()=AssetReferencePolicy.make(identity,MediaKind.VIDEO,title,credit,"Rights review required",credit,description,sourceUrl)
internal fun ArchiveItem.asReference()=AssetReferencePolicy.make(identity,MediaKind.VIDEO,title,creator,
    listOf(licenseUrls.joinToString("\n"),rights,copyrightStatus).filter{it.isNotBlank()}.joinToString("\n"),
    if(prelinger)"Archival footage supplied by Internet Archive (at archive.org) in association with Prelinger Archives." else creator,description,sourceUrl)
internal fun OpenverseImage.asReference()=AssetReferencePolicy.make(identity,MediaKind.IMAGE,title,evidence.creator,
    evidence.licenseLabel+" · "+evidence.licenseUrl,evidence.credit,evidence.sourceUrl,catalogPage)
internal fun OpenverseAudio.asReference()=AssetReferencePolicy.make(identity,MediaKind.AUDIO,title,evidence.creator,
    evidence.licenseLabel+" · "+evidence.licenseUrl,evidence.credit,category+" · "+evidence.sourceUrl,catalogPage)
internal fun HeritageItem.asReference()=AssetReferencePolicy.make(identity,kind,title,creator,rights.joinToString("\n"),institution,description,sourceUrl)
