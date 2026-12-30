package website.sessions.core.design

import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import website.sessions.core.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What a [SummaryTrayScaffold]'s bar says and does: the item's name, a quiet second line only
 * when it adds something (the place count, "+2 places"), the order summary the bar grows into,
 * and the bar's trailing action (Charge, which says the amount).
 */
class SummaryTray(
    val title: String,
    val detail: String? = null,
    /** False when there is nothing to itemize yet: the name shows, without its chevron. */
    val enabled: Boolean = true,
    /** Names the grown summary for TalkBack ("Order summary"); not drawn. */
    val trayLabel: String? = null,
    /**
     * What a tap on the summary does, for TalkBack ("Show the order summary"): read as
     * "Double-tap to …" while the summary is folded away. The iPhone's `accessibilityHint`.
     */
    val hint: String? = null,
    val tray: @Composable ColumnScope.() -> Unit,
    val action: @Composable () -> Unit,
)

/** The checkout's progress line, along the bar's top edge. */
private val ProgressHeight = 2.dp

/** How far ahead a finger's speed carries where it was headed, in seconds of travel. */
private const val TRAY_PROJECTION = 0.2f

/** A flick this fast (dp a second) goes the way it was headed, wherever the bar stands. */
private const val TRAY_FLING_DP = 500f

/** The summary's lines rise this far into place as they fade in (the web's 0.5rem). */
private val PanelRise = 8.dp

/** The grown bar's shadow along its top, as the web's `0 -0.5rem 1.5rem` at 12%. */
private val TrayShadowBlur = 16.dp
private val TrayShadowLift = 6.dp

/**
 * The bar a [SummaryToggleRow] sits in, while it sits in a [SummaryTrayScaffold]: how far the bar
 * has grown into its order summary (0 folded, 1 grown, following a finger), and the summary itself,
 * which the row draws right under its header — between it and the bar's button — so the bar and
 * the summary are one surface. Read at layout and draw time, so a finger on the bar moves it
 * without recomposing.
 */
@Stable
internal class BarTrayHost(
    val progress: () -> Float,
    val open: Boolean,
    val panel: @Composable (horizontalPadding: Dp) -> Unit,
)

internal val LocalBarTray = compositionLocalOf<BarTrayHost?> { null }

/**
 * A checkout's bottom bar that grows into its order summary — the web's `CheckoutBarSummary` and
 * `BarTray`, and the Swift `sessionsSummaryTray`. At the bar's top the item's name with a small
 * chevron (and [SummaryTray.detail] under it), the action beside it; a tap on the summary (or a
 * drag up) grows the bar itself upward into the full itemization — each place, the booking fee,
 * each tax — its top edge rising with the header riding it, the name crossing over into "Summary"
 * as the lines fade in. One surface, never a panel over the bar: the [content] above gives up the
 * room (or the sheet grows), and stays live. The grown bar rounds its top corners and lifts off
 * the page with a soft shadow. The amount is the action's, never said again in the summary.
 *
 * A finger on the bar carries it 1:1 and on letting go it opens or folds by where it was headed
 * (past halfway, or flicked). A downward drag on the bar while it is folded is left to the sheet.
 * The summary again, a drag down, Back, or the action (whose handler decides) folds it. Folded and
 * settled, the summary isn't composed at all, so TalkBack never finds a closed drawer's lines.
 * With animations off a tap only fades the lines.
 *
 * [busy] runs the checkout's progress — one full-width line — along the bar's top edge: only while
 * something is in flight, and never while Stripe's own sheet stands over the checkout.
 *
 * Give it the sheet column's leftover height (`Modifier.weight(1f, fill = false)`); [content] is
 * the sheet's scrolling body. With [summary] null the bar leaves and only [content] shows, so a
 * sheet whose other states pin a plain button of their own draws that beside it.
 */
