/* anti social, GPL-3.0-or-later. Published ways to plan a visit, never seat inventory. */
package app.antisocial.core

import com.google.gson.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

/** No route in this projection issues a request. A user opens a specific destination. */
data class LocalVisit(val policy:String?,val bookings:List<String>,val hygieneRecord:String?) {
    companion object {
        private val policies=mapOf(
            "yes" to "Reservations accepted", "no" to "No reservations",
            "required" to "Reservation required", "recommended" to "Reservations recommended",
            "members_only" to "Reservations for members only", "group_only" to "Reservations for groups only"
        )
        private val mapKeys=listOf("reservation","reservation:website","website:reservation","fhrs:id","wheelchair","outdoor_seating","takeaway")
        private val rid=Regex("[1-9][0-9]{0,11}")
        private val fhrsId=Regex("[1-9][0-9]{0,9}")
        private val osmRecord=Regex("https://www\\.openstreetmap\\.org/(?:node|way|relation)/[1-9][0-9]*")
        private val unsafePart=Regex("(?i)^(?:login|sign-?in|accounts?|checkout|cart|cancel(?:lation)?s?|edit|modify|confirm(?:ation)?|manage|pay|payments?|delete|tickets?|gift-?cards?)$")
        private val bookingLabel=Regex("(?i)^(?:(?:make|find|request) (?:a )?reservations?|(?:book|reserve)(?: (?:a |your )?(?:table|seat|spot|visit|appointment))?(?: now| online)?|reservations?|find a table)$")
        private val privateParameters=setOf("token","accesstoken","auth","session","sessionid","confirmation","password","email","bookingid","reservationid")
        private val unsafeActions=setOf("cancel","modify","confirm","delete","pay","reserve","book")
        private val bookingSites=setOf("opentable.com","opentable.ca","opentable.co.uk","opentable.com.au","resy.com","sevenrooms.com","exploretock.com")
        private fun host(u:HttpUrl)=u.host.removePrefix("www.")
        private fun venue(u:HttpUrl):Boolean {
            val p=u.pathSegments.filter(String::isNotBlank)
            return when (host(u)) {
                "resy.com" -> p.size>=3 && p.first()=="cities"
                "sevenrooms.com" -> p.size>=2 && p.first()=="reservations"
                "exploretock.com" -> p.isNotEmpty() && p.first() !in setOf("search","discover","about","city","partners","events")
                in bookingSites -> p.size>=2 && p.first()=="r" || u.queryParameter("rid")?.matches(rid)==true
                else -> false
            }
        }
        /** Only a published URL. Reject templates, account links and single-use operations
         * before a candidate can enter either the evidence log or a button. */
        internal fun possibleBooking(href:String,label:String)=bookingLabel.matches(label)||
            (href.length<=2000&&bookingSites.any {href.contains(it,true)})
        internal fun booking(value:String,base:String?=null,label:String?=null):String? {
            val raw=value.trim()
            if(raw.isEmpty()||raw.length>2000||raw.first()=='#'||raw.any {it.isWhitespace()||it in "{}"}||
                raw.contains("%7b",true)||raw.contains("%7d",true))return null
            val url=LocalDiscoveryIdentity.url(raw,base) ?: return null
            val u=url.toHttpUrlOrNull() ?: return null
            if(url==base||u.port!=443||!AutomaticLinks.mayRead(u)||SocialLinkHosts.platform(url)!=null||
                u.pathSegments.flatMap {it.split('/','\\')}.any(unsafePart::matches)||
                u.queryParameterNames.any {name->name.lowercase(Locale.ROOT).replace("_","").replace("-","") in privateParameters ||
                    name.equals("action",true)&&u.queryParameterValues(name).any {it?.lowercase(Locale.ROOT) in unsafeActions}})return null
            if(host(u) in bookingSites&&!venue(u))return null
            if(label!=null&&!bookingLabel.matches(label)&&!(label.isBlank()&&venue(u)))return null
            return url
        }
        internal fun policy(raw:String)=policies[raw.trim().lowercase(Locale.ROOT)]

        /** Explicit tags on this one map element. A semicolon list of food premises
         * cannot tell us which business the hygiene record describes. */
        internal fun mapFacts(tags:JsonObject,source:String,at:Long,geo:LocalPoint):List<LocalFieldEvidence> {
            if(mapKeys.none(tags::has))return emptyList()
            fun tag(key:String)=tags[key]?.takeIf {it.isJsonPrimitive}?.asString?.trim().orEmpty()
            val facts=mutableListOf<LocalFieldEvidence>()
            fun add(field:String,value:String) {
                facts+=LocalDiscoveryIdentity.evidence(field,value,source,at,LocalEvidenceKind.DIRECTORY,"© OpenStreetMap contributors · ODbL")
            }
            policy(tag("reservation"))?.let {add("reservation policy",it)}
            if(!tag("reservation").equals("no",true))listOf("reservation:website","website:reservation")
                .filter(tags::has).flatMap {LocalDiscoveryIdentity.urls(tag(it))}
                .mapNotNull {booking(it)}.distinctBy(LocalMenuEditions::linkKey).take(3).forEach {add("booking",it)}
            val country=tag("addr:country").uppercase(Locale.ROOT)
            val id=tag("fhrs:id")
            if(id.matches(fhrsId)&&country in setOf("","GB","UK")&&geo.latitude in 49.8..61.0&&
                geo.longitude in -8.7..1.9&&osmRecord.matches(source))add("food hygiene ID",id)
            when(tag("wheelchair")) {
                "yes" -> add("accessibility","Wheelchair accessible")
                "limited" -> add("accessibility","Limited wheelchair access")
                "no" -> add("accessibility","No wheelchair access")
            }
            val notes=listOfNotNull(
                "Outdoor seating".takeIf {tag("outdoor_seating")=="yes"},
                when(tag("takeaway")) {"yes"->"Takeaway available";"only"->"Takeaway only";else->null}
            )
            if(notes.isNotEmpty())add("visit notes",notes.joinToString(" · "))
            return facts
        }

        private fun identifiers(rows:List<LocalFieldEvidence>)=rows.filter {
            it.field=="food hygiene ID"&&it.kind==LocalEvidenceKind.DIRECTORY&&
                osmRecord.matches(it.sourceUrl)&&it.value.matches(fhrsId)
        }.distinctBy {it.value}.take(2)
        private fun declarations(rows:List<LocalFieldEvidence>)=rows.filter {
            it.field=="reservation policy"&&it.value in policies.values||it.field=="booking"
        }.sortedWith(compareBy<LocalFieldEvidence>{it.kind.ordinal}.thenByDescending {it.checkedAt})
        private fun currentRules(rows:List<LocalFieldEvidence>)=rows.filter {it.field=="reservation policy"}
            .groupBy {it.sourceUrl}.values.flatMap {observations->
                val latest=observations.first()
                observations.filter {it.kind==latest.kind&&it.checkedAt==latest.checkedAt}
            }
        internal fun decisions(rows:List<LocalFieldEvidence>):List<LocalFieldEvidence> {
            val declarations=declarations(rows)
            return identifiers(rows.sortedByDescending {it.checkedAt})+
                currentRules(declarations).distinctBy {it.value}.take(2)+
                declarations.filter {it.field=="reservation policy"&&it.value==policies["no"]}.distinctBy {it.sourceUrl}.take(6)
        }
        fun forPlace(b:LocalBusiness):LocalVisit {
            val hygiene=identifiers(b.evidence).singleOrNull()?.let {"https://ratings.food.gov.uk/business/${it.value}"}
            val declarations=declarations(b.evidence)
            val rules=currentRules(declarations)
            val strongest=rules.firstOrNull()?.kind
            val policy=rules.filter {it.kind==strongest}.map {it.value}.distinct().singleOrNull()
            val links=declarations.filter {it.field=="booking"}.mapNotNull {row->
                if(declarations.any {it.field=="reservation policy"&&it.sourceUrl==row.sourceUrl&&it.value==policies["no"]&&it.checkedAt>row.checkedAt})return@mapNotNull null
                booking(row.value)?.let {row.copy(value=it)}
            }.distinctBy {LocalMenuEditions.linkKey(it.value)}
            val negative=policy==policies["no"]
            val preferred=links.firstOrNull()
            // A current publisher's link takes priority over a map's old "no".
            // Equally credible contradictory observations are left in Sources.
            val suppress=negative && (preferred==null||preferred.kind.ordinal>=requireNotNull(strongest).ordinal)
            val visible=if(suppress)emptyList() else links.take(6).map {it.value}
            val note=when {
                negative&&preferred!=null&&preferred.kind.ordinal<=requireNotNull(strongest).ordinal -> null
                policy==policies["yes"]&&visible.isNotEmpty() -> null
                else -> policy
            }
            return LocalVisit(note,visible,hygiene)
        }
    }
}
