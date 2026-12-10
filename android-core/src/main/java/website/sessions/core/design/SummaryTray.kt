package website.sessions.core.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import website.sessions.core.R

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

/** The tray rising from the bar: a light spring that overshoots a touch, settling in ~460 ms. */
private fun <T> trayRise() = spring<T>(dampingRatio = 0.7f, stiffness = 300f)

/** The tray dropping back into the bar: quick, accelerating away. */
private fun <T> trayFall() = tween<T>(240, easing = FastOutLinearInEasing)

/**
 * A checkout's bottom bar with its itemization folded into it — the web's `CheckoutBarSummary`
 * over `BookingTotalsDrawer`, and the Swift `sessionsSummaryTray`. At the bar's leading edge the
 * item's name with a small chevron (and [SummaryTray.detail] under it), at its trailing edge the
 * action; a tap on the summary raises the full itemization — each place, the booking fee, each
 * tax, the total — as a tray that is the bar growing upward: the same surface, no rule between
 * them, a grabber at its top. Nothing dims: the [content] above stays as it is, and a tap anywhere
 * on it, the summary again, a swipe down on the tray, Back, or the action (whose handler should
 * close it) puts it away. It rises on a light spring as its surface fades in, and drops quickly as
 * it fades out; with animations off it only fades.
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
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    // The last summary, so the bar's words stay while it leaves.
    val held = remember { arrayOf<SummaryTray?>(null) }
    if (summary != null) held[0] = summary
    val shown = summary != null && summary.enabled && open
    LaunchedEffect(summary != null && summary.enabled) {
        // Nothing left to itemize closes it, so it isn't up again the next time there is.
        if (!(summary != null && summary.enabled) && open) onOpenChange(false)
    }
    BackHandler(enabled = shown) { onOpenChange(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(shown) { if (shown) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    Column(modifier) {
        TrayLayer(
            shown = shown,
            trayLabel = held[0]?.trayLabel,
            tray = held[0]?.tray,
            onClose = { onOpenChange(false) },
            surface = surface,
            horizontalPadding = horizontalPadding,
            reduceMotion = reduceMotion,
            modifier = Modifier.weight(1f, fill = false),
            content = content,
        )
        AnimatedVisibility(
            visible = summary != null,
            enter = if (reduceMotion) fadeIn(tween(120)) else fadeIn(tween(SessionsMotion.SWAP_MS)) + expandVertically(SessionsMotion.reveal(), expandFrom = Alignment.Top),
            exit = if (reduceMotion) fadeOut(tween(120)) else fadeOut(tween(SessionsMotion.SWAP_MS)) + shrinkVertically(tween(SessionsMotion.LEAVE_ANIMATION_MS), shrinkTowards = Alignment.Top),
        ) {
            held[0]?.let { SummaryBar(it, open = shown, onToggle = { onOpenChange(!open) }, surface, hairline, keepsHairline, horizontalPadding, reduceMotion) }
        }
    }
}

/**
 * The same tray under a bar the caller draws itself — a checkout whose bar carries more than a name
 * and one action (a step meter, a hold's countdown, a hint under Pay). The bar's own summary calls
 * [onOpenChange]; the itemization ([tray]) rises out of the bar's top edge, and a tap on the
 * [content] above puts it away, exactly as the [SummaryTray] form. [enabled] false (nothing to
 * itemize) keeps it down.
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
    Column(modifier) {
        TrayLayer(
            shown = shown,
            trayLabel = trayLabel,
            tray = tray,
            onClose = { onOpenChange(false) },
            surface = surface,
            horizontalPadding = horizontalPadding,
            reduceMotion = reduceMotion,
            modifier = Modifier.weight(1f, fill = fillBody),
            content = content,
        )
        bar()
    }
}

/**
 * The summary line of a checkout's bar, over its full-width Pay: what the order comes to ("Total",
 * "Vinyasa Flow") at the leading edge with the chevron beside it and an optional quiet line under it
 * ("3 spots", led by a hold's countdown when there is one), and the amount ("$59.00", "1 credit")
 * alone at the trailing edge, flush with the bar's. A tap raises the order summary
 * ([SummaryTrayScaffold]'s bar form). The session checkout and the product checkout both use it;
 * iPhone's `SessionsSummaryToggle`.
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
    Row(
        modifier
            .fillMaxWidth()
            // A pill would cut into a two-line label's first letters; the press only needs soft corners.
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(brand.radii.sm))
            .clickable(enabled = enabled, onClickLabel = if (open) hide else onClickLabel, role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                if (enabled) {
                    stateDescription = if (open) expanded else collapsed
                    if (open) collapse { onToggle(); true } else expand { onToggle(); true }
                }
            }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // The chevron rides beside what it opens, the label, not the amount.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = SessionsType.rowTitle,
                    color = brand.surfacePrimaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (enabled) {
                    Spacer(Modifier.width(Spacing.xs))
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = null,
                        tint = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.size(20.dp).rotate(turn),
                    )
                }
            }
            // One quiet line, however much it carries: a hold's countdown leads it, then "3 spots", so a
            // hold never makes the bar taller than a detail does.
            if (detailLead != null || detail != null) {
                Row(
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
                            maxLines = if (detailLead != null) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        // The amount never breaks or truncates; a long label wraps beside it instead.
        Text(value, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, maxLines = 1, softWrap = false)
    }
}

/** The sheet's body with the risen tray over it, anchored on the bar's top edge. */
@Composable
private fun TrayLayer(
    shown: Boolean,
    trayLabel: String?,
    tray: (@Composable ColumnScope.() -> Unit)?,
    onClose: () -> Unit,
    surface: Color,
    horizontalPadding: Dp,
    reduceMotion: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        // While the tray stands on it, the sheet under it is out of reach for TalkBack as it is for a
        // finger.
        Box(if (shown) Modifier.clearAndSetSemantics {} else Modifier) { content() }
        if (shown) {
            // No dimming: an invisible layer that takes a tap anywhere on the sheet as "put the tray
            // away", as a menu does.
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
                    .clearAndSetSemantics {},
            )
        }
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
            AnimatedVisibility(
                visible = shown,
                modifier = Modifier.wrapContentHeight(align = Alignment.Bottom, unbounded = true),
                // Its surface fades in as it rises, and out as it drops.
                enter = if (reduceMotion) {
                    fadeIn(tween(120))
                } else {
                    slideInVertically(trayRise<IntOffset>()) { it } + fadeIn(tween(220, easing = LinearOutSlowInEasing))
                },
                exit = if (reduceMotion) fadeOut(tween(120)) else slideOutVertically(trayFall<IntOffset>()) { it } + fadeOut(trayFall()),
            ) {
                tray?.let { TrayPanel(trayLabel, it, surface, horizontalPadding, onClose) }
            }
        }
    }
}

