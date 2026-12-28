package website.sessions.core.design

import android.util.Log
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.sessions.core.R
import website.sessions.core.util.LoadStatus

/**
 * Switches a screen between its skeleton, its content, its empty state and
 * its error state — the Android form of the Swift `LoadingView`.
 *
 * Pass a [skeleton] built from the loaded screen's own layout (the same
 * sections and rows, drawn with [SkeletonText] / [SkeletonView] in the real
 * rows' paddings and type styles) so the swap to content moves nothing. The
 * error state fills the same footprint the content would and never shows the
 * raw failure message: models keep technical detail in
 * [LoadStatus.Failed.message]; people get a friendly, recoverable state.
 * Phases crossfade.
 */
@Composable
fun <T> LoadStateContent(
    status: LoadStatus<T>,
    onRetry: (() -> Unit)?,
    skeleton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    isEmpty: (T) -> Boolean = { false },
    empty: @Composable () -> Unit = {},
    /**
     * How long phases crossfade. A screen whose skeleton was a row's preview,
     * drawn at the loaded layout, passes 0: the parts that match swap in place
     * rather than ghosting two copies mid-fade.
     */
    swapMillis: Int = SessionsMotion.SWAP_MS,
    content: @Composable (T) -> Unit,
) {
    // Each phase keeps the status it last drew, so the outgoing phase can
    // finish fading with its own content while the next one fades in.
    val latest = remember { mutableMapOf<Int, LoadStatus<T>>() }
    val phase = phaseOf(status)
    latest[phase] = status
    // What the model kept of the failure goes to Logcat, since the screen shows only the
    // standard copy (#5513).
    val failure = (status as? LoadStatus.Failed)?.message
    LaunchedEffect(failure) {
        if (failure != null) Log.w("SessionsLoad", "Showing the load error state: $failure")
    }
    Crossfade(
        targetState = phase,
        modifier = modifier.fillMaxSize(),
        animationSpec = tween(swapMillis),
        label = "load-state",
    ) { shown ->
        when (val state = latest[shown] ?: status) {
            is LoadStatus.Idle, is LoadStatus.Loading -> SkeletonScreen { skeleton() }
            is LoadStatus.Failed -> ErrorState(onRetry = onRetry)
            is LoadStatus.Loaded -> Box(Modifier.fillMaxSize()) {
                if (isEmpty(state.value)) empty() else content(state.value)
            }
        }
    }
}

private fun phaseOf(status: LoadStatus<*>): Int = when (status) {
    is LoadStatus.Idle, is LoadStatus.Loading -> 0
    is LoadStatus.Loaded -> 1
    is LoadStatus.Failed -> 2
}

/**
 * The designed "couldn't load" state: an icon, a friendly title and line, and
 * a Try again button when the screen can retry. Leave [title] and [message]
 * null for the standard load-failure copy. Fills its container so a failure
 * keeps the content's footprint. [retrying] keeps the state in place with
 * Try again spinning while the next try runs, so TalkBack's focus stays on
 * the button the user pressed rather than falling off a swapped-out view.
 */
@Composable
fun ErrorState(
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    retrying: Boolean = false,
) {
    EmptyState(
        title = title ?: stringResource(R.string.design_load_error_title),
        message = message ?: stringResource(R.string.design_load_error_message),
        icon = Icons.Outlined.CloudOff,
        modifier = modifier,
    ) {
        if (onRetry != null) {
            SessionsButton(
                stringResource(R.string.design_load_error_retry),
                onRetry,
                variant = ButtonVariant.Primary,
                loading = retrying,
                fullWidth = false,
            )
        }
    }
}

/**
 * The designed empty state for a list, card or screen. Copy rules: say what
 * is missing and what to do — no "yet", no terminal punctuation, no question
 * marks. [compact] draws it as a card inside a list, left-aligned with the
 * rows it replaces, instead of centring it in the screen.
 */
@Composable
fun EmptyState(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    message: String? = null,
    compact: Boolean = false,
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    if (compact) {
        SessionsCard(modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.Top) {
                SessionsIconTile(icon, size = SessionsIconTileSize.Compact)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    if (message != null) {
                        Text(message, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                    }
                    actions()
                }
            }
        }
    } else {
        Box(modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                SessionsIconTile(icon)
                Text(
                    title,
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.sm).semantics { heading() },
                )
                if (message != null) {
                    Text(
                        message,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        textAlign = TextAlign.Center,
                    )
                }
                Column(
                    Modifier.padding(top = Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) { actions() }
            }
        }
    }
}

/** The sizes of [SessionsIconTile], from the web's `IconTile` (16px to the rem). */
enum class SessionsIconTileSize(internal val sp: Int) {
    /** The web's full empty state (`large`, 7rem). */
    Screen(112),

    /** The web's row empty state (`small`, 2.5rem). */
    Compact(40),
}

/**
 * An empty state's icon on its tile, the twin of the web's `IconTile` inside
 * `EmptyState`: a round wash of the surface's ink at 6%, the icon at 45% of
 * the tile in the subdued text colour. Sized in sp converted to dp, so it
 * scales with the person's font size as the web's rem sizes do, up to 1.35×,
 * so the title and actions under it stay on screen. An app with
 * its own page colours (ScoreKeep) passes its [ink] and subdued [tint]. The corner
 * follows the brand's round radius, so a brand that squares its corners
 * squares the tile too. A resource with no picture of its own wears the
 * accent tone instead: [ResourceIconTile].
 */
@Composable
fun SessionsIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: SessionsIconTileSize = SessionsIconTileSize.Screen,
    ink: Color = LocalBrandTheme.current.surfacePrimaryText,
    tint: Color = LocalBrandTheme.current.surfacePrimaryTextSubdued,
) {
    val brand = LocalBrandTheme.current
    val side = minOf(size.sp.sp.toDp(), (size.sp * 1.35f).dp)
    Box(
        modifier
            .size(side)
            .clip(brand.radii.roundShape)
            .background(ink.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(side * 0.45f))
    }
}

/**
 * The hero symbol size for error and confirmation states (an empty state's
 * symbol sits on [SessionsIconTile]): a type token
 * (30sp) converted to dp, so it scales with the person's font size like the
 * Swift Dynamic-Type-scaled symbol instead of sitting at a fixed size.
 */
@Composable
fun heroIconSize(): Dp = 30.sp.toDp()

/** A text size as dp under the current font scale. */
@Composable
fun TextUnit.toDp(): Dp = with(LocalDensity.current) { this@toDp.toDp() }
