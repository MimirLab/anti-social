/* anti social, GPL-3.0-or-later. The gallery opens only on a deliberate tap. */
package app.antisocial.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.antisocial.core.*

@Composable internal fun YelpGallery(
    name:String,listing:LocalYelpListing?,initialTab:String,repo:Repository,
    loading:Boolean,onRetry:(()->Unit)?,onDismiss:()->Unit
) {
    val photos=listing?.photos.orEmpty()
    var selected by remember {mutableStateOf(initialTab)}
    val tabs=remember(photos){listOf("all","outside","menu").filter {it=="all"||photos.any {p->p.category==it}}}
    val tab=selected.takeIf {it in tabs} ?: "all"
    val visible=remember(tab,photos){if(tab=="all")photos else photos.filter {it.category==tab}}
    // Keep the current pager stable if new photos arrive during zoom.
    var viewer by remember {mutableStateOf<Pair<List<LocalYelpPhoto>,Int>?>(null)}
    LocalDetailSheet(onDismiss,tag="Yelp gallery",closeLabel=if(initialTab=="menu")"Back to menu" else "Back to business") {
        Column(Modifier.padding(horizontal=18.dp)) {
            Text(name,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,
                maxLines=2,overflow=TextOverflow.Ellipsis)
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(if(photos.isEmpty())"Yelp photos" else "Photos from Yelp",
                    style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                if(loading)ReaderDots()
            }
            if(photos.isEmpty()) {
                Spacer(Modifier.height(20.dp))
                if(loading)Text("Looking for photos of this location…",Modifier.testTag("Finding business photos"))
                else {
                    Text("Couldn’t load matching photos for this location.",Modifier.testTag("Business photos unavailable"))
                    if(onRetry!=null)TextButton(onClick=onRetry){Text("Try again")}
                }
            }
            if(tabs.size>1) FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                for(option in tabs) FilterChip(selected=tab==option,onClick={selected=option},
                    label={Text(when(option){"outside"->"Outside";"menu"->"Menu";else->"All"})})
            }
        }
        key(tab) {
            LazyVerticalGrid(GridCells.Adaptive(136.dp),modifier=Modifier.weight(1f).fillMaxWidth(),
                contentPadding=PaddingValues(16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                itemsIndexed(visible,key={_,p->p.url}) {index,p->
                    val label=p.caption.ifBlank {when(p.category){"menu"->"Menu photo";"outside"->"Outside";else->"Photo"}}
                    Column(Modifier.clip(RoundedCornerShape(15.dp)).testTag("Yelp photo $index")
                        .clickable(role=Role.Button,onClickLabel="View photo"){viewer=visible to index}) {
                        RemoteImage(p.thumbnail,p.source,repo,Modifier.fillMaxWidth().aspectRatio(1f)
                            .clip(RoundedCornerShape(15.dp)),label,maxEdge=360)
                        val caption=listOf(p.date,p.caption).filter(String::isNotBlank).joinToString(" · ")
                        if(caption.isNotEmpty())Text(repo.publicText(caption),Modifier.padding(start=4.dp,top=4.dp),
                            maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if(listing!=null)viewer?.let {(snapshot,start)->
        val media=remember(snapshot) { snapshot.map {p->
            Media(p.url,description=listOf(p.caption,p.date,p.credit,"Yelp").filter(String::isNotBlank).joinToString(" · "))
        }}
        MediaViewer(media,start,listing.url,repo,sources=snapshot.associate {it.url to it.source},onClose={viewer=null})
    }
}
