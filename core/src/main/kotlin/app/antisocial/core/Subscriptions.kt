package app.antisocial.core

import org.jsoup.Jsoup
import java.net.URI
import java.text.Normalizer
import java.util.Locale
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class Subscription(val id: String,val name: String,val accounts: List<Follow>)
data class AccountCandidate(val target: Target,val evidence: String,val kind:AccountLinkKind=AccountLinkKind.PROFILE,val sourceUrl:String?=null,val checkedAt:Long?=null)
/** A public identity label is a fallback, separate from the account's own name. */
data class AccountNameHint(val target:Target,val name:String,val kind:AccountLinkKind,val sourceUrl:String,val checkedAt:Long,val identityGroup:String?=null)
data class AccountDiscovery(val name: String,val candidates: List<AccountCandidate>,val notice: String?=null,val complete:Boolean=true,val nameHints:List<AccountNameHint> = emptyList(),val publicAccounts:List<PublicAccount>?=null)
data class PostGroup(val posts: List<Post>) { val primary get()=posts.first() }
/** One caller-owned immutable media observation set, not an identity claim. */
class CrossPostMediaSnapshot(posts:List<Post>,val same:(Post,Post)->Boolean) {val posts=posts.toList()}

/** Local, explicitly linked identities. A matching handle is never identity evidence. */
object Subscriptions {
    fun id(follow: Follow)=follow.personId?.takeIf {it.isNotBlank()} ?: follow.id
    fun bundles(follows: List<Follow>)=follows.groupBy(::id).map {(id,accounts)->
        Subscription(id,accounts.firstNotNullOfOrNull {it.personName?.takeIf(String::isNotBlank)} ?: accounts.first().name,accounts)
    }.sortedBy {it.name.lowercase()}
    fun urls(text: String)=Regex("https://[^\\s<>\"']+",RegexOption.IGNORE_CASE).findAll(text).map {OriginalLinks.trimProsePunctuation(it.value)}.take(24).toList()
    fun profileLinks(html: String,base: String): List<String> {
        val page=Jsoup.parse(html,base)
        val area=page.selectFirst(".profile-card,.profile-header,.profile-info,.user-info,.user-profile,.profile-about,header.profile")
        return area?.select("a[href]")?.mapNotNull {httpsLink(it.absUrl("href"))}?.distinct()?.take(24).orEmpty()
    }
    fun publicHttps(url: String)=runCatching {val u=URI(url);u.scheme=="https"&&!u.host.isNullOrBlank()&&u.userInfo==null}.getOrDefault(false)
    /** Old profile fields often still contain http URLs. Try only their HTTPS form; never make an insecure request. */
    fun httpsLink(url: String): String?=url.replaceFirst(Regex("^http://",RegexOption.IGNORE_CASE),"https://").takeIf(::publicHttps)
    fun candidates(links: List<String>,routes: DarwinRoutes,evidence: String,discoveryRouting:Boolean=false)=links.asSequence().mapNotNull(::httpsLink).mapNotNull {routes.recognize(it)}
        .filter {(ReaderScope.isFeedSource(it.platform)||discoveryRouting&&it.platform==Platform.YOUTUBE)&&it.kind==TargetKind.PROFILE&&PublicSearchAdapter.profileAllowed(it)}.distinctBy {if(it.platform==Platform.YOUTUBE)it.canonicalUrl.trimEnd('/')else it.canonicalUrl.lowercase().trimEnd('/')}.take(20).map {AccountCandidate(it,evidence)}.toList()
    /** One explicitly linked website, no recursive crawl, embedded assets or scripts. */
    fun websiteLinks(html: String,base: String): List<String> {
        val page=Jsoup.parse(html,base)
        val links=page.select("a[href]").take(2000).map {it.absUrl("href")}.toMutableList()
        page.select("script[type=application/ld+json]").take(8).forEach {node->
            // Only sameAs declarations are identity links; article/post URLs are not.
            runCatching {com.google.gson.JsonParser.parseString(node.data())}.getOrNull()?.let {json->
                fun read(value: com.google.gson.JsonElement,depth: Int=0) {
                    if(depth>6)return
                    if(value.isJsonArray)value.asJsonArray.take(30).forEach {read(it,depth+1)}
                    if(value.isJsonObject){val o=value.asJsonObject;o["sameAs"]?.let {same->if(same.isJsonArray)same.asJsonArray.take(24).filter {it.isJsonPrimitive}.forEach {links+=it.asString}else if(same.isJsonPrimitive)links+=same.asString};o["@graph"]?.let {read(it,depth+1)}}
                };read(json)
            }
        }
        return links.mapNotNull(::httpsLink).distinct().take(2000)
    }
}

/** Content matching never establishes account ownership. Explicit local links only
 * lower the text threshold; public copies otherwise need stronger corroboration. */
