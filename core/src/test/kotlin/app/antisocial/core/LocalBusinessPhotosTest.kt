/* anti social, GPL-3.0-or-later. Synthetic publishers only. */
package app.antisocial.core

import org.junit.Test
import kotlin.test.*

class LocalBusinessPhotosTest {
    private val site="https://copperbean.example/"
    private val shop=LocalBusiness("fixture","Copper Bean","Cafe",address="80 River Street, Sampleton",
        locality="Sampleton",websites=listOf(site),checkedAt=1)
    private val markup="""
        <meta property="og:image" content="/roast.jpg">
        <address>80 River St, Sampleton</address>
        <img alt="Entrance on River" data-src="/door.jpg" src="placeholder.png">
        <img alt="Entrance on River" src="/door-300x200.jpg">
        <img alt="Lunch menu" src="https://example.cloudfront.net/menu.jpg">
        <img src="/roast.jpg?w=600">
    """.trimIndent()
    private fun read(body:String,url:String=site,b:LocalBusiness=shop)=
        LocalStructuredData.html(body,url,100,null,b).businesses.firstOrNull {it.id==b.id}?.websitePhotos.orEmpty()

    @Test fun upgradeRechecksSuccessfulLegacyReadsOnceAndRespectsBackoff() {
        val old=com.google.gson.Gson().fromJson("""{"checkedAt":100,"nextAt":900}""",LocalRouteYield::class.java)
        assertTrue(old.needsPhotoCheck(shop.id))
        assertFalse(LocalBusinessEnrichment.failed(old,200).needsPhotoCheck(shop.id))
        val read=LocalBusinessEnrichment.observe(old,LocalExtraction(),5,200,photoOwner=shop.id)
        assertFalse(read.needsPhotoCheck(shop.id))
        assertTrue(read.needsPhotoCheck("other"))
        val second=LocalBusinessEnrichment.observe(read,LocalExtraction(),5,300,photoOwner="other")
        assertFalse(second.needsPhotoCheck(shop.id))
        assertFalse(second.needsPhotoCheck("other"))
    }

    @Test fun businessWebsiteIsAnIndependentGalleryWithBranchScopedPictures() {
        val photos=read(markup)
        assertEquals(listOf("outside","menu","all"),photos.map {it.category})
        assertEquals(site+"door.jpg",photos.first().url)
        assertTrue(photos.all {it.source==site&&LocalBusinessPhotos.attribution(it)=="copperbean.example"})
        assertTrue(LocalBusinessPhotos.valid(photos))
        val result=LocalDiscoveryMerge.business(shop,shop.copy(websitePhotos=photos))
        assertEquals(photos,LocalBusinessPhotos.visible(result,false))
        val yelp=LocalYelp.gallery("fixture")
        val p=LocalBusinessPhoto("https://s3-media1.fl.yelpcdn.com/bphoto/fixture_001/o.jpg",
            "https://s3-media1.fl.yelpcdn.com/bphoto/fixture_001/258s.jpg","all","","",yelp)
        val mixed=result.copy(yelp=LocalYelpListing("fixture",yelp,123,null,null,photos=listOf(p)))
        assertEquals(photos,LocalBusinessPhotos.visible(mixed,false))
        assertEquals(listOf(p)+photos,LocalBusinessPhotos.visible(mixed,true))
        assertEquals("Yelp",LocalBusinessPhotos.attribution(p))
        assertEquals(photos,LocalDiscoveryMerge.business(mixed,shop).websitePhotos)
    }

    @Test fun noTemplateOrUnrelatedImagesAndNoCrossBranchMenus() {
        assertTrue(read(markup,"https://directory.example/place").isEmpty())
        assertTrue(read(markup.replace("80 River","84 River")).isEmpty())
        assertTrue(read(markup+"<address>82 River St, Sampleton</address>").isEmpty())
        assertEquals(listOf("all"),read(markup.replace("<address>80 River St, Sampleton</address>","")).map {it.category})
        val bad="""
            <meta property="og:image" content="/brand_social_v2_1200x1200.png">
            <img src="/pixel.jpg"><img width="1" src="/thing.jpg">
            <img src="/images/logo.png"><img src="/gift-card.jpg">
            <img src="https://tracking.example/photo.jpg">
            <img src="/ad.jpg" alt="Order on Amazon">
            <img src="/unsubscribe/promo.jpg">
            <img src="/script.jpg?token=abc"><img src="/hidden.jpg" hidden>
            <footer><img src="/ad.jpg"></footer>
        """
        assertTrue(read(bad).isEmpty())
        assertTrue(read(markup,"https://www.yelp.com/biz/copper-bean").isEmpty())
        val photo=read(markup).first()
        assertFalse(LocalBusinessPhotos.valid(listOf(photo.copy(thumbnail="https://other.example/p.jpg"))))
        assertFalse(LocalBusinessPhotos.valid(listOf(photo.copy(source="https://other.example/"))))
    }

    @Test fun lazyWidthsUseOnlyPublishedSizesAndUnresolvedTemplatesNeverBecomePhotos() {
        val page="""
            <img src="/cup_200x200.jpg" data-src="/cup_{width}x.jpg?v=1" data-widths="[180, 900, 1200, 2048]">
            <img src="/pastry.jpg" data-src="/pastry_{width}x.jpg">
            <img data-src="/store_%7Bwidth%7Dx.jpg" data-widths="[360, 720]">
            <img data-src="/never_{width}x.jpg" data-widths="[80, 5000]">
            <img data-src="/never_{width}x{height}.jpg" data-widths="[720]">
            <img data-src="/never.jpg?w={width}" data-widths="[720]">
            <img src="/never_%7Bwidth%7Dx.jpg">
        """
        val photos=read(page)
        assertEquals(listOf("cup_900x.jpg?v=1","pastry.jpg","store_720x.jpg"),photos.map {it.url.removePrefix(site)})
        assertTrue(LocalBusinessPhotos.valid(photos))
        assertTrue(read("<img data-src='/cup_{width}x.jpg'>").isEmpty())
    }

    @Test fun literalImageBelongsToTheMatchingEntityAndSurvivesMenuWashing() {
        val page="""
            <script type="application/ld+json">
            [{"@type":"CafeOrCoffeeShop","name":"Copper Bean","url":"https://copperbean.example/",
            "image":{"@type":"ImageObject","contentUrl":"/courtyard.jpg"}},
            {"@type":"Event","name":"Copper Bean","image":"/poster.jpg"},
            {"@type":"Restaurant","name":"Another Place","image":"/other.jpg"}]
            </script>
        """
        assertEquals(site+"courtyard.jpg",read(page).single().url)
        val data=LocalDocumentWashing.extract(Payload(markup+"<a href='/menu'>Menu</a>",site,"text/html",200),
            100,LocalArea("area","Sampleton","Sampleton",LocalPoint(1.0,1.0)),shop)
        assertEquals(3,data.businesses.first {it.id==shop.id}.websitePhotos?.size)
        assertEquals(8,read((1..30).joinToString(""){"<img src='/p$it.jpg'>"}).size)
    }
}
