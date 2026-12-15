/* anti social, GPL-3.0-or-later. */
package app.antisocial.core

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class SearchSpacingTest {
    private val area=LocalArea("test","Example City","Example City, Test Region",LocalPoint(10.0,20.0),5,"UTC")
    private fun routes(text:String)=LocalBusinessRouting.queries(LocalDiscoveryQuery(area,text))
    private fun directory(text:String)=LocalPlaceSources.overpassUrl(area,topic=text).toHttpUrl().queryParameter("data")!!
    private fun matches(text:String,name:String)=LocalBusinessRouting.matches(text,LocalBusiness("test",name))

    @Test fun catalogSpellingTravelsThroughTheExistingRoutesAndCardFilter() {
        val q=LocalDiscoveryQuery(area,"wholefoodsmarket")
        assertEquals(listOf("wholefoodsmarket "+area.label,"whole foods market "+area.label),routes(q.text))
        assertEquals("whole foods market",LocalPlaceSources.photonUrl(q).toHttpUrl().queryParameter("q"))
        val code=directory(q.text)
        for(field in listOf("name","brand","alt_name"))assertTrue(code.contains("[$field~\"whole.*foods.*market\",i]"))
        assertTrue(code.contains("around:5000,10.00000,20.00000"))
        assertTrue(matches(q.text,"Whole Foods Market"))
        val pattern=directory("Frost Berries").substringAfter("[name~\"").substringBefore("\",i]")
        for(spelling in listOf("frost berries","frost berry"))assertTrue(Regex(pattern).matches(spelling))
        assertFalse(matches(q.text,"Whole New Foods Market"))
        assertTrue(routes("wholefoodsmarket -closed").all {"-closed" in it})
        assertFalse(LocalBusinessRouting.matches("wholefoodsmarket -closed",LocalBusiness("test","Whole Foods Market",description="Closed")))
    }

    @Test fun theGeneratedDictionaryRoundTripsThroughTheBusinessParserBeforeStemming() {
        val names=requireNotNull(javaClass.getResourceAsStream("/place-spellings.txt")).bufferedReader().use {it.readLines()}
        assertTrue(names.isNotEmpty())
        for(name in names) {
            val joined=name.replace(" ","")
            val plan=PlaceSearchVocabulary.parse(joined)
            assertEquals(name,plan.nameHint)
            assertEquals(name,0,LocalBusinessRouting.relevance(joined,LocalBusiness("sample",name)))
        }
    }

    @Test fun spacingIsReversibleWithoutAListOfIndependentVenues() {
        val name="Cloud Meadow Studios"
        for(query in listOf("cloudmeadow","cloudmeadowstudios","clou dmeadow studios","cloud-meadow","cloudmeadow -closed"))
            assertTrue(query,matches(query,name))
        assertTrue(matches("cloud meadow","CloudMeadow Studios"))
        assertTrue(matches("cloudmeadow","Clöud–Meadow Studios"))
        assertTrue(matches("cloudmeadow cafe","Cloud Meadow Café"))
        assertFalse(matches("cloudmeadow","Cloud Meadowbrook Studios"))
        assertFalse(matches("cloudmeadow","Raincloud Meadow Studios"))
        assertFalse(matches("cloudmeadow","Cloud and Meadow Studios"))
        assertFalse(matches("cloudmeadow","Meadow Cloud"))
        assertFalse(matches("cloudmeadow bakery",name))
        assertFalse(matches("studios -cloudmeadow",name))
        assertFalse(LocalBusinessRouting.matches("cloudmeadow",LocalBusiness("test","Cloud","Meadow")))
        val pattern=directory("cloudmeadow").substringAfter("[name~\"").substringBefore("\",i]")
        for(value in listOf("cloudmeadow","cloud meadow","cloud-meadow"))assertTrue(value,Regex(pattern).matches(value))
    }

    @Test fun aCatalogBackedSwapCanRecoverANameButCannotSearchUnrelatedFields() {
        assertEquals("planet fitness",PlaceSearchVocabulary.parse("planetfitenss").nameHint)
        assertTrue(matches("planetfitenss","Planet Fitness"))
        assertFalse(LocalBusinessRouting.matches("planetfitenss",LocalBusiness("test","Other Gym",description="Near Planet Fitness")))
        assertTrue(matches("planetfitenss","Planetfitenss"))
        assertFalse(matches("\"planetfitenss\"","Planet Fitness"))
        assertFalse(matches("planetfitenss -closed","Planet Fitness Closed"))
        assertNull(SearchMeaning.remoteAlternative("planetfitenss"))
    }

    @Test fun addressableNamesAreDistinctFromLiteralsAndIdentifiers() {
        for(text in listOf("\"wholefoodsmarket\"","@wholefoodsmarket","#wholefoodsmarket","wholefoodsmarket23","site:wholefoodsmarket")) {
            assertNull(text,PlaceSearchVocabulary.parse(text).nameHint)
            assertNull(text,SearchMeaning.remoteAlternative(text))
            assertFalse(text,matches(text,"Whole Foods Market"))
        }
        assertTrue(directory("\"cloudmeadow\"").contains("[name~\"cloudmeadow\",i]"))
        assertFalse(matches("\"cloud meadow\"","CloudMeadow"))
        assertTrue(matches("\"cloudmeadow\"","CloudMeadow"))
        assertNotEquals(PlaceSearchVocabulary.parse("cloudmeadow").fingerprint,PlaceSearchVocabulary.parse("@cloudmeadow").fingerprint)
        assertNotEquals(PlaceSearchVocabulary.parse("cloudmeadowstudios").fingerprint,PlaceSearchVocabulary.parse("cloudmeadowstudio").fingerprint)
    }

    @Test fun compoundCategoriesKeepTagsAndEventConstraints() {
        for((compact,spaced) in listOf("icecream" to "ice cream","trampolinepark" to "trampoline park","farmstand" to "farm stand")) {
            val plan=PlaceSearchVocabulary.parse(compact)
            assertTrue(compact,plan.predicates().isNotEmpty())
            assertEquals(compact,PlaceSearchVocabulary.parse(spaced).predicates(),plan.predicates())
            assertTrue(LocalBusinessRouting.matches(compact,LocalBusiness("test","The Lantern",spaced)))
        }
        assertTrue(SearchMeaning.matches("icecream","Try gelato"))
        assertFalse(SearchMeaning.matches("livemusic","They live nearby. The music shop closed."))
        assertFalse(SearchMeaning.matches("rocketlaunch","We saw a rocket. A book launch comes next."))
        val event=LocalEventIntent.parse("livemusic -cancelled")
        assertTrue(event.discoveryAlternative.orEmpty().contains("live music"))
        assertTrue(event.discoveryAlternative.orEmpty().contains("-cancelled"))
        assertTrue(event.matchText("Acoustic concert in the square").matches)
        assertFalse(event.matchText("Live music cancelled").matches)
        assertFalse(LocalEventIntent.parse("\"livemusic\"").matchText("Live music").matches)
    }

    @Test fun savedAndScopedSearchRespectOriginalWordsAndBoundedAlternatives()=runBlocking {
        val q="wholefoodsmarket"
        assertTrue(LocalSearch.literalQueries(q).any {q in it})
        assertTrue("\"whole foods market\"" in LocalSearch.expandedQueries(q))
        assertTrue("\"cloudmeadow\"" in LocalSearch.expandedQueries("cloud meadow"))
        assertTrue(LocalSearch.expandedQueries("\"wholefoodsmarket\"").isEmpty())
        assertEquals("whole foods market",SearchMeaning.remoteAlternative(q))
        assertTrue(SearchMeaning.variants(SearchIntent.parse("icecream rocketlaunch livemusic")).size<=6)
        val page=Page(listOf("Whole Foods Market","Whole local foods market","Wholefoodsmarket","Whole Foods Market closed")
            .mapIndexed {i,body->Post("$i",Platform.X,"https://x.com/example/status/1200$i","Example",body)})
        assertEquals(listOf("0","2"),ScopedFeedSearch("$q -closed",{page}).next(null).posts.map {it.id})
    }
}