@Composable
fun SummaryTrayScaffold(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    summary: SummaryTray?,
    modifier: Modifier = Modifier,
    /** The bar's surface: the sheet's own background. */
    surface: Color = LocalBrandTheme.current.surfaceSecondaryBackground,
    /** The sheet's content inset, which the bar's content lines up with. */
    horizontalPadding: Dp = Spacing.lg,
    /**
     * The hairline along the bar's top edge. The staff app passes a stronger one: its sheets are
     * dark, where the brand border barely shows against the bar.
     */
    hairline: Color = LocalBrandTheme.current.surfacePrimaryBorder,
    /**
     * Keep the hairline while the bar is grown, so the summary always reads as the bar's (the
     * staff app's dark sheets). By default it goes, and the shadow takes its place.
     */
    keepsHairline: Boolean = false,
    /** Something is in flight (a hold, the booking, the payment): the progress line runs. */
    busy: Boolean = false,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    // The last summary, so the bar's words stay while it leaves.
    val held = remember { arrayOf<SummaryTray?>(null) }
    if (summary != null) held[0] = summary
    val canOpen = summary != null && summary.enabled
    val shown = canOpen && open
    TrayEffects(canOpen, open, shown, onOpenChange)
    val motion = rememberTrayMotion(shown, onOpenChange, reduceMotion)

    Column(modifier) {
        Box(Modifier.weight(1f, fill = false)) { content() }
        AnimatedVisibility(
            visible = summary != null,
            enter = if (reduceMotion) fadeIn(tween(120)) else fadeIn(tween(SessionsMotion.SWAP_MS)) + expandVertically(SessionsMotion.reveal(), expandFrom = Alignment.Top),
            exit = if (reduceMotion) fadeOut(tween(120)) else fadeOut(tween(SessionsMotion.SWAP_MS)) + shrinkVertically(tween(SessionsMotion.LEAVE_ANIMATION_MS), shrinkTowards = Alignment.Top),
        ) {
            val last = held[0]
            TrayBarFrame(
                motion,
                enabled = canOpen,
                open = shown,
                busy = busy,
                surface = surface,
                trayLabel = last?.trayLabel,
                tray = last?.tray,
                onClose = { onOpenChange(false) },
            ) {
                last?.let { SummaryBar(it, motion, open = shown, onToggle = { onOpenChange(!open) }, surface, hairline, keepsHairline, busy, horizontalPadding) }
            }
        }
    }
}

/**
 * The same bar, drawn by the caller — a checkout whose bar carries more than a name and one action
 * (a hold's countdown, a line under Pay). Its [SummaryToggleRow] is the header: it calls
 * [onOpenChange], and the order summary ([tray]) grows in right under it, above the bar's button,
 * the bar rising as one surface exactly as the [SummaryTray] form. [enabled] false (nothing to
 * itemize) keeps it folded. [busy] runs the progress line along the bar's top edge: the caller's
 * bar drops its own hairline meanwhile.
 *
 * [fillBody] lets the body take all the leftover height (a sheet that stands full height) rather
 * than only what it needs.
 */
@Composable
fun SummaryTrayScaffold(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    trayLabel: String?,
    tray: @Composable ColumnScope.() -> Unit,
    bar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillBody: Boolean = false,
    surface: Color = LocalBrandTheme.current.surfaceSecondaryBackground,
    @Suppress("UNUSED_PARAMETER") horizontalPadding: Dp = Spacing.lg,
    busy: Boolean = false,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val shown = enabled && open
    TrayEffects(enabled, open, shown, onOpenChange)
    val motion = rememberTrayMotion(shown, onOpenChange, reduceMotion)
    Column(modifier) {
        Box(Modifier.weight(1f, fill = fillBody)) { content() }
        TrayBarFrame(motion, enabled = enabled, open = shown, busy = busy, surface = surface, trayLabel = trayLabel, tray = tray, onClose = { onOpenChange(false) }) { bar() }
    }
}

