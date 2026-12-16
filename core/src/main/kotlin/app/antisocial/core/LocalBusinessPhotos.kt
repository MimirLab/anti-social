/* anti social, GPL-3.0-or-later. Inert photo references on a business record. */
package app.antisocial.core

import com.google.gson.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document

data class LocalBusinessPhoto(val url:String,val thumbnail:String,val category:String,
    val caption:String,val date:String,val source:String,val credit:String="")

/** The site and directory lanes keep different evidence and access rules. No
 * images are requested during extraction, or just by scrolling the deck. */
object LocalBusinessPhotos {
    private const val limit=8
    private val raster=Regex("""\.(?:jpe?g|webp|png)$""",RegexOption.IGNORE_CASE)
    private val decoration=Regex("""(?:logo|icon|avatar|(?:^|[/_. -])(?:social|opengraph|og[-_]?image|share[-_]?image|brandmark)(?:[/_. -]|$)|favicon|sprite|pixel|placeholder|spacer|badge|loader|spinner|blank[._-]|tracking|tracker|qr[-_ ]?code|gift[-_ ]?card|on amazon|shop now|buy now|add to cart|wordmark|watermark|social[-_ ]?share|\.gif\b)""",RegexOption.IGNORE_CASE)
    private val streetView=Regex("""\b(?:entrance|storefront|exterior|outside|facade|front door)\b""")
    private val menu=Regex("""\b(?:menu|menus|price list)\b""")
    private val resized=Regex("""-\d{2,4}x\d{2,4}(?=\.[^.]+$)""")
    private val cdns=setOf("squarespace-cdn.com","squarespace.com","wixstatic.com","cloudfront.net",
        "cloudinary.com","imgix.net","popmenucloud.com","getbento.com","shopify.com","wp.com",
        "webflow.com","website-files.com","cdn-website.com","godaddysites.com","wsimg.com","weebly.com")
    private val widthSlot=Regex("""(?:\{width\}|%7Bwidth%7D)""",RegexOption.IGNORE_CASE)
    private val unresolved=Regex("""[{}]|%7[BD]""",RegexOption.IGNORE_CASE)
    private val queryKeys=setOf("w","h","width","height","q","quality","format","auto","fit","crop","v","ver","fm","dpr","resize","ssl","size")
    private fun host(url:String)=url.toHttpUrlOrNull()?.host?.removePrefix("www.")
    private fun image(source:String,raw:String):String? {
        if(raw.isBlank()||raw.length>1600||raw.startsWith("data:",true)||unresolved.containsMatchIn(raw))return null
        val link=LocalDiscoveryIdentity.url(raw.trim(),source)?.toHttpUrlOrNull() ?: return null
        if(link.toString().length>1600||!AutomaticLinks.mayRead(link)||!raster.containsMatchIn(link.encodedPath)||
            decoration.containsMatchIn(link.encodedPath)||link.queryParameterNames.any {it.lowercase() !in queryKeys})return null
        val root=host(source) ?: return null
        if(link.host!=root&&!link.host.endsWith(".$root")&&cdns.none {link.host.endsWith(".$it")})return null
        return link.toString()
    }
    /** A lazy image address can be a template. Select a size the publisher
     * actually declares, and leave the host and query untouched. */
    private fun rendition(raw:String,widths:String):String? {
        if(raw.isBlank()||raw.length>1600)return null
        val slot=widthSlot.find(raw) ?: return raw
        val name=raw.substringBefore('?').substringAfterLast('/')
        if(!widthSlot.containsMatchIn(name)||widths.length>256)return null
        val width=widths.trim().removeSurrounding("[","]").split(',').mapNotNull {it.trim().toIntOrNull()}
            .filter {it in 320..1440}.minByOrNull {kotlin.math.abs(it-960)} ?: return null
        return raw.replaceRange(slot.range,width.toString())
    }
    private fun identity(p:LocalBusinessPhoto)=p.url.substringBefore('?').replace(resized,"")
    fun merge(a:List<LocalBusinessPhoto>?,b:List<LocalBusinessPhoto>?):List<LocalBusinessPhoto>? {
        if(a.isNullOrEmpty())return b
        if(b.isNullOrEmpty()||a==b)return a
        return (a+b).sortedBy {it.category=="all"}.distinctBy(::identity).take(limit)
    }
    fun valid(values:List<LocalBusinessPhoto>)=values.size<=limit&&values.distinctBy(::identity).size==values.size&&
        values.all {p->p.source.length<=1600&&LocalDiscoveryIdentity.url(p.source)==p.source&&
            !LocalYelpRoutes.handles(p.source)&&SocialLinkHosts.platform(p.source)==null&&
            p.thumbnail==p.url&&image(p.source,p.url)==p.url&&p.category in setOf("outside","menu","all")&&
            p.caption.length<=140&&p.date.isEmpty()&&p.credit.isEmpty()}

