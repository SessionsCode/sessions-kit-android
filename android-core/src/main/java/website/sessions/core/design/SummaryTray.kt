package website.sessions.core.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import website.sessions.core.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What a [SummaryTrayScaffold]'s bar says and does: the item's name, a quiet second line only
 * when it adds something (the place count, "1 spot held for you" — never a countdown), the
 * itemization the bar raises, and the bar's trailing action (Pay).
 */
class SummaryTray(
    val title: String,
    val detail: String? = null,
    /** False when there is nothing to itemize yet: the name shows, without its chevron. */
    val enabled: Boolean = true,
    /** Names the risen itemization for TalkBack ("Order summary"); not drawn. */
    val trayLabel: String? = null,
    /**
     * What a tap on the summary does, for TalkBack ("Show the order summary"): read as
     * "Double-tap to …" while the tray is down. The iPhone's `accessibilityHint`.
     */
    val hint: String? = null,
    val tray: @Composable ColumnScope.() -> Unit,
    val action: @Composable () -> Unit,
)

/**
 * The tray rising from the bar: a spring that settles quickly with barely an overshoot, as a sheet
 * does (iPhone's `spring(duration: 0.42, bounce: 0.12)`).
 */
private fun <T> trayRise() = spring<T>(dampingRatio = 0.88f, stiffness = 224f)

/** The tray dropping back into the bar: a quick spring with no bounce (`duration: 0.32`). */
private fun <T> trayFall() = spring<T>(dampingRatio = 1f, stiffness = 385f)

/** The checkout's progress line, along the bar's top edge or the risen tray's. */
private val ProgressHeight = 2.dp

/**
 * How far above a folded [SummaryToggleRow]'s top its chevron's middle stands: in the room between
 * the risen tray's card and the bar's action — the tray's bottom padding and the bar's top one —
 * so the folded row takes no height of its own.
 */
private val TrayFoldedChevronLift = 12.dp

/** How far ahead a finger's speed carries where it was headed, in seconds of travel. */
private const val TRAY_PROJECTION = 0.2f

/** A flick this fast (dp a second) goes the way it was headed, wherever the tray is. */
private const val TRAY_FLING_DP = 500f

/** A pull past open gives less and less, as a sheet's does: at most about this far. */
private val RubberBandLimit = 60.dp

/**
 * How far the order summary stands risen over the bar a [SummaryToggleRow] sits in: 0 away, 1 up,
 * following a finger. Read at draw time, so the row's lines crossfade with the tray carrying them
 * in full — "1 spot / Included" fades out as the tray rises and back as it falls.
 */
internal val LocalTrayRisen = staticCompositionLocalOf<() -> Float> { { 0f } }

/** The bar's summary lines' opacity with the tray [risen] that far: gone by just past halfway. */
internal fun trayBarSummaryAlpha(risen: Float): Float = (1f - risen * 1.6f).coerceIn(0f, 1f)

