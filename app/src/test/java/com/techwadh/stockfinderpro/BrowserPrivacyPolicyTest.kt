package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.BrowserPrivacyPolicy
import org.junit.Assert.*
import org.junit.Test

class BrowserPrivacyPolicyTest{
    @Test fun thirdPartyAnalyticsOnly(){
        val p=BrowserPrivacyPolicy
        assertTrue(p.block("media.example.org","www.google-analytics.com",false))
        assertTrue(p.block("media.example.org","CLARITY.MS",false))
        assertFalse(p.block("media.example.org","www.google-analytics.com",true))
        assertFalse(p.block("analytics.google.com","analytics.google.com",false))
        assertFalse(p.block("media.example.org","google-analytics.com.example.org",false))
        assertFalse(p.block("media.example.org","video.example.org",false))
        assertFalse(p.block("media.example.org","doubleclick.net",false))
        assertFalse(p.block("media.example.org",null,false))
    }
}
