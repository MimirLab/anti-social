/* anti social, GPL-3.0-or-later. Compiled public category vocabulary;
 * iD Contributors, ISC. See place-search.json and search-notices.txt. */
package app.antisocial.core

import com.google.gson.JsonParser

data class PlaceConcept(val id:String,val name:String,val aliases:List<String>,val related:List<String>,val tags:List<Map<String,String>>) {
    val cuisine get()=id.startsWith("cuisine:")
    val normalizedAliases=aliases.map(SearchText::normalized)
}
data class PlaceTerm(val words:List<String>,val concepts:List<PlaceConcept> = emptyList(),val quoted:Boolean=false,val excluded:Boolean=false,val protected:Boolean=false,
    val spelling:List<String> = words)
data class PlaceSearch(val original:String,val terms:List<PlaceTerm>) {
    val literal=SearchIntent.parse(original)
    val concepts get()=terms.filterNot {it.excluded}.flatMap {it.concepts}.distinctBy {it.id}
    val onlyCategories get()=terms.filterNot {it.excluded}.all {it.concepts.isNotEmpty()}
    val fingerprint get()="place-v2:"+terms.joinToString("|"){"${it.quoted}:${it.excluded}:${it.protected}:${it.spelling.joinToString(" ")}:${it.concepts.joinToString(","){c->c.id}}"}
    private val positiveTerms=terms.filterNot {it.excluded}
    private val flexible=SearchMeaning.mayInterpret(original)&&positiveTerms.none {it.quoted||it.protected}
    private val nameKey=if(flexible)SearchSpacing.key(positiveTerms.flatMap {it.spelling})else null
    private val nameKeys=if(flexible)terms.filterNot {it.quoted||it.protected}
        .associateWith {SearchSpacing.key(it.spelling)}else emptyMap()
    private val brandSpelling by lazy {
        nameKey?.let {SearchSpacing.brand(it,transpose=positiveTerms.size==1&&concepts.isEmpty())}
    }
    private val correctedKey by lazy {brandSpelling?.replace(" ","")?.takeIf {it!=nameKey}}

    // An alternate query can suggest a spelling, never a brand identity.
    // Do not turn a category like "coffee" into an unrelated name.
    val nameHint:String? by lazy {
        if(!flexible||positiveTerms.isEmpty())null else {
            val hint=brandSpelling ?: positiveTerms.joinToString(" ") {term->
                val key=nameKeys[term]
                key?.let {PlaceSearchVocabulary.split(it) ?: SearchSpacing.brand(it)} ?: term.words.joinToString(" ")
            }
            hint.takeIf {it!=positiveName()&&' ' in it}
        }
    }

    internal fun spacedName(words:List<String>)=nameKey!=null&&SearchSpacing.contains(words,nameKey)

    fun matches(business:LocalBusiness,savedDetails:(()->String)?=null):Boolean =
        matches(business,savedDetails,null)

