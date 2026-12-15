/* anti social, GPL-3.0-or-later. A little corporate hospitality for each search desk. */
package app.antisocial.android

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BrandingWatermark
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.antisocial.core.Platform

internal data class SearchSpot(val line: String, val sky: Color, val prop: ImageVector, val reaction: ImageVector)

// The icons are props for the robot. The real site marks and destination stay in the selector.
internal fun searchSpot(site: Platform): SearchSpot = with(Icons.Rounded) {
    when (site) {
        Platform.FACEBOOK -> SearchSpot("Find your local community. Meet the six people arguing about a parked car.",
            Color(0xFF98C8FF), DirectionsCar, Forum)
        Platform.INSTAGRAM -> SearchSpot("Find a candid moment. It took three lights, two assistants and 47 tries.",
            Color(0xFFFFA9CB), PhotoCamera, AutoAwesome)
        Platform.X -> SearchSpot("Find the original post before someone screenshots it and wins the argument.",
            Color(0xFFBFCBDD), Campaign, Verified)
        Platform.REDDIT -> SearchSpot("Somebody solved your exact problem eleven years ago. Their username is regrettable.",
            Color(0xFFFFB28D), QuestionAnswer, ArrowUpward)
        Platform.TIKTOK -> SearchSpot("Find the recipe. The ingredients are in part six. Part six is a dance.",
            Color(0xFF80E6E0), MusicNote, LocalDining)
        Platform.LINKEDIN -> SearchSpot("I clicked Search today. Here’s what it taught me about leadership.",
            Color(0xFF9ED9FA), BusinessCenter, EmojiEvents)
        Platform.BLUESKY -> SearchSpot("Find a fresh start with all the same people you blocked on the last app.",
            Color(0xFF92D6FF), Cloud, Block)
        Platform.THREADS -> SearchSpot("A brave new space for unfinished thoughts. Agree?",
            Color(0xFFD3CCE9), ChatBubble, QuestionMark)
        Platform.PINTEREST -> SearchSpot("Find a seven-minute craft. Set aside the weekend.",
            Color(0xFFFFA4A1), PushPin, ContentCut)
        Platform.TUMBLR -> SearchSpot("Find the post that made you cry. It’s somewhere under seventeen reblogs and a soup recipe.",
            Color(0xFF9DB3E1), Repeat, SoupKitchen)
        Platform.TELEGRAM -> SearchSpot("Find breaking news, forwarded from a channel quoting this channel.",
            Color(0xFF8CD7FE), NearMe, Repeat)
        Platform.SNAPCHAT -> SearchSpot("Search fast. Your memories have a shorter shelf life than your streak.",
            Color(0xFFFFE579), Timer, LocalFireDepartment)
        Platform.MASTODON -> SearchSpot("Find your people. First, please select which computer your people live on.",
            Color(0xFFBDB3FF), Dns, Groups)
        Platform.LEMMY -> SearchSpot("Find a community about Linux. To narrow it down, try specifying a second interest.",
            Color(0xFFB4E593), Terminal, Hub)
        Platform.PIXELFED -> SearchSpot("Find a photograph. Yes, we checked. It’s still a photograph.",
            Color(0xFFFFC3A1), Collections, CameraAlt)
        Platform.MISSKEY -> SearchSpot("Find a post, then learn the local dialect of 4,000 custom emoji.",
            Color(0xFFCCEB82), EmojiEmotions, Translate)
        Platform.IFUNNY -> SearchSpot("Find a meme from 2012 with a fresh coat of watermarks.",
            Color(0xFFFFDA76), SentimentVerySatisfied, Icons.AutoMirrored.Rounded.BrandingWatermark)
        Platform.TIEBA -> SearchSpot("Find a thread for any obsession. The top reply is saving a seat.",
            Color(0xFF9DC7FF), Forum, Weekend)
        Platform.TRUTH_SOCIAL -> SearchSpot("We put the conclusion in the company name to save you valuable research time.",
            Color(0xFFCBB3FA), Icons.AutoMirrored.Rounded.FactCheck, Campaign)
        Platform.GETTR -> SearchSpot("Find bold, independent takes. Many arrive in identical packaging.",
            Color(0xFFFFA797), Campaign, ContentCopy)
        Platform.GAB -> SearchSpot("Find a conversation with excellent acoustics. Excellent acoustics. Excellent acoustics.",
            Color(0xFFA1E4AE), GraphicEq, Hearing)
        Platform.RSS -> SearchSpot("Find a feed. Our patented ranking system puts Tuesday after Monday.",
            Color(0xFFFFCC80), RssFeed, CalendarMonth)
        Platform.YOUTUBE -> SearchSpot("Skip the intro. And the sponsor. And the intro to the sponsor.", Color(0xFFFFA797), PlayArrow, SkipNext)
    }
}
