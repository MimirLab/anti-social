package app.antisocial.android

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.antisocial.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.json.JSONObject
import java.time.Instant
import java.io.File

@RunWith(AndroidJUnit4::class)
class LocalDiscoveryTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val repo get()=(ui.activity.application as AntiSocialApplication).repo
    private val area=LocalArea("fixture-sampleton","Sampleton","Sampleton, Victoria, Australia",LocalPoint(-37.8136,144.9631),5,"Australia/Melbourne")
    private val place=LocalBusiness("fixture-library","Community Library","library","Books, workshops and a public calendar.","10 Main St, Sampleton","Sampleton",area.point,websites=listOf("https://library.fixture.invalid/"),socials=listOf("https://www.facebook.com/library_fixture","https://www.instagram.com/library_fixture/"),phones=listOf("+61 123"),sourceIds=listOf("fixture-library"),checkedAt=System.currentTimeMillis())
    private val firstDeckArea=LocalArea("fixture-first-deck","Example City","Example City, Test Region",LocalPoint(10.0,20.0),5,"UTC",countryCode="ZZ")
    private lateinit var preferences:String
    private lateinit var backend:LocalDiscoveryBackend
    private val model get()=ViewModelProvider(ui.activity,AntiSocialViewModel.Factory(repo))[AntiSocialViewModel::class.java]
    @Before fun isolate() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("antisocialIsolatedFixtureDevice")=="true")
        runBlocking {repo.awaitReady()};preferences=repo.prefs.export().toString();backend=model.localSearch.backend
        runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}
        ui.runOnIdle {
            repo.prefs.intervalMinutes=0
            // Opening a cached shop can now resolve profiles even without a
            // search. Never send fixture identities to a public route.
            model.localSearch.backend=fixture(LocalExtraction())
            model.section("discover");model.localSearch.stop();model.localSearch.mode(LocalSearchMode.BUSINESSES)
            model.localSearch.area(area);model.localSearch.text("");model.localSearch.saved(false)
        }
    }
    @After fun restore() {
        if(!::preferences.isInitialized)return
        ui.runOnIdle {model.localSearch.stop();model.localSearch.backend=backend;ui.activity.setContent {MaterialTheme {androidx.compose.material3.Text("Local discovery checks complete")}}}
        runBlocking(Dispatchers.IO) {
            val db=repo.localDiscovery.writableDatabase
            db.delete("records","id LIKE 'fixture-%'",null);db.delete("copies","id LIKE 'fixture-%'",null);db.delete("sources","area=?",arrayOf(area.cacheKey));db.delete("cache","id LIKE 'directory:%' OR id LIKE 'search:%' OR id LIKE 'overture:%'",null);repo.localDiscovery.trim()
        }
        ui.runOnIdle {ui.activity.getSharedPreferences("antisocial",android.content.Context.MODE_PRIVATE).edit().clear().commit();repo.prefs.restore(JSONObject(preferences));repo.applyNetworkSettings()}
    }
    private fun show(){ui.runOnIdle {model.section("discover")}}
    private fun evidence(name:String) {
        ui.waitForIdle();android.os.SystemClock.sleep(300);val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val dir=File(ui.activity.getExternalFilesDir("validation"),"local-discovery").apply {mkdirs()}
        File(dir,"$name.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
    }
    @Test fun knownDirectoryPausesDoNotStartOrWaitForPrivateTransport()=runBlocking {
        repo.prefs.tor=false;repo.prefs.originalFallback=false;repo.prefs.searchProvider=SearchProvider.DARWIN
        repo.localSearchConnection(false);repo.applyNetworkSettings()
        withTimeout(5000){repo.tor.state.first {!it.enabled}}
        listOf("https://overpass.private.coffee/api/interpreter","https://overpass-api.de/api/interpreter").forEach {
            repo.localDiscovery.cache("directory-rest:"+it,"rate limited",60_000)
        }
        try {
            try {withTimeout(2000){PublicLocalDiscoveryBackend(repo).directory(LocalDiscoveryQuery(firstDeckArea,"workshop"))};fail("Paused directories must report their known state")}
            catch(_:SourceFailure){}
            assertFalse("Known pauses must not enable transport",repo.tor.state.value.enabled)
        }finally {repo.localSearchConnection(false)}
    }
    @Test fun firstLocalVisitHasOneAreaActionAndKeepsTheQueryAndDateControls() {
        ui.runOnIdle {
            model.localSearch.state.value.areas.forEach { model.localSearch.removeArea(it.id) }
        }
        for (mode in listOf("BUSINESSES", "EVENTS")) {
            ui.onNodeWithTag("Search mode $mode").performClick()
            ui.onAllNodesWithText("Choose an area").assertCountEquals(1)
            ui.onNodeWithTag("Discovery query").assertIsDisplayed()
            ui.onNodeWithContentDescription("Search coverage and sources").assertIsDisplayed()
            if (mode == "EVENTS") {
                ui.onNodeWithText("This weekend").assertIsDisplayed()
                evidence("first-event-visit")
            }
            ui.onNodeWithTag("Discovery area").assertIsDisplayed().performClick()
            ui.onNodeWithText("Choose your area").assertIsDisplayed()
            ui.onNodeWithTag("Area lookup query").performClick().assertIsFocused()
            // The system keyboard moves the whole sheet outside Compose's
            // test clock. Tap once, after the button stops moving. This also
            // works on devices with a hardware keyboard and no visible IME.
            val close = ui.onNodeWithContentDescription("Close area picker")
            var last = close.fetchSemanticsNode().boundsInRoot
            var since = android.os.SystemClock.uptimeMillis()
            ui.waitUntil(5_000) {
                val bounds = close.fetchSemanticsNode().boundsInRoot
                val now = android.os.SystemClock.uptimeMillis()
                if (bounds != last) { last = bounds; since = now }
                now - since >= 350
            }
            close.assertIsDisplayed().performClick()
            ui.onNodeWithTag("Area picker").assertDoesNotExist()
            ui.onNodeWithTag("Search mode $mode").assertIsSelected()
            assertNull(model.localSearch.state.value.area)
        }
    }

    @Test fun localSearchFromAreaToAResultKeepsTheDeckWithinReach() {
        val cafe = place.copy(id="fixture-spot", name="Copper Cup", category="cafe", socials=emptyList(),
            websites=emptyList(), sourceIds=listOf("fixture-spot"))
        val release = CompletableDeferred<Unit>()
        val received = CompletableDeferred<LocalDiscoveryQuery>()
        ui.runOnIdle {
            model.localSearch.state.value.areas.forEach { model.localSearch.removeArea(it.id) }
            model.localSearch.backend = object : LocalDiscoveryBackend by fixture(LocalExtraction()) {
                override suspend fun directory(query: LocalDiscoveryQuery): LocalExtraction {
                    received.complete(query)
                    release.await()
                    return LocalExtraction(businesses=listOf(cafe))
                }
            }
        }
        try {
            show()
            evidence("choose-business-area")
            ui.onNodeWithTag("Search mode EVENTS").performClick()
            LocalEventWindow.entries.forEach { window ->
                ui.onNodeWithTag("Event window ${window.name}").performScrollTo().assertIsDisplayed()
            }
            ui.onNodeWithText("Free").performClick()
            assertTrue(model.localSearch.state.value.freeOnly)
            ui.onNodeWithText("Free").performClick()
            evidence("choose-event-area")
            ui.onNodeWithTag("Search mode BUSINESSES").performClick()
            ui.onNodeWithTag("Discovery query").performTextInput("coffee")
            ui.onNodeWithTag("Discovery query").performImeAction()
            ui.onNodeWithTag("Area lookup query").performTextInput(area.name)
            ui.onNodeWithTag("Area lookup query").performImeAction()
            ui.waitUntil(5_000) { ui.onAllNodesWithText(area.label).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText(area.label).performClick()
            ui.waitUntil(5_000) { received.isCompleted }
            assertEquals("coffee", runBlocking { received.await() }.text)
            ui.onNodeWithText("Stop").assertIsDisplayed()
            evidence("finding-local-results")
            release.complete(Unit)
            ui.waitUntil(10_000) { model.localSearch.state.value.phase == LocalSearchPhase.COMPLETE }
            ui.onNodeWithTag("Business ${cafe.id}").assertIsDisplayed()
            ui.onNodeWithTag("Card activity ${cafe.id}").assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Ready"))
            ui.onNodeWithText("Search complete").assertIsDisplayed()
            ui.onNodeWithContentDescription("Clear search").performClick()
            ui.runOnIdle { assertEquals("", model.localSearch.state.value.text) }
            ui.onNodeWithTag("Discovery welcome").assertIsDisplayed()
            ui.onNodeWithTag("Business ${cafe.id}").assertDoesNotExist()
            ui.onNodeWithTag("Discovery artwork").assertIsDisplayed()
            evidence("cleared-business")
            ui.onNodeWithTag("Discovery area").performClick()
            ui.onNodeWithTag("Distance unit mi").performClick()
            ui.onNodeWithText("30 mi").assertIsDisplayed().performClick()
            assertEquals(LocalDistanceUnit.MILES.toKm(30),model.localSearch.state.value.area?.radiusKm)
            ui.onNodeWithContentDescription("Close area picker").performClick()
        } finally {
            release.complete(Unit)
        }
    }

    @Test fun suggestedSearchUsesTheVisibleTopicAndCurrentArea() {
        val topic = CompletableDeferred<LocalDiscoveryQuery>()
        ui.runOnIdle {
            model.localSearch.backend = object : LocalDiscoveryBackend by fixture(LocalExtraction()) {
                override suspend fun directory(query: LocalDiscoveryQuery): LocalExtraction {
                    topic.complete(query)
                    return LocalExtraction(validEmpty=true)
                }
            }
        }
        show()
        evidence("business-shortcuts")
        ui.onNodeWithText("Coffee").performClick()
        ui.waitUntil(5_000) { topic.isCompleted }
        val query = runBlocking { topic.await() }
        assertEquals(area,query.area)
        assertEquals("Coffee",query.text)
        ui.waitUntil(10_000) { model.localSearch.state.value.phase == LocalSearchPhase.COMPLETE }
        evidence("empty-business-search")
    }

    @Test fun deletingTheEventQueryLeavesTheWelcomeUpEvenAfterACacheRefresh() {
        val event = LocalEvent("fixture-art", "Printing workshop",
            LocalEventTime(area.today().plusDays(1).toString(), allDay=true), locality=area.name, point=area.point,
            checkedAt=System.currentTimeMillis())
        runBlocking(Dispatchers.IO) { repo.localDiscovery.ingest(LocalExtraction(events=listOf(event)),area) }
        ui.runOnIdle {
            model.localSearch.backend = fixture(LocalExtraction(validEmpty=true))
            model.localSearch.mode(LocalSearchMode.EVENTS)
        }
        ui.onNodeWithTag("Discovery query").performTextInput("workshop")
        ui.waitUntil(5_000) { model.localSearch.state.value.events.any { it.id == event.id } }
        ui.onNodeWithTag("Discovery query").performTextClearance()
        ui.waitUntil { model.localSearch.state.value.cleared }
        runBlocking { model.localSearch.publish() }
        ui.onNodeWithTag("Discovery welcome").assertIsDisplayed()
        ui.onNodeWithTag("Event ${event.id}").assertDoesNotExist()
        ui.onNodeWithContentDescription("Clear search").assertDoesNotExist()
        evidence("cleared-event")
        val art = ui.onNodeWithTag("Discovery artwork").assertIsDisplayed().fetchSemanticsNode()
        assertTrue("Keep the robot visible above the keyboard", art.boundsInWindow.height >= art.size.height - 1)
        ui.onNodeWithTag("Run discovery search").performClick()
        ui.waitUntil(10_000) { model.localSearch.state.value.events.any { it.id == event.id } }
        ui.onNodeWithContentDescription("Clear search").performClick()
        ui.onNodeWithTag("Discovery welcome").assertIsDisplayed()
        ui.onNodeWithTag("Event ${event.id}").assertDoesNotExist()
        assertEquals(area, model.localSearch.state.value.area)
        evidence("cleared-blank-event")
    }

    @Test fun postSearchKeepsTheDestinationAndDraftWithEveryRobotCostume() {
        val sites = ReaderScope.platforms
        assertEquals(sites.size, sites.map { searchSpot(it).line }.distinct().size)
        ui.runOnIdle {
            repo.prefs.selected = sites
            model.localSearch.mode(LocalSearchMode.POSTS)
            model.localSearch.text("first draft")
        }
        val picker = ui.onNodeWithTag("Post search platforms")
        sites.forEach { site ->
            val tag = "Search site ${site.id}"
            picker.performScrollToNode(hasTestTag(tag))
            ui.onNodeWithTag(tag).performClick().assertIsSelected()
            ui.onNodeWithText("Search ${site.label}").assertIsDisplayed()
            ui.onNodeWithText(searchSpot(site).line).assertExists()
            ui.onNodeWithTag("Discovery query").assertTextContains("first draft")
            if (site in setOf(Platform.FACEBOOK, Platform.REDDIT, Platform.LINKEDIN, Platform.INSTAGRAM)) {
                evidence("satire-${site.id}")
            }
        }
        ui.onNodeWithContentDescription("Clear search").performClick()
        ui.onNodeWithText(searchSpot(sites.last()).line).assertIsDisplayed()
    }

    @Test fun outingWindowsFindLocalEventsAndExposeAPlan() {
        val tomorrow=area.today().plusDays(1)
        val session=LocalEvent("fixture-studio","Clay night at the studio",
            LocalEventTime("${tomorrow}T18:00",area.zoneId),LocalEventTime("${tomorrow}T19:30",area.zoneId),
            description="Make a small bowl by hand. Clay and tools provided.",
            venue="East Arts Hall",address="12 Main St, Sampleton",locality=area.name,
            point=LocalPoint(area.point.latitude+0.01,area.point.longitude),price="Free",age="16+",
            checkedAt=System.currentTimeMillis())
        val later=session.copy(id="fixture-later",title="Riverfront jazz",start=LocalEventTime("${tomorrow.plusDays(1)}T19:00",area.zoneId),
            end=null,venue="River Stage",price="$5",address="",description="An open-air concert by the river.")
        val requests=java.util.concurrent.CopyOnWriteArrayList<LocalEventWindow>()
        val calendar="https://arts.fixture.invalid/events"
        ui.runOnIdle {
            model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction()) {
                override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit) {
                    onHits(listOf(LocalWebHit(calendar,"Arts events")))
                }
                override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                    requests+=query.window
                    return LocalExtraction(events=listOf(session,later))
                }
            }
        }
        show()
        ui.onNodeWithTag("Search mode EVENTS").performClick()
        ui.onNodeWithTag("Event window TOMORROW").performScrollTo().performClick()
        ui.waitUntil(12_000) {model.localSearch.state.value.let {it.events.map {e->e.id}==listOf(session.id)&&!it.loading&&!it.enriching}}
        assertTrue(requests.contains(LocalEventWindow.TOMORROW))
        ui.onNodeWithTag("Event window WEEK").performScrollTo().performClick()
        ui.waitUntil(12_000) {model.localSearch.state.value.let {it.events.size==2&&!it.loading&&!it.enriching}}
        ui.onNodeWithText("Tomorrow · ",substring=true).performScrollTo().assertIsDisplayed()
        evidence("outing-deck")
        ui.onNodeWithTag("Event ${session.id}").performScrollTo().performClick()
        ui.onNodeWithTag("Outing actions").performScrollTo()
        for (name in listOf("Map","Calendar","Share"))ui.onNodeWithTag("Outing $name").assertHasClickAction().assertIsDisplayed()
        evidence("outing-pass")
    }

    @Test fun outingActionsKeepTheVenueTimeAndSourceWithoutSharingTheSearchArea() {
        val e=LocalEvent("fixture-plan","Open garden",LocalEventTime("2027-03-02T18:00","UTC"),
            LocalEventTime("2027-03-02T19:00","UTC"),venue="The Commons",point=LocalPoint(10.012,20.012),price="Free")
        val link="https://garden.fixture.invalid/visit"
        val start=Instant.parse("2027-03-02T18:00:00Z").toEpochMilli()
        val map=eventMapIntent(e)!!
        assertEquals("geo",map.data?.scheme)
        assertEquals("0,0?q=10.012,20.012",map.data?.schemeSpecificPart)
        assertNull(eventMapIntent(e.copy(point=null,locality=firstDeckArea.name)))
        assertNotNull(eventMapIntent(e.copy(point=null,address="24 Main Street, Sampleton")))
        val calendar=eventCalendarIntent(e,firstDeckArea,link)!!
        assertEquals(android.content.Intent.ACTION_INSERT,calendar.action)
        assertEquals(start,calendar.getLongExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,0))
        assertEquals(start+3600000,calendar.getLongExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,0))
        assertEquals("In 12 min",outingCountdown(e,firstDeckArea,start-720000))
        assertEquals("Happening now",outingCountdown(e,firstDeckArea,start))
        assertEquals("Start time passed",outingCountdown(e.copy(end=null),firstDeckArea,start))
        val notice=e.copy(status="cancelled")
        assertNull(eventCalendarIntent(notice,firstDeckArea,link))
        assertNull(eventMapIntent(notice))
        val text=eventShareText(notice,firstDeckArea,link)
        assertTrue(listOf("CANCELLED",e.title,"18:00","UTC",e.venue,e.price,link).all {text.contains(it)})
        assertFalse(text.contains(firstDeckArea.name))
    }

    @Test fun scenesBorrowSignalsFromActualCards() {
        fun show(name: String, detail: String = "") =
            LocalEvent("fixture",name,LocalEventTime("2032-04-24",allDay=true),description=detail)
        val market=show("Night market","🥟").copy(evidence=listOf(
            LocalFieldEvidence("event category","MusicEvent","https://fixture.invalid",1,LocalEvidenceKind.PUBLISHER)))
        val events=listOf(market,show("Butterfly garden","🐝"),show("Silent disco 🛼"),
            show("Dino dig"),show("Sunset yoga on the beach"))
        val look=events.map { LocalMotif.look(it) }
        assertEquals(listOf(LocalScenery.FETE,LocalScenery.HOTHOUSE,LocalScenery.GROOVE,
            LocalScenery.JURASSIC,LocalScenery.COAST),look.map(LocalScenery::forLook))
        val cafe=LocalBusiness("fixture-cafe","Sunrise Coffee","Cafe","Fresh cookies 🍪")
        val diner=LocalBusiness("fixture-diner","Burgers & Fries","Restaurant","Live music 🎸")
        ui.runOnIdle {
            ui.activity.setContent {
                ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                    Column(Modifier.fillMaxWidth().testTag("Scenes"),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        val cards=listOf(placeLook(cafe,true),placeLook(diner,true))+look
                        cards.forEachIndexed { index, style ->
                            val event=events.getOrNull(index-2)
                            Box(Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(18.dp))) {
                                DetailStrip(event!=null,style,Modifier.fillMaxSize())
                                Box(Modifier.align(Alignment.CenterStart).padding(start=16.dp)) {
                                    if(event==null) PlacePassStamp(style.motif) else EventStamp(event,null)
                                }
                            }
                        }
                    }
                }
            }
        }
        ui.waitForIdle()
        val dir=File(ui.activity.getExternalFilesDir("validation"),"illustrations").apply { mkdirs() }
        val bitmap=ui.onNodeWithTag("Scenes").captureToImage().asAndroidBitmap()
        File(dir,"scene-sampler.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
    }

    @Test fun everyLocalIllustrationDrawsAtPhoneSize() {
        val selected = mutableStateOf(LocalMotif.PLAIN)
        ui.runOnIdle {
            ui.activity.setContent {
                ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                    val motif = selected.value
                    val night = motif >= LocalMotif.HALLOWEEN || motif in listOf(LocalMotif.ART,LocalMotif.MUSIC,LocalMotif.FILM,LocalMotif.SPACE,LocalMotif.TRIVIA,
                        LocalMotif.RUN,LocalMotif.MARKET,LocalMotif.COMEDY,LocalMotif.FESTIVAL,LocalMotif.STAGE)
                    val day = when (motif) {
                        LocalMotif.HALLOWEEN -> "10-31"
                        LocalMotif.YULE -> "12-25"
                        LocalMotif.WINTER -> "01-15"
                        LocalMotif.HEART -> "02-14"
                        LocalMotif.FIREWORKS -> "07-04"
                        LocalMotif.CLOVER -> "03-17"
                        LocalMotif.HARVEST -> "10-12"
                        LocalMotif.EASTER -> "03-28"
                        else -> "04-24"
                    }
                    val event = LocalEvent("fixture-party","Street party",LocalEventTime("2032-$day",allDay=true))
                    Row(Modifier.testTag("Motif strip"),verticalAlignment=Alignment.CenterVertically) {
                        ShopStamp(motif)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).height(74.dp).clip(RoundedCornerShape(20.dp))) {
                            DetailStrip(night,LocalLook(motif),Modifier.fillMaxSize())
                            Box(Modifier.align(Alignment.CenterStart).padding(start=16.dp)) {
                                if(night) EventStamp(event,null) else PlacePassStamp(motif)
                            }
                        }
                    }
                }
            }
        }
        val dir=File(ui.activity.getExternalFilesDir("validation"),"illustrations").apply { mkdirs() }
        val rendered = mutableSetOf<Int>()
        for (motif in LocalMotif.entries) {
            ui.runOnIdle { selected.value = motif }
            ui.waitForIdle()
            val bitmap = ui.onNodeWithTag("Motif strip").captureToImage().asAndroidBitmap()
            val pixels = IntArray(bitmap.width*bitmap.height)
            bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            assertTrue("Repeated artwork for $motif",rendered.add(pixels.contentHashCode()))
            File(dir,"${motif.name}.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        }
    }

    @Test fun regionalHatsKeepTheirDishAndFitTheBanner() {
        val list = listOf("Mexican","Vietnamese","French","Italian","Indian","Greek","Texas BBQ","Turkish",
            "Japanese sushi","Thai curry","Mexican burger","Mexican bakery","French bakery","Japanese bakery","American burger")
        val choice = mutableStateOf(list.first())
        ui.runOnIdle {
            ui.activity.setContent {
                val cafe = LocalBusiness("fixture-cuisine","Counter Eight","Restaurant",keywords=listOf("cuisine",choice.value))
                val look = placeLook(cafe)
                Row(Modifier.testTag("Cuisine strip"),verticalAlignment=Alignment.CenterVertically) {
                    ShopStamp(look.motif)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).height(74.dp).clip(RoundedCornerShape(20.dp))) {
                        DetailStrip(false,look,Modifier.fillMaxSize())
                        Box(Modifier.align(Alignment.CenterStart).padding(start=16.dp)) { PlacePassStamp(look.motif) }
                    }
                }
            }
        }
        val dir=File(ui.activity.getExternalFilesDir("validation"),"illustrations").apply { mkdirs() }
        val hats = mutableSetOf<Int>()
        for (label in list) {
            ui.runOnIdle { choice.value=label }
            ui.waitForIdle()
            val bitmap = ui.onNodeWithTag("Cuisine strip").captureToImage().asAndroidBitmap()
            if (label in list.take(8)) {
                val x = (bitmap.height * 58 / 74)
                val head = x+((bitmap.width-x)*.63f).toInt()
                val side = bitmap.height/3
                val pixels = IntArray(2*side*side)
                bitmap.getPixels(pixels,0,side*2,head-side,0,side*2,side)
                assertTrue("Repeated headwear for $label",hats.add(pixels.contentHashCode()))
            }
            File(dir,"region-${label.replace(' ','-')}.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        }
    }

    @Test fun seasonalEventsShowTheirDateAndThemeAsDetailsArrive() {
        fun entry(day: Int, title: String) = LocalEvent("fixture-theme-$day",title,
            LocalEventTime("2032-12-$day",allDay=true),venue="Studio Nine")
        val show = mutableStateOf(entry(20,"Jazz on the plaza"))
        val open = mutableStateOf(false)
        ui.runOnIdle {
            ui.activity.setContent {
                ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                    if (open.value) {
                        EventDetails(show.value,null,saved=false,onDismiss={open.value=false},onSave={},onRead={},onImage={_,_->})
                    } else {
                        androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                            Column(Modifier.systemBarsPadding().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                EventCard(show.value,null,false,onOpen={open.value=true},onSave={})
                                EventCard(entry(21,"Santa’s story hour"),null,false,onOpen={},onSave={})
                                EventCard(entry(22,"Brunch w/ Santa"),null,false,onOpen={},onSave={})
                                EventCard(entry(23,"Santa Cruz jazz festival"),null,false,onOpen={},onSave={})
                            }
                        }
                    }
                }
            }
        }
        val card = ui.onNodeWithTag("Event fixture-theme-20")
        val title = ui.onNodeWithText("Jazz on the plaza",useUnmergedTree=true)
        title.assertIsDisplayed()
        val position = title.getUnclippedBoundsInRoot()
        val original = card.captureToImage().asAndroidBitmap()
        ui.runOnIdle {
            show.value = show.value.copy(evidence=listOf(LocalFieldEvidence("event category","Santa",
                "https://fixture.invalid/calendar",1L,LocalEvidenceKind.CALENDAR)))
        }
        val updated = card.captureToImage().asAndroidBitmap()
        assertEquals(position,title.getUnclippedBoundsInRoot())
        assertEquals(original.width,updated.width)
        assertEquals(original.height,updated.height)
        assertFalse("A late category should update the illustrated date",original.sameAs(updated))
        evidence("seasonal-deck")
        card.performClick()
        ui.onNodeWithText("Jazz on the plaza").assertIsDisplayed()
        ui.waitForIdle()
        android.os.SystemClock.sleep(450)
        evidence("seasonal-pass")
    }

    @Test fun outingScenesSettleAfterOneBowAndKeepEventDates() = lineup(false)
    @Test fun mixedOutingsKeepTheirDateAndSettleWithTheRobot() = lineup(true)

    private fun lineup(mixed: Boolean) {
        fun show(day: String, title: String, clue: String = "") = LocalEvent("fixture-scene-$day", title,
            LocalEventTime("2032-$day", allDay=true), description=if (mixed) clue else "")
        val shows = listOf(
            show("06-18","Star party","Bring a camera 📸"), show("07-11","Jazz concert"),
            show("08-08","Nature walk"), show("09-03","Farmers’ market"),
            show("10-31","Halloween 5K","Dogs welcome! 🐾"), show("12-19","Christmas storytime","Hot coffee ☕")
        )
        val places = listOf(
            LocalBusiness("counter","Corner Pizza","restaurant","Fridays 🎸"),
            LocalBusiness("library","Book Nook","bookstore","Pour-over coffee and pastries ☕🥐"),
            LocalBusiness("pier","Reef House","aquarium","Evening shows with live music")
        )
        val capture=InstrumentationRegistry.getArguments().getString("captureOutings")=="true"
        val dir=File(ui.activity.getExternalFilesDir("validation"),if(mixed) "pairings" else "outing-scenes").apply { mkdirs() }
        val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
        ui.mainClock.autoAdvance=false
        try {
            ui.runOnUiThread {
                ui.activity.setContent {
                    ReaderTheme(false) {
                        Column(Modifier.fillMaxWidth().testTag("Outing scenes"),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            for ((index,event) in shows.withIndex()) {
                                val place = if (mixed && index in 1..3) places[index-1] else null
                                val look = if (place != null) placeLook(place,details=true) else remember(event) { LocalMotif.look(event) }
                                if (mixed) check(look.extras.isNotEmpty())
                                Box(Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(18.dp))) {
                                    DetailStrip(place==null,look,Modifier.fillMaxSize())
                                    Box(Modifier.align(Alignment.CenterStart).padding(start=16.dp)) {
                                        if(place==null) EventStamp(event,null) else PlacePassStamp(look.motif)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            ui.mainClock.advanceTimeByFrame()
            val scene=ui.onNodeWithTag("Outing scenes")
            val hashes=mutableListOf<Int>()
            val dates=mutableSetOf<Int>()
            for (step in 0..30) {
                if(step>0) ui.mainClock.advanceTimeBy(32L)
                if(!capture && step !in listOf(0,12,27,30)) continue
                ui.waitForIdle()
                val image=scene.captureToImage().asAndroidBitmap()
                val pixels=IntArray(image.width*image.height)
                image.getPixels(pixels,0,image.width,0,0,image.width,image.height)
                hashes+=pixels.contentHashCode()
                val unit=ui.activity.resources.displayMetrics.density
                val side=(36*unit).toInt()
                val date=IntArray(side*side)
                image.getPixels(date,0,side,(23*unit).toInt(),(21*unit).toInt(),side,side)
                dates+=date.contentHashCode()
                if(capture||step==30)File(dir,"scene-$step.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            }
            assertEquals("Date stamp moved",1,dates.size)
            assertEquals("Scenery must settle",hashes.last(),hashes[hashes.lastIndex-1])
            if (motion) assertTrue(hashes.distinct().size>1) else assertEquals(1,hashes.distinct().size)
        } finally { ui.mainClock.autoAdvance=true }
    }

    @Test fun lateCuisineAndHolidayArtworkKeepThePlaceAndEventControls() {
        val shop = mutableStateOf(LocalBusiness("fixture-food","Counter Eight","fast_food",address="8 Example Lane"))
        ui.runOnIdle {
            ui.activity.setContent {
                ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                    BusinessDetails(shop.value,null,LocalDistanceUnit.KILOMETRES,false,false,null,{},{},{},{})
                }
            }
        }
        val name = ui.onNodeWithText("Counter Eight")
        name.assertIsDisplayed()
        ui.waitForIdle()
        android.os.SystemClock.sleep(450)
        val position = name.getUnclippedBoundsInRoot()
        ui.runOnIdle { shop.value = shop.value.copy(keywords=listOf("cuisine","burger")) }
        name.assertIsDisplayed()
        assertEquals(position,name.getUnclippedBoundsInRoot())
        ui.onNodeWithText("8 Example Lane").assertIsDisplayed()
        evidence("burger-counter")
        ui.runOnIdle { shop.value = shop.value.copy(description="Live music every Friday 🎸") }
        ui.onNodeWithText("Live music every Friday 🎸").assertExists()
        assertEquals(position,name.getUnclippedBoundsInRoot())
        evidence("burger-with-music")
        for ((title,day) in listOf("Halloween parade" to "2032-10-31","Yule market" to "2032-12-19","Summer fireworks" to "2032-07-04")) {
            val event = LocalEvent("fixture-holiday",title,LocalEventTime(day,allDay=true),venue="Festival Hall")
            ui.runOnIdle {
                ui.activity.setContent {
                    ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                        EventDetails(event,null,saved=false,onDismiss={},onSave={},onRead={},onImage={_,_->})
                    }
                }
            }
            ui.onNodeWithText(title).assertIsDisplayed()
            ui.waitForIdle()
            android.os.SystemClock.sleep(450)
            evidence("pass-"+LocalMotif.event(title).name)
        }
    }

    @Test fun visitActionsStayWithTheSelectedBranchAsOptionsArrive() {
        val source="https://www.openstreetmap.org/node/41777"
        fun fact(key:String,value:String)=LocalDiscoveryIdentity.evidence(key,value,source,1,LocalEvidenceKind.DIRECTORY)
        val first="https://booking.example.org/table/one"
        val other="https://reservation.example.org/rooms/one"
        val business=place.copy(id="one",name="Spruce Kitchen",category="restaurant",socials=emptyList(),
            evidence=listOf(fact("booking",first),fact("booking",first+"?utm_source=site"),fact("food hygiene ID","777777"),
                fact("reservation policy","Reservations recommended")))
        val current=androidx.compose.runtime.mutableStateOf(business)
        var destination=""
        ui.runOnIdle {ui.activity.setContent {
            ReaderTheme(false) {
                BusinessDetails(current.value,area,LocalDistanceUnit.KILOMETRES,false,false,null,{},{},{},{destination=it})
            }
        }}
        ui.onAllNodesWithText("Reservations").assertCountEquals(1)
        ui.onNodeWithText("Reservations").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(first,destination)
            destination=""
            current.value=business.copy(evidence=business.evidence+fact("booking",other))
        }
        ui.onNodeWithText("Reservations recommended").assertExists()
        ui.onNodeWithText("Reservations").performScrollTo().performClick()
        ui.runOnIdle {assertEquals("",destination)}
        ui.onNodeWithText("reservation.example.org").performScrollTo().assertIsDisplayed()
        evidence("reservation-options")
        ui.onNodeWithText("reservation.example.org").performClick()
        ui.runOnIdle {assertEquals(other,destination)}
        ui.onNodeWithText("Food hygiene record").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals("https://ratings.food.gov.uk/business/777777",destination)
            current.value=business.copy(id="two",evidence=listOf(fact("reservation policy","No reservations")))
        }
        ui.onNodeWithText("No reservations").assertExists()
        ui.onNodeWithText("Food hygiene record").assertDoesNotExist()
        ui.onNodeWithText("Reservations").assertDoesNotExist()
        ui.onNodeWithText("Reservation options").assertDoesNotExist()
    }

    @Test fun completedCheckSurvivesMenuButNotANewVisit() {
        val map = "https://www.openstreetmap.org/node/41777"
        val site = "https://sample.fixture.invalid/"
        val a = place.copy(id="fixture-a", name="Sample Kitchen", category="restaurant",
            menus=listOf(LocalMenu(site+"lunch.pdf","Lunch",checkedAt=2,items=listOf(LocalMenuItem("Soup")))),
            websites=listOf(site), socials=emptyList(), description="", evidence=listOf(
                LocalDiscoveryIdentity.evidence("food hygiene ID","777777",map,1,LocalEvidenceKind.DIRECTORY),
                LocalDiscoveryIdentity.evidence("menu",site+"lunch.pdf",site,2,LocalEvidenceKind.PUBLISHER)))
        val now = mutableStateOf(a)
        val calls = java.util.concurrent.atomic.AtomicInteger()
        ui.runOnIdle { ui.activity.setContent {
            ReaderTheme(false) {
                BusinessDetails(now.value,area,LocalDistanceUnit.KILOMETRES,false,false,null,
                    {},{},{},{},checkHygiene={ _,_ ->
                        calls.incrementAndGet()
                        LocalHygiene("4 out of 5",java.time.LocalDate.of(2025,2,11),"Example Council",false,false)
                    })
            }
        }}
        ui.waitForIdle()
        assertEquals(0,calls.get())
        ui.onNodeWithText("Food hygiene record").performScrollTo().performClick()
        ui.waitUntil(5000) {ui.onAllNodesWithText("Open agency record").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("4 out of 5",substring=true).assertExists()
        ui.onNodeWithTag("Read restaurant menu").performScrollTo().performClick()
        ui.waitUntil(5000) {ui.onAllNodesWithTag("Restaurant menu").fetchSemanticsNodes().isNotEmpty()}
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        ui.waitUntil(5000) {ui.onAllNodesWithTag("Business details").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("4 out of 5",substring=true).performScrollTo().assertIsDisplayed()
        evidence("inspection-after-menu")
        ui.runOnIdle { now.value=a.copy(id="fixture-b") }
        ui.onNodeWithText("4 out of 5",substring=true).assertDoesNotExist()
        ui.runOnIdle { now.value=a }
        ui.onNodeWithText("4 out of 5",substring=true).assertDoesNotExist()
        ui.onNodeWithText("Food hygiene record").assertExists()
        assertEquals(1,calls.get())
    }

    @Test fun aLateMenuCannotRestoreOldHoursOrChangeASavedCopy() = runBlocking(Dispatchers.IO) {
        val store=repo.localDiscovery
        val at=System.currentTimeMillis()-5000
        fun row(hours:String,time:Long)=place.copy(id="fixture-menu-delay",hours=hours,checkedAt=time,
            evidence=listOf(LocalFieldEvidence("hours",hours,place.websites.first(),time,LocalEvidenceKind.PUBLISHER)))
        fun put(b:LocalBusiness){store.ingest(LocalExtraction(businesses=listOf(b)),area)}
        val first=row("09-17",at)
        put(first)
        store.save(first)
        try {
            put(row("09-15",at+1000))
            put(first.copy(checkedAt=at+2000,menus=listOf(LocalMenu("https://venue.fixture.invalid/lunch","Lunch",checkedAt=at+2000,items=listOf(LocalMenuItem("Soup"))))))
            val merged=requireNotNull(store.business(first.id))
            assertEquals("Soup",merged.menus!!.single().items.single().name)
            assertEquals(first,store.businesses(area,true).first {it.id==first.id})
            assertEquals("09-15",merged.hours)
        } finally {store.removeSaved(first.id)}
    }

    @Test fun leavingARestaurantStopsAnIneligibleMenu() {
        val entered=CompletableDeferred<Unit>()
        val stopped=CompletableDeferred<Unit>()
        val controller=ui.runOnIdle {model.localSearch}
        val restaurant=place.copy(category="restaurant",websites=listOf("https://restaurant.fixture.invalid/"))
        ui.runOnIdle {
            controller.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction()) {
                override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                    entered.complete(Unit)
                    try {awaitCancellation()} finally {stopped.complete(Unit)}
                }
            }
            controller.menu(restaurant,true)
        }
        ui.waitUntil(5000){entered.isCompleted}
        ui.runOnIdle {controller.menu(place.copy(id="fixture-other"))}
        ui.waitUntil(3000){stopped.isCompleted}
        assertNull(controller.state.value.menuLoading)
    }

    @Test fun aHygieneCheckWaitsForATapAndNeverLeaksAcrossBranches() {
        val source="https://www.openstreetmap.org/node/41777"
        fun fact(key:String,value:String)=LocalDiscoveryIdentity.evidence(key,value,source,1,LocalEvidenceKind.DIRECTORY)
        val business=place.copy(id="one",name="Spruce Kitchen",category="restaurant",socials=emptyList(),description="",
            evidence=listOf(fact("food hygiene ID","777777"),fact("cuisine","pizza"),fact("visit notes","Outdoor seating · Takeaway available")))
        val current=mutableStateOf(business)
        val reply=CompletableDeferred<LocalHygiene?>()
        val calls=java.util.concurrent.atomic.AtomicInteger()
        assertEquals(LocalScenery.PATIO,LocalScenery.forLook(LocalMotif.look(business)))
        ui.runOnIdle {ui.activity.setContent {
            ReaderTheme(false) {
                BusinessDetails(current.value,area,LocalDistanceUnit.KILOMETRES,false,false,null,{},{},{},{},
                    checkHygiene={_,_->calls.incrementAndGet();reply.await()})
            }
        }}
        ui.waitForIdle()
        evidence("patio")
        assertEquals(0,calls.get())
        ui.onNodeWithText("Food hygiene record").performScrollTo().performClick()
        ui.waitUntil(3000){calls.get()==1}
        ui.runOnIdle {current.value=business.copy(description="Lunch and dinner")}
        ui.onNodeWithText("Checking the food hygiene record…").assertExists()
        reply.complete(LocalHygiene("4 out of 5",java.time.LocalDate.of(2025,2,11),"Example Council",true,true))
        ui.waitUntil(3000){ui.onAllNodesWithText("Open agency record").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("Open agency record").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("4 out of 5",substring=true).assertExists()
        ui.onNodeWithText("New rating pending",substring=true).assertExists()
        evidence("food-hygiene")
        ui.runOnIdle {current.value=business.copy(id="two")}
        ui.onNodeWithText("4 out of 5",substring=true).assertDoesNotExist()
        ui.onNodeWithText("Food hygiene record").assertExists()
        assertEquals(1,calls.get())
    }

    @Test fun passesPrioritizeTheScheduleAndKeepActionsReachable() {
        val now = System.currentTimeMillis()
        val site = "https://coppercup.fixture.invalid"
        val cafe = place.copy(id="fixture-cafe",name="Copper Cup", category="cafe",
            description="A courtyard café serving hand-roasted coffee and pastries from the bakery next door.",
            websites=listOf(site), phones=listOf("+61 3 5550 0142"), emails=listOf("hello@coppercup.fixture.invalid"),
            hours="Mon–Fri  7 am – 5 pm · Sat–Sun  8 am – 3 pm",
            menus=listOf(LocalMenu("$site/menu","Breakfast",checkedAt=now,items=listOf(LocalMenuItem("Brioche")))),
            evidence=listOf(LocalFieldEvidence("booking","$site/book",site,now,LocalEvidenceKind.PUBLISHER)))
        var destination = ""
        ui.runOnIdle {
            ui.activity.setContent {
                ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                    BusinessDetails(cafe,area,LocalDistanceUnit.KILOMETRES,false,false,null,{},{},{},{destination=it})
                }
            }
        }
        ui.onNodeWithTag("Read restaurant menu").assertExists()
        ui.onNodeWithText("Hours").assertExists()
        evidence("place-pass")
        ui.onNodeWithText("Reservations").performScrollTo().performClick()
        ui.runOnIdle { assertEquals("$site/book",destination) }
        ui.onNodeWithText("Where this information came from").performScrollTo().performClick()
        ui.onNodeWithTag("Discovery source ${LocalDiscoveryPresentation.url(site)}").performScrollTo().assertIsDisplayed()
        evidence("place-sources")
        val url = "$site/tickets"
        val event = LocalEvent("fixture-jazz","Jazz in the courtyard",
            LocalEventTime(area.today().plusDays(2).toString()+"T18:30",area.zoneId),
            description="The house trio opens the night with a set of standards. Doors open at 6 pm.",
            venue=cafe.name,address=cafe.address,locality=area.name,point=area.point,organizer="Courtyard Sessions",
            registrationUrl=url,price="$12",age="12+",checkedAt=now)
        repo.localLinks.rememberReadable(url, "Get tickets",event)
        ui.runOnIdle {
            val repository=repo
            ui.activity.setContent {
                ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()) {
                    EventDetails(event,area,saved=false,onDismiss={},onSave={},onRead={destination=it},onImage={_,_->},repo=repository)
                }
            }
        }
        ui.onNodeWithText("$12").assertExists()
        ui.onNodeWithText("Ages 12+").assertExists()
        evidence("event-pass")
        ui.onNodeWithTag("Announcement $url").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(url,destination) }
    }

    @Test fun nativeSearchConnectsBusinessesToSocialAccountsAndDisplaysDatedEvents() {
        val session=LocalEvent("fixture-event","Puppet storytime",LocalEventTime(area.today().plusDays(1).toString(),allDay=true),description="A family puppet workshop with practical activities.",venue=place.name,address=place.address,locality=area.name,point=area.point,urls=listOf("https://library.fixture.invalid/events/puppets"),price="Free",checkedAt=System.currentTimeMillis())
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun account(url:String)=true
            override suspend fun areas(text:String)=listOf(area)
            override suspend fun directory(query:LocalDiscoveryQuery)=LocalExtraction(businesses=listOf(place))
            override suspend fun identities(point:LocalPoint)=LocalExtraction(businesses=listOf(place))
            override suspend fun discover(query:LocalDiscoveryQuery)=listOf(LocalWebHit("https://library.fixture.invalid/calendar","Public calendar"))
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?)=LocalExtraction(events=listOf(session))
        }}
        show();ui.onNodeWithTag("Run discovery search").performClick()
        ui.waitUntil(10_000){model.localSearch.state.value.businesses.any {it.id==place.id}&&!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
        evidence("business-before-assert");ui.onNodeWithText(place.name).assertIsDisplayed();ui.onNodeWithContentDescription("Open Facebook account").assertIsDisplayed();evidence("businesses")
        ui.onNodeWithContentDescription("Save ${place.name}").performClick();ui.waitUntil {place.id in model.localSearch.state.value.saved}
        ui.onNodeWithTag("Business ${place.id}").performClick();ui.onNodeWithText("+61 123").assertIsDisplayed();ui.onNodeWithText("Website").assertIsDisplayed();evidence("business-details")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        ui.waitUntil(5000){ui.onAllNodesWithText("Website").fetchSemanticsNodes().isEmpty()}
        ui.onNodeWithTag("Search mode EVENTS").performClick();ui.waitUntil {model.localSearch.state.value.events.any {it.id==session.id}}
        ui.onNodeWithText("Puppet storytime").assertIsDisplayed();ui.onNodeWithText("Community Library · Sampleton · Free").assertIsDisplayed();evidence("events")
        ui.onNodeWithContentDescription("Save Puppet storytime").performClick();ui.waitUntil {session.id in model.localSearch.state.value.saved}
        ui.onNodeWithContentDescription("Library",useUnmergedTree=true).performClick();ui.onNodeWithTag("Library scope events").performClick();ui.waitUntil {ui.onAllNodesWithTag("Event ${session.id}").fetchSemanticsNodes().isNotEmpty()};ui.onNodeWithText("Puppet storytime").assertIsDisplayed()
    }
    @Test fun businessCardsArriveBeforeSocialDetailsAndReadAccountsOnlyOnce() {
        val first=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val calls=java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicInteger>()
        val accountCalls=java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicInteger>()
        val social=place.copy(name="Community Library",phones=emptyList(),websites=emptyList(),socials=listOf("https://www.facebook.com/library_fixture","https://www.instagram.com/library_fixture/","https://x.com/library_fixture"))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=listOf(area)
            override suspend fun directory(query:LocalDiscoveryQuery)=LocalExtraction(businesses=listOf(social))
            override suspend fun identities(point:LocalPoint)=LocalExtraction()
            override suspend fun discover(query:LocalDiscoveryQuery)=emptyList<LocalWebHit>()
            override suspend fun account(url:String):Boolean {accountCalls.computeIfAbsent(url){java.util.concurrent.atomic.AtomicInteger()}.incrementAndGet();return true}
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                calls.computeIfAbsent(source.url){java.util.concurrent.atomic.AtomicInteger()}.incrementAndGet()
                if(source.kind!=LocalSourceKind.SOCIAL)return LocalExtraction(validEmpty=true)
                first.complete(Unit);release.await()
                val profile=Profile(repo.routes.recognize(source.url)!!,social.name,"${social.address}\nHours: Monday - Friday 9am - 5pm\nEmail: hello@library.fixture.invalid",links=listOf("https://www.instagram.com/library_fixture/"),displayNameSupplied=true)
                return LocalBusinessSocial.profile(business!!,profile,repo.routes,System.currentTimeMillis())
            }
        }}
        runBlocking(Dispatchers.IO){repo.localDiscovery.cache(model.localSearch.accountKey(social.socials.first()),"usable",6*3600000)}
        show();ui.onNodeWithTag("Run discovery search").performClick()
        ui.waitUntil(10_000){first.isCompleted&&model.localSearch.state.value.businesses.isNotEmpty()}
        assertFalse(model.localSearch.state.value.loading);assertTrue(model.localSearch.state.value.enriching)
        assertTrue(model.localSearch.state.value.businesses.single().hours.isBlank())
        ui.onNodeWithContentDescription("Open Facebook account").assertIsDisplayed()
        ui.onNodeWithText(social.name).assertIsDisplayed();evidence("business-before-social-details")
        release.complete(Unit)
        ui.waitUntil(15_000){!model.localSearch.state.value.enriching&&model.localSearch.state.value.businesses.single().hours.isNotBlank()}
        assertEquals(1,calls[social.socials.first()]?.get());assertEquals(1,calls[social.socials.last()]?.get());assertTrue(accountCalls.isEmpty())
        ui.onNodeWithContentDescription("Open Facebook account").assertIsDisplayed()
        ui.onNodeWithContentDescription("Open Instagram account").assertIsDisplayed()
        ui.onNodeWithTag("Business ${social.id}").performClick()
        ui.onNodeWithText("hello@library.fixture.invalid").assertIsDisplayed()
        evidence("business-social-details")
    }
    @Test fun anUnboundSocialSearchResultCanStillLeadToUsefulLocalWebsiteFacts() {
        val unknown="https://x.com/local_library_updates";val website="https://library.fixture.invalid/contact"
        val calls=java.util.Collections.synchronizedList(mutableListOf<String>())
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(place.copy(socials=emptyList(),websites=emptyList(),phones=emptyList())))) {
            override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend (List<LocalWebHit>)->Unit){onHits(listOf(LocalWebHit(unknown,"Community Library")))}
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                calls+=source.url
                return when(source.url) {
                    unknown->LocalExtraction(sources=listOf(LocalPublisherSource(website,label="Community Library",discoveredFrom=unknown)))
                    website->LocalExtraction(businesses=listOf(place.copy(socials=emptyList(),websites=listOf(website),phones=listOf("2025550101"),checkedAt=System.currentTimeMillis())))
                    else->LocalExtraction(validEmpty=true)
                }
            }
        };model.localSearch.search(force=true)}
        show();ui.waitUntil(15_000){!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
        assertTrue("Social source was not read: $calls",calls.contains(unknown));assertTrue("Offered website was not read: $calls",calls.contains(website))
        assertEquals(listOf("2025550101"),model.localSearch.state.value.businesses.single().phones)
    }
    @Test fun savedSnapshotSurvivesExpiryAndOrdinaryDirectoryCorrections()=runBlocking {
        var clock=System.currentTimeMillis();val dbName="local-fixture-${System.nanoTime()}.db"
        val store=LocalDiscoveryStore(ui.activity,{clock},dbName)
        try {
            withContext(Dispatchers.IO) {store.ingest(LocalExtraction(businesses=listOf(place)),area);store.save(place)
                store.ingest(LocalExtraction(businesses=listOf(place.copy(phones=listOf("+61 999"),checkedAt=clock+1000))),area)
                assertEquals("+61 123",store.businesses(null,true).single().phones.single())
                clock+=100L*86400000;store.trim();assertTrue(store.businesses(area).isEmpty());assertEquals(place.id,store.businesses(null,true).single().id)
                store.removeSaved(place.id);assertTrue(store.businesses(null,true).isEmpty())}
        }finally {store.close();ui.activity.deleteDatabase(dbName)}
    }
    @Test fun changedSearchCancelsOldDeliveryAndUnavailableSourcesPreserveCachedResults() {
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(place)),area)}
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=emptyList<LocalArea>()
            override suspend fun directory(query:LocalDiscoveryQuery):LocalExtraction {delay(5000);error("must cancel")}
            override suspend fun identities(point:LocalPoint):LocalExtraction=error("offline")
            override suspend fun discover(query:LocalDiscoveryQuery):List<LocalWebHit> = error("offline")
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction=error("offline")
        };model.localSearch.search(force=true)}
        ui.waitUntil {model.localSearch.state.value.businesses.isNotEmpty()}
        ui.runOnIdle {model.localSearch.text("unrelated")}
        ui.waitUntil {model.localSearch.state.value.businesses.isEmpty()&&!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
        assertEquals("unrelated",model.localSearch.state.value.text)
    }
    @Test fun fastIdentityResultsDoNotWaitForSlowerDirectoryAndIndexRoutes() {
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=emptyList<LocalArea>()
            override suspend fun directory(query:LocalDiscoveryQuery):LocalExtraction {delay(5000);return LocalExtraction()}
            override suspend fun identities(point:LocalPoint)=LocalExtraction(businesses=listOf(place))
            override suspend fun discover(query:LocalDiscoveryQuery):List<LocalWebHit> {delay(5000);return emptyList()}
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?)=LocalExtraction()
        };model.localSearch.search(force=true)}
        ui.waitUntil(2000){model.localSearch.state.value.businesses.any {it.id==place.id}&&!model.localSearch.state.value.loading&&model.localSearch.state.value.enriching}
        ui.runOnIdle {model.localSearch.stop()}
    }
    @Test fun openingAnotherPlatformsProfileReturnsToDedicatedSearch() {
        ui.runOnIdle {
            model.section("discover")
            val platform=if(model.screen.value.platform==Platform.FACEBOOK)Platform.X else Platform.FACEBOOK
            val destination=repo.routes.recognize(if(platform==Platform.X)"https://x.com/library_fixture"else "https://www.facebook.com/library_fixture")!!
            model.open(destination)
            assertEquals(destination,model.screen.value.target)
            assertTrue(model.back());assertEquals("discover",model.screen.value.section)
        }
    }
    @Test fun nativeReaderExportIncludesProtectedDiscoveryCopiesAndRejectsMalformedRecords():Unit=runBlocking {
        withContext(Dispatchers.IO){repo.localDiscovery.save(place)}
        val bytes=repo.portability.exportState(includeProgress=false)
        val preview=repo.portability.preview(bytes)
        val record=preview.document.statePayload!!.getAsJsonObject("localDiscovery")
        assertTrue(LocalDiscoveryPortability.decode(record).businesses.any {it.id==place.id})
        assertTrue(preview.savedPosts>0)
        val corrupt=record.deepCopy();corrupt.getAsJsonArray("businesses").first().asJsonObject.addProperty("name",42)
        assertThrows(IllegalArgumentException::class.java){LocalDiscoveryPortability.decode(corrupt)}
    }
    @Test fun eventDatesShowTheirWholeRangeAndSavedYearsStayVisible() {
        val event=LocalEvent("fixture-range","Festival",LocalEventTime("2026-10-16",allDay=true),end=LocalEventTime("2026-10-25",allDay=true))
        val label=eventTime(event,area);assertTrue(label.contains("16 Oct"));assertTrue(label.contains("25 Oct"))
        val year=java.time.LocalDate.now().year-1
        assertTrue(eventTime(event.copy(start=LocalEventTime("$year-10-16",allDay=true),end=null),area).contains(year.toString()))
    }
    @Test fun productionCalendarParserRunsNativelyOnAndroid() {
        val date=area.today().plusDays(1).toString().replace("-", "")
        val body="BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VEVENT\r\nUID:android-calendar\r\nSUMMARY:Workshop\r\nDTSTART;VALUE=DATE:$date\r\nRRULE:FREQ=DAILY;COUNT=2\r\nLOCATION:Sampleton\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n"
        val events=LocalCalendars.parse(body,"https://calendar.fixture.invalid/public.ics",System.currentTimeMillis(),area).events
        assertEquals(2,events.size);assertTrue(events.all {it.start.allDay});assertNotEquals(events[0].id,events[1].id)
    }
    @Test fun rememberedAreaPreferencesSurviveModelRecreationAndAreValidatedForExport() {
        assertEquals(area.id,repo.prefs.localArea)
        assertTrue(LocalAreaCodec.decode(repo.prefs.localAreas).any {it==area})
        repo.prefs.validate(JSONObject().put("localAreas",repo.prefs.localAreas).put("localArea",area.id))
        assertThrows(IllegalArgumentException::class.java){repo.prefs.validate(JSONObject().put("localAreas","[{\"id\":null}]"))}
    }
    private fun fixture(data:LocalExtraction,accessible:(String)->Boolean={true})=object:LocalDiscoveryBackend {
        override suspend fun areas(text:String)=listOf(area)
        override suspend fun directory(query:LocalDiscoveryQuery)=data
        override suspend fun identities(point:LocalPoint)=LocalExtraction()
        override suspend fun discover(query:LocalDiscoveryQuery)=emptyList<LocalWebHit>()
        override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
            if(source.kind!=LocalSourceKind.SOCIAL)return LocalExtraction()
            if(!accessible(source.url))throw SourceFailure(HealthStatus.UNAVAILABLE,"Fixture account is unavailable")
            return LocalExtraction(businesses=listOfNotNull(business),validEmpty=true)
        }
        override suspend fun account(url:String)=accessible(url)
    }
    @Test fun spacingRepairsReachCardsWithoutLettingInSimilarOrDistantNames() {
        fun row(id:String,name:String,offset:Double)=place.copy(
            id="fixture-spacing-$id",name=name,category="studio",description="",address="$id Example Street",locality=firstDeckArea.name,
            point=LocalPoint(firstDeckArea.point.latitude+offset,firstDeckArea.point.longitude),
            phones=emptyList(),websites=emptyList(),socials=emptyList(),sourceIds=listOf("fixture-spacing-$id"),evidence=emptyList())
        val found=row("11","Cloud Meadow Studios",.01)
        val distant=row("12","Cloud Meadow Workshops",2.0)
        val unrelated=row("13","Cloud Meadowbrook",.001)
        val data=LocalExtraction(businesses=listOf(unrelated,distant,found))
        ui.runOnIdle {
            model.localSearch.backend=fixture(data)
            model.localSearch.area(firstDeckArea)
            model.localSearch.text("cloudmeadow")
            model.localSearch.search(force=true)
        }
        show()
        ui.waitUntil(15_000){model.localSearch.state.value.run {businesses.isNotEmpty()&&!enriching&&!loading}}
        assertEquals(listOf(found.name),model.localSearch.state.value.businesses.map {it.name})
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasText(found.name))
        ui.onNodeWithText(found.name).assertIsDisplayed()
        evidence("spacing-deck")
        ui.runOnIdle {model.localSearch.text("\"cloudmeadow\"")}
        ui.waitUntil(5000){model.localSearch.state.value.businesses.isEmpty()}
        ui.runOnIdle {model.localSearch.text("cloudmeadowstudios")}
        ui.waitUntil(5000){model.localSearch.state.value.businesses.map {it.name}==listOf(found.name)}
        ui.onNodeWithText(found.name).assertIsDisplayed()
    }

    @Test fun joinedNameFindsAnUncachedCardWhenOnlyTheSpacedDirectoryQueryWorks() {
        val target=place.copy(id="fixture-catalog-name",name="Whole Foods Market",category="supermarket",description="",
            locality=firstDeckArea.name,address="45 Example Street",point=firstDeckArea.point,
            phones=emptyList(),websites=emptyList(),socials=emptyList(),sourceIds=listOf("fixture-catalog-name"),evidence=emptyList())
        val calls=java.util.concurrent.ConcurrentLinkedQueue<String>()
        val backend=object:LocalDiscoveryBackend by fixture(LocalExtraction()) {
            override suspend fun places(query:LocalDiscoveryQuery):LocalExtraction {
                val sent=LocalPlaceSources.photonName(query)
                calls.add(sent)
                return if(sent=="whole foods market")LocalExtraction(businesses=listOf(target))else LocalExtraction()
            }
        }
        ui.runOnIdle {
            model.localSearch.backend=backend
            model.localSearch.area(firstDeckArea)
            model.localSearch.text("wholefoodsmarket")
            model.localSearch.search(force=true)
        }
        show()
        ui.waitUntil(15_000){model.localSearch.state.value.run {calls.isNotEmpty()&&!enriching&&!loading}}
        assertEquals(listOf("whole foods market"),calls.toList())
        assertEquals(listOf(target.name),model.localSearch.state.value.businesses.map {it.name})
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasText(target.name))
        ui.onNodeWithText(target.name).assertIsDisplayed()
        evidence("spacing-catalog")
    }

    @Test fun coffeeSearchShowsCafesAndRetailersAndKeepsExplicitBypasses() {
        fun row(id:String,name:String,category:String,n:Int)=place.copy(id=id,name=name,category=category,address="$n Example Street",point=LocalPoint(area.point.latitude+n*.001,area.point.longitude),
            phones=emptyList(),websites=emptyList(),socials=emptyList(),sourceIds=listOf(id),evidence=emptyList())
        val cafe=row("fixture-coffee-cafe","Copper Cup","cafe",1)
        val retailer=row("fixture-coffee-store","Bean Counter","coffee store",2)
        val unrelated=row("fixture-coffee-unrelated","Copper Hardware","hardware store",3)
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(businesses=listOf(cafe,retailer,unrelated)));model.localSearch.text("coffee");model.localSearch.search(force=true)}
        show();ui.waitUntil(15_000){model.localSearch.state.value.businesses.isNotEmpty()&&!model.localSearch.state.value.enriching&&!model.localSearch.state.value.loading}
        evidence("coffee-first-deck-before-assert")
        assertEquals(setOf(cafe.id,retailer.id),model.localSearch.state.value.businesses.map {it.id}.toSet())
        assertEquals(2,model.localSearch.state.value.groups.size)
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasText(cafe.name))
        ui.onNodeWithText(cafe.name).assertIsDisplayed();evidence("coffee-cafe-card")
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasText(retailer.name))
        ui.onNodeWithText(retailer.name).assertIsDisplayed();evidence("coffee-retailer-card")
        for(query in listOf("coffee -cafe","\"coffee\"")) {
            ui.runOnIdle {model.localSearch.text(query)}
            ui.waitUntil(5000){model.localSearch.state.value.businesses.map {it.id}==listOf(retailer.id)}
            ui.onNodeWithText(retailer.name).assertIsDisplayed()
        }
    }
    @Test fun unitSwitchPreservesRadiusAndPersistsAcrossControllerRecreation() {
        ui.runOnIdle {model.localSearch.area(area.copy(radiusKm=25));model.localSearch.unit(LocalDistanceUnit.KILOMETRES)}
        show();ui.onNodeWithTag("Discovery area").performClick()
        // Remembered areas may fill the lazy list above the distance controls.
        ui.onNodeWithTag("Area picker").performScrollToNode(hasTestTag("Distance unit mi"))
        ui.onNodeWithTag("Distance unit mi").performClick()
        ui.onNodeWithTag("Area picker").performScrollToNode(hasText("Search radius · 15.5 mi"))
        ui.onNodeWithText("Search radius · 15.5 mi").assertIsDisplayed();evidence("miles")
        assertEquals(25,model.localSearch.state.value.area!!.radiusKm)
        assertEquals(LocalDistanceUnit.MILES,repo.prefs.localDistanceUnit)
        repo.prefs.validate(JSONObject().put("localDistanceUnit","mi"))
        assertThrows(IllegalArgumentException::class.java){repo.prefs.validate(JSONObject().put("localDistanceUnit","furlongs"))}
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    }
    @Test fun openingAnIndependentShopBeyondTheSearchLimitChecksOnlyItsAccount() {
        val names=listOf("Copper","Cedar","Willow","Harbor","Juniper","Aspen","Iris","Willowby","Compass","Birch","Lens")
        val shops=names.mapIndexed {i,name->
            val id="fixture-$name"
            place.copy(id=id,name="$name Books",sourceIds=listOf(id),category="bookstore",
                point=LocalPoint(area.point.latitude+.001*i,area.point.longitude),address="${100+i} Sample Street",
                websites=emptyList(),phones=emptyList(),socials=listOf("https://www.instagram.com/fixture_${name.lowercase()}"))
        }
        val reads=java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicInteger>()
        ui.runOnIdle {
            model.localSearch.backend=fixture(LocalExtraction(businesses=shops)){url->
                reads.computeIfAbsent(url){java.util.concurrent.atomic.AtomicInteger()}.incrementAndGet()
                true
            }
            model.localSearch.search(force=true)
        }
        show()
        val controller=model.localSearch
        ui.waitUntil(15_000){controller.state.value.let {!it.loading&&!it.enriching&&it.businesses.size==shops.size}}
        assertEquals(8,reads.size)
        val last=shops.last()
        assertFalse(reads.containsKey(last.socials.single()))
        assertTrue(controller.state.value.businesses.single {it.id==last.id}.socials.isEmpty())
        val card="Business ${last.id}"
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasTestTag(card))
        ui.onNodeWithTag(card).performClick()
        ui.waitUntil(8000){controller.state.value.businesses.single {it.id==last.id}.socials==last.socials}
        ui.onNode(hasContentDescription("Open Instagram account") and hasAnyAncestor(hasTestTag("Local detail viewport"))).performScrollTo().assertIsDisplayed()
        evidence("shop-outside-search-budget")
        ui.onNodeWithContentDescription("Close details").performClick()
        ui.onNodeWithTag(card).performClick()
        ui.onNode(hasContentDescription("Open Instagram account") and hasAnyAncestor(hasTestTag("Local detail viewport"))).performScrollTo().assertIsDisplayed()
        assertEquals(9,reads.size)
        assertTrue(reads.values.all {it.get()==1})
    }

    @Test fun anOpenCardPicksUpAPublisherThatArrivesAfterADirectoryLink() {
        val url="https://harborbooks.test/"
        val shop=place.copy(id="fixture-late-site",name="Harbor Books",category="bookstore",phones=emptyList(),
            sourceIds=listOf("fixture-late-site"),websites=listOf("https://www.yelp.com/biz/harborbooks"),socials=emptyList())
        val controller=model.localSearch
        val calls=java.util.Collections.synchronizedList(mutableListOf<String>())
        ui.runOnIdle {
            controller.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                    calls+=source.url
                    return LocalStructuredData.html("<img alt='Bookshelves' src='/shelves.jpg'>",source.url,
                        System.currentTimeMillis(),area,business)
                }
            }
            controller.search(force=true)
        }
        show()
        ui.waitUntil(10000){controller.state.value.let {!it.loading&&!it.enriching}}
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(shop)),area)}
        ui.waitUntil(8000){controller.state.value.businesses.any {it.id==shop.id}}
        ui.onNodeWithTag("Business "+shop.id).performClick()
        ui.onNodeWithTag("Business photos").assertDoesNotExist()
        runBlocking(Dispatchers.IO) {
            val copy=shop.copy(websites=listOf(url))
            repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(copy)),area)
        }
        ui.waitUntil(8000){ui.onAllNodesWithTag("Business photos").fetchSemanticsNodes().isNotEmpty()}
        assertEquals(listOf(url),calls)
    }

    @Test fun openingALateShopUsesItsWebsiteThenChecksTheDeclaredProfile() {
        val shop=place.copy(id="fixture-late",name="Harbor Books",category="bookstore",phones=emptyList(),
            sourceIds=listOf("fixture-late"),websites=listOf("https://harborbooks.test/"),socials=emptyList())
        val account="https://www.instagram.com/fixture_harborbooks"
        val calls=java.util.Collections.synchronizedList(mutableListOf<String>())
        val controller=model.localSearch
        ui.runOnIdle {
            controller.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                    calls+=source.url
                    return when(source.url) {
                        shop.websites.single()->LocalStructuredData.html("""<p>Follow us on:</p><p><a href="$account">Instagram</a></p>""",
                            source.url,System.currentTimeMillis(),area,business)
                        account->LocalExtraction(businesses=listOf(business!!))
                        else->LocalExtraction()
                    }
                }
            }
            controller.search(force=true)
        }
        show();ui.waitUntil(10_000){controller.state.value.let {!it.loading&&!it.enriching}}
        runBlocking(Dispatchers.IO) {repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(shop)),area)}
        ui.waitUntil(8000){controller.state.value.businesses.any {it.id==shop.id}}
        assertTrue(calls.isEmpty())
        ui.onNodeWithTag("Business ${shop.id}").performClick()
        ui.waitUntil(8000){controller.state.value.businesses.any {it.id==shop.id&&account in it.socials}}
        ui.onNode(hasContentDescription("Open Instagram account") and hasAnyAncestor(hasTestTag("Local detail viewport"))).performScrollTo().assertIsDisplayed()
        assertEquals(listOf(shop.websites.single(),account),calls)
        evidence("shop-site-to-profile")
    }

    @Test fun closingTheShopWhileAProfileIsInFlightDoesNotCacheOrPublishIt() {
        val link="https://www.instagram.com/fixture_pending"
        val shop=place.copy(id="fixture-pending",websites=emptyList(),phones=emptyList(),socials=listOf(link))
        val controller=model.localSearch
        val started=CompletableDeferred<Unit>()
        val finish=CompletableDeferred<Unit>()
        val stopped=CompletableDeferred<Unit>()
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(shop)),area)}
        ui.runOnIdle {
            controller.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction()) {
                override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                    currentCoroutineContext().job.invokeOnCompletion {stopped.complete(Unit)}
                    started.complete(Unit)
                    withContext(NonCancellable){finish.await()}
                    return LocalExtraction(businesses=listOf(shop.copy(hours="Monday 8am to 4pm")))
                }
            }
            controller.inspectAccounts(shop.id)
        }
        try {
            ui.waitUntil(5000){started.isCompleted}
            ui.runOnIdle {controller.stopAccounts()}
        }finally {finish.complete(Unit)}
        ui.waitUntil(5000){stopped.isCompleted}
        runBlocking(Dispatchers.IO) {
            assertNull(repo.localDiscovery.cache(controller.accountKey(link)))
            assertEquals(shop.hours,repo.localDiscovery.business(shop.id)?.hours)
        }
        assertFalse(controller.state.value.businesses.any {it.id==shop.id&&it.socials.isNotEmpty()})
    }

    @Test fun profileEnrichmentFailureDoesNotEraseAStillReadableAccount() {
        val shop=place.copy(id="fixture-positive",websites=emptyList(),socials=listOf("https://www.instagram.com/fixture_readable"))
        val controller=model.localSearch
        val calls=java.util.concurrent.atomic.AtomicInteger()
        runBlocking(Dispatchers.IO){repo.localDiscovery.cache(controller.accountKey(shop.socials.single()),"usable",3600000)}
        ui.runOnIdle {
            controller.backend=fixture(LocalExtraction(businesses=listOf(shop))){calls.incrementAndGet();false}
            controller.search(force=true)
        }
        show();ui.waitUntil(10_000){controller.state.value.let {!it.loading&&!it.enriching&&it.businesses.isNotEmpty()}}
        assertEquals(1,calls.get())
        assertEquals(shop.socials,controller.state.value.businesses.single().socials)
        ui.onNodeWithTag("Business ${shop.id}").performClick()
        ui.onNode(hasContentDescription("Open Instagram account") and hasAnyAncestor(hasTestTag("Local detail viewport"))).performScrollTo().assertIsDisplayed()
        assertEquals(1,calls.get())
    }

    @Test fun listedAccountsOpenRecentPostsAndReturnToTheSameBusiness() {
        val links=listOf("https://www.facebook.com/HarborBooks","https://www.instagram.com/harbor_books/",
            "https://x.com/harborbooks","https://www.tiktok.com/@harborbooks","https://www.youtube.com/user/HarborBooks",
            "https://www.linkedin.com/company/harbor-books","https://www.facebook.com/100012348912345")
        val shop=place.copy(id="fixture-social",name="Harbor Books",category="bookstore",websites=emptyList(),
            description="Independent books and stationery.",phones=emptyList(),socials=links,sourceIds=listOf("fixture-social"))
        val controller=model.localSearch
        val target=requireNotNull(repo.routes.recognize(links[2]))
        val now=System.currentTimeMillis()
        val notice=Post("123",Platform.X,"https://x.com/harborbooks/status/123","Harbor Books",
            "Closed today for repairs. Back tomorrow at noon.",publishedAt=now)
        val profiles=businessAccounts(repo.routes,listOf(links[2]),links+notice.canonicalUrl+"https://www.facebook.com/login")
        assertEquals(profiles.toString(),7,profiles.size)
        assertEquals(target,profiles.single {it.readable}.target)
        val initial=repo.prefs.activePlatform
        val selected=repo.prefs.selected.filterNot {it==Platform.X}.ifEmpty {listOf(Platform.FACEBOOK)}
        ui.runOnIdle {
            if(model.screen.value.platform==Platform.X){model.platform(Platform.FACEBOOK,false);model.section("discover")}
            repo.prefs.selected=selected
            // Use a completed reader page so this fixture never requests a real account.
            val pages=AntiSocialViewModel::class.java.getDeclaredField("pages").apply {isAccessible=true}.get(model) as PageMemory
            pages.put(target,Page(listOf(notice),profile=Profile(target,shop.name)))
            assertTrue(pages.fresh(target))
            controller.backend=fixture(LocalExtraction(businesses=listOf(shop))){false}
            controller.search(force=true)
        }
        val active=repo.prefs.activePlatform
        show();ui.waitUntil(12_000){controller.state.value.let {!it.loading&&!it.enriching&&it.businesses.any {b->b.id==shop.id}}}
        assertTrue(controller.state.value.businesses.single().socials.isEmpty())
        ui.onNodeWithTag("Business ${shop.id}").performClick()
        ui.onNodeWithContentDescription("View YouTube videos").performScrollTo().assertIsDisplayed()
        ui.onAllNodesWithContentDescription("Try Facebook account").assertCountEquals(2)
        evidence("shop-destinations")
        ui.onNodeWithContentDescription("Copy Instagram link").performScrollTo().performClick()
        ui.runOnIdle {
            val clipboard=ui.activity.getSystemService(android.content.ClipboardManager::class.java)
            assertEquals(repo.routes.recognize(links[1])!!.canonicalUrl,clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            assertEquals("discover",model.screen.value.section)
        }
        ui.onNodeWithContentDescription("Try X account").performScrollTo().performClick()
        ui.waitUntil(5000){model.screen.value.target==target}
        // On a short landscape display the profile fills the initial viewport.
        // Find the list by its own actions. Its heading leaves the composition as we scroll.
        val updates = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        ui.onNode(updates).performScrollToNode(hasText(notice.body,substring=true))
        ui.onNodeWithText(notice.body,substring=true).performScrollTo().assertIsDisplayed()
        assertEquals(active,repo.prefs.activePlatform);assertEquals(selected,repo.prefs.selected)
        evidence("shop-native-post")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Try X account").assertIsDisplayed()
        assertEquals("discover",model.screen.value.section)
        evidence("shop-back")
        ui.runOnIdle {controller.save(controller.state.value.groups.single())}
        ui.waitUntil(5000){shop.id in controller.state.value.saved}
        val saved=runBlocking(Dispatchers.IO){repo.localDiscovery.savedCopies(listOf(shop.id)).getValue(shop.id).business!!}
        assertEquals(7,businessAccounts(repo.routes,emptyList(),saved.socials).size)
        ui.runOnIdle {
            model.section("saved")
            model.openBusinessLink(target.canonicalUrl,saved)
            assertEquals(target,model.screen.value.target)
            assertTrue(model.back())
            assertEquals("saved",model.screen.value.section)
            assertEquals(saved,model.screen.value.returningBusiness)
            repo.prefs.activePlatform=initial
        }
        ui.onNodeWithContentDescription("Try X account").performScrollTo().assertIsDisplayed()
    }

    @Test fun photoAccountsFromBusinessesShowNewestCaptionsBeforeTheOptionalGrid() {
        val target=requireNotNull(repo.routes.recognize("https://www.instagram.com/harbor_books/"))
        val today=Post("AbC123",Platform.INSTAGRAM,"https://www.instagram.com/p/AbC123/","Harbor Books",
            "We are closing at noon today.",publishedAt=System.currentTimeMillis())
        val older=today.copy(id="Def456",canonicalUrl="https://www.instagram.com/p/Def456/",
            body="Saturday book club",publishedAt=today.publishedAt!!-86_400_000L)
        ui.runOnIdle {
            val pages=AntiSocialViewModel::class.java.getDeclaredField("pages").apply {isAccessible=true}.get(model) as PageMemory
            pages.put(target,Page(listOf(older,today),profile=Profile(target,"Harbor Books")))
            model.openBusinessLink(target.canonicalUrl)
        }
        ui.onNodeWithTag("Instagram profile grid").assertDoesNotExist()
        ui.onNodeWithText(today.body,substring=true).assertIsDisplayed()
        evidence("shop-instagram-caption")
        ui.onNodeWithContentDescription("Show photo grid").performClick()
        ui.onNodeWithTag("Instagram profile grid").assertIsDisplayed()
        ui.onNodeWithContentDescription("Show posts with captions").performClick()
        ui.onNodeWithText(today.body,substring=true).assertIsDisplayed()
        ui.runOnIdle {assertTrue(model.back());model.open(target)}
        ui.onNodeWithTag("Instagram profile grid").assertIsDisplayed()
    }

    @Test fun shopVideoPickerRetriesAndOpensOnlyDistinctPublicVideos() {
        val channel=requireNotNull(repo.routes.recognize("https://www.youtube.com/user/HarborBooks"))
        val video=Post("Abc12defg34",Platform.YOUTUBE,"https://youtu.be/Abc12defg34","Harbor Books","",
            title="Holiday hours and curbside pickup",publishedAt=Instant.parse("2025-12-20T12:00:00Z").toEpochMilli())
        val earlier=video.copy(id="Abc12defg35",canonicalUrl=YouTubeUrls.canonical("Abc12defg35"),title="Book club",publishedAt=Instant.parse("2025-12-12T12:00:00Z").toEpochMilli())
        val filtered=businessVideoPosts(listOf(earlier,video.copy(preview=true),video,
            video.copy(canonicalUrl=YouTubeUrls.canonical(video.id)),video.copy(canonicalUrl=channel.canonicalUrl)))
        assertEquals(listOf(video,earlier),filtered)
        var attempts=0
        var opened=""
        val repository=repo
        ui.runOnIdle {ui.activity.setContent {ReaderTheme(androidx.compose.foundation.isSystemInDarkTheme()){
            BusinessVideos(channel,repository,onDismiss={},onOpen={opened=it}) {
                if(++attempts==1)throw SourceFailure(HealthStatus.UNAVAILABLE,"No uploads")
                filtered
            }
        }}}
        ui.onNodeWithText("Try again").performClick()
        ui.onNodeWithText(video.title).assertIsDisplayed()
        evidence("shop-videos")
        ui.onNodeWithText(video.title).performClick()
        assertEquals(2,attempts);assertEquals(YouTubeUrls.canonical(video.id),opened)
    }

    @Test fun unavailableAccountsStayOutOfCardsAndContactActionsUseDialAndEmail() {
        val value=place.copy(id="fixture-contact",phones=listOf("+1 (202) 555-0100"),emails=listOf("hello@library.fixture.invalid"),socials=listOf("https://www.facebook.com/fixtureLiveBusiness","https://www.facebook.com/fixtureDeadBusiness"))
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(businesses=listOf(value))){!it.contains("Dead")};model.localSearch.search(force=true)}
        show();ui.waitUntil(10000){!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching&&model.localSearch.state.value.businesses.any {it.id==value.id}}
        assertEquals(listOf(value.socials.first()),model.localSearch.state.value.businesses.first {it.id==value.id}.socials)
        ui.onAllNodesWithContentDescription("Open Facebook account").assertCountEquals(1)
        ui.onNodeWithTag("Business ${value.id}").performClick();evidence("contact-after-open");ui.onNodeWithText("Phone").assertIsDisplayed();ui.onNodeWithText("Email").assertIsDisplayed();evidence("contact-details")
        ui.onNodeWithText("Social updates").performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription("Try Facebook account").performScrollTo().assertIsDisplayed()
        ui.onAllNodesWithContentDescription("Copy Facebook link").assertCountEquals(2)
        ui.onAllNodes(hasContentDescription("Open Facebook account") and hasAnyAncestor(hasTestTag("Local detail viewport"))).assertCountEquals(1)
        evidence("shop-unconfirmed-link")
        ui.onNodeWithText("Phone").performScrollTo()
        val instrumentation=InstrumentationRegistry.getInstrumentation();val intent=java.util.concurrent.atomic.AtomicReference<android.content.Intent>()
        val monitor=object:android.app.Instrumentation.ActivityMonitor(){override fun onStartActivity(value:android.content.Intent):android.app.Instrumentation.ActivityResult? {
            if(value.action in setOf(android.content.Intent.ACTION_DIAL,android.content.Intent.ACTION_SENDTO)){intent.set(value);return android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_CANCELED,null)};return null
        }}
        instrumentation.addMonitor(monitor)
        try {
            ui.onNodeWithText("+1 (202) 555-0100").performClick();ui.waitUntil {intent.get()!=null};assertEquals(android.content.Intent.ACTION_DIAL,intent.get().action);assertEquals("tel:+12025550100",intent.get().dataString)
            intent.set(null);ui.onNodeWithText("hello@library.fixture.invalid").performClick();ui.waitUntil {intent.get()!=null};assertEquals(android.content.Intent.ACTION_SENDTO,intent.get().action);assertEquals("mailto:hello@library.fixture.invalid",intent.get().dataString)
        }finally {instrumentation.removeMonitor(monitor)}
    }
    @Test fun legacyDuplicatesAreReconciledWithoutRewritingASavedCopy():Unit=runBlocking {
        val name="business-merge-${System.nanoTime()}.db";val store=LocalDiscoveryStore(ui.activity,databaseName=name)
        val a=place.copy(id="fixture-old-a",name="Acorn Diner",address="1819 N Example Park Blvd, Sampleton",point=null,locality="Sampleton")
        val b=a.copy(id="fixture-old-b",name="The Acorn Diner",address="1819 North Example Park Boulevard, Sampleton, FL",socials=listOf("https://www.instagram.com/burger/"))
        try {withContext(Dispatchers.IO) {
            store.save(a)
            for(p in listOf(a,b))store.writableDatabase.insertOrThrow("records",null,android.content.ContentValues().apply {put("id",p.id);put("kind","business");put("payload",com.google.gson.Gson().toJson(p));put("checked",System.currentTimeMillis());put("expires",System.currentTimeMillis()+86400000)})
            store.reconcile(area);assertEquals(1,store.businesses(area).size);assertEquals((a.socials+b.socials).toSet(),store.businesses(area).single().socials.toSet())
            assertEquals(a,store.businesses(null,true).single())
        }}finally {store.close();ui.activity.deleteDatabase(name)}
    }
    @Test fun escapedCalendarDuplicatesReconcileLocallyWithoutRenewingOrRewritingSavedCopies():Unit=runBlocking {
        val name="event-merge-${System.nanoTime()}.db";val store=LocalDiscoveryStore(ui.activity,databaseName=name)
        val now=System.currentTimeMillis();val link="https://events.fixture.invalid/event/trick-or-treat/"
        val a=LocalEvent("fixture-event-old","Downtown Sampleton Trick or Treat",LocalEventTime("2026-10-24T11:00-03:00"),venue="Downtown Sampleton, E Garden Avenue, Sampleton",locality="Sampleton",urls=listOf(link),sourceIds=listOf("calendar-one"),checkedAt=now-100,
            evidence=listOf(LocalDiscoveryIdentity.evidence("start","2026-10-24T11:00-03:00",link,now-100,LocalEvidenceKind.CALENDAR)))
        val b=a.copy(id="fixture-event-web",start=LocalEventTime("2026-10-24T11:00-04:00"),venue="Downtown Sampleton",sourceIds=listOf("web-one"),checkedAt=now,price="Free")
        try {withContext(Dispatchers.IO) {
            store.save(a)
            for(e in listOf(a,b))store.writableDatabase.insertOrThrow("records",null,android.content.ContentValues().apply {put("id",e.id);put("kind","event");put("payload",com.google.gson.Gson().toJson(e));put("checked",e.checkedAt);put("expires",now+60000)})
            store.reconcileEvents()
            val result=store.events().single();assertEquals(a.id,result.id);assertEquals(b.start,result.start);assertEquals("Free",result.price);assertEquals(2,result.sourceIds.size)
            assertEquals(a,store.events(true).single())
            store.readableDatabase.rawQuery("SELECT expires FROM records WHERE id=?",arrayOf(a.id)).use {it.moveToFirst();assertEquals(now+60000,it.getLong(0))}
            store.ingest(LocalExtraction(events=listOf(b.copy(checkedAt=now+1000,price="$5"))),area)
            assertEquals("$5",store.events().single().price);assertEquals(a,store.events(true).single())
        }}finally {store.close();ui.activity.deleteDatabase(name)}
    }
    @Test fun sourceQueueRetainsNewCandidatesAndLaterOwnerBindingsWithoutLosingBackoff():Unit=runBlocking {
        val name="source-queue-${System.nanoTime()}.db";val store=LocalDiscoveryStore(ui.activity,databaseName=name)
        try {withContext(Dispatchers.IO) {
            store.ingest(LocalExtraction(businesses=listOf(place)),area)
            repeat(300){i->store.offerSource(area,LocalPublisherSource("https://source$i.fixture.invalid/",nextCheckAt=123456,failures=2))}
            val url="https://source299.fixture.invalid/"
            store.offerSource(area,LocalPublisherSource(url,businessId=place.id,label="Official site"))
            assertEquals(300,store.sources(area).size)
            val linked=store.sources(area).single {it.url==url}
            assertEquals(place.id,linked.businessId);assertEquals(123456L,linked.nextCheckAt);assertEquals(2,linked.failures)
        }}finally {store.close();ui.activity.deleteDatabase(name)}
    }
    @Test fun socialConnectionsBecomeAvailableWhileSlowSupplementalPagesAreStillPending() {
        val gate=CompletableDeferred<Unit>();val started=java.util.concurrent.atomic.AtomicInteger()
        val value=place.copy(socials=listOf("https://www.facebook.com/library_fixture"))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(value))) {
            override suspend fun enrich(query:LocalDiscoveryQuery,businesses:List<LocalBusiness>,onData:suspend (LocalExtraction)->Unit){started.incrementAndGet();gate.await()}
            override suspend fun refine(query:LocalDiscoveryQuery,business:LocalBusiness):List<LocalWebHit>{started.incrementAndGet();gate.await();return emptyList()}
        };model.localSearch.text("Community Library");model.localSearch.search(force=true)}
        try {
            ui.waitUntil(8000){started.get()==2&&model.localSearch.state.value.businesses.any {it.id==value.id&&it.socials.isNotEmpty()}}
            assertTrue(model.localSearch.state.value.enriching)
            show();ui.onNodeWithContentDescription("Open Facebook account").assertIsDisplayed();evidence("social-while-enriching")
        }finally {gate.complete(Unit);ui.runOnIdle {model.localSearch.stop()}}
    }
    @Test fun openEventDetailsFollowTheFreshestRecordWithoutReopeningTheSheet() {
        val at=System.currentTimeMillis()
        val event=LocalEvent("fixture-live-event","Neighborhood workshop",LocalEventTime(area.today().plusDays(1).toString(),allDay=true),venue="Community Library",locality="Sampleton",price="$12",sourceIds=listOf("fixture-occurrence"),checkedAt=at)
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(events=listOf(event)),area)}
        ui.runOnIdle {model.localSearch.mode(LocalSearchMode.EVENTS)};show()
        ui.waitUntil {model.localSearch.state.value.events.any {it.id==event.id}}
        ui.onNodeWithText(event.title).performClick();ui.onNodeWithText("$12").assertIsDisplayed()
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(events=listOf(event.copy(price="$8",status="rescheduled",modifiedAt=at+1000,checkedAt=at+1000))),area)}
        ui.waitUntil {ui.onAllNodesWithText("$8").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("$8").assertIsDisplayed();ui.onNodeWithText("rescheduled").assertIsDisplayed();evidence("updated-event-details")
    }
    @Test fun aFastPublisherCardDoesNotWaitForUnrelatedSlowDiscoveryLanes() {
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=emptyList<LocalArea>()
            override suspend fun directory(query:LocalDiscoveryQuery):LocalExtraction {delay(5000);return LocalExtraction()}
            override suspend fun identities(point:LocalPoint):LocalExtraction {delay(5000);return LocalExtraction()}
            override suspend fun discover(query:LocalDiscoveryQuery)=emptyList<LocalWebHit>()
            override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend (List<LocalWebHit>)->Unit){onHits(listOf(LocalWebHit("https://fast.fixture.invalid/","Fast library")));delay(20_000)}
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?)=LocalExtraction(businesses=listOf(place))
            override suspend fun account(url:String)=true
        };model.localSearch.search(force=true)}
        try {ui.waitUntil(5000){model.localSearch.state.value.businesses.any {it.id==place.id}&&!model.localSearch.state.value.loading&&model.localSearch.state.value.enriching}}
        catch(e:Exception){throw AssertionError("Publisher delivery: "+model.localSearch.state.value.let {"loading=${it.loading}; names=${it.businesses.map {b->b.name}}; coverage=${it.coverage}"},e)}
        ui.runOnIdle {model.localSearch.stop()}
    }
    @Test fun readyCardQuietlyReceivesVisitDetailsAndItsSavedCopyRetainsThem() {
        val deliver=CompletableDeferred<Unit>()
        val menu="https://library.fixture.invalid/menu"
        val enriched=place.copy(phones=listOf("2025550101"),checkedAt=place.checkedAt+1000,evidence=listOf(LocalDiscoveryIdentity.evidence("menu",menu,place.websites.first(),place.checkedAt+1000,LocalEvidenceKind.PUBLISHER)))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(place))) {
            override suspend fun enrich(query:LocalDiscoveryQuery,businesses:List<LocalBusiness>,onData:suspend (LocalExtraction)->Unit){deliver.await();onData(LocalExtraction(businesses=listOf(enriched)))}
        };model.localSearch.search(force=true)}
        show();ui.waitUntil(10_000){model.localSearch.state.value.businesses.any {it.id==place.id}&&!model.localSearch.state.value.loading&&model.localSearch.state.value.enriching}
        ui.onNodeWithText("Finding public information…").assertDoesNotExist()
        ui.onNodeWithTag("Business ${place.id}").performClick();ui.onNodeWithText("Menu").assertDoesNotExist()
        ui.runOnIdle {deliver.complete(Unit)}
        ui.waitUntil(10_000){model.localSearch.state.value.businesses.any {LocalBusinessDetails.facts(it).any {f->f.value==menu}}&&!model.localSearch.state.value.enriching}
        ui.onNodeWithText("Menu").performScrollTo().assertIsDisplayed();evidence("enriched-details")
        ui.onNodeWithText("Save local copy").assertIsDisplayed().performClick()
        ui.waitUntil {place.id in model.localSearch.state.value.saved}
        runBlocking(Dispatchers.IO){assertTrue(repo.localDiscovery.businesses(null,true).first {it.id==place.id}.evidence.any {it.field=="menu"&&it.value==menu})}
    }
    @Test fun dismissingAnAreaLookupDropsItsLateFailureAndLeavesTheCurrentDeckAlone() {
        val started=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        val returned=CompletableDeferred<Unit>()
        try {
            ui.runOnIdle {
                model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction()) {
                    override suspend fun areas(text:String):List<LocalArea> {
                        started.complete(Unit)
                        withContext(NonCancellable){release.await();returned.complete(Unit)}
                        error("Obsolete area lookup")
                    }
                }
                model.localSearch.findArea("Example City")
            }
            runBlocking {withTimeout(5000){started.await()}}
            ui.runOnIdle {model.localSearch.cancelAreaLookup()}
            release.complete(Unit)
            runBlocking {withTimeout(5000){returned.await()}}
            ui.waitForIdle()
            val state=model.localSearch.state.value
            assertFalse(state.lookingUpArea)
            assertTrue(state.choices.isEmpty())
            assertNull(state.areaMessage)
            assertNull(state.message)
            assertEquals(area,state.area)
        }finally {release.complete(Unit)}
    }

    @Test fun aNewQueryReordersOverlappingBusinessesByRelevance() {
        val near=place.copy(keywords=listOf("cobalt"))
        val named=place.copy(id="fixture-cobalt",name="Cobalt Works",address="20 Example Road",point=area.point.copy(latitude=area.point.latitude+0.01),
            websites=emptyList(),socials=emptyList(),phones=emptyList(),sourceIds=listOf("fixture-cobalt"))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(near,named)),area)}
        ui.waitUntil(10_000){model.localSearch.state.value.groups.size==2}
        assertEquals(near.id,model.localSearch.state.value.groups.first().primary.id)
        ui.runOnIdle {model.localSearch.text("cobalt")}
        ui.waitUntil(10_000){model.localSearch.state.value.groups.firstOrNull()?.primary?.id==named.id}
        assertEquals(listOf(named.id,near.id),model.localSearch.state.value.businesses.map {it.id})
    }

    @Test fun laterCloserBusinessesAppendWithoutMovingTheCardAlreadyBeingRead() {
        val deliver=CompletableDeferred<Unit>()
        val first=place.copy(point=LocalPoint(-37.83,144.96))
        val later=place.copy(id="fixture-near",name="Neighbourhood Library",address="20 Main St, Sampleton",sourceIds=listOf("fixture-near"))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(first))) {
            override suspend fun enrich(query:LocalDiscoveryQuery,businesses:List<LocalBusiness>,onData:suspend (LocalExtraction)->Unit){deliver.await();onData(LocalExtraction(businesses=listOf(later)))}
        };model.localSearch.search(force=true)}
        ui.waitUntil(10_000){model.localSearch.state.value.businesses.isNotEmpty()&&!model.localSearch.state.value.loading&&model.localSearch.state.value.enriching}
        ui.runOnIdle {deliver.complete(Unit)}
        try {ui.waitUntil(10_000){model.localSearch.state.value.businesses.size==2&&!model.localSearch.state.value.enriching}}
        catch(e:Exception){throw AssertionError("Later delivery: foreground=${repo.gateway.hasForegroundRequests}; "+model.localSearch.state.value.let {"loading=${it.loading}; enriching=${it.enriching}; ids=${it.businesses.map {b->b.id}}; coverage=${it.coverage}"},e)}
        assertEquals(listOf(first.id,later.id),model.localSearch.state.value.businesses.map {it.id})
    }
    @Test fun changingTheQueryRejectsEvenALateUncooperativeEnrichmentCallback() {
        val started=CompletableDeferred<Unit>();val deliver=CompletableDeferred<Unit>();val finished=CompletableDeferred<Unit>()
        val late=place.copy(id="fixture-late",name="Late unrelated result",address="99 Side St, Sampleton",point=LocalPoint(-37.84,144.97),sourceIds=listOf("fixture-late"))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(place))) {
            override suspend fun enrich(query:LocalDiscoveryQuery,businesses:List<LocalBusiness>,onData:suspend (LocalExtraction)->Unit){started.complete(Unit);withContext(NonCancellable){deliver.await();try {onData(LocalExtraction(businesses=listOf(late)))}finally {finished.complete(Unit)}}}
        };model.localSearch.search(force=true)}
        try {ui.waitUntil(10_000){started.isCompleted}}
        catch(e:Exception){throw AssertionError("Background startup: foreground=${repo.gateway.hasForegroundRequests}, state=${model.localSearch.state.value}",e)}
        ui.runOnIdle {model.localSearch.text("different query")}
        deliver.complete(Unit);runBlocking {withTimeout(3000){finished.await()}}
        ui.waitUntil(3000){model.localSearch.state.value.businesses.isEmpty()&&!model.localSearch.state.value.enriching}
        runBlocking(Dispatchers.IO){assertNull(repo.localDiscovery.business(late.id))}
    }
    @Test fun queryChangeRejectsABatchAlreadyWaitingForTheStore() {
        val started=CompletableDeferred<Unit>();val deliver=CompletableDeferred<Unit>();val finished=CompletableDeferred<Unit>()
        val waiter=java.util.concurrent.atomic.AtomicReference<Thread?>()
        val held=java.util.concurrent.CountDownLatch(1);val unlock=java.util.concurrent.CountDownLatch(1)
        val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
        val late=place.copy(id="fixture-store-waiter",name="Late unrelated result",sourceIds=listOf("fixture-store-waiter"))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(place))) {
            override suspend fun enrich(query:LocalDiscoveryQuery,businesses:List<LocalBusiness>,onData:suspend (LocalExtraction)->Unit){started.complete(Unit);withContext(NonCancellable+Dispatchers.IO){deliver.await();waiter.set(Thread.currentThread());try {onData(LocalExtraction(businesses=listOf(late)))}finally {finished.complete(Unit)}}}
        };model.localSearch.search(force=true)}
        try {
            ui.waitUntil(10_000){started.isCompleted};ui.waitForIdle()
            worker.submit {synchronized(repo.localDiscovery){held.countDown();check(unlock.await(8,java.util.concurrent.TimeUnit.SECONDS))}}
            assertTrue(held.await(2,java.util.concurrent.TimeUnit.SECONDS));deliver.complete(Unit)
            // Observe the actual monitor wait; never assume that a timer placed
            // an IO callback on a particular side of the query-change action.
            ui.waitUntil(3000){waiter.get()?.let {thread->thread.state==Thread.State.BLOCKED&&thread.stackTrace.any {it.className==LocalDiscoveryStore::class.java.name&&it.methodName=="ingest"}}==true}
            ui.runOnIdle {model.localSearch.text("different query")};unlock.countDown()
            runBlocking {withTimeout(3000){finished.await()}}
            runBlocking(Dispatchers.IO){assertNull("A batch queued before cancellation must recheck at the store boundary",repo.localDiscovery.business(late.id))}
        }finally {unlock.countDown();deliver.complete(Unit);worker.shutdownNow();assertTrue(worker.awaitTermination(3,java.util.concurrent.TimeUnit.SECONDS))}
    }
    @Test fun queryChangeRejectsPublisherHintsAlreadyWaitingForTheStore() {
        val started=CompletableDeferred<Unit>();val deliver=CompletableDeferred<Unit>();val finished=CompletableDeferred<Unit>()
        val waiter=java.util.concurrent.atomic.AtomicReference<Thread?>()
        val held=java.util.concurrent.CountDownLatch(1);val unlock=java.util.concurrent.CountDownLatch(1)
        val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
        val stale="https://stale-publisher.fixture.invalid/calendar";val fresh="https://current-publisher.fixture.invalid/calendar"
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(place)),area);repo.localDiscovery.save(place)}
        val before=java.util.concurrent.atomic.AtomicReference<LocalBusiness?>()
        val revision=java.util.concurrent.atomic.AtomicLong(-1)
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
            override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit) {
                started.complete(Unit);withContext(NonCancellable+Dispatchers.IO){deliver.await();waiter.set(Thread.currentThread());try {onHits(listOf(LocalWebHit(stale,"Old calendar")))}finally {finished.complete(Unit)}}
            }
        };model.localSearch.search(force=true)}
        try {
            ui.waitUntil(10_000){started.isCompleted};ui.waitForIdle()
            worker.submit {synchronized(repo.localDiscovery){before.set(repo.localDiscovery.business(place.id));revision.set(repo.localDiscovery.revision.value);held.countDown();check(unlock.await(8,java.util.concurrent.TimeUnit.SECONDS))}}
            assertTrue(held.await(2,java.util.concurrent.TimeUnit.SECONDS));deliver.complete(Unit)
            ui.waitUntil(3000){waiter.get()?.let {t->t.state==Thread.State.BLOCKED&&t.stackTrace.any {it.className==LocalDiscoveryStore::class.java.name&&it.methodName=="offerSources"}}==true}
            ui.runOnIdle {model.localSearch.text("new query")};unlock.countDown();runBlocking {withTimeout(3000){finished.await()}}
            runBlocking(Dispatchers.IO) {
                assertTrue("An obsolete source-only callback must not commit",repo.localDiscovery.sources(area).none {it.url==stale})
                assertEquals(before.get(),repo.localDiscovery.business(place.id));assertEquals(revision.get(),repo.localDiscovery.revision.value)
                assertTrue(place.id in repo.localDiscovery.savedIds())
            }
            ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit){onHits(listOf(LocalWebHit(fresh,"Current calendar")))}
            };model.localSearch.search(force=true)}
            ui.waitUntil(5000){repo.localDiscovery.sources(area).any {it.url==fresh}}
        }finally {unlock.countDown();deliver.complete(Unit);worker.shutdownNow();assertTrue(worker.awaitTermination(3,java.util.concurrent.TimeUnit.SECONDS))}
    }
    @Test fun closingAMenuRejectsFactsAlreadyWaitingForTheStore() {
        val owner=place.copy(category="restaurant",hours="Monday 9am - 5pm")
        val changed=owner.copy(hours="Monday 1am - 11pm",checkedAt=owner.checkedAt+1000,evidence=listOf(LocalDiscoveryIdentity.evidence("hours","Monday 1am - 11pm",owner.websites.single(),owner.checkedAt+1000,LocalEvidenceKind.PUBLISHER)))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(owner)),area);repo.localDiscovery.save(owner)}
        val before=runBlocking(Dispatchers.IO){repo.localDiscovery.business(owner.id)}
        val started=CompletableDeferred<Unit>();val deliver=CompletableDeferred<Unit>()
        val waiter=java.util.concurrent.atomic.AtomicReference<Thread?>()
        val held=java.util.concurrent.CountDownLatch(1);val unlock=java.util.concurrent.CountDownLatch(1)
        val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                started.complete(Unit);withContext(NonCancellable+Dispatchers.IO){deliver.await()};return LocalExtraction(businesses=listOf(changed))
            }
        };model.localSearch.menu(owner)}
        try {
            ui.waitUntil(5000){started.isCompleted}
            worker.submit {synchronized(repo.localDiscovery){held.countDown();check(unlock.await(8,java.util.concurrent.TimeUnit.SECONDS))}}
            assertTrue(held.await(2,java.util.concurrent.TimeUnit.SECONDS));deliver.complete(Unit)
            ui.waitUntil(3000){Thread.getAllStackTraces().entries.firstOrNull {(t,frames)->t.state==Thread.State.BLOCKED&&frames.any {it.className==LocalDiscoveryStore::class.java.name&&it.methodName=="ingest"}}?.key?.also {waiter.set(it)}!=null}
            ui.runOnIdle {model.localSearch.stopMenu()};unlock.countDown()
            ui.waitUntil(5000){waiter.get()?.state!=Thread.State.BLOCKED}
            runBlocking(Dispatchers.IO){assertEquals(before,repo.localDiscovery.business(owner.id));assertTrue(owner.id in repo.localDiscovery.savedIds())}
            assertNull(model.localSearch.state.value.menuLoading)
        }finally {unlock.countDown();deliver.complete(Unit);worker.shutdownNow();assertTrue(worker.awaitTermination(3,java.util.concurrent.TimeUnit.SECONDS))}
    }
    @Test fun compoundEventSearchRendersItsUsefulAlternativeAndExcludesCancelledRecords() {
        val positive=LocalEvent("fixture-flight","Spaceflight viewing",LocalEventTime(area.today().plusDays(1).toString(),allDay=true),address=place.address,locality=area.name,point=area.point)
        val cancelled=positive.copy(id="fixture-cancelled",title="Cancelled spaceflight viewing")
        val unrelated=positive.copy(id="fixture-unrelated",title="Rocket sculpture exhibition")
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(events=listOf(positive,cancelled,unrelated)));model.localSearch.mode(LocalSearchMode.EVENTS);model.localSearch.text("rocket launches -cancelled");model.localSearch.search(force=true)}
        ui.waitUntil(8000){model.localSearch.state.value.events.isNotEmpty()}
        assertEquals(listOf(positive.id),model.localSearch.state.value.events.map {it.id})
        ui.onNodeWithText(positive.title).assertIsDisplayed();ui.onNodeWithText(cancelled.title).assertDoesNotExist();ui.onNodeWithText(unrelated.title).assertDoesNotExist()
        evidence("compound-event-subject-and-minus-exclusion")
    }
    @Test fun aWiderCalendarWindowRefetchesAHealthyRangeLimitedSource() {
        val calendar=LocalPublisherSource("https://calendar.fixture.invalid/api/2/events",LocalSourceKind.LOCALIST,label="Library events")
        val count=java.util.concurrent.atomic.AtomicInteger()
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(sources=listOf(calendar))) {
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                count.incrementAndGet();return LocalExtraction(validEmpty=true)
            }
        };model.localSearch.mode(LocalSearchMode.EVENTS);model.localSearch.window(LocalEventWindow.WEEK);model.localSearch.search()}
        ui.waitUntil(10_000){count.get()>0&&!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
        val before=count.get()
        ui.runOnIdle {model.localSearch.window(LocalEventWindow.MONTH);model.localSearch.search()}
        ui.waitUntil(10_000){count.get()>before&&!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
        assertTrue(model.localSearch.state.value.coverage.none {it.contains("unavailable")||it.contains("No readable")})
    }
    @Test fun regionalEventsArriveBeforeSlowDiscoveryAndForeignRoutesAreNeverRead() {
        val local=LocalArea("fixture-fl","Sampleton","Sampleton, Florida, United States",LocalPoint(28.612218,-80.807555),25,"America/New_York",countryCode="US")
        val session=LocalEvent("fixture-regional-event","Nearby repair workshop",LocalEventTime(local.today().plusDays(1).toString(),allDay=true),venue="Community workshop",locality="Bayview",point=LocalPoint(28.703588,-80.801445),sourceIds=listOf("fixture-regional-event"))
        val seen=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        runBlocking(Dispatchers.IO){repo.localDiscovery.offerSource(local,LocalPublisherSource("https://api.hel.fi/linkedevents/v1/event/",LocalSourceKind.LINKED_EVENTS))}
        ui.runOnIdle {model.localSearch.area(local);model.localSearch.mode(LocalSearchMode.EVENTS);model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=emptyList<LocalArea>()
            override suspend fun directory(query:LocalDiscoveryQuery):LocalExtraction {delay(5000);return LocalExtraction()}
            override suspend fun identities(point:LocalPoint)=LocalExtraction()
            override suspend fun discover(query:LocalDiscoveryQuery):List<LocalWebHit> {delay(5000);return emptyList()}
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                seen.add(source.url)
                return LocalExtraction(events=if(source.url.contains("fun4spacecoastkids"))listOf(session,session.copy(id="fixture-distant",point=LocalPoint(60.17,24.94),sourceIds=listOf("fixture-distant")))else emptyList(),validEmpty=true)
            }
        };model.localSearch.search(force=true)}
        show();ui.waitUntil(3000){model.localSearch.state.value.events.any {it.id==session.id}&&!model.localSearch.state.value.loading&&model.localSearch.state.value.enriching}
        ui.onNodeWithText(session.title).assertIsDisplayed();evidence("regional-events")
        assertFalse(seen.any {it.contains("api.hel.fi")})
        runBlocking(Dispatchers.IO){assertTrue(repo.localDiscovery.events().none {it.id=="fixture-distant"})}
        ui.runOnIdle {model.localSearch.stop()}
    }
    @Test fun neighboringTownAddressesUseAtMostTwoVenueLookupsPerSearch() {
        val local=LocalArea("fixture-fl","Sampleton","Sampleton, Florida, United States",LocalPoint(28.612218,-80.807555),25,"America/New_York",countryCode="US")
        val count=java.util.concurrent.atomic.AtomicInteger()
        val rows=(0..3).map {i->LocalEvent("fixture-venue-$i","Workshop $i",LocalEventTime(local.today().plusDays(1).toString(),allDay=true),venue="Workshop",address="${750+i} Example Blvd, Bayview, FL 00037",sourceIds=listOf("fixture-venue-$i"))}
        ui.runOnIdle {model.localSearch.area(local);model.localSearch.mode(LocalSearchMode.EVENTS);model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=emptyList<LocalArea>()
            override suspend fun directory(query:LocalDiscoveryQuery)=LocalExtraction()
            override suspend fun identities(point:LocalPoint)=LocalExtraction()
            override suspend fun discover(query:LocalDiscoveryQuery)=emptyList<LocalWebHit>()
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?)=LocalExtraction(events=if(source.url.contains("fun4spacecoastkids"))rows else emptyList(),validEmpty=true)
            override suspend fun venue(query:LocalDiscoveryQuery,event:LocalEvent):LocalEvent {count.incrementAndGet();return event.copy(point=LocalPoint(28.703588,-80.801445),locality="Bayview")}
        };model.localSearch.search(force=true)}
        ui.waitUntil(10000){!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
        assertEquals(2,count.get());assertEquals(2,model.localSearch.state.value.events.size)
    }
    @Test fun geographicAdmissionKeepsDistantEventsOutButRetainsAKnownEventsMoveAndSavedCopy():Unit=runBlocking {
        val local=LocalArea("fixture-fl","Sampleton","Sampleton, Florida, United States",LocalPoint(28.612218,-80.807555),25,"America/New_York",countryCode="US")
        val name="opportunity-geo-${System.nanoTime()}.db";val store=LocalDiscoveryStore(ui.activity,databaseName=name)
        val session=LocalEvent("fixture-known","Workshop",LocalEventTime(local.today().plusDays(1).toString(),allDay=true),point=local.point,sourceIds=listOf("fixture-known"),checkedAt=1000)
        try {withContext(Dispatchers.IO) {
            val far=session.copy(id="fixture-far",point=LocalPoint(60.17,24.94),sourceIds=listOf("fixture-far"))
            val foreign=session.copy(id="fixture-foreign",point=null,locality="Sampleton",address="Sampleton, Victoria, Australia",sourceIds=listOf("fixture-foreign"))
            assertEquals(1,store.ingest(LocalExtraction(events=listOf(session,far,foreign)),local).second)
            store.save(session)
            store.ingest(LocalExtraction(events=listOf(session.copy(point=far.point,checkedAt=2000,modifiedAt=2000))),local)
            assertFalse(LocalDiscoveryFilter.geographic(local,store.events().single()))
            assertEquals(session,store.events(true).single())
        }}finally {store.close();ui.activity.deleteDatabase(name)}
    }
    @Test fun cuisineIntentFindsUnnamedRestaurantsAndExactNamesStillWorkFromTheSameCache() {
        val indian=LocalBusiness("fixture-indian","Saffron Palace","restaurant",address="10 Main Street",locality=area.name,point=area.point,keywords=listOf("cuisine","indian"))
        val italian=indian.copy(id="fixture-italian",name="Garden Table",keywords=listOf("cuisine","italian"))
        val far=indian.copy(id="fixture-distant-indian",name="Distant Curry",point=LocalPoint(0.0,0.0))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=listOf(area)
            override suspend fun directory(query:LocalDiscoveryQuery)=LocalExtraction(businesses=listOf(indian,italian,far))
            override suspend fun identities(point:LocalPoint)=LocalExtraction()
            override suspend fun discover(query:LocalDiscoveryQuery)=emptyList<LocalWebHit>()
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?)=LocalExtraction(validEmpty=true)
        };model.localSearch.text("indian food");model.localSearch.search(force=true)}
        show();ui.waitUntil(10_000){model.localSearch.state.value.businesses.map {it.id}==listOf(indian.id)}
        ui.onNodeWithTag("Business ${indian.id}").assertIsDisplayed();evidence("indian-food-concept")
        ui.runOnIdle {model.localSearch.text("indain resturants")}
        ui.waitUntil(5000){model.localSearch.state.value.businesses.map {it.id}==listOf(indian.id)}
        ui.runOnIdle {model.localSearch.text("\"Saffron Palace\"")}
        ui.waitUntil(5000){model.localSearch.state.value.businesses.map {it.id}==listOf(indian.id)}
        ui.onNodeWithTag("Business ${indian.id}").assertIsDisplayed()
    }

    @Test fun detailEdgeDragsKeepTheBusinessAndEventReadingViewportFixed() {
        val checkStarted=CompletableDeferred<Unit>()
        val checkStopped=CompletableDeferred<Unit>()
        ui.runOnIdle {
            model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction()) {
                override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                    require(source.kind==LocalSourceKind.SOCIAL)
                    checkStarted.complete(Unit)
                    try {awaitCancellation()} finally {checkStopped.complete(Unit)}
                }
            }
        }
        val long=place.copy(socials=place.socials.takeLast(1),description=(1..90).joinToString("\n"){"Useful visiting detail number $it for this location."})
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(long)),area)}
        show();ui.waitUntil {model.localSearch.state.value.businesses.any {it.id==long.id}}
        ui.onNodeWithTag("Business ${long.id}").performClick()
        fun edge(tag:String,dy:Float) {
            ui.waitForIdle();val node=ui.onNodeWithTag(tag);val top=node.fetchSemanticsNode().boundsInRoot.top
            try {
                node.performTouchInput {down(center);moveBy(Offset(0f,dy),100)}
                ui.waitForIdle()
                assertEquals("An edge drag must not also move the reading sheet",top,node.fetchSemanticsNode().boundsInRoot.top,2f)
            }finally {node.performTouchInput {up()}}
        }
        ui.waitUntil(5000){checkStarted.isCompleted}
        edge("Business details",180f)
        ui.onNodeWithTag("Business details").performSemanticsAction(SemanticsActions.ScrollBy){it(0f,100_000f)}
        edge("Business details",-180f);evidence("business-fixed-edge-scroll")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        ui.waitForIdle()
        ui.waitUntil {ui.onAllNodesWithTag("Business details").fetchSemanticsNodes().isEmpty()}
        ui.waitUntil {checkStopped.isCompleted}
        val event=LocalEvent("fixture-fixed-event","A long public workshop",LocalEventTime(area.today().plusDays(1).toString(),allDay=true),description=long.description,locality=area.name,point=area.point)
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(events=listOf(event)),area)}
        ui.runOnIdle {model.localSearch.mode(LocalSearchMode.EVENTS)}
        ui.waitUntil {model.localSearch.state.value.events.any {it.id==event.id}}
        ui.onNodeWithTag("Event ${event.id}").performClick();edge("Event details",180f)
        ui.onNodeWithTag("Event details").performSemanticsAction(SemanticsActions.ScrollBy){it(0f,100_000f)}
        edge("Event details",-180f);evidence("event-fixed-edge-scroll")
        ui.onNodeWithContentDescription("Close details").performClick()
        ui.waitUntil {ui.onAllNodesWithTag("Event details").fetchSemanticsNodes().isEmpty()}
    }

    @Test fun detailWorkStartsBeforeSlowDiscoveryAndBothViewsReportCompletion() {
        val slow=CompletableDeferred<Unit>();val account=CompletableDeferred<Unit>();val finishAccount=CompletableDeferred<Unit>()
        val value=place.copy(websites=emptyList(),socials=listOf(place.socials.first()))
        ui.runOnIdle {model.localSearch.backend=object:LocalDiscoveryBackend {
            override suspend fun areas(text:String)=listOf(area)
            override suspend fun directory(query:LocalDiscoveryQuery):LocalExtraction {slow.await();return LocalExtraction()}
            override suspend fun identities(point:LocalPoint)=LocalExtraction(businesses=listOf(value))
            override suspend fun discover(query:LocalDiscoveryQuery):List<LocalWebHit>{slow.await();return emptyList()}
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                if(source.kind!=LocalSourceKind.SOCIAL)return LocalExtraction(validEmpty=true)
                account.complete(Unit);finishAccount.await()
                return LocalExtraction(businesses=listOf(value.copy(hours="Monday 9am - 5pm")))
            }
        };model.localSearch.search(force=true)}
        try {
            ui.waitUntil(5000){account.isCompleted&&model.localSearch.state.value.businesses.any {it.id==value.id}}
            show();ui.onNodeWithTag("Business ${value.id}").performClick()
            ui.onNode(hasTestTag("Card activity ${value.id}") and hasAnyAncestor(isDialog())).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Updating"))
            finishAccount.complete(Unit)
            ui.waitUntil(5000){ui.onAllNodesWithText("Monday 9am - 5pm").fetchSemanticsNodes().isNotEmpty()}
            assertTrue(model.localSearch.state.value.enriching);assertFalse(slow.isCompleted)
            ui.waitUntil(5000){repo.cardWork.active.value.none {businessWorkKey(value.id) in it.keys}}
            ui.onNode(hasTestTag("Card activity ${value.id}") and hasAnyAncestor(isDialog())).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Searching"))
            evidence("business-details-pending-search")
            slow.complete(Unit)
            ui.waitUntil(10_000){!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
            ui.onNode(hasTestTag("Card activity ${value.id}") and hasAnyAncestor(isDialog())).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Ready"))
            ui.onNodeWithContentDescription("Close details").performClick()
            ui.waitUntil {ui.onAllNodesWithTag("Business details").fetchSemanticsNodes().isEmpty()}
            ui.onNodeWithText("Search complete").assertIsDisplayed();evidence("local-search-complete")
        }finally {slow.complete(Unit);finishAccount.complete(Unit);ui.runOnIdle {model.localSearch.stop()}}
    }

    @Test fun aLightContactLookupStreamsWhileTheLargeBrandDatasetIsStillRunning() {
        val large=CompletableDeferred<Unit>();val started=CompletableDeferred<Unit>()
        val contact=place.websites.first()+"contact"
        ui.runOnIdle {model.localSearch.text("Community Library");model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(businesses=listOf(place))) {
            override suspend fun enrich(query:LocalDiscoveryQuery,businesses:List<LocalBusiness>,onData:suspend (LocalExtraction)->Unit){started.complete(Unit);large.await()}
            override suspend fun refine(query:LocalDiscoveryQuery,business:LocalBusiness)=listOf(LocalWebHit(contact,"Library contact"))
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?)=if(source.url==contact)LocalExtraction(businesses=listOf(place.copy(hours="Tuesday 8am - 4pm",checkedAt=place.checkedAt+1000)))else LocalExtraction(validEmpty=true)
        };model.localSearch.search(force=true)}
        try {
            ui.waitUntil(8000){started.isCompleted&&model.localSearch.state.value.businesses.any {it.hours=="Tuesday 8am - 4pm"}}
            assertFalse(large.isCompleted);assertTrue(model.localSearch.state.value.enriching)
        }finally {large.complete(Unit);ui.runOnIdle {model.localSearch.stop()}}
    }

    @Test fun chainLocationsShareOneCardAndKeepTheirOwnContactDetails() {
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(validEmpty=true))}
        val first=place.copy(id="fixture-chain-one",name="Northstar Coffee - Downtown",address="10 Main St, Sampleton",websites=listOf("https://northstarcoffee.fixture.invalid/locations/downtown"),socials=emptyList(),phones=listOf("+12025550103"),sourceIds=listOf("fixture-chain-one"))
        val second=first.copy(id="fixture-chain-two",name="Northstar Coffee - Riverside",address="20 River Rd, Sampleton",phones=listOf("+12025550104"),sourceIds=listOf("fixture-chain-two"),point=LocalPoint(area.point.latitude+.002,area.point.longitude))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(first,second)),area)}
        show();ui.waitUntil {model.localSearch.state.value.businesses.size==2}
        ui.onNodeWithText("2 nearby locations").assertIsDisplayed()
        assertEquals(1,model.localSearch.state.value.groups.size)
        val group=model.localSearch.state.value.groups.single();ui.onNodeWithTag("Business ${group.primary.id}").performClick()
        ui.onNodeWithTag("Choose business location").performClick();ui.onNodeWithTag("Business location ${second.id}").performClick()
        ui.onNodeWithText(second.address).assertIsDisplayed()
        ui.onNodeWithText(LocalBusinessContact.displayPhone(second.phones.single(),area.countryCode)).assertIsDisplayed()
        ui.onNodeWithText(first.address).assertDoesNotExist();evidence("chain-selected-branch")
        ui.onNodeWithContentDescription("Close details").performClick()
        ui.waitUntil {ui.onAllNodesWithTag("Business details").fetchSemanticsNodes().isEmpty()}
        ui.onNodeWithContentDescription("Save ${group.title}").performClick()
        ui.waitUntil {setOf(first.id,second.id).all {it in model.localSearch.state.value.saved}}
        runBlocking(Dispatchers.IO){assertEquals(setOf(first.phones,second.phones),repo.localDiscovery.businesses(null,true).filter {it.id in setOf(first.id,second.id)}.map {it.phones}.toSet())}
    }

    @Test fun aLateNearerChainBranchReordersLocationsWithoutChangingTheOpenBranch() {
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(validEmpty=true))}
        val far=place.copy(id="fixture-chain-far",name="Northstar Coffee - Riverside",category="cafe",address="900 Sample St",point=LocalPoint(area.point.latitude+.02,area.point.longitude),
            websites=listOf("https://northstarcoffee.fixture.invalid/locations/riverside"),phones=listOf("+12025550103"),socials=emptyList(),sourceIds=listOf("fixture-chain-far"))
        val near=far.copy(id="fixture-chain-near",name="Northstar Coffee - Downtown",address="100 Sample St",point=area.point,phones=listOf("+12025550104"),sourceIds=listOf("fixture-chain-near"))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(far)),area)}
        show();ui.waitUntil {model.localSearch.state.value.groups.size==1}
        val original=model.localSearch.state.value.groups.single().id
        ui.onNodeWithTag("Business ${far.id}").performClick()
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(near)),area)}
        ui.waitUntil {model.localSearch.state.value.businesses.size==2}
        val group=model.localSearch.state.value.groups.single()
        assertEquals(original,group.id)
        assertEquals(listOf(near.id,far.id),group.locations.map {it.id})
        ui.onNodeWithText(far.address).assertIsDisplayed()
        ui.onNodeWithTag("Choose business location").performClick()
        ui.onNodeWithTag("Business location ${near.id}").performClick()
        ui.onNodeWithText(near.address).assertIsDisplayed()
        ui.onNodeWithText(LocalBusinessContact.displayPhone(near.phones.single(),area.countryCode)).assertIsDisplayed()
        evidence("chain-nearest-selected")
    }

    @Test fun chainBranchesDoNotConsumeTheWholeBusinessCardAllowance() {
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(validEmpty=true))}
        val chain=(1..170).map {n->place.copy(id="fixture-many-branches-$n",name="Northstar Coffee - Branch $n",category="cafe",address="${n+100} Sample St",point=LocalPoint(area.point.latitude+n*.0002,area.point.longitude),
            websites=listOf("https://northstarcoffee.fixture.invalid/locations/$n"),phones=emptyList(),socials=emptyList(),sourceIds=listOf("fixture-many-branches-$n"))}
        val independent=place.copy(id="fixture-independent-cafe",name="Independent Espresso",category="cafe",address="9999 Sample St",point=LocalPoint(area.point.latitude+.04,area.point.longitude),websites=emptyList(),phones=emptyList(),socials=emptyList(),sourceIds=listOf("fixture-independent-cafe"))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=chain+independent),area)}
        show();ui.waitUntil(15_000){model.localSearch.state.value.businesses.any {it.id==chain.first().id}}
        assertEquals("A chain must occupy one card while independent businesses remain discoverable",2,model.localSearch.state.value.groups.size)
        assertEquals(170,model.localSearch.state.value.groups.single {it.locations.size>1}.locations.size)
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasText(independent.name))
        ui.onNodeWithText(independent.name).assertIsDisplayed()
        evidence("chain-card-allowance")
        val group=model.localSearch.state.value.groups.single {it.locations.size>1}
        ui.onNodeWithTag("Local discovery results").performScrollToNode(hasTestTag("Business ${group.primary.id}"))
        ui.onNodeWithTag("Business ${group.primary.id}").performClick()
        ui.onNodeWithTag("Choose business location").performClick()
        ui.onNodeWithTag("Business location ${chain[12].id}").assertDoesNotExist()
        ui.onNodeWithText("Show more locations").performScrollTo().performClick()
        ui.onNodeWithTag("Business location ${chain[12].id}").assertExists()
    }

    @Test fun bareKnownChainBranchesShareTheFirstCategoryDeckBeforeAnyWebsiteEnrichment() {
        val region=firstDeckArea.copy(point=LocalPoint(40.0,-100.0),countryCode="US")
        val branches=(1..24).map {n->place.copy(id="fixture-bare-chain-$n",name="McDonald’s",category="burger restaurant",address="$n Example St",locality=region.name,
            point=LocalPoint(40+n*.001,-100.0),websites=emptyList(),socials=emptyList(),evidence=emptyList(),keywords=emptyList(),related=null,
            phones=listOf("+1202555${n.toString().padStart(4,'0')}"),sourceIds=listOf("fixture-bare-chain-$n"))}
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(validEmpty=true));model.localSearch.area(region);model.localSearch.text("burgers")}
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=branches),region)}
        show();ui.waitUntil(15_000){model.localSearch.state.value.businesses.size==24}
        val groups=model.localSearch.state.value.groups
        assertEquals("Bare chain records must occupy one card in the first category deck",1,groups.size)
        assertEquals(branches.map {it.id}.toSet(),groups.single().locations.map {it.id}.toSet())
        assertEquals(branches.map {it.phones}.toSet(),groups.single().locations.map {it.phones}.toSet())
        ui.onNodeWithText("24 nearby locations").assertIsDisplayed();evidence("bare-known-chain-first-deck")
    }


    @Test fun tacosShareOneChainCardBeforeAndAfterBrandDetailsStreamIn() {
        val region=firstDeckArea.copy(point=LocalPoint(40.0,-100.0),countryCode="US")
        val branches=(1..24).map {n->place.copy(id="fixture-taco-chain-$n",name=when(n%4){0->"Taco Bell #$n";1->"Taco Bell Store $n";else->"Taco Bell"},category=when(n%3){0->"FoodEstablishment";1->"FastFoodRestaurant";else->"mexican restaurant"},address="$n Example St",locality=region.name,
            point=LocalPoint(40+n*.001,-100.0),websites=emptyList(),socials=emptyList(),evidence=emptyList(),keywords=emptyList(),related=null,
            phones=listOf("+1202555${n.toString().padStart(4,'0')}"),sourceIds=listOf("fixture-taco-chain-$n"))}
        val independent=branches.first().copy(id="fixture-independent-tacos",name="Marigold Tacos",address="100 Side St",sourceIds=listOf("fixture-independent-tacos"))
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(validEmpty=true));model.localSearch.area(region);model.localSearch.text("taco")}
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=branches+independent),region)}
        show();ui.waitUntil(15_000){model.localSearch.state.value.businesses.size==25}
        var groups=model.localSearch.state.value.groups
        ui.onNodeWithTag("Local discovery results").performScrollToIndex(1)
        evidence("taco-chain-first-deck")
        assertEquals(2,groups.size)
        val original=groups.single {it.title=="Taco Bell"}.id
        assertEquals(branches.map {it.id}.toSet(),groups.single {it.title=="Taco Bell"}.locations.map {it.id}.toSet())
        ui.onNodeWithText("24 nearby locations").assertIsDisplayed()
        val sourceNamed=branches.last().copy(id="fixture-taco-source-name",name="Taco Bell Exampletown",category="Store",address="25 Example St",point=LocalPoint(40.025,-100.0),
            phones=listOf("+12025550025"),sourceIds=listOf("fixture-taco-source-name"),evidence=listOf(LocalDiscoveryIdentity.evidence("name","Taco Bell","https://directory.fixture.invalid/location",200,LocalEvidenceKind.DIRECTORY)))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(sourceNamed)),region)}
        ui.waitUntil(15_000){model.localSearch.state.value.businesses.size==26}
        groups=model.localSearch.state.value.groups
        assertEquals(2,groups.size);assertEquals(25,groups.single {it.title=="Taco Bell"}.locations.size)
        ui.onNodeWithText("25 nearby locations").assertIsDisplayed();evidence("taco-chain-source-name")
        val allBranches=branches+sourceNamed
        val enriched=branches.mapIndexed {i,b->val site=if(i%2==0)"https://locations.tacobell.com/branch$i"else "https://www.tacobell.com/branch$i"
            b.copy(websites=listOf(site),evidence=listOf(LocalDiscoveryIdentity.evidence("brand","Taco Bell",site,200,LocalEvidenceKind.DIRECTORY)))}
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=enriched),region)}
        ui.waitUntil(15_000){model.localSearch.state.value.businesses.count {it.websites.isNotEmpty()}==24}
        groups=model.localSearch.state.value.groups
        assertEquals(2,groups.size)
        val chain=groups.single {it.title=="Taco Bell"}
        assertEquals(original,chain.id);assertEquals(allBranches.map {it.phones}.toSet(),chain.locations.map {it.phones}.toSet())
        assertEquals(allBranches.map {it.address},chain.locations.map {it.address})
        assertEquals(independent.id,groups.single {it.title==independent.name}.primary.id)
        ui.onNodeWithText("25 nearby locations").assertIsDisplayed();evidence("taco-chain-streamed-details")
        val streetNamed=branches.last().copy(id="fixture-taco-street-name",name="Taco Bell 26 Example Road",address="26 Example Rd, Example City",category="FastFoodRestaurant",
            point=LocalPoint(40.026,-100.0),sourceIds=listOf("fixture-taco-street-name"),related=listOf(LocalRelatedEntity("Taco Bell Restaurant","brand",emptyList(),"https://directory.fixture.invalid/branch")))
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=listOf(streetNamed)),region)}
        ui.waitUntil(15_000){model.localSearch.state.value.businesses.size==27}
        groups=model.localSearch.state.value.groups
        assertEquals(2,groups.size);assertEquals(original,groups.single {it.title=="Taco Bell"}.id)
        assertEquals(26,groups.single {it.title=="Taco Bell"}.locations.size)
        assertEquals(streetNamed,groups.single {it.title=="Taco Bell"}.locations.first {it.id==streetNamed.id})
        ui.onNodeWithText("26 nearby locations").assertIsDisplayed();evidence("taco-chain-late-street-name")
    }

    @Test fun sparsePlaceRowsJoinAnEstablishedChainAsWebsiteEvidenceStreamsIn() {
        ui.runOnIdle {model.localSearch.backend=fixture(LocalExtraction(validEmpty=true))}
        fun location(n:Int,site:Boolean)=place.copy(id="fixture-sparse-chain-$n",name="Cobalt Burger",category=if(site)"restaurant"else "",address="${n+100} Sample St",point=LocalPoint(area.point.latitude+n*.001,area.point.longitude),
            websites=if(site)listOf("https://cobaltburger.fixture.invalid/")else emptyList(),phones=listOf("+1202555${(100+n).toString().padStart(4,'0')}"),socials=emptyList(),evidence=emptyList(),sourceIds=listOf("fixture-sparse-chain-$n"))
        val sparse=(2..13).map {location(it,false)};val anchors=(0..1).map {location(it,true)}
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=sparse),area)}
        show();ui.waitUntil {model.localSearch.state.value.businesses.size==12}
        val original=model.localSearch.state.value.groups.first().id
        runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(businesses=anchors),area)}
        ui.waitUntil {model.localSearch.state.value.businesses.size==14}
        val groups=model.localSearch.state.value.groups
        assertEquals("Sparse map records must join the established chain",1,groups.size)
        assertEquals(14,groups.single().locations.size)
        assertEquals(original,groups.single().id)
        assertEquals(anchors.first().id,groups.single().primary.id)
        ui.onNodeWithText("14 nearby locations").assertIsDisplayed()
        evidence("sparse-chain-one-card")
    }

    @Test fun sharedAnnouncementReadFollowsTheRemainingViewerAndStopsWithTheLast():Unit=runBlocking {
        val links=repo.localLinks
        val url="https://news.fixture.invalid/learn"
        val event=LocalEvent("fixture-shared","Repair night",LocalEventTime("2027-02-10",allDay=true),urls=listOf(url))
        val entered=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        val stopped=CompletableDeferred<Unit>()
        val saved=links.probe
        val calls=java.util.concurrent.atomic.AtomicInteger()
        try {
            links.probe={_,_->
                calls.incrementAndGet()
                entered.complete(Unit)
                release.await()
                LocalLinkCheck(url,LocalLinkState.AVAILABLE,checkedAt=System.currentTimeMillis())
            }
            withTimeout(8_000) {
                val one=launch {links.inspect(event)}
                entered.await()
                val two=launch {links.inspect(event)}
                while(links.viewers()!=2)delay(10)
                one.cancelAndJoin()
                assertEquals(1,links.viewers())
                release.complete(Unit)
                two.join()
                assertEquals(1,calls.get())
                assertEquals(LocalLinkState.AVAILABLE,links.check(url,event)?.state)
                links.inspect(event)
                assertEquals(1,calls.get())
                val next=event.copy(title="Book drive",id="fixture-book",urls=listOf(url+"2"))
                val started=CompletableDeferred<Unit>()
                links.probe={_,_->try {started.complete(Unit);awaitCancellation()}finally {stopped.complete(Unit)}}
                val last=launch {links.inspect(next)}
                started.await()
                last.cancelAndJoin()
                stopped.await()
                assertEquals(0,links.viewers())
                assertNull(links.check(url+"2",next))
            }
        } finally {release.complete(Unit);links.probe=saved;links.cleanup(true)}
    }

    @Test fun clearCannotBeUndoneByALateAnnouncementOrAQueuedReceipt():Unit=runBlocking {
        val links=repo.localLinks
        val url="https://news.fixture.invalid/makers"
        val event=LocalEvent("fixture-clear","Maker night",LocalEventTime("2027-02-10",allDay=true),urls=listOf(url))
        val old=links.probe
        val started=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        val finished=CompletableDeferred<Unit>()
        val admitted=links.admission()
        try {
            links.probe={_,_->
                try {withContext(NonCancellable) {
                    started.complete(Unit)
                    release.await()
                    LocalLinkCheck(url,LocalLinkState.AVAILABLE,checkedAt=System.currentTimeMillis())
                }} finally {finished.complete(Unit)}
            }
            withTimeout(8000) {
                val inspection=launch {links.inspect(event)}
                started.await()
                val blocked=java.util.concurrent.CountDownLatch(1)
                val receipt=synchronized(repo.localDiscovery) {
                    val writer=launch(Dispatchers.IO) {
                        blocked.countDown()
                        links.rememberReadable(url,"Old result",event,admitted)
                    }
                    assertTrue(blocked.await(3,java.util.concurrent.TimeUnit.SECONDS))
                    links.cleanup(true)
                    repo.localDiscovery.cleanup(true)
                    writer
                }
                release.complete(Unit)
                finished.await()
                inspection.join()
                receipt.join()
                assertNull(links.check(url,event))
                assertEquals(0,links.viewers())
                var checked=false
                links.probe={_,_->checked=true;LocalLinkCheck(url,LocalLinkState.UNAVAILABLE,checkedAt=System.currentTimeMillis())}
                links.inspect(event)
                assertTrue(checked)
                assertEquals(LocalLinkState.UNAVAILABLE,links.check(url,event)?.state)
            }
        } finally {release.complete(Unit);links.probe=old;links.cleanup(true)}
    }

    @Test fun announcementActionsAndEvidenceDeduplicateAndDeadLinksStayOutOfTheButtons() {
        val previous=repo.localLinks.probe;val calls=java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicInteger>()
        val live="https://event.fixture.invalid/workshop";val other="https://calendar.fixture.invalid/workshop";val dead="https://old.fixture.invalid/gone"
        val event=LocalEvent("fixture-link-event","Radio repair workshop",LocalEventTime(area.today().plusDays(1).toString(),allDay=true),locality=area.name,point=area.point,
            urls=listOf(dead,live+"?utm_source=social",live,other),registrationUrl=live,evidence=listOf(
                LocalFieldEvidence("description","Bring a broken radio",live+"?utm_source=social",100,LocalEvidenceKind.PUBLIC_POST,"Bring a broken\nradio"),
                LocalFieldEvidence("description","Bring a broken radio",live,200,LocalEvidenceKind.PUBLIC_POST,"Bring a broken radio"),
                LocalFieldEvidence("description","Bring a broken radio",other,200,LocalEvidenceKind.PUBLIC_POST,"Bring a broken radio"),
                LocalFieldEvidence("title","Radio repair workshop",dead,100,LocalEvidenceKind.PUBLISHER)))
        repo.localLinks.probe={url,_->calls.computeIfAbsent(url){java.util.concurrent.atomic.AtomicInteger()}.incrementAndGet();LocalLinkCheck(url,if(url==dead)LocalLinkState.UNAVAILABLE else LocalLinkState.AVAILABLE,checkedAt=System.currentTimeMillis())}
        try {
            runBlocking(Dispatchers.IO){repo.localDiscovery.ingest(LocalExtraction(events=listOf(event)),area)}
            ui.runOnIdle {model.localSearch.mode(LocalSearchMode.EVENTS)};show()
            ui.waitUntil {model.localSearch.state.value.events.any {it.id==event.id}};ui.onNodeWithTag("Event ${event.id}").performClick()
            ui.waitUntil(8000){listOf(live,other,dead).all {repo.localLinks.check(it,event)?.state in setOf(LocalLinkState.AVAILABLE,LocalLinkState.UNAVAILABLE)}}
            assertEquals("Every unique link must reach the checker",setOf(live,other,dead),calls.keys)
            assertEquals(LocalLinkState.AVAILABLE,repo.localLinks.check(live,event)?.state)
            assertEquals(LocalLinkState.AVAILABLE,repo.localLinks.check(other,event)?.state)
            assertEquals(LocalLinkState.UNAVAILABLE,repo.localLinks.check(dead,event)?.state)
            evidence("event-announcements-before-assert")
            ui.onNodeWithTag("Announcement $live").assertIsDisplayed();ui.onNodeWithTag("Announcement $dead").assertDoesNotExist()
            ui.onNodeWithTag("Announcement $other").assertDoesNotExist();ui.onNodeWithText("1 more announcement").performClick()
            ui.onNodeWithTag("Announcement $other").assertIsDisplayed();ui.onNodeWithText("Read announcement").assertDoesNotExist()
            ui.onNodeWithText("Where this information came from").performScrollTo().performClick()
            ui.onAllNodesWithTag("Discovery source $live").assertCountEquals(1)
            ui.onAllNodesWithText("Bring a broken radio").assertCountEquals(1)
            assertEquals(3,calls.size);assertTrue(calls.values.all {it.get()==1})
            runBlocking(Dispatchers.IO){assertTrue(repo.localDiscovery.events().single {it.id==event.id}.urls.contains(dead))}
            evidence("event-clean-announcements")
            ui.onNodeWithContentDescription("Close details").performClick();ui.waitUntil {ui.onAllNodesWithTag("Event details").fetchSemanticsNodes().isEmpty()}
            ui.onNodeWithTag("Event ${event.id}").performClick();ui.waitForIdle();assertTrue(calls.values.all {it.get()==1})
        }finally {repo.localLinks.probe=previous}
    }

    @Test fun firstBusinessAndEventCardsCanPassTwoStalledPublisherReads() {
        for(mode in listOf(LocalSearchMode.BUSINESSES,LocalSearchMode.EVENTS)) {
            val waiting=java.util.concurrent.atomic.AtomicInteger()
            val bothStarted=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            val owner=place.copy(id="fixture-rescue-business",name="Community workshop",address="1 Example Street",locality=firstDeckArea.name,point=firstDeckArea.point,phones=emptyList(),socials=emptyList(),websites=emptyList(),sourceIds=listOf("fixture-rescue-business"))
            val session=LocalEvent("fixture-rescue-event","Radio workshop",LocalEventTime(firstDeckArea.today().plusDays(1).toString(),allDay=true),venue=owner.name,locality=firstDeckArea.name,point=firstDeckArea.point,sourceIds=listOf("fixture-rescue-event"))
            try {
                runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}
                ui.runOnIdle {
                    model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                        override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit)=coroutineScope {
                            val early=launch {onHits(listOf(LocalWebHit("https://slow-one.fixture.invalid/","Slow publisher one"),LocalWebHit("https://slow-two.fixture.invalid/","Slow publisher two")))}
                            withTimeout(5000){bothStarted.await()}
                            onHits(listOf(LocalWebHit("https://quick.fixture.invalid/","Community workshop")))
                            early.join()
                        }
                        override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                            if(source.url.startsWith("https://slow-")){if(waiting.incrementAndGet()==2)bothStarted.complete(Unit);release.await();return LocalExtraction(validEmpty=true)}
                            if(source.url=="https://quick.fixture.invalid/")return if(mode==LocalSearchMode.BUSINESSES)LocalExtraction(businesses=listOf(owner))else LocalExtraction(events=listOf(session))
                            return LocalExtraction(validEmpty=true)
                        }
                    }
                    model.localSearch.mode(mode);model.localSearch.area(firstDeckArea);model.localSearch.text("workshop");model.localSearch.search(force=true)
                }
                ui.waitUntil(6000){if(mode==LocalSearchMode.BUSINESSES)model.localSearch.state.value.businesses.any {it.id==owner.id}else model.localSearch.state.value.events.any {it.id==session.id}}
                assertTrue(bothStarted.isCompleted);assertFalse("Fast cards must arrive while both slow publishers are still held",release.isCompleted)
                if(mode==LocalSearchMode.BUSINESSES)ui.onNodeWithTag("Business ${owner.id}").assertIsDisplayed()else ui.onNodeWithTag("Event ${session.id}").assertIsDisplayed()
                evidence("first-${mode.name.lowercase()}-card-rescue")
            }finally {ui.runOnIdle {model.localSearch.stop()};release.complete(Unit);runBlocking(Dispatchers.IO){repo.localDiscovery.writableDatabase.delete("sources","area=?",arrayOf(firstDeckArea.cacheKey))}}
        }
    }

    @Test fun nativeBusinessAndEventDecksUseTheResponsiveStructuredIndexMirror() {
        nativeIndexDecks(false)
    }
    @Test fun nativeBusinessAndEventDecksCanUseAnIndependentPublisherProtocol() {
        nativeIndexDecks(true)
    }
    @Test fun anInitialEncodingMarkerKeepsStructuredBusinessAndEventCards() {
        nativeIndexDecks(false,marked=true)
    }
    @Test fun anInitialEncodingMarkerKeepsIndependentBusinessAndEventCards() {
        nativeIndexDecks(true,marked=true)
    }
    @Test fun nativeBusinessAndEventDecksCanUseTheDefaultProvidersLiteRepresentation() {
        nativeIndexDecks(false,true)
    }
    @Test fun nativeDecksStreamBothQueryTopicsPastTwoHeldIndexEndpoints() {
        parallelIndexDecks(false)
    }
    @Test fun nativeDecksKeepFastTwoTopicIndexDelivery() {
        parallelIndexDecks(true)
    }
    @Test fun nativeDecksReuseARecentPublisherWinnerWithoutAnotherHeldFirstRead() {
        for(mode in listOf(LocalSearchMode.BUSINESSES,LocalSearchMode.EVENTS))PublisherQueryNativeFixture(holdFirstOnly=true) {path->
            val edition=if(path=="/alpha")"Alpha"else "Beta"
            """<script type="application/ld+json">[{"@type":"LocalBusiness","@id":"https://publisher.fixture.invalid/$edition","name":"$edition workshop","address":{"streetAddress":"${if(edition=="Alpha")1 else 2} Example Street","addressLocality":"Example City"},"geo":{"latitude":10.0,"longitude":20.0}},{"@type":"Event","name":"$edition radio workshop","startDate":"${firstDeckArea.today().plusDays(1)}","location":{"name":"$edition workshop","address":{"streetAddress":"${if(edition=="Alpha")1 else 2} Example Street","addressLocality":"Example City"},"geo":{"latitude":10.0,"longitude":20.0}}}]</script>"""
        }.use {f->
            runBlocking(Dispatchers.IO){
                repo.localDiscovery.cleanup(clear=true);f.knownWinner()
                coroutineScope {listOf("alpha","beta").map {edition->async {
                    withTimeout(4000){f.engine.search("initial workshop $edition",SearchProvider.DARWIN,false)}
                }}.awaitAll()}
            }
            ui.runOnIdle {
                model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                    override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit)=coroutineScope {
                        listOf("alpha","beta").map {edition->launch {
                            onHits(f.engine.search("later "+query.text+" "+edition,SearchProvider.DARWIN,false))
                        }}.joinAll()
                    }
                    override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                        val payload=f.gateway.text(source.url.replace("https://","http://"),route=NetworkRoute.TOR)
                        return LocalStructuredData.html(payload.text,source.url,System.currentTimeMillis(),firstDeckArea)
                    }
                }
                model.localSearch.mode(mode);model.localSearch.area(firstDeckArea);model.localSearch.text("workshop")
            }
            ui.waitUntil(3000){model.localSearch.state.value.businesses.isEmpty()&&model.localSearch.state.value.events.isEmpty()}
            requireNativeFeedVisible(ui.activity)
            val started=android.os.SystemClock.elapsedRealtime();ui.onNodeWithTag("Run discovery search").performClick()
            try {
                val suffix=if(mode==LocalSearchMode.BUSINESSES)" workshop"else " radio workshop"
                ui.waitUntil(6000) {
                    val matches=ui.onAllNodes(hasText("Alpha$suffix") or hasText("Beta$suffix"))
                    (0 until matches.fetchSemanticsNodes().size).any {runCatching {matches[it].assertIsDisplayed()}.isSuccess}
                }
                val first=android.os.SystemClock.elapsedRealtime()-started
                val frame="recent-winner-${mode.name.lowercase()}"
                requireNativeFeedVisible(ui.activity);evidence("$frame-first")
                ui.waitUntil(6000) {
                    val state=model.localSearch.state.value
                    val names=if(mode==LocalSearchMode.BUSINESSES)state.businesses.map {it.name}else state.events.map {it.title}
                    names.toSet()==setOf("Alpha$suffix","Beta$suffix")&&!state.loading&&!state.enriching
                }
                val stable=android.os.SystemClock.elapsedRealtime()-started
                requireNativeFeedVisible(ui.activity);evidence("$frame-complete")
                val later=f.requests.filter {DarwinRoutes.queryValue(java.net.URI("http://${it.host}${it.path}"),"q")?.startsWith("later ")==true}
                val dir=File(ui.activity.getExternalFilesDir("validation"),"local-discovery")
                File(dir,"$frame.json").writeText(JSONObject().put("firstObservedVisibleCardMs",first).put("stableTwoUsefulRecordsMs",stable)
                    .put("laterIndexRequests",later.size).put("heldFirstRequests",later.count {it.host==f.hosts[0]})
                    .put("scope","Owned recent-winner native deck; no phone, live-source or p95 claim.").toString())
                assertEquals(2,later.size);assertTrue(later.all {it.host==f.hosts[1]})
                assertEquals(1L,f.release.count)
            }finally {ui.runOnIdle {model.localSearch.stop()};runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}}
        }
    }
    private fun parallelIndexDecks(fast:Boolean) {
        for(mode in listOf(LocalSearchMode.BUSINESSES,LocalSearchMode.EVENTS))PublisherQueryNativeFixture(fast) {path->
            val edition=if(path=="/alpha")"Alpha"else "Beta"
            """<script type="application/ld+json">[{"@type":"LocalBusiness","@id":"https://publisher.fixture.invalid/$edition","name":"$edition workshop","address":{"streetAddress":"${if(edition=="Alpha")1 else 2} Example Street","addressLocality":"Example City"},"geo":{"latitude":10.0,"longitude":20.0}},{"@type":"Event","name":"$edition radio workshop","startDate":"${firstDeckArea.today().plusDays(1)}","location":{"name":"$edition workshop","address":{"streetAddress":"${if(edition=="Alpha")1 else 2} Example Street","addressLocality":"Example City"},"geo":{"latitude":10.0,"longitude":20.0}}}]</script>"""
        }.use {f->
            runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}
            ui.runOnIdle {
                model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                    override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit)=coroutineScope {
                        listOf("alpha","beta").map {edition->launch {
                            onHits(f.engine.search(query.text+" "+edition,SearchProvider.DARWIN,false))
                        }}.joinAll()
                    }
                    override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                        val payload=f.gateway.text(source.url.replace("https://","http://"),route=NetworkRoute.TOR)
                        return LocalStructuredData.html(payload.text,source.url,System.currentTimeMillis(),firstDeckArea)
                    }
                }
                model.localSearch.mode(mode);model.localSearch.area(firstDeckArea);model.localSearch.text("workshop")
            }
            ui.waitUntil(3000){model.localSearch.state.value.businesses.isEmpty()&&model.localSearch.state.value.events.isEmpty()}
            requireNativeFeedVisible(ui.activity)
            val started=android.os.SystemClock.elapsedRealtime()
            ui.onNodeWithTag("Run discovery search").performClick()
            try {
                val suffix=if(mode==LocalSearchMode.BUSINESSES)" workshop"else " radio workshop"
                val frame="parallel-${if(fast)"fast"else "held"}-index-${mode.name.lowercase()}"
                var firstMatchHidden=false
                ui.waitUntil(6500) {
                    val matches=ui.onAllNodes(hasText("Alpha$suffix") or hasText("Beta$suffix"))
                    val count=matches.fetchSemanticsNodes().size
                    val visible=(0 until count).map {runCatching {matches[it].assertIsDisplayed()}.isSuccess}
                    if(visible.firstOrNull()==false&&visible.any {it})firstMatchHidden=true
                    visible.any {it}
                }
                requireNativeFeedVisible(ui.activity)
                val firstCardAt=android.os.SystemClock.elapsedRealtime()
                evidence("$frame-first")
                ui.waitUntil(6500) {
                    val state=model.localSearch.state.value
                    val names=if(mode==LocalSearchMode.BUSINESSES)state.businesses.map {it.name}else state.events.map {it.title}
                    names.size==2
                }
                val deckAt=android.os.SystemClock.elapsedRealtime()
                val state=model.localSearch.state.value
                assertEquals(setOf("Alpha$suffix","Beta$suffix"),if(mode==LocalSearchMode.BUSINESSES)state.businesses.map {it.name}.toSet()else state.events.map {it.title}.toSet())
                assertEquals(1L,f.release.count)
                ui.waitUntil(5000){!model.localSearch.state.value.loading&&!model.localSearch.state.value.enriching}
                val stableAt=android.os.SystemClock.elapsedRealtime()
                requireNativeFeedVisible(ui.activity);evidence("$frame-complete")
                val dir=File(ui.activity.getExternalFilesDir("validation"),"local-discovery")
                File(dir,"$frame.json").writeText(JSONObject().put("firstObservedVisibleCardMs",firstCardAt-started).put("twoUsefulRecordsObservedMs",deckAt-started)
                    .put("stableObservedMs",stableAt-started).put("indexRequests",f.requests.count {it.host in f.hosts})
                    .put("firstSemanticMatchWasHiddenWhileAnotherCardWasVisible",firstMatchHidden)
                    .put("scope","Owned native publisher/deck journey; no phone or live-provider performance claim.").toString())
            }finally {ui.runOnIdle {model.localSearch.stop()};runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}}
        }
    }
    @Test fun defaultPublisherErrorsUseTheSameRecoverableClassificationAsSocialSearch() {
        val error=assertThrows(SourceFailure::class.java){LocalWebDiscovery.parse("<h1>The server encountered an error</h1>","https://html.duckduckgo.com/html/","duckduckgo")}
        assertEquals(HealthStatus.UNAVAILABLE,error.status)
        assertTrue(error.message.orEmpty().startsWith("DuckDuckGo returned a server error"))
    }
    private fun nativeIndexDecks(fourget:Boolean,duck:Boolean=false,marked:Boolean=false) {
        val document="""<script type="application/ld+json">[{"@type":"LocalBusiness","@id":"https://publisher.fixture.invalid/","name":"Community workshop","address":{"streetAddress":"1 Example Street","addressLocality":"Example City"},"geo":{"latitude":10.0,"longitude":20.0}},{"@type":"Event","name":"Radio workshop","startDate":"${firstDeckArea.today().plusDays(1)}","location":{"name":"Community workshop","address":{"streetAddress":"1 Example Street","addressLocality":"Example City"},"geo":{"latitude":10.0,"longitude":20.0}}}]</script>"""
        val markedBody=if(!marked)null else "\uFEFF \t\r\n"+if(fourget)
            """{"status":"ok","web":[{"title":"Public workshop","url":"https://publisher.fixture.invalid/calendar"}]}"""
            else """{"0":{"title":"Public workshop","url":"https://publisher.fixture.invalid/calendar"}}"""
        for(mode in listOf(LocalSearchMode.BUSINESSES,LocalSearchMode.EVENTS))LocalIndexNativeFixture(document,fourget,duck,quickBody=markedBody).use {f->
            runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}
            ui.runOnIdle {
                model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                    override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit){
                        if(duck) {
                            val page=PublicSearchAdapter(f.duckSource,f.gateway,repo.routes).fetch(repo.routes.search(Platform.X,query.text))
                            onHits(page.collections.map {LocalWebHit(it.target.canonicalUrl,it.name)})
                        }else onHits(f.engine.search(query.text,SearchProvider.DARWIN,false))
                    }
                    override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                        if(duck&&source.url!="https://x.com/FixtureWorkshop/status/123")return LocalExtraction(validEmpty=true)
                        // Stage the HTTPS identity on an owned HTTP/SOCKS fixture;
                        // shipping URL, TLS and Gateway admission stay unchanged.
                        // The default-index fixture provides a social discovery
                        // reference; this owned publisher stands in for hydration,
                        // which has its own platform regression coverage.
                        val payload=f.gateway.text(if(duck)"http://publisher.fixture.invalid/calendar"else source.url.replace("https://","http://"),route=if(duck)NetworkRoute.DEFAULT else NetworkRoute.TOR)
                        return LocalStructuredData.html(payload.text,source.url,System.currentTimeMillis(),firstDeckArea)
                    }
                }
                model.localSearch.mode(mode);model.localSearch.area(firstDeckArea);model.localSearch.text("workshop")
                if(!marked)model.localSearch.search(force=true)
            }
            if(marked){requireNativeFeedVisible(ui.activity);ui.onNodeWithTag("Run discovery search").performClick()}
            try {
                ui.waitUntil(if(duck)8000 else 6000){if(mode==LocalSearchMode.BUSINESSES)model.localSearch.state.value.businesses.any {it.name=="Community workshop"}else model.localSearch.state.value.events.any {it.title=="Radio workshop"}}
                val title=if(mode==LocalSearchMode.BUSINESSES)"Community workshop"else "Radio workshop"
                ui.onNodeWithText(title).assertIsDisplayed();assertEquals(1L,f.release.count)
                assertTrue(f.requests.any {it.startsWith(if(duck)"first-index.fixture.invalid/lite/?"else "quick-index.fixture.invalid/"+if(fourget)"api/v1/web?"else "api.php?")});assertTrue(f.requests.any {it.startsWith("publisher.fixture.invalid/")})
                if(marked)requireNativeFeedVisible(ui.activity)
                evidence("${if(marked)"marked-"else ""}${if(duck)"default"else if(fourget)"independent"else "structured"}-index-${mode.name.lowercase()}")
            }catch(e:Throwable) {
                if(marked){requireNativeFeedVisible(ui.activity);evidence("marked-${if(fourget)"independent"else "structured"}-${mode.name.lowercase()}-failure")}
                throw e
            }finally {ui.runOnIdle {model.localSearch.stop()};runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}}
        }
    }

    @Test fun firstCardsCanUseFallbackPublishersBeyondTheFirstBatch() {
        for(mode in listOf(LocalSearchMode.BUSINESSES,LocalSearchMode.EVENTS))for(streamed in listOf(false,true)) {
            val calls=java.util.concurrent.atomic.AtomicInteger()
            val owner=place.copy(id="fixture-fallback-business",name="Community workshop",address="1 Example Street",locality=firstDeckArea.name,point=firstDeckArea.point,phones=emptyList(),socials=emptyList(),websites=emptyList(),sourceIds=listOf("fixture-fallback-business"))
            val session=LocalEvent("fixture-fallback-event","Radio workshop",LocalEventTime(firstDeckArea.today().plusDays(1).toString(),allDay=true),venue=owner.name,locality=firstDeckArea.name,point=firstDeckArea.point,sourceIds=listOf("fixture-fallback-event"))
            runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}
            ui.runOnIdle {
                model.localSearch.backend=object:LocalDiscoveryBackend by fixture(LocalExtraction(validEmpty=true)) {
                    override suspend fun discover(query:LocalDiscoveryQuery,onHits:suspend(List<LocalWebHit>)->Unit) {
                        val batches=if(streamed)listOf((1..6).toList(),listOf(7,8),listOf(9))else listOf((1..9).toList())
                        for(batch in batches)onHits(batch.map {LocalWebHit("https://publisher-$it.fixture.invalid/","Publisher $it")})
                    }
                    override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                        if(!source.url.contains("publisher-"))return LocalExtraction(validEmpty=true)
                        calls.incrementAndGet()
                        return if(source.url=="https://publisher-9.fixture.invalid/") {
                            if(mode==LocalSearchMode.BUSINESSES)LocalExtraction(businesses=listOf(owner))else LocalExtraction(events=listOf(session))
                        }else LocalExtraction(validEmpty=true)
                    }
                }
                model.localSearch.mode(mode);model.localSearch.area(firstDeckArea);model.localSearch.text("workshop");model.localSearch.search(force=true)
            }
            try {
                ui.waitUntil(8000){if(mode==LocalSearchMode.BUSINESSES)model.localSearch.state.value.businesses.any {it.id==owner.id}else model.localSearch.state.value.events.any {it.id==session.id}}
                if(streamed)assertEquals(9,calls.get())else assertTrue(calls.get() in 7..9)
            }finally {ui.runOnIdle {model.localSearch.stop()};runBlocking(Dispatchers.IO){repo.localDiscovery.writableDatabase.delete("sources","area=?",arrayOf(firstDeckArea.cacheKey))}}
        }
    }

    @Test fun opportunityMigrationRequeuesSuccessfulPagesButPreservesFailureRestsAndSavedSnapshots():Unit=runBlocking {
        val name="opportunity-upgrade-${System.nanoTime()}.db"
        val healthy=LocalPublisherSource("https://library.fixture.invalid/calendar",nextCheckAt=System.currentTimeMillis()+86400000)
        val failed=healthy.copy(url="https://library.fixture.invalid/offline",failures=3)
        try {withContext(Dispatchers.IO) {
            LocalDiscoveryStore(ui.activity,databaseName=name).use {store->store.save(place);store.source(area,healthy);store.source(area,failed);store.cache("local-account:v2:old-success","usable",86400000);store.cache("local-account:v2:old-failure","unavailable",86400000);store.writableDatabase.version=8}
            LocalDiscoveryStore(ui.activity,databaseName=name).use {store->
                assertEquals(9,store.readableDatabase.version)
                assertEquals("usable",store.cache("local-account:v2:old-success"));assertEquals("unavailable",store.cache("local-account:v2:old-failure"))
                assertEquals(0L,store.sources(area).single {it.url==healthy.url}.nextCheckAt)
                assertEquals(failed,store.sources(area).single {it.url==failed.url})
                assertEquals(place,store.businesses(null,true).single())
            }
        }}finally {ui.activity.deleteDatabase(name)}
    }
}
