/* anti social, GPL-3.0-or-later. Synthetic public-page controls. */
package app.antisocial.core

import org.junit.Assert.*
import org.junit.Test

class SnapchatSpotlightTest {
    private val source=Source(Platform.SNAPCHAT,"original",Platform.SNAPCHAT.origin,role=SourceRole.ORIGINAL)
    private val root="https://www.snapchat.com"
    private val user="$root/@test.news"
    private val profile=Target(Platform.SNAPCHAT,TargetKind.PROFILE,"add/test.news","$root/add/test.news")
    private val post=Target(Platform.SNAPCHAT,TargetKind.POST,"selected","$user/spotlight/story_A-7")
    private val media="https://cf-st.sc-cdn.net/d/item?expires=42&sig=s%2Bf"
    private fun script(json:String)="""<script type="application/ld+json">$json</script>"""
    private val account=script("""{"@context":"https://schema.org","@type":"ProfilePage","mainEntity":{
        "@type":"Organization","url":"$user","name":"Test News","identifier":{"propertyID":"Username","value":"test.news"},
        "interactionStatistic":[{"interactionType":{"@type":"FollowAction"},"userInteractionCount":19}],
        "sameAs":["https://news.example/","javascript:alert(1)"]}}""")
    private fun video(url:String=post.canonicalUrl,creator:String=user,date:String="2026-01-02T00:01:02.300Z")="""
        {"@context":"https://schema.org","@type":"VideoObject","url":"$url","mainEntityOfPage":{"@id":"$url"},
         "creator":{"@type":"Person","url":"$creator","name":"Test News"},"name":"Public title","description":"Search snippet",
         "encodingFormat":"video/mp4","contentUrl":"$media","thumbnailUrl":"https://cf-st.sc-cdn.net/d/poster",
         "uploadDate":"$date","caption":{"contentUrl":"https://bolt-gcdn.sc-cdn.net/file.vtt"}}"""
    private fun read(html:String,target:Target=profile,landing:String=if(target==profile)user else target.canonicalUrl,only:Boolean=false)=
        AdditionalSocialParsing.snapchat(Payload(html,landing,"text/html",200),target,source,only)
    private fun reject(html:String,target:Target=profile,landing:String=if(target==profile)user else target.canonicalUrl) {
        assertThrows(SourceFailure::class.java) {read(html,target,landing)}
    }

    @Test fun boundedHighlightsKeepAccountIdentitySourceDatesAndMedia() {
        val older=video("$user/spotlight/older",date="2025-04-01T10:12:00Z")
        val html=script(older)+account+script(video())+script(video())+script(video("$user/spotlight/new","$root/@other"))
        val page=read(html)
        assertEquals(listOf(post.canonicalUrl,"$user/spotlight/older"),page.posts.map {it.canonicalUrl})
        assertEquals(19L,page.profile!!.followers)
        assertEquals(listOf("https://news.example/"),page.profile!!.links)
        assertTrue(page.limitedTimeline)
        assertFalse(FeedRefresh.exhausted(page,Platform.SNAPCHAT))
        assertEquals(2,FeedRefresh.posts(page,Platform.SNAPCHAT).size)
        val first=page.posts.first()
        assertEquals("Public title",first.title)
        assertEquals("",first.body)
        assertEquals(user,first.provenance!!.finalUrl)
        assertEquals(media,first.media.single().url)
        assertEquals("video/mp4",first.media.single().mimeType)
        assertEquals(300L,first.publishedAt!!%1000)
        assertTrue(read(html,only=true).posts.isEmpty())
    }

    @Test fun exactStoryNeedsNoProfileAndCannotBorrowRecommendations() {
        val html=script(video())+script(video("$user/spotlight/other"))
        assertEquals(post.canonicalUrl,read(html,post).posts.single().canonicalUrl)
        val bare=post.copy(canonicalUrl="$root/spotlight/story_A-7")
        assertEquals(post.canonicalUrl,read(html,bare,post.canonicalUrl).posts.single().canonicalUrl)
        reject(html,post.copy(canonicalUrl="$user/spotlight/story_a-7"))
        reject(html,post.copy(canonicalUrl="$root/@other/spotlight/story_A-7"))
        reject(html,post.copy(canonicalUrl="$user/stories/story_A-7"))
        reject(html,post,"$root/login")
        reject(html,bare,"$root/@other/spotlight/story_A-7")
        reject(html,post,"$root/@other/spotlight/story_A-7")
        reject(html)
    }

    @Test fun metadataAloneWrongOwnersOffSiteMediaAndInvalidDatesNeverRefresh() {
        assertEquals("Test News",read(account,only=true).profile!!.name)
        reject(account)
        reject(account+script(video()),landing="$root/@other")
        reject(account.replace("test.news","unrelated")+script(video()))
        reject(account+script(video(creator="$root/@other")))
        reject(account+script(video(date="yesterday")))
        reject(account+script("""{"@type":"ItemList","itemListElement":[${video()}]}"""))
        reject(account+script(video()+" {}"))
        reject(account+script(video().replace("Public title","a".repeat(25000))))
        reject(account+script(video().replace("\"@id\":\"${post.canonicalUrl}\"","\"@id\":\"$user/spotlight/other\"")))
        for(bad in listOf("https://cf-st.sc-cdn.net.example/d/v","https://a@cf-st.sc-cdn.net/d/v","http://cf-st.sc-cdn.net/d/v","https://example.org/v"))
            reject(account+script(video().replace(media,bad)))
        reject("""<script id="__NEXT_DATA__">{"props":{"pageProps":{}}}</script>"""+account+script(video()))
    }
}
