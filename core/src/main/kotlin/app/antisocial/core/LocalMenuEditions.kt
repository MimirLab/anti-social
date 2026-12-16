/* anti social, GPL-3.0-or-later. One restaurant at a time, with no additional retrieval. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.Normalizer
import java.util.Locale

/** Comparison keys never replace published spelling, prices, document text or link targets. */
object LocalMenuEditions {
    private val spaces=Regex("[\\s\\p{Z}]+")
    private fun clean(s:String)=if(s.isEmpty())s else Normalizer.normalize(s,Normalizer.Form.NFC)
        .lowercase(Locale.ROOT).replace(spaces," ").trim()
    private fun amount(s:String):String {
        val decimal=s.replace(',','.')
        return if('.' in decimal)decimal.trimEnd('0').trimEnd('.')else decimal
    }
    private fun labels(values:List<String>)=values.map(::clean).distinct().sorted()
    private val priceOrder=compareBy<LocalMenuPrice>({it.label},{it.currency},{it.amount})
    private fun price(p:LocalMenuPrice)=p.copy(amount=amount(p.amount),label=clean(p.label))
    private fun key(item:LocalMenuItem)=item.copy(name=clean(item.name),section=clean(item.section),
        description=clean(item.description),prices=item.prices.map(::price).distinct().sortedWith(priceOrder),
        dietary=labels(item.dietary),allergens=labels(item.allergens),options=labels(item.options))

    // A "popular" shelf often repeats dishes from the actual sections. A
    // regular section (e.g. lunch vs dinner) is part of the dish identity.
    private val featured=setOf("popular","popular items","most popular","featured","featured items","menu highlights","best sellers")
    private fun covers(full:LocalMenuItem,part:LocalMenuItem):Boolean =
        (part.section.isBlank()||part.section in featured||part.section==full.section)&&
        (part.description.isBlank()||part.description==full.description)&&
        (part.availability.isBlank()||part.availability==full.availability)&&
        full.prices.containsAll(part.prices)&&full.dietary.containsAll(part.dietary)&&
        full.allergens.containsAll(part.allergens)&&full.options.containsAll(part.options)

    private val generic=setOf("menu","menus","published menu","menu highlights","main menu","full menu","our menu",
        "food menu","online menu","order online","view menu","restaurant menu","all items")
    private val meal=Regex("(?:^|[ /_.-])(breakfast|brunch|lunch|dinner|drinks|desserts?|kids|happy[ _-]hour)(?:$|[ /_.-])")
    /** Keep meaningful edition names, including meal names on otherwise untitled documents. */
    fun title(menu:LocalMenu):String {
        val title=menu.title.trim()
        val normalized=clean(title)
        if(normalized !in generic&&normalized!=clean(menu.channel))return title
        return mealLabel(menu.sourceUrl)
    }
    fun mealLabel(url:String):String {
        val path=url.toHttpUrlOrNull()?.encodedPath.orEmpty()
        return meal.find(path.lowercase(Locale.ROOT))?.groupValues?.get(1)?.replace('-',' ')?.replace('_',' ')
            ?.replaceFirstChar {it.titlecase(Locale.ROOT)}.orEmpty()
    }

    // Some hosts label every page "Menu" and distinguish the service
    // only in the published link. Keep it as a comparison hint.
    private val services=setOf("channel","fulfillment","ordertype","order_type","service")
    private val branches=setOf("lid","location","location_id","locationid","store_id","storeid","branch","restaurant_uid")
    fun serviceLabel(url:String):String {
        val u=url.toHttpUrlOrNull() ?: return ""
        val fields=u.queryParameterNames.filter {it.lowercase(Locale.ROOT) in services}
        val hints=u.encodedPath+" "+fields.joinToString(" "){u.queryParameter(it).orEmpty()}
        return LocalMenus.channel(hints.replace('_',' ')).takeUnless {it=="Published menu"}.orEmpty()
    }
    private fun branchKey(url:String):Pair<String,Map<String,List<String>>>? {
        val u=url.toHttpUrlOrNull() ?: return null
        val fields=u.queryParameterNames.filter {it.lowercase(Locale.ROOT) in branches}
        return if(fields.isEmpty())null else u.host to fields.associateWith {u.queryParameterValues(it).filterNotNull()}
    }

