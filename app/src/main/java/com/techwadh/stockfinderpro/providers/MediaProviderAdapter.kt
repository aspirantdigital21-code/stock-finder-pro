package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.search.*

/** Typed provider contract; adapters own endpoint/cursor parsing and credential handling. */
internal data class ProviderQuery<F>(val kind:MediaKind,val query:String,val cursor:Map<String,String>,val filters:F)
internal interface MediaProviderAdapter<T,F,P>{
    val providerId:String
    val kinds:Set<MediaKind>
    val needsKey:Boolean
    suspend fun search(request:ProviderQuery<F>,key:String?):P
    suspend fun resolve(externalId:String,kind:MediaKind,key:String?):T?
}
internal class VideoProviderAdapter(private val provider:Provider,private val api:FootageProviders):
    MediaProviderAdapter<Footage,Filters,SearchPage>{
    override val providerId=provider.name
    override val kinds=setOf(MediaKind.VIDEO)
    override val needsKey=provider.needsKey
    private fun credential(key:String?)=key?.takeIf{it.isNotBlank()}?:throw ProviderFailure("Add an API key in Settings")
    override suspend fun search(request:ProviderQuery<Filters>,key:String?):SearchPage{
        require(request.kind in kinds)
        val page=request.cursor["page"]?.toIntOrNull()?:1
        return when(provider){
            Provider.WIKIMEDIA->api.wikimedia(request.query,request.cursor)
            Provider.PIXABAY->api.pixabay(request.query,credential(key),page,request.filters)
            Provider.PEXELS->api.pexels(request.query,credential(key),page,request.filters)
        }
    }
    override suspend fun resolve(externalId:String,kind:MediaKind,key:String?):Footage?{
        require(kind in kinds)
        return when(provider){
            Provider.WIKIMEDIA->api.wikimediaById(externalId)
            Provider.PIXABAY->api.pixabayById(externalId,credential(key))
            Provider.PEXELS->api.pexelsById(externalId,credential(key))
        }
    }
}
internal class VideoProviderRegistry(api:FootageProviders){
    private val adapters=Provider.entries.associateWith{VideoProviderAdapter(it,api)}
    fun adapter(provider:Provider)=adapters.getValue(provider)
}

/** Compatibility adapter. Existing Footage/TransferRecord persistence is unchanged. */
internal fun Footage.rightsEvidence()=RightsEvidence(license,licenseUrl,creator,sourceUrl,credit,restrictions)
internal fun Footage.toMediaAsset()=MediaAsset(
    AssetIdentity(provider.name,id),MediaKind.VIDEO,title.ifBlank{"Video "+id},rightsEvidence(),
    renditions.map{AssetVariant(it.url,it.mime,it.bytes.coerceAtLeast(0),it.width.coerceAtLeast(0),it.height.coerceAtLeast(0))},
    thumbnail,duration.takeIf{it.isFinite()&&it>0}?.let{(it*1000).toLong().coerceAtLeast(1)})
