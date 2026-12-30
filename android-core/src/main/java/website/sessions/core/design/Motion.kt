package website.sessions.core.design

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The shared motion vocabulary, the Android counterpart of the Swift
 * `SessionsMotion` and the web's `CollapseTransition`. Conditional content
 * animates in with [sessionsEnter] and out with [sessionsExit]; a removed row
 * waits [LEAVE_MS] before the refetch; every transition drops its movement
 * (keeping a short fade) when the system's animator duration scale is 0.
 */
object SessionsMotion {
    /** Skeleton → content → error swaps. */
    const val SWAP_MS = 200

    /** A row collapsing out after a confirmed removal. */
    const val LEAVE_ANIMATION_MS = 280

    /**
     * How long to hold a refetch so a removed row can finish leaving:
     * refetching sooner unmounts it mid-collapse.
     */
    const val LEAVE_MS = 320L

    /** The fade used in place of movement under reduced motion. */
    const val REDUCED_MS = 150

    /**
     * A surface opening over the page (a checkout bar growing into its order summary): the web's
     * `--qui-motion-enter-duration` on `--qui-motion-ease-out`, decelerating.
     */
    const val OVERLAY_ENTER_MS = 280

    /** The same surface closing: the web's exit duration plus 60ms, on `--qui-motion-ease-in`, accelerating. */
    const val OVERLAY_EXIT_MS = 220

    /** `--qui-motion-ease-out`: decelerating, for what arrives. */
    val EaseOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    /** `--qui-motion-ease-in`: accelerating, for what leaves. */
    val EaseIn: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    fun <T> reveal(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
}

/**
 * True when the person has turned animations off (Settings → Accessibility →
 * Remove animations, which sets the animator duration scale to 0) — the
 * Android form of iOS Reduce Motion.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f) == 0f
    }
}

/**
 * A slight pop as something lands that its skeleton didn't have (a Book
 * button, the passkey offer): it grows from 92% with a little overshoot as it
 * fades in. Under reduced motion, the fade alone. iOS's `sessionsPopIn()`
 * (`SessionsMotion.popIn`, a spring of response 0.38 and damping 0.62).
 */
@Composable
fun Modifier.sessionsPopIn(): Modifier {
    val reduce = rememberReduceMotion()
    val scale = remember { Animatable(if (reduce) 1f else 0.92f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(if (reduce) SessionsMotion.REDUCED_MS else SessionsMotion.SWAP_MS)) }
        if (!reduce) scale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
    }
}

/** Fade + expand from the top: the default enter for conditional content. */
@Composable
fun sessionsEnter(): EnterTransition =
    if (rememberReduceMotion()) {
        fadeIn(tween(SessionsMotion.REDUCED_MS))
    } else {
        fadeIn(tween(SessionsMotion.SWAP_MS)) +
            expandVertically(SessionsMotion.reveal<IntSize>(), expandFrom = Alignment.Top)
    }

/** Fade + collapse toward the top: the default exit for conditional content. */
@Composable
fun sessionsExit(): ExitTransition =
    if (rememberReduceMotion()) {
        fadeOut(tween(SessionsMotion.REDUCED_MS))
    } else {
        fadeOut(tween(SessionsMotion.SWAP_MS)) +
            shrinkVertically(tween(SessionsMotion.LEAVE_ANIMATION_MS), shrinkTowards = Alignment.Top)
    }

/**
 * An inline error line that animates in and out instead of popping. Pass
 * null to hide it. Draws in the critical token with a leading icon and is a
 * polite live region, so TalkBack reads it when it appears.
 */
@Composable
fun InlineError(message: String?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    // Keep the last message while the exit plays, so the text does not blank first.
    val shown = remember { arrayOf<String?>(null) }
    if (message != null) shown[0] = message
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = sessionsEnter(),
        exit = sessionsExit(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                Icons.Filled.Error,
                contentDescription = null,
                tint = brand.critical,
                modifier = Modifier.size(18.dp),
            )
            Text(shown[0].orEmpty(), style = SessionsType.rowSubtitle, color = brand.critical)
        }
    }
}