    private class Edition(raw:LocalMenu) {
        private val rows=linkedMapOf<LocalMenuItem,LocalMenuItem>()
        val menu:LocalMenu
        val byName by lazy(LazyThreadSafetyMode.NONE){rows.keys.groupBy {it.name}}
        val document by lazy(LazyThreadSafetyMode.NONE){raw.text.lineSequence().map(::clean).filter(String::isNotBlank).toList()}
        val label=clean(title(raw)).removeSuffix(" menu")
        val service by lazy(LazyThreadSafetyMode.NONE){if(raw.channel=="Published menu")serviceLabel(raw.sourceUrl)else raw.channel}
        val branch by lazy(LazyThreadSafetyMode.NONE){branchKey(raw.sourceUrl)}
        val highlights=clean(raw.title)=="menu highlights"
        val extra=mutableListOf<String>()
        init {
            for(item in raw.items.take(LocalMenus.MAX_ITEMS+1)) {
                val normalized=key(item)
                rows.putIfAbsent(normalized,item.copy(prices=item.prices.distinctBy(::price)))
            }
            if(rows.keys.any {it.section in featured}) {
                val regular=rows.keys.filterNot {it.section in featured}.groupBy {it.name}
                rows.keys.removeAll {row->row.section in featured&&regular[row.name].orEmpty().any {covers(it,row)}}
            }
            menu=raw.copy(items=rows.values.toList(),partial=raw.partial||raw.items.size>LocalMenus.MAX_ITEMS)
        }

        /** Compare every excerpt with a single complete witness. Shared
         * bestsellers cannot transitively connect two unrelated menus. */
        fun includes(other:Edition):Boolean {
            if(menu.channel!=other.menu.channel||menu.location!=other.menu.location)return false
            if(label!=other.label&&!(other.highlights&&other.label.isEmpty()))return false
            if(rows.size<other.rows.size||document!=other.document||service!=other.service)return false
            if(branch!=other.branch)return false
            if(rows.keys.containsAll(other.rows.keys)&&rows.size==other.rows.size)return true
            if(!other.menu.partial&&!other.highlights)return false
            return other.rows.keys.all {part->part in rows||byName[part.name].orEmpty().any {covers(it,part)}}
        }

        fun result(primaryUrls:Set<String>):LocalMenu {
            if(extra.isEmpty()&&menu.otherSources.isNullOrEmpty())return menu
            var remaining=8192
            val urls=mutableListOf<String>()
            val seen=primaryUrls.toMutableSet()
            for(url in extra+menu.otherSources.orEmpty()) {
                if(url.length>remaining||LocalDiscoveryIdentity.url(url)==null||!seen.add(linkKey(url)))continue
                urls+=url
                remaining-=url.length
                if(urls.size==6)break
            }
            return menu.copy(otherSources=urls.ifEmpty {null})
        }
    }

    /** Also used on older saved copies, without writing back to the Library. */
    fun collect(values:List<LocalMenu>):List<LocalMenu> {
        if(values.isEmpty())return emptyList()
        val retained=mutableListOf<Edition>()
        val order=compareBy<Edition>{it.menu.items.isEmpty()}.thenBy {it.highlights}
            .thenBy {it.menu.partial}.thenBy {LocalYelp.alias(it.menu.sourceUrl)!=null}.thenByDescending {it.menu.checkedAt}
        val candidates=values.sortedWith(compareBy<LocalMenu> {it.title=="Menu highlights"}
            .thenBy {it.partial}.thenBy {LocalYelp.alias(it.sourceUrl)!=null}.thenByDescending {it.items.size}.thenByDescending {it.checkedAt})
        for(raw in candidates) {
            val edition=Edition(raw)
            val full=retained.firstOrNull {it.includes(edition)}
            if(full==null) {
                retained+=edition
                retained.sortWith(order)
                // Large structured pages must not trigger all-pairs comparisons.
                if(retained.size>4)retained.removeAt(4)
            }else {
                full.extra+=raw.sourceUrl
                full.extra+=raw.otherSources.orEmpty()
            }
        }
        val primaryUrls=retained.map {linkKey(it.menu.sourceUrl)}.toSet()
        return retained.map {it.result(primaryUrls)}
    }

    /** A display/routing key only. Keep tenant, branch, time and order
     * parameters. Never issue a request to a rewritten comparison key. */
    fun linkKey(url:String):String {
        val u=LocalDiscoveryIdentity.url(url)?.toHttpUrlOrNull() ?: return url
        val b=u.newBuilder().fragment(null)
        for(name in u.queryParameterNames) {
            if(name.startsWith("utm_",true)||name.lowercase(Locale.ROOT) in setOf("gclid","fbclid","msclkid"))
                b.removeAllQueryParameters(name)
        }
        val plain=b.build()
        return if(plain.query==null)LocalMenuRouting.request(plain.toString())else plain.toString()
    }
}
