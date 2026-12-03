package com.techwadh.stockfinderpro

import com.techwadh.stockfinderpro.core.assets.*
import com.techwadh.stockfinderpro.core.search.*
import com.techwadh.stockfinderpro.providers.Provider
import com.techwadh.stockfinderpro.providers.toMediaAsset
import org.junit.Assert.*
import org.junit.Test

class UniversalAssetsTest{
    private val good=RightsEvidence("CC BY 4.0","https://creativecommons.org/licenses/by/4.0/","Artist",
        "https://commons.wikimedia.org/wiki/File:A.webm","Artist credit","")
    private fun strict(e:RightsEvidence=good,provider:String="WIKIMEDIA")=LicensePolicy.strictCommercialCandidate(provider,e)
    @Test fun strictMatchesLabelAndCanonicalUrl(){
        assertTrue(strict())
        assertTrue(strict(good.copy(licenseLabel="CC0 1.0",licenseUrl="https://creativecommons.org/publicdomain/zero/1.0/")))
        assertFalse(strict(good.copy(licenseUrl=null)))
        assertFalse(strict(good.copy(licenseUrl="https://creativecommons.org.evil.test/licenses/by/4.0/")))
        assertFalse(strict(good.copy(licenseUrl="https://creativecommons.org/licenses/by/3.0/")))
        assertFalse(strict(good.copy(licenseUrl="https://creativecommons.org/licenses/by/4.0/?x=1")))
        assertFalse(strict(good.copy(licenseLabel="not CC BY 4.0")))
        assertFalse(strict(good.copy(creator="Unknown creator")))
        assertFalse(strict(good.copy(restrictions="Editorial only")))
        assertFalse(strict(good.copy(sourceUrl="https://commons.wikimedia.org.evil.test/a")))
    }
    @Test fun conditionsAndProviderRestrictions(){
        assertEquals(EditEligibility.BLOCKED,LicensePolicy.assess("WIKIMEDIA",good.copy(licenseLabel="CC BY-NC 4.0")).eligibility)
        assertEquals(EditEligibility.BLOCKED,LicensePolicy.assess("WIKIMEDIA",good.copy(licenseUrl="https://creativecommons.org/licenses/by-nd/4.0/")).eligibility)
        val sa=LicensePolicy.assess("WIKIMEDIA",good.copy(licenseLabel="CC BY-SA 4.0",licenseUrl="https://creativecommons.org/licenses/by-sa/4.0/"))
        assertTrue(sa.shareAlike);assertEquals(EditEligibility.REVIEW,sa.eligibility)
        assertFalse(strict(good.copy(licenseLabel="Public domain",licenseUrl="https://creativecommons.org/publicdomain/mark/1.0/")))
        assertFalse(strict(good,"PEXELS"));assertFalse(strict(good,"PIXABAY"));assertFalse(strict(good,"NASA"))
    }
    @Test fun legacyFilterAndTypedMapping(){
        val clip=Footage(Provider.WIKIMEDIA,"42","Title",good.creator,good.sourceUrl,null,12.0,good.licenseLabel,
            good.licenseUrl,good.credit,good.restrictions,listOf(Rendition("https://upload.wikimedia.org/a.webm",1920,1080,100,"video/webm")))
        assertTrue(Filters(license=LicenseFilter.STRICT_OPEN).accepts(clip))
        assertFalse(Filters(license=LicenseFilter.STRICT_OPEN).accepts(clip.copy(licenseUrl=null)))
        assertTrue(Filters().accepts(clip.copy(licenseUrl=null)))
        val asset=clip.toMediaAsset()
        assertEquals(clip.key,asset.identity.key);assertEquals(MediaKind.VIDEO,asset.kind)
        assertEquals(12000L,asset.durationMs);assertEquals(good,asset.rights)
        val picture=MediaAsset(AssetIdentity("FUTURE_IMAGES","opaque-1"),MediaKind.IMAGE,"Image",good,listOf(AssetVariant("https://example.org/a.jpg","image/jpeg")))
        assertEquals(MediaKind.IMAGE,picture.kind)
        assertThrows(IllegalArgumentException::class.java){picture.copy(kind=MediaKind.AUDIO)}
    }
}
