/* anti social, GPL-3.0-or-later. Public directory observations, never ownership claims. */
package app.antisocial.core

import com.google.gson.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.time.*
import java.util.Locale

typealias LocalYelpPhoto = LocalBusinessPhoto

data class LocalYelpListing(val alias:String, val source:String, val checkedAt:Long,
    val rating:Double?, val reviews:Int?, val photos:List<LocalYelpPhoto> = emptyList(),
    val weekHours:String="", val weekEnd:Long=0, val businessKey:String="",
    // Only store overrides when a projection carries facts from another observation.
    val ratingAt:Long?=null,val ratingSource:String?=null,val hoursAt:Long?=null,val hoursSource:String?=null) {
    val scoreTime get()=ratingAt ?: checkedAt
    val scoreOrigin get()=ratingSource ?: source
    val scheduleTime get()=hoursAt ?: checkedAt
    val scheduleOrigin get()=hoursSource ?: source
    val url get()=LocalYelp.listing(alias)
}

/** A /biz link or a hit in an index is a lead. Only a matching, located
 * directory entry can supply ratings, a gallery or a menu for a branch. */
object LocalYelp {
    private const val base="https://www.yelp.com"
    private val aliasPattern=Regex("[a-zA-Z0-9_-]{2,160}")
    private val photoPattern=Regex("""https://s3-media[0-9]+(?:\.fl)?\.yelpcdn\.com/bphoto/([a-zA-Z0-9_-]{8,64})/(?:o|[0-9]{2,4}s)\.(?:jpg|jpeg|webp)""")
    private val yahooPattern=Regex("""https://local\.yahoo\.com/info-[0-9]+-[A-Za-z0-9_-]+/?""")
    private val tabs=listOf("menu","outside","all")
    private fun photoId(url:String)=photoPattern.matchEntire(url)?.groupValues?.get(1)
    fun listing(alias:String)="$base/biz/$alias"
    fun gallery(alias:String,tab:String="all")="$base/biz_photos/$alias"+if(tab=="all")"" else "?tab=$tab"
    fun menu(alias:String)="$base/menu/$alias"
    fun yahoo(url:String)=yahooPattern.matches(url.substringBefore('?').substringBefore('#'))
    fun alias(url:String):String? {
        val u=url.toHttpUrlOrNull() ?: return null
        if(!u.isHttps||u.port!=443||u.username!=""||u.password!=""||u.host !in setOf("yelp.com","www.yelp.com","m.yelp.com"))return null
        if(u.pathSegments.firstOrNull() !in setOf("biz","biz_photos","menu"))return null
        return u.pathSegments.getOrNull(1)?.takeIf(aliasPattern::matches)
    }
    fun supported(area:LocalArea)=LocalGeography.country(area)=="US"
    fun query(b:LocalBusiness,area:LocalArea):String? {
        if(!supported(area)||b.name.isBlank()||b.address.isBlank())return null
        val city=b.locality.ifBlank {area.name}.take(80)
        val region=area.label.split(',').drop(1).map(String::trim).lastOrNull {it.isNotEmpty()&&LocalGeography.country(it)!="US"}
        return "$base/search".toHttpUrl().newBuilder().addQueryParameter("find_desc",b.name.take(140))
            .addQueryParameter("find_loc",listOfNotNull(city,region).joinToString(", ")).build().toString()
    }
    // A requested gallery can identify its subject by an encoded business
    // key or by a shorter alias. Retain the exact page we actually read.
    private val numbered=Regex("-[0-9]{1,5}$")
    // A directory may expand an interior word in an old public name.
    // Keep the entire surrounding name and require a distinctive shared stem.
    private fun expansion(short:List<String>,full:List<String>):Boolean {
        if(short.size<3||full.size !in short.size..short.size+2||short.first().length<4)return false
        val i=short.indices.firstOrNull {short[it]!=full[it]} ?: return false
        return i in 1 until short.lastIndex&&short[i].commonPrefixWith(full[i]).length>=5&&
            short.drop(i+1)==full.takeLast(short.size-i-1)
    }
    private fun relatedAlias(path:String,slug:String,key:String)=
        path==slug||path==key||slug.replace(numbered,"")==path||
            expansion(path.split('-'),slug.replace(numbered,"").split('-'))
    private fun validPage(r:LocalYelpListing,url:String):Boolean {
        if(url==r.url)return true
        val path=alias(url) ?: return false
        return relatedAlias(path,r.alias,r.businessKey)&&tabs.any {url==gallery(path,it)}
    }
    fun valid(r:LocalYelpListing):Boolean =
        aliasPattern.matches(r.alias)&&(r.businessKey.isEmpty()||aliasPattern.matches(r.businessKey))&&
        (yahoo(r.source)||validPage(r,r.source))&&r.checkedAt>=0&&
        (r.ratingAt==null||r.rating!=null&&r.ratingAt>=0)&&(r.hoursAt==null||r.weekHours.isNotBlank()&&r.hoursAt>=0)&&
        (r.ratingSource==null||r.rating!=null&&(yahoo(r.ratingSource)||validPage(r,r.ratingSource)))&&
        (r.hoursSource==null||r.weekHours.isNotBlank()&&(yahoo(r.hoursSource)||validPage(r,r.hoursSource)))&&
        (r.rating==null||r.rating in 1.0..5.0)&&(r.reviews==null||r.reviews in 1..100000000)&&
        r.weekHours.length<=700&&r.weekEnd>=0&&r.photos.size<=18&&
        r.photos.distinctBy {photoId(it.url)}.size==r.photos.size&&r.photos.all {p->
            p.category in tabs&&photoId(p.url)!=null&&photoId(p.url)==photoId(p.thumbnail)&&
                p.caption.length<=140&&p.credit.length<=80&&p.date.length<=10&&
                validPage(r,p.source)
        }
    private fun photos(values:List<LocalYelpPhoto>):List<LocalYelpPhoto> {
        val seen=mutableSetOf<String>()
        return tabs.flatMap {tab->values.asSequence().filter {it.category==tab&&seen.add(photoId(it.url) ?: "")}.take(6).toList()}
    }
    fun merge(a:LocalYelpListing?,b:LocalYelpListing?):LocalYelpListing? {
        if(a==null||b==null||a==b)return a ?: b
        // A partner rating can lag the directly observed listing. Keep a
        // direct count and rating together when both views arrive.
        val latest=when {
            yahoo(a.source)!=yahoo(b.source)->if(yahoo(a.source))b else a
            a.checkedAt>b.checkedAt->a
            else->b
        }
        val old=if(latest===a)b else a
        if(a.alias!=b.alias||a.businessKey.isNotEmpty()&&b.businessKey.isNotEmpty()&&a.businessKey!=b.businessKey)
            return if(yahoo(latest.source)&&!yahoo(old.source))old else latest
        fun preferOld(origin:String,time:Long,prior:String,priorTime:Long)=
            if(yahoo(origin)!=yahoo(prior))yahoo(origin) else priorTime>time
        val score=if(old.rating!=null&&(latest.rating==null||
            preferOld(latest.scoreOrigin,latest.scoreTime,old.scoreOrigin,old.scoreTime)))old else latest
        val hours=if(old.weekHours.isNotBlank()&&(latest.weekHours.isBlank()||
            preferOld(latest.scheduleOrigin,latest.scheduleTime,old.scheduleOrigin,old.scheduleTime)))old else latest
        return latest.copy(rating=score.rating,reviews=score.reviews,photos=photos(latest.photos+old.photos),
            ratingAt=score.scoreTime.takeUnless {it==latest.checkedAt},
            ratingSource=score.scoreOrigin.takeUnless {it==latest.source},
            hoursAt=hours.scheduleTime.takeUnless {it==latest.checkedAt},
            hoursSource=hours.scheduleOrigin.takeUnless {it==latest.source},
            businessKey=latest.businessKey.ifEmpty {old.businessKey},weekHours=hours.weekHours,weekEnd=hours.weekEnd)
    }