/** Back folds it; nothing left to itemize folds it; a soft tick as it opens. */
@Composable
private fun TrayEffects(canOpen: Boolean, open: Boolean, shown: Boolean, onOpenChange: (Boolean) -> Unit) {
    LaunchedEffect(canOpen) {
        // Nothing left to itemize closes it, so it isn't up again the next time there is.
        if (!canOpen && open) onOpenChange(false)
    }
    BackHandler(enabled = shown) { onOpenChange(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(shown) { if (shown) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
}

/**
 * A checkout bar's header, and the summary it grows into: what the order is ("Evening Flow", or
 * "2 spots" over the amount beside Continue) at the leading edge with the chevron right beside it,
 * an optional quiet line under it ("3 spots", "+ 10-class pass", led by a hold's countdown when
 * there is one), and — only beside a button that says no amount (Continue) — the amount ("$59.00",
 * "1 credit") alone at the trailing edge. A tap (or a drag up) grows the bar into the order summary
 * ([SummaryTrayScaffold]'s bar form), drawn right under this header: the title crosses over into
 * "Summary", its width gliding so the chevron travels, the chevron turns over, the hold's countdown
 * moves up after it and the quiet line folds away (keeping "3 spots" when it counts places). The
 * amount, when there is one, stays. Every buyer checkout uses it; iPhone's `SessionsSummaryToggle`.
 */
@Composable
fun SummaryToggleRow(
    label: String,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * The amount beside the title, for a bar whose button says none (Continue): "$30.00", "2 credits".
     * Null on a checkout, whose Pay says the amount: the bar never repeats it.
     */
    value: String? = null,
    /** False when there is nothing to itemize: no chevron, no press. */
    enabled: Boolean = true,
    /** What a tap does, for TalkBack ("Double-tap to show the order summary"). */
    onClickLabel: String? = null,
    /** A quieter line under [label], as the web's bar has: "3 spots". */
    detail: String? = null,
    /**
     * What leads that quiet line, before [detail]: a hold's ring and time ("◔ 6 min · 3 spots").
     * Once grown it sits after the chevron instead ("Summary ⌄ ◔ 6 min").
     */
    detailLead: (@Composable () -> Unit)? = null,
    /**
     * What TalkBack says for the row, in place of label, detail and value read in screen order: "Total,
     * $30.00, then $50 per month", so today's charge comes before what renews and "/month" is spoken.
     */
    spokenDescription: String? = null,
    /**
     * The amount isn't priced yet (tax still being worked out): [value] is a stand-in of the same shape,
     * drawn as a placeholder of its size, so the real figure lands in its place and no figure that is
     * about to change is ever read. iPhone's `isValuePending`, the web's `amountPending`.
     */
    valuePending: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val host = LocalBarTray.current
    val progress: () -> Float = host?.progress ?: { if (open) 1f else 0f }
    val expanded = stringResource(R.string.summary_tray_expanded)
    val collapsed = stringResource(R.string.summary_tray_collapsed)
    val hide = stringResource(R.string.summary_tray_hide)
    val openTitle = stringResource(R.string.summary_tray_title)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .then(refocusOnClose(open))
                .fillMaxWidth()
                // A pill would cut into the title's first letters; the press only needs soft corners.
                .clip(RoundedCornerShape(brand.radii.sm))
                .clickable(enabled = enabled, onClickLabel = if (open) hide else onClickLabel, role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    spokenDescription?.let { contentDescription = it }
                    if (enabled) {
                        stateDescription = if (open) expanded else collapsed
                        if (open) collapse { onToggle(); true } else expand { onToggle(); true }
                    }
                }
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).then(if (spokenDescription != null) Modifier.clearAndSetSemantics { } else Modifier)) {
                TrayHeaderTitle(
                    title = label,
                    openTitle = openTitle,
                    open = open,
                    chevron = enabled,
                    progress = progress,
                    style = SessionsType.rowTitleStrong,
                    hold = detailLead,
                )
                // The quiet line comes and goes with what it says (a reason Pay is off, settled).
                val lastDetail = remember { arrayOfNulls<String>(1) }
                if (detail != null) lastDetail[0] = detail
                AnimatedVisibility(visible = detail != null || detailLead != null, enter = sessionsEnter(), exit = sessionsExit()) {
                    val line = detail ?: lastDetail[0].takeIf { detailLead == null }
                    TrayQuietLine(detail = line, detailLead = detailLead, open = open, progress = progress, wraps = detailLead == null)
                }
            }
            if (value != null) {
                Spacer(Modifier.width(Spacing.sm))
                // The amount never breaks or truncates, and stays as the title crosses over.
                Box {
                    Text(
                        value,
                        style = SessionsType.rowTitleStrong,
                        color = if (valuePending) Color.Transparent else brand.surfacePrimaryText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = if (spokenDescription != null || valuePending) Modifier.clearAndSetSemantics { } else Modifier,
                    )
                    if (valuePending) SkeletonView(Modifier.matchParentSize().padding(vertical = 3.dp))
                }
            }
        }
        // The summary grows in right under the header, above the bar's button.
        host?.panel?.invoke(0.dp)
    }
}

/**
 * The header's line: the title crossing over into "Summary", the chevron right after it, turning
 * over, and — grown — the hold's countdown after the chevron.
 */
