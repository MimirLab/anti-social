/* AntiSocial, GPL-3.0-or-later. Darwin remains the routing donor. */
package app.antisocial.core

/** A reachable source is not evidence that a subscription was checked successfully. */
object FeedRefresh {
    fun exhausted(page:Page,platform:Platform)=page.historyExhausted==true&&!page.limitedTimeline&&page.next.isNullOrBlank()&&page.continuationIssue.isNullOrBlank()&&page.provenance?.let {p->
        p.source.platform==platform&&!p.cached&&p.source.role!=SourceRole.CACHE&&p.source.frontend !in PublicSearchAdapter.frontends
    }==true
    private val generatedHeading=Regex("^Post by @?([^:]{1,100}):\\s*(.*)$",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
    /** Keep empty frontend wrappers out of the reader without deleting source
     * records or changing explicitly saved copies. Older Kittygram Atom entries
     * used feed-generation time as every post's date; they cannot establish a
     * chronological reading position or overwrite a complete dated edition. */
    fun readable(post:Post):Boolean {
        val heading=generatedHeading.matchEntire(post.title.trim())?.takeIf {it.groupValues[1].equals(post.author.removePrefix("@"),true)}
        if(post.body.isBlank()&&post.media.isEmpty()&&(post.title.isBlank()||heading?.groupValues?.get(2)?.trim()?.trim('.','…')?.isBlank()==true))return false
        val p=post.provenance
        val date=post.publishedAt
        if(heading!=null&&post.media.isEmpty()&&p?.source?.frontend=="kittygram"&&p.finalUrl.substringBefore('?').endsWith("/atom.xml")&&
            date!=null&&date>0&&p.fetchedAt>0&&kotlin.math.abs(date-p.fetchedAt)<=10_000)return false
        return true
    }
    /** Timeline membership is independent of freshness. Replies remain
     * valuable gallery evidence without becoming an unreachable frontier. */
    private fun root(post:Post,platform:Platform,source:Provenance?):Boolean {
        if(post.platform!=platform||post.parentId!=null||post.preview||post.recoveredArchive!=null)return false
        if(post.publishedAt==null&&!(platform==Platform.RSS&&source?.source?.let {it.platform==Platform.RSS&&it.frontend=="rss"}==true))return false
        return readable(post)&&(post.body.isNotBlank()||post.title.isNotBlank()||post.media.any {it.url.isNotBlank()})
    }
    /** Room supplies descending dates, undated last. Stop decoding payloads
     * once the first eligible timestamp and its bounded ties are known. */
    fun previousHead(newestFirst:Sequence<Post>,platform:Platform):List<String> {
        val head=linkedSetOf<String>()
        var newest:Long?=null
        for(post in newestFirst) {
            if(head.isNotEmpty()&&post.publishedAt!=newest)break
            if(!root(post,platform,post.provenance)||post.provenance?.source?.frontend in PublicSearchAdapter.frontends)continue
            newest=post.publishedAt
            head+=post.readingKey
            if(head.size==8)break
        }
        return head.toList()
    }
    private fun fresh(source:Provenance?)=source!=null&&!source.cached&&source.source.role!=SourceRole.CACHE&&
        source.source.frontend !in PublicSearchAdapter.frontends

    /** A pre-upgrade check could seek a publisher's gallery reply. Recover
     * only its declared, same-account four-photo parent. Missing rows alone
     * say nothing about a gap. The parent still has to arrive in a live page. */
    fun galleryParents(wanted:Set<String>,posts:List<Post>,page:Page?=null):Set<String> {
        if(wanted.isEmpty())return emptySet()
        val parents=mutableSetOf<String>()
        for(child in posts) {
            if(child.platform!=Platform.X||child.parentId==null||child.readingKey !in wanted||
                child.preview||child.recoveredArchive!=null||child.media.size !in 1..4||child.media.any {it.type!="image"})continue
            val time=child.publishedAt ?: continue
            if(page!=null&&!fresh(child.provenance ?: page.provenance))continue
            val author=CrossPosts.originalAccount(child) ?: continue
            val parent=posts.singleOrNull {it.id==child.parentId&&it.platform==Platform.X} ?: continue
            if(!root(parent,Platform.X,parent.provenance)||parent.media.size!=4||parent.media.any {it.type!="image"}||
                parent.readingKey==child.readingKey||CrossPosts.originalAccount(parent)!=author)continue
            val at=parent.publishedAt ?: continue
            if(at>0&&time>0&&kotlin.math.abs(time-at)<=6*60*60_000L)parents+=parent.readingKey
        }
        return parents
    }
    /** Invalid partial responses must not overwrite the last complete cached post. */
    fun posts(page: Page,platform: Platform): List<Post> {
        if(page.provenance?.cached==true||page.provenance?.source?.role==SourceRole.CACHE)return emptyList()
        return page.posts.filter {post->
            val source=post.provenance ?: page.provenance
            root(post,platform,source)&&fresh(source)
        }
    }
    fun pendingReason(page: Page,platform: Platform): String? {
        page.continuationIssue?.takeIf {it.isNotBlank()}?.let {return it.take(300)}
        if(page.provenance?.cached==true||page.provenance?.source?.role==SourceRole.CACHE)
            return "Only saved content was available; the subscription is still pending."
        if(page.provenance?.source?.frontend in PublicSearchAdapter.frontends)
            return "Public indexed posts are available; the subscription's latest feed is still pending."
        if(posts(page,platform).isEmpty())return if(platform==Platform.RSS)"The source did not supply readable RSS or Atom entries; this subscription is still pending."else "The source did not supply a fresh readable dated feed; this subscription is still pending."
        return null
    }
}
