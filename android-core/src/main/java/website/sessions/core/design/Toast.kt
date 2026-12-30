package website.sessions.core.design

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import website.sessions.core.R
import java.util.UUID

/**
 * A short report of something that just happened — "Cancelled Spin 45",
 * "Couldn’t remove Visa •••• 4242". Name the object: the toast is the answer
 * to "did that work". [detail] is a second line, the server's own message on
 * a failure.
 */
data class Toast(
    val message: String,
    val detail: String? = null,
    val tone: Tone = Tone.Positive,
    val id: String = UUID.randomUUID().toString(),
) {
    enum class Tone { Neutral, Positive, Critical }
}

/**
 * Holds the toast on screen — the Android form of the Swift `ToastCenter`.
 * One per app, installed at the root with [ToastHost] and read anywhere
 * through [LocalToastCenter]. A new toast replaces the current one; it
 * dismisses itself after 4 s (6 s for a critical one).
 */
@Stable
class ToastCenter {
    var current: Toast? by mutableStateOf(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var dismissJob: Job? = null

    /**
     * Every [ToastLayer] on screen for this center, oldest first. A modal
     * sheet is a window of its own above the app's, so a toast drawn at the
     * root sits under the sheet and its scrim; each sheet draws a layer too
     * ([SessionsModalBottomSheet]), and only the newest, the frontmost,
     * shows the toast.
     */
    private val layers = mutableStateListOf<Any>()

    /** The toast whose haptic has played, so a layer taking over doesn't play it again. */
    private var buzzed: String? = null

    internal fun attach(layer: Any) {
        layers.add(layer)
    }

    internal fun detach(layer: Any) {
        layers.remove(layer)
    }

    internal fun isFront(layer: Any) = layers.lastOrNull().let { it == null || it === layer }

    internal fun claimHaptic(toast: Toast): Boolean {
        if (buzzed == toast.id) return false
        buzzed = toast.id
        return true
    }

    fun show(toast: Toast) {
        current = toast
        dismissJob?.cancel()
        val millis = if (toast.tone == Toast.Tone.Critical) 6_000L else 4_000L
        dismissJob = scope.launch {
            delay(millis)
            if (current?.id == toast.id) current = null
        }
    }

    fun show(message: String, detail: String? = null, tone: Toast.Tone = Toast.Tone.Positive) =
        show(Toast(message, detail, tone))

    fun dismiss() {
        dismissJob?.cancel()
        current = null
    }
}

/** The app's [ToastCenter]; [ToastHost] provides it at the root. */
val LocalToastCenter = staticCompositionLocalOf { ToastCenter() }

/**
 * Installs the toast layer around [content]: provides [center] through
 * [LocalToastCenter] and draws the current toast at the top of the window,
 * above every screen, so a toast fired as a confirmation sheet closes stays
 * on screen instead of leaving with the sheet. Apply once, at the app root,
 * inside `SessionsTheme` so toasts take the business's colours.
 */
@Composable
fun ToastHost(center: ToastCenter = remember { ToastCenter() }, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalToastCenter provides center) {
        Box(Modifier.fillMaxSize()) {
            content()
            ToastLayer(center, Modifier.align(Alignment.TopCenter))
        }
    }
}

/**
 * The toasts [center] shows, stacked at the top of [modifier]'s box: what
 * [ToastHost] draws over its content. Sessions Kit draws it over its
 * provider's content without [ToastHost]'s fill. With several layers on
 * screen for one center (the root's, and one in each open sheet), only the
 * one composed last draws, so a toast shows once, in front.
 */
@Composable
fun ToastLayer(center: ToastCenter, modifier: Modifier) = ToastLayer(center, modifier, active = true)

/**
 * [ToastLayer], which stands aside while [active] is false: it stays composed,
 * so a toast it is showing animates out, but it is no longer a layer the
 * toast can show in. A sheet passes false from the moment it starts to hide,
 * so the layer under it takes the toast then, instead of the toast riding
 * down with the sheet and sliding in a second time once the sheet is gone.
 */
@Composable
internal fun ToastLayer(center: ToastCenter, modifier: Modifier, active: Boolean) {
    val reduceMotion = rememberReduceMotion()
    val layer = remember { Any() }
    DisposableEffect(center, active) {
        if (active) center.attach(layer)
        onDispose { center.detach(layer) }
    }
    val toast = center.current?.takeIf { active && center.isFront(layer) }
    // Keep the last toast while it animates out.
    val last = remember { arrayOf<Toast?>(null) }
    if (toast != null) last[0] = toast
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = toast != null

    val view = LocalView.current
    LaunchedEffect(toast?.id) {
        val shown = toast ?: return@LaunchedEffect
        if (!center.claimHaptic(shown)) return@LaunchedEffect
        val constant = when (shown.tone) {
            Toast.Tone.Positive ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.CONTEXT_CLICK
            Toast.Tone.Critical ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
                else HapticFeedbackConstants.LONG_PRESS
            Toast.Tone.Neutral -> null
        }
        constant?.let { view.performHapticFeedback(it) }
    }

    AnimatedVisibility(
        visibleState = visible,
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        enter = if (reduceMotion) fadeIn(tween(SessionsMotion.REDUCED_MS))
        else slideInVertically(SessionsMotion.reveal()) { -it } + fadeIn(tween(SessionsMotion.SWAP_MS)),
        exit = if (reduceMotion) fadeOut(tween(SessionsMotion.REDUCED_MS))
        else slideOutVertically(tween(SessionsMotion.LEAVE_ANIMATION_MS)) { -it } + fadeOut(tween(SessionsMotion.SWAP_MS)),
    ) {
        last[0]?.let { ToastCard(it, onDismiss = center::dismiss) }
    }
}

@Composable
private fun ToastCard(toast: Toast, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    val dismissLabel = stringResource(R.string.design_toast_dismiss)
    val (icon, tint) = when (toast.tone) {
        Toast.Tone.Positive -> Icons.Filled.CheckCircle to brand.positive
        Toast.Tone.Critical -> Icons.Filled.Error to brand.critical
        Toast.Tone.Neutral -> Icons.Filled.Info to brand.accent
    }
    val shape = brand.radii.cardShape
    Row(
        Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false)
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            .border(BorderStroke(0.5.dp, brand.surfacePrimaryBorder.copy(alpha = 0.6f)), shape)
            .clickable(onClickLabel = dismissLabel, onClick = onDismiss)
            .pointerInput(toast.id) {
                detectVerticalDragGestures { _, dragAmount -> if (dragAmount < -12f) onDismiss() }
            }
            .semantics(mergeDescendants = true) {
                liveRegion = if (toast.tone == Toast.Tone.Critical) LiveRegionMode.Assertive else LiveRegionMode.Polite
                customActions = listOf(CustomAccessibilityAction(dismissLabel) { onDismiss(); true })
            }
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(SessionsType.rowTitle.fontSize.toDp()))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(toast.message, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            toast.detail?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
        }
    }
}