@Composable
private fun TrayHeaderTitle(
    title: String,
    openTitle: String,
    open: Boolean,
    chevron: Boolean,
    progress: () -> Float,
    style: TextStyle,
    hold: (@Composable () -> Unit)?,
) {
    val brand = LocalBrandTheme.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Only an enabled header crosses over: one with nothing to itemize never grows.
        TitleSwap(
            title = title,
            openTitle = openTitle,
            open = open && chevron,
            progress = if (chevron) progress else ({ 0f }),
            style = style,
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (chevron) {
            Spacer(Modifier.width(Spacing.xs))
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = 180f * progress().coerceIn(0f, 1f) },
            )
        }
        if (hold != null && chevron) {
            // Folded to nothing while the quiet line carries it; grown, it glides open after the
            // chevron and fades in once there is room.
            Box(
                Modifier
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                        val pad = 6.dp.roundToPx()
                        val p = progress().coerceIn(0f, 1f)
                        val width = min(((placeable.width + pad) * p).roundToInt(), constraints.maxWidth)
                        layout(width, placeable.height) { placeable.place(pad, 0) }
                    }
                    .graphicsLayer { alpha = ((progress() - 0.3f) / 0.7f).coerceIn(0f, 1f) }
                    .then(if (open) Modifier else Modifier.clearAndSetSemantics { }),
            ) { hold() }
        }
    }
}

/**
 * The quiet line under the title: "◔ 6 min · 3 spots". Grown, the countdown has moved up after
 * the chevron, so the line folds away — all of it when it said only the countdown, just its lead
 * when it also counts the places.
 */
