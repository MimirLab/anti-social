/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import kotlin.random.Random

/** Draw only when a message is shown. Separate decks keep the goodbye
 * independent of how many lines a slow check needed. */
internal class RefreshCopy(private val random: Random = Random.Default, bank: List<String> = lines) {
    private val deck = bank.shuffled(random).toMutableList().also { require(it.size > 1) }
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
            "Enhancing your absence…",
            "Auditing the slop budget…",
            "Asking if you’re still scrolling…",
            "Reheating yesterday’s beef…",
            "Rejecting cookies for sport…",
            "Muting the main character…",
            "Waking the unpaid intern…",
            "Counting surviving brain cells…",
            "Sending likes to a nice farm…",
            "Putting the feed on a leash…",
            "Finding the skip ad button…",
            "Turning clicks into crickets…",
            "Evacuating the comment section…",
            "Cutting the feed’s allowance…",
            "Holding a funeral for reach…",
            "Looking for the off ramp…",
            "Letting a streak die in peace…",
            "Unboxing a sense of proportion…",
            "Checking the refresh button’s pulse…",
            "Asking the void to hold…",
            "Draining the rage jacuzzi…",
            "Checking for artisanal spam…",
            "Putting a lid on the discourse…",
            "Looking for signs of a hobby…",
            "Releasing the captive audience…",
            "Outsourcing drama to strangers…",
            "Deleting a meeting about you…",
            "Showing the door to autoplay…",
            "Firing the retention team…",
            "Flushing the engagement funnel…",
            "Capping the irony supply…",
            "Making the CEO take the bus…",
            "Declining a free trial of panic…",
            "Giving your thumb a union break…",
            "Turning off the applause sign…",
            "Telling the algorithm you moved…",
            "Losing you as a lead…",
            "Returning rage to sender…",
            "Untangling parasocial ties…",
            "Reading the room for once…",
            "Checking under the couch…",
            "Squeezing the last hot take…",
            "Letting the bots debate…",
            "Skipping the part about crypto…",
            "Taking the bait to recycling…",
            "Moving fast and fixing things…",
            "Consulting the council of bots…",
            "Turning off the outrage tap…",
            "Bringing back the end credits…",
            "Devaluing a blue check…",
            "Making the scroll bar finite…",
            "Looking busy for investors…",
            "Refusing to go viral…",
            "Picking a fight with autoplay…",
            "Sending ads into hiding…",
            "Reducing daily active humans…",
            "Issuing a full dopamine refund…"
        )
        val session by lazy { RefreshCopy() }
    }
}
