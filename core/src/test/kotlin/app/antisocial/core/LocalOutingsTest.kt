/* anti social, GPL-3.0-or-later */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test
import java.time.Instant
import kotlin.test.*

class LocalOutingsTest {
    private val area=LocalArea("test","Testville","Testville, United States",LocalPoint(39.7,-104.9),15,"America/Denver",countryCode="US")
    private val query=LocalDiscoveryQuery(area,mode=LocalSearchMode.EVENTS)
    private val now=Instant.parse("2026-12-16T23:30:00Z").toEpochMilli() // 16:30 local
    private val root="https://test.librarycalendar.com/events/upcoming"
    private val branch="""<div class="lc-branch-select__branch" data-branch="1">
        <div class="address"><span class="address-line1">1 Test St</span><span class="locality">Testville</span></div></div>"""
    private val single="""<div class="lc-branch-select__wrapper--single"><span class="field--name-name">East Library</span></div>"""+branch
    private fun listing(id:Int=1,title:String="Open studio",location:String="East Library",time:String="4:00pm–6:00pm")="""
        <div class="lc-event--upcoming"><article class="event-card node--type-lc-event">
        <a class="lc-event__link" href="/event/studio-$id" aria-label="View Details - $title on Wednesday, December 16, 2026 @ 4:00pm">$title</a>
        <div class="lc-event-info-item--time">$time</div>
        <div class="lc-event__branch">Library Branch: $location</div><div class="lc-event__room">Room: Atrium</div>
        <div class="lc-event__age-groups">Age Group: Adults</div>
        <div class="field--name-body">Meet the artists.</div></article></div>"""
    private fun read(body:String)=LocalCommunityPages.events(body,root,now,area)
    private val event=LocalEvent("e","Concert",LocalEventTime("2026-12-16T16:00"),LocalEventTime("2026-12-16T18:00"),point=area.point)

    @Test fun publicProgramsUseOnlyTheNamedBranch() {
        val menu="""<select name="lc-branch-selector"><option value="1">East Library</option><option value="2">West Library</option></select>"""
        val branches=branch+branch.replace("\"1\"","\"2\"").replace("1 Test","88 Other")
        val body=listing()+listing(2,location="West Library")+listing(3,location="Unlisted")+
            listing(4,"Online book club")+listing(5,"Off-site workshop")+listing(6,time="TBA")+listing(7).replace("/event/","/reserve/")
        val results=read(menu+branches+body)
        assertEquals(listOf("1 Test St, Testville","88 Other St, Testville"),results.map {it.address})
        val first=results.first()
        assertEquals("2026-12-16T18:00",first.end?.value)
        assertEquals("East Library · Atrium",first.venue)
        assertEquals("Adults",first.age)
        assertTrue(first.urls.single().endsWith("/event/studio-1"))
        assertTrue(first.evidence.any {it.field=="address"&&it.sourceUrl==root})
        assertTrue(read(menu.replace("West","East")+branches+listing()).isEmpty())
    }

    @Test fun reservationsClosuresAndWaitlistsAreNotInvitations() {
        val details="""<span class="lc-event__key--cancelled">Cancelled</span>
            <span class="lc-event__registration-icon">Registration Required</span>
            <span class="lc-registration-label">Waitlist</span>"""
        val program=read(single+listing().replace("</article>",details+"</article>")+
            listing(2).replace("node--type-lc-event","node--type-lc-reservation")+
            listing(3).replace("node--type-lc-event","node--type-lc-closing")).single()
        assertEquals("cancelled",program.status)
        assertTrue(program.description.startsWith("Registration waitlist"))
    }

    @Test fun customSessionLinksAndMultiDayTimesRemainDistinct() {
        val found=read(single+listing(time="12/16/2026 @ 4:00pm–12/18/2026 @ 3:00pm")+
            listing(2).replace("/event/studio-2","/open-studio/1")+
            listing(3).replace("/event/studio-3","https://other.example/open-studio/2"))
        assertEquals(2,found.size)
        assertEquals("2026-12-18T15:00",found.first().end?.value)
        assertTrue(found.last().urls.single().endsWith("/open-studio/1"))
    }

    @Test fun singleBranchAndMultiDayPrograms() {
        val e=read(single+listing(time="All Day 12/16–1/3")).single()
        assertEquals("2027-01-03",e.end?.value)
        assertTrue(e.start.allDay)
        assertEquals(Instant.parse("2027-01-04T00:00:00Z").toEpochMilli(),LocalEventTiming.calendar(e,area)?.end)
        assertFalse(LocalEventTiming.tonight(e,area,now))
        assertTrue(LocalEventTiming.stopped(read(single+listing(title="Canceled - class")).single()))
    }