@Composable
private fun TrayQuietLine(
    detail: String?,
    detailLead: (@Composable () -> Unit)?,
    open: Boolean,
    progress: () -> Float,
    /** A detail on its own ("Then $50/month + tax") may wrap at large text rather than lose its price. */
    wraps: Boolean,
) {
    if (detail == null && detailLead == null) return
    val brand = LocalBrandTheme.current
    val foldsWhole = detail == null
    Row(
        Modifier
            .then(
                if (foldsWhole) {
                    Modifier
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val p = progress().coerceIn(0f, 1f)
                            layout(placeable.width, (placeable.height * (1 - p)).roundToInt()) { placeable.place(0, 0) }
                        }
                        .graphicsLayer { alpha = (1f - progress() * 1.6f).coerceIn(0f, 1f) }
                } else {
                    Modifier
                },
            )
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (detailLead != null) {
            Row(
                Modifier
                    .then(
                        if (foldsWhole) {
                            Modifier
                        } else {
                            Modifier
                                .clipToBounds()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                                    val p = progress().coerceIn(0f, 1f)
                                    layout((placeable.width * (1 - p)).roundToInt(), placeable.height) { placeable.place(0, 0) }
                                }
                                .graphicsLayer { alpha = (1f - progress() * 1.6f).coerceIn(0f, 1f) }
                        },
                    )
                    // Grown, TalkBack hears the countdown after the heading instead.
                    .then(if (open) Modifier.clearAndSetSemantics { } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                detailLead()
                if (detail != null) {
                    Text(
                        "·",
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.padding(horizontal = Spacing.xs).clearAndSetSemantics { },
                    )
                }
            }
        }
        if (detail != null) {
            Text(
                detail,
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                maxLines = if (wraps) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Two titles crossing over in one cell — the bar's own ("Evening Flow", "3 spots") and the
 * summary's ("Summary") — whose width glides between theirs (each measured at its natural width),
 * so the chevron after it travels rather than jumps. Mid-crossing the cell is narrower than the
 * outgoing title: it fades clipped, never flashing an ellipsis; at rest a long title ellipsizes.
 * Only the shown one is read out. The web's `TitleSwap`.
 */
@Composable
internal fun TitleSwap(
    title: String,
    openTitle: String,
    open: Boolean,
    progress: () -> Float,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    // Folded and settled: the bar's own title may ellipsize. Anywhere else it clips.
    val atRest by remember(progress) { derivedStateOf { progress() <= 0f } }
    val shift = with(LocalDensity.current) { (style.fontSize.toPx() * 0.3f).takeIf { !it.isNaN() } ?: 4.dp.toPx() }
    Layout(
        content = {
            Text(
                title,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = if (atRest) TextOverflow.Ellipsis else TextOverflow.Clip,
                modifier = Modifier.graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    alpha = (1f - p * 2f).coerceIn(0f, 1f)
                    translationY = -shift * p
                },
            )
            Text(
                openTitle,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.graphicsLayer {
                    val p = progress().coerceIn(0f, 1f)
                    alpha = (p * 2f - 1f).coerceIn(0f, 1f)
                    translationY = shift * (1f - p)
                },
            )
        },
        modifier = modifier
            .clipToBounds()
            .clearAndSetSemantics { contentDescription = if (open) openTitle else title },
    ) { measurables, constraints ->
        val p = progress().coerceIn(0f, 1f)
        val available = constraints.maxWidth
        val closedNatural = measurables[0].maxIntrinsicWidth(Constraints.Infinity)
        val openNatural = measurables[1].maxIntrinsicWidth(Constraints.Infinity)
        val closedWidth = min(closedNatural, available)
        val openWidth = min(openNatural, available)
        val width = (closedWidth + (openWidth - closedWidth) * p).roundToInt().coerceIn(constraints.minWidth, available)
        // At rest the title is measured to the room (ellipsized); moving, at its own width (clipped).
        val closed = measurables[0].measure(Constraints(maxWidth = if (p <= 0f) closedWidth else closedNatural))
        val opened = measurables[1].measure(Constraints(maxWidth = openNatural))
        val height = max(closed.height, opened.height)
        layout(width, height) {
            closed.place(0, (height - closed.height) / 2)
            opened.place(0, (height - opened.height) / 2)
        }
    }
}

/**
 * TalkBack's focus comes back to the summary as the summary it grew goes away — by the summary,
 * Back, a finger or a refusal — rather than being left on lines no longer there. Only while
 * TalkBack runs: a finger's close leaves no focus ring behind.
 */
@Composable
private fun refocusOnClose(open: Boolean): Modifier {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val was = remember { booleanArrayOf(open) }
    LaunchedEffect(open) {
        if (was[0] && !open) {
            val talkBack = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
            if (talkBack) runCatching { focus.requestFocus() }
        }
        was[0] = open
    }
    return Modifier.focusRequester(focus)
}

/**
 * How far the bar has grown into its order summary: settled or easing ([progress], 0 folded, 1
 * grown), or wherever a finger has it ([drag]). The summary's lines fade on their own beat
 * ([contentAlpha]): in once the bar has made room, out first as it folds.
 */
@Stable
private class TrayMotion(
    private val scope: CoroutineScope,
    density: Density,
) {
    /** The summary's own height, measured; 0 until it has been drawn once. */
    var panelHeight by mutableFloatStateOf(0f)

    val progress = Animatable(0f)
    val contentAlpha = Animatable(0f)

    /** The progress a finger has it at, while one is on it. */
    var drag by mutableStateOf<Float?>(null)
    private var dragFrom = 0f

    var open = false
    var reduceMotion = false
    var onOpenChange: (Boolean) -> Unit = {}

    private val fallbackHeight = with(density) { 240.dp.toPx() }
    private val flingSpeed = with(density) { TRAY_FLING_DP.dp.toPx() }
    private val height: Float get() = panelHeight.takeIf { it > 0f } ?: fallbackHeight

    fun p(): Float = drag ?: progress.value

    /** The lines' opacity: under a finger they follow it, fading in past a third of the way. */
    fun panelAlpha(): Float = drag?.let(::alphaAt) ?: contentAlpha.value

    private fun alphaAt(p: Float) = ((p - 0.35f) / 0.5f).coerceIn(0f, 1f)

    fun startDrag() {
        dragFrom = p()
        drag = dragFrom
        scope.launch { progress.stop() }
    }

    fun dragTo(translation: Float) {
        drag = (dragFrom - translation / height).coerceIn(0f, 1f)
    }

    /** Where the finger left the bar, and where it was headed, decide it. */
    fun release(velocity: Float) {
        val at = drag ?: return
        val projected = at - velocity * TRAY_PROJECTION / height
        val opens = if (abs(velocity) > flingSpeed) velocity < 0 else projected > 0.5f
        scope.launch {
            progress.snapTo(at)
            contentAlpha.snapTo(alphaAt(at))
            drag = null
            if (opens != open) onOpenChange(opens)
            ease(opens, fromFinger = true)
        }
    }

    /** A tap (or anything other than a finger) opened or closed it. */
    suspend fun settle() {
        if (drag != null) return
        val target = if (open) 1f else 0f
        // Let go by a finger: that ease already carries it there.
        if (progress.isRunning && progress.targetValue == target) return
        if (!progress.isRunning && progress.value == target && contentAlpha.value == target) return
        ease(open, fromFinger = false)
    }

    private suspend fun ease(opening: Boolean, fromFinger: Boolean) = coroutineScope {
        val target = if (opening) 1f else 0f
        if (reduceMotion) {
            // No movement: the bar takes its size at once and the lines fade.
            progress.snapTo(target)
            contentAlpha.animateTo(target, tween(SessionsMotion.REDUCED_MS))
            return@coroutineScope
        }
        val remaining = abs(target - progress.value)
        val duration = if (opening) SessionsMotion.OVERLAY_ENTER_MS else SessionsMotion.OVERLAY_EXIT_MS
        launch {
            progress.animateTo(
                target,
                tween((duration * remaining).roundToInt().coerceAtLeast(120), easing = if (opening) SessionsMotion.EaseOut else SessionsMotion.EaseIn),
            )
        }
        launch {
            // Make room, then fade in; folding, the lines go first.
            if (opening) {
                contentAlpha.animateTo(1f, tween(200, delayMillis = if (fromFinger) 0 else 90, easing = SessionsMotion.EaseOut))
            } else {
                contentAlpha.animateTo(0f, tween(120, easing = SessionsMotion.EaseIn))
            }
        }
    }
}

@Composable
private fun rememberTrayMotion(open: Boolean, onOpenChange: (Boolean) -> Unit, reduceMotion: Boolean): TrayMotion {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val motion = remember(density) { TrayMotion(scope, density) }
    val change by rememberUpdatedState(onOpenChange)
    motion.open = open
    motion.reduceMotion = reduceMotion
    motion.onOpenChange = { change(it) }
    LaunchedEffect(motion, open, reduceMotion) { motion.settle() }
    return motion
}

/**
 * A vertical drag that carries the bar: claimed once it has moved past the touch slop, if
 * [claims] takes its direction (up is true) — else left to whatever is under it (the sheet). Once
 * claimed every move is consumed, so neither the sheet nor the page moves with it.
 */
private fun Modifier.trayDrag(
    motion: TrayMotion,
    claims: (up: Boolean) -> Boolean,
): Modifier = pointerInput(motion) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)
        var total = 0f
        var claimed = false
        var declined = false
        val past = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            if (declined) return@awaitVerticalTouchSlopOrCancellation
            if (claims(over < 0)) {
                change.consume()
                claimed = true
                total = over
            } else {
                // Its direction belongs to something else (a sheet pulled down): stop judging.
                declined = true
            }
        }
        if (past == null || !claimed) return@awaitEachGesture
        tracker.addPointerInputChange(past)
        motion.startDrag()
        motion.dragTo(total)
        val ended = verticalDrag(past.id) { change ->
            total += change.positionChange().y
            change.consume()
            tracker.addPointerInputChange(change)
            motion.dragTo(total)
        }
        motion.release(if (ended) tracker.calculateVelocity().y else 0f)
    }
}

