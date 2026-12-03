package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.*
import org.junit.Assert.*
import org.junit.Test

class SourceDirectoryTest{
    @Test fun uniqueEntriesAndKinds(){
        val all=SourceDirectory.entries
        assertEquals(13,all.size)
        assertEquals(all.size,all.map{it.id}.toSet().size)
        assertEquals(3,all.count{it.access==SourceAccess.CREATIVE})
        assertEquals(8,all.count{it.access==SourceAccess.DISCOVERY})
        assertEquals(1,all.count{it.access==SourceAccess.EXTERNAL})
        assertEquals(1,all.count{it.access==SourceAccess.APPROVAL_REQUIRED})
        MediaKind.entries.forEach{kind->
            assertEquals(all.filter{kind in it.kinds},SourceDirectory.entriesFor(kind))
        }
        assertEquals(all,SourceDirectory.entriesFor(null))
    }
    @Test fun approvalIsNotActivation(){
        assertFalse(CoverrApproval.apiEnabled())
        assertFalse(SourceDirectory.activeApi("COVERR"))
        assertFalse(SourceDirectory.activeApi("CITIZEN_DJ"))
        assertFalse(SourceDirectory.activeApi("unknown"))
        assertTrue(SourceDirectory.activeApi("EUROPEANA"))
        assertTrue(SourceDirectory.activeApi("WIKIMEDIA"))
        assertTrue(CoverrApproval.officialLink(CoverrApproval.LICENSE))
        assertTrue(CoverrApproval.officialLink(CoverrApproval.CONTACT))
        assertFalse(CoverrApproval.officialLink("https://coverr.co.evil.test/license"))
        assertFalse(CoverrApproval.officialLink(CoverrApproval.LICENSE+"?redirect=evil"))
        val assessment=LicensePolicy.assess("COVERR",RightsEvidence("CC0 1.0","https://creativecommons.org/publicdomain/zero/1.0/","Artist","https://coverr.co/","credit",""))
        assertEquals(RightsClass.PROVIDER_TERMS,assessment.rights)
        assertEquals(EditEligibility.REVIEW,assessment.eligibility)
    }
}
