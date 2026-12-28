package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.core.R
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * What a resource page's large header shows: the thing's own picture, its
 * name, and the one identifying line under it (`@handle`, `{date · time}`,
 * `{email}`). A null [name] is still loading and draws a skeleton, never the
 * word "Loading".
 */
@Immutable
data class ResourceHeader(
    val name: String?,
    val identifyingLine: String? = null,
    val media: (@Composable () -> Unit)? = null,
    /**
     * A control level with the name at the header's trailing edge, which folds
     * away with it: a person's favourite heart, where a business's page keeps
     * its heart by its mark.
     */
    val trailing: (@Composable () -> Unit)? = null,
    /**
     * The business home's profile shape: a big [media] on its own line, [trailing] beside it
     * (level with its foot), and the name as the heading under it — a person's sheet that leads
     * with their face. Otherwise the media sits beside the name.
     */
    val stacked: Boolean = false,
)

/**
 * The native resource page's header: the
 * media, name and identifying line sit together in a large header under the
 * bar, then fold into the bar as the page scrolls, leaving the name and the
 * actions (the ⋯ menu). The name is never repeated in a card under it.
 *
 * The bar collapses with [TopAppBarDefaults.exitUntilCollapsedScrollBehavior].
 * By default it's wired to any scrolling content through the scaffold's nested
 * scroll, so a screen only swaps its plain scaffold for this one and drops its
 * own header. A screen whose content sits in a pull-to-refresh box passes its
 * own [scrollBehavior] and applies `Modifier.nestedScroll(scrollBehavior
 * .nestedScrollConnection)` inside that box: pull-to-refresh takes a downward
 * drag before any parent sees it, so wired at the scaffold the collapsed bar
 * could never expand again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceScaffold(
    header: ResourceHeader,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    /** The back arrow's label: the parent's name, or "Back" when that's long. */
    backLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = LocalBrandTheme.current.surfaceSecondaryBackground,
    actionColor: Color = LocalBrandTheme.current.accentText,
    /** Null: the scaffold makes one and wires it itself. Non-null: the content wires it. */
    scrollBehavior: TopAppBarScrollBehavior? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val ownBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val behavior = scrollBehavior ?: ownBehavior
    Scaffold(
        modifier = modifier.fillMaxSize().then(
            if (scrollBehavior == null) Modifier.nestedScroll(behavior.nestedScrollConnection) else Modifier,
        ),
        containerColor = containerColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = floatingActionButton,
        topBar = {
            ResourceTopAppBar(
                header = header,
                onBack = onBack,
                backLabel = backLabel,
                actions = actions,
                containerColor = containerColor,
                actionColor = actionColor,
                scrollBehavior = behavior,
            )
        },
        content = content,
    )
}

