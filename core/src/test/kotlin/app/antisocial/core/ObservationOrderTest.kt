/* anti social, GPL-3.0-or-later. Adapted from the supplied observation order probe. */
package app.antisocial.core

import org.junit.Test
import kotlin.test.assertEquals

class ObservationOrderTest {
    private val orders = listOf("012", "021", "102", "120", "201", "210")
    private val first = 1_700_000_000_000L
    private val corrected = first + 1_000L
    private val unrelated = first + 2_000L
    private val publisher = "https://shop.example/location/a"

    private fun hours(at: Long, text: String): LocalBusiness {
        val e = LocalFieldEvidence("hours", text, publisher, at, LocalEvidenceKind.PUBLISHER)
        return LocalBusiness("a", "Sample Kitchen", hours = text, checkedAt = at, evidence = listOf(e))
    }

    @Test fun otherFieldsCannotDefeatAnHoursCorrection() {
        val data = listOf(hours(first, "09:00-17:00"), hours(corrected, "09:00-15:00"),
            LocalBusiness("a", "Sample Kitchen", description = "Photo tour", checkedAt = unrelated,
                evidence = listOf(LocalFieldEvidence("description", "Photo tour", publisher,
                    unrelated, LocalEvidenceKind.PUBLISHER))))
        val actual = orders.associateWith { order ->
            order.map { data[it - '0'] }.reduce { a, b -> LocalDiscoveryMerge.business(a, b) }.hours
        }
        assertEquals(orders.associateWith { "09:00-15:00" }, actual)
    }

    @Test fun unrelatedListingDetailsCannotDefeatAnAggregateCorrection() {
        val url = "https://www.yelp.com/biz/sample-kitchen"
        val data = listOf(LocalYelpListing("sample-kitchen", url, first, 4.1, 101),
            LocalYelpListing("sample-kitchen", url, corrected, 4.6, 121),
            LocalYelpListing("sample-kitchen", url, unrelated, null, null,
                weekHours = "Mon 09:00-15:00", weekEnd = unrelated + 86_400_000L))
        val actual = orders.associateWith { order ->
            val result = order.map { data[it - '0'] }.reduce { a, b -> requireNotNull(LocalYelp.merge(a, b)) }
            assertEquals(corrected,result.scoreTime)
            assertEquals(url,result.scoreOrigin)
            assertEquals(unrelated,result.scheduleTime)
            result.rating to result.reviews
        }
        val expected: Map<String, Pair<Double?, Int?>> = orders.associateWith { 4.6 to 121 }
        assertEquals(expected, actual)
    }

    @Test fun returningAnOwnerCopyCannotRestoreOldHours() {
        val captured = hours(first, "09:00-17:00")
        val current = LocalDiscoveryMerge.business(captured, hours(corrected, "09:00-15:00"))
        // Mirrors the shape of a completed read that overlays one new field on an old owner.
        val completion = captured.copy(checkedAt = unrelated, description = "New details",
            evidence = captured.evidence + LocalFieldEvidence("description", "New details",
                publisher, unrelated, LocalEvidenceKind.PUBLISHER))
        val result = LocalDiscoveryMerge.business(current, completion)
        assertEquals("09:00-15:00", result.hours)
        assertEquals("New details", result.description)
    }

    @Test fun aLowerAuthorityHoursClaimCannotDisplaceThePublisher() {
        val official = hours(first, "09:00-17:00")
        val secondary = official.copy(hours = "10:00-18:00", checkedAt = unrelated,
            evidence = listOf(LocalFieldEvidence("hours", "10:00-18:00",
                "https://directory.example/shop", unrelated, LocalEvidenceKind.DIRECTORY)))
        for ((a, b) in listOf(official to secondary, secondary to official))
            assertEquals(official.hours, LocalDiscoveryMerge.business(a, b).hours)
    }

    @Test fun coordinatesUseLocationEvidenceEvenAfterUnrelatedChanges() {
        fun pin(point:LocalPoint,at:Long)=LocalBusiness("a","Sample Kitchen",point=point,checkedAt=at,
            evidence=listOf(LocalFieldEvidence("location","${point.latitude},${point.longitude}",publisher,at,LocalEvidenceKind.PUBLISHER)))
        val data=listOf(pin(LocalPoint(1.0,2.0),first),pin(LocalPoint(1.001,2.0),corrected),hours(unrelated,"09-17"))
        orders.forEach {order->assertEquals(data[1].point,order.map {data[it-'0']}.reduce(LocalDiscoveryMerge::business).point)}
    }

