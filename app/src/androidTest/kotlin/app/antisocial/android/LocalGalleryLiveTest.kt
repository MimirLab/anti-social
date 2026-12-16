/* anti social, GPL-3.0-or-later. Opt-in, private input, production acquisition. */
package app.antisocial.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.antisocial.core.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.runner.RunWith
import java.io.File

/** No injected URLs, listings, photos or replacement responses. Real input
 * and the private route trace belong only on an isolated fixture emulator. */
@RunWith(AndroidJUnit4::class)
class LocalGalleryLiveTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun aRealBusinessSearchCanOpenAnActualPhotograph() {
        val args=InstrumentationRegistry.getArguments()
        Assume.assumeTrue(args.getString("antisocialGalleryLive")=="true"&&
            args.getString("antisocialIsolatedFixtureDevice")=="true")
        val area=LocalLiveInput.area()
        val query=LocalLiveInput.text("antisocialGalleryQuery",160)
        val repo=(ui.activity.application as AntiSocialApplication).repo
        runBlocking {repo.awaitReady()}
        runBlocking(Dispatchers.IO){repo.localDiscovery.cleanup(true)}
        val model=ViewModelProvider(ui.activity,AntiSocialViewModel.Factory(repo))[AntiSocialViewModel::class.java]
        val controller=model.localSearch
        val backend=controller.backend
        val savedAreas=repo.prefs.localAreas
        val selectedArea=repo.prefs.localArea
        val dir=File(ui.activity.getExternalFilesDir("validation"),"gallery-live").apply {mkdirs()}
        val report=File(dir,"routes.txt").apply {writeText("")}
        val start=android.os.SystemClock.elapsedRealtime()
        fun trace(text:String)=synchronized(report) {report.appendText((android.os.SystemClock.elapsedRealtime()-start).toString()+" "+text+"\n")}
        fun screen(name:String) {
            val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            File(dir,"$name.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
            bitmap.recycle()
        }
        val siteOnly=args.getString("antisocialGalleryWebsiteOnly")=="true"
        if(siteOnly)trace("Yelp detail reader disabled for website fallback test")
        val watched=object:LocalDiscoveryBackend by backend {
            override val yelpAvailable get()=!siteOnly&&backend.yelpAvailable
            override suspend fun yelpLinks(area:LocalArea,owner:LocalBusiness):List<LocalWebHit> {
                trace("index "+owner.name)
                return try {backend.yelpLinks(area,owner).also {trace("leads "+it.map {hit->hit.url.substringBefore('?')}.distinct().take(5))}}
                catch(e:Exception){trace("index "+e.javaClass.simpleName+" "+e.message);throw e}
            }
            override suspend fun read(source:LocalPublisherSource,query:LocalDiscoveryQuery,business:LocalBusiness?):LocalExtraction {
                if(!LocalYelpRoutes.handles(source.url))return backend.read(source,query,business).also {data->
                    if(data.businesses.any {!it.websitePhotos.isNullOrEmpty()})trace("website photos "+data.businesses.sumOf {it.websitePhotos.orEmpty().size}+
                        " on "+source.url.substringBefore('?').take(150)+" for "+business?.name?.take(100))
                }
                trace("read "+source.url)
                return try {backend.read(source,query,business).also {trace("photos "+it.businesses.sumOf {b->b.yelp?.photos.orEmpty().size})}}
                catch(e:Exception){trace(e.javaClass.simpleName+" "+(e as? SourceFailure)?.httpStatus+" "+e.message);throw e}
            }
        }
        fun exists(tag:String)=ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        try {
            ui.runOnIdle {
                model.section("discover")
                controller.backend=watched
                controller.mode(LocalSearchMode.BUSINESSES)
                controller.area(area)
                controller.saved(false)
                controller.text(query)
                controller.search(force=true)
            }
            ui.waitUntil(110000){controller.state.value.businesses.isNotEmpty()||controller.state.value.phase==LocalSearchPhase.COMPLETE}
            val state=controller.state.value
            trace("deck "+state.businesses.size+" ready="+repo.tor.state.value.ready+" originals="+repo.prefs.originalFallback+" "+state.coverage)
            screen("deck")
            val owner=state.groups.firstOrNull()?.locations?.firstOrNull() ?: error("No business delivered")
            trace("open "+owner.name+" / "+owner.address+" / "+owner.locality+" / "+owner.category)
            ui.waitUntil(8000){exists("Business "+owner.id)}
            ui.onNodeWithTag("Business "+owner.id).performClick()
            ui.waitUntil(6000){exists("Business details")}
            try {
                ui.waitUntil(34000){exists("Business photos")}
            } finally {
                val row=controller.state.value.businesses.firstOrNull {it.id==owner.id}
                trace("published "+row?.yelp?.photos.orEmpty().size+" directory, "+row?.websitePhotos.orEmpty().size+" website")
                ui.waitForIdle()
                android.os.SystemClock.sleep(300)
                screen("details")
            }
            ui.onNodeWithTag("Business photos").assertTextContains("Photos").performScrollTo().performClick()
            try {
                ui.waitUntil(6000){exists("Business photo 0")}
                ui.onNodeWithTag("Business photo 0").assertExists()
                trace("grid")
                val picture=hasAnyAncestor(hasTestTag("Business photo 0")) and hasContentDescription("",substring=true) and
                    !hasContentDescription("Retry image")
                ui.waitUntil(22000){ui.onAllNodes(picture,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
            } finally {screen("lookup")}
            android.os.SystemClock.sleep(450)
            screen("grid")
            ui.onNodeWithTag("Business photo 0").performClick()
            ui.waitUntil(25000){
                val row=controller.state.value.businesses.firstOrNull {it.id==owner.id} ?: return@waitUntil false
                LocalBusinessPhotos.visible(row,repo.prefs.originalFallback).map(LocalBusinessPhotos::attribution).distinct().any {
                    it.isNotBlank()&&ui.onAllNodes(hasContentDescription(it,substring=true),useUnmergedTree=true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            android.os.SystemClock.sleep(450)
            screen("image")
            trace("decoded")
        } finally {
            ui.runOnIdle {
                controller.stop()
                controller.backend=backend
                repo.prefs.localAreas=savedAreas
                repo.prefs.localArea=selectedArea
            }
        }
    }
}
