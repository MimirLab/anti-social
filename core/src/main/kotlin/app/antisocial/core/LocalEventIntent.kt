/* anti social, GPL-3.0-or-later. Reader-language event queries; no model required. */
package app.antisocial.core

data class LocalEventMatch(val matches:Boolean,val unknowns:List<String> = emptyList(),val reasons:List<String> = emptyList())

private fun LocalEvent.searchText()=listOf(title,description,venue,organizer,age,price).joinToString(" ")

/** Facets guide discovery, not claims about a venue's unpublished suitability. */
data class LocalEventIntent(val topics:List<String>,val audience:String?=null,val outdoors:Boolean=false,
    val free:Boolean=false,val exclusions:List<String> = emptyList(),val window:LocalEventWindow?=null,val phrases:List<SearchClause> = emptyList()) {
    val family:Boolean get()=audience in setOf("baby","toddler","preschool","children","teen")
    private val wantedAge get()=when(audience){"baby"->0..1;"toddler"->1..3;"preschool"->3..5;"children"->0..12;"teen"->13..17;else->18..120}
    private val unrestricted get()=topics.isEmpty()&&audience==null&&!outdoors&&!free&&exclusions.isEmpty()&&phrases.isEmpty()
    private val subjectPlans by lazy {SearchMeaning.variants(SearchIntent.parse(topics.joinToString(" "),conversational=false))}
    private val phrasePlans by lazy {phrases.map {SearchIntent("",listOf(it))}}
    private val subjectPhrases by lazy {subjectPlans.flatMap {it.clauses}.filter {it.quoted||it.protected||it.words.size>1}.distinct().associateWith {SearchIntent("",listOf(it))}}
    private data class TopicRule(val words:Set<String>,val fallback:LocalDiscoveryFilter.PreparedQuery)
    private val topicRules by lazy {subjectPlans.flatMap {it.clauses}.filter {!it.quoted&&!it.protected&&it.words.size==1}.map {it.words.single()}.distinct()
        .associateWith {TopicRule(groups.firstOrNull {group->it in group} ?: setOf(it,it+"s"),LocalDiscoveryFilter.prepare(it))}}
    private val routingConstraints get()=phrases.map {(if(it.excluded)"-"else "")+"\""+it.words.joinToString(" ")+"\""}+listOfNotNull(if(family)"children"else audience,if(outdoors)"outdoors"else null,if(free)"free"else null)+exclusions.map {"-$it"}
    val discoveryText:String get()=(topics+routingConstraints).joinToString(" ")
    /** One complete alternate path; operators and quoted phrases stay intact. */
    val discoveryAlternative:String? get() {
        if(topics.isEmpty())return null
        val negatives=SearchIntent("",phrases.filter {it.excluded}+exclusions.map {SearchClause(listOf(it),excluded=true)})
        val alternative=subjectPlans.drop(1).map {path->path.clauses.joinToString(" "){c->if(c.quoted||c.words.size>1)"\""+c.words.joinToString(" ")+"\""else c.words.joinToString(" ")}}
            .firstOrNull {negatives.matches(it)} ?: return null
        return (listOf(alternative)+routingConstraints).joinToString(" ")
    }
    fun publisherAffinity(business:LocalBusiness):Int {
        val category=LocalDiscoveryIdentity.name(business.category)
        return when {
            family&&familyPublisher.containsMatchIn(category)->-4
            outdoors&&outdoorPublisher.containsMatchIn(category)->-3
            topics.any {it in setOf("music","concert","trivia")}&&musicPublisher.containsMatchIn(category)->-3
            topics.any {it in setOf("workshop","class","repair","craft")}&&workshopPublisher.containsMatchIn(category)->-3
            else->0
        }
    }
    fun match(event:LocalEvent)=if(unrestricted)LocalEventMatch(true)else matchText(event.searchText(),event.age,event.price)
    fun matchText(content:String,age:String="",price:String="",linkOnly:Boolean=false):LocalEventMatch {
        if(unrestricted)return LocalEventMatch(true)
        // A conflicting explicit age field can reject the record before any
        // long caption is processed. An unknown field stays unknown, as before.
        val publishedAge=if(audience!=null&&age.isNotBlank())ageRange(age,true)else null
        if(publishedAge!=null&&publishedAge.intersect(wantedAge).isEmpty())return LocalEventMatch(false)
        val literal by lazy(LazyThreadSafetyMode.NONE){SearchDocument(content)}
        if(phrasePlans.any {!it.matches(literal)})return LocalEventMatch(false)
        val text=LocalDiscoveryIdentity.name(content);val words=LocalDiscoveryIdentity.words(text).toSet()
        val fallback by lazy(LazyThreadSafetyMode.NONE){LocalDiscoveryFilter.Document(words.joinToString(" "))}
        if(exclusions.any {it in words||it.removeSuffix("s") in words||(it+"s") in words})return LocalEventMatch(false)
        if(topics.isNotEmpty()&&!subjectPlans.any {path->path.clauses.all {clause->
            if(clause.quoted||clause.protected||clause.words.size>1)subjectPhrases.getValue(clause).matches(literal)
            else topicRules.getValue(clause.words.single()).let {rule->rule.words.any {it in words}||rule.fallback.matches(fallback)}
        }})return LocalEventMatch(false)
        val unknown=mutableListOf<String>();val reasons=mutableListOf<String>()
        if(audience!=null) {
            val range=if(age.isNotBlank())publishedAge else ageRange(content)
            if(publishedAge==null&&range!=null&&range.intersect(wantedAge).isEmpty())return LocalEventMatch(false)
            val familyWords=words.any {it in setOf("child","children","childrens","kids","kid","family","families","toddler","toddlers","baby","babies","preschool","storytime","puppet","allages")}
            if(range==null&&!linkOnly&&family&&!familyWords)return LocalEventMatch(false)
            if(range==null)unknown+="Age range not stated" else reasons+="Published age range overlaps your search"
        }
        if(outdoors) {
            val outside=words.any {it in setOf("outdoor","outdoors","outside","hike","hiking","trail","walk","walking","stargazing","birdwatching","beach","garden","gardening")}
            if(!outside&&indoorOnly.containsMatchIn(text))return LocalEventMatch(false)
            if(!outside)unknown+="Outdoor setting not confirmed" else reasons+="Outdoor activity"
        }
        if(free&&!linkOnly&&!freeAdmission(price,text))return LocalEventMatch(false)
        if(topics.isNotEmpty())reasons+="Matches ${topics.joinToString(", ")}"
        return LocalEventMatch(true,unknown,reasons)
    }
    companion object {
        private val familyPublisher=Regex("library|museum|park|community|school")
        private val outdoorPublisher=Regex("park|garden|nature")
        private val musicPublisher=Regex("theatre|bar|brew|pub|arts")
        private val workshopPublisher=Regex("library|maker|community|museum|arts")
        private val indoorOnly=Regex("\\b(?:indoors?|inside only)\\b")
        // Typed "free" and the chip use the same positive evidence. Free
        // refreshments, parking or a children's rate do not price the event.
        private val freePrice=Regex("(?:free(?: (?:entry|admission|event|of charge|for (?:all|everyone)))?|(?:entry|admission) (?:is )?free|no (?:admission )?(?:charge|cost)|complimentary admission)")
        private val zeroPrice=Regex("""(?i)(?:(?:USD|EUR|GBP|CAD|AUD|[$€£])\s*)?0+(?:[.,]0{1,2})?(?:\s*(?:USD|EUR|GBP|CAD|AUD))?""")
        private val freeDescription=Regex("""\b(?:free (?:admission|entry|event|class|workshop|concert|activity)|(?:admission|entry) (?:is )?free|no admission charge|no cost)\b""")
        private val restriction=Regex(""" (?:for (?!all\b|everyone\b)|to (?!all\b|everyone\b)|(?:with|until|before|after|only|if|when)\b)""")
        private fun freeAdmission(price:String,text:String):Boolean {
            if(notFree.containsMatchIn(text))return false
            if(price.isNotBlank())return zeroPrice.matches(price.trim())||freePrice.matches(LocalDiscoveryIdentity.name(price))
            return freeDescription.findAll(text).any {!restriction.matchesAt(text,it.range.last+1)}
        }
        fun freeAdmission(event:LocalEvent)=freeAdmission(event.price,LocalDiscoveryIdentity.name(event.searchText()))
        private val notFree=Regex("\\bnot free\\b")
        private val adultOnly=Regex("\\badults?[\\s-]+only\\b|\\b(?:18|21)\\s*\\+\\s*(?:only|event|admission)\\b")
        private val knownMinimumAge=Regex("^(\\d{1,2})\\s*\\+$")
        private val ageInterval=Regex("(?:ages?\\s*:?\\s*)?(\\d{1,2})\\s*(?:-|–|to)\\s*(\\d{1,2})(?:\\s*(?:years?|yrs?))?",RegexOption.IGNORE_CASE)
        private val ageWord=Regex("\\bages?\\b")
        private val yearsWord=Regex("\\b(?:years?|yrs?)\\b")
        private val minimumAge=Regex("\\bages?\\s*(\\d{1,2})\\s*(?:and (?:up|over)|\\+)")
        private val allAges=Regex("\\ball ages\\b")
        private val filler=setOf("my","our","us","fun","near","me","in","at","the","a","an","for","and","with","things","thing","to","do","something","anything","some","any","find","show","looking","want","would","like","please","events","event","activities","activity","local","nearby","this","today","tomorrow","tonight","weekend","week","next","days","month","s")
        private val audiences=mapOf("baby" to "baby","babies" to "baby","infant" to "baby","infants" to "baby","toddler" to "toddler","toddlers" to "toddler","preschool" to "preschool","preschoolers" to "preschool","kids" to "children","kid" to "children","child" to "children","children" to "children","childrens" to "children","family" to "children","families" to "children","teen" to "teen","teens" to "teen","teenager" to "teen","teenagers" to "teen","adults" to "adult","adult" to "adult")
        private val groups=listOf(setOf("nature","wildlife","birdwatching","ecology","environment"),setOf("walk","walks","walking","hike","hikes","hiking"),setOf("art","arts","craft","crafts","crafting"),setOf("music","concert","concerts","gig","gigs"),setOf("workshop","workshops","class","classes","lesson","lessons","training"),setOf("repair","repairs","fix","fixing"))
        fun parse(value:String):LocalEventIntent {
            val clauses=SearchIntent.parse(value,conversational=false).clauses
            val phrases=mutableListOf<SearchClause>()
            val negative=mutableListOf<String>();val positive=mutableListOf<String>();var exclude=false
            clauses.forEach {clause->
                if(clause.quoted)phrases+=clause.copy(excluded=clause.excluded||exclude)
                else LocalDiscoveryIdentity.words(LocalDiscoveryFilter.normalizedQuery(clause.words.joinToString(" "))).forEach {word->when {
                    !clause.excluded&&word in setOf("not","without","exclude","excluding","except","no")->exclude=true
                    !clause.excluded&&word=="but"->exclude=false
                    (clause.excluded||exclude)&&word !in filler->negative+=word
                    !clause.excluded&&!exclude->positive+=word
                }}
            }
            val audience=positive.firstNotNullOfOrNull {audiences[it]}
            return LocalEventIntent(positive.filterNot {it in filler||it in audiences||it in setOf("outdoor","outdoors","outside","free")}.distinct().take(12),audience,
                positive.any {it in setOf("outdoor","outdoors","outside")},"free" in positive,negative.distinct().take(8),when {
                    "tomorrow" in positive->LocalEventWindow.TOMORROW;"tonight" in positive->LocalEventWindow.TONIGHT
                    "weekend" in positive->LocalEventWindow.WEEKEND;"today" in positive->LocalEventWindow.TODAY
                    "month" in positive->LocalEventWindow.MONTH;"week" in positive->LocalEventWindow.WEEK;else->null},phrases)
        }
        internal fun ageRange(value:String,knownAgeField:Boolean=false):IntRange? {
            val text=value.lowercase()
            if(adultOnly.containsMatchIn(text))return 18..120
            if(knownAgeField)knownMinimumAge.matchEntire(text.trim())?.let {return it.groupValues[1].toInt()..120}
            ageInterval.find(text)?.let {
                val first=it.groupValues[1].toInt();val last=it.groupValues[2].toInt()
                // Unlabelled clock ranges and dates are not ages.
                if((knownAgeField||ageWord.containsMatchIn(text)||yearsWord.containsMatchIn(it.value))&&first<=last)return first..last
            }
            minimumAge.find(text)?.let {return it.groupValues[1].toInt()..120}
            if(allAges.containsMatchIn(text))return 0..120
            return null
        }
    }
}