    /** A shared chain domain, locality or name alone cannot identify a shop.
     * Do not let source aliases shortcut the street, locality and suite checks. */
    fun matches(owner:LocalBusiness,entry:LocalBusiness,area:LocalArea):Boolean {
        val a=LocalBusinessIdentity.prepare(owner)
        val b=LocalBusinessIdentity.prepare(entry)
        if(a.name.isBlank())return false
        if(a.name!=b.name&&!LocalBusinessOwnership.sameBrand(owner.name,entry.name)) {
            // Only an explicitly bound gallery can establish a longer name.
            // Both slugs must spell out their respective name and city.
            val listing=entry.yelp ?: return false
            if(!listing.source.startsWith("$base/biz_photos/")||listing.businessKey.isBlank()||
                alias(listing.source)!=LocalYelpRoutes.galleryHint(owner)||
                listing.alias.replace(numbered,"")!=LocalYelpRoutes.galleryHint(entry)||
                a.number==null||a.number!=b.number||a.street==null||a.street!=b.street||a.unit!=b.unit||
                a.locality.isBlank()||a.locality!=b.locality||
                !expansion(LocalBusinessOwnership.nameWords(owner.name),LocalBusinessOwnership.nameWords(entry.name)))return false
        }
        if(!LocalGeography.compatible(area,entry.address,entry.evidence))return false
        if(a.unit!=null&&b.unit!=null&&!a.unit.equals(b.unit,true))return false
        if(a.number!=null&&b.number!=null&&!a.number.equals(b.number,true))return false
        if(owner.point!=null&&entry.point!=null&&owner.point.distanceKm(entry.point)>.2)return false
        val sameCity=a.locality==b.locality&&a.locality.isNotBlank()||
            a.locality.isBlank()&&LocalDiscoveryFilter.locality(area,entry.locality)
        val street=a.street!=null&&a.street==b.street||
            (a.number!=null&&LocalDiscoveryIdentity.name(owner.address.substringBefore(','))==
                LocalDiscoveryIdentity.name(entry.address.substringBefore(',')))
        val near=owner.point!=null&&entry.point!=null&&owner.point.distanceKm(entry.point)<.075
        return (sameCity||near)&&(street||near&&a.street==null)
    }
    private fun JsonObject.str(key:String)=get(key)?.takeIf(JsonElement::isJsonPrimitive)?.asString.orEmpty().trim()
    private fun JsonObject.obj(key:String)=get(key)?.takeIf(JsonElement::isJsonObject)?.asJsonObject
    private fun JsonObject.rows(key:String)=get(key)?.takeIf(JsonElement::isJsonArray)?.asJsonArray
        ?.take(64)?.mapNotNull {it.takeIf(JsonElement::isJsonObject)?.asJsonObject}.orEmpty()
    private fun JsonObject.field(prefix:String)=keySet().firstOrNull {it.startsWith("$prefix(")}
    private fun parse(text:String):JsonObject? {
        if(text.length>768*1024)return null
        val raw=text.trim().removePrefix("<!--").removeSuffix("-->").trim()
        val json=if(raw.startsWith("{")&&raw.drop(1).trimStart().startsWith("&quot;"))Parser.unescapeEntities(raw,false) else raw
        return runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
    }
    private fun rating(value:String)=value.toDoubleOrNull()?.takeIf {it in 1.0..5.0}
    private fun evidence(field:String,value:String,url:String,at:Long)=
        LocalDiscoveryIdentity.evidence(field,value,url,at,LocalEvidenceKind.DIRECTORY)
    private fun record(listing:LocalYelpListing):List<LocalFieldEvidence> = with(listing) {
        listOfNotNull(evidence("Yelp listing",url,source,checkedAt),
            rating?.let {evidence("Yelp rating",it.toString(),scoreOrigin,scoreTime)},
            if(photos.isEmpty())null else evidence("Yelp photos",photos.size.toString(),source,checkedAt))
    }

