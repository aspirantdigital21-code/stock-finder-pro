package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.network.NetworkPolicy
import com.techwadh.stockfinderpro.providers.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class ProviderPolicyTest {
    @Test fun pexelsUsesHeaderAndVideoEndpoint() {
        val r = ProviderRequests.build(Provider.PEXELS, "test-key")
        assertEquals("test-key", r.header("Authorization"))
        assertEquals("/v1/videos/search", r.url.encodedPath)
        assertNull(r.url.queryParameter("key"))
        assertNull(r.url.queryParameter("min_duration"))
    }
    @Test fun pixabayUsesQueryOnly() {
        val r = ProviderRequests.build(Provider.PIXABAY, "test-key")
        assertEquals("test-key", r.url.queryParameter("key"))
        assertNull(r.header("Authorization"))
    }
    @Test fun wikimediaHasNoCredentials() {
        val r = ProviderRequests.build(Provider.WIKIMEDIA, null)
        assertNull(r.header("Authorization"))
        assertNull(r.url.queryParameter("key"))
    }
    @Test fun onlyExactHttpsOriginAllowed() {
        val h = "api.pexels.com"
        assertTrue(NetworkPolicy.allowed("https://api.pexels.com/a".toHttpUrl(), h))
        assertFalse(NetworkPolicy.allowed("https://api.pexels.com.evil.example/a".toHttpUrl(), h))
        assertFalse(NetworkPolicy.allowed("http://api.pexels.com/a".toHttpUrl(), h))
        assertFalse(NetworkPolicy.allowed("https://api.pexels.com:8443/a".toHttpUrl(), h))
        assertFalse(NetworkPolicy.allowed("https://u@api.pexels.com/a".toHttpUrl(), h))
    }
    @Test fun retryIsBoundedAndRespectsServerDelay() {
        assertEquals(3000L, NetworkPolicy.retryDelay("3", 0))
        assertNull(NetworkPolicy.retryDelay("60", 0))
        assertNull(NetworkPolicy.retryDelay(null, 2))
        assertEquals(2000L, NetworkPolicy.retryDelay(null, 1))
    }
}
