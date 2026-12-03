package com.techwadh.stockfinderpro.core.assets

/** Product capabilities, not assertions of source-wide copyright clearance or provider approval. */
internal enum class SourceAccess(val label:String){
    CREATIVE("Existing video workflow"), DISCOVERY("API discovery · review only"),
    EXTERNAL("Official collection links"), APPROVAL_REQUIRED("Approval required · inactive")
}
internal enum class SourceRoute { VIDEO, SCIENCE, ARCHIVE, IMAGES, AUDIO, HERITAGE, COVERR }
internal data class SourceEntry(val id:String,val name:String,val kinds:Set<MediaKind>,val access:SourceAccess,
    val route:SourceRoute,val needsKey:Boolean=false)
internal object SourceDirectory{
    val entries=listOf(
        SourceEntry("WIKIMEDIA","Wikimedia Commons",setOf(MediaKind.VIDEO),SourceAccess.CREATIVE,SourceRoute.VIDEO),
        SourceEntry("PIXABAY","Pixabay",setOf(MediaKind.VIDEO),SourceAccess.CREATIVE,SourceRoute.VIDEO,true),
        SourceEntry("PEXELS","Pexels",setOf(MediaKind.VIDEO),SourceAccess.CREATIVE,SourceRoute.VIDEO,true),
        SourceEntry("NASA","NASA Library",setOf(MediaKind.VIDEO),SourceAccess.DISCOVERY,SourceRoute.SCIENCE),
        SourceEntry("NASA_SVS","NASA SVS",setOf(MediaKind.VIDEO),SourceAccess.DISCOVERY,SourceRoute.SCIENCE),
        SourceEntry("INTERNET_ARCHIVE","Internet Archive",setOf(MediaKind.VIDEO),SourceAccess.DISCOVERY,SourceRoute.ARCHIVE),
        SourceEntry("PRELINGER","Prelinger (Archive collection)",setOf(MediaKind.VIDEO),SourceAccess.DISCOVERY,SourceRoute.ARCHIVE),
        SourceEntry("OPENVERSE","Openverse images",setOf(MediaKind.IMAGE),SourceAccess.DISCOVERY,SourceRoute.IMAGES),
        SourceEntry("OPENVERSE_AUDIO","Openverse audio",setOf(MediaKind.AUDIO),SourceAccess.DISCOVERY,SourceRoute.AUDIO),
        SourceEntry("CITIZEN_DJ","Citizen DJ",setOf(MediaKind.AUDIO),SourceAccess.EXTERNAL,SourceRoute.AUDIO),
        SourceEntry("LOC","Library of Congress",MediaKind.entries.toSet(),SourceAccess.DISCOVERY,SourceRoute.HERITAGE),
        SourceEntry("EUROPEANA","Europeana",MediaKind.entries.toSet(),SourceAccess.DISCOVERY,SourceRoute.HERITAGE,true),
        SourceEntry("COVERR","Coverr",setOf(MediaKind.VIDEO,MediaKind.AUDIO),SourceAccess.APPROVAL_REQUIRED,SourceRoute.COVERR,true)
    )
    fun entriesFor(kind:MediaKind?)=entries.filter{kind==null||kind in it.kinds}
    fun activeApi(id:String)=entries.any{it.id==id&&it.access in setOf(SourceAccess.CREATIVE,SourceAccess.DISCOVERY)}
}
/** Deliberately no user-settable approval, credential input, API adapter or executable request. */
internal object CoverrApproval{
    const val LICENSE="https://coverr.co/license"
    const val DEVELOPERS="https://coverr.co/developers/"
    const val CONTACT="https://coverr.co/contact-us/"
    const val REVIEW_DATE="2026-12-03"
    const val DEMO_REQUESTS_PER_HOUR=50
    const val PRODUCTION_REQUESTS_PER_HOUR=2000
    val requirements=listOf(
        "Written confirmation that the stock-finder and editor use case is permitted.",
        "Approved API application and tier; validate the current terms before activation.",
        "Creator and Coverr attribution on Demo results, linked to official profiles and source.",
        "Download/selection event reporting, with no tracking on previews.",
        "No raw redistribution, bulk harvesting, AI training or premium watermark removal.",
        "Separate AI-generated, sponsored and premium content handling; validate media hosts and rights."
    )
    fun officialLink(url:String)=url in setOf(LICENSE,DEVELOPERS,CONTACT)
    fun apiEnabled()=false
}