/**
 * The bar's frame — the one surface that grows: a finger on it carries the summary (up from
 * folded, either way while grown); grown, its top corners round and it lifts off the page with a
 * soft shadow; the progress line runs along its top edge while [busy]. It hands the bar's header
 * the summary to draw under itself ([LocalBarTray]).
 */
@Composable
private fun TrayBarFrame(
    motion: TrayMotion,
    enabled: Boolean,
    open: Boolean,
    busy: Boolean,
    surface: Color,
    trayLabel: String?,
    tray: (@Composable ColumnScope.() -> Unit)?,
    onClose: () -> Unit,
    bar: @Composable () -> Unit,
) {
    val canClaim by rememberUpdatedState(enabled)
    val brand = LocalBrandTheme.current
    val density = LocalDensity.current
    val radius = with(density) { brand.radii.sheet.toPx() }
    val edge = brand.surfacePrimaryBorder
    val maxPanel = (LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceAtMost(448.dp)
    val panel: @Composable (Dp) -> Unit = { inset ->
        if (tray != null) TrayPanel(motion, open, trayLabel, tray, inset, maxPanel, busy, onClose)
    }
    val host = remember(motion, open, panel) { BarTrayHost(progress = { motion.p() }, open = open, panel = panel) }
    Box(
        Modifier
            .trayDrag(
                motion,
                // While folded, a drag down is the sheet's.
                claims = { up -> canClaim && (motion.open || up) },
            )
            .drawBehind {
                val p = motion.p().coerceIn(0f, 1f)
                if (p <= 0f || size.height < 1f) return@drawBehind
                val r = radius * p
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply { color = surface }
                    paint.asFrameworkPaint().setShadowLayer(
                        TrayShadowBlur.toPx(),
                        0f,
                        -TrayShadowLift.toPx(),
                        Color.Black.copy(alpha = 0.12f * p).toArgb(),
                    )
                    canvas.drawRoundRect(0f, 0f, size.width, size.height + r, r, r, paint)
                }
                // On a dark surface a shadow barely shows: a hairline traces its edge instead.
                if (surface.luminance() < 0.5f) {
                    drawRoundRect(
                        edge.copy(alpha = edge.alpha * p),
                        size = size.copy(height = size.height + r),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                    )
                }
            }
            .graphicsLayer {
                val r = radius * motion.p().coerceIn(0f, 1f)
                clip = r > 0f
                shape = RoundedCornerShape(topStart = r, topEnd = r)
            },
    ) {
        CompositionLocalProvider(LocalBarTray provides host) { bar() }
        TrayProgress(motion, busy, radius, Modifier.align(Alignment.TopStart))
    }
}

