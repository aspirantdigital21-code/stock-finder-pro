package com.techwadh.stockfinderpro.feature.urlsearch

/** Only one explicit public URL; never parse arbitrary shared text, headers or tokens. */
internal object SharedMediaLink {
    fun parse(text:CharSequence?):String?{
        if(text==null||text.length !in 1..2048)return null
        return UrlVideoPolicy.url(text.toString().trim())?.toString()
    }
}
