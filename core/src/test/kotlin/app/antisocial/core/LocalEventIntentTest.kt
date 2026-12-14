package app.antisocial.core

import org.junit.Test
import kotlin.test.*

class LocalEventIntentTest {
    private fun event(title:String,age:String="",description:String="",price:String="")=LocalEvent("e",title,LocalEventTime("2026-10-24",allDay=true),age=age,description=description,price=price)
    @Test fun typedFreeAndChipSharePublishedAdmissionEvidence() {
        val area=LocalArea("fixture","Example City","Example City, Test Region",LocalPoint(10.0,20.0),25,"UTC",countryCode="ZZ")
        val query=LocalDiscoveryQuery(area,"",LocalSearchMode.EVENTS,freeOnly=true)
        val now=java.time.Instant.parse("2031-06-10T12:00:00Z").toEpochMilli()
        val intent=LocalEventIntent.parse("free")
        fun check(expected:Boolean,price:String="",description:String="") {
            val e=event("Workshop",price=price,description=description).copy(point=area.point,start=LocalEventTime("2031-06-11",allDay=true))
            assertEquals(expected,intent.match(e).matches,"typed $price / $description")
            assertEquals(expected,LocalDiscoveryFilter.event(query,e,now),"chip $price / $description")
        }
        listOf("Free","Free admission","NO CHARGE","$0.00 USD","0","€0,00","No cost").forEach {check(true,it)}
        check(true,description="Free entry.")
        check(true,description="Admission is free for everyone.")
        listOf("Free parking","Free for children","Free with purchase","$10","0 to 20","").forEach {check(false,it)}
        check(false,"$10","Free admission for members")
        check(false,description="Free entry for children only")
        check(false,description="Admission is not free")
        check(false,description="No cost with paid membership")
        check(false,description="Free concert only before 6pm")
        check(true,description="Entry is free to everyone")
        check(false,description="Free parking and coffee")
    }

