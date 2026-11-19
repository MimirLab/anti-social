/* anti social, GPL-3.0-or-later. Illustrated article announcement editions. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.parser.Parser
import kotlin.math.abs

/** Match literal headlines and observed whole pictures. A bare link can join
 * through a nearby original from the same X account and its exact article. */
internal object IllustratedArticles {
    private val callToRead = Regex("""\n[\t ]*\n(Read:[\t ]+)(https://\S+)$""")
    private val quotedHeadline = Regex("""^(📰 +")(.+)(")(.*)$""")
    private val decoration = Regex("""( [\x{1F300}-\x{1FAFF}]\uFE0F?)$""")

    private data class Picture(
        val post: Post,
        val headline: String,
        val emoji: String,
        val opening: String,
        val closing: String,
        val footer: String,
        val resource: String?,
        val image: String
    ) {
        val key get() = headline + emoji
    }

    private data class Link(val post: Post, val resource: String, val text: String)
    private data class Family(val pictures: List<Picture>, val link: Link?)

    private fun eligible(post: Post): Boolean =
        !post.preview && post.parentId == null && post.recoveredArchive == null &&
            post.publishedAt?.let { it > 0 } == true && post.body.length.toLong() + post.title.length <= 1024 &&
            SocialLinkHosts.platform(post.canonicalUrl) == post.platform &&
            ContentIdentity.key(post.platform, post.canonicalUrl).startsWith("post:")

    private fun picture(post: Post): Picture? {
        val media = post.media.singleOrNull()?.takeIf { it.type == "image" && it.url != post.avatar } ?: return null
        val image = (media.attachmentFingerprint ?: media.visualFingerprint)?.takeIf { it.startsWith("f2|") } ?: return null
        if (!eligible(post) || !CrossPostFusion.neutralMaterialFraming(post)) return null
        var text = PostPresentation.content(post).trim()
        repeat(2) { text = Parser.unescapeEntities(text, false) }
        if ('\ufffd' in text || text.any { it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }) return null
        val read = callToRead.find(text)
        val resource = read?.let { SharedArticlePreviews.article(it.groupValues[2]) ?: return null }
        if (CrossPosts.editorialLinks(post).any { it != media.url && it != resource }) return null
        val heading = if (read == null) text else text.take(read.range.first).trimEnd()
        if ('\n' in heading || '?' in heading || '…' in heading || heading.endsWith("...") ||
            heading.any { it == '@' || it == '#' }) return null
        val quote = quotedHeadline.matchEntire(heading)
        val caption = quote?.groupValues?.get(2) ?: heading
        val tail = if (quote == null) decoration.find(caption)?.value.orEmpty() else quote.groupValues[4]
        if (tail.isNotBlank() && !decoration.matches(tail)) return null
        val headline = TextWhitespace.collapse(if (quote == null) caption.removeSuffix(tail) else caption).trim()
        val terms = CaptionWordScan.read(headline, 65)
        if (headline.length !in 70..320 || terms.size !in 11..64 || terms.distinct().size < 9) return null
        val footer = read?.let { it.groupValues[1] + it.groupValues[2] }.orEmpty()
        return Picture(post, headline, tail.trim(), quote?.groupValues?.get(1).orEmpty(),
            quote?.groupValues?.get(3).orEmpty(), footer, resource, image)
    }

    private fun link(post: Post): Link? {
        if (post.platform != Platform.X || post.media.isNotEmpty() || post.title.isNotBlank() ||
            post.body.length !in 1..256 || !eligible(post)) return null
        val text = post.body.trim()
        val url = text.toHttpUrlOrNull()?.takeIf { it.host == "t.co" && it.fragment == null } ?: return null
        if (url.toString() != text || !CrossPosts.opaqueLink(text)) return null
        val others = CrossPosts.editorialLinks(post) - text
        val exact = others.singleOrNull()?.takeIf { it in post.links.orEmpty() } ?: return null
        return Link(post, SharedArticlePreviews.article(exact) ?: return null, text)
    }

    private fun matches(family: Family): Boolean {
        val pictures = family.pictures
        val posts = pictures.map { it.post } + listOfNotNull(family.link?.post)
        if (posts.size !in 2..CrossPosts.MAX_EDITIONS || posts.map(CrossPosts::originalKey).distinct().size != posts.size ||
            pictures.map { it.post.platform }.distinct().size != pictures.size || pictures.size < 2 ||
            pictures.map { it.key }.distinct().size != 1) return false
        val times = posts.map { requireNotNull(it.publishedAt) }
        if (times.max() - times.min() > 10 * 60_000) return false
        val articles = pictures.mapNotNull { it.resource }.distinct()
        if (articles.size > 1) return false
        family.link?.let { sidecar ->
            if (articles.singleOrNull() != sidecar.resource) return false
            val account = CrossPosts.originalAccount(sidecar.post) ?: return false
            val neighbor = pictures.singleOrNull { it.post.platform == Platform.X }?.post ?: return false
            if (CrossPosts.originalAccount(neighbor) != account ||
                abs(requireNotNull(neighbor.publishedAt) - requireNotNull(sidecar.post.publishedAt)) > 2 * 60_000) return false
        }
        return pictures.indices.all { i ->
            (0 until i).all { j -> VisualFrames.sameImage(pictures[i].image, pictures[j].image) }
        }
    }

