package com.techwadh.stockfinderpro.core.assets

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

enum class RightsClass(val label:String){
    CC0("CC0"), CC_BY("CC BY"), CC_BY_SA("CC BY-SA"),
    NON_COMMERCIAL("Non-commercial"), NO_DERIVATIVES("No derivatives"),
    PUBLIC_DOMAIN_CLAIM("Public-domain claim"), PROVIDER_TERMS("Provider terms"),
    UNKNOWN("Unverified rights")
}
enum class EditEligibility(val label:String){
    CANDIDATE("Open-rights candidate"), REVIEW("Review required"), BLOCKED("Not eligible for commercial edits")
}
data class LicenseAssessment(val rights:RightsClass,val eligibility:EditEligibility,val explanation:String,
    val attributionRequired:Boolean=false,val shareAlike:Boolean=false)

/** Conservative metadata policy, not a legal opinion or proof that uploader owns copyright. */
object LicensePolicy {
    private val ccTypes=setOf("by","by-sa","by-nc","by-nd","by-nc-sa","by-nc-nd")
    private val versions=setOf("1.0","2.0","2.5","3.0","4.0")
    private fun canonical(raw:String?):Pair<String,String>?{
        val u=raw?.toHttpUrlOrNull()?:return null
        if(!u.isHttps||u.host!="creativecommons.org"||u.port!=443||u.username.isNotEmpty()||u.password.isNotEmpty()||
            u.query!=null||u.fragment!=null)return null
        val p=u.encodedPath.trim('/').split('/')
        if(p.size!=3)return null
        if(p[0]=="publicdomain"&&p[1] in setOf("zero","mark")&&p[2]=="1.0")return p[1] to p[2]
        if(p[0]=="licenses"&&p[1] in ccTypes&&p[2] in versions)return p[1] to p[2]
        return null
    }
    private fun label(raw:String):String=raw.trim().uppercase(Locale.ROOT).replace(Regex("\\s+")," ")
    private fun labelCode(raw:String):Pair<String,String?>?{
        val v=label(raw)
        if(v=="CC0"||v=="CC0 1.0"||v=="CC0 1.0 UNIVERSAL")return "zero" to if(v=="CC0")null else "1.0"
        if(v in setOf("PUBLIC DOMAIN","PUBLIC DOMAIN MARK","PUBLIC DOMAIN MARK 1.0","PDM","PDM 1.0"))return "mark" to null
        val m=Regex("^CC (BY(?:-NC-SA|-NC-ND|-SA|-NC|-ND)?)(?: ([0-9]+\\.[0-9]+))?$").matchEntire(v)?:return null
        return m.groupValues[1].lowercase(Locale.ROOT) to m.groupValues[2].ifBlank{null}
    }
    fun assess(providerId:String,e:RightsEvidence):LicenseAssessment{
        val claim=labelCode(e.licenseLabel)
        val uri=canonical(e.licenseUrl)
        val codes=listOfNotNull(claim?.first,uri?.first)
        if(codes.any{"-nc" in it})return LicenseAssessment(RightsClass.NON_COMMERCIAL,EditEligibility.BLOCKED,"Non-commercial condition conflicts with the commercial workflow.",true)
        if(codes.any{"-nd" in it})return LicenseAssessment(RightsClass.NO_DERIVATIVES,EditEligibility.BLOCKED,"Do not distribute adaptations in the edited-video workflow.",true)
        if(providerId in setOf("PIXABAY","PEXELS","COVERR"))return LicenseAssessment(RightsClass.PROVIDER_TERMS,EditEligibility.REVIEW,"Separate provider API, attribution and standalone-distribution conditions apply.")
        if(codes.any{it=="mark"})return LicenseAssessment(RightsClass.PUBLIC_DOMAIN_CLAIM,EditEligibility.REVIEW,"Verify item-level public-domain status, jurisdiction and third-party rights.")
        if(codes.any{it=="by-sa"})return LicenseAssessment(RightsClass.CC_BY_SA,EditEligibility.REVIEW,"Attribution and share-alike obligations require review for adaptations.",true,true)
        if(claim==null||uri==null||claim.first!=uri.first||(claim.second!=null&&claim.second!=uri.second))
            return LicenseAssessment(RightsClass.UNKNOWN,EditEligibility.REVIEW,"Missing, unsupported or inconsistent license evidence.")
        val source=e.sourceUrl.toHttpUrlOrNull()
        val sourceValid=source!=null&&source.isHttps&&source.port==443&&source.username.isEmpty()&&source.password.isEmpty()
        // Only existing Wikimedia parser provenance is recognized in this build.
        val trusted=providerId=="WIKIMEDIA"&&sourceValid&&source?.host=="commons.wikimedia.org"
        val creatorKnown=e.creator.isNotBlank()&&!e.creator.trim().equals("Unknown creator",true)
        if(!trusted||e.restrictions.isNotBlank()||(uri.first=="by"&&!creatorKnown))
            return LicenseAssessment(if(uri.first=="zero")RightsClass.CC0 else RightsClass.CC_BY,EditEligibility.REVIEW,
                "Source, creator or additional restrictions need review.",uri.first=="by")
        return when(uri.first){
            "zero"->LicenseAssessment(RightsClass.CC0,EditEligibility.CANDIDATE,"Matching CC0 label and official URL; review third-party rights.")
            "by"->LicenseAssessment(RightsClass.CC_BY,EditEligibility.CANDIDATE,"Matching CC BY label and official URL; preserve creator attribution, license and changes.",true)
            else->LicenseAssessment(RightsClass.UNKNOWN,EditEligibility.REVIEW,"Unsupported license evidence.")
        }
    }
    fun strictCommercialCandidate(providerId:String,e:RightsEvidence)=assess(providerId,e).eligibility==EditEligibility.CANDIDATE
}
