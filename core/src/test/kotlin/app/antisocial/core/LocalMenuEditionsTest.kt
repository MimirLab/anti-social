package app.antisocial.core

import org.junit.Test
import kotlin.test.*

class LocalMenuEditionsTest {
    private val cafe=LocalBusiness("fixture","Crescent Cafe","Cafe",address="17 Example Lane")
    private val tea=LocalMenuItem("Iced Tea","Drinks","Mint",listOf(LocalMenuPrice("3.00","USD","Large")))
    private val soup=LocalMenuItem("Lentil soup","Lunch",prices=listOf(LocalMenuPrice("6","USD")),allergens=listOf("celery"))
    private fun menu(path:String="main",items:List<LocalMenuItem> = listOf(tea,soup),at:Long=10)=
        LocalMenu("https://cafe.test/$path","Menu",location=cafe.address,checkedAt=at,items=items,fingerprint="a".repeat(64))

    @Test fun mirrorsAreComparedBeforeTheMenuLimitAndOriginalsRemainReachable() {
        val full=menu(at=60)
        val reordered=menu("online",listOf(soup,tea.copy(name="ICED  TEA",prices=listOf(LocalMenuPrice("3,0","USD","large")))),50)
            .copy(title="Online menu",sourceUrl="https://other.test/catalog")
        val extras=listOf(reordered,menu("version-two",at=40),menu("version-three",at=30))
        val catering=menu("catering").copy(channel="Catering")
        val merged=LocalMenus.merge(extras+full+catering)
        assertEquals(listOf("Published menu","Catering"),merged.map {it.channel})
        assertEquals(listOf(tea,soup),merged.first().items)
        assertEquals(extras.map {it.sourceUrl}.toSet(),merged.first().otherSources.orEmpty().toSet())
        assertTrue(merged.all(LocalMenus::valid))
        assertEquals(merged,LocalMenus.merge(merged+merged))
    }

    @Test fun allPublishedDetailsMustBeCoveredBeforeAnExcerptDisappears() {
        val full=menu()
        val excerpt=menu("teaser",listOf(soup.copy(section="",allergens=emptyList()))).copy(title="Menu highlights",partial=true)
        val merged=LocalMenus.merge(listOf(excerpt,full)).single()
        assertEquals(full.items,merged.items)
        assertEquals(listOf(excerpt.sourceUrl),merged.otherSources)
        for(change in listOf(
            soup.copy(description="Contains sesame"),soup.copy(allergens=listOf("wheat")),
            soup.copy(dietary=listOf("Vegan")),soup.copy(options=listOf("Bread")),
            soup.copy(availability="Unavailable"),soup.copy(section="Dinner"),
            soup.copy(prices=listOf(LocalMenuPrice("7","USD"))),
            soup.copy(prices=listOf(LocalMenuPrice("6","CAD"))),
            soup.copy(prices=listOf(LocalMenuPrice("6","USD","Cup"))))) {
            assertEquals(2,LocalMenus.merge(listOf(excerpt.copy(items=listOf(change)),full)).size,change.toString())
        }
    }

    @Test fun repeatedItemsAndFeaturedShelvesDoNotCrowdTheReader() {
        val small=tea.copy(prices=listOf(LocalMenuPrice("2","USD","Small")))
        val dinner=soup.copy(section="Dinner")
        val raw=menu(items=listOf(soup.copy(section="Popular items"),soup,tea,small,dinner,tea.copy(name="iced tea")))
        val result=LocalMenuEditions.collect(listOf(raw)).single()
        assertEquals(listOf(soup,tea,small,dinner),result.items)
        assertEquals(6,raw.items.size)
    }

    @Test fun mealsPricesLocationsAndChannelsStaySeparateEvenWithSharedTitles() {
        val full=menu()
        for(other in listOf(menu("online").copy(channel="Pickup"),menu("online").copy(channel="Delivery"),
            menu("online").copy(location="Location prices unconfirmed"),menu("online").copy(location="18 Example Lane"),
            menu("online").copy(channel="Specials"),menu(items=listOf(tea,soup.copy(availability="Unavailable"))))) {
            assertEquals(2,LocalMenus.merge(listOf(full,other)).size)
        }
        assertEquals(2,LocalMenus.merge(listOf(full.copy(title="Lunch menu"),full.copy(title="Dinner"))).size)
        assertEquals(2,LocalMenus.merge(listOf(menu("lunch.pdf"),menu("dinner.pdf"))).size)
        assertEquals(2,LocalMenus.merge(listOf(menu("menu?lid=11"),menu("menu?lid=12"))).size)
        assertEquals(3,LocalMenus.merge(listOf(full,menu("menu?lid=11"),menu("menu?lid=12"))).size)
        assertEquals(2,LocalMenus.merge(listOf(menu("menu?channel=delivery"),menu("pickup/menu"))).size)
        assertEquals(2,LocalMenus.merge(listOf(menu(items=listOf(tea)),menu(items=listOf(soup)))).size)
    }

    @Test fun aChangedPageCannotBringBackRemovedDishesFromAnOlderSnapshot() {
        val original=menu()
        val changed=menu(items=listOf(tea),at=12)
        assertEquals(listOf(tea),LocalMenus.merge(listOf(changed,original)).single().items)
        assertEquals(listOf(tea),LocalMenus.merge(listOf(changed,menu("main?utm_medium=feed"))).single().items)
        val freshMirror=menu("mirror",at=13)
        val refreshed=LocalMenus.merge(listOf(changed,original,freshMirror))
        assertEquals(2,refreshed.size)
        assertEquals(listOf(tea),refreshed.single {it.sourceUrl==changed.sourceUrl}.items)
    }

    @Test fun pdfMirrorsPreserveRowBoundariesAndConflictingPrices() {
        val a=menu("a.pdf",emptyList()).copy(text="Tea   3.50\nSoup 6.00")
        val b=menu("b.pdf",emptyList()).copy(text="TEA 3.50\n\nSoup 6.00")
        assertEquals(a.text,LocalMenus.merge(listOf(a,b)).single().text)
        assertEquals(2,LocalMenus.merge(listOf(a,b.copy(text="Tea 3.50 Soup 6.00"))).size)
        assertEquals(2,LocalMenus.merge(listOf(a,b.copy(text="Tea 3.50\nSoup 6.50"))).size)
    }

    @Test fun duplicateLinksDoNotSpendAllTheRouteSlotsOrEraseASecondLocation() {
        val url="https://cafe.test/menu?lid=17"
        val alternatives=(1..9).map {"$url&utm_campaign=promo$it"}+"https://cafe.test/menu?lid=18"
        val business=cafe.copy(evidence=alternatives.map {LocalDiscoveryIdentity.evidence("menu",it,"https://cafe.test/",10,LocalEvidenceKind.PUBLISHER)})
        val routes=LocalMenuRouting.known(business)
        assertEquals(listOf(alternatives.first(),alternatives.last()),routes.map {it.url})
        assertEquals(LocalMenuEditions.linkKey(url),LocalMenuEditions.linkKey("$url&fbclid=a#section"))
        assertNotEquals(LocalMenuEditions.linkKey(url),LocalMenuEditions.linkKey("$url&channel=delivery"))
        assertNotEquals(LocalMenuEditions.linkKey("https://menumigo.com/r/test?lid=1"),LocalMenuEditions.linkKey("https://menumigo.com/r/test?lid=2"))
        assertFalse(LocalMenus.valid(menu().copy(otherSources=listOf("javascript:bad"))))
    }
}