    // Yahoo's partner listing supplies its own hours/address, and explicitly
    // credits Yelp for a rating. Never inherit a related shop or footer link.
    private fun partner(page:org.jsoup.nodes.Document,url:String,at:Long,area:LocalArea):LocalBusiness? {
        val item=page.select("script[type=application/ld+json]").take(12).mapNotNull {parse(it.data())}
            .singleOrNull { it.str("@id").trimEnd('/')==url.trimEnd('/')&&it.obj("address")!=null } ?: return null
        val review=item.obj("review")?.takeIf {it.obj("author")?.str("name").equals("yelp",true)} ?: return null
        val score=review.obj("reviewRating")?.takeIf {it.str("bestRating")=="5"}?.str("ratingValue")?.let(::rating)
        val links=page.select("a[href]").asSequence().take(400).mapNotNull {LocalDiscoveryIdentity.url(it.attr("href"))}
            .filter {it.startsWith("$base/biz/")||it.startsWith("$base/menu/")}.toList()
        val leads=links.filter {it.startsWith("$base/biz/")&&"utm_source=yahoo" in it&&"hrid=" !in it}
        // Order buttons carry the readable slug, sometimes alongside the
        // actual listing identifier. Only the listing link supplies the ID.
        val key=leads.filter {"utm_campaign=search_listing" in it}.ifEmpty {leads}
            .mapNotNull(::alias).distinct().singleOrNull() ?: return null
        val slug=links.filter {it.startsWith("$base/menu/")}.mapNotNull(::alias).distinct().singleOrNull()
        val place=LocalStructuredData.jsonld(item.toString(),url,at,area).businesses.singleOrNull() ?: return null
        val listing=LocalYelpListing(slug ?: key,url,at,score,null,businessKey=key.takeUnless {it==slug}.orEmpty())
        return place.copy(websites=emptyList(),socials=emptyList(),related=null,yelp=listing,
            evidence=place.evidence.map {it.copy(kind=LocalEvidenceKind.DIRECTORY)}+record(listing))
    }

