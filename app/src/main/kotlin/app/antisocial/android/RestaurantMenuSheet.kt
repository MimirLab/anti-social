/* AntiSocial, GPL-3.0-or-later. Native menus; no ordering widget or browser execution. */
package app.antisocial.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.antisocial.core.*
import java.time.Instant
import java.time.ZoneId

private fun editionLabels(menus:List<LocalMenu>):List<String> {
    val base=menus.map {m->
        val title=LocalMenuEditions.title(m)
        when {
            m.channel=="Published menu"->listOf(title,LocalMenuEditions.serviceLabel(m.sourceUrl))
                .filter(String::isNotEmpty).distinct().joinToString(" · ").ifBlank {if(m.title=="Menu highlights")"Highlights"else "Menu"}
            title.isNotEmpty()->"${m.channel} · $title"
            m.title.equals("Menu",true)->"${m.channel} · Menu"
            else->m.channel
        }
    }
    val names=base.mapIndexed {i,name->
        val url=menus[i].sourceUrl
        if(base.count {it==name}==1)name else "$name · "+(LocalMenuRouting.provider(url) ?: IdentityDisplay.domain(url).removePrefix("www."))
    }
    return names.mapIndexed {i,name->if(names.count {it==name}==1)name else "$name · ${names.take(i+1).count {it==name}}"}
}

private data class MenuLink(val url:String,val label:String,val host:String,val pdf:Boolean,val kind:String)
private fun menuLinks(urls:List<String>):List<MenuLink> {
    val links=urls.distinctBy(LocalMenuEditions::linkKey).mapIndexed {i,url->
        val pdf=url.substringBefore('?').endsWith(".pdf",true)
        val host=IdentityDisplay.domain(url).removePrefix("www.")
        val meal=LocalMenuEditions.mealLabel(url)
        val service=LocalMenuEditions.serviceLabel(url)
        val kind=listOf(meal,service).filter(String::isNotEmpty).joinToString(" · ")
        val label=when {
            kind.isNotBlank()->"$kind menu"
            pdf->"Menu document ${i+1}"
            else->LocalMenuRouting.provider(url)?.let {"$it menu"} ?: "View menu"
        }
        MenuLink(url,label,host,pdf,kind)
    }
    return links.mapIndexed {i,link->
        if(links.count {it.host==link.host&&it.label==link.label}==1)link
        else link.copy(label=link.label+" · "+links.take(i+1).count {it.host==link.host&&it.label==link.label})
    }
}

