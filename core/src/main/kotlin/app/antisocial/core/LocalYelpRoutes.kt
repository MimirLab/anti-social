/* anti social, GPL-3.0-or-later. Bounded, card-scoped directory routing. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object LocalYelpRoutes {
    const val LIMIT=5

    /** A verification redirect can return 200. Pause this transport briefly
     * in memory instead of trying more aliases or caching branch failures. */
    class Availability {
        private val resume=java.util.concurrent.atomic.AtomicLongArray(2)
        fun check(tor:Boolean,nowMs:Long,finalUrl:String?=null) {
            val lane=if(tor)1 else 0
            if(finalUrl!=null) {
                if(finalUrl.substringBefore('?').trimEnd('/')!="https://www.yelp.com/visit_captcha")return
                resume.set(lane,nowMs+300_000L)
            }
            val left=resume.get(lane)-nowMs
            if(left>0)throw SourceFailure(HealthStatus.CHALLENGE,"Yelp requested verification",retryAfterMs=left)
        }
    }

    fun partnerQuery(place:LocalBusiness,area:LocalArea):String =
        listOfNotNull("\""+place.name.replace('"',' ').take(120)+"\"",
            LocalDiscoveryMerge.street(place.address)?.take(90),place.locality.ifBlank {area.name}.take(80),
            area.label.split(',').getOrNull(1)?.trim()?.take(48),"Yelp (site:local.yahoo.com OR site:yelp.com/biz)")
            .joinToString(" ").take(420)

    /** Reuse a listing already located by the publisher lanes. For an
     * unverified /biz or /menu link read the address-bearing gallery first.
     * Never replay a raw search URL from an index or an imported card. */
    fun resolve(url:String,owner:LocalBusiness?,area:LocalArea):String? {
        if(!LocalYelp.supported(area))return null
        if(LocalYelp.yahoo(url))return url.substringBefore('?').substringBefore('#')
        if(owner!=null&&url==LocalYelp.query(owner,area))return url
        val alias=LocalYelp.alias(url) ?: return null
        if(owner?.yelp?.alias==alias&&!LocalYelp.yahoo(owner.yelp.source)) {
            if(url==LocalYelp.menu(alias)||url==LocalYelp.gallery(alias,"outside")||
                url==LocalYelp.gallery(alias,"menu"))return url
        }
        return LocalYelp.gallery(alias)
    }

    fun handles(url:String):Boolean {
        val host=url.toHttpUrlOrNull()?.host ?: return false
        return host=="yelp.com"||host.endsWith(".yelp.com")||LocalYelp.yahoo(url)
    }

    /** A public name and town sometimes identify the published gallery
     * path. This is only a lead. Never put the reader's query, coordinates
     * or selected area into a guessed path. The page must prove the branch. */
    internal fun galleryHint(place:LocalBusiness):String? {
        if(place.address.isBlank()||place.locality.isBlank())return null
        fun slug(value:String)=LocalBusinessOwnership.nameWords(value.replace("&"," and ")).joinToString("-")
        val name=slug(place.name)
        val city=slug(place.locality)
        if(name.length<2||city.length<2||name.none(Char::isLetter))return null
        return "$name-$city".takeIf {it.length<=159&&it.all {c->c in 'a'..'z'||c in '0'..'9'||c=='-'}}
    }

    /** Discovery precedes direct fallback. A new finding streams immediately.
     * The caller owns admission, lifetime and per-route cooldowns. */
    suspend fun enrich(
        initial:LocalBusiness,area:LocalArea,originals:Boolean,
        index:suspend ()->List<LocalWebHit>,read:suspend (String,LocalBusiness)->LocalBusiness?,
        deliver:suspend (LocalBusiness)->Unit
    ) {
        if(!LocalYelp.supported(area)||initial.address.isBlank())return
        val tried=linkedSetOf<String>()
        var owner=initial
        suspend fun fetch(url:String) {
            if(tried.size>=LIMIT||!tried.add(url))return
            val patch=read(url,owner) ?: return
            if(patch.id!=owner.id||patch.yelp==null&&patch.menus.isNullOrEmpty())return
            deliver(patch)
            owner=LocalDiscoveryMerge.business(owner,patch)
        }
        val known=initial.websites+initial.evidence.asSequence().filter {it.field=="Yelp listing"||it.field=="website"}
            .map {it.value}.take(8)
        val links=if(owner.yelp==null&&known.none {LocalYelp.yahoo(it)||originals&&LocalYelp.alias(it)!=null})index().take(12).map {it.url}+known else known
        if(owner.yelp==null)links.firstOrNull(LocalYelp::yahoo)?.let {fetch(it.substringBefore('?').substringBefore('#'))}
        if(!originals)return
        fun verified()=owner.yelp?.takeUnless {LocalYelp.yahoo(it.source)}
        val hints=links.mapNotNull(LocalYelp::alias).distinct()
        val path=galleryHint(owner)
        val hint=owner.yelp?.alias ?: hints.firstOrNull() ?: path
        if(verified()==null&&hint!=null)fetch(LocalYelp.gallery(hint))
        // A wrong first hit (often another branch of a chain) must not
        // consume the other routes. Keep one lookup for disambiguation.
        if(verified()==null)LocalYelp.query(owner,area)?.let {fetch(it)}
        if(verified()==null) {
            for(candidate in (listOfNotNull(path)+hints).distinct()) {
                if(candidate==hint)continue
                fetch(LocalYelp.gallery(candidate))
                if(verified()!=null||tried.size>=LIMIT)break
            }
        }
        val branch=verified() ?: return
        val food=LocalMenuRouting.restaurant(owner)
        // Leave room for the full gallery and menu before optional views.
        if(owner.yelp?.photos.orEmpty().count {it.category=="all"}<2)fetch(LocalYelp.gallery(branch.alias))
        if(food)fetch(LocalYelp.gallery(branch.alias,"menu"))
        if(food)fetch(LocalYelp.menu(branch.alias))
        fetch(LocalYelp.gallery(branch.alias,"outside"))
        if(owner.hours.isBlank()&&owner.yelp?.weekEnd?.let {it>System.currentTimeMillis()}!=true)
            LocalYelp.query(owner,area)?.let {fetch(it)}
    }
}