    // Search pages publish minute ranges relative to the current Monday.
    // These include special hours and must never become a timeless schedule.
    private fun schedule(data:JsonObject?,at:Long):Pair<String,Long>? {
        data ?: return null
        val days=data.rows("regularHoursMergedWithSpecialHoursForCurrentWeek")
        if(days.size!=7)return null
        val zone=runCatching {ZoneId.of(data.str("timezone"))}.getOrNull() ?: return null
        val today=Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val end=today.plusDays(8L-today.dayOfWeek.value).atStartOfDay(zone).toInstant().toEpochMilli()
        fun minute(n:Int)=LocalTime.of((n/60)%24,n%60).toString()
        val lines=days.mapIndexedNotNull {day,record->
            val ranges=record["regularHoursRaw"]?.takeIf(JsonElement::isJsonArray)?.asJsonArray ?: return@mapIndexedNotNull null
            val times=ranges.take(4).mapNotNull {row->
                val pair=row.takeIf(JsonElement::isJsonArray)?.asJsonArray?.takeIf {it.size()==2} ?: return@mapNotNull null
                val start=pair[0].takeIf(JsonElement::isJsonPrimitive)?.asString?.toIntOrNull() ?: return@mapNotNull null
                val stop=pair[1].takeIf(JsonElement::isJsonPrimitive)?.asString?.toIntOrNull() ?: return@mapNotNull null
                if(start !in day*1440 until (day+1)*1440||stop<=start||stop>start+1440)return@mapNotNull null
                if(stop-start==1440)"24 hours" else minute(start)+"–"+minute(stop)+if(stop>(day+1)*1440)" (+1 day)" else ""
            }
            times.takeIf {it.isNotEmpty()}?.joinToString(", ")?.let {DayOfWeek.of(day+1).getDisplayName(java.time.format.TextStyle.SHORT,Locale.ENGLISH)+" "+it}
        }
        return lines.takeIf {it.isNotEmpty()}?.joinToString(" · ")?.let {it to end}
    }

