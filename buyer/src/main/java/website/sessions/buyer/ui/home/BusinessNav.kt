package website.sessions.buyer.ui.home

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import website.sessions.buyer.R
import website.sessions.core.design.Avatar
import website.sessions.core.design.BrandRadii
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.design.initials
import website.sessions.core.design.rememberReduceMotion

// region Model

/**
 * A page of a business's own nav: the web's business header nav (Home,
 * Schedule, Account) plus the products page, which sits under Home (the web
 * has no products tab: the storefront is the home page's products block, so
 * here it is only ever a breadcrumb under Home). iOS's `BusinessNavPage`.
 */
enum class BusinessNavPage {
    Home,
    Schedule,
    Account,

    /** The passes and memberships page, under Home. The nav calls it "Shop" on every host. */
    Shop,

    /**
     * A session's page, under Schedule: the menu lists it by the session's
     * own title ([BusinessNavMenuAnchor]'s `currentTitle`). Never opened from
     * the menu, only marked as where you are. iOS's `session` page.
     */
    Session,
    ;

    /** The top-level page this one sits under, for a page that isn't one. */
    val parent: BusinessNavPage?
        get() = when (this) {
            Shop -> Home
            Session -> Schedule
            else -> null
        }

    companion object {
        /** The buyer apps' pages, in the web's order. */
        val TopLevel = listOf(Home, Schedule, Account)
    }
}

/** The page's name in the business's nav (the menu's rows). */
@get:StringRes
val BusinessNavPage.titleRes: Int
    get() = when (this) {
        BusinessNavPage.Home -> R.string.businessnav_home
        BusinessNavPage.Schedule -> R.string.businessnav_schedule
        BusinessNavPage.Account -> R.string.businessnav_account
        BusinessNavPage.Shop -> R.string.businessnav_shop
        BusinessNavPage.Session -> R.string.businessnav_session
    }

/** The row's symbol; filled on the page you're on. */
fun BusinessNavPage.icon(selected: Boolean): ImageVector = when (this) {
    BusinessNavPage.Home -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    BusinessNavPage.Schedule -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
    BusinessNavPage.Account -> if (selected) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle
    BusinessNavPage.Shop -> if (selected) Icons.Filled.ShoppingBag else Icons.Outlined.ShoppingBag
    BusinessNavPage.Session -> if (selected) Icons.Filled.Schedule else Icons.Outlined.Schedule
}

/** One row of the nav menu: a page, how deep it sits, and where you are. */
data class BusinessNavRow(
    val page: BusinessNavPage,
    /** 1 for a page shown under its parent (the products page under Home). */
    val depth: Int,
    val isCurrent: Boolean,
    /** The parent of the page you're on: part of where you are, not it. */
    val onTrail: Boolean,
)

/**
 * The menu's rows: [pages] in order, with [current] shown indented under its
 * parent when it isn't a top-level page, so the menu doubles as the page's
 * breadcrumb.
 */
fun businessNavRows(pages: List<BusinessNavPage>, current: BusinessNavPage): List<BusinessNavRow> =
    pages.flatMap { page ->
        buildList {
            add(BusinessNavRow(page, 0, isCurrent = page == current, onTrail = current.parent == page))
            if (current.parent == page && current !in pages) add(BusinessNavRow(current, 1, isCurrent = true, onTrail = false))
        }
    }

/**
 * The business every page inside it names in its bar, and how the host moves
 * between its pages. A host provides it ([LocalBusinessNav]) over the
 * business's pages; each page's bar then carries [BusinessBrandTitle], and
 * the home page's profile header makes the business's name open the same
 * menu. Without one none of it draws. iOS's `BusinessNav`.
 */
@Stable
class BusinessNav(
    val name: String,
    val iconUrl: String?,
    val iconThumbHash: String? = null,
    /** The top-level pages the menu lists, in order; the buyer apps' by default. */
    val pages: List<BusinessNavPage> = BusinessNavPage.TopLevel,
    /** The host moves to [page]: switches tab, pops back or pushes it. */
    val open: (BusinessNavPage) -> Unit,
)

/** The business the current pages belong to; see [BusinessNav]. */
val LocalBusinessNav = compositionLocalOf<BusinessNav?> { null }

// endregion

// region Menu