    internal fun matches(business:LocalBusiness,savedDetails:(()->String)?,nameWords:List<String>?):Boolean {
        // A published category often settles a term without processing the
        // description/evidence. These projections live only for this call, so
        // later factual edits never depend on an old normalized document.
        val content by lazy(LazyThreadSafetyMode.NONE){LocalBusinessRouting.text(business)}
        val full by lazy(LazyThreadSafetyMode.NONE){SearchText.normalized(content)}
        val category by lazy(LazyThreadSafetyMode.NONE){SearchText.normalized(business.category+" "+business.keywords.joinToString(" "))}
        val details by lazy(LazyThreadSafetyMode.NONE){SearchText.normalized(business.description+" "+LocalBusinessDetails.facts(business).joinToString(" "){it.value})}
        fun contains(text:String,words:List<String>)=(" $text ").contains(" "+words.joinToString(" ")+" ")
        // Local copies may also match a remembered dish or contact. Keep these
        // literal matches out of the category and geography evidence.
        val fields by lazy(LazyThreadSafetyMode.NONE){requireNotNull(savedDetails).invoke()}
        val captured by lazy(LazyThreadSafetyMode.NONE){SearchDocument(fields)}
        val name by lazy(LazyThreadSafetyMode.NONE){nameWords ?: SearchText.words(business.name)}
        fun inRecord(term:PlaceTerm):Boolean {
            if(term.concepts.isEmpty()&&nameKeys[term]?.let {SearchSpacing.contains(name,it)}==true)return true
            if(term.quoted)return SearchIntent("",listOf(SearchClause(term.words,true))).matches(content)
            if(term.concepts.isEmpty())return contains(full,term.words)
            return term.concepts.any {c->
                val aliases=c.normalizedAliases
                if(c.cuisine) {
                    // Names such as Indian Example Coffee do not establish cuisine.
                    val cuisine=c.id.substringAfter(':').replace('_',' ')
                    contains(category,SearchText.words(cuisine))||(term.words!=SearchText.words(cuisine)&&contains(full,term.words))||aliases.any {it.contains(" ")&&(" $full ").contains(" $it ")}||
                        (contains(category,listOf("restaurant"))&&contains(details,SearchText.words(cuisine)))
                }else aliases.any {(" $category ").contains(" $it ")||(" $full ").contains(" $it ")}
            } || (contains(category,term.words) && (
                // Spelling correction is an additional way to find a venue. A
                // literal published category must survive it ("lounge" vs
                // "lounger"). Never use an arbitrary keyword or a street here.
                contains(SearchText.normalized(business.category),term.words) ||
                business.evidence.any {e->e.field=="also listed as" &&
                    e.value.split(" · ").any {contains(SearchText.normalized(it),term.words)}}
            ))
        }
        fun match(term:PlaceTerm):Boolean {
            if(inRecord(term))return true
            if(savedDetails==null)return false
            val literal=SearchIntent("",listOf(SearchClause(term.words,term.quoted)))
            if(!literal.matches(captured))return false
            // A quoted dish must occur in one field. The end of one menu
            // item and the beginning of the next cannot form a phrase.
            return !term.quoted||term.words.size==1||fields.lineSequence().any {literal.matches(it)}
        }
        if(terms.any {it.excluded&&match(it)})return false
        if(positiveTerms.all(::match))return true
        if(nameKey==null)return false
        if(nameWords==null&&spacedName(name))return true
        // A transposed spelling must be backed by the catalog AND the
        // returned business name. Never fuzzy-match a description or address.
        return correctedKey?.let {SearchSpacing.contains(name,it)}==true
    }
    fun predicates():List<String> {
        if(!onlyCategories)return emptyList()
        val selected=if(concepts.any {it.cuisine})concepts.filter {it.cuisine}else concepts
        return selected.flatMap {it.tags}.distinct().take(8).map {tags->tags.entries.sortedBy {it.key}.joinToString(""){(k,v)->
            if(k=="cuisine")"[cuisine~\"(^|;)(${if(v=="indian")"indian|north_indian|south_indian"else v})(;|$)\",i]"else "[$k=\"$v\"]"
        }}
    }
    // Name-only directories cannot express Boolean exclusions. Public web
    // indexes can, so keep operators on both of their bounded alternatives.
    fun positiveName()=terms.filterNot {it.excluded}.flatMap {it.words}.joinToString(" ")
    fun webQuery(expand:Boolean):String {
        val positive=(if(expand)nameHint else null) ?: positiveTerms.joinToString(" "){term->
            val words=term.words.joinToString(" ")
            when {
                term.quoted->"\"$words\""
                expand->term.concepts.firstOrNull()?.name ?: words
                else->words
            }
        }.ifBlank {"local businesses"}
        return positive+terms.filter {it.excluded}.joinToString("") {
            val words=it.words.joinToString(" ")
            if(it.quoted||it.words.size>1)" -\"$words\""else " -$words"
        }
    }
    fun alternative():String?=webQuery(true).take(256).takeIf {(nameHint!=null||concepts.isNotEmpty())&&SearchText.normalized(it)!=SearchText.normalized(original)}
}
object PlaceSearchVocabulary {
    private val concepts:List<PlaceConcept> by lazy {
        val text=requireNotNull(javaClass.getResourceAsStream("/place-search.json")).bufferedReader().use {it.readText()};require(text.length<=256*1024)
        JsonParser.parseString(text).asJsonObject["concepts"].asJsonArray.map {item->val o=item.asJsonObject
            fun strings(key:String)=o[key].asJsonArray.map {it.asString}.take(64)
            PlaceConcept(o["id"].asString,o["name"].asString,strings("aliases"),strings("related"),o["tags"].asJsonArray.take(4).map {tag->tag.asJsonObject.entrySet().associate {e->
                require(e.key.matches(Regex("[a-z:_]+"))&&e.value.asString.matches(Regex("[a-zA-Z0-9_-]+")));e.key to e.value.asString}})
        }
    }
    private val aliases by lazy {buildMap<String,MutableList<PlaceConcept>> {
        concepts.forEach {c->c.aliases.forEach {alias->getOrPut(SearchText.normalized(alias)){mutableListOf()}.add(c)}}
        // Reader-language equivalences, not the upstream related-terms field.
        mapOf("food" to "amenity/restaurant","dining" to "amenity/restaurant","eatery" to "amenity/restaurant","coffee" to "amenity/cafe","coffee shop" to "amenity/cafe","grocery store" to "shop/supermarket","grocery" to "shop/supermarket","taqueria" to "cuisine:mexican","taco" to "cuisine:mexican","hamburger" to "cuisine:burger").forEach {(alias,id)->concepts.firstOrNull {it.id==id}?.let {getOrPut(alias){mutableListOf()}.add(it)}}
        listOf("amenity/cafe","shop/supermarket","shop/convenience","shop/greengrocer","amenity/marketplace").forEach {id->concepts.firstOrNull {it.id==id}?.let {getOrPut("food"){mutableListOf()}.add(it)}}
    }}
    private val boundaries by lazy {SearchSpacing.boundaries(aliases.keys)}
    internal fun split(key:String)=boundaries[key]
    // Keep each generated spelling tied to the actual vocabulary entry. The
    // conservative stemmer deliberately leaves forms such as "coffees" alone;
    // returning that generated form would then lose its category association.
    private val correctionWords by lazy {buildMap<String,MutableSet<String>> {
        aliases.keys.filter {" " !in it&&it.length in 4..32}.forEach {alias->
            listOf(alias,alias+"s",alias+"es").forEach {spelling->getOrPut(spelling){mutableSetOf()}.add(alias)}
        }
    }}
    private val corrections=linkedMapOf<String,Pair<Long,String?>>()
    private const val MEMO_MS=15*60_000L
    private fun expired(at:Long)=System.currentTimeMillis()-at !in 0..MEMO_MS
    @Synchronized fun correction(word:String):String? {
        if(word.length !in 5..32||word in aliases||word.any {it !in 'a'..'z'})return null
        corrections[word]?.takeUnless {expired(it.first)}?.let {return it.second}
        return correctionWords.asSequence().filter {SearchText.oneEdit(word,it.key)}.flatMap {it.value.asSequence()}.distinct().take(2).toList().singleOrNull().also {corrections[word]=System.currentTimeMillis() to it;while(corrections.size>128)corrections.remove(corrections.keys.first())}
    }
    private val plans=linkedMapOf<String,Pair<Long,PlaceSearch>>()
    @Synchronized fun cleanup(clear:Boolean=false) {
        if(clear){plans.clear();corrections.clear()}else {plans.entries.removeAll {expired(it.value.first)};corrections.entries.removeAll {expired(it.value.first)}}
    }
    @Synchronized fun parse(value:String):PlaceSearch {
        val key=value.take(512)
        return plans[key]?.takeUnless {expired(it.first)}?.second ?: build(key).also {plans[key]=System.currentTimeMillis() to it;while(plans.size>32)plans.remove(plans.keys.first())}
    }
    private fun build(value:String):PlaceSearch {
        val intent=SearchIntent.parse(value);var negative=false
        val clauses=intent.clauses.mapNotNull {c->when {
            !c.quoted&&c.words.singleOrNull() in setOf("without","excluding","exclude","except")-> {negative=true;null}
            !c.quoted&&c.words.singleOrNull()=="but"->{negative=false;null}
            else->c.copy(excluded=c.excluded||negative)
        }}
        val terms=mutableListOf<PlaceTerm>();var i=0
        while(i<clauses.size) {
            val clause=clauses[i]
            if(clause.quoted||clause.protected){terms+=PlaceTerm(clause.words,quoted=clause.quoted,excluded=clause.excluded,protected=clause.protected);i++;continue}
            val window=clauses.drop(i).takeWhile {!it.quoted&&!it.protected&&it.excluded==clause.excluded}.take(6)
            // A final s can be part of a name. Keep the unstemmed spelling
            // beside the category tokens for lookup and cache identity.
            for(size in window.size downTo 1) {
                val spelling=SearchText.words(window.take(size).flatMap {it.words}.joinToString(" "))
                val words=spelling.map(SearchText::plural)
                var found=aliases[words.joinToString(" ")]
                if(found==null&&size>1)continue
                val single=words.singleOrNull()
                if(found==null&&single!=null) {
                    if(SearchMeaning.mayInterpret(value))found=split(single)?.let(aliases::get)
                    if(found==null)found=correction(single)?.let(aliases::get)
                }
                terms+=PlaceTerm(words,found.orEmpty().distinctBy {it.id},excluded=clause.excluded,spelling=spelling)
                i+=size
                break
            }
        }
        val conversational=setOf("near","best","good","great","some","something","place","places","spot","spots","eat","eating","get","want","would","like")
        val selected=if(terms.any {it.concepts.isNotEmpty()})terms.filterNot {!it.quoted&&!it.excluded&&it.concepts.isEmpty()&&it.words.singleOrNull() in conversational}else terms
        return PlaceSearch(value.take(512),selected.take(12))
    }
    /** Strong category aliases only. Related indexing terms are not synonyms. */
    fun phrases(value:String):List<String>? {
        val normalized=SearchText.normalized(value)
        // Shared concepts accept known spellings/inflections here, not a fuzzy
        // guess: an ordinary topic such as "space" must not become "spice".
        val found=(aliases[normalized] ?: correctionWords[normalized]?.singleOrNull()?.let(aliases::get))?.distinctBy {it.id} ?: return null
        if(found.size>3||SearchText.words(value).size==1&&found.all {it.cuisine})return null
        return found.flatMap {concept->concept.aliases.filter {alias->!concept.cuisine||SearchText.words(alias).size>=2}}
            .distinctBy(SearchText::normalized).take(5).takeIf {it.isNotEmpty()}
    }
    fun remoteAlternative(value:String):String? {
        val intent=SearchIntent.parse(value)
        if(intent.clauses.any {it.quoted||it.excluded||it.protected||it.words.size!=1}||value.any {it in ":/"})return null
        val alternative=intent.clauses.joinToString(" "){clause->val word=clause.words.single();val canonical=SearchText.plural(word)
            if(canonical in aliases)canonical else word}
        return alternative.takeIf {it.isNotBlank()&&it!=value.lowercase()}
    }
}