/**
 * A checkout's progress while it is busy: a bar sweeping across the full width, end to end, along
 * the bar's top edge in place of its hairline, inset to stay inside the grown bar's rounded
 * corners. A still, dimmer fill with animations off. Never a step count: nothing is ever drawn
 * half done.
 */
@Composable
private fun TrayProgress(motion: TrayMotion, busy: Boolean, radius: Float, modifier: Modifier) {
    val visibility by animateFloatAsState(if (busy) 1f else 0f, tween(200), label = "tray-progress")
    if (visibility == 0f && !busy) return
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val label = stringResource(R.string.summary_tray_busy)
    val line = with(LocalDensity.current) { ProgressHeight.toPx() }
    // Said once as it starts — not each time the line sweeps.
    val view = LocalView.current
    LaunchedEffect(busy) { if (busy) view.announceForAccessibility(label) }
    val run = if (reduceMotion) null else rememberInfiniteTransition(label = "tray-progress-run").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing)),
        label = "tray-progress-offset",
    )
    Box(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                // Where the line meets the rounded top corners, at its middle.
                val r = radius * motion.p().coerceIn(0f, 1f)
                val y = line / 2
                val inset = if (r > y) (r - sqrt(r * r - (r - y) * (r - y))).roundToInt() else 0
                val width = max(0, constraints.maxWidth - inset * 2)
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(inset, 0) }
            }
            .height(ProgressHeight)
            .alpha(visibility)
            .clipToBounds()
            .background(brand.surfacePrimaryBorder)
            .clearAndSetSemantics {
                if (busy) {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                }
            },
    ) {
        if (run == null) {
            Box(Modifier.fillMaxSize().background(brand.accent.copy(alpha = 0.6f)))
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = run.value * size.width }.background(brand.accent))
        }
    }
}

/**
 * The staff app's bar: the name (crossing over into "Summary") and its quiet line at the leading
 * edge, the action beside it; the order summary grows in above that row, the bar rising as one
 * surface — the web's `beside` layout.
 */
@Composable
private fun SummaryBar(
    summary: SummaryTray,
    motion: TrayMotion,
    open: Boolean,
    onToggle: () -> Unit,
    surface: Color,
    hairlineColor: Color,
    keepsHairline: Boolean,
    busy: Boolean,
    horizontalPadding: Dp,
) {
    // The bar's hairline: gone while the bar is grown (the shadow sets it apart) unless the caller
    // keeps it, and while the progress line takes its place.
    val hairline by animateFloatAsState(if ((open && !keepsHairline) || busy) 0f else 1f, tween(160), label = "hairline")
    val expanded = stringResource(R.string.summary_tray_expanded)
    val collapsed = stringResource(R.string.summary_tray_collapsed)
    val hide = stringResource(R.string.summary_tray_hide)
    val openTitle = stringResource(R.string.summary_tray_title)
    val refocus = refocusOnClose(open)
    val progress: () -> Float = { motion.p() }
    Column(Modifier.fillMaxWidth().background(surface)) {
        HorizontalDivider(color = hairlineColor, modifier = Modifier.alpha(hairline))
        LocalBarTray.current?.panel?.invoke(horizontalPadding)
        // At the largest font scales the name gets the bar's width, with the action under it.
        val stacked = LocalDensity.current.fontScale >= 1.5f
        val leading = @Composable { modifier: Modifier ->
            // The whole leading part of the bar, out to its edges, is the press.
            Column(
                modifier
                    .then(refocus)
                    .heightIn(min = 56.dp)
                    .clickable(
                        enabled = summary.enabled,
                        // TalkBack says what the press does: "Double-tap to show the order summary".
                        onClickLabel = if (open) hide else summary.hint,
                        role = Role.Button,
                        onClick = onToggle,
                    )
                    .semantics(mergeDescendants = true) {
                        if (summary.enabled) {
                            stateDescription = if (open) expanded else collapsed
                            if (open) collapse { onToggle(); true } else expand { onToggle(); true }
                        }
                    }
                    .padding(start = horizontalPadding, end = Spacing.sm, top = Spacing.md, bottom = Spacing.md),
                verticalArrangement = Arrangement.Center,
            ) {
                TrayHeaderTitle(
                    title = summary.title,
                    openTitle = openTitle,
                    open = open,
                    chevron = summary.enabled,
                    progress = progress,
                    style = SessionsType.rowTitleStrong,
                    hold = null,
                )
                summary.detail?.let { TrayQuietLine(detail = it, detailLead = null, open = open, progress = progress, wraps = false) }
            }
        }
        if (stacked) {
            leading(Modifier.fillMaxWidth())
            Box(Modifier.padding(start = horizontalPadding, end = horizontalPadding, bottom = Spacing.md)) {
                summary.action()
            }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                leading(Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.padding(end = horizontalPadding, top = Spacing.md, bottom = Spacing.md)) {
                    summary.action()
                }
            }
        }
    }
}