    @Test fun useDeclaredPublicCalendarsOnly() {
        val embed="https://calendar.google.com/calendar/embed?src=examples123%40group.calendar.google.com"
        val found=LocalOpportunityRouting.sources("""
            <iframe src="$embed"></iframe>
            <iframe src="${embed.replace("calendar.google.com/","other.example/")}"></iframe>
            <iframe src="https://calendar.google.com/calendar/embed?src=person%40example.org"></iframe>
            <iframe src="https://test.librarycalendar.com/events/month"></iframe>""","https://arts.example/events",query,now)
        assertEquals(setOf("https://calendar.google.com/calendar/ical/examples123%40group.calendar.google.com/public/basic.ics",root),found.map {it.url}.toSet())
        assertNull(LocalLibraryCalendar.upcoming("https://test.librarycalendar.com.evil.example/"))
        assertNull(LocalLibraryCalendar.upcoming("https://test.librarycalendar.com/events/month?branch=1"))
        val intent=LocalEventIntent.parse("")
        fun score(url:String)=LocalOpportunityRouting.priority(LocalPublisherSource(url),intent,null,false,null)
        assertTrue(score(root)<score("https://shop.example/"))
    }

    @Test fun scopedWordPressCalendarUsesChosenWindowAndRetainsPage() {
        val source=LocalPublisherSource("https://arts.example/wp-json/tribe/events/v1/events?category=3&page=2",LocalSourceKind.TRIBE)
        val request=LocalCalendarPlatforms.request(source,query).toHttpUrl()
        assertEquals("2",request.queryParameter("page"))
        assertEquals("3",request.queryParameter("category"))
        assertEquals("30",request.queryParameter("per_page"))
        assertEquals("${query.dates().first} 00:00:00",request.queryParameter("start_date"))
        val json="""{"events":[{"title":"Show","start_date":"2026-12-16 18:00:00","venue":{"city":"Testville"}}],"total_pages":3,"next_rest_url":"https://other.example/news"}"""
        val first=request.newBuilder().setQueryParameter("page","1").build().toString()
        val next=LocalStructuredData.tribe(json,first,now,area).sources.single {it.kind==LocalSourceKind.TRIBE}
        assertEquals(request,LocalCalendarPlatforms.request(next,query).toHttpUrl())
        assertTrue(LocalStructuredData.tribe(json,request.toString(),now,area).sources.none {it.kind==LocalSourceKind.TRIBE})
        assertTrue(LocalStructuredData.tribe("""{"events":[]}""",first,now,area).validEmpty)
        assertNotEquals(LocalCalendarPlatforms.window(source,query),LocalCalendarPlatforms.window(source,query.copy(window=LocalEventWindow.TOMORROW)))
    }

    @Test fun eveningIsLocalAndDoesNotRequireTheWordTonight() {
        val intent=LocalEventIntent.parse("music tonight")
        assertEquals(LocalEventWindow.TONIGHT,intent.window)
        assertEquals("music",intent.discoveryText)
        assertNull(LocalEventIntent.parse("\"tonight\"").window)
        assertEquals(LocalEventWindow.TOMORROW,LocalEventIntent.parse("free workshops tomorrow").window)
        val evening=query.copy(window=LocalEventWindow.TONIGHT)
        assertTrue(LocalDiscoveryFilter.event(evening,event,now))
        assertFalse(LocalDiscoveryFilter.event(evening,event.copy(end=null),now))
        assertFalse(LocalDiscoveryFilter.event(evening,event.copy(end=LocalEventTime("2026-12-16T17:00")),now))
        val late=event.copy(start=LocalEventTime("2026-12-17T03:00:00Z"),end=null)
        assertTrue(LocalDiscoveryFilter.event(evening,late,now))
        assertFalse(LocalDiscoveryFilter.event(query.copy(window=LocalEventWindow.TOMORROW),late,now))
        assertFalse(LocalDiscoveryFilter.event(query,event,now+90*60_000))
        assertTrue(LocalDiscoveryFilter.event(query,event.copy(end=null),now+90*60_000))
    }

    @Test fun calendarTimesNeverInventASlot() {
        assertEquals(Instant.parse("2026-12-16T23:00:00Z").toEpochMilli(),LocalEventTiming.calendar(event,area)?.start)
        assertNull(LocalEventTiming.calendar(event,null))
        assertNull(LocalEventTiming.calendar(event.copy(status="cancelled"),area))
        assertNull(LocalEventTiming.calendar(event.copy(status="postponed"),area))
        assertNull(LocalEventTiming.instant(LocalEventTime("2026-03-08T02:30"),area))
        assertNull(LocalEventTiming.instant(LocalEventTime("2026-11-01T01:30"),area))
        assertNotNull(LocalEventTiming.instant(LocalEventTime("2026-11-01T01:30-06:00"),area))
    }
}
