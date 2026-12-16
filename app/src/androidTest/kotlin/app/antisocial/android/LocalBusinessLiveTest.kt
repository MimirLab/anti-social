package app.antisocial.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.antisocial.core.*
import com.google.gson.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import org.junit.*
import org.junit.runner.RunWith
import org.json.JSONObject
import java.io.File

@RunWith(AndroidJUnit4::class)
class LocalBusinessLiveTest {
    /** Isolate the website-to-profile path from index availability. Keep the
     * business and address in private instrumentation arguments. */
    @Test fun suppliedSiteSeparatesDeclaredAccountsFromReadableProfiles()=runBlocking {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("antisocialSiteAccounts")=="true")
        val shop=LocalLiveInput.business("antisocialLiveShop")
        val area=LocalLiveInput.area()
        require(shop.socials.isEmpty())
        val url=shop.websites.single()
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val repo=(context.applicationContext as AntiSocialApplication).repo
        repo.awaitReady()
        val backend=PublicLocalDiscoveryBackend(repo)
        val query=LocalDiscoveryQuery(area)
        val data=withContext(Dispatchers.IO){withTimeout(20_000){
            backend.read(LocalPublisherSource(url,businessId=shop.id,label=shop.name),query,shop)
        }}
        val owner=data.businesses.single {it.id==shop.id}
        val accounts=owner.socials.mapNotNull {repo.routes.recognize(it)}.filter(LocalBusinessSocial::declaredProfile)
            .distinctBy {AccountLinkage.key(it,repo.routes)}.take(4)
        val statuses=JsonObject()
        for(target in accounts) {
            val status=try {
                val result=withContext(Dispatchers.IO){withTimeout(16_000){
                    backend.read(LocalPublisherSource(target.canonicalUrl,LocalSourceKind.SOCIAL,owner.id,owner.name),query,owner)
                }}
                if(result.businesses.any {it.id==owner.id})"readable"else "empty"
            }catch(e:TimeoutCancellationException){currentCoroutineContext().ensureActive();"timeout"}
            catch(e:CancellationException){throw e}
            catch(e:SourceFailure){e.status.name}
            catch(e:Exception){e.javaClass.simpleName}
            statuses.addProperty(target.platform.id,status)
        }
        println("Business social check: declared=${owner.socials.size} profileChecks=$statuses")
        Assert.assertTrue("No account links on the supplied site reached a reader route",accounts.isNotEmpty())
    }

    @Test fun suppliedBusinessesUseProductionDiscoveryAndWashing()=runBlocking {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("antisocialLocalBusinessLive")=="true")
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("antisocialIsolatedFixtureDevice")=="true")
        val area=LocalLiveInput.area();val cases=LocalLiveInput.businessCases()
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val repo=(context.applicationContext as AntiSocialApplication).repo
        repo.awaitReady();val before=repo.prefs.export().toString();val report=JsonObject();val runs=JsonArray()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main);val controller=LocalDiscoveryController(repo,scope)
        try {
            repo.prefs.originalFallback=true;repo.prefs.searchProvider=SearchProvider.DUCKDUCKGO
            withContext(Dispatchers.IO){repo.localDiscovery.cleanup(clear=true)}
            withContext(Dispatchers.Main){controller.mode(LocalSearchMode.BUSINESSES);controller.area(area)}
            for(case in cases) {
                val query=case.query
                val start=android.os.SystemClock.elapsedRealtime()
                withContext(Dispatchers.Main){controller.text(query);controller.search()}
                var firstMs:Long?=null
                val progress=JsonArray();var previous:List<Int>?=null
                val watcher=launch {controller.state.collect {snapshot->
                    if(firstMs==null&&snapshot.businesses.any {b->LocalDiscoveryFilter.matches(query,LocalBusinessRouting.text(b))})firstMs=android.os.SystemClock.elapsedRealtime()-start
                    val chain=case.groupedName?.let {name->snapshot.groups.filter {g->g.locations.any {LocalBusinessOwnership.sameBrand(name,LocalBusinessDeck.label(it))}}}
                    val counts=listOf(snapshot.groups.size,snapshot.businesses.size,chain?.size ?: 0,chain?.sumOf {it.locations.size} ?: 0)
                    if(counts!=previous&&progress.size()<64){previous=counts;progress.add(JsonObject().apply {
                        addProperty("elapsedMs",android.os.SystemClock.elapsedRealtime()-start);addProperty("cards",counts[0]);addProperty("locations",counts[1])
                        if(chain!=null){addProperty("chainCards",counts[2]);addProperty("chainLocations",counts[3])}
                    })}
                }}
                val state=withTimeout(180_000){controller.state.first {!it.loading&&!it.enriching}}
                watcher.cancelAndJoin()
                val row=JsonObject().apply {addProperty("query",query);addProperty("elapsedMs",android.os.SystemClock.elapsedRealtime()-start);addProperty("firstCardMs",firstMs);addProperty("cards",state.groups.size);addProperty("locations",state.businesses.size);add("progress",progress);add("coverage",Gson().toJsonTree(state.coverage));add("businesses",Gson().toJsonTree(state.businesses));add("groups",Gson().toJsonTree(state.groups))}
                runs.add(row);report.add("runs",runs)
                File(context.filesDir,"local-business-live.json").writeText(GsonBuilder().setPrettyPrinting().create().toJson(report))
                Assert.assertTrue("No native business cards for $query",state.businesses.isNotEmpty())
                Assert.assertTrue(state.businesses.all {it.point?.let {p->area.point.distanceKm(p)<=area.radiusKm} ?: LocalDiscoveryFilter.locality(area,it.locality)})
                case.excludedAccount?.let {excluded->Assert.assertFalse(state.businesses.any {it.socials.any {url->url.contains(excluded,true)}})}
                case.uniqueName?.let {name->Assert.assertEquals("The same physical business must occupy one card",1,state.businesses.count {LocalDiscoveryMerge.businessName(it.name).contains(LocalDiscoveryMerge.businessName(name))})}
                case.uniqueAddress?.let {address->Assert.assertEquals("Address copies must be one physical business",1,state.businesses.count {it.address.contains(address,true)})}
                case.groupedName?.let {name->
                    val groups=state.groups.filter {g->g.locations.any {LocalBusinessOwnership.sameBrand(name,LocalBusinessDeck.label(it))}}
                    Assert.assertTrue("The live chain check requires multiple retrieved locations",groups.sumOf {it.locations.size}>=2)
                    Assert.assertEquals("A chain's locations must occupy one reading card",1,groups.size)
                }
            }
            report.addProperty("torReady",repo.tor.state.value.ready);report.addProperty("status","verified")
        }finally {
            File(context.filesDir,"local-business-live.json").writeText(GsonBuilder().setPrettyPrinting().create().toJson(report))
            withContext(Dispatchers.Main){controller.close()};scope.cancel();repo.prefs.restore(JSONObject(before));repo.localSearchConnection(false)
        }
    }
}

