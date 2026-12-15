/* anti social, GPL-3.0-or-later. Read published events, not room availability. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

/** LibraryCalendar listings carry a public per-event link, local time and
 * branch label. Only the matching branch's own address can locate a card. */
object LocalLibraryCalendar {
    private val date=Regex("""\bon \w+, ([A-Za-z]+ \d{1,2}, \d{4}) @""")
    private val dayFormat=DateTimeFormatter.ofPattern("MMMM d, uuuu",Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val clockFormat=DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h:mma")
        .toFormatter(Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val clocks=Regex("""(?i)^(\d{1,2}:\d{2}[ap]m)(?:[–—-](\d{1,2}:\d{2}[ap]m))?$""")
    private val multiDayClocks=Regex("""(?i)^(\d{1,2}/\d{1,2}/\d{4})@(\d{1,2}:\d{2}[ap]m)[–—-](\d{1,2}/\d{1,2}/\d{4})@(\d{1,2}:\d{2}[ap]m)$""")
    private val shortDate=DateTimeFormatter.ofPattern("M/d/uuuu",Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val sessionPath=Regex("""/[a-zA-Z0-9]+(?:-[a-zA-Z0-9]+)+/[0-9]+/?""")
    private val allDayRange=Regex("""(?i)^allday(?:(\d{1,2})/(\d{1,2})[–—-](\d{1,2})/(\d{1,2}))?$""")
    private val remote=Regex("""(?i)\b(online|virtual|webinar|zoom|off[ -]?site|outreach|bookmobile)\b""")
    private val cancelled=Regex("""(?i)^\s*(?:cancelled|canceled)\b""")
    private val whitespace=Regex("""\s+""")
    private data class Branch(val city:String,val address:String)

    fun upcoming(link:String):String? {
        val u=link.toHttpUrlOrNull() ?: return null
        if(!u.isHttps||u.port!=443||u.username.isNotEmpty()||u.password.isNotEmpty()||
            !u.host.endsWith(".librarycalendar.com")||u.query!=null)return null
        return if(u.encodedPath.trimEnd('/') in setOf("","/events","/events/week","/events/month","/events/upcoming"))
            u.newBuilder().encodedPath("/events/upcoming").fragment(null).build().toString() else null
    }

    private fun Element.field(selector:String)=selectFirst(selector)?.text()?.substringAfter(':')?.trim().orEmpty().take(300)
    private fun branches(page:Document):Map<String,Branch> {
        val options=page.select("select[name=lc-branch-selector] option[value]").take(100).associate {it.attr("value") to it.text()}
        val blocks=page.select(".lc-branch-select__branch[data-branch]")
        val single=if(blocks.size==1)page.selectFirst(".lc-branch-select__wrapper--single .field--name-name")?.text() else null
        return blocks.take(100).mapNotNull {block->
            val name=options[block.attr("data-branch")] ?: single ?: return@mapNotNull null
            val a=block.selectFirst(".address") ?: return@mapNotNull null
            val city=a.field(".locality");val street=a.field(".address-line1")
            if(city.isBlank()||street.isBlank()||name.isBlank())return@mapNotNull null
            val region=listOf(a.field(".administrative-area"),a.field(".postal-code")).joinToString(" ").trim()
            val address=listOf(street,a.field(".address-line2"),city,region,a.field(".country")).filter(String::isNotBlank).joinToString(", ")
            LocalDiscoveryIdentity.name(name) to Branch(city,address)
        }.groupBy({it.first},{it.second}).mapNotNull {(key,values)->values.distinct().singleOrNull()?.let {key to it}}.toMap()
    }

    private fun times(day:LocalDate,display:String,area:LocalArea):Pair<LocalEventTime,LocalEventTime?>? {
        val value=display.replace(whitespace,"")
        val multi=multiDayClocks.matchEntire(value)?.groupValues
        if(multi!=null) {
            if(LocalDate.parse(multi[1],shortDate)!=day)return null
            val start=day.atTime(LocalTime.parse(multi[2],clockFormat))
            val end=LocalDate.parse(multi[3],shortDate).atTime(LocalTime.parse(multi[4],clockFormat))
            if(end<=start)return null
            return LocalEventTime(start.toString(),area.zoneId) to LocalEventTime(end.toString(),area.zoneId)
        }
        val range=allDayRange.matchEntire(value)?.groupValues
        if(range!=null) {
            val start=LocalEventTime(day.toString(),area.zoneId,true)
            if(range[1].isEmpty())return start to null
            if(day.monthValue!=range[1].toInt()||day.dayOfMonth!=range[2].toInt())return null
            val end=LocalDate.of(day.year+if(range[3].toInt()<day.monthValue)1 else 0,range[3].toInt(),range[4].toInt())
            return if(end<day)null else start to LocalEventTime(end.toString(),area.zoneId,true)
        }
        val parts=clocks.matchEntire(value)?.groupValues ?: return null
        fun moment(text:String)=LocalEventTime(day.atTime(LocalTime.parse(text,clockFormat)).toString(),area.zoneId)
        val start=moment(parts[1])
        val end=parts[2].takeIf(String::isNotBlank)?.let(::moment)
        return start to end?.takeIf {it.value>start.value}
    }

    fun events(page:Document,url:String,at:Long,area:LocalArea):List<LocalEvent> {
        val cards=page.select(".lc-event--upcoming article.event-card.node--type-lc-event")
        if(cards.isEmpty())return emptyList()
        val locations=branches(page)
        val root=url.toHttpUrlOrNull() ?: return emptyList()
        return cards.take(60).mapNotNull {card->
            val link=card.selectFirst("a.lc-event__link[href][aria-label]") ?: return@mapNotNull null
            val href=LocalDiscoveryIdentity.url(link.absUrl("href"),url) ?: return@mapNotNull null
            val path=href.toHttpUrlOrNull()?.takeIf {it.host==root.host&&it.port==root.port&&it.scheme==root.scheme&&
                (it.encodedPath.startsWith("/event/")||sessionPath.matches(it.encodedPath))} ?: return@mapNotNull null
            val title=link.text().trim().take(400)
            val branch=card.field(".lc-event__branch")
            val room=card.field(".lc-event__room")
            val program=card.field(".lc-event__program-types")
            val location=locations[LocalDiscoveryIdentity.name(branch)] ?: return@mapNotNull null
            if(title.isBlank()||remote.containsMatchIn("$title $branch $room $program"))return@mapNotNull null
            val literal=date.findAll(link.attr("aria-label").take(1200)).singleOrNull()?.groupValues?.get(1) ?: return@mapNotNull null
            val display=card.selectFirst(".lc-event-info-item--time")?.text()?.take(72) ?: return@mapNotNull null
            val (start,end)=runCatching {times(LocalDate.parse(literal,dayFormat),display,area)}.getOrNull() ?: return@mapNotNull null
            val age=card.field(".lc-event__age-groups")
            val description=card.selectFirst(".field--name-body")?.text().orEmpty().take(4000)
            // A holiday closure or a room reservation uses the same card
            // template. Only event nodes qualify, and a waitlist is not a seat.
            val requirement=card.field(".lc-event__registration-icon")
            val registration=when(card.field(".lc-registration-label").lowercase()) {
                "closed" -> "Registration closed"
                "waitlist" -> "Registration waitlist"
                else -> requirement.takeIf {it.equals("Registration Required",true)}.orEmpty()
            }
            val details=listOf(registration,program,description).filter(String::isNotBlank).distinct().joinToString("\n")
            val venue=listOf(branch,room).filter(String::isNotBlank).distinct().joinToString(" · ")
            val status=if(cancelled.containsMatchIn(title)||card.hasClass("cancelled")||card.hasClass("canceled")||card.selectFirst(".lc-event__key--cancelled")!=null)"cancelled"else "scheduled"
            val key="library:"+path.host+path.encodedPath
            val fields=mapOf("title" to title,"start" to "$literal $display","venue" to venue,"address" to location.address,
                "age" to age,"description" to details,"status" to status.takeIf {it=="cancelled"}.orEmpty())
            LocalEvent("event:"+LocalDiscoveryIdentity.hash(key),title,start,end,details,venue,location.address,location.city,
                urls=listOf(href),age=age,status=status,sourceIds=listOf(key),checkedAt=at,
                evidence=fields.filterValues(String::isNotBlank).map {(k,v)->LocalDiscoveryIdentity.evidence(k,v,url,at,LocalEvidenceKind.CALENDAR)})
        }.distinctBy {it.id}
    }
}