    private fun family(posts: List<Post>): Family? {
        if (posts.size !in 2..CrossPosts.MAX_EDITIONS || posts.count { it.media.isNotEmpty() } < 2) return null
        val pictures = posts.filter { it.media.isNotEmpty() }.map { picture(it) ?: return null }
        val bare = posts.filter { it.media.isEmpty() }
        if (bare.size > 1) return null
        val sidecar = bare.singleOrNull()?.let { link(it) ?: return null }
        return Family(pictures, sidecar).takeIf(::matches)
    }

    fun accepts(posts: List<Post>): Boolean = family(posts) != null

    fun compose(posts: List<Post>): PostFusion? {
        val family = family(posts) ?: return null
        val pictures = family.pictures.associateBy { CrossPosts.originalKey(it.post) }
        val sidecar = family.link
        val parts = listOf<Pair<Boolean, (Picture) -> String>>(
            false to { it.opening }, true to { it.headline }, false to { it.closing },
            true to { it.emoji }, false to { it.footer }
        )
        val runs = parts.mapNotNull { (visible, value) ->
            val variants = posts.groupBy { post -> pictures[CrossPosts.originalKey(post)]?.let(value).orEmpty() }
                .map { (text, roots) ->
                    FusionVariant(text, roots.mapTo(linkedSetOf()) { it.platform },
                        roots.mapTo(linkedSetOf(), CrossPosts::originalKey), if (visible) null else "")
                }
            if (variants.all { it.text.isBlank() }) null else FusionRun(variants.size == 1, variants)
        }.toMutableList()
        if (sidecar != null) {
            val key = CrossPosts.originalKey(sidecar.post)
            runs += FusionRun(false, listOf(
                FusionVariant("", pictures.values.mapTo(linkedSetOf()) { it.post.platform }, pictures.keys),
                FusionVariant(sidecar.text, setOf(sidecar.post.platform), setOf(key), "")
            ))
        }
        for (post in posts) {
            val key = CrossPosts.originalKey(post)
            val reconstructed = runs.joinToString(" ") { run -> run.variants.single { key in it.originalKeys }.text }
            var original = PostPresentation.content(post)
            repeat(2) { original = Parser.unescapeEntities(original, false) }
            if (!CaptionFieldBlocks.sourcePathMatches(original, reconstructed)) return null
        }
        val first = family.pictures.first()
        val text = listOf(first.headline, first.emoji).filter(String::isNotBlank).joinToString(" ")
        val sources = family.pictures.mapTo(linkedSetOf()) { it.post.platform }
        return PostFusion(listOf(FusionSegment(text, sources, true, pictures.keys)), runs)
    }

    fun collect(groups: List<PostGroup>, owners: Map<String, String?>, checkpoint: () -> Unit): List<PostGroup> {
        val pictures = linkedMapOf<Pair<String, String>, MutableMap<Int, List<Picture>>>()
        val links = hashMapOf<Pair<String, String>, MutableMap<Int, Link>>()
        for ((index, group) in groups.withIndex()) {
            checkpoint()
            val owner = group.posts.map { owners[CrossPosts.originalKey(it)] }.distinct().singleOrNull() ?: continue
            val values = group.posts.mapNotNull(::picture)
            val heading = values.map { it.key }.distinct().singleOrNull()
            if (values.size == group.posts.size && heading != null) {
                pictures.getOrPut(owner to heading) { linkedMapOf() }[index] = values
            } else {
                val bare = group.posts.singleOrNull()?.let(::link) ?: continue
                links.getOrPut(owner to bare.resource) { linkedMapOf() }[index] = bare
            }
        }
        val qualified = pictures.mapNotNull { (scope, bucket) ->
            checkpoint()
            if (bucket.size !in 1..CrossPosts.MAX_EDITIONS) return@mapNotNull null
            val images = bucket.values.flatten()
            if (!matches(Family(images, null))) return@mapNotNull null
            Triple(scope.first, bucket.keys, images)
        }
        val proposals = qualified.map { (owner, _, images) ->
            checkpoint()
            val resource = images.mapNotNull { it.resource }.distinct().singleOrNull()
                ?: return@map emptyList()
            links[owner to resource].orEmpty().entries
                .takeIf { it.size <= CrossPosts.MAX_EDITIONS }
                ?.filter { (_, sidecar) -> matches(Family(images, sidecar)) }
                .orEmpty()
        }
        val uses = proposals.flatten().groupingBy { it.key }.eachCount()
        val replacements = hashMapOf<Int, PostGroup>()
        val removed = hashSetOf<Int>()
        for ((i, entry) in qualified.withIndex()) {
            checkpoint()
            val (_, indexes, images) = entry
            val sidecar = proposals[i].singleOrNull()?.takeIf { uses[it.key] == 1 }
            val all = indexes + listOfNotNull(sidecar?.key)
            if (all.size < 2) continue
            val sources = images.map { it.post } + listOfNotNull(sidecar?.value?.post)
            if (compose(sources) == null) continue
            replacements[all.min()] = PostGroup(sources.sortedWith(compareBy<Post> { it.publishedAt }.thenBy(CrossPosts::originalKey)))
            removed += all - all.min()
        }
        return groups.indices.filterNot { it in removed }.map { replacements[it] ?: groups[it] }
    }
}
