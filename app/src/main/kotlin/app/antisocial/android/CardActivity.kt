/* anti social, GPL-3.0-or-later. A small, truthful status in existing card chrome. */
package app.antisocial.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.antisocial.core.*

internal fun postWorkKey(post:Post)="post:"+post.identityKey
internal fun businessWorkKey(id:String)="business:$id"
internal fun eventWorkKey(id:String)="event:$id"
internal fun mediaWorkKey(url:String)="media:$url"
internal fun localSourceWorkKeys(url:String)=listOfNotNull(LocalDiscoveryIdentity.url(url)?.let {"local-source:$it"})
internal fun businessWorkKeys(value:LocalBusiness):Set<String> = buildSet {
    add(businessWorkKey(value.id));value.sourceIds.forEach {add(businessWorkKey(it))}
    (value.websites+value.socials+value.evidence.map {it.sourceUrl}).forEach {addAll(localSourceWorkKeys(it))}
}
internal fun eventWorkKeys(value:LocalEvent):Set<String> = buildSet {
    add(eventWorkKey(value.id));(value.urls+value.evidence.map {it.sourceUrl}).forEach {addAll(localSourceWorkKeys(it))}
}

private enum class CardPhase(val caption: String, val working: Boolean = false) {
    READY("Ready"), UPDATING("Updating…", true), SEARCHING("Searching…", true),
    AVAILABLE("New details"), PAUSED("Paused")
}

@Composable internal fun CardActivity(work:CardWork,keys:Set<String>,tag:String,compact:Boolean=false,discoveryPending:Boolean=false,onShowUpdate:(()->Unit)?=null,comparisonPause:VideoComparisonPause?=null,local:Boolean=false) {
    // A reused slot must not render the previous owner's tasks, even for one frame.
    val tasks=key(work,keys) {
        val flow=remember {work.activity(keys)}
        flow.collectAsStateWithLifecycle(remember {work.active.value.filter {task->keys.any {it in task.keys}}.map {it.label}.distinct().sorted()}).value
    }
    var details by remember(tag){mutableStateOf(false)}
    var inspectedPause by remember(tag){mutableStateOf<VideoComparisonPause?>(null)}
    val dialogPause=comparisonPause ?: inspectedPause
    val busy=tasks.isNotEmpty()
    val updateReady=onShowUpdate!=null
    val phase=when {
        updateReady -> CardPhase.AVAILABLE
        busy -> CardPhase.UPDATING
        discoveryPending -> CardPhase.SEARCHING
        comparisonPause!=null -> CardPhase.PAUSED
        else -> CardPhase.READY
    }
    val label=if(phase==CardPhase.PAUSED)comparisonPause?.shortLabel ?: phase.caption else phase.caption
    // Changing the set of editions needn't restart an animation on the same
    // card. Changing owners or revealing an actionable state must be immediate.
    key(work,tag,updateReady,phase==CardPhase.PAUSED) {
        // Local cards share a terminal transition with the results header.
        val shown=if(local && !phase.working) phase else settledStatus(phase, if (busy) 140L else 450L)
        // A fixed footprint avoids changing card geometry when status changes.
        Row(Modifier.width(88.dp).heightIn(min=if(compact)22.dp else 44.dp).testTag("Card activity $tag")
            .background(when {
                updateReady -> MaterialTheme.colorScheme.secondaryContainer
                local -> androidx.compose.ui.graphics.Color.Transparent
                else -> MaterialTheme.colorScheme.surfaceVariant
            }, CircleShape)
            .semantics {stateDescription=if(updateReady)"New details ready"else label.removeSuffix("…")}
            .clickable(role=Role.Button,onClickLabel=if(updateReady)"Review captured details"else "Inspect card activity"){inspectedPause=comparisonPause;details=true},
            horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
            // Only the parent announces state. Never announce two labels mid-roll.
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}.padding(start=8.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp, if(local) Alignment.End else Alignment.Start)) {
                when {
                    updateReady -> Icon(Icons.Rounded.ExpandMore,null,Modifier.size(14.dp),tint=MaterialTheme.colorScheme.primary)
                    shown==CardPhase.PAUSED ->
                        Icon(Icons.Rounded.Pause,null,Modifier.size(14.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> ReaderActivityMark(shown.working,Modifier.size(14.dp))
                }
                ReaderStatusLabel(if(shown==CardPhase.PAUSED)label else shown.caption) {
                    Text(it,fontSize=11.sp,lineHeight=14.sp,color=if(updateReady)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                }
            }
        }
    }
    if(details)AlertDialog(onDismissRequest={details=false},title={Text(if(busy)"Adding details"else if(updateReady)"New details ready"else if(discoveryPending)"Searching public sources"else if(dialogPause!=null)"Video comparison paused"else "Ready to read")},
        text={Text((if(busy)"Working on: "+tasks.joinToString(", ")+". You can keep reading or move on."+(if(updateReady)" More captured text or media is already ready to show."else "")
            else if(updateReady)"More captured text or media is ready for this post. Its displayed version stays in place while you read. Show details to update this card here."
            else if(discoveryPending)"Other source searches are still running. No update is running for this card right now; useful details can arrive as those searches finish. You can keep reading or move on."
            else if(dialogPause!=null)"At the last check: "+dialogPause.explanation+" No comparison requests are running. You can keep reading; it will resume while this card is in view when the resource policy permits it."
            else "No background updates are running for this card. You can read it and move on. A later refresh may find new information.")
                +(if(dialogPause!=null&&(busy||updateReady||discoveryPending))"\n\nAt the last check: "+dialogPause.explanation else ""))},
        confirmButton={TextButton(onClick={details=false;onShowUpdate?.invoke()}){Text(if(updateReady)"Show details"else "Done")}},
        dismissButton={if(updateReady)TextButton(onClick={details=false}){Text("Later")}})
}

/** Only derive ownership keys; this does not schedule more work. */
@Composable internal fun PostActivity(repo:Repository,posts:List<Post>,links:List<String>,onShowUpdate:(()->Unit)?=null,comparisonPause:VideoComparisonPause?=null) {
    val keys=remember(repo,posts,links){buildSet {
        links.mapNotNull(PublicSourceRecords::paper).forEach {add("source:"+it.key)}
        posts.forEach {post->
            add(postWorkKey(post))
            post.media.forEach {add(mediaWorkKey(it.url));it.preview?.let {u->add(mediaWorkKey(u))}}
            post.avatar?.let {add(mediaWorkKey(it))}
            val hasMentions='@' in post.body||'@' in post.title||"u/" in post.body||"u/" in post.title
            val text=if(hasMentions)PostPresentation.content(post)else ""
            val mentions=(if('@' in text||"u/" in text)MentionNames.find(text,post.platform,post.canonicalUrl,repo.routes,post.links.orEmpty())else emptyList())+
                MentionNames.label(post.author,post.platform,post.canonicalUrl,repo.routes,post.links.orEmpty())
            mentions.forEach {add("mention:"+it.key.id)}
        }
    }}
    CardActivity(repo.cardWork,keys,posts.first().identityKey,compact=true,onShowUpdate=onShowUpdate,comparisonPause=comparisonPause)
}
