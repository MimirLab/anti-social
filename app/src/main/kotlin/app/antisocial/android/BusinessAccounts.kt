/* anti social, GPL-3.0-or-later. Business destinations use the native reader. */
package app.antisocial.android

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.antisocial.core.*
import app.antisocial.core.Target
import kotlinx.coroutines.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class BusinessAccount(val target:Target,val readable:Boolean)

// Check results may arrive in any order. Never move a row under a finger
// when the same link changes from listed to readable.
internal fun businessAccounts(routes:DarwinRoutes,readable:List<String>,listed:List<String>):List<BusinessAccount> {
    fun links(urls:List<String>,available:Boolean)=urls.take(24).mapNotNull {url->
        val target=routes.recognize(url) ?: return@mapNotNull null
        val video=target.platform==Platform.YOUTUBE && AccountLinkage.validIdentity(target)
        if(video || LocalBusinessSocial.declaredProfile(target)) BusinessAccount(target,available && !video) else null
    }
    return (links(readable,true)+links(listed,false))
        .distinctBy {AccountLinkage.key(it.target,routes)}
        .sortedWith(compareBy<BusinessAccount> {it.target.platform.label}.thenBy {it.target.canonicalUrl})
}

private fun accountLabel(target:Target):String {
    val id=IdentityDisplay.controls(target.identity.trim('/'))
    return when(target.platform) {
        Platform.MASTODON,Platform.MISSKEY,Platform.PIXELFED,Platform.LEMMY,Platform.TUMBLR->
            IdentityDisplay.destination(target.canonicalUrl).removePrefix("https://").trimEnd('/')
        Platform.BLUESKY->"@"+id.removePrefix("profile/")
        Platform.YOUTUBE->id.removePrefix("user/").removePrefix("c/").removePrefix("channel/")
        Platform.LINKEDIN->id.substringAfter('/')
        Platform.FACEBOOK->id.removePrefix("people/").substringBefore('/').let {if(it.all(Char::isDigit))"Page $it" else it}
        Platform.REDDIT->id
        else->"@"+id.removePrefix("@")
    }
}

