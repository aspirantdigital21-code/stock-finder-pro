package com.techwadh.stockfinderpro.core.assets

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.security.MessageDigest

/** Source evidence for one reviewed original; not a guarantee of copyright ownership. */
internal data class CommonsImageOrigin(val openverseId:String,val fileName:String,val creator:String,
    val license:String,val licenseUrl:String,val credit:String,val originalSha1:String,val reviewedAt:Long){
    val sourcePage get()="https://commons.wikimedia.org/wiki/File:"+fileName
    val catalogPage get()="https://openverse.org/image/"+openverseId
    val originalUrl get()=CommonsImagePolicy.originalUrl(fileName)
    fun attribution()=listOf(fileName,creator,credit,license,licenseUrl,sourcePage,catalogPage,
        "Changes: normalized JPEG, resized if necessary; transparency flattened. Review third-party rights.").filter{it.isNotBlank()}.joinToString("\n")
}
internal object CommonsImagePolicy{
    // Deliberately narrow first route: ordinary unescaped ASCII original filenames only.
    fun validName(s:String)=s.length in 5..180&&s.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]*\\.(?i:jpg|jpeg|png|webp)"))&&
        !s.contains("..")
    fun fileName(landing:String):String?{
        val u=landing.toHttpUrlOrNull()?:return null
        if(!u.isHttps||u.host!="commons.wikimedia.org"||u.port!=443||u.username.isNotEmpty()||u.password.isNotEmpty()||
            u.query!=null||u.fragment!=null||u.pathSegments.size!=2||u.pathSegments[0]!="wiki")return null
        val title=u.pathSegments[1]
        if(!title.startsWith("File:"))return null
        return title.removePrefix("File:").replace(' ','_').takeIf(::validName)
    }
    fun originalUrl(name:String):String{
        require(validName(name))
        val hash=MessageDigest.getInstance("MD5").digest(name.toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it.toInt() and 255)}
        return "https://upload.wikimedia.org/wikipedia/commons/"+hash.take(1)+"/"+hash.take(2)+"/"+name
    }
    fun valid(o:CommonsImageOrigin):Boolean{
        if(!StoredMediaCodec.uuid(o.openverseId)||!validName(o.fileName)||o.reviewedAt<=0||
            !o.originalSha1.matches(Regex("[0-9a-f]{40}"))||
            o.creator.isBlank()||o.creator!=StoredMediaCodec.cleanText(o.creator,500)||
            o.credit!=StoredMediaCodec.cleanText(o.credit,1000))return false
        if(listOf(o.creator,o.credit).any{it.contains('<')||it.contains('>')})return false
        return LicensePolicy.strictCommercialCandidate("WIKIMEDIA",RightsEvidence(o.license,o.licenseUrl,o.creator,o.sourcePage,o.credit,""))
    }
    fun encode(o:CommonsImageOrigin)=JSONObject().put("openverseId",o.openverseId).put("fileName",o.fileName)
        .put("creator",o.creator).put("license",o.license).put("licenseUrl",o.licenseUrl)
        .put("credit",o.credit).put("originalSha1",o.originalSha1).put("reviewedAt",o.reviewedAt)
    fun decode(j:JSONObject)=CommonsImageOrigin(j.getString("openverseId"),j.getString("fileName"),j.getString("creator"),
        j.getString("license"),j.getString("licenseUrl"),j.getString("credit"),j.getString("originalSha1"),
        j.getLong("reviewedAt")).also{require(valid(it))}
    fun requestUrl(name:String)= "https://commons.wikimedia.org/w/api.php".toHttpUrl().newBuilder()
        .addQueryParameter("action","query").addQueryParameter("format","json").addQueryParameter("formatversion","2")
        .addQueryParameter("titles","File:"+name).addQueryParameter("prop","imageinfo")
        .addQueryParameter("iiprop","url|mime|size|sha1|extmetadata").addQueryParameter("iilimit","1")
        .addQueryParameter("iiextmetadatalanguage","en").addQueryParameter("maxlag","5").build()
}
