package website.sessions.buyer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import website.sessions.core.design.LocalBrandTheme

/**
 * The moment before a buyer app knows who's signed in. A kept session with a
 * cached viewer passes in a few milliseconds (see `AppSession.bootstrap`), so
 * the page holds its brand's own background, and the spinner only appears if
 * it is still waiting after a beat — never a flash of one.
 */
@Composable
fun LaunchSplash() {
    val brand = LocalBrandTheme.current
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPINNER_DELAY_MS)
        waiting = true
    }
    Box(
        Modifier.fillMaxSize().background(brand.surfaceSecondaryBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (waiting) CircularProgressIndicator(color = brand.accentText)
    }
}

private const val SPINNER_DELAY_MS = 600L
