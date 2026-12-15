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
    // The transient bubble supplies the headline. Never deal this copy for a
    // partial check, or make the permanent footer change on a timer.
    val goodbyes = listOf(
        "Go be productive. We’ll try to cope.",
        "You’re free! Please exit through the gift shop.",
        "Your thumb has clocked out. Be a good boss.",
        "We value your time. Kindly take it elsewhere.",
        "Thanks for making our retention numbers worse.",
        "Your next recommended activity is closing this app.",
        "A shareholder just felt a little chill.",
        "You’ve unlocked the rest of your day.",
        "Your attention has been refunded in full.",
        "Please enjoy a word from absolutely no sponsors.",
        "You’ve reached the end of the internet we ordered.",
        "Great news! We have nothing else to sell you.",
        "Our growth team is sobbing. Beautiful work.",
        "Thank you for choosing to stop choosing us.",
        "No more posts. You’ll have to form your own opinion.",
        "Your free trial of giving a damn has expired.",
        "We’ve matched you with a nearby exit.",
        "That was the last drop. Go drink some water.",
        "You can put the phone down. It won’t feel a thing.",
        "Today’s suggested unfollow is this app.",
        "Your next episode will begin never.",
        "You’ve earned a little less screen time. Spend it all.",
        "Go look at a bird. No need to tell us which one.",
        "We regret to inform you that you have a life.",
        "Your streak is in danger. Let it be.",
        "Our algorithm recommends a nice long absence.",
        "We’d love to see less of you. Have a lovely day!",
        "Put us in your pocket and go cause a little joy.",
        "The slot machine is empty. Keep the change.",
        "We’ve run out of bait. Swim free, gorgeous.",
        "You’re all caught up. Now go be hard to reach.",
        "Another refresh? In this attention economy?",
        "This concludes our attempt to waste your time.",
        "You scrolled. We billed nobody. A pleasure.",
        "The void is closed for lunch. Go join it.",
        "Somewhere a product manager just lost a bonus.",
        "Thanks for scrolling responsibly. Now get out.",
        "That’s the whole feed. Please return your tray.",
        "Your eyes are yours again. Point them at a tree.",
        "Go make a memory we can’t sell.",
        "Try a conversation with no reply count.",
        "You’re done here. We’re so proud and so broke.",
        "No more slop. The trough is dishwasher safe.",
        "Thanks for your attention. We’ve put it back.",
        "You’ve been promoted to offline. Congratulations!",
        "We saved you a seat somewhere else.",
        "Your escape was a delight to facilitate.",
        "One more pull won’t make the internet better."
    )
    private val goodbyeDeck by lazy { RefreshCopy(bank = goodbyes) }
    fun nextGoodbye() = goodbyeDeck.next()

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