/** Opt-in only. Check the difference between a reachable profile and a
 * timeline that actually delivers posts. Inputs and screenshots stay private. */
@RunWith(AndroidJUnit4::class)
class BusinessAccountReaderLiveTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun suppliedShopOpensPublishedProfilesInTheNativeReader() {
        val registry=InstrumentationRegistry.getInstrumentation()
        val args=InstrumentationRegistry.getArguments()
        Assume.assumeTrue(args.getString("antisocialShopVisit")=="true"&&args.getString("antisocialIsolatedFixtureDevice")=="true")
        val input=LocalLiveInput.business("antisocialLiveShop").copy(id="fixture-visit-"+java.util.UUID.randomUUID())
        val repo=(ui.activity.application as AntiSocialApplication).repo
        val vm=ViewModelProvider(ui.activity,AntiSocialViewModel.Factory(repo))[AntiSocialViewModel::class.java]
        val owner=runBlocking(Dispatchers.IO) {
            repo.awaitReady()
            val source=LocalPublisherSource(input.websites.single(),businessId=input.id,label=input.name)
            withTimeout(25_000) {PublicLocalDiscoveryBackend(repo).read(source,LocalDiscoveryQuery(LocalLiveInput.area()),input)}
                .businesses.single {it.id==input.id}
        }
        val choices=businessAccounts(repo.routes,emptyList(),owner.socials).map {it.target}
            .filter {ReaderScope.isFeedSource(it.platform)}.take(4)
        Assert.assertTrue("No listed public accounts to visit",choices.isNotEmpty())
        val output=File(ui.activity.getExternalFilesDir("validation"),"shop-visits").apply {mkdirs()}
        val log=File(output,"results.txt").apply {writeText("profiles planned="+choices.size+"\n")}
        var delivered=0
        runBlocking(Dispatchers.IO){repo.localDiscovery.save(owner)}
        try {
            ui.runOnIdle {vm.section("saved")}
            val card="Business ${owner.id}"
            ui.waitUntil(12_000){ui.onAllNodesWithTag(card).fetchSemanticsNodes().isNotEmpty()}
            ui.onNodeWithTag(card).performClick()
            choices.forEachIndexed {index,target->
                val button="Business account ${target.canonicalUrl}"
                ui.onNodeWithTag(button).performScrollTo().performClick()
                ui.waitUntil(5_000){vm.screen.value.target==target}
                val start=android.os.SystemClock.elapsedRealtime()
                ui.waitUntil(48_000){
                    val state=vm.screen.value
                    !state.loading||state.page?.posts?.any {!it.preview}==true||android.os.SystemClock.elapsedRealtime()-start>45_000
                }
                val state=vm.screen.value
                val count=state.page?.posts.orEmpty().count {!it.preview}
                if(count>0&&state.target==target)delivered++
                val outcome=when {state.target!=target->"superseded";count>0->"posts";state.loading->"timeout";state.error!=null->"unavailable";else->"profile only"}
                log.appendText("${target.platform.id} $outcome count=$count\n")
                ui.waitForIdle()
                android.os.SystemClock.sleep(350)
                val image=registry.uiAutomation.takeScreenshot()
                File(output,"visit-$index.png").outputStream().use {image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
                image.recycle()
                ui.onNodeWithContentDescription("Back").performClick()
                ui.onNodeWithTag(button).assertIsDisplayed()
            }
            log.appendText("profiles with posts=$delivered of "+choices.size+"\n")
            Assert.assertTrue("Navigation succeeded but no target returned readable posts",delivered>0)
        }finally {
            runBlocking(Dispatchers.IO){repo.localDiscovery.removeSaved(owner.id)}
        }
    }
}
