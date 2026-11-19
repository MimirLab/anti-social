/* anti social, GPL-3.0-or-later. Synthetic illustrated article editions. */
package app.antisocial.core

import org.junit.Test
import kotlin.test.*

class IllustratedArticlesTest {
    private val at = 1_790_000_000_000L
    private val headline = "Workshop's new tool library connects neighborhood repair groups with donated equipment for spring classes"
    private val article = "https://example.invalid/news/repair-library-shares-donated-equipment"
    private fun image(name: String, tone: Byte = 100): Media {
        val visual = requireNotNull(VisualFrames.encode(0.8, 45.0, 0, 0, List(48) { 100 }, ByteArray(4096) { tone }))
        return Media("https://images.fixture.invalid/$name.jpg", visualFingerprint = visual)
    }
    private val x = Post("884101", Platform.X, "https://x.com/workshop/status/884101", "Workshop",
        "📰 \"$headline\" 🔥", publishedAt = at, media = listOf(image("x")))
    private val facebook = Post("884102", Platform.FACEBOOK, "https://www.facebook.com/workshop/posts/884102", "Workshop",
        "$headline 🔥\n\nRead: $article", publishedAt = at + 90_000, media = listOf(image("fb", 101)))
    private val instagram = Post("WorkshopNews884103", Platform.INSTAGRAM, "https://www.instagram.com/p/WorkshopNews884103/", "workshop",
        "$headline 🔥", title = "$headline 🔥", publishedAt = at + 95_000, media = listOf(image("ig", 102)))
    private val link = x.copy(id = "884104", canonicalUrl = "https://x.com/workshop/status/884104",
        body = "https://t.co/WorkshopStory", publishedAt = at + 5_000, media = emptyList(), links = listOf(article))
    private val follows = listOf(
        Follow("x", Target(Platform.X, TargetKind.PROFILE, "workshop", "https://x.com/workshop"), "Workshop", personId = "workshop-owner"),
        Follow("fb", Target(Platform.FACEBOOK, TargetKind.PROFILE, "workshop", "https://www.facebook.com/workshop"), "Workshop", personId = "workshop-owner"),
        Follow("ig", Target(Platform.INSTAGRAM, TargetKind.PROFILE, "workshop", "https://www.instagram.com/workshop/"), "Workshop", personId = "workshop-owner")
    )
    private fun group(values: List<Post>, sources: List<Follow> = follows): List<PostGroup> {
        val memberships = values.associate { post ->
            CrossPosts.originalKey(post) to setOf(sources.single { it.target.platform == post.platform }.id)
        }
        return CrossPosts.group(values, sources, memberships)
    }

    @Test fun sameWholePictureAndHeadlineCollectWithAnExactLinkEdition() {
        val posts = listOf(x, facebook, instagram, link)
        for (values in listOf(posts, posts.reversed())) {
            val group = group(values).single()
            assertEquals(posts.toSet(), group.posts.toSet())
            assertTrue(CrossPosts.illustratedArticleCollection(group.posts))
            val caption = assertNotNull(CrossPostFusion.composeCollectedEditions(group.posts))
            assertEquals("$headline 🔥", caption.segments.single().text)
            for (post in posts) {
                val key = CrossPosts.originalKey(post)
                val path = assertNotNull(caption.weave).joinToString(" ") { run ->
                    run.variants.single { key in it.originalKeys }.text
                }
                assertTrue(CaptionFieldBlocks.sourcePathMatches(PostPresentation.content(post), path))
            }
        }
    }

    @Test fun changedPicturesClaimsAndDestinationsRefuseTheNewProof() {
        val changes = listOf(
            facebook.copy(media = listOf(image("edited", 180.toByte()))),
            facebook.copy(body = facebook.body.replace("new tool library", "cancelled tool library")),
            facebook.copy(body = facebook.body + "\nCorrection: classes are cancelled."),
            facebook.copy(links = listOf("https://example.invalid/news/another-different-event"))
        )
        for (changed in changes) assertFalse(CrossPosts.illustratedArticleCollection(listOf(x, changed, link)))
        assertFalse(CrossPosts.illustratedArticleCollection(listOf(x, facebook, link.copy(links = emptyList()))))
        assertFalse(CrossPosts.illustratedArticleCollection(listOf(x, facebook, link.copy(publishedAt = at + 180_000))))
        assertFalse(CrossPosts.illustratedArticleCollection(listOf(x, facebook,
            link.copy(canonicalUrl = "https://x.com/another/status/884104"))))
        val independent = follows.map { it.copy(personId = it.id) }
        assertTrue(group(listOf(x, facebook, instagram, link), independent).none { it.posts.size == 4 })
    }

    @Test fun twoEligibleLinkOnlyEditionsCannotChooseAnArbitraryWinner() {
        val secondLink = link.copy(id = "884105", canonicalUrl = "https://x.com/workshop/status/884105",
            body = "https://t.co/AnotherStory")
        val group = group(listOf(x, facebook, instagram, link, secondLink))
        assertTrue(group.any { it.posts.toSet() == setOf(x, facebook, instagram) })
        assertTrue(group.none { it.posts.size > 3 })
    }
}