@Composable private fun AccountMark(platform:Platform,description:String) {
    val color=when(platform) {
        Platform.TIKTOK,Platform.THREADS,Platform.X->Color(0xFF131418)
        Platform.YOUTUBE->Color(0xFFE81933)
        Platform.SNAPCHAT->Color(0xFFFFE800)
        else->Color(platform.accent)
    }
    val background=if(platform==Platform.INSTAGRAM)Brush.linearGradient(listOf(Color(0xFF7439CF),Color(0xFFE22972),Color(0xFFFF902E)))
        else Brush.linearGradient(listOf(color,color))
    Box(Modifier.size(37.dp).background(background,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center) {
        Icon(painterResource(platformIcon(platform)),description,Modifier.size(22.dp),
            tint=if(platform in setOf(Platform.SNAPCHAT,Platform.IFUNNY,Platform.GAB,Platform.TUMBLR))Color.Black else Color.White)
    }
}

@Composable internal fun BusinessAccounts(accounts:List<BusinessAccount>,open:(Target)->Unit) {
    val context=LocalContext.current
    val colors=MaterialTheme.colorScheme
    var copied by remember {mutableStateOf<String?>(null)}
    LaunchedEffect(copied) {if(copied!=null){delay(1500);copied=null}}
    DetailGroup("Social updates") {
        Text("Check recent posts for changes to hours or closures.",
            Modifier.padding(start=16.dp,end=16.dp,bottom=8.dp),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        accounts.forEachIndexed {index,account->
            val target=account.target
            val label=target.platform.label
            val action=when {
                target.platform==Platform.YOUTUBE->"View YouTube videos"
                account.readable->"Open $label account"
                else->"Try $label account"
            }
            key(target.canonicalUrl) {
                if(index>0)HorizontalDivider(Modifier.padding(start=65.dp,end=14.dp),color=colors.outlineVariant.copy(alpha=.5f))
                Row(Modifier.fillMaxWidth().padding(end=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).testTag("Business account ${target.canonicalUrl}")
                        .clickable(role=Role.Button,onClickLabel=action){open(target)}
                        .heightIn(min=62.dp).padding(start=15.dp,end=8.dp,top=7.dp,bottom=7.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        AccountMark(target.platform,action)
                        Column(Modifier.weight(1f)) {
                            Text(label,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold)
                            Text(accountLabel(target),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant,
                                maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.ChevronRight,null,Modifier.size(20.dp),tint=colors.primary)
                    }
                    VerticalDivider(Modifier.height(21.dp),color=colors.outlineVariant)
                    val done=copied==target.canonicalUrl
                    IconButton(onClick={
                        ReaderClipboard.copy(context,"$label link",target.canonicalUrl)
                        copied=target.canonicalUrl
                    },modifier=Modifier.semantics {if(done)stateDescription="Copied"}) {
                        Crossfade(done,label="Link copied") {saved->
                            Icon(if(saved)Icons.Rounded.Check else Icons.Rounded.ContentCopy,"Copy $label link",
                                Modifier.size(17.dp),tint=if(saved)colors.primary else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun ShowBusinessPosts(onClick:()->Unit) {
    IconButton(onClick=onClick){Icon(Icons.Rounded.ViewList,"Show posts with captions")}
}

// A channel link is a picker for individual linked videos, never a new
// subscription, platform tab or automatic background channel request.
internal suspend fun businessVideos(repo:Repository,channel:Target):List<Post> {
    require(channel.platform==Platform.YOUTUBE&&AccountLinkage.validIdentity(channel))
    repo.awaitConnection()
    val page=repo.pool.load(channel,originalFallback=repo.prefs.originalFallback,requestedCapability=Capability.TIMELINE)
    return businessVideoPosts(page.posts)
}

internal fun businessVideoPosts(posts:List<Post>)=posts.filter {it.platform==Platform.YOUTUBE&&!it.preview&&YouTubeUrls.videoId(it.canonicalUrl)!=null}
        .distinctBy {YouTubeUrls.videoId(it.canonicalUrl)}.sortedByDescending {it.publishedAt}.take(10)

@Composable internal fun BusinessVideos(channel:Target,repo:Repository,onDismiss:()->Unit,onOpen:(String)->Unit,
    load:suspend (Target)->List<Post> = {businessVideos(repo,it)}) {
    var attempt by remember(channel) {mutableIntStateOf(0)}
    var videos by remember(channel,attempt) {mutableStateOf<List<Post>?>(null)}
    LaunchedEffect(channel,attempt) {
        videos=try {withTimeout(20_000){load(channel)}}
        catch(e:TimeoutCancellationException){currentCoroutineContext().ensureActive();emptyList()}
        catch(e:CancellationException){throw e}
        catch(_:Exception){emptyList()}
    }
    LocalDetailSheet(onDismiss,activity={PlatformMark(Platform.YOUTUBE,24.dp);Text("Recent videos",Modifier.padding(start=8.dp),
        style=MaterialTheme.typography.titleMedium)},closeLabel="Back to business") {
        val rows=videos
        LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            item {Text(accountLabel(channel),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            when {
                rows==null->item {ReaderWait("Checking for videos","Looking for public uploads.",onStop=onDismiss)}
                rows.isEmpty()->item {DetailGroup("No videos available") {
                    Text("The public sources didn’t return any videos for this channel.",Modifier.padding(horizontal=16.dp))
                    TextButton(onClick={attempt++},modifier=Modifier.padding(start=8.dp)){Text("Try again")}
                }}
                else->items(rows,key={it.identityKey}) {video->
                    val date=video.publishedAt?.let {DateTimeFormatter.ofPattern("MMM d, uuuu").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(it))}
                    DetailGroup {
                        DetailRow(Icons.Rounded.PlayArrow,date ?: "YouTube video",video.title.ifBlank {video.body.take(160)}.ifBlank {"Play video"},
                            onClick={onOpen(YouTubeUrls.canonical(requireNotNull(YouTubeUrls.videoId(video.canonicalUrl))))})
                    }
                }
            }
        }
    }
}
