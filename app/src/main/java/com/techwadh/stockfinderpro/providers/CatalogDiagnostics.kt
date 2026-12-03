package com.techwadh.stockfinderpro.providers

import com.techwadh.stockfinderpro.core.assets.MediaKind
import com.techwadh.stockfinderpro.core.network.SecureHttp
import java.io.IOException
import kotlinx.coroutines.*

internal enum class CatalogCheckStatus(val label:String){
    READY("Reviewable results returned"), EMPTY("Response accepted · no reviewable records"),
    KEY_REQUIRED("Saved API key required"), KEY_UNREADABLE("Saved key could not be read"),
    RATE_LIMIT("Rate limited · retry later"), AUTH("Authentication or access rejected"),
    REDIRECT("Redirect blocked"), HTTP_ERROR("Provider HTTP error"),
    RESPONSE("Invalid or unsupported catalog response"), NETWORK("Network request failed"),
    TIMEOUT("Request timed out"), CANCELLED("Cancelled"), UNAVAILABLE("Catalog unavailable")
}
internal data class CatalogCheckResult(val status:CatalogCheckStatus,val elapsedMs:Long=0,
    val count:Int?=null,val httpCode:Int?=null){
    fun summary():String=buildString{
        append(status.label)
        httpCode?.let{append(" · HTTP ").append(it)}
        count?.let{append(" · ").append(it).append(" records")}
        append(" · ").append(elapsedMs).append(" ms")
    }
}

/** Only fixed labels and bounded numeric metadata leave this policy. Never report exception text. */
internal object CatalogCheckPolicy{
    fun failure(e:Exception):CatalogCheckResult{
        if(e is CancellationException)throw e
        if(e is ProviderFailure){
            val code=Regex("^HTTP ([1-5][0-9]{2})$").matchEntire(e.safeMessage)?.groupValues?.get(1)?.toInt()
            val status=when{
                code==429||e.safeMessage in setOf("Catalog rate limit reached. Retry later.","Openverse rate limit reached. Retry later.")->CatalogCheckStatus.RATE_LIMIT
                code==401||code==403||e.safeMessage=="Check your Europeana key and access"->CatalogCheckStatus.AUTH
                code!=null&&code in 300..399->CatalogCheckStatus.REDIRECT
                code!=null->CatalogCheckStatus.HTTP_ERROR
                else->CatalogCheckStatus.RESPONSE
            }
            return CatalogCheckResult(status,httpCode=code)
        }
        return CatalogCheckResult(when(e){
            is IOException->if(e.message=="Invalid or unreadable API response")CatalogCheckStatus.RESPONSE else CatalogCheckStatus.NETWORK
            else->CatalogCheckStatus.UNAVAILABLE
        })
    }
    suspend fun run(timeoutMs:Long=75_000L,load:suspend ()->Int):CatalogCheckResult{
        require(timeoutMs>0)
        val start=System.nanoTime()
        val result=try{
            val count=withTimeoutOrNull(timeoutMs){load()}
            when{
                count==null->CatalogCheckResult(CatalogCheckStatus.TIMEOUT)
                count<0->CatalogCheckResult(CatalogCheckStatus.RESPONSE)
                count==0->CatalogCheckResult(CatalogCheckStatus.EMPTY,count=0)
                else->CatalogCheckResult(CatalogCheckStatus.READY,count=count)
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){failure(e)}
        currentCoroutineContext().ensureActive()
        return result.copy(elapsedMs=((System.nanoTime()-start)/1_000_000L).coerceAtLeast(0))
    }
}

internal enum class CatalogProbe(val label:String,val needsKey:Boolean=false){
    NASA("NASA Library"), SVS("NASA SVS"), ARCHIVE("Internet Archive"), PRELINGER("Prelinger"),
    IMAGE("Openverse images"), AUDIO("Openverse audio"), LOC("Library of Congress"), EUROPEANA("Europeana",true)
}

/** Explicit single first-page checks using the same catalog adapters as Explore. No media fetch. */
internal class CatalogDiagnostics(private val http:SecureHttp=SecureHttp()){
    suspend fun test(source:CatalogProbe,readKey:suspend ()->String?):CatalogCheckResult{
        val key=if(source.needsKey)try{readKey()}catch(e:CancellationException){throw e}
            catch(_:Exception){return CatalogCheckResult(CatalogCheckStatus.KEY_UNREADABLE)} else null
        if(source.needsKey&&key.isNullOrBlank())return CatalogCheckResult(CatalogCheckStatus.KEY_REQUIRED)
        return CatalogCheckPolicy.run{
            val q="landscape"
            when(source){
                CatalogProbe.NASA,CatalogProbe.SVS->ScienceCatalogAdapter(
                    if(source==CatalogProbe.NASA)ScienceSource.NASA else ScienceSource.NASA_SVS,http)
                    .search(ProviderQuery(MediaKind.VIDEO,q,emptyMap(),Unit),null).items.size
                CatalogProbe.ARCHIVE,CatalogProbe.PRELINGER->ArchiveCatalogAdapter(http,
                    if(source==CatalogProbe.ARCHIVE)ArchiveCollection.ALL else ArchiveCollection.PRELINGER)
                    .search(ProviderQuery(MediaKind.VIDEO,q,emptyMap(),Unit),null).items.size
                CatalogProbe.IMAGE->OpenverseImageAdapter(http)
                    .search(ProviderQuery(MediaKind.IMAGE,q,emptyMap(),OpenverseImageFilter.OPEN),null).items.size
                CatalogProbe.AUDIO->OpenverseAudioAdapter(http)
                    .search(ProviderQuery(MediaKind.AUDIO,"piano",emptyMap(),AudioDiscoveryFilter()),null).items.size
                CatalogProbe.LOC,CatalogProbe.EUROPEANA->HeritageCatalogAdapter(
                    if(source==CatalogProbe.LOC)HeritageSource.LOC else HeritageSource.EUROPEANA,http)
                    .search(ProviderQuery(MediaKind.IMAGE,q,emptyMap(),HeritageFilter(MediaKind.IMAGE)),key).items.size
            }
        }
    }
}
