/* anti social, GPL-3.0-or-later. Literal editions of a recording announcement. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

/** Compare the complete sentence around one name or handle. The separate
 * recording and preview editions remain available with their source credit. */
internal object RecordingAnnouncements {
    private val watch = Regex("""\s+(WATCH[ \t]*(?::|[⬆⬇]\uFE0F?))$""", RegexOption.IGNORE_CASE)
    private val handle = Regex("@[A-Za-z]{8,30}")
    private val name = Regex("[A-Z][a-z]{2,}(?: [A-Z]\\.)? [A-Z][a-z]{2,}")

    private data class Edition(
        val caption: AnnouncementEditions.Caption,
        val sentence: List<String>,
        val watch: String,
        val link: String?,
        val video: Boolean
    ) {
        val post get() = caption.post
    }

    private fun prepare(post: Post): Edition? {
        if (post.preview || post.parentId != null || post.recoveredArchive != null ||
            post.publishedAt?.let { it > 0 } != true || post.body.length.toLong() + post.title.length > 1024 ||
            !post.body.contains("watch", ignoreCase = true) ||
            SocialLinkHosts.platform(post.canonicalUrl) != post.platform ||
            !ContentIdentity.key(post.platform, post.canonicalUrl).startsWith("post:")) return null
        val medium = post.media.singleOrNull() ?: return null
        if (medium.url == post.avatar || (medium.type != "video" && medium.type != "image")) return null
        val caption = AnnouncementEditions.caption(post) ?: return null
        val ending = watch.find(caption.message) ?: return null
        val sentence = TextWhitespace.collapse(caption.message.take(ending.range.first)).trim()
        if (sentence.lastOrNull() !in listOf('.', '!') || sentence.endsWith("...") || '…' in sentence ||
            sentence.length < 105 || '\ufffd' in sentence || PostPresentation.destinationLabels(sentence).any()) return null
        val words = sentence.split(' ')
        if (words.size !in 15..80) return null
        val references = caption.referenceTokens
        if (references.size > 1) return null
        val shortLink = references.singleOrNull()
        if (shortLink != null && (!CrossPosts.opaqueLink(shortLink) || shortLink.toHttpUrlOrNull()?.fragment != null)) return null
        if (PostLinks.urls(post).any { it != shortLink && !CrossPosts.originalLink(it, post) &&
                it != medium.url && it != medium.preview && !CrossPosts.nitterMentionLink(post, it) }) return null
        if (!CrossPostFusion.neutralMaterialFraming(post)) return null
        return Edition(caption, words, ending.groupValues[1], shortLink, medium.type == "video")
    }

    /** Nomination still uses the publisher's existing candidate allowance. */
    fun anchor(post: Post): String? {
        val edition = prepare(post) ?: return null
        return (edition.sentence.take(4) + edition.sentence.takeLast(5)).joinToString(" ")
    }

    fun compose(posts: List<Post>): PostFusion? {
        if (posts.size !in 2..CrossPosts.MAX_EDITIONS || posts.none { '@' in it.body } ||
            posts.map { it.platform }.distinct().size != posts.size) return null
        val editions = posts.map { prepare(it) ?: return null }
        val times = editions.map { requireNotNull(it.post.publishedAt) }
        if (times.max() - times.min() > 10 * 60_000L || editions.none { it.video } ||
            editions.mapNotNull { it.link }.distinct().size > 1) return null

        val shortest = editions.minOf { it.sentence.size }
        val first = editions.first().sentence
        val prefix = (0 until shortest).takeWhile { index -> editions.all { it.sentence[index] == first[index] } }.size
        val suffix = (1..(shortest - prefix)).takeWhile { offset -> editions.all {
            it.sentence[it.sentence.size - offset] == first[first.size - offset]
        } }.size
        if (prefix < 4 || suffix < 5 || prefix + suffix < 14) return null
        val start = first.take(prefix).joinToString(" ")
        val end = first.takeLast(suffix).joinToString(" ")
        if (start.length + end.length < 96 || (first.take(prefix) + first.takeLast(suffix)).distinct().size < 11) return null

        val names = editions.map { it.sentence.subList(prefix, it.sentence.size - suffix).joinToString(" ") }.distinct()
        val tag = names.singleOrNull(handle::matches) ?: return null
        val spelled = names.singleOrNull(name::matches) ?: return null
        if (names.size != 2 || '@' in start || '@' in end) return null
        val parts = spelled.split(' ')
        val fullSpelling = parts.joinToString("").replace(".", "")
        val withoutInitial = parts.first() + parts.last()
        val letters = tag.removePrefix("@").lowercase(Locale.ROOT)
        if (letters != fullSpelling.lowercase(Locale.ROOT) && letters != withoutInitial.lowercase(Locale.ROOT)) return null

        fun variant(value: String, sources: List<Edition>) =
            FusionVariant(value, sources.mapTo(linkedSetOf()) { it.post.platform },
                sources.mapTo(linkedSetOf()) { CrossPosts.originalKey(it.post) })
        fun run(value: (Edition) -> String): FusionRun {
            val variants = editions.groupBy(value).map { (text, sources) -> variant(text, sources) }
            return FusionRun(variants.size == 1, variants)
        }
        val runs = listOf(
            FusionRun(true, listOf(variant(start, editions))),
            run { it.sentence.subList(prefix, it.sentence.size - suffix).joinToString(" ") },
            FusionRun(true, listOf(variant(end, editions))),
            run { it.watch }
        )
        return AnnouncementEditions.finishPassages(editions.map { it.caption }, runs)
    }
}
