/* AntiSocial, GPL-3.0-or-later. Published visit information, scoped to the described branch. */
package app.antisocial.core

import com.google.gson.*
import org.jsoup.Jsoup
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object LocalBusinessFacts {
    private fun rows(v:JsonElement?):List<JsonElement> = when {v==null||v.isJsonNull->emptyList();v.isJsonArray->v.asJsonArray.take(24);else->listOf(v)}
    private fun literal(v:JsonElement?):String=if(v?.isJsonPrimitive==true)v.asString else ""
    private fun text(v:JsonElement?)=LocalDocumentWashing.text(if(v?.isJsonObject==true)literal(v.asJsonObject["name"])else literal(v),1000)
    fun schema(o:JsonObject,url:String,at:Long,kind:LocalEvidenceKind,
        resolve:(JsonElement?)->JsonObject?={it?.takeIf(JsonElement::isJsonObject)?.asJsonObject}):List<LocalFieldEvidence> {
        val result=mutableListOf<LocalFieldEvidence>()
        fun add(key:String,value:String){if(value.isNotBlank())result+=LocalDiscoveryIdentity.evidence(key,value.take(2000),url,at,kind)}
        // Resolve local @graph pointers at most once per field. Never dereference
        // an @id over the network or interpret a menu name as a relative path.
        fun link(key:String,v:JsonElement) {
            if(result.count {it.field==key}>=3)return
            val target=resolve(v)
            val raw=if(target==null)literal(v) else literal(target["url"]).ifBlank {literal(target["urlTemplate"])}
                .ifBlank {literal(target["@id"]).takeIf {it.startsWith("https://")||it.startsWith("http://")}.orEmpty()}
            val ref=raw.trim()
            if(ref.isEmpty()||ref.length>2000||ref.startsWith("#")||ref.any {it.isWhitespace()||it in "{}"}||
                ref.lowercase() in setOf("yes","no","true","false","none","null")||
                (!ref.contains('/')&&!ref.contains('.')&&!ref.startsWith('?')&&ref.lowercase() !in
                    setOf("menu","menus","order","book","reservations","reserve","booking")))return
            val candidate=if(key=="booking")LocalVisit.booking(ref,url) else LocalDiscoveryIdentity.url(ref,url)
                ?.takeIf {it!=url&&AutomaticLinks.mayRead(it)&&SocialLinkHosts.platform(it)==null}
            if(candidate!=null&&candidate.length<=2000&&result.none {it.field==key&&it.value==candidate})add(key,candidate)
        }
        for(field in listOf("hasMenu","menu"))rows(o[field]).forEach {link("menu",it)}
        val policies=linkedSetOf<String>()
        rows(o["acceptsReservations"]).forEach {v->
            when(literal(v).trim().lowercase()) {
                "true","yes"->policies+="Reservations accepted"
                "false","no"->policies+="No reservations"
                else->link("booking",v)
            }
        }
        policies.singleOrNull()?.let {add("reservation policy",it)}
        rows(o["potentialAction"]).forEach {v->
            val action=resolve(v) ?: return@forEach
            val types=rows(action["@type"]).map {literal(it).substringAfterLast('/')}
            val field=when {"ReserveAction" in types->"booking";"OrderAction" in types->"ordering";else->return@forEach}
            rows(action["target"]).forEach {link(field,it)}
        }
        add("cuisine",rows(o["servesCuisine"]).map(::text).filter(String::isNotBlank).joinToString(", "))
        add("price range",text(o["priceRange"]))
        add("payment",rows(o["paymentAccepted"]).map(::text).filter(String::isNotBlank).joinToString(", "))
        val services=(rows(o["availableService"])+rows(o["makesOffer"]).mapNotNull {it.takeIf(JsonElement::isJsonObject)?.asJsonObject?.get("itemOffered")}).map(::text).filter(String::isNotBlank).distinct().take(8)
        add("services",services.joinToString(" · "))
        val features=rows(o["amenityFeature"]).filter(JsonElement::isJsonObject).map {it.asJsonObject}
        if(features.any {text(it["name"]).lowercase() in setOf("outdoor seating","patio seating")&&
                literal(it["value"]).lowercase() in setOf("yes","true")})add("visit notes","Outdoor seating")
        val amenities=features.mapNotNull {a->val name=text(a["name"]);val value=literal(a["value"])
            if(name.isBlank()||value.isBlank()||!Regex("accessib|wheelchair|step.free|hearing|braille",RegexOption.IGNORE_CASE).containsMatchIn(name))null else name+": "+when(value){"true"->"Yes";"false"->"No";else->value}
        };add("accessibility",amenities.joinToString(" · "))
        val special=rows(o["specialOpeningHoursSpecification"]).filter(JsonElement::isJsonObject).mapNotNull {v->val h=v.asJsonObject
            val from=literal(h["validFrom"]);val to=literal(h["validThrough"]);val opens=literal(h["opens"]);val closes=literal(h["closes"])
            if(from.isBlank()||opens.isBlank()||closes.isBlank())null else from+(if(to.isNotBlank()&&to!=from)"–$to"else "")+": $opens–$closes"
        };add("special hours",special.joinToString(" · "))
        return result.take(20)
    }
    fun html(body:String,url:String,at:Long,b:LocalBusiness,subjects:List<LocalBusiness>):LocalBusiness? {
        val page=Jsoup.parse(body,url)
        val siteNames=page.select("meta[property=og:site_name]").map {it.attr("content")}
        val declared=subjects.any {LocalDiscoveryMerge.sameBusiness(b,it)&&it.evidence.any {e->e.kind==LocalEvidenceKind.PUBLISHER}}
        val owned=declared||LocalBusinessOwnership.firstParty(b.name,url,siteNames)
        if(!owned)return null
        // A shared chain domain does not make a sibling branch's phone ours.
        if(subjects.any {LocalBusinessOwnership.sameBrand(b.name,it.name)&&it.address.isNotBlank()&&!LocalDiscoveryMerge.sameBusiness(b,it)})return null
        val evidence=mutableListOf<LocalFieldEvidence>()
        fun add(field:String,value:String){evidence+=LocalDiscoveryIdentity.evidence(field,value,url,at,LocalEvidenceKind.PUBLISHER)}
        val phones=page.select("a[href^=tel:]").map {it.attr("href").removePrefix("tel:")}.filter {LocalBusinessContact.phone(it)!=null}.distinctBy(LocalBusinessContact::phoneKey)
        val emails=page.select("a[href^=mailto:]").mapNotNull {LocalBusinessContact.email(it.attr("href"))}.distinct().take(8)
        val contactPhones=if(phones.size==1)phones else emptyList()
        if(contactPhones.isNotEmpty())add("phones",contactPhones.joinToString(" · "))
        if(emails.isNotEmpty())add("emails",emails.joinToString(" · "))
        val bookings=linkedSetOf<String>()
        page.select("a[href],iframe[src]").take(1000).forEach {a->
            val anchor=a.tagName()=="a"
            val label=if(anchor)LocalDocumentWashing.text(a.text().ifBlank {a.attr("aria-label")}.ifBlank {a.attr("title")},120).lowercase() else ""
            val href=a.attr(if(anchor)"href" else "src").trim()
            if(href.isBlank()||href.startsWith("#"))return@forEach
            val key=when {
                anchor&&label.matches(Regex("(?:our |food |drink |view (?:our )?)?menus?"))->"menu"
                anchor&&label.matches(Regex("order(?: online| now| pickup| delivery)?"))->"ordering"
                anchor&&label.matches(Regex("(?:our )?services"))->"services page"
                anchor&&label.matches(Regex("(?:our |upcoming )?events|calendar"))->"calendar"
                else->null
            }
            if(key==null) {
                if(LocalVisit.possibleBooking(href,label))LocalVisit.booking(href,url,label)?.let(bookings::add)
                return@forEach
            }
            val link=LocalDiscoveryIdentity.url(a.absUrl("href"),url) ?: return@forEach
            if(SocialLinkHosts.platform(link)==null&&link.toHttpUrlOrNull()?.encodedPath !in listOf("/login","/account"))add(key,link)
        }
        // A location picker listing several venue IDs on a brand site is not
        // evidence they all book this location. Keep typed per-branch links.
        val options=bookings.distinctBy(LocalMenuEditions::linkKey)
        options.groupBy {it.toHttpUrlOrNull()?.host?.removePrefix("www.")}.values.mapNotNull {it.singleOrNull()}
            .take(3).forEach {add("booking",it)}
        if(evidence.isEmpty())return null
        return b.copy(phones=(b.phones+contactPhones).distinctBy {LocalBusinessContact.phoneKey(it) ?: it}.take(8),emails=(b.emails.orEmpty()+emails).distinct().take(8).takeIf {it.isNotEmpty()},
            checkedAt=at,evidence=b.evidence+evidence.distinctBy {it.field+it.value}.take(20))
    }
}