/**
 * A checkout's bottom bar with its itemization folded into it — the web's `CheckoutBarSummary`
 * over `BookingTotalsDrawer`, and the Swift `sessionsSummaryTray`. At the bar's leading edge the
 * item's name with a small chevron (and [SummaryTray.detail] under it), at its trailing edge the
 * action; a tap on the summary raises the full itemization — each place, the booking fee, each
 * tax — as a tray that is the bar growing upward: the same surface, no rule between them, a
 * grabber at its top. The total is the bar's, never said again in the tray.
 *
 * It moves as a sheet does: a finger on the bar or the tray carries it up and down 1:1, and on
 * letting go it springs open or away by where it was headed (past halfway, or flicked); a pull past
 * open gives less and less. While a finger has it, neither the sheet it sits on nor the page under
 * it moves. A downward drag on the bar while the tray is away is left to the sheet. Nothing dims
 * and nothing covers the [content] above: it stays as it is and stays live. The summary again, the
 * tray's grabber (unless [busy]), a drag down, Back, or the action (whose handler decides) puts it
 * away. The bar's summary crossfades with the tray it raises ([SummaryToggleRow]): its lines fade
 * as the tray, carrying them in full, rises over it. Away and settled, the tray isn't
 * composed at all, so TalkBack never finds a closed drawer's lines. With animations off a tap only
 * fades it.
 *
 * [busy] runs the checkout's progress — one full-width line — along the bar's top edge, or the
 * tray's while it is up, riding it as it moves: only while something is in flight, and never while
 * Stripe's own sheet stands over the checkout.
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
    /** The bar's and the tray's surface: the sheet's own background. */
    surface: Color = LocalBrandTheme.current.surfaceSecondaryBackground,
    /** The sheet's content inset, which the bar's and the tray's content line up with. */
    horizontalPadding: Dp = Spacing.lg,
    /**
     * The hairline along the bar's top edge. The staff app passes a stronger one: its sheets are
     * dark, where the brand border barely shows against the bar.
     */
    hairline: Color = LocalBrandTheme.current.surfacePrimaryBorder,
    /**
     * Keep the hairline while the tray is up, so the action always sits under a line (the staff
     * app's Charge). By default it goes, and the tray and the bar read as one surface.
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
    LaunchedEffect(canOpen) {
        // Nothing left to itemize closes it, so it isn't up again the next time there is.
        if (!canOpen && open) onOpenChange(false)
    }
    BackHandler(enabled = shown) { onOpenChange(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(shown) { if (shown) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val motion = rememberTrayMotion(shown, onOpenChange, reduceMotion)

    Column(modifier) {
        TrayLayer(
            motion = motion,
            shown = shown,
            busy = busy,
            trayLabel = held[0]?.trayLabel,
            tray = held[0]?.tray,
            onClose = { onOpenChange(false) },
            surface = surface,
            horizontalPadding = horizontalPadding,
            modifier = Modifier.weight(1f, fill = false),
            content = content,
        )
        AnimatedVisibility(
            visible = summary != null,
            enter = if (reduceMotion) fadeIn(tween(120)) else fadeIn(tween(SessionsMotion.SWAP_MS)) + expandVertically(SessionsMotion.reveal(), expandFrom = Alignment.Top),
            exit = if (reduceMotion) fadeOut(tween(120)) else fadeOut(tween(SessionsMotion.SWAP_MS)) + shrinkVertically(tween(SessionsMotion.LEAVE_ANIMATION_MS), shrinkTowards = Alignment.Top),
        ) {
            TrayBarFrame(motion, enabled = canOpen, open = shown, busy = busy) {
                held[0]?.let { SummaryBar(it, open = shown, busy = busy, onToggle = { onOpenChange(!open) }, surface, hairline, keepsHairline, horizontalPadding, reduceMotion) }
            }
        }
    }
}

/**
 * The same tray under a bar the caller draws itself — a checkout whose bar carries more than a name
 * and one action (a hold's countdown, a hint under Pay). The bar's own summary calls
 * [onOpenChange]; the itemization ([tray]) rises out of the bar's top edge, a finger on the bar or
 * the tray carries it, and the [content] above stays live under it, exactly as the [SummaryTray]
 * form. [enabled] false (nothing to itemize) keeps it down. [busy] runs the progress line along the
 * bar's top edge (or the tray's): the caller's bar drops its own hairline meanwhile.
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
    horizontalPadding: Dp = Spacing.lg,
    busy: Boolean = false,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val shown = enabled && open
    LaunchedEffect(enabled) {
        if (!enabled && open) onOpenChange(false)
    }
    BackHandler(enabled = shown) { onOpenChange(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(shown) { if (shown) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val motion = rememberTrayMotion(shown, onOpenChange, reduceMotion)
    Column(modifier) {
        TrayLayer(
            motion = motion,
            shown = shown,
            busy = busy,
            trayLabel = trayLabel,
            tray = tray,
            onClose = { onOpenChange(false) },
            surface = surface,
            horizontalPadding = horizontalPadding,
            modifier = Modifier.weight(1f, fill = fillBody),
            content = content,
        )
        TrayBarFrame(motion, enabled = enabled, open = shown, busy = busy) { bar() }
    }
}

/**
 * The summary line of a checkout's bar, over its full-width Pay: what the order comes to ("Vinyasa
 * Flow", "Total") at the leading edge with the chevron right beside it — beside what it opens, not
 * the amount — and an optional quiet line under it ("3 spots", "+ 10-class pass", led by a hold's
 * countdown when there is one), and the amount ("$59.00", "1 credit") alone at the trailing edge,
 * flush with the bar's. A tap raises the order summary ([SummaryTrayScaffold]'s bar form). The
 * session checkout and the product checkout both use it; iPhone's `SessionsSummaryToggle`.
 */