    @Test fun aPartnerScoreDoesNotBecomePrimaryWhenMergedWithAGallery() {
        val url=LocalYelp.listing("sample-kitchen")
        val partner="https://local.yahoo.com/info-123-sample-kitchen"
        val direct=LocalYelpListing("sample-kitchen",url,first,4.0,111)
        val mirror=direct.copy(source=partner,rating=5.0,reviews=null,checkedAt=corrected)
        val gallery=direct.copy(checkedAt=unrelated,rating=null,reviews=null)
        val gson=com.google.gson.Gson()
        val carried=requireNotNull(LocalYelp.merge(gallery,mirror))
        assertEquals(partner,carried.scoreOrigin)
        assertEquals(corrected,carried.scoreTime)
        assertEquals(true,LocalYelp.valid(carried))
        assertEquals(false,LocalYelp.valid(carried.copy(ratingSource="https://wrong.example/")))
        val restored=gson.fromJson(gson.toJson(carried),LocalYelpListing::class.java)
        val result=requireNotNull(LocalYelp.merge(restored,direct))
        assertEquals(4.0,result.rating)
        assertEquals(111,result.reviews)
        assertEquals(first,result.scoreTime)
        assertEquals(url,result.scoreOrigin)
        assertEquals(first,gson.fromJson(gson.toJson(direct),LocalYelpListing::class.java).scoreTime)
    }

    @Test fun pressureCannotEraseConflictsOrLetWithdrawnBookingReturn() {
        fun fact(key:String,value:String,at:Long)=LocalFieldEvidence(key,value,publisher,at,LocalEvidenceKind.PUBLISHER)
        fun id(n:Int)=LocalFieldEvidence("food hygiene ID",n.toString(),"https://www.openstreetmap.org/node/$n",first,LocalEvidenceKind.DIRECTORY)
        val offered=hours(first,"09-17").let {it.copy(evidence=it.evidence+listOf(id(1234),id(4321),
            fact("booking","https://www.opentable.com/r/sample-kitchen",first),
            fact("reservation policy","No reservations",corrected)))}
        val accepted=offered.copy(evidence=listOf(fact("reservation policy","Reservations accepted",unrelated)))
        val reopened=LocalDiscoveryMerge.business(offered,accepted)
        assertEquals(emptyList(),LocalVisit.forPlace(reopened).bookings)
        val busy=offered.copy(evidence=(0..120).map {fact("note$it","extra",unrelated)})
        val final=LocalDiscoveryMerge.business(reopened,busy)
        assertEquals(null,LocalVisit.forPlace(final).hygieneRecord)
        assertEquals(true,final.evidence.size<=96)
        assertEquals("09-15",LocalDiscoveryMerge.business(final,hours(corrected,"09-15")).hours)
    }

    @Test fun copiedOwnerDoesNotTeachAMenuRouteToFetchHoursOrPhones() {
        val menu=LocalMenu("$publisher/lunch","Lunch",checkedAt=corrected,items=listOf(LocalMenuItem("Soup")))
        fun observe(owner:LocalBusiness,extra:List<LocalFieldEvidence> = emptyList()):LocalRouteYield {
            val data=owner.copy(checkedAt=corrected,menus=listOf(menu),evidence=owner.evidence+extra)
            return LocalBusinessEnrichment.observe(null,LocalExtraction(businesses=listOf(data)),30,corrected,owner=owner)
        }
        val owner=hours(first,"09-17").copy(phones=listOf("2025550100"),websites=listOf(publisher))
        assertEquals(listOf("menu"),observe(owner).fields)
        assertEquals(observe(owner).fingerprint,observe(hours(first,"10-18")).fingerprint)
        assertEquals(listOf("hours","menu"),observe(owner,listOf(owner.evidence.single().copy(checkedAt=corrected))).fields)
    }

    @Test fun aMovedOccurrenceCannotInheritAnOldVenueOrTicket() {
        val old=LocalEvent("e","Open studio",LocalEventTime("2027-01-02",allDay=true),sourceIds=listOf("calendar:1"),
            venue="Old studio",address="10 Pine Road",point=LocalPoint(1.0,2.0),price="Free",registrationUrl=publisher,sequence=1,checkedAt=unrelated)
        val moved=LocalEvent("e",old.title,old.start,sourceIds=old.sourceIds,venue="New studio",sequence=2,checkedAt=corrected)
        for((a,b) in listOf(old to moved,moved to old)) {
            val result=LocalDiscoveryMerge.event(a,b)
            assertEquals("New studio",result.venue)
            assertEquals("",result.address)
            assertEquals(null,result.point)
            assertEquals(null,result.registrationUrl)
            assertEquals("",result.price)
        }
    }
}
