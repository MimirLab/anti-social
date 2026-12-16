/* anti social, GPL-3.0-or-later */
package app.antisocial.core

import com.google.gson.Gson
import org.junit.Test
import kotlin.test.*

class LocalVisitTest {
    private val site="https://sprucekitchen.test/"
    private val venue=LocalBusiness("one","Spruce Kitchen",category="restaurant",address="42 Pine Lane",websites=listOf(site))
    private val host="https://www.opentable.com/r/spruce-kitchen"
    private fun map(tags:String)=LocalPlaceSources.overpass(
        """{"elements":[{"id":32,"type":"node","lat":54,"lon":-1,"tags":{"amenity":"restaurant","name":"Spruce Kitchen",$tags}}]}""",
        "https://example.org/map",100).businesses.single()
    private fun structured(fields:String,extra:String=""):LocalBusiness {
        val html="""<script type="application/ld+json">{"@graph":[{"@type":"Restaurant","name":"Spruce Kitchen","address":"42 Pine Lane",$fields}$extra]}</script>"""
        return LocalStructuredData.html(html,site,100).businesses.single()
    }

    @Test fun mapActionsStayWithTheVenueAndSurviveStorage() {
        val b=map(""""reservation":"required","website:reservation":"$host","reservation:website":"$host?utm_source=test","fhrs:id":"777777","wheelchair":"limited","outdoor_seating":"yes","takeaway":"only"""")
        val copy=Gson().fromJson(Gson().toJson(b),LocalBusiness::class.java)
        val visit=LocalVisit.forPlace(copy)
        assertEquals("Reservation required",visit.policy)
        assertEquals(1,visit.bookings.size)
        assertEquals(host,LocalMenuEditions.linkKey(visit.bookings.single()))
        assertEquals("https://ratings.food.gov.uk/business/777777",visit.hygieneRecord)
        assertTrue(copy.evidence.all {it.sourceUrl=="https://www.openstreetmap.org/node/32"&&it.license.orEmpty().contains("OpenStreetMap")})
        assertTrue(LocalBusinessDetails.facts(copy).any {it.value=="Limited wheelchair access"})
        assertTrue(LocalBusinessDetails.facts(copy).any {it.value=="Outdoor seating · Takeaway only"})
        assertTrue(LocalMenuRouting.offered(copy).isEmpty())
        assertTrue(copy.websites.isEmpty())
    }
    @Test fun outdoorSeatingAndSecondaryCategoriesCanDressTheOpenedCard() {
        val patio=structured(""""amenityFeature":[{"name":"Outdoor seating","value":true}],"servesCuisine":"pizza"""")
        val look=LocalMotif.look(patio)
        assertEquals(LocalMotif.PIZZA,look.motif)
        assertTrue(LocalMotif.PICNIC in look.extras)
        assertEquals(LocalHat.BOATER,look.hat)
        assertTrue(LocalMotif.look(patio,false).extras.isEmpty())
        val closed=structured(""""amenityFeature":[{"name":"Outdoor seating","value":false}],"servesCuisine":"pizza"""")
        assertTrue(LocalMotif.PICNIC !in LocalMotif.look(closed).extras)
        assertTrue(LocalMotif.PICNIC in LocalMotif.look(map(""""outdoor_seating":"yes","takeaway":"yes"""")).extras)
    }
    @Test fun invalidAndAmbiguousFoodRecordIdsStayOut() {
        for(tags in listOf(""""fhrs:id":"15;17"""",""""fhrs:id":"555/../1"""",""""fhrs:id":"0"""",
            """"fhrs:id":"777777","addr:country":"US"""",""""ref":"777777""""))
            assertNull(LocalVisit.forPlace(map(tags)).hygieneRecord)
        val first=map(""""fhrs:id":"777777"""")
        val other=map(""""fhrs:id":"777778"""")
        assertNull(LocalVisit.forPlace(LocalDiscoveryMerge.business(first,other)).hygieneRecord)
        assertNull(LocalVisit.forPlace(first.copy(evidence=first.evidence.map {it.copy(sourceUrl=site)})).hygieneRecord)
    }
    @Test fun aMenuObjectDoesNotHideASiblingLinkOrAnActionGraph() {
        val place=structured(""""hasMenu":{"@id":"#lunch"},"menu":"/supper.pdf","acceptsReservations":true,"potentialAction":{"@id":"#reserve"}""",
            """,{"@id":"#lunch","@type":"Menu","url":"/lunch"},{"@type":["Action","ReserveAction"],"@id":"#reserve","target":[{"@id":"#entry"},{"urlTemplate":"/reserve/{customer}"}]},{"@id":"#entry","@type":"EntryPoint","urlTemplate":"$host"}""")
        assertEquals(setOf(site+"lunch",site+"supper.pdf"),LocalMenuRouting.offered(place).map {it.url}.toSet())
        assertEquals(listOf(host),LocalVisit.forPlace(place).bookings)
        assertNull(LocalVisit.forPlace(place).policy)
        assertTrue(place.evidence.all {it.sourceUrl==site})
    }
    @Test fun flagsAreInformationNotNavigationAndTemplatesAreNeverGuessed() {
        val b=structured(""""acceptsReservations":false,"hasMenu":{"@id":"#food"},"menu":"Dinner","potentialAction":{"@type":"ReserveAction","target":{"urlTemplate":"https://book.test/{token}"}}""")
        assertEquals("No reservations",LocalVisit.forPlace(b).policy)
        assertTrue(LocalVisit.forPlace(b).bookings.isEmpty())
        assertTrue(LocalMenuRouting.offered(b).isEmpty())
        assertEquals("Reservations accepted",LocalVisit.forPlace(structured(""""acceptsReservations":"Yes"""")).policy)
        val directory=map(""""reservation":"no","website:reservation":"$host"""")
        val newer=structured(""""acceptsReservations":"$host"""")
        val visit=LocalVisit.forPlace(LocalDiscoveryMerge.business(directory,newer))
        assertEquals(listOf(host),visit.bookings)
        assertNull(visit.policy)
    }
    @Test fun labelledLinksAndVenueWidgetsAreReadOnlyAndDeduplicated() {
        val html="""<a aria-label="Book a table" href="/book"></a><a href="/book?utm_campaign=ads">Make a Reservation</a>
          <iframe src="$host"></iframe><iframe src="https://video.example/watch/3"></iframe>
          <a href="/manage">Reservations</a><a href="#open">Book now</a><a href="/?action=cancel">Book</a>
          <a href="/login">Reserve a table</a><a href="https://www.opentable.com/">Reserve</a>"""
        val row=LocalBusinessFacts.html(html,site,100,venue,emptyList())!!
        assertEquals(listOf(site+"book",host),LocalVisit.forPlace(row).bookings)
        assertNull(LocalBusinessFacts.html(html,"https://directory.example/",100,venue,emptyList()))
        val sibling=venue.copy(id="two",address="88 Ash Avenue")
        assertNull(LocalBusinessFacts.html(html,site,100,venue,listOf(sibling)))
    }
    @Test fun aNewerNegativeRuleRetiresAnOlderLinkFromThatPublisher() {
        val old=structured(""""acceptsReservations":"$host"""")
        val newer=structured(""""acceptsReservations":false""").let {b->b.copy(evidence=b.evidence.map {it.copy(checkedAt=200)})}
        val visit=LocalVisit.forPlace(LocalDiscoveryMerge.business(old,newer))
        assertTrue(visit.bookings.isEmpty())
        assertEquals("No reservations",visit.policy)
        assertNull(LocalVisit.forPlace(structured(""""acceptsReservations":[true,false]""")).policy)
        assertNull(LocalBusinessFacts.html("""<a href="$host">Our friends next door</a>""",site,100,venue,emptyList()))
    }
    @Test fun multipleLocationPickerAndMalformedTargetsAreNotBranchActions() {
        val html="""<a href="$host-north">Reserve</a><a href="$host-south">Reserve</a>"""
        assertNull(LocalBusinessFacts.html(html,site,100,venue,emptyList()))
        for(t in listOf("javascript:void(0)","/checkout","/cancel/7","/confirm?token=1","https://name@book.test/table",
            "https://www.opentable.com/search","https://booking.test/%7Bdate%7D","https://x.com/example",
            "https://booking.test/table?action=delete","https://booking.test/table?reservationId=17"))assertNull(LocalVisit.booking(t,site),t)
    }
    @Test fun fuzzyConceptsCannotEraseALiteralCategoryOrItsExclusion() {
        val data="""{"features":[{"geometry":{"coordinates":[20,10]},"properties":{"id":"sample","names":{"primary":"Harbour Hall"},"categories":{"primary":"cocktail_bar","alternate":["lounge","shared_office_space","print_media"]},"confidence":0.9}}]}"""
        val place=LocalStructuredData.overture(data,"https://example.org/places",101).businesses.single()
        for (label in listOf("lounge","shared office space","print media")) {
            assertTrue(LocalBusinessRouting.matches(label,place),label)
            assertFalse(LocalBusinessRouting.matches("bar -"+label.substringBefore(' '),place),label)
        }
        assertTrue(LocalBusinessRouting.matches("lounge",venue.copy(category="lounge")))
        assertFalse(LocalBusinessRouting.matches("lounge",venue.copy(address="21 Lounge Lane")))
        assertFalse(LocalBusinessRouting.matches("\"lounger\"",place))
    }

    @Test fun secondaryCategoriesReachTheSearchFilterOnASocialOnlyPlace() {
        val data="""{"features":[{"geometry":{"coordinates":[20,10]},"properties":{"id":"sample","names":{"primary":"Spruce Kitchen"},"categories":{"primary":"restaurant","alternate":["bakery","bakery","cafe"]},"websites":[],"socials":["https://www.instagram.com/spruce_sample/"],"confidence":0.9}}]}"""
        val place=LocalStructuredData.overture(data,"https://example.org/places",101).businesses.single()
        assertEquals("restaurant",place.category)
        assertEquals(listOf("bakery","cafe"),place.keywords)
        assertTrue(LocalBusinessRouting.matches("bakery",place))
        assertFalse(LocalBusinessRouting.matches("pharmacy",place))
        assertTrue(place.evidence.any {it.field=="also listed as"&&it.value=="bakery · cafe"})
        assertTrue(LocalMotif.BREAD in LocalMotif.look(place).extras || LocalMotif.look(place).motif==LocalMotif.BREAD)
        assertTrue(place.websites.isEmpty())
        assertEquals(1,LocalBusinessSocial.sources(place).size)
    }
}