@Composable
fun SummaryToggleRow(
    label: String,
    value: String,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /** False when there is nothing to itemize: no chevron, no press. */
    enabled: Boolean = true,
    /** What a tap does, for TalkBack ("Double-tap to show the order summary"). */
    onClickLabel: String? = null,
    /** A quieter line under [label], as the web's bar has: "3 spots". */
    detail: String? = null,
    /** What leads that quiet line, before [detail]: a hold's ring and time ("◔ 6 min · 3 spots"). */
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
    val reduceMotion = rememberReduceMotion()
    val turn by animateFloatAsState(
        if (open) 180f else 0f,
        if (reduceMotion) tween(0) else if (open) trayRise() else trayFall(),
        label = "chevron",
    )
    val expanded = stringResource(R.string.summary_tray_expanded)
    val collapsed = stringResource(R.string.summary_tray_collapsed)
    val hide = stringResource(R.string.summary_tray_hide)
    // The lines crossfade with the tray that carries them in full; the chevron stays, the way back.
    val risen = LocalTrayRisen.current
    val fades = Modifier.graphicsLayer { alpha = trayBarSummaryAlpha(risen()) }
    // Where the chevron's middle stands in the unfolded row, so the fold keeps it in view.
    val rowCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var chevronMiddle by remember { mutableFloatStateOf(Float.NaN) }
    Row(
        modifier
            // As the tray rises over it, the row folds away, so the order card sits right on the
            // bar rather than over a blank band where the faded lines were — all but its chevron,
            // which stays, turned over, the way back, in the room the paddings already leave
            // between the card and the action (round 2's rule 8). Read at layout time, so a finger
            // on the tray folds it as it goes without recomposing. Not clipped: the chevron rides
            // out of the folded row's bounds, and its lines have faded by then.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val r = risen().coerceIn(0f, 1f)
                val height = (placeable.height * (1 - r)).roundToInt()
                val middle = chevronMiddle.takeUnless { it.isNaN() } ?: (placeable.height / 2f)
                val lift = TrayFoldedChevronLift.toPx()
                layout(placeable.width, height) { placeable.place(0, (r * (-lift - middle)).roundToInt()) }
            }
            .onPlaced { rowCoordinates[0] = it }
            .then(refocusOnClose(open))
            .fillMaxWidth()
            // A pill would cut into a two-line label's first letters; the press only needs soft corners.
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
        Column(
            Modifier.weight(1f).then(if (spokenDescription != null) Modifier.clearAndSetSemantics { } else Modifier),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // The chevron rides beside what it opens, the label, not the amount.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = SessionsType.rowTitle,
                    color = brand.surfacePrimaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).then(fades),
                )
                if (enabled) {
                    Spacer(Modifier.width(Spacing.xs))
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = null,
                        tint = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier
                            .onPlaced { chevron ->
                                rowCoordinates[0]?.takeIf { it.isAttached }?.let { row ->
                                    chevronMiddle = row.localPositionOf(chevron, Offset.Zero).y + chevron.size.height / 2f
                                }
                            }
                            .size(20.dp)
                            .rotate(turn),
                    )
                }
            }
            // One quiet line, however much it carries: a hold's countdown leads it, then "3 spots", so a
            // hold never makes the bar taller than a detail does.
            if (detailLead != null || detail != null) {
                Row(
                    fades,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    detailLead?.invoke()
                    if (detailLead != null && detail != null) {
                        Text("·", style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.clearAndSetSemantics { })
                    }
                    if (detail != null) {
                        Text(
                            detail,
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                            // A hold's line stays one line; a detail on its own ("Then $50/month + tax")
                            // may wrap at large text rather than lose its price.
                            maxLines = if (detailLead == null) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        // The amount never breaks or truncates; a long label wraps beside it instead.
        Box(fades) {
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

/**
 * TalkBack's focus comes back to the summary as the tray it raised goes away — by the summary, Back,
 * a finger, a tap behind it or a refusal — rather than being left on lines no longer there. Only
 * while TalkBack runs: a finger's close leaves no focus ring behind.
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

/** A pull past where the tray can go gives less and less. */
private fun rubberBand(overshoot: Float, limit: Float): Float = limit * (1 - 1 / (overshoot / limit * 0.55f + 1))

/**
 * Where the tray stands, shared by the bar and the tray: how far below open it is ([offset]: 0 up,
 * [away] under the bar), or wherever a finger has it ([drag]).
 */
@Stable
private class TrayMotion(
    private val scope: CoroutineScope,
    private val density: Density,
) {
    /** The tray's own height, measured; 0 until it has been drawn once. */
    var panelHeight by mutableFloatStateOf(0f)

    /** Settled or springing: 0 open, [away] under the bar. Starts far below, unmeasured. */
    val offset = Animatable(UNSET)

    /** Under reduce motion a tap fades the tray rather than moving it. */
    val alpha = Animatable(1f)

    /** How far a finger has moved the tray from where it stood, while one is on it. */
    var drag by mutableStateOf<Float?>(null)

    /** Where the finger found it: up, or under the bar. */
    private var dragFromOpen = false

    var open = false
    var reduceMotion = false
    var onOpenChange: (Boolean) -> Unit = {}

    private val lineHeight = with(density) { ProgressHeight.toPx() }
    private val limit = with(density) { RubberBandLimit.toPx() }
    private val flingSpeed = with(density) { TRAY_FLING_DP.dp.toPx() }

    /** Where it stands away: past the bar's edge by the progress line's height too. */
    val away: Float get() = panelHeight + lineHeight

    /** How far below open the tray is now, a finger's pull past open given back as a rubber band. */
    fun position(): Float {
        val a = away
        drag?.let { d ->
            val at = (if (dragFromOpen) 0f else a) + d
            return if (at < 0) -rubberBand(-at, limit) else min(at, a)
        }
        return min(offset.value, a)
    }

    /** How much of the tray stands above the bar: where its top edge is. */
    fun risen(): Float = if (panelHeight <= 0f) 0f else max(0f, panelHeight - position())

    /** Up, or on its way up or down: composed. Away and settled, it isn't there at all. */
    val composed: Boolean get() = open || drag != null || offset.value < away - 0.5f

    fun startDrag(initial: Float) {
        dragFromOpen = open
        drag = initial
        if (alpha.value < 1f) scope.launch { alpha.snapTo(1f) }
    }

    /** Where the finger left the tray, and where it was headed, decide it. */
    fun release(translation: Float, velocity: Float) {
        val a = away
        val start = if (dragFromOpen) 0f else a
        val headed = (start + translation + velocity * TRAY_PROJECTION).coerceIn(0f, a)
        val opens = if (abs(velocity) > flingSpeed) velocity < 0 else headed < a / 2
        val at = position()
        scope.launch {
            offset.snapTo(at)
            drag = null
            if (opens != open) onOpenChange(opens)
            offset.animateTo(
                if (opens) 0f else a,
                if (reduceMotion) tween(120) else if (opens) trayRise() else trayFall(),
                // The spring carries on at the speed the finger let go at.
                initialVelocity = velocity,
            )
        }
    }

    /** A tap (or anything other than a finger) opened or closed it. */
    suspend fun settle() {
        if (drag != null || panelHeight <= 0f) return
        val target = if (open) 0f else away
        if (reduceMotion) {
            if (open) {
                if (offset.value >= away - 0.5f) alpha.snapTo(0f)
                offset.snapTo(0f)
                alpha.animateTo(1f, tween(120))
            } else {
                alpha.animateTo(0f, tween(120))
                offset.snapTo(target)
            }
            return
        }
        alpha.snapTo(1f)
        if (offset.value > away) offset.snapTo(away)
        // Let go by a finger: that spring already carries it there.
        if (offset.isRunning && offset.targetValue == target) return
        offset.animateTo(target, if (open) trayRise() else trayFall())
    }

    companion object {
        const val UNSET = 1_000_000f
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
    LaunchedEffect(motion, open, motion.panelHeight > 0f, reduceMotion) { motion.settle() }
    // The tray's height changing while it drops still lands it under the bar.
    LaunchedEffect(motion, motion.panelHeight) { if (!open) motion.settle() }
    return motion
}

/**
 * A vertical drag that carries the tray: claimed once it has moved past the touch slop, if
 * [claims] takes its direction (up is true) — else left to whatever is under it (the sheet). Once
 * claimed every move is consumed, so neither the sheet nor the page moves with it.
 */
private fun Modifier.trayDrag(
    motion: TrayMotion,
    enabled: Boolean,
    claims: (up: Boolean) -> Boolean,
): Modifier = if (!enabled) this else pointerInput(motion) {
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
        motion.startDrag(total)
        val ended = verticalDrag(past.id) { change ->
            total += change.positionChange().y
            change.consume()
            tracker.addPointerInputChange(change)
            motion.drag = total
        }
        motion.release(total, if (ended) tracker.calculateVelocity().y else 0f)
    }
}

/**
 * The bar's frame: a finger on it carries the tray (up from away, either way while it is up), the
 * progress line runs along its top edge — or the tray's, riding it — while [busy], and while the
 * tray is put away and can rise, the tray's grabber rests on it so it reads as something to pull up.
 */
@Composable
private fun TrayBarFrame(motion: TrayMotion, enabled: Boolean, open: Boolean, busy: Boolean, bar: @Composable () -> Unit) {
    val canClaim by rememberUpdatedState(enabled)
    Box(
        Modifier.trayDrag(
            motion,
            enabled = true,
            // While the tray is away, a drag down is the sheet's.
            claims = { up -> canClaim && (motion.open || up) },
        ),
    ) {
        // The bar's summary reads how far the tray stands over it, to fade as it rises.
        CompositionLocalProvider(
            LocalTrayRisen provides { if (motion.panelHeight <= 0f) 0f else (motion.risen() / motion.panelHeight).coerceIn(0f, 1f) },
        ) { bar() }
        RestingGrabber(shown = enabled && !open && motion.drag == null, Modifier.align(Alignment.TopCenter))
        TrayProgress(motion, busy, Modifier.align(Alignment.TopStart))
    }
}

/**
 * The grabber on the bar while its tray is put away, in the place the risen tray's own stands: says
 * the bar can be pulled up before anyone tries. Gone while the tray is up or under a finger, where
 * the tray's takes over, and on a bar with nothing to raise. Only drawn: the bar takes the touch.
 * The Swift `SummaryTrayRestingGrabber`.
 */
@Composable
private fun RestingGrabber(shown: Boolean, modifier: Modifier) {
    val brand = LocalBrandTheme.current
    val visibility by animateFloatAsState(if (shown) 1f else 0f, tween(150), label = "resting-grabber")
    if (visibility == 0f && !shown) return
    Box(
        modifier
            .padding(top = Spacing.sm)
            .alpha(visibility)
            .size(width = 32.dp, height = 4.dp)
            .background(brand.surfacePrimaryTextSubdued.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
            .clearAndSetSemantics {},
    )
}

/**
 * A checkout's progress while it is busy: a bar sweeping across the full width, end to end, along
 * the bar's top edge in place of its hairline — or, while the tray is up, along the tray's, moving
 * with it and inset to stay inside its rounded corners. A still, dimmer fill with animations off.
 * Never a step count: nothing is ever drawn half done.
 */
@Composable
private fun TrayProgress(motion: TrayMotion, busy: Boolean, modifier: Modifier) {
    val visibility by animateFloatAsState(if (busy) 1f else 0f, tween(200), label = "tray-progress")
    if (visibility == 0f && !busy) return
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val label = stringResource(R.string.summary_tray_busy)
    val density = LocalDensity.current
    val radius = with(density) { brand.radii.sheet.toPx() }
    val line = with(density) { ProgressHeight.toPx() }
    // Where the line meets the tray's rounded top corners, at its middle.
    val cornerInset = remember(radius, line) {
        val y = line / 2
        if (radius > y) radius - sqrt(radius * radius - (radius - y) * (radius - y)) else 0f
    }
    val onTray by remember(motion) { derivedStateOf { motion.composed && motion.risen() > line } }
    // Said once as it starts — not each time the line sweeps; its node leaves the moment it's done,
    // not after the fade.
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
            .offset { IntOffset(0, -motion.risen().roundToInt()) }
            .fillMaxWidth()
            .padding(horizontal = with(density) { (if (onTray) cornerInset else 0f).toDp() })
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

/** The sheet's body with the risen tray over it, anchored on the bar's top edge. */
@Composable
private fun TrayLayer(
    motion: TrayMotion,
    shown: Boolean,
    busy: Boolean,
    trayLabel: String?,
    tray: (@Composable ColumnScope.() -> Unit)?,
    onClose: () -> Unit,
    surface: Color,
    horizontalPadding: Dp,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    // The body's height: the tray takes most of it at most, so its grabber always stays in the sheet.
    var room by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val maxTray = with(density) { if (room > 0f) max(160.dp.toPx(), room * 0.85f).toDp() else (LocalConfiguration.current.screenHeightDp * 0.6f).dp }
    Box(modifier.onSizeChanged { room = it.height.toFloat() }) {
        // No dimming and no catcher: the sheet above the tray stays as it is and stays live, so
        // the seats, the party and the rest of it can still be used with the summary up. The
        // grabber, the bar's summary, a drag down, Back or the action put it away. TalkBack, which
        // can't see what the tray covers, reads the tray and the bar until it goes.
        Box(if (shown) Modifier.clearAndSetSemantics {} else Modifier) { content() }
        // Anchored on the bar's top edge, free to rise past the top of a short body.
        Box(
            Modifier
                .matchParentSize()
                // Only what stands above the bar's top edge is drawn, so the tray rises out of the
                // bar rather than showing beneath it on the way.
                .drawWithContent {
                    clipRect(top = -size.height * 4, bottom = size.height) { this@drawWithContent.drawContent() }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Away and settled, the tray isn't there at all — not merely hidden — so TalkBack never
            // finds a closed drawer's lines. It is composed from the moment a finger or a tap raises
            // it, and kept until it is under the bar.
            if (motion.composed && tray != null) {
                Box(
                    Modifier
                        .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                        .offset { IntOffset(0, motion.position().roundToInt()) }
                        // Unmeasured, it would stand up for a frame before it knows how far down to go.
                        .graphicsLayer { alpha = if (motion.panelHeight <= 0f) 0f else motion.alpha.value }
                        .onSizeChanged { motion.panelHeight = it.height.toFloat() },
                ) {
                    // A tap on its grabber puts it away — never mid-charge: what is being paid for
                    // stays up until done.
                    TrayPanel(motion, open = shown, trayLabel, tray, surface, horizontalPadding, maxTray, onGrabberTap = { if (!busy) onClose() })
                }
            }
        }
    }
}

@Composable
private fun SummaryBar(
    summary: SummaryTray,
    open: Boolean,
    busy: Boolean,
    onToggle: () -> Unit,
    surface: Color,
    hairlineColor: Color,
    keepsHairline: Boolean,
    horizontalPadding: Dp,
    reduceMotion: Boolean,
) {
    val brand = LocalBrandTheme.current
    val turn by animateFloatAsState(
        if (open) 180f else 0f,
        if (reduceMotion) tween(0) else if (open) trayRise() else trayFall(),
        label = "chevron",
    )
    // The bar's hairline, gone while the tray stands on it (the two are one surface) unless the
    // caller keeps it, and while the progress line takes its place.
    val hairline by animateFloatAsState(if ((open && !keepsHairline) || busy) 0f else 1f, tween(160), label = "hairline")
    val expanded = stringResource(R.string.summary_tray_expanded)
    val collapsed = stringResource(R.string.summary_tray_collapsed)
    val hide = stringResource(R.string.summary_tray_hide)
    val refocus = refocusOnClose(open)
    Column(Modifier.fillMaxWidth().background(surface)) {
        HorizontalDivider(color = hairlineColor, modifier = Modifier.alpha(hairline))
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        summary.title,
                        style = SessionsType.rowTitleStrong,
                        color = brand.surfacePrimaryText,
                        maxLines = if (stacked) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (summary.enabled) {
                        Spacer(Modifier.width(Spacing.xs))
                        Icon(
                            Icons.Filled.KeyboardArrowUp,
                            contentDescription = null,
                            tint = brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.size(20.dp).rotate(turn),
                        )
                    }
                }
                summary.detail?.let {
                    Text(
                        it,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
 * The tray's own scroll, as a sheet's list: pulled down past its top it carries the tray down (and
 * back up, before it scrolls again), and let go it settles as a drag on the tray does. Whatever is
 * left over stays in the tray: its end never pulls the sheet under it down.
 */
private class TrayScrollCarry(private val motion: TrayMotion) : NestedScrollConnection {
    /** How far the scroll has carried the tray down since it took it. */
    private var carried = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || motion.drag == null || available.y >= 0f) return Offset.Zero
        // Back up first: the tray returns before the list scrolls again.
        val take = max(available.y, -carried)
        carried += take
        motion.drag = carried
        return Offset(0f, take)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y > 0f && motion.open) {
            if (motion.drag == null) {
                carried = 0f
                motion.startDrag(0f)
            }
            carried += available.y
            motion.drag = carried
        }
        return available
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (motion.drag == null) return Velocity.Zero
        motion.release(carried, available.y)
        carried = 0f
        return available
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/** The tray's shadow along its top, as iPhone's: black at 12%, a 16dp blur, cast upward. */
private val TrayShadowBlur = 16.dp
private val TrayShadowLift = 6.dp

/**
 * The risen itemization: a grabber, the tray's content, on the bar's surface reaching on under the
 * bar. It stands whole — the whole tray moves under the finger, never its content on its own — and
 * only an itemization taller than the room it has scrolls; the tray is then carried by its grabber
 * alone, as a sheet with a scrolling list is.
 */
@Composable
private fun TrayPanel(
    motion: TrayMotion,
    open: Boolean,
    trayLabel: String?,
    tray: @Composable ColumnScope.() -> Unit,
    surface: Color,
    horizontalPadding: Dp,
    maxHeight: Dp,
    onGrabberTap: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val radius = brand.radii.sheet
    val shape = RoundedCornerShape(topStart = radius, topEnd = radius)
    val scroll = rememberScrollState()
    val overflows = scroll.maxValue > 0
    val canDrag by rememberUpdatedState(open)
    val carry: Modifier.(Boolean) -> Modifier = { enabled -> trayDrag(motion, enabled = enabled, claims = { canDrag }) }
    val scrollCarry = remember(motion) { TrayScrollCarry(motion) }
    val edge = brand.surfacePrimaryBorder
    // TalkBack is told of the tray by its pane title as it rises, as VoiceOver lands on it on iPhone.
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .drawBehind {
                // Reaches on under the bar, so a pull past open never opens a gap between the two;
                // only what stands above the bar's edge is drawn. Its shadow, cast upward, sets it
                // apart from the list it stands over.
                val r = radius.toPx()
                val reach = Size(size.width, size.height + 120.dp.toPx())
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply { color = surface }
                    paint.asFrameworkPaint().setShadowLayer(
                        TrayShadowBlur.toPx(),
                        0f,
                        -TrayShadowLift.toPx(),
                        Color.Black.copy(alpha = 0.12f).toArgb(),
                    )
                    canvas.drawRoundRect(0f, 0f, reach.width, reach.height, r, r, paint)
                }
                // On a dark surface a shadow barely shows: a hairline traces its edge instead.
                if (surface.luminance() < 0.5f) {
                    drawRoundRect(edge, size = reach, cornerRadius = CornerRadius(r, r), style = Stroke(1.dp.toPx()))
                }
            }
            .carry(!overflows)
            // Dropping away, it is out of TalkBack's reach already.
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
            .padding(PaddingValues(start = horizontalPadding, end = horizontalPadding, top = Spacing.sm, bottom = Spacing.md)),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // A grabber, as on a sheet, so it reads as something that moves. Drawn 12dp tall, it takes a
        // finger over 48dp: the only handle a scrolling summary has.
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .layout { measurable, constraints ->
                    val drawn = (Spacing.xs * 2 + 4.dp).roundToPx()
                    val placeable = measurable.measure(constraints.copy(minHeight = max(constraints.minHeight, 48.dp.roundToPx()), maxHeight = Constraints.Infinity))
                    layout(placeable.width, drawn) { placeable.place(0, (drawn - placeable.height) / 2) }
                }
                .carry(overflows)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onGrabberTap)
                .padding(horizontal = Spacing.xl)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 32.dp, height = 4.dp)
                    .background(brand.surfacePrimaryTextSubdued.copy(alpha = 0.4f), RoundedCornerShape(2.dp)),
            )
        }
        // Short enough, the itemization stands whole; longer, it scrolls in the room the tray has.
        Column(
            Modifier
                .weight(1f, fill = false)
                .nestedScroll(scrollCarry)
                .verticalScroll(scroll, enabled = overflows),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = tray,
        )
    }
}

