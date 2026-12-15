/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderFinishTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Before fun isolatedDevice() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("antisocialIsolatedFixtureDevice") == "true")
    }

    @Test fun navigationKeepsOneRealSelectionThroughFastChangesAndMirroring() {
        val active = mutableStateOf("subscription")
        ui.runOnUiThread {
            ui.activity.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ReaderTheme(dark = true) { ReaderNavigation(active.value) { active.value = it } }
                }
            }
        }
        ui.onNodeWithTag("Primary destination follows").assertIsSelected()
        ui.mainClock.autoAdvance = false
        try {
            for (key in listOf("saved", "feed", "discover", "follows")) {
                ui.onNodeWithTag("Primary destination $key").performClick()
                ui.mainClock.advanceTimeBy(48)
                ui.onNodeWithTag("Primary destination $key").assertIsSelected()
                ui.onAllNodes(isSelected()).assertCountEquals(1)
            }
            ui.mainClock.advanceTimeBy(500)
            ui.onNodeWithTag("Primary destination follows").assertIsSelected()
        } finally { ui.mainClock.autoAdvance = true }
    }

    @Test fun shuffledGoodbyesFitANarrowFeedAtLargePrint() {
        val lines=FeedExitCopy.goodbyes
        assertTrue(lines.size >= 40)
        val deck=RefreshCopy(kotlin.random.Random(81),lines)
        val cycle=List(lines.size){deck.next()}
        assertEquals(lines.size,cycle.toSet().size)
        assertEquals(lines.toSet(),cycle.toSet())
        assertNotEquals(cycle.last(),deck.next())
        val note=mutableStateOf(FeedSendOff(cycle.first(),true))
        ui.runOnUiThread {
            ui.activity.setContent {
                ReaderTheme(dark = true) {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.8f),
                        LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Box(Modifier.width(286.dp)) { SendOffBubble(note.value) {} }
                    }
                }
            }
        }
        for (line in cycle) {
            ui.runOnIdle {note.value=FeedSendOff(line,true)}
            val result=mutableListOf<TextLayoutResult>()
            ui.onNodeWithTag("Feed send-off line",useUnmergedTree=true).assertTextEquals(line)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(result)}
            assertFalse(line,result.single().hasVisualOverflow)
            ui.onNodeWithTag("Feed send-off").assertHasClickAction()
        }
    }

    @Test fun largePrintKeepsEveryExitLineAndBothActionsReachable() {
        val seed = mutableIntStateOf(0)
        var source = false
        var earlier = false
        ui.runOnUiThread {
            ui.activity.setContent {
                ReaderTheme(dark = false) {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                        Column(Modifier.width(290.dp).verticalScroll(rememberScrollState())) {
                            FinishedFeed(FeedExitCopy.line(seed.intValue), 3, false, { source = true }, { earlier = true })
                        }
                    }
                }
            }
        }
        val seen = mutableSetOf<String>()
        for (n in 0..64) {
            val line = FeedExitCopy.line(n)
            if (!seen.add(line)) break
            ui.runOnIdle { seed.intValue = n }
            val result = mutableListOf<TextLayoutResult>()
            ui.onNodeWithTag("Feed batch nudge").assertTextEquals(line)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(result) }
            assertFalse(line, result.single().hasVisualOverflow)
        }
        assertTrue(seen.size >= 12)
        ui.onNodeWithText("Source status").performScrollTo().performClick()
        ui.onNodeWithText("Earlier posts").performScrollTo().performClick()
        ui.runOnIdle { assertTrue(source && earlier) }
    }
}
