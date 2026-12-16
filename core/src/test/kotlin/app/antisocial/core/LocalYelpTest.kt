/* anti social, GPL-3.0-or-later. Synthetic, branch-scoped public documents. */
package app.antisocial.core

import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.Instant
import kotlin.test.*

class LocalYelpTest {
    private val at=Instant.parse("2030-01-02T14:00:00Z").toEpochMilli()
    private val area=LocalArea("fixture","Sampleton","Sampleton, California, United States",LocalPoint(37.0,-120.0),countryCode="US")
    private val owner=LocalBusiness("fixture-id","Twine Coffee","Cafe",address="18 Main Street, Sampleton, CA",locality="Sampleton",point=area.point,sourceIds=listOf("a"))
    private val alias="twine-coffee-sampleton"
    private val business=LocalYelp.listing(alias)
    private val menu=LocalYelp.menu(alias)
    private val partner="https://local.yahoo.com/info-1234-twine-coffee-sampleton/"
    private val photo="https://s3-media0.fl.yelpcdn.com/bphoto/fixture_001"
    private val search=LocalYelp.query(owner,area)!!
    private val hours=(0..6).joinToString(",") {day->
        val start=day*1440+540
        """{"regularHoursRaw":[[$start,${start+480}]]}"""
    }
    private fun page(tab:String="menu",address:String="18 Main St",city:String="Sampleton",state:String="CA")=
        """<html><script data-apollo-state="one" type="application/json"><!--{
          "ROOT_QUERY":{"businessByEncidOrAlias({})":{"__ref":"Business:unit01"}},
          "Business:unit01":{"encid":"unit01","alias":"$alias","name":"Twine Coffee","rating":4.3,"reviewCount":182,
            "location":{"__ref":"BusinessLocation:unit01"},"primaryPhoto":{"__ref":"BusinessPhoto:fixture_001"},
            "operationHours":{"timezone":"America/Los_Angeles","regularHoursMergedWithSpecialHoursForCurrentWeek":[$hours]},
            "activePhotosConnection({\"first\":30,\"tab\":\"$tab\"})":{"edges":[
                {"node":{"__ref":"BusinessPhoto:fixture_001"}},{"node":{"__ref":"BusinessPhoto:fixture_001"}},
                {"node":{"__ref":"BusinessPhoto:unrelated"}}]}},
          "BusinessLocation:unit01":{"address":{"city":"$city","addressLine1":"$address","regionCode":"$state"}},
          "BusinessPhoto:fixture_001":{"__typename":"BusinessPhoto","encid":"fixture_001","business":{"__ref":"Business:unit01"},
            "photoUrl":{"large":"$photo/o.jpg","small":"$photo/258s.jpg"},"caption":"Chalkboard",
            "createdAt":{"utcDateTime":"2029-11-08T12:00:00Z"}},
          "BusinessPhoto:unrelated":{"__typename":"BusinessPhoto","encid":"unrelated","business":{"__ref":"Business:other"},
            "photoUrl":{"large":"https://s3-media0.fl.yelpcdn.com/bphoto/unrelated/o.jpg","small":"https://s3-media0.fl.yelpcdn.com/bphoto/unrelated/258s.jpg"}}
        }--></script></html>"""
    private val organic="""<script type="application/ld+json">{"@type":"SearchResultsPage","mainEntity":{"itemListElement":[{"item":{"url":"$business"}}]}}</script>"""
    private val yahoo="""<script type="application/ld+json">{"@type":"Restaurant","@id":"$partner","name":"Twine Coffee",
        "address":{"streetAddress":"18 Main St","addressLocality":"Sampleton","addressRegion":"CA"},
        "openingHoursSpecification":[{"dayOfWeek":"Monday","opens":"9:00 am","closes":"6:00 pm"}],
        "review":{"author":{"name":"yelp"},"reviewRating":{"ratingValue":"4.1","bestRating":"5"}}}</script>
        <a href="$business?utm_source=yahoo">Yelp</a><a href="$menu">Menu</a>""".replace("$business?","https://www.yelp.com/biz/unit01?")
    private val menuDoc="""<link rel="canonical" href="$menu/main"><script type="application/ld+json">
        {"@type":"Menu","name":"Twine Coffee Menu","hasMenuSection":[{"name":"Coffee","hasMenuItem":[
        {"@type":"MenuItem","name":"Flat white","url":"$menu/item/flat-white","offers":{"price":"4.50","priceCurrency":"USD"}}]}]}</script>"""
    private fun raw(url:String,body:String)=Payload(body,url,"text/html",200)
    private fun read(url:String,body:String,b:LocalBusiness?=owner)=LocalYelp.read(url,raw(url,body),area,b,at)

