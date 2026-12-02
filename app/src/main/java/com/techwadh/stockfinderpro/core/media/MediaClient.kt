package com.techwadh.stockfinderpro.core.media

import com.techwadh.stockfinderpro.core.search.SearchPolicy
import com.techwadh.stockfinderpro.providers.Provider
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

object MediaClient {
    private const val AGENT = "StockFinderPro/0.6.0 (Android; contact: Aspirantdigital21@gmail.com)"
    // No API credentials on media traffic. Validate every request; follow only same-host HTTPS redirects.
    private val videoClient by lazy { build(false) }
    private val thumbnailClient by lazy { build(true) }
    fun create(thumbnails:Boolean=false): OkHttpClient = if(thumbnails)thumbnailClient else videoClient
    private fun build(thumbnails:Boolean):OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(12,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS)
        .addInterceptor { chain ->
            var request=chain.request().newBuilder()
                .removeHeader("Authorization").removeHeader("Cookie").header("User-Agent",AGENT).build()
            val host=request.url.host
            fun allowed(url:String)=Provider.entries.any { if(thumbnails) SearchPolicy.thumbnailUrl(url,it)!=null else SearchPolicy.mediaUrl(url,it)!=null }
            var count=0
            while(true) {
                if(!allowed(request.url.toString()))
                    throw IOException("Untrusted media URL")
                val response=chain.proceed(request)
                if(response.code !in listOf(301,302,303,307,308)) return@addInterceptor response
                val next=response.header("Location")?.let { request.url.resolve(it) }
                response.close()
                if(next==null || !allowed(next.toString()) ||
                    (next.host!=host && !(thumbnails && host=="upload.wikimedia.org" && next.host=="thumb.wikimedia.org")) || ++count>3)
                    throw IOException("Media redirect rejected")
                request=request.newBuilder().url(next).build()
            }
            @Suppress("UNREACHABLE_CODE")
            throw IOException("Media request failed")
        }.build()
}
