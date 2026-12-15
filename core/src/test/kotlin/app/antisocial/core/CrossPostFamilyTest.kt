/* anti social, GPL-3.0-or-later. Platform-independent grouping invariants. */
package app.antisocial.core

import kotlinx.coroutines.runBlocking
import kotlin.test.*
import org.junit.Test

class CrossPostFamilyTest {
    private val time = 1_790_000_000_000L
    private val profiles = mapOf(
        Platform.X to "https://x.com/workshop",
        Platform.BLUESKY to "https://bsky.app/profile/workshop.test",
        Platform.INSTAGRAM to "https://www.instagram.com/workshop",
        Platform.FACEBOOK to "https://www.facebook.com/workshop"
    )
    private val follows = profiles.map { (platform, url) ->
        Follow(platform.id, Target(platform, TargetKind.PROFILE, url.substringAfterLast('/'), url), "Workshop", personId = "one")
    }
    private fun edition(platform: Platform, id: Int, path: String, offset: Long, role: SourceRole = SourceRole.ALTERNATE): Post {
        val url = profiles.getValue(platform) + path + id
        val root = if (role == SourceRole.ORIGINAL) profiles.getValue(platform) else "https://public.example"
        return Post("$id", platform, url, "Workshop", "Tonight we unveil the restored clock. 🔔",
            publishedAt = time + offset, media = listOf(Media("https://images.example/$id.jpg")),
            provenance = Provenance(Source(platform, role.name, root, role = role), time + 500_000, root))
    }
    private val x = edition(Platform.X, 101, "/status/", 0)
    private val blue = edition(Platform.BLUESKY, 202, "/post/", 12_000)
    private val fb = edition(Platform.FACEBOOK, 303, "/posts/", 30_000, SourceRole.ORIGINAL)
        .copy(canonicalUrl = "https://www.facebook.com/1122334455/posts/9192837465")
    private val alt = edition(Platform.FACEBOOK, 404, "/posts/pfbidSeparateEdition", 30_000)
    private val ig = edition(Platform.INSTAGRAM, 505, "/p/", 55_000).copy(canonicalUrl = "https://www.instagram.com/p/Clock505/")
    private val family = listOf(fb, alt, x, blue)
    private fun supplied(rows: List<Post>) = rows.associate { it.identityKey to setOf(it.platform.id) }
    private fun groups(rows: List<Post>) = CrossPosts.group(rows, follows, supplied(rows))

    @Test fun twoEquivalentAcquisitionsDoNotCompeteForTheSameUnanimousOutsideEditions() {
        for (rows in listOf(family, listOf(fb, alt, ig, x), family + ig)) {
            for (order in rows.indices.map { rows.drop(it) + rows.take(it) } + listOf(rows.reversed())) {
                val group = groups(order).single()
                assertEquals(rows.toSet(), group.posts.toSet())
                assertEquals(rows.size, group.posts.size)
                assertEquals(rows.size, group.posts.flatMap { it.media }.distinct().size)
                assertEquals(x, group.primary)
            }
        }
    }

    @Test fun theSameEvidenceWorksWhenADifferentPlatformSuppliesTheTwoEditions() {
        val first = edition(Platform.INSTAGRAM, 33, "/p/", 70_000, SourceRole.ORIGINAL)
            .copy(canonicalUrl = "https://www.instagram.com/p/Clock33/")
        val rows = listOf(first, ig.copy(publishedAt = first.publishedAt), blue, x)
        assertEquals(rows.toSet(), groups(rows).single().posts.toSet())
    }

    @Test fun ambiguousPairsNeedIndependentPeersAndCannotBorrowAnAccountOrDestination() {
        fun separate(rows: List<Post>) {
            val result = groups(rows)
            assertEquals(rows.size, result.sumOf { it.posts.size })
            assertTrue(result.none { group -> group.posts.count { it.platform == Platform.FACEBOOK } > 1 })
        }
        separate(listOf(fb, alt))
        separate(listOf(x, fb, alt))
        for (other in listOf(alt.copy(publishedAt = time + 30_001), alt.copy(author = "Another workshop"),
            alt.copy(links = listOf("https://site.example/article/other")), alt.copy(provenance = fb.provenance),
            alt.copy(body = alt.body.replace("clock", "bell")), alt.copy(body = alt.body.replace(".", "?")),
            alt.copy(body = alt.body + " 20"), alt.copy(parentId = "reply"), alt.copy(preview = true))) {
            separate(listOf(x, blue, fb, other))
        }
        val extra = alt.copy(id = "555", media = listOf(Media("https://images.example/555.jpg")), canonicalUrl = "https://www.facebook.com/another/posts/pfbidUnrelated555")
        separate(family + extra)
        assertTrue(CrossPosts.group(family, follows, supplied(family) - alt.identityKey).size > 1)
        assertTrue(CrossPosts.group(family, follows.map { it.copy(personId = it.id) }, supplied(family)).size > 1)
    }

    @Test fun addingASecondCaptureAndReusingAnalysisDoesNotSplitTheAnnouncement() = runBlocking {
        val projection = CrossPosts.sourceProjection(follows, supplied(family))
        val initial = family - alt
        assertEquals(initial.toSet(), projection.group(initial).single().posts.toSet())
        assertEquals(family.toSet(), projection.group(family).single().posts.toSet())
        val invalid = family.map { if (it == alt) it.copy(author = "Other") else it }
        assertEquals(groups(invalid), projection.group(invalid))
        assertTrue(projection.group(invalid).size > 1)
        assertEquals(family.toSet(), projection.group(family.reversed()).single().posts.toSet())
    }

    @Test fun everySubsetOfObservedImagesPreservesTheCompletedCaptionFamily() {
        // Four editions have six possible pair observations. Exercise all 64
        // evidence snapshots, including inconsistent intermediate observations.
        val pairs = family.indices.flatMap { i -> (i + 1 until family.size).map { j ->
            setOf(family[i].identityKey, family[j].identityKey)
        } }
        for (mask in 0 until (1 shl pairs.size)) {
            val grouped = CrossPosts.group(family, follows, supplied(family)) { a, b ->
                val bit = pairs.indexOf(setOf(a.identityKey, b.identityKey))
                bit >= 0 && (mask and (1 shl bit)) != 0
            }
            assertEquals(1, grouped.size, "Evidence mask $mask")
            assertEquals(family.toSet(), grouped.single().posts.toSet())
        }
    }

    @Test fun aDirectRepeatAndOneMatchingPictureCannotStrandTheThirdEdition() {
        val repeat = alt.copy(id = "808", canonicalUrl = "https://www.facebook.com/workshop/posts/808",
            media = listOf(Media("https://images.example/808.jpg")))
        val rows = listOf(x, alt, repeat)
        assertEquals(1, groups(rows).size)
        for (sibling in listOf(alt, repeat)) {
            val observed = listOf(x.copy(media = sibling.media), alt, repeat)
            assertEquals(observed.toSet(), groups(observed).single().posts.toSet())
        }
    }

    @Test fun historicalCopiesCannotExhaustTheCurrentCaptionBudget() {
        val current = listOf(x, blue)
        val old = (1..140).map { index ->
            edition(Platform.X, 700 + index, "/status/", -index * 4L * CachePolicy.DAY)
        }
        for (rows in listOf(old + current, current.reversed() + old.reversed())) {
            val result = groups(rows)
            assertEquals(old.size + 1, result.size)
            assertEquals(current, result.single { x in it.posts }.posts)
            assertEquals(rows.size, result.sumOf { it.posts.size })
        }
    }
}
