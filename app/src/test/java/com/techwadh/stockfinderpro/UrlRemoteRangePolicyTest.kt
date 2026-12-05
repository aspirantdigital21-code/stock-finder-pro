package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.feature.urlsearch.UrlRemoteRangePolicy
import org.junit.Assert.*
import org.junit.Test

class UrlRemoteRangePolicyTest {
    @Test fun boundedSelectionAndBudget(){
        assertTrue(UrlRemoteRangePolicy.valid(1000,5000,10000))
        assertFalse(UrlRemoteRangePolicy.valid(null,5000,10000))
        assertFalse(UrlRemoteRangePolicy.valid(5000,1000,10000))
        assertFalse(UrlRemoteRangePolicy.valid(0,1001,1000))
        assertFalse(UrlRemoteRangePolicy.valid(0,300001,400000))
        assertFalse(UrlRemoteRangePolicy.valid(0,999,1000))
        assertEquals(99L,UrlRemoteRangePolicy.budget(100))
        assertEquals(0L,UrlRemoteRangePolicy.budget(1))
        assertEquals(128L*1024*1024,UrlRemoteRangePolicy.budget(256L*1024*1024))
    }
    @Test fun exactRangeValidation(){
        val p=UrlRemoteRangePolicy
        assertTrue(p.responseValid("bytes=0-",200,100,null,100))
        assertTrue(p.responseValid(null,200,100,null,100))
        assertFalse(p.responseValid("bytes=5-",200,100,null,100))
        assertTrue(p.responseValid("bytes=5-",206,95,"bytes 5-99/100",100))
        assertTrue(p.responseValid("bytes=5-9",206,5,"bytes 5-9/100",100))
        assertFalse(p.responseValid("bytes=5-9",206,6,"bytes 5-10/100",100))
        assertFalse(p.responseValid("bytes=5-",206,95,"bytes 5-99/101",100))
        assertFalse(p.responseValid("bytes=5-",206,90,"bytes 5-99/100",100))
        assertFalse(p.responseValid("bytes=5-",206,95,"bytes 4-98/100",100))
        assertFalse(p.responseValid("bytes=5-,10-",206,95,"bytes 5-99/100",100))
    }
}
