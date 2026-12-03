package com.techwadh.stockfinderpro.core.assets

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Reviewed, source-specific route contract. Only exact reviewed Commons originals are routed in B060. */
internal data class MediaRoute(val providerId:String,val kind:MediaKind,val host:String,val pathPrefix:String,
    val mime:Set<String>,val maxBytes:Long){
    init{
        require(providerId.matches(Regex("[A-Z][A-Z0-9_]{1,39}")))
        require(host.matches(Regex("[a-z0-9.-]+"))&&host.contains('.')&&host.any{it in 'a'..'z'})
        require(pathPrefix.startsWith("/")&&pathPrefix.endsWith("/")&&pathPrefix.length>1&&
            pathPrefix.split('/').filter{it.isNotEmpty()}.all{it.matches(Regex("[A-Za-z0-9_-]+"))})
        require(mime.isNotEmpty()&&mime.all{it.startsWith(kind.name.lowercase(java.util.Locale.ROOT)+"/")})
        require(maxBytes in 1..MediaIngestionPolicy.MAX_REMOTE_BYTES)
    }
}
internal object MediaIngestionPolicy{
    const val MAX_REMOTE_BYTES=256L*1024*1024
    private val activeRoutes:List<MediaRoute> = listOf(MediaRoute("WIKIMEDIA",MediaKind.IMAGE,"upload.wikimedia.org","/wikipedia/commons/",setOf("image/jpeg","image/png","image/webp"),24L*1024*1024))
    fun route(identity:AssetIdentity,kind:MediaKind,url:String):MediaRoute?=
        activeRoutes.firstOrNull{it.providerId==identity.providerId&&it.kind==kind&&allows(it,url)&&CommonsImagePolicy.validName(identity.externalId)&&url==CommonsImagePolicy.originalUrl(identity.externalId)}
    /** Exact HTTPS origin and conservative literal path. Query-bearing/signed URLs need a separate reviewed contract. */
    fun allows(route:MediaRoute,raw:String):Boolean{
        if(raw.length>2048||raw.any{it.isWhitespace()||it.isISOControl()||it=='%'||it=='\\'})return false
        if(!raw.startsWith("https://")||raw.contains("/../")||raw.contains("/./")||raw.endsWith("/..")||raw.endsWith("/."))return false
        val u=raw.toHttpUrlOrNull()?:return false
        return u.isHttps&&u.host==route.host&&u.port==443&&u.username.isEmpty()&&u.password.isEmpty()&&
            u.query==null&&u.fragment==null&&u.encodedPath.startsWith(route.pathPrefix)&&u.encodedPath.length>route.pathPrefix.length
    }
    /** B059 never follows redirects. Any future redirect transport needs separately reviewed per-hop rules. */
    fun redirectAllowed():Boolean=false
    fun accepts(route:MediaRoute,mime:String?,length:Long?)=
        mime in route.mime&&(length==null||length in 1..route.maxBytes)
    fun copiedWithinLimit(route:MediaRoute,bytes:Long)=bytes in 1..route.maxBytes
}
