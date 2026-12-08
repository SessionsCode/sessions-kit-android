package website.sessions.core.design

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import website.sessions.core.R

/**
 * A sign-in failure as the callout under its control shows it. [id] is new for
 * every failure, even the same one twice, so the step reacts again (shake,
 * haptic, announcement) on a repeat.
 */
data class SignInProblem(
    val kind: Kind,
    /** What happened beyond the title and what to do next; null for the shared body. */
    val message: String? = null,
    val id: Long = nextId(),
) {
    enum class Kind {
        /** The device has no passkey for Sessions. */
        PasskeyNone,

        /** A passkey was chosen but the ceremony or the server refused it. */
        PasskeyFailed,

        /** A new account's passkey couldn't be saved; the code still creates the account. */
        PasskeySaveFailed,
    }

    private companion object {
        private var counter = 0L

        @Synchronized
        fun nextId() = ++counter
    }
}

/** One next step under a failure. */
data class SignInProblemAction(val label: String, val onClick: () -> Unit)

/**
 * The failure callout: a titled, tinted card under the control that raised it,
 * with what to do next and a dismiss. It makes room for itself on a spring,
 * drops a few dp into place as it fades in, and its icon settles a beat later
 * with a small overshoot; it leaves by fading as it folds. TalkBack reads it
 * as a polite live region. Under reduced motion it only fades.
 */
@Composable
fun SignInProblemCallout(
    problem: SignInProblem?,
    actions: (SignInProblem) -> List<SignInProblemAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    // The last problem, held through the exit so the card folds with its words.
    val shown = remember { arrayOf<SignInProblem?>(null) }
    if (problem != null) shown[0] = problem
    AnimatedVisibility(
        visible = problem != null,
        modifier = modifier,
        enter = if (reduceMotion) {
            fadeIn(tween(SessionsMotion.REDUCED_MS))
        } else {
            expandVertically(
                spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                expandFrom = Alignment.Top,
            ) +
                fadeIn(tween(200, delayMillis = 30)) +
                slideInVertically(spring<IntOffset>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { -it / 10 } +
                scaleIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.97f)
        },
        exit = if (reduceMotion) {
            fadeOut(tween(SessionsMotion.REDUCED_MS))
        } else {
            fadeOut(tween(160)) +
                shrinkVertically(tween(260), shrinkTowards = Alignment.Top) +
                scaleOut(tween(200), targetScale = 0.98f)
        },
    ) {
        val current = shown[0] ?: return@AnimatedVisibility
        // Keyed on the failure so a repeat is a new card: the icon replays and
        // TalkBack's live region announces it again.
        key(current.id) {
            CalloutCard(current, actions(current), onDismiss, reduceMotion)
        }
    }
}

@Composable
private fun CalloutCard(
    problem: SignInProblem,
    actions: List<SignInProblemAction>,
    onDismiss: () -> Unit,
    reduceMotion: Boolean,
) {
    val brand = LocalBrandTheme.current
    val tone = brand.critical
    val title = stringResource(
        when (problem.kind) {
            SignInProblem.Kind.PasskeyNone -> R.string.design_signIn_problem_passkeyNone_title
            SignInProblem.Kind.PasskeyFailed -> R.string.design_signIn_problem_passkeyFailed_title
            SignInProblem.Kind.PasskeySaveFailed -> R.string.design_signIn_problem_passkeySaveFailed_title
        },
    )
    val body = problem.message ?: stringResource(
        when (problem.kind) {
            SignInProblem.Kind.PasskeyNone -> R.string.design_signIn_error_passkeyNone
            SignInProblem.Kind.PasskeyFailed -> R.string.design_signIn_error_passkeyFailed
            SignInProblem.Kind.PasskeySaveFailed -> R.string.design_signIn_error_passkeySaveFailed
        },
    )
    // The icon settles in a beat after the card, keyed on the failure so a
    // repeat replays it.
    val icon = remember(problem.id) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(problem.id) {
        if (!reduceMotion) {
            icon.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .signInCalloutSurface(tone)
            .padding(start = Spacing.md, top = Spacing.md, bottom = Spacing.md, end = Spacing.xs)
            .semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .graphicsLayer {
                    val v = icon.value
                    scaleX = 0.5f + 0.5f * v
                    scaleY = 0.5f + 0.5f * v
                    rotationZ = -12f * (1f - v)
                    alpha = v.coerceIn(0f, 1f)
                }
                .background(tone.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PriorityHigh, contentDescription = null, tint = tone, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f).padding(top = 3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = SessionsType.rowTitleStrong, color = tone)
            Text(body, style = SessionsType.rowSubtitle, color = tone, modifier = Modifier.alpha(0.85f))
            if (actions.isNotEmpty()) {
                // The 48dp targets centre compact text, which leaves a tall gap
                // above and below it; drawn tight to the body and the card's
                // edge (as iOS does) while the targets keep their full size.
                Row(
                    Modifier.trimVertical(top = 10.dp, bottom = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    actions.take(2).forEach { action ->
                        Text(
                            action.label,
                            style = SessionsType.rowSubtitle.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = tone,
                            modifier = Modifier
                                // A comfortable 48dp tap target around compact text.
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = action.onClick)
                                .semantics { role = Role.Button },
                        )
                    }
                }
            }
        }
        val dismiss = stringResource(R.string.design_signIn_problem_dismiss)
        Box(
            Modifier
                .size(48.dp)
                .clickable(onClick = onDismiss)
                .semantics {
                    role = Role.Button
                    contentDescription = dismiss
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = tone.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * The callout's surface — a tinted, rounded, bordered card — in [tone]: the
 * brand's critical colour for a failure, its accent for an offer.
 */
@Composable
fun Modifier.signInCalloutSurface(tone: Color): Modifier {
    val shape = RoundedCornerShape(LocalBrandTheme.current.radii.field)
    return this
        .background(tone.copy(alpha = 0.09f), shape)
        .border(1.dp, tone.copy(alpha = 0.28f), shape)
}

/**
 * Shakes the content once, damped, each time [problem] changes to a new
 * failure, and plays the system's reject haptic — except when there is simply
 * no passkey on the device, which isn't the control misbehaving. Nothing moves
 * under reduced motion; the haptic still plays. A failure already handled
 * isn't replayed when the activity is recreated (rotation).
 */
@Composable
fun Modifier.shakeOnProblem(problem: SignInProblem?): Modifier {
    val offset = remember { Animatable(0f) }
    val reduceMotion = rememberReduceMotion()
    val view = LocalView.current
    var handled by rememberSaveable { mutableLongStateOf(0L) }
    val problemId = problem?.takeIf { it.kind != SignInProblem.Kind.PasskeyNone }?.id
    LaunchedEffect(problemId) {
        if (problemId == null || problemId == handled) return@LaunchedEffect
        handled = problemId
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS,
        )
        if (reduceMotion) return@LaunchedEffect
        offset.snapTo(0f)
        offset.animateTo(
            0f,
            keyframes {
                durationMillis = 420
                -7f at 60
                6f at 140
                -4f at 220
                2f at 300
            },
        )
    }
    return this.graphicsLayer { translationX = offset.value * density }
}

/**
 * Lays the content out `top` and `bottom` shorter than it measures, shifted up
 * by `top`: the visual gap a minimum touch target adds goes, the target stays.
 */
private fun Modifier.trimVertical(top: Dp, bottom: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val trimTop = top.roundToPx()
    val trimmed = (placeable.height - trimTop - bottom.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, trimmed) { placeable.place(0, -trimTop) }
}
