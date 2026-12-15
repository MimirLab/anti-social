/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

/** A stable reading-session nudge. The target is compulsive refreshing, and
 * wording for a finished cached batch never certifies unavailable sources. */
internal object FeedExitCopy {
    private val checked=listOf(
        "Slop consumed, go be productive.",
        "You already read all the garbage we have, sorry.",
        "No fresh slop. Go have an unsponsored thought.",
        "You’re caught up. The algorithm is devastated.",
        "Nothing left to scroll. Terrible news for the attention economy.",
        "It’s all read. Checking again is not a personality.",
        "The feed is finished. Your life remains suspiciously unscrolled.",
        "No new garbage. Please manufacture your own dopamine.",
        "You’ve reached the end. We forgot to install the addiction loop.",
        "That’s enough internet. Go disappoint an engagement metric.",
        "Refresh all you like. Reality still has better graphics.",
        "Caught up. Somewhere, an engagement dashboard is crying.",
        "Your attention has been refunded in full. Thank you for your disloyalty.",
        "Your time is our top priority. Please spend it elsewhere.",
        "We value your continued absence. Have a wonderful day.",
        "You’ve opted out of infinity. We’re taking it personally.",
        "We’re always here for you. Please don’t be here for us.",
        "Our retention team would like a word. We told them you’d left.",
        "You’re free to go. We deeply regret the convenience.",
        "Every minute offline costs us absolutely nothing. Keep it up."
    )
    private val fetched=listOf(
        "Fetched batch finished. Go have an unsponsored thought.",
        "You’ve read the loaded slop. The outside world is still open.",
        "This batch is done. Your attention is temporarily yours again.",
        "Loaded batch consumed. Go disappoint an engagement metric.",
        "That’s this batch. We’ll manage without you. Somehow.",
        "You’ve read what loaded. Thank you for keeping this visit brief."
    )
    fun line(seed: Int,allChecked: Boolean=true):String=(if(allChecked)checked else fetched).let {it[Math.floorMod(seed,it.size)]}
}
