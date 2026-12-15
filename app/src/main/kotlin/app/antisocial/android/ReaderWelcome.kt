/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal enum class ReaderScene { FEED, SEARCH, SUBSCRIPTIONS, LIBRARY, HISTORY, BUSINESSES, EVENTS }

/** Let the illustration carry the joke. Actions, errors and permissions stay literal. */
@Composable internal fun ReaderWelcome(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    scene: ReaderScene = ReaderScene.FEED,
    showArtwork: Boolean = true,
    searchPlatform: app.antisocial.core.Platform? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showArtwork) {
            PressIllustration(scene, searchPlatform)
            Spacer(Modifier.height(if (scene == ReaderScene.EVENTS) 10.dp else 16.dp))
        }
        Text(title, Modifier.widthIn(max = 336.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(7.dp))
        Text(description, Modifier.widthIn(max = 316.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            action()
        }
    }
}