    @Test fun partnerSeparatesDirectoryHoursFromAttributedRating() {
        val parsed=assertNotNull(read(partner,yahoo))
        assertEquals(4.1,parsed.yelp?.rating)
        assertEquals(alias,parsed.yelp?.alias)
        assertContains(parsed.hours,"Monday")
        assertTrue(parsed.evidence.all {it.kind==LocalEvidenceKind.DIRECTORY})
        assertTrue(parsed.websites.isEmpty())
        assertNull(read(partner,yahoo.replace("18 Main","46 Main")))
        assertNull(read(partner,yahoo.replace("\"yelp\"","\"other\"")))
        val hours="Mo-Fr 10:00-16:00"
        val confirmed=owner.copy(hours=hours,evidence=listOf(LocalDiscoveryIdentity.evidence("hours",hours,"https://fixture.invalid/",1,LocalEvidenceKind.PUBLISHER)))
        assertEquals(hours,LocalDiscoveryMerge.business(confirmed,parsed).hours)
    }

    @Test fun galleryNeverConfusesBranchesPhotoOwnersOrTabs() {
        val url=LocalYelp.gallery(alias,"menu")
        val entry=assertNotNull(read(url,page()))
        val record=assertNotNull(entry.yelp)
        assertTrue(LocalYelp.valid(record))
        val image=record.photos.single()
        assertEquals("menu",image.category)
        assertEquals("2029-11-08",image.date)
        assertEquals("Chalkboard",image.caption)
        assertEquals("$photo/o.jpg",image.url)
        assertNull(read(url,page("outside")))
        assertNull(read(url,page(address="99 Main Street")))
        assertNull(read(url,page(city="East Sampleton")))
        assertNull(read(url,page(state="WA")))
        assertNull(read(url,page(address="18 Main St Suite 2"),owner.copy(address="18 Main Street Suite 3")))
        assertNull(read(url,page().replace("yelpcdn.com","yelpcdn.com.invalid")))
        assertNull(read(url,page().replace(alias,"other-site")))
        assertNull(read(url,"<h1>Sign in</h1>"))
        assertNull(LocalYelp.read(url,raw(url,page()).copy(status=403),area,owner,at))
        assertNull(LocalYelp.read(url,raw("https://other.invalid/",page()),area,owner,at))
        val outside=assertNotNull(read(LocalYelp.gallery(alias,"outside"),page("outside")))
        assertEquals(1,LocalDiscoveryMerge.business(entry,outside).yelp?.photos?.size)
        assertFalse(LocalYelp.valid(record.copy(photos=listOf(image,image))))
        assertFalse(LocalYelp.valid(record.copy(photos=listOf(image.copy(url="http://localhost/x")))))
    }

    @Test fun searchRequiresOrganicLocationAndDoesNotExportTheQueryOrWeeklyHoursAsPermanent() {
        val doc=page().replace("\"","&quot;")+organic
        val place=assertNotNull(read(search,doc))
        val y=assertNotNull(place.yelp)
        assertEquals(182,y.reviews)
        assertEquals(4.3,y.rating)
        assertEquals(business,y.source)
        assertTrue(place.evidence.none {it.sourceUrl.contains("find_loc")})
        assertTrue(place.hours.isBlank())
        assertContains(y.weekHours,"Mon 09:00–17:00")
        assertEquals(Instant.parse("2030-01-07T08:00:00Z").toEpochMilli(),y.weekEnd)
        assertNull(read(search,page()))
        assertNull(read(search,doc,null))
        assertNull(read(search,doc.replace("18 Main","91 Main")))
        assertNull(read(search,doc.replace(organic,organic.replace(alias,"other"))))
    }

