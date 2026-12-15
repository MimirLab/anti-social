/* anti social, GPL-3.0-or-later. Frozen caption groups and local media evidence. */
package app.antisocial.core

/**
 * Each source group supplies at most one candidate key. A key narrows the
 * work, never proves a collection. Only the route can validate the full union.
 * In particular a recording can require witnesses on two different platforms,
 * so an unprovable prefix does not imply an unprovable family.
 */
internal object MediaFamilies {
    private val chronological = compareBy<Post> { it.publishedAt ?: Long.MAX_VALUE }.thenBy(CrossPosts::originalKey)

    fun <K : Any> collect(
        groups: List<PostGroup>,
        bucketLimit: Int,
        checkpoint: () -> Unit,
        proof: (List<Post>) -> Boolean,
        key: (List<Post>) -> K?
    ): List<PostGroup> {
        if (groups.size < 2) return groups
        val buckets = linkedMapOf<K, MutableList<Int>>()
        groups.forEachIndexed { index, group ->
            checkpoint()
            val identity = key(group.posts) ?: return@forEachIndexed
            buckets.getOrPut(identity) { mutableListOf() }.add(index)
        }
        val replacements = hashMapOf<Int, PostGroup>()
        val removed = hashSetOf<Int>()
        fun qualifies(indexes: List<Int>): Boolean {
            if (indexes.sumOf { groups[it].posts.size } > CrossPosts.MAX_EDITIONS) return false
            checkpoint()
            return proof(indexes.flatMap { groups[it].posts })
        }
        fun replace(indexes: List<Int>) {
            val originals = indexes.flatMap { groups[it].posts }.sortedWith(chronological)
            replacements[indexes.first()] = PostGroup(originals)
            removed += indexes.drop(1)
        }
        for (bucket in buckets.values) {
            if (bucket.size !in 2..bucketLimit) continue
            val order = bucket.sortedWith(compareBy<Int> { groups[it].posts.minOf { p -> p.publishedAt ?: Long.MAX_VALUE } }
                .thenBy { CrossPosts.originalKey(groups[it].primary) })
            if (qualifies(order)) {
                replace(order)
                continue
            }
            // Different time windows or competing material can share a key.
            // Retain the chronological partition and require each proposed
            // union to qualify in full. A middle match cannot bridge two groups.
            if (order.size == 2) continue
            val families = mutableListOf<MutableList<Int>>()
            for (index in order) {
                checkpoint()
                val target = families.asSequence().filter { qualifies(it + index) }.singleOrNull()
                if (target == null) families += mutableListOf(index) else target += index
            }
            families.filter { it.size > 1 }.forEach(::replace)
        }
        if (removed.isEmpty()) return groups
        return groups.indices.filterNot { it in removed }.map { replacements[it] ?: groups[it] }
    }
}