/**
 * [ResourceScaffold]'s bar on its own, for a screen that owns its scaffold.
 *
 * Two explicit rows rather than Material's large top app bar, which draws one
 * title slot twice and leaves the slot to guess which copy it is: a pinned bar
 * (back, the name once collapsed, actions) over the expanded header (media,
 * name, identifying line). The expanded header is measured, so a large font
 * scale grows it instead of clipping the name, and it folds away by the scroll
 * state's height offset. Exactly one of the two names is the heading at a
 * time: the expanded one until the header is half folded, then the bar's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceTopAppBar(
    header: ResourceHeader,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: (() -> Unit)? = null,
    backLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = LocalBrandTheme.current.surfaceSecondaryBackground,
    actionColor: Color = LocalBrandTheme.current.accentText,
    /**
     * The bar's leading control in place of the back arrow: a sheet's X
     * ([SessionsCloseButton]), for a sheet that opens with a resource header.
     */
    navigationIcon: (@Composable () -> Unit)? = null,
    /**
     * A small copy of the header's media, drawn before the name once the bar
     * takes it: a person's avatar, so a sheet about someone still shows whose
     * it is when scrolled (the iPhone bar's media mark).
     */
    collapsedMark: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val state = scrollBehavior.state
    val collapsed by remember(state) { derivedStateOf { state.collapsedFraction >= 0.5f } }
    Column(Modifier.background(containerColor)) {
        TopAppBar(
            title = {
                Row(
                    Modifier.graphicsLayer { alpha = CollapsedTitleEasing.transform(state.collapsedFraction) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    // Decoration beside the name: never read (an initials avatar would be).
                    collapsedMark?.let { mark -> Box(Modifier.clearAndSetSemantics {}) { mark() } }
                    Text(
                        header.name.orEmpty(),
                        style = SessionsType.sectionTitle,
                        color = brand.surfacePrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (collapsed) Modifier.semantics { heading() } else Modifier.clearAndSetSemantics {},
                    )
                }
            },
            navigationIcon = {
                if (navigationIcon != null) {
                    navigationIcon()
                } else if (onBack != null) {
                    IconButton(onClick = onBack) {
                        SessionsBackIcon(backLabel)
                    }
                }
            },
            actions = actions,
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = containerColor,
                scrolledContainerColor = containerColor,
                titleContentColor = brand.surfacePrimaryText,
                navigationIconContentColor = brand.surfacePrimaryText,
                actionIconContentColor = actionColor,
            ),
        )
        Box(
            Modifier
                .clipToBounds()
                .foldingHeader(state)
                .graphicsLayer { alpha = 1f - state.collapsedFraction }
                .then(if (collapsed) Modifier.clearAndSetSemantics {} else Modifier)
                // At the default font scale, the 120dp Material's large bar gave
                // a 56dp picture beside two lines of name and one identifying line.
                .heightIn(min = 120.dp)
                .padding(start = Spacing.lg, top = Spacing.sm, bottom = 28.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            ExpandedResourceTitle(header)
        }
    }
}

/** Material's own fade-in for the collapsed title: it appears late in the fold. */
private val CollapsedTitleEasing = CubicBezierEasing(.8f, 0f, .8f, .15f)

/**
 * Lays the expanded header out at its measured height less the scroll state's
 * offset, sliding it up under the bar, and tells the state how far it can fold.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.foldingHeader(state: TopAppBarState): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val limit = -placeable.height.toFloat()
    if (state.heightOffsetLimit != limit) {
        // A header that grew or shrank while folded (the name loaded onto two
        // lines) stays folded rather than peeking out by the difference.
        val wasFolded = state.heightOffsetLimit > -Float.MAX_VALUE && state.heightOffset <= state.heightOffsetLimit
        state.heightOffsetLimit = limit
        if (wasFolded) state.heightOffset = limit
    }
    val offset = state.heightOffset.roundToInt()
    val height = (placeable.height + offset).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, offset) }
}

/**
 * The media for a resource with no picture of its own: its section's nav icon
 * on an accent-tinted tile, the size the header gives a photo.
 */
@Composable
fun ResourceIconTile(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(minOf(size * 0.28f, brand.radii.round)))
            .background(brand.accentText.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
private fun ExpandedResourceTitle(header: ResourceHeader) {
    val brand = LocalBrandTheme.current
    val trailing = header.trailing
    if (header.stacked) {
        Column(Modifier.fillMaxWidth().padding(end = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // The heart (or any control) beside the big picture, level with its foot, as the
            // business home keeps its own beside its mark.
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                header.media?.invoke()
                trailing?.let { Box(Modifier.padding(bottom = 4.dp)) { it() } }
            }
            ResourceNameLines(header)
        }
        return
    }
    Row(
        // A trailing control brings its own touch target, so it takes the edge's gutter.
        if (trailing != null) Modifier.fillMaxWidth().padding(end = Spacing.xs) else Modifier.padding(end = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        header.media?.invoke()
        Column(Modifier.weight(1f, fill = trailing != null)) { ResourceNameLines(header) }
        trailing?.invoke()
    }
}

/** The header's name (the heading, a skeleton while it loads) over its identifying line. */
@Composable
private fun ResourceNameLines(header: ResourceHeader) {
    val brand = LocalBrandTheme.current
    Column {
        val name = header.name
        if (name == null) {
            SkeletonText(characters = 14, style = SessionsType.pageTitle)
        } else {
            Text(
                name,
                style = SessionsType.pageTitle.copy(fontSize = SessionsType.pageTitle.fontSize * 0.85f),
                color = brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        header.identifyingLine?.takeIf { it.isNotBlank() }?.let {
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