    @Test fun menusUseConfirmedSlugsAndJoinEquivalentEditionsOnly() {
        val b=assertNotNull(read(search,page()+organic))
        fun read(doc:String,place:LocalBusiness=b)=LocalYelp.readMenu(raw(menu,doc),place,area,at)
        assertNull(read(menuDoc,owner))
        assertNull(read(menuDoc.replace("$menu/main","$menu-other/main")))
        assertNull(read(menuDoc.replace("$menu/item","$menu-other/item")))
        val m=assertNotNull(read(menuDoc)).menus!!.single()
        assertEquals("4.50",m.items.single().prices.single().amount)
        assertEquals(owner.address,m.location)
        val own=m.copy(sourceUrl="https://fixture.invalid/menu",title="Menu",checkedAt=at-1)
        val representative=LocalMenus.merge(listOf(m,own)).single()
        assertEquals(own.sourceUrl,representative.sourceUrl)
        assertEquals(listOf(menu),representative.otherSources)
        assertEquals(2,LocalMenus.merge(listOf(own,m.copy(channel="Delivery"))).size)
        assertEquals(2,LocalMenus.merge(listOf(own,read(menuDoc.replace("4.50","5.99"))!!.menus!!.single())).size)
    }

    @Test fun routerTriesAlternativesStreamsAndStaysInsideBudget()=runBlocking {
        val direct=LocalYelp.gallery(alias)
        val calls=mutableListOf<String>()
        val shown=mutableListOf<String>()
        LocalYelpRoutes.enrich(owner,area,true,{listOf(LocalWebHit(business,"untrusted"),LocalWebHit(partner,"other"))},
            {url,b->
                calls+=url
                when(url){
                    partner->null
                    direct->read(url,page().replace("operationHours","absent"),b)
                    LocalYelp.gallery(alias,"menu")->read(url,page("menu"),b)
                    LocalYelp.gallery(alias,"outside")->read(url,page("outside"),b)
                    menu->LocalYelp.readMenu(raw(menu,menuDoc),b,area,at)
                    else->null
                }
            },{shown+=it.yelp?.source ?: "menu";assertEquals(calls.size-1,shown.size)})
        assertEquals(listOf(partner,direct,LocalYelp.gallery(alias,"menu"),menu,LocalYelp.gallery(alias,"outside")),calls)
        assertEquals(4,shown.size)
        calls.clear()
        LocalYelpRoutes.enrich(owner.copy(websites=listOf(business)),area,false,{listOf(LocalWebHit(business,""),LocalWebHit(partner,""))},
            {url,_->calls+=url;read(url,yahoo)},{assertEquals(partner,it.yelp?.source)})
        assertEquals(listOf(partner),calls)
        assertNull(LocalYelpRoutes.resolve("https://www.yelp.com/search?find_loc=elsewhere",owner,area))
        assertNull(LocalYelpRoutes.resolve("https://www.yelp.com/biz/x/claim",owner,area))
        assertNull(LocalYelpRoutes.resolve(business,owner,area.copy(countryCode="DE")))
        assertEquals(direct,LocalYelpRoutes.resolve("$business?utm_source=foo",owner,area))
    }
    @Test fun galleriesFollowAnExactPublicIdAcrossCanonicalPaths() {
        val id="-unit01"
        val slugUrl=LocalYelp.gallery(alias,"menu")
        val keyUrl=LocalYelp.gallery(id,"menu")
        val partnerPage=yahoo.replace("/unit01?utm", "/$id?utm_campaign=search_listing&utm")+
            """<a href="$business?utm_source=yahoo&amp;utm_campaign=action_link_order_food">Order</a>"""
        val linked=assertNotNull(read(partner,partnerPage))
        assertEquals(id,linked.yelp?.businessKey)
        val body=page().replace("unit01",id)
        val record=assertNotNull(LocalYelp.read(keyUrl,raw(slugUrl,body),area,linked,at))
        assertEquals(alias,record.yelp?.alias)
        assertTrue(LocalYelp.valid(record.yelp!!))
        assertEquals(1,record.yelp?.photos?.size)
        assertNull(LocalYelp.read(keyUrl,raw(slugUrl,page()),area,linked,at))
        assertNull(LocalYelp.read(keyUrl,raw(slugUrl,body.replace("18 Main","25 Main")),area,linked,at))
        assertNull(LocalYelp.read(keyUrl,raw(slugUrl.replace("tab=menu","tab=outside"),body),area,linked,at))
        assertNull(LocalYelp.read(keyUrl,raw(slugUrl,body),area,null,at))
    }