    private fun photo(data:JsonObject,ref:String,branch:String,tab:String,source:String):LocalYelpPhoto? {
        val id=ref.removePrefix("BusinessPhoto:")
        if(id==ref||!aliasPattern.matches(id))return null
        val node=data.obj(ref) ?: return null
        if(node.str("encid")!=id||node.str("__typename")!="BusinessPhoto")return null
        if(node.obj("business")?.str("__ref")?.let {it!=branch}==true)return null
        val urls=node.obj("photoUrl")?.entrySet()?.asSequence()?.take(12)?.mapNotNull {(_,v)->
            v.takeIf(JsonElement::isJsonPrimitive)?.asString?.takeIf {photoId(it)==id}
        }?.toList().orEmpty()
        val full=urls.firstOrNull {it.endsWith("/o.jpg")} ?: urls.firstOrNull {it.endsWith("/1000s.jpg")} ?: return null
        val small=urls.firstOrNull {it.endsWith("/258s.jpg")} ?: urls.firstOrNull {it.endsWith("/348s.jpg")} ?: return null
        val meta=node.obj("metadata")
        val posted=(node.obj("createdAt") ?: meta?.obj("uploadDate"))?.str("utcDateTime").orEmpty()
        val date=runCatching {Instant.parse(posted).toString().take(10)}.getOrDefault("")
        val caption=LocalDiscoveryPresentation.text(node.str("caption")).take(140)
        val credit=meta?.str("author").orEmpty().take(80)
        return LocalYelpPhoto(full,small,tab,caption,date,source,credit)
    }

    private fun branch(data:JsonObject,b:JsonObject,tab:String?,at:Long,requested:String?):LocalBusiness? {
        val key=b.str("encid")
        val slug=b.str("alias")
        val name=b.str("name")
        if(!aliasPattern.matches(key)||!aliasPattern.matches(slug)||name.length !in 1..300)return null
        val location=b.obj("location")?.str("__ref")?.takeIf {it=="BusinessLocation:$key"}?.let {data.obj(it)} ?: return null
        val address=location.obj("address") ?: return null
        val street=address.str("addressLine1")
        val city=address.str("city")
        val region=address.str("regionCode")
        if(street.length !in 2..300||city.length !in 1..120||region.length>3)return null
        val label=listOf(street,address.str("addressLine2").take(100),city,region).filter(String::isNotBlank).joinToString(", ")
        val source=if(tab==null)listing(slug)else gallery(requested ?: return null,tab)
        val media=b.obj("media")
        // Resolve only gallery edges owned by this exact item. Ignore the
        // navigation, other businesses, ads, commenter avatars and videos.
        val refs=when(tab) {
            null->listOfNotNull(b.obj("primaryPhoto"))+media?.field("scrollablePhotos")?.let {media.rows(it)}.orEmpty()
            "all"->media?.keySet()?.filter {it.startsWith("orderedMediaItems(")&&"\"tab\":null" in it}
                ?.mapNotNull {media.obj(it)}?.maxByOrNull {it.rows("edges").size}?.rows("edges")?.mapNotNull {it.obj("node")}.orEmpty()
            else->b.keySet().filter {it.startsWith("activePhotosConnection(")&&"\"tab\":\"$tab\"" in it}
                .mapNotNull {b.obj(it)}.maxByOrNull {it.rows("edges").size}?.rows("edges")?.mapNotNull {it.obj("node")}.orEmpty()
        }
        val images=refs.asSequence().map {it.str("__ref")}.distinct().mapNotNull {
            photo(data,it,"Business:$key",tab ?: "all",source)
        }.take(6).toList()
        if(tab!=null&&tab!="all"&&images.isEmpty())return null
        val week=schedule(b.obj("operationHours"),at)
        val listing=LocalYelpListing(slug,source,at,rating(b.str("rating")),
            b.str("reviewCount").toIntOrNull()?.takeIf {it in 1..100000000},images,week?.first.orEmpty(),week?.second ?: 0,key)
        val categories=b.rows("categories").mapNotNull {data.obj(it.str("__ref"))?.str("title")?.take(80)}.take(4)
        val price=b.obj("priceRange")?.str("display")?.takeIf {it.length in 1..4&&it.all {c->c=='$'}}
        val site=LocalDiscoveryIdentity.url(b.obj("externalResources")?.obj("website")?.str("url"))
            ?.takeIf {LocalBusinessOwnership.firstParty(name,it)&&!LocalMenuRouting.directory(it)}
        val fields=mapOf("name" to name,"address" to label,"locality" to city,"region" to region,
            "category" to categories.firstOrNull(),"price range" to price,"website" to site)
        val evidence=fields.mapNotNull {(field,value)->value?.takeIf(String::isNotBlank)?.let {evidence(field,it,source,at)}}+record(listing)
        return LocalBusiness("yelp:$key",name,categories.firstOrNull().orEmpty(),address=label,locality=city,
            websites=listOfNotNull(site),sourceIds=listOf("yelp:$key"),evidence=evidence,keywords=categories,checkedAt=at,yelp=listing)
    }