    fun visible(b:LocalBusiness,originals:Boolean):List<LocalBusinessPhoto> =
        ((if(originals)b.yelp?.photos.orEmpty() else emptyList())+b.websitePhotos.orEmpty()).distinctBy {it.url}

    fun attribution(p:LocalBusinessPhoto)=if(LocalYelp.alias(p.source)!=null)"Yelp" else host(p.source).orEmpty()

    /** Work on the publisher tree the structured reader already admitted.
     * Only a location-specific page can label entrance or menu pictures.
     * A general site picture is attributed to the site, never to Yelp. */
    internal fun collect(page:Document,url:String,owner:LocalBusiness,subjects:List<LocalBusiness>,
                         owned:Boolean,entities:List<JsonObject>):List<LocalBusinessPhoto>? {
        val source=LocalDiscoveryIdentity.url(url) ?: return null
        if(source.length>1600||LocalYelpRoutes.handles(source)||LocalMenuRouting.directory(source)||
            SocialLinkHosts.platform(source)!=null||LocalBusinessOwnership.directoryLink(owner,source))return null
        val site=host(source) ?: return null
        val published=owner.websites.any {host(it)==site}
        if(!owned&&!published)return null
        val street=LocalDiscoveryMerge.street(owner.address)
        val related=subjects.filter {it.address.isNotBlank()&&LocalBusinessOwnership.sameBrand(owner.name,it.name)}
        if(related.any {!LocalDiscoveryMerge.sameBusiness(owner,it)})return null
        val addresses=page.select("address,[itemprop=streetAddress]").take(16).mapNotNull {LocalDiscoveryMerge.street(it.text())}.distinct()
        if(addresses.isNotEmpty()&&addresses.any {it!=street})return null
        val location=street!=null&&(street in addresses||related.any {LocalDiscoveryMerge.street(it.address)==street}||
            LocalBusinessDetails.verifiedWebsite(owner,source))
        if(!owned&&(!location||!published))return null
        val offers=mutableListOf<LocalBusinessPhoto>()
        fun offer(raw:String,alt:String="",declared:Boolean=false) {
            if(offers.size>=24||decoration.containsMatchIn(alt.take(256)))return
            val full=image(source,raw) ?: return
            val file=full.substringBefore('?').substringAfterLast('/')
            val label=alt.trim().take(140).takeUnless {it.lowercase() in setOf("image","img","photo")}.orEmpty()
            val words=LocalDiscoveryIdentity.name("$label $file")
            val kind=when {
                streetView.containsMatchIn(words)->"outside"
                menu.containsMatchIn(words)->"menu"
                else->"all"
            }
            if(kind!="all"&&!location)return
            if(!declared&&kind=="all"&&label.isBlank()&&(file.endsWith(".png",true)||
                full.contains("/mobile/",true)||file.contains("banner",true)))return
            val caption=label.takeUnless {raster.containsMatchIn(it)||it.startsWith("http",true)||it==owner.name}.orEmpty()
            offers+=LocalBusinessPhoto(full,full,kind,caption,"",source)
        }
        // Only a matching business entity can contribute its own images.
        for(entity in entities.take(16)) {
            val name=entity.get("name")?.takeIf {it.isJsonPrimitive}?.asString ?: continue
            if(!LocalBusinessOwnership.sameBrand(owner.name,name))continue
            val field=entity.get("image") ?: continue
            for(value in if(field.isJsonArray)field.asJsonArray.take(8) else listOf(field)) {
                val link=if(value.isJsonObject)value.asJsonObject.run {get("contentUrl") ?: get("url")} else value
                link?.takeIf {it.isJsonPrimitive}?.let {offer(it.asString,declared=true)}
            }
        }
        for(img in page.getElementsByTag("img").asSequence().take(96)) {
            if(offers.size>=24)break
            if(img.className().contains("mobile-only")||img.className().contains("product-image")||img.hasAttr("hidden")||img.attr("aria-hidden")=="true"||
                img.parents().any {it.tagName() in setOf("nav","footer","noscript","template","aside")}||
                decoration.containsMatchIn(img.className().take(180)))continue
            val width=img.attr("width").toIntOrNull()
            val height=img.attr("height").toIntOrNull()
            if(width!=null&&width<180||height!=null&&height<108)continue
            val alt=img.attr("alt").ifBlank {img.attr("title")}
            val widths=img.attr("data-widths")
            for(attr in listOf("data-src","data-lazy-src","src")) {
                val raw=rendition(img.attr(attr),widths) ?: continue
                val before=offers.size
                offer(raw,alt)
                if(offers.size>before)break
            }
        }
        page.select("meta[property=og:image],meta[name=twitter:image]").take(3).forEach {
            offer(it.attr("content"),declared=true)
        }
        return offers.sortedBy {it.category=="all"}.distinctBy(::identity).take(limit).ifEmpty {null}
    }
}