/**
 * Wraps [content] (the bar's title, or the profile header's name) so it opens
 * the business's nav menu: a card that grows out of [content]'s top-start
 * corner, listing the business's pages with [current] marked. Picking the
 * current page again calls [onReselect] (Home scrolls back to its top), any
 * other asks the nav to [BusinessNav.open] it.
 */
@Composable
fun BusinessNavMenuAnchor(
    nav: BusinessNav,
    current: BusinessNavPage,
    modifier: Modifier = Modifier,
    onReselect: (() -> Unit)? = null,
    /** The menu's name for [current] when it sits under a parent: a session's own title. */
    currentTitle: String? = null,
    content: @Composable (expanded: Boolean, toggle: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        content(expanded) { expanded = !expanded }
        BusinessNavMenu(
            nav = nav,
            current = current,
            currentTitle = currentTitle,
            expanded = expanded,
            onDismiss = { expanded = false },
            onSelect = { page ->
                expanded = false
                if (page == current) onReselect?.invoke() else nav.open(page)
            },
        )
    }
}

/** The card's widest, for keeping it on screen. */
private val MENU_MAX_WIDTH = 296.dp
private val MENU_MIN_WIDTH = 232.dp

/** The rows' inset from the card's edge; the rows' corner is the card's less this, so the two are concentric. */
private val ROW_INSET = Spacing.sm

/**
 * The card's corner: the brand's card corner, at least a Material menu's
 * large corner for a rounded brand; square for a square one.
 */
internal fun businessNavCardRadius(radii: BrandRadii): Dp =
    if (radii.card <= 0.dp) 0.dp else max(radii.card, 20.dp)

/**
 * The nav menu itself, in a focusable popup under its anchor (Back or a tap
 * outside closes it). It grows from the anchor's top-start corner with a
 * springy scale and fade, and shrinks back into it; with animations off it
 * only fades.
 */
