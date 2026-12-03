package com.techwadh.stockfinderpro.core.assets

/** New in-memory asset model; deliberately separate from legacy persisted video IDs. */
enum class MediaKind { VIDEO, IMAGE, AUDIO }
data class AssetIdentity(val providerId:String,val externalId:String){
    init{
        require(providerId.matches(Regex("[A-Z][A-Z0-9_]{1,39}")))
        require(externalId.isNotBlank()&&externalId.length<=200&&externalId.none{it.isISOControl()})
    }
    // Opaque provider identity. Never interpolate into an endpoint or local file path.
    val key get()=providerId+":"+externalId
}
data class AssetVariant(val url:String,val mime:String,val bytes:Long=0,val width:Int=0,val height:Int=0){
    init{require(bytes>=0&&width>=0&&height>=0)}
}
data class RightsEvidence(val licenseLabel:String,val licenseUrl:String?,val creator:String,
    val sourceUrl:String,val credit:String,val restrictions:String)
data class MediaAsset(val identity:AssetIdentity,val kind:MediaKind,val title:String,
    val rights:RightsEvidence,val variants:List<AssetVariant>,val thumbnail:String?=null,
    val durationMs:Long?=null){
    init{
        require(title.isNotBlank()&&title.length<=5000)
        require(variants.size in 1..100&&variants.all{it.mime.startsWith(kind.name.lowercase(java.util.Locale.ROOT)+"/")||(kind==MediaKind.VIDEO&&it.mime=="application/ogg")})
        require(durationMs==null||durationMs>0)
    }
}