    @Test fun explicitAgeAdmissionRetainsReasonsAndUnknownRanges() {
        val intent=LocalEventIntent.parse("outdoors for toddlers")
        assertEquals(LocalEventMatch(false),intent.match(event("Children’s nature walk","Ages 5–12")))
        val accepted=intent.match(event("Children’s nature walk","Ages 1–3"))
        assertTrue(accepted.matches);assertTrue(accepted.unknowns.isEmpty())
        assertEquals(listOf("Published age range overlaps your search","Outdoor activity"),accepted.reasons)
        val unknown=intent.match(event("Children’s nature walk","Not stated"))
        assertTrue(unknown.matches);assertEquals(listOf("Age range not stated"),unknown.unknowns)
    }
    @Test fun compoundSubjectsAndMinusExclusionsSurviveRetrievalAndAdmission() {
        val intent=LocalEventIntent.parse("rocket launches -cancelled")
        assertTrue(intent.match(event("Spaceflight demonstration")).matches)
        assertFalse(intent.match(event("Cancelled spaceflight demonstration")).matches)
        assertFalse(intent.match(event("Rocket sculpture exhibition")).matches)
        assertFalse(intent.match(event("Launch of a new software product")).matches)
        val area=LocalArea("fixture","Example City","Example City, Test Region",LocalPoint(10.0,20.0),25,"UTC",countryCode="ZZ")
        val queries=LocalBusinessRouting.queries(LocalDiscoveryQuery(area,"rocket launches -cancelled",LocalSearchMode.EVENTS))
        assertTrue(queries.all {"-cancelled" in it})
        assertTrue(queries.any {"spaceflight" in it})
        assertTrue(LocalEventIntent.parse("\"rocket launch\" -cancelled").match(event("Rocket launch viewing")).matches)
        assertFalse(LocalEventIntent.parse("\"rocket launch\" -cancelled").match(event("Spaceflight viewing")).matches)
        assertFalse(LocalEventIntent.parse("rocket launch -\"private viewing\"").match(event("Spaceflight private viewing")).matches)
        assertFalse(LocalEventIntent.parse("rocket launch without \"private viewing\"").match(event("Spaceflight private viewing")).matches)
        assertTrue(LocalEventIntent.parse("rocket launch without \"private viewing\"").match(event("Spaceflight public viewing")).matches)
        assertTrue(LocalEventIntent.parse("ice cream class").match(event("Gelato workshop")).matches)
        assertFalse(LocalEventIntent.parse("ice cream class").match(event("Class for ice sculptors with cream teas")).matches)
        assertTrue(LocalEventIntent.parse("\"James's workshop\"").match(event("James's workshop")).matches)
        assertFalse(LocalEventIntent.parse("\"James's workshop\"").match(event("James workshop")).matches)
    }
    @Test fun readerLanguageMatchesBroaderFamilyNatureWalkWithoutInventingAge() {
        val intent=LocalEventIntent.parse("something outdoors for toddlers this weekend")
        assertTrue(intent.family);assertEquals(LocalEventWindow.WEEKEND,intent.window)
        val result=intent.match(event("Children’s nature walk"))
        assertTrue(result.matches);assertEquals(listOf("Age range not stated"),result.unknowns)
        assertFalse(intent.match(event("Children’s nature walk","Ages 8–12")).matches)
        assertFalse(intent.match(event("Children’s nature walk","8-12")).matches)
        assertFalse(intent.match(event("Family garden walk","18+")).matches)
        assertFalse(intent.match(event("Family garden walk",description="Adults-only event")).matches)
        assertFalse(intent.match(event("Tax accounting seminar")).matches)
    }
    @Test fun explicitConstraintsAndExclusionsAreNotExpandedAway() {
        val intent=LocalEventIntent.parse("free music without concerts")
        assertFalse(intent.match(event("Free concert",price="Free")).matches)
        assertFalse(LocalEventIntent.parse("free workshop").match(event("Workshop",price="Unknown")).matches)
        assertTrue(LocalEventIntent.parse("free workshop").match(event("Workshop",price="Free")).matches)
        assertFalse(LocalEventIntent.parse("free workshop").match(event("Workshop",description="Free parking and refreshments; admission $20")).matches)
        assertTrue(LocalEventIntent.parse("free workshop").match(event("Workshop",description="Free admission")).matches)
        assertFalse(LocalEventIntent.parse("outdoors for kids").match(event("Children’s indoor play")).matches)
        assertTrue(LocalEventIntent.parse("outdoors for kids").match(event("Family craft afternoon")).unknowns.contains("Outdoor setting not confirmed"))
    }
    @Test fun ProperNamesAndUnrelatedTopicsStayPrecise() {
        assertFalse(LocalDiscoveryFilter.matches("Acorn Diner","Burger King"))
        assertFalse(LocalEventIntent.parse("nature walk").match(event("Children’s software workshop")).matches)
        assertTrue(LocalEventIntent.parse("nature walk").match(event("Wildlife hike")).matches)
    }
    @Test fun ClockRangesAreNotAgesAndRoutingRecognizesToddlerQueries() {
        assertNull(LocalEventIntent.ageRange("Join us 5-8 PM"))
        assertEquals(5..8,LocalEventIntent.ageRange("Ages 5-8"))
        val area=LocalArea("fl","Sampleton","Sampleton, Florida, US",LocalPoint(28.608588,-80.799445),25,"America/New_York",countryCode="US")
        val query=LocalDiscoveryQuery(area,"something outdoors for toddlers",LocalSearchMode.EVENTS)
        assertTrue(LocalOpportunityRouting.seeds(query).any {it.url.contains("fun4spacecoastkids")})
    }
    @Test fun everydayWordingAndVendorCountsDoNotBecomeRestrictions() {
        val intent=LocalEventIntent.parse("fun things to do outside with my toddler")
        assertTrue(intent.topics.isEmpty());assertTrue(intent.outdoors)
        assertTrue(intent.match(event("Family garden festival",description="18+ vendors with crafts and food")).matches)
        assertFalse(intent.match(event("Family garden festival",description="18+ admission only")).matches)
    }

}
