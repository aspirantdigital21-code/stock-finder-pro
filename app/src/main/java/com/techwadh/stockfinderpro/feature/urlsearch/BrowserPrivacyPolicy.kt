package com.techwadh.stockfinderpro.feature.urlsearch

import java.util.Locale

/** Small opt-in analytics-only blocklist, not a media/ad playback filter. */
internal object BrowserPrivacyPolicy{
    private val analytics=setOf("google-analytics.com","analytics.google.com","clarity.ms","hotjar.com","hotjar.io")
    private fun matches(host:String,domain:String)=host==domain||host.endsWith("."+domain)
    fun block(sourceHost:String,requestHost:String?,mainFrame:Boolean):Boolean{
        if(mainFrame||requestHost.isNullOrBlank())return false
        val source=sourceHost.lowercase(Locale.ROOT);val host=requestHost.lowercase(Locale.ROOT)
        return analytics.any{matches(host,it)&&!matches(source,it)}
    }
}