@Composable
private fun BusinessNavMenu(
    nav: BusinessNav,
    current: BusinessNavPage,
    currentTitle: String?,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelect: (BusinessNavPage) -> Unit,
) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = expanded
    if (!visibility.currentState && !visibility.targetState) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val gap = with(density) { Spacing.sm.roundToPx() }
    val margin = with(density) { Spacing.sm.roundToPx() }
    val position = remember(gap, margin) { AnchorStartPosition(gap, margin) }
    val reduceMotion = rememberReduceMotion()
    val origin = if (layoutDirection == LayoutDirection.Rtl) TransformOrigin(1f, 0f) else TransformOrigin(0f, 0f)
    val brand = LocalBrandTheme.current
    val menuLabel = stringResource(R.string.businessnav_menu, nav.name)

    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = if (reduceMotion) {
                fadeIn(tween(SessionsMotion.REDUCED_MS))
            } else {
                scaleIn(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.3f, transformOrigin = origin) +
                    fadeIn(tween(160)) +
                    slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { -with(density) { 6.dp.roundToPx() } }
            },
            exit = if (reduceMotion) {
                fadeOut(tween(SessionsMotion.REDUCED_MS))
            } else {
                scaleOut(tween(160), targetScale = 0.6f, transformOrigin = origin) + fadeOut(tween(140))
            },
        ) {
            val radius = businessNavCardRadius(brand.radii)
            Surface(
                modifier = Modifier
                    .padding(bottom = Spacing.lg)
                    .widthIn(min = MENU_MIN_WIDTH, max = MENU_MAX_WIDTH)
                    .width(IntrinsicSize.Max)
                    .semantics { paneTitle = menuLabel },
                shape = RoundedCornerShape(radius),
                // Solid: the menu reads as a surface of its own, never the
                // page's words showing through it.
                color = brand.surfacePrimaryBackground,
                contentColor = brand.surfacePrimaryText,
                shadowElevation = 12.dp,
                border = BorderStroke(0.5.dp, brand.surfacePrimaryText.copy(alpha = 0.08f)),
            ) {
                Column(Modifier.padding(ROW_INSET), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    businessNavRows(nav.pages, current).forEach { row ->
                        val title = currentTitle?.takeIf { row.depth > 0 && it.isNotBlank() }
                        BusinessNavMenuRow(row, brand, rowRadius = (radius - ROW_INSET).coerceAtLeast(0.dp), title = title) { onSelect(row.page) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessNavMenuRow(row: BusinessNavRow, brand: BrandTheme, rowRadius: Dp, title: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(rowRadius)
    val ink = if (row.isCurrent) brand.accentText else brand.surfacePrimaryText
    val containsCurrent = stringResource(R.string.businessnav_contains_current)
    Row(
        Modifier
            .clip(shape)
            .then(if (row.isCurrent) Modifier.background(brand.accentText.copy(alpha = 0.1f)) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                selected = row.isCurrent
                // The breadcrumb, spoken: the parent row holds the page you're on.
                if (row.onTrail) stateDescription = containsCurrent
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (row.depth > 0) {
            Icon(
                Icons.Filled.SubdirectoryArrowRight,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.size(16.dp),
            )
        }
        Icon(row.page.icon(row.isCurrent), contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        Text(
            title ?: stringResource(row.page.titleRes),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = if (row.isCurrent || row.onTrail) SessionsType.rowTitleStrong else SessionsType.rowTitle,
            color = ink,
            modifier = Modifier.weight(1f),
        )
        if (row.isCurrent) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Puts the popup under its anchor, starting at the anchor's start edge (the
 * end edge in RTL), kept [margin] inside the window.
 */
private class AnchorStartPosition(private val gap: Int, private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val start = if (layoutDirection == LayoutDirection.Rtl) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val x = start.coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
        val y = (anchorBounds.bottom + gap).coerceAtMost((windowSize.height - popupContentSize.height).coerceAtLeast(0))
        return IntOffset(x, y)
    }
}

// endregion

// region Title

/**
 * The business's mark and name for the top bar of its pages — never a
 * generic "Home" — with a menu chevron when it opens the business's nav and,
 * once the page's own heading has scrolled away, the page's name as a second
 * line ([subtitle]), which rises in under the name. No outline or capsule:
 * the mark, the name and the chevron read as a control on the bar itself.
 * iOS's `BusinessBrandTitle`.
 */
@Composable
fun BusinessBrandTitle(
    /** Null while the business loads: the name is a skeleton. */
    name: String?,
    iconUrl: String?,
    modifier: Modifier = Modifier,
    iconThumbHash: String? = null,
    subtitle: String? = null,
    /** Whether it opens the business's nav (the chevron); [onClick] does the opening. */
    opensMenu: Boolean = false,
    expanded: Boolean = false,
    /** What TalkBack reads instead, where [name] doesn't say the business (a session's title). */
    spokenName: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val hint = stringResource(R.string.businessnav_hint)
    // Kept through the line's exit, so it fades out with its words.
    var lastSubtitle by remember { mutableStateOf(subtitle) }
    if (subtitle != null) lastSubtitle = subtitle
    val chevronTurn by animateFloatAsState(
        if (expanded) 180f else 0f,
        if (reduceMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "nav-chevron",
    )
    Row(
        modifier
            .clip(brand.radii.roundShape)
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(onClickLabel = if (opensMenu) hint else null, role = Role.Button, onClick = onClick)
                        .semantics {
                            if (spokenName != null) contentDescription = spokenName
                            if (opensMenu) {
                                if (expanded) collapse { onClick(); true } else expand { onClick(); true }
                            }
                        }
                } else {
                    Modifier.semantics { heading() }
                },
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.xs, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            imageUrl = iconUrl,
            initials = initials(name.orEmpty()),
            diameter = 32.dp,
            brandFill = true,
            rounded = true,
            thumbHash = iconThumbHash,
        )
        Spacer(Modifier.width(Spacing.sm + 2.dp))
        // With a spoken name of its own, the words drawn are not read twice.
        Column(Modifier.weight(1f, fill = false).then(if (spokenName != null) Modifier.clearAndSetSemantics { } else Modifier)) {
            if (name == null) {
                SkeletonText(characters = 14, style = SessionsType.rowTitleStrong)
            } else {
                Text(
                    name,
                    style = if (subtitle == null) SessionsType.rowTitleStrong else SessionsType.rowTitleStrong.copy(fontSize = SessionsType.rowSubtitle.fontSize),
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedVisibility(
                visible = subtitle != null,
                enter = if (reduceMotion) {
                    fadeIn(tween(SessionsMotion.REDUCED_MS))
                } else {
                    expandVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) +
                        slideInVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { it } +
                        fadeIn(tween(180, delayMillis = 40))
                },
                exit = if (reduceMotion) fadeOut(tween(SessionsMotion.REDUCED_MS)) else fadeOut(tween(120)) + shrinkVertically(tween(200)),
            ) {
                Text(
                    lastSubtitle.orEmpty(),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (opensMenu) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.padding(start = 2.dp).size(20.dp).rotate(chevronTurn),
            )
        }
    }
}

/**
 * [BusinessBrandTitle] that opens the business's nav, from [LocalBusinessNav]
 * (or just the name, with no menu, where there is none).
 */
@Composable
fun BusinessNavTitle(
    current: BusinessNavPage,
    modifier: Modifier = Modifier,
    /** Shown before the nav exists (the page still loading); the nav's own once it does. */
    fallbackName: String? = null,
    fallbackIconUrl: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    onReselect: (() -> Unit)? = null,
    /**
     * The page itself, shown in place of the business's name beside its
     * mark, over [subtitle] — a session's title over its day and time — and
     * the menu's name for it. TalkBack still hears the business first.
     */
    pageTitle: String? = null,
) {
    val nav = LocalBusinessNav.current
    if (nav == null) {
        BusinessBrandTitle(pageTitle ?: fallbackName, fallbackIconUrl, modifier, subtitle = subtitle)
        return
    }
    BusinessNavMenuAnchor(nav, current, modifier, onReselect, currentTitle = pageTitle) { expanded, toggle ->
        BusinessBrandTitle(
            name = pageTitle ?: nav.name,
            iconUrl = nav.iconUrl,
            iconThumbHash = nav.iconThumbHash,
            subtitle = subtitle,
            opensMenu = true,
            expanded = expanded,
            spokenName = pageTitle?.let { listOfNotNull(nav.name, it, subtitle).joinToString(", ") },
            onClick = if (enabled) toggle else null,
        )
    }
}

/**
 * Brings the bar's title in once the profile header's own mark and name have
 * scrolled under the bar, and takes it out again when they come back: it
 * blurs (Android 12+) and grows in from the bar's start edge rather than
 * popping. While hidden TalkBack skips it (the header's name is the page's
 * heading then). With animations off it only fades.
 */
@Composable
fun Modifier.businessBarTitleReveal(shown: Boolean): Modifier {
    val reduceMotion = rememberReduceMotion()
    val progress by animateFloatAsState(
        if (shown) 1f else 0f,
        if (reduceMotion) tween(SessionsMotion.REDUCED_MS) else spring(dampingRatio = 0.86f, stiffness = 580f),
        label = "bar-title-reveal",
    )
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return this
        .graphicsLayer {
            alpha = progress.coerceIn(0f, 1f)
            if (!reduceMotion) {
                val hidden = 1f - progress
                val scale = 0.82f + 0.18f * progress
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                translationY = with(density) { 6.dp.toPx() } * hidden
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hidden > 0.02f) {
                    val radius = with(density) { 6.dp.toPx() } * hidden.coerceIn(0f, 1f)
                    renderEffect = BlurEffect(radius, radius, TileMode.Decal)
                } else {
                    renderEffect = null
                }
            }
        }
        .then(if (shown) Modifier else Modifier.clearAndSetSemantics { })
}

// endregion

/**
 * Lays [heading] out under the bar's row as a large title that collapses with
 * the scroll: it gives up its height as [offset] goes from 0 to [heightLimit]
 * (negative), the way Material's medium and large top app bars collapse.
 * [onMeasured] reports its full height, for the scroll behaviour's limit.
 */
@Composable
internal fun CollapsingHeading(
    heading: String,
    offset: () -> Float,
    onMeasured: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    Layout(
        modifier = modifier.clip(androidx.compose.ui.graphics.RectangleShape),
        content = {
            Text(
                heading,
                style = SessionsType.pageTitle,
                color = brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.md)
                    .semantics(mergeDescendants = true) {
                        heading()
                        contentDescription = heading
                    },
            )
        },
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minHeight = 0, maxHeight = Int.MAX_VALUE))
        onMeasured(placeable.height.toFloat())
        val visible = (placeable.height + offset()).toInt().coerceIn(0, placeable.height)
        layout(placeable.width, visible) {
            // Pinned to the foot, so the words slide up under the bar's row as it collapses.
            placeable.placeWithLayer(0, visible - placeable.height) {
                alpha = if (placeable.height == 0) 1f else (visible.toFloat() / placeable.height).let { it * it }
            }
        }
    }
}
