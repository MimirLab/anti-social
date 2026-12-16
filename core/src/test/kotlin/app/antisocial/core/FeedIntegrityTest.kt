/* anti social, GPL-3.0-or-later. Offline refresh and parsing regressions. */
package app.antisocial.core

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.Instant

class FeedIntegrityTest {
    private val feed="https://journal.example/feed"
    private val target=RssSources.target(feed)
    private fun parse(xml:String)=RssSources.parse(Payload(xml,feed,"application/xml",200),target,100)
    private fun rss(items:String)=parse("""<rss xmlns:dc="http://purl.org/dc/elements/1.1/"><channel>$items</channel></rss>""")
    private fun story(url:String)=rss("<item><title>Story</title><link>$url</link></item>")
    private val routes by lazy {
        fun asset(name:String)=JsonParser.parseReader(javaClass.getResourceAsStream("/$name")!!.reader()).asJsonObject
        DarwinRoutes(asset("darwin-routes.json"),UrlCleaner(asset("clean-links.json")))
    }
    private fun social(text:String,dates:String):Post {
        val xml="""<rss><channel><item><link>https://x.com/atlas/status/123</link><description><![CDATA[$text]]></description>$dates</item></channel></rss>"""
        return Extraction.parse(Payload(xml,"https://reader.example/atlas/rss","application/rss+xml",200),
            Target(Platform.X,TargetKind.PROFILE,"atlas","https://x.com/atlas"),Source(Platform.X,"nitter","https://reader.example"),routes).posts.single()
    }
    private val instant=Instant.parse("2026-12-15T15:21:00Z").toEpochMilli()
    @Test fun fixedMailOffsetsAndShortYearsDoNotDependOnTheDeviceZone() {
        val offsets=mapOf("GMT" to 0,"UT" to 0,"UTC" to 0,"Z" to 0,"EST" to 5,"EDT" to 4,"CST" to 6,"CDT" to 5,"MST" to 7,"MDT" to 6,"PST" to 8,"PDT" to 7)
        offsets.forEach {(zone,hours)->assertEquals(zone,instant+hours*3600000L,Extraction.timestamp("Tue, 15 Dec 26 15:21:00 $zone"))}
        assertEquals(instant,Extraction.timestamp("15 Dec 26 15:21:00 GMT"))
        for(year in listOf(1950,1999,2000,2049))assertEquals(Instant.parse("$year-01-01T00:00:00Z").toEpochMilli(),Extraction.timestamp("1 Jan "+year.toString().takeLast(2)+" 00:00 GMT"))
        assertEquals(instant,Extraction.timestamp("2026-12-15T17:21:00+0200"))
        assertNull(Extraction.timestamp("Mon, 15 Dec 26 15:21:00 UT"))
        assertNull(Extraction.timestamp("15 Dec 26 15:21:00 IST"))
    }
    @Test fun malformedPublicationCannotMaskAValidPublicationField() {
        val dates="<pubDate>broken</pubDate><dc:date>2026-12-15T15:21:00Z</dc:date><updated>2026-12-17T00:00:00Z</updated>"
        assertEquals(instant,rss("<item><title>Notice</title>$dates</item>").posts.single().publishedAt)
        assertEquals(instant,social("Story",dates).publishedAt)
        assertEquals(instant,social("Story","<pubDate>15 Dec 26 10:21:00 EST</pubDate>").publishedAt)
    }
    @Test fun oneUnusableBaseCannotMoveLinksOrMediaOntoTheFeedHost() {
        fun xml(base:String)="""<feed xmlns="http://www.w3.org/2005/Atom" xml:base="$base">
            <link rel="next" href="page2"/><entry><title>A</title><link href="story"/>
            <link rel="enclosure" type="audio/mpeg" href="clip.mp3"/>
            <content type="html"><![CDATA[<a href="more">More</a><img src="photo.jpg"/><video src="clip.mp4"></video>]]></content></entry>
            <entry xml:base="https://author.example/issues/"><title>B</title><link href="story"/></entry></feed>"""
        for(base in listOf("http://journal.example/issues/","http://publisher.example/issues/","https://127.0.0.1/","https://[invalid")) {
            val page=parse(xml(base))
            val item=page.posts.single {it.title=="A"}
            assertTrue(base,item.canonicalUrl.startsWith("$feed#antisocial-entry="))
            assertTrue(item.media.isEmpty()&&item.links.orEmpty().isEmpty())
            assertNull(page.next)
            assertEquals("https://author.example/issues/story",page.posts.single {it.title=="B"}.canonicalUrl)
        }
    }
    @Test fun httpReferencesDistinguishNoticesWithoutBecomingDestinations() {
        fun item(path:String)="<item><title>Bulletin</title><link>http://press.example/$path</link></item>"
        val posts=rss(item("one")+item("two")+item("one")).posts
        assertEquals(2,posts.size)
        assertTrue(posts.all {it.canonicalUrl.startsWith("$feed#antisocial-entry=")&&PostLinks.urls(it).isEmpty()})
        assertEquals(posts.map {it.id},rss(item("two")+item("one")).posts.map {it.id})
    }
    @Test fun balancedProseAndExactAnchorDestinationsReachTheSameInventory() {
        val url="https://reference.example/A_(B_(C))"
        for(body in listOf(url,"($url).","""<a href="$url">Article</a>""")) {
            val post=social(body,"")
            assertEquals(listOf(url),post.links)
            assertEquals(listOf(url),PostLinks.urls(post))
        }
        assertEquals(listOf(url),Subscriptions.urls("($url)."))
        assertEquals(listOf("https://reference.example/alpha"),Subscriptions.urls("(https://reference.example/alpha)."))
    }
    @Test fun suppliedPunctuationCanBeTheEntireRevision() {
        val root=story("https://journal.example/item").posts.single()
        val base="https://reference.example/word"
        for(end in listOf(")",";",".",",")) {
            val with=root.copy(links=listOf(base+end))
            assertNotEquals(ContentRevisions.signature(root.copy(links=listOf(base))),ContentRevisions.signature(with))
            assertEquals(listOf(base+end),PostLinks.urls(with))
        }
    }
    @Test fun newestRootDiscoverySkipsSidecarsStopsAtEightTiesAndPreservesUndatedRss() {
        val undated=story("https://journal.example/undated").posts.single()
        assertEquals(listOf(undated.identityKey),FeedRefresh.previousHead(sequenceOf(undated),Platform.RSS))
        val root=undated.copy(publishedAt=30)
        val newest=sequence {
            yield(root.copy(preview=true,publishedAt=50))
            yield(root.copy(parentId="abc",publishedAt=40))
            repeat(8){yield(root.copy(canonicalUrl="https://journal.example/$it"))}
            error("Decoded an unnecessary older row")
        }
        assertEquals(8,FeedRefresh.previousHead(newest,Platform.RSS).size)
        val sorted=sequence {yield(root);yield(undated);error("Read past the newest timestamp")}
        assertEquals(listOf(root.identityKey),FeedRefresh.previousHead(sorted,Platform.RSS))
    }
    @Test fun invalidLongKeysCannotCrowdOutAnActualLongPost() {
        val suffix="q".repeat(600)
        val post=story("https://journal.example/$suffix").posts.single()
        val input=listOf(suffix,"unknown:$suffix","rss:\n$suffix","rss: $suffix",post.identityKey)
        val expected=listOf(post.readingKey)
        assertEquals(expected,FeedReading.enterSession(FeedMemory(),input,1).acceptedKeys)
        val restored=RefreshLedger.restore(FollowRefresh(catchUpHead=input),2)
        assertEquals(expected,restored.catchUpHead)
    }
    @Test fun theFirstOverBudgetPermalinkCannotEraseThePreviousWindow():Unit=runBlocking {
        for(length in listOf(512,513,4096)) {
            val url="https://journal.example/".padEnd(length-4,'a')
            val old=story(url)
            val id=old.posts.single().identityKey
            assertEquals(length,id.length)
            val memory=FeedReading.enterSession(FeedMemory(),listOf(id),1)
            val key=memory.acceptedKeys.single()
            assertTrue(key.length<=FeedReading.MAX_KEY)
            val read=FeedReading.markRead(FeedReading.anchor(memory,id,14,2),listOf(id),3)
            assertTrue(FeedReading.isRead(read,id))
            assertEquals(FeedPosition(key,0,14),FeedReading.restore(read,listOf(id)))
            assertEquals(0,FeedReading.boundary(listOf(id),read.readKeys))
            if(length==512)assertEquals(id,key)
            val captured=RefreshLedger.catchUpHead(RefreshLedger.begin(emptyMap(),listOf("feed"),1,1),"feed",1,listOf(id),2)
            val head=RefreshLedger.restore(captured.getValue("feed"),3).catchUpHead!!.toSet()
            assertEquals(setOf(key),head)
            suspend fun check(page:Page)=FeedCatchUp().collect(Platform.RSS,head,{page},{error("No cursor")})
            assertNotNull(check(story(url.dropLast(1)+"b")).pendingReason)
            assertNull(check(old).pendingReason)
            assertEquals(url,old.posts.single().canonicalUrl)
        }
    }
    @Test fun aUniqueGuidCanBridgeAnHttpToHttpsUpgradeWithoutGuessingByTitle():Unit=runBlocking {
        fun notice(url:String,guid:String)="<item><title>Notice</title><guid isPermaLink=\"false\">$guid</guid><link>$url</link></item>"
        val old=rss(notice("http://press.example/story","edition-7")).posts.single()
        val live=notice("https://press.example/story","edition-7")
        suspend fun retry(xml:String)=FeedCatchUp().collect(Platform.RSS,setOf(old.readingKey),{rss(xml)},{error("No cursor")})
        assertNull(retry(live).pendingReason)
        assertNotNull(retry(live.replace("edition-7","edition-8")).pendingReason)
        assertNotNull(retry(live+live.replace("/story","/another")).pendingReason)
        assertEquals("https://press.example/story",retry(live).page.posts.single().canonicalUrl)
    }
    @Test fun sharedSpaceIsNeitherAFeedNorAPublicNavigationDestination() {
        val gateway=NetworkGateway(UrlCleaner(JsonParser.parseString("{\"providers\":{}}").asJsonObject),
            object:RequestFilter {override fun check(url:String,sourceUrl:String,type:String)=FilterDecision(false)})
        for(host in listOf("100.64.0.0","100.127.255.255","[::ffff:100.75.1.2]")) {
            val url="https://$host/feed"
            assertThrows(IOException::class.java){gateway.screenNavigation(url)}
            assertNull(RssSources.feedUrl(url))
        }
        for(host in listOf("100.63.255.255","100.128.0.0"))assertNotNull(RssSources.feedUrl("https://$host/feed"))
    }
}
