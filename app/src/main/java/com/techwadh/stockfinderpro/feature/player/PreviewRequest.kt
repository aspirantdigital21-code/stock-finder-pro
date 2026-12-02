package com.techwadh.stockfinderpro.feature.player
import com.techwadh.stockfinderpro.core.search.Footage
import com.techwadh.stockfinderpro.core.search.Rendition
import java.io.File
data class PreviewRequest(val clip:Footage,val localFile:File?=null,val onDownload:((Rendition)->Unit)?=null)
