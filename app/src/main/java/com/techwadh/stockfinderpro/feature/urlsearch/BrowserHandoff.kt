package com.techwadh.stockfinderpro.feature.urlsearch

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Official player remains in the user's browser; no injected scripts or session extraction. */
internal object BrowserHandoff {
    fun open(context:Context,raw:String):Boolean{
        val page=UrlVideoPolicy.url(raw.trim())?:return false
        return runCatching {
            val intent=Intent(Intent.ACTION_VIEW,Uri.parse(page.toString()))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            context.startActivity(Intent.createChooser(intent,"Open source page").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }
    fun receive(intent:Intent?):String?=runCatching {
        if(intent==null||intent.action!=Intent.ACTION_SEND||intent.type!="text/plain")null
        else SharedMediaLink.parse(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
    }.getOrNull()
}
