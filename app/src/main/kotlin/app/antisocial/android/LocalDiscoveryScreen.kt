/* AntiSocial, GPL-3.0-or-later. Native regional search and locally preserved discovery records. */
package app.antisocial.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antisocial.core.*
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun LocalDiscoveryScreen(vm:AntiSocialViewModel, panel:DiscoveryPanel?, showPanel:(DiscoveryPanel?)->Unit) {
    val controller=vm.localSearch
    // Read one immutable snapshot. Lazy content can be measured between
    // emissions, including while a new date filter replaces the entire deck.
    val state=controller.state.collectAsState().value
    val context=LocalContext.current
    val focus=LocalFocusManager.current;val scope=rememberCoroutineScope()
    val outings=state.mode==LocalSearchMode.EVENTS && state.events.isNotEmpty() && !state.savedOnly
    val now=rememberOutingTime(outings)
    val today=if(outings)state.area?.today(now)else null
    val outingRows=remember(state.events,state.area,today,state.window) {
        val dates=state.events.map {event->LocalEventTiming.date(event.start,state.area)?.let {start->
            if(today!=null&&start<today)today else start
        }}
        val headings=state.window==LocalEventWindow.TONIGHT||dates.firstOrNull()!=dates.lastOrNull()
        state.events.mapIndexed {index,event->
            event to dates[index]?.takeIf {headings && it!=dates.getOrNull(index-1)}
        }
    }
    // No network poll. Reproject only at a day boundary or a known end.
    LaunchedEffect(today,now,outings) {
        if(outings && (state.events.any {LocalEventTiming.ended(it,state.area,now)} ||
                today!=state.area?.today(now-60_000L))) controller.publish()
    }
    LaunchedEffect(controller){if(controller.state.value.savedOnly)controller.saved(false)}
    DisposableEffect(controller){onDispose {controller.stop();vm.repo.localSearchConnection(false)}}
    var selectedPlatform by remember {mutableStateOf(vm.repo.prefs.activePlatform)}
    var business by remember {mutableStateOf(vm.screen.value.returningBusiness)}
    var event by remember {mutableStateOf<LocalEvent?>(null)}
    var candidate by remember {mutableStateOf<LocalAnnouncementCandidate?>(null)}
    var showPossible by rememberSaveable {mutableStateOf(false)}
    var flyer by remember {mutableStateOf<Pair<String,String>?>(null)}
    var importError by remember {mutableStateOf<String?>(null)}
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {uri->if(uri!=null)scope.launch {
        try {val body=withContext(Dispatchers.IO){context.contentResolver.openInputStream(uri)?.use {stream->val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val count=stream.read(buffer);if(count<0)break;require(output.size()+count<=8*1024*1024){"Choose a regional place pack smaller than 8 MB"};output.write(buffer,0,count)};output.toString("UTF-8")} ?: error("Could not read this file")};controller.importPlaces(body)}catch(e:Exception){importError=e.message}
    }}
    fun submit() {
        focus.clearFocus()
        if(state.mode==LocalSearchMode.POSTS) {
            val text=state.text.trim();if(text.isNotBlank()){if(text.startsWith("https://",true)||text.startsWith("http://",true))vm.openLink(text)else vm.open(vm.repo.routes.search(selectedPlatform,text),true)}
        }else if(state.area==null&&!state.savedOnly)showPanel(DiscoveryPanel.SEARCH_IN_AREA) else controller.search()
    }
    DiscoveryLayout(controls = {
        DiscoveryModes(state.mode) { mode -> focus.clearFocus(); controller.mode(mode) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val colors = MaterialTheme.colorScheme
            if(state.mode==LocalSearchMode.POSTS) {
                val sites=vm.repo.prefs.selected.filter(ReaderScope::isFeedSource)
                val siteList=rememberLazyListState(initialFirstVisibleItemIndex=sites.indexOf(selectedPlatform).coerceAtLeast(0))
                LazyRow(state=siteList,horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.selectableGroup().testTag("Post search platforms")) {
                    items(sites,key={it.id}) {p->
                        val active=selectedPlatform==p
                        val shape=RoundedCornerShape(16.dp)
                        Box(Modifier.size(48.dp).clip(shape).background(if(active)BrandMint else colors.surface)
                            .border(1.dp,if(active)BrandMint else colors.outlineVariant,shape)
                            .selectable(selected=active,role=Role.Tab,onClick={selectedPlatform=p})
                            .testTag("Search site ${p.id}"),contentAlignment=Alignment.Center) {
                            Icon(painterResource(platformIcon(p)),p.label,Modifier.size(22.dp),
                                tint=if(active)BrandInk else colors.onSurface)
                        }
                    }
                }
            }
            val hint = when (state.mode) {
                LocalSearchMode.POSTS -> "Search posts or paste a link"
                LocalSearchMode.BUSINESSES -> "Name, service or cuisine"
                LocalSearchMode.EVENTS -> "What would you like to do?"
            }
            val localDeck = state.mode != LocalSearchMode.POSTS && (state.phase != LocalSearchPhase.IDLE ||
                state.groups.isNotEmpty() || state.events.isNotEmpty() || state.announcements.isNotEmpty())
            DiscoveryQuery(state.text, hint, controller::text, ::submit,
                clearable = state.text.isNotEmpty() || localDeck,
                onClear = { focus.clearFocus(); showPossible = false; controller.clearQuery() })
        }
        if (state.mode == LocalSearchMode.EVENTS && !state.savedOnly) LocalDateControls(state, controller)
    }) {
        if (state.mode != LocalSearchMode.POSTS && state.area != null) LocalResultStatus(state, controller::stop)
        val resultList=key(state.cleared,state.mode,state.area?.id,state.text,state.window,state.freeOnly,state.savedOnly){rememberLazyListState()}
        when(state.mode) {
            LocalSearchMode.POSTS->ReaderWelcome(
                "Search ${selectedPlatform.label}",
                searchSpot(selectedPlatform).line,
                Modifier.verticalScroll(key(selectedPlatform, state.cleared) { rememberScrollState() })
                    .padding(horizontal=16.dp,vertical=12.dp),
                scene=ReaderScene.SEARCH, showArtwork=LocalConfiguration.current.screenHeightDp>=500 || state.cleared,
                searchPlatform=selectedPlatform
            )
            else->LazyColumn(Modifier.fillMaxSize().testTag("Local discovery results"),state=resultList,contentPadding=PaddingValues(start=16.dp,end=16.dp,top=4.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                state.message?.let { message -> item {
                    Text(message, Modifier.padding(horizontal=4.dp,vertical=8.dp).testTag("Discovery status"),
                        style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                } }
                if((state.mode==LocalSearchMode.BUSINESSES&&state.businesses.isEmpty())||
                    (state.mode==LocalSearchMode.EVENTS&&state.events.isEmpty()))item {
                    DiscoveryStart(state, onSearch = ::submit, onArea = {
                        focus.clearFocus()
                        showPanel(if (state.text.isBlank()) DiscoveryPanel.AREA else DiscoveryPanel.SEARCH_IN_AREA)
                    },
                        onExample = { topic -> controller.text(topic); submit() })
                }
                if(state.mode==LocalSearchMode.BUSINESSES)items(state.groups,key={it.id}) {group->val place=group.primary
                    val activityKeys=remember(group.locations){group.locations.flatMap(::businessWorkKeys).toSet()}
                    BusinessCard(place,state.area,state.unit,group.locations.all {it.id in state.saved},onOpen={business=place},onSave={controller.save(group)},onSocial={vm.openBusinessLink(it)},locations=group.locations.size,label=group.title,
                        activity={CardActivity(vm.repo.cardWork,activityKeys,place.id,local=true,discoveryPending=state.loading||state.enriching)})}
                if(state.mode==LocalSearchMode.EVENTS)items(outingRows,key={it.first.id}) {(session,day)->
                    if(day!=null) {
                        OutingDay(day,today,state.window==LocalEventWindow.TONIGHT)
                        Spacer(Modifier.height(8.dp))
                    }
                    EventCard(session,state.area,session.id in state.saved,unknowns=state.eventUnknowns[session.id].orEmpty(),
                        now=now,unit=state.unit,onOpen={event=session},onSave={controller.save(session)},
                        activity={CardActivity(vm.repo.cardWork,eventWorkKeys(session),session.id,local=true,discoveryPending=state.loading||state.enriching)})
                }
                if(state.mode==LocalSearchMode.EVENTS&&state.announcements.isNotEmpty()) {
                    item {TextButton(onClick={showPossible=!showPossible},modifier=Modifier.testTag("Possible events toggle")){Icon(if(showPossible)Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null);Text("Possible events · ${state.announcements.size}")}}
                    if(showPossible)items(state.announcements,key={"possible:"+it.id}) {item->OutlinedCard(onClick={candidate=item},modifier=Modifier.fillMaxWidth().testTag("Possible event ${item.id}")) {Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(item.title,fontWeight=FontWeight.SemiBold);Text(item.missing.joinToString(" · "),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
                }
                if(state.more&&!state.loading&&!state.enriching&&!state.savedOnly)item {TextButton(onClick={controller.search(more=true)},modifier=Modifier.fillMaxWidth()){Text("Check more public sources")}}
                if(state.coverage.isNotEmpty()&&!state.loading)item {TextButton(onClick={showPanel(DiscoveryPanel.COVERAGE)}){Text("Source details",fontSize=12.sp)}}
                if(state.businesses.isNotEmpty()||state.events.isNotEmpty())item {Text("Public records can be incomplete or out of date. Check the linked source before travelling.",fontSize=11.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            }
        }
    }
    if (panel == DiscoveryPanel.AREA || panel == DiscoveryPanel.SEARCH_IN_AREA) AreaPicker(controller,
        onClose = { showPanel(null) }, onImport = { importer.launch("application/*") },
        onSelected = {
            showPanel(null)
            if (panel == DiscoveryPanel.SEARCH_IN_AREA) controller.search()
        })
    if(panel==DiscoveryPanel.COVERAGE)ModalBottomSheet(onDismissRequest={showPanel(null)}) {Column(Modifier.padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Public sources",style=MaterialTheme.typography.headlineSmall)
        Text("Directories connect places to their websites and social accounts. We read public calendars and structured page information, then keep the discoveries locally. A reachable page does not guarantee readable content.")
        Text("Place records: Overture Maps via Fused; © OpenStreetMap contributors via Overpass and Photon (ODbL); published AllThePlaces brand data (CC0). Area names: GeoNames via Open-Meteo. Regional lookup and search requests travel through Tor. Private.coffee’s provider privacy policy is available at overpass.private.coffee. Selected websites follow your reading connection settings.",fontSize=13.sp)
        Text("Each search checks a small batch and reuses recent discoveries. Name and category searches cover your chosen radius. Precise results connect to nearby identity records; publisher pages fill the missing details. Incomplete announcements stay under Possible events until their date and venue can be established.",fontSize=13.sp)
        Text("${state.checked} public pages checked in this search",fontWeight=FontWeight.SemiBold)
        if(state.enriching)TextButton(onClick={controller.stop();showPanel(null)}){Text("Pause background details")}
        state.coverage.forEach {Text(it,fontSize=12.sp)}
        TextButton(onClick={showPanel(null);controller.search(force=true)}){Text("Refresh public sources")}
        Spacer(Modifier.height(24.dp))
    }}
    business?.let {selected->
        val value=state.businesses.firstOrNull {it.id==selected.id} ?: state.businesses.firstOrNull {LocalDiscoveryMerge.sameBusiness(selected,it)} ?: selected
        // Follow the resolved branch across alias reconciliation. Stopping the
        // Activity can leave the entire detail sheet in composition.
        val eligible=remember(value){LocalMenuRouting.restaurant(value)}
        LifecycleStartEffect(value.id,state.area,state.savedOnly,eligible) {
            controller.menu(value)
            onStopOrDispose {controller.stopMenu()}
        }
        LifecycleStartEffect(value.id,state.savedOnly,value.address.isNotBlank()) {
            controller.inspectAccounts(value.id)
            onStopOrDispose {controller.stopAccounts()}
        }
        val locations=state.groups.firstOrNull {group->group.locations.any {it.id==value.id}}?.locations.orEmpty()
        BusinessDetails(value,state.area,state.unit,value.id in state.saved,repo=vm.repo,published=state.publishedLinks[value.id].orEmpty(),menuLoading=state.menuLoading==value.id,onMenuRefresh=if(state.savedOnly)null else ({controller.menu(value,true)}),onDismiss={business=null},onSave={controller.save(value)},
            onSocial={vm.openBusinessLink(it,value)},onRead={business=null;vm.articles.open(it)},locations=locations,onLocation={business=it},clean=vm.repo.cleaner::clean,
            checkHygiene=if(state.savedOnly)null else controller.backend::hygiene,
            activity={CardActivity(vm.repo.cardWork,businessWorkKeys(value),value.id,local=true,discoveryPending=state.loading||state.enriching)})
    }
    event?.let {selected->
        val value=state.events.firstOrNull {it.id==selected.id} ?: state.events.firstOrNull {LocalDiscoveryMerge.sameEvent(selected,it)} ?: selected
        EventDetails(value,state.area,state.text,onDismiss={event=null},saved=value.id in state.saved,onSave={controller.save(value)},onRead={url->event=null;if(vm.repo.routes.recognize(url)!=null)vm.openLink(url)else vm.articles.open(url,value)},onImage={url,source->flyer=url to source},repo=vm.repo,
            activity={CardActivity(vm.repo.cardWork,eventWorkKeys(value),value.id,local=true,discoveryPending=state.loading||state.enriching)})
    }
    candidate?.let {value->LocalDetailSheet(onDismiss={candidate=null}) {Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(value.title,style=MaterialTheme.typography.headlineSmall)
        Text(value.missing.joinToString(" · "),color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.text)
        value.image?.let {url->TextButton(onClick={flyer=url to value.sourceUrl}){Text("View flyer")}}
        EvidenceDetails(value.evidence,onOpen={candidate=null;vm.articles.open(it)},onImage={url,source->flyer=url to source},clean=vm.repo.cleaner::clean)
        TextButton(onClick={candidate=null;if(vm.repo.routes.recognize(value.sourceUrl)!=null)vm.openLink(value.sourceUrl)else vm.articles.open(value.sourceUrl)}){Text("Read announcement")}
        Spacer(Modifier.height(24.dp))
    }}}
    flyer?.let {(url,source)->MediaViewer(listOf(Media(url)),0,source,vm.repo,onClose={flyer=null})}
    importError?.let {error->AlertDialog(onDismissRequest={importError=null},text={Text(error)},confirmButton={TextButton(onClick={importError=null}){Text("Close")}})}
}

@Composable internal fun SocialAccounts(urls:List<String>,onOpen:(String)->Unit) {
    val accounts=urls.mapNotNull {url->SocialLinkHosts.platform(url)?.takeIf(ReaderScope::isFeedSource)?.let {it to url}}.distinctBy {it.second.trimEnd('/')}.take(8)
    if(accounts.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {accounts.forEach {(platform,url)->IconButton(onClick={onOpen(url)}){PlatformMark(platform,25.dp,"Open ${platform.label} account")}}}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun BusinessDetails(value:LocalBusiness,area:LocalArea?,unit:LocalDistanceUnit,saved:Boolean,menuLoading:Boolean,onMenuRefresh:(()->Unit)?,onDismiss:()->Unit,onSave:()->Unit,onSocial:(String)->Unit,onRead:(String)->Unit,
    locations:List<LocalBusiness> = emptyList(),onLocation:((LocalBusiness)->Unit)?=null,clean:(String)->String={it},repo:Repository?=null,published:List<String> = emptyList(),checkHygiene:(suspend (LocalBusiness,String)->LocalHygiene?)?=null,
    activity:(@Composable ()->Unit)?=null) {
    val context=LocalContext.current
    val visit=remember(value.id,value.evidence){LocalVisit.forPlace(value)}
    // Keep the reader's requested inspection alive while a child sheet replaces
    // the details. A different branch or record always starts without a result.
    val inspection=visit.hygieneRecord?.let {record->rememberInspection(value,record,checkHygiene)}
    var menuOpen by remember(value.id) { mutableStateOf(false) }
    var gallery by remember(value.id) { mutableStateOf<String?>(null) }
    val listing=value.yelp
    val originals=repo?.prefs?.originalFallback==true
    val pictures=remember(value.yelp,value.websitePhotos,originals){LocalBusinessPhotos.visible(value,originals)}
    val hasPhotos=repo!=null&&pictures.isNotEmpty()
    val menuPhotos=hasPhotos&&pictures.any {it.category=="menu"}
    if(gallery!=null&&hasPhotos&&repo!=null) {
        BusinessGallery(value.name,pictures,gallery!!,repo,onDismiss={gallery=null})
    }
    val scroll = key(value.id) { rememberScrollState() }
    var channel by remember(value.id) {mutableStateOf<app.antisocial.core.Target?>(null)}
    val accounts=remember(value.socials,published,repo,area==null) {
        repo?.let {
            if(area==null)businessAccounts(it.routes,emptyList(),value.socials)
            else businessAccounts(it.routes,value.socials,published)
        }.orEmpty()
    }
    if(channel!=null&&repo!=null) {
        BusinessVideos(channel!!,repo,onDismiss={channel=null},onOpen=onSocial)
        return
    }
    if(menuOpen) {
        RestaurantMenuSheet(value,menuLoading,onRefresh=onMenuRefresh,onDismiss={menuOpen=false},onRead=onRead,
            onPhotos=if(menuPhotos)({gallery="menu"})else null)
        return
    }
    fun contact(action:String,uri:String) {
        try {context.startActivity(android.content.Intent(action,android.net.Uri.parse(uri)))}
        catch(_:android.content.ActivityNotFoundException){android.widget.Toast.makeText(context,"No app is available for this contact action",android.widget.Toast.LENGTH_SHORT).show()}
    }
    val facts = remember(value) { LocalBusinessDetails.facts(value) }
    var showBookings by remember(value.id) { mutableStateOf(false) }
    val category = LocalBusinessContact.category(value.category)
        .takeUnless { it in setOf("Local Business", "Organization", "Place") }
    val subtitle = listOfNotNull(category, placeDistance(value, area, unit)).filter(String::isNotBlank).joinToString(" · ")
    LocalDetailSheet(onDismiss, activity, action = { DetailSave(saved, onSave) }) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal=16.dp)
            .testTag("Business details"), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            val look = placeLook(value, details = true)
            DetailPass(value.name, subtitle, value.status, event=false, look=look, badge={ PlacePassStamp(look.motif) }) {
                if (locations.size > 1 && onLocation != null) PlaceLocations(value, locations, area, unit, onLocation)
                if (value.address.isNotBlank()) DetailRow(Icons.Rounded.LocationOn, "Address", value.address)
                else if (value.locality.isNotBlank()) DetailRow(Icons.Rounded.LocationOn, "Area", value.locality)
                PlaceHours(value, facts.firstOrNull { it.field == "special hours" }?.value)
                visit.policy?.let { DetailRow(Icons.Rounded.People,"Booking policy",it) }
                if(listing!=null) {
                    if(value.hours.isBlank()&&listing.weekHours.isNotBlank()&&listing.weekEnd>System.currentTimeMillis()) {
                        var expanded by remember(value.id){mutableStateOf(false)}
                        DetailRow(Icons.Rounded.Schedule,"This week on Yelp",
                            if(expanded)listing.weekHours.replace(" · ","\n") else "View reported hours",
                            onClick={expanded=!expanded},trailing=if(expanded)Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore)
                    }
                    if(listing.rating!=null) {
                        val count=listing.reviews?.let {" · "+java.text.NumberFormat.getIntegerInstance().format(it)+if(it==1)" review" else " reviews"}.orEmpty()
                        DetailRow(Icons.Rounded.Star,"Yelp",listing.rating.toString()+" / 5"+count)
                    }
                }
                // All editions and offered documents live behind one stable
                // action, including before extraction and after a failed read.
                val menuLinks=remember(facts) { facts.filter {it.field=="menu"||it.field=="branch menu"}
                    .map {LocalMenuEditions.linkKey(it.value)}.toSet() }
                val orders=remember(facts) { facts.filter {it.field=="ordering"&&LocalMenuEditions.linkKey(it.value) !in menuLinks}
                    .distinctBy {LocalMenuEditions.linkKey(it.value)} }
                val hasMenu = menuPhotos || !value.menus.isNullOrEmpty() || menuLoading || menuLinks.isNotEmpty() || orders.size>1
                val links = facts.filter { it.field in LocalBusinessDetails.links && LocalDiscoveryIdentity.url(it.value)!=null }
                    .filterNot { it.field=="booking" || it.field=="menu" || it.field=="branch menu" || it.field=="ordering"&&it!=orders.firstOrNull() }
                    .distinctBy { it.value }.take(8)
                if (hasMenu || hasPhotos || visit.bookings.isNotEmpty() || links.isNotEmpty()) {
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal=14.dp, vertical=6.dp),
                        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        if (hasMenu) Button(onClick={ menuOpen=true }, modifier=Modifier.testTag("Read restaurant menu"),
                            shape=RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.RestaurantMenu,null,Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Menu")
                        }
                        if(hasPhotos) FilledTonalButton(onClick={gallery="all"},modifier=Modifier.testTag("Business photos"),
                            shape=RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.PhotoLibrary,null,Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photos")
                        }
                        if(visit.bookings.isNotEmpty()) FilledTonalButton(onClick={
                            val single=visit.bookings.singleOrNull()
                            if(single!=null)onRead(single) else showBookings=!showBookings
                        },shape=RoundedCornerShape(14.dp),modifier=Modifier.testTag("Business reservations")) {
                            Text("Reservations")
                            if(visit.bookings.size>1) Icon(if(showBookings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                null,Modifier.size(18.dp))
                        }
                        links.forEach { link ->
                            FilledTonalButton(onClick={ onRead(link.value) }, shape=RoundedCornerShape(14.dp)) {
                                Text(LocalBusinessDetails.links.getValue(link.field))
                            }
                        }
                    }
                }
            }
            if(showBookings&&visit.bookings.size>1) DetailGroup("Reservation options") {
                visit.bookings.forEach { target ->
                    val domain=IdentityDisplay.domain(target).removePrefix("www.")
                    val sameHost=visit.bookings.count {IdentityDisplay.domain(it).removePrefix("www.")==domain}>1
                    DetailRow(Icons.Rounded.People,if(sameHost)domain else "Booking page",
                        if(sameHost)LocalDiscoveryPresentation.url(target,clean) ?: domain else domain,
                        onClick={onRead(target)})
                }
            }
            val phones = value.phones.distinctBy { LocalBusinessContact.phoneKey(it) ?: it }.take(3)
            val emails = value.emails.orEmpty().mapNotNull(LocalBusinessContact::email).distinct().take(3)
            val sites = value.websites.sortedBy { LocalBusinessDetails.websitePriority(value,it) }
                .distinctBy { runCatching { java.net.URI(it).host.removePrefix("www.") }.getOrDefault(it) }.take(3)
            if (phones.isNotEmpty() || emails.isNotEmpty() || sites.isNotEmpty()) {
                DetailGroup("Get in touch") {
                    phones.forEach { phone ->
                        val dial = LocalBusinessContact.phone(phone)
                        DetailRow(Icons.Rounded.Call, "Phone", LocalBusinessContact.displayPhone(phone,area?.countryCode),
                            onClick=dial?.let { { contact(android.content.Intent.ACTION_DIAL,"tel:$it") } })
                    }
                    emails.forEach { email ->
                        DetailRow(Icons.Rounded.Email,"Email",email,
                            onClick={ contact(android.content.Intent.ACTION_SENDTO,"mailto:$email") })
                    }
                    sites.forEachIndexed { index, url ->
                        val label = when {
                            LocalBusinessDetails.directorySite(value,url) -> "Directory entry"
                            index == 0 -> "Website"
                            else -> "Related website"
                        }
                        DetailRow(Icons.Rounded.Language,label,IdentityDisplay.domain(url).removePrefix("www."),onClick={ onRead(url) })
                    }
                }
            }
            if(accounts.isNotEmpty()) {
                BusinessAccounts(accounts) {target->
                    if(target.platform==Platform.YOUTUBE)channel=target else onSocial(target.canonicalUrl)
                }
            } else if(repo==null&&value.socials.isNotEmpty()) {
                DetailGroup("Social updates") {SocialAccounts(value.socials,onSocial)}
            }
            val details = facts.filter { it.field in LocalBusinessDetails.text && it.field != "special hours" }
            if (details.isNotEmpty()||visit.hygieneRecord!=null) DetailGroup("Visit details") {
                inspection?.let {HygieneDetails(it,onRead)}
                details.forEach { field ->
                    Column(Modifier.padding(horizontal=16.dp, vertical=6.dp), verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(LocalBusinessDetails.text.getValue(field.field),style=MaterialTheme.typography.labelMedium,
                            color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(field.value,style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            DetailAbout(value.description)
            val (publishers, related) = value.related.orEmpty().partition { it.role == "source publisher" }
            related.forEach { entity ->
                DetailGroup(entity.name) {
                    Column(Modifier.padding(horizontal=16.dp)) {
                        Text(if (entity.role=="linked account") "Linked account · identity not yet matched"
                            else entity.role.replaceFirstChar(Char::titlecase),style=MaterialTheme.typography.labelMedium,
                            color=MaterialTheme.colorScheme.onSurfaceVariant)
                        SocialAccounts(entity.accounts,onSocial)
                        TextButton(onClick={ onRead(entity.sourceUrl) }) { Text("Source of this association") }
                    }
                }
            }
            EvidenceDetails(value.evidence,onRead,clean=clean)
            if (publishers.isNotEmpty()) DetailGroup {
                var open by remember(value.id) { mutableStateOf(false) }
                TextButton(onClick={ open=!open }) { Text(if(open) "Hide directory publishers" else "Directory publishers") }
                if (open) publishers.forEach { entity ->
                    Column(Modifier.padding(horizontal=16.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text("Directory publisher · ${entity.name}",style=MaterialTheme.typography.bodyMedium)
                        Text("Publishes this listing. A relationship to the business has not been established.",
                            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        SocialAccounts(entity.accounts,onSocial)
                        TextButton(onClick={ onRead(entity.sourceUrl) }) { Text("Read directory entry") }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
@Composable private fun EvidenceDetails(evidence:List<LocalFieldEvidence>,onOpen:(String)->Unit,onImage:((String,String)->Unit)?=null,clean:(String)->String={it},available:((String)->LocalLinkCheck?)?=null,onExpand:(()->Unit)?=null) {
    if (evidence.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    DetailGroup {
        Row(Modifier.fillMaxWidth().clickable(role=Role.Button) {
            expanded=!expanded
            if (expanded) onExpand?.invoke()
        }.heightIn(min=48.dp).padding(horizontal=15.dp, vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Info,null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.primary)
            Text(if (expanded) "Hide sources" else "Where this information came from",
                Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
            Icon(if(expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null)
        }
        if (expanded) LocalDiscoveryPresentation.sources(evidence,clean).take(12).forEach { source ->
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.padding(horizontal=16.dp, vertical=10.dp)
                .testTag("Discovery source ${source.url}")) {
                Text(source.fields.joinToString(" · "){it.replaceFirstChar(Char::titlecase)},fontWeight=FontWeight.SemiBold,fontSize=12.sp)
                Text("Retrieved "+Instant.ofEpochMilli(source.checkedAt).atZone(ZoneId.systemDefault()).toLocalDate(),fontSize=11.sp)
                source.excerpts.forEach {Text(it,fontSize=12.sp)}
                source.images.forEach {image->if(onImage!=null)TextButton(onClick={onImage(image,source.url)}){Text("Inspect source flyer")}}
                source.licenses.forEach {Text(it,fontSize=11.sp)}
                val status=available?.invoke(source.url)
                if(available!=null&&status?.state!=LocalLinkState.AVAILABLE)Text(IdentityDisplay.domain(source.url)+when(status?.state){LocalLinkState.UNAVAILABLE->" · unavailable";LocalLinkState.CHECKING->" · checking";else->" · not checked"},fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(available==null||status?.state !in setOf(LocalLinkState.UNAVAILABLE,LocalLinkState.CHECKING))TextButton(onClick={onOpen(status?.destination ?: source.url)}){Text(IdentityDisplay.domain(source.url)+(if(available!=null&&status?.state!=LocalLinkState.AVAILABLE)" · open source"else ""),maxLines=1,overflow=TextOverflow.Ellipsis)}
            }
        }
    }
}
internal fun eventTime(event:LocalEvent,area:LocalArea?,compact:Boolean=false):String {
    val zone=area?.zoneId ?: event.start.zoneId
    val currentYear=LocalDate.now(ZoneId.of(zone ?: "UTC")).year
    fun date(day:LocalDate,first:Boolean=false):String {
        val pattern=if(compact && first) "EEEE" else "EEE, d MMM"
        return day.format(DateTimeFormatter.ofPattern(if(day.year==currentYear)pattern else "$pattern uuuu"))
    }
    fun local(time:LocalEventTime)=time.instant()?.atZone(ZoneId.of(zone ?: "UTC"))?.toLocalDateTime() ?: LocalDateTime.parse(time.value)
    return runCatching {
        if(event.start.allDay) {
            val start=event.start.date()!!;val end=event.end?.date()
            date(start,true)+(if(end!=null&&end!=start)" – "+date(end)else "")+" · All day"
        }else {
            val start=local(event.start);val end=event.end?.takeUnless {it.allDay}?.let(::local)
            val clock=DateTimeFormatter.ofPattern("HH:mm")
            date(start.toLocalDate(),true)+" · "+start.format(clock)+(if(end!=null&&end!=start) {
                if(end.toLocalDate()==start.toLocalDate())"–"+end.format(clock)else " – "+date(end.toLocalDate())+" · "+end.format(clock)
            }else "")+(if(zone==null)if(event.start.instant()==null)" · Local time"else " · UTC"else "")
        }
    }.getOrDefault(event.start.value)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun AreaPicker(
    controller: LocalDiscoveryController, onClose: () -> Unit, onImport: () -> Unit, onSelected: () -> Unit
) {
    val state by controller.state.collectAsState()
    var text by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    DisposableEffect(controller) { onDispose { controller.cancelAreaLookup() } }
    ModalBottomSheet(onDismissRequest = onClose, dragHandle = null, sheetGesturesEnabled = false,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val focus = LocalFocusManager.current
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Choose your area", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close area picker") }
            }
            Text("Remembered here. No location tracking.", style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
            DiscoveryQuery(text, "City or area, country", onChange = {
                controller.cancelAreaLookup()
                text = it.take(160)
            }, onSearch = {
                focus.clearFocus()
                controller.findArea(text)
            }, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp), tag = "Area lookup query", action = "Find area")
        }
        val results = rememberLazyListState()
        LaunchedEffect(state.choices, state.lookingUpArea, state.areaMessage) { results.scrollToItem(0) }
        LazyColumn(state = results, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("Area picker")) {
            if (state.lookingUpArea) item { ReaderWorking("Looking up the area…") }
            state.areaMessage?.let { item { Text(it, style = MaterialTheme.typography.bodyMedium) } }
            items(state.choices, key = { "choice:" + it.id }) { area ->
                AreaOption(area, selected = false, onPick = { controller.area(area); onSelected() })
            }
            if (state.areas.isNotEmpty()) item { Text("Saved areas", style = MaterialTheme.typography.titleSmall) }
            items(state.areas, key = { "saved:" + it.id }) { area ->
                AreaOption(area, selected = area.id == state.area?.id, onPick = { controller.area(area); onSelected() },
                    onForget = { controller.removeArea(area.id) })
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Distance", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow {
                        LocalDistanceUnit.entries.forEachIndexed { index, unit ->
                            SegmentedButton(selected = state.unit == unit, onClick = { controller.unit(unit) },
                                shape = SegmentedButtonDefaults.itemShape(index, LocalDistanceUnit.entries.size),
                                label = { Text(unit.symbol) }, modifier = Modifier.testTag("Distance unit ${unit.id}"))
                        }
                    }
                }
            }
            state.area?.let { area ->
                item {
                    Text("Search radius · ${state.unit.radius(area.radiusKm)}", style = MaterialTheme.typography.titleSmall)
                    Column(Modifier.selectableGroup().padding(top = 6.dp)) {
                        val presets = state.unit.presets
                        val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) 3 else 4
                        presets.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (value in row) {
                                    val radius = state.unit.toKm(value)
                                    val selected = area.radiusKm == radius
                                    Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
                                        .selectable(selected, role = Role.RadioButton, onClick = {
                                            if (!selected) controller.area(area.copy(radiusKm = radius))
                                        }), contentAlignment = Alignment.Center) {
                                        Text("$value ${state.unit.symbol}", Modifier.fillMaxWidth()
                                            .background(if (selected) BrandMint else colors.surfaceVariant, RoundedCornerShape(14.dp))
                                            .padding(vertical = 9.dp), style = MaterialTheme.typography.labelLarge,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            color = if (selected) BrandInk else colors.onSurfaceVariant)
                                    }
                                }
                                if (row.size < columns) Spacer(Modifier.weight((columns-row.size).toFloat()))
                            }
                        }
                    }
                }
            }
            item {
                Text("Area lookup uses GeoNames through Open-Meteo over Tor.", style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
            }
            if (state.area != null) item {
                TextButton(onClick = { onClose(); onImport() }) { Text("Import a regional place pack") }
            }
        }
    }
}

@Composable private fun AreaOption(area: LocalArea, selected: Boolean, onPick: () -> Unit, onForget: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .background(if (selected) colors.secondaryContainer else colors.surface), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 50.dp).clickable(role = Role.Button, onClick = onPick)
            .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.LocationOn,
                if (selected) "Current area" else null, Modifier.size(19.dp), tint = colors.primary)
            Text(area.label, style = MaterialTheme.typography.labelLarge)
        }
        if (onForget != null) IconButton(onClick = onForget) {
            Icon(Icons.Rounded.Close, "Forget ${area.name}", Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun EventDetails(value:LocalEvent,area:LocalArea?,query:String="",saved:Boolean,onDismiss:()->Unit,onSave:()->Unit,onRead:(String)->Unit,onImage:(String,String)->Unit,repo:Repository?=null,activity:(@Composable ()->Unit)?=null) {
    val checks=repo?.localLinks?.state?.collectAsState()?.value
    val scope=rememberCoroutineScope()
    LocalDetailSheet(onDismiss, activity, action={ DetailSave(saved, onSave) }) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)
            .testTag("Event details"), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            DetailPass(value.title, eventTime(value,area), value.status.takeUnless { it=="scheduled" }.orEmpty(),
                event=true, look=remember(value.title,value.evidence,value.description) { LocalMotif.look(value) }, badge={ EventStamp(value,area) }) {
                val address = value.address.ifBlank { value.locality }
                if (value.venue.isNotBlank()) DetailRow(Icons.Rounded.Place,"Venue",value.venue)
                if (address.isNotBlank() && !value.venue.equals(address, ignoreCase=true))
                    DetailRow(Icons.Rounded.Map, if (value.address.isBlank()) "Area" else "Address", address)
                if (value.online) DetailRow(Icons.Rounded.Language, "Attendance", "Online")
                Admission(value)
                if (value.urls.isNotEmpty() || !value.registrationUrl.isNullOrBlank()) {
                    TicketTear()
                    Column(Modifier.fillMaxWidth().padding(horizontal=15.dp, vertical=10.dp)) {
                        if (repo != null) EventAnnouncementLinks(value,repo,onRead)
                        else LocalDiscoveryPresentation.eventLinks(value).firstOrNull()?.let { link ->
                            TextButton(onClick={ onRead(link.url) }) {
                                Text(if(link.registration) "Registration & details" else IdentityDisplay.domain(link.url))
                            }
                        }
                    }
                }
            }
            val source=remember(value,repo,checks) {
                repo?.let { repository ->
                    LocalDiscoveryPresentation.eventLinks(value,repository.cleaner::clean).firstOrNull {
                        repository.localLinks.check(it.url,value,checks.orEmpty())?.state==LocalLinkState.AVAILABLE
                    }?.url
                }
            }
            EventPlanActions(value,area,source)
            DetailAbout(value.description)
            if (value.organizer.isNotBlank()) DetailGroup {
                DetailRow(Icons.Rounded.Person, "Organizer", value.organizer)
            }
            val context = remember(query,value) {
                LocalEventIntent.parse(query).match(value).let { (it.reasons + it.unknowns).distinct() }
            }
            if (context.isNotEmpty()) DetailGroup("Your search") {
                context.forEach { reason -> Text(reason, Modifier.padding(start=16.dp,end=16.dp,bottom=8.dp),
                    style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            EvidenceDetails(value.evidence, onOpen=onRead, onImage=onImage, clean=repo?.cleaner?.let {it::clean} ?: {it},
                available=repo?.localLinks?.let { links->{url->links.check(url,value,checks.orEmpty())} },
                onExpand=repo?.let { { scope.launch { it.localLinks.inspect(value,includeSources=true) } } })
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** A deliberate, card-scoped check. Dismissal and a branch change cancel the
 * request, while unrelated photo/menu updates preserve the open inspection. */
private class Inspection(val record:String,val available:Boolean) {
    var requested by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var result by mutableStateOf<LocalHygiene?>(null)
}

@Composable private fun rememberInspection(
    business:LocalBusiness,record:String,check:(suspend (LocalBusiness,String)->LocalHygiene?)?
):Inspection {
    val state=remember(record,business.id,business.name,business.address,business.point,check!=null) {
        Inspection(record,check!=null)
    }
    if(state.requested&&!state.finished&&check!=null)LaunchedEffect(state) {
        try {
            state.result=withTimeoutOrNull(20_000) {withContext(Dispatchers.IO) {check(business,record)}}
        } catch(cancel:CancellationException) {
            currentCoroutineContext().ensureActive()
        } catch(_:Exception) {
            // A missing or incompatible response says nothing about the business.
        } finally {state.finished=true}
    }
    return state
}

@Composable private fun HygieneDetails(state:Inspection,onRead:(String)->Unit) {
    val label="Food Standards Agency"
    when {
        !state.requested -> DetailRow(Icons.Rounded.Info,label,"Food hygiene record",onClick={
            if(!state.available)onRead(state.record) else state.requested=true
        })
        !state.finished -> {
            Row(Modifier.padding(horizontal=16.dp,vertical=10.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                ReaderActivityMark(true,Modifier.size(20.dp))
                Text("Checking the food hygiene record…",style=MaterialTheme.typography.bodyMedium)
            }
        }
        else -> {
            val inspection=state.result
            val detail=if(inspection==null)"Couldn’t verify a result for this location." else buildString {
                append(inspection.result)
                append(" · Inspected ")
                append(inspection.inspected.format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                if(inspection.authority.isNotBlank())append("\n").append(inspection.authority)
                if(inspection.pending)append("\nNew rating pending")
                if(inspection.hasReply)append("\nBusiness response available")
            }
            DetailRow(Icons.Rounded.Info,"Food hygiene · "+label,detail)
            TextButton(onClick={onRead(state.record)},modifier=Modifier.padding(horizontal=10.dp)) {
                Text("Open agency record")
            }
        }
    }
}