    @Test fun aNumberedAliasRequiresRootProofAndAMatchingBranch() {
        val request=LocalYelp.gallery(alias,"menu")
        val body=page().replace(alias,"$alias-3").replace("businessByEncidOrAlias({})",
            """businessByEncidOrAlias({\"encidOrAlias\":\"$alias\"})""")
        val result=assertNotNull(read(request,body))
        assertEquals("$alias-3",result.yelp?.alias)
        assertEquals(request,result.yelp?.photos?.single()?.source)
        assertTrue(LocalYelp.valid(result.yelp!!))
        assertNull(read(request,body,null))
        assertNull(read(request,body.replace("$alias-3","unrelated-3")))
        assertNull(read(request,body.replace("18 Main","48 Main")))
        assertNull(read(request,body.replace("encidOrAlias","unrelated")))
    }

    @Test fun verificationRedirectPausesOnlyItsTransportAndExpires() {
        val routes=LocalYelpRoutes.Availability()
        routes.check(false,at,LocalYelp.gallery(alias))
        routes.check(false,at,"https://example.invalid/visit_captcha")
        val wall=assertFailsWith<SourceFailure> {routes.check(false,at,"https://www.yelp.com/visit_captcha?return_url=test")}
        assertEquals(HealthStatus.CHALLENGE,wall.status)
        routes.check(true,at+1000)
        assertEquals(1000L,assertFailsWith<SourceFailure> {routes.check(false,at+299000)}.retryAfterMs)
        routes.check(false,at+300000)
    }

    @Test fun addressWordsAreNotSuiteNumbersButRealUnitsRemainDistinct() {
        fun unit(address:String)=LocalBusinessIdentity.prepare(owner.copy(address=address)).unit
        assertNull(unit("18 Stevens St, Sampleton, United States"))
        assertNull(unit("18 Unity St, Sampleton, United States"))
        assertNull(unit("18 UNITY ST, SAMPLETON, UNITED STATES"))
        assertEquals("B",unit("18 Main St, SteB, Sampleton"))
        assertEquals("26",unit("18 Main St, Unit26, Sampleton"))
        assertEquals("2A",unit("18 Main St, Suite 2A, Sampleton"))
        assertEquals("7",unit("18 Main St #7, Sampleton"))
        val left=owner.copy(address="18 Main St, Unit 4, Sampleton, United States")
        assertFalse(LocalYelp.matches(left,owner.copy(address="18 Main St, Ste 5, Sampleton"),area))
    }

    @Test fun longerNamesRequireAnExplicitGalleryMappingAndTheSameStreet() {
        val place=owner.copy(name="Twine Garden Center",address=owner.address+", United States")
        val short="twine-garden-center-sampleton"
        val full="twine-gardening-supply-center-sampleton"
        val url=LocalYelp.gallery(short,"menu")
        val body=page().replace(alias,full).replace("Twine Coffee","Twine Gardening Supply Center")
            .replace("businessByEncidOrAlias({})","""businessByEncidOrAlias({\"encidOrAlias\":\"$short\"})""")
        val linked=assertNotNull(read(url,body,place))
        val result=assertNotNull(linked.yelp)
        assertTrue(LocalYelp.valid(result))
        assertEquals(full,result.alias)
        assertEquals(url,result.photos.single().source)
        assertEquals(place.name,linked.name)
        assertNull(read(url,body.replace(short,"different"),place))
        assertNull(read(url,body.replace("18 Main","38 Main"),place))
        assertNull(read(url,body.replace("18 Main","18 Lake"),place))
        assertNull(read(url,body.replace("Gardening Supply","Furniture"),place))
        assertNull(read(LocalYelp.gallery(full,"menu"),body,place))
        assertNull(read(url,body,null))
    }

    @Test fun anEmptyIndexOrBadFirstAliasCannotSuppressTheGallery()=runBlocking {
        assertEquals(alias,LocalYelpRoutes.galleryHint(owner))
        assertNull(LocalYelpRoutes.galleryHint(owner.copy(locality="")))
        assertContains(LocalYelpRoutes.partnerQuery(owner,area),"18 main st")
        for(hits in listOf(emptyList(),listOf(LocalWebHit(LocalYelp.listing("other"),"Other")))) {
            val requested=mutableListOf<String>()
            val shown=mutableListOf<LocalBusiness>()
            LocalYelpRoutes.enrich(owner,area,true,{hits},{url,b->
                requested+=url
                if(url==LocalYelp.gallery(alias))read(url,page(),b)else null
            },{shown+=it})
            assertEquals(alias,shown.single().yelp?.alias)
            assertTrue(requested.size<=LocalYelpRoutes.LIMIT)
            assertEquals(requested.distinct(),requested)
        }
    }

}
