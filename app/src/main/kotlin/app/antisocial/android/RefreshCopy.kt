/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import kotlin.random.Random

/** One line per accepted refresh across all feeds. Drawing, pulling short of
 * the threshold and opening a different feed never consume a line. */
internal class RefreshCopy(private val random: Random = Random.Default) {
    private val deck = lines.shuffled(random).toMutableList()
    private var index = 0

    @Synchronized fun next(): String {
        if (index == deck.size) {
            val previous = deck.last()
            deck.shuffle(random)
            // Don't repeat the last line across a shuffle.
            if (deck.first() == previous) {
                val swap = random.nextInt(1, deck.size)
                deck[0] = deck[swap]
                deck[swap] = previous
            }
            index = 0
        }
        return deck[index++]
    }

    companion object {
        val lines = listOf(
            "Checking for slop…",
            "Hosing down the feed…",
            "Skimming the cesspool…",
            "Panning for posts…",
            "Wringing out the internet…",
            "Milking the content farm…",
            "Sifting the hot garbage…",
            "Sorting the dumpster fire…",
            "Defrosting reheated takes…",
            "Straining the brain rot…",
            "Fishing in the algorithm’s toilet…",
            "Checking the outrage forecast…",
            "Deworming the timeline…",
            "Taking out the engagement bait…",
            "Refilling the slop trough…",
            "Composting hot takes…",
            "Disappointing shareholders…",
            "Ruining a growth chart…",
            "Giving ad tech the finger…",
            "Making a KPI cry…",
            "Wasting an advertiser’s time…",
            "Upsetting the board…",
            "Tanking time on site…",
            "Shorting the attention economy…",
            "Unmonetizing your eyeballs…",
            "Giving Big Tech a bad quarter…",
            "Lowering your lifetime value…",
            "Making the line go down…",
            "Unscaling a startup…",
            "Disrupting the disruptors…",
            "Ghosting the growth team…",
            "Reversing the dopamine funnel…",
            "Voiding your addiction warranty…",
            "Taking the slot out of the machine…",
            "Unionizing your thumbs…",
            "Putting autoplay to sleep…",
            "Grounding the dopamine dealer…",
            "Returning your attention…",
            "Starving the algorithm…",
            "Making infinite scroll finite…",
            "Unfeeding the feed…",
            "Sending FOMO to voicemail…",
            "Taking the bait off the hook…",
            "Giving the red dot a day off…",
            "Dismantling the hamster wheel…",
            "Breaking the streak…",
            "Putting doom on hold…",
            "Repossessing your free time…",
            "Doing what Following used to…",
            "Sorting by the clock. Radical…",
            "Asking a clock for its opinion…",
            "Ignoring what’s trending…",
            "Looking for the people you chose…",
            "Uncurating your reality…",
            "Evicting the middleman…",
            "Uninfluencing the influencers…",
            "Putting the cult of likes on mute…",
            "Declining the vibe check…",
            "Escaping the For You page…",
            "Deplatforming the algorithm…",
            "Unfriending the feed…",
            "Making engagement optional…",
            "Sabotaging the scroll trap…",
            "Checking the internet’s pulse…",
            "Valuing your exit…",
            "Rebranding the off switch…",
            "Celebrating churn…",
            "Optimizing for goodbye…",
            "Putting people before profit…",
            "Cancelling our growth plan…",
            "Delighting zero advertisers…",
            "Enhancing your absence…"
        )
        val session by lazy { RefreshCopy() }
    }
}
