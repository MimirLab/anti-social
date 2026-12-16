/* anti social, GPL-3.0-or-later. Bounded, card-scoped directory routing. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object LocalYelpRoutes {
    const val LIMIT=5
    fun partnerQuery(place:LocalBusiness,area:LocalArea):String =
        ("\""+place.name.replace('"',' ').take(140)+"\" "+
            place.locality.ifBlank { area.name }+" "+area.label+" Yelp (site:local.yahoo.com OR site:yelp.com/biz)").take(420)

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
        val hint=owner.yelp?.alias ?: links.firstNotNullOfOrNull(LocalYelp::alias)
        if(verified()==null&&hint!=null)fetch(LocalYelp.gallery(hint))
        // A focused lookup uses only the business name and city. Never use
        // page-wide ratings or another result from the same search.
        if(verified()==null)LocalYelp.query(owner,area)?.let {fetch(it)}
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
