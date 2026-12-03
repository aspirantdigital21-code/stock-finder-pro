package com.techwadh.stockfinderpro.core.assets

import android.graphics.BitmapFactory
import com.techwadh.stockfinderpro.providers.OpenverseImageParser
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Dedicated anonymous thumbnail-only transport. No arbitrary upstream image fetches. */
internal object OpenverseThumbnailClient{
    private const val LIMIT=2L*1024*1024
    private const val MAX_PIXELS=16_777_216L
    val client by lazy{
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(10,TimeUnit.SECONDS).readTimeout(12,TimeUnit.SECONDS).callTimeout(18,TimeUnit.SECONDS)
            .addInterceptor{chain->
                val request=chain.request().newBuilder().removeHeader("Authorization").removeHeader("Cookie")
                    .header("User-Agent","StockFinderPro/0.51.0 (Android)").build()
                if(!OpenverseImageParser.allowedThumbnail(request.url))throw IOException("Untrusted thumbnail")
                val response=chain.proceed(request)
                if(!response.isSuccessful){response.close();throw IOException("Thumbnail unavailable")}
                response.use{r->
                    val body=r.body?:throw IOException("Missing thumbnail")
                    val type=body.contentType()
                    if(type?.toString()?.substringBefore(';') !in setOf("image/jpeg","image/png","image/webp"))throw IOException("Unsupported thumbnail")
                    if(body.contentLength()>LIMIT)throw IOException("Thumbnail too large")
                    val buffer=Buffer();val source=body.source()
                    while(buffer.size<=LIMIT){
                        val n=source.read(buffer,minOf(8192L,LIMIT+1-buffer.size))
                        if(n==-1L)break
                    }
                    if(buffer.size>LIMIT)throw IOException("Thumbnail too large")
                    val bytes=buffer.readByteArray()
                    val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                    if(options.outWidth !in 1..4096||options.outHeight !in 1..4096||options.outWidth.toLong()*options.outHeight>MAX_PIXELS)
                        throw IOException("Invalid thumbnail dimensions")
                    r.newBuilder().removeHeader("Content-Encoding").header("Content-Length",bytes.size.toString())
                        .body(bytes.toResponseBody(type)).build()
                }
            }.build()
    }
}