/**
 * The summary's own scroll, as a sheet's list: pulled down past its top it folds the bar (and
 * back, before it scrolls again), and let go it settles as a drag on the bar does. Whatever is
 * left over stays in the summary: its end never pulls the sheet under it down.
 */
private class TrayScrollCarry(private val motion: TrayMotion) : NestedScrollConnection {
    /** How far the scroll has carried the bar down since it took it. */
    private var carried = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || motion.drag == null || available.y >= 0f) return Offset.Zero
        // Back up first: the bar grows back before the list scrolls again.
        val take = max(available.y, -carried)
        carried += take
        motion.dragTo(carried)
        return Offset(0f, take)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y > 0f && motion.open) {
            if (motion.drag == null) {
                carried = 0f
                motion.startDrag()
            }
            carried += available.y
            motion.dragTo(carried)
        }
        return available
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (motion.drag == null) return Velocity.Zero
        motion.release(available.y)
        carried = 0f
        return available
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/**
 * The order summary inside the grown bar: as tall as the bar has grown (its lines pinned to the
 * header, so they are uncovered top down), fading and rising into place once the bar has made
 * room. It stands whole; only a summary taller than the room it has scrolls.
 */
@Composable
private fun TrayPanel(
    motion: TrayMotion,
    open: Boolean,
    trayLabel: String?,
    tray: @Composable ColumnScope.() -> Unit,
    horizontalPadding: Dp,
    maxHeight: Dp,
    @Suppress("UNUSED_PARAMETER") busy: Boolean,
    @Suppress("UNUSED_PARAMETER") onClose: () -> Unit,
) {
    // Folded and settled, the summary isn't there at all — not merely hidden — so TalkBack never
    // finds a closed drawer's lines. It is composed from the moment a finger or a tap grows it,
    // and kept until it has folded.
    // Read through a derived state, so the frames of the bar's growth don't recompose it.
    val moving by remember(motion) { derivedStateOf { motion.drag != null || motion.progress.value > 0f || motion.progress.isRunning } }
    if (!open && !moving) return
    val scroll = rememberScrollState()
    val scrollCarry = remember(motion) { TrayScrollCarry(motion) }
    val rise = with(LocalDensity.current) { PanelRise.toPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                val p = motion.p().coerceIn(0f, 1f)
                layout(placeable.width, (placeable.height * p).roundToInt()) { placeable.place(0, 0) }
            },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { motion.panelHeight = it.height.toFloat() }
                .heightIn(max = maxHeight)
                .graphicsLayer {
                    alpha = motion.panelAlpha()
                    translationY = rise * (1f - motion.p().coerceIn(0f, 1f))
                }
                // Folding, it is out of TalkBack's reach already.
                .then(
                    if (open) {
                        Modifier.semantics {
                            trayLabel?.let {
                                paneTitle = it
                                contentDescription = it
                            }
                        }
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                )
                .nestedScroll(scrollCarry)
                .verticalScroll(scroll, enabled = scroll.maxValue > 0)
                .padding(start = horizontalPadding, end = horizontalPadding, top = Spacing.sm, bottom = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = tray,
        )
    }
}
