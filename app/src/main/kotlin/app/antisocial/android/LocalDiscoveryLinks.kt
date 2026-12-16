/* anti social, GPL-3.0-or-later. Bounded, cached public announcement checks. */
package app.antisocial.android

import app.antisocial.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal enum class LocalLinkState { UNCHECKED, CHECKING, AVAILABLE, UNAVAILABLE }
internal data class LocalLinkCheck(val url:String,val state:LocalLinkState,val destination:String=url,val title:String="",val checkedAt:Long=0,val recovered:Boolean=false,val archivedAt:Long?=null)

/** Source acquisition remains outside Compose. Opening a sheet checks at most
 * six unique links, with two workers and a shared deadline. Saved evidence and
 * source URLs are never deleted when a check fails. */
internal class LocalDiscoveryLinks(private val repo:Repository) {
    val state=MutableStateFlow<Map<String,LocalLinkCheck>>(emptyMap())
    private val permits=Semaphore(2)
    private class Read(val current:()->Boolean,val job:Deferred<Unit>,var viewers:Int=1)
    private val pending=mutableMapOf<String,Read>()
    @Synchronized internal fun viewers()=pending.values.sumOf {it.viewers}
    @Volatile private var generation=0L
    internal var probe:suspend (String,LocalEvent)->LocalLinkCheck={url,event->
        val target=repo.routes.recognize(url)?.takeIf {it.platform!=Platform.RSS}
        if(target!=null) {
            val page=repo.pool.load(target,originalFallback=repo.prefs.originalFallback,background=true)
            if(!LocalAccountAvailability.usable(target,page))throw SourceFailure(HealthStatus.EMPTY,"This public page is unavailable")
            LocalLinkCheck(url,LocalLinkState.AVAILABLE,target.canonicalUrl,checkedAt=System.currentTimeMillis())
        }else {
          // Keep Darwin's existing alternate/original order, learned route
          // health and public-copy recovery. Only extraction is event-aware.
          when(val result=repo.evidenceReader.articleConditional(url,url,ContextArticleValidators(),announcement=event)) {
            is ContextArticleFetch.Ready->{
                if(!LocalAnnouncementReading.acceptable(result.document,event))throw SourceFailure(HealthStatus.EMPTY,"The announcement is no longer present")
                val document=result.document
                LocalLinkCheck(url,LocalLinkState.AVAILABLE,document.finalUrl,document.siteName.orEmpty(),System.currentTimeMillis(),
                    recovered=ArchiveUrls.original(document.finalUrl)!=null||document.access?.archivedAt!=null,archivedAt=document.access?.archivedAt)
            }
            // The public route reached this file. Its actual PDF pages are
            // validated by the existing sandboxed reader when deliberately opened.
            is ContextArticleFetch.PublicPdf->LocalLinkCheck(url,LocalLinkState.AVAILABLE,result.url,"Published document",System.currentTimeMillis())
            is ContextArticleFetch.NotModified->LocalLinkCheck(url,LocalLinkState.UNCHECKED)
          }
        }
    }
    private fun key(url:String,event:LocalEvent)="local-link:v1:${repo.prefs.tor}:${repo.prefs.originalFallback}:${repo.prefs.archiveRecovery}:"+LocalDiscoveryIdentity.hash(url+"|"+LocalAnnouncementReading.key(event))
    private fun fresh(value:LocalLinkCheck):Boolean=
        when(value.state){LocalLinkState.AVAILABLE->System.currentTimeMillis()-value.checkedAt in 0..30L*60000;LocalLinkState.UNAVAILABLE->System.currentTimeMillis()-value.checkedAt in 0..5L*60000;else->true}
    fun check(url:String,event:LocalEvent,values:Map<String,LocalLinkCheck> = state.value):LocalLinkCheck?=values[key(url,event)]?.takeIf(::fresh)
    @Synchronized fun cleanup(clear:Boolean) {
        if(!clear){state.update {old->old.filterValues(::fresh)};return}
        generation++
        val jobs=pending.values.toList()
        pending.clear()
        state.value=emptyMap()
        jobs.forEach {it.job.cancel()}
    }
    /** Capture before queueing a check, including reads made by search. */
    fun admission():()->Boolean {
        val bound=generation
        val selected=repo.gateway.selectionGuard()
        val mode=repo.gateway.currentPolicy()
        val originals=repo.prefs.originalFallback
        val archives=repo.prefs.archiveRecovery
        return {bound==generation&&selected()&&repo.gateway.currentPolicy()==mode&&
            repo.prefs.originalFallback==originals&&repo.prefs.archiveRecovery==archives}
    }
    @Synchronized private fun show(key:String,value:LocalLinkCheck,admit:()->Boolean) {
        if(admit())state.update {old->LinkedHashMap(old).apply {remove(key);put(key,value);while(size>128)remove(keys.first())}}
    }
    private fun cached(key:String)=repo.localDiscovery.cache(key)?.let {runCatching {repo.gson.fromJson(it,LocalLinkCheck::class.java).takeIf(::fresh)}.getOrNull()}
    private fun publish(key:String,value:LocalLinkCheck,admit:()->Boolean) {
        if(!admit())return
        val ttl=when(value.state){LocalLinkState.AVAILABLE->30*60000L;LocalLinkState.UNAVAILABLE->5*60000L;else->60000L}
        repo.localDiscovery.cache(key,repo.gson.toJson(value),ttl,admit)
        show(key,value,admit)
    }
    internal fun rememberReadable(url:String,title:String,event:LocalEvent,admit:()->Boolean=admission()) {
        val canonical=LocalDiscoveryPresentation.url(url,repo.cleaner::clean) ?: return
        val value=LocalLinkCheck(canonical,LocalLinkState.AVAILABLE,canonical,title.take(120),System.currentTimeMillis())
        publish(key(canonical,event),value,admit)
    }
    private suspend fun read(key:String,url:String,event:LocalEvent,force:Boolean,current:()->Boolean) {
        val task=currentCoroutineContext().job
        fun active()=task.isActive&&current()
        if(!active())return
        if(!force)cached(key)?.let {show(key,it,::active);return}
        show(key,LocalLinkCheck(url,LocalLinkState.CHECKING),::active)
        val value=permits.withPermit {
            if(!active())return
            try {withTimeout(10_000){repo.gateway.boundedHealthRead(maxBytes=1024L*1024,maxRequests=4){probe(url,event)}}}
            catch(e:TimeoutCancellationException){currentCoroutineContext().ensureActive();LocalLinkCheck(url,LocalLinkState.UNCHECKED)}
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                // Inconclusive transport failures are not evidence of a dead link.
                val failures=generateSequence<Throwable>(e){it.cause}.take(8).filterIsInstance<SourceFailure>().toList()
                val absent=failures.any {it.status in setOf(HealthStatus.EMPTY,HealthStatus.LOGIN_REQUIRED)||it.httpStatus in setOf(404,410)}
                LocalLinkCheck(url,if(absent)LocalLinkState.UNAVAILABLE else LocalLinkState.UNCHECKED,checkedAt=System.currentTimeMillis())
            }
        }
        if(!active())return
        val safe=value.copy(url=url,destination=LocalDiscoveryPresentation.url(value.destination,repo.cleaner::clean) ?: url,title=value.title.take(120))
        publish(key,safe,::active)
    }
    // Each observer owns one lease. Only the shared worker publishes a result.
    private suspend fun observe(key:String,url:String,event:LocalEvent,force:Boolean,current:()->Boolean) {
        val read=synchronized(this) {
            if(!current())return
            val other=pending[key]
            if(other!=null&&other.current()) {other.viewers++;other}
            else {
                other?.job?.cancel()
                val job=repo.scope.async(start=CoroutineStart.LAZY){read(key,url,event,force,current)}
                Read(current,job).also {pending[key]=it}
            }
        }
        try {read.job.await()}
        catch(cancel:CancellationException){currentCoroutineContext().ensureActive()}
        finally {
            synchronized(this) {
                if(--read.viewers==0&&pending[key]===read) {
                    pending.remove(key)
                    read.job.cancel()
                    if(state.value[key]?.state==LocalLinkState.CHECKING)state.update {it-key}
                }
            }
        }
    }
    suspend fun inspect(event:LocalEvent,force:Boolean=false,includeSources:Boolean=false) {
        val current=admission()
        withContext(Dispatchers.IO) {
            val all=LocalDiscoveryPresentation.eventLinks(if(includeSources)event.copy(urls=(event.urls+event.evidence.map {it.sourceUrl}).distinct())else event,repo.cleaner::clean)
            val links=all.filter {link->
                ensureActive()
                if(!current())return@withContext
                val key=key(link.url,event);val existing=cached(key)
                if(existing!=null&&(!force||existing.state==LocalLinkState.AVAILABLE)){ensureActive();show(key,existing,current);false}else true
            }.take(6)
            repo.cardWork.track(listOf(eventWorkKey(event.id)),"Announcement links") {
                withTimeoutOrNull(20_000) {coroutineScope {links.forEach {link->launch {
                    val key=key(link.url,event)
                    if(!AutomaticLinks.mayRead(link.url))show(key,LocalLinkCheck(link.url,LocalLinkState.UNCHECKED),current)
                    else observe(key,link.url,event,force,current)
                }}}}
            }
        }
    }
}
