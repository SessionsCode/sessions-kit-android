package website.sessions.core.design

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import website.sessions.core.R

/**
 * A press and hold on [content] shows [preview] — what a tap on it would open, larger — on a
 * [PeekCard] lifted over the dimmed, blurred page; a tap anywhere, or Back, puts it away. A tap
 * on [content] still does exactly what it did: the hold is watched ahead of [content]'s own
 * clickables and swallowed once it peeks, so their click never fires under the peek. A drag past
 * the touch slop is a scroll, never a peek. iPhone's `sessionsPeek` is a context-menu preview,
 * which lists the tap's own action and the card's ⋯ items under the preview; [actions] are the
 * same list here, on a card of their own under the peek — the tap's destination first, then what
 * can be done with the thing, a [PeekAction.destructive] one last. Choosing one puts the peek
 * away, then runs it. With no [actions] the peek is the preview alone. They are offered to
 * TalkBack as custom actions on [content] too, so the hold's choices never need the hold. Off
 * when [enabled] is false.
 */
@Composable
fun Peekable(
    preview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    actions: List<PeekAction> = emptyList(),
    content: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Box(
        modifier.then(
            if (enabled && actions.isNotEmpty()) {
                Modifier.semantics {
                    customActions = actions.map { action ->
                        CustomAccessibilityAction(action.label) { action.onClick(); true }
                    }
                }
            } else {
                Modifier
            },
        ).then(
            if (enabled) {
                Modifier.pointerInput(Unit) {
                    detectPeekPress {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        shown = true
                    }
                }
            } else {
                Modifier
            },
        ),
        propagateMinConstraints = true,
    ) {
        content()
    }
    if (shown) PeekDialog(onDismiss = { shown = false }, actions = actions, content = preview)
}

/**
 * One choice under a peek: [label] in the strings' language, an optional [icon], and
 * [destructive] for the one that removes or cancels, drawn in the brand's critical colour, last.
 * A destructive action asks first, as the rest of the app does for the same thing: its confirmation,
 * or, where the row's swipe deletes with an Undo (ScoreKeep's History), that same Undo. It never
 * acts on the hold alone with no way back.
 */
data class PeekAction(
    val label: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** Waits out a still press, then peeks and swallows the rest of the gesture. */
private suspend fun PointerInputScope.detectPeekPress(onPeek: () -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    val slop = viewConfiguration.touchSlop
    // Null once the press has been held still for the long-press timeout.
    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var ended = false
        while (!ended) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            ended = change == null || !change.pressed || event.changes.size > 1 ||
                (change.position - down.position).getDistance() > slop
        }
        true
    }
    if (released != null) return@awaitEachGesture
    onPeek()
    // The finger is still down: nothing under it acts on this press.
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}

/**
 * The peek itself, over the page: the page dims (and blurs, where the system can), and [content]
 * on a [PeekCard] grows in from 92% with a little overshoot, then shrinks and fades as it leaves.
 */
@Composable
fun PeekDialog(onDismiss: () -> Unit, actions: List<PeekAction> = emptyList(), content: @Composable () -> Unit) {
    val reduce = rememberReduceMotion()
    val scale = remember { Animatable(if (reduce) 1f else 0.92f) }
    val alpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<PeekAction?>(null) }
    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                launch { alpha.animateTo(0f, tween(SessionsMotion.REDUCED_MS)) }
                if (!reduce) scale.animateTo(0.96f, tween(SessionsMotion.REDUCED_MS))
                onDismiss()
                // The page is back under the finger before the choice opens anything.
                chosen?.onClick?.invoke()
            }
        }
    }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(if (reduce) SessionsMotion.REDUCED_MS else SessionsMotion.SWAP_MS)) }
        if (!reduce) scale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
    Dialog(onDismissRequest = leave, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            // The page behind softens as well as dims (Android 12+), as iPhone's peek blurs it.
            if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.also { it.blurBehindRadius = 48 }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    // TalkBack reads the preview on this node: say that activating it puts the peek away.
                    onClickLabel = stringResource(R.string.design_chrome_close),
                    onClick = leave,
                )
                .padding(Spacing.lg),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                },
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PeekCard(content)
                    if (actions.isNotEmpty()) {
                        PeekActions(actions) { action ->
                            chosen = action
                            leave()
                        }
                    }
                }
            }
        }
    }
}