object CrossPosts {
    const val MAX_EDITIONS=64
    const val MAX_REPEAT_WINDOW=48L*60*60*1000
    const val MAX_COPY_WINDOW=30L*24*60*60*1000
    private const val WINDOW=48L*60*60*1000
    private const val UNLINKED_WINDOW=6L*60*60*1000
    private const val MAX_TEXT=16_384
    private const val MAX_CANDIDATES=128
    /** One invocation's immutable time index. Overflow is unexamined, never a
     * truncated list that could manufacture a unique matching destination. */
    internal class TimeCandidates<T>(values:List<T>,time:(T)->Long?) {
        private val rows=values.mapNotNull {value->time(value)?.takeIf {it>0}?.let {it to value}}.sortedBy {it.first}
        private fun boundary(at:Long,after:Boolean):Int {
            var low=0;var high=rows.size
            while(low<high) {
                val middle=(low+high) ushr 1;val time=rows[middle].first
                if(time<at||after&&time==at)low=middle+1 else high=middle
            }
            return low
        }
        fun between(first:Long,last:Long,limit:Int=MAX_CANDIDATES):List<T>? {
            if(first>last)return emptyList()
            val start=boundary(first,false);val end=boundary(last,true)
            if(start==end)return emptyList()
            return if(end-start>limit)null else rows.subList(start,end).map {it.second}
        }
        fun around(at: Long?, window: Long = UNLINKED_WINDOW, limit: Int = MAX_CANDIDATES): List<T>? {
            if (at == null || at <= 0) return emptyList()
            return between(timeLower(at, window), timeUpper(at, window), limit)
        }
    }
    private fun timeLower(at:Long,window:Long=UNLINKED_WINDOW)=maxOf(1L,at-window)
    private fun timeUpper(at:Long,window:Long=UNLINKED_WINDOW)=if(at>Long.MAX_VALUE-window)Long.MAX_VALUE else at+window
    private val meaningfulSymbols=Regex("[\\p{So}\\p{Sm}\\p{Sc}\\p{Sk}]")
    private val urlPattern=Regex("https://[^\\s<>\"']+",RegexOption.IGNORE_CASE)
    private val invisible=Regex("[\u00ad\u200b\u200e\u200f\u202a-\u202e\u2060\u2066-\u2069\ufeff]")
    private val trailingTags=Regex("(?:\\s+#[\\p{L}\\p{N}_]+){1,8}\\s*$")
    private val negations=setOf("no","not","never","without","cannot","can't","don't","doesn't","didn't","won't","wouldn't","shouldn't","isn't","aren't","wasn't","weren't","hasn't","haven't","hadn't","mustn't","couldn't")
    private val opaqueLinkHosts=setOf("bit.ly","bitly.com","tinyurl.com","t.co","lnkd.in","go.nasa.gov")
    private val opaqueLinkPath=Regex("/[A-Za-z0-9_-]{3,80}/?")
    internal fun opaqueLink(value:String)=value.toHttpUrlOrNull()?.let {it.isHttps&&it.port==443&&it.username.isEmpty()&&it.password.isEmpty()&&it.host in opaqueLinkHosts&&it.query==null&&opaqueLinkPath.matches(it.encodedPath)}==true
    internal fun onlyOpaqueOrOriginalLinks(post:Post):Boolean {
        return editorialLinks(post).all(::opaqueLink)
    }
    internal fun editorialLinks(post:Post):Set<String> {
        val literal=if(post.links.isNullOrEmpty())emptySet()else PostPresentation.destinationLabels(PostPresentation.content(post)).mapNotNull(::normalizedUrl).toSet()
        val enclosures=enclosureLinks(post,literal)
        return PostLinks.urls(post).filterNot {linksToOriginal(it,post)||normalizedUrl(it) in enclosures||escapedEntityTag(post,it)}.toSet()
    }
    /** The bridge's hashtag renderer can interpret the # inside an escaped
     * apostrophe as a tag. Only a tag matching that exact numeric entity is a
     * renderer artifact; ordinary author hashtags and other links stay intact. */
    private fun escapedEntityTag(post:Post,value:String):Boolean {
        if(post.platform!=Platform.INSTAGRAM||post.provenance?.source?.frontend!="rss-bridge")return false
        val url=value.toHttpUrlOrNull() ?: return false
        if(!url.isHttps||url.host !in setOf("instagram.com","www.instagram.com")||url.query!=null||url.fragment!=null)return false
        val tag=Regex("/explore/tags/([0-9]{1,7})/?").matchEntire(url.encodedPath)?.groupValues?.get(1) ?: return false
        return post.body.contains("&#$tag;")&&!Regex("(?<!&)#${Regex.escape(tag)}\\b").containsMatchIn(post.body)
    }
    private data class Features(val post: Post,val owner: String?,val text: String,val base: String,val tokens: List<String>,
        val numbers: List<String>,val negatives: List<String>,val symbols: String,val urls: Set<String>,val destinations: Set<String>,val media: Set<String>,val truncated: Boolean,
        val validOriginal:Boolean,val canonical:String?,val account:String?,val curator:String?,val clips:Set<String>,val suppliedBy:Set<String>,val decoration:DecoratedPostCopies.Prepared?,val sharedFeedOwners:Set<String> = emptySet()) {
    }
    /** One active source window may receive many image observations. Keep only
     * its pure source analysis; never retain an admitted pair/group or a pixel
     * comparison. Every projection still runs nomination and all match guards. */
    class SourceProjection internal constructor(follows:List<Follow>,memberships:Map<String,Set<String>>,
        maxEntries:Int=2048,maxBytes:Long=8L*1024*1024) {
        private val follows=follows.toList()
        private val memberships=memberships.mapValues {it.value.toSet()}
        private val preparation=FeaturePreparation(maxEntries,maxBytes)
        suspend fun group(posts:List<Post>,sameMedia:(Post,Post)->Boolean={_,_->false}):List<PostGroup> {
            val context=currentCoroutineContext()
            return CrossPostFusion.withPrepared {groupPrepared(posts,follows,memberships,sameMedia,preparation=preparation){context.ensureActive()}}
        }
        /** Source analysis cannot use pixels. Freeze those observations after
         * analysis, before the first admission guard, so slow preparation does
         * not immediately schedule another comparison of the whole window. */
        suspend fun groupWithCurrentMedia(posts:List<Post>,capture:()->CrossPostMediaSnapshot):List<PostGroup> {
            val context=currentCoroutineContext()
            return CrossPostFusion.withPrepared {groupPrepared(posts,follows,memberships,{_,_->false},preparation=preparation,refreshMedia=capture){context.ensureActive()}}
        }
        internal fun stats()=preparation.stats()
        /** A bounded handoff of immutable source facts, never pairs or pixels.
         * The receiving projection owns its new context and rechecks each post. */
        fun snapshotSourceAnalysis(maxBytes:Long=SourcePreparationBudget.BASIC):SourceAnalysisSnapshot? {
            require(maxBytes in 0..SourcePreparationBudget.EXPANDED)
            val entries=preparation.snapshot(maxBytes)
            return entries.takeIf {it.isNotEmpty()}?.let {SourceAnalysisSnapshot(SourceAnalysis(follows,memberships,it),it.values.sumOf {entry->entry.bytes})}
        }
        suspend fun restoreSourceAnalysis(snapshot:SourceAnalysisSnapshot,posts:List<Post>) {
            val context=currentCoroutineContext();context.ensureActive()
            val old=snapshot.value as? SourceAnalysis ?: return
            if(old.follows!=follows)return
            val keys=posts.mapTo(hashSetOf(),::originalKey)
            for((key,entry)in old.entries) {
                context.ensureActive()
                if(key in keys&&old.memberships[key].orEmpty()==memberships[key].orEmpty())preparation.seed(key,entry)
            }
        }
        /** Discardable source analysis only. Every admission still runs with
         * current observations; changing this limit never changes source data. */
        fun setPreparationBudget(bytes:Long)=preparation.setBudget(bytes)
    }
    /** Opaque, caller-owned ephemeral facts. No admission or network authority. */
    class SourceAnalysisSnapshot internal constructor(internal val value:Any,
        /** Conservative charge of the offered immutable facts, not live heap use. */
        val chargedBytes:Long) {
        init {require(chargedBytes in 1..SourcePreparationBudget.EXPANDED)}
    }
    private data class SourceAnalysis(val follows:List<Follow>,val memberships:Map<String,Set<String>>,val entries:Map<String,SourceFeatures>)
    fun sourceProjection(follows:List<Follow>,memberships:Map<String,Set<String>> = emptyMap())=SourceProjection(follows,memberships)
    fun sourceProjection(follows:List<Follow>,memberships:Map<String,Set<String>>,maxBytes:Long):SourceProjection {
        require(maxBytes in 1..SourcePreparationBudget.EXPANDED)
        return SourceProjection(follows,memberships,maxBytes=maxBytes)
    }
    internal data class SourcePreparationStats(val hits:Int,val misses:Int,val entries:Int,val bytes:Long)
    private data class SourceFeatures(val source:Post,val features:Features,val decorative:Boolean,
        val decorationKnown:Boolean,val decoration:DecoratedPostCopies.Prepared?,val candidates:Set<String>,val bytes:Long)
    private class FeaturePreparation(private val maxEntries:Int,private val maxBytes:Long) {
        init {require(maxEntries>0&&maxBytes>0)}
        private val gate=Any()
        private val entries=LinkedHashMap<String,SourceFeatures>()
        private var budget=maxBytes
        private var bytes=0L;private var hits=0;private var misses=0
        private fun eligible(post:Post)=post.title.length.toLong()+post.body.length<=MAX_TEXT&&post.media.size<=64&&post.links.orEmpty().size<=32
        /** Only comparison observations vary independently of source facts.
         * All other fields, including URL, time, provenance, parents, links,
         * author declarations and media shape must remain exactly equal. */
        private fun source(post:Post)=post.copy(links=post.links?.toList(),media=post.media.map {
            it.copy(visualFingerprint=null,attachmentFingerprint=null,videoFootage=null)
        })
        fun sameSource(a:Post,b:Post)=a==b||source(a)==source(b)
        fun find(post:Post):SourceFeatures? {
            val key=post.takeIf(::eligible)?.let(::source)
            return synchronized(gate) {entries[originalKey(post)]?.takeIf {key!=null&&it.source==key}.also {if(it==null)misses++else hits++}}
        }
        fun retain(post:Post,features:Features,decorative:Boolean,decorationKnown:Boolean,decoration:DecoratedPostCopies.Prepared?,candidates:Set<String>) {
            if(!eligible(post)){synchronized(gate){entries.remove(originalKey(post))?.let {bytes-=it.bytes}};return}
            if(synchronized(gate){budget==0L})return
            val source=source(post)
            // Charge each reference, but a shared String instance owns only one
            // backing value in this entry. Keep equal-but-distinct instances
            // separate; this is allocation accounting, not text equivalence.
            val strings=java.util.IdentityHashMap<String,Boolean>()
            fun size(values:Iterable<String>)=values.sumOf {8L+if(strings.put(it,true)==null)56L+it.length*2L else 0L}
            val cost=1024L+size(listOf(source.title,source.body,source.author,source.canonicalUrl,features.text,features.base,features.symbols))+
                size(source.links.orEmpty()+listOfNotNull(source.avatar,source.parentId,source.conversationId,source.relationId,source.sourceParentId))+
                size(features.tokens+features.numbers+features.negatives+features.urls+features.destinations+features.media+features.clips+features.sharedFeedOwners+candidates)+features.sharedFeedOwners.size*32L+
                source.media.sumOf {512L+size(listOfNotNull(it.url,it.preview,it.description,it.mimeType,it.audioUrl,it.audioMimeType))}+
                (decoration?.let {1024L+size(listOf(it.text,it.symbols)+it.tokens+it.resources+it.claims)+it.chunks.size*4L} ?: 0L)
            val entry=SourceFeatures(source,features.copy(post=source,decoration=null),decorative,decorationKnown,decoration?.copy(post=source),candidates,cost)
            synchronized(gate) {
                // Replace a revision rather than accumulating this original's
                // old text. Overflow only disables reuse, never matching.
                entries.remove(originalKey(post))?.let {bytes-=it.bytes}
                if(entries.size<maxEntries&&cost<=budget-bytes){entries[originalKey(post)]=entry;bytes+=cost}
            }
        }
        fun setBudget(value:Long)=synchronized(gate) {
            require(value in 0..maxBytes)
            if(value<budget){entries.clear();bytes=0}
            budget=value
        }
        fun stats()=synchronized(gate){SourcePreparationStats(hits,misses,entries.size,bytes)}
        fun snapshot(limit:Long):Map<String,SourceFeatures> = synchronized(gate) {
            var remaining=minOf(limit,budget)
            buildMap {for((key,entry)in this@FeaturePreparation.entries)if(entry.bytes<=remaining){put(key,entry);remaining-=entry.bytes}}
        }
        fun seed(key:String,entry:SourceFeatures):Unit=synchronized(gate) {
            // A concurrent release/pressure decision stays authoritative. Do
            // not replace facts already prepared in this receiving projection.
            if(budget>0&&key !in entries&&entries.size<maxEntries&&entry.bytes<=budget-bytes) {
                entries[key]=entry;bytes+=entry.bytes
            }
        }
        fun restrictTo(keys:Set<String>)=synchronized(gate) {
            val iterator=entries.iterator()
            while(iterator.hasNext())iterator.next().takeIf {it.key !in keys}?.let {bytes-=it.value.bytes;iterator.remove()}
        }
    }
    private fun uri(value: String)=CrossPostFusion.parsedUri(value)?.takeIf {it.scheme=="https"&&it.host!=null&&it.userInfo==null}
    private fun origin(value: URI)=value.host.lowercase()+":"+(if(value.port==-1)443 else value.port)
    fun originalKey(post: Post)=post.identityKey
    /** An author-bearing original URL or qualified source declaration identifies
     * which public account posted it.
     * Display names, feed membership, opaque post IDs and matching handles on
     * other servers never supply this proof. */
    fun originalAccount(post: Post): String? {
        val url=uri(post.canonicalUrl) ?: return null
        if(post.platform !in ExpandedRoutes.federated&&SocialLinkHosts.platform(post.canonicalUrl)!=post.platform)return null
        PostAuthorAccounts.target(post)?.let {return post.platform.id+":"+it.identity.lowercase(java.util.Locale.ROOT)}
        declaredCommentAccount(post)?.let {return it}
        val parts=url.path.orEmpty().trim('/').split('/').filter(String::isNotBlank)
        val username=Regex("[A-Za-z0-9_.-]{1,100}")
        val token=Regex("[A-Za-z0-9_-]{1,200}")
        fun name(raw: String?)=raw?.removePrefix("@")?.takeIf {it.matches(username)}
        val account=when(post.platform) {
            Platform.X->if(parts.size>=3&&parts[1] in setOf("status","statuses")&&parts[2].matches(Regex("[0-9]{1,40}"))&&parts[0] !in setOf("i","intent","search"))name(parts[0])else null
            Platform.BLUESKY->if(parts.size==4&&parts[0]=="profile"&&parts[2]=="post"&&parts[3].matches(token))parts[1].takeIf {it.isNotBlank()&&it.length<=256&&it.none(Char::isISOControl)}else null
            Platform.THREADS->if(parts.size>=3&&parts[0].startsWith('@')&&parts[1] in setOf("post","t")&&parts[2].matches(token))name(parts[0])else null
            Platform.TIKTOK->if(parts.size>=3&&parts[0].startsWith('@')&&parts[1] in setOf("video","photo")&&parts[2].matches(token))name(parts[0])else null
            Platform.MASTODON->when {
                parts.size==2&&parts[0].startsWith('@')&&parts[1].matches(token)->name(parts[0])
                parts.size==4&&parts[0]=="users"&&parts[2]=="statuses"&&parts[3].matches(token)->name(parts[1])
                else->null
            }
            Platform.PIXELFED->if(parts.size==3&&parts[0]=="p"&&parts[2].matches(token))name(parts[1])else null
            Platform.TRUTH_SOCIAL->if(parts.size==2&&parts[0].startsWith('@')&&parts[1].matches(token))name(parts[0])else null
            Platform.GAB->if(parts.size==3&&parts[1] in setOf("posts","statuses")&&parts[2].matches(token))name(parts[0])else null
            Platform.FACEBOOK->if(parts.size==3&&parts[1]=="posts"&&parts[2].matches(token))name(parts[0])else null
            Platform.TELEGRAM->parts.filterNot {it=="s"}.let {if(it.size==2&&it[1].all(Char::isDigit)&&it[0] !in setOf("c","share","joinchat","proxy","socks","login"))name(it[0])else null}
            Platform.TUMBLR->{
                val blog=url.host.lowercase().takeIf {it.endsWith(".tumblr.com")&&it !in setOf("www.tumblr.com","assets.tumblr.com")}?.removeSuffix(".tumblr.com")
                when {
                    blog!=null&&parts.size>=2&&parts[0]=="post"&&parts[1].all(Char::isDigit)->name(blog)
                    parts.size>=2&&parts[1].all(Char::isDigit)->name(parts[0])
                    else->null
                }
            }
            else->null
        } ?: return null
        val server=if(post.platform in ExpandedRoutes.federated)origin(url)+":"else ""
        val identity=if(post.platform==Platform.BLUESKY&&account.startsWith("did:"))account else account.lowercase(java.util.Locale.ROOT)
        return post.platform.id+":"+server+identity
    }
    /** A Reddit profile feed explicitly names its author. Keep this narrower
     * than a display-name guess: both the profile acquisition path and the /u/
     * declaration must agree, and the original must identify an actual comment. */
    private fun declaredCommentAccount(post:Post):String? {
        if(!ContentIdentity.key(post.platform,post.canonicalUrl).startsWith("comment:"))return null
        return declaredRedditProfileAuthor(post)
    }
    internal fun declaredRedditProfileAuthor(post:Post):String? {
        if(post.platform!=Platform.REDDIT||post.parentId!=null)return null
        if(SocialLinkHosts.platform(post.canonicalUrl)!=Platform.REDDIT)return null
        val author=Regex("^/?u/([A-Za-z0-9_-]{1,100})$").matchEntire(post.author)?.groupValues?.get(1) ?: return null
        val p=post.provenance ?: return null
        if(p.source.platform!=Platform.REDDIT||p.source.frontend !in setOf("original","redlib","libreddit","teddit","rss-bridge","rsshub"))return null
        val url=uri(p.finalUrl) ?: return null
        if(p.source.role==SourceRole.ORIGINAL) {if(SocialLinkHosts.platform(p.finalUrl)!=Platform.REDDIT)return null}
        else if(!DarwinRoutes.matches(url,p.source.root))return null
        val supplied=Regex("^/(?:user|u)/([A-Za-z0-9_-]{1,100})(?:/(?:[.]rss|comments[.]json|overview[.]json))?/?$")
            .matchEntire(url.path.orEmpty())?.groupValues?.get(1) ?: return null
        return author.takeIf {it.equals(supplied,true)}?.let {Platform.REDDIT.id+":"+it.lowercase(java.util.Locale.ROOT)}
    }
    /** Choose a real discussion root using supplied public reply counts only.
     * An unknown count never outranks a known count; ties favor the original. */
    fun representative(posts: List<Post>,platform: Platform?=null): Post?=posts.asSequence().filter {platform==null||it.platform==platform}
        .sortedWith(compareByDescending<Post> {it.replyCount?.takeIf {count->count>=0} ?: -1L}
            .thenBy {it.publishedAt?.takeIf {time->time>0} ?: Long.MAX_VALUE}.thenBy(::originalKey)).firstOrNull()
    private fun curator(post: Post): String? {
        if(post.platform!=Platform.X)return null
        val provenance=post.provenance ?: return null;val source=provenance.source
        if(source.platform!=Platform.X||source.frontend!="nitter"||source.role!=SourceRole.ALTERNATE)return null
        val root=source.root.toHttpUrlOrNull()?.takeIf {it.isHttps&&it.username.isEmpty()&&it.password.isEmpty()&&it.query==null&&it.fragment==null} ?: return null
        val final=provenance.finalUrl.toHttpUrlOrNull()?.takeIf {it.isHttps&&it.username.isEmpty()&&it.password.isEmpty()} ?: return null
        if(root.host!=final.host||root.port!=final.port)return null
        val base=root.encodedPath.trimEnd('/');val path=final.encodedPath
        if(!path.startsWith("$base/"))return null
        val parts=path.removePrefix("$base/").trimEnd('/').split('/')
        // The HTML parser binds this sharing role to the requested profile's
        // linked name/handle and its outer repost header. It is a curator, not
        // evidence that the curator controls the original author's account.
        val declared=NitterReposts.handle(post)
        if(declared!=null&&parts.size==1&&parts.single().equals(declared,true)&&final.fragment in setOf(null,"m")&&
            final.queryParameterNames.all {it=="cursor"}&&final.queryParameterValues("cursor").let {it.size<=1&&it.all {v->!v.isNullOrBlank()&&v.length<=4096}})
            return Platform.X.id+":"+declared.lowercase(java.util.Locale.ROOT)
        if(final.query!=null||final.fragment!=null)return null
        if(parts.size!=2||parts[1]!="rss"||!parts[0].matches(Regex("[A-Za-z0-9_]{1,15}")))return null
        val handle=parts[0]
        val key="twitter:"+handle.lowercase(java.util.Locale.ROOT)
        val own=originalAccount(post)==key
        val repost=PostPresentation.text(post).attribution?.equals("Reposted by @$handle",true)==true
        return key.takeIf {own||repost}
    }
    private fun repeatIdentity(a: Post,b: Post): Boolean {
        if(a.platform!=b.platform)return false
        val owner=originalAccount(a)
        return owner!=null&&owner==originalAccount(b)||(curator(a) ?: owner)?.let {it==(curator(b) ?: originalAccount(b))}==true
    }
    /** A typed sharing role must agree with its acquisition profile before a
     * direct quotation can join that publisher's captured announcement. The
     * original creator remains distinct; this establishes no account control. */
    internal fun curatedQuotationSource(post:Post,root:Post):Boolean {
        val declared=NitterReposts.handle(post) ?: return false
        return curator(post)=="twitter:"+declared.lowercase(java.util.Locale.ROOT)&&repeatIdentity(post,root)
    }
    private val quotedSpeaker=Regex("^\\s*\\.?@([A-Za-z0-9_]{1,15})\\s*:\\s*[\"“]")
    private val subjectNoise=setOf("about","after","again","before","being","could","every","first","going","having","other","people","really","should","their","there","these","thing","things","those","through","today","together","under","very","where","which","while","would","public","update","updates","video")
    private fun speaker(post: Post)=quotedSpeaker.find(PostPresentation.content(post))?.groupValues?.get(1)?.lowercase(java.util.Locale.ROOT)
    /** Related coverage is a collection, not an assertion that two claims are
     * interchangeable. The same publisher/verified curator, quoted subject,
     * close scene, meaningful subject wording and short interval must all agree.
     * Every different sentence remains separately attributed in the composition. */
    private fun relatedVisualPair(a: Post,b: Post): Boolean {
        if(a.platform!=Platform.X||b.platform!=Platform.X||a.preview||b.preview||a.parentId!=null||b.parentId!=null)return false
        val subject=speaker(a) ?: return false
        if(subject!=speaker(b))return false
        if(!repeatIdentity(a,b)||!realOriginal(a)||!realOriginal(b))return false
        val left=a.publishedAt?.takeIf {it>0} ?: return false;val right=b.publishedAt?.takeIf {it>0} ?: return false
        val distance=if(left>=right)left.toULong()-right.toULong()else right.toULong()-left.toULong()
        if(distance>6uL*60uL*60uL*1000uL)return false
        fun frame(post: Post)=post.media.firstOrNull {it.type=="image"&&it.url!=post.avatar}?.visualFingerprint
        if(!VisualFrames.same(frame(a),frame(b),nearbyFrame=true))return false
        fun subjects(post: Post): Set<String> {
            val text=Regex("@[A-Za-z0-9_]+|https://[^\\s]+").replace(PostPresentation.content(post)," ")
            return tokens(decoded(text)).filter {it.length>=6&&it.none(Char::isDigit)&&it !in subjectNoise&&it !in negations}.toSet()
        }
        return subjects(a).intersect(subjects(b)).isNotEmpty()&&CrossPostFusion.relatedCompatible(a,b)
    }
    fun relatedVisualUpdates(posts: List<Post>): Boolean=posts.size in 2..MAX_EDITIONS&&posts.map(::originalKey).distinct().size==posts.size&&
        posts.indices.all {i->(i+1 until posts.size).all {j->relatedVisualPair(posts[i],posts[j])}}
    private fun clipIds(post: Post)=post.media.mapNotNull {media->
        DeclaredVideo.key(post,media)?.let {return@mapNotNull it.removePrefix("twitter:")}
        val url=media.url.toHttpUrlOrNull()?.takeIf {it.isHttps&&it.username.isEmpty()&&it.password.isEmpty()&&it.host in setOf("pbs.twimg.com","video.twimg.com","video-s.twimg.com")} ?: return@mapNotNull null
        val match=Regex("^/(amplify_video|ext_tw_video)(?:_thumb)?/([0-9]{1,40})/").find(url.encodedPath) ?: return@mapNotNull null
        match.groupValues[1]+":"+match.groupValues[2]
    }.toSet()
    /** A short literal quote can be one excerpt of the same supplied video.
     * Generic images, avatars, shared words and merely similar claims cannot
     * enter this path. Keep all complete original captions for presentation. */
    private fun videoExcerpt(a: Post,b: Post): Boolean {
        if(clipIds(a).intersect(clipIds(b)).isEmpty())return false
        val quotes=Regex("[\"“]([^\"“”]+)[\"”]",RegexOption.DOT_MATCHES_ALL)
        fun normalize(value: String)=decoded(value).lowercase(java.util.Locale.ROOT).replace(Regex("[\\p{Z}\\s]+")," ").trim()
        val left=PostPresentation.content(a);val right=PostPresentation.content(b)
        val short=if(left.length<=right.length)left else right;val long=if(left.length<=right.length)right else left
        val normalizedLong=normalize(long)
        return quotes.findAll(short).take(16).any {match->
            val literal=normalize(match.groupValues[1]);val quoteTokens=tokens(literal)
            val outside=short.removeRange(match.range).replace(Regex("@[A-Za-z0-9_]{1,15}")," ")
            literal.length>=50&&quoteTokens.size>=10&&quoteTokens.toSet().size>=8&&tokens(outside).isEmpty()&&normalizedLong.indexOf(literal).let {start->
                start>=0&&normalizedLong.indexOf(literal,start+1)<0
            }
        }
    }
    /** Select an actual full caption for a proven same-publisher clip collection.
     * This does not manufacture a shared passage or discard the short original. */
    fun clipQuotationCaption(posts:List<Post>):Post? {
        if(!sameSourceRepeats(posts))return null
        return posts.sortedByDescending {PostPresentation.content(it).length}.firstOrNull {full->
            posts.all {it==full||videoExcerpt(full,it)}
        }
    }
    /** Shared saved-copy validation: no local subscription database is needed to
     * verify repeated originals, and no original or discussion URL is rewritten. */
    fun sameSourceRepeats(posts: List<Post>,sameMedia: (Post,Post)->Boolean={_,_->false}): Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        if(AnnouncementEditions.sameBroadcast(posts))return true
        val prepared=posts.map {features(it,emptyMap(),emptyMap())}
        return prepared.indices.all {i->(i+1 until prepared.size).all {j->repeatMatch(prepared[i],prepared[j],sameMedia)}}
    }
    /** Shared-resource proof, with publisher linkage checked separately by
     * grouping. These portable checks do not assert common account control. */
    fun articlePreviewCollection(posts:List<Post>):Boolean=SharedArticlePreviews.accepts(posts)
    fun articlePreviewKeys(posts:List<Post>):Set<String> = SharedArticlePreviews.previewKeys(posts)
    fun illustratedArticleCollection(posts:List<Post>):Boolean=IllustratedArticles.accepts(posts)
    fun carriedRecordingCollection(posts:List<Post>):Boolean=CarriedRecording.accepts(posts)
    /** Portable proof for an exact declared recording and its already-matching
     * caption editions. Sharing stays distinct from original authorship. Every
     * other edition needs a direct existing content/composition proof against
     * a recording witness; it cannot borrow another leaf's evidence. */
    fun declaredRecordingCollection(posts:List<Post>):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size||posts.any {
            it.preview||it.parentId!=null||it.recoveredArchive!=null||!realOriginal(it)||it.body.length.toLong()+it.title.length>MAX_TEXT||it.publishedAt?.let {t->t>0}!=true
        })return false
        val times=posts.map {requireNotNull(it.publishedAt)}
        if(times.max()-times.min()>6*60*60_000L)return false
        val videos=posts.filter {DeclaredVideo.recording(it)!=null}
        if(videos.size<2||videos.indices.any {i->(i+1 until videos.size).any {j->
            !repeatIdentity(videos[i],videos[j])||!DeclaredVideo.same(videos[i],videos[j])
        }})return false
        return posts.filter {it !in videos}.all {post->videos.any {witness->
            val pair=listOf(witness,post)
            sameContentCopies(pair)||CrossPostFusion.composeCollectedEditions(pair)!=null||CrossPostFusion.compose(pair)!=null
        }}
    }
    /** Portable source/material relationship, not interchangeable captions or
     * common control. A qualified curator connects exact supplied photographs;
     * other editions retain a direct existing caption proof to a root. */
    fun curatedImageCollection(posts:List<Post>):Boolean=CrossPostFusion.withPrepared {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size||posts.any {
            it.preview||it.parentId!=null||it.recoveredArchive!=null||!realOriginal(it)||it.body.length.toLong()+it.title.length>MAX_TEXT||
                it.media.size!=1||it.media.single().type!="image"||it.publishedAt?.let {at->at>0}!=true
        })return@withPrepared false
        val times=posts.map {requireNotNull(it.publishedAt)}
        if(times.max()-times.min()>2*60*60_000L)return@withPrepared false
        val witnesses=CuratedImageReposts.witnesses(posts) ?: return@withPrepared false
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        if(rows.any {it.truncated||it.tokens.size<3||!referenceIntegrity(it.post)||!CrossPostFusion.neutralMaterialFraming(it.post)})return@withPrepared false
        fun destinations(row:Features)=row.destinations.filterNot {nitterMentionLink(row.post,it)}.toSet()
        if(rows.map(::destinations).distinct().size!=1)return@withPrepared false
        val roots=witnesses.roots
        if(roots.size>1&&roots.map(PostPresentation::content).distinct().size!=1&&!sameContentCopies(roots)&&
            CrossPostFusion.composeCollectedEditions(roots)==null&&CrossPostFusion.compose(roots)==null)return@withPrepared false
        posts.filter {it !in witnesses.posts}.all {post->roots.any {root->
            val pair=listOf(root,post)
            sameContentCopies(pair)||CrossPostFusion.composeCollectedEditions(pair)!=null||CrossPostFusion.compose(pair)!=null
        }}
    }
    /** Content evidence, not account ownership. Every supplied original and its
     * discussion remains distinct; the UI must retain each publisher attribution. */
    fun sameContentCopies(posts: List<Post>,sameMedia: (Post,Post)->Boolean={_,_->false}): Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        if(completeGalleryCollection(posts))return true
        if(RedditSupplements.collection(posts)||galleryCollection(posts,sameMedia)||imageEchoCollection(posts,sameMedia))return true
        if(pictureReferenceCollection(posts))return true
        if(acronymReferenceFusion(posts)!=null)return true
        val prepared=posts.map {features(it,emptyMap(),emptyMap())}
        if(prepared.indices.all {i->(i+1 until prepared.size).all {j->shortPictureCaptionPair(prepared[i],prepared[j])}})return true
        return prepared.indices.all {i->(i+1 until prepared.size).all {j->
            copyMatch(prepared[i],prepared[j],sameMedia)||facebookPictureCaptionCopy(prepared[i],prepared[j])
        }}
    }
    /** Portable content proof for a two-word caption and one actually observed
     * whole picture. This never proves common account control. Pair admission
     * separately requires linked publishers; saves retain every original. */
    fun shortPictureCaptionCollection(posts:List<Post>):Boolean=CrossPostFusion.withPrepared {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size||
            posts.any {it.title.length.toLong()+it.body.length>256||it.media.size!=1||it.media.single().type!="image"})return@withPrepared false
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        rows.indices.all {i->(i+1 until rows.size).all {j->shortPictureCaptionPair(rows[i],rows[j])}}
    }
    private fun shortPictureCaptionPair(a:Features,b:Features):Boolean {
        if(!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||
            a.post.title.length.toLong()+a.post.body.length>256||b.post.title.length.toLong()+b.post.body.length>256||
            a.post.recoveredArchive!=null||b.post.recoveredArchive!=null||a.truncated||b.truncated||
            a.text.length !in 6..80||a.tokens.size!=2||a.tokens.distinct().size!=2||a.tokens.any {it.none(Char::isLetter)}||
            a.destinations!=b.destinations||!completeCopyText(a,b))return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false
        val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        if(kotlin.math.abs(x-y)>600_000)return false
        fun literal(p:Post)=Normalizer.normalize(TextWhitespace.collapse(PostPresentation.content(p)).trim(),Normalizer.Form.NFC)
        if(literal(a.post)!=literal(b.post))return false
        val first=singlePhotograph(a.post) ?: return false;val second=singlePhotograph(b.post) ?: return false
        return VisualFrames.sameImage(first,second)
    }
    private fun singlePhotograph(post:Post):String? {
        val image=post.media.singleOrNull()?.takeIf {it.type=="image"&&it.url!=post.avatar} ?: return null
        val asset=ImageAssetIdentity.key(image.url)
        if(asset!=null&&post.avatar?.let(ImageAssetIdentity::key)==asset)return null
        // Preserve the decoder's photographic admission. A URL, coarse hash,
        // attachment-only graphic or video poster is not this corroboration.
        return image.visualFingerprint?.takeIf {it.startsWith("f2|")&&image.attachmentFingerprint==null}
    }
    /** Portable announcement evidence, not equality of the referenced accounts.
     * Live pair admission separately requires explicitly linked publishers. */
    fun pictureReferenceCollection(posts:List<Post>):Boolean=CrossPostFusion.withPrepared {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size||
            posts.none {'@' in it.body||'@' in it.title}||posts.any {it.title.length.toLong()+it.body.length>4096||singlePhotograph(it)==null})return@withPrepared false
        if(AnnouncementEditions.composeReferenceNames(posts)==null)return@withPrepared false
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        rows.indices.all {i->(i+1 until rows.size).all {j->pictureReferenceContext(rows[i],rows[j])}}
    }
    private fun pictureReferenceContext(a:Features,b:Features):Boolean {
        if(!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||
            a.post.recoveredArchive!=null||b.post.recoveredArchive!=null||a.truncated||b.truncated||
            a.post.title.length.toLong()+a.post.body.length>4096||b.post.title.length.toLong()+b.post.body.length>4096||
            a.numbers!=b.numbers||a.negatives!=b.negatives||a.symbols!=b.symbols||!referenceIntegrity(a.post)||!referenceIntegrity(b.post))return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        if(kotlin.math.abs(x-y)>600_000)return false
        fun concrete(row:Features)=row.destinations.filterNot {opaqueLink(it)||nitterMentionLink(row.post,it)}.toSet()
        val left=concrete(a);val right=concrete(b)
        if(left.isNotEmpty()&&right.isNotEmpty()&&left!=right)return false
        if(!CrossPostFusion.neutralCopyFraming(a.post)||!CrossPostFusion.neutralCopyFraming(b.post))return false
        val first=singlePhotograph(a.post) ?: return false;val second=singlePhotograph(b.post) ?: return false
        return VisualFrames.sameImage(first,second)
    }
    /** Corroborated literal editions, not inferred ownership or equal media.
     * Saved manifests can replay the same bounded proof without a network read. */
    fun corroboratedPassageCollection(posts:List<Post>,sameMedia:(Post,Post)->Boolean={_,_->false}):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        return rows.indices.all {i->(i+1 until rows.size).all {j->corroboratedPassage(rows[i],rows[j],sameMedia)}}&&AnnouncementEditions.composePassages(posts)!=null
    }
    /** Strict internal wording edits only; shared starts and endings exclude
     * an unlabeled excerpt, and the existing factual guards remain mandatory. */
    fun literalWordingCollection(posts:List<Post>):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        // The whole weave validates ordered overlap and every source path.
        // Two identical editions need not themselves contain a wording change;
        // they still retain all pairwise time, destination and claim guards.
        return rows.indices.all {i->(i+1 until rows.size).all {j->wordingEditContext(rows[i],rows[j])}}&&CaptionWeave.composeWordingEdits(posts)!=null
    }
    /** Portable literal-credit proof. Local account links still belong to live
     * pair admission; this does not make a credited name an account identity. */
    internal fun quotedCreditFusion(posts:List<Post>):PostFusion? {
        val fusion=AnnouncementEditions.composeQuotedCredits(posts) ?: return null
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        return fusion.takeIf {rows.indices.all {i->(i+1 until rows.size).all {j->quotedCreditContext(rows[i],rows[j])}}}
    }
    /** Portable literal-reference evidence for text-only announcements. Live
     * admission separately requires the same linked publisher. No reference
     * is silently expanded and no current subscription is needed to reopen a
     * saved collection. A second expanded name cannot bridge through a handle. */
    internal fun acronymReferenceFusion(posts:List<Post>):PostFusion?=CrossPostFusion.withPrepared {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size||
            posts.map {it.platform}.distinct().size<2||posts.none {'@' in it.body||'@' in it.title}||posts.any {
                it.media.isNotEmpty()||it.preview||it.parentId!=null||it.recoveredArchive!=null||!realOriginal(it)||
                    it.title.length.toLong()+it.body.length>4096
            })return@withPrepared null
        val times=posts.map {it.publishedAt?.takeIf {at->at>0} ?: return@withPrepared null}
        if(times.max()-times.min()>60*60_000L)return@withPrepared null
        val fusion=AnnouncementEditions.composeAcronymReferences(posts) ?: return@withPrepared null
        val reference=fusion.weave?.singleOrNull {!it.shared} ?: return@withPrepared null
        val spellings=posts.map {post->reference.variants.singleOrNull {originalKey(post)in it.originalKeys}?.text ?: return@withPrepared null}
        // Identical editions may surround a handle-based edition without
        // changing its evidence. Keep every differing-reference pair inside
        // thirty minutes and the complete family inside one hour; this is not
        // a transitive allowance through an unrelated expanded institution.
        for(a in posts.indices)for(b in 0 until a)
            if(spellings[a]!=spellings[b]&&kotlin.math.abs(times[a]-times[b])>30*60_000L)return@withPrepared null
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        if(rows.any {it.truncated||!referenceIntegrity(it.post)||!CrossPostFusion.neutralCopyFraming(it.post)})return@withPrepared null
        fun concrete(row:Features)=row.destinations.filterNot {nitterMentionLink(row.post,it)}.toSet()
        fun questions(row:Features)=PostPresentation.proseWithoutLinks(PostPresentation.content(row.post)).count {it=='?'}
        val first=rows.first()
        fusion.takeIf {rows.drop(1).all {row->row.numbers==first.numbers&&row.negatives==first.negatives&&row.symbols==first.symbols&&
            questions(row)==questions(first)&&concrete(row)==concrete(first)}}
    }
    private fun quotedCreditContext(a:Features,b:Features):Boolean {
        if(!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||a.truncated||b.truncated||
            a.post.recoveredArchive!=null||b.post.recoveredArchive!=null||!referenceIntegrity(a.post)||!referenceIntegrity(b.post))return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        return kotlin.math.abs(x-y)<=600_000&&a.destinations==b.destinations&&a.numbers==b.numbers&&a.negatives==b.negatives&&a.symbols==b.symbols
    }
    fun resourceAnnouncementCollection(posts:List<Post>):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        return rows.indices.all {i->(i+1 until rows.size).all {j->resourceAnnouncement(rows[i],rows[j])}}&&ResourceAnnouncements.compose(posts)!=null
    }
    private fun resourceAnnouncement(a:Features,b:Features):Boolean {
        if(!a.validOriginal||!b.validOriginal||a.truncated||b.truncated||!referenceIntegrity(a.post)||!referenceIntegrity(b.post))return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        if(kotlin.math.abs(x-y)>600_000||a.numbers!=b.numbers||a.negatives!=b.negatives||a.symbols!=b.symbols||a.destinations!=b.destinations)return false
        fun questions(post:Post)=PostPresentation.proseWithoutLinks(PostPresentation.content(post)).count {it=='?'}
        return questions(a.post)==questions(b.post)&&CrossPostFusion.neutralCopyFraming(a.post)&&CrossPostFusion.neutralCopyFraming(b.post)&&
            ResourceAnnouncements.key(a.post)?.let {it==ResourceAnnouncements.key(b.post)}==true&&ResourceAnnouncements.compose(listOf(a.post,b.post))!=null
    }
    private fun referenceIntegrity(post:Post):Boolean = PostPresentation.destinationLabels(PostPresentation.content(post)).none {
        it.startsWith("http://",true)||it.contains("...")||it.contains('…')
    }
    private fun wordingEditContext(a:Features,b:Features):Boolean {
        if(!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||a.truncated||b.truncated)return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        return kotlin.math.abs(x-y)<=600_000&&a.destinations==b.destinations&&a.numbers==b.numbers&&a.negatives==b.negatives&&a.symbols==b.symbols&&
            a.tokens.take(3)==b.tokens.take(3)&&a.tokens.takeLast(3)==b.tokens.takeLast(3)&&referenceIntegrity(a.post)&&referenceIntegrity(b.post)&&
            CrossPostFusion.neutralCopyFraming(a.post)&&CrossPostFusion.neutralCopyFraming(b.post)
    }
    private fun wordingEdit(a:Features,b:Features):Boolean = wordingEditContext(a,b)&&CaptionWeave.composeWordingEdits(listOf(a.post,b.post))!=null
    private fun corroboratedPassage(a:Features,b:Features,sameMedia:(Post,Post)->Boolean):Boolean {
        if(!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||a.truncated||b.truncated||!referenceIntegrity(a.post)||!referenceIntegrity(b.post))return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        if(kotlin.math.abs(x-y)>600_000||a.numbers!=b.numbers||a.negatives!=b.negatives||a.symbols!=b.symbols)return false
        fun concrete(row:Features)=row.destinations.filterNot {opaqueLink(it)||nitterMentionLink(row.post,it)}.toSet()
        val left=concrete(a);val right=concrete(b)
        if(left.isNotEmpty()&&right.isNotEmpty()&&left!=right)return false
        return CrossPostFusion.neutralCopyFraming(a.post)&&CrossPostFusion.neutralCopyFraming(b.post)&&
            sameAnnouncementArtwork(a.post,b.post,sameMedia,nearby=true)&&AnnouncementEditions.composePassages(listOf(a.post,b.post))!=null
    }
    /** A complete gallery can prove that separately published, captionless
     * pictures are already present. Compare actual images, never their common
     * template, account name or publication time alone. No transitive chains. */
    fun galleryCollection(posts: List<Post>,sameMedia: (Post,Post)->Boolean={_,_->false}): Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        val anchors=posts.filter(::galleryAnchor)
        if(anchors.any {anchor->posts.all {galleryMember(anchor,it,posts,sameMedia)}})return true
        // Independent validation for saves/composition has no local follow
        // database. Union only pairwise proven, same-caption gallery editions
        // with an actually shared picture. This does not trust a shared slogan,
        // complementary disjoint galleries or a transitive stock-photo chain.
        fun overlap(a:Post,b:Post)=GalleryCaptionCopies.contains(a,b)&&GalleryCaptionCopies.contains(b,a)&&
            b.media.any {image->galleryContains(a,b.copy(media=listOf(image)),sameMedia)}
        for(anchor in anchors) {
            val peers=anchors.filter {it===anchor||overlap(anchor,it)}
            if(peers.size<2||peers.indices.any {i->(i+1 until peers.size).any {j->!overlap(peers[i],peers[j])}})continue
            val images=peers.flatMap {it.media}.distinctBy {it.url}
            if(images.size>48)continue
            if(peers.any {edition->val proof=edition.copy(media=images);posts.all {galleryMember(proof,it,posts,sameMedia)}})return true
        }
        // Complementary editions can be linked by one captured post carrying
        // their distinguishing pictures together. Keep that direct observation
        // portable; separate stock-photo paths cannot stand in for it.
        if(posts.size<3||anchors.size<2)return false
        val examined=hashSetOf<Set<String>>()
        for(anchor in anchors) {
            val peers=anchors.filter {GalleryCaptionCopies.contains(anchor,it)&&GalleryCaptionCopies.contains(it,anchor)}
            if(peers.size<2||!examined.add(peers.mapTo(hashSetOf(),::originalKey)))continue
            val images=peers.flatMap {it.media}.distinctBy {it.url}
            if(images.size>48)continue
            val gaps=peers.indices.flatMap {i->(i+1 until peers.size).filter {j->!overlap(peers[i],peers[j])}.map {i to it}}
            if(gaps.isEmpty())continue
            val witnessed=posts.any {bridge->
                if(bridge.media.size !in 2..12||bridge.media.any {it.type!="image"})return@any false
                val slots=peers.map {full->bridge.media.map {image->galleryContains(full,bridge.copy(media=listOf(image)),sameMedia,scope=posts)}}
                gaps.all {(a,b)->
                    slots[a].indices.any {slots[a][it]&&!slots[b][it]}&&slots[b].indices.any {slots[b][it]&&!slots[a][it]}
                }
            }
            if(witnessed&&peers.any {edition->val proof=edition.copy(media=images);posts.all {galleryMember(proof,it,posts,sameMedia)}})return true
        }
        return false
    }
    private fun imageEcho(post:Post):Boolean {
        if(post.body.length.toLong()+post.title.length>MAX_TEXT||post.media.size!=1||post.media.single().type!="image")return false
        val text=decoded(PostPresentation.content(post))
        return meaningfulSymbols.replace(text,"").replace(Regex("[\\p{Z}\\s\\uFE0E\\uFE0F\\u200D]"),"").isEmpty()&&
            PostLinks.urls(post).all {url->normalizedUrl(url)?.let {it==normalizedUrl(post.canonicalUrl)||!destination(it)}==true}
    }
    /** A picture-only reshare adds no new prose. Keep its publisher, original
     * and discussion, and attach only to one unambiguous complete caption.
     * Repeated identical flags are allowed, different symbols are not. */
    fun imageEchoCollection(posts:List<Post>,sameMedia:(Post,Post)->Boolean={_,_->false}):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size)return false
        if(posts.any {it.body.length.toLong()+it.title.length>MAX_TEXT||it.preview||it.parentId!=null||!realOriginal(it)||it.media.size!=1||it.media.single().type!="image"||it.media.single().url==it.avatar||it.publishedAt==null||it.publishedAt<=0})return false
        val times=posts.map {it.publishedAt!!};if(times.max()-times.min()>UNLINKED_WINDOW)return false
        val echoes=posts.filter(::imageEcho);val originals=posts.filterNot(::imageEcho)
        if(echoes.isEmpty()||originals.isEmpty()||originals.any {tokens(decoded(PostPresentation.content(it))).size<3})return false
        val caption=PostPresentation.comparableContent(originals.first())
        if(originals.any {PostPresentation.comparableContent(it)!=caption})return false
        fun symbols(p:Post)=meaningfulSymbols.findAll(decoded(PostPresentation.content(p))).joinToString(""){it.value}
        return echoes.all {echo->originals.any {original->
            val a=symbols(echo);val b=symbols(original)
            val compatible=a.isEmpty()||a==b||b.isNotEmpty()&&a.length%b.length==0&&a==b.repeat(a.length/b.length)
            compatible&&sameImages(echo,original,sameMedia)
        }}
    }
    private fun collectImageEchoes(groups:List<PostGroup>,sameMedia:(Post,Post)->Boolean,checkpoint:()->Unit):List<PostGroup> {
        val echoes=groups.indices.filter {groups[it].posts.all(::imageEcho)}
        if(echoes.isEmpty())return groups
        val echoSet=echoes.toHashSet()
        val spans=groups.indices.mapNotNull {index->
            checkpoint()
            val posts=groups[index].posts
            if(posts.isEmpty()||posts.size>=MAX_EDITIONS||posts.any {it.body.length.toLong()+it.title.length>MAX_TEXT||it.preview||it.parentId!=null||it.media.size!=1||
                    it.media.single().type!="image"||it.media.single().url==it.avatar||it.publishedAt?.let {at->at>0}!=true||!realOriginal(it)})null
            else {
                val first=posts.minOf {it.publishedAt!!};val last=posts.maxOf {it.publishedAt!!}
                (first..last).takeIf {last-first<=UNLINKED_WINDOW}?.let {index to it}
            }
        }.toMap()
        val windows=TimeCandidates(echoes.filter {it in spans}){spans.getValue(it).first}
        val choices=IntArray(groups.size){-1};val ambiguous=BooleanArray(groups.size)
        val deferred=mutableListOf<LongRange>()
        for(target in groups.indices) {
            checkpoint()
            if(target in echoSet)continue
            val span=spans[target] ?: continue
            val first=timeLower(span.last);val last=timeUpper(span.first)
            val nearby=windows.between(first,last)
            if(nearby==null) {
                // Every echo in this interval has an unexamined possible
                // destination. A different, smaller window cannot claim it
                // was uniquely matched just because this target was deferred.
                deferred+=first..last;continue
            }
            for(echo in nearby) {
                checkpoint()
                if(!ambiguous[echo]&&imageEchoCollection(groups[target].posts+groups[echo].posts,sameMedia)) {
                    if(choices[echo]<0)choices[echo]=target else if(choices[echo]!=target)ambiguous[echo]=true
                }
            }
        }
        val blocked=mutableListOf<LongRange>()
        for(range in deferred.sortedBy {it.first}) {
            val previous=blocked.lastOrNull()
            if(previous!=null&&range.first<=previous.last)blocked[blocked.lastIndex]=previous.first..maxOf(previous.last,range.last)
            else blocked+=range
        }
        fun unexamined(at:Long):Boolean {
            var low=0;var high=blocked.size
            while(low<high) {val middle=(low+high) ushr 1;if(blocked[middle].first<=at)low=middle+1 else high=middle}
            return low>0&&at<=blocked[low-1].last
        }
        val assignments=echoes.mapNotNull {echo->choices[echo].takeIf {it>=0&&!ambiguous[echo]&&!unexamined(spans.getValue(echo).first)}?.let {echo to it}}.toMap()
        val byTarget=assignments.keys.groupBy {assignments.getValue(it)}
        val rejected=hashSetOf<Int>()
        val order=compareBy<Post> {it.publishedAt ?: Long.MAX_VALUE}.thenBy(::originalKey)
        val retained=groups.indices.filter {it !in assignments}.map {index->
            checkpoint()
            val additions=byTarget[index].orEmpty().flatMap {groups[it].posts}
            val all=groups[index].posts+additions
            if(additions.isEmpty())groups[index]
            else if(imageEchoCollection(all,sameMedia))PostGroup(all.sortedWith(order))
            else {rejected+=index;groups[index]}
        }
        return retained+assignments.keys.filter {assignments.getValue(it) in rejected}.map {groups[it]}
    }
    private fun galleryMember(anchor:Post,post:Post,scope:List<Post>,sameMedia:(Post,Post)->Boolean):Boolean {
        if(post.parentId==null)return galleryContains(anchor,post,sameMedia,scope=scope)
        // A publisher may deliver the remaining gallery pictures as a reply
        // chain. A later conversation fetch must not split that collected card.
        // The actual parent must be another proven same-account gallery
        // original. A supplied caption still needs the ordinary literal gallery
        // relation below; an unrelated reply cannot borrow its parent's prose.
        val account=originalAccount(post) ?: return false
        val path=mutableListOf<Post>();val seen=hashSetOf<String>();var current=post
        while(current.parentId!=null) {
            if(!seen.add(originalKey(current))||path.size>=MAX_EDITIONS)return false
            path+=current
            current=scope.singleOrNull {it.platform==post.platform&&it.id==current.parentId&&originalAccount(it)==account} ?: return false
        }
        // Every generation must fit the same frozen gallery. A path of shared
        // pictures is never permission to bridge different announcements.
        return galleryContains(anchor,current,sameMedia,scope=scope)&&path.all {galleryContains(anchor,it.copy(parentId=null),sameMedia,parentQualified=true,scope=scope)}
    }
    private fun galleryAnchor(post: Post)=post.media.size in 2..12&&post.media.all {it.type=="image"&&it.url!=post.avatar}&&
        tokens(decoded(PostPresentation.content(post))).size>=8
    private fun completeGalleryOriginal(post:Post)=!post.preview&&post.parentId==null&&post.recoveredArchive==null&&
        post.publishedAt?.let {it>0}==true&&post.body.length.toLong()+post.title.length<=4096&&post.media.size in 2..12&&post.media.all {
            it.type=="image"&&it.url!=post.avatar&&it.url.length<=8192
        }&&realOriginal(post)&&post.media.all {uri(it.url)!=null}
    /** All slots, not one shared picture: this portable content proof permits
     * short literal headings without broadening ordinary caption matching. */
    internal fun completeGalleryCollection(posts:List<Post>,checkpoint:()->Unit={}):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.map(::originalKey).distinct().size!=posts.size||posts.any {!completeGalleryOriginal(it)})return false
        val times=posts.map {requireNotNull(it.publishedAt)}
        if(times.max()-times.min()>UNLINKED_WINDOW||GalleryCaptionCopies.composeComplete(posts)==null)return false
        fun same(a:Media,b:Media):Boolean {
            val left=a.attachmentFingerprint ?: a.visualFingerprint;val right=b.attachmentFingerprint ?: b.visualFingerprint
            if(left!=null&&right!=null)return VisualFrames.sameImage(left,right)
            return a.url==b.url||ImageAssetIdentity.same(a,b)
        }
        val first=posts.first().media
        for(post in posts) {
            checkpoint();val images=post.media
            if(images.size!=first.size)return false
            // Repeated/indistinguishable slots are not independent evidence.
            for(i in images.indices)for(j in i+1 until images.size){checkpoint();if(same(images[i],images[j]))return false}
            val slots=first.map {a->checkpoint();images.indices.filter {j->same(a,images[j])}.singleOrNull() ?: return false}
            if(slots.toSet().size!=first.size)return false
        }
        return true
    }
    private fun collectCompleteGalleries(groups:List<PostGroup>,shortCaptions:Set<String>,checkpoint:()->Unit):List<PostGroup> {
        if(shortCaptions.isEmpty())return groups
        val candidates=groups.indices.filter {i->checkpoint();groups[i].posts.all(::completeGalleryOriginal)}
        if(candidates.size<2||candidates.none {i->groups[i].posts.any {originalKey(it) in shortCaptions}})return groups
        fun time(i:Int)=groups[i].posts.minOf {requireNotNull(it.publishedAt)}
        val windows=TimeCandidates(candidates){time(it)}
        val comparisons=HashMap<Pair<Int,Int>,Boolean>()
        fun compatible(a:Int,b:Int):Boolean {
            checkpoint();val key=minOf(a,b) to maxOf(a,b)
            return comparisons.getOrPut(key){completeGalleryCollection(groups[a].posts+groups[b].posts,checkpoint)}
        }
        data class Root(val group:Int,val complete:Boolean)
        val roots=mutableListOf<Root>();val rootOf=IntArray(groups.size){-1}
        for(i in candidates.sortedWith(compareByDescending<Int> {groups[it].posts.maxOf {p->PostPresentation.content(p).length}}.thenBy {originalKey(groups[it].primary)})) {
            checkpoint();val nearby=windows.around(time(i))
            if(nearby?.any {j->rootOf[j]>=0&&compatible(j,i)}==true)continue
            rootOf[i]=roots.size;roots+=Root(i,nearby!=null)
        }
        val assignments=candidates.associateWith {i->
            checkpoint()
            rootOf[i].takeIf {it>=0} ?: windows.around(time(i))?.mapNotNull {j->
                rootOf[j].takeIf {it>=0&&compatible(j,i)}
            }?.distinct()?.singleOrNull()?.takeIf {roots[it].complete}
        }
        val joined=linkedMapOf<Int,MutableList<Int>>();val unchanged=mutableListOf<PostGroup>()
        groups.forEachIndexed {i,group->val root=assignments[i];if(root==null)unchanged+=group else joined.getOrPut(root){mutableListOf()}.add(i)}
        val order=compareBy<Post>{it.publishedAt ?: Long.MAX_VALUE}.thenBy(::originalKey)
        return unchanged+joined.values.flatMap {indices->
            checkpoint();val posts=indices.flatMap {groups[it].posts}
            if(indices.size>1&&completeGalleryCollection(posts,checkpoint))listOf(PostGroup(posts.sortedWith(order)))else indices.map {groups[it]}
        }
    }
    internal fun galleryContains(anchor: Post,post: Post,sameMedia: (Post,Post)->Boolean,parentQualified:Boolean=false,scope:List<Post> = emptyList()): Boolean {
        if(anchor.preview||post.preview||anchor.parentId!=null||post.parentId!=null)return false
        val a=anchor.publishedAt?.takeIf {it>0} ?: return false;val b=post.publishedAt?.takeIf {it>0} ?: return false
        val distance=if(a>=b)a.toULong()-b.toULong()else b.toULong()-a.toULong()
        if(distance>UNLINKED_WINDOW.toULong()||post.media.isEmpty()||post.media.size>anchor.media.size||post.media.any {it.type!="image"||it.url==post.avatar})return false
        // Most feed records are outside this gallery's time/media window. Keep
        // the same mandatory identity proof after those cheap exclusions.
        if(!realOriginal(anchor)||!realOriginal(post))return false
        // Only layout pointers may differ in an otherwise identical caption.
        // Numbers, negation, flags, meaningful symbols and links still matter.
        fun caption(p:Post)=decoded(PostPresentation.content(p)).replace(Regex("[⬇↓↘👇\\uFE0F]+\\s*$"),"").trim()
        val text=caption(post)
        if(text.isNotBlank()) {
            val full=caption(anchor)
            val exact=tokens(text)==tokens(full)&&meaningfulSymbols.findAll(text).map {it.value}.toList()==meaningfulSymbols.findAll(full).map {it.value}.toList()&&
                urlPattern.findAll(text).map {it.value}.toList()==urlPattern.findAll(full).map {it.value}.toList()
            if(!exact&&!GalleryCaptionCopies.contains(anchor,post,scope))return false
        }
        // Low-information pictures cannot establish a post match by themselves.
        // A qualified caption or explicit, already-proven publisher parent can
        // corroborate detailed attachment observations. A captionless picture
        // alone and weak scene hashes never gain this permission.
        val weak=anchor.media.any {it.attachmentFingerprint!=null}||post.media.any {it.attachmentFingerprint!=null}
        val detailQualified=weak&&(text.isNotBlank()&&GalleryCaptionCopies.contains(anchor,post,scope)||parentQualified&&text.isBlank())
        return post.media.all {image->anchor.media.any {other->
            // A complete gallery claims that every picture is already present.
            // Detailed observations outrank a similar template/scene or a
            // looser callback when a face, number or crop has changed.
            val a=if(detailQualified)other.attachmentFingerprint ?: other.visualFingerprint else other.visualFingerprint
            val b=if(detailQualified)image.attachmentFingerprint ?: image.visualFingerprint else image.visualFingerprint
            val attachment=detailQualified&&(other.attachmentFingerprint!=null||image.attachmentFingerprint!=null)
            if(attachment&&(a?.startsWith("f2|")!=true||b?.startsWith("f2|")!=true))false
            else if(a!=null&&b!=null)VisualFrames.sameImage(a,b)
            else sameImages(anchor.copy(media=listOf(other)),post.copy(media=listOf(image)),sameMedia)
        }}
    }
    private fun collectGalleries(groups:List<PostGroup>,sameMedia:(Post,Post)->Boolean,checkpoint:()->Unit):List<PostGroup> {
        val scope=groups.flatMap {it.posts}
        val anchors=scope.filter(::galleryAnchor).sortedWith(compareByDescending<Post> {it.media.size}.thenBy(::originalKey))
        if(anchors.isEmpty())return groups
        val windows=TimeCandidates(anchors.indices.toList()){anchors[it].publishedAt}
        // Already admitted editions belong to one announcement even when each
        // supplies a different gallery or one rendition has not decoded yet.
        // They must not become competing roots for their own proven children.
        val owners=groups.flatMapIndexed {index,group->group.posts.map {originalKey(it) to index}}.toMap()
        val anchorOwners=anchors.map {owners.getValue(originalKey(it))}
        val editions=anchors.indices.groupBy {anchorOwners[it]}
        data class Root(val owner:Int,val proofs:Map<Int,Post>,val complete:Boolean)
        val roots=mutableListOf<Root>()
        val ownerRoots=IntArray(groups.size){-1}
        for(index in anchors.indices) {
            checkpoint()
            val anchor=anchors[index];val owner=anchorOwners[index]
            if(ownerRoots[owner]>=0)continue
            val nearby=windows.around(anchor.publishedAt)
            if(nearby?.any {other->
                checkpoint()
                val root=ownerRoots[anchorOwners[other]]
                root>=0&&galleryContains(roots[root].proofs.getValue(other),anchor,sameMedia)
            }==true)continue
            val cohort=editions.getValue(owner)
            val observed=cohort.flatMap {anchors[it].media}.distinctBy {it.url}
            // A bounded, private proof projection only. Source records and the
            // presentation inventory retain every original attachment/URL.
            val proofs=cohort.associateWith {if(observed.size<=48)anchors[it].copy(media=observed)else anchors[it]}
            ownerRoots[owner]=roots.size
            // Keep an overfull root visible to ambiguity checks at the edge of
            // its window. Dropping it could falsely make another root unique.
            roots+=Root(owner,proofs,nearby!=null)
        }
        if(roots.isEmpty())return groups
        val assignments=groups.mapIndexed {owner,group->
            checkpoint()
            ownerRoots[owner].takeIf {it>=0} ?: run {
                var options:Set<Int>?=null
                for(post in group.posts) {
                    checkpoint()
                    val nearby=windows.around(post.publishedAt) ?: return@mapIndexed null
                    val matches=linkedSetOf<Int>()
                    for(other in nearby) {
                        checkpoint()
                        val root=ownerRoots[anchorOwners[other]]
                        if(root>=0&&root !in matches&&(options==null||root in options)&&
                            galleryMember(roots[root].proofs.getValue(other),post,scope,sameMedia))matches+=root
                    }
                    options=options?.intersect(matches) ?: matches
                    if(options.isEmpty())return@mapIndexed null
                }
                options?.singleOrNull()?.takeIf {roots[it].complete}
            }
        }
        val joined=linkedMapOf<Int,MutableList<Post>>()
        val unchanged=mutableListOf<PostGroup>()
        groups.forEachIndexed {index,group->
            val root=assignments[index]
            if(root==null)unchanged+=group else joined.getOrPut(root){mutableListOf()}.addAll(group.posts)
        }
        val order=compareBy<Post> {it.publishedAt ?: Long.MAX_VALUE}.thenBy(::originalKey)
        return unchanged+joined.flatMap {(root,posts)->
            if(posts.size<=MAX_EDITIONS)listOf(PostGroup(posts.sortedWith(order)))
            else groups.filterIndexed {index,_->assignments[index]==root}
        }
    }
    private fun own(post: Post,account: Follow): Boolean {
        if(post.platform!=account.target.platform||account.target.kind!=TargetKind.PROFILE||post.parentId!=null||post.preview)return false
        val postUri=uri(post.canonicalUrl) ?: return false
        val accountUri=uri(account.target.canonicalUrl) ?: return false
        if(post.platform in ExpandedRoutes.federated) {
            if(origin(postUri)!=origin(accountUri))return false
        }else if(SocialLinkHosts.platform(post.canonicalUrl)!=post.platform||SocialLinkHosts.platform(account.target.canonicalUrl)!=post.platform)return false
        val parts=postUri.path.orEmpty().trim('/').split('/')
        val profile=accountUri.path.orEmpty().trim('/').split('/')
        val named=profile.firstOrNull().orEmpty().removePrefix("@")
        fun same(a: String?,b: String)=b.isNotBlank()&&a?.removePrefix("@").equals(b,true)
        // A display name is never proof for an opaque post ID.
        return when(post.platform) {
            Platform.INSTAGRAM -> PostAuthorAccounts.target(post)?.identity?.equals(named,true)==true
            Platform.X -> parts.size>=3&&parts[1] in setOf("status","statuses")&&same(parts[0],named)
            Platform.BLUESKY -> parts.size==4&&parts[0]=="profile"&&parts[2]=="post"&&profile.size==2&&same(parts[1],profile[1])
            Platform.THREADS -> parts.size>=3&&parts[1] in setOf("post","t")&&same(parts[0],named)
            Platform.TIKTOK -> parts.size>=3&&parts[1]=="video"&&same(parts[0],named)
            Platform.MASTODON -> parts.size==2&&parts[0].startsWith('@')&&same(parts[0],named)||parts.size==4&&parts[0]=="users"&&parts[2]=="statuses"&&same(parts[1],named)
            Platform.PIXELFED -> parts.size==3&&parts[0]=="p"&&same(parts[1],named)
            Platform.TRUTH_SOCIAL -> parts.size==2&&parts[0].startsWith('@')&&same(parts[0],named)
            Platform.TELEGRAM -> parts.filterNot {it=="s"}.let {it.size==2&&same(it[0],profile.filterNot {p->p=="s"}.firstOrNull().orEmpty())}
            Platform.GAB -> parts.size==3&&parts[1]=="posts"&&same(parts[0],named)
            Platform.FACEBOOK -> parts.size==3&&parts[1]=="posts"&&same(parts[0],runCatching {DarwinRoutes.queryValue(accountUri,"id")}.getOrNull() ?: profile.lastOrNull().orEmpty())
            Platform.TUMBLR -> {
                fun blog(value: URI): String?=value.host.lowercase().takeIf {it.endsWith(".tumblr.com")&&it !in setOf("www.tumblr.com","assets.tumblr.com") }?.removeSuffix(".tumblr.com")
                val expected=blog(accountUri) ?: named.takeIf {it !in setOf("", "blog", "dashboard", "explore")}
                val author=blog(postUri) ?: parts.firstOrNull()?.takeIf {parts.size>=3&&parts[1].all(Char::isDigit)}
                expected!=null&&same(author,expected)
            }
            else -> false
        }
    }
    private fun decoded(value: String): String {
        var result=value
        repeat(2){result=org.jsoup.parser.Parser.unescapeEntities(result,false)}
        return invisible.replace(Normalizer.normalize(result,Normalizer.Form.NFKC),"").replace('’','\'').replace('‘','\'')
    }
    private fun tokens(value: String)=CrossPostTokens.read(value)
    private fun normalizedUrl(value: String)=CrossPostFusion.normalizedUrl(value){normalizeUrl(value)}
    /** Additional link-inventory entries for actual media are transport data.
     * A literal publisher link or a social work URL remains editorial evidence. */
    private fun enclosureLinks(post:Post,literal:Set<String>):Set<String> {
        val supplied=post.links.orEmpty().take(16).toSet()
        if(supplied.isEmpty())return emptySet()
        val media=post.media.take(12).flatMap {listOfNotNull(it.url,it.preview)}
        return supplied.filter {link->media.any {it==link||blueskyEnclosure(it)?.let {key->key==blueskyEnclosure(link)}==true}}.mapNotNull(::normalizedUrl)
            .filter {it !in literal&&(SocialLinkHosts.platform(it)==null||ImageAssetIdentity.key(it)!=null)}.toSet()
    }
    // These are two renditions of the same declared enclosure, not competing
    // article destinations. This classification never suppresses an attachment
    // or transfers pixel/signature validation between the files.
    private fun blueskyEnclosure(value:String):String? {
        val url=value.toHttpUrlOrNull() ?: return null
        if(!url.isHttps||url.host!="cdn.bsky.app"||url.port!=443||url.username.isNotEmpty()||url.password.isNotEmpty()||url.query!=null||url.fragment!=null)return null
        return Regex("/img/(?:feed_thumbnail|feed_fullsize)/plain/(did:plc:[a-z2-7]{24})/(b[a-z2-7]{30,120})(?:@(?:jpeg|png|webp))?")
            .matchEntire(url.encodedPath)?.let {it.groupValues[1]+"/"+it.groupValues[2]}
    }
    private fun normalizeUrl(value: String): String? {
        val clean=decoded(value).trim()
        val alias=SocialLinkHosts.canonical(clean) ?: clean
        val parsed=alias.toHttpUrlOrNull()?.takeIf {it.isHttps&&it.username.isEmpty()&&it.password.isEmpty()} ?: return null
        val builder=parsed.newBuilder().fragment(null)
        parsed.queryParameterNames.filter {it.startsWith("utm_",true)||it.lowercase() in setOf("fbclid","gclid","dclid","igshid","mc_cid","mc_eid")}.forEach(builder::removeAllQueryParameters)
        return builder.build().toString()
    }
    private fun destination(value: String): Boolean {
        if(SocialLinkHosts.needsExpansion(value))return false
        val parsed=value.toHttpUrlOrNull() ?: return false
        val platform=SocialLinkHosts.platform(value)
        if(platform!=null&&!ContentIdentity.key(platform,value).startsWith("post:"))return false
        return parsed.encodedPath!="/"||parsed.querySize>0
    }
    /** Feed enclosures often link back to their own post using another canonical
     * spelling. A trailing slash, social hostname alias or share parameter does
     * not turn that attribution into a competing article destination. Compare
     * platform identities, keeping other posts and federated origins distinct. */
    private fun linksToOriginal(value: String,post: Post): Boolean {
        val source=uri(value) ?: return false;val actual=uri(post.canonicalUrl) ?: return false
        val frontend=post.provenance?.source
        val acquiredAlias=post.platform !in ExpandedRoutes.federated&&frontend?.platform==post.platform&&DarwinRoutes.matches(source,frontend.root)
        val same=if(post.platform in ExpandedRoutes.federated)origin(source)==origin(actual)else SocialLinkHosts.platform(value)==post.platform||acquiredAlias
        return same&&ContentIdentity.key(post.platform,value)==ContentIdentity.key(post.platform,post.canonicalUrl)
    }
    internal fun originalLink(value:String,post:Post)=linksToOriginal(value,post)
    private fun publisherOwner(post: Post,accounts: Map<Platform,List<Pair<String,Follow>>>,memberships: Map<String,Set<String>>):String? {
        val eligible=accounts[post.platform].orEmpty()
        val pathOwners=eligible.filter {own(post,it.second)}.map {it.first}.distinct()
        val sources=memberships[originalKey(post)].orEmpty()
        // An opaque post ID cannot name its author. Exact local subscription
        // memberships can still prove which explicitly linked feed supplied it;
        // conflicting source bundles do not lower the content threshold.
        val sourceOwners=eligible.filter {(_,follow)->
            val validOrigin=if(post.platform in ExpandedRoutes.federated) {
                val actual=uri(post.canonicalUrl);val source=uri(follow.target.canonicalUrl)
                actual!=null&&source!=null&&origin(actual)==origin(source)
            }else SocialLinkHosts.platform(post.canonicalUrl)==post.platform
            follow.target.kind==TargetKind.PROFILE&&follow.id in sources&&validOrigin
        }.map {it.first}.distinct()
        // Legacy/case-alias subscriptions may name the same public account in
        // different local bundles. A list's first entry is not identity proof.
        // Its actual feed membership can disambiguate those matching accounts;
        // a curator's feed must never override an independently named author.
        return when(pathOwners.size) {
            0->sourceOwners.singleOrNull()
            1->pathOwners.single()
            else->pathOwners.intersect(sourceOwners.toSet()).singleOrNull()
        }
    }
    /** The same original was supplied by distinct followed profile feeds. This
     * proves distribution only, never common control or a preferred author.
     * Keep legacy aliases of one profile and unrelated declared authors out. */
    private fun sharedFeedOwners(post:Post,eligible:List<Pair<String,Follow>>,sources:Set<String>):Set<String> {
        if(post.platform!=Platform.INSTAGRAM||sources.size !in 2..16||!PostAuthorAccounts.valid(post))return emptySet()
        val proof=post.provenance ?: return emptySet()
        if(proof.source.platform!=Platform.INSTAGRAM||proof.source.frontend!="rss-bridge"||proof.source.role!=SourceRole.ALTERNATE)return emptySet()
        val root=proof.source.root.toHttpUrlOrNull() ?: return emptySet()
        val final=proof.finalUrl.toHttpUrlOrNull() ?: return emptySet()
        if(!root.isHttps||!final.isHttps||root.host!=final.host||root.port!=final.port||
            root.username.isNotEmpty()||root.password.isNotEmpty()||root.query!=null||root.fragment!=null||
            final.username.isNotEmpty()||final.password.isNotEmpty()||final.fragment!=null||
            final.encodedPath.trimEnd('/') !in setOf(root.encodedPath.trimEnd('/'),root.encodedPath.trimEnd('/')+"/index.php"))return emptySet()
        if(final.queryParameterValues("bridge")!=listOf("Instagram")||final.queryParameterValues("context")!=listOf("Username"))return emptySet()
        val username=final.queryParameterValues("u").singleOrNull() ?: return emptySet()
        val declared=PostAuthorAccounts.instagram(username)?.profileUrl?.lowercase(Locale.ROOT) ?: return emptySet()
        val feeds=eligible.filter {it.second.id in sources&&it.second.target.kind==TargetKind.PROFILE}
        if(feeds.size!=sources.size)return emptySet()
        val profiles=feeds.map {(_,follow)->PostAuthorAccounts.target(Platform.INSTAGRAM,PostAuthorAccount(follow.target.canonicalUrl))?.canonicalUrl?.lowercase(Locale.ROOT) ?: return emptySet()}
        if(profiles.distinct().size!=profiles.size||declared !in profiles)return emptySet()
        val actual=PostAuthorAccounts.target(post)?.canonicalUrl?.lowercase(Locale.ROOT)
        if(actual!=null&&actual !in profiles)return emptySet()
        return feeds.mapTo(linkedSetOf()){it.first}.takeIf {it.size>=2}.orEmpty()
    }
    private fun features(post: Post,accounts: Map<Platform,List<Pair<String,Follow>>>,memberships: Map<String,Set<String>>): Features {
        val eligible=accounts[post.platform].orEmpty()
        val sources=memberships[originalKey(post)].orEmpty()
        val owner=publisherOwner(post,accounts,memberships)
        val bounded=post.body.length.toLong()+post.title.length<=MAX_TEXT
        val content=if(bounded) {
            val body=decoded(post.body);val title=decoded(post.title)
            // Decode cached source escapes before presentation, while preserving
            // distinct URL path/query case, signs and symbols. Token equality
            // alone cannot prove that a headline is an echo of its body.
            decoded(PostPresentation.content(if(title==post.title&&body==post.body)post else post.copy(title=title,body=body)))
        }else ""
        val plain=PostPresentation.proseWithoutLinks(content).trim()
        val wordTokens=tokens(plain)
        val text=wordTokens.joinToString(" ")
        val untagged=trailingTags.replace(plain,"")
        val base=if(untagged==plain)text else tokens(untagged).joinToString(" ")
        val literalLinks=PostPresentation.destinationLabels(content).mapNotNull(::normalizedUrl).toSet()
        val urls=(post.links.orEmpty().take(16).filterNot {escapedEntityTag(post,it)}.mapNotNull(::normalizedUrl)+literalLinks).toSet()
        val enclosures=enclosureLinks(post,literalLinks)
        val media=post.media.take(12).mapNotNull {if(it.type=="image")ImageAssetIdentity.key(it.url) ?: normalizedUrl(it.url)else normalizedUrl(it.url)}.toSet()
        return Features(post,owner,text,base,wordTokens,wordTokens.filter {it.any(Char::isDigit)},wordTokens.filter {it in negations},meaningfulSymbols.findAll(plain).joinToString(""){it.value},urls,
            // A literal non-social site address can itself be the announced
            // resource. Unmentioned generic homepages from attachment lists
            // remain weak evidence, as do profile/navigation destinations.
            urls.filter {it !in enclosures&&(destination(it)||it in literalLinks&&SocialLinkHosts.platform(it)==null)&&it!=normalizedUrl(post.canonicalUrl)&&!linksToOriginal(it,post)}.toSet(),media,Regex("(?:…|\\.\\.\\.)\\s*$").containsMatchIn(plain),
            realOriginal(post),normalizedUrl(post.canonicalUrl),originalAccount(post),curator(post),clipIds(post),eligible.filter {it.second.id in sources}.mapTo(linkedSetOf()){it.second.id},null,sharedFeedOwners(post,eligible,sources))
    }
    private fun sharedFeedAnnouncement(a:Features,b:Features):Boolean {
        if(!(b.owner!=null&&b.owner in a.sharedFeedOwners||a.owner!=null&&a.owner in b.sharedFeedOwners))return false
        if(a.post.platform==b.post.platform||!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||
            a.post.recoveredArchive!=null||b.post.recoveredArchive!=null||a.truncated||b.truncated||
            a.post.title.length.toLong()+a.post.body.length>4096||b.post.title.length.toLong()+b.post.body.length>4096||
            a.post.media.size !in 1..64||b.post.media.size !in 1..64||a.text.length<80||a.tokens.size !in 12..256||a.tokens.toSet().size<8)return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        fun concrete(row:Features)=row.destinations.filterNot {nitterMentionLink(row.post,it)}.toSet()
        if(kotlin.math.abs(x-y)>600_000||concrete(a)!=concrete(b)||!referenceIntegrity(a.post)||!referenceIntegrity(b.post)||!completeCopyText(a,b))return false
        // Complete literal captions have no unmatched response framing. The
        // longer passage aligner's minimum length is not an admission rule here.
        return PostPresentation.comparableContent(a.post)==PostPresentation.comparableContent(b.post)||
            AnnouncementEditions.composeMentionMarks(listOf(a.post,b.post))!=null
    }
    private fun explicit(a: Features,b: Features): Boolean {
        return a.urls.any {linksToOriginal(it,b.post)}||b.urls.any {linksToOriginal(it,a.post)}
    }
    private fun matches(a: Features,b: Features,sameMedia: (Post,Post)->Boolean,repeated: Boolean=false): Boolean {
        if(a.post.platform==b.post.platform&&!repeated||a.post.parentId!=null||b.post.parentId!=null||a.post.preview||b.post.preview||!a.validOriginal||!b.validOriginal)return false
        val linked=repeated||a.owner!=null&&a.owner==b.owner
        val reference=linked&&explicit(a,b)
        val timeA=a.post.publishedAt;val timeB=b.post.publishedAt
        if((timeA==null||timeB==null)&&!reference)return false
        val distance=if(timeA==null||timeB==null)0uL else if(timeA>=timeB)timeA.toULong()-timeB.toULong()else timeB.toULong()-timeA.toULong()
        if(distance>(if(linked)WINDOW else UNLINKED_WINDOW).toULong())return false
        if(a.text.isBlank()||b.text.isBlank())return false
        if(a.numbers!=b.numbers||a.negatives!=b.negatives)return false
        if(a.symbols!=b.symbols&&!AttachmentCaptions.equivalent(a.post,b.post))return false
        if(a.text==b.text&&!completeCopyText(a,b))return false
        if(a.destinations.isNotEmpty()&&b.destinations.isNotEmpty()&&a.destinations!=b.destinations) {
            // Different opaque campaign codes do not establish different claims.
            // Only a complete, distinctive caption from explicitly linked accounts,
            // with media and a close timestamp, can supply the missing corroboration.
            // Every original URL stays in the collected editions and link inventory.
            val changed=(a.destinations-b.destinations)+(b.destinations-a.destinations)
            val campaignCopies=linked&&!a.truncated&&!b.truncated&&a.text==b.text&&a.text.length>=160&&a.tokens.size>=24&&a.tokens.toSet().size>=12&&
                distance<=3_600_000uL&&a.post.media.isNotEmpty()&&b.post.media.isNotEmpty()&&changed.all(::opaqueLink)
            if(!campaignCopies)return false
        }
        val corroborated=a.destinations.intersect(b.destinations).isNotEmpty()||a.media.intersect(b.media).isNotEmpty()
        if(a.text==b.text) {
            val length=a.text.length;val count=a.tokens.size;val distinct=a.tokens.toSet().size
            if(linked&&shortPictureCaptionPair(a,b))return true
            if(linked&&length>=80&&count>=10||length>=160&&count>=24&&distinct>=12||corroborated&&length>=80&&count>=12&&distinct>=8)return true
            // A linked publisher can distribute one short announcement with
            // different pictures or video opening frames. Collect those close
            // editions without claiming their attachments are identical. The
            // whole caption, symbols and destinations must still agree; retain
            // every distinct attachment and original discussion. Pairwise and
            // ambiguity checks in group() prevent a chain of recurring slogans.
            if(linked&&!a.truncated&&!b.truncated&&timeA!=null&&timeA>0&&timeB!=null&&timeB>0&&
                a.post.media.isNotEmpty()&&b.post.media.isNotEmpty()&&
                (length>=12&&count>=3&&distinct>=3&&distance<=600_000uL||
                    length>=24&&count>=5&&distinct>=5&&distance<=1_800_000uL))return true
            // Short complete captions can still be specific cross-posts. Require
            // independently linked accounts plus image identity; an avatar,
            // common article or short slogan is never enough. This callback is
            // local evidence from already-decoded media, not another request.
            if(linked&&!a.truncated&&!b.truncated&&timeA!=null&&timeA>0&&timeB!=null&&timeB>0&&distance<=UNLINKED_WINDOW.toULong()&&length>=12&&count>=3&&distinct>=3&&sameImages(a.post,b.post,sameMedia))return true
            // Some public readers supply a caption without its media. A complete
            // distinctive seven-word caption, from the same linked person and
            // within ten minutes, is stronger evidence than its arbitrary byte
            // length. Existing mutual/per-platform ambiguity checks still apply.
            return linked&&!a.truncated&&!b.truncated&&timeA!=null&&timeB!=null&&distance<=600_000uL&&
                (length>=48&&count>=7&&distinct>=7||length>=35&&count>=8&&distinct>=8)&&
                (a.post.media.isEmpty()||b.post.media.isEmpty())
        }
        // Hashtag-only presentation adaptations are permitted for linked accounts.
        // Arbitrary word substitutions (including opposite claims) never qualify.
        if(linked&&a.base==b.base&&a.base.length>=80&&tokens(a.base).size>=10)return true
        if(linked&&distance<=600_000uL&&CaptionAliases.equivalent(a.post,b.post))return true
        if(!corroborated)return false
        val short=if(a.tokens.size<=b.tokens.size)a else b;val long=if(short===a)b else a
        // A public reader can visibly truncate a post. Require an explicit marker,
        // substantial exact prefix, and an independent matching URL/media record.
        return short.truncated&&short.text.length>=120&&short.tokens.size>=20&&short.tokens.size>=long.tokens.size*.65&&
            long.tokens.take(short.tokens.size)==short.tokens
    }
    private fun sameImages(a: Post,b: Post,sameMedia: (Post,Post)->Boolean): Boolean {
        val left=a.media.filter {it.type=="image"}.take(12);val right=b.media.filter {it.type=="image"}.take(12)
        if(left.isEmpty()||right.isEmpty())return false
        val urls=left.mapNotNull {normalizedUrl(it.url)}.toSet()
        return right.mapNotNull {normalizedUrl(it.url)}.any {it in urls}||left.any {x->right.any {y->ImageAssetIdentity.same(x,y)||VisualFrames.same(x.visualFingerprint,y.visualFingerprint)||VisualFrames.sameImage(x.visualFingerprint,y.visualFingerprint)}}||sameMedia(a.copy(media=left),b.copy(media=right))
    }
    private fun realOriginal(post: Post): Boolean {
        val url=uri(post.canonicalUrl) ?: return false
        if(post.platform==Platform.RSS)return true
        if(post.platform in ExpandedRoutes.federated)return ContentIdentity.key(post.platform,post.canonicalUrl).startsWith("post:")
        return SocialLinkHosts.platform(url.toString())==post.platform&&ContentIdentity.key(post.platform,post.canonicalUrl).startsWith("post:")
    }
    private fun copyImages(a: Post,b: Post,sameMedia: (Post,Post)->Boolean): Boolean {
        if(a.media.none {it.type=="image"}||b.media.none {it.type=="image"})return false
        return sameImages(a.copy(media=a.media.filter {normalizedUrl(it.url)!=a.avatar?.let(::normalizedUrl)}),
            b.copy(media=b.media.filter {normalizedUrl(it.url)!=b.avatar?.let(::normalizedUrl)}),sameMedia)
    }
    private fun completeCopyText(a: Features,b: Features): Boolean {
        if(a.text.isBlank()||a.text!=b.text||a.numbers!=b.numbers||a.negatives!=b.negatives||a.symbols!=b.symbols&&!AttachmentCaptions.equivalent(a.post,b.post))return false
        // A question is not silently changed into an assertion. Ignore URL query
        // punctuation here; destinations are compared separately below.
        fun questions(post: Post)=Regex("[?]").findAll(PostPresentation.proseWithoutLinks(PostPresentation.content(post))).joinToString(""){it.value}
        return questions(a.post)==questions(b.post)
    }
    /** Presentation-only fallback for already admitted literal versions. It
     * retains every punctuation variant as an attributed block; it does not
     * lower any candidate, ownership, media or time threshold in group(). */
    internal fun literalCaptionVersions(posts:List<Post>):Boolean {
        if(posts.size !in 2..MAX_EDITIONS||posts.any {it.preview||it.parentId!=null||!onlyOpaqueOrOriginalLinks(it)})return false
        val first=features(posts.first(),emptyMap(),emptyMap())
        if(first.tokens.size>=20&&first.text.length>=120)return false
        return first.text.length>=12&&first.tokens.size>=3&&first.tokens.distinct().size>=3&&
            posts.all {post->val value=if(post===posts.first())first else features(post,emptyMap(),emptyMap());value.validOriginal&&!value.truncated&&completeCopyText(first,value)}
    }
    /** Presentation only after collection. Word boundaries, claims, questions,
     * symbols and real destinations still use the existing literal checks.
     * Compact identity removes spacing only, never punctuation or authored words. */
    fun formattingCaptionKey(post:Post):String? {
        if(post.body.length.toLong()+post.title.length>MAX_TEXT||!onlyOpaqueOrOriginalLinks(post))return null
        return PostPresentation.referenceFreeCaption(PostPresentation.content(post)).filterNot {it.isWhitespace()||Character.isSpaceChar(it)}
    }
    fun formattingCaptionCopies(posts:List<Post>):Boolean=CrossPostFusion.withPrepared {
        literalCaptionVersions(posts)&&posts.map(::formattingCaptionKey).let {it.none {v->v==null}&&it.distinct().size==1}
    }
    /** Portable content evidence for a complete compact caption whose second
     * extraction omitted every attachment. Never account or media equality. */
    private fun compactFacebookAlias(a:Features,b:Features):Boolean {
        if(a.post.platform!=Platform.FACEBOOK||b.post.platform!=Platform.FACEBOOK||!a.validOriginal||!b.validOriginal||
            a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||a.truncated||b.truncated||
            a.post.publishedAt?.let {it>0&&it==b.post.publishedAt}!=true||a.post.media.isEmpty()==b.post.media.isEmpty()||
            a.text.length<35||a.tokens.size<8||a.tokens.distinct().size<8||a.destinations!=b.destinations||!completeCopyText(a,b))return false
        fun supplied(p:Post)=p.recoveredArchive==null&&p.provenance?.source?.let {it.platform==Platform.FACEBOOK&&it.role!=SourceRole.CACHE}==true
        fun label(p:Post)=p.author.takeIf {it.length<=300}?.let {TextWhitespace.collapse(decoded(it)).trim().lowercase(java.util.Locale.ROOT)}
        val author=label(a.post)
        return !author.isNullOrBlank()&&author==label(b.post)&&supplied(a.post)&&supplied(b.post)
    }
    private val facebookNumericId=Regex("[0-9]{5,40}")
    private val facebookVanity=Regex("[A-Za-z][A-Za-z0-9.]{0,99}")
    private val facebookOpaqueId=Regex("pfbid[A-Za-z0-9]{12,160}")
    /** Portable literal/picture evidence for saved editions, never an account
     * identifier mapping. Live admission below additionally needs the exact
     * supplying subscription and its existing publisher binding. */
    private fun facebookPictureCaptionCopy(a:Features,b:Features):Boolean {
        if(a.post.platform!=Platform.FACEBOOK||b.post.platform!=Platform.FACEBOOK||!a.validOriginal||!b.validOriginal||
            a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||a.truncated||b.truncated||
            a.post.recoveredArchive!=null||b.post.recoveredArchive!=null||
            a.post.canonicalUrl.length>512||b.post.canonicalUrl.length>512||
            a.post.publishedAt?.let {it>0&&it==b.post.publishedAt}!=true||
            a.post.title.length.toLong()+a.post.body.length>256||b.post.title.length.toLong()+b.post.body.length>256||
            a.text.length !in 12..80||a.tokens.size !in 3..7||a.tokens.distinct().size<3||
            a.destinations!=b.destinations||!completeCopyText(a,b))return false
        fun form(post:Post):Int? {
            val url=uri(post.canonicalUrl) ?: return null
            if(url.port!=-1&&url.port!=443||url.rawQuery!=null||url.rawFragment!=null)return null
            val parts=url.path.trim('/').split('/')
            if(parts.size!=3||parts[1]!="posts")return null
            return when {
                facebookNumericId.matches(parts[0])&&facebookNumericId.matches(parts[2])->0
                facebookVanity.matches(parts[0])&&facebookOpaqueId.matches(parts[2])->1
                else->null
            }
        }
        val firstForm=form(a.post) ?: return false;val secondForm=form(b.post) ?: return false
        if(firstForm==secondForm)return false
        fun literal(post:Post)=Normalizer.normalize(TextWhitespace.collapse(decoded(PostPresentation.content(post))).trim(),Normalizer.Form.NFC)
        fun author(post:Post)=post.author.takeIf {it.length in 1..300}?.let {Normalizer.normalize(TextWhitespace.collapse(decoded(it)).trim(),Normalizer.Form.NFC).lowercase(Locale.ROOT)}
        val label=author(a.post)
        if(label.isNullOrBlank()||label!=author(b.post)||literal(a.post)!=literal(b.post))return false
        val first=singlePhotograph(a.post) ?: return false;val second=singlePhotograph(b.post) ?: return false
        return VisualFrames.sameImage(first,second)
    }
    /** Fold two observed representations before they compete for another
     * platform's counterpart, without asserting common account control. */
    private fun observedFacebookAlias(a:Features,b:Features):Boolean =
        a.post.platform==Platform.FACEBOOK&&b.post.platform==Platform.FACEBOOK&&a.owner!=null&&a.owner==b.owner&&
            a.suppliedBy.any {it in b.suppliedBy}&&facebookPictureCaptionCopy(a,b)
    private fun copyMatch(a: Features,b: Features,sameMedia: (Post,Post)->Boolean): Boolean {
        if(commentCopies(a,b))return true
        if(a.post.parentId!=null||b.post.parentId!=null||a.post.preview||b.post.preview||a.truncated||b.truncated||!a.validOriginal||!b.validOriginal)return false
        val reference=explicit(a,b)
        val ownUrls=listOfNotNull(a.canonical,b.canonical).toSet()
        fun external(urls: Set<String>)=urls.filterNot {it in ownUrls||linksToOriginal(it,a.post)||linksToOriginal(it,b.post)}.toSet()
        val left=external(a.destinations);val right=external(b.destinations)
        if(left.isNotEmpty()&&right.isNotEmpty()&&left!=right)return false
        val images=copyImages(a.post,b.post,sameMedia)
        val clips=a.clips.intersect(b.clips).isNotEmpty()
        // Video-only identity may corroborate a substantial caption, but cannot
        // stand in for two different explicitly attached still-image galleries.
        fun stills(post: Post)=post.media.any {it.type=="image"&&clipIds(post.copy(media=listOf(it))).isEmpty()}
        val sharedMedia=images||clips&&!(stills(a.post)&&stills(b.post))
        val timeA=a.post.publishedAt?.takeIf {it>0};val timeB=b.post.publishedAt?.takeIf {it>0}
        val distance=if(timeA==null||timeB==null)null else if(timeA>=timeB)timeA.toULong()-timeB.toULong()else timeB.toULong()-timeA.toULong()
        // A separately reencoded copy can be published days later. A strong
        // picture observation plus long, identical surrounding prose supports
        // bounded credit-name/handle formatting, not an account linkage claim.
        if(images&&distance!=null&&distance<=MAX_COPY_WINDOW.toULong()&&CaptionAliases.equivalent(a.post,b.post,mediaConfirmed=true))return true
        // A local wording edit can be one announcement if the same actual
        // picture corroborates it. Unlike equivalence, weaving preserves every
        // differing fragment with its exact source. Numerical/negative/symbol
        // and destination changes still use the existing conservative paths.
        if(images&&distance!=null&&distance<=600_000uL&&a.numbers==b.numbers&&a.negatives==b.negatives&&a.symbols==b.symbols&&
            CaptionWeave.matches(a.post,b.post))return true
        if(a.text==b.text&&!completeCopyText(a,b))return false
        if(completeCopyText(a,b)) {
            val length=a.text.length;val count=a.tokens.size;val distinct=a.tokens.toSet().size
            // Portable content evidence for independently captured Facebook
            // aliases: a distinctive complete caption at the exact same
            // publication instant. This does not assert common account control;
            // keep both source identities and every attachment in saves too.
            if(a.post.platform==Platform.FACEBOOK&&b.post.platform==Platform.FACEBOOK&&timeA!=null&&timeA==timeB) {
                if(length>=80&&count>=12&&distinct>=8)return true
                if(compactFacebookAlias(a,b))return true
            }
            val substantial=length>=160&&count>=24&&distinct>=12
            val specific=length>=80&&count>=12&&distinct>=8
            if(substantial&&(reference||sharedMedia||distance!=null&&distance<=MAX_COPY_WINDOW.toULong()))return true
            if(specific&&(reference||sharedMedia))return true
            return length>=35&&count>=6&&distinct>=6&&(reference||images&&distance!=null&&distance<=MAX_COPY_WINDOW.toULong())
        }
        if(distance==null||distance>MAX_REPEAT_WINDOW.toULong()||!(images||clips||reference))return false
        return CrossPostFusion.copiedCore(a.post,b.post)||images&&CrossPostFusion.mediaMatched(a.post,b.post)
    }
    private fun commentCopies(a:Features,b:Features):Boolean {
        val account=declaredCommentAccount(a.post) ?: return false
        if(account!=declaredCommentAccount(b.post)||a.post.preview||b.post.preview||!completeCopyText(a,b)||a.destinations!=b.destinations)return false
        val body=tokens(decoded(a.post.body))
        if(body.size<24||body.toSet().size<12||a.post.body.length<160)return false
        val first=a.post.publishedAt?.takeIf {it>0} ?: return false
        val second=b.post.publishedAt?.takeIf {it>0} ?: return false
        return kotlin.math.abs(first-second)<=600_000
    }
    private fun fusionMatch(a: Features,b: Features,sameMedia: (Post,Post)->Boolean,repeated: Boolean=false): Boolean {
        if(a.post.platform==b.post.platform&&!repeated||a.post.parentId!=null||b.post.parentId!=null||a.post.preview||b.post.preview||!a.validOriginal||!b.validOriginal)return false
        if(a.text==b.text&&!completeCopyText(a,b))return false
        if(!repeated&&(a.owner==null||a.owner!=b.owner))return false
        val timeA=a.post.publishedAt ?: return false;val timeB=b.post.publishedAt ?: return false
        val distance=if(timeA>=timeB)timeA.toULong()-timeB.toULong()else timeB.toULong()-timeA.toULong()
        if(distance>WINDOW.toULong())return false
        if(quotedCreditContext(a,b)&&AnnouncementEditions.composeQuotedCredits(listOf(a.post,b.post))!=null)return true
        if(!repeated&&acronymReferenceFusion(listOf(a.post,b.post))!=null)return true
        if(!repeated&&distance<=600_000uL&&!a.truncated&&!b.truncated&&
            RecordingAnnouncements.compose(listOf(a.post,b.post))!=null)return true
        if(!repeated&&distance<=600_000uL&&fieldCaptionMatch(a,b,sameMedia))return true
        if(!repeated&&distance<=600_000uL&&headingMatch(a,b,sameMedia))return true
        // Linked publishers often make a small literal wording edit while
        // distributing one announcement. The strict aligner preserves every
        // variant and rejects changed claims/names. Do not make this route
        // wait for an image download when the complete long passage itself
        // supplies corroboration; destinations and the tight clock must agree.
        if(!repeated&&wordingEdit(a,b))return true
        if(!repeated&&resourceAnnouncement(a,b))return true
        if(!repeated&&corroboratedPassage(a,b,sameMedia))return true
        if(!repeated&&('@' in a.post.body||'@' in a.post.title||'@' in b.post.body||'@' in b.post.title)&&
            AnnouncementEditions.composeReferenceNames(listOf(a.post,b.post))!=null&&pictureReferenceContext(a,b))return true
        // A specific shared article destination can corroborate a substantial
        // caption too. Neither a common URL nor image alone establishes a match.
        if(!repeated&&a.destinations.intersect(b.destinations).isEmpty()&&!sameImages(a.post,b.post,sameMedia))return false
        return CrossPostFusion.matchesWithContext(a.post,b.post)
    }
    private fun fieldCaptionMatch(a:Features,b:Features,sameMedia:(Post,Post)->Boolean):Boolean {
        if(a.post.media.isEmpty()||b.post.media.isEmpty()||a.numbers!=b.numbers||a.negatives!=b.negatives||a.symbols!=b.symbols||a.destinations!=b.destinations)return false
        val (left,right)=CaptionFieldBlocks.bodyEditions(a.post,b.post) ?: return false
        val first=features(left,emptyMap(),emptyMap()).copy(owner=a.owner)
        val second=features(right,emptyMap(),emptyMap()).copy(owner=b.owner)
        // Only a complete literal body may reuse the established linked short
        // caption route. The extra title never authorizes general containment,
        // changed claims, missing media or identity inferred from a label.
        return first.text.length<120&&first.tokens.size<20&&completeCopyText(first,second)&&
            CrossPostFusion.compatibleIntroductions(PostPresentation.text(a.post).title,PostPresentation.text(b.post).title)&&matches(first,second,sameMedia)
    }
    internal fun fieldCaptionComposition(first:Post,second:Post):Boolean {
        val a=features(first,emptyMap(),emptyMap()).copy(owner="saved-field-editions")
        val b=features(second,emptyMap(),emptyMap()).copy(owner="saved-field-editions")
        val x=first.publishedAt?.takeIf {it>0} ?: return false
        val y=second.publishedAt?.takeIf {it>0} ?: return false
        return kotlin.math.abs(x-y)<=600_000&&fieldCaptionMatch(a,b){_,_->false}
    }
    private fun headingMatch(a:Features,b:Features,sameMedia:(Post,Post)->Boolean):Boolean =
        AnnouncementHeadings.matches(a.post,b.post) {
            fun concrete(row:Features)=(editorialLinks(row.post)+PostPresentation.destinationLabels(PostPresentation.content(row.post)).toSet()).filterNot {opaqueLink(it)||linksToOriginal(it,row.post)||nitterMentionLink(row.post,it)}.map {value->
                value.toHttpUrlOrNull()?.let {it.newBuilder().host(it.host.removePrefix("www.")).build().toString()} ?: value
            }.toSet()
            val left=concrete(a);val right=concrete(b)
            a.numbers==b.numbers&&a.negatives==b.negatives&&a.symbols==b.symbols&&
                (left.isEmpty()||right.isEmpty()||left==right)&&sameAnnouncementArtwork(a.post,b.post,sameMedia)
        }
    internal fun nitterMentionLink(post:Post,value:String):Boolean {
        val source=post.provenance?.source ?: return false
        if(post.platform!=Platform.X||source.frontend!="nitter"||PostPresentation.destinationLabels(PostPresentation.content(post)).any {it==value})return false
        val url=uri(value) ?: return false
        if(!DarwinRoutes.matches(url,source.root)||url.rawQuery!=null||url.fragment!=null)return false
        val handle=url.path.trim('/').takeIf {it.matches(Regex("[A-Za-z0-9_]{1,15}"))} ?: return false
        return Regex("(?<![\\p{L}\\p{N}_])@${Regex.escape(handle)}(?![A-Za-z0-9_])",RegexOption.IGNORE_CASE).containsMatchIn(post.body)
    }
    /** Matching cover art can corroborate a specific announcement headline.
     * It does not establish equal recordings: every playable edition is kept. */
    private fun sameAnnouncementArtwork(a:Post,b:Post,sameMedia:(Post,Post)->Boolean,nearby:Boolean=false):Boolean {
        fun frames(post:Post)=post.media.take(12).mapNotNull {item->when(item.type) {
            "image"->item
            "video"->item.preview?.let {item.copy(url=it,type="image")}
            else->null
        }}
        val left=frames(a);val right=frames(b)
        if(left.any {x->right.any {y->
            val first=x.attachmentFingerprint ?: x.visualFingerprint;val second=y.attachmentFingerprint ?: y.visualFingerprint
            // Scene resemblance is sufficient only for this corroborated
            // announcement route. Attachment suppression continues to require
            // its separate detailed equality proof.
            if(first!=null&&second!=null)VisualFrames.sameImage(first,second)||VisualFrames.same(first,second,nearbyFrame=nearby)
            else x.url==y.url||ImageAssetIdentity.same(x,y)
        }})return true
        return sameImages(a,b,sameMedia)
    }
    /** A media-free extraction can share supporting comparison evidence with
     * its directly proven, literal same-source edition. This never copies an
     * attachment or attributes its publication to the media-free original. */
    private fun headingWitnesses(row:Features,scope:List<Features>):List<Features> {
        if(row.post.media.isNotEmpty())return listOf(row)
        if(!row.validOriginal||row.truncated||row.post.preview||row.post.parentId!=null||row.post.recoveredArchive!=null||
            row.post.provenance?.source?.role==SourceRole.CACHE||row.post.publishedAt?.let {it>0}!=true)return emptyList()
        if(scope.none {it.post.media.isNotEmpty()&&it.post.platform==row.post.platform&&it.post.publishedAt==row.post.publishedAt})return emptyList()
        val caption=PostPresentation.comparableContent(row.post)
        return scope.filter {witness->
            witness.post.media.isNotEmpty()&&witness.post.platform==row.post.platform&&witness.post.publishedAt==row.post.publishedAt&&
                witness.validOriginal&&!witness.truncated&&!witness.post.preview&&witness.post.parentId==null&&witness.post.recoveredArchive==null&&
                witness.post.provenance?.source?.role!=SourceRole.CACHE&&witness.destinations==row.destinations&&
                PostPresentation.comparableContent(witness.post)==caption&&
                (repeatIdentity(row.post,witness.post)||compactFacebookAlias(row,witness))&&copyMatch(row,witness){_,_->false}
        }
    }
    private fun witnessedHeading(a:Features,b:Features,left:List<Features>,right:List<Features>,sameMedia:(Post,Post)->Boolean):Boolean {
        if(a.post.platform==b.post.platform||a.owner==null||a.owner!=b.owner||!a.validOriginal||!b.validOriginal||
            a.truncated||b.truncated||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null||
            !referenceIntegrity(a.post)||!referenceIntegrity(b.post))return false
        val x=a.post.publishedAt?.takeIf {it>0} ?: return false;val y=b.post.publishedAt?.takeIf {it>0} ?: return false
        return kotlin.math.abs(x-y)<=600_000&&left.isNotEmpty()&&right.isNotEmpty()&&
            left.all {first->right.all {second->headingMatch(first,second,sameMedia)}}
    }
    internal fun headingComposition(posts:List<Post>):Boolean {
        val rows=posts.map {features(it,emptyMap(),emptyMap())}
        if(posts.none {it.media.isEmpty()})return rows.indices.all {i->(i+1 until rows.size).all {j->
            val a=rows[i];val b=rows[j];val x=a.post.publishedAt?.takeIf {it>0};val y=b.post.publishedAt?.takeIf {it>0}
            x!=null&&y!=null&&kotlin.math.abs(x-y)<=600_000&&headingMatch(a,b){_,_->false}
        }}
        val witnesses=rows.map {headingWitnesses(it,rows)}
        return rows.indices.all {i->(i+1 until rows.size).all {j->
            val a=rows[i];val b=rows[j];val x=a.post.publishedAt?.takeIf {it>0};val y=b.post.publishedAt?.takeIf {it>0}
            x!=null&&y!=null&&kotlin.math.abs(x-y)<=600_000&&witnesses[i].isNotEmpty()&&witnesses[j].isNotEmpty()&&
                witnesses[i].all {first->witnesses[j].all {second->headingMatch(first,second){_,_->false}}}
        }}
    }
    private fun repeatMatch(a: Features,b: Features,sameMedia: (Post,Post)->Boolean,includeDeclared:Boolean=true): Boolean {
        if(a.post.platform!=b.post.platform||a.post.parentId!=null||b.post.parentId!=null||a.post.preview||b.post.preview||a.truncated||b.truncated)return false
        // Fold proven extraction aliases before they become two competing
        // candidates for another platform's one counterpart slot.
        if(compactFacebookAlias(a,b)||observedFacebookAlias(a,b))return true
        val sameAccount=a.account!=null&&a.account==b.account||(a.curator ?: a.account)?.let {it==(b.curator ?: b.account)}==true
        // Facebook commonly exposes both numeric and pfbid editions. The
        // exact same subscribed feed, timestamp and distinctive complete text
        // prove a repeat without pretending either URL is the other's ID.
        val feedAlias=a.post.platform==Platform.FACEBOOK&&a.suppliedBy.intersect(b.suppliedBy).isNotEmpty()&&
            a.post.publishedAt!=null&&a.post.publishedAt==b.post.publishedAt&&completeCopyText(a,b)&&
            (a.text.length>=80&&a.tokens.size>=12&&a.tokens.toSet().size>=8||
                // An extraction alias can carry its own media rendition too.
                // Retain both originals and every distinct picture; a second
                // rendition must not create competing Facebook candidates.
                a.text.length>=48&&a.tokens.size>=7&&a.tokens.toSet().size>=7)
        if(!sameAccount&&!feedAlias)return false
        val timeA=a.post.publishedAt?.takeIf {it>0} ?: return false;val timeB=b.post.publishedAt?.takeIf {it>0} ?: return false
        val distance=if(timeA>=timeB)timeA.toULong()-timeB.toULong()else timeB.toULong()-timeA.toULong()
        if(distance>MAX_REPEAT_WINDOW.toULong())return false
        return includeDeclared&&DeclaredVideo.same(a.post,b.post)||matches(a,b,sameMedia,repeated=true)||fusionMatch(a,b,sameMedia,repeated=true)||videoExcerpt(a.post,b.post)||relatedVisualPair(a.post,b.post)
    }
    private fun decoratedMatch(a:Features,b:Features,sameMedia:(Post,Post)->Boolean):Boolean {
        if(a.owner==null||a.owner!=b.owner||!a.validOriginal||!b.validOriginal||a.post.preview||b.post.preview||a.post.parentId!=null||b.post.parentId!=null)return false
        val first=a.decoration ?: return false;val second=b.decoration ?: return false
        if(!first.changed&&!second.changed)return false
        val left=a.post.publishedAt?.takeIf {it>0} ?: return false;val right=b.post.publishedAt?.takeIf {it>0} ?: return false
        val distance=if(left>=right)left-right else right-left
        if(distance>30*60*1000L)return false
        val match=DecoratedPostCopies.compare(first,second) ?: return false
        val corroborated=match.sharedResource||a.clips.intersect(b.clips).isNotEmpty()||sameImages(a.post,b.post,sameMedia)
        if(minOf(first.tokens.size,second.tokens.size)<12)return match.exact&&distance<=30*60*1000L&&corroborated
        return corroborated||match.exact&&minOf(first.tokens.size,second.tokens.size)>=24&&minOf(first.text.length,second.text.length)>=160
    }
    /** Resolve a complete caption family before greedily selecting any pair.
     * A partial photo observation can otherwise pair a peer with just one of
     * two repeats and make the other unreachable. Inspect only the direct
     * neighbours of a single-platform witness, never a transitive closure. */
    private fun unanimousCaptionFamilies(
        rows: List<Features>, edges: Array<out Set<Int>>, repeats: Array<out Set<Int>>, checkpoint: () -> Unit
    ): MutableList<MutableList<Int>> {
        val result = mutableListOf<MutableList<Int>>()
        val visited = BooleanArray(rows.size)
        for (seed in rows.indices) {
            if (visited[seed] || edges[seed].size !in 2 until MAX_EDITIONS) continue
            val owner = rows[seed].owner ?: continue
            checkpoint()
            val family = edges[seed] + seed
            val byPlatform = family.groupBy { rows[it].post.platform }
            if (byPlatform.size != family.size - 1) continue
            val (a, b) = byPlatform.values.single { it.size == 2 }
            // No cross-platform edge can join two posts on the same platform.
            // Degree and closure therefore prove that *all* cross-platform
            // pairs matched, with no competing or outside copy in this pass.
            if (family.any { i ->
                    val expected = family.size - byPlatform.getValue(rows[i].post.platform).size
                    rows[i].owner != owner || edges[i].size != expected ||
                        edges[i].any { it !in family } || repeats[i].any { it !in family }
                }) continue
            family.forEach { visited[it] = true }
            val posts = family.map { rows[it].post }
            if (b in repeats[a]) {
                // A direct repeat already passed its ordinary detector.
                if (!sameLiteralCaption(posts) || CrossPostFusion.compose(posts) == null) continue
            } else {
                // Different acquisition IDs require corroboration by at least
                // two other platforms AND the same actual supplying feed.
                if (rows[a].suppliedBy.intersect(rows[b].suppliedBy).size != 1 || !corroboratedEditions(posts)) continue
            }
            // Rows are newest first. Use the same oldest-first order and ID
            // tie-breaker as the ordinary copy cohorts.
            result += family.sortedWith(compareBy<Int> { rows[it].post.publishedAt ?: Long.MAX_VALUE }
                .thenBy { originalKey(rows[it].post) }).toMutableList()
        }
        return result
    }

    private fun sameLiteralCaption(posts: List<Post>): Boolean {
        fun literal(post: Post) = TextWhitespace.collapse(PostPresentation.content(post)).trim()
        val caption = literal(posts.first())
        return caption.isNotEmpty() && posts.all { literal(it) == caption }
    }

    /** Portable evidence for reading/saving an already admitted announcement.
     * The live matcher also requires the same supplying subscription and the
     * complete reciprocal graph. Neither proof makes the two URLs aliases. */
    fun corroboratedEditions(posts: List<Post>): Boolean {
        if (posts.size !in 4..MAX_EDITIONS) return false
        val platforms = posts.groupBy { it.platform }
        if (platforms.size != posts.size - 1) return false
        val (a, b) = platforms.values.single { it.size == 2 }
        if (a.publishedAt != b.publishedAt || a.author.isBlank() || a.author != b.author) return false
        val roles = listOf(a, b).map { p ->
            p.provenance?.source?.takeIf { it.platform == p.platform }?.role ?: return false
        }
        if (SourceRole.ORIGINAL !in roles || SourceRole.ALTERNATE !in roles) return false
        if (posts.any { it.preview || it.parentId != null || it.recoveredArchive != null || it.media.isEmpty() ||
                it.title.length.toLong() + it.body.length > MAX_TEXT || !realOriginal(it) }) return false
        val times = posts.map { it.publishedAt?.takeIf { t -> t > 0 } ?: return false }
        if (times.max() - times.min() > 600_000L || posts.map(::originalKey).distinct().size != posts.size) return false
        if (!sameLiteralCaption(posts) || posts.any { editorialLinks(it).isNotEmpty() }) return false
        val caption = PostPresentation.content(a).trim()
        return !caption.endsWith("...") && !caption.endsWith('…') && CrossPostFusion.compose(posts) != null
    }

    private fun candidateKeys(row: Features): Set<String> = buildSet {
        if(row.text.isNotBlank()){add("text:"+row.text);add("base:"+row.base)}
        normalizedUrl(row.post.canonicalUrl)?.let {add("url:"+it)}
        row.destinations.forEach {add("url:"+it)};row.media.forEach {add("media:"+it)}
        row.clips.forEach {add("clip:"+it)}
        val repeatAccount=row.account
        if(row.owner!=null&&row.post.title.isNotBlank()&&PostPresentation.text(row.post).title.isNotBlank())CaptionFieldBlocks.bodyEdition(row.post)?.let {body->
            val terms=tokens(PostPresentation.proseWithoutLinks(decoded(PostPresentation.content(body))))
            val key=terms.joinToString(" ")
            if(terms.size in 3..19&&key.length<120)add("text:"+key)
        }
        if(row.owner!=null)AnnouncementHeadings.key(row.post)?.let {add("heading:${row.owner}:$it")}
        if(row.owner!=null)RecordingAnnouncements.anchor(row.post)?.let {add("recording-caption:${row.owner}:$it")}
        if(row.owner!=null)ResourceAnnouncements.key(row.post)?.let {add("resource-tail:${row.owner}:"+it.length+":"+it.hashCode())}
        speaker(row.post)?.let {subject->(row.curator ?: repeatAccount)?.let {add("speaker:$it:$subject")}}
        CrossPostFusion.candidateAnchors(row.post).forEach {
            if(row.owner!=null)add("fusion:"+row.owner+":"+it)
            if(repeatAccount!=null)add("repeat:"+repeatAccount+":"+it)
            add("copy:"+it)
        }
    }
    fun group(posts: List<Post>,follows: List<Follow>,memberships: Map<String,Set<String>> = emptyMap(),sameMedia: (Post,Post)->Boolean = {_,_->false}): List<PostGroup> {
        return CrossPostFusion.withPrepared {groupPrepared(posts,follows,memberships,sameMedia)}
    }
    /** A newer source/image snapshot cancels obsolete CPU work, not just its
     * publication. Never return a partly checked collection after cancellation. */
    suspend fun groupCancellable(posts:List<Post>,follows:List<Follow>,memberships:Map<String,Set<String>> = emptyMap(),sameMedia:(Post,Post)->Boolean={_,_->false}):List<PostGroup> {
        val context=currentCoroutineContext()
        return CrossPostFusion.withPrepared {groupPrepared(posts,follows,memberships,sameMedia){context.ensureActive()}}
    }
    /** Footage proofs are completed worker results, not cover-image matches.
     * Keep the established public entry points and their trailing lambdas intact. */
    suspend fun groupWithVideoFootage(posts:List<Post>,follows:List<Follow>,memberships:Map<String,Set<String>> = emptyMap(),sameMedia:(Post,Post)->Boolean={_,_->false},sharedFootage:(Post,Post)->SharedVideoFootage?):List<PostGroup> {
        val context=currentCoroutineContext()
        return CrossPostFusion.withPrepared {groupPrepared(posts,follows,memberships,sameMedia,sharedFootage){context.ensureActive()}}
    }
    /** Apply completed footage observations to an unchanged caption/image
     * projection. Source or image changes require a new base projection. This
     * is the same final admission step as groupWithVideoFootage; no cover or
     * caption similarity substitutes for a footage proof. */
    fun withVideoFootage(groups:List<PostGroup>,follows:List<Follow>,memberships:Map<String,Set<String>> = emptyMap(),
        sharedFootage:(Post,Post)->SharedVideoFootage?,checkpoint:()->Unit={}):List<PostGroup> = CrossPostFusion.withPrepared {
        val accounts=follows.filter {it.enabled}.map {Subscriptions.id(it) to it}.groupBy {it.second.target.platform}
        val owners=groups.flatMap {it.posts}.associate {post->
            checkpoint();originalKey(post) to publisherOwner(post,accounts,memberships).takeIf {realOriginal(post)}
        }
        SharedVideoCollections.collect(groups,owners,sharedFootage,checkpoint)
            .sortedWith(compareByDescending<PostGroup> {it.primary.publishedAt ?: Long.MIN_VALUE}.thenBy {originalKey(it.primary)})
    }
    fun videoFootageRequests(groups:List<PostGroup>,follows:List<Follow>,memberships:Map<String,Set<String>> = emptyMap()):List<VideoFootageRequest> = CrossPostFusion.withPrepared {
        if(groups.size<2)return@withPrepared emptyList()
        val accounts=follows.filter {it.enabled}.map {Subscriptions.id(it) to it}.groupBy {it.second.target.platform}
        val owners=groups.flatMap {it.posts}.associate {post->
            originalKey(post) to publisherOwner(post,accounts,memberships).takeIf {realOriginal(post)}
        }
        SharedVideoCollections.requests(groups,owners)
    }
    fun galleryContinuationRequests(groups:List<PostGroup>,follows:List<Follow>,memberships:Map<String,Set<String>> = emptyMap()):List<GalleryContinuationRequest> = CrossPostFusion.withPrepared {
        val accounts=follows.filter {it.enabled}.map {Subscriptions.id(it) to it}.groupBy {it.second.target.platform}
        groups.mapNotNull {group->
            if(!GalleryContinuations.potential(group.posts))return@mapNotNull null
            val owners=group.posts.associate {post->originalKey(post) to publisherOwner(post,accounts,memberships).takeIf {realOriginal(post)}}
            GalleryContinuations.request(group.posts,owners) {root->
                follows.filter {it.enabled&&it.id in memberships[originalKey(root)].orEmpty()&&own(root,it)}.mapTo(linkedSetOf()){it.id}
            }?.let {request->request.copy(bindings=follows.filter {it.enabled&&Subscriptions.id(it)==owners[originalKey(request.root)]&&it.id in memberships[originalKey(request.root)].orEmpty()+memberships[originalKey(request.peer)].orEmpty()}.map {it.copy(name="",personName=null)})}
        }
    }
    /** Demand-scoped fallback after the visible-card dwell. Reuse current
     * observations without repeating caption matching or issuing any read. */
    fun focusedVideoFootageRequests(groups:List<PostGroup>,follows:List<Follow>,memberships:Map<String,Set<String>>,focus:Set<String>,
        sharedFootage:(Post,Post)->SharedVideoFootage?={_,_->null},checkpoint:()->Unit={}):List<VideoFootageRequest> = CrossPostFusion.withPrepared {
        require(focus.isNotEmpty()&&focus.size<=MAX_EDITIONS)
        val accounts=follows.filter {it.enabled}.map {Subscriptions.id(it)to it}.groupBy {it.second.target.platform}
        val owners=groups.flatMap {it.posts}.associate {post->originalKey(post)to publisherOwner(post,accounts,memberships).takeIf {realOriginal(post)}}
        val observed=SharedVideoCollections.collect(groups,owners,sharedFootage,checkpoint)
        SharedVideoCollections.requests(observed,owners,focus=focus,checkpoint=checkpoint)
    }
    /** Reconcile overlapping extractions inside one input batch. Never union
     * attachments across historical revisions or rewrite a source record. */
    fun originalSnapshots(posts:List<Post>):List<Post> = CrossPostFusion.withPrepared {originalSnapshots(posts){}}
    private fun originalSnapshots(posts:List<Post>,checkpoint:()->Unit):List<Post> {
        val unique=LinkedHashMap<String,Post>()
        fun quality(post: Post)=listOf(if(post.preview)0L else 1L,if(post.recoveredArchive==null)1L else 0L,
            // A generated headline which presentation removes is not extra
            // source information. Do not let it displace a complete gallery.
            if(post.body.length.toLong()+post.title.length<=MAX_TEXT)PostPresentation.content(post).length.toLong()else MAX_TEXT.toLong(),
            post.media.size.toLong(),post.provenance?.fetchedAt ?: 0)
        fun better(a: Post,b: Post): Boolean {val aa=quality(a);val bb=quality(b);for(i in aa.indices)if(aa[i]!=bb[i])return aa[i]>bb[i];return false}
        posts.forEach {post->checkpoint();val key=originalKey(post);val old=unique[key];if(old==null||better(post,old))unique[key]=post}
        return unique.values.toList()
    }
    private fun groupPrepared(posts:List<Post>,follows:List<Follow>,memberships:Map<String,Set<String>>,initialMedia:(Post,Post)->Boolean,sharedFootage:((Post,Post)->SharedVideoFootage?)?=null,preparation:FeaturePreparation?=null,refreshMedia:(()->CrossPostMediaSnapshot)?=null,checkpoint:()->Unit={}):List<PostGroup> {
        val accounts=follows.filter {it.enabled}.map {Subscriptions.id(it) to it}.groupBy {it.second.target.platform}
        val postOrder=compareByDescending<Post> {it.publishedAt ?: Long.MIN_VALUE}.thenBy(::originalKey)
        val selected=originalSnapshots(posts,checkpoint).sortedWith(postOrder)
        preparation?.restrictTo(selected.mapTo(hashSetOf(),::originalKey))
        val retained=selected.map {checkpoint();preparation?.find(it)}
        val prepared=selected.mapIndexed {i,post->checkpoint();retained[i]?.features?.copy(post=post) ?: features(post,accounts,memberships)}
        val decorative=prepared.mapIndexed {i,row->checkpoint();retained[i]?.decorative ?: (row.owner!=null&&DecoratedPostCopies.mayChange(row.post))}
        val decorativeOwners=prepared.indices.filter {decorative[it]}.mapTo(hashSetOf()){prepared[it].owner}
        var ordered=if(decorativeOwners.isEmpty())prepared else prepared.mapIndexed {i,row->
            checkpoint()
            if(row.owner in decorativeOwners) {
                val old=retained[i]
                row.copy(decoration=if(old?.decorationKnown==true)old.decoration?.copy(post=row.post)else DecoratedPostCopies.prepare(row.post))
            }else row
        }
        fun nominate(keys: List<Set<String>>, exactKeys: List<String>): List<Set<Int>?> {
            val index = mutableMapOf<String, MutableList<Int>>()
            keys.forEachIndexed { i, names -> names.forEach { index.getOrPut(it) { mutableListOf() }.add(i) } }
            val history = mutableMapOf<String, TimeCandidates<Int>>()
            return keys.mapIndexed { i, names ->
                checkpoint()
                val textKey = exactKeys[i]
                val bucket = index[textKey].orEmpty()
                // Apply the limit to the entire relevant interval, never to a prefix of history.
                // Older explicit references and asset matches can still nominate via their own keys.
                val exact = if (bucket.size <= MAX_CANDIDATES + 1) bucket else {
                    val at = ordered[i].post.publishedAt?.takeIf { it > 0 } ?: return@mapIndexed null
                    val timeline = history.getOrPut(textKey) { TimeCandidates(bucket) { ordered[it].post.publishedAt } }
                    timeline.around(at, MAX_COPY_WINDOW, MAX_CANDIDATES + 1) ?: return@mapIndexed null
                }
                val selected = exact.filterTo(linkedSetOf()) { it != i }
                // Reserve precise complete buckets before common links. Never sample a
                // crowded bucket into an apparently unique candidate.
                for (name in names.filter { it != textKey }.sortedWith(compareBy<String> { index.getValue(it).size }.thenBy { it })) {
                    val others = index.getValue(name)
                    if (others.size > MAX_CANDIDATES + 1) continue
                    val additions = others.filter { it != i && it !in selected }
                    if (selected.size + additions.size <= MAX_CANDIDATES) selected += additions
                }
                selected
            }
        }
        val nominationKeys=ordered.mapIndexed {i,row->checkpoint();retained[i]?.candidates ?: candidateKeys(row)}
        if(preparation!=null)ordered.forEachIndexed {i,row->
            checkpoint()
            if(retained[i]==null||retained[i]?.decorationKnown==false&&row.owner in decorativeOwners)
                preparation.retain(row.post,row,decorative[i],row.owner in decorativeOwners,row.decoration,nominationKeys[i])
        }
        val media=refreshMedia?.invoke();checkpoint()
        val sameMedia=media?.same ?: initialMedia
        if(media!=null) {
            val latest=originalSnapshots(media.posts,checkpoint).associateBy(::originalKey)
            require(latest.keys==selected.mapTo(hashSetOf(),::originalKey)) {"Media observations changed source membership"}
            val source=checkNotNull(preparation)
            ordered=ordered.map {row->
                checkpoint();val current=latest.getValue(originalKey(row.post))
                require(source.sameSource(row.post,current)) {"Media observations changed source facts"}
                row.copy(post=current,decoration=row.decoration?.copy(post=current))
            }
        }
        val candidates=nominate(nominationKeys,ordered.map {"text:"+it.text})
        // This route has its own nomination budget. Adding cosmetic-copy hints
        // must never displace candidates from any established detector.
        val decorationExact=if(decorativeOwners.isEmpty())emptyList()else ordered.map {row->row.decoration?.let {"decoration:${row.owner}:${it.text.length}:${it.text.hashCode()}"}.orEmpty()}
        val decorationKeys=if(decorativeOwners.isEmpty())emptyList()else ordered.mapIndexed {i,row->buildSet {
            if(row.owner!=null&&row.decoration!=null) {
                add(decorationExact[i])
                DecoratedPostCopies.anchors(row.decoration).forEach {add("decoration-chunk:${row.owner}:$it")}
            }
        }}
        val decorationCandidates=nominate(decorationKeys,decorationExact)
        val edges=Array(ordered.size){mutableSetOf<Int>()}
        val repeatEdges=Array(ordered.size){mutableSetOf<Int>()}
        val fusionEdges=Array(ordered.size){mutableSetOf<Int>()}
        ordered.indices.forEach {i->candidates[i]?.filter {it>i&&i in candidates[it].orEmpty()}?.forEach {j->
            checkpoint()
            if(repeatMatch(ordered[i],ordered[j],sameMedia,includeDeclared=false)||copyMatch(ordered[i],ordered[j],sameMedia)){repeatEdges[i]+=j;repeatEdges[j]+=i}
            val exact=matches(ordered[i],ordered[j],sameMedia)||sharedFeedAnnouncement(ordered[i],ordered[j])
            if(exact||fusionMatch(ordered[i],ordered[j],sameMedia)) {
                edges[i]+=j;edges[j]+=i
                if(!exact){fusionEdges[i]+=j;fusionEdges[j]+=i}
            }
        }}
        decorationCandidates.indices.forEach {i->decorationCandidates[i]?.filter {it>i&&i in decorationCandidates[it].orEmpty()}?.forEach {j->
            checkpoint()
            if(decoratedMatch(ordered[i],ordered[j],sameMedia)){repeatEdges[i]+=j;repeatEdges[j]+=i}
        }}
        // First collapse verified repetitions/copies into complete-link cohorts.
        // The earliest original anchors a cohort; a chain of near dates or
        // partial matches cannot transitively swallow a different post.
        val cohorts=unanimousCaptionFamilies(ordered,edges,repeatEdges,checkpoint)
        val cohortOf=IntArray(ordered.size){-1}
        cohorts.forEachIndexed { id, family -> family.forEach { cohortOf[it] = id } }
        val oldest=ordered.indices.sortedWith(compareBy<Int> {ordered[it].post.publishedAt ?: Long.MAX_VALUE}.thenBy {originalKey(ordered[it].post)})
        oldest.forEach {i->
            checkpoint()
            if (cohortOf[i] >= 0) return@forEach
            val matching=repeatEdges[i].mapNotNull {cohortOf[it].takeIf {id->id>=0}}.distinct().filter {id->
                val members=cohorts[id]+i
                if(members.size>MAX_EDITIONS||cohorts[id].any {it !in repeatEdges[i]})false else {
                    val originals=members.map {ordered[it].post}
                    val originalUrls=originals.mapNotNull {normalizedUrl(it.canonicalUrl)}.toSet()
                    CrossPostFusion.compose(originals)!=null||CrossPostFusion.composeMedia(originals)!=null||CrossPostFusion.composeRelated(originals)!=null||originals.indices.all {a->(a+1 until originals.size).all {b->
                        PostPresentation.comparableContent(originals[a])==PostPresentation.comparableContent(originals[b])||videoExcerpt(originals[a],originals[b])||
                            completeCopyText(ordered[members[a]],ordered[members[b]])&&ordered[members[a]].urls-originalUrls==ordered[members[b]].urls-originalUrls
                    }}
                }
            }
            val existing=matching.singleOrNull()
            if(existing==null){cohortOf[i]=cohorts.size;cohorts+=mutableListOf(i)}else {cohortOf[i]=existing;cohorts[existing]+=i}
        }
        // A directly proven media-free extraction must not veto the existing
        // heading proof of its richer counterpart. Witnesses stay inside the
        // frozen complete-link copy cohort and the original mutual nomination
        // allowance. Every rich witness still needs its own direct proof.
        val witnesses=HashMap<Int,List<Features>>()
        fun witness(i:Int)=witnesses.getOrPut(i){
            if(ordered[i].post.media.isNotEmpty())listOf(ordered[i])
            else headingWitnesses(ordered[i],cohorts[cohortOf[i]].map {ordered[it]})
        }
        for(cohort in cohorts)if(cohort.any {ordered[it].post.media.isEmpty()}&&cohort.any {ordered[it].post.media.isNotEmpty()}) {
            for(i in cohort)if(ordered[i].post.media.isEmpty()&&witness(i).isNotEmpty()) {
                for(j in candidates[i].orEmpty()) {
                    checkpoint()
                    if(i==j||i !in candidates[j].orEmpty()||j in edges[i])continue
                    if(ordered[i].owner==null||ordered[i].owner!=ordered[j].owner||ordered[i].post.platform==ordered[j].post.platform)continue
                    if(witnessedHeading(ordered[i],ordered[j],witness(i),witness(j),sameMedia)) {
                        edges[i]+=j;edges[j]+=i;fusionEdges[i]+=j;fusionEdges[j]+=i
                    }
                }
            }
        }
        // Cross-platform ambiguity counts cohorts, not every verified duplicate
        // of one account's post. All editions still need the original mutual
        // complete-link match; unrelated same-platform candidates remain
        // ambiguous and therefore cannot be selected arbitrarily.
        val links=HashMap<Pair<Int,Int>,Int>()
        edges.forEachIndexed {i,neighbors->neighbors.filter {it>i}.forEach {j->
            val a=cohortOf[i];val b=cohortOf[j]
            if(a!=b){val key=minOf(a,b) to maxOf(a,b);links[key]=(links[key] ?: 0)+1}
        }}
        val cohortEdges=Array(cohorts.size){mutableSetOf<Int>()}
        links.forEach {(pair,count)->val (a,b)=pair;if(count==cohorts[a].size*cohorts[b].size){cohortEdges[a]+=b;cohortEdges[b]+=a}}
        val counts=cohortEdges.map {neighbors->neighbors.groupingBy {ordered[cohorts[it].first()].post.platform}.eachCount()}
        fun unambiguous(a: Int,b: Int)=b in cohortEdges[a]&&counts[a][ordered[cohorts[b].first()].post.platform]==1&&counts[b][ordered[cohorts[a].first()].post.platform]==1
        val result=mutableListOf<MutableList<Int>>()
        val groupOf=IntArray(cohorts.size){-1}
        val recent=cohorts.indices.sortedWith(compareByDescending<Int> {ordered[cohorts[it].first()].post.publishedAt ?: Long.MIN_VALUE}.thenBy {originalKey(ordered[cohorts[it].first()].post)})
        recent.forEach {i->
            checkpoint()
            val matching=cohortEdges[i].mapNotNull {neighbor->groupOf[neighbor].takeIf {it>=0}}.distinct().filter {group->
                val members=(result[group]+i).flatMap {cohorts[it]}
                members.size<=MAX_EDITIONS&&result[group].all {unambiguous(it,i)}&&
                    (members.none {member->fusionEdges[member].any {it in members}}||CrossPostFusion.compose(members.map {ordered[it].post})!=null||CaptionFieldBlocks.compose(members.map {ordered[it].post})!=null)
            }
            val existing=matching.singleOrNull()
            if(existing==null){groupOf[i]=result.size;result+=mutableListOf(i)}else {groupOf[i]=existing;result[existing]+=i}
        }
        val grouped=result.map {group->
            checkpoint()
            val originals=group.flatMap {cohorts[it]}.map {ordered[it].post}
            PostGroup(originals.sortedWith(compareBy<Post> {it.publishedAt?.takeIf {time->time>0} ?: Long.MAX_VALUE}.thenBy(::originalKey)))
        }
        checkpoint()
        // Reuse the existing source analysis for this broad admission hint.
        // Complete-gallery proof still parses its bounded literal captions;
        // ordinary long-caption windows do not prepare another caption bank.
        val shortGalleries=ordered.asSequence().filter {it.post.media.size in 2..12&&it.post.media.all {m->m.type=="image"}&&
            (it.tokens.size in 2..5||it.tokens.size>=2&&it.text.length<40)}.map {originalKey(it.post)}.toSet()
        val established=RedditSupplements.collect(collectImageEchoes(collectGalleries(collectCompleteGalleries(grouped,shortGalleries,checkpoint),sameMedia,checkpoint),sameMedia,checkpoint))
        val owners=ordered.associate {row->originalKey(row.post) to row.owner.takeIf {row.validOriginal}}
        val announcements=AnnouncementCollections.collect(established,owners,{a,b->sameAnnouncementArtwork(a,b,sameMedia)},checkpoint)
        val quotations=QuotedSources.collect(announcements,owners,checkpoint)
        val pictures=CuratedImageReposts.collect(quotations,::curatedImageCollection,checkpoint)
        val declared=DeclaredVideo.collect(pictures,::declaredRecordingCollection,checkpoint)
        val articles=SharedArticlePreviews.collect(declared,owners,checkpoint)
        val illustrated=IllustratedArticles.collect(articles,owners,checkpoint)
        val carried=CarriedRecording.collect(illustrated,owners,checkpoint)
        return (if(sharedFootage==null)carried else SharedVideoCollections.collect(carried,owners,sharedFootage,checkpoint))
            .sortedWith(compareByDescending<PostGroup> {it.primary.publishedAt ?: Long.MIN_VALUE}.thenBy {originalKey(it.primary)})
    }
}