@Composable
private fun SummaryBar(
    summary: SummaryTray,
    open: Boolean,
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
    // caller keeps it.
    val hairline by animateFloatAsState(if (open && !keepsHairline) 0f else 1f, tween(160), label = "hairline")
    val expanded = stringResource(R.string.summary_tray_expanded)
    val collapsed = stringResource(R.string.summary_tray_collapsed)
    val hide = stringResource(R.string.summary_tray_hide)
    Column(Modifier.fillMaxWidth().background(surface)) {
        HorizontalDivider(color = hairlineColor, modifier = Modifier.alpha(hairline))
        // At the largest font scales the name gets the bar's width, with the action under it.
        val stacked = LocalDensity.current.fontScale >= 1.5f
        val leading = @Composable { modifier: Modifier ->
            // The whole leading part of the bar, out to its edges, is the press.
            Column(
                modifier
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

@Composable
private fun TrayPanel(
    trayLabel: String?,
    tray: @Composable ColumnScope.() -> Unit,
    surface: Color,
    horizontalPadding: Dp,
    onClose: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val radius = brand.radii.sheet
    val shape = RoundedCornerShape(topStart = radius, topEnd = radius)
    // TalkBack follows the tray up, as VoiceOver does on iPhone: it lands on the tray, named by
    // [trayLabel], and the next swipe reads its first line — not Pay, past the amounts.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(16.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
            .drawBehind {
                // Reaches on under the bar, so the spring's overshoot never opens a gap between
                // the two; the bar, drawn after, covers what lies beneath its edge.
                val r = radius.toPx()
                drawRoundRect(surface, size = Size(size.width, size.height + 48.dp.toPx()), cornerRadius = CornerRadius(r, r))
            }
            // A swipe down on it puts it away, as its grabber promises.
            .pointerInput(Unit) {
                var pulled = 0f
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onDragEnd = { if (pulled > 40.dp.toPx()) onClose() },
                ) { _, amount -> pulled += amount }
            }
            .semantics {
                trayLabel?.let {
                    paneTitle = it
                    contentDescription = it
                }
            }
            .focusRequester(focus)
            .focusable()
            .padding(PaddingValues(start = horizontalPadding, end = horizontalPadding, top = Spacing.sm, bottom = Spacing.md)),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // A grabber, as on a sheet, so it reads as something that rose.
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = Spacing.xs)
                .size(width = 32.dp, height = 4.dp)
                .background(brand.surfacePrimaryTextSubdued.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                .clearAndSetSemantics {},
        )
        // Short enough, the itemization stands whole; longer, it scrolls in the room the tray has.
        Column(
            Modifier
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.6f).dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = tray,
        )
    }
}