/**
 * A peek's own surface: the brand's sheet background at a phone's reading width, in the brand's
 * card corners, one shape on every page. Each peek is a picture edge to edge on top ([PeekMedia]),
 * when it has one, then its words ([PeekCaption]). iPhone's `SessionsPeekCard`.
 */
@Composable
fun PeekCard(content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.cardShape
    Box(
        Modifier
            .widthIn(max = PeekWidth)
            .fillMaxWidth()
            .shadow(24.dp, shape)
            .clip(shape)
            .background(brand.surfaceSecondaryBackground)
            .peekEdge(shape),
    ) {
        content()
    }
}

/**
 * A hairline round a peek's cards on a dark surface. A shadow can't lift a black card off a
 * page dimmed to black (a dark staff app, a dark brand), so its edge would vanish; Material lifts
 * dark surfaces with a light edge instead. Nothing on a light surface, where the shadow does it.
 */
@Composable
private fun Modifier.peekEdge(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val brand = LocalBrandTheme.current
    return if (brand.surfaceSecondaryBackground.luminance() < 0.2f) {
        border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.16f), shape)
    } else {
        this
    }
}

/** The peek card's widest: a phone's reading width, as iPhone's 352pt. */
val PeekWidth = 400.dp

/** Every peek's inset from the card's edge. */
val PeekInset = Spacing.lg

/** A peek's picture, edge to edge at the card's top on one quiet wash: a map, a room, a code, a photo. */
@Composable
fun PeekMedia(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .fillMaxWidth()
            .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A peek's words: an optional small eyebrow, the title, a subdued line, then anything [trailing] adds. */
@Composable
fun PeekCaption(
    title: String,
    subtitle: String? = null,
    eyebrow: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxWidth().padding(PeekInset), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        eyebrow?.takeIf { it.isNotBlank() }?.let { PeekEyebrow(it) }
        Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
        trailing?.invoke()
    }
}

/** A peek's small uppercase label over what it names ("CONFIRMATION", "UPCOMING"). */
@Composable
fun PeekEyebrow(text: String) {
    Text(
        text.uppercase(),
        style = SessionsType.captionStrong.copy(letterSpacing = 0.6.sp),
        color = LocalBrandTheme.current.surfacePrimaryTextSubdued,
    )
}

/**
 * The peek's choices, on a card of the peek's width under it: one row each, an icon then the
 * label, in the order a Material menu draws them, hairlines between; a destructive one in the brand's critical colour, set apart last.
 */
@Composable
private fun PeekActions(actions: List<PeekAction>, onChoose: (PeekAction) -> Unit) {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.cardShape
    val ordered = actions.filterNot { it.destructive } + actions.filter { it.destructive }
    Column(
        Modifier
            .widthIn(max = PeekWidth)
            .fillMaxWidth()
            .shadow(16.dp, shape)
            .clip(shape)
            .background(brand.surfaceSecondaryBackground)
            .peekEdge(shape),
    ) {
        ordered.forEachIndexed { index, action ->
            if (index > 0) {
                val setApart = action.destructive && !ordered[index - 1].destructive
                HorizontalDivider(
                    thickness = if (setApart) 6.dp else 0.5.dp,
                    color = brand.surfacePrimaryText.copy(alpha = if (setApart) 0.05f else 0.12f),
                )
            }
            val tint = if (action.destructive) brand.critical else brand.surfacePrimaryText
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onChoose(action) }
                    .padding(horizontal = PeekInset, vertical = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                action.icon?.let { Icon(it, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
                Text(action.label, style = SessionsType.rowTitle, color = tint, modifier = Modifier.weight(1f))
            }
        }
    }
}
