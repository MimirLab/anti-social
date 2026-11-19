/* anti social, GPL-3.0-or-later. Synthetic recording announcement editions. */
package app.antisocial.core

import org.junit.Test
import kotlin.test.*

class RecordingAnnouncementsTest {
    private val at = 1_790_000_000_000L
    private val start = "Workshop volunteers sit down with"
    private val end = "to explain how the neighborhood tool library restores donated equipment for upcoming repair classes."
    private val posts = listOf(
        Post("882101", Platform.X, "https://x.com/workshop/status/882101", "Workshop",
            "$start @averyriver $end\n\nWATCH ⬇️ https://t.co/WorkshopClip",
            publishedAt = at, media = listOf(Media("https://video.fixture.invalid/x.mp4", "video"))),
        Post("882102", Platform.FACEBOOK, "https://www.facebook.com/workshop/posts/882102", "Workshop",
            "$start Avery T. River $end\n\nWATCH:",
            publishedAt = at + 300_000, media = listOf(Media("https://video.fixture.invalid/fb.mp4", "video"))),
        Post("WorkshopClip103", Platform.INSTAGRAM, "https://www.instagram.com/p/WorkshopClip103/", "workshop",
            "$start Avery T. River $end WATCH:",
            title = "▶ $start Avery T. River to explain how the neighborhood tool library...",
            publishedAt = at + 330_000, media = listOf(Media("https://image.fixture.invalid/ig.jpg")))
    )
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

    @Test fun linkedRecordingAnnouncementsShareTheirSentenceWithCompleteSourcePaths() {
        for (editions in listOf(posts, posts.reversed())) {
            val group = group(editions).single()
            assertEquals(posts.toSet(), group.posts.toSet())
            assertEquals(3, group.posts.flatMap { it.media }.size)
            val fusion = assertNotNull(CrossPostFusion.composeCollectedEditions(group.posts))
            assertEquals(1, Regex(Regex.escape(end)).findAll(fusion.segments.single().text).count())
            assertTrue(fusion.segments.single().text.contains("Avery T. River"))
            for (post in posts) {
                val original = CrossPosts.originalKey(post)
                val reconstructed = assertNotNull(fusion.weave).joinToString(" ") { run ->
                    run.variants.single { original in it.originalKeys }.text
                }
                assertEquals(TextWhitespace.collapse(PostPresentation.content(post)).trim(),
                    TextWhitespace.collapse(reconstructed).trim())
            }
        }
    }

    @Test fun anUnlinkedPublisherOrDifferentClaimDestinationAndNameDoNotJoin() {
        val independent = follows.map { it.copy(personId = it.id) }
        assertTrue(group(posts, independent).none { it.posts.size == 3 })
        val x = posts.first()
        val changes = listOf(
            x.copy(body = x.body.replace("donated equipment", "new equipment")),
            x.copy(body = x.body.replace("@averyriver", "@averyrivers")),
            x.copy(body = x.body.replace("https://t.co/WorkshopClip", "https://another.fixture.invalid/video")),
            x.copy(body = x.body.replace("WATCH ⬇️", "WATCH NEXT ⬇️")),
            x.copy(publishedAt = at - 600_000)
        )
        for (changed in changes) {
            val family = listOf(changed) + posts.drop(1)
            assertNull(RecordingAnnouncements.compose(family))
            assertTrue(group(family).none { it.posts.size == 3 })
        }
        val competing = posts[1].copy(body = posts[1].body + " https://t.co/AnotherClip")
        assertNull(RecordingAnnouncements.compose(listOf(x, competing)))
    }
}