    /** Only the selected business can use a search result. The search URL
     * contains the user's terms and must never become saved provenance. */
    fun read(request:String,payload:Payload,area:LocalArea,owner:LocalBusiness?,at:Long):LocalBusiness? {
        if(payload.status!=200||payload.text.length !in 1..LocalStructuredData.MAX_DOCUMENT||!supported(area))return null
        val url=payload.finalUrl.toHttpUrlOrNull() ?: return null
        val wanted=request.toHttpUrlOrNull() ?: return null
        if(!url.isHttps||url.port!=443||url.host!=wanted.host||url.username.isNotEmpty()||url.password.isNotEmpty())return null
        val redirected=url.encodedPath.trimEnd('/')!=wanted.encodedPath.trimEnd('/')
        val requested=alias(request)
        // The partner's opaque ID can redirect to a readable slug. Recheck
        // the ID in the returned root and verify the branch below.
        if(redirected&&(owner==null||requested==null||wanted.encodedPath!="/biz_photos/$requested"||
            !url.encodedPath.startsWith("/biz_photos/")))return null
        val page=Jsoup.parse(payload.text,payload.finalUrl)
        val found=if(yahoo(request)&&yahoo(payload.finalUrl)) {
            partner(page,payload.finalUrl.substringBefore('?').substringBefore('#'),at,area)
        } else {
            if(url.host!="www.yelp.com")return null
            val search=url.encodedPath=="/search"
            val tab=if(search)null else (wanted.queryParameter("tab") ?: "all").takeIf {it in tabs} ?: return null
            val slug=alias(payload.finalUrl)
            if(!search&&(slug==null||url.encodedPath!="/biz_photos/$slug"||url.queryParameter("tab")!=wanted.queryParameter("tab")))return null
            if(search&&owner==null)return null
            val data=page.select("script[data-apollo-state]").take(3).mapNotNull {parse(it.data())}
                .firstOrNull {it.has("ROOT_QUERY")} ?: return null
            val candidates=if(search) {
                val organic=page.select("script[type=application/ld+json]").take(8).mapNotNull {parse(it.data())}
                    .firstOrNull {it.str("@type")=="SearchResultsPage"}?.obj("mainEntity")?.rows("itemListElement")
                    ?.mapNotNull {it.obj("item")?.str("url")?.let(::alias)}?.toSet().orEmpty()
                data.entrySet().asSequence().filter {it.key.startsWith("Business:")}.take(24).mapNotNull {(ref,value)->
                    val entry=value.takeIf(JsonElement::isJsonObject)?.asJsonObject ?: return@mapNotNull null
                    entry.takeIf {ref=="Business:"+it.str("encid")&&it.str("alias") in organic}
                }.toList()
            } else {
                val root=data.obj("ROOT_QUERY") ?: return null
                val field=root.keySet().singleOrNull {it.startsWith("businessByEncidOrAlias(")} ?: return null
                val subject=root.obj(field)?.str("__ref") ?: return null
                val entry=data.obj(subject) ?: return null
                val key=entry.str("encid")
                if(subject!="Business:$key"||redirected&&requested!=key)return null
                if(entry.str("alias")!=slug) {
                    // Only a bound location may follow a declared alias. The
                    // named root must bind this exact path to this business.
                    if(owner==null||slug==null||!relatedAlias(slug,entry.str("alias"),key))return null
                    val args=parse(field.substringAfter('(').removeSuffix(")"))
                    if(args?.str("encidOrAlias")!=slug)return null
                }
                listOf(entry)
            }
            candidates.mapNotNull {branch(data,it,tab,at,slug)}.filter {owner==null||matches(owner,it,area)}.singleOrNull()
        } ?: return null
        if(owner==null)return found.takeIf {LocalDiscoveryFilter.business(LocalDiscoveryQuery(area),it)}
        if(!matches(owner,found,area))return null
        val prior=owner.yelp
        if(prior!=null&&prior.businessKey.isNotEmpty()&&prior.businessKey!=found.yelp?.businessKey) {
            // Early partner records could store their menu slug as a key.
            if(!yahoo(prior.source)||prior.businessKey!=prior.alias||prior.alias!=found.yelp?.alias)return null
        }
        // Return an additive patch. Never smuggle a stale copy of the
        // business back into a newer branch while a request is in flight.
        return found.copy(id=owner.id,name=owner.name,address=owner.address,locality=owner.locality,point=owner.point,
            category=owner.category.ifBlank {found.category},description="",status="",hours=found.hours.takeIf {owner.hours.isBlank()}.orEmpty(),
            sourceIds=owner.sourceIds.take(1),websites=found.websites.filter {owner.websites.isEmpty()},
            phones=found.phones.filter {owner.phones.isEmpty()})
    }

