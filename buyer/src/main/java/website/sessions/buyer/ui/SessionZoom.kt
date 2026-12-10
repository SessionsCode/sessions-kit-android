package website.sessions.buyer.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import website.sessions.core.design.rememberReduceMotion

// A session row grows into its page, as iPhone's `navigationTransition(.zoom)`
// does: Material's container transform, a shared bounds from the tapped row to
// the pushed page, and back into the row when the page is popped. An app opts
// in by laying its nav host in [BuyerSharedTransitions] and handing each
// destination that lists sessions (and the session page, through
// `buyerDestinations`) its animated scope with [ProvideNavAnimatedScope].
// Without either, rows and the page draw as before and the push is the nav
// host's own crossfade. Under reduced motion there is no zoom.

/** The app's shared-transition layout around its nav host; null where it has none (Sessions Kit). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The nav destination's enter/exit scope, which a shared bounds animates against. */
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Lays [content] (the app's nav host) in a shared-transition layout, so a row can zoom into its session. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BuyerSharedTransitions(content: @Composable () -> Unit) {
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) { content() }
    }
}

/** Hands a nav destination's animated scope to the rows and pages inside it. */
@Composable
fun AnimatedVisibilityScope.ProvideNavAnimatedScope(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedScope provides this, content = content)
}

/**
 * Which row the buyer tapped last. Only that row is the zoom's source: a session listed twice on
 * one page (Up next and the schedule under it) grows from where it was tapped, and shrinks back
 * into it.
 */
object SessionZoom {
    internal var tapped by mutableStateOf<Any?>(null)

    /** Marks [row] (a token the row remembers) as the one about to open its session. */
    fun tap(row: Any) {
        tapped = row
    }

    internal fun key(sessionId: String) = "session-zoom:$sessionId"
}

/** A session row the page zooms out of, once it has been tapped ([SessionZoom.tap] with [row]). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sessionZoomSource(sessionId: String, row: Any): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalNavAnimatedScope.current ?: return this
    if (rememberReduceMotion() || SessionZoom.tapped !== row) return this
    return with(shared) {
        this@sessionZoomSource.sharedBounds(
            rememberSharedContentState(SessionZoom.key(sessionId)),
            animated,
        )
    }
}

/** The session page, which grows out of the row that opened it ([sessionZoomSource]). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sessionZoomDestination(sessionId: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalNavAnimatedScope.current ?: return this
    if (rememberReduceMotion()) return this
    return with(shared) {
        this@sessionZoomDestination.sharedBounds(
            rememberSharedContentState(SessionZoom.key(sessionId)),
            animated,
        )
    }
}
