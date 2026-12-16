/* anti social, GPL-3.0-or-later. Reads only for the current, opened branch. */
package app.antisocial.android

import app.antisocial.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal class YelpCardReader(
    private val repo:Repository,private val backend:LocalDiscoveryBackend,
    private val admission:LocalDiscoveryReadAdmission,private val indexes:Semaphore
) {
    private val store=repo.localDiscovery

    suspend fun inspect(id:String,area:LocalArea,selected:()->Boolean,retry:Boolean=false) {
        if(!backend.yelpAvailable||!LocalYelp.supported(area)||!selected())return
        val owner=store.business(id)?.takeIf {it.address.isNotBlank()} ?: return
        val provider=repo.prefs.searchProvider
        val originals=repo.prefs.originalFallback
        val tor=repo.prefs.tor
        fun current()=selected()&&originals==repo.prefs.originalFallback&&provider==repo.prefs.searchProvider&&tor==repo.prefs.tor
        val query=LocalDiscoveryQuery(area)
        val prefix="yelp-v2:"+LocalDiscoveryIdentity.hash(listOf(id,owner.name,owner.address,area.cacheKey,provider.id,originals,tor).joinToString("|"))
        if(!retry&&store.cache(prefix)!=null)return
        var missed=false
        var committed=false
        var photos=owner.yelp?.photos.orEmpty().isNotEmpty()
        var deliveredKey:String?=null
        fun checkCurrent(){if(!current())throw CancellationException("Business selection changed")}
        suspend fun request(url:String,branch:LocalBusiness):LocalBusiness? {
            checkCurrent()
            val key=prefix+":"+LocalDiscoveryIdentity.hash(url)
            val cached=store.cache(key)
            if(cached!=null&&(!retry||cached=="refused"))return null
            val source=LocalPublisherSource(url,businessId=id,label="Yelp")
            return try {
                // A selected branch shares the same delayed rescue permit
                // as first-card work. Follow-ups yield once pictures exist.
                val result=admission.read({!photos&&current()}) {
                    checkCurrent()
                    withTimeout(8500){backend.read(source,query,branch)}
                }
                currentCoroutineContext().ensureActive()
                checkCurrent()
                result.businesses.singleOrNull()?.takeIf {it.id==id}?.also {deliveredKey=key} ?: throw SourceFailure(HealthStatus.EMPTY,"No matching location")
            } catch(e:TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                missed=true
                null
            } catch(e:CancellationException){throw e}
            catch(e:Exception) {
                missed=true
                // A rejected or empty page is local to this route. Never
                // poison a different tab or enter it as a successful read.
                val wait=if(e is SourceFailure&&e.httpStatus in listOf(403,429))30L else 5L
                store.cache(key,if(wait==30L)"refused" else "retry",wait*60000,::current)
                null
            }
        }
        suspend fun lookup():List<LocalWebHit> = try {
            withTimeout(4500){indexes.withPermit {checkCurrent();backend.yelpLinks(area,owner)}}
        } catch(e:TimeoutCancellationException){currentCoroutineContext().ensureActive();emptyList()}
        catch(e:CancellationException){throw e}
        catch(_:Exception){emptyList()}
        repo.cardWork.track(listOf(businessWorkKey(id)),"Yelp") {
            withTimeoutOrNull(26_000) {
                // The user opened this branch. Its menu, thumbnail and
                // ordinary foreground reads must not cancel its gallery.
                repo.gateway.discoveryRead {
                    LocalYelpRoutes.enrich(owner,area,originals,::lookup,::request) {patch->
                        currentCoroutineContext().ensureActive()
                        checkCurrent()
                        if(store.ingest(LocalExtraction(businesses=listOf(patch)),area,::current).first>0) {
                            committed=true
                            photos=photos||patch.yelp?.photos.orEmpty().isNotEmpty()
                            deliveredKey?.let {store.cache(it,"read",6*3600000L,::current)}
                        }
                    }
                }
                checkCurrent()
                if(committed&&photos)store.cache(prefix,"read",if(missed)5*60000L else 6*3600000L,::current)
            }
        }
    }
}