    /** A text menu is useful even when the corresponding /biz page isn't.
     * Require the publisher's canonical branch path and its own menu links. */
    fun readMenu(payload:Payload,owner:LocalBusiness,area:LocalArea,at:Long):LocalBusiness? {
        val slug=owner.yelp?.takeUnless {yahoo(it.source)}?.alias ?: return null
        val root=menu(slug)
        if(payload.status!=200||payload.text.length>LocalStructuredData.MAX_DOCUMENT||
            payload.finalUrl.substringBefore('?').trimEnd('/')!=root)return null
        val page=Jsoup.parse(payload.text,root)
        val canonical=page.selectFirst("link[rel=canonical]")?.absUrl("href") ?: return null
        if(canonical!=root&&!canonical.startsWith("$root/"))return null
        val menus=page.select("script[type=application/ld+json]").take(6).mapNotNull {parse(it.data())}
            .filter {it.str("@type")=="Menu"}.flatMap {item->
                val paths=item.rows("hasMenuSection").flatMap {it.rows("hasMenuItem")}.map {it.str("url")}.filter(String::isNotBlank)
                if(paths.isEmpty()||paths.any {LocalDiscoveryIdentity.url(it,root)?.startsWith("$root/item/")!=true})emptyList()
                else {
                // A branded default title is the same meal as “Menu”.
                // Preserve named editions such as breakfast and delivery.
                val name=LocalDiscoveryMerge.businessName(owner.name)
                val title=LocalDiscoveryMerge.businessName(item.str("name"))
                if(title=="$name menu"||title=="$name menu $name storefront")item.addProperty("name","Menu")
                LocalMenus.structured(item.toString(),root,at,owner,true,"Menu",true,area)
            }
            }
        if(menus.isEmpty())return null
        return LocalBusiness(owner.id,owner.name,owner.category,address=owner.address,locality=owner.locality,point=owner.point,
            sourceIds=owner.sourceIds.take(1),checkedAt=at,menus=menus,
            evidence=listOf(evidence("Yelp menu",root,root,at)))
    }
}
