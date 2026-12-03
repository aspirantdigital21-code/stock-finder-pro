package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.providers.*
import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CatalogDiagnosticsTest{
    @Test fun fixedSafeFailureCategories(){
        val cases=mapOf("HTTP 429" to CatalogCheckStatus.RATE_LIMIT,"HTTP 403" to CatalogCheckStatus.AUTH,
            "HTTP 302" to CatalogCheckStatus.REDIRECT,"HTTP 503" to CatalogCheckStatus.HTTP_ERROR,
            "Openverse rate limit reached. Retry later." to CatalogCheckStatus.RATE_LIMIT,
            "Check your Europeana key and access" to CatalogCheckStatus.AUTH,
            "Unexpected schema secret-token" to CatalogCheckStatus.RESPONSE)
        for((message,status) in cases){
            val result=CatalogCheckPolicy.failure(ProviderFailure(message))
            assertEquals(status,result.status)
            assertFalse(result.summary().contains("secret-token"))
        }
        assertEquals(CatalogCheckStatus.NETWORK,CatalogCheckPolicy.failure(IOException("private url")).status)
        assertEquals(CatalogCheckStatus.RESPONSE,CatalogCheckPolicy.failure(IOException("Invalid or unreadable API response")).status)
        assertFalse(CatalogCheckPolicy.failure(IllegalStateException("secret-token")).summary().contains("secret-token"))
    }
    @Test fun countsAndTimeout()=runBlocking{
        assertEquals(CatalogCheckStatus.EMPTY,CatalogCheckPolicy.run{0}.status)
        val good=CatalogCheckPolicy.run{3}
        assertEquals(CatalogCheckStatus.READY,good.status)
        assertEquals(3,good.count)
        assertTrue(good.elapsedMs>=0)
        assertEquals(CatalogCheckStatus.RESPONSE,CatalogCheckPolicy.run{-1}.status)
        assertEquals(CatalogCheckStatus.TIMEOUT,CatalogCheckPolicy.run(20){delay(500);1}.status)
    }
    @Test fun cancellationIsNotReportedAsProviderFailure()=runBlocking{
        try{
            withTimeout(20){CatalogCheckPolicy.run(500){delay(1000);1}}
            fail("Parent timeout swallowed")
        }catch(_:TimeoutCancellationException){}
        try{
            CatalogCheckPolicy.run{throw CancellationException("cancel")}
            fail("Cancellation swallowed")
        }catch(_:CancellationException){}
    }
    @Test fun europeanaMissingOrUnreadableKeyDoesNotFetch()=runBlocking{
        val diagnostics=CatalogDiagnostics()
        assertEquals(CatalogCheckStatus.KEY_REQUIRED,diagnostics.test(CatalogProbe.EUROPEANA){null}.status)
        assertEquals(CatalogCheckStatus.KEY_UNREADABLE,diagnostics.test(CatalogProbe.EUROPEANA){error("secret")}.status)
        assertEquals(8,CatalogProbe.entries.size)
        assertEquals(listOf(CatalogProbe.EUROPEANA),CatalogProbe.entries.filter{it.needsKey})
    }
}
