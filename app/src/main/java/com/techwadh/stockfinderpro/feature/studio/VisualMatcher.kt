package com.techwadh.stockfinderpro.feature.studio

import com.techwadh.stockfinderpro.core.search.Footage
import java.util.Locale

data class VisualIntent(val primary:String,val alternatives:List<String>,val concepts:List<Set<String>>)
data class MatchCandidate(val footage:Footage,val score:Int,val matched:Int,val total:Int,val requiredMissing:Int=0,val conflicting:Boolean=false,val tooShort:Boolean=false,val missingEvidence:List<String> = emptyList(),val matchedEvidence:List<String> = emptyList(),val contextEvidence:List<String> = emptyList()) {
    val eligible get()=matched>0 && requiredMissing==0 && !conflicting && !tooShort
    val strong get()=eligible && matched==total && score>=90
    val label get()=when { strong -> "Strong metadata match"; eligible -> "Partial metadata match"; tooShort -> "Source shorter than scene"; conflicting -> "Conflicting metadata"; requiredMissing>0 -> "Missing key scene evidence"; else -> "Unverified relevance" }
}

/** Deterministic local language rules. Scores are evidence from titles/tags, not visual AI. */
object VisualMatcher {
    private data class Rule(val aliases:List<String>,val term:String,val synonyms:Set<String>)
    private fun rule(term:String,aliases:String,synonyms:String=term)=Rule(aliases.split("|"),term,synonyms.split("|").toSet())
    private val rules=listOf(
        rule("sunrise","सूरज निकल|सूरज उग|सूर्योदय|sunrise|sun rises|sun rising|suraj nikal|suraj ug","sunrise|sun rising|sun rises|dawn"),
        rule("sunset","सूरज डूब|सूर्यास्त|sunset|sun setting|suraj dub|suraj doob","sunset|sun setting|dusk"),
        rule("mountain","पहाड़|पहाड़|पर्वत|pahad|pahaad|mountain|mountains|hill|hills","mountain|mountains|hill|hills|peak|peaks"),
        rule("ocean","समुद्र|सागर|samundar|samudar|ocean|sea","ocean|sea|coast|coastal"),
        rule("waves","लहर|lehar|lahar|waves|wave","waves|wave|surf"),
        rule("rocks","चट्टान|chattan|rocks|rock|cliff","rocks|rock|cliff|cliffs|rocky"),
        rule("crashing","टकरा|takra|crashing|crash","crashing|crash|breaking|splash|splashing"),
        rule("forest","जंगल|वन में|jangal|forest|woodland","forest|woodland|woods|jungle"),
        rule("birds","पक्षी|चिड़ि|चिड़ि|pakshi|birds|bird","birds|bird|avian"),
        rule("flying","उड़|उड़|ud rahe|flying|fly","flying|fly|flight"),
        rule("horses","घोड़|घोड़|ghoda|ghode|horse|horses","horse|horses|equine|pony|ponies|brumbies"),
        rule("running","दौड़|दौड़|daud|dod|running|run|gallop","running|run|gallop|galloping|trotting|racing"),
        rule("meadow","मैदान|घास|maidan|ghaas|meadow|grassland|pasture","meadow|grassland|pasture|field|grass"),
        rule("city","शहर|नगर|shehar|shahar|city|urban","city|urban|town"),
        rule("streets","सड़क|सड़क|sadak|road|street|streets","street|streets|road|roads|traffic"),
        rule("rain","बारिश|वर्षा|baarish|barish|rain|rainfall","rain|rainfall|raining|downpour"),
        rule("clouds","बादल|badal|cloud|clouds","cloud|clouds|cloudy|overcast"),
        rule("storm","तूफान|तूफ़ान|आंधी|aandhi|storm|thunderstorm","storm|thunderstorm|lightning"),
        rule("smoke","धुआ|धुँआ|धुंआ|dhuan|dhua|smoke","smoke|smoky|haze"),
        rule("fire","आग|अग्नि|aag|fire|wildfire","fire|wildfire|flames|burning"),
        rule("night","रात|raat|night","night|nighttime|dark"),
        rule("stars","तारे|तारों|taare|stars|starry","stars|starry|milky way|constellation|constellations"),
        rule("sky","आसमान|आकाश|aasman|sky","sky|skies"),
        rule("sun","सूरज|सूर्य|suraj|sun","sun|sunlight"),
        rule("river","नदी|nadi|river","river|stream"),
        rule("trees","पेड़|पेड़|ped|tree|trees","tree|trees|woodland"),
        rule("flowers","फूल|phool|flowers|flower","flower|flowers|blossom|bloom"),
        rule("village","गाँव|गांव|gaon|village","village|rural|countryside"),
        rule("temple","मंदिर|mandir|temple","temple|shrine"),
        rule("children","बच्च|bacche|child|children","child|children|kids"),
        rule("snow","बर्फ|barf|snow","snow|snowy|ice"),
        rule("train","रेलगाड़ी|रेलगाड़ी|ट्रेन|train","train|railway|railroad"),
        rule("crowd","भीड़|भीड़|bheed|crowd","crowd|people"),
        rule("market","बाज़ार|बाजार|bazaar|market","market|bazaar"),
        rule("traffic","यातायात|ट्रैफिक|traffic","traffic|vehicles|cars"),
        rule("robot","रोबोट|robot|robots","robot|robots|robotics"),
        rule("factory","कारखाना|फैक्ट्री|factory","factory|industry|manufacturing"),
        rule("computer","कंप्यूटर|कम्प्यूटर|computer","computer|technology"),
        rule("space","अंतरिक्ष|space|cosmos","space|cosmos|universe"),
        rule("earth","पृथ्वी|धरती|earth","earth|planet"),
        rule("waterfall","झरना|waterfall","waterfall|cascade"),
        rule("desert","रेगिस्तान|desert","desert|dunes"),
        rule("walking","चल रहे|चल रही|walking|walk","walking|walk|strolling"),
        rule("woman","महिला|औरत|लड़की|लड़की|mahila|aurat|ladki|woman|women|girl","woman|women|girl|girls|female"),
        rule("man","आदमी|पुरुष|aadmi|man|men","man|men|male"),
        rule("dog","कुत्त|kutta|dog|dogs","dog|dogs|puppy|puppies"),
        rule("cat","बिल्ली|billi|cat|cats","cat|cats|kitten|kittens"),
        rule("beach","समुद्र तट|samundar kinara|beach|beaches","beach|beaches|shore|seashore"),
        rule("cooking","खाना बना|khana bana|cooking|cook","cooking|cook|preparing food"),
        rule("swimming","तैर|tair|swimming|swim","swimming|swim"),
        rule("dancing","नाच|naach|dancing|dance","dancing|dance"),
        rule("working","काम कर|kaam kar|working|work","working|work"),
        rule("office","दफ्तर|ऑफिस|office","office|workplace"),
        rule("kitchen","रसोई|rasoi|kitchen","kitchen"),
        rule("hospital","अस्पताल|aspatal|hospital","hospital|clinic"),
        rule("doctor","डॉक्टर|doctor","doctor|physician"),
        rule("car","गाड़ी|गाड़ी|car|cars","car|cars|automobile"),
        rule("farming","खेती|किसान|farming|farmer","farming|farmer|agriculture"),
        rule("bridge","पुल|bridge","bridge"),
        rule("airplane","विमान|हवाई जहाज|airplane|plane","airplane|aircraft|plane"),
        rule("boat","नाव|जहाज|boat|ship","boat|ship|sailing"),
        rule("cycling","साइकिल चला|साइकिल चल|cycling|biking|bicycle","cycling|biking|cyclist|bicycle"),
        rule("reading","किताब पढ़|किताब पढ़|reading|read a book","reading|reading book|read"),
        rule("book","किताब|पुस्तक|book|books","book|books|novel"),
        rule("school","स्कूल|विद्यालय|school","school|classroom"),
        rule("lion","शेर|lion|lions","lion|lions"),
        rule("elephant","हाथी|elephant|elephants","elephant|elephants"),
        rule("coffee","कॉफी|काफी पी|coffee","coffee|espresso|cappuccino"),
        rule("typing","टाइप कर|typing|typing on","typing|keyboard typing"),
        rule("shopping","खरीदारी|shopping","shopping|buying"),
        rule("water","पानी|जल|water","water"),
        rule("destruction","तबाही|विनाश|destruction|destroyed","destruction|destroyed|damage"),
        rule("lightning","बिजली चमक|lightning","lightning|lightning strike")
    )
    private val words=Regex("[\\p{L}\\p{M}\\p{N}]+")
    private val stop=setOf("the","and","with","this","that","from","into","there","have","will","then","they","when","were","about","some","your","their","very","hai","hain","mein","me","aur","kya","liye","kar","raha","rahe","rahi","wala","ho","se","ki","ka","ke","in","on","over","of","a","an","is","are","was","to","at","for","behind","through","green","heavy")
    internal fun normalize(s:String)=words.findAll(s.lowercase(Locale.ROOT)).map{it.value}.joinToString(" ")
    internal fun contains(text:String,term:String):Boolean {
        val normalized=normalize(term)
        return if(normalized.any{it.code>127}) text.contains(normalized) else " $text ".contains(" $normalized ")
    }
    fun intent(text:String):VisualIntent {
        val clean=normalize(text)
        val found=rules.filter{r->r.aliases.any{contains(clean,it)}}.map{it.term}.toMutableSet()
        if("sunrise" in found || "sunset" in found)found.remove("sun")
        fun has(vararg terms:String)=terms.all{it in found}
        val (primary,alt)=when {
            has("mountain","sunrise")->"mountain sunrise" to "sunrise mountain landscape"
            has("mountain","sunset")->"mountain sunset" to "sunset mountain landscape"
            has("ocean","waves","rocks")->"waves crashing on rocks" to "ocean rocky coast surf"
            has("horses","running","meadow")->"horses running in meadow" to "horses galloping grassland"
            has("horses","running")->"horses running" to "horses galloping"
            has("forest","birds","flying")->"birds flying in forest" to "forest birds in flight"
            has("forest","fire")->"forest wildfire"+(if("smoke" in found)" smoke" else "") to "burning forest flames"
            has("rain","city","streets")->"heavy rain on city streets" to "urban street rainfall"
            has("rain","city")->"rain in city" to "urban rainfall"
            has("clouds","storm")->"storm clouds" to "dark thunderstorm sky"
            has("clouds")&&(clean.contains("काले")||contains(clean,"dark"))->"dark clouds" to "overcast sky"
            has("night","stars")->"starry night sky" to "stars night sky"
            has("ocean","waves")->"ocean waves" to "sea waves"
            has("children","school")->"children school" to "kids classroom"
            has("woman","reading","book")->"woman reading book" to "woman reading novel"
            has("man","cycling")->"man cycling" to "man riding bicycle"
            has("computer","typing")->"computer typing" to "keyboard typing"
            else -> {
                val terms=found.take(4).ifEmpty{words.findAll(clean).map{it.value}.filter{it.length>=3&&it !in stop}.distinct().take(5).toList()}
                val q=terms.joinToString(" ").take(100)
                q to ""
            }
        }
        val concepts=if(found.isEmpty()) primary.split(" ").filter{it.isNotBlank()&&it !in stop}.map{setOf(it)} else rules.filter{it.term in found}.take(5).map{it.synonyms}
        return VisualIntent(primary,listOf(primary,alt).filter{it.isNotBlank()}.distinct(),concepts)
    }
    fun queries(narration:String,edited:String):List<String> {
        val q=edited.trim().replace(Regex("\\s+")," ").take(100)
        if(q.isBlank())return emptyList()
        val derived=intent(narration)
        // Explicit user edits must not be silently replaced by narration.
        return if(q.equals(derived.primary,true)) derived.alternatives.take(2) else listOf(q)
    }
    internal fun conceptsFor(query:String):List<Set<String>> {
        val clean=normalize(query)
        val tokens=clean.split(" ").filter{it.isNotBlank()&&it !in stop}
        val groups=mutableListOf<Set<String>>()
        tokens.forEach{token->
            val r=rules.firstOrNull{token==it.term} ?: rules.firstOrNull{token in it.synonyms}
            val group=if(token=="dark" && contains(clean,"clouds")) setOf("dark","overcast","storm","stormy") else r?.synonyms ?: setOf(token)
            if(groups.none{it.intersect(group).isNotEmpty()})groups.add(group)
        }
        return groups.take(6)
    }
    fun rank(items:List<Footage>,query:String,seconds:Int):List<MatchCandidate> {
        val groups=conceptsFor(query)
        val cleanQuery=normalize(query)
        // Evidence gates: core nouns and actions cannot be replaced by scenery or quality.
        val coreTerms=setOf("sunrise","sunset","birds","horses","rain","fire","smoke","stars","waves","running","flying","crashing","walking","burning","robot","train","waterfall","airplane")
        val required=groups.filter{g->g.any{it in coreTerms}}
        val contextRequired=groups.filter{g->
            (g.contains("forest") && groups.any{it.contains("fire") || it.contains("birds")}) ||
            (g.contains("meadow") && groups.any{it.contains("running")}) ||
            (g.contains("rocks") && groups.any{it.contains("waves")})
        }
        // Every explicit meaningful query concept is evidence, not just the first noun.
        val gates=(required+contextRequired+groups).distinct()
        return items.map{f->
            val title=normalize(f.title.substringBeforeLast(".webm").substringBeforeLast(".ogv").substringBeforeLast(".mp4"))
            val matched=groups.count{g->g.any{contains(title,it)}}
            val coverage=if(groups.isEmpty())0 else matched*100/groups.size
            val exact=if(cleanQuery.isNotBlank()&&contains(title,cleanQuery))18 else 0
            val quality=when{f.shortEdge>=1080->6;f.shortEdge>=720->4;else->0}
            val duration=when{f.duration<=0->0;f.duration<seconds->-15;f.duration<=60->5;else->0}
            val editorial=if(listOf("trailer","interview","elevator","satellite","lecture","newsreel","documentary").any{contains(title,it)&&!contains(cleanQuery,it)})-28 else 0
            val actionGroups=groups.filter{g->g.any{it in setOf("running","flying","crashing","walking","burning")}}
            val actionMissing=actionGroups.count{g->g.none{contains(title,it)}}
            val conflict=if(actionMissing>0 && listOf("grazing","standing","eating","sleeping","stationary").any{contains(title,it)&&!contains(cleanQuery,it)})-22 else 0
            val missingGroups=gates.filter{g->g.none{contains(title,it)}}
            val missing=missingGroups.size
            val tooShort=f.duration>0&&f.duration<seconds
            val wrongContext=(groups.any{it.contains("birds")} && contains(title,"drone") && !contains(title,"bird") && !contains(title,"birds")) ||
                (groups.any{it.contains("forest")} && groups.any{it.contains("fire")} && listOf("fireplace","campfire","bonfire").any{contains(title,it) && !contains(cleanQuery,it)}) ||
                (actionMissing>0 && conflict<0)
            MatchCandidate(f,coverage+exact+quality+duration+editorial-actionMissing*18+conflict-missing*30,matched,groups.size,missing,wrongContext,tooShort,missingGroups.map{it.first()},groups.filter{g->g.any{contains(title,it)}}.map{it.first()})
        }.sortedWith(compareByDescending<MatchCandidate>{it.eligible}.thenByDescending{it.score}.thenBy{it.footage.key})
    }
}
