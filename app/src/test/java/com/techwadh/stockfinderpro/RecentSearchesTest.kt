package com.techwadh.stockfinderpro
import com.techwadh.stockfinderpro.feature.explore.RecentSearches
import org.junit.Assert.assertEquals
import org.junit.Test
class RecentSearchesTest {
    @Test fun newestFirstAndCaseInsensitive() {
        assertEquals(listOf("Horse","sea"),RecentSearches.add(listOf("horse","sea")," Horse "))
    }
    @Test fun limitedToFive() {
        assertEquals(listOf("f","a","b","c","d"),RecentSearches.add(listOf("a","b","c","d","e"),"f"))
    }
}
