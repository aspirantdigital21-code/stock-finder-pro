package com.techwadh.stockfinderpro.feature.urlsearch

import com.techwadh.stockfinderpro.feature.studio.RenderInputs
import java.io.File

/** Session-owned copy, independent of the provider transfer library. */
internal data class PreparedUrlVideo(override val file:File,val video:UrlVideo,override val sha256:String,override val probe:RenderInputs.Probe,
    override val localBytes:Long=video.bytes,val range:UrlPreparedRange?=null):PreparedLocalMedia{
    override val sourceHost get()=video.page.host
    val localMime get()=if(range==null)video.mime else "video/mp4"
    val localExtension get()=if(range==null)video.extension else "mp4"
    override fun credits()="Source page: "+video.page+"\nOriginal media: "+video.media+
        (if(range==null)"\nSource SHA-256: "+sha256 else "\nSelected range (ms): "+range.startMs+"–"+range.endMs+
            "\nPrepared clip SHA-256: "+sha256+"\nRemote export body bytes read: "+range.readBytes+"; complete source not verified.")+
        "\nUser confirmed authorization; source rights not independently verified. Preserve all required attribution."
}
