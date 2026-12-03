package com.techwadh.stockfinderpro.providers

/** Curated official collection links, not an undocumented API or scraped sample index. */
internal enum class CitizenDjCollection(val title:String,val description:String,val slug:String){
    FREE_MUSIC("Free Music Archive","Music recordings selected for Citizen DJ","loc-fma"),
    JAZZ("National Jukebox: Jazz","Historical jazz and ragtime recordings","loc-jukebox-jazz"),
    BLUES("National Jukebox: Blues","Historical blues recordings","loc-jukebox-blues"),
    EDISON("Inventing Entertainment","Early music and spoken word","loc-edison"),
    SCREENING("National Screening Room","Sounds from selected historical films","loc-national-screening-room");
    val url get()="https://citizen-dj.labs.loc.gov/"+slug+"/use/"
}
internal object CitizenDjCollections{
    const val HOME="https://citizen-dj.labs.loc.gov/"
    const val GUIDE="https://citizen-dj.labs.loc.gov/guide/"
    fun allowed(url:String)=url==HOME||url==GUIDE||CitizenDjCollection.entries.any{it.url==url}
}