@Composable private fun MenuLinks(links:List<MenuLink>,onRead:(String)->Unit) {
    DetailGroup {
        links.forEachIndexed {index,link->
            if(index!=0)HorizontalDivider(Modifier.padding(horizontal=15.dp))
            DetailRow(if(link.pdf)Icons.Rounded.PictureAsPdf else Icons.Rounded.RestaurantMenu,
                link.host+(if(link.pdf)" · PDF"else ""),link.label,onClick={onRead(link.url)})
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun RestaurantMenuSheet(business:LocalBusiness,loading:Boolean,onRefresh:(()->Unit)?,onDismiss:()->Unit,onRead:(String)->Unit,onPhotos:(()->Unit)?=null) {
    val menus=remember(business.menus){LocalMenuEditions.collect(business.menus.orEmpty())}
    val labels=remember(menus){editionLabels(menus)}
    var chosen by remember(business.id){mutableStateOf<LocalMenu?>(null)}
    val menu=chosen?.let {selected->menus.firstOrNull {it==selected} ?: menus.firstOrNull {
        it.channel==selected.channel&&it.location==selected.location&&
            (it.sourceUrl==selected.sourceUrl&&it.title==selected.title||selected.sourceUrl in it.otherSources.orEmpty())
    }} ?: menus.firstOrNull()
    var query by remember(business.id){mutableStateOf("")}
    var otherMenus by remember(business.id){mutableStateOf(false)}
    val offered=remember(business,menus){
        val displayed=menus.flatMap {listOf(it.sourceUrl)+it.otherSources.orEmpty()}.map(LocalMenuEditions::linkKey).toSet()
        menuLinks(LocalMenuRouting.offered(business).map {it.url}.filterNot {LocalMenuEditions.linkKey(it) in displayed})
    }
    // A link alone tells us nothing about dish equivalence. Lead with the
    // best offered link per meal or service and leave the others available.
    val leading=remember(offered){offered.distinctBy {it.kind}.take(4)}
    val copies=remember(menu){menu?.let {m->menuLinks(m.otherSources.orEmpty().filterNot {
        LocalMenuEditions.linkKey(it)==LocalMenuEditions.linkKey(m.sourceUrl)
    })}.orEmpty()}
    val filter=remember(query){query.takeIf(String::isNotBlank)?.let(LocalDiscoveryFilter::prepare)}
    val dishes=remember(menu,filter){menu?.items.orEmpty().filter {filter==null||filter.matches(it.name+" "+it.section+" "+it.description)}}
    LocalDetailSheet(onDismiss) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("Restaurant menu"),contentPadding=PaddingValues(start=24.dp,end=24.dp,bottom=32.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            item {Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(business.name,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
                Text("Menu",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                if(business.address.isNotBlank())Text(business.address,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }}
            if(onPhotos!=null)item {
                FilledTonalButton(onClick=onPhotos,modifier=Modifier.testTag("Menu photos")) {
                    Icon(Icons.Rounded.PhotoLibrary,null,Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Menu photos")
                }
            }
            if(loading)item {ReaderWorking("Reading the published menu…")}
            if(menus.size>1)item {
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    menus.forEachIndexed {i,m->FilterChip(selected=m==menu,onClick={chosen=m},
                        label={Text(labels[i])},shape=RoundedCornerShape(14.dp))}
                }
            }
            if(menu!=null) {
                item {Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    val count=menu.items.size
                    val date=Instant.ofEpochMilli(menu.checkedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    if(menus.size==1&&labels.single()!="Menu")Text(labels.single(),style=MaterialTheme.typography.titleSmall)
                    Text(listOfNotNull(when(count){0->null;1->"1 dish";else->"$count dishes"},
                        "Checked $date",if(LocalYelp.alias(menu.sourceUrl)!=null)"Yelp"else null,if(menu.partial)"Published excerpt"else null).joinToString(" · "),
                        style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(menu.location=="Location prices unconfirmed")Text(menu.location,style=MaterialTheme.typography.bodySmall)
                }}
                if(menu.items.isNotEmpty())item {OutlinedTextField(query,{query=it.take(120)},singleLine=true,label={Text("Find a dish")},
                    leadingIcon={Icon(Icons.Rounded.Search,null)},shape=RoundedCornerShape(18.dp),
                    modifier=Modifier.fillMaxWidth().testTag("Find menu dish"))}
                dishes.forEachIndexed {index,dish->
                    if(dish.section.isNotBlank()&&(index==0||dishes[index-1].section!=dish.section))item {Text(dish.section,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(top=10.dp))}
                    item {
                        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                                Text(dish.name,style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
                                if(dish.prices.isNotEmpty())Text(dish.prices.joinToString("\n"){price->listOf(price.label,price.currency,price.amount).filter(String::isNotBlank).joinToString(" ")},style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold)
                            }
                            if(dish.description.isNotBlank())Text(dish.description,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            val details=listOf(dish.availability.takeIf {it=="Unavailable"}.orEmpty(),dish.dietary.joinToString(" · "),dish.allergens.takeIf {it.isNotEmpty()}?.joinToString(", ",prefix="Listed allergens: ").orEmpty(),dish.options.joinToString(" · ")).filter(String::isNotBlank)
                            if(details.isNotEmpty())Text(details.joinToString("\n"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(Modifier.padding(top=14.dp),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))
                    }
                }
                if(query.isNotBlank()&&dishes.isEmpty())item {Text("No matching dishes in this published menu.",style=MaterialTheme.typography.bodyMedium)}
                if(menu.text.isNotBlank())item {Text(menu.text,style=MaterialTheme.typography.bodyMedium)}
                item {
                    Column {
                        TextButton(onClick={onRead(menu.sourceUrl)}){Text("Original menu")}
                        if(copies.isNotEmpty()||offered.isNotEmpty()) {
                            TextButton(onClick={otherMenus=!otherMenus}) {
                                Icon(if(otherMenus)Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null)
                                Text(if(otherMenus)"Hide other menus"else if(offered.isEmpty())"Other sources (${copies.size})"else "Other published menus")
                            }
                        }
                    }
                }
                if(otherMenus&&offered.isNotEmpty())item {MenuLinks(offered,onRead)}
                if(otherMenus&&copies.isNotEmpty())item {MenuLinks(copies,onRead)}
            }else if(offered.isNotEmpty()) {
                item {MenuLinks(leading,onRead)}
                if(leading.size<offered.size) {
                    item {TextButton(onClick={otherMenus=!otherMenus}) {
                        Icon(if(otherMenus)Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null)
                        Text(if(otherMenus)"Hide other menus"else "Other published menus")
                    }}
                    if(otherMenus)item {MenuLinks(offered-leading.toSet(),onRead)}
                }
            }else if(!loading&&onPhotos==null)item {Text("A readable menu has not been found yet.",style=MaterialTheme.typography.bodyMedium)}
            item {Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(onClick=onDismiss){Text("Back to business")}
                if(onRefresh!=null)TextButton(onClick=onRefresh,enabled=!loading){Text("Refresh menu")}
            }}
        }
    }
}
