package com.techwadh.stockfinderpro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoundationPlanTest {
    @Test fun allFiveDestinationsAreUnique() {
        assertEquals(5, FoundationPlan.destinations.size)
        assertEquals(5, FoundationPlan.destinations.toSet().size)
    }
    @Test fun destinationLabelsAreNonBlank() {
        assertTrue(FoundationPlan.destinations.all { it.isNotBlank() })
    }
}