/** Keep related/recommended posts out of a discussion. Only supplied parent relationships qualify. */
object Discussions {
    fun target(root: Post,routes: DarwinRoutes,popular: Boolean): Target? {
        val target=routes.recognize(root.canonicalUrl) ?: return null
        if(root.platform !in setOf(Platform.REDDIT,Platform.X,Platform.FACEBOOK,Platform.LEMMY,Platform.YOUTUBE))return target
        val url=target.canonicalUrl.toHttpUrlOrNull() ?: return target
        val sort=if(root.platform==Platform.X){if(popular)"Relevance"else "Recency"}else if(popular)"top"else "new"
        return target.copy(canonicalUrl=url.newBuilder().setQueryParameter("sort",sort).build().toString())
    }
    fun comments(root: Post,page: Page,knownParent: (String)->Boolean={false}): List<Post> {
        val rootKey=ContentIdentity.key(root.platform,root.canonicalUrl)
        val roots=listOfNotNull(root.id,rootKey,root.canonicalUrl,root.relationId).map {ContentIdentity.reference(root.platform,it)}.toSet()
        val observedRoot=page.posts.singleOrNull {it.platform==root.platform&&ContentIdentity.key(it.platform,it.canonicalUrl)==rootKey}
        val conversation=(root.conversationId ?: observedRoot?.conversationId)?.let {ContentIdentity.reference(root.platform,it)}
        val branch=conversation?.let {it !in roots} ?: (root.parentId!=null||observedRoot?.parentId!=null)
        val allowedConversation=conversation?.let {setOf(it)} ?: roots
        val accepted=roots.toMutableSet()
        val cached=mutableMapOf<String,Boolean>()
        fun reference(value: String)=ContentIdentity.reference(root.platform,value)
        fun declared(post: Post)=post.conversationId?.takeIf {it.isNotBlank()}?.let(::reference)
        fun scoped(post: Post): Boolean {
            if(!branch&&declared(post) in roots)return true
            val key=ContentIdentity.key(post.platform,post.canonicalUrl)
            // These public comment permalinks contain their original post ID.
            return post.platform in setOf(Platform.REDDIT,Platform.TIKTOK,Platform.FACEBOOK,Platform.TIEBA)&&
                rootKey.startsWith("post:")&&key.startsWith("comment:${rootKey.removePrefix("post:")}:")
        }
        val result=mutableListOf<Post>()
        val remaining=page.posts.filter {it.platform==root.platform&&ContentIdentity.key(it.platform,it.canonicalUrl)!=rootKey&&
            (declared(it)==null||declared(it) in allowedConversation||branch&&conversation==null)}.distinctBy {ContentIdentity.key(it.platform,it.canonicalUrl)}.toMutableList()
        repeat(32){
            val children=remaining.filter {post->scoped(post)||listOfNotNull(post.parentId,post.sourceParentId).any {parent->
                reference(parent) in accepted||cached.getOrPut(parent){knownParent(parent)}
            }}
            if(children.isEmpty())return page.posts.filter {it in result}
            children.forEach {post->result+=post;listOfNotNull(post.id,post.canonicalUrl,post.relationId).forEach {accepted+=reference(it)}}
            remaining.removeAll(children.toSet())
        }
        return page.posts.filter {it in result}
    }
}
